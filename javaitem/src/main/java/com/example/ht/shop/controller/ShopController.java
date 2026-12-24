package com.example.ht.shop.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.ht.common.Result;
// 商品短链场景需要把「商品不存在」等业务异常转成可读提示（本次需求新增）
import com.example.ht.exception.BusinessException;
import com.example.ht.doc.service.SysDocService;
import com.example.ht.security.SecurityUserUtil;
import com.example.ht.shop.dto.*;
// 商家端「域名变更记录」直接复用管理端同一个历史实体与查询服务：
// oldValue/newValue/changeTypeText 等展示字段是 @TableField(exist=false) 的非数据库字段，
// 由 ShopDomainOperationLogQueryService 补齐；接口层只做分页与包装，不再直接引用实体类型。
import com.example.ht.shop.entity.ShopInfo;
import com.example.ht.shop.entity.ShopLinkHistory;
import com.example.ht.shop.mapper.ShopInfoMapper;
import com.example.ht.shop.mapper.ShopLinkHistoryMapper;
import com.example.ht.shop.service.ShopLinkDomainConfigService;
import com.example.ht.shop.service.ShopLinkDefaultConfigService;
import com.example.ht.shop.service.ShopLinkIconResolver;
import com.example.ht.shop.service.CustomDomainAuditService;
// 域名操作历史查询（管理端「操作历史」Tab 用的同一个服务，商家端接口复用它，避免两套口径）
import com.example.ht.shop.service.ShopDomainOperationLogQueryService;
import com.example.ht.shop.service.ShopService;
import com.example.ht.shop.service.ShopLinkValidationService;
import com.example.ht.shop.service.ShopImageValidationService;
import com.example.ht.shopstat.dto.ShopStatDTO;
import com.example.ht.shopstat.service.ShopStatService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Tag(name = "Shop", description = "店铺接口")
@RestController
@RequestMapping("/shop")
@RequiredArgsConstructor
public class ShopController {

    private final ShopService shopService;
    private final ShopImageValidationService shopImageValidationService;
    private final ShopInfoMapper shopInfoMapper;
    private final ShopLinkHistoryMapper shopLinkHistoryMapper;
    private final SysDocService sysDocService;
    private final ShopLinkDomainConfigService shopLinkDomainConfigService;
    private final ShopLinkDefaultConfigService shopLinkDefaultConfigService;
    private final ShopLinkIconResolver shopLinkIconResolver;
    private final ShopStatService shopStatService;
    /** 自有域名审核/检测（甲方第 5 条「重新检测解析」，与绑定时、管理端检测共用同一份判定） */
    private final CustomDomainAuditService customDomainAuditService;
    /**
     * 自有域名操作历史查询（需求「http↔https 域名协议变更，保存并展示变更历史记录」）。
     * 与管理端「自定义域名 → 操作历史」Tab 使用同一个服务，保证商家端和管理端看到的是同一份数据、
     * 同一套 changeTypeText / oldValue / newValue 解析口径，避免两边各写一套导致描述不一致。
     */
    private final ShopDomainOperationLogQueryService shopDomainOperationLogQueryService;

    @GetMapping("/header/user/{userId}")
    @Operation(summary = "获取店铺首屏轻量头部（按店主用户ID）")
    public Result<ShopHeaderDTO> headerByUserId(@PathVariable Long userId) {
        ShopHeaderDTO header = shopService.headerByUserId(userId);
        return header == null ? Result.error(404, "店铺不存在") : Result.success(header);
    }

    @GetMapping("/header/link/{link}")
    @Operation(summary = "获取店铺首屏轻量头部（按店铺链接）")
    public Result<ShopHeaderDTO> headerByLink(@PathVariable String link) {
        ShopHeaderDTO header = shopService.headerByLink(link);
        return header == null ? Result.error(404, "店铺不存在") : Result.success(header);
    }

    @GetMapping("/contact-user-id")
    @Operation(summary = "根据店铺链接获取联系店主用户ID")
    public Result<Long> contactUserId(@RequestParam String shopLink) {
        if (shopLink == null || shopLink.trim().isEmpty()) {
            return Result.error(400, "店铺链接不能为空");
        }
        String normalized = shopLink.trim().toLowerCase();
        ShopInfo shopInfo = shopInfoMapper.selectByLink(normalized);
        if (shopInfo == null) {
            shopInfo = shopLinkHistoryMapper.selectShopByHistoryLink(normalized);
        }
        if (shopInfo == null || shopInfo.getUserId() == null) {
            return Result.error(404, "店铺不存在");
        }
        return Result.success(shopInfo.getUserId());
    }

