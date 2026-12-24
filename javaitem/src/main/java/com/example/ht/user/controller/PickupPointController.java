package com.example.ht.user.controller;

import com.example.ht.common.Result;
import com.example.ht.security.SecurityUserUtil;
import com.example.ht.user.entity.PickupPoint;
import com.example.ht.user.service.PickupPointService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@Slf4j
@RestController
@RequiredArgsConstructor
@Tag(name = "提货点管理")
public class PickupPointController {

    private final PickupPointService pickupPointService;

    @GetMapping("/pickup-points")
    @Operation(summary = "获取我的提货点列表")
    public Result<List<PickupPoint>> listPickupPoints() {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        return Result.success(pickupPointService.listByUserId(userId));
    }

    @GetMapping("/pickup-points/{id}")
    @Operation(summary = "获取提货点详情")
    public Result<PickupPoint> getPickupPoint(@PathVariable Long id) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        PickupPoint point = pickupPointService.getByIdAndUser(userId, id);
        return point == null ? Result.error(404, "提货点不存在") : Result.success(point);
    }

    @PostMapping("/pickup-points")
    @Operation(summary = "创建提货点")
    public Result<Long> createPickupPoint(@RequestBody PickupPoint point) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        Long id = pickupPointService.create(userId, point);
        return Result.success(id);
    }

    @PutMapping("/pickup-points/{id}")
    @Operation(summary = "更新提货点")
    public Result<Boolean> updatePickupPoint(@PathVariable Long id, @RequestBody PickupPoint point) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        boolean success = pickupPointService.update(userId, id, point);
        return success ? Result.success(true) : Result.error(404, "提货点不存在");
    }

    @DeleteMapping("/pickup-points/{id}")
    @Operation(summary = "删除提货点")
    public Result<Boolean> deletePickupPoint(@PathVariable Long id) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        boolean success = pickupPointService.delete(userId, id);
        return success ? Result.success(true) : Result.error(404, "提货点不存在");
    }

    @PostMapping("/pickup-points/{id}/default")
    @Operation(summary = "设为默认提货点")
    public Result<Boolean> setDefaultPickupPoint(@PathVariable Long id) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        boolean success = pickupPointService.setDefault(userId, id);
        return success ? Result.success(true) : Result.error(404, "提货点不存在");
    }

    @GetMapping("/public/pickup-points/seller/{sellerId}")
    @Operation(summary = "买家查询店铺提货点列表（公开，无需登录）")
    public Result<List<PickupPoint>> listSellerPickupPoints(@PathVariable Long sellerId) {
        return Result.success(pickupPointService.listByUserId(sellerId));
    }
}