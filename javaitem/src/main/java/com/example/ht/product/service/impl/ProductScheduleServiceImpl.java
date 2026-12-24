package com.example.ht.product.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.example.ht.product.entity.ProductSchedule;
import com.example.ht.product.mapper.ProductScheduleMapper;
import com.example.ht.product.service.ProductScheduleService;
import com.example.ht.product.service.ProductService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 商品定时上下架服务实现（50.1-7）
 *
 * <p><b>最小闭环</b>：批量登记接口写入待执行记录(status=0) → 扫描任务取到期记录
 * → 逐条"认领(0→1)+执行上/下架+置已执行(2)"（同一事务，多实例并发安全）。
 * 执行复用 ProductService.batchPublishProducts/batchUnpublishProducts
 * （含 create_user_id 属主防护、sys_product_doc_index 与 shop_stat 联动）。</p>
 *
 * <p>说明：本实现为单机/多实例均安全的轻量模型；若未来需要分布式补偿/失败重试队列，
 * 建议在迁移脚本之外再引入任务调度框架（当前按需求不新增表结构以外依赖）。</p>
 *
 * @author ht
 * @since 2026-09-04
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProductScheduleServiceImpl implements ProductScheduleService {

    private final ProductScheduleMapper productScheduleMapper;
    private final ProductService productService;

    @Override
    public List<ProductSchedule> listByProduct(Long userId, Long productId) {
        return productScheduleMapper.selectList(new LambdaQueryWrapper<ProductSchedule>()
                .eq(ProductSchedule::getUserId, userId).eq(ProductSchedule::getProductId, productId)
                .in(ProductSchedule::getStatus, ProductSchedule.STATUS_PENDING, ProductSchedule.STATUS_RUNNING)
                .orderByDesc(ProductSchedule::getId));
    }

    @Override
    public List<Long> findDueScheduleIds(int limit) {
        try {
            List<ProductSchedule> due = productScheduleMapper.selectList(
                    new LambdaQueryWrapper<ProductSchedule>()
                            .eq(ProductSchedule::getStatus, ProductSchedule.STATUS_PENDING)
                            .le(ProductSchedule::getExecuteTime, LocalDateTime.now())
                            .orderByAsc(ProductSchedule::getExecuteTime)
                            .last("LIMIT " + Math.max(1, Math.min(limit, 500))));
            if (due == null || due.isEmpty()) {
                return new ArrayList<>();
            }
            return due.stream().map(ProductSchedule::getId).collect(Collectors.toList());
        } catch (Exception e) {
            log.error("[定时上下架] 查询到期待执行任务失败", e);
            return new ArrayList<>();
        }
    }

    /**
     * 单条任务执行：认领(0→1) + 上/下架 + 置已执行(2)，整体一个事务。
     * 认领使用条件更新（status=0），多实例同时扫描时仅一个实例能成功执行。
     * 执行过程中抛异常则整体回滚（认领回退为待执行），下轮扫描自动重试。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void executeOne(Long scheduleId) {
        if (scheduleId == null) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        // 1. 认领：0 -> 1（条件更新，防重复执行）
        int claimed = productScheduleMapper.update(null, new LambdaUpdateWrapper<ProductSchedule>()
                .eq(ProductSchedule::getId, scheduleId)
                .eq(ProductSchedule::getStatus, ProductSchedule.STATUS_PENDING)
                .set(ProductSchedule::getStatus, ProductSchedule.STATUS_RUNNING)
                .set(ProductSchedule::getUpdateTime, now));
        if (claimed <= 0) {
            return; // 已被其它实例/线程认领或已取消
        }
        ProductSchedule schedule = productScheduleMapper.selectById(scheduleId);
        if (schedule == null) {
            return;
        }

        String failReason = null;
        try {
            if (ProductSchedule.ACTION_PUBLISH == schedule.getAction()) {
                Map<String, Object> r = productService.batchPublishProducts(
                        new ArrayList<>(Collections.singletonList(schedule.getProductId())), schedule.getUserId());
                if (r.get("successCount") == null || ((Number) r.get("successCount")).intValue() <= 0) {
                    failReason = "定时上架执行失败（商品可能不存在/已删除/无权操作）";
                }
            } else if (ProductSchedule.ACTION_UNPUBLISH == schedule.getAction()) {
                Map<String, Object> r = productService.batchUnpublishProducts(
                        new ArrayList<>(Collections.singletonList(schedule.getProductId())), schedule.getUserId());
                if (r.get("successCount") == null || ((Number) r.get("successCount")).intValue() <= 0) {
                    failReason = "定时下架执行失败（商品可能不存在/已删除/无权操作）";
                }
            } else if (ProductSchedule.ACTION_MAKE_PUBLIC == schedule.getAction()) {
                Map<String, Object> r = productService.batchSetViewer(Collections.singletonList(schedule.getProductId()), "0", schedule.getUserId());
                if (!(r.get("successCount") instanceof Number) || ((Number) r.get("successCount")).intValue() != 1)
                    failReason = "定时公开执行失败（商品不存在、已删除或无权操作）";
            } else {
                failReason = "未知的定时动作：" + schedule.getAction();
            }
        } catch (Exception e) {
            log.error("[定时上下架] 执行商品状态变更失败 scheduleId={}, productId={}, action={}",
                    scheduleId, schedule.getProductId(), schedule.getAction(), e);
            throw e; // 回滚认领，下轮重试
        }

        // 2. 置为已执行（尽力执行；失败原因记录 fail_reason，不无限重试）
        LambdaUpdateWrapper<ProductSchedule> doneWrapper = new LambdaUpdateWrapper<ProductSchedule>()
                .eq(ProductSchedule::getId, scheduleId)
                .set(ProductSchedule::getStatus, ProductSchedule.STATUS_DONE)
                .set(ProductSchedule::getExecutedTime, LocalDateTime.now())
                .set(ProductSchedule::getUpdateTime, LocalDateTime.now());
        if (failReason != null) {
            doneWrapper.set(ProductSchedule::getFailReason, failReason);
        }
        productScheduleMapper.update(null, doneWrapper);
        log.info("[定时上下架] 任务执行完成 scheduleId={}, productId={}, action={}, failReason={}",
                scheduleId, schedule.getProductId(), schedule.getAction(), failReason);
    }

    @Override
    public List<ProductSchedule> listByUser(Long userId, Integer status, Integer limit) {
        if (userId == null) {
            return new ArrayList<>();
        }
        int max = limit == null || limit <= 0 ? 100 : Math.min(limit, 200);
        LambdaQueryWrapper<ProductSchedule> wrapper = new LambdaQueryWrapper<ProductSchedule>()
                .eq(ProductSchedule::getUserId, userId)
                .orderByDesc(ProductSchedule::getExecuteTime)
                .last("LIMIT " + max);
        if (status != null) {
            wrapper.eq(ProductSchedule::getStatus, status);
        }
        return productScheduleMapper.selectList(wrapper);
    }

    @Override
    public int cancel(Long userId, List<Long> scheduleIds) {
        if (userId == null || scheduleIds == null || scheduleIds.isEmpty()) {
            return 0;
        }
        return productScheduleMapper.update(null, new LambdaUpdateWrapper<ProductSchedule>()
                .eq(ProductSchedule::getUserId, userId)
                .in(ProductSchedule::getId, scheduleIds)
                .eq(ProductSchedule::getStatus, ProductSchedule.STATUS_PENDING)
                .set(ProductSchedule::getStatus, ProductSchedule.STATUS_CANCELED)
                .set(ProductSchedule::getUpdateTime, LocalDateTime.now()));
    }
}
