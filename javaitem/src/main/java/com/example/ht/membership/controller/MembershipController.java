package com.example.ht.membership.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.common.PageResult;
import com.example.ht.common.Result;
import com.example.ht.common.payment.PaymentSuccessDispatcher;
import com.example.ht.doc.entity.SysDoc;
import com.example.ht.doc.service.SysDocService;
import com.example.ht.dto.CurrentMembershipDTO;
import com.example.ht.dto.OrderCreateResponseDTO;
import com.example.ht.entity.OrderInfo;
import com.example.ht.exception.BusinessException;
import com.example.ht.mapper.OrderInfoMapper;
import com.example.ht.membership.dto.*;
import com.example.ht.membership.service.AgentPackageService;
import com.example.ht.membership.service.BenefitCheckService;
import com.example.ht.membership.entity.UserAgent;
import com.example.ht.membership.mapper.UserAgentMapper;
import com.example.ht.membership.service.MembershipService;
import com.example.ht.newdata.entity.AdminPackage;
import com.example.ht.newdata.service.AdminPackageService;
import com.example.ht.payment.dto.PaymentResponseDTO;
import com.example.ht.payment.dto.VirtualPayResponseDto;
import com.example.ht.payment.entity.PaymentOrder;
import com.example.ht.payment.enums.PaymentStatus;
import com.example.ht.payment.mapper.PaymentOrderMapper;
import com.example.ht.payment.service.VirtualPaymentService;
import com.example.ht.security.SecurityUserUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;
import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import java.util.List;

/**
 * 会员管理控制器
 * 
 * @author ht
 * @since 2025-01-15
 * @update BlackJack 2026-01-12 增加权益查询API
 */
@RestController
@RequestMapping("/membership")
@Tag(name = "会员管理", description = "会员相关接口")
@RequiredArgsConstructor
@Slf4j
public class MembershipController {

    private final MembershipService membershipService;
    private final BenefitCheckService benefitCheckService;
    private final AgentPackageService agentPackageService;
    private final AdminPackageService adminPackageService;
    private final SysDocService sysDocService;
    private final UserAgentMapper userAgentMapper;

    @GetMapping("/current")
    @Operation(summary = "获取当前会员信息")
    public Result<CurrentMembershipDTO> getCurrentMembership() {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        try {
            CurrentMembershipDTO membership = membershipService.getCurrentMembership(userId);
            return Result.success(membership);
        } catch (Exception e) {
            log.error("获取当前会员信息失败", e);
            return Result.error(500, "获取会员信息失败");
        }
    }

