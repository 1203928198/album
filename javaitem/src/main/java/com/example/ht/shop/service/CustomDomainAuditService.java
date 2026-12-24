package com.example.ht.shop.service;

import com.example.ht.shop.entity.ShopInfo;

public interface CustomDomainAuditService {

    String PENDING = "PENDING";
    String APPROVED = "APPROVED";
    String REJECTED = "REJECTED";

    AuditResult audit(String domain);

    ShopInfo auditAndSave(ShopInfo shop);

    ShopInfo review(Long shopId, boolean approved, String reason);

    /**
     * 重新检测解析（甲方第 5 条：第一次绑定时尚未解析，之后解析好了界面要更新为已解析）。
     *
     * <p>商家端可反复调用（管理端「检测」也共用同一套判定）：重新跑一次 DNS/可达性检测，
     * 把<b>带时间戳</b>的检测结论写进 {@code custom_domain_audit_reason}，
     * 并按审核模式决定后续状态：</p>
     * <ul>
     *   <li>人工审核（MANUAL）：检测通过 → 把 {@code REJECTED}（此前"未解析"被驳回）拉回
     *       {@code PENDING}「待审核」，等管理员点通过；检测不通过 → 保持/写回检测结论。
     *       <b>绝不会因此直接生效</b>（仍然卡 APPROVED 门禁）。</li>
     *   <li>自动审核（AUTO）：检测通过 → 落 {@code APPROVED} 并建部署任务；
     *       不通过 → 落 {@code REJECTED} 并联动取消部署。</li>
     *   <li>已经是 {@code APPROVED} 的绑定<b>不会</b>因为一次检测失败被自动撤销
     *       （避免 DNS 抖动误拆线上入口），只有管理员显式「驳回」才撤销。</li>
     * </ul>
     *
     * @param shopId 店铺ID
     * @return 检测后的店铺实体（含 {@code checkPassed}、{@code customDomainAuditReason}）
     */
    ShopInfo recheck(Long shopId);

    class AuditResult {
        private final boolean approved;
        private final String reason;

        public AuditResult(boolean approved, String reason) {
            this.approved = approved;
            this.reason = reason;
        }

        public boolean isApproved() {
            return approved;
        }

        public String getReason() {
            return reason;
        }
    }
}
