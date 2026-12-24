package com.example.ht.product.event;


import lombok.Getter;

@Getter
public class ProductUpdatedEvent {
    private final Long productId;
    private final Long updateUserId;

    public ProductUpdatedEvent(Long productId, Long updateUserId) {
        this.productId = productId;
        this.updateUserId = updateUserId;
    }
}
