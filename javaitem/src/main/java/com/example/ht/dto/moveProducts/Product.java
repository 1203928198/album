package com.example.ht.dto.moveProducts;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;

import java.util.List;
import java.util.Map;

@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class Product {
    private String id;
    private String title;
    private List<String> imgs;
    private String videoUrl;
    private String price;
    private String detailUrl;
    private Long timeStamp;
    private String time;
    private List<Map<String, Object>> tags;
    private List<Map<String, Object>> skus;
    private String purchasePrice;
    private String salePrice;
    private String wholesalePrice;
    private String bundlePrice;
    private String dropshipPrice;
    private Integer isTop;
    private Integer inventory;
    private String weight;
    private String barcode;
    private String productCode;

    private boolean migrated;
    private String syncTime;

    public Product copy() {
        Product p = new Product();
        p.setId(this.id);
        p.setTitle(this.title);
        p.setImgs(this.imgs != null ? new java.util.ArrayList<>(this.imgs) : null);
        p.setVideoUrl(this.videoUrl);
        p.setPrice(this.price);
        p.setDetailUrl(this.detailUrl);
        p.setTimeStamp(this.timeStamp);
        p.setTime(this.time);
        p.setTags(this.tags != null ? new java.util.ArrayList<>(this.tags) : null);
        p.setSkus(this.skus != null ? new java.util.ArrayList<>(this.skus) : null);
        p.setPurchasePrice(this.purchasePrice);
        p.setSalePrice(this.salePrice);
        p.setWholesalePrice(this.wholesalePrice);
        p.setBundlePrice(this.bundlePrice);
        p.setDropshipPrice(this.dropshipPrice);
        p.setIsTop(this.isTop);
        p.setInventory(this.inventory);
        p.setWeight(this.weight);
        p.setBarcode(this.barcode);
        p.setProductCode(this.productCode);
        p.setMigrated(this.migrated);
        p.setSyncTime(this.syncTime);
        return p;
    }
}