    /**
     * 获取会员状态
     *
     * @return 会员状态信息
     * @author ht
     * @date 2025-01-15
     * @update BlackJack 2026-01-15 增加currentPackageLevel和currentPackageName字段
     */
    @GetMapping("/status")
    @Operation(summary = "获取会员状态")
    public Result<Object> getMembershipStatus() {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        try {
            // 返回简化的会员状态信息
            CurrentMembershipDTO membership = membershipService.getCurrentMembership(userId);

            // 构建状态响应
            java.util.Map<String, Object> status = new java.util.HashMap<>();
            status.put("isVip", membership.getIsVip());
            status.put("vipExpireTime", membership.getExpireTime());
            status.put("memberLevel", membership.getLevelName());
            status.put("remainingDays", membership.getRemainingDays());
            // 新增字段：当前套餐等级和套餐名称
            status.put("currentPackageId", membership.getPackageId());
            status.put("currentPackageLevel", membership.getLevel());
            status.put("currentPackageName", membership.getPackageName());

            // 新增字段：代理商到期时间（来自 user_agent 表）
            try {
                UserAgent userAgent = userAgentMapper.selectByUserId(userId);
                if (userAgent != null && userAgent.getExpireTime() != null) {
                    status.put("agentExpireTime",
                            userAgent.getExpireTime().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
                }
            } catch (Exception ex) {
                log.warn("查询代理商到期时间失败: userId={}", userId, ex);
            }

            // 新增字段：当前套餐图标URL
            if (membership.getPackageId() != null) {
                try {
                    AdminPackage adminPackage = adminPackageService.getById(membership.getPackageId());
                    if (adminPackage != null && adminPackage.getIconDocId() != null) {
                        SysDoc doc = sysDocService.getById(adminPackage.getIconDocId());
                        String iconUrl = sysDocService.resolveAccessUrl(doc);
                        status.put("currentPackageIconUrl", iconUrl);
                    }
                } catch (Exception ex) {
                    log.warn("解析套餐图标URL失败: packageId={}", membership.getPackageId(), ex);
                }
            }

            return Result.success(status);
        } catch (Exception e) {
            log.error("获取会员状态失败", e);
            return Result.error(500, "获取会员状态失败");
        }
    }

    @Operation(summary = "激活卡密", description = "使用卡密号和密码激活会员")
    @PostMapping("/activate")
    public Result<Void> activateCard(
            @Valid @RequestBody CardActivateDTO activateDTO,
            Authentication authentication) {

        Long userId = Long.valueOf(authentication.getName());
        log.info("用户 {} 激活卡密: {}", userId, activateDTO.getCardNo());

        boolean success = membershipService.activateCard(userId, activateDTO);
        if (success) {
            return Result.success();
        } else {
            return Result.error("激活失败");
        }
    }

    @Deprecated
    @Operation(summary = "获取会员套餐列表", description = "获取所有可用的会员套餐")
    @GetMapping("/plans")
    public Result<List<MembershipPlanDTO>> getMembershipPlans() {
        log.info("获取会员套餐列表");
        List<MembershipPlanDTO> plans = membershipService.getMembershipPlans();
        return Result.success(plans);
    }

    @Deprecated
    @Operation(summary = "根据价格范围查询套餐", description = "根据价格范围筛选会员套餐")
    @GetMapping("/plans/price-range")
    public Result<List<MembershipPlanDTO>> getPlansByPriceRange(
            @Parameter(description = "最小价格") @RequestParam(required = false) Double minPrice,
            @Parameter(description = "最大价格") @RequestParam(required = false) Double maxPrice) {

        log.info("根据价格范围查询套餐: {} - {}", minPrice, maxPrice);
        List<MembershipPlanDTO> plans = membershipService.getPlansByPriceRange(minPrice, maxPrice);
        return Result.success(plans);
    }

    @Deprecated
    @Operation(summary = "获取套餐详情", description = "根据套餐ID获取详细信息")
    @GetMapping("/plans/{packageId}")
    public Result<MembershipPlanDTO> getPlanDetail(
            @Parameter(description = "套餐ID") @PathVariable Long packageId) {

        log.info("获取套餐详情: {}", packageId);
        MembershipPlanDTO plan = membershipService.getPlanDetail(packageId);
        return Result.success(plan);
    }

    @Operation(summary = "购买会员", description = "购买会员卡密")
    @PostMapping("/purchase")
    public Result<PaymentResponseDTO> purchaseMembership(
            @Valid @RequestBody MembershipPurchaseDTO purchaseDTO,
            Authentication authentication, HttpServletRequest httpRequest) {

        Long userId = Long.valueOf(authentication.getName());
        log.info("用户 {} 购买会员套餐 {}", userId, purchaseDTO.getPackageId());

        PaymentResponseDTO paymentResponse = membershipService.purchaseMembership(userId, purchaseDTO, httpRequest);
        return Result.success(paymentResponse);
    }

    @Operation(summary = "获取用户卡密列表", description = "分页获取用户的会员卡密")
    @GetMapping("/cards")
    public Result<PageResult<MembershipCardDTO>> getUserCards(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") @Min(1) Integer page,
            @Parameter(description = "页大小") @RequestParam(defaultValue = "20") @Min(1) @Max(100) Integer size,
            @Parameter(description = "状态筛选") @RequestParam(required = false) Integer status,
            Authentication authentication) {

        Long userId = Long.valueOf(authentication.getName());
        log.info("获取用户 {} 卡密列表，页码: {}, 状态: {}", userId, page, status);

        PageResult<MembershipCardDTO> result = membershipService.getUserCards(userId, page, size, status);
        return Result.success(result);
    }

    @Operation(summary = "获取代理商套餐", description = "获取代理商套餐列表")
    @GetMapping("/agent-plans")
    public Result<List<AgentPlanDTO>> getAgentPlans() {
        log.info("获取代理商套餐列表");
        List<AgentPlanDTO> plans = membershipService.getAgentPlans();
        return Result.success(plans);
    }

    @Operation(summary = "购买代理商套餐", description = "购买代理商套餐")
    @PostMapping("/agent/purchase")
    public Result<PaymentResponseDTO> purchaseAgent(
            @Valid @RequestBody AgentPurchaseDTO purchaseDTO,
            Authentication authentication, HttpServletRequest httpRequest) {

        Long userId = Long.valueOf(authentication.getName());
        log.info("用户 {} 购买代理商套餐", userId);

        PaymentResponseDTO paymentResponse = membershipService.purchaseAgent(userId, purchaseDTO, httpRequest);
        return Result.success(paymentResponse);
    }

    @Operation(summary = "续费会员", description = "续费指定套餐")
    @PostMapping("/renew/{packageId}")
    public Result<PaymentResponseDTO> renewMembership(
            @Parameter(description = "套餐ID") @PathVariable Long packageId,
            Authentication authentication) {

        Long userId = Long.valueOf(authentication.getName());
        log.info("用户 {} 续费会员套餐 {}", userId, packageId);

        PaymentResponseDTO paymentResponse = membershipService.renewMembership(userId, packageId);
        return Result.success(paymentResponse);
    }

    @Operation(summary = "获取即将过期的会员", description = "获取用户即将过期的会员卡（30天内）")
    @GetMapping("/expiring-soon")
    public Result<List<MembershipCardDTO>> getExpiringSoonCards(Authentication authentication) {
        Long userId = Long.valueOf(authentication.getName());
        log.info("获取用户 {} 即将过期的会员卡", userId);

        List<MembershipCardDTO> cards = membershipService.getExpiringSoonCards(userId);
        return Result.success(cards);
    }

    @Operation(summary = "获取用户权益", description = "获取用户当前拥有的会员权益")
    @GetMapping("/benefits")
    public Result<List<String>> getUserBenefits(Authentication authentication) {
        Long userId = Long.valueOf(authentication.getName());
        log.info("获取用户 {} 的权益列表", userId);

        List<String> benefits = membershipService.getUserBenefits(userId);
        return Result.success(benefits);
    }

    @Operation(summary = "检查用户权益", description = "检查用户是否拥有指定权益")
    @GetMapping("/benefits/{benefit}/check")
    public Result<Boolean> checkUserBenefit(
            @Parameter(description = "权益名称") @PathVariable String benefit,
            Authentication authentication) {

        Long userId = Long.valueOf(authentication.getName());
        log.info("检查用户 {} 是否拥有权益: {}", userId, benefit);

        boolean hasBenefit = membershipService.hasUserBenefit(userId, benefit);
        return Result.success(hasBenefit);
    }

    // ==================== 小程序端会员购买 API ====================

    /**
     * 获取会员套餐列表（包含权益）
     * 用于小程序端VIP会员页面展示
     *
     * @return 套餐列表（包含权益信息）
     * @author BlackJack
     * @date 2026-01-12
     */
    @Operation(summary = "获取会员套餐列表（包含权益）", description = "获取所有启用状态的会员套餐，包含权益信息")
    @GetMapping("/packages")
    public Result<List<MembershipPackageVO>> getPackagesWithBenefits() {
        log.info("获取会员套餐列表（包含权益）");
        
        try {
            List<MembershipPackageVO> packages = membershipService.getEnabledPackagesWithBenefits();
            return Result.success(packages);
        } catch (Exception e) {
            log.error("获取会员套餐列表失败", e);
            return Result.error(500, "获取套餐列表失败");
        }
    }

    /**
     * 获取套餐对比数据
     * 用于权益拦截界面展示各套餐权益对比
     *
     * @return 套餐对比数据
     * @author BlackJack
     * @date 2026-01-12
     */
    @Operation(summary = "获取套餐对比数据", description = "获取所有套餐及其权益的对比数据，用于权益拦截界面展示")
    @GetMapping("/packages/compare")
    public Result<PackageCompareVO> getPackageCompare() {
        log.info("获取套餐对比数据");
        
        try {
            PackageCompareVO compareData = membershipService.getPackageCompareData();
            return Result.success(compareData);
        } catch (Exception e) {
            log.error("获取套餐对比数据失败", e);
            return Result.error(500, "获取套餐对比数据失败");
        }
    }

    /**
     * 微信支付购买会员
     * 创建支付订单，返回调起微信支付所需参数
     *
     * @param packageId 套餐ID
     * @param authentication 认证信息
     * @param httpRequest HTTP请求
     * @return 支付响应（包含调起微信支付所需参数）
     * @author BlackJack
     * @date 2026-01-12
     */
    @Operation(summary = "微信支付购买会员", description = "创建支付订单，返回调起微信支付所需参数")
    @PostMapping("/purchase/wechat")
    public Result<PaymentResponseDTO> purchaseMembershipByWechat(
            @Parameter(description = "套餐ID") @RequestParam Long packageId,
            @Parameter(description = "微信登录code，用于获取实时openid") @RequestParam(required = false) String code,
            Authentication authentication,
            HttpServletRequest httpRequest) {

        Long userId = Long.valueOf(authentication.getName());
        log.info("用户 {} 微信支付购买会员套餐 {}", userId, packageId);

        try {
            PaymentResponseDTO paymentResponse = membershipService.purchaseMembershipByWechat(userId, packageId, code, httpRequest);
            return Result.success(paymentResponse);
        } catch (Exception e) {
            log.error("创建会员购买支付订单失败", e);
            return Result.error(500, "创建支付订单失败: " + e.getMessage());
        }
    }

    /**
     * APP端购买会员创建订单
     * 此处不直接调用支付服务，仅创建订单，由前端调用/order/pay及后续流程，和一般商品购买一致
     * @param packageId 套餐ID
     * @param authentication 认证信息
     * @param httpRequest HTTP请求
     * @return 订单参数
     * @author BlackJack
     * @date 2026-01-12
     */
    @Operation(summary = "APP端创建购买会员订单", description = "创建订单，返回创建订单参数")
    @PostMapping("/purchase/app/order/create")
    public Result<OrderCreateResponseDTO> purchaseMembershipByWechat(
            @Parameter(description = "套餐ID") @RequestParam Long packageId,
            Authentication authentication,
            HttpServletRequest httpRequest) {

        Long userId = Long.valueOf(authentication.getName());
        log.info("用户 {} APP平台购买会员套餐 {}", userId, packageId);

        try {
            OrderCreateResponseDTO response = membershipService.createOrder(
                    userId, packageId, httpRequest);
            return Result.success(response);
        } catch (Exception e) {
            log.error("创建会员购买订单失败", e);
            return Result.error(500, "创建订单失败: " + e.getMessage());
        }
    }

    // ==================== 卡密激活 API ====================

    /**
     * 卡密激活会员（小程序端）
     * 只需要卡号，不需要密码
     * 按顺序验证：存在→未使用→未过期→套餐匹配
     *
     * @param activateDTO 激活请求（包含卡号和套餐ID）
     * @param authentication 认证信息
     * @return 激活结果
     * @author BlackJack
     * @date 2026-01-12
     */
    @Operation(summary = "卡密激活会员", description = "使用卡号激活会员，只需要卡号，不需要密码")
    @PostMapping("/activate/card")
    public Result<CardActivateResultDTO> activateCardByAccount(
            @Valid @RequestBody CardActivateDTO activateDTO,
            Authentication authentication) {

        Long userId = Long.valueOf(authentication.getName());
        
        // 优先使用新字段cardAccount，兼容旧字段cardNo
        String cardAccount = activateDTO.getCardAccount();
        if (cardAccount == null || cardAccount.trim().isEmpty()) {
            cardAccount = activateDTO.getCardNo();
        }
        
        Long packageId = activateDTO.getPackageId();
        
        log.info("用户 {} 卡密激活会员: cardAccount={}, packageId={}", userId, cardAccount, packageId);

        try {
            CardActivateResultDTO result = membershipService.activateCardByAccount(userId, cardAccount, packageId);
            return Result.success(result);
        } catch (Exception e) {
            log.error("卡密激活失败: userId={}, cardAccount={}", userId, cardAccount, e);
            return Result.error(400, e.getMessage());
        }
    }

    /**
     * 验证卡密（不激活）
     * 用于前端预校验，返回验证结果
     *
     * @param cardAccount 卡号
     * @param packageId 套餐ID
     * @return 验证结果（success表示验证通过，否则返回错误信息）
     * @author BlackJack
     * @date 2026-01-12
     */
    @Operation(summary = "验证卡密", description = "验证卡密是否有效，不进行激活操作")
    @GetMapping("/validate/card")
    public Result<String> validateCard(
            @Parameter(description = "卡号") @RequestParam String cardAccount,
            @Parameter(description = "套餐ID") @RequestParam Long packageId) {

        log.info("验证卡密: cardAccount={}, packageId={}", cardAccount, packageId);

        try {
            String error = membershipService.validateCard(cardAccount, packageId);
            if (error == null) {
                return Result.success("验证通过");
            } else {
                return Result.error(400, error);
            }
        } catch (Exception e) {
            log.error("验证卡密失败: cardAccount={}", cardAccount, e);
            return Result.error(500, "验证失败: " + e.getMessage());
        }
    }

    // ==================== 权益查询 API ====================

    /**
     * 获取用户权益列表
     * 根据用户会员套餐获取权益列表
     *
     * @param authentication 认证信息
     * @return 用户权益列表
     * @author BlackJack
     * @date 2026-01-12
     */
    @Operation(summary = "获取用户权益列表", description = "获取当前用户拥有的所有权益")
    @GetMapping("/benefits/list")
    public Result<List<UserBenefitVO>> getUserBenefitList(Authentication authentication) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        log.info("获取用户权益列表: userId={}", userId);

        try {
            List<UserBenefitVO> benefits = benefitCheckService.getUserBenefitList(userId);
            return Result.success(benefits);
        } catch (Exception e) {
            log.error("获取用户权益列表失败: userId={}", userId, e);
            return Result.error(500, "获取权益列表失败: " + e.getMessage());
        }
    }

