package com.example.ht.shop.controller;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.ht.common.Result;
import com.example.ht.security.SecurityUserUtil;
import com.example.ht.shop.entity.ShopDecorate;
import com.example.ht.shop.service.ShopDecorateService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Tag(name = "ShopDecorate", description = "店铺装修配置接口")
@RestController
@RequestMapping("/shop/decorate")
@RequiredArgsConstructor
public class ShopDecorateController {

    private final ShopDecorateService shopDecorateService;

    @GetMapping("/{shopId}")
    @Operation(summary = "获取店铺装修配置")
    public Result<ShopDecorate> getByShopId(@PathVariable Long shopId) {
        ShopDecorate decorate = shopDecorateService.getByShopId(shopId);
        return Result.success(decorate);
    }

    @PostMapping
    @Operation(summary = "保存或更新店铺装修配置")
    public Result<ShopDecorate> saveOrUpdate(@RequestBody ShopDecorate shopDecorate) {
        Long uid = SecurityUserUtil.currentUserIdOrNull();
        if (uid == null) {
            return Result.error(401, "未登录");
        }
        try {
            shopDecorate.setShopId(uid);
            ShopDecorate result = shopDecorateService.saveOrUpdate(shopDecorate);
            return Result.success(result);
        } catch (Exception e) {
            log.error("保存店铺装修配置失败", e);
            return Result.error(500, "保存失败: " + e.getMessage());
        }
    }
}
