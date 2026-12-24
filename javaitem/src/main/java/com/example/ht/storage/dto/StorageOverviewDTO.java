package com.example.ht.storage.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 存储空间概览DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StorageOverviewDTO {

    /**
     * 已用空间(字节)
     */
    private Long usedBytes;

    /**
     * 总空间(字节)
     */
    private Long totalBytes;

    /**
     * 使用率(%)
     */
    private Double usagePercent;

    /**
     * 已用空间显示(如 "88.17G")
     */
    private String usedDisplay;

    /**
     * 总空间显示(如 "100G")
     */
    private String totalDisplay;

    /**
     * 正在使用的空间(不可清理)
     */
    private Long inUseBytes;

    /**
     * 可清理空间
     */
    private Long cleanableBytes;

    /**
     * 正在使用显示
     */
    private String inUseDisplay;

    /**
     * 可清理显示
     */
    private String cleanableDisplay;

    /**
     * 图片占用空间(字节)
     */
    private Long imageBytes;

    /**
     * 图片占用显示
     */
    private String imageDisplay;

    /**
     * 视频占用空间(字节)
     */
    private Long videoBytes;

    /**
     * 视频占用显示
     */
    private String videoDisplay;

    /**
     * 文案占用空间(字节，商品名称+描述 UTF-8 字节)
     */
    private Long textBytes;

    /**
     * 文案占用显示
     */
    private String textDisplay;

    /**
     * 可升级显示(如 "可升级210G")
     */
    private String upgradableDisplay;

    /**
     * 是否VIP
     */
    private Boolean isVip;

    /**
     * 当前套餐名称
     */
    private String packageName;

    /**
     * 图片数量
     */
    private Integer imageCount;

    /**
     * 视频数量
     */
    private Integer videoCount;

    /**
     * 店铺商品数（ES 商品索引口径，含上架与下架；ES 未就绪时为 null）
     * 用于云空间页展示「店铺所有商品」的规模
     */
    private Long productCount;

    /**
     * 预计还可存普通图数量（1.5MB/张）
     */
    private Long estimatedNormalImages;

    /**
     * 预计还可存高清图数量（13MB/张）
     */
    private Long estimatedHdImages;

    /**
     * 图片视频描述
     */
    private String storageDescription;

    /**
     * 升级包到期时间（扩容包最晚到期，格式 yyyy-MM-dd）
     * 当无升级包订单时为null，前端不显示
     */
    private String expireDate;
}
