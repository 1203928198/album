package com.example.ht.chat.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.ht.chat.service.AutoMoveService;
import com.example.ht.dto.moveProducts.MoveRequest;
import com.example.ht.dto.moveProducts.Product;
import com.example.ht.product.entity.AdminTaskRecord;
import com.example.ht.product.mapper.AdminTaskRecordMapper;
import com.example.ht.service.BatchMoveService;
import com.example.ht.service.impl.move.ProductService;
import com.example.ht.user.service.UserSettingsService;
import com.fasterxml.jackson.core.JsonProcessingException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * @ClassName AutoMoveServiceImpl
 * @Description TODO
 * @Author xiaguqian
 * @Date 2026/4/30 21:05
 * @Version 1.0
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AutoMoveServiceImpl implements AutoMoveService {

    @Autowired
    private ProductService productService;
    @Autowired
    private BatchMoveService batchMoveService;
    @Autowired
    private UserSettingsService userSettingsService;
    @Autowired
    private AdminTaskRecordMapper adminTaskRecordMapper;
    @Autowired
    private StringRedisTemplate redisTemplate;
    private static final String LOCK_KEY = "task:job:lock";
    private static final long LOCK_EXPIRE = 60*60; // 锁过期时间（秒），1h 安全兜底
    private static final String UNLOCK_SCRIPT =
            "if redis.call('get', KEYS[1]) == ARGV[1] then " +
                    "   return redis.call('del', KEYS[1]) " +
                    "else " +
                    "   return 0 " +
                    "end";
    @Override
    public void autoMove() throws IOException {
        //分布式检查任务是否已经在执行
        String lockValue = tryLock();
        if (lockValue == null) {
            log.info("任务正在执行中...");
            return;
        }
        try {
        //查询所有的未开始的任务,按时间正序
        List<AdminTaskRecord> adminTaskRecords=getAllNotStartTask();
        //将adminTaskRecords的值改为运行中
        adminTaskRecordMapper.updateTaskStatus();
        Map<String,Map<Long,AdminTaskRecord>> map=new HashMap<>();
        Map<String, LocalDateTime> latestMap=new HashMap<>();
        for (AdminTaskRecord adminTaskRecord : adminTaskRecords){
            String taskUrl=adminTaskRecord.getTaskUrl();
            Long userId=adminTaskRecord.getUserId();
            if (map.containsKey(taskUrl)){
                map.get(taskUrl).put(userId,adminTaskRecord);
            }else {
                Map<Long,AdminTaskRecord> innerMap=new HashMap<>();
                innerMap.put(userId,adminTaskRecord);
                map.put(taskUrl,innerMap);
            }
            if (latestMap.containsKey(taskUrl)){
                //对比已存的时间和当前的时间，存入更早的时间
                if (!latestMap.get(taskUrl).isBefore(adminTaskRecord.getLatestProDate())){
                    latestMap.put(taskUrl,adminTaskRecord.getLatestProDate());
                }
            }else {
                latestMap.put(taskUrl,adminTaskRecord.getLatestProDate());
            }
        }
        //遍历外层map，按照时间排序，获取对应map的key 的产品列表，一直到获取到的产品列表小于当前map的最新时间
        for (Map.Entry<String,Map<Long,AdminTaskRecord>> entry : map.entrySet()){
            String taskUrl=entry.getKey();
            Map<Long,AdminTaskRecord> innerMap=entry.getValue();
            //根据链接，分页获取最新产品
            String albumId = null;
            try {
                albumId = productService.resolveStoreAlbumId(taskUrl);
            } catch (IOException e) {
                continue;
            }
            if (albumId == null||albumId.isEmpty()){
                continue;
            }
            boolean flag = true;
            Long cursor=null;
            List<Product> products = new ArrayList<>();
            if (latestMap.get(taskUrl) == null) {
                log.info("自动搬家数据有误，无法获取有效的任务登记时间");
                break;
            }
            while (flag) {
                ProductService.ParseResult parsed;
                try {
                    parsed = productService.fetchProducts(albumId, cursor,null, true);
                }catch (Exception e){
                    log.error("[批量搬家] 一键搬家解析出错：{}", e.getMessage());
                    continue;
                }

                //判断列表最后一条，是否小于当前map的最新时间
                if (parsed.items().size() > 0&&
                        parsed.items().get(parsed.items().size()-1).getTimeStamp()<
                        latestMap.get(taskUrl).atZone(ZoneId.systemDefault())
                        .toInstant()
                        .toEpochMilli()){
                    //遍历当前列表，找到所有大于此时间的数据
                    for (int i = 0; i < parsed.items().size(); i++) {
                        if (parsed.items().get(i).getTimeStamp() > latestMap.get(taskUrl).atZone(ZoneId.systemDefault())
                                .toInstant()
                                .toEpochMilli()) {
                            products.add(parsed.items().get(i));
                        }
                    }
                    break;
                }
                if (parsed.items() != null) {
                    products.addAll(parsed.items());
                }
                //如果数量大于1000了，暂时停止循环，先进行批处理
                if (parsed.items().size() == 0|| !parsed.isLoadMore()) {
                    flag = false;
                } else {
                    cursor = parsed.nextCursor();
                }
            }
            //遍历所有用户 
            if (products!=null&&products.size() > 0) {
                for (Map.Entry<Long,AdminTaskRecord> entry1 : innerMap.entrySet()){
                    Long userId=entry1.getKey();
                    MoveRequest moveRequest= null ;
                    try {
                        moveRequest = batchMoveService.selectConfig(taskUrl, userId);
                    } catch (JsonProcessingException e) {
                        continue;
                    }
                    Boolean hideContactWay = "true".equals(userSettingsService.getSettingValue(userId, "product", "hideContactWay"));
                    moveRequest.setAlbumId(albumId);
                    moveRequest.setUserId(userId);
                    moveRequest.setResourceUrl(taskUrl);
                    log.info("[批量搬家] 一键搬家解析结束：{}", moveRequest);
                    List<Product> products1=products.stream().filter(product -> {
                        //保留时间大于 当前用户设置时间的
                        return product.getTimeStamp() > entry1.getValue().getLatestProDate().atZone(ZoneId.systemDefault()).toInstant()
                                .toEpochMilli();
                    }).collect(Collectors.toList());
                    batchMoveService.syncMove(moveRequest, products1, moveRequest.getUserId(),hideContactWay, albumId);
                    //更新当前用户的产品时间为系统时间
                    adminTaskRecordMapper.updateDateByUserId(moveRequest.getUserId(),moveRequest.getResourceUrl(),LocalDateTime.now());
                }
            }


        }
        } finally {
            unlock(lockValue);
        }
    }


    private List<AdminTaskRecord> getAllNotStartTask() {
        QueryWrapper<AdminTaskRecord> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("opr_type", "1").and(queryWrapper1->queryWrapper1.eq("task_status", "1").or().eq("task_status", "0"));;
        List<AdminTaskRecord> result = adminTaskRecordMapper.selectList(queryWrapper);

        return result;
    }
    /**
     * 尝试获取分布式锁
     * @return 锁的唯一标识（用于释放），null 表示获取失败
     */
    private String tryLock() {
        String lockValue = UUID.randomUUID().toString();
        Boolean success = redisTemplate.opsForValue()
                .setIfAbsent(LOCK_KEY, lockValue, LOCK_EXPIRE, TimeUnit.SECONDS);
        return Boolean.TRUE.equals(success) ? lockValue : null;
    }

    /**
     * 释放锁（原子操作）
     */
    private void unlock(String lockValue) {
        if (lockValue == null) return;
        DefaultRedisScript<Long> script = new DefaultRedisScript<>(UNLOCK_SCRIPT, Long.class);
        redisTemplate.execute(script, Collections.singletonList(LOCK_KEY), lockValue);
    }

}
