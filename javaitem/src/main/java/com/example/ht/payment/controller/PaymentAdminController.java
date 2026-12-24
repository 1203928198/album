package com.example.ht.payment.controller;

import com.example.ht.common.Result;
import com.example.ht.payment.config.PaymentRetryProperties;
import com.example.ht.payment.entity.PaymentCallback;
import com.example.ht.payment.service.PaymentCallbackIdempotentService;
import com.example.ht.payment.dto.AdminCallbackQueryDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import com.example.ht.security.PermissionService;
import com.example.ht.util.AdminPermissionUtil;

/**
 * 支付管理接口（运维）
 * - 手动重试、手动清理、查看死信
 */
@Slf4j
@RestController
@RequestMapping("/admin/payment")

@Tag(name = "PaymentAdmin", description = "支付管理接口")
public class PaymentAdminController {

    private final @org.springframework.beans.factory.annotation.Qualifier("paymentCallbackIdempotentServiceImpl") PaymentCallbackIdempotentService idempotentService;
    private final PaymentRetryProperties retryProperties;
    private final AdminPermissionUtil adminPermissionUtil;

    @org.springframework.beans.factory.annotation.Autowired
    public PaymentAdminController(
            @org.springframework.beans.factory.annotation.Qualifier("paymentCallbackIdempotentServiceImpl") PaymentCallbackIdempotentService idempotentService,
            PaymentRetryProperties retryProperties,
            AdminPermissionUtil adminPermissionUtil) {
        this.idempotentService = idempotentService;
        this.retryProperties = retryProperties;
        this.adminPermissionUtil = adminPermissionUtil;
    }


    @PostMapping("/cleanup")
    @Operation(summary = "手动清理过期回调记录")
    public Result<Integer> cleanup(@RequestParam(value = "days", required = false) Integer days) {
        adminPermissionUtil.checkAdminPermission("payment.cleanup", PermissionService.PERM_FINANCE_PAYMENT_INFO);
        int d = (days == null || days <= 0) ? retryProperties.getCleanupRetentionDays() : days;
        int n = idempotentService.cleanupExpiredCallbacks(d);
        return Result.success(n);
    }

    @GetMapping("/dead/list")
    @Operation(summary = "查询死信回调记录")
    public Result<List<PaymentCallback>> listDead(@RequestParam(value = "limit", required = false) Integer limit) {
        adminPermissionUtil.checkAdminPermission("payment.dead.list", PermissionService.PERM_FINANCE_PAYMENT_INFO);
        int lim = (limit == null || limit <= 0) ? 50 : limit;
        List<PaymentCallback> all = idempotentService.listDeadCallbacks(lim);
        return Result.success(all);
    }

    @PostMapping("/dead/page")
    @Operation(summary = "分页查询回调记录（支持筛选）")
    public Result<com.example.ht.common.PageResult<PaymentCallback>> page(@RequestBody @javax.validation.Valid AdminCallbackQueryDTO query) {
        adminPermissionUtil.checkAdminPermission("payment.dead.page", PermissionService.PERM_FINANCE_PAYMENT_INFO);
        return Result.success(idempotentService.pageAdmin(query));
    }

    @PostMapping("/ops/retry/{id}")
    @Operation(summary = "运维手动重试一次（仅标记，实际处理由定时任务执行）")
    public Result<Boolean> retryOnce(@PathVariable("id") Long id) {
        adminPermissionUtil.checkAdminPermission("payment.ops.retry", PermissionService.PERM_FINANCE_PAYMENT_INFO);
        return Result.success(idempotentService.retryOnce(id));
    }

    @PostMapping("/ops/dead/{id}")
    @Operation(summary = "运维标记为死信")
    public Result<Boolean> markDead(@PathVariable("id") Long id) {
        adminPermissionUtil.checkAdminPermission("payment.ops.dead", PermissionService.PERM_FINANCE_PAYMENT_INFO);
        return Result.success(idempotentService.markDead(id));
    }

    @PostMapping("/ops/revive/{id}")
    @Operation(summary = "运维恢复为可重试")
    public Result<Boolean> revive(@PathVariable("id") Long id) {
        adminPermissionUtil.checkAdminPermission("payment.ops.revive", PermissionService.PERM_FINANCE_PAYMENT_INFO);
        return Result.success(idempotentService.revive(id));
    }
}

