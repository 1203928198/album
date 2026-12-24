package com.example.ht.storage.task;

import com.example.ht.storage.entity.UserStoragePurchase;
import com.example.ht.storage.mapper.UserStoragePurchaseMapper;
import com.example.ht.user.entity.User;
import com.example.ht.user.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 存储扩容包过期定时任务
 * 每小时执行一次，标记过期的购买记录并更新用户额外存储空间
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StorageExpireTask {

    private final UserStoragePurchaseMapper userStoragePurchaseMapper;
    private final UserMapper userMapper;

    @Scheduled(cron = "0 0 * * * ?")
    @Transactional(rollbackFor = Exception.class)
    public void processExpiredPurchases() {
        log.info("【存储过期检查】开始执行");

        // 1. 查询已过期但状态仍为生效中的记录
        List<UserStoragePurchase> expiredList = userStoragePurchaseMapper.selectExpiredActivePurchases();

        if (expiredList.isEmpty()) {
            log.info("【存储过期检查】没有需要处理的过期记录");
            return;
        }

        log.info("【存储过期检查】发现{}条过期记录", expiredList.size());

        // 2. 按用户分组，计算每个用户需要减掉的字节数
        Map<Long, Long> userReduceMap = expiredList.stream()
                .collect(Collectors.groupingBy(
                        UserStoragePurchase::getUserId,
                        Collectors.summingLong(UserStoragePurchase::getStorageBytes)
                ));

        // 3. 批量标记过期
        List<Long> expiredIds = expiredList.stream()
                .map(UserStoragePurchase::getId)
                .collect(Collectors.toList());
        userStoragePurchaseMapper.batchMarkExpired(expiredIds);

        // 4. 更新每个用户的 extraStorageBytes
        int userCount = 0;
        for (Map.Entry<Long, Long> entry : userReduceMap.entrySet()) {
            Long userId = entry.getKey();
            Long reduceBytes = entry.getValue();

            try {
                User user = userMapper.selectById(userId);
                if (user != null) {
                    long currentExtra = user.getExtraStorageBytes() != null ? user.getExtraStorageBytes() : 0L;
                    long newExtra = Math.max(0, currentExtra - reduceBytes);
                    user.setExtraStorageBytes(newExtra);
                    userMapper.updateById(user);
                    userCount++;

                    log.info("【存储过期检查】用户{}扩容包过期, 减少{}bytes, 当前额外存储={}bytes",
                            userId, reduceBytes, newExtra);
                }
            } catch (Exception e) {
                log.error("【存储过期检查】更新用户{}额外存储失败", userId, e);
            }
        }

        log.info("【存储过期检查】执行完毕, 处理{}条过期记录, 影响{}个用户",
                expiredList.size(), userCount);
    }
}
