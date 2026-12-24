package com.example.ht.service.order;

import com.example.ht.enums.OrderStatus;
import lombok.extern.slf4j.Slf4j;

import java.util.*;

/**
 * 订单状态流转规则
 * 定义了所有合法的订单状态流转路径
 *
 * @author ysg
 * @date 2025-11-30
 */
@Slf4j
public class OrderStateTransitionRules {

    /**
     * 允许的状态流转映射表
     * Key: 当前状态
     * Value: 可以流转到的目标状态列表
     */
    private static final Map<OrderStatus, List<OrderStatus>> ALLOWED_TRANSITIONS;

    static {
        Map<OrderStatus, List<OrderStatus>> map = new HashMap<>();

        // ========== 基础流程 ==========

        // 待付款 → 待发货(支付成功) / 已取消(主动取消) / 超时取消(支付超时)
        map.put(OrderStatus.PENDING_PAYMENT, Arrays.asList(
                OrderStatus.PENDING_SHIPMENT,
                OrderStatus.CANCELLED,
                OrderStatus.TIMEOUT_CANCELLED
        ));

        // 待发货 → 待收货(发货) / 退款申请中(买家申请退款) / 已取消(特殊情况)
        map.put(OrderStatus.PENDING_SHIPMENT, Arrays.asList(
                OrderStatus.PENDING_RECEIPT,
                OrderStatus.REFUND_REQUESTED,
                OrderStatus.CANCELLED
        ));

        // 待收货 → 已完成(确认收货/自动确认) / 退货申请中(申请退货退款) / 退款申请中(仅退款，如虚假发货)
        map.put(OrderStatus.PENDING_RECEIPT, Arrays.asList(
                OrderStatus.COMPLETED,
                OrderStatus.RETURN_REQUESTED,
                OrderStatus.REFUND_REQUESTED
        ));

        // 已完成 → 退款申请中(售后期内仅退款) / 退货申请中(售后期内退货退款)
        // 支持用户在收货后申请售后
        map.put(OrderStatus.COMPLETED, Arrays.asList(
                OrderStatus.REFUND_REQUESTED,   // 仅退款（售后）
                OrderStatus.RETURN_REQUESTED    // 退货退款（售后）
        ));

        // 已取消、超时取消 → 无后续流转（终态）
        map.put(OrderStatus.CANCELLED, Collections.emptyList());
        map.put(OrderStatus.TIMEOUT_CANCELLED, Collections.emptyList());

        // ========== 仅退款流程 ==========

        // 退款申请中 → 退款中(卖家同意仅退款) / 退货中(卖家同意退货退款，直接进入退货中) / 待发货(撤销恢复) / 待收货(撤销恢复) / 已完成(撤销恢复，已完成订单售后撤销) / 平台介入中(买家不服，发起介入)
        map.put(OrderStatus.REFUND_REQUESTED, Arrays.asList(
                OrderStatus.REFUNDING,
                OrderStatus.RETURNING,
                OrderStatus.PENDING_SHIPMENT,
                OrderStatus.PENDING_RECEIPT,
                OrderStatus.COMPLETED,
                OrderStatus.PLATFORM_INTERVENTION
        ));

        // 退款中 → 已退款(退款成功) / 部分退款(部分退款完成)
        map.put(OrderStatus.REFUNDING, Arrays.asList(
                OrderStatus.REFUNDED,
                OrderStatus.PARTIAL_REFUNDED
        ));

        // 已退款 → 无后续流转（终态）
        map.put(OrderStatus.REFUNDED, Collections.emptyList());

        // 部分退款 → 退款申请中(再次申请仅退款) / 退货申请中(申请退货退款) / 平台介入中(申请客服介入)
        map.put(OrderStatus.PARTIAL_REFUNDED, Arrays.asList(
                OrderStatus.REFUND_REQUESTED,
                OrderStatus.RETURN_REQUESTED,
                OrderStatus.PLATFORM_INTERVENTION
        ));

        // ========== 退货退款流程 ==========

        // 退货申请中 → 退货中(卖家同意) / 待收货(卖家拒绝，恢复原状态) / 平台介入中(买家不服，发起介入)
        map.put(OrderStatus.RETURN_REQUESTED, Arrays.asList(
                OrderStatus.RETURNING,
                OrderStatus.PENDING_RECEIPT,
                OrderStatus.PLATFORM_INTERVENTION
        ));

        // 退货中 → 退货退款中(卖家确认收货) / 退款申请中(卖家拒绝收货) / 平台介入中
        map.put(OrderStatus.RETURNING, Arrays.asList(
                OrderStatus.RETURN_REFUNDING,
                OrderStatus.REFUND_REQUESTED,
                OrderStatus.PLATFORM_INTERVENTION
        ));

        // 退货退款中 → 退货完成(退款成功)
        map.put(OrderStatus.RETURN_REFUNDING, Arrays.asList(
                OrderStatus.RETURN_COMPLETED
        ));

        // 退货完成 → 无后续流转（终态）
        map.put(OrderStatus.RETURN_COMPLETED, Collections.emptyList());

        // ========== 平台介入流程 ==========

        // 平台介入中 → 平台判决中(平台开始判决) / 退款申请中(撤销恢复) / 退货申请中(撤销恢复) / 退货中(撤销恢复)
        map.put(OrderStatus.PLATFORM_INTERVENTION, Arrays.asList(
                OrderStatus.PLATFORM_JUDGING,
                OrderStatus.REFUND_REQUESTED,
                OrderStatus.RETURN_REQUESTED,
                OrderStatus.RETURNING
        ));

        // 平台判决中 → 多种可能结果（根据判决结果）
        // 支持买家(仅退款)：已退款
        // 支持买家(退货退款)：退货中（等待买家退货）
        // 支持卖家：待收货 或 已完成
        // 交易关闭：强制关闭订单
        map.put(OrderStatus.PLATFORM_JUDGING, Arrays.asList(
                OrderStatus.REFUNDED,
                OrderStatus.RETURN_COMPLETED,
                OrderStatus.RETURNING,
                OrderStatus.PENDING_RECEIPT,
                OrderStatus.COMPLETED,
                OrderStatus.CLOSED,
                OrderStatus.PLATFORM_JUDGED
        ));

        // 平台判决完成 → 允许落到退款/关闭/完成等业务终态
        // 判决执行会先写入 PLATFORM_JUDGED 再走退款，必须允许后续流转，否则管理端订单状态空白
        map.put(OrderStatus.PLATFORM_JUDGED, Arrays.asList(
                OrderStatus.REFUNDED,
                OrderStatus.PARTIAL_REFUNDED,
                OrderStatus.RETURNING,
                OrderStatus.PENDING_RECEIPT,
                OrderStatus.COMPLETED,
                OrderStatus.CLOSED
        ));

        // 交易关闭 → 无后续流转（终态）
        map.put(OrderStatus.CLOSED, Collections.emptyList());

        ALLOWED_TRANSITIONS = Collections.unmodifiableMap(map);
    }

