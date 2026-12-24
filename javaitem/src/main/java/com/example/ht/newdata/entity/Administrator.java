package com.example.ht.newdata.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 用户信息表
 */
@Data
@TableName("admin_user")
public class Administrator implements Serializable {
    @TableId(type = IdType.AUTO)
    private Integer id;

    /** 登录账户（用户名） */
    @TableField("user_name")
    private String userName;

    /** 登录密码（建议存储加密后的值） */
    @TableField("password")
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String password;

    /**
     * 管理员保存类敏感操作使用的操作码（仅接收入参，不在列表/详情接口中返回哈希）。
     */
    @TableField("operation_password")
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String operationCode;

    /** 用户真实姓名 */
    @TableField("real_name")
    private String realName;

    /**
     * 性别（0=男，1=女）——与前端管理端「添加/编辑管理员」表单的 el-radio 取值一致
     * （views/setting/admin/index.vue：:value="0" 男 / :value="1" 女），
     * 线上 admin_user.id=1 的 gender=0 即"男"。
     * 【原注释写的是 "1=男，2=女，0=未知"，与本表真实口径相反，2026-09-22 修正】
     */
    @TableField("gender")
    private Integer gender;

    /** 手机号码 */
    @TableField("phone")
    private String phone;

    /** 电子邮箱 */
    @TableField("email")
    private String email;

    /**
     * 账号状态（0=正常，1=禁用）——这是本表的真实口径：
     * 登录时 {@code AdministratorServiceImpl.login} 用 {@code status != 0} 判定"账号异常"，
     * {@code PermissionService.isAdministratorLoginEnabled} 也要求 {@code status == 0}，
     * 前端列表 {@code status === 0 ? '正常' : '禁用'}。
     * 【原注释写的是 "1=正常，0=禁用"，与真实口径相反，2026-09-22 修正】
     */
    @TableField("status")
    private Integer status;

    /** 最后登录时间 */
    @TableField("last_login_time")
    private LocalDateTime lastLoginTime;

    /** 头像连接 */
    @TableField("avatar")
    private String avatar;

    /** 备注信息 */
    @TableField("remark")
    private String remark;

    /** 允许登录的IP白名单，支持精确IP、通配符和CIDR；空表示不限制。 */
    @TableField("ip_restriction")
    private String ipRestriction;

    /** 允许登录的国家/省/市关键词白名单；空表示不限制。 */
    @TableField("region_restriction")
    private String regionRestriction;

    /** 记录创建时间 */
    @TableField(value = "create_time", fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 记录最后修改时间 */
    @TableField(value = "update_time", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
