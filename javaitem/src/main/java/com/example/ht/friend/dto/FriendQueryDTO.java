package com.example.ht.friend.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;

/**
 * 好友列表查询DTO
 * 
 * @author ht
 * @since 2025-08-29
 */
@Data
@Schema(description = "好友列表查询条件")
public class FriendQueryDTO {

    @Schema(description = "页码", example = "1")
    @Min(value = 1, message = "页码不能小于1")
    private Integer page = 1;

    @Schema(description = "页大小", example = "20")
    @Min(value = 1, message = "页大小不能小于1")
    @Max(value = 100, message = "页大小不能超过100")
    private Integer size = 20;

    @Schema(description = "搜索关键词（昵称或店铺名）")
    private String keyword;

    @Schema(description = "排序方式: 1-按关注时间, 2-按活跃度, 3-按粉丝数")
    private Integer sortBy;

    @Schema(description = "排序方向: asc-升序, desc-降序")
    private String sortOrder = "desc";

    @Schema(description = "筛选条件: 1-仅VIP, 2-仅在线, 3-相互关注")
    private Integer filter;

    @Schema(description = "目标用户ID（查询他人的关注列表时使用）")
    private Long targetUserId;
}