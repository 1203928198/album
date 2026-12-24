package com.example.ht.product.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("shop_sync_log")
public class ShopSyncLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("rule_id")
    private Long ruleId;

    @TableField("sync_type")
    private Integer syncType; // 1-上新同步，2-价格更新，3-下架删除

    @TableField("source_product_id")
    private Long sourceProductId;

    @TableField("new_product_id")
    private Long newProductId;

    @TableField("product_name")
    private String productName;

    @TableField("sync_result")
    private String syncResult; // JSON格式的同步结果

    @TableField("status")
    private Integer status; // 0-待处理，1-处理中，2-成功，3-失败，4-需确认

    @TableField("confirm_status")
    private Integer confirmStatus; // 0-未确认，1-已确认，2-已拒绝

    @TableField("error_msg")
    private String errorMsg;

    @TableField(value = "create_time", fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField("confirm_time")
    private LocalDateTime confirmTime;

    @TableField("complete_time")
    private LocalDateTime completeTime;
}