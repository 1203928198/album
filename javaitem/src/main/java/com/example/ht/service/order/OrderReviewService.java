package com.example.ht.service.order;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.ht.entity.OrderInfo;
import com.example.ht.entity.OrderReview;
import com.example.ht.user.entity.User;
import com.example.ht.enums.OrderStatus;
import com.example.ht.mapper.OrderInfoMapper;
import com.example.ht.mapper.OrderReviewMapper;
import com.example.ht.user.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * 订单评价服务
 *
 * @author ysg
 * @date 2026-02-08
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderReviewService {

    private final OrderReviewMapper reviewMapper;
    private final OrderInfoMapper orderInfoMapper;
    private final UserMapper userMapper;

    /**
     * 提交评价
     *
     * @param userId        用户ID
     * @param orderNo       订单号
     * @param productId     商品ID
     * @param rating        综合评分
     * @param ratingQuality 质量评分
     * @param ratingService 服务评分
     * @param ratingLogistics 物流评分
     * @param content       评价内容
     * @param images        评价图片
     * @param isAnonymous   是否匿名
     * @return 评价编号
     */
    @Transactional(rollbackFor = Exception.class)
    public String submitReview(Long userId, String orderNo, Long productId,
                               Integer rating, Integer ratingQuality, Integer ratingService, Integer ratingLogistics,
                               String content, String images, Boolean isAnonymous) {
        // 1. 查询订单
        OrderInfo order = orderInfoMapper.selectOne(
            new QueryWrapper<OrderInfo>().eq("order_no", orderNo)
        );
        if (order == null) {
            throw new RuntimeException("订单不存在");
        }

        // 2. 验证是否为买家
        if (!order.getUserId().equals(userId)) {
            throw new RuntimeException("只有买家可以评价订单");
        }

        // 3. 验证订单状态（只有已完成的订单才能评价）
        if (order.getOrderStatus() != OrderStatus.COMPLETED.getCode()) {
            throw new RuntimeException("只有已完成的订单才能评价");
        }

        // 4. 检查是否已评价
        int existCount = reviewMapper.checkReviewExists(orderNo, productId);
        if (existCount > 0) {
            throw new RuntimeException("该商品已评价，请勿重复评价");
        }

        // 5. 获取用户信息
        User user = userMapper.selectById(userId);
        String userName = user != null ? user.getNickname() : "用户" + userId;
        String userAvatar = user != null ? user.getAvatarUrl() : null;

        // 6. 创建评价记录
        String reviewNo = generateReviewNo();
        OrderReview review = new OrderReview();
        review.setReviewNo(reviewNo);
        review.setOrderNo(orderNo);
        review.setUserId(userId);
        review.setUserName(isAnonymous ? "匿名用户" : userName);
        review.setUserAvatar(isAnonymous ? null : userAvatar);
        review.setShopId(order.getSellerId()); // 使用sellerId作为shopId
        review.setSellerId(order.getSellerId());
        review.setProductId(productId);
        review.setProductName(order.getProductName());
        review.setProductImage(order.getProductImage());
        review.setProductSpec(order.getProductSpec());
        review.setRating(rating != null ? rating : 5);
        review.setRatingQuality(ratingQuality != null ? ratingQuality : 5);
        review.setRatingService(ratingService != null ? ratingService : 5);
        review.setRatingLogistics(ratingLogistics != null ? ratingLogistics : 5);
        review.setContent(content);
        review.setImages(images);
        review.setIsAnonymous(isAnonymous != null && isAnonymous ? 1 : 0);
        review.setStatus(1); // 正常显示
        review.setIsTop(0);
        review.setLikeCount(0);
        review.setCreateTime(LocalDateTime.now());
        review.setUpdateTime(LocalDateTime.now());

        reviewMapper.insert(review);

        log.info("提交评价成功 orderNo={}, productId={}, reviewNo={}", orderNo, productId, reviewNo);

        return reviewNo;
    }

    /**
     * 追加评价
     */
    @Transactional(rollbackFor = Exception.class)
    public void appendReview(Long userId, String reviewNo, String appendContent, String appendImages) {
        OrderReview review = reviewMapper.selectOne(
            new QueryWrapper<OrderReview>().eq("review_no", reviewNo)
        );
        if (review == null) {
            throw new RuntimeException("评价不存在");
        }

        if (!review.getUserId().equals(userId)) {
            throw new RuntimeException("只能追加自己的评价");
        }

        if (review.getAppendContent() != null) {
            throw new RuntimeException("已追加过评价，不能重复追加");
        }

        review.setAppendContent(appendContent);
        review.setAppendImages(appendImages);
        review.setAppendTime(LocalDateTime.now());
        review.setUpdateTime(LocalDateTime.now());

        reviewMapper.updateById(review);

        log.info("追加评价成功 reviewNo={}", reviewNo);
    }

    /**
     * 商家回复评价
     */
    @Transactional(rollbackFor = Exception.class)
    public void replyReview(Long sellerId, String reviewNo, String replyContent) {
        OrderReview review = reviewMapper.selectOne(
            new QueryWrapper<OrderReview>().eq("review_no", reviewNo)
        );
        if (review == null) {
            throw new RuntimeException("评价不存在");
        }

        if (!review.getSellerId().equals(sellerId)) {
            throw new RuntimeException("只能回复自己店铺的评价");
        }

        if (review.getReplyContent() != null) {
            throw new RuntimeException("已回复过，不能重复回复");
        }

        review.setReplyContent(replyContent);
        review.setReplyTime(LocalDateTime.now());
        review.setUpdateTime(LocalDateTime.now());

        reviewMapper.updateById(review);

        log.info("商家回复评价成功 reviewNo={}", reviewNo);
    }

    /**
     * 商家回复追加评价
     */
    @Transactional(rollbackFor = Exception.class)
    public void replyAppendReview(Long sellerId, String reviewNo, String appendReply) {
        OrderReview review = reviewMapper.selectOne(
            new QueryWrapper<OrderReview>().eq("review_no", reviewNo)
        );
        if (review == null) {
            throw new RuntimeException("评价不存在");
        }

        if (!review.getSellerId().equals(sellerId)) {
            throw new RuntimeException("只能回复自己店铺的评价");
        }

        if (review.getAppendContent() == null) {
            throw new RuntimeException("用户未追加评价");
        }

        if (review.getAppendReply() != null) {
            throw new RuntimeException("已回复过追加评价");
        }

        review.setAppendReply(appendReply);
        review.setAppendReplyTime(LocalDateTime.now());
        review.setUpdateTime(LocalDateTime.now());

        reviewMapper.updateById(review);

        log.info("商家回复追加评价成功 reviewNo={}", reviewNo);
    }

    /**
     * 获取评价详情
     */
    public OrderReview getReviewDetail(String reviewNo) {
        return reviewMapper.selectOne(
            new QueryWrapper<OrderReview>().eq("review_no", reviewNo)
        );
    }

    /**
     * 获取订单的评价列表
     */
    public List<OrderReview> getReviewsByOrderNo(String orderNo) {
        return reviewMapper.selectByOrderNo(orderNo);
    }

    /**
     * 获取商品的评价列表（分页）
     */
    public IPage<OrderReview> getReviewsByProductId(Long productId, int page, int size) {
        Page<OrderReview> pageParam = new Page<>(page, size);
        return reviewMapper.selectByProductIdPage(pageParam, productId);
    }

    /**
     * 获取店铺的评价列表（分页）
     */
    public IPage<OrderReview> getReviewsByShopId(Long shopId, int page, int size) {
        Page<OrderReview> pageParam = new Page<>(page, size);
        return reviewMapper.selectByShopIdPage(pageParam, shopId);
    }

    /**
     * 获取我的评价列表（分页）
     */
    public IPage<OrderReview> getMyReviews(Long userId, int page, int size) {
        Page<OrderReview> pageParam = new Page<>(page, size);
        return reviewMapper.selectByUserIdPage(pageParam, userId);
    }

    /**
     * 获取卖家收到的评价（分页）
     */
    public IPage<OrderReview> getReceivedReviews(Long sellerId, int page, int size) {
        Page<OrderReview> pageParam = new Page<>(page, size);
        return reviewMapper.selectBySellerIdPage(pageParam, sellerId);
    }

    /**
     * 点赞评价
     */
    public void likeReview(Long reviewId) {
        reviewMapper.incrementLikeCount(reviewId);
    }

    /**
     * 删除评价（买家自己删除）
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteReview(Long userId, String reviewNo) {
        OrderReview review = reviewMapper.selectOne(
            new QueryWrapper<OrderReview>().eq("review_no", reviewNo)
        );
        if (review == null) {
            throw new RuntimeException("评价不存在");
        }

        if (!review.getUserId().equals(userId)) {
            throw new RuntimeException("只能删除自己的评价");
        }

        review.setStatus(0); // 标记为删除
        review.setUpdateTime(LocalDateTime.now());
        reviewMapper.updateById(review);

        log.info("删除评价成功 reviewNo={}", reviewNo);
    }

    /**
     * 管理员审核/删除评价
     */
    @Transactional(rollbackFor = Exception.class)
    public void adminUpdateReviewStatus(Long reviewId, Integer status) {
        OrderReview review = reviewMapper.selectById(reviewId);
        if (review == null) {
            throw new RuntimeException("评价不存在");
        }

        review.setStatus(status);
        review.setUpdateTime(LocalDateTime.now());
        reviewMapper.updateById(review);

        log.info("管理员更新评价状态 reviewId={}, status={}", reviewId, status);
    }

    /**
     * 管理员置顶/取消置顶评价
     */
    @Transactional(rollbackFor = Exception.class)
    public void adminToggleTop(Long reviewId, Integer isTop) {
        OrderReview review = reviewMapper.selectById(reviewId);
        if (review == null) {
            throw new RuntimeException("评价不存在");
        }

        review.setIsTop(isTop);
        review.setUpdateTime(LocalDateTime.now());
        reviewMapper.updateById(review);

        log.info("管理员设置评价置顶 reviewId={}, isTop={}", reviewId, isTop);
    }

    /**
     * 获取商品评价统计
     */
    public java.util.Map<String, Object> getProductReviewStats(Long productId) {
        java.util.Map<String, Object> stats = new java.util.HashMap<>();
        stats.put("totalCount", reviewMapper.countByProductId(productId));
        stats.put("avgRating", reviewMapper.avgRatingByProductId(productId));
        return stats;
    }

    /**
     * 获取店铺评价统计
     */
    public java.util.Map<String, Object> getShopReviewStats(Long shopId) {
        java.util.Map<String, Object> stats = new java.util.HashMap<>();
        stats.put("totalCount", reviewMapper.countByShopId(shopId));
        stats.put("avgRating", reviewMapper.avgRatingByShopId(shopId));
        return stats;
    }

    /**
     * 检查订单商品是否已评价
     */
    public boolean hasReviewed(String orderNo, Long productId) {
        return reviewMapper.checkReviewExists(orderNo, productId) > 0;
    }

    /**
     * 生成评价编号
     */
    private String generateReviewNo() {
        return "REV" + System.currentTimeMillis() + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
    }
}
