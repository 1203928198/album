package com.example.ht.feed.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.util.List;

/**
 * 动态发布DTO
 * 
 * @author ht
 * @since 2025-08-29
 */
@Data
@Schema(description = "动态发布信息")
public class FeedPublishDTO {

    @Schema(description = "动态类型：1-商品上架, 2-商品购买, 3-关注用户, 4-店铺更新, 5-系统推荐", required = true)
    @NotNull(message = "动态类型不能为空")
    private Integer feedType;

    @Schema(description = "内容类型：1-商品, 2-用户, 3-店铺, 4-订单", required = true)
    @NotNull(message = "内容类型不能为空")
    private Integer contentType;

    @Schema(description = "关联内容ID", required = true)
    @NotNull(message = "关联内容ID不能为空")
    private Long contentId;

    @Schema(description = "动态标题", required = true)
    @NotBlank(message = "动态标题不能为空")
    private String title;

    @Schema(description = "动态内容")
    private String content;

    @Schema(description = "动态图片列表")
    private List<String> images;

    @Schema(description = "扩展数据")
    private Object extraData;

    @Schema(description = "隐私级别：1-公开, 2-好友可见, 3-私密")
    private Integer privacyLevel = 1;
}