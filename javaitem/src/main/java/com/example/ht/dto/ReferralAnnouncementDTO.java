package com.example.ht.dto;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 返佣公告DTO
 *
 * @author ht
 * @since 2025-12-02
 */
@Data
public class ReferralAnnouncementDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    /**
     * 公告ID
     */
    private Long id;

    /**
     * 公告标题
     */
    private String title;

    /**
     * 公告内容
     */
    private String content;

    /**
     * 公告类型：1=系统公告，2=规则说明
     */
    private Integer announcementType;

    /**
     * 公告类型文本
     */
    private String announcementTypeText;

    /**
     * 排序
     */
    private Integer sortOrder;

    /**
     * 状态：1=启用，0=禁用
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
