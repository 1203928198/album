package com.example.ht.dto;

import lombok.Data;

/**
 * 管理后台用户查询DTO
 * 
 * @author ht
 * @since 2024-01-01
 */
@Data
public class AdminUserQueryDTO {

    /**
     * 关键词搜索（用户名、昵称、邮箱、手机号）
     */
    private String keyword;

    /**
     * 用户状态：0-禁用，1-启用
     */
    private Integer status;

    /**
     * 性别：0-未知，1-男，2-女
     */
    private Integer gender;

    /**
     * 注册开始时间
     */
    private String startTime;

    /**
     * 注册结束时间
     */
    private String endTime;

    /**
     * 省份
     */
    private String province;

    /**
     * 城市
     */
    private String city;

    /**
     * 认证状态：0-未认证，1-已认证，2-认证失败
     */
    private Integer authStatus;

    /**
     * 店铺名搜索
     */
    private String shopName;

    /**
     * 昵称单独搜索
     */
    private String nickname;

    /**
     * 配置状态：custom-单店配置，global-跟随全局（含暂无店铺）
     */
    private String baseSource;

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

    //上级用户的信息
    private Long superiorUserId;
    private String superiorUserName;
}
