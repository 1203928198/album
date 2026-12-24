package com.example.ht.commission.service;

import com.example.ht.commission.dto.*;
import com.example.ht.common.PageResult;
import com.example.ht.dto.WechatWithdrawResponseDTO;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 佣金服务接口
 *
 * @author Sky
 * @since 2025-10-17
 */
public interface CommissionService {

    /**
     * 获取用户的推荐码
     *
     * @param userId 用户ID
     * @return 推荐码信息
     */
    ReferralCodeDTO getReferralCode(Long userId);

    /**
     * 绑定推荐人
     *
     * @param userId 用户ID
     * @param bindDTO 绑定信息（包含推荐码和绑定来源）
     * @return 是否成功
     * @update BlackJack 2026-01-12 增加返佣功能开关检查和绑定来源记录
     */
    boolean bindReferrer(Long userId, BindReferrerDTO bindDTO);

    /**
     * 获取推荐统计
     *
     * @param userId 用户ID
     * @return 推荐统计
     */
    ReferralStatsDTO getReferralStats(Long userId);

    /**
     * 分页查询推荐用户列表
     *
     * @param userId 用户ID
     * @param page 页码
     * @param size 页大小
     * @return 推荐用户分页列表
     */
    PageResult<ReferralStatsDTO.ReferralUserDTO> getReferralList(Long userId, Integer page, Integer size);

    /**
     * 获取佣金汇总
     *
     * @param userId 用户ID
     * @return 佣金汇总
     */
    CommissionSummaryDTO getCommissionSummary(Long userId);

    /**
     * 分页查询佣金收入列表
     *
     * @param userId 用户ID
     * @param page 页码
     * @param size 页大小
     * @param commissionType 佣金类型
     * @param status 状态
     * @return 佣金收入分页列表
     */
    PageResult<CommissionEarningsDTO> getEarningsList(
            Long userId, Integer page, Integer size, String commissionType, Integer status);

    /**
     * 申请提现
     *
     * @param userId 用户ID
     * @param withdrawDTO 提现信息
     * @return 提现单号
     */
    WechatWithdrawResponseDTO applyWithdraw(Long userId, CommissionWithdrawDTO withdrawDTO);

    /**
     * 获取提现记录
     *
     * @param userId 用户ID
     * @param page 页码
     * @param size 页大小
     * @param status 状态
     * @return 提现记录分页列表
     */
    PageResult<CommissionWithdrawRecordDTO> getWithdrawRecords(
            Long userId, Integer page, Integer size, Integer status);

    /**
     * 计算订单佣金（订单完成时调用）
     *
     * @param orderNo 订单号
     * @param buyerUserId 买家用户ID
     * @param orderAmount 订单金额
     * @update BlackJack 2026-01-12 增加返佣功能开关检查，优先从返佣配置表获取比例
     */
    void calculateOrderCommission(String orderNo, Long buyerUserId, java.math.BigDecimal orderAmount);

    /**
     * 结算待结算佣金
     *
     * @param userId 用户ID（null表示结算所有用户）
     */
    void settlePendingCommissions(Long userId);

    /**
     * 审核佣金提现申请（管理员）
     *
     * @param withdrawId 提现记录ID
     * @param auditDTO 审核信息
     * @return 是否成功
     */
    boolean auditCommissionWithdraw(Long withdrawId, WithdrawAuditDTO auditDTO);

    /**
     * 批量审核佣金提现申请（管理员）
     *
     * @param withdrawIds 提现记录ID列表
     * @param auditDTO 审核信息
     * @return 成功数量
     */
    int batchAuditCommissionWithdraw(java.util.List<Long> withdrawIds, WithdrawAuditDTO auditDTO);

    /**
     * 获取待审核提现列表（管理员）
     *
     * @param page 页码
     * @param size 页大小
     * @return 提现记录分页列表
     */
    PageResult<CommissionWithdrawRecordDTO> getPendingWithdraws(Integer page, Integer size);

    /**
     * 管理端-获取佣金提现列表（全状态查询，关联用户信息）
     */
    PageResult<CommissionWithdrawRecordDTO> getCommissionWithdrawList(
            Integer page, Integer pageSize, Integer status, Long userId, String userNickname,
            LocalDateTime startTime, LocalDateTime endTime);

    /**
     * 管理端-获取佣金收入记录列表（查询所有用户的commission_record）
     */
    PageResult<CommissionDetailVO> getAdminCommissionRecordList(
            Integer page, Integer pageSize, Integer status, Integer settleType,
            Long userId, String userNickname, String startTime, String endTime);

    /**
     * 管理端-获取全平台佣金汇总（佣金总余额 + 待结算佣金总金额）
     */
    Map<String, Object> getGlobalCommissionSummary();

    /**
     * 回收订单佣金（订单退款时调用）
     *
     * @param orderNo 订单号
     * @param reason 回收原因
     */
    void revokeCommission(String orderNo, String reason);

