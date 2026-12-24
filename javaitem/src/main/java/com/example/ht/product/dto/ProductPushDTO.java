// ProductPushDTO.java - 确保这个DTO存在且字段正确
package com.example.ht.product.dto;

import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class ProductPushDTO {
    private Long id;
    private String name;
    private String description;
    private List<String> imageList;
    private String mainImage;

    // 价格信息
    private BigDecimal price;
    private BigDecimal displayPrice; // 计算后的显示价格

    // 推送信息
    private LocalDateTime pushTime;
    private LocalDateTime pushExpireTime;
    private Integer pushView; // 1-仅自己可见，2-所有人可见，3-指定客户可见

    // 用户信息
    private Long createUserId;
    private String userNickname;
    private String avatarName;
    private Boolean isVip;

    // 互动信息
    private Boolean isCollected;

    // 其他信息
    private String specDetailList;
    private Integer inventory;

    // 时间信息
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}