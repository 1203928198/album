package com.example.ht.controller;

import com.example.ht.common.Result;
import com.example.ht.dto.ModifyPackageDTO;
import com.example.ht.dto.SaveShipInfoDTO;
import com.example.ht.dto.SetPackageItemsDTO;
import com.example.ht.dto.ShipPackagesDTO;
import com.example.ht.dto.UpdateLogisticsDTO;
import com.example.ht.security.SecurityUserUtil;
import com.example.ht.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

/**
 * 订单控制器（管理端）
 *
 * @author ht
 * @since 2024-01-01
 */
@Slf4j
@RestController
@RequestMapping("/order")
@RequiredArgsConstructor
@Tag(name = "Order", description = "订单接口")
public class OrderController {

    private final OrderService orderService;

    /**
     * 发货（卖家操作）
     */
    @PostMapping("/ship")
    @Operation(summary = "发货")
    public Result<Boolean> shipOrder(@RequestBody UpdateLogisticsDTO dto) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        boolean success = orderService.shipOrder(userId, dto);
        return success ? Result.success(true) : Result.error("发货失败");
    }

    /**
     * 保存发货信息（不立即发货）
     */
    @PostMapping("/save-ship-info")
    @Operation(summary = "保存发货信息")
    public Result<Boolean> saveShipInfo(@RequestBody SaveShipInfoDTO dto) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        boolean success = orderService.saveShipInfo(userId, dto);
        return success ? Result.success(true) : Result.error("保存发货信息失败");
    }

    /**
     * 发货（多包裹写入）
     */
    @PostMapping("/ship-multi")
    @Operation(summary = "发货-多包裹")
    public Result<Boolean> shipOrderMulti(@RequestBody ShipPackagesDTO body) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        boolean success = orderService.shipOrderWithPackages(userId, body);
        return success ? Result.success(true) : Result.error("发货失败");
    }

    /** 新增包裹 */
    @PostMapping("/package/add")
    @Operation(summary = "新增包裹")
    public Result<Boolean> addPackage(@RequestParam String orderNo, @RequestBody ShipPackagesDTO.PackageDTO body) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) return Result.error(401, "未登录");
        boolean ok = orderService.addPackage(userId, orderNo, body);
        return ok ? Result.success(true) : Result.error("操作失败");
    }

    /** 修改包裹 */
    @PostMapping("/package/update")
    @Operation(summary = "修改包裹")
    public Result<Boolean> updatePackage(@RequestBody ModifyPackageDTO body) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) return Result.error(401, "未登录");
        boolean ok = orderService.updatePackage(userId, body.getPackageId(), body.getLogisticsCompany(), body.getTrackingNo());
        return ok ? Result.success(true) : Result.error("操作失败");
    }

    /** 删除包裹 */
    @PostMapping("/package/delete")
    @Operation(summary = "删除包裹")
    public Result<Boolean> deletePackage(@RequestParam Long packageId) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) return Result.error(401, "未登录");
        boolean ok = orderService.deletePackage(userId, packageId);
        return ok ? Result.success(true) : Result.error("操作失败");
    }

    /** 设置包裹明细 */
    @PostMapping("/package/set-items")
    @Operation(summary = "设置包裹明细")
    public Result<Boolean> setPackageItems(@RequestBody SetPackageItemsDTO body) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) return Result.error(401, "未登录");
        boolean ok = orderService.setPackageItems(userId, body.getPackageId(), body.getItemIds());
        return ok ? Result.success(true) : Result.error("操作失败");
    }

    /**
     * 卖家同意退款
     * @deprecated 请使用 {@link OrderRefundController#sellerAgreeRefund} POST /api/order/refund/seller/agree
     */
    @Deprecated
    @PostMapping("/refund/approve")
    @Operation(summary = "同意退款", deprecated = true)
    public Result<Boolean> approveRefund(@RequestParam String orderNo) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        boolean success = orderService.approveRefund(userId, orderNo);
        return success ? Result.success(true) : Result.error("同意退款失败");
    }

    /**
     * 卖家拒绝退款
     * @deprecated 请使用 {@link OrderRefundController#sellerRejectRefund} POST /api/order/refund/seller/reject
     */
    @Deprecated
    @PostMapping("/refund/reject")
    @Operation(summary = "拒绝退款", deprecated = true)
    public Result<Boolean> rejectRefund(@RequestParam String orderNo, @RequestParam(required = false) String reason) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        boolean success = orderService.rejectRefund(userId, orderNo, reason);
        return success ? Result.success(true) : Result.error("拒绝退款失败");
    }

    /**
     * 更新物流信息
     */
    @PostMapping("/update-logistics")
    @Operation(summary = "更新物流信息")
    public Result<Boolean> updateLogistics(@RequestBody UpdateLogisticsDTO dto) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        boolean success = orderService.updateLogistics(userId, dto);
        return success ? Result.success(true) : Result.error("更新物流信息失败");
    }

    /**
     * 卖家确认收到退货并完成退款
     * @deprecated 请使用 {@link OrderRefundController#confirmReturn} POST /api/order/refund/seller/confirmReturn
     */
    @Deprecated
    @PostMapping("/return/confirm")
    @Operation(summary = "卖家确认收货并退款", deprecated = true)
    public Result<Boolean> sellerConfirmReturn(@RequestParam String orderNo) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        boolean success = orderService.sellerConfirmReturn(userId, orderNo);
        return success ? Result.success(true) : Result.error("确认收货并退款失败");
    }
}