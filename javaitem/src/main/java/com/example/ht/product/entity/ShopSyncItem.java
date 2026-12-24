package com.example.ht.product.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

/** One business synchronization; broker retries keep the same item. */
@Data
@TableName("shop_sync_item")
public class ShopSyncItem {
    @TableId(type = IdType.AUTO) private Long id;
    private Long taskId;
    private String eventKey;
    private String sourceVersion;
    private Long targetProductId;
    private Long ruleId;
    private Long sourceShopId;
    private Long targetShopId;
    private Long sourceProductId;
    private Integer syncType;
    private Long syncLogId;
    private String productName;
    private String description;
    private String mainImage;
    private Long mainImageDocId;
    /** 0 pending, 1 processing, 2 success, 3 failure, 4 awaiting confirmation, 5 no update needed. */
    private Integer status;
    private LocalDateTime createTime;
    private LocalDateTime processTime;
    private LocalDateTime completeTime;
    private String errorMsg;
}
