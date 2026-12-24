package com.example.ht.imagesearch.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 同步加速套餐（需求10.1：购买可优先加速，管理端自定义套餐）
 */
@Data
@TableName("sync_boost_package")
public class SyncBoostPackage {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 套餐名称 */
    @TableField("name")
    private String name;

    /** 价格（分） */
    @TableField("price_cent")
    private Long priceCent;

    /** 时长（天） */
    @TableField("days")
    private Integer days;

    /** 加速级别 1普通 2优先 3极速 */
    @TableField("level")
    private Integer level;

    @TableField("sort_no")
    private Integer sortNo;

    /** 1启用 0停用 */
    @TableField("status")
    private Integer status;

    @TableField("remark")
    private String remark;

    /** 微信虚拟支付道具商品ID（管理端在微信后台配置后回填，用于拉起小程序虚拟支付） */
    @TableField("mp_product_id")
    private String mpProductId;

    @TableField(value = "create_time", fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(value = "update_time", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
