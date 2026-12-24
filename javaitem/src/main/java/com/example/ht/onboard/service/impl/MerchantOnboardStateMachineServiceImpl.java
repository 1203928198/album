package com.example.ht.onboard.service.impl;

import com.example.ht.onboard.dto.OnboardStatusTransitionDTO;
import com.example.ht.onboard.entity.MerchantOnboard;
import com.example.ht.onboard.service.MerchantOnboardStateMachineService;
import com.example.ht.onboard.service.PaymentChannelMappingService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * 商家进件状态机管理服务实现类
 * 
 * @author ht
 * @since 2024-01-01
 */
@Slf4j
@org.springframework.context.annotation.Primary
@Service
public class MerchantOnboardStateMachineServiceImpl implements MerchantOnboardStateMachineService {
    
    private final PaymentChannelMappingService paymentChannelMappingService;
    
    public MerchantOnboardStateMachineServiceImpl(PaymentChannelMappingService paymentChannelMappingService) {
        this.paymentChannelMappingService = paymentChannelMappingService;
    }
    
    /**
     * 状态转换映射表
     * Key: 当前状态, Value: 可转换的目标状态列表
     */
    private static final Map<String, Set<String>> STATE_TRANSITION_MAP = new HashMap<>();
    
    /**
     * 状态描述映射
     */
    private static final Map<String, String> STATUS_DESCRIPTION_MAP = new HashMap<>();
    
    /**
     * 拒绝原因描述映射
     */
    private static final Map<String, String> REJECT_REASON_DESCRIPTION_MAP = new HashMap<>();
    
    /**
     * 终态集合
     */
    private static final Set<String> FINAL_STATUSES = new HashSet<>();
    
    /**
     * 可补件状态集合
     */
    private static final Set<String> SUPPLEMENTABLE_STATUSES = new HashSet<>();
    
    static {
        // 初始化状态转换规则
        initStateTransitionMap();
        
        // 初始化状态描述
        initStatusDescriptionMap();
        
        // 初始化拒绝原因描述
        initRejectReasonDescriptionMap();
        
        // 初始化终态
        initFinalStatuses();
        
        // 初始化可补件状态
        initSupplementableStatuses();
    }
    
    private static void initStateTransitionMap() {
        // SUBMITTED -> PENDING, REJECTED
        STATE_TRANSITION_MAP.put(Status.SUBMITTED, new java.util.HashSet<>(java.util.Arrays.asList(Status.PENDING, Status.REJECTED)));

        // PENDING -> APPROVED, REJECTED, SUPPLEMENTING
        STATE_TRANSITION_MAP.put(Status.PENDING, new java.util.HashSet<>(java.util.Arrays.asList(Status.APPROVED, Status.REJECTED, Status.SUPPLEMENTING)));

        // REJECTED -> SUBMITTED (重新申请), FROZEN
        STATE_TRANSITION_MAP.put(Status.REJECTED, new java.util.HashSet<>(java.util.Arrays.asList(Status.SUBMITTED, Status.FROZEN)));

        // SUPPLEMENTING -> SUBMITTED (补件完成重新提交)
        STATE_TRANSITION_MAP.put(Status.SUPPLEMENTING, new java.util.HashSet<>(java.util.Arrays.asList(Status.SUBMITTED)));

        // APPROVED -> FROZEN (特殊情况下可冻结)
        STATE_TRANSITION_MAP.put(Status.APPROVED, new java.util.HashSet<>(java.util.Arrays.asList(Status.FROZEN)));

        // FROZEN -> APPROVED (解冻), REJECTED (永久拒绝)
        STATE_TRANSITION_MAP.put(Status.FROZEN, new java.util.HashSet<>(java.util.Arrays.asList(Status.APPROVED, Status.REJECTED)));
    }
    
    private static void initStatusDescriptionMap() {
        STATUS_DESCRIPTION_MAP.put(Status.SUBMITTED, "已提交");
        STATUS_DESCRIPTION_MAP.put(Status.PENDING, "审核中");
        STATUS_DESCRIPTION_MAP.put(Status.APPROVED, "审核通过");
        STATUS_DESCRIPTION_MAP.put(Status.REJECTED, "审核拒绝");
        STATUS_DESCRIPTION_MAP.put(Status.SUPPLEMENTING, "补件中");
        STATUS_DESCRIPTION_MAP.put(Status.FROZEN, "已冻结");
    }
    
