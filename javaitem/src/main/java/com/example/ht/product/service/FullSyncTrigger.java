package com.example.ht.product.service;

/**
 * ES 全量同步的触发来源。
 *
 * <p>决定一轮结束后的副作用：<b>只有 {@link #SWITCH} 触发的轮次才会在结束时把
 * 「全量同步」开关回写为关闭</b>；{@link #MANUAL}（手动接口）与 {@link #STARTUP}（启动自动）
 * 不动开关，仅产出统计。</p>
 */
public enum FullSyncTrigger {

    /** 管理端「全量同步」开关触发 */
    SWITCH("switch"),

    /** 手动接口 {@code POST /product/es-sync/sync-all} 触发 */
    MANUAL("manual"),

    /** 后端重启时由「重启时自动同步」开关触发 */
    STARTUP("startup");

    private final String dbValue;

    FullSyncTrigger(String dbValue) {
        this.dbValue = dbValue;
    }

    /** 落库值（小写，与 {@code product_sync_batch.trigger_source} 注释一致） */
    public String getDbValue() {
        return dbValue;
    }
}
