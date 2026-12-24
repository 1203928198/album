package com.example.ht.service;

import com.example.ht.dto.ProductAuditDTO;
import com.example.ht.entity.ProductAudit;

import java.util.List;
import java.util.Map;

/**
 * 商品审核服务接口
 * 
 * @author ht
 * @since 2024-01-01
 */
public interface ProductAuditService {

    /**
     * 提交商品审核
     * 
     * @param productId 商品ID
     * @return 审核记录ID
     */
    Long submitAudit(Long productId);

    /**
     * 审核商品
     * 
     * @param auditId 审核ID
     * @param auditorId 审核人ID
     * @param auditStatus 审核状态
     * @param auditComment 审核意见
     * @param violationType 违规类型（审核拒绝时）
     * @param violationReason 违规原因（审核拒绝时）
     * @return 是否成功
     */
    boolean auditProduct(Long auditId, Long auditorId, Integer auditStatus, 
                        String auditComment, Integer violationType, String violationReason);

    /**
     * 获取商品审核记录
     * 
     * @param productId 商品ID
     * @return 审核记录列表
     */
    List<ProductAudit> getAuditHistory(Long productId);

    /**
     * 获取待审核商品列表
     * 
     * @return 待审核商品列表
     */
    List<ProductAuditDTO> getPendingAudits();

    /**
     * 获取违规文案模板
     * 
     * @param violationType 违规类型
     * @return 违规文案
     */
    String getViolationTemplate(String violationType);

    /**
     * 获取审核统计信息
     * 
     * @return 审核统计
     */
    Map<String, Object> getAuditStatistics();

    /**
     * 检查商品是否需要审核
     * 
     * @param productId 商品ID
     * @return 是否需要审核
     */
    boolean isAuditRequired(Long productId);

    /**
     * 自动检测商品违规内容
     * 
     * @param productId 商品ID
     * @return 检测结果
     */
    Map<String, Object> autoDetectViolation(Long productId);
}