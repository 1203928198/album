package com.example.ht.dto;

import lombok.Data;

/**
 * 管理后台商品查询DTO
 * 
 * @author ht
 * @since 2024-01-01
 */
@Data
public class AdminProductQueryDTO {

    /**
     * 关键词搜索（商品名称、描述、条形码、货号）
     */
    private String keyword;

    /**
     * 商品状态：0-草稿，1-已发布，2-已下架
     */
    private Integer status;

    /**
     * 创建者ID
     */
    private Long createUserId;

    /**
     * 创建者昵称
     */
    private String createUserNickname;

    /**
     * 分类
     */
    private String category;

    /**
     * 价格范围-最低价
     */
    private String minPrice;

    /**
     * 价格范围-最高价
     */
    private String maxPrice;

    /**
     * 库存状态：0-缺货，1-有库存
     */
    private Integer inventoryStatus;

    /**
     * 创建开始时间
     */
    private String startTime;

    /**
     * 创建结束时间
     */
    private String endTime;

    /**
     * 页码
     */
    private Integer page = 1;

    /**
     * 每页大小
     */
    private Integer size = 20;

    /**
     * 排序字段
     */
    private String sortField = "create_time";

    /**
     * 排序方向：asc, desc
     */
    private String sortDirection = "desc";
}