    private static void initRejectReasonDescriptionMap() {
        REJECT_REASON_DESCRIPTION_MAP.put(RejectReason.INCOMPLETE_MATERIALS, "资料不完整");
        REJECT_REASON_DESCRIPTION_MAP.put(RejectReason.UNCLEAR_MATERIALS, "资料不清晰");
        REJECT_REASON_DESCRIPTION_MAP.put(RejectReason.EXPIRED_CERTIFICATE, "证件已过期");
        REJECT_REASON_DESCRIPTION_MAP.put(RejectReason.INFO_MISMATCH, "信息不匹配");
        REJECT_REASON_DESCRIPTION_MAP.put(RejectReason.RESTRICTED_INDUSTRY, "行业受限");
        REJECT_REASON_DESCRIPTION_MAP.put(RejectReason.RISK_USER, "风险用户");
        REJECT_REASON_DESCRIPTION_MAP.put(RejectReason.OTHER, "其他原因");
    }
    
    private static void initFinalStatuses() {
        FINAL_STATUSES.add(Status.APPROVED);
        FINAL_STATUSES.add(Status.FROZEN);
    }
    
    private static void initSupplementableStatuses() {
        SUPPLEMENTABLE_STATUSES.add(Status.REJECTED);
        SUPPLEMENTABLE_STATUSES.add(Status.SUPPLEMENTING);
    }
    
    @Override
    public boolean canTransition(String currentStatus, String targetStatus) {
        if (currentStatus == null || targetStatus == null) {
            return false;
        }
        
        Set<String> allowedTargets = STATE_TRANSITION_MAP.get(currentStatus);
        if (allowedTargets == null) {
            log.warn("未定义的当前状态: {}", currentStatus);
            return false;
        }
        
        boolean canTransition = allowedTargets.contains(targetStatus);
        log.debug("状态转换检查: {} -> {}, 结果: {}", currentStatus, targetStatus, canTransition);
        
        return canTransition;
    }
    
    @Override
    public boolean executeTransition(MerchantOnboard onboard, String targetStatus, OnboardStatusTransitionDTO transitionDTO) {
        if (onboard == null || targetStatus == null) {
            log.error("状态转换参数错误: onboard={}, targetStatus={}", onboard, targetStatus);
            return false;
        }
        
        String currentStatus = onboard.getStatus();
        
        // 检查状态转换是否合法
        if (!canTransition(currentStatus, targetStatus)) {
            log.error("非法状态转换: {} -> {}", currentStatus, targetStatus);
            return false;
        }
        
        log.info("执行状态转换: applyNo={}, {} -> {}, operator={}", 
                onboard.getApplyNo(), currentStatus, targetStatus, 
                transitionDTO != null ? transitionDTO.getOperatorId() : "SYSTEM");
        
        // 更新状态
        onboard.setStatus(targetStatus);
        onboard.setUpdateTime(new Date());
        
        // 根据目标状态执行相应的业务逻辑
        switch (targetStatus) {
            case Status.PENDING:
                handlePendingStatus(onboard, transitionDTO);
                break;
            case Status.APPROVED:
                handleApprovalSuccess(onboard, transitionDTO);
                if (transitionDTO != null) {
                    if (transitionDTO.getMerchantNo() != null) {
                        // 可以在这里设置商户号到其他字段或关联表
                        log.info("设置商户号: applyNo={}, merchantNo={}", onboard.getApplyNo(), transitionDTO.getMerchantNo());
                    }
                    if (transitionDTO.getChannelMask() != null) {
                        onboard.setChannelMask(transitionDTO.getChannelMask());
                        log.info("设置渠道掩码: applyNo={}, channelMask={}", onboard.getApplyNo(), transitionDTO.getChannelMask());
                    }
                }
                break;
            case Status.REJECTED:
                if (transitionDTO != null) {
                    handleRejection(onboard, transitionDTO.getRejectReasonCode(), transitionDTO.getComment());
                }
                break;
            case Status.SUPPLEMENTING:
                handleSupplementingStatus(onboard, transitionDTO);
                break;
            case Status.FROZEN:
                handleFrozenStatus(onboard, transitionDTO);
                break;
        }
        
        return true;
    }
    
    @Override
    public String getStatusDescription(String status) {
        return STATUS_DESCRIPTION_MAP.getOrDefault(status, "未知状态");
    }
    
    @Override
    public String getRejectReasonDescription(String reasonCode) {
        return REJECT_REASON_DESCRIPTION_MAP.getOrDefault(reasonCode, "未知原因");
    }
    
    @Override
    public boolean isFinalStatus(String status) {
        return FINAL_STATUSES.contains(status);
    }
    
    @Override
    public boolean canSupplement(String status) {
        return SUPPLEMENTABLE_STATUSES.contains(status);
    }
    
