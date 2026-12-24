package com.example.ht.product.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.Duration;

/**
 * ES 全量同步分布式锁。
 *
 * <p>锁键固定为 {@code canal:es:full-sync:lock}，TTL 30 分钟，防止多实例并发执行
 * 启动监听全量同步和手动 {@code /product/es-sync/sync-all} 接口并发。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EsFullSyncLock {

    private static final String LOCK_KEY = "canal:es:full-sync:lock";
    private static final Duration LOCK_TTL = Duration.ofMinutes(30);

    /**
     * 当前线程持有的锁凭证：释放时据此校验，避免误删「他人（或已过期后被他人重建）」的锁。
     * 加锁与释放始终发生在同一线程（定时任务线程 / asyncExecutor 线程 / HTTP 请求线程），故用 ThreadLocal 安全。
     */
    private static final ThreadLocal<String> HOLDER = new ThreadLocal<>();

    private final StringRedisTemplate redisTemplate;

    /**
     * 尝试获取全量同步分布式锁。
     *
     * @return 获取成功返回 true；已被占用或 Redis 异常时返回 false
     */
    public boolean tryLock() {
        try {
            String value = lockHolderValue();
            Boolean locked = redisTemplate.opsForValue().setIfAbsent(LOCK_KEY, value, LOCK_TTL);
            if (Boolean.TRUE.equals(locked)) {
                HOLDER.set(value);
                log.info("获取全量同步分布式锁成功, holder={}", value);
                return true;
            }
            String current = redisTemplate.opsForValue().get(LOCK_KEY);
            log.warn("全量同步分布式锁已被占用, currentHolder={}", current);
            return false;
        } catch (Exception e) {
            // Redis 异常时默认放行（不因锁组件故障阻断业务）；但并未真正持锁，
            // 故不记录持有者，以免后续 release() 误删他人锁。
            log.error("获取全量同步分布式锁失败, 默认允许继续执行", e);
            HOLDER.remove();
            return true;
        }
    }

    /**
     * 只读探测：全量同步锁当前是否被占用（<b>不获取锁</b>）。
     *
     * <p>供「ES 采集兜底巡检」（{@code CanalEsFallbackTask}）判断当前是否正在进行全量同步——
     * 启动同步/手动全量期间 ES 水位必然落后于 MySQL，属于预期状态，
     * 不应被误判为「同步停摆」而打出告警。</p>
     *
     * @return 锁存在返回 true；Redis 异常时返回 false（按未占用处理，不阻断正常兜底）
     */
    public boolean isLocked() {
        try {
            Boolean exists = redisTemplate.hasKey(LOCK_KEY);
            return Boolean.TRUE.equals(exists);
        } catch (Exception e) {
            log.warn("探测全量同步分布式锁状态失败，按未占用处理", e);
            return false;
        }
    }

    /**
     * 释放全量同步分布式锁。
     */
    public void release() {
        String value = HOLDER.get();
        try {
            if (value == null) {
                // 未记录持有者（如获取锁时 Redis 异常降级）：保守起见不删任何键，避免误删他人锁。
                log.warn("未记录本线程锁持有者，跳过释放以避免误删他人锁");
                return;
            }
            String current = redisTemplate.opsForValue().get(LOCK_KEY);
            if (value.equals(current)) {
                redisTemplate.delete(LOCK_KEY);
                log.info("释放全量同步分布式锁成功, holder={}", value);
            } else {
                log.warn("全量同步锁已不属于本持有者（可能已过期被重建），跳过删除, mine={}, current={}", value, current);
            }
        } catch (Exception e) {
            log.warn("释放全量同步分布式锁失败", e);
        } finally {
            HOLDER.remove();
        }
    }

    /**
     * 若锁的持有者就是本机（说明是本机上「上一个已死的进程」留下的陈旧锁），则直接删除并返回 true。
     *
     * <p>用途：启动时清理自身残留锁，避免陈旧锁挡住「残留 running 轮次收敛」——
     * 进程被强杀时锁不会释放，而它有 30 分钟 TTL，会让页面长时间卡在「同步中」。</p>
     *
     * @return 本机锁已清除 / 本来就没锁 → true；锁在别的实例手上 → false
     */
    public boolean clearIfHeldByThisHost() {
        try {
            String current = redisTemplate.opsForValue().get(LOCK_KEY);
            if (current == null) {
                return true;
            }
            if (current.startsWith(currentHost() + "-")) {
                redisTemplate.delete(LOCK_KEY);
                log.warn("发现本机残留的全量同步锁（上次进程异常退出未释放），已清除: holder={}", current);
                return true;
            }
            return false;
        } catch (Exception e) {
            log.warn("探测/清除本机残留全量同步锁失败，按未占用处理", e);
            return false;
        }
    }

    private String currentHost() {
        try {
            return InetAddress.getLocalHost().getHostName();
        } catch (UnknownHostException e) {
            return "unknown";
        }
    }

    private String lockHolderValue() {
        return currentHost() + "-" + Thread.currentThread().getName() + "-" + System.currentTimeMillis();
    }
}
