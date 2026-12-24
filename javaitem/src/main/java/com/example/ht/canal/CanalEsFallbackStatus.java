package com.example.ht.canal;

import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * {@link CanalEsFallbackTask} 最近一次巡检结果的内存快照。
 *
 * <p>兜底任务每 60s 比对一次 MySQL 与 ES 的数据水位，此前结果只落在日志里，
 * 管理端无从查看。本类把最近一轮的「水位滞后」缓存下来，健康监控接口直接读取，
 * <b>不新增任何查询开销</b>。</p>
 *
 * <p>水位是直接回答「ES 比 MySQL 落后多少」的指标，相比「同步成功条数」更能反映
 * 采集链路的真实健康度 —— 事件根本没被收到时，成功数永远是 0 而看不出异常，
 * 但水位差会持续拉大。</p>
 */
@Component
public class CanalEsFallbackStatus {

    // ==================== 商品 ====================

    /** MySQL 侧商品最大主键 */
    private volatile Long productMysqlMaxId;
    /** ES 侧商品最大主键 */
    private volatile Long productEsMaxId;
    /** 商品主键水位差（MySQL - ES），null 表示本轮未计算 */
    private volatile Long productIdLag;
    /** 商品更新时间水位差（分钟），null 表示未计算或降级 */
    private volatile Long productTimeLagMinutes;
    /** 商品本轮巡检结论（与日志同源的一句话描述） */
    private volatile String productState = "尚未巡检";
    /** 商品「更新时间水位」是否生效（依赖 idx_product_update_time，未就绪会降级） */
    private volatile boolean productUpdateTimeIndexReady;

    // ==================== 分类 ====================

    private volatile Long categoryMysqlMaxId;
    private volatile Long categoryEsMaxId;
    private volatile Long categoryIdLag;
    private volatile Long categoryTimeLagMinutes;
    private volatile String categoryState = "尚未巡检";

    // ==================== 巡检 / 补齐 ====================

    /** 最近一次巡检完成时间戳（ms），0 表示尚未巡检 */
    private volatile long lastInspectAt;
    /** 最近一轮巡检是否成功（两段巡检均无异常）；false 时健康面板应展示异常而非「运行中」 */
    private volatile boolean lastInspectSuccess = true;
    /** 最近一次定向补齐尝试的目标（products / product_category） */
    private volatile String lastRefillTarget;
    /** 最近一次定向补齐尝试实际补写的条数；0 = 尝试过但未补到（从未尝试时看 lastRefillAt） */
    private volatile int lastRefillCount;
    /** 最近一次定向补齐尝试的原因 */
    private volatile String lastRefillReason;
    /** 最近一次发生定向补齐尝试的时间戳（ms），0 表示从未尝试 */
    private volatile long lastRefillAt;
    /** 累计定向补齐条数（只统计真正补写的部分） */
    private volatile long refillTotal;
    /** 最近一次「未执行/未完成补齐」的原因（阈值未达、锁被占用等），null 表示未发生 */
    private volatile String lastSkipReason;
    /** 最近一次「未执行/未完成补齐」的时间戳（ms），0 表示未发生 */
    private volatile long lastSkipAt;

    /** 最近一次巡检发生异常的时间戳（ms），0 表示未发生 */
    private volatile long lastErrorAt;
    /** 最近一次巡检异常信息（截断后的简要描述） */
    private volatile String lastErrorMessage;

    public void updateProduct(Long mysqlMaxId, Long esMaxId, Long idLag, Long timeLagMinutes,
                              String state, boolean updateTimeIndexReady) {
        this.productMysqlMaxId = mysqlMaxId;
        this.productEsMaxId = esMaxId;
        this.productIdLag = idLag;
        this.productTimeLagMinutes = timeLagMinutes;
        this.productState = state == null ? "-" : state;
        this.productUpdateTimeIndexReady = updateTimeIndexReady;
    }

    public void updateCategory(Long mysqlMaxId, Long esMaxId, Long idLag, Long timeLagMinutes, String state) {
        this.categoryMysqlMaxId = mysqlMaxId;
        this.categoryEsMaxId = esMaxId;
        this.categoryIdLag = idLag;
        this.categoryTimeLagMinutes = timeLagMinutes;
        this.categoryState = state == null ? "-" : state;
    }

    /** 每轮巡检结束时调用，记录巡检时间与是否成功 */
    public void markInspected(boolean success) {
        this.lastInspectAt = System.currentTimeMillis();
        this.lastInspectSuccess = success;
    }

    /** 供管理端健康接口读取最近一次巡检时间戳（判断兜底任务是否还在跑） */
    public long getLastInspectAt() {
        return lastInspectAt;
    }

    /** 供管理端健康接口读取最近一轮巡检是否成功（避免故障被心跳掩盖而误显「运行中」） */
    public boolean isLastInspectSuccess() {
        return lastInspectSuccess;
    }

