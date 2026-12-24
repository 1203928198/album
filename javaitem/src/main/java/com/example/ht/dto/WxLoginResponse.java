package com.example.ht.dto;

import com.baomidou.mybatisplus.annotation.TableField;
import com.example.ht.user.dto.UserProfileDTO;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 微信登录响应DTO
 * 
 * @author ht
 * @since 2024-01-01
 */
@Data
public class WxLoginResponse {
    
    /**
     * JWT token
     */
    private String token;
    
    /**
     * 用户信息
     */
    private UserProfileDTO user;

    /** 本次手机号登录是否实际创建了新账号；其他登录方式默认 false。 */
    private Boolean isNewUser = false;

}
