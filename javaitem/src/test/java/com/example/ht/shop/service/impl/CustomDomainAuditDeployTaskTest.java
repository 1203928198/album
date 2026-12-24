package com.example.ht.shop.service.impl;

import com.example.ht.doc.service.SysDocService;
import com.example.ht.shop.entity.ShopInfo;
import com.example.ht.shop.mapper.ShopInfoMapper;
import com.example.ht.shop.service.CustomDomainAuditService;
import com.example.ht.shop.service.ShopDomainDeployTaskService;
import com.example.ht.shop.service.ShopLinkDomainConfigService;
import com.example.ht.shop.service.ShopLinkValidationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 自有域名「审核通过 → 是否真的创建了部署任务」链路单测（需求：域名绑定后 http/https 访问修复）。
 *
 * <p>覆盖点：
 * <ul>
 *   <li>人工审核通过 / 自动审核通过 → 必须调用 {@code deployTaskService.enqueueDeploy(shop)}（写 DEPLOY 任务）；</li>
 *   <li>审核驳回、域名被占用、探测失败、HTTPS 缺证书 → 一律不得创建部署任务；</li>
 *   <li>拒绝原因必须落到 {@code customDomainAuditReason}（管理端要展示给管理员）。</li>
 * </ul>
 */
class CustomDomainAuditDeployTaskTest {

    private ShopInfoMapper shopInfoMapper;
    private ShopLinkDomainConfigService configService;
    private SysDocService sysDocService;
    private ShopDomainDeployTaskService deployTaskService;
    private ShopLinkValidationService linkValidationService;
    private CustomDomainAuditServiceImpl service;

    @BeforeEach
    void setUp() {
        shopInfoMapper = mock(ShopInfoMapper.class);
        configService = mock(ShopLinkDomainConfigService.class);
        sysDocService = mock(SysDocService.class);
        deployTaskService = mock(ShopDomainDeployTaskService.class);
        linkValidationService = mock(ShopLinkValidationService.class);
        // 构造参数顺序 = 字段声明顺序（reachabilityProbe 已初始化，不参与构造）
        service = new CustomDomainAuditServiceImpl(shopInfoMapper, configService, sysDocService,
                deployTaskService, linkValidationService);
        when(linkValidationService.validateDomainFormat(any()))
                .thenReturn(ShopLinkValidationService.ValidationResult.success());
        when(shopInfoMapper.selectCount(any())).thenReturn(0L);
    }

    private ShopInfo shop(String domain, String protocol) {
        ShopInfo shop = new ShopInfo();
        shop.setId(7L);
        shop.setUserId(11L);
        shop.setCustomDomain(domain);
        shop.setCustomDomainProtocol(protocol);
        when(shopInfoMapper.selectById(7L)).thenReturn(shop);
        return shop;
    }

    @Test
    void 人工审核通过必须创建部署任务() {
        ShopInfo shop = shop("shop.example.com", "https");
        ShopInfo result = service.review(7L, true, null);

        assertEquals(CustomDomainAuditService.APPROVED, result.getCustomDomainAuditStatus());
        assertEquals("管理员审核通过", result.getCustomDomainAuditReason());
        verify(deployTaskService).enqueueDeploy(shop);
    }

    @Test
    void 人工审核驳回不得创建部署任务() {
        ShopInfo shop = shop("shop.example.com", "https");
        ShopInfo result = service.review(7L, false, "证书与域名不匹配");

        assertEquals(CustomDomainAuditService.REJECTED, result.getCustomDomainAuditStatus());
        assertEquals("证书与域名不匹配", result.getCustomDomainAuditReason());
        verify(deployTaskService, never()).enqueueDeploy(any());
    }

    @Test
    void 自动审核探测失败时拒绝且不创建部署任务() {
        // 自动审核模式（audit_mode=AUTO）：检测结论即审核结论
        when(configService.getAuditMode()).thenReturn("AUTO");
        // 域名解析到 127.0.0.1，但管理端配置的解析 IP 不是它 → 判定"未解析到我们的服务器"
        when(configService.getDnsRecord()).thenReturn("10.255.255.1");
        ShopInfo shop = shop("localhost", "http");

        ShopInfo result = service.auditAndSave(shop);

        assertEquals(CustomDomainAuditService.REJECTED, result.getCustomDomainAuditStatus());
        assertTrue(result.getCustomDomainAuditReason().contains("DNS解析不正确"), result.getCustomDomainAuditReason());
        assertTrue(result.getCustomDomainAuditReason().contains("尚未解析到我们的服务器"),
                result.getCustomDomainAuditReason());
        verify(deployTaskService, never()).enqueueDeploy(any());
        // 甲方第 2 条：检测不通过（驳回）必须联动取消部署
        verify(deployTaskService).cancelDeployForRejection(eq(shop), any());
    }