    @GetMapping("/{link}")
    @Operation(summary = "获取店铺主页（根据个性后缀或自定义域名）")
    public Result<ShopHomeDTO> homeByLink(@PathVariable String link) {
        Long uid = SecurityUserUtil.currentUserIdOrNull();
        return Result.success(shopService.homeByLink(link, uid));
    }

    /**
     * 生成店铺 Short Link（可选指定商品）。
     *
     * <p>需求：「修复小程序商品链接跳转聚合页」。原先前端自己拼
     * `#小程序://硬编码名称/标题/路径`，所有商品同一条链接、点开只进聚合页；
     * 现改为由后端调微信官方 genwxashortlink 生成，微信按 accessToken 识别小程序，
     * 前后端都不再需要写死小程序名称。</p>
     *
     * <p>兼容性：productId 为可选参数，不传时与改动前完全一致（返回店铺链接），
     * 因此 ShareModal 的「复制链接」等老调用方无需修改。</p>
     *
     * <p>参数位置：前端统一用 uni.request 的 data 提交（默认 Content-Type 为
     * application/json，参数在请求体里），所以必须用 @RequestBody 接收；
     * 用 @RequestParam 会收不到参数。body 允许为空，兼容老调用方传 `{}`。</p>
     *
     * @param body 请求体，可为空；其中 productId 可选
     * @return 短链字符串
     */
    @PostMapping("/generate-short-link")
    @Operation(summary = "生成店铺Short Link（可选指定商品）")
    public Result<String> generateShortLink(
            @Parameter(description = "请求体，productId 可选；不传则生成店铺链接")
            @RequestBody(required = false) ShopShortLinkDTO body) {
        Long uid = SecurityUserUtil.currentUserIdOrNull();
        if (uid == null) {
            return Result.error(401, "未登录");
        }
        Long productId = body == null ? null : body.getProductId();
        try {
            String link = shopService.generateShortLink(uid, productId);
            return Result.success(link);
        } catch (BusinessException e) {
            // 商品不存在等可读业务错误，直接透出原因，便于前端提示
            log.warn("生成Short Link失败: userId={}, productId={}, msg={}", uid, productId, e.getMessage());
            return Result.error(400, e.getMessage());
        } catch (Exception e) {
            log.error("生成Short Link失败", e);
            return Result.error(500, "生成失败: " + e.getMessage());
        }
    }

    /**
     * 批量生成商品 Short Link（批量分享「链接分享」与「文案带链接」用）。
     *
     * <p>【2026-10-31 新增｜需求「修复小程序商品链接跳转聚合页；完善分享好友、朋友圈、微信收藏、
     * 复制链接能力」·批量分享路径】</p>
     *
     * <p>与单条接口 {@code POST /shop/generate-short-link} 的关系：</p>
     * <ul>
     *   <li>单条接口保持不变（店铺链接 / 单商品短链），ShareModal、ProductSharePanel、qrcodeShare
     *       等老调用方无需改动；</li>
     *   <li>本接口专门服务批量场景：一次提交最多 60 个商品 ID，逐条返回结果，
     *       单条失败（商品已删除、微信接口超时）不影响其它商品。</li>
     * </ul>
     *
     * <p>请求体口径与单条接口一致：前端走 {@code uni.request} 的 data（application/json），
     * 因此必须用 {@code @RequestBody} 接收；用 {@code @RequestParam} 会收不到参数。</p>
     *
     * @param body 请求体，其中 productIds 必填
     * @return 逐条结果（productId + link + error），顺序与提交顺序一致
     */
    @PostMapping("/generate-short-links")
    @Operation(summary = "批量生成商品Short Link（批量分享用，逐商品落点）")
    public Result<List<ShopShortLinkItemDTO>> generateShortLinks(
            @Parameter(description = "请求体，productIds 必填，最多 60 个")
            @RequestBody(required = false) ShopShortLinkDTO body) {
        Long uid = SecurityUserUtil.currentUserIdOrNull();
        if (uid == null) {
            return Result.error(401, "未登录");
        }
        List<Long> productIds = body == null ? null : body.getProductIds();
        if (productIds == null || productIds.isEmpty()) {
            return Result.error(400, "productIds 不能为空");
        }
        try {
            return Result.success(shopService.generateShortLinks(uid, productIds));
        } catch (IllegalArgumentException e) {
            // 参数级错误（如 userId 为空）对用户无意义，统一按请求不合法返回
            log.warn("批量生成Short Link参数不合法: {}", e.getMessage());
            return Result.error(400, "请求参数不合法");
        } catch (Exception e) {
            log.error("批量生成Short Link失败", e);
            return Result.error(500, "生成失败，请稍后重试");
        }
    }

