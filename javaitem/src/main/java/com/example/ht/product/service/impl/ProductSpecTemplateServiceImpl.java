package com.example.ht.product.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.ht.exception.BusinessException;
import com.example.ht.product.dto.*;
import com.example.ht.product.entity.ProductSpec;
import com.example.ht.product.entity.UserSpecTemplate;
import com.example.ht.product.mapper.ProductSpecMapper;
import com.example.ht.product.mapper.UserSpecTemplateMapper;
import com.example.ht.product.service.ProductSpecTemplateService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProductSpecTemplateServiceImpl
        extends ServiceImpl<UserSpecTemplateMapper, UserSpecTemplate>
        implements ProductSpecTemplateService {

    private final UserSpecTemplateMapper templateMapper;
    private final ProductSpecMapper productSpecMapper;

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void saveTemplate(Long userId, SpecTemplateDTO templateDTO) {
        try {
            // 1. 验证参数
            if (userId == null) {
                throw new BusinessException(400, "用户ID不能为空");
            }

            String templateName = templateDTO.getTemplateName();
            if (templateName == null || templateName.trim().isEmpty()) {
                templateName = "我的规格模板";
            }

            // 2. 使用硬删除方法（直接SQL，不走MyBatis-Plus的逻辑删除）
            int deletedCount = templateMapper.hardDeleteByUserIdAndTemplateName(userId, templateName);
            log.info("用户{}硬删除旧模板:{}，删除{}条记录", userId, templateName, deletedCount);

            // 3. 准备新的模板规格（确保规则在前）
            LocalDateTime now = LocalDateTime.now();
            List<UserSpecTemplate> templateSpecs = new ArrayList<>();

            for (ProductSpecRequest.ProductSpecItem specItem : templateDTO.getSpecItems()) {
                UserSpecTemplate template = new UserSpecTemplate();

                // 复制规格属性
                BeanUtils.copyProperties(specItem, template);

                // 确保规则在前
                ensureRuleFirst(template);

                // 生成规格键（规则在前，颜色在后）
                String specKey = generateSpecKey(template);
                template.setSpecKey(specKey);

                // 设置模板信息
                template.setId(null); // 必须为null，确保新增
                template.setUserId(userId);
                template.setTemplateName(templateName);
                template.setDescription(templateDTO.getDescription() != null ?
                        templateDTO.getDescription() : userId+"我的规格模板");
                template.setIsDefault(1); // 因为是唯一的模板
                template.setUseCount(0);
                template.setLastUsedTime(now);
                template.setCreateTime(now);
                template.setUpdateTime(now);
                template.setDeleted(0);

                templateSpecs.add(template);
            }

            // 4. 批量插入新模板
            if (!templateSpecs.isEmpty()) {
                int insertedCount = templateMapper.batchInsert(templateSpecs);
                if (insertedCount == templateSpecs.size()) {
                    log.info("用户{}保存规格模板:{}成功，共{}条规格",
                            userId, templateName, insertedCount);
                } else {
                    log.warn("用户{}保存规格模板:{}，期望插入{}条，实际插入{}条",
                            userId, templateName, templateSpecs.size(), insertedCount);
                }
            }

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("保存规格模板失败 - 用户ID: {}, 模板: {}",
                    userId, templateDTO != null ? templateDTO.getTemplateName() : "null", e);
            throw new BusinessException(400, "保存模板失败: " + e.getMessage());
        }
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void saveTemplateFromProduct(Long userId, Long productId, String templateName) {
        try {
            // 1. 验证参数
            if (userId == null || productId == null) {
                throw new BusinessException(400, "用户ID和商品ID不能为空");
            }

            if (templateName == null || templateName.trim().isEmpty()) {
                templateName = "从商品导入的模板";
            }

            // 2. 查询商品规格
            List<ProductSpec> productSpecs = productSpecMapper.selectByProductId(productId);
            if (CollectionUtils.isEmpty(productSpecs)) {
                throw new BusinessException(400, "商品没有规格，无法保存为模板");
            }

            // 3. 物理删除用户现有的同名模板
            LambdaQueryWrapper<UserSpecTemplate> deleteWrapper = new LambdaQueryWrapper<>();
            deleteWrapper.eq(UserSpecTemplate::getUserId, userId)
                    .eq(UserSpecTemplate::getTemplateName, templateName);

            int deletedCount = templateMapper.delete(deleteWrapper);
            log.info("用户{}物理删除旧模板:{}，删除{}条记录", userId, templateName, deletedCount);

            // 4. 从商品规格创建模板（确保规则在前）
            LocalDateTime now = LocalDateTime.now();
            List<UserSpecTemplate> templateSpecs = new ArrayList<>();

            for (ProductSpec spec : productSpecs) {
                UserSpecTemplate template = new UserSpecTemplate();

                // 复制商品规格属性
                BeanUtils.copyProperties(spec, template);

                // 确保规则在前
                ensureRuleFirst(template);

                // 生成规格键（规则在前，颜色在后）
                String specKey = generateSpecKey(template);
                template.setSpecKey(specKey);

                // 设置模板信息
                template.setId(null); // 清空ID
                template.setUserId(userId);
                template.setTemplateName(templateName);
                template.setDescription("从商品ID:" + productId + "保存的规格模板");
                template.setIsDefault(1);
                template.setUseCount(0);
                template.setLastUsedTime(now);
                template.setCreateTime(now);
                template.setUpdateTime(now);
                template.setDeleted(0);

                templateSpecs.add(template);
            }

            // 5. 批量插入新模板
            if (!templateSpecs.isEmpty()) {
                int insertedCount = templateMapper.batchInsert(templateSpecs);
                log.info("用户{}从商品{}保存规格模板:{}，插入{}条规格",
                        userId, productId, templateName, insertedCount);
            }

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("从商品保存模板失败 - 用户ID: {}, 商品ID: {}", userId, productId, e);
            throw new BusinessException(400, "保存模板失败: " + e.getMessage());
        }
    }

    @Override
    public SpecTemplateDetailDTO getMyTemplate(Long userId) {
        try {
            // 查询用户当前有效的模板（deleted=0）
            LambdaQueryWrapper<UserSpecTemplate> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(UserSpecTemplate::getUserId, userId)
                    .eq(UserSpecTemplate::getDeleted, 0)
                    .orderByDesc(UserSpecTemplate::getCreateTime)
                    .last("LIMIT 1");

            UserSpecTemplate template = templateMapper.selectOne(wrapper);

            if (template == null) {
                return null; // 没有模板
            }

            // 查询该用户所有的模板规格（同一个模板名称）
            String templateName = template.getTemplateName();
            LambdaQueryWrapper<UserSpecTemplate> specWrapper = new LambdaQueryWrapper<>();
            specWrapper.eq(UserSpecTemplate::getUserId, userId)
                    .eq(UserSpecTemplate::getTemplateName, templateName)
                    .eq(UserSpecTemplate::getDeleted, 0)
                    .orderByAsc(UserSpecTemplate::getId);

            List<UserSpecTemplate> templateSpecs = templateMapper.selectList(specWrapper);

            // 转换为DTO
            SpecTemplateDetailDTO dto = new SpecTemplateDetailDTO();
            if (!templateSpecs.isEmpty()) {
                UserSpecTemplate firstSpec = templateSpecs.get(0);
                dto.setTemplateId(firstSpec.getId());
                dto.setTemplateName(firstSpec.getTemplateName());
                dto.setDescription(firstSpec.getDescription());
                dto.setIsDefault(true);
                dto.setSpecCount(templateSpecs.size());
                dto.setCreateTime(firstSpec.getCreateTime());
                dto.setLastUsedTime(firstSpec.getLastUsedTime());

                // 转换规格详情
                List<ProductSpecRequest.ProductSpecItem> specItems = templateSpecs.stream()
                        .map(this::convertToSpecItem)
                        .collect(Collectors.toList());
                dto.setSpecItems(specItems);
            }

            return dto;

        } catch (Exception e) {
            log.error("获取模板失败 - 用户ID: {}", userId, e);
            throw new BusinessException(400, "获取模板失败: " + e.getMessage());
        }
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public ProductSpecRequest applyMyTemplateToProduct(Long productId, Long userId) {
        try {
            // 1. 获取我的模板
            SpecTemplateDetailDTO myTemplate = getMyTemplate(userId);
            if (myTemplate == null) {
                throw new BusinessException(400, "您还没有创建规格模板");
            }

            // 2. 转换为规格请求
            ProductSpecRequest request = new ProductSpecRequest();
            request.setProductId(productId);
            request.setSpecs(myTemplate.getSpecItems());

            // 3. 更新使用次数
            String templateName = myTemplate.getTemplateName();
            LambdaQueryWrapper<UserSpecTemplate> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(UserSpecTemplate::getUserId, userId)
                    .eq(UserSpecTemplate::getTemplateName, templateName)
                    .eq(UserSpecTemplate::getDeleted, 0);

            List<UserSpecTemplate> templates = templateMapper.selectList(wrapper);
            for (UserSpecTemplate template : templates) {
                template.setUseCount(template.getUseCount() + 1);
                template.setLastUsedTime(LocalDateTime.now());
                templateMapper.updateById(template);
            }

            log.info("用户{}应用模板{}到商品{}", userId, templateName, productId);
            return request;

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("应用模板失败 - 用户ID: {}, 商品ID: {}", userId, productId, e);
            throw new BusinessException(400, "应用模板失败: " + e.getMessage());
        }
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public boolean deleteMyTemplate(Long userId) {
        try {
            // 物理删除用户的所有模板
            LambdaQueryWrapper<UserSpecTemplate> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(UserSpecTemplate::getUserId, userId);

            int deletedCount = templateMapper.delete(wrapper);

            log.info("用户{}删除规格模板，物理删除{}条记录", userId, deletedCount);
            return deletedCount > 0;

        } catch (Exception e) {
            log.error("删除模板失败 - 用户ID: {}", userId, e);
            throw new BusinessException(400, "删除模板失败: " + e.getMessage());
        }
    }

    @Override
    public boolean hasTemplate(Long userId) {
        try {
            LambdaQueryWrapper<UserSpecTemplate> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(UserSpecTemplate::getUserId, userId)
                    .eq(UserSpecTemplate::getDeleted, 0)
                    .last("LIMIT 1");

            return templateMapper.selectCount(wrapper) > 0;
        } catch (Exception e) {
            log.error("检查模板存在性失败 - 用户ID: {}", userId, e);
            return false;
        }
    }

    // ============ 辅助方法 ============

    /**
     * 确保规则在前，颜色在后
     */
    private void ensureRuleFirst(UserSpecTemplate template) {
        if ("颜色".equals(template.getSpecName()) && "规则".equals(template.getSubSpecName())) {
            // 交换位置，使规则在前
            String tempName = template.getSpecName();
            String tempValue = template.getSpecValue();
            template.setSpecName(template.getSubSpecName());
            template.setSpecValue(template.getSubSpecValue());
            template.setSubSpecName(tempName);
            template.setSubSpecValue(tempValue);
        }
    }

    /**
     * 生成规格键（规则在前，颜色在后）
     */
    private String generateSpecKey(UserSpecTemplate template) {
        return template.getSpecName() + ":" + template.getSpecValue() + "," +
                template.getSubSpecName() + ":" + template.getSubSpecValue();
    }

    /**
     * 生成规格键
     */
    private String generateSpecKey(ProductSpec spec) {
        return spec.getSpecName() + ":" + spec.getSpecValue() + "," +
                spec.getSubSpecName() + ":" + spec.getSubSpecValue();
    }

    /**
     * 将模板实体转换为规格项
     */
    private ProductSpecRequest.ProductSpecItem convertToSpecItem(UserSpecTemplate template) {
        ProductSpecRequest.ProductSpecItem item = new ProductSpecRequest.ProductSpecItem();
        BeanUtils.copyProperties(template, item);
        return item;
    }
}