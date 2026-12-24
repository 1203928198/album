package com.example.ht.service;

import com.example.ht.common.ErrorCode;
import com.example.ht.enums.RechargeStatus;
import com.example.ht.enums.WithdrawStatus;
import com.example.ht.exception.BusinessException;
import com.example.ht.payment.enums.PaymentStatus;

/**
 * 状态机管理服务
 * 统一处理支付、提现、充值的状态转换逻辑
 * 
 * @author ht
 */
public interface StateMachineService {
    
    /**
     * 校验支付状态转换是否合法
     * 
     * @param currentStatus 当前状态
     * @param targetStatus 目标状态
     * @throws BusinessException 状态转换不合法时抛出异常
     */
    void validatePaymentStatusTransition(PaymentStatus currentStatus, PaymentStatus targetStatus);
    
    /**
     * 校验提现状态转换是否合法
     * 
     * @param currentStatus 当前状态
     * @param targetStatus 目标状态
     * @throws BusinessException 状态转换不合法时抛出异常
     */
    void validateWithdrawStatusTransition(WithdrawStatus currentStatus, WithdrawStatus targetStatus);
    
    /**
     * 校验充值状态转换是否合法
     * 
     * @param currentStatus 当前状态
     * @param targetStatus 目标状态
     * @throws BusinessException 状态转换不合法时抛出异常
     */
    void validateRechargeStatusTransition(RechargeStatus currentStatus, RechargeStatus targetStatus);
    
    /**
     * 执行支付状态转换
     * 
     * @param payOrderNo 支付订单号
     * @param targetStatus 目标状态
     * @param reason 转换原因
     * @return 是否转换成功
     */
    boolean executePaymentStatusTransition(String payOrderNo, PaymentStatus targetStatus, String reason);
    
    /**
     * 执行提现状态转换
     * 
     * @param withdrawNo 提现单号
     * @param targetStatus 目标状态
     * @param reason 转换原因
     * @param operatorId 操作人ID
     * @return 是否转换成功
     */
    boolean executeWithdrawStatusTransition(String withdrawNo, WithdrawStatus targetStatus, String reason, Long operatorId);
    
    /**
     * 执行充值状态转换
     * 
     * @param rechargeNo 充值单号
     * @param targetStatus 目标状态
     * @param reason 转换原因
     * @return 是否转换成功
     */
    boolean executeRechargeStatusTransition(String rechargeNo, RechargeStatus targetStatus, String reason);
}