package com.example.ht.user.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.example.ht.user.dto.DeliveryTemplateDTO;
import com.example.ht.user.dto.ShippingAreaDTO;
import com.example.ht.user.entity.DeliveryTemplate;
import com.example.ht.product.repository.ProductDeliveryTemplateBindingRepository;
import com.example.ht.user.entity.ShippingArea;
import com.example.ht.user.entity.UserSettings;
import com.example.ht.user.mapper.DeliveryTemplateMapper;
import com.example.ht.user.mapper.UserSettingsMapper;
import com.example.ht.user.service.DeliveryTemplateService;
import com.example.ht.user.service.ShippingAreaService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class DeliveryTemplateServiceImpl implements DeliveryTemplateService {

    private final DeliveryTemplateMapper deliveryTemplateMapper;
    private final ShippingAreaService shippingAreaService;
    private final ProductDeliveryTemplateBindingRepository productDeliveryTemplateBindingRepository;
    private final UserSettingsMapper userSettingsMapper;
    private final ObjectMapper objectMapper;

    @Override
    public List<DeliveryTemplate> getUserTemplates(Long userId) {
        log.debug("获取用户发货模板列表，userId: {}", userId);

        LambdaQueryWrapper<DeliveryTemplate> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(DeliveryTemplate::getUserId, userId)
                .eq(DeliveryTemplate::getDeleted, 0)
                .orderByDesc(DeliveryTemplate::getIsDefault)
                .orderByDesc(DeliveryTemplate::getUpdateTime);

        return deliveryTemplateMapper.selectList(queryWrapper);
    }

    @Override
    public DeliveryTemplate getTemplateById(Long userId, Long templateId) {
        log.debug("获取模板详情，userId: {}, templateId: {}", userId, templateId);

        LambdaQueryWrapper<DeliveryTemplate> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(DeliveryTemplate::getId, templateId)
                .eq(DeliveryTemplate::getUserId, userId)
                .eq(DeliveryTemplate::getDeleted, 0);

        return deliveryTemplateMapper.selectOne(queryWrapper);
    }

    @Override
    public DeliveryTemplate getTemplateWithAreas(Long userId, Long templateId) {
        log.debug("获取模板详情及运费区域，userId: {}, templateId: {}", userId, templateId);

        DeliveryTemplate template = getTemplateById(userId, templateId);
        if (template != null) {
            List<ShippingArea> areas = shippingAreaService.getAreasByTemplateId(templateId);
            template.setShippingAreas(areas);
        }
        return template;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createTemplate(Long userId, DeliveryTemplateDTO dto) {
        log.info("创建发货模板，userId: {}, dto: {}", userId, dto);

        List<DeliveryTemplate> existingTemplates = getUserTemplates(userId);
        boolean makeDefault = Boolean.TRUE.equals(dto.getIsDefault()) || existingTemplates.isEmpty();
        if (makeDefault) {
            clearDefaultTemplates(userId);
        }

        DeliveryTemplate template = new DeliveryTemplate();
        template.setUserId(userId);
        template.setName(dto.getName());
        String type = dto.getType() != null ? dto.getType() : "fixed";
        template.setType(type);
        BigDecimal fixedPrice = dto.getFixedPrice();
        if (fixedPrice == null && "fixed".equals(type)) {
            fixedPrice = new BigDecimal("8");
        }
        template.setFixedPrice(fixedPrice);
        template.setExpressCompany(dto.getExpressCompany());
        template.setIsDefault(makeDefault ? 1 : 0);
        template.setRequireIdCard(Boolean.TRUE.equals(dto.getRequireIdCard()) ? 1 : 0);
        template.setNotDeliveryAreas(dto.getNotDeliveryAreas());
        template.setExpressEnabled(dto.getExpressEnabled() == null ? 1 : (Boolean.TRUE.equals(dto.getExpressEnabled()) ? 1 : 0));
        template.setPickupEnabled(Boolean.TRUE.equals(dto.getPickupEnabled()) ? 1 : 0);
        template.setExpressOrderTip(dto.getExpressOrderTip());
        template.setPickupOrderTip(dto.getPickupOrderTip());
        template.setPickupNeedContact(Boolean.TRUE.equals(dto.getPickupNeedContact()) ? 1 : 0);
        template.setCreateTime(LocalDateTime.now());
        template.setUpdateTime(LocalDateTime.now());

        deliveryTemplateMapper.insert(template);

        if (dto.getShippingAreas() != null && !dto.getShippingAreas().isEmpty()) {
            int sortOrder = 0;
            for (ShippingAreaDTO areaDTO : dto.getShippingAreas()) {
                if (sortOrder == 0) {
                    // 首条区域固定为全国默认区，不可配置省份
                    areaDTO.setName("");
                    areaDTO.setProvinces("");
                    if (areaDTO.getType() == null) {
                        areaDTO.setType("fixed");
                    }
                    if ("fixed".equals(areaDTO.getType()) && areaDTO.getFixedPrice() == null) {
                        areaDTO.setFixedPrice(new BigDecimal("8"));
                    }
                }
                ShippingArea area = convertToEntity(areaDTO);
                area.setSortOrder(sortOrder++);
                shippingAreaService.createArea(template.getId(), area);
            }
        } else {
            // 新建模板默认全国固定运费 8 元
            ShippingArea defaultArea = new ShippingArea();
            defaultArea.setName("");
            defaultArea.setProvinces("");
            defaultArea.setType("fixed");
            defaultArea.setFixedPrice(new BigDecimal("8"));
            defaultArea.setFreeThreshold(BigDecimal.ZERO);
            defaultArea.setFreeQuantity(0);
            defaultArea.setConditionFree(false);
            defaultArea.setSortOrder(0);
            shippingAreaService.createArea(template.getId(), defaultArea);
        }

        log.info("发货模板创建成功，templateId: {}", template.getId());
        return template.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateTemplate(Long userId, Long templateId, DeliveryTemplateDTO dto) {
        log.info("更新发货模板，userId: {}, templateId: {}, dto: {}", userId, templateId, dto);

        DeliveryTemplate existingTemplate = getTemplateById(userId, templateId);
        if (existingTemplate == null) {
            log.warn("模板不存在或无权访问，userId: {}, templateId: {}", userId, templateId);
            return false;
        }

        if (Boolean.TRUE.equals(dto.getIsDefault()) && existingTemplate.getIsDefault() != 1) {
            clearDefaultTemplates(userId);
        }

        existingTemplate.setName(dto.getName());
        existingTemplate.setType(dto.getType());
        existingTemplate.setFixedPrice(dto.getFixedPrice());
        existingTemplate.setExpressCompany(dto.getExpressCompany());
        existingTemplate.setIsDefault(Boolean.TRUE.equals(dto.getIsDefault()) ? 1 : 0);
        existingTemplate.setRequireIdCard(Boolean.TRUE.equals(dto.getRequireIdCard()) ? 1 : 0);
        existingTemplate.setNotDeliveryAreas(dto.getNotDeliveryAreas());
        existingTemplate.setExpressEnabled(dto.getExpressEnabled() == null ? 1 : (Boolean.TRUE.equals(dto.getExpressEnabled()) ? 1 : 0));
        existingTemplate.setPickupEnabled(Boolean.TRUE.equals(dto.getPickupEnabled()) ? 1 : 0);
        existingTemplate.setExpressOrderTip(dto.getExpressOrderTip());
        existingTemplate.setPickupOrderTip(dto.getPickupOrderTip());
        existingTemplate.setPickupNeedContact(Boolean.TRUE.equals(dto.getPickupNeedContact()) ? 1 : 0);
        existingTemplate.setUpdateTime(LocalDateTime.now());

        deliveryTemplateMapper.updateById(existingTemplate);

        shippingAreaService.deleteByTemplateId(templateId);

        if (dto.getShippingAreas() != null && !dto.getShippingAreas().isEmpty()) {
            int sortOrder = 0;
            for (ShippingAreaDTO areaDTO : dto.getShippingAreas()) {
                ShippingArea area = convertToEntity(areaDTO);
                area.setSortOrder(sortOrder++);
                shippingAreaService.createArea(templateId, area);
            }
        }

        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteTemplate(Long userId, Long templateId) {
        log.info("删除发货模板，userId: {}, templateId: {}", userId, templateId);

        DeliveryTemplate existingTemplate = getTemplateById(userId, templateId);
        if (existingTemplate == null) {
            log.warn("模板不存在或无权访问，userId: {}, templateId: {}", userId, templateId);
            return false;
        }

        if (Integer.valueOf(1).equals(existingTemplate.getIsDefault())) {
            throw new IllegalStateException("默认运费模板不可删除，仅允许修改");
        }
        List<DeliveryTemplate> all = getUserTemplates(userId);
        if (all != null && all.size() <= 1) {
            throw new IllegalStateException("至少保留一套运费模板");
        }

        // 删除模板后，已关联商品自动回退到店铺默认模板，避免后续结算引用失效模板。
        productDeliveryTemplateBindingRepository.clearByTemplateId(templateId);
        shippingAreaService.deleteByTemplateId(templateId);

        int deleted = deliveryTemplateMapper.deleteTemplate(templateId);
        return deleted > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean setDefaultTemplate(Long userId, Long templateId) {
        log.info("设置默认模板，userId: {}, templateId: {}", userId, templateId);

        DeliveryTemplate existingTemplate = getTemplateById(userId, templateId);
        if (existingTemplate == null) {
            log.warn("模板不存在或无权访问，userId: {}, templateId: {}", userId, templateId);
            return false;
        }

        clearDefaultTemplates(userId);

        existingTemplate.setIsDefault(1);
        existingTemplate.setUpdateTime(LocalDateTime.now());

        int updated = deliveryTemplateMapper.updateById(existingTemplate);
        return updated > 0;
    }

    @Override
    public DeliveryTemplate getSellerDefaultTemplate(Long sellerId) {
        LambdaQueryWrapper<DeliveryTemplate> qw = new LambdaQueryWrapper<>();
        qw.eq(DeliveryTemplate::getUserId, sellerId)
                .eq(DeliveryTemplate::getDeleted, 0)
                .orderByDesc(DeliveryTemplate::getIsDefault)
                .orderByDesc(DeliveryTemplate::getUpdateTime)
                .last("limit 1");
        return deliveryTemplateMapper.selectOne(qw);
    }

    @Override
    public Map<String, Object> getShippingRule(Long userId) {
        log.debug("获取运费规则，userId: {}", userId);

        Map<String, Object> result = new HashMap<>();

        LambdaQueryWrapper<UserSettings> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(UserSettings::getUserId, userId)
                .eq(UserSettings::getSettingType, "shipping")
                .eq(UserSettings::getSettingKey, "stackRule");

        UserSettings setting = userSettingsMapper.selectOne(queryWrapper);
        result.put("stackRule", setting != null ? setting.getSettingValue() : "stack");

        LambdaQueryWrapper<UserSettings> ddQw = new LambdaQueryWrapper<>();
        ddQw.eq(UserSettings::getUserId, userId)
                .eq(UserSettings::getSettingType, "shipping")
                .eq(UserSettings::getSettingKey, "defaultDeliveryType");
        UserSettings dd = userSettingsMapper.selectOne(ddQw);
        result.put("defaultDeliveryType", dd != null ? dd.getSettingValue() : "express");

        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean saveShippingRule(Long userId, String stackRule) {
        return saveShippingRule(userId, stackRule, null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean saveShippingRule(Long userId, String stackRule, String defaultDeliveryType) {
        log.info("保存运费规则，userId: {}, stackRule: {}, defaultDeliveryType: {}", userId, stackRule, defaultDeliveryType);
        upsertShippingSetting(userId, "stackRule", stackRule);
        if (defaultDeliveryType != null && ("express".equals(defaultDeliveryType) || "pickup".equals(defaultDeliveryType))) {
            upsertShippingSetting(userId, "defaultDeliveryType", defaultDeliveryType);
        }
        return true;
    }

    private void upsertShippingSetting(Long userId, String key, String value) {
        LambdaQueryWrapper<UserSettings> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(UserSettings::getUserId, userId)
                .eq(UserSettings::getSettingType, "shipping")
                .eq(UserSettings::getSettingKey, key);

        UserSettings setting = userSettingsMapper.selectOne(queryWrapper);
        if (setting != null) {
            setting.setSettingValue(value);
            setting.setUpdateTime(LocalDateTime.now());
            userSettingsMapper.updateById(setting);
        } else {
            setting = new UserSettings();
            setting.setUserId(userId);
            setting.setSettingType("shipping");
            setting.setSettingKey(key);
            setting.setSettingValue(value);
            setting.setCreateTime(LocalDateTime.now());
            setting.setUpdateTime(LocalDateTime.now());
            userSettingsMapper.insert(setting);
        }
    }

    @Override
    public Map<String, Object> getDeliveryOptions(List<DeliveryTemplate> templates) {
        boolean expressEnabled = false;
        boolean pickupEnabled = false;
        if (templates != null) {
            for (DeliveryTemplate t : templates) {
                if (t == null) {
                    continue;
                }
                Integer e = t.getExpressEnabled();
                if (e == null || e == 1) {
                    // 老模板没有该字段时默认为支持快递
                    expressEnabled = true;
                }
                if (Integer.valueOf(1).equals(t.getPickupEnabled())) {
                    pickupEnabled = true;
                }
            }
        }

        String expressOrderTip = null;
        String pickupOrderTip = null;
        Integer pickupNeedContact = 0;
        DeliveryTemplate fallback = null;
        if (templates != null) {
            for (DeliveryTemplate t : templates) {
                if (t == null) {
                    continue;
                }
                if (Integer.valueOf(1).equals(t.getIsDefault())) {
                    expressOrderTip = t.getExpressOrderTip();
                    pickupOrderTip = t.getPickupOrderTip();
                    pickupNeedContact = t.getPickupNeedContact();
                    fallback = null;
                    break;
                }
                if (fallback == null) {
                    fallback = t;
                }
            }
            if (fallback != null) {
                expressOrderTip = fallback.getExpressOrderTip();
                pickupOrderTip = fallback.getPickupOrderTip();
                pickupNeedContact = fallback.getPickupNeedContact();
            }
        }

        String notDeliveryTip = "";
        DeliveryTemplate tipSource = null;
        if (templates != null) {
            for (DeliveryTemplate t : templates) {
                if (t != null && Integer.valueOf(1).equals(t.getIsDefault())) {
                    tipSource = t;
                    break;
                }
                if (tipSource == null && t != null) {
                    tipSource = t;
                }
            }
        }
        if (tipSource != null && tipSource.getNotDeliveryAreas() != null) {
            notDeliveryTip = formatNotDeliveryTip(tipSource.getNotDeliveryAreas());
        }

        Map<String, Object> result = new HashMap<>();
        result.put("expressEnabled", expressEnabled);
        result.put("pickupEnabled", pickupEnabled);
        result.put("expressOrderTip", expressOrderTip == null ? "" : expressOrderTip.trim());
        result.put("pickupOrderTip", pickupOrderTip == null ? "" : pickupOrderTip.trim());
        result.put("pickupNeedContact", Integer.valueOf(1).equals(pickupNeedContact));
        result.put("notDeliveryTip", notDeliveryTip);
        return result;
    }

    private String formatNotDeliveryTip(String json) {
        if (json == null || json.trim().isEmpty()) {
            return "";
        }
        try {
            List<String> areas = objectMapper.readValue(json, new TypeReference<List<String>>() {});
            if (areas == null || areas.isEmpty()) {
                return "";
            }
            if (areas.size() > 4) {
                return "不配送：" + String.join("、", areas.subList(0, 4)) + "等";
            }
            return "不配送：" + String.join("、", areas);
        } catch (Exception e) {
            return "";
        }
    }

    private void clearDefaultTemplates(Long userId) {
        log.debug("清除用户的默认模板状态，userId: {}", userId);

        LambdaUpdateWrapper<DeliveryTemplate> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(DeliveryTemplate::getUserId, userId)
                .eq(DeliveryTemplate::getIsDefault, 1)
                .set(DeliveryTemplate::getIsDefault, 0)
                .set(DeliveryTemplate::getUpdateTime, LocalDateTime.now());

        deliveryTemplateMapper.update(null, updateWrapper);
    }

    private ShippingArea convertToEntity(ShippingAreaDTO dto) {
        ShippingArea area = new ShippingArea();
        area.setName(dto.getName());
        area.setProvinces(dto.getProvinces());
        area.setType(dto.getType());
        area.setFixedPrice(dto.getFixedPrice());
        area.setFreeThreshold(dto.getFreeThreshold());
        area.setConditionFree(dto.getConditionFree());
        area.setFreeQuantity(dto.getFreeQuantity());
        area.setMaxQuantity(dto.getMaxQuantity());
        area.setBaseFee(dto.getBaseFee());
        area.setAddQuantity(dto.getAddQuantity());
        area.setAddFee(dto.getAddFee());
        area.setMaxWeight(dto.getMaxWeight());
        area.setAddWeight(dto.getAddWeight());
        return area;
    }
}
