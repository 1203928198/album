package com.example.ht.product.change;

import lombok.Data;

/** A committed change of one shop's product, never a traversal of its downstream shops. */
@Data
public class ProductChangeEvent {
    private String eventId;
    private String version;
    private Long productId;
    private Long shopId;
    private String action;
    private String sourceList;
    private String name;
    private String description;
    private String mainImage;
    private Long mainImageDocId;
}
