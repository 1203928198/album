package com.example.ht.product.service.impl;

import com.example.ht.textregex.TextRegexConfigService;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.ht.common.ErrorCode;
import com.example.ht.exception.BusinessException;
import com.example.ht.product.dto.*;
import com.example.ht.product.entity.BatchTransferRule;
import com.example.ht.product.mapper.BatchTransferRuleMapper;
import com.example.ht.product.service.BatchTransferRuleService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class BatchTransferRuleServiceImpl extends ServiceImpl<BatchTransferRuleMapper, BatchTransferRule>
        implements BatchTransferRuleService {
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private TextRegexConfigService textRegexConfigService;

    private java.util.List<java.util.regex.Pattern> textPatterns(String group, java.util.List<java.util.regex.Pattern> defaults) {
        return textRegexConfigService == null ? defaults : textRegexConfigService.patterns(group, defaults);
    }

    private final BatchTransferRuleMapper batchTransferRuleMapper;

    @Override
    public BatchTransferRuleDTO getUserBatchTransferRule(Long userId) {
        LambdaQueryWrapper<BatchTransferRule> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(BatchTransferRule::getUserId, userId)
                .last("LIMIT 1");

        BatchTransferRule rule = batchTransferRuleMapper.selectOne(queryWrapper);
        if (rule == null) {
            // 如果没有规则，创建一条默认规则
            rule = createDefaultRule(userId);
        }

        return convertToDTO(rule);
    }

    @Override
    @Transactional
    public Long saveOrUpdateBatchTransferRule(Long userId, BatchTransferRuleDTO ruleDTO) {
        try {
            // 查询现有规则
            LambdaQueryWrapper<BatchTransferRule> queryWrapper = new LambdaQueryWrapper<>();
            queryWrapper.eq(BatchTransferRule::getUserId, userId);

            BatchTransferRule rule = batchTransferRuleMapper.selectOne(queryWrapper);

            if (rule == null) {
                // 创建新规则
                rule = new BatchTransferRule();
                rule.setUserId(userId);
                rule.setCreateTime(LocalDateTime.now());
            }

            // 更新规则属性
            updateRuleFromDTO(rule, ruleDTO);
            rule.setUpdateTime(LocalDateTime.now());

            if (rule.getId() == null) {
                batchTransferRuleMapper.insert(rule);
            } else {
                batchTransferRuleMapper.updateById(rule);
            }

            log.info("保存批量转存规则成功 - 用户ID: {}, 规则ID: {}", userId, rule.getId());
            return rule.getId();

        } catch (Exception e) {
            log.error("保存批量转存规则失败", e);
            throw new BusinessException(ErrorCode.BAD_REQUEST, "保存失败: " + e.getMessage());
        }
    }

    @Override
    @Transactional
    public boolean deleteBatchTransferRule(Long userId) {
        LambdaQueryWrapper<BatchTransferRule> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(BatchTransferRule::getUserId, userId);

        int result = batchTransferRuleMapper.delete(queryWrapper);
        return result > 0;
    }

    @Override
    public void applyBatchTransferRule(com.example.ht.product.entity.Product product, BatchTransferRuleDTO rule) {
        if (rule == null || product == null) {
            return;
        }

        // 应用价格策略
        applyPriceStrategy(product, rule);

        // 应用可见性策略
        applyVisibilityStrategy(product, rule);

        // 应用文案规则
        applyTextRules(product, rule);

        // 应用库存设置
        applyInventorySettings(product, rule);

        // 应用批发设置
        applyWholesaleSettings(product, rule);
    }

    private void applyPriceStrategy(com.example.ht.product.entity.Product product, BatchTransferRuleDTO rule) {
        if (product.getPrice() == null) {
            return;
        }

        BigDecimal originalPrice = product.getPriceNum();

        if ("fixed".equals(rule.getPriceMarkupType()) && rule.getPriceMarkupValue() != null) {
            // 固定加价
            product.setPrice(originalPrice.add(rule.getPriceMarkupValue()).toString());
        } else if ("ratio".equals(rule.getPriceMarkupType()) && rule.getPriceMarkupValue() != null) {
            // 比例加价
            BigDecimal ratio = rule.getPriceMarkupValue().divide(new BigDecimal("100"), 4, RoundingMode.HALF_UP);
            BigDecimal increase = originalPrice.multiply(ratio);
            product.setPrice(originalPrice.add(increase).toString());
        }

        // 价格格式化
        if (product.getPrice() != null) {
            product.setPrice(product.getPriceNum().setScale(2, RoundingMode.HALF_UP).toString());
        }

        // 自动填充拿货价
        if (Boolean.TRUE.equals(rule.getAutoFillPrice1()) && product.getPrice1() == null) {
            // 拿货价默认为售价的70%
            product.setPrice1(product.getPriceNum().multiply(new BigDecimal("0.7")).setScale(2, RoundingMode.HALF_UP).toString());
        }
    }

    private void applyVisibilityStrategy(com.example.ht.product.entity.Product product, BatchTransferRuleDTO rule) {
        if (rule.getPrice1VisibleType() != null) {
            product.setPrice1Type(rule.getPrice1VisibleType());
        }
        if (rule.getPriceVisibleType() != null) {
            product.setPriceType(rule.getPriceVisibleType());
        }
        if (rule.getPrice2VisibleType() != null) {
            product.setPrice2Type(rule.getPrice2VisibleType());
        }
        if (rule.getPrice3VisibleType() != null) {
            product.setPrice3Type(rule.getPrice3VisibleType());
        }
        if (rule.getPrice4VisibleType() != null) {
            product.setPrice4Type(rule.getPrice4VisibleType());
        }
        if (StringUtils.hasText(rule.getViewerStrategy())) {
            product.setViewer(rule.getViewerStrategy());
        }
    }

    private void applyTextRulesLegacy(com.example.ht.product.entity.Product product, BatchTransferRuleDTO rule) {
        if (product.getDescription() == null) {
            return;
        }

        String description = product.getDescription();

        // 应用文本替换规则
        if (rule.getTextReplaceRules() != null && !rule.getTextReplaceRules().isEmpty()) {
            try {
                List<TextReplaceRuleDTO> replaceRules = JSONUtil.toList(
                        rule.getTextReplaceRules(), TextReplaceRuleDTO.class);

                for (TextReplaceRuleDTO ruleDTO : replaceRules) {
                    if (ruleDTO.getEnabled() != null && !ruleDTO.getEnabled()) {
                        continue; // 跳过禁用的规则
                    }
                    if (ruleDTO.getOriginalText() != null && ruleDTO.getReplaceText() != null) {
                        description = description.replace(
                                ruleDTO.getOriginalText(), ruleDTO.getReplaceText());
                    }
                }
            } catch (Exception e) {
                log.error("解析文本替换规则失败", e);
            }
        }

        // 应用追加规则
        if (rule.getTextAppendRules() != null && !rule.getTextAppendRules().isEmpty()) {
            try {
                TextAppendRuleDTO appendRule = JSONUtil.toBean(
                        rule.getTextAppendRules(), TextAppendRuleDTO.class);

                if (appendRule != null && appendRule.getEnabled() != null && appendRule.getEnabled()
                        && appendRule.getAppendText() != null) {
                    if ("begin".equals(appendRule.getPosition())) {
                        description = appendRule.getAppendText() + "\n" + description;
                    } else {
                        description = description + "\n" + appendRule.getAppendText();
                    }
                }
            } catch (Exception e) {
                log.error("解析文本追加规则失败", e);
            }
        }

        // 过滤联系方式
        if (Boolean.TRUE.equals(rule.getFilterContactInfo())) {
            description = filterContactInfo(description);
        }

        product.setDescription(description);
    }

    private void applyTextRules(com.example.ht.product.entity.Product product, BatchTransferRuleDTO rule) {
        if (product == null) {
            return;
        }

        String name = product.getName() == null ? "" : product.getName();
        String description = product.getDescription() == null ? "" : product.getDescription();
        List<TextReplaceRuleDTO> replaceRules = null;

        if (StringUtils.hasText(rule.getTextReplaceRules())) {
            try {
                replaceRules = JSONUtil.toList(rule.getTextReplaceRules(), TextReplaceRuleDTO.class);
                name = applyTextReplaceRules(name, replaceRules);
                description = applyTextReplaceRules(description, replaceRules);
            } catch (Exception e) {
                log.error("解析文本替换规则失败", e);
            }
        }

        if (StringUtils.hasText(rule.getTextAppendRules())) {
            try {
                TextAppendRuleDTO appendRule = JSONUtil.toBean(rule.getTextAppendRules(), TextAppendRuleDTO.class);
                name = applyTextAppendRule(name, appendRule);
                description = applyTextAppendRule(description, appendRule);
            } catch (Exception e) {
                log.error("解析文本追加规则失败", e);
            }
        }

        if (Boolean.TRUE.equals(rule.getFilterContactInfo())) {
            description = filterContactInfo(description);
        }

        product.setName(name);
        product.setDescription(description);
    }

    private String applyTextReplaceRules(String text, List<TextReplaceRuleDTO> replaceRules) {
        String result = text == null ? "" : text;
        if (replaceRules == null || replaceRules.isEmpty()) {
            return result;
        }

        for (TextReplaceRuleDTO ruleDTO : replaceRules) {
            if (ruleDTO == null || (ruleDTO.getEnabled() != null && !ruleDTO.getEnabled())) {
                continue;
            }
            String originalText = ruleDTO.getOriginalText();
            String replaceText = ruleDTO.getReplaceText();
            if (originalText == null || replaceText == null) {
                continue;
            }
            if (".*".equals(originalText) || "全文替换".equals(originalText)
                    || Boolean.TRUE.equals(ruleDTO.getIsFullReplace())) {
                return replaceText;
            }
            result = result.replace(originalText, replaceText);
        }
        return result;
    }

    private boolean hasFullReplaceRule(List<TextReplaceRuleDTO> replaceRules) {
        if (replaceRules == null || replaceRules.isEmpty()) {
            return false;
        }
        for (TextReplaceRuleDTO ruleDTO : replaceRules) {
            if (ruleDTO == null || (ruleDTO.getEnabled() != null && !ruleDTO.getEnabled())) {
                continue;
            }
            String originalText = ruleDTO.getOriginalText();
            if (".*".equals(originalText) || "鍏ㄦ枃鏇挎崲".equals(originalText)
                    || Boolean.TRUE.equals(ruleDTO.getIsFullReplace())) {
                return true;
            }
        }
        return false;
    }

    private boolean hasFullReplaceRuleSafe(List<TextReplaceRuleDTO> replaceRules) {
        if (replaceRules == null || replaceRules.isEmpty()) {
            return false;
        }
        for (TextReplaceRuleDTO ruleDTO : replaceRules) {
            if (ruleDTO == null || (ruleDTO.getEnabled() != null && !ruleDTO.getEnabled())) {
                continue;
            }
            if (".*".equals(ruleDTO.getOriginalText()) || Boolean.TRUE.equals(ruleDTO.getIsFullReplace())) {
                return true;
            }
        }
        return false;
    }

    private String applyTextAppendRule(String text, TextAppendRuleDTO appendRule) {
        String result = text == null ? "" : text;
        if (appendRule == null
                || (appendRule.getEnabled() != null && !appendRule.getEnabled())
                || !StringUtils.hasText(appendRule.getAppendText())) {
            return result;
        }

        if ("begin".equals(appendRule.getPosition())) {
            return appendRule.getAppendText() + "\n" + result;
        }
        return result + "\n" + appendRule.getAppendText();
    }

    private void applyInventorySettings(com.example.ht.product.entity.Product product, BatchTransferRuleDTO rule) {
        // 如果商品没有库存，使用默认库存
        if (product.getInventory() == null || product.getInventory() == 0) {
            if (rule.getDefaultInventory() != null) {
                product.setInventory(rule.getDefaultInventory());
            }
        }
        // 如果有库存调整值，进行调整
        else if (rule.getInventoryAdjustment() != null && rule.getInventoryAdjustment() != 0) {
            int newInventory = product.getInventory() + rule.getInventoryAdjustment();
            if (newInventory < 0) {
                newInventory = 0;
            }
            product.setInventory(newInventory);
        }
    }

    private void applyWholesaleSettings(com.example.ht.product.entity.Product product, BatchTransferRuleDTO rule) {
        // 这些字段需要根据实际情况添加到Product实体中
        // 这里先预留接口
        // product.setWholesaleUnit(rule.getWholesaleUnit());
        // product.setWholesaleMinQuantity(rule.getWholesaleMinQuantity());
    }

    private String filterContactInfo(String text) {
        if (text == null) return "";

        // 保留本路径原有联系方式格式与替换方式。
        java.util.List<java.util.regex.Pattern> defaults = java.util.Arrays.asList(
                java.util.regex.Pattern.compile("1[3-9]\\d{9}"),
                java.util.regex.Pattern.compile("(?i)(微信号|wx[：:]?)\\s*[a-zA-Z0-9_-]{6,20}"),
                java.util.regex.Pattern.compile("(?i)二维码[：:].*?(\\n|$)"));
        for (java.util.regex.Pattern pattern : textPatterns("contactMask", defaults)) {
            // 原有二维码提示整段删除，其余规则沿用屏蔽替换符。
            text = pattern.matcher(text).replaceAll(pattern == defaults.get(2) ? "" : "***");
        }

        return text;
    }

    private BatchTransferRule createDefaultRule(Long userId) {
        BatchTransferRule rule = new BatchTransferRule();
        rule.setUserId(userId);
        rule.setRuleName("默认规则");
        rule.setPriceMarkupType("fixed");
        rule.setPriceMarkupValue(BigDecimal.ZERO);
        rule.setFilterContactInfo(false);
        rule.setAutoFillPrice1(false);
        rule.setPrice1VisibleType(1);
        rule.setPriceVisibleType(1);
        rule.setPrice2VisibleType(1);
        rule.setPrice3VisibleType(1);
        rule.setPrice4VisibleType(1);
        rule.setWholesaleUnit("件");
        rule.setWholesaleUnitQuantity(1);
        rule.setWholesaleMinQuantity(1);
        rule.setWholesalePurchaseType("单款");
        rule.setCategoryStrategy("复制好友分类");
        rule.setSpecStrategy("复制好友规格");
        rule.setViewerStrategy("所有人可见");
        rule.setDefaultInventory(999);
        rule.setInventoryAdjustment(0);
        rule.setIsDefault(true);
        rule.setCreateTime(LocalDateTime.now());
        rule.setUpdateTime(LocalDateTime.now());

        batchTransferRuleMapper.insert(rule);
        return rule;
    }

    private BatchTransferRuleDTO convertToDTO(BatchTransferRule rule) {
        BatchTransferRuleDTO dto = new BatchTransferRuleDTO();
        BeanUtils.copyProperties(rule, dto);

        // 解析JSON字段
        try {
            if (rule.getTextReplaceRules() != null && !rule.getTextReplaceRules().isEmpty()) {
                dto.setTextReplaceRules(rule.getTextReplaceRules());
            } else {
                dto.setTextReplaceRules("[]");
            }

            if (rule.getTextAppendRules() != null && !rule.getTextAppendRules().isEmpty()) {
                dto.setTextAppendRules(rule.getTextAppendRules());
            } else {
                dto.setTextAppendRules("{}");
            }

            if (rule.getMultiPriceRules() != null && !rule.getMultiPriceRules().isEmpty()) {
                dto.setMultiPriceRules(rule.getMultiPriceRules());
            } else {
                dto.setMultiPriceRules("{}");
            }
        } catch (Exception e) {
            log.warn("解析批量转存规则JSON字段失败", e);
        }

        return dto;
    }

    private void updateRuleFromDTO(BatchTransferRule rule, BatchTransferRuleDTO dto) {
        BeanUtils.copyProperties(dto, rule, "id", "userId", "createTime");

        if (StringUtils.hasText(dto.getTextReplaceRules())) {
            rule.setTextReplaceRules(dto.getTextReplaceRules());
        } else {
            rule.setTextReplaceRules("[]");
        }

        if (StringUtils.hasText(dto.getTextAppendRules())) {
            rule.setTextAppendRules(dto.getTextAppendRules());
        } else {
            rule.setTextAppendRules("{}");
        }

        if (StringUtils.hasText(dto.getMultiPriceRules()) && !"{}".equals(dto.getMultiPriceRules().trim())) {
            rule.setMultiPriceRules(dto.getMultiPriceRules());
        } else {
            rule.setMultiPriceRules(null);
        }
    }
}
