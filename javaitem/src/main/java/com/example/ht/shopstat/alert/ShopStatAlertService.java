package com.example.ht.shopstat.alert;

import com.example.ht.config.RabbitMQConfig;
import com.example.ht.shopstat.es.ShopStatViewElasticsearchService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.QueueInformation;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDate;

/**
 * 店铺统计链路告警（MQ 堆积 / 每日漂移店铺数 / 死信队列 / ES 统计链路）。
 *
 * <p>当前无外部推送通道（钉钉/企业微信），告警收敛为：<b>ERROR 级日志 + Redis 冷却节流</b>，
 * 由监控/日志采集侧接日志做群通知；Redis 用 SETNX 做冷却窗口，避免持续峰值期刷屏。
 * 后续接入 IM webhook 只需替换 {@link #rateLimited} 的落点。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ShopStatAlertService {

    private static final String ALERT_PREFIX = "shop:stat:alert:";
    /** 同类告警冷却窗口：窗口内不重复告警。 */
    private static final long COOLDOWN_MINUTES = 10L;

    private final StringRedisTemplate stringRedisTemplate;
    private final AmqpAdmin amqpAdmin;
    private final ShopStatViewElasticsearchService shopStatViewEsService;

    // ---------- 阈值（可按实际水位调整） ----------

    /** 增量队列堆积阈值（条）。 */
    private static final int BACKLOG_THRESHOLD_INC = 5000;
    /** 对账队列堆积阈值（条）。 */
    private static final int BACKLOG_THRESHOLD_RECONCILE = 2000;
    /** 访问队列堆积阈值（条）。 */
    private static final int BACKLOG_THRESHOLD_VISIT = 10000;
    /** 每日对账漂移店铺数告警阈值（个）。 */
    private static final int DRIFT_THRESHOLD = 50;
    /** ES 查询报错累计阈值（两次巡检间的增量），超过则告警 ES 链路异常。 */
    private static final long ES_ERROR_DELTA_THRESHOLD = 20L;
    /** ES 查无文档累计阈值（两次巡检间的增量），超过则告警缺失文档商家数偏高。 */
    private static final long ES_MISSING_DELTA_THRESHOLD = 50L;

    /** 上一次巡检时的 ES 报错计数（用于计算增量）。 */
    private long lastEsErrorCount;
    /** 上一次巡检时的 ES 查无文档计数（用于计算增量）。 */
    private long lastEsMissingCount;

    /**
     * MQ 堆积告警：定时检查业务队列积压量，超过阈值告警（消费端长时间不消费时水位抬升）。
     */
    public void checkMqBacklog() {
        checkBacklog(RabbitMQConfig.STAT_INC_QUEUE, BACKLOG_THRESHOLD_INC, "统计增量");
        checkBacklog(RabbitMQConfig.RECONCILE_QUEUE, BACKLOG_THRESHOLD_RECONCILE, "统计对账");
        checkBacklog(RabbitMQConfig.VISIT_QUEUE, BACKLOG_THRESHOLD_VISIT, "店铺访问");
    }

    /**
     * 死信队列告警：任一 DLQ 积压 > 0 即告警（消费失败消息进 DLQ，需人工/对账兜底处置）。
     */
    public void checkDeadQueue() {
        checkDead(RabbitMQConfig.STAT_INC_DEAD_QUEUE);
        checkDead(RabbitMQConfig.RECONCILE_DEAD_QUEUE);
        checkDead(RabbitMQConfig.VISIT_DEAD_QUEUE);
    }

    /**
     * 每日漂移店铺数量告警：由 {@code reconcileDrift(false)} 在对账完成后调用。
     */
    public void alertDriftShops(int driftCount) {
        if (driftCount > DRIFT_THRESHOLD) {
            rateLimited("drift:" + LocalDate.now(),
                    "店铺统计每日对账漂移店铺数={}，超过告警阈值={}，请排查增量链路是否大面积漏发",
                    driftCount, DRIFT_THRESHOLD);
        }
    }

    /**
     * ES 统计链路健康巡检（需求5：接口耗时/ES报错/缺失文档商家数监控告警）。
     *
     * <p>读取 {@link ShopStatViewElasticsearchService} 的累计计数器，
     * 与上次巡检比较增量：ES 报错增量超阈值 → 告警 ES 链路异常；
     * 查无文档增量超阈值 → 告警缺失文档商家数偏高（预聚合任务可能滞后）。</p>
     */
    public void checkEsHealth() {
        long esErrors = shopStatViewEsService.getEsErrorCount();
        long esMissing = shopStatViewEsService.getMissingDocCount();
        long esHits = shopStatViewEsService.getHitCount();
        long errDelta = esErrors - lastEsErrorCount;
        long missingDelta = esMissing - lastEsMissingCount;
        lastEsErrorCount = esErrors;
        lastEsMissingCount = esMissing;
        // 常规水位日志（INFO），便于采集侧统计接口耗时与命中量
        log.info("shop_stat_view ES 统计水位: 累计查询命中={}, 累计报错={}, 累计查无={}, 本次巡检报错增量={}, 查无增量={}",
                esHits, esErrors, esMissing, errDelta, missingDelta);
        if (errDelta > ES_ERROR_DELTA_THRESHOLD) {
            rateLimited("es-error",
                    "shop_stat_view ES 查询报错增量={}（阈值{}），请检查 ES 集群健康/账号权限/网络",
                    errDelta, ES_ERROR_DELTA_THRESHOLD);
        }
        if (missingDelta > ES_MISSING_DELTA_THRESHOLD) {
            rateLimited("es-missing",
                    "shop_stat_view ES 查无文档增量={}（阈值{}），缺失文档商家数偏高，请检查预聚合同步任务",
                    missingDelta, ES_MISSING_DELTA_THRESHOLD);
        }
    }

    private void checkBacklog(String queue, int threshold, String label) {
        try {
            Integer count = queueMessageCount(queue);
            if (count != null && count > threshold) {
                rateLimited("backlog:" + queue,
                        "{}队列堆积={}条，超过阈值={}，请检查消费端健康状态",
                        label, count, threshold);
            }
        } catch (Exception e) {
            log.warn("查询队列堆积失败，queue={}", queue, e);
        }
    }

    private void checkDead(String queue) {
        try {
            Integer count = queueMessageCount(queue);
            if (count != null && count > 0) {
                rateLimited("dead:" + queue,
                        "死信队列={} 积压={}条，请检查消费失败原因并清理",
                        queue, count);
            }
        } catch (Exception e) {
            log.warn("查询死信队列失败，queue={}", queue, e);
        }
    }

    /**
     * 被动 declare 查询队列积压数（不创建/不消费）。队列不存在返回 null。
     */
    private Integer queueMessageCount(String queue) {
        QueueInformation info = amqpAdmin.getQueueInfo(queue);
        return info == null ? null : info.getMessageCount();
    }

    /**
     * 冷却节流的告警落点：SETNX 抢占冷却键，抢占成功才打 ERROR 日志。
     */
    private void rateLimited(String key, String format, Object... args) {
        String redisKey = ALERT_PREFIX + key;
        Boolean first = stringRedisTemplate.opsForValue()
                .setIfAbsent(redisKey, "1", Duration.ofMinutes(COOLDOWN_MINUTES));
        if (Boolean.TRUE.equals(first)) {
            log.error("【店铺统计告警】" + format, args);
        }
    }
}
