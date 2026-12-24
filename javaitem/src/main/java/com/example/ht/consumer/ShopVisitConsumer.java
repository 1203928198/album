package com.example.ht.consumer;

import com.example.ht.config.RabbitMQConfig;
import com.example.ht.entity.UserVisitLog;
import com.example.ht.mapper.UserVisitLogMapper;
import com.example.ht.shopstat.event.ShopVisitEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * 店铺访问明细批量消费端（削峰填谷）。
 *
 * <p>监听 {@code shop.visit.queue}，容器工厂攒满 {@code batchSize} 条（或超过
 * {@code receiveTimeout}）才投递一次，消费端一次性批量插入 {@code user_visit_log}，
 * 避免逐条 insert 放大写。人气计数不在此处理——请求路径已写 Redis，
 * 由定时任务刷入 shop_stat 小表（单调不减）。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ShopVisitConsumer {

    private final UserVisitLogMapper userVisitLogMapper;

    @RabbitListener(queues = RabbitMQConfig.VISIT_QUEUE, containerFactory = "visitBatchContainerFactory")
    public void handleVisitBatch(List<ShopVisitEvent> events) {
        if (events == null || events.isEmpty()) {
            return;
        }
        List<UserVisitLog> rows = new ArrayList<>(events.size());
        for (ShopVisitEvent e : events) {
            if (e == null || e.getShopId() == null) {
                continue;
            }
            UserVisitLog row = new UserVisitLog();
            row.setUserId(e.getVisitorUserId());
            row.setVisitType(2);
            row.setTargetId(e.getShopId());
            row.setPageUrl(e.getPageUrl());
            row.setReferrerUrl(e.getReferrerUrl());
            row.setDeviceType(e.getDeviceType());
            row.setUserAgent(e.getUserAgent());
            row.setIpAddress(e.getIpAddress());
            row.setVisitDate(e.getVisitTime() != null ? e.getVisitTime().toLocalDate() : LocalDate.now());
            rows.add(row);
        }
        if (rows.isEmpty()) {
            return;
        }
        try {
            int inserted = userVisitLogMapper.batchInsert(rows);
            log.debug("店铺访问明细批量落库，size={}, inserted={}", rows.size(), inserted);
        } catch (Exception e) {
            // 落库失败让整批进 DLQ 告警，由运维处置；人气计数不受影响（已在 Redis 自增）
            log.error("店铺访问明细批量落库失败，size={}", rows.size(), e);
            throw e;
        }
    }
}
