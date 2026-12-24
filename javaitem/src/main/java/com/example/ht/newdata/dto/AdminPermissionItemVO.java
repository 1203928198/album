package com.example.ht.newdata.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 后台管理员可分配权限清单项
 *
 * <p>code 与代码中权限常量（PermissionService.PERM_* / checkAdminPermission 使用串）保持一致，
 * 供管理端“管理员权限配置”界面渲染可勾选的权限树。</p>
 *
 * @author ht
 */
@Data
public class AdminPermissionItemVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 权限编码（如 user:manage / product:manage / admin:manage）
     */
    private String code;

    /**
     * 权限名称（界面展示）
     */
    private String name;

    /**
     * 所属分组（用于界面分组展示，如 用户/商品/订单/系统）
     */
    private String group;

    /**
     * 权限说明
     */
    private String description;

    public AdminPermissionItemVO() {
    }

    public AdminPermissionItemVO(String code, String name, String group, String description) {
        this.code = code;
        this.name = name;
        this.group = group;
        this.description = description;
    }
}
