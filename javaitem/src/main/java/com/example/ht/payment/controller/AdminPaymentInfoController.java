package com.example.ht.payment.controller;

import com.example.ht.common.PageResult;
import com.example.ht.common.Result;
import com.example.ht.payment.dto.AdminPaymentInfoDetailDTO;
import com.example.ht.payment.dto.AdminPaymentInfoQueryDTO;
import com.example.ht.payment.dto.AdminPaymentInfoRowDTO;
import com.example.ht.payment.dto.AdminPaymentInfoStatsDTO;
import com.example.ht.payment.service.AdminPaymentInfoService;
import com.example.ht.security.PermissionService;
import com.example.ht.util.AdminPermissionUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理端支付信息查询接口（需求6：支付信息查看-只读，供 admin-panel 页面展示）
 *
 * <p>路径风格说明：与 {@link PaymentAdminController}（/admin/payment，回调运维）职责不同，
 * 且需求给出的三个只读端点与既有 /admin/payment/*（cleanup/dead/ops）无映射冲突空间，
 * 故独立挂载 /admin/payment-info，避免 GET /admin/payment/{id} 与运维语义混淆。
 * 仅管理员可访问：每个端点先做 adminPermissionUtil.checkAdminPermission（requireAdmin）。
 *
 * <p>金额单位统一“元”（payment_order/refund_order 为 decimal(15,2)），只读不写库。
 */
@Slf4j
@RestController
@RequestMapping("/admin/payment-info")
@Tag(name = "AdminPaymentInfo", description = "管理端支付信息查询（需求6，只读）")
public class AdminPaymentInfoController {

    private final AdminPaymentInfoService adminPaymentInfoService;
    private final AdminPermissionUtil adminPermissionUtil;

    @Autowired
    public AdminPaymentInfoController(AdminPaymentInfoService adminPaymentInfoService,
                                      AdminPermissionUtil adminPermissionUtil) {
        this.adminPaymentInfoService = adminPaymentInfoService;
        this.adminPermissionUtil = adminPermissionUtil;
    }

    /**
     * GET /admin/payment-info/list
     * 分页列表（等价 /admin/order/list 的查询风格：GET + 查询对象绑定）
     */
    @GetMapping("/list")
    @Operation(summary = "支付信息分页列表", description = "按订单号/交易号/用户关键字、userId、支付状态、支付渠道、创建时间区间筛选；page/size(keyword,≤100)分页")
    public Result<PageResult<AdminPaymentInfoRowDTO>> page(AdminPaymentInfoQueryDTO query) {
        adminPermissionUtil.checkAdminPermission("payment.info.list", PermissionService.PERM_FINANCE_PAYMENT_INFO);
        log.info("管理端支付信息列表查询: {}", query);
        return Result.success(adminPaymentInfoService.page(query));
    }

    /**
     * GET /admin/payment-info/stats
     * 与列表同筛选条件的汇总（页头卡：总数/成功金额/失败数/退款金额）
     */
    @GetMapping("/stats")
    @Operation(summary = "支付信息汇总", description = "同列表筛选条件的汇总：总数/成功金额/失败数/退款金额（口径见DTO注释）")
    public Result<AdminPaymentInfoStatsDTO> stats(AdminPaymentInfoQueryDTO query) {
        adminPermissionUtil.checkAdminPermission("payment.info.stats", PermissionService.PERM_FINANCE_PAYMENT_INFO);
        return Result.success(adminPaymentInfoService.stats(query));
    }

    /**
     * GET /admin/payment-info/{paymentId}
     * 支付信息详情：payment_order 全字段 + order_info 摘要 + 关联退款记录
     */
    @GetMapping("/{paymentId}")
    @Operation(summary = "支付信息详情", description = "payment_order全字段 + 业务订单摘要(order_info) + 关联退款记录(refund_order)")
    public Result<AdminPaymentInfoDetailDTO> detail(
            @Parameter(description = "支付单ID（payment_order.id）") @PathVariable("paymentId") Long paymentId) {
        adminPermissionUtil.checkAdminPermission("payment.info.detail", PermissionService.PERM_FINANCE_PAYMENT_INFO);
        return Result.success(adminPaymentInfoService.detail(paymentId));
    }
}
