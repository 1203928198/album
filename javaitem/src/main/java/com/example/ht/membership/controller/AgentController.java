package com.example.ht.membership.controller;

import com.example.ht.common.PageResult;
import com.example.ht.common.Result;
import com.example.ht.membership.dto.*;
import com.example.ht.membership.service.AgentPackageService;
import com.example.ht.membership.service.AgentPurchaseService;
import com.example.ht.membership.service.CardTransferService;
import com.example.ht.payment.dto.PaymentResponseDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotNull;
import java.util.List;
import java.util.Map;

/**
 * 小程序端代理商Controller
 * 提供代理商功能状态查询、套餐购买、卡密管理、批发购买等接口
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Slf4j
@RestController
@RequestMapping("/agent")
@RequiredArgsConstructor
@Tag(name = "代理商管理", description = "小程序端代理商相关接口")
public class AgentController {

    private final AgentPurchaseService agentPurchaseService;
    private final AgentPackageService agentPackageService;
    private final CardTransferService cardTransferService;

    // ==================== 代理商功能状态 ====================

    /**
     * 检查代理商功能状态
     *
     * @return 代理商功能状态
     * @author BlackJack
     * @date 2026-01-12
     */
    @Operation(summary = "检查代理商功能状态", description = "获取代理商功能是否启用及相关信息")
    @GetMapping("/status")
    public Result<AgentStatusVO> getAgentStatus() {
        log.info("查询代理商功能状态");
        AgentStatusVO status = agentPurchaseService.getAgentStatus();
        return Result.success(status);
    }

    // ==================== 代理商套餐 ====================

    /**
     * 获取代理商套餐列表
     *
     * @return 启用状态的代理商套餐列表
     * @author BlackJack
     * @date 2026-01-12
     */
    @Operation(summary = "获取代理商套餐列表", description = "获取所有启用状态的代理商套餐")
    @GetMapping("/packages")
    public Result<List<AgentPackageVO>> getAgentPackages() {
        log.info("查询代理商套餐列表");
        List<AgentPackageVO> packages = agentPackageService.listEnabledAgentPackages();
        return Result.success(packages);
    }

    // ==================== 代理商资格购买 ====================

    /**
     * 购买代理商资格
     *
     * @param agentPackageId 代理商套餐ID
     * @param authentication 认证信息
     * @return 支付响应
     * @author BlackJack
     * @date 2026-01-12
     */
    @Operation(summary = "购买代理商资格", description = "购买代理商套餐并生成支付订单")
    @PostMapping("/purchase")
    public Result<PaymentResponseDTO> purchaseAgentQualification(
            @Parameter(description = "代理商套餐ID") @RequestParam @NotNull Long agentPackageId,
            Authentication authentication) {
        Long userId = Long.valueOf(authentication.getName());
        log.info("用户 {} 购买代理商资格，套餐ID: {}", userId, agentPackageId);
        PaymentResponseDTO response = agentPurchaseService.purchaseAgentQualification(userId, agentPackageId);
        return Result.success(response);
    }

    // ==================== 代理商卡密激活 ====================

    /**
     * 卡密激活代理商资格
     *
     * @param request 包含cardAccount的请求体
     * @param authentication 认证信息
     * @return 激活结果
     * @author BlackJack
     * @date 2026-02-15
     */
    @Operation(summary = "卡密激活代理商资格", description = "通过卡密激活代理商资格")
    @PostMapping("/activate/card")
    public Result<AgentCardActivateResultDTO> activateAgentByCard(
            @RequestBody Map<String, String> request,
            Authentication authentication) {
        Long userId = Long.valueOf(authentication.getName());
        String cardAccount = request.get("cardAccount");
        String packageIdStr = request.get("agentPackageId");
        Long agentPackageId = (packageIdStr != null && !packageIdStr.isEmpty()) ? Long.valueOf(packageIdStr) : null;
        log.info("用户 {} 通过卡密激活代理商资格, 选择套餐ID: {}", userId, agentPackageId);
        AgentCardActivateResultDTO result = agentPurchaseService.activateAgentByCard(userId, cardAccount, agentPackageId);
        return Result.success(result);
    }

    /**
     * 验证代理商卡密（不激活）
     *
     * @param cardAccount 卡号
     * @return 验证结果
     * @author BlackJack
     * @date 2026-02-15
     */
    @Operation(summary = "验证代理商卡密", description = "验证卡密是否有效，不执行激活")
    @GetMapping("/validate/card")
    public Result<String> validateAgentCard(@RequestParam String cardAccount) {
        String error = agentPurchaseService.validateAgentCard(cardAccount);
        if (error != null) {
            return Result.error(400, error);
        }
        return Result.success("验证通过");
    }

    // ==================== 代理商信息 ====================

    /**
     * 获取代理商信息
     *
     * @param authentication 认证信息
     * @return 代理商信息
     * @author BlackJack
     * @date 2026-01-12
     */
    @Operation(summary = "获取代理商信息", description = "获取当前用户的代理商信息")
    @GetMapping("/info")
    public Result<AgentInfoVO> getAgentInfo(Authentication authentication) {
        Long userId = Long.valueOf(authentication.getName());
        log.info("查询用户 {} 的代理商信息", userId);
        AgentInfoVO info = agentPurchaseService.getAgentInfo(userId);
        return Result.success(info);
    }

    // ==================== 代理商卡密管理 ====================


    /**
     * 获取代理商卡密列表
     *
     * @param page 页码
     * @param pageSize 每页数量
     * @param packageId 会员套餐ID（可选）
     * @param status 激活状态（可选）
     * @param authentication 认证信息
     * @return 卡密分页结果
     * @author BlackJack
     * @date 2026-01-12
     */
    @Operation(summary = "获取代理商卡密列表", description = "分页获取代理商的卡密库存")
    @GetMapping("/cards")
    public Result<PageResult<AgentCardVO>> getAgentCards(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") @Min(1) Integer page,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "20") @Min(1) @Max(100) Integer pageSize,
            @Parameter(description = "会员套餐ID") @RequestParam(required = false) Long packageId,
            @Parameter(description = "激活状态：0=未激活，1=已激活") @RequestParam(required = false) Integer status,
            @Parameter(description = "卡密类型：1=会员卡密，2=代理商卡密") @RequestParam(required = false) Integer cardType,
            @Parameter(description = "赠送状态：0=未赠送，1=已赠送，2=锁定中") @RequestParam(required = false) Integer transferStatus,
            Authentication authentication) {
        Long userId = Long.valueOf(authentication.getName());
        log.info("查询用户 {} 的卡密列表，packageId: {}, status: {}, cardType: {}, transferStatus: {}", userId, packageId, status, cardType, transferStatus);
        PageResult<AgentCardVO> result = agentPurchaseService.getAgentCards(userId, packageId, status, cardType, transferStatus, page, pageSize);
        return Result.success(result);
    }

    /**
     * 获取卡密统计
     *
     * @param authentication 认证信息
     * @return 卡密统计列表（按套餐分类）
     * @author BlackJack
     * @date 2026-01-12
     */
    @Operation(summary = "获取卡密统计", description = "获取代理商卡密统计信息（按套餐分类）")
    @GetMapping("/cards/summary")
    public Result<List<CardSummaryVO>> getCardSummary(Authentication authentication) {
        Long userId = Long.valueOf(authentication.getName());
        log.info("查询用户 {} 的卡密统计", userId);
        List<CardSummaryVO> summary = agentPurchaseService.getCardSummary(userId);
        return Result.success(summary);
    }

    /**
     * 获取卡密详情
     *
     * @param id 卡密ID
     * @param authentication 认证信息
     * @return 卡密详情
     * @author BlackJack
     * @date 2026-01-12
     */
    @Operation(summary = "获取卡密详情", description = "获取单个卡密详情（用于复制分发）")
    @GetMapping("/cards/{id}/detail")
    public Result<CardDetailVO> getCardDetail(
            @Parameter(description = "卡密ID") @PathVariable Integer id,
            Authentication authentication) {
        Long userId = Long.valueOf(authentication.getName());
        log.info("查询用户 {} 的卡密详情，cardId: {}", userId, id);
        CardDetailVO detail = agentPurchaseService.getCardDetail(userId, id);
        return Result.success(detail);
    }

    /**
     * 批量获取卡密
     *
     * @param request 批量获取请求
     * @param authentication 认证信息
     * @return 卡号列表
     * @author BlackJack
     * @date 2026-01-12
     */
    @Operation(summary = "批量获取卡密", description = "批量获取卡密账号（用于批量复制）")
    @PostMapping("/cards/batch-copy")
    public Result<List<String>> batchCopyCards(
            @Valid @RequestBody BatchCopyRequest request,
            Authentication authentication) {
        Long userId = Long.valueOf(authentication.getName());
        log.info("用户 {} 批量获取卡密，packageId: {}, count: {}", userId, request.getPackageId(), request.getCount());
        List<String> cardAccounts = agentPurchaseService.batchGetCardAccounts(userId, request.getPackageId(), request.getCount());
        return Result.success(cardAccounts);
    }

    // ==================== 批发购买 ====================

    /**
     * 批发购买卡密
     *
     * @param request 批发购买请求
     * @param authentication 认证信息
     * @return 支付响应
     * @author BlackJack
     * @date 2026-01-12
     */
    @Operation(summary = "批发购买卡密", description = "代理商批发购买卡密并生成支付订单")
    @PostMapping("/wholesale")
    public Result<PaymentResponseDTO> wholesalePurchase(
            @Valid @RequestBody WholesalePurchaseRequest request,
            Authentication authentication) {
        Long userId = Long.valueOf(authentication.getName());
        log.info("用户 {} 批发购买卡密，membershipPackageId: {}, quantity: {}", 
                userId, request.getMembershipPackageId(), request.getQuantity());
        PaymentResponseDTO response = agentPurchaseService.wholesalePurchase(
                userId, request.getMembershipPackageId(), request.getQuantity());
        return Result.success(response);
    }

    /**
     * 计算批发价格
     *
     * @param membershipPackageId 会员套餐ID
     * @param quantity 购买数量
     * @param authentication 认证信息
     * @return 批发价格信息
     * @author BlackJack
     * @date 2026-01-12
     */
    @Operation(summary = "计算批发价格", description = "计算批发购买卡密的价格")
    @GetMapping("/wholesale/price")
    public Result<WholesalePriceVO> calculateWholesalePrice(
            @Parameter(description = "会员套餐ID") @RequestParam @NotNull Long membershipPackageId,
            @Parameter(description = "购买数量") @RequestParam @NotNull @Min(1) Integer quantity,
            Authentication authentication) {
        Long userId = Long.valueOf(authentication.getName());
        log.info("用户 {} 计算批发价格，membershipPackageId: {}, quantity: {}", userId, membershipPackageId, quantity);
        WholesalePriceVO price = agentPurchaseService.calculateWholesalePrice(userId, membershipPackageId, quantity);
        return Result.success(price);
    }

    // ==================== 卡密赠送 ====================

    /**
     * 购买卡密赠送给下级
     * 购买新卡密直接赠送给下级代理商，购买人看不到卡密详情
     *
     * @param dto 赠送购买请求
     * @param code 微信登录code（微信支付时需要）
     * @param authentication 认证信息
     * @param httpRequest HTTP请求
     * @return 赠送结果
     */
    @Operation(summary = "购买卡密赠送给下级", description = "购买新卡密直接赠送给下级代理商，购买人看不到卡密详情")
    @PostMapping("/gift-purchase")
    public Result<TransferResultVO> giftPurchase(
            @Valid @RequestBody GiftPurchaseDTO dto,
            @RequestParam(required = false) String code,
            Authentication authentication,
            javax.servlet.http.HttpServletRequest httpRequest) {
        Long userId = Long.valueOf(authentication.getName());
        log.info("用户 {} 赠送购买卡密，目标: {}, 卡密类型: {}, 套餐: {}, 数量: {}",
                userId, dto.getTargetUserId(), dto.getCardType(), dto.getPackageId(), dto.getQuantity());
        TransferResultVO result = cardTransferService.giftPurchase(userId, dto, code, httpRequest);
        return Result.success(result);
    }

    /**
     * 赠送卡密
     *
     * @param dto 赠送请求
     * @param authentication 认证信息
     * @return 赠送结果
     */
    @Operation(summary = "赠送卡密", description = "代理商向目标用户赠送卡密")
    @PostMapping("/transfer")
    public Result<TransferResultVO> transferCards(
            @Valid @RequestBody TransferCardDTO dto,
            Authentication authentication) {
        Long userId = Long.valueOf(authentication.getName());
        log.info("用户 {} 赠送卡密，目标: {}, 数量: {}", userId, dto.getTargetUserId(), dto.getCardIds().size());
        TransferResultVO result = cardTransferService.transferCards(userId, dto);
        return Result.success(result);
    }

    // ==================== 下级代理商 ====================

    /**
     * 获取下级代理商列表
     *
     * @param page 页码
     * @param pageSize 每页数量
     * @param authentication 认证信息
     * @return 下级代理商分页结果
     */
    @Operation(summary = "获取下级代理商列表", description = "分页获取当前代理商的下级代理商列表")
    @GetMapping("/subordinates")
    public Result<PageResult<SubordinateVO>> getSubordinates(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") @Min(1) Integer page,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "20") @Min(1) @Max(100) Integer pageSize,
            Authentication authentication) {
        Long userId = Long.valueOf(authentication.getName());
        log.info("查询用户 {} 的下级代理商列表", userId);
        PageResult<SubordinateVO> result = cardTransferService.getSubordinates(userId, page, pageSize);
        return Result.success(result);
    }
}
