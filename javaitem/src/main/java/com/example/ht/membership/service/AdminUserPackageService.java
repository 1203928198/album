package com.example.ht.membership.service;

import com.example.ht.common.PageResult;
import com.example.ht.membership.dto.AdminAgentUserVO;
import com.example.ht.membership.dto.AdminUpdateAgentPackageDTO;
import com.example.ht.membership.dto.AdminUpdateUserPackageDTO;
import com.example.ht.membership.dto.AdminUserMembershipVO;
import com.example.ht.membership.dto.AgentCardTransferVO;

/**
 * 管理端-会员/代理商用户管理 Service
 *
 * @author BlackJack
 * @date 2026-10-23
 */
public interface AdminUserPackageService {

    /**
     * 分页查询用户会员列表
     *
     * @param keyword 关键词（用户ID/昵称/手机号）
     * @param onlyVip 仅看VIP
     * @param page    页码
     * @param pageSize 每页数量
     */
    PageResult<AdminUserMembershipVO> listUserMemberships(String keyword, Boolean onlyVip, Integer page, Integer pageSize);

    /**
     * 查询单个用户会员信息
     */
    AdminUserMembershipVO getUserMembership(Long userId);

    /**
     * 修改用户会员套餐：更新 sys_user.package_id / is_vip / vip_expire_time
     */
    void updateUserPackage(Long userId, AdminUpdateUserPackageDTO dto);

    /**
     * 分页查询代理商用户列表
     *
     * @param keyword 关键词（用户ID/昵称/手机号）
     * @param level   代理商等级：1-一级 2-二级（可空）
     * @param status  代理商状态：1-有效 0-失效（可空）
     */
    PageResult<AdminAgentUserVO> listAgentUsers(String keyword, Integer level, Integer status, Integer page, Integer pageSize);

    /**
     * 查询单个代理商用户信息（含基础信息+卡密统计）
     */
    AdminAgentUserVO getAgentUser(Long userId);

    /**
     * 修改代理商套餐
     */
    void updateAgentPackage(Long userId, AdminUpdateAgentPackageDTO dto);

    /**
     * 分页查询代理商赠送/划转卡密记录
     */
    PageResult<AgentCardTransferVO> listAgentTransfers(Long agentUserId, Integer page, Integer pageSize);
}
