package com.example.ht.imagesearch.service;

import com.example.ht.imagesearch.dto.SyncBoostGrantResult;
import com.example.ht.imagesearch.entity.SyncBoostGrant;
import com.example.ht.imagesearch.entity.SyncBoostPackage;

import java.util.List;

/**
 * 同步加速套餐服务（需求10.1 加速套餐）
 */
public interface SyncBoostPackageService {

    List<SyncBoostPackage> listPackages();

    SyncBoostPackage createPackage(SyncBoostPackage pkg);

    SyncBoostPackage updatePackage(Long id, SyncBoostPackage pkg);

    void deletePackage(Long id);

    /**
     * 给商家开通/续期加速：写本地 grant（覆盖到期时间）并同步 Python 优先队列。
     * @param userId 商家用户ID
     * @param packageId 套餐ID
     * @param overrideDays 可选：手动指定续期天数（null 用套餐 days）
     */
    SyncBoostGrant grant(Long userId, Long packageId, Integer overrideDays);

    /**
     * 同 {@link #grant}，但把 Python 优先队列同步的失败原因**带出来**，
     * 供管理端如实提示（而不是只记 WARN 却回「成功」）。
     *
     * <p>语义：本地 grant 一定已写入（失败会抛异常）；返回对象里的
     * {@code prioritySyncError} 非 null 表示远端没同步上及其原因，
     * 调用方应据此提示「开通成功，但加速队列同步失败：&lt;原因&gt;」。
     */
    SyncBoostGrantResult grantWithPrioritySyncResult(Long userId, Long packageId, Integer overrideDays);

    /**
     * 取消商家加速：删除本地有效 grant 并通知 Python 移除优先。
     */
    void revoke(Long userId);

    /**
     * 同 {@link #revoke}，但返回优先队列同步的失败原因（null = 同步成功）。
     */
    String revokeWithPrioritySyncResult(Long userId);

    List<SyncBoostGrant> listGrants(Long userId);
}
