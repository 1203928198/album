package com.example.ht.checkout.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.ht.checkout.dto.ShopInfoDTO;
import com.example.ht.checkout.service.CheckoutUserService;
import com.example.ht.common.Result;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;

/**
 * 收银台用户控制器
 * 
 * @author ht
 * @since 2024-01-01
 */
@RestController
@RequestMapping("/checkout/user")
@Tag(name = "收银台", description = "收银台用户相关接口")
@Slf4j
public class CheckoutUserController {

    @Autowired
    private CheckoutUserService checkoutUserService;

    /**
     * 查询商家信息
     * 
     * @param shopUserId 商家用户ID
     * @return 商家信息（包含用户名和头像链接）
     */
    @GetMapping("/shop/{shopUserId}")
    @Operation(summary = "查询商家信息", description = "根据商家用户ID查询用户名和头像链接")
    public Result<ShopInfoDTO> getShopInfo(
            @Parameter(description = "商家用户ID") @PathVariable Long shopUserId) {
        
        log.info("查询商家信息接口调用：shopUserId={}", shopUserId);
        
        ShopInfoDTO shopInfo = checkoutUserService.getShopInfo(shopUserId);
        
        if (shopInfo == null) {
            return Result.error(404, "商家不存在");
        }
        
        return Result.success(shopInfo);
    }

}
