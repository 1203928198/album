package com.example.ht.controller;

import com.example.ht.common.Result;
import com.example.ht.newdata.dto.OrderIdentityApiConfigDTO;
import com.example.ht.newdata.dto.OrderIdentityApiConfigVO;
import com.example.ht.newdata.service.SystemConfigService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;

/**
 * 管理端：订单清关实名信息 API 配置（仅免费服务商）
 */
@RestController
@RequestMapping("/admin/order-identity-api")
@RequiredArgsConstructor
@Validated
@Tag(name = "AdminOrderIdentityApi", description = "订单实名API配置（免费服务商）")
public class AdminOrderIdentityApiController {

    private final SystemConfigService systemConfigService;

    @GetMapping
    @Operation(summary = "获取订单实名API配置", description = "返回当前服务商与可选免费服务商列表；收费通道不开放")
    public Result<OrderIdentityApiConfigVO> get() {
        return Result.success(systemConfigService.getOrderIdentityApiConfig());
    }

    @PutMapping
    @Operation(summary = "更新订单实名API配置", description = "仅允许 LOCAL 等免费服务商")
    public Result<Boolean> update(@Valid @RequestBody OrderIdentityApiConfigDTO dto) {
        return Result.success(systemConfigService.updateOrderIdentityApiConfig(dto));
    }
}
