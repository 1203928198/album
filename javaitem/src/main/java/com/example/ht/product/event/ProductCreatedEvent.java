package com.example.ht.product.event;

import lombok.Getter;

@Getter
public class ProductCreatedEvent {
    private final Long productId;
    private final Long createUserId;

    public ProductCreatedEvent(Long productId, Long createUserId) {
        this.productId = productId;
        this.createUserId = createUserId;
    }
}

