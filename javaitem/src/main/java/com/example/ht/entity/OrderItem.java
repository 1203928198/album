package com.example.ht.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 订单项
 */
@Data
@TableName("order_item")
public class OrderItem implements Serializable {
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 业务订单号 */
    @TableField("order_no")
    private String orderNo;

    @TableField("product_id")
    private Long productId;

    @TableField("product_name")
    private String productName;

    @TableField("product_image")
    private String productImage;

    @TableField("product_spec")
    private String productSpec;

    /** 商品描述快照 */
    @TableField("product_desc")
    private String productDesc;

    /** 商品原价快照 */
    @TableField("original_price")
    private BigDecimal originalPrice;

    /** 卖家ID */
    @TableField("seller_id")
    private Long sellerId;

    /** 卖家昵称快照 */
    @TableField("seller_nickname")
    private String sellerNickname;

    /** 卖家头像快照 */
    @TableField("seller_avatar")
    private String sellerAvatar;

    @TableField("quantity")
    private Integer quantity;

    @TableField("unit_price")
    private BigDecimal unitPrice;

    @TableField("total_amount")
    private BigDecimal totalAmount;

    @TableField("create_time")
    private LocalDateTime createTime;

    /**
     * 逻辑删除标记：0-未删除，1-已删除
     */
    @TableLogic
    @TableField("deleted")
    private Integer deleted;

}
