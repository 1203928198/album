package com.example.ht.user.controller;

import com.example.ht.common.Result;
import com.example.ht.security.SecurityUserUtil;
import com.example.ht.user.dto.DeliveryTemplateDTO;
import com.example.ht.user.dto.ShippingAreaDTO;
import com.example.ht.user.entity.DeliveryTemplate;
import com.example.ht.user.entity.ShippingArea;
import com.example.ht.user.service.DeliveryTemplateService;
import com.example.ht.user.service.ShippingAreaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;
import javax.validation.Valid;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/user/delivery-templates")
@RequiredArgsConstructor
@Tag(name = "运费模板管理")
public class DeliveryTemplateController {

    private final DeliveryTemplateService deliveryTemplateService;
    private final ShippingAreaService shippingAreaService;

    @GetMapping
    @Operation(summary = "获取用户的运费模板列表")
    public Result<List<DeliveryTemplate>> getTemplates() {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        List<DeliveryTemplate> templates = deliveryTemplateService.getUserTemplates(userId);
        return Result.success(templates);
    }

    @GetMapping("/{id}")
    @Operation(summary = "获取模板详情")
    public Result<DeliveryTemplate> getTemplate(@PathVariable Long id) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        DeliveryTemplate template = deliveryTemplateService.getTemplateById(userId, id);
        if (template == null) {
            return Result.error(404, "模板不存在");
        }

        return Result.success(template);
    }

    @GetMapping("/{id}/detail")
    @Operation(summary = "获取模板详情及运费区域")
    public Result<DeliveryTemplate> getTemplateWithAreas(@PathVariable Long id) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        DeliveryTemplate template = deliveryTemplateService.getTemplateWithAreas(userId, id);
        if (template == null) {
            return Result.error(404, "模板不存在");
        }

        return Result.success(template);
    }

    @PostMapping
    @Operation(summary = "创建运费模板")
    public Result<Long> createTemplate(@Valid @RequestBody DeliveryTemplateDTO dto) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        Long templateId = deliveryTemplateService.createTemplate(userId, dto);
        return Result.success(templateId);
    }

    @PutMapping("/{id}")
    @Operation(summary = "更新运费模板")
    public Result<Boolean> updateTemplate(@PathVariable Long id,
                                          @Valid @RequestBody DeliveryTemplateDTO dto) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        boolean success = deliveryTemplateService.updateTemplate(userId, id, dto);
        return success ? Result.success(true) : Result.error(404, "模板不存在");
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "删除运费模板")
    public Result<Boolean> deleteTemplate(@PathVariable Long id) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        try {
            boolean success = deliveryTemplateService.deleteTemplate(userId, id);
            return success ? Result.success(true) : Result.error(404, "模板不存在");
        } catch (IllegalStateException e) {
            return Result.error(400, e.getMessage());
        }
    }

    @PostMapping("/{id}/default")
    @Operation(summary = "设为默认模板")
    public Result<Boolean> setDefaultTemplate(@PathVariable Long id) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        boolean success = deliveryTemplateService.setDefaultTemplate(userId, id);
        return success ? Result.success(true) : Result.error(404, "模板不存在");
    }

    @GetMapping("/seller/{sellerId}")
    @Operation(summary = "买家查询卖家的默认运费模板（公开）")
    public Result<DeliveryTemplate> getSellerDefaultTemplate(@PathVariable Long sellerId) {
        DeliveryTemplate template = deliveryTemplateService.getSellerDefaultTemplate(sellerId);
        return Result.success(template);
    }

    @GetMapping("/shipping-rule")
    @Operation(summary = "获取运费叠加规则")
    public Result<Map<String, Object>> getShippingRule() {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        Map<String, Object> rule = deliveryTemplateService.getShippingRule(userId);
        return Result.success(rule);
    }

    @PostMapping("/shipping-rule")
    @Operation(summary = "保存运费叠加规则")
    public Result<Boolean> saveShippingRule(@RequestBody Map<String, String> request) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        String stackRule = request.get("stackRule");
        if (stackRule == null || (!stackRule.equals("stack") && !stackRule.equals("single"))) {
            return Result.error(400, "无效的运费规则");
        }
        String defaultDeliveryType = request.get("defaultDeliveryType");

        boolean success = deliveryTemplateService.saveShippingRule(userId, stackRule, defaultDeliveryType);
        return Result.success(success);
    }

    @GetMapping("/{id}/areas")
    @Operation(summary = "获取模板的运费区域列表")
    public Result<List<ShippingArea>> getTemplateAreas(@PathVariable Long id) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        DeliveryTemplate template = deliveryTemplateService.getTemplateById(userId, id);
        if (template == null) {
            return Result.error(404, "模板不存在");
        }

        List<ShippingArea> areas = shippingAreaService.getAreasByTemplateId(id);
        return Result.success(areas);
    }

    @PostMapping("/{id}/areas")
    @Operation(summary = "添加运费区域")
    public Result<Long> addShippingArea(@PathVariable Long id, @RequestBody ShippingAreaDTO dto) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        DeliveryTemplate template = deliveryTemplateService.getTemplateById(userId, id);
        if (template == null) {
            return Result.error(404, "模板不存在");
        }

        ShippingArea area = new ShippingArea();
        area.setName(dto.getName());
        area.setProvinces(dto.getProvinces());
        area.setType(dto.getType());
        area.setFixedPrice(dto.getFixedPrice());
        area.setFreeThreshold(dto.getFreeThreshold());
        area.setConditionFree(dto.getConditionFree());
        area.setMaxQuantity(dto.getMaxQuantity());
        area.setBaseFee(dto.getBaseFee());
        area.setAddQuantity(dto.getAddQuantity());
        area.setAddFee(dto.getAddFee());
        area.setMaxWeight(dto.getMaxWeight());
        area.setAddWeight(dto.getAddWeight());

        Long areaId = shippingAreaService.createArea(id, area);
        return Result.success(areaId);
    }

    @PutMapping("/areas/{areaId}")
    @Operation(summary = "更新运费区域")
    public Result<Boolean> updateShippingArea(@PathVariable Long areaId, @RequestBody ShippingAreaDTO dto) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        ShippingArea area = shippingAreaService.getAreaById(areaId);
        if (area == null) {
            return Result.error(404, "区域不存在");
        }

        ShippingArea updateArea = new ShippingArea();
        updateArea.setName(dto.getName());
        updateArea.setProvinces(dto.getProvinces());
        updateArea.setType(dto.getType());
        updateArea.setFixedPrice(dto.getFixedPrice());
        updateArea.setFreeThreshold(dto.getFreeThreshold());
        updateArea.setConditionFree(dto.getConditionFree());
        updateArea.setMaxQuantity(dto.getMaxQuantity());
        updateArea.setBaseFee(dto.getBaseFee());
        updateArea.setAddQuantity(dto.getAddQuantity());
        updateArea.setAddFee(dto.getAddFee());
        updateArea.setMaxWeight(dto.getMaxWeight());
        updateArea.setAddWeight(dto.getAddWeight());

        boolean success = shippingAreaService.updateArea(areaId, updateArea);
        return Result.success(success);
    }

    @DeleteMapping("/areas/{areaId}")
    @Operation(summary = "删除运费区域")
    public Result<Boolean> deleteShippingArea(@PathVariable Long areaId) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        ShippingArea area = shippingAreaService.getAreaById(areaId);
        if (area == null) {
            return Result.error(404, "区域不存在");
        }

        boolean success = shippingAreaService.deleteArea(areaId);
        return Result.success(success);
    }
}