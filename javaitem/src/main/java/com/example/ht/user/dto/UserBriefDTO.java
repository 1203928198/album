package com.example.ht.user.dto;

import lombok.Data;

/**
 * 用户简要信息（批量查询用，仅含展示字段，不含手机号等敏感信息）
 */
@Data
public class UserBriefDTO {
    private Long userId;
    private String nickname;
    /** 头像URL（avatarDocId解析 > avatarUrl > avatarName） */
    private String avatarUrl;
    private String avatarName;
    private Integer isVip;
    private Integer isAgent;
}