    @Override
    public void initializeStatus(MerchantOnboard onboard) {
        onboard.setStatus(Status.SUBMITTED);
        onboard.setChannelMask(0);
        log.info("初始化进件状态: applyNo={}, status={}", onboard.getApplyNo(), Status.SUBMITTED);
    }
    
    @Override
    public void handleApprovalSuccess(MerchantOnboard onboard) {
        handleApprovalSuccess(onboard, null);
    }
    
    /**
     * 处理审核通过（带参数）
     */
    public void handleApprovalSuccess(MerchantOnboard onboard, OnboardStatusTransitionDTO transitionDTO) {
        log.info("处理审核通过: applyNo={}", onboard.getApplyNo());
        
        // 清除拒绝原因
        onboard.setRejectReason(null);
        
        // 如果有渠道请求，开通支付渠道
        if (transitionDTO != null && transitionDTO.getChannelMask() != null && transitionDTO.getChannelMask() > 0) {
            try {
                PaymentChannelMappingService.MerchantChannelResult channelResult = 
                    paymentChannelMappingService.enableMerchantChannels(
                        onboard.getMerchantNo(), 
                        onboard.getApplyNo(), 
                        transitionDTO.getChannelMask(), 
                        onboard.getMerchantType()
                    );
                
                if (channelResult.isSuccess()) {
                    // 更新实际开通的渠道掩码
                    onboard.setChannelMask(channelResult.getApprovedChannelMask());
                    log.info("支付渠道开通成功: applyNo={}, 原始掩码={}, 实际掩码={}, 开通渠道={}", 
                        onboard.getApplyNo(), transitionDTO.getChannelMask(), 
                        channelResult.getApprovedChannelMask(), channelResult.getEnabledChannels());
                } else {
                    log.error("支付渠道开通失败: applyNo={}, 原因={}", 
                        onboard.getApplyNo(), channelResult.getMessage());
                    // 开通失败但不影响审核通过状态，只记录日志
                }
            } catch (Exception e) {
                log.error("开通支付渠道异常: applyNo={}", onboard.getApplyNo(), e);
            }
        }
        
        // 记录审核通过日志
        log.info("商家进件审核通过: applyNo={}, merchantName={}", 
                onboard.getApplyNo(), onboard.getMerchantName());
    }
    
    @Override
    public void handleRejection(MerchantOnboard onboard, String rejectReason, String rejectComment) {
        log.info("处理审核拒绝: applyNo={}, reason={}", onboard.getApplyNo(), rejectReason);
        
        // 构建拒绝原因
        StringBuilder reasonBuilder = new StringBuilder();
        if (rejectReason != null) {
            String reasonDesc = getRejectReasonDescription(rejectReason);
            reasonBuilder.append(reasonDesc);
        }
        if (rejectComment != null && !rejectComment.trim().isEmpty()) {
            if (reasonBuilder.length() > 0) {
                reasonBuilder.append(": ");
            }
            reasonBuilder.append(rejectComment);
        }
        
        onboard.setRejectReason(reasonBuilder.toString());
        
        // 清除渠道掩码
        onboard.setChannelMask(0);
        
        // 这里可以添加审核拒绝后的业务逻辑
        // 例如：发送拒绝通知、记录拒绝原因等
        
        // 记录审核拒绝日志
        log.info("商家进件审核拒绝: applyNo={}, reason={}", 
                onboard.getApplyNo(), onboard.getRejectReason());
    }
    
    /**
     * 处理待审核状态
     */
    private void handlePendingStatus(MerchantOnboard onboard, OnboardStatusTransitionDTO transitionDTO) {
        log.info("进入待审核状态: applyNo={}", onboard.getApplyNo());
        // 可以在这里添加进入待审核状态的业务逻辑
    }
    
    /**
     * 处理补件状态
     */
    private void handleSupplementingStatus(MerchantOnboard onboard, OnboardStatusTransitionDTO transitionDTO) {
        log.info("进入补件状态: applyNo={}", onboard.getApplyNo());
        // 可以在这里添加补件状态的业务逻辑
        // 例如：通知商家补充资料等
    }
    
    /**
     * 处理冻结状态
     */
    private void handleFrozenStatus(MerchantOnboard onboard, OnboardStatusTransitionDTO transitionDTO) {
        log.info("账户被冻结: applyNo={}", onboard.getApplyNo());
        
        // 冻结时清除渠道掩码
        onboard.setChannelMask(0);
        
        // 可以在这里添加账户冻结的业务逻辑
        // 例如：停止相关支付能力等
    }
}