    @GetMapping
    @Operation(summary = "获取我的店铺主页（shopId=mine）")
    public Result<ShopHomeDTO> homeMine(@RequestParam(required = false) String shopId) {
        Long uid = SecurityUserUtil.currentUserIdOrNull();
        if ("mine".equalsIgnoreCase(shopId)) {
            return Result.success(shopService.homeMine(uid));
        }
        return Result.error(400, "缺少必要参数: shopId=mine 或使用 /shop/{link}");
    }

    @GetMapping("/stats/summary")
    @Operation(summary = "获取店铺头部统计摘要")
    public Result<Map<String, Object>> statsSummary(@RequestParam(required = false) Long userId) {
        Long currentUserId = SecurityUserUtil.currentUserIdOrNull();
        Long targetUserId = userId != null ? userId : currentUserId;
        if (targetUserId == null) {
            return Result.error(401, "未登录");
        }
        ShopStatDTO stats = shopStatService.getByUserId(targetUserId);
        if (stats.getShopId() == null) {
            return Result.error(404, "店铺不存在");
        }
        Map<String, Object> summary = stats.toLegacySummary();
        // 商品总数统一从 ES 商品索引（products）取实测计数，替换会漂移的 shop_stat_view 预聚合值
        summary.put("totalDynamicCount", shopStatService.getShopProductTotal(targetUserId));
        return Result.success(summary);
    }

    @GetMapping("/products")
    @Operation(summary = "获取店铺商品分页")
    public Result<com.example.ht.common.PageList<com.example.ht.shop.dto.ShopProductDTO>> products(
            @RequestParam Long shopId,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size,
            @RequestParam(defaultValue = "new") String sort,
            @RequestParam(required = false) String kw
    ) {
        return Result.success(shopService.products(shopId, page, size, sort, kw));
    }

    @PostMapping("/update")
    @Operation(summary = "店主修改店铺基础信息/装修")
    public Result<Void> update(@RequestBody ShopUpdateDTO dto) {
        Long uid = SecurityUserUtil.currentUserIdOrNull();
        if (uid == null) {
            return Result.error(401, "未登录");
        }

        try {
            // 添加详细日志
            log.info("更新店铺请求: userId={}, customDomain={}, shopLink={}",
                    uid, dto.getCustomDomain(), dto.getShopLink());

            // 处理自定义域名：明确区分解绑和不更新
            String customDomain = dto.getCustomDomain();
            Boolean unbindDomain = false;

            if (customDomain != null) {
                String trimmed = customDomain.trim();
                if (trimmed.isEmpty()) {
                    // 空字符串表示要解绑
                    customDomain = null;
                    unbindDomain = true;
                    log.info("用户请求解绑域名: userId={}", uid);
                } else {
                    customDomain = trimmed;
                }
            }

            // 处理店铺链接后缀
            String shopLink = dto.getShopLink();
            if (shopLink != null && shopLink.trim().isEmpty()) {
                return Result.error(400, "店铺链接后缀不能为空");
            }

            if (dto.getShopLogo() != null && !dto.getShopLogo().trim().isEmpty() && dto.getShopLogoDocId() == null) {
                return Result.error(400, "店铺Logo请改用shopLogoDocId提交");
            }

            if (dto.getBanner() != null && !dto.getBanner().isEmpty() && (dto.getBannerDocIds() == null || dto.getBannerDocIds().isEmpty())) {
                return Result.error(400, "店铺Banner请改用bannerDocIds提交");
            }

            shopService.updateWithValidation(uid, dto.getShopName(), dto.getShopLogo(), dto.getShopLogoDocId(), dto.getShopQrCodeDocId(),
                    dto.getShopDesc(), shopLink, dto.getLinkTitle(), dto.getLinkIcon(), dto.getLinkKeywords(), dto.getLinkDescription(),
                    customDomain, dto.getCustomDomainProtocol(), dto.getCustomDomainCertDocId(),
                    dto.getCustomDomainPrivateKeyDocId(), unbindDomain,
                    dto.getBanner(), dto.getBannerDocIds(), dto.getTheme(), dto.getProductSort(), dto.getRecommendProductIds());
            return Result.success();
        } catch (IllegalArgumentException e) {
            log.warn("店铺更新参数错误: userId={}, error={}", uid, e.getMessage());
            return Result.error(400, e.getMessage());
        } catch (Exception e) {
            log.error("更新店铺信息失败", e);
            return Result.error(500, "更新失败: " + e.getMessage());
        }
    }

