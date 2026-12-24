package com.example.ht.shop.service;

import com.example.ht.shop.dto.DomainDeployTaskDTO;
import com.example.ht.shop.entity.ShopDomainDeployTask;
import com.example.ht.shop.entity.ShopInfo;

public interface ShopDomainDeployTaskService {

    String ACTION_DEPLOY = "DEPLOY";
    String ACTION_REMOVE = "REMOVE";
    String STATUS_PENDING = "PENDING";
    String STATUS_PROCESSING = "PROCESSING";
    String STATUS_SUCCESS = "SUCCESS";
    String STATUS_FAILED = "FAILED";
    String STATUS_CANCELLED = "CANCELLED";

    /**
     * 创建部署任务（DEPLOY）。
     *
     * <p><b>审核门禁（甲方第 6 条）</b>：只有 {@code custom_domain_audit_status = APPROVED}
     * 的店铺才允许建 DEPLOY 任务，否则直接抛 {@link IllegalStateException}。
     * 自动模式（audit_mode=AUTO）的"审核通过"同样是先落 APPROVED 状态再走这里，
     * 不存在"跳过审核直接部署"的旁路。</p>
     */
    ShopDomainDeployTask enqueueDeploy(ShopInfo shop);

    ShopDomainDeployTask enqueueRemoval(ShopInfo shop);

    DomainDeployTaskDTO claimNext(String workerId);

    /**
     * 取消该店铺所有「已排队/已失败待重试」的部署任务（置 {@code CANCELLED}）。
     *
     * <p>甲方第 2 条：审核被驳回、商家自主解绑时必须把已排队的部署任务取消，
     * 不允许出现"审核已驳回但部署仍在排队/已生效"的假状态。</p>
     */
    void cancelPending(Long shopId);

    /**
     * 审核驳回/解绑时撤销部署：取消排队任务；若该域名此前已排队或已生效，
     * 再补一条 REMOVE 任务把 nginx 入口拆掉（"不得替换访问入口"），
     * 并把 {@code custom_domain_deploy_status} 置为 {@link #STATUS_CANCELLED}。
     *
     * @return 本次是否产生了 REMOVE 拆卸任务
     */
    boolean cancelDeployForRejection(ShopInfo shop, String reason);

    void complete(Long taskId, boolean success, String configVersion, String errorMessage);
}
