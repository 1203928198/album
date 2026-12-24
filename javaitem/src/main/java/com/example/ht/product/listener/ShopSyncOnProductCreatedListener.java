package com.example.ht.product.listener;

import com.example.ht.product.event.ProductCreatedEvent;
import com.example.ht.product.service.ShopSyncService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
@RequiredArgsConstructor
public class ShopSyncOnProductCreatedListener {
    private final ShopSyncService shopSyncService;

    @Async("taskExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onProductCreated(ProductCreatedEvent event) {
        if (event == null || event.getProductId() == null || event.getCreateUserId() == null) {
            return;
        }
        try {
            shopSyncService.triggerNewProductSyncOnProductCreated(event.getCreateUserId(), event.getProductId());
        } catch (Exception e) {
            log.error("[自动转存-事件触发] 处理失败 - sourceShopId={}, productId={}", event.getCreateUserId(), event.getProductId(), e);
        }
    }
}
