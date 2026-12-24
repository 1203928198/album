package com.example.ht.shop.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("shop_decorate")
@Schema(description = "店铺装修配置")
public class ShopDecorate {

    @TableId(type = IdType.AUTO)
    @Schema(description = "主键ID")
    private Long id;

    @Schema(description = "店铺ID，关联 sys_user.id")
    private Long shopId;

    @Schema(description = "店铺招牌配置（JSON格式）")
    @TableField(updateStrategy = com.baomidou.mybatisplus.annotation.FieldStrategy.IGNORED)
    private String signBoard;

    @Schema(description = "全部商品配置（JSON格式）")
    @TableField(updateStrategy = com.baomidou.mybatisplus.annotation.FieldStrategy.IGNORED)
    private String allProduct;

    @Schema(description = "模块列表配置（JSON格式）")
    @TableField(updateStrategy = com.baomidou.mybatisplus.annotation.FieldStrategy.IGNORED)
    private String moduleList;

    @Schema(description = "开屏海报配置（JSON格式）")
    @TableField(updateStrategy = com.baomidou.mybatisplus.annotation.FieldStrategy.IGNORED)
    private String splashPoster;

    @Schema(description = "参数配置（JSON格式）")
    @TableField(updateStrategy = com.baomidou.mybatisplus.annotation.FieldStrategy.IGNORED)
    private String paramConfig;

    @Schema(description = "皮肤配置（JSON格式）")
    @TableField(updateStrategy = com.baomidou.mybatisplus.annotation.FieldStrategy.IGNORED)
    private String skinConfig;

    @Schema(description = "商品详情页配置（JSON格式）")
    @TableField(updateStrategy = com.baomidou.mybatisplus.annotation.FieldStrategy.IGNORED)
    private String productDetail;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;
}
