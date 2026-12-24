package com.example.ht.feed.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotNull;
import java.time.LocalDateTime;

/**
 * 动态互动DTO
 * 
 * @author ht
 * @since 2025-08-29
 */
@Data
@Schema(description = "动态互动信息")
public class FeedInteractionDTO {

    @Schema(description = "互动ID")
    private Long id;

    @Schema(description = "动态ID", required = true)
    @NotNull(message = "动态ID不能为空")
    private Long feedId;

    @Schema(description = "互动用户ID")
    private Long userId;

    @Schema(description = "互动用户昵称")
    private String userNickname;

    @Schema(description = "互动用户头像")
    private String userAvatar;

    @Schema(description = "互动类型：1-点赞, 2-评论, 3-分享, 4-收藏", required = true)
    @NotNull(message = "互动类型不能为空")
    private Integer interactionType;

    @Schema(description = "互动类型描述")
    private String interactionTypeDesc;

    @Schema(description = "互动内容（评论内容）")
    private String content;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;
}