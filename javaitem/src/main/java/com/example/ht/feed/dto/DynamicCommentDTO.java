package com.example.ht.feed.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.time.LocalDateTime;

/**
 * 动态评论DTO
 * 
 * @author ht
 * @since 2025-08-29
 */
@Data
@Schema(description = "动态评论信息")
public class DynamicCommentDTO {

    @Schema(description = "评论ID")
    private Long id;

    @NotNull(message = "动态ID不能为空")
    @Schema(description = "动态ID", required = true)
    private Long dynamicId;

    @NotNull(message = "用户ID不能为空")
    @Schema(description = "用户ID", required = true)
    private Long userId;

    @Schema(description = "用户昵称")
    private String userNickname;

    @Schema(description = "用户头像")
    private String userAvatar;

    @Schema(description = "父评论ID，0表示一级评论")
    private Long parentId;

    @NotBlank(message = "评论内容不能为空")
    @Schema(description = "评论内容", required = true)
    private String content;

    @Schema(description = "点赞数")
    private Integer likeCount;

    @Schema(description = "回复数")
    private Integer replyCount;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;
}
