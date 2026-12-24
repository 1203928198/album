package com.example.ht.storage.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 清理结果DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CleanupResultDTO {

    /**
     * 清理数量
     */
    private Integer cleanedCount;

    /**
     * 清理大小(字节)
     */
    private Long cleanedBytes;

    /**
     * 清理大小显示(如 "90MB")
     */
    private String cleanedDisplay;

    /**
     * 跳过数量(因为正在使用)
     */
    private Integer skippedCount;

    /**
     * 跳过原因
     */
    private String skippedReason;

    /**
     * 创建空结果
     */
    public static CleanupResultDTO empty() {
        return CleanupResultDTO.builder()
                .cleanedCount(0)
                .cleanedBytes(0L)
                .cleanedDisplay("0B")
                .skippedCount(0)
                .build();
    }
}
