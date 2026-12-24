package com.example.ht.controller;

import com.example.ht.common.Result;
import com.example.ht.entity.RefundOrder;
import com.example.ht.security.SecurityUserUtil;
import com.example.ht.service.order.OrderReturnService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 退货相关API控制器
 * 处理退货退款流程中的物流相关操作
 *
 * @author Claude
 * @date 2026-02-09
 */
@Slf4j
@RestController
@RequestMapping("/order/return")
@RequiredArgsConstructor
@Tag(name = "OrderReturn", description = "退货管理接口")
public class OrderReturnController {

    private final OrderReturnService returnService;

    /**
     * 买家提交退货物流信息
     * 卖家同意退货后，买家寄回商品并填写快递信息
     *
     * @param request 包含 refundNo, expressCompany, expressNo
     * @return 提交结果
     */
    @PostMapping("/shipping")
    @Operation(summary = "买家提交退货物流")
    public Result<Boolean> submitReturnShipping(@RequestBody Map<String, String> request) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        try {
            String refundNo = request.get("refundNo");
            String expressCompany = request.get("expressCompany");
            String expressNo = request.get("expressNo");
            String remark = request.get("remark");

            if (refundNo == null || refundNo.trim().isEmpty()) {
                return Result.error("退款单号不能为空");
            }

            if (expressCompany == null || expressCompany.trim().isEmpty()) {
                return Result.error("快递公司不能为空");
            }

            if (expressNo == null || expressNo.trim().isEmpty()) {
                return Result.error("快递单号不能为空");
            }

            boolean success = returnService.submitReturnShipping(
                refundNo, userId, expressCompany, expressNo, remark);

            return Result.success(success);

        } catch (Exception e) {
            log.error("提交退货物流失败 userId={}", userId, e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 查询退货物流信息
     *
     * @param refundNo 退款单号
     * @return 物流信息
     */
    @GetMapping("/logistics/{refundNo}")
    @Operation(summary = "查询退货物流信息")
    public Result<Map<String, Object>> getReturnLogistics(@PathVariable String refundNo) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        try {
            Map<String, Object> logistics = returnService.getReturnLogistics(refundNo, userId);
            return Result.success(logistics);

        } catch (Exception e) {
            log.error("查询退货物流失败 refundNo={}, userId={}", refundNo, userId, e);
            return Result.error(e.getMessage());
        }
    }

    // 卖家确认收货接口已移至 OrderRefundController#confirmReturn
    // POST /order/refund/seller/confirmReturn

    /**
     * 获取卖家退货地址
     *
     * @param refundNo 退款单号
     * @return 退货地址信息
     */
    @GetMapping("/address/{refundNo}")
    @Operation(summary = "获取卖家退货地址")
    public Result<Map<String, Object>> getSellerReturnAddress(@PathVariable String refundNo) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        try {
            Map<String, Object> address = returnService.getSellerReturnAddress(refundNo, userId);
            return Result.success(address);

        } catch (Exception e) {
            log.error("获取退货地址失败 refundNo={}, userId={}", refundNo, userId, e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 获取退货退款详情
     * 包含退货物流、卖家地址等完整信息
     *
     * @param refundNo 退款单号
     * @return 退货退款详情
     */
    @GetMapping("/detail/{refundNo}")
    @Operation(summary = "获取退货退款详情")
    public Result<Map<String, Object>> getReturnDetail(@PathVariable String refundNo) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        try {
            Map<String, Object> detail = returnService.getReturnDetail(refundNo, userId);
            return Result.success(detail);

        } catch (Exception e) {
            log.error("获取退货详情失败 refundNo={}, userId={}", refundNo, userId, e);
            return Result.error(e.getMessage());
        }
    }
}
