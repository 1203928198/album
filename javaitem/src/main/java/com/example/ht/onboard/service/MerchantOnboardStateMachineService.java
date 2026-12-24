package com.example.ht.onboard.service;

import com.example.ht.onboard.entity.MerchantOnboard;
import com.example.ht.onboard.dto.OnboardStatusTransitionDTO;

/**
 * 商家进件状态机管理服务接口
 * 
 * @author ht
 * @since 2024-01-01
 */
public interface MerchantOnboardStateMachineService {

    /**
     * 状态常量定义
     */
    interface Status {
        /** 已提交，待审核 */
        String SUBMITTED = "SUBMITTED";
        /** 审核中 */
        String PENDING = "PENDING";
        /** 审核通过 */
        String APPROVED = "APPROVED";
        /** 审核拒绝 */
        String REJECTED = "REJECTED";
        /** 补件中 */
        String SUPPLEMENTING = "SUPPLEMENTING";
        /** 已冻结 */
        String FROZEN = "FROZEN";
    }

    // 兼容别名（为现有调用保留）：直接暴露顶层常量映射到 Status
    String STATUS_SUBMITTED = Status.SUBMITTED;
    String STATUS_PENDING = Status.PENDING;
    String STATUS_APPROVED = Status.APPROVED;
    String STATUS_REJECTED = Status.REJECTED;
    String STATUS_SUPPLEMENTING = Status.SUPPLEMENTING;
    String STATUS_FROZEN = Status.FROZEN;

    /**
     * 审核拒绝原因枚举
     */
    interface RejectReason {
        /** 资料不完整 */
        String INCOMPLETE_MATERIALS = "INCOMPLETE_MATERIALS";
        /** 资料不清晰 */
        String UNCLEAR_MATERIALS = "UNCLEAR_MATERIALS";
        /** 证件过期 */
        String EXPIRED_CERTIFICATE = "EXPIRED_CERTIFICATE";
        /** 信息不匹配 */
        String INFO_MISMATCH = "INFO_MISMATCH";
        /** 行业受限 */
        String RESTRICTED_INDUSTRY = "RESTRICTED_INDUSTRY";
        /** 风险用户 */
        String RISK_USER = "RISK_USER";
        /** 其他原因 */
        String OTHER = "OTHER";
    }

    /**
     * 校验状态转换是否合法
     * 
     * @param currentStatus 当前状态
     * @param targetStatus 目标状态
     * @return 是否可以转换
     */
    boolean canTransition(String currentStatus, String targetStatus);

    /**
     * 执行状态转换
     * 
     * @param onboard 进件实体
     * @param targetStatus 目标状态
     * @param transitionDTO 转换参数
     * @return 转换是否成功
     */
    boolean executeTransition(MerchantOnboard onboard, String targetStatus, OnboardStatusTransitionDTO transitionDTO);

    /**
     * 获取状态的中文描述
     * 
     * @param status 状态码
     * @return 中文描述
     */
    String getStatusDescription(String status);

    /**
     * 获取拒绝原因的中文描述
     * 
     * @param reasonCode 拒绝原因码
     * @return 中文描述
     */
    String getRejectReasonDescription(String reasonCode);

    /**
     * 检查状态是否为终态
     * 
     * @param status 状态码
     * @return 是否为终态
     */
    boolean isFinalStatus(String status);

    /**
     * 检查状态是否可以补件
     * 
     * @param status 状态码
     * @return 是否可以补件
     */
    boolean canSupplement(String status);

    /**
     * 提交进件申请后的状态初始化
     * 
     * @param onboard 进件实体
     */
    void initializeStatus(MerchantOnboard onboard);

    /**
     * 审核通过后的后置处理
     * 
     * @param onboard 进件实体
     */
    void handleApprovalSuccess(MerchantOnboard onboard);

    /**
     * 审核拒绝后的后置处理
     * 
     * @param onboard 进件实体
     * @param rejectReason 拒绝原因
     * @param rejectComment 拒绝备注
     */
    void handleRejection(MerchantOnboard onboard, String rejectReason, String rejectComment);
}