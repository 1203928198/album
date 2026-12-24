package com.example.ht.entity;

import lombok.Data;

/**
 * @ClassName: AuthLoginReqVO
 * @Description:
 * @Author: zhangzongwen
 * @Date: 2025/9/24
 * @Version: 1.0
 */
@Data
public class AuthLoginReqVO {
    private Long id;
    private String username;
    private String password;
    private String nickname;
    private String avatarName;
    private Integer gender;
    private String country;
    private String province;
    private String city;
    private String code;
    private String uuid;
    private Integer isVip;
    /**
     * 旧密码
     */
    private String oldPass;

    /**
     * 新密码
     */
    private String newPass;
}