    @PostMapping("/status")
    @Operation(summary = "营业/关闭")
    public Result<Void> status(@RequestBody ShopStatusDTO dto) {
        Long uid = SecurityUserUtil.currentUserIdOrNull();
        if (uid == null) {
            return Result.error(401, "未登录");
        }
        
        try {
            shopService.updateStatus(uid, dto.getStatus());
            return Result.success();
        } catch (IllegalArgumentException e) {
            return Result.error(400, e.getMessage());
        }
    }

    @GetMapping("/validate/shop-link")
    @Operation(summary = "校验店铺链接后缀是否可用")
    public Result<Boolean> validateShopLink(
            @RequestParam @Parameter(description = "店铺链接后缀") String shopLink) {  // 改为 @RequestParam
        Long uid = SecurityUserUtil.currentUserIdOrNull();
        ShopLinkValidationService.ValidationResult result =
                shopService.validateShopLink(shopLink, uid);

        if (result.isValid()) {
            return Result.success(true);
        } else {
            return Result.error(400, result.getErrorMessage());
        }
    }
    
    @GetMapping("/validate/custom-domain")
    @Operation(summary = "校验自定义域名是否可用")
    public Result<Boolean> validateCustomDomain(
            @RequestParam @Parameter(description = "自定义域名") String customDomain) {
        Long uid = SecurityUserUtil.currentUserIdOrNull();
        ShopLinkValidationService.ValidationResult result = 
            shopService.validateCustomDomain(customDomain, uid);
        
        if (result.isValid()) {
            return Result.success(true);
        } else {
            return Result.error(400, result.getErrorMessage());
        }
    }
    
    @PostMapping("/validate/shop-logo")
    @Operation(summary = "校验店铺Logo图片")
    public Result<ShopImageValidationService.ImageInfo> validateShopLogo(
            @RequestParam("file") MultipartFile file) {
        ShopImageValidationService.ImageValidationResult result = 
            shopImageValidationService.validateShopLogo(file);
        
        if (result.isValid()) {
            return Result.success(result.getImageInfo());
        } else {
            return Result.error(400, result.getErrorMessage());
        }
    }
    
    @PostMapping("/validate/shop-banner")
    @Operation(summary = "校验店铺Banner图片")
    public Result<ShopImageValidationService.ImageInfo> validateShopBanner(
            @RequestParam("file") MultipartFile file) {
        ShopImageValidationService.ImageValidationResult result = 
            shopImageValidationService.validateShopBanner(file);
        
        if (result.isValid()) {
            return Result.success(result.getImageInfo());
        } else {
            return Result.error(400, result.getErrorMessage());
        }
    }
    
    @PostMapping("/validate/product-image")
    @Operation(summary = "校验商品图片")
    public Result<ShopImageValidationService.ImageInfo> validateProductImage(
            @RequestParam("file") MultipartFile file) {
        ShopImageValidationService.ImageValidationResult result =
            shopImageValidationService.validateProductImage(file);

        if (result.isValid()) {
            return Result.success(result.getImageInfo());
        } else {
            return Result.error(400, result.getErrorMessage());
        }
    }

    @PostMapping("/generate-qrcode")
    @Operation(summary = "生成店铺小程序码")
    public Result<String> generateQrCode() {
        Long uid = SecurityUserUtil.currentUserIdOrNull();
        if (uid == null) {
            return Result.error(401, "未登录");
        }

        try {
            String qrCodeUrl = shopService.generateAndSaveQrCode(uid);
            return Result.success(qrCodeUrl);
        } catch (Exception e) {
            log.error("生成店铺小程序码失败，userId: {}", uid, e);
            return Result.error(500, "生成小程序码失败: " + e.getMessage());
        }
    }

