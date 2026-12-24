package com.example.ht.onboard.constant;

/**
 * 商户进件-微信商户绑定（wxMerchantConfig）流程共用常量。
 *
 * <p>背景（58 号“商户绑定一直卡在绑定中”）：历史上最大重试次数在两个类里各写一份
 * （{@code MerchantOnboardServiceImpl} 为 2、{@code WxRealnameStatusSyncTask} 为 3），
 * 业务判定用 2、兜底任务的“跑满写终态”分支判 {@code >= 3}，导致该终态分支永远不可达，
 * 记录回滚成 INIT 后再也没有任何任务扫描，永久卡死。这里收敛为唯一来源，两个类都引用本常量。</p>
 *
 * @since 修复：微信商户绑定死锁
 */
public final class MerchantOnboardWxConfigConstants {

    private MerchantOnboardWxConfigConstants() {
    }

    /**
     * 微信商户绑定自动触发次数上限（{@code wx_config_retry_count < 该值} 时才允许触发）。
     *
     * <p>语义：计数在每次成功触发（状态置 TRIGGERING）时 +1，因此计数可以到达本值，
     * {@code retryCount >= WX_CONFIG_MAX_RETRY_COUNT} 的“跑满写终态”分支是可达的；
     * 也就是说总共允许 3 次自动触发，第 3 次仍无结果时由兜底任务写 FAILED 终态。</p>
     */
    public static final int WX_CONFIG_MAX_RETRY_COUNT = 3;

    /** 微信商户绑定处于 TRIGGERING 且超过该时长没有任何推进，即判定为卡死（毫秒）。 */
    public static final long WX_CONFIG_STALE_THRESHOLD_MS = 5 * 60 * 1000L;
}