    /**
     * 获取权益详情
     * 包含权益信息和可购买的套餐列表
     *
     * @param benefitId 权益ID
     * @return 权益详情
     * @author BlackJack
     * @date 2026-01-12
     */
    @Operation(summary = "获取权益详情", description = "获取指定权益的详细信息，包含可购买的套餐列表")
    @GetMapping("/benefits/{benefitId}")
    public Result<BenefitDetailVO> getBenefitDetail(
            @Parameter(description = "权益ID") @PathVariable Long benefitId) {

        log.info("获取权益详情: benefitId={}", benefitId);

        try {
            BenefitDetailVO detail = benefitCheckService.getBenefitDetail(benefitId);
            if (detail == null) {
                return Result.error(404, "权益不存在");
            }
            return Result.success(detail);
        } catch (Exception e) {
            log.error("获取权益详情失败: benefitId={}", benefitId, e);
            return Result.error(500, "获取权益详情失败: " + e.getMessage());
        }
    }

    /**
     * 检查用户是否拥有指定权益（通过权益ID）
     *
     * @param benefitId 权益ID
     * @param authentication 认证信息
     * @return 是否拥有该权益
     * @author BlackJack
     * @date 2026-01-12
     */
    @Operation(summary = "检查用户权益（通过ID）", description = "检查当前用户是否拥有指定ID的权益")
    @GetMapping("/benefits/{benefitId}/check")
    public Result<Boolean> checkUserBenefitById(
            @Parameter(description = "权益ID") @PathVariable Long benefitId,
            Authentication authentication) {

        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        log.info("检查用户权益: userId={}, benefitId={}", userId, benefitId);

        try {
            boolean hasBenefit = benefitCheckService.hasUserBenefit(userId, benefitId);
            return Result.success(hasBenefit);
        } catch (Exception e) {
            log.error("检查用户权益失败: userId={}, benefitId={}", userId, benefitId, e);
            return Result.error(500, "检查权益失败: " + e.getMessage());
        }
    }

