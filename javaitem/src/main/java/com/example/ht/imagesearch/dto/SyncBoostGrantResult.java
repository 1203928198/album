package com.example.ht.imagesearch.dto;

import com.example.ht.imagesearch.entity.SyncBoostGrant;

/**
 * 开通/续期加速的结果：本地授权 + Python 优先队列同步的失败原因。
 *
 * <p>背景（可观察性缺口）：{@code SyncBoostPackageServiceImpl} 把 Python 侧
 * {@code /sync/priority-users} 的失败只记 {@code WARN} 就吞掉，管理端「给用户开通」
 * 永远返回成功——但加速其实没进优先队列（例如 {@code MAINTENANCE_OPERATIONS_ENABLED=false}
 * 时 Python 直接回 503），甲方看到「开通成功」却没有任何提速效果。
 *
 * <p>本地开通（写 grant）与远端优先队列同步是两件事：本地失败必须回滚/报错，
 * 远端失败**不能**回滚本地授权（否则支付回调会失败），但必须**如实告诉调用方**。
 * 因此这里把两者分开表达：{@link #grant} 是本地结果，
 * {@link #prioritySyncError} 非 null 表示远端没同步上及其原因。
 */
public class SyncBoostGrantResult {

    private SyncBoostGrant grant;

    /** null = 优先队列同步成功；非 null = 失败原因（原文可直接回给管理端）。 */
    private String prioritySyncError;

    public SyncBoostGrantResult() {
    }

    public SyncBoostGrantResult(SyncBoostGrant grant, String prioritySyncError) {
        this.grant = grant;
        this.prioritySyncError = prioritySyncError;
    }

    public SyncBoostGrant getGrant() {
        return grant;
    }

    public void setGrant(SyncBoostGrant grant) {
        this.grant = grant;
    }

    public String getPrioritySyncError() {
        return prioritySyncError;
    }

    public void setPrioritySyncError(String prioritySyncError) {
        this.prioritySyncError = prioritySyncError;
    }
}
