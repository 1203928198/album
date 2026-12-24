package com.example.ht.controller;

import com.example.ht.common.Result;
import com.example.ht.entity.RefundEvidence;
import com.example.ht.entity.RefundEventLog;
import com.example.ht.entity.RefundOrder;
import com.example.ht.mapper.RefundEvidenceMapper;
import com.example.ht.security.SecurityUserUtil;
import com.example.ht.service.order.OrderRefundService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.Map;

/**
 * 订单退款API控制器
 *
 * @author ysg
 * @date 2025-11-30
 */
@Slf4j
@RestController
@RequestMapping("/order/refund")
@RequiredArgsConstructor
@Tag(name = "OrderRefund", description = "订单退款接口")
public class OrderRefundController {

    private final OrderRefundService refundService;
    private final RefundEvidenceMapper refundEvidenceMapper;

    /**
     * 买家申请退款
     */
    @PostMapping("/apply")
    @Operation(summary = "申请退款")
    public Result<Map<String, Object>> applyRefund(@RequestBody Map<String, Object> request) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        try {
            String orderNo = (String) request.get("orderNo");
            String refundReason = (String) request.get("refundReason");
            BigDecimal refundAmount = new BigDecimal(request.get("refundAmount").toString());
            String evidenceImages = request.get("evidenceImages") != null ?
                                  request.get("evidenceImages").toString() : null;
            String description = (String) request.get("description");
            Integer refundType = request.get("refundType") != null ?
                                  Integer.valueOf(request.get("refundType").toString()) : 1;

            String refundNo = refundService.applyRefund(
                orderNo, userId, refundReason, refundAmount, evidenceImages, description, refundType
            );

            Map<String, Object> response = new java.util.HashMap<>();
            response.put("refundNo", refundNo);
            response.put("message", "退款申请已提交");

            return Result.success(response);

        } catch (Exception e) {
            log.error("申请退款失败 userId={}", userId, e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 卖家处理退款
     */
    @PostMapping("/handle")
    @Operation(summary = "卖家处理退款")
    public Result<Boolean> handleRefund(@RequestBody Map<String, Object> request) {
        Long sellerId = SecurityUserUtil.currentUserIdOrNull();
        if (sellerId == null) {
            return Result.error(401, "未登录");
        }

        try {
            String refundNo = (String) request.get("refundNo");
            String action = (String) request.get("action"); // "agree" 或 "reject"
            String response = (String) request.get("response");

            boolean agree = "agree".equalsIgnoreCase(action);

            boolean success = refundService.handleRefund(refundNo, sellerId, agree, response);

            return Result.success(success);

        } catch (Exception e) {
            log.error("处理退款失败 sellerId={}", sellerId, e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 买家撤销退款
     */
    @PostMapping("/cancel")
    @Operation(summary = "撤销退款")
    public Result<Boolean> cancelRefund(@RequestParam String refundNo) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        try {
            boolean success = refundService.cancelRefund(refundNo, userId);
            return Result.success(success);

        } catch (Exception e) {
            log.error("撤销退款失败 refundNo={}, userId={}", refundNo, userId, e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 买家补充退款凭证
     */
    @PostMapping("/supplement")
    @Operation(summary = "补充退款凭证")
    public Result<Boolean> supplementEvidence(@RequestBody Map<String, Object> request) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        try {
            String refundNo = (String) request.get("refundNo");
            String evidenceImages = request.get("evidenceImages") != null ?
                                  request.get("evidenceImages").toString() : null;
            String description = (String) request.get("description");

            if (refundNo == null || refundNo.trim().isEmpty()) {
                return Result.error("退款单号不能为空");
            }

            if (evidenceImages == null || evidenceImages.trim().isEmpty()) {
                return Result.error("请上传凭证图片");
            }

            boolean success = refundService.supplementEvidence(refundNo, userId, evidenceImages, description);
            return Result.success(success);

        } catch (Exception e) {
            log.error("补充凭证失败 userId={}", userId, e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 卖家补充凭证
     */
    @PostMapping("/seller/supplement")
    @Operation(summary = "卖家补充凭证")
    public Result<Boolean> sellerSupplementEvidence(@RequestBody Map<String, Object> request) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        try {
            String refundNo = (String) request.get("refundNo");
            String evidenceImages = request.get("evidenceImages") != null ?
                                  request.get("evidenceImages").toString() : null;
            String description = (String) request.get("description");

            if (refundNo == null || refundNo.trim().isEmpty()) {
                return Result.error("退款单号不能为空");
            }

            if (evidenceImages == null || evidenceImages.trim().isEmpty()) {
                return Result.error("请上传凭证图片");
            }

            boolean success = refundService.sellerSupplementEvidence(refundNo, userId, evidenceImages, description);
            return Result.success(success);

        } catch (Exception e) {
            log.error("卖家补充凭证失败 userId={}", userId, e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 买家修改退款申请（卖家拒绝后可修改）
     */
    @PostMapping("/modify")
    @Operation(summary = "修改退款申请")
    public Result<Boolean> modifyRefundApplication(@RequestBody Map<String, Object> request) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        try {
            String refundNo = (String) request.get("refundNo");
            String refundReason = (String) request.get("refundReason");
            BigDecimal refundAmount = new BigDecimal(request.get("refundAmount").toString());
            String description = (String) request.get("description");

            boolean success = refundService.modifyRefundApplication(
                refundNo, userId, refundReason, refundAmount, description
            );

            return Result.success(success);

        } catch (Exception e) {
            log.error("修改退款申请失败 userId={}", userId, e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 买家申请平台介入（卖家拒绝后可申请）
     */
    @PostMapping("/intervention")
    @Operation(summary = "申请平台介入")
    public Result<Boolean> applyPlatformIntervention(@RequestBody Map<String, Object> request) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        try {
            String refundNo = (String) request.get("refundNo");
            String reason = (String) request.get("reason");

            if (reason == null || reason.trim().isEmpty()) {
                return Result.error("请填写申请介入原因");
            }

            boolean success = refundService.applyPlatformIntervention(refundNo, userId, reason);

            return Result.success(success);

        } catch (Exception e) {
            log.error("申请平台介入失败 userId={}", userId, e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 查询退款详情
     */
    @GetMapping("/{refundNo}")
    @Operation(summary = "查询退款详情")
    public Result<Map<String, Object>> getRefundDetail(@PathVariable String refundNo) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        try {
            RefundOrder refundOrder = refundService.getRefundDetail(refundNo);

            if (refundOrder == null) {
                return Result.error("退款单不存在");
            }

            // 权限校验
            if (!refundOrder.getUserId().equals(userId) &&
                !refundOrder.getSellerId().equals(userId)) {
                return Result.error(403, "无权查看此退款单");
            }

            // 构建返回数据，包含事件日志
            Map<String, Object> result = buildRefundDetailResult(refundOrder);

            return Result.success(result);

        } catch (Exception e) {
            log.error("查询退款详情失败 refundNo={}", refundNo, e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 根据订单号查询退款详情
     * 用于前端通过 orderNo 跳转到退款详情页
     */
    @GetMapping("/by-order/{orderNo}")
    @Operation(summary = "根据订单号查询退款详情")
    public Result<Map<String, Object>> getRefundByOrderNo(@PathVariable String orderNo) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        try {
            RefundOrder refundOrder = refundService.getRefundByOrderNo(orderNo);

            if (refundOrder == null) {
                return Result.error("该订单没有退款记录");
            }

            // 权限校验
            if (!refundOrder.getUserId().equals(userId) &&
                !refundOrder.getSellerId().equals(userId)) {
                return Result.error(403, "无权查看此退款单");
            }

            // 构建返回数据，包含事件日志
            Map<String, Object> result = buildRefundDetailResult(refundOrder);

            return Result.success(result);

        } catch (Exception e) {
            log.error("根据订单号查询退款详情失败 orderNo={}", orderNo, e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 获取退款列表
     * 分页查询当前用户的退款记录（买家或卖家视角）
     */
    @GetMapping("/list")
    @Operation(summary = "获取退款列表")
    public Result<Map<String, Object>> getRefundList(
            @RequestParam(defaultValue = "buyer") String role,
            @RequestParam(defaultValue = "all") String status,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer pageSize) {

        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        try {
            Map<String, Object> result = refundService.getRefundList(
                userId, role, status, page, pageSize
            );

            return Result.success(result);

        } catch (Exception e) {
            log.error("查询退款列表失败 userId={}, role={}, status={}", userId, role, status, e);
            return Result.error("查询失败: " + e.getMessage());
        }
    }

    // ========== 卖家专用接口 ==========

    /**
     * 卖家获取退款列表
     */
    @GetMapping("/seller/list")
    @Operation(summary = "卖家获取退款列表")
    public Result<Map<String, Object>> getSellerRefundList(
            @RequestParam(defaultValue = "all") String status,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer pageSize) {

        Long sellerId = SecurityUserUtil.currentUserIdOrNull();
        if (sellerId == null) {
            return Result.error(401, "未登录");
        }

        try {
            Map<String, Object> result = refundService.getRefundList(
                sellerId, "seller", status, page, pageSize
            );

            return Result.success(result);

        } catch (Exception e) {
            log.error("卖家查询退款列表失败 sellerId={}, status={}", sellerId, status, e);
            return Result.error("查询失败: " + e.getMessage());
        }
    }

    /**
     * 卖家获取退款详情
     */
    @GetMapping("/seller/{refundNo}")
    @Operation(summary = "卖家获取退款详情")
    public Result<RefundOrder> getSellerRefundDetail(@PathVariable String refundNo) {
        Long sellerId = SecurityUserUtil.currentUserIdOrNull();
        if (sellerId == null) {
            return Result.error(401, "未登录");
        }

        try {
            RefundOrder refundOrder = refundService.getRefundDetail(refundNo);

            if (refundOrder == null) {
                return Result.error("退款单不存在");
            }

            // 权限校验：只有卖家可以查看
            if (!refundOrder.getSellerId().equals(sellerId)) {
                return Result.error(403, "无权查看此退款单");
            }

            return Result.success(refundOrder);

        } catch (Exception e) {
            log.error("卖家查询退款详情失败 refundNo={}, sellerId={}", refundNo, sellerId, e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 卖家主动发起退款（待发货/待收货订单全额退款）
     */
    @PostMapping("/seller/initiate")
    @Operation(summary = "卖家主动退款")
    public Result<Boolean> sellerInitiateRefund(@RequestBody Map<String, Object> request) {
        Long sellerId = SecurityUserUtil.currentUserIdOrNull();
        if (sellerId == null) {
            return Result.error(401, "未登录");
        }
        try {
            String orderNo = request.get("orderNo") != null ? request.get("orderNo").toString() : null;
            String reason = request.get("reason") != null ? request.get("reason").toString() : "卖家主动退款";
            if (orderNo == null || orderNo.trim().isEmpty()) {
                return Result.error("订单号不能为空");
            }
            boolean success = refundService.sellerInitiateRefund(orderNo.trim(), sellerId, reason);
            return Result.success(success);
        } catch (Exception e) {
            log.error("卖家主动退款失败 sellerId={}", sellerId, e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 卖家同意退款
     * 支持 refundNo 或 orderNo 参数
     */
    @PostMapping("/seller/agree")
    @Operation(summary = "卖家同意退款")
    public Result<Boolean> sellerAgreeRefund(@RequestBody Map<String, Object> request) {
        Long sellerId = SecurityUserUtil.currentUserIdOrNull();
        if (sellerId == null) {
            return Result.error(401, "未登录");
        }

        try {
            String refundNo = (String) request.get("refundNo");
            String orderNo = (String) request.get("orderNo");
            String response = (String) request.get("response");

            // 如果没有 refundNo，通过 orderNo 获取
            if (refundNo == null || refundNo.isEmpty()) {
                if (orderNo == null || orderNo.isEmpty()) {
                    return Result.error("请提供退款单号或订单号");
                }
                RefundOrder refundOrder = refundService.getRefundByOrderNo(orderNo);
                if (refundOrder == null) {
                    return Result.error("该订单没有退款申请");
                }
                refundNo = refundOrder.getRefundNo();
            }

            // 卖家可指定实际退款金额（部分退款）
            BigDecimal agreeRefundAmount = null;
            if (request.get("refundAmount") != null) {
                agreeRefundAmount = new BigDecimal(request.get("refundAmount").toString());
            }

            boolean success = refundService.handleRefund(refundNo, sellerId, true, response, null, agreeRefundAmount);

            return Result.success(success);

        } catch (Exception e) {
            log.error("卖家同意退款失败 sellerId={}", sellerId, e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 卖家拒绝退款
     * 支持 refundNo 或 orderNo 参数
     */
    @PostMapping("/seller/reject")
    @Operation(summary = "卖家拒绝退款")
    public Result<Boolean> sellerRejectRefund(@RequestBody Map<String, Object> request) {
        Long sellerId = SecurityUserUtil.currentUserIdOrNull();
        if (sellerId == null) {
            return Result.error(401, "未登录");
        }

        try {
            String refundNo = (String) request.get("refundNo");
            String orderNo = (String) request.get("orderNo");
            String response = (String) request.get("response");
            String evidenceImages = request.get("evidenceImages") != null
                    ? request.get("evidenceImages").toString() : null;

            if (response == null || response.trim().isEmpty()) {
                return Result.error("请填写拒绝原因");
            }

            // 如果没有 refundNo，通过 orderNo 获取
            if (refundNo == null || refundNo.isEmpty()) {
                if (orderNo == null || orderNo.isEmpty()) {
                    return Result.error("请提供退款单号或订单号");
                }
                RefundOrder refundOrder = refundService.getRefundByOrderNo(orderNo);
                if (refundOrder == null) {
                    return Result.error("该订单没有退款申请");
                }
                refundNo = refundOrder.getRefundNo();
            }

            boolean success = refundService.handleRefund(refundNo, sellerId, false, response, evidenceImages);

            return Result.success(success);

        } catch (Exception e) {
            log.error("卖家拒绝退款失败 sellerId={}", sellerId, e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 卖家确认收到退货
     * 用于退货退款流程：买家寄回商品后，卖家确认收货并触发退款
     */
    @PostMapping("/seller/confirmReturn")
    @Operation(summary = "卖家确认收货")
    public Result<Boolean> confirmReturn(@RequestParam String refundNo) {
        Long sellerId = SecurityUserUtil.currentUserIdOrNull();
        if (sellerId == null) {
            return Result.error(401, "未登录");
        }

        try {
            boolean success = refundService.confirmReturn(refundNo, sellerId);
            return Result.success(success);

        } catch (Exception e) {
            log.error("卖家确认收货失败 refundNo={}, sellerId={}", refundNo, sellerId, e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 卖家拒绝收货
     * 退货退款流程：买家寄回商品后，卖家拒绝收货
     * 订单回到"卖家已拒绝"状态，买家可申请平台介入
     */
    @PostMapping("/seller/rejectReturn")
    @Operation(summary = "卖家拒绝收货")
    public Result<Boolean> rejectReturn(@RequestBody Map<String, Object> request) {
        Long sellerId = SecurityUserUtil.currentUserIdOrNull();
        if (sellerId == null) {
            return Result.error(401, "未登录");
        }

        try {
            String refundNo = (String) request.get("refundNo");
            String reason = (String) request.get("reason");
            String evidenceImages = request.get("evidenceImages") != null
                    ? request.get("evidenceImages").toString() : null;

            if (refundNo == null || refundNo.isEmpty()) {
                return Result.error("请提供退款单号");
            }
            if (reason == null || reason.trim().isEmpty()) {
                return Result.error("请填写拒绝原因");
            }

            boolean success = refundService.rejectReturn(
                refundNo, sellerId, reason, evidenceImages);
            return Result.success(success);

        } catch (Exception e) {
            log.error("卖家拒绝收货失败 sellerId={}", sellerId, e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 构建退款详情返回数据（包含事件日志）
     * 将 RefundOrder 所有字段平铺到 Map 中，并附加 eventLogs 数组
     */
    private Map<String, Object> buildRefundDetailResult(RefundOrder refundOrder) {
        Map<String, Object> result = new java.util.LinkedHashMap<>();
        result.put("id", refundOrder.getId());
        result.put("refundNo", refundOrder.getRefundNo());
        result.put("payOrderNo", refundOrder.getPayOrderNo());
        result.put("bizOrderNo", refundOrder.getBizOrderNo());
        result.put("orderId", refundOrder.getOrderId());
        result.put("userId", refundOrder.getUserId());
        result.put("sellerId", refundOrder.getSellerId());
        result.put("refundType", refundOrder.getRefundType());
        result.put("refundAmount", refundOrder.getRefundAmount());
        result.put("refundReason", refundOrder.getRefundReason());
        result.put("evidenceImages", refundOrder.getEvidenceImages());
        result.put("supplementImages", refundOrder.getSupplementImages());
        result.put("supplementDescription", refundOrder.getSupplementDescription());
        result.put("supplementTime", refundOrder.getSupplementTime());
        result.put("description", refundOrder.getDescription());
        result.put("refundStatus", refundOrder.getRefundStatus());
        result.put("thirdRefundNo", refundOrder.getThirdRefundNo());
        result.put("refundTime", refundOrder.getRefundTime());
        result.put("operatorId", refundOrder.getOperatorId());
        result.put("auditTime", refundOrder.getAuditTime());
        result.put("auditRemark", refundOrder.getAuditRemark());
        result.put("sellerResponse", refundOrder.getSellerResponse());
        result.put("sellerResponseTime", refundOrder.getSellerResponseTime());
        result.put("sellerEvidenceImages", refundOrder.getSellerEvidenceImages());
        result.put("returnExpressCompany", refundOrder.getReturnExpressCompany());
        result.put("returnExpressNo", refundOrder.getReturnExpressNo());
        result.put("returnShipTime", refundOrder.getReturnShipTime());
        result.put("returnRemark", refundOrder.getReturnRemark());
        result.put("createTime", refundOrder.getCreateTime());
        result.put("updateTime", refundOrder.getUpdateTime());

        // 查询事件日志
        java.util.List<RefundEventLog> eventLogs = refundService.getEventLogs(refundOrder.getRefundNo());
        result.put("eventLogs", eventLogs);

        // 查询补充凭证记录（买家+卖家，按时间正序）
        java.util.List<RefundEvidence> evidenceList = refundEvidenceMapper.selectByRefundNo(refundOrder.getRefundNo());
        result.put("refundEvidenceList", evidenceList);

        return result;
    }
}
