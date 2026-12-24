package com.example.ht.imagesearch.controller;

import com.example.ht.common.Result;
import com.example.ht.imagesearch.dto.SyncBoostGrantDTO;
import com.example.ht.imagesearch.dto.SyncBoostPackageDTO;
import com.example.ht.imagesearch.service.SyncBoostUserService;
import com.example.ht.payment.dto.VirtualPayResponseDto;
import com.example.ht.security.SecurityUserUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;
import java.util.List;

/**
 * 同步加速套餐购买控制器（用户端）
 *
 * <p>套餐列表/我的加速/微信虚拟支付购买，链路参照 storage 模块存储套餐购买。</p>
 */
@Slf4j
@RestController
@RequestMapping("/sync-boost")
@RequiredArgsConstructor
@Tag(name = "同步加速套餐购买", description = "用户端同步加速套餐自助购买")
public class SyncBoostController {

    private final SyncBoostUserService syncBoostUserService;

    /**
     * 获取可购买的同步加速套餐列表（仅启用中，价格已由分转元）
     */
    @GetMapping("/packages")
    @Operation(summary = "获取可购买的同步加速套餐列表")
    public Result<List<SyncBoostPackageDTO>> getPackageList() {
        return Result.success(syncBoostUserService.listEnabledPackages());
    }

    /**
     * 获取当前用户生效中的同步加速权益（无生效权益时返回 data=null）
     */
    @GetMapping("/my")
    @Operation(summary = "获取我的同步加速权益", description = "返回当前用户生效中的加速记录/到期时间/级别/剩余天数")
    public Result<SyncBoostGrantDTO> getMySyncBoost() {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        return Result.success(syncBoostUserService.getActiveGrant(userId));
    }

    /**
     * 微信虚拟支付购买同步加速套餐（小程序端）
     *
     * @param packageId 套餐ID
     * @param code      微信登录凭证（wx.login 的 code，用于计算用户态签名）
     */
    @PostMapping("/purchase")
    @Operation(summary = "微信虚拟支付购买同步加速套餐")
    public Result<VirtualPayResponseDto> purchase(
            @RequestParam Long packageId,
            @RequestParam(required = false) String code,
            HttpServletRequest request) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        try {
            VirtualPayResponseDto response = syncBoostUserService.purchaseByWechatVirtualPay(
                    userId, packageId, code, getClientIp(request));
            return Result.success(response);
        } catch (Exception e) {
            log.error("同步加速套餐购买失败: userId={}, packageId={}", userId, packageId, e);
            return Result.error(500, "购买失败: " + e.getMessage());
        }
    }

    /**
     * 获取客户端IP地址
     */
    private String getClientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.length() == 0 || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("X-Real-IP");
        }
        if (ip == null || ip.length() == 0 || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        // 处理多级代理的情况
        if (ip != null && ip.contains(",")) {
            ip = ip.split(",")[0].trim();
        }
        return ip;
    }
}