    @Test
    void HTTPS模式缺少证书文档时不通过() {
        when(configService.getAuditMode()).thenReturn("AUTO");
        when(configService.getDnsRecord()).thenReturn("127.0.0.1");
        ShopInfo shop = shop("shop.example.com", "https");

        ShopInfo result = service.auditAndSave(shop);

        assertEquals(CustomDomainAuditService.REJECTED, result.getCustomDomainAuditStatus());
        assertEquals("HTTPS模式必须上传证书文件", result.getCustomDomainAuditReason());
        verify(deployTaskService, never()).enqueueDeploy(any());
    }

    @Test
    void 域名被其他店铺占用时不通过() {
        when(shopInfoMapper.selectCount(any())).thenReturn(1L);
        ShopInfo shop = shop("shop.example.com", "http");

        ShopInfo result = service.auditAndSave(shop);

        assertEquals(CustomDomainAuditService.REJECTED, result.getCustomDomainAuditStatus());
        assertEquals("该域名已被其他店铺绑定，无法审核通过", result.getCustomDomainAuditReason());
        verify(deployTaskService, never()).enqueueDeploy(any());
        // 甲方第 2 条：驳回联动取消部署
        verify(deployTaskService).cancelDeployForRejection(eq(shop), any());
    }

    @Test
    void 域名格式非法时不通过() {
        when(configService.getAuditMode()).thenReturn("AUTO");
        when(linkValidationService.validateDomainFormat(any()))
                .thenReturn(ShopLinkValidationService.ValidationResult.failure("FORMAT", "包含非法字符"));
        ShopInfo shop = shop("bad_domain", "http");

        ShopInfo result = service.auditAndSave(shop);

        assertEquals(CustomDomainAuditService.REJECTED, result.getCustomDomainAuditStatus());
        assertTrue(result.getCustomDomainAuditReason().contains("域名格式不正确"), result.getCustomDomainAuditReason());
        assertFalse(result.getCustomDomainAuditReason().isEmpty());
        verify(deployTaskService, never()).enqueueDeploy(any());
    }

    // ==================== 甲方第 2/5 条新增覆盖 ====================

    @Test
    void 人工审核驳回必须联动取消部署() {
        ShopInfo shop = shop("shop.example.com", "https");
        shop.setCustomDomainDeployStatus("ACTIVE");

        service.review(7L, false, "域名与主体不一致");

        assertEquals(CustomDomainAuditService.REJECTED, shop.getCustomDomainAuditStatus());
        verify(deployTaskService, never()).enqueueDeploy(any());
        verify(deployTaskService).cancelDeployForRejection(eq(shop), any());
    }

    @Test
    void 人工模式重新检测通过后由驳回回到待审核且不自动部署() {
        // 人工审核模式（默认）：检测只出结论，不自动通过
        when(configService.getAuditMode()).thenReturn("MANUAL");
        when(configService.getDnsRecord()).thenReturn("127.0.0.1");
        // HTTPS 模式（不再做 443 探测，DNS 对了即算校验通过），证书/私钥文档存在
        when(sysDocService.getById(any())).thenReturn(new com.example.ht.doc.entity.SysDoc());
        ShopInfo shop = shop("localhost", "https");
        shop.setCustomDomainCertDocId(1L);
        shop.setCustomDomainPrivateKeyDocId(2L);
        // 此前因"未解析"被驳回
        shop.setCustomDomainAuditStatus(CustomDomainAuditService.REJECTED);
        shop.setCustomDomainDeployStatus("CANCELLED");
        // 现在解析已就绪：localhost → 127.0.0.1，与配置一致
        ShopInfo result = service.recheck(7L);

        assertEquals(CustomDomainAuditService.PENDING, result.getCustomDomainAuditStatus());
        assertEquals(Boolean.TRUE, result.getCheckPassed());
        assertTrue(result.getCustomDomainAuditReason().contains("校验通过"), result.getCustomDomainAuditReason());
        // 检测结论带时间戳（甲方第 5 条）
        assertTrue(result.getCustomDomainAuditReason()
                        .matches("(?s).*【检测结果 \\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}】.*"),
                result.getCustomDomainAuditReason());
        // 人工模式检测通过也不得直接生效（甲方第 6 条门禁）
        verify(deployTaskService, never()).enqueueDeploy(any());
    }
}
