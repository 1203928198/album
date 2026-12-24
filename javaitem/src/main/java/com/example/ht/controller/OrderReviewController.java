package com.example.ht.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.example.ht.common.Result;
import com.example.ht.entity.OrderReview;
import com.example.ht.security.SecurityUserUtil;
import com.example.ht.service.order.OrderReviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 订单评价API控制器（用户端）
 *
 * @author ysg
 * @date 2026-02-08
 */
@Slf4j
@RestController
@RequestMapping("/order/review")
@RequiredArgsConstructor
@Tag(name = "OrderReview", description = "订单评价接口")
public class OrderReviewController {

    private final OrderReviewService reviewService;

    /**
     * 提交评价
     */
    @PostMapping("/submit")
    @Operation(summary = "提交评价")
    public Result<Map<String, Object>> submitReview(@RequestBody Map<String, Object> request) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        try {
            String orderNo = (String) request.get("orderNo");
            Long productId = Long.valueOf(request.get("productId").toString());
            Integer rating = request.get("rating") != null ? Integer.valueOf(request.get("rating").toString()) : 5;
            Integer ratingQuality = request.get("ratingQuality") != null ? Integer.valueOf(request.get("ratingQuality").toString()) : null;
            Integer ratingService = request.get("ratingService") != null ? Integer.valueOf(request.get("ratingService").toString()) : null;
            Integer ratingLogistics = request.get("ratingLogistics") != null ? Integer.valueOf(request.get("ratingLogistics").toString()) : null;
            String content = (String) request.get("content");
            String images = request.get("images") != null ? request.get("images").toString() : null;
            Boolean isAnonymous = request.get("isAnonymous") != null && Boolean.parseBoolean(request.get("isAnonymous").toString());

            String reviewNo = reviewService.submitReview(
                userId, orderNo, productId, rating, ratingQuality, ratingService, ratingLogistics,
                content, images, isAnonymous
            );

            Map<String, Object> response = new java.util.HashMap<>();
            response.put("reviewNo", reviewNo);
            response.put("message", "评价提交成功");

            return Result.success(response);

        } catch (Exception e) {
            log.error("提交评价失败 userId={}", userId, e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 追加评价
     */
    @PostMapping("/append")
    @Operation(summary = "追加评价")
    public Result<String> appendReview(@RequestBody Map<String, Object> request) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        try {
            String reviewNo = (String) request.get("reviewNo");
            String appendContent = (String) request.get("appendContent");
            String appendImages = request.get("appendImages") != null ? request.get("appendImages").toString() : null;

            reviewService.appendReview(userId, reviewNo, appendContent, appendImages);

            return Result.success("追加评价成功");

        } catch (Exception e) {
            log.error("追加评价失败 userId={}", userId, e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 商家回复评价
     */
    @PostMapping("/reply")
    @Operation(summary = "商家回复评价")
    public Result<String> replyReview(@RequestBody Map<String, Object> request) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        try {
            String reviewNo = (String) request.get("reviewNo");
            String replyContent = (String) request.get("replyContent");

            reviewService.replyReview(userId, reviewNo, replyContent);

            return Result.success("回复成功");

        } catch (Exception e) {
            log.error("回复评价失败 userId={}", userId, e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 商家回复追加评价
     */
    @PostMapping("/reply-append")
    @Operation(summary = "商家回复追加评价")
    public Result<String> replyAppendReview(@RequestBody Map<String, Object> request) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        try {
            String reviewNo = (String) request.get("reviewNo");
            String appendReply = (String) request.get("appendReply");

            reviewService.replyAppendReview(userId, reviewNo, appendReply);

            return Result.success("回复成功");

        } catch (Exception e) {
            log.error("回复追加评价失败 userId={}", userId, e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 获取评价详情
     */
    @GetMapping("/{reviewNo}")
    @Operation(summary = "获取评价详情")
    public Result<OrderReview> getReviewDetail(@PathVariable String reviewNo) {
        try {
            OrderReview review = reviewService.getReviewDetail(reviewNo);
            if (review == null) {
                return Result.error("评价不存在");
            }
            return Result.success(review);
        } catch (Exception e) {
            log.error("获取评价详情失败 reviewNo={}", reviewNo, e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 获取订单的评价列表
     */
    @GetMapping("/order/{orderNo}")
    @Operation(summary = "获取订单的评价列表")
    public Result<List<OrderReview>> getOrderReviews(@PathVariable String orderNo) {
        try {
            List<OrderReview> reviews = reviewService.getReviewsByOrderNo(orderNo);
            return Result.success(reviews);
        } catch (Exception e) {
            log.error("获取订单评价失败 orderNo={}", orderNo, e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 获取商品的评价列表（分页）
     */
    @GetMapping("/product/{productId}")
    @Operation(summary = "获取商品的评价列表")
    public Result<IPage<OrderReview>> getProductReviews(
            @PathVariable Long productId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        try {
            IPage<OrderReview> reviews = reviewService.getReviewsByProductId(productId, page, size);
            return Result.success(reviews);
        } catch (Exception e) {
            log.error("获取商品评价失败 productId={}", productId, e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 获取店铺的评价列表（分页）
     */
    @GetMapping("/shop/{shopId}")
    @Operation(summary = "获取店铺的评价列表")
    public Result<IPage<OrderReview>> getShopReviews(
            @PathVariable Long shopId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        try {
            IPage<OrderReview> reviews = reviewService.getReviewsByShopId(shopId, page, size);
            return Result.success(reviews);
        } catch (Exception e) {
            log.error("获取店铺评价失败 shopId={}", shopId, e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 获取我的评价列表（分页）
     */
    @GetMapping("/my")
    @Operation(summary = "获取我的评价列表")
    public Result<IPage<OrderReview>> getMyReviews(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        try {
            IPage<OrderReview> reviews = reviewService.getMyReviews(userId, page, size);
            return Result.success(reviews);
        } catch (Exception e) {
            log.error("获取我的评价失败 userId={}", userId, e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 获取卖家收到的评价（分页）
     */
    @GetMapping("/received")
    @Operation(summary = "获取卖家收到的评价")
    public Result<IPage<OrderReview>> getReceivedReviews(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        try {
            IPage<OrderReview> reviews = reviewService.getReceivedReviews(userId, page, size);
            return Result.success(reviews);
        } catch (Exception e) {
            log.error("获取收到的评价失败 userId={}", userId, e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 点赞评价
     */
    @PostMapping("/like/{reviewId}")
    @Operation(summary = "点赞评价")
    public Result<String> likeReview(@PathVariable Long reviewId) {
        try {
            reviewService.likeReview(reviewId);
            return Result.success("点赞成功");
        } catch (Exception e) {
            log.error("点赞评价失败 reviewId={}", reviewId, e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 删除评价（买家自己删除）
     */
    @DeleteMapping("/{reviewNo}")
    @Operation(summary = "删除评价")
    public Result<String> deleteReview(@PathVariable String reviewNo) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        try {
            reviewService.deleteReview(userId, reviewNo);
            return Result.success("删除成功");
        } catch (Exception e) {
            log.error("删除评价失败 reviewNo={}", reviewNo, e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 检查订单是否已评价
     */
    @GetMapping("/check/{orderNo}/{productId}")
    @Operation(summary = "检查订单商品是否已评价")
    public Result<Map<String, Object>> checkReviewStatus(
            @PathVariable String orderNo,
            @PathVariable Long productId) {
        try {
            boolean hasReviewed = reviewService.hasReviewed(orderNo, productId);
            Map<String, Object> result = new java.util.HashMap<>();
            result.put("hasReviewed", hasReviewed);
            return Result.success(result);
        } catch (Exception e) {
            log.error("检查评价状态失败 orderNo={}, productId={}", orderNo, productId, e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 获取商品评价统计
     */
    @GetMapping("/stats/product/{productId}")
    @Operation(summary = "获取商品评价统计")
    public Result<Map<String, Object>> getProductReviewStats(@PathVariable Long productId) {
        try {
            Map<String, Object> stats = reviewService.getProductReviewStats(productId);
            return Result.success(stats);
        } catch (Exception e) {
            log.error("获取商品评价统计失败 productId={}", productId, e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 获取店铺评价统计
     */
    @GetMapping("/stats/shop/{shopId}")
    @Operation(summary = "获取店铺评价统计")
    public Result<Map<String, Object>> getShopReviewStats(@PathVariable Long shopId) {
        try {
            Map<String, Object> stats = reviewService.getShopReviewStats(shopId);
            return Result.success(stats);
        } catch (Exception e) {
            log.error("获取店铺评价统计失败 shopId={}", shopId, e);
            return Result.error(e.getMessage());
        }
    }
}
