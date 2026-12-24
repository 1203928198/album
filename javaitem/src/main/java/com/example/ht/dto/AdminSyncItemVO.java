package com.example.ht.dto;

import com.example.ht.product.entity.ShopSyncItem;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AdminSyncItemVO extends ShopSyncItem {
    private String sourceShopName;
    private String targetShopName;
    private String sourceShopAvatarUrl;
    private String targetShopAvatarUrl;
    private Long sourceAvatarDocId;
    private Long targetAvatarDocId;
    private String productLink;
}
