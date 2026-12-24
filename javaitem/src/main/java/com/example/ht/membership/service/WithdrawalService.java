package com.example.ht.membership.service;

import com.example.ht.common.PageResult;
import com.example.ht.membership.dto.WithdrawalApplyDTO;
import com.example.ht.membership.dto.WithdrawalConfigDTO;
import com.example.ht.membership.dto.WithdrawalRecordVO;

import java.math.BigDecimal;

/**
 * 提现审核服务接口
 * 提供提现配置管理、提现申请、提现审核等功能
 *
 * @author BlackJack
 * @date 2026-01-12
 */
public interface WithdrawalService {

    // ==================== 提现配置相关 ====================

    /**
     * 获取提现审核配置
     *
     * @return 提现审核配置
     * @author BlackJack
     * @date 2026-01-12
     */
    WithdrawalConfigDTO getWithdrawalConfig();

    /**
     * 更新提现审核配置
     *
     * @param config 提现审核配置
     * @return 是否成功
     * @author BlackJack
     * @date 2026-01-12
     */
    boolean updateWithdrawalConfig(WithdrawalConfigDTO config);

    /**
     * 检查提现审核功能是否启用
     *
     * @return 是否启用
     * @author BlackJack
     * @date 2026-01-12
     */
    boolean isWithdrawalReviewEnabled();

    /**
     * 获取提现审核阈值
     *
     * @return 审核阈值（元）
     * @author BlackJack
     * @date 2026-01-12
     */
    BigDecimal getWithdrawalReviewThreshold();

    // ==================== 提现申请相关 ====================

    /**
     * 申请提现
     * 根据配置决定自动处理或待审核
     *
     * @param userId 用户ID
     * @param applyDTO 提现申请信息
     * @return 提现单号
     * @author BlackJack
     * @date 2026-01-12
     */
    String applyWithdrawal(Long userId, WithdrawalApplyDTO applyDTO);

    /**
     * 获取用户提现记录列表
     *
     * @param userId 用户ID
     * @param page 页码
     * @param pageSize 每页数量
     * @return 提现记录列表
     * @author BlackJack
     * @date 2026-01-12
     */
    PageResult<WithdrawalRecordVO> getUserWithdrawalRecords(Long userId, Integer page, Integer pageSize);

    // ==================== 提现审核相关 ====================

    /**
     * 审核通过提现申请
     * 调用微信商家转账API完成打款
     *
     * @param withdrawId 提现记录ID
     * @param operatorId 操作人ID
     * @param remark 审核备注
     * @return 是否成功
     * @author BlackJack
     * @date 2026-01-12
     */
    boolean approveWithdrawal(Long withdrawId, Long operatorId, String remark);

    /**
     * 审核拒绝提现申请
     * 将提现金额退回用户可提现余额
     *
     * @param withdrawId 提现记录ID
     * @param operatorId 操作人ID
     * @param reason 拒绝原因
     * @return 是否成功
     * @author BlackJack
     * @date 2026-01-12
     */
    boolean rejectWithdrawal(Long withdrawId, Long operatorId, String reason);

    /**
     * 获取提现记录列表（管理端）
     *
     * @param page 页码
     * @param pageSize 每页数量
     * @param status 状态筛选
     * @param userId 用户ID筛选
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @return 提现记录列表
     * @author BlackJack
     * @date 2026-01-12
     */
    PageResult<WithdrawalRecordVO> getWithdrawalList(Integer page, Integer pageSize, 
            Integer status, Long userId, String startTime, String endTime);

    /**
     * 获取提现记录详情
     *
     * @param withdrawId 提现记录ID
     * @return 提现记录详情
     * @author BlackJack
     * @date 2026-01-12
     */
    WithdrawalRecordVO getWithdrawalDetail(Long withdrawId);

    // ==================== 微信商家转账相关 ====================

    /**
     * 调用微信商家转账API
     *
     * @param withdrawId 提现记录ID
     * @return 是否成功
     * @author BlackJack
     * @date 2026-01-12
     */
    boolean executeWechatTransfer(Long withdrawId);

    /**
     * 处理微信转账回调
     *
     * @param withdrawNo 提现单号
     * @param success 是否成功
     * @param thirdPartyOrderNo 第三方订单号
     * @param failReason 失败原因
     * @author BlackJack
     * @date 2026-01-12
     */
    void handleWechatTransferCallback(String withdrawNo, boolean success, 
            String thirdPartyOrderNo, String failReason);
}
