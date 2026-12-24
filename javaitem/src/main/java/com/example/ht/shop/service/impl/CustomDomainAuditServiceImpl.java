package com.example.ht.shop.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.doc.service.SysDocService;
import com.example.ht.shop.entity.ShopInfo;
import com.example.ht.shop.mapper.ShopInfoMapper;
import com.example.ht.shop.service.CustomDomainAuditService;
import com.example.ht.shop.service.DomainReachabilityProbe;
import com.example.ht.shop.service.ShopLinkDomainConfigService;
import com.example.ht.shop.service.ShopLinkValidationService;
import com.example.ht.shop.service.ShopDomainDeployTaskService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.net.InetAddress;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class CustomDomainAuditServiceImpl implements CustomDomainAuditService {

    /** HTTP 模式可达性探测的端口。 */
    private static final int HTTP_PORT = 80;

    /** 审核模式：自动（检测通过即通过并建部署任务）/ 人工（检测只出结论，由管理员点「通过」）。 */
    private static final String AUDIT_MODE_AUTO = "AUTO";
    private static final String AUDIT_MODE_MANUAL = "MANUAL";

    /** 检测结论里的时间戳格式（甲方第 5 条"结果带时间戳"，刷新后仍可见） */
    private static final java.time.format.DateTimeFormatter CHECK_TIME_FORMATTER =
            java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** 与 shop_info.custom_domain_audit_reason varchar(500) 对齐的安全上限 */
    private static final int AUDIT_REASON_MAX_LEN = 500;

    /** 与 shop_info.custom_domain_deploy_reason varchar(1000) 对齐的安全上限 */
    private static final int DEPLOY_REASON_MAX_LEN = 1000;

    /**
     * HTTP 模式可达性探测（纯 socket，带超时）。
     * 字段已初始化，因此不参与 Lombok 生成的构造器，避免影响现有单元测试的 new 参数列表。
     */
    private final DomainReachabilityProbe reachabilityProbe = new DomainReachabilityProbe();

    private final ShopInfoMapper shopInfoMapper;
    private final ShopLinkDomainConfigService configService;
    private final SysDocService sysDocService;
    private final ShopDomainDeployTaskService deployTaskService;
    private final ShopLinkValidationService shopLinkValidationService;

    @Override
    public AuditResult audit(String domain) {
        return audit(domain, "https", null, null);
    }

    private AuditResult audit(String domain, String protocol, Long certDocId, Long privateKeyDocId) {
        if (!StringUtils.hasText(domain)) {
            return new AuditResult(false, "域名不能为空");
        }
        String cleanDomain = domain.trim().toLowerCase();
        // 防御性清理可能携带的协议前缀/末尾斜杠
        if (cleanDomain.startsWith("http://")) {
            cleanDomain = cleanDomain.substring(7);
        } else if (cleanDomain.startsWith("https://")) {
            cleanDomain = cleanDomain.substring(8);
        }
        cleanDomain = cleanDomain.replaceAll("/+$", "");
        if (!StringUtils.hasText(cleanDomain)) {
            return new AuditResult(false, "域名不能为空");
        }
        // 域名格式最小校验，避免不合法数据直接审核通过
        ShopLinkValidationService.ValidationResult formatResult =
                shopLinkValidationService.validateDomainFormat(cleanDomain);
        if (!formatResult.isValid()) {
            return new AuditResult(false, "域名格式不正确：" + formatResult.getErrorMessage());
        }
        String normalizedProtocol = normalizeProtocol(protocol);
        if ("https".equals(normalizedProtocol)) {
            if (certDocId == null) {
                return new AuditResult(false, "HTTPS模式必须上传证书文件");
            }
            if (sysDocService.getById(certDocId) == null) {
                return new AuditResult(false, "HTTPS证书文件不存在");
            }
            if (privateKeyDocId == null) {
                return new AuditResult(false, "HTTPS模式必须上传证书私钥文件");
            }
            if (sysDocService.getById(privateKeyDocId) == null) {
                return new AuditResult(false, "HTTPS证书私钥文件不存在");
            }
        }

        String dnsRecord = configService.getDnsRecord();
        if (!StringUtils.hasText(dnsRecord)) {
            return new AuditResult(false, "管理端未配置解析IP地址");
        }

        Set<String> actualIps;
        try {
            actualIps = Arrays.stream(InetAddress.getAllByName(cleanDomain))
                    .map(InetAddress::getHostAddress)
                    .collect(Collectors.toSet());
            Set<String> expectedIps = Arrays.stream(dnsRecord.split("[,，\\s]+"))
                    .map(String::trim)
                    .filter(StringUtils::hasText)
                    .collect(Collectors.toSet());
            boolean matched = actualIps.stream().anyMatch(expectedIps::contains);
            if (!matched) {
                return new AuditResult(false,
                        "DNS解析不正确（域名尚未解析到我们的服务器）：" + cleanDomain
                                + " 当前解析为 " + String.join(", ", actualIps)
                                + "，需要解析到 " + String.join(", ", expectedIps));
            }
        } catch (Exception e) {
            return new AuditResult(false,
                    "DNS解析失败（域名尚未解析到我们的服务器，请先完成域名解析）：" + safeMessage(e));
        }

        if ("http".equals(normalizedProtocol)) {
            // HTTP 模式没有证书部署可依赖，必须做真实的可达性探测，否则"点检测就通过"。
            // TCP 连通性与 nginx server_name 无关，因此即使部署任务还没执行也能反映真实网络状况；
            // 探测失败时直接返回不可通过，并把可读原因交给管理端展示。
            DomainReachabilityProbe.ProbeResult probe = reachabilityProbe.probe(cleanDomain, actualIps, HTTP_PORT);
            if (!probe.isReachable()) {
                return new AuditResult(false, probe.getReason());
            }
            return new AuditResult(true,
                    "DNS解析正确，" + probe.getReason() + "，HTTP模式审核通过");
        }

        // HTTPS 模式到这里只说明 DNS 已指向我们、证书与私钥文档已上传；
        // 真正的证书校验由部署器（openssl）完成，所以这里不做 443 探测
        // （此时 server 块可能尚未生成，探测失败会误判、卡死"审核→部署"链路）。
        return new AuditResult(true, "DNS解析正确，证书和私钥已上传，等待部署器校验证书并启用HTTPS");
    }

    /**
     * 自动审核（管理端"检测"）→ 落审核状态 → 通过时创建 DEPLOY 部署任务。
     *
     * <p>加事务的原因：审核状态与部署任务必须同生共死。此前没有事务，
     * 若 {@code enqueueDeploy} 抛异常（最典型：目标库缺 shop_domain_deploy_task 表），
     * 审核状态已经落成 APPROVED 并提交，但没有任何部署任务、
     * custom_domain_deploy_status 也不会变成 PENDING_DEPLOY ——
     * 表现为"审核通过了但域名状态一直不变"，排查成本极高。现在整段要么全成功、要么全回滚。</p>
     *
     * <p><b>状态机（甲方第 2/5/6 条）</b></p>
     * <pre>
     * 审核：PENDING（待审）--检测通过(人工)/通过按钮--> APPROVED --驳回--> REJECTED
     *                     \--检测不通过--> 写检测结论（人工模式不改状态；自动模式 REJECTED）
     * 部署：null（未部署）--enqueueDeploy(需 APPROVED)--> PENDING_DEPLOY --部署器回调--> ACTIVE / DEPLOY_FAILED
     *                     \--驳回/解绑--> CANCELLED（并取消排队任务 + REMOVE 拆入口）
     * 解析：无独立字段，结论+时间戳落在 custom_domain_audit_reason（见 buildCheckReason）
     * 三者关系：审核通过是部署的前置（enqueueDeploy 内部再兜一次门禁）；
     *          部署成功(ACTIVE)只是"入口已就绪"，是否对外替换访问入口由 /shop/my-shop/link-info 判定
     *          （必须 APPROVED 且 ACTIVE）；驳回/解绑必须同时撤销部署，不允许留下 ACTIVE 假状态。
     * </pre>
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public ShopInfo auditAndSave(ShopInfo shop) {
        if (shop == null || !StringUtils.hasText(shop.getCustomDomain())) {
            throw new IllegalArgumentException("店铺或自有域名不存在");
        }
        // 域名已被其它店铺绑定（如历史脏数据/并发提交）时不直接置为通过
        if (isBoundByOtherShop(shop.getCustomDomain(), shop.getId())) {
            shop.setCustomDomainAuditStatus(REJECTED);
            shop.setCustomDomainAuditReason("该域名已被其他店铺绑定，无法审核通过");
            shop.setCustomDomainAuditTime(LocalDateTime.now());
            shop.setCheckPassed(false);
            shop.setAutoApproved(false);
            shopInfoMapper.updateById(shop);
            // 甲方第 2 条：驳回必须联动撤销部署（取消排队任务、拆掉入口、部署状态置「已取消」）
            deployTaskService.cancelDeployForRejection(shop, "该域名已被其他店铺绑定，部署已取消");
            return shop;
        }
        AuditResult result = audit(shop.getCustomDomain(), shop.getCustomDomainProtocol(),
                shop.getCustomDomainCertDocId(), shop.getCustomDomainPrivateKeyDocId());
        return applyDetectionOutcome(shop, result);
    }

    /**
     * 按审核模式落「检测结论 + 状态」。管理端「检测」与商家端「重新检测」共用这一份判定，
     * 避免两条入口出现状态漂移。
     */
    private ShopInfo applyDetectionOutcome(ShopInfo shop, AuditResult result) {
        String mode = resolveAuditMode();
        boolean passed = result.isApproved();
        shop.setCheckPassed(passed);
        shop.setAutoApproved(false);
        String previousStatus = shop.getCustomDomainAuditStatus();

        if (AUDIT_MODE_AUTO.equalsIgnoreCase(mode)) {
            // 自动审核模式：检测即审核结论，落 APPROVED/REJECTED；
            // 但"生效"仍然必须走 APPROVED 这条状态门禁（enqueueDeploy 内部兜底校验）。
            // 「结果时间戳」在这里由 custom_domain_audit_time 承载（自动检测=即审核，两者同一时刻），
            // 人工模式没有审核时间，时间戳改写进审核说明（见 buildCheckReason）。
            shop.setCustomDomainAuditStatus(passed ? APPROVED : REJECTED);
            shop.setCustomDomainAuditReason(result.getReason());
            shop.setCustomDomainAuditTime(LocalDateTime.now());
            shop.setAutoApproved(passed);
            shopInfoMapper.updateById(shop);
            if (passed) {
                deployTaskService.enqueueDeploy(shop);
            } else {
                deployTaskService.cancelDeployForRejection(shop, "自动审核未通过，部署已取消：" + result.getReason());
            }
            return shop;
        }

        // 人工审核模式（audit_mode=MANUAL，平台默认）：检测只负责写检测结论，不改审核结论。
        // 甲方反馈「人工审核模式下点检测就通过了」：原实现不分模式，只要检测通过就置 APPROVED
        // 并创建部署任务，等于人工审核形同虚设。这里必须管理员显式点「通过」才进入部署流程。
        //
        // 甲方第 5 条：第一次绑定域名时若尚未解析到服务器（被写成"校验未通过"甚至驳回），
        // 之后解析好了、再检测时界面必须更新为"已解析"而不是一直挂着旧结论：
        // 检测通过且当前是 REJECTED（此前因未解析被驳回）→ 拉回 PENDING「待审核」，
        // 提示消失、转为正常流程，但**仍然要管理员点通过才生效**（不违反第 6 条）。
        boolean resurrect = passed && REJECTED.equals(previousStatus);
        if (resurrect) {
            shop.setCustomDomainAuditStatus(PENDING);
            shop.setCustomDomainAuditTime(null);
            // 之前驳回时已把部署置为 CANCELLED，这里同步保证没有残留的排队任务
            deployTaskService.cancelPending(shop.getId());
        } else if (passed && !APPROVED.equals(previousStatus)) {
            // 待审核状态下的检测通过：只更新结论（状态保持 PENDING）
            shop.setCustomDomainAuditStatus(PENDING);
        } else if (!passed && !APPROVED.equals(previousStatus)) {
            // 未通过且尚未通过审核：状态保持原样（PENDING/REJECTED），只刷新检测结论
            if (StringUtils.hasText(previousStatus)) {
                shop.setCustomDomainAuditStatus(previousStatus);
            }
        }
        // 已 APPROVED 的绑定：一次检测失败不自动撤销（避免 DNS 抖动误拆线上入口），
        // 只刷新检测结论与时间戳；要撤销必须管理员显式「驳回」。
        shop.setCustomDomainAuditReason(buildCheckReason(result, mode, APPROVED.equals(previousStatus)));
        shopInfoMapper.updateById(shop);
        return shop;
    }

    /** 重新检测解析（甲方第 5 条）：商家端「重新检测解析」按钮 / 下拉刷新共用入口 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public ShopInfo recheck(Long shopId) {
        ShopInfo shop = shopId == null ? null : shopInfoMapper.selectById(shopId);
        if (shop == null || !StringUtils.hasText(shop.getCustomDomain())) {
            throw new IllegalArgumentException("尚未绑定自有域名，无法检测解析");
        }
        AuditResult result = audit(shop.getCustomDomain(), shop.getCustomDomainProtocol(),
                shop.getCustomDomainCertDocId(), shop.getCustomDomainPrivateKeyDocId());
        return applyDetectionOutcome(shop, result);
    }

    /** 读审核模式；配置缺失/读取异常时按保守的人工审核处理（绝不自动通过） */
    private String resolveAuditMode() {
        try {
            String mode = configService.getAuditMode();
            return StringUtils.hasText(mode) ? mode.trim().toUpperCase() : AUDIT_MODE_MANUAL;
        } catch (Exception e) {
            log.warn("读取自有域名审核模式失败，按人工审核处理", e);
            return AUDIT_MODE_MANUAL;
        }
    }

    /**
     * 人工审核模式下写进「审核说明」的检测结论（管理端与商家都能看到校验依据）。
     *
     * <p>甲方第 5 条要求"结果带时间戳"：解析状态没有独立字段，时间戳嵌在文案里
     * （格式固定为 {@code yyyy-MM-dd HH:mm:ss}），这样刷新页面/重新登录后
     * 商家仍然能看到"最后一次检测是什么时候做的"。</p>
     */
    private String buildCheckReason(AuditResult result, String mode, boolean keepApproved) {
        String reason = result.getReason() == null ? "" : result.getReason().trim();
        String stamp = LocalDateTime.now().format(CHECK_TIME_FORMATTER);
        StringBuilder sb = new StringBuilder();
        sb.append("【检测结果 ").append(stamp).append("】")
                .append(result.isApproved() ? "校验通过" : "校验未通过");
        if (!reason.isEmpty()) {
            sb.append("：").append(reason);
        }
        if (AUDIT_MODE_AUTO.equalsIgnoreCase(mode)) {
            sb.append("（自动审核模式）");
        } else if (keepApproved) {
            sb.append("（当前已是审核通过状态，本次检测不改变审核结论）");
        } else if (result.isApproved()) {
            sb.append("（当前为人工审核模式，检测已通过、已回到待审核，请管理员确认后点「通过」）");
        } else {
            sb.append("（当前为人工审核模式，检测未通过；域名解析完成后再点「重新检测解析」即可刷新结论）");
        }
        return truncate(sb.toString(), AUDIT_REASON_MAX_LEN);
    }

    /**
     * 审核说明是 {@code shop_info.custom_domain_audit_reason varchar(500)}，
     * 检测原因里会带上域名与解析到的 IP 列表，拼上时间戳/后缀说明后有超长风险
     * （超长在严格模式会直接抛 "Data too long"，表现为"重新检测报 500"），
     * 这里统一按列宽截断，保留最有用的前半段。
     */
    private static String truncate(String text, int max) {
        if (text == null || text.length() <= max) {
            return text;
        }
        return text.substring(0, max);
    }

    /** 人工审核（管理端"通过/驳回"）→ 通过时创建 DEPLOY 部署任务；同样要求状态与任务同事务落库。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public ShopInfo review(Long shopId, boolean approved, String reason) {
        ShopInfo shop = shopInfoMapper.selectById(shopId);
        if (shop == null || !StringUtils.hasText(shop.getCustomDomain())) {
            throw new IllegalArgumentException("待审核自有域名不存在");
        }
        // 人工审核通过前同样校验域名是否已被其它店铺占用，避免出现同一域名多店并存
        if (approved && isBoundByOtherShop(shop.getCustomDomain(), shop.getId())) {
            throw new IllegalArgumentException("该域名已被其他店铺绑定，无法审核通过");
        }
        shop.setCustomDomainAuditStatus(approved ? APPROVED : REJECTED);
        shop.setCustomDomainAuditReason(StringUtils.hasText(reason)
                ? reason.trim()
                : approved ? "管理员审核通过" : "管理员审核不通过");
        shop.setCustomDomainAuditTime(LocalDateTime.now());
        shopInfoMapper.updateById(shop);
        if (approved) {
            deployTaskService.enqueueDeploy(shop);
        } else {
            // 甲方第 2 条：驳回必须联动部署——取消已排队任务、拆掉已生成的入口、
            // 部署状态置「已取消」，杜绝"审核已驳回但部署仍 ACTIVE"的假状态。
            deployTaskService.cancelDeployForRejection(shop, truncate(
                    "审核未通过（" + shop.getCustomDomainAuditReason() + "），部署已取消",
                    DEPLOY_REASON_MAX_LEN));
        }
        return shop;
    }

    /**
     * 判断同一域名是否已被其它店铺绑定（排除当前店铺自身）。
     */
    private boolean isBoundByOtherShop(String domain, Long selfShopId) {
        if (!StringUtils.hasText(domain)) {
            return false;
        }
        LambdaQueryWrapper<ShopInfo> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ShopInfo::getCustomDomain, domain.trim().toLowerCase());
        if (selfShopId != null) {
            wrapper.ne(ShopInfo::getId, selfShopId);
        }
        Long count = shopInfoMapper.selectCount(wrapper);
        return count != null && count > 0;
    }

    private String safeMessage(Exception e) {
        String message = e.getMessage();
        return StringUtils.hasText(message) ? message : e.getClass().getSimpleName();
    }

    private String normalizeProtocol(String protocol) {
        return "http".equalsIgnoreCase(protocol) ? "http" : "https";
    }
}
