package com.example.ht.friend.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户关注信息DTO
 * 
 * @author ht
 * @since 2025-08-29
 */
@Data
@Schema(description = "用户关注信息")
public class UserFollowDTO {

    @Schema(description = "用户ID")
    private Long userId;

    @Schema(description = "用户昵称")
    private String nickname;

    @Schema(description = "用户头像")
    private String avatar;

    @Schema(description = "是否在线")
    private Boolean isOnline;

    @Schema(description = "是否VIP")
    private Boolean isVip;

    @Schema(description = "关注时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime followTime;

    @Schema(description = "关注状态: 0-未关注, 1-已关注, 2-相互关注")
    private Integer followStatus;

    @Schema(description = "店铺链接")
    private String shopLink;

    @Schema(description = "店铺名称")
    private String shopName;

    @Schema(description = "粉丝数量")
    private Integer fansCount;

    @Schema(description = "关注数量")
    private Integer followCount;

    @Schema(description = "共同好友数")
    private Integer mutualFriends;
}