    /**
     * 生成每日佣金统计
     *
     * @param statDate 统计日期
     */
    void generateDailyStats(java.time.LocalDate statDate);

    /**
     * 获取每日佣金统计
     *
     * @param statDate 统计日期
     * @return 每日统计
     */
    com.example.ht.commission.dto.DailyCommissionStatsDTO getDailyStats(java.time.LocalDate statDate);

    /**
     * 获取最近N天的佣金统计
     *
     * @param days 天数
     * @return 统计列表
     */
    java.util.List<com.example.ht.commission.dto.DailyCommissionStatsDTO> getRecentStats(Integer days);

    /**
     * 获取代理商卡密收益列表（source_type = 5, 6, 7）
     */
    PageResult<CommissionEarningsDTO> getAgentCardEarningsList(
        Long userId,
        Integer page,
        Integer size,
        Integer status,
        Integer sourceType,
        LocalDateTime startTime,
        LocalDateTime endTime
    );

    /**
     * 获取代理商卡密收益汇总
     */
    AgentCardEarningsSummaryDTO getAgentCardEarningsSummary(Long userId);

    /**
     * 批量结算待结算佣金（优化版本）
     *
     * @param userId 用户ID（可选）
     * @param batchSize 批次大小
     */
    void batchSettlePendingCommissions(Long userId, Integer batchSize);

    /**
     * 批量获取或创建账户信息
     *
     * @param userIds 用户ID列表
     * @return 账户信息映射
     */
    java.util.Map<Long, com.example.ht.commission.entity.CommissionAccount> batchGetOrCreateAccounts(java.util.List<Long> userIds);

    /**
     * 分页查询待结算佣金记录
     *
     * @param offset 偏移量
     * @param limit 限制数量
     * @return 佣金记录列表
     */
    java.util.List<com.example.ht.commission.entity.CommissionRecord> getPendingCommissionsPage(Integer offset, Integer limit);

    /**
     * 处理单个用户的佣金批次
     *
     * @param userId 用户ID
     * @param records 佣金记录列表
     * @return 成功处理数量
     */
    int processUserCommissionBatch(Long userId, java.util.List<com.example.ht.commission.entity.CommissionRecord> records);

    /**
     * 获取返佣规则列表
     *
     * @return 返佣规则列表
     */
    java.util.List<com.example.ht.commission.dto.CommissionRuleDTO> getCommissionRules();

    boolean checkWechatBound(Long userId);

    String getUserWechatOpenid(Long userId);

    /**
     * 处理V3商家转账回调通知
     *
     * @param outBillNo 商户转账单号（即提现单号）
     * @param transferBillNo 微信转账单号
     * @param state 转账状态：ACCEPTED/PROCESSING/WAIT_USER_CONFIRM/TRANSFERING/SUCCESS/FAIL/CANCELLED
     * @param failReason 失败原因（失败时有值）
     */
    void handleV3TransferCallback(String outBillNo, String transferBillNo, String state, String failReason);

    /**
     * 解密V3回调通知（AEAD_AES_256_GCM）
     */
    String decryptV3Notification(String nonce, String ciphertext, String associatedData);

    /**
     * 根据ID获取提现记录
     */
    com.example.ht.commission.entity.CommissionWithdraw getWithdrawById(Long withdrawId);

    com.example.ht.commission.entity.CommissionWithdraw getWithdrawByIdForUser(Long userId, Long withdrawId);

    /**
     * 用户确认收款（V3商家转账）
     */
    boolean confirmWithdraw(Long userId, Long withdrawId);

    /**
     * 定时同步处理中提现状态（V3商家转账查询）
     */
    void syncProcessingWithdrawStatus();

    // ==================== 用户上下级管理接口 ====================

    /**
     * 获取用户推荐关系详情（管理员）
     *
     * @param userId 用户ID
     * @return 推荐关系详情
     */
    UserReferralDetailDTO getUserReferralDetail(Long userId);

    /**
     * 分页查询推荐关系列表（管理员， 关系列表独立页）
     *
     * @param queryDTO 查询条件（关键词匹配下级或推荐人的 ID/昵称/手机号）
     * @return 推荐关系分页列表
     */
    PageResult<com.example.ht.commission.dto.ReferralRelationVO> getReferralRelationList(
            com.example.ht.commission.dto.ReferralRelationQueryDTO queryDTO);

    /**
     * 调整用户推荐人（管理员）
     *
     * @param userId 用户ID
     * @param newReferrerId 新推荐人ID（null表示取消推荐关系）
     */
    void adjustUserReferrer(Long userId, Long newReferrerId);

    /**
     * 获取佣金明细列表
     */
    PageResult<CommissionDetailVO> getCommissionDetailList(Long userId, CommissionDetailQueryDTO query);
}
