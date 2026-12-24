package com.example.ht.storage.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 可清理图片DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CleanupImageDTO {

    /**
     * 图片ID(sys_doc.id)
     */
    private Long docId;

    /**
     * 文件名
     */
    private String fileName;

    /**
     * 大小(字节)
     */
    private Long sizeBytes;

    /**
     * 大小显示
     */
    private String sizeDisplay;

    /**
     * 缩略图URL
     */
    private String thumbnailUrl;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 关联商品ID(可选)
     */
    private Long productId;

    /**
     * 关联商品名称(可选)
     */
    private String productName;

    /**
     * 关联商品价格(可选)
     */
    private java.math.BigDecimal productPrice;

    /**
     * 关联商品状态(可选, 1=上架, 2=下架)
     */
    private Integer productStatus;

    /**
     * 关联商品是否已删除(可选, 0=未删除, 1=已删除)
     */
    private Integer productDeleted;

    /**
     * 关联商品更新时间(上架/下架时间)
     */
    private LocalDateTime productUpdateTime;

    /**
     * MIME类型
     */
    private String mimeType;

    /**
     * SHA256哈希(用于重复检测)
     */
    private String sha256;

    /**
     * 感知哈希(用于视觉相似度检测)
     */
    private Long phash;

    /**
     * 重复分组ID（同一组的图片视觉相似，由后端计算，前端直接使用）
     */
    private Integer groupId;
}
