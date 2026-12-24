package com.example.ht.feed.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 动态查询DTO
 * 
 * @author ht
 * @since 2025-08-29
 */
@Data
@Schema(description = "动态查询条件")
public class DynamicQueryDTO {

    @Schema(description = "用户ID")
    private Long userId;

    @Schema(description = "动态类型：1-商品上架, 2-购买商品, 3-普通动态")
    private Integer dynamicType;

    @Schema(description = "关联商品ID")
    private Long productId;

    @Schema(description = "关键词搜索")
    private String keyword;

    @Schema(description = "开始时间")
    private LocalDateTime startTime;

    @Schema(description = "结束时间")
    private LocalDateTime endTime;

    @Schema(description = "排序字段")
    private String sortBy;

    @Schema(description = "排序方向：asc/desc")
    private String sortOrder;

    @Schema(description = "页码")
    private Integer pageNum = 1;

    @Schema(description = "页大小")
    private Integer pageSize = 10;

    @Schema(description = "时间线类型：0-全部，1-关注，2-推荐")
    private Integer timelineType;

    @Schema(description = "ES 游标，使用上一页返回的 nextPageToken")
    private String cursor;
}
