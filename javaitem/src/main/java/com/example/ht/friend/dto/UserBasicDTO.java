package com.example.ht.friend.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 用户基本信息DTO
 * 
 * @author ht
 * @since 2025-08-29
 */
@Data
@Schema(description = "用户基本信息")
public class UserBasicDTO {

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

    @Schema(description = "性别: 0-未知, 1-男, 2-女")
    private Integer gender;

    @Schema(description = "店铺链接")
    private String shopLink;

    @Schema(description = "店铺名称")
    private String shopName;

    @Schema(description = "用户标签")
    private String[] socialTags;
}