package com.example.ht.canal;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

/**
 * Canal → ES 同步链路告警。
 *
 * <p>与 {@link com.example.ht.shopstat.alert.ShopStatAlertService} 同一策略：
 * 当前无外部推送通道（钉钉/企业微信），告警收敛为 <b>ERROR 级日志 + Redis 冷却节流</b>，
 * 由监控/日志采集侧（Loki/AlertManager）接日志做群通知。Redis 用 SETNX 抢占冷却键，
 * 避免持续峰值期刷屏。后续接入 IM webhook 只需替换 {@link #rateLimited} 的落点。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CanalEsAlertService {

    private static final String ALERT_PREFIX = "canal:es:alert:";

    /** 同类告警冷却窗口（分钟），窗口内不重复告警 */
    private static final long COOLDOWN_MINUTES = 10L;

    private final StringRedisTemplate stringRedisTemplate;

    /**
     * 冷却节流的告警落点：SETNX 抢占冷却键，抢占成功才打 ERROR 日志。
     *
     * @param key    告警类型（如 backlog / failure / latency），构成冷却键的一部分
     * @param format 日志格式（占位符为 {}）
     * @param args   日志参数
     */
    public void rateLimited(String key, String format, Object... args) {
        String redisKey = ALERT_PREFIX + key;
        Boolean first = stringRedisTemplate.opsForValue()
                .setIfAbsent(redisKey, "1", Duration.ofMinutes(COOLDOWN_MINUTES));
        if (Boolean.TRUE.equals(first)) {
            log.error("【Canal-ES 同步告警】" + format, args);
        }
    }
}
