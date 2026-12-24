package com.example.ht.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 用户统计数据DTO
 *
 * @author ht
 * @since 2025-12-06
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "用户统计数据")
public class UserStatisticsDTO {

    @Schema(description = "粉丝数", example = "128")
    private Integer followersCount;

    @Schema(description = "关注数", example = "56")
    private Integer followingCount;

    @Schema(description = "动态数", example = "32")
    private Long dynamicsCount;

    @Schema(description = "获赞数", example = "256")
    private Integer likesCount;

    @Schema(description = "商品数", example = "48")
    private Long productsCount;

    @Schema(description = "访客数", example = "1024")
    private Integer visitorsCount;
}
