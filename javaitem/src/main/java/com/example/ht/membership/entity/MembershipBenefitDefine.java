package com.example.ht.membership.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 权益定义实体类
 * 用于定义系统中所有可用的权益，支持CRUD管理
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Data
@TableName(value = "membership_benefit_define", autoResultMap = true)
public class MembershipBenefitDefine implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 状态：禁用 */
    public static final int STATUS_DISABLED = 0;
    /** 状态：启用 */
    public static final int STATUS_ENABLED = 1;

    /**
     * 权益ID
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 权益名称
     */
    @TableField("benefit_name")
    private String benefitName;

    /**
     * 权益描述
     */
    @TableField("benefit_desc")
    private String benefitDesc;

    /**
     * 权益图标URL
     */
    @TableField("benefit_icon")
    private String benefitIcon;

    /**
     * 前端页面路径（JSON数组，用于前端权限校验）
     * 示例：["pages/album/index", "subpages/album/*"]
     */
    @TableField(value = "page_paths", typeHandler = JacksonTypeHandler.class)
    private List<String> pagePaths;

    /**
     * 后端API路径（JSON数组，用于后端权限校验，无权限返回403）
     * 示例：["/api/album/*", "/api/photo/*"]
     * 支持通配符 * 匹配
     */
    @TableField(value = "api_paths", typeHandler = JacksonTypeHandler.class)
    private List<String> apiPaths;

    /**
     * 排序
     */
    @TableField("sort_order")
    private Integer sortOrder;

    /**
     * 权益编码（用于前端传参标识）
     * 如：PUBLISH_PRODUCT, BATCH_TRANSFER, IMAGE_SEARCH 等
     */
    @TableField("benefit_code")
    private String benefitCode;

    /**
     * 状态：0-禁用，1-启用
     */
    @TableField("status")
    private Integer status;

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

    /**
     * 逻辑删除：0-未删除，1-已删除
     */
    @TableLogic
    @TableField("deleted")
    private Integer deleted;
}
