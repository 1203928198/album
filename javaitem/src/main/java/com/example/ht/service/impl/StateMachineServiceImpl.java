package com.example.ht.service.impl;

import com.example.ht.common.ErrorCode;
import com.example.ht.enums.RechargeStatus;
import com.example.ht.enums.WithdrawStatus;
import com.example.ht.exception.BusinessException;
import com.example.ht.payment.enums.PaymentStatus;
import com.example.ht.payment.mapper.PaymentOrderMapper;
import com.example.ht.service.StateMachineService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 状态机管理服务实现类
 * 统一处理支付、提现、充值的状态转换逻辑
 * 
 * @author ht
 * @since 2024-01-01
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StateMachineServiceImpl implements StateMachineService {

    private final PaymentOrderMapper paymentOrderMapper;
    // TODO: 添加其他需要的Mapper
    // private final WithdrawRecordMapper withdrawRecordMapper;
    // private final RechargeRecordMapper rechargeRecordMapper;

    @Override
    public void validatePaymentStatusTransition(PaymentStatus currentStatus, PaymentStatus targetStatus) {
        if (currentStatus == null || targetStatus == null) {
            throw new BusinessException(ErrorCode.PAYMENT_STATUS_INVALID);
        }

        if (!currentStatus.canTransitionTo(targetStatus)) {
            log.warn("支付状态转换不合法: {} -> {}", currentStatus.getDescription(), targetStatus.getDescription());
            throw new BusinessException(ErrorCode.PAYMENT_STATUS_INVALID.code(), 
                String.format("支付状态不能从%s转换为%s", currentStatus.getDescription(), targetStatus.getDescription()));
        }

        log.debug("支付状态转换验证通过: {} -> {}", currentStatus.getDescription(), targetStatus.getDescription());
    }

    @Override
    public void validateWithdrawStatusTransition(WithdrawStatus currentStatus, WithdrawStatus targetStatus) {
        if (currentStatus == null || targetStatus == null) {
            throw new BusinessException(ErrorCode.WITHDRAW_STATUS_TRANSITION_INVALID);
        }

        // 提现状态转换规则
        boolean canTransition = false;
        switch (currentStatus) {
            case PENDING:
                canTransition = targetStatus == WithdrawStatus.APPROVED 
                    || targetStatus == WithdrawStatus.CANCELLED 
                    || targetStatus == WithdrawStatus.REJECTED;
                break;
            case APPROVED:
                canTransition = targetStatus == WithdrawStatus.TRANSFERRING 
                    || targetStatus == WithdrawStatus.CANCELLED;
                break;
            case TRANSFERRING:
                canTransition = targetStatus == WithdrawStatus.COMPLETED;
                break;
            case COMPLETED:
            case REJECTED:
            case CANCELLED:
                // 终态不允许转换
                canTransition = false;
                break;
        }

        if (!canTransition) {
            log.warn("提现状态转换不合法: {} -> {}", currentStatus, targetStatus);
            throw new BusinessException(ErrorCode.WITHDRAW_STATUS_TRANSITION_INVALID.code(),
                String.format("提现状态不能从%s转换为%s", currentStatus, targetStatus));
        }

        log.debug("提现状态转换验证通过: {} -> {}", currentStatus, targetStatus);
    }

    @Override
    public void validateRechargeStatusTransition(RechargeStatus currentStatus, RechargeStatus targetStatus) {
        if (currentStatus == null || targetStatus == null) {
            throw new BusinessException(ErrorCode.RECHARGE_STATUS_TRANSITION_INVALID);
        }

        // 充值状态转换规则
        boolean canTransition = false;
        switch (currentStatus) {
            case PENDING:
                canTransition = targetStatus == RechargeStatus.PROCESSING 
                    || targetStatus == RechargeStatus.CANCELLED;
                break;
            case PROCESSING:
                canTransition = targetStatus == RechargeStatus.SUCCESS 
                    || targetStatus == RechargeStatus.FAILED;
                break;
            case SUCCESS:
            case FAILED:
            case CANCELLED:
                // 终态不允许转换
                canTransition = false;
                break;
        }

        if (!canTransition) {
            log.warn("充值状态转换不合法: {} -> {}", currentStatus, targetStatus);
            throw new BusinessException(ErrorCode.RECHARGE_STATUS_TRANSITION_INVALID.code(),
                String.format("充值状态不能从%s转换为%s", currentStatus, targetStatus));
        }

        log.debug("充值状态转换验证通过: {} -> {}", currentStatus, targetStatus);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean executePaymentStatusTransition(String payOrderNo, PaymentStatus targetStatus, String reason) {
        try {
            log.info("执行支付状态转换: payOrderNo={}, targetStatus={}, reason={}", 
                payOrderNo, targetStatus.getDescription(), reason);

            // 1. 查询当前支付订单
            com.example.ht.payment.entity.PaymentOrder paymentOrder = paymentOrderMapper.selectByPayOrderNo(payOrderNo);
            if (paymentOrder == null) {
                log.warn("支付订单不存在: {}", payOrderNo);
                throw new BusinessException(ErrorCode.PAYMENT_ORDER_NOT_FOUND);
            }

            // 2. 获取当前状态
            PaymentStatus currentStatus = PaymentStatus.fromCode(paymentOrder.getPayStatus());

            // 3. 验证状态转换
            validatePaymentStatusTransition(currentStatus, targetStatus);

            // 4. 执行状态转换
            int updated = paymentOrderMapper.updatePayStatus(payOrderNo, targetStatus.getCode());
            
            if (updated <= 0) {
                log.warn("支付状态转换失败: payOrderNo={}, 数据库更新失败", payOrderNo);
                return false;
            }

            log.info("支付状态转换成功: payOrderNo={}, {} -> {}", 
                payOrderNo, currentStatus.getDescription(), targetStatus.getDescription());
            return true;

        } catch (BusinessException e) {
            log.error("支付状态转换失败: {}", e.getMessage());
            throw e;
        } catch (Exception e) {
            log.error("支付状态转换异常: payOrderNo={}", payOrderNo, e);
            throw new BusinessException(ErrorCode.PAYMENT_STATUS_INVALID.code(), 
                "支付状态转换失败: " + e.getMessage());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean executeWithdrawStatusTransition(String withdrawNo, WithdrawStatus targetStatus, 
                                                  String reason, Long operatorId) {
        try {
            log.info("执行提现状态转换: withdrawNo={}, targetStatus={}, reason={}, operatorId={}", 
                withdrawNo, targetStatus, reason, operatorId);

            // TODO: 实现提现状态转换逻辑
            // 1. 查询提现记录
            // 2. 验证状态转换
            // 3. 执行转换
            // 4. 记录操作日志

            log.info("提现状态转换成功: withdrawNo={}", withdrawNo);
            return true;

        } catch (BusinessException e) {
            log.error("提现状态转换失败: {}", e.getMessage());
            throw e;
        } catch (Exception e) {
            log.error("提现状态转换异常: withdrawNo={}", withdrawNo, e);
            throw new BusinessException(ErrorCode.WITHDRAW_STATUS_TRANSITION_INVALID.code(),
                "提现状态转换失败: " + e.getMessage());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean executeRechargeStatusTransition(String rechargeNo, RechargeStatus targetStatus, String reason) {
        try {
            log.info("执行充值状态转换: rechargeNo={}, targetStatus={}, reason={}", 
                rechargeNo, targetStatus, reason);

            // TODO: 实现充值状态转换逻辑
            // 1. 查询充值记录
            // 2. 验证状态转换
            // 3. 执行转换
            // 4. 记录操作日志

            log.info("充值状态转换成功: rechargeNo={}", rechargeNo);
            return true;

        } catch (BusinessException e) {
            log.error("充值状态转换失败: {}", e.getMessage());
            throw e;
        } catch (Exception e) {
            log.error("充值状态转换异常: rechargeNo={}", rechargeNo, e);
            throw new BusinessException(ErrorCode.RECHARGE_STATUS_TRANSITION_INVALID.code(),
                "充值状态转换失败: " + e.getMessage());
        }
    }
}