    /**
     * 记录一次巡检异常：置对应段状态为「异常(...)」并保留错误信息
     * （用于在健康面板区分「任务在跑」与「任务在报错」，避免故障被心跳掩盖）。
     *
     * @param scope   products / product_category
     * @param message 异常信息
     */
    public void markError(String scope, String message) {
        String msg = message == null ? "-" : message;
        if (msg.length() > 200) {
            msg = msg.substring(0, 200);
        }
        if ("products".equals(scope)) {
            this.productState = "异常(" + msg + ")";
        } else if ("product_category".equals(scope)) {
            this.categoryState = "异常(" + msg + ")";
        }
        this.lastErrorAt = System.currentTimeMillis();
        this.lastErrorMessage = msg;
    }

    /** 供管理端健康接口读取最近一次巡检异常时间戳（0 表示从未异常） */
    public long getLastErrorAt() {
        return lastErrorAt;
    }

    /** 供管理端健康接口读取最近一次巡检异常信息 */
    public String getLastErrorMessage() {
        return lastErrorMessage;
    }



    /**
     * 记录一次定向补齐尝试（发现同步停摆后的自愈动作）。
     *
     * <p><b>包含 count=0 的尝试</b>：此前 count<=0 时直接返回，导致「锁被占用」「未查到数据」
     * 等补写 0 条的场景在管理端毫无痕迹（页面永远显示初始的 0 且无原因），
     * 运维无法区分「没触发」与「触发了没补到」。现一律记录尝试时间与原因，
     * 累计条数仍只统计真正补写的部分。</p>
     *
     * @param target products / product_category
     * @param count  本轮实际补写条数（0 表示尝试过但未补到）
     * @param reason 触发补齐的原因
     */
    public void updateRefill(String target, int count, String reason) {
        this.lastRefillTarget = target;
        this.lastRefillCount = count;
        this.lastRefillReason = reason == null ? "-" : reason;
        this.lastRefillAt = System.currentTimeMillis();
        if (count > 0) {
            this.refillTotal += count;
            // 已真正补到数据：此前的「未补齐」已被解决，清掉避免页面展示矛盾的旧原因
            this.lastSkipReason = null;
            this.lastSkipAt = 0L;
        } else {
            // 尝试过但补写 0 条（锁被占用 / 未查到数据）：同样记入「未补齐」原因，
            // 保证管理端只看一处就能解释「为什么补写条数还是 0」。
            this.lastSkipReason = "已触发补齐但补写 0 条（全量同步锁被占用或未查到待补数据），触发原因："
                    + this.lastRefillReason;
            this.lastSkipAt = this.lastRefillAt;
        }
    }

    /**
     * 记录一次「本轮未执行定向补齐」及其原因，让「有水位差但补写 0 条」可追溯：
     * 滞后未达阈值、全量同步锁被占用等。每轮巡检刷新，管理端展示最近一次。
     *
     * @param reason 未执行补齐的原因（面向运维的一句话）
     */
    public void markSkipped(String reason) {
        this.lastSkipReason = reason == null ? "-" : reason;
        this.lastSkipAt = System.currentTimeMillis();
    }

    /** 供管理端健康接口读取最近一次未执行补齐的原因（null 表示未发生） */
    public String getLastSkipReason() {
        return lastSkipReason;
    }

    /** 供管理端健康接口读取最近一次未执行补齐的时间戳（0 表示未发生） */
    public long getLastSkipAt() {
        return lastSkipAt;
    }

    /** 供健康监控接口读取的水位快照 */
    public Map<String, Object> snapshot() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("productMysqlMaxId", productMysqlMaxId);
        result.put("productEsMaxId", productEsMaxId);
        result.put("productIdLag", productIdLag);
        result.put("productTimeLagMinutes", productTimeLagMinutes);
        result.put("productState", productState);
        result.put("productUpdateTimeIndexReady", productUpdateTimeIndexReady);
        result.put("categoryMysqlMaxId", categoryMysqlMaxId);
        result.put("categoryEsMaxId", categoryEsMaxId);
        result.put("categoryIdLag", categoryIdLag);
        result.put("categoryTimeLagMinutes", categoryTimeLagMinutes);
        result.put("categoryState", categoryState);
        result.put("lastInspectAt", lastInspectAt);
        result.put("lastInspectSuccess", lastInspectSuccess);
        result.put("lastErrorAt", lastErrorAt);
        result.put("lastErrorMessage", lastErrorMessage);
        result.put("lastRefillTarget", lastRefillTarget);
        result.put("lastRefillCount", lastRefillCount);
        result.put("lastRefillReason", lastRefillReason);
        result.put("lastRefillAt", lastRefillAt);
        result.put("refillTotal", refillTotal);
        result.put("lastSkipReason", lastSkipReason);
        result.put("lastSkipAt", lastSkipAt);
        return result;
    }
}
