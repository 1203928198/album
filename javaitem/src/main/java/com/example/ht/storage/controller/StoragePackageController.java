package com.example.ht.storage.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.common.Result;
import com.example.ht.payment.dto.PaymentResponseDTO;
import com.example.ht.payment.dto.VirtualPayResponseDto;
import com.example.ht.payment.entity.PaymentOrder;
import com.example.ht.payment.mapper.PaymentOrderMapper;
import com.example.ht.security.SecurityUserUtil;
import com.example.ht.storage.dto.StoragePackageDTO;
import com.example.ht.storage.dto.UserStoragePurchaseDTO;
import com.example.ht.storage.service.StoragePackageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import java.util.List;

/**
 * 存储套餐购买控制器（用户端）
 */
@RestController
@RequestMapping("/storage/package")
@RequiredArgsConstructor
@Tag(name = "存储套餐购买")
public class StoragePackageController {

    private final StoragePackageService storagePackageService;
    private final PaymentOrderMapper paymentOrderMapper;


    @GetMapping("/list")
    @Operation(summary = "获取可购买的存储套餐列表")
    public Result<List<StoragePackageDTO>> getPackageList() {
        return Result.success(storagePackageService.getAvailablePackages());
    }

    @PostMapping("/purchase")
    @Operation(summary = "微信支付购买存储套餐")
    public Result<PaymentResponseDTO> purchase(
            @RequestParam Long packageId,
            @RequestParam(required = false) String code,
            HttpServletRequest request) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        PaymentResponseDTO response = storagePackageService.purchasePackage(userId, packageId, code, request);
        return Result.success(response);
    }

    @GetMapping("/purchase/list")
    @Operation(summary = "获取用户的存储购买记录列表")
    public Result<List<UserStoragePurchaseDTO>> getPurchaseList() {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        List<UserStoragePurchaseDTO> list = storagePackageService.getUserPurchaseList(userId);
        return Result.success(list);
    }

}
