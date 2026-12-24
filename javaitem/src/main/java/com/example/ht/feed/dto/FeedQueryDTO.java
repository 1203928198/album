package com.example.ht.feed.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;

/**
 * 动态查询DTO
 * 
 * @author ht
 * @since 2025-08-29
 */
@Data
@Schema(description = "动态查询条件")
public class FeedQueryDTO {

    @Schema(description = "页码", example = "1")
    @Min(value = 1, message = "页码不能小于1")
    private Integer page = 1;

    @Schema(description = "页大小", example = "20")
    @Min(value = 1, message = "页大小不能小于1")
    @Max(value = 100, message = "页大小不能超过100")
    private Integer size = 20;

    @Schema(description = "动态类型：1-商品上架, 2-商品购买, 3-关注用户, 4-店铺更新, 5-系统推荐")
    private Integer feedType;

    @Schema(description = "时间线类型：1-关注动态, 2-推荐动态, 3-热门动态")
    private Integer timelineType;

    @Schema(description = "排序方式：time-按时间, hot-按热度, score-按推荐分数")
    private String sortBy = "time";

    @Schema(description = "排序方向：asc-升序, desc-降序")
    private String sortOrder = "desc";

    @Schema(description = "是否只看未读")
    private Boolean onlyUnread = false;

    @Schema(description = "最后一条动态ID（游标分页）")
    private Long lastFeedId;

    @Schema(description = "最后一条动态时间（游标分页）")
    private Long lastTimestamp;

    @Schema(description = "目标用户ID（查看他人动态时使用）")
    private Long targetUserId;
}