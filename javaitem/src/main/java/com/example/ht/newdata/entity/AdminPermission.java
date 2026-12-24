package com.example.ht.newdata.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 后台子管理员权限分配表（admin_permission）
 *
 * <p>一行表示"给某个管理员授予一个权限编码"。表由
 * {@code src/main/resources/db/migration/V20260919__create_admin_permission.sql} 建出，
 * 唯一键 {@code uk_admin_code(admin_id, permission_code)} 保证同一管理员同一权限码只有一行。</p>
 *
 * <p><b>语义</b>：某 admin_id 在本表"一行都没有"＝该管理员从未被显式配置过权限，
 * 服务层据此维持旧行为（等同全部权限，兼容历史后台账号）；
 * 若存在 {@code permission_code = '__none__'} 的行，表示"已显式配置但不授予任何权限"。
 * 详见 AdminPermissionService 与 AdminPermissionServiceImpl 的类注释。</p>
 *
 * @author ht
 */
@Data
@TableName("admin_permission")
public class AdminPermission implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键ID */
    @TableId(type = IdType.AUTO)
    private Integer id;

    /** 管理员ID（admin_user.id） */
    @TableField("admin_id")
    private Integer adminId;

    /** 权限编码（PermissionService.PERM_* 常量；__none__ 为"已配置但不授予权限"的保留值） */
    @TableField("permission_code")
    private String permissionCode;

    /** 记录创建时间 */
    @TableField(value = "create_time", fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 记录最后修改时间 */
    @TableField(value = "update_time", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