    /**
     * 根据页面路径检查是否需要VIP权益校验
     * 用于前端自动检查，无需传递固定的benefitCode
     * 后台配置page_paths后，前端自动匹配并检查
     *
     * @param pagePath 页面路径（如：subpages/mine/maincertification/maincertification）
     * @return 页面权益检查结果
     * @author Claude
     * @date 2026-02-12
     */
    @Operation(summary = "根据页面路径检查VIP权益", description = "前端传入当前页面路径，后端自动匹配权益配置并返回是否需要VIP检查")
    @GetMapping("/check-page")
    public Result<PageBenefitCheckResult> checkPageBenefit(
            @Parameter(description = "页面路径") @RequestParam String pagePath) {

        Long userId = SecurityUserUtil.currentUserIdOrNull();
        log.info("检查页面权益: pagePath={}, userId={}", pagePath, userId);

        try {
            PageBenefitCheckResult result = benefitCheckService.checkPageBenefit(pagePath, userId);
            return Result.success(result);
        } catch (Exception e) {
            log.error("检查页面权益失败: pagePath={}", pagePath, e);
            return Result.error(500, "检查页面权益失败: " + e.getMessage());
        }
    }


    /**
     * 根据权益名称检查用户是否拥有该权益
     * 用于前端手动检查指定权益（如点击"相册网址"、"聊天功能"等按钮时）
     *
     * @param benefitName 权益名称（如：相册网址、数据查看、推送动态、聊天功能）
     * @return 权益检查结果
     */
    @Operation(summary = "根据权益名称检查VIP权益", description = "前端传入权益名称，后端检查用户是否拥有该权益")
    @GetMapping("/check-benefit")
    public Result<PageBenefitCheckResult> checkBenefitByName(
            @Parameter(description = "权益名称") @RequestParam String benefitName) {

        Long userId = SecurityUserUtil.currentUserIdOrNull();
        log.info("检查权益(按名称): benefitName={}, userId={}", benefitName, userId);

        try {
            PageBenefitCheckResult result = benefitCheckService.checkBenefitByName(benefitName, userId);
            return Result.success(result);
        } catch (Exception e) {
            log.error("检查权益失败: benefitName={}", benefitName, e);
            return Result.error(500, "检查权益失败: " + e.getMessage());
        }
    }


