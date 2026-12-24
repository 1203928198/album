package com.example.ht.newdata.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.newdata.entity.AdminPermission;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 后台子管理员权限分配 Mapper（admin_permission）
 *
 * <p>表结构见 {@code db/migration/V20260919__create_admin_permission.sql}。
 * 权限集合的读取/覆盖写入由 {@code AdminPermissionServiceImpl} 完成（先删后插 + 事务）。</p>
 *
 * @author ht
 */
@Mapper
public interface AdminPermissionMapper extends BaseMapper<AdminPermission> {

    /**
     * 查询某管理员已分配的权限编码（含保留编码 __none__，由调用方过滤）。
     *
     * <p>走唯一键 uk_admin_code 的最左前缀 admin_id，命中 idx_admin_permission_admin。</p>
     */
    @Select("select permission_code from admin_permission where admin_id = #{adminId}")
    List<String> selectCodesByAdminId(@Param("adminId") Integer adminId);
}
