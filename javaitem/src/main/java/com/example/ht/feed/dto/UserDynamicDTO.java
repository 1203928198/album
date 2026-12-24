package com.example.ht.feed.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 用户动态DTO
 * 
 * @author ht
 * @since 2025-08-29
 */
@Data
@Schema(description = "用户动态信息")
public class UserDynamicDTO {

    @Schema(description = "动态ID")
    private Long id;

    @Schema(description = "用户ID")
    private Long userId;

    @Schema(description = "用户昵称")
    private String userNickname;

    @Schema(description = "用户头像")
    private String userAvatar;

    @Schema(description = "用户是否VIP")
    private Boolean userIsVip;

    @Schema(description = "VIP套餐图标URL")
    private String vipIconUrl;

    @Schema(description = "用户是否代理商")
    private Boolean userIsAgent;

    @Schema(description = "代理商套餐图标URL")
    private String agentIconUrl;

    @Schema(description = "动态类型：1-商品上架, 2-购买商品, 3-普通动态")
    private Integer dynamicType;

    @Schema(description = "动态类型描述")
    private String dynamicTypeDesc;

    @Schema(description = "关联商品ID")
    private Long productId;

    @Schema(description = "动态内容")
    private String content;

    @Schema(description = "动态图片列表")
    private List<String> images;

    @Schema(description = "点赞数")
    private Integer likeCount;

    @Schema(description = "评论数")
    private Integer commentCount;

    @Schema(description = "分享数")
    private Integer shareCount;

    @Schema(description = "是否已点赞")
    private Boolean isLiked;

    @Schema(description = "是否已收藏")
    private Boolean isCollected;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    // 关联对象信息
    @Schema(description = "商品信息（当关联商品ID时）")
    private ProductInfo productInfo;

    /**
     * 商品信息
     */
    @Data
    @Schema(description = "商品信息")
    public static class ProductInfo {
        @Schema(description = "商品ID")
        private Long productId;

        @Schema(description = "商品名称")
        private String productName;

        @Schema(description = "商品价格")
        private Double price;

        @Schema(description = "商品主图")
        private String mainImage;

        @Schema(description = "商品状态")
        private Integer status;
    }
}