    @PostMapping("/generate-qrcode/base64")
    @Operation(summary = "生成店铺小程序码（base64）", description = "返回 data:image/png;base64,... 便于小程序直接渲染，避免HTTP图片限制")
    public Result<String> generateQrCodeBase64() {
        Long uid = SecurityUserUtil.currentUserIdOrNull();
        if (uid == null) {
            return Result.error(401, "未登录");
        }
        try {
            String dataUrl = shopService.generateAndSaveQrCodeBase64(uid);
            return Result.success(dataUrl);
        } catch (Exception e) {
            log.error("生成店铺小程序码(base64)失败，userId: {}", uid, e);
            return Result.error(500, "生成小程序码失败: " + e.getMessage());
        }
    }

    @PostMapping("/generate-random-link")
    @Operation(summary = "生成随机店铺链接", description = "生成一个唯一的8位随机店铺链接后缀")
    public Result<String> generateRandomLink() {
        Long uid = SecurityUserUtil.currentUserIdOrNull();
        if (uid == null) {
            return Result.error(401, "未登录");
        }

        try {
            String randomLink = shopService.generateRandomShopLink();
            return Result.success(randomLink);
        } catch (Exception e) {
            log.error("生成随机店铺链接失败，userId: {}", uid, e);
            return Result.error(500, "生成随机链接失败: " + e.getMessage());
        }
    }

