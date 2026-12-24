package com.example.ht.user.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 用户实体类
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("sys_user")
public class User implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @TableField("username")
    private String username;

    @TableField("password")
    private String password;

    @TableField("nickname")
    private String nickname;

    @TableField("email")
    private String email;

    @TableField("wx_number")
    private String wxNumber;

    @TableField("qq_number")
    private String qqNumber;

    @TableField("phone")
    private String phone;

    @TableField("overseas_contact")
    private String overseasContact;

    @TableField("status")
    private Integer status;

    @TableField("create_time")
    private LocalDateTime createTime;

    @TableField("update_time")
    private LocalDateTime updateTime;

    @TableField("openid")
    private String openid;

    @TableField("unionid")
    private String unionid;

    @TableField("avatar_name")
    private String avatarName;

    @TableField("avatar_url")
    private String avatarUrl;

    @TableField("avatar_doc_id")
    private Long avatarDocId;

    @TableField("gender")
    private Integer gender;

    @TableField("country")
    private String country;

    @TableField("province")
    private String province;

    @TableField("city")
    private String city;

    @TableField("is_vip")
    private Integer isVip;

    @TableField("vip_expire_time")
    private LocalDateTime vipExpireTime;

    @TableField("memo")
    private String memo; // 修改为String类型

    @TableField("background_image_name")
    private String backgroundImageName; // 背景图文件名

    @TableLogic
    @TableField("deleted")
    private Integer deleted;

    /**
     * 个人中心视图偏好
     */
    @TableField(value = "view_mode", exist = false) // 添加 exist = false
    private String viewMode;

    /**
     * 邀请码（用于推荐返佣）
     */
    @TableField("invite_code")
    private String inviteCode;

    /**
     * 是否为代理商：0=否，1=是
     */
    @TableField("is_agent")
    private Integer isAgent;

    /**
     * 代理商等级：1=一级代理商，2=二级代理商
     */
    @TableField("agent_level")
    private Integer agentLevel;

    /**
     * 相册可见性：0=所有人可见，1=密码访问
     */
    @TableField("album_visibility")
    private Integer albumVisibility;

    /**
     * 相册访问密码（加密存储）
     */
    @TableField("album_password")
    private String albumPassword;

    /**
     * 登录设备类型
     */
    @TableField("device")
    private String device;

    /**
     * 设备详细信息
     */
    @TableField("device_info")
    private String deviceInfo;

    /**
     * IP地址
     */
    @TableField("ip_address")
    private String ipAddress;

    /**
     * 当前会员套餐ID
     */
    @TableField("package_id")
    private Long packageId;

    /**
     * 代理商升级时间
     */
    @TableField("agent_upgrade_time")
    private LocalDateTime agentUpgradeTime;

    // User.java 中已存在，确认一下
    @TableField("qr_code_url")
    private String qrCodeUrl; // 店铺二维码URL

    @TableField("qr_code_doc_id")
    private Long qrCodeDocId;

    // Lombok @Data会自动生成 getId()/setId() 等方法
    // 为了兼容旧代码中使用 getUserId() 的地方，添加别名方法
    public Long getUserId() {
        return this.id;
    }

    public void setUserId(Long userId) {
        this.id = userId;
    }


    /**
     * 加价类型：fixed-固定值，ratio-按比例
     */
    @TableField("price_markup_type")
    private String priceMarkupType;

    /**
     * 固定加价金额
     */
    @TableField("price_markup_fixed")
    private BigDecimal priceMarkupFixed;

    /**
     * 按比例加价百分比
     */
    @TableField("price_markup_ratio")
    private BigDecimal priceMarkupRatio;

    /**
     * 上级用户id
     */
    @TableField("superior_user_id")
    private Integer SuperiorUserId;

    /**
     * 已用存储空间(字节)
     */
    @TableField("used_storage_bytes")
    private Long usedStorageBytes;

    /**
     * 总存储空间(字节)，默认50G
     */
    @TableField("total_storage_bytes")
    private Long totalStorageBytes;

    /**
     * 额外购买的存储空间(字节)
     */
    @TableField("extra_storage_bytes")
    private Long extraStorageBytes;

    /**
     * 在线聊天开关：0-关闭，1-开启
     */
    @TableField("chat_enabled")
    private Boolean chatEnabled;
}
