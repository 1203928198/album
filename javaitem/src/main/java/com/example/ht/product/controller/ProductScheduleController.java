package com.example.ht.product.controller;

import com.example.ht.common.Result;
import com.example.ht.exception.BusinessException;
import com.example.ht.product.entity.ProductSchedule;
import com.example.ht.product.service.ProductScheduleService;
import com.example.ht.security.SecurityUserUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 商家端商品定时上/下架任务查询与取消（50.1-7）
 *
 * <p>定时任务的登记走 POST /product/batch/schedule（ProductBatchManageController）。</p>
 *
 * @author ht
 * @since 2026-09-04
 */
@Slf4j
@RestController
@RequestMapping("/product/schedule")
@RequiredArgsConstructor
@Tag(name = "ProductSchedule", description = "商品定时上下架任务（查询/取消）")
public class ProductScheduleController {

    private final ProductScheduleService productScheduleService;

    @GetMapping("/product/{productId}")
    public Result<List<ProductSchedule>> productSchedules(@org.springframework.web.bind.annotation.PathVariable Long productId) {
        return Result.success(productScheduleService.listByProduct(currentUserId(), productId));
    }

    @GetMapping("/list")
    @Operation(summary = "查询我的定时上下架任务",
            description = "按计划时间倒序；status: 0-待执行 1-执行中 2-已执行 3-已取消，不传查全部")
    public Result<List<ProductSchedule>> list(@RequestParam(value = "status", required = false) Integer status,
                                              @RequestParam(value = "limit", required = false) Integer limit) {
        Long userId = currentUserId();
        return Result.success(200, "查询成功", productScheduleService.listByUser(userId, status, limit));
    }

    @PostMapping("/cancel")
    @Operation(summary = "取消未执行的定时任务", description = "仅能取消自己的待执行任务")
    public Result<Integer> cancel(@RequestBody Map<String, Object> body) {
        Long userId = currentUserId();
        @SuppressWarnings("unchecked")
        List<Object> rawIds = (List<Object>) body.get("scheduleIds");
        if (rawIds == null || rawIds.isEmpty()) {
            throw new BusinessException(400, "scheduleIds 不能为空");
        }
        List<Long> ids = rawIds.stream()
                .filter(o -> o != null)
                .map(o -> Long.valueOf(o.toString()))
                .collect(java.util.stream.Collectors.toList());
        int canceled = productScheduleService.cancel(userId, ids);
        return Result.success(200, "已取消" + canceled + "条定时任务", canceled);
    }

    private Long currentUserId() {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            throw new BusinessException(401, "未登录");
        }
        return userId;
    }
}
