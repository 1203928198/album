package com.example.ht.friend.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 用户统计信息DTO
 * 
 * @author ht
 * @since 2025-08-29
 */
@Data
@Schema(description = "用户统计信息")
public class UserStatsDTO {

    @Schema(description = "用户ID")
    private Long userId;

    @Schema(description = "关注数量")
    private Integer followCount;

    @Schema(description = "粉丝数量")
    private Integer fansCount;

    @Schema(description = "相互关注数量")
    private Integer mutualFollowCount;

    @Schema(description = "今日关注数量")
    private Integer todayFollowCount;

    @Schema(description = "动态数量")
    private Integer dynamicCount;

    @Schema(description = "获赞总数")
    private Integer likeReceivedCount;

    @Schema(description = "人气基数（配置值，用于和真实访问数合并展示）")
    private Integer baseVisitCount;
}