    /**
     * 检查状态流转是否合法
     *
     * @param fromStatus 当前状态
     * @param toStatus   目标状态
     * @return true-合法, false-非法
     */
    public static boolean isTransitionAllowed(OrderStatus fromStatus, OrderStatus toStatus) {
        if (fromStatus == null || toStatus == null) {
            log.warn("状态流转检查失败：fromStatus={}, toStatus={}", fromStatus, toStatus);
            return false;
        }

        List<OrderStatus> allowedTargets = ALLOWED_TRANSITIONS.get(fromStatus);
        if (allowedTargets == null) {
            log.warn("未定义的状态流转规则：fromStatus={}", fromStatus);
            return false;
        }

        boolean allowed = allowedTargets.contains(toStatus);

        if (!allowed) {
            log.warn("非法的状态流转：{} → {}", fromStatus.getName(), toStatus.getName());
        }

        return allowed;
    }

    /**
     * 获取指定状态可以流转到的所有目标状态
     *
     * @param currentStatus 当前状态
     * @return 可流转的目标状态列表
     */
    public static List<OrderStatus> getAllowedTargetStatuses(OrderStatus currentStatus) {
        return ALLOWED_TRANSITIONS.getOrDefault(currentStatus, Collections.emptyList());
    }

    /**
     * 判断是否是终态（不可再流转）
     *
     * @param status 订单状态
     * @return true-终态, false-非终态
     */
    public static boolean isFinalStatus(OrderStatus status) {
        List<OrderStatus> allowedTargets = ALLOWED_TRANSITIONS.get(status);
        return allowedTargets == null || allowedTargets.isEmpty();
    }

