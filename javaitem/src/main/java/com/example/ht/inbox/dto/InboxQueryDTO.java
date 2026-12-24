package com.example.ht.inbox.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 信箱查询DTO
 */
@Data
@Schema(description = "信箱查询条件")
public class InboxQueryDTO {
    @Schema(description = "用户ID（管理端可选，用于查询指定用户的消息）")
    private Long userId;

    @Schema(description = "消息类型筛选")
    private Integer itemType;

    @Schema(description = "公告对象筛选：1=买家公告，2=卖家公告。仅在 itemType=4（官方公告）时生效；不传表示不过滤（兼容旧客户端）")
    private Integer audience;

    @Schema(description = "是否已读筛选")
    private Integer isRead;

    @Schema(description = "优先级筛选")
    private Integer priority;

    @Schema(description = "搜索关键词（搜索标题和内容）") // ✅ P0 #10修复
    private String keyword;

    @Schema(description = "页码", example = "1")
    private Integer page = 1;

    @Schema(description = "页大小", example = "20")
    private Integer size = 20;
}