    /**
     * 微信支付 代理商购买
     * 创建支付订单，返回调起微信支付所需参数
     *
     * @param packageId 套餐ID
     * @param authentication 认证信息
     * @param httpRequest HTTP请求
     * @return 支付响应（包含调起微信支付所需参数）
     * @author BlackJack
     * @date 2026-01-23
     */
    @Operation(summary = "微信支付代理商购买", description = "创建支付订单，返回调起微信支付所需参数")
    @PostMapping("/agent/wechat")
    public Result<PaymentResponseDTO> PurchaseAgentsthroughWeChat(
            @Parameter(description = "套餐ID") @RequestParam Long packageId,
            @Parameter(description = "微信登录code，用于获取实时openid") @RequestParam(required = false) String code,
            Authentication authentication,
            HttpServletRequest httpRequest
    ){
        Long userId = Long.valueOf(authentication.getName());
        log.info("用户 {} 微信支付代理商购买 {}", userId, packageId);
        try {
            PaymentResponseDTO paymentResponse = membershipService.PurchaseAgentsthroughWeChat(userId, packageId, code, httpRequest);
            return Result.success(paymentResponse);
        } catch (BusinessException e) {
            log.warn("创建支付订单业务异常: {}", e.getMessage());
            return Result.error(e.getCode(), e.getMessage());
        } catch (Exception e) {
            log.error("创建会员购买支付订单失败", e);
            return Result.error(500, "创建支付订单失败，请稍后重试");
        }
    }