    /**
     * 获取状态流转的可读描述
     *
     * @param fromStatus 当前状态
     * @param toStatus   目标状态
     * @return 流转描述，如："待付款 → 待发货"
     */
    public static String getTransitionDescription(OrderStatus fromStatus, OrderStatus toStatus) {
        if (fromStatus == null || toStatus == null) {
            return "未知状态流转";
        }
        return String.format("%s → %s", fromStatus.getName(), toStatus.getName());
    }

    /**
     * 打印所有状态流转规则（用于调试）
     */
    public static void printAllTransitionRules() {
        System.out.println("========== 订单状态流转规则 ==========");
        ALLOWED_TRANSITIONS.forEach((from, toList) -> {
            System.out.println(from.getName() + " 可流转到：");
            if (toList.isEmpty()) {
                System.out.println("  （终态，无后续流转）");
            } else {
                toList.forEach(to -> System.out.println("  - " + to.getName()));
            }
            System.out.println();
        });
    }

    // 测试方法
    public static void main(String[] args) {
        // 打印所有规则
        printAllTransitionRules();

        // 测试几个典型场景
        System.out.println("========== 测试场景 ==========");

        // 场景1：正常购物流程
        testTransition(OrderStatus.PENDING_PAYMENT, OrderStatus.PENDING_SHIPMENT, "买家支付");
        testTransition(OrderStatus.PENDING_SHIPMENT, OrderStatus.PENDING_RECEIPT, "卖家发货");
        testTransition(OrderStatus.PENDING_RECEIPT, OrderStatus.COMPLETED, "买家确认收货");

        // 场景2：退款流程
        testTransition(OrderStatus.PENDING_SHIPMENT, OrderStatus.REFUND_REQUESTED, "买家申请退款");
        testTransition(OrderStatus.REFUND_REQUESTED, OrderStatus.REFUNDING, "卖家同意退款");
        testTransition(OrderStatus.REFUNDING, OrderStatus.REFUNDED, "退款成功");

        // 场景3：退货流程
        testTransition(OrderStatus.PENDING_RECEIPT, OrderStatus.RETURN_REQUESTED, "买家申请退货");
        testTransition(OrderStatus.RETURN_REQUESTED, OrderStatus.RETURNING, "卖家同意退货");
        testTransition(OrderStatus.RETURNING, OrderStatus.RETURN_REFUNDING, "卖家确认收货");
        testTransition(OrderStatus.RETURN_REFUNDING, OrderStatus.RETURN_COMPLETED, "退款成功");

        // 场景4：平台介入
        testTransition(OrderStatus.REFUND_REQUESTED, OrderStatus.PLATFORM_INTERVENTION, "买家发起介入");
        testTransition(OrderStatus.PLATFORM_INTERVENTION, OrderStatus.PLATFORM_JUDGING, "平台开始判决");
        testTransition(OrderStatus.PLATFORM_JUDGING, OrderStatus.REFUNDED, "平台判决支持买家");

        // 场景5：非法流转
        testTransition(OrderStatus.COMPLETED, OrderStatus.PENDING_PAYMENT, "非法：已完成回到待付款");
        testTransition(OrderStatus.PENDING_PAYMENT, OrderStatus.COMPLETED, "非法：待付款直接完成");
    }

    private static void testTransition(OrderStatus from, OrderStatus to, String scenario) {
        boolean allowed = isTransitionAllowed(from, to);
        String result = allowed ? "✅ 允许" : "❌ 禁止";
        System.out.println(String.format("%s: %s → %s %s",
                result, from.getName(), to.getName(), scenario));
    }
}
