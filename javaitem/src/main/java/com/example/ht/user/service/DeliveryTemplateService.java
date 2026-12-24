package com.example.ht.user.service;

import com.example.ht.user.dto.DeliveryTemplateDTO;
import com.example.ht.user.entity.DeliveryTemplate;
import java.util.List;
import java.util.Map;

public interface DeliveryTemplateService {
    List<DeliveryTemplate> getUserTemplates(Long userId);

    DeliveryTemplate getTemplateById(Long userId, Long templateId);

    DeliveryTemplate getTemplateWithAreas(Long userId, Long templateId);

    Long createTemplate(Long userId, DeliveryTemplateDTO dto);

    boolean updateTemplate(Long userId, Long templateId, DeliveryTemplateDTO dto);

    boolean deleteTemplate(Long userId, Long templateId);

    boolean setDefaultTemplate(Long userId, Long templateId);

    DeliveryTemplate getSellerDefaultTemplate(Long sellerId);

    Map<String, Object> getShippingRule(Long userId);

    boolean saveShippingRule(Long userId, String stackRule);

    boolean saveShippingRule(Long userId, String stackRule, String defaultDeliveryType);

    /**
     * 聚合一批模板的配送方式配置：快递/自提可用性、提示语、自提必填开关。
     * 提示语优先取默认模板，缺省取第一个模板。
     */
    Map<String, Object> getDeliveryOptions(List<DeliveryTemplate> templates);
}