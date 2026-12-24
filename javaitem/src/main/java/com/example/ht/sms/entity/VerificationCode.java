package com.example.ht.sms.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 验证码实体
 * 
 * @author Sky
 * @since 2025-10-17
 */
@Data
@TableName("verification_code")
public class VerificationCode {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 手机号
     */
    @TableField("phone")
    private String phone;

    /**
     * 验证码
     */
    @TableField("code")
    private String code;

    /**
     * 验证码类型：LOGIN, REGISTER, RESET_PWD
     */
    @TableField("code_type")
    private String codeType;

    /**
     * 状态：0-未使用，1-已使用，2-已过期
     */
    @TableField("status")
    private Integer status;

    /**
     * 过期时间
     */
    @TableField("expire_time")
    private LocalDateTime expireTime;

    /**
     * IP地址
     */
    @TableField("ip_address")
    private String ipAddress;

    /**
     * 使用时间
     */
    @TableField("used_time")
    private LocalDateTime usedTime;

    /**
     * 创建时间
     */
    @TableField(value = "create_time", fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    // 常量定义
    public static final Integer STATUS_UNUSED = 0;
    public static final Integer STATUS_USED = 1;
    public static final Integer STATUS_EXPIRED = 2;

    public static final String TYPE_LOGIN = "LOGIN";
    public static final String TYPE_REGISTER = "REGISTER";
    public static final String TYPE_RESET_PWD = "RESET_PWD";
}

