package com.example.ht.product.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 商品解析结果实体
 *
 * @author ysg
 * @date 2025-11-30
 */
@Data
@TableName("product_parse_result")
public class ProductParseResult {

    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 任务ID
     */
    @TableField("task_id")
    private Long taskId;

    /**
     * 来源URL
     */
    @TableField("source_url")
    private String sourceUrl;

    /**
     * 商品标题
     */
    @TableField("product_title")
    private String productTitle;

    /**
     * 商品描述
     */
    @TableField("product_desc")
    private String productDesc;

    /**
     * 原价
     */
    @TableField("original_price")
    private BigDecimal originalPrice;

    /**
     * 最终价格（应用策略后）
     */
    @TableField("final_price")
    private BigDecimal finalPrice;

    /**
     * 主图URL
     */
    @TableField("main_image")
    private String mainImage;

    /**
     * 详情图URL列表（JSON）
     */
    @TableField("detail_images")
    private String detailImages;

    /**
     * 规格数据（JSON）
     */
    @TableField("specs")
    private String specs;

    /**
     * 库存
     */
    @TableField("stock")
    private Integer stock;

    /**
     * 解析状态: 0-待解析, 1-解析中, 2-成功, 3-失败
     */
    @TableField("parse_status")
    private Integer parseStatus;

    /**
     * 同步状态: 0-待同步, 1-同步中, 2-成功, 3-失败
     */
    @TableField("sync_status")
    private Integer syncStatus;

    /**
     * 同步后的商品ID
     */
    @TableField("product_id")
    private Long productId;

    /**
     * 错误信息
     */
    @TableField("error_message")
    private String errorMessage;

    /**
     * 创建时间
     */
    @TableField(value = "create_time", fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    @TableField(value = "update_time", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
