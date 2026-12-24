package com.example.ht.feed.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDate;

/**
 * 动态统计DTO
 * 
 * @author ht
 * @since 2025-08-29
 */
@Data
@Schema(description = "动态统计信息")
public class FeedStatsDTO {

    @Schema(description = "用户ID")
    private Long userId;

    @Schema(description = "统计日期")
    private LocalDate statDate;

    @Schema(description = "发布动态数")
    private Integer publishCount;

    @Schema(description = "商品上架数")
    private Integer productPublishCount;

    @Schema(description = "商品购买数")
    private Integer productPurchaseCount;

    @Schema(description = "关注数")
    private Integer followCount;

    @Schema(description = "获得点赞数")
    private Integer likeReceivedCount;

    @Schema(description = "获得评论数")
    private Integer commentReceivedCount;

    @Schema(description = "获得浏览数")
    private Integer viewReceivedCount;

    @Schema(description = "总发布动态数（累计）")
    private Integer totalPublishCount;

    @Schema(description = "总获得点赞数（累计）")
    private Integer totalLikeReceivedCount;

    @Schema(description = "总获得评论数（累计）")
    private Integer totalCommentReceivedCount;

    @Schema(description = "总获得浏览数（累计）")
    private Integer totalViewReceivedCount;
}