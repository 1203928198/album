package com.example.ht.product.service;

import com.example.ht.product.mapper.ProductMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
@Slf4j
public class ProductPushScheduleService {

    @Autowired
    private ProductMapper productMapper;

    /**
     * 每天凌晨3点清理过期推送
     */
    @Scheduled(cron = "0 0 3 * * ?")
    public void cleanExpiredPushes() {
        log.info("[定时任务] 开始清理过期推送商品");

        try {
            LocalDateTime now = LocalDateTime.now();
            int updated = productMapper.cleanExpiredPushes(now);

            log.info("[定时任务] 清理完成，共更新{}个商品", updated);

        } catch (Exception e) {
            log.error("[定时任务] 清理过期推送失败", e);
        }
    }
}
