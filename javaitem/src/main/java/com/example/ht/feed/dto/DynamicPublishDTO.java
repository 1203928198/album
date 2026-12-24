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
public class DynamicPublishDTO {

    @NotNull(message = "动态类型不能为空")
    @Schema(description = "动态类型：1-商品上架, 2-购买商品, 3-普通动态", required = true)
    private Integer dynamicType;

    @NotBlank(message = "动态内容不能为空")
    @Schema(description = "动态内容", required = true)
    private String content;

    @Schema(description = "动态图片列表")
    private List<String> images;

    @Schema(description = "关联商品ID")
    private Long productId;
}
