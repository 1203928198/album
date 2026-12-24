package com.example.ht.service;

import com.example.ht.common.PageResult;
import com.example.ht.dto.*;

import java.util.Map;

/**
 * 管理后台用户管理Service接口
 * 
 * @author ht
 * @since 2024-01-01
 */
public interface AdminUserService {

    /**
     * 分页查询用户列表
     * 
     * @param queryDTO 查询条件
     * @return 用户列表
     */
    PageResult<AdminUserDTO> getUserList(AdminUserQueryDTO queryDTO);

    /**
     * 根据ID查询用户详情
     * 
     * @param userId 用户ID
     * @return 用户详情
     */
    AdminUserDTO getUserDetail(Long userId);

    /**
     * 更新用户状态
     * 
     * @param updateDTO 更新信息
     * @return 是否成功
     */
    boolean updateUserStatus(AdminUserUpdateDTO updateDTO);

    /**
     * 编辑用户信息
     * 
     * @param editDTO 编辑信息
     * @return 是否成功
     */
    boolean editUserInfo(AdminUserEditDTO editDTO);

    boolean setsuperiorUserInfo(AdminUserUpdateSuperiorDTO updateDTO);


    /**
     * 获取用户统计信息
     * 
     * @return 统计信息
     */
    Map<String, Object> getUserStatistics();

    /**
     * 获取用户注册趋势
     *
     * @param days 天数
     * @return 注册趋势数据
     */
    Map<String, Object> getUserRegistrationTrend(int days);

    /**
     * 删除用户（逻辑删除并清空openid）
     * 解决删除后无法再次微信注册的问题
     *
     * @param userId 用户ID
     * @return 是否成功
     */
    boolean deleteUser(Long userId);
}