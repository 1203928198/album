package com.example.ht.product.search;

import lombok.Data;

/** MySQL association row used to expand a canonical embedding into products. */
@Data
public class ImageSearchFactCandidate {
    private Long embeddingId;
    private Long indexId;
    private Long productId;
    private Long ownerUserId;
    private Long docId;
    private Integer role;
    private Integer docDeleted;
    private Integer syncStatus;
}
