package com.example.ht.membership.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 权益定义DTO
 * 用于权益的创建、更新和查询响应
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Data
public class BenefitDefineDTO {

    /**
     * 权益ID
     */
    private Long id;

    /**
     * 权益名称
     */
    @NotBlank(message = "权益名称不能为空")
    private String benefitName;

    /**
     * 权益描述
     */
    private String benefitDesc;

    /**
     * 权益图标URL
     */
    private String benefitIcon;

    /**
     * 前端页面路径（JSON数组）
     */
    private List<String> pagePaths;

    /**
     * 后端API路径（JSON数组）
     */
    private List<String> apiPaths;

    /**
     * 排序
     */
    private Integer sortOrder;

    /**
     * 状态：0-禁用，1-启用
     */
    private Integer status;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    private LocalDateTime updateTime;
}