    @GetMapping("/my-shop/link-info")
    @Operation(summary = "获取我的店铺链接信息")
    public Result<Map<String, Object>> getMyShopLinkInfo() {
        Long uid = SecurityUserUtil.currentUserIdOrNull();
        if (uid == null) {
            return Result.error(401, "未登录");
        }

        // 查询当前用户的店铺信息
        ShopInfo shop = shopInfoMapper.selectOne(new QueryWrapper<ShopInfo>()
                .eq("user_id", uid).last("limit 1"));

        if (shop == null) {
            return Result.error(404, "店铺不存在");
        }

        Map<String, Object> result = new HashMap<>();
        result.put("shopId", shop.getId());
        result.put("shopName", shop.getShopName());
        result.put("shopLink", shop.getShopLink());  // 店铺链接后缀（个性后缀）
        ShopLinkHistory linkMeta = shopLinkHistoryMapper.selectByShopLink(shop.getShopLink());
        // 需求11：这里保持返回"商家原值"（设置页要按原值回显，才能显示/清空），
        // 另加 4 个 defaultLinkXxx 字段返回管理端默认值（可为 null），供设置页做 placeholder 提示。
        // 商家原值为空时，店铺首页/公开页返回的是回退后的生效值，见 ShopServiceImpl#buildHomeDTO。
        ShopLinkDefaultConfigService.ShopLinkDefaults linkDefaults = shopLinkDefaultConfigService.getDefaults();
        result.put("linkTitle", linkMeta == null ? null : linkMeta.getLinkTitle());
        // 图标若历史数据存的是 docId，这里解析成可访问 URL，否则设置页 <image> 预览不出来
        result.put("linkIcon", linkMeta == null ? null : shopLinkIconResolver.resolve(linkMeta.getLinkIcon()));
        result.put("linkKeywords", linkMeta == null ? null : linkMeta.getLinkKeywords());
        result.put("linkDescription", linkMeta == null ? null : linkMeta.getLinkDescription());
        result.put("defaultLinkTitle", linkDefaults.getTitle());
        result.put("defaultLinkKeywords", linkDefaults.getKeywords());
        result.put("defaultLinkDescription", linkDefaults.getDescription());
        result.put("defaultLinkIcon", linkDefaults.getIcon());
        result.put("customDomain", shop.getCustomDomain());  // 自定义域名（可能为null）
        String customDomainProtocol = normalizeCustomDomainProtocol(shop.getCustomDomainProtocol());
        result.put("customDomainProtocol", customDomainProtocol);
        result.put("customDomainCertDocId", shop.getCustomDomainCertDocId());
        if (shop.getCustomDomainCertDocId() != null) {
            com.example.ht.doc.entity.SysDoc certDoc = sysDocService.getById(shop.getCustomDomainCertDocId());
            if (certDoc != null) {
                result.put("customDomainCertName", certDoc.getOriginalName());
                result.put("customDomainCertUrl", sysDocService.resolveAccessUrl(certDoc));
            }
        }
        result.put("customDomainPrivateKeyDocId", shop.getCustomDomainPrivateKeyDocId());
        if (shop.getCustomDomainPrivateKeyDocId() != null) {
            com.example.ht.doc.entity.SysDoc keyDoc = sysDocService.getById(shop.getCustomDomainPrivateKeyDocId());
            if (keyDoc != null) {
                result.put("customDomainPrivateKeyName", keyDoc.getOriginalName());
            }
        }
        result.put("customDomainAuditStatus", shop.getCustomDomainAuditStatus());
        result.put("customDomainAuditReason", shop.getCustomDomainAuditReason());
        result.put("customDomainAuditTime", shop.getCustomDomainAuditTime());
        result.put("customDomainDeployStatus", shop.getCustomDomainDeployStatus());
        result.put("customDomainDeployReason", shop.getCustomDomainDeployReason());
        result.put("customDomainDeployTime", shop.getCustomDomainDeployTime());
        if (shop.getShopQrCodeDocId() != null) {
            result.put("shopQrCode", sysDocService.resolveAccessUrl(sysDocService.getById(shop.getShopQrCodeDocId())));
        } else {
            result.put("shopQrCode", shop.getShopQrCode());  // 二维码
        }

        // 构建完整的店铺访问链接
        String baseUrl = shopLinkDomainConfigService.getDefaultBaseUrl();  // 平台店铺分享域名

        // 判断是否有自定义域名
        boolean hasCustomDomain = shop.getCustomDomain() != null &&
                !shop.getCustomDomain().trim().isEmpty();
        // 「域名生效」判定（甲方第 6 条门禁）：必须审核通过 + 部署已生效，二者缺一不可。
        // 未审核（PENDING）/被驳回（REJECTED）/部署中（PENDING_DEPLOY）/已取消（CANCELLED）
        // 都算未生效，不得替换访问入口。
        boolean customDomainApproved = hasCustomDomain
                && CustomDomainAuditService.APPROVED.equals(shop.getCustomDomainAuditStatus())
                && "ACTIVE".equals(shop.getCustomDomainDeployStatus());

        // 甲方第 1 条：绑定自有域名成功**不得替换店铺原有相册链接**。
        // fullUrl 一律返回"平台域名 + 相册后缀"（原来的相册网址），
        // 自有域名的访问地址单独放在 customDomainUrl 字段里，由前端新增一条「自有域名绑定」展示/复制。
        result.put("fullUrl", baseUrl + "/" + shop.getShopLink());
        result.put("cleanDomain", hasCustomDomain ? shop.getCustomDomain() : null);

        // 甲方第 1 条新增：自有域名访问地址（仅"已绑定"就有值，是否可访问看 customDomainEffective）
        String customDomainUrl = null;
        if (hasCustomDomain) {
            String domain = shop.getCustomDomain().trim().toLowerCase();
            if (domain.startsWith("http://")) {
                domain = domain.substring(7);
            } else if (domain.startsWith("https://")) {
                domain = domain.substring(8);
            }
            customDomainUrl = customDomainProtocol + "://" + domain;
        }
        result.put("customDomainUrl", customDomainUrl);
        result.put("customDomainEffective", customDomainApproved);
        result.put("hasCustomDomain", hasCustomDomain);
        result.put("customDomainApproved", customDomainApproved);

        // 甲方第 5 条：解析状态是"最后一次检测的结论 + 时间戳"，载体只有
        // shop_info.custom_domain_audit_reason（无独立列）；这里解析出来给小程序端显示，
        // 「重新检测解析」按钮会重新跑检测并刷新这两个字段。
        result.put("customDomainDnsStatus", resolveDnsStatus(shop.getCustomDomainAuditReason()));
        result.put("customDomainCheckTime", resolveCheckTime(shop.getCustomDomainAuditReason()));

        // DNS解析提示信息
        result.put("dnsRecord", shopLinkDomainConfigService.getDnsRecord());
        result.put("dnsHint", "如需绑定域名，请将域名解析到此地址");
        result.put("auditMode", shopLinkDomainConfigService.getAuditMode());
        result.put("verificationPath", shopLinkDomainConfigService.getVerificationPath());

        // 平台域名，用于前端显示参考
        result.put("platformDomain", baseUrl);

        return Result.success(result);
    }