    /**
     * 获取会员的代理商套餐数据
     *
     * @return 获取会员的代理商套餐数据
     * @author ht
     * @date 2025-01-23
     * @update
     */
    @GetMapping("/agent/dis")
    @Operation(summary = "获取会员的代理商套餐数据")
    public Result<Object> getAgentDis() {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        try {
            //获取用户的套餐列表
            UserAgentDisDTO result = membershipService.getUserAgentDis(userId);
            return Result.success(result);
        } catch (Exception e) {
            log.error("获取会员状态失败", e);
            return Result.error(500, "获取会员状态失败");
        }
    }

    @Operation(summary = "获取代理商卡密列表", description = "分页获取代理商的卡密")
    @GetMapping("/agent/cards")
    public Result<PageResult<AdminCardSecretDTO>> getAgentCards(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") @Min(1) Integer page,
            @Parameter(description = "页大小") @RequestParam(defaultValue = "20") @Min(1) @Max(100) Integer size,
            @Parameter(description = "状态筛选") @RequestParam(required = false) Integer status,
            @Parameter(description = "激活筛选") @RequestParam(required = false) Long is_activated,
            @Parameter(description = "卡密类型筛选") @RequestParam(required = false) Integer cardType,
            Authentication authentication) {

        Long userId = Long.valueOf(authentication.getName());
        log.info("获取用户 {} 卡密列表，页码: {}, 状态: {}, 卡密类型: {}", userId, page, status, cardType);

        PageResult<AdminCardSecretDTO> result = membershipService.getAgentCards(userId, is_activated, page, size, status, cardType);
        return Result.success(result);
    }


