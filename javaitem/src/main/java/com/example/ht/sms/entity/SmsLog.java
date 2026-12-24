package com.example.ht.sms.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 短信日志实体
 * 
 * @author Sky
 * @since 2025-10-17
 */
@Data
@TableName("sms_log")
public class SmsLog {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 手机号
     */
    @TableField("phone")
    private String phone;

    /**
     * 短信内容
     */
    @TableField("content")
    private String content;

    /**
     * 短信类型：VERIFY_CODE-验证码，ORDER_NOTIFY-订单通知，VIP_EXPIRE-会员到期
     */
    @TableField("sms_type")
    private String smsType;

    /**
     * 模板ID
     */
    @TableField("template_id")
    private String templateId;

    /**
     * 模板参数（JSON格式）
     */
    @TableField("template_params")
    private String templateParams;

    /**
     * 发送状态：0-失败，1-成功，2-发送中
     */
    @TableField("send_status")
    private Integer sendStatus;

    /**
     * 第三方返回的消息ID
     */
    @TableField("message_id")
    private String messageId;

    /**
     * 错误信息
     */
    @TableField("error_msg")
    private String errorMsg;

    /**
     * 用户ID（可选）
     */
    @TableField("user_id")
    private Long userId;

    /**
     * IP地址
     */
    @TableField("ip_address")
    private String ipAddress;

    /**
     * 创建时间
     */
    @TableField(value = "create_time", fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    // 常量定义
    public static final Integer STATUS_FAILED = 0;
    public static final Integer STATUS_SUCCESS = 1;
    public static final Integer STATUS_SENDING = 2;

    public static final String TYPE_VERIFY_CODE = "VERIFY_CODE";
    public static final String TYPE_ORDER_NOTIFY = "ORDER_NOTIFY";
    public static final String TYPE_VIP_EXPIRE = "VIP_EXPIRE";
}