    private String normalizeCustomDomainProtocol(String protocol) {
        return "http".equalsIgnoreCase(protocol) ? "http" : "https";
    }

    /**
     * 重新检测解析（甲方第 5 条：第一次绑定域名时尚未解析到服务器，之后解析好了界面要更新为已解析）。
     *
     * <p>背景：解析状态没有独立字段，只体现在「审核说明」里。原实现只有"绑定那一刻"和"管理端检测"
     * 两个触发点，商家端永远不会再跑检测，于是"未解析"提示一直挂着。本接口让商家端可以随时重测。</p>
     *
     * <p>行为：重新跑 DNS/可达性检测 → 把带时间戳的结论写回审核说明 →
     * 人工审核模式：检测通过则把此前"未解析"造成的驳回拉回 {@code PENDING}「待审核」
     * （仍需管理员点通过才生效，不违反第 6 条门禁）；
     * 自动审核模式：检测通过即 {@code APPROVED} 并建部署任务，不通过则 {@code REJECTED} 且联动取消部署。</p>
     *
     * <p>返回值带 {@code checkedAt} 时间戳与 {@code checkPassed} 结论，前端据此提示/刷新界面。</p>
     */
    @PostMapping("/my-shop/custom-domain/recheck")
    @Operation(summary = "重新检测自有域名解析（商家端「重新检测解析」）")
    public Result<Map<String, Object>> recheckCustomDomain() {
        Long uid = SecurityUserUtil.currentUserIdOrNull();
        if (uid == null) {
            return Result.error(401, "未登录");
        }
        ShopInfo shop = shopInfoMapper.selectOne(new QueryWrapper<ShopInfo>()
                .eq("user_id", uid).last("limit 1"));
        if (shop == null) {
            return Result.error(404, "店铺不存在");
        }
        if (shop.getCustomDomain() == null || shop.getCustomDomain().trim().isEmpty()) {
            return Result.error(400, "尚未绑定自有域名，请先绑定后再检测解析");
        }
        try {
            ShopInfo updated = customDomainAuditService.recheck(shop.getId());
            Map<String, Object> data = new HashMap<>();
            data.put("checkPassed", updated.getCheckPassed());
            data.put("checkedAt", java.time.LocalDateTime.now()
                    .format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
            data.put("customDomainAuditStatus", updated.getCustomDomainAuditStatus());
            data.put("customDomainAuditReason", updated.getCustomDomainAuditReason());
            data.put("customDomainDeployStatus", updated.getCustomDomainDeployStatus());
            data.put("dnsRecord", shopLinkDomainConfigService.getDnsRecord());
            return Result.success(data);
        } catch (IllegalArgumentException e) {
            return Result.error(400, e.getMessage());
        } catch (Exception e) {
            log.error("重新检测自有域名解析失败: userId={}", uid, e);
            return Result.error(500, "检测失败：" + e.getMessage());
        }
    }

    /**
     * 商家端「自有域名变更记录」（需求「http↔https 域名协议变更，保存并展示变更历史记录」）。
     *
     * <p>背景：域名的绑定/解绑/更换/协议变更/证书变更早就已经落库
     * （{@code shop_domain_operation_log}，写入侧见 {@code ShopServiceImpl#recordDomainOperation}），
     * 但此前只有管理端「自定义域名 → 操作历史」Tab 能看到
     * （{@code GET /admin/shop-link-domain-config/operation-log} 需要管理员权限），
     * 商家在自己后台无法确认"我的域名什么时候从 http 改成了 https、之后审核/部署结果如何"。
     * 本接口把同一份历史以只读方式开放给店主本人。</p>
     *
     * <p><b>越权防护</b>：shopId / userId 全部由服务端按当前登录用户推导，
     * <b>不接受任何请求参数指定店铺或用户</b> —— 否则改一个 id 就能看到别人的域名绑定史。</p>
     *
     * <p><b>只读</b>：不写库、不触发解析检测、不影响审核/部署状态。
     * 按 id 倒序（最新在前）。</p>
     *
     * <p><b>分页（2026-10-31）</b>：商家端页面是"固定高度区域 + 每页 5 条"，
     * 原来一次性返回、前端本地切片，"共 n 条"其实是"已取到的条数"（上限 200/500），
     * 历史多了数字就不准、也翻不到更早记录。现在由服务端分页：入参 page/size（默认 1/5，
     * size 上限 50），返回 {@code list + total + page + size}，前端用 total 算页数。</p>
     *
     * <p>展示字段（oldValue/newValue/changeType/changeTypeText/auditStatusText/deployStatusText）
     * 是该服务的非数据库字段，由历史 remark 文本与关联表补齐，本接口不额外处理。</p>
     *
     * @param page 页码，从 1 开始；为空/非法时按 1
     * @param size 每页条数；为空/非法时按 5，上限 50
     * @return {list, total, page, size}；未登录 401，店铺不存在 404
     */
    @GetMapping("/my-shop/custom-domain/logs")
    @Operation(summary = "商家端分页查询自有域名变更记录（绑定/解绑/更换/协议变更/证书变更）")
    public Result<Map<String, Object>> myCustomDomainLogs(
            @RequestParam(required = false) @Parameter(description = "页码，从 1 开始") Integer page,
            @RequestParam(required = false) @Parameter(description = "每页条数，默认 5，上限 50") Integer size) {
        Long uid = SecurityUserUtil.currentUserIdOrNull();
        if (uid == null) {
            return Result.error(401, "未登录");
        }
        ShopInfo shop = shopInfoMapper.selectOne(new QueryWrapper<ShopInfo>()
                .eq("user_id", uid).last("limit 1"));
        if (shop == null) {
            return Result.error(404, "店铺不存在");
        }
        try {
            // 同时按 userId 与 shopId 过滤：ownerUserId 与店铺一一对应，双重条件可避免脏数据串店
            ShopDomainOperationLogQueryService.PageResult pageResult =
                    shopDomainOperationLogQueryService.page(uid, shop.getId(), page, size);
            Map<String, Object> data = new HashMap<>();
            data.put("list", pageResult.getRows());
            data.put("total", pageResult.getTotal());
            data.put("page", pageResult.getPage());
            data.put("size", pageResult.getSize());
            return Result.success(data);
        } catch (Exception e) {
            // 目标库未执行历史表迁移、或关联查询异常时，不让商家页面整页报错：
            // 前端对该接口失败做了静默降级（只显示"暂无变更记录"），这里仍记录日志便于排查。
            log.error("查询商家自有域名变更记录失败: userId={}, shopId={}, page={}, size={}",
                    uid, shop.getId(), page, size, e);
            return Result.error(500, "查询变更记录失败");
        }
    }

    /**
     * 从审核说明里解析「最后一次检测结论」（甲方第 5 条）。
     * 解析状态无独立列，结论与时间戳由 {@code CustomDomainAuditServiceImpl#buildCheckReason}
     * 以固定格式写入：{@code 【检测结果 yyyy-MM-dd HH:mm:ss】校验通过/校验未通过：…}。
     *
     * @return {@code RESOLVED}（已解析/校验通过）、{@code UNRESOLVED}（未解析/校验未通过）、
     *         {@code UNKNOWN}（从未检测过，或历史文案格式不同）
     */
    private String resolveDnsStatus(String auditReason) {
        String text = auditReason == null ? "" : auditReason.trim();
        if (text.isEmpty()) {
            return "UNKNOWN";
        }
        // 否定判定优先：这些文案只出现在"没有解析到我们服务器"的检测结论里
        // （注意不能拿泛化的 "DNS解析" 当否定条件，否则会把"DNS解析正确，HTTP模式审核通过"误判成未解析）
        if (text.contains("尚未解析") || text.contains("DNS解析不正确") || text.contains("DNS解析失败")
                || text.contains("校验未通过") || text.contains("检测未通过")) {
            return "UNRESOLVED";
        }
        if (text.contains("校验通过") || text.contains("检测通过")
                || text.contains("DNS解析正确") || text.contains("审核通过")) {
            return "RESOLVED";
        }
        return "UNKNOWN";
    }

    /** 从审核说明里解析检测时间戳（格式见 {@link #resolveDnsStatus}）；解析不到返回 null */
    private String resolveCheckTime(String auditReason) {
        String text = auditReason == null ? "" : auditReason;
        java.util.regex.Matcher matcher = java.util.regex.Pattern
                .compile("【检测结果\\s*(\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2})】")
                .matcher(text);
        return matcher.find() ? matcher.group(1) : null;
    }

}
