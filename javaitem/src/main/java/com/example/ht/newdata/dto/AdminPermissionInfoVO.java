package com.example.ht.newdata.dto;

import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 后台管理员权限配置信息（查询单个管理员当前权限时返回）
 *
 * @author ht
 */
@Data
public class AdminPermissionInfoVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 管理员ID（admin_user.id）
     */
    private Integer adminId;

    /**
     * 登录账号
     */
    private String userName;

    /**
     * 真实姓名
     */
    private String realName;

    /**
     * 是否超级管理员（超级管理员不受权限约束，恒拥有全部权限）
     */
    private Boolean superAdmin;

    /**
     * 是否已显式配置过权限集合：
     * false 表示沿用旧默认行为（等同全部权限，未做限制），
     * true  表示以 permissionCodes 为准进行限制。
     */
    private Boolean configured;

    /**
     * 当前权限编码集合（superAdmin 或未配置时为全部权限）
     */
    private List<String> permissionCodes = new ArrayList<>();
}
