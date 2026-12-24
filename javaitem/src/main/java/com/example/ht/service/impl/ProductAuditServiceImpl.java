package com.example.ht.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.config.ViolationTemplateConfig;
import com.example.ht.dto.ProductAuditDTO;
import com.example.ht.product.entity.Product;
import com.example.ht.entity.ProductAudit;
import com.example.ht.user.entity.User;
import com.example.ht.exception.BusinessException;
import com.example.ht.mapper.ProductAuditMapper;
import com.example.ht.product.mapper.ProductMapper;
import com.example.ht.shopstat.event.ShopStatProductChangedEvent;
import com.example.ht.product.service.ProductDocIndexService;
import com.example.ht.service.ProductAuditService;
import com.example.ht.user.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.Pattern;

/**
 * 商品审核服务实现类
 * 
 * @author ht
 * @since 2024-01-01
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProductAuditServiceImpl implements ProductAuditService {

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    
    private final ProductAuditMapper productAuditMapper;
    private final ProductMapper productMapper;
    private final UserService userService;
    private final ViolationTemplateConfig violationTemplateConfig;
    private final ApplicationEventPublisher eventPublisher;
    private final ProductDocIndexService productDocIndexService;

    // 敏感词列表（简化版，实际项目中应该从配置或数据库读取）
    private static final List<String> SENSITIVE_WORDS = Arrays.asList(
        "假货", "盗版", "走私", "违禁", "毒品", "枪支", "爆炸", "政治", "色情", "赌博"
    );

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long submitAudit(Long productId) {
        log.info("提交商品审核: productId={}", productId);

        // 检查商品是否存在
        Product product = productMapper.selectById(productId);
        if (product == null) {
            throw new BusinessException(6001, "商品不存在");
        }

        // 检查是否已有待审核记录
        ProductAudit existingAudit = productAuditMapper.selectLatestByProductId(productId);
        if (existingAudit != null && existingAudit.getAuditStatus() == 0) {
            log.info("商品已有待审核记录: productId={}, auditId={}", productId, existingAudit.getId());
            return existingAudit.getId();
        }

        // 创建审核记录
        ProductAudit audit = new ProductAudit();
        audit.setProductId(productId);
        audit.setAuditStatus(0); // 待审核
        audit.setCreateTime(LocalDateTime.now());
        audit.setUpdateTime(LocalDateTime.now());

        // 自动检测违规内容
        Map<String, Object> detectionResult = autoDetectViolation(productId);
        audit.setDetectionResult(detectionResult.toString());

        // 保存审核记录
        productAuditMapper.insert(audit);

        log.info("商品审核记录创建成功: productId={}, auditId={}", productId, audit.getId());
        return audit.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean auditProduct(Long auditId, Long auditorId, Integer auditStatus, 
                               String auditComment, Integer violationType, String violationReason) {
        log.info("审核商品: auditId={}, auditorId={}, auditStatus={}", auditId, auditorId, auditStatus);

        ProductAudit audit = productAuditMapper.selectById(auditId);
        if (audit == null) {
            throw new BusinessException(404, "审核记录不存在");
        }

        if (audit.getAuditStatus() != 0) {
            throw new BusinessException(409, "该商品已完成审核");
        }

        // 更新审核记录
        audit.setAuditStatus(auditStatus);
        audit.setAuditorId(auditorId);
        audit.setAuditTime(LocalDateTime.now());
        audit.setAuditComment(auditComment);
        audit.setUpdateTime(LocalDateTime.now());

        if (auditStatus == 2) { // 审核拒绝
            audit.setViolationType(violationType);
            if (StringUtils.hasText(violationReason)) {
                audit.setViolationReason(violationReason);
            } else {
                // 使用模板生成违规原因
                String templateReason = getViolationTemplate(getViolationTypeText(violationType));
                audit.setViolationReason(templateReason);
            }
        }

        productAuditMapper.updateById(audit);

        // 更新商品状态
        Product product = productMapper.selectById(audit.getProductId());
        if (product != null) {
            boolean wasPublished = Integer.valueOf(1).equals(product.getStatus());
            if (auditStatus == 1) { // 审核通过
                product.setStatus(1); // 已发布
            } else if (auditStatus == 2) { // 审核拒绝
                product.setStatus(0); // 草稿状态
            }
            product.setUpdateTime(LocalDateTime.now());
            productMapper.updateById(product);
            boolean isPublished = Integer.valueOf(1).equals(product.getStatus());
            eventPublisher.publishEvent(new ShopStatProductChangedEvent(
                    product.getCreateUserId(),
                    product.getId(),
                    0L,
                    (isPublished ? 1L : 0L) - (wasPublished ? 1L : 0L),
                    isPublished));
            productDocIndexService.updateStatusByProductId(product.getId(), product.getStatus());
        }

        log.info("商品审核完成: auditId={}, auditStatus={}", auditId, auditStatus);
        return true;
    }

    @Override
    public List<ProductAudit> getAuditHistory(Long productId) {
        return productAuditMapper.selectByProductId(productId);
    }

    @Override
    public List<ProductAuditDTO> getPendingAudits() {
        List<ProductAudit> audits = productAuditMapper.selectPendingAudits();
        List<ProductAuditDTO> result = new ArrayList<>();

        for (ProductAudit audit : audits) {
            ProductAuditDTO dto = convertToDTO(audit);
            result.add(dto);
        }

        return result;
    }

    @Override
    public String getViolationTemplate(String violationType) {
        ViolationTemplateConfig.ViolationTemplate template = violationTemplateConfig.getTemplate(violationType);
        if (template != null) {
            StringBuilder sb = new StringBuilder();
            sb.append(template.getDescription());
            if (template.getReasons() != null && !template.getReasons().isEmpty()) {
                sb.append("具体原因：");
                for (String reason : template.getReasons()) {
                    sb.append(reason).append("；");
                }
            }
            if (StringUtils.hasText(template.getSuggestion())) {
                sb.append("修改建议：").append(template.getSuggestion());
            }
            return sb.toString();
        }
        return "商品存在违规内容，请修改后重新提交审核";
    }

    @Override
    public Map<String, Object> getAuditStatistics() {
        Map<String, Object> result = new HashMap<>();

        // 审核状态统计
        List<Map<String, Object>> statusStats = productAuditMapper.selectAuditStatistics();
        Map<String, Integer> statusMap = new HashMap<>();
        statusMap.put("pending", 0);
        statusMap.put("approved", 0);
        statusMap.put("rejected", 0);

        for (Map<String, Object> stat : statusStats) {
            Integer status = (Integer) stat.get("audit_status");
            Long count = (Long) stat.get("count");
            
            switch (status) {
                case 0:
                    statusMap.put("pending", count.intValue());
                    break;
                case 1:
                    statusMap.put("approved", count.intValue());
                    break;
                case 2:
                    statusMap.put("rejected", count.intValue());
                    break;
            }
        }

        result.put("statusStatistics", statusMap);

        // 违规类型统计
        List<Map<String, Object>> violationStats = productAuditMapper.selectViolationStatistics();
        result.put("violationStatistics", violationStats);

        // 审核人员统计
        List<Map<String, Object>> auditorStats = productAuditMapper.selectAuditorStatistics();
        result.put("auditorStatistics", auditorStats);

        // 今日审核数量
        long todayCount = productAuditMapper.selectCount(new LambdaQueryWrapper<ProductAudit>()
                .ge(ProductAudit::getCreateTime, LocalDateTime.now().toLocalDate().atStartOfDay()));
        result.put("todayAuditCount", todayCount);

        return result;
    }

    @Override
    public boolean isAuditRequired(Long productId) {
        // 检查商品是否需要审核
        Product product = productMapper.selectById(productId);
        if (product == null) {
            return false;
        }

        // 简单规则：如果是发布状态且没有通过审核，则需要审核
        if (product.getStatus() == 1) {
            ProductAudit latestAudit = productAuditMapper.selectLatestByProductId(productId);
            return latestAudit == null || latestAudit.getAuditStatus() != 1;
        }

        return false;
    }

    @Override
    public Map<String, Object> autoDetectViolation(Long productId) {
        Map<String, Object> result = new HashMap<>();
        List<String> violations = new ArrayList<>();

        Product product = productMapper.selectById(productId);
        if (product == null) {
            result.put("violations", violations);
            result.put("needManualReview", false);
            return result;
        }

        // 检测商品名称
        if (StringUtils.hasText(product.getName())) {
            if (containsSensitiveWords(product.getName())) {
                violations.add("商品名称包含敏感词汇");
            }
            if (product.getName().length() > 200) {
                violations.add("商品名称过长");
            }
        }

        // 检测商品描述
        if (StringUtils.hasText(product.getDescription())) {
            if (containsSensitiveWords(product.getDescription())) {
                violations.add("商品描述包含敏感词汇");
            }
        }

        // 检测价格
        if (product.getPrice() != null) {
            if (product.getPriceNum().doubleValue() <= 0) {
                violations.add("商品价格无效");
            }
            if (product.getPriceNum().doubleValue() > 999999) {
                violations.add("商品价格过高");
            }
        }

        result.put("violations", violations);
        result.put("needManualReview", !violations.isEmpty());
        result.put("detectionTime", LocalDateTime.now().format(FORMATTER));

        return result;
    }

    /**
     * 检测文本是否包含敏感词
     */
    private boolean containsSensitiveWords(String text) {
        if (!StringUtils.hasText(text)) {
            return false;
        }
        
        for (String word : SENSITIVE_WORDS) {
            if (text.toLowerCase().contains(word.toLowerCase())) {
                return true;
            }
        }
        return false;
    }

    /**
     * 转换为DTO
     */
    private ProductAuditDTO convertToDTO(ProductAudit audit) {
        ProductAuditDTO dto = new ProductAuditDTO();
        BeanUtils.copyProperties(audit, dto);

        // 设置审核状态文本
        dto.setAuditStatusText(getAuditStatusText(audit.getAuditStatus()));

        // 设置违规类型文本
        if (audit.getViolationType() != null) {
            dto.setViolationTypeText(getViolationTypeText(audit.getViolationType()));
        }

        // 格式化时间
        if (audit.getCreateTime() != null) {
            dto.setCreateTime(audit.getCreateTime().format(FORMATTER));
        }
        if (audit.getAuditTime() != null) {
            dto.setAuditTime(audit.getAuditTime().format(FORMATTER));
        }

        // 获取商品信息
        Product product = productMapper.selectById(audit.getProductId());
        if (product != null) {
            dto.setProductName(product.getName());
            dto.setProductDescription(product.getDescription());
            dto.setProductPrice(product.getPrice() != null ? product.getPrice().toString() : "");
            dto.setCreateUserId(product.getCreateUserId());

            // 获取商品图片（取第一张）
            if (StringUtils.hasText(product.getImageList())) {
                // 简化处理，实际应该解析JSON
                dto.setProductImage(product.getImageList());
            }

            // 获取创建者信息
            if (product.getCreateUserId() != null) {
                User createUser = userService.getById(product.getCreateUserId());
                if (createUser != null) {
                    dto.setCreateUserNickname(createUser.getNickname());
                }
            }
        }

        // 获取审核人信息
        if (audit.getAuditorId() != null) {
            User auditor = userService.getById(audit.getAuditorId());
            if (auditor != null) {
                dto.setAuditorNickname(auditor.getNickname());
            }
        }

        return dto;
    }

    /**
     * 获取审核状态文本
     */
    private String getAuditStatusText(Integer status) {
        if (status == null) return "未知";
        switch (status) {
            case 0: return "待审核";
            case 1: return "审核通过";
            case 2: return "审核拒绝";
            default: return "未知";
        }
    }

    /**
     * 获取违规类型文本
     */
    private String getViolationTypeText(Integer type) {
        if (type == null) return "";
        switch (type) {
            case 1: return "title";
            case 2: return "image";
            case 3: return "description";
            case 4: return "price";
            case 5: return "category";
            default: return "other";
        }
    }
}
