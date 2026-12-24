package com.example.ht.friend.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 用户推荐DTO
 * 
 * @author ht
 * @since 2025-08-29
 */
@Data
@Schema(description = "用户推荐信息")
public class UserRecommendDTO {

    @Schema(description = "用户ID")
    private Long userId;

    @Schema(description = "用户昵称")
    private String nickname;

    @Schema(description = "用户头像")
    private String avatar;

    @Schema(description = "推荐理由")
    private String recommendReason;

    @Schema(description = "共同好友数")
    private Integer mutualFriends;

    @Schema(description = "推荐分数")
    private BigDecimal score;

    @Schema(description = "推荐类型: 1-共同好友, 2-兴趣相似, 3-地理位置, 4-购买行为")
    private Integer recommendationType;

    @Schema(description = "推荐类型描述")
    private String recommendationTypeDesc;

    @Schema(description = "是否VIP")
    private Boolean isVip;

    @Schema(description = "店铺名称")
    private String shopName;

    @Schema(description = "粉丝数量")
    private Integer fansCount;
}