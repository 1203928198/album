package com.example.ht.admin.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.ht.common.Result;
import com.example.ht.entity.OrderReview;
import com.example.ht.mapper.OrderReviewMapper;
import com.example.ht.service.order.OrderReviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 评价管理API控制器（管理后台）
 *
 * @author ysg
 * @date 2026-02-08
 */
@Slf4j
@RestController
@RequestMapping("/admin/review")
@RequiredArgsConstructor
@Tag(name = "AdminReview", description = "管理后台评价管理接口")
public class AdminReviewController {

    private final OrderReviewService reviewService;
    private final OrderReviewMapper reviewMapper;

    /**
     * 分页查询评价列表
     */
    @GetMapping("/list")
    @Operation(summary = "分页查询评价列表")
    public Result<IPage<OrderReview>> getReviewList(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String orderNo,
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false) Long shopId,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) Integer rating,
            @RequestParam(required = false) String keyword) {
        try {
            QueryWrapper<OrderReview> queryWrapper = new QueryWrapper<>();

            if (orderNo != null && !orderNo.isEmpty()) {
                queryWrapper.eq("order_no", orderNo);
            }
            if (productId != null) {
                queryWrapper.eq("product_id", productId);
            }
            if (shopId != null) {
                queryWrapper.eq("shop_id", shopId);
            }
            if (status != null) {
                queryWrapper.eq("status", status);
            }
            if (rating != null) {
                queryWrapper.eq("rating", rating);
            }
            if (keyword != null && !keyword.isEmpty()) {
                queryWrapper.and(w -> w.like("content", keyword)
                    .or().like("product_name", keyword)
                    .or().like("user_name", keyword));
            }

            queryWrapper.orderByDesc("create_time");

            Page<OrderReview> pageParam = new Page<>(page, size);
            IPage<OrderReview> reviews = reviewMapper.selectPage(pageParam, queryWrapper);

            return Result.success(reviews);

        } catch (Exception e) {
            log.error("获取评价列表失败", e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 获取评价详情
     */
    @GetMapping("/{id}")
    @Operation(summary = "获取评价详情")
    public Result<OrderReview> getReviewDetail(@PathVariable Long id) {
        try {
            OrderReview review = reviewMapper.selectById(id);
            if (review == null) {
                return Result.error("评价不存在");
            }
            return Result.success(review);
        } catch (Exception e) {
            log.error("获取评价详情失败 id={}", id, e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 更新评价状态（审核/隐藏/恢复）
     */
    @PutMapping("/{id}/status")
    @Operation(summary = "更新评价状态")
    public Result<String> updateReviewStatus(
            @PathVariable Long id,
            @RequestBody Map<String, Object> request) {
        try {
            Integer status = Integer.valueOf(request.get("status").toString());
            reviewService.adminUpdateReviewStatus(id, status);
            return Result.success("操作成功");
        } catch (Exception e) {
            log.error("更新评价状态失败 id={}", id, e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 置顶/取消置顶评价
     */
    @PutMapping("/{id}/top")
    @Operation(summary = "置顶/取消置顶评价")
    public Result<String> toggleReviewTop(
            @PathVariable Long id,
            @RequestBody Map<String, Object> request) {
        try {
            Integer isTop = Integer.valueOf(request.get("isTop").toString());
            reviewService.adminToggleTop(id, isTop);
            return Result.success("操作成功");
        } catch (Exception e) {
            log.error("设置评价置顶失败 id={}", id, e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 删除评价（设置为隐藏状态）
     */
    @DeleteMapping("/{id}")
    @Operation(summary = "删除评价")
    public Result<String> deleteReview(@PathVariable Long id) {
        try {
            reviewService.adminUpdateReviewStatus(id, 0);
            return Result.success("删除成功");
        } catch (Exception e) {
            log.error("删除评价失败 id={}", id, e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 批量删除评价
     */
    @DeleteMapping("/batch")
    @Operation(summary = "批量删除评价")
    public Result<String> batchDeleteReviews(@RequestBody Map<String, Object> request) {
        try {
            @SuppressWarnings("unchecked")
            java.util.List<Long> ids = (java.util.List<Long>) request.get("ids");
            if (ids == null || ids.isEmpty()) {
                return Result.error("请选择要删除的评价");
            }

            for (Long id : ids) {
                reviewService.adminUpdateReviewStatus(id, 0);
            }

            return Result.success("批量删除成功");
        } catch (Exception e) {
            log.error("批量删除评价失败", e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 获取评价统计
     */
    @GetMapping("/statistics")
    @Operation(summary = "获取评价统计")
    public Result<Map<String, Object>> getReviewStatistics() {
        try {
            Map<String, Object> stats = new java.util.HashMap<>();

            // 总评价数
            long totalCount = reviewMapper.selectCount(new QueryWrapper<>());
            stats.put("totalCount", totalCount);

            // 正常评价数
            long normalCount = reviewMapper.selectCount(new QueryWrapper<OrderReview>().eq("status", 1));
            stats.put("normalCount", normalCount);

            // 待审核评价数
            long pendingCount = reviewMapper.selectCount(new QueryWrapper<OrderReview>().eq("status", 2));
            stats.put("pendingCount", pendingCount);

            // 已隐藏评价数
            long hiddenCount = reviewMapper.selectCount(new QueryWrapper<OrderReview>().eq("status", 0));
            stats.put("hiddenCount", hiddenCount);

            // 好评数(4-5星)
            long goodCount = reviewMapper.selectCount(new QueryWrapper<OrderReview>().ge("rating", 4).eq("status", 1));
            stats.put("goodCount", goodCount);

            // 中评数(3星)
            long mediumCount = reviewMapper.selectCount(new QueryWrapper<OrderReview>().eq("rating", 3).eq("status", 1));
            stats.put("mediumCount", mediumCount);

            // 差评数(1-2星)
            long badCount = reviewMapper.selectCount(new QueryWrapper<OrderReview>().le("rating", 2).eq("status", 1));
            stats.put("badCount", badCount);

            // 好评率
            if (normalCount > 0) {
                double goodRate = (double) goodCount / normalCount * 100;
                stats.put("goodRate", String.format("%.1f", goodRate));
            } else {
                stats.put("goodRate", "0.0");
            }

            return Result.success(stats);

        } catch (Exception e) {
            log.error("获取评价统计失败", e);
            return Result.error(e.getMessage());
        }
    }
}