    @Operation(summary = "获取代理商套餐列表", description = "获取代理商套餐列表")
    @GetMapping("/agent/packagelist")
    public Result<List<AdminPackage>> getAgentCards() {
        List<AdminPackage> packagelist= membershipService.getPackagelist();
        return Result.success(packagelist);
    }


    /**
     * 微信支付 代理商购买
     * 创建支付订单，返回调起微信支付所需参数
     *
     * @param packageId 套餐ID
     * @param authentication 认证信息
     * @param httpRequest HTTP请求
     * @return 支付响应（包含调起微信支付所需参数）
     * @author BlackJack
     * @date 2026-01-23
     */
    @Operation(summary = "微信支付代理商购买", description = "创建支付订单，返回调起微信支付所需参数")
    @PostMapping("/agent/alonewechat")
    public Result<PaymentResponseDTO> PurchaseAgentsthroughWeChatalone(
            @Parameter(description = "套餐ID") @RequestParam Long packageId,
            @Parameter(description = "数量") @RequestParam(defaultValue = "1")  Integer quantity ,
            @Parameter(description = "微信登录code，用于获取实时openid") @RequestParam(required = false) String code,
            Authentication authentication,
            HttpServletRequest httpRequest
    ){
        Long userId = Long.valueOf(authentication.getName());
        log.info("用户 {} 微信支付单独购买卡密 {}", userId, packageId);
        try {
            PaymentResponseDTO paymentResponse = membershipService.PurchaseAgentsthroughWeChatalone(userId, packageId, quantity, code, httpRequest);
            return Result.success(paymentResponse);
        } catch (Exception e) {
            log.error("创建会员购买支付订单失败", e);
            return Result.error(500, "创建支付订单失败: " + e.getMessage());
        }
    }

    // ==================== 代理商卡密购买 API ====================

    /**
     * 获取代理商套餐列表（用于购买代理商卡密）
     *
     * @return 启用状态的代理商套餐列表
     * @author BlackJack
     * @date 2026-02-15
     */
    @Operation(summary = "获取代理商套餐列表（用于购买代理商卡密）", description = "获取所有启用状态的代理商套餐")
    @GetMapping("/agent/agentpackagelist")
    public Result<List<AgentPackageVO>> getAgentPackageList() {
        log.info("获取代理商套餐列表（用于购买代理商卡密）");
        try {
            List<AgentPackageVO> packages = agentPackageService.listEnabledAgentPackages();
            return Result.success(packages);
        } catch (Exception e) {
            log.error("获取代理商套餐列表失败", e);
            return Result.error(500, "获取代理商套餐列表失败");
        }
    }

    /**
     * 微信支付购买代理商卡密
     * 代理商付费购买代理商卡密（用于分发给下级用户激活代理商资格）
     *
     * @param agentPackageId 代理商套餐ID
     * @param quantity 购买数量
     * @param authentication 认证信息
     * @param httpRequest HTTP请求
     * @return 支付响应
     * @author BlackJack
     * @date 2026-02-15
     */
    @Operation(summary = "微信支付购买代理商卡密", description = "代理商付费购买代理商卡密，用于分发给下级用户激活代理商资格")
    @PostMapping("/agent/alonewechat/agentcard")
    public Result<PaymentResponseDTO> purchaseAgentCardByWechat(
            @Parameter(description = "代理商套餐ID") @RequestParam Long agentPackageId,
            @Parameter(description = "购买数量") @RequestParam(defaultValue = "1") Integer quantity,
            @Parameter(description = "微信登录code，用于获取实时openid") @RequestParam(required = false) String code,
            Authentication authentication,
            HttpServletRequest httpRequest) {
        Long userId = Long.valueOf(authentication.getName());
        log.info("用户 {} 微信支付购买代理商卡密，套餐ID: {}, 数量: {}", userId, agentPackageId, quantity);
        try {
            PaymentResponseDTO paymentResponse = membershipService.purchaseAgentCardByWechat(userId, agentPackageId, quantity, code, httpRequest);
            return Result.success(paymentResponse);
        } catch (BusinessException e) {
            log.warn("购买代理商卡密业务异常: {}", e.getMessage());
            return Result.error(e.getCode(), e.getMessage());
        } catch (Exception e) {
            log.error("购买代理商卡密失败", e);
            return Result.error(500, "创建支付订单失败，请稍后重试");
        }
    }

}