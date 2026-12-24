package com.example.ht.shop.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("shop_link_history")
public class ShopLinkHistory {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @TableField("shop_id")
    private Long shopId;

    @TableField("user_id")
    private Long userId;

    @TableField("shop_link")
    private String shopLink;

    @TableField("link_title")
    private String linkTitle;

    @TableField("link_icon")
    private String linkIcon;

    @TableField("link_keywords")
    private String linkKeywords;

    @TableField("link_description")
    private String linkDescription;

    @TableField(value = "create_time", fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField("update_time")
    private LocalDateTime updateTime;
}
