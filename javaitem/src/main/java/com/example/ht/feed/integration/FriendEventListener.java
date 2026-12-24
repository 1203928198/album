package com.example.ht.feed.integration;

import com.example.ht.feed.entity.UserDynamic;
import com.example.ht.feed.service.DynamicService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/**
 * 好友关系事件监听器
 * 集成好友关系系统和动态系统
 * 
 * @author ht
 * @since 2025-08-29
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FriendEventListener {

    private final DynamicService dynamicService;

    /**
     * 监听用户关注事件
     * 
     * @param event 关注事件
     */
    @Async
    @EventListener
    public void handleUserFollowEvent(UserFollowEvent event) {
        try {
            log.info("处理用户关注事件：{} 关注了 {}", event.getFollowerId(), event.getFolloweeId());
            
            // 自动发布关注动态
            dynamicService.autoPublishDynamic(
                    event.getFollowerId(),
                    UserDynamic.DYNAMIC_TYPE_NORMAL,
                    event.getFolloweeId(),
                    "关注了新用户"
            );
            
        } catch (Exception e) {
            log.error("处理用户关注事件失败：", e);
        }
    }

    /**
     * 监听商品发布事件
     * 
     * @param event 商品发布事件
     */
    @Async
    @EventListener
    public void handleProductPublishEvent(ProductPublishEvent event) {
        try {
            log.info("处理商品发布事件：用户 {} 发布商品 {}", event.getUserId(), event.getProductId());
            
            // 自动发布商品上架动态
            dynamicService.autoPublishDynamic(
                    event.getUserId(),
                    UserDynamic.DYNAMIC_TYPE_PRODUCT_PUBLISH,
                    event.getProductId(),
                    "发布了新商品"
            );
            
        } catch (Exception e) {
            log.error("处理商品发布事件失败：", e);
        }
    }

    /**
     * 监听商品购买事件
     * 
     * @param event 商品购买事件
     */
    @Async
    @EventListener
    public void handleProductPurchaseEvent(ProductPurchaseEvent event) {
        try {
            log.info("处理商品购买事件：用户 {} 购买商品 {}", event.getUserId(), event.getProductId());
            
            // 自动发布商品购买动态
            dynamicService.autoPublishDynamic(
                    event.getUserId(),
                    UserDynamic.DYNAMIC_TYPE_PRODUCT_PURCHASE,
                    event.getProductId(),
                    "购买了商品"
            );
            
        } catch (Exception e) {
            log.error("处理商品购买事件失败：", e);
        }
    }

    /**
     * 用户关注事件
     */
    public static class UserFollowEvent {
        private final Long followerId;
        private final Long followeeId;
        
        public UserFollowEvent(Long followerId, Long followeeId) {
            this.followerId = followerId;
            this.followeeId = followeeId;
        }
        
        public Long getFollowerId() {
            return followerId;
        }
        
        public Long getFolloweeId() {
            return followeeId;
        }
    }

    /**
     * 商品发布事件
     */
    public static class ProductPublishEvent {
        private final Long userId;
        private final Long productId;
        private final Object extraData;
        
        public ProductPublishEvent(Long userId, Long productId, Object extraData) {
            this.userId = userId;
            this.productId = productId;
            this.extraData = extraData;
        }
        
        public Long getUserId() {
            return userId;
        }
        
        public Long getProductId() {
            return productId;
        }
        
        public Object getExtraData() {
            return extraData;
        }
    }

    /**
     * 商品购买事件
     */
    public static class ProductPurchaseEvent {
        private final Long userId;
        private final Long productId;
        private final Object extraData;
        
        public ProductPurchaseEvent(Long userId, Long productId, Object extraData) {
            this.userId = userId;
            this.productId = productId;
            this.extraData = extraData;
        }
        
        public Long getUserId() {
            return userId;
        }
        
        public Long getProductId() {
            return productId;
        }
        
        public Object getExtraData() {
            return extraData;
        }
    }
}