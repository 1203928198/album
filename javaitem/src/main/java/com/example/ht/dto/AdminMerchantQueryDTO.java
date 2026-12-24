package com.example.ht.dto;

import lombok.Data;

/**
 * 管理后台商家查询DTO
 * 
 * @author ht
 * @since 2024-01-01
 */
@Data
public class AdminMerchantQueryDTO {

    /**
     * 关键词搜索（申请单号、商户名称、用户昵称）
     */
    private String keyword;

    /**
     * 申请单号
     */
    private String applyNo;

    /**
     * 用户ID
     */
    private Long userId;

    /**
     * 商户类型
     */
    private String merchantType;

    /**
     * 状态
     */
    private String status;

    /**
     * 省份
     */
    private String province;

    /**
     * 城市
     */
    private String city;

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