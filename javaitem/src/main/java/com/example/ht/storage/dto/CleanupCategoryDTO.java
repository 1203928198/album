package com.example.ht.storage.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 清理分类DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CleanupCategoryDTO {

    /**
     * 分类类型: old_months, has_video, user_delisted, orphan, duplicate
     */
    private String categoryType;

    /**
     * 分类名称(显示用)
     */
    private String categoryName;

    /**
     * 图标
     */
    private String icon;

    /**
     * 文件数量
     */
    private Integer fileCount;

    /**
     * 大小(字节)
     */
    private Long sizeBytes;

    /**
     * 大小显示(如 "15.7G")
     */
    private String sizeDisplay;

    /**
     * 备注说明
     */
    private String note;
}
