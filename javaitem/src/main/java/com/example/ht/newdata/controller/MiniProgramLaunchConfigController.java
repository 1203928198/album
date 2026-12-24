package com.example.ht.newdata.controller;

import com.example.ht.common.Result;
import com.example.ht.newdata.dto.MiniProgramLaunchConfigVO;
import com.example.ht.newdata.dto.PaymentCodeConfigVO;
import com.example.ht.newdata.service.SystemConfigService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/system-config")
@Tag(name = "MiniProgramLaunchConfig", description = "微信小程序拉起配置接口")
public class MiniProgramLaunchConfigController {

    private final SystemConfigService systemConfigService;

    @GetMapping("/mini-program-launch")
    @Operation(summary = "获取微信小程序拉起配置")
    public Result<MiniProgramLaunchConfigVO> getMiniProgramLaunchConfig() {
        return Result.success(systemConfigService.getMiniProgramLaunchConfig());
    }

    @GetMapping("/payment-code")
    @Operation(summary = "获取商家收款码配置（公众号AppId与回调域名）")
    public Result<PaymentCodeConfigVO> getPaymentCodeConfig() {
        return Result.success(systemConfigService.getPaymentCodeConfig());
    }
}
