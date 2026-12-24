package com.example.ht.onboard.controller;

import com.example.ht.common.Result;
import com.example.ht.onboard.service.PaymentChannelMappingService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Parameter;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 支付通道配置管理控制器
 * 
 * @author ht
 * @since 2024-01-01
 */
@RestController
@RequestMapping("/admin/payment-channel")
@RequiredArgsConstructor
@Tag(name = "Payment Channel", description = "支付通道配置管理接口")
public class PaymentChannelConfigController {

    private final PaymentChannelMappingService paymentChannelMappingService;

    @GetMapping("/available")
    @Operation(summary = "获取所有可用支付通道")
    public Result<Map<String, PaymentChannelMappingService.PaymentChannelInfo>> getAvailableChannels() {
        Map<String, PaymentChannelMappingService.PaymentChannelInfo> channels = 
            paymentChannelMappingService.getAllAvailableChannels();
        return Result.success(200, "获取成功", channels);
    }

    @GetMapping("/mask/{channelMask}")
    @Operation(summary = "根据通道掩码获取启用的支付通道")
    public Result<List<PaymentChannelMappingService.PaymentChannelInfo>> getEnabledChannelsByMask(
            @PathVariable @Parameter(description = "通道掩码") int channelMask) {
        List<PaymentChannelMappingService.PaymentChannelInfo> channels = 
            paymentChannelMappingService.getEnabledChannels(channelMask);
        return Result.success(200, "获取成功", channels);
    }

    @PostMapping("/calculate-mask")
    @Operation(summary = "根据通道代码列表计算通道掩码")
    public Result<Integer> calculateChannelMask(
            @RequestBody @Parameter(description = "通道代码列表") List<String> channelCodes) {
        int mask = paymentChannelMappingService.calculateChannelMask(channelCodes);
        return Result.success(200, "计算成功", mask);
    }

    @GetMapping("/validate-mask/{channelMask}")
    @Operation(summary = "验证通道掩码是否有效")
    public Result<Boolean> validateChannelMask(
            @PathVariable @Parameter(description = "通道掩码") int channelMask) {
        boolean isValid = paymentChannelMappingService.isValidChannelMask(channelMask);
        return Result.success(200, "验证完成", isValid);
    }

    @PostMapping("/enable-merchant-channels")
    @Operation(summary = "为商户开通支付通道")
    public Result<PaymentChannelMappingService.MerchantChannelResult> enableMerchantChannels(
            @RequestBody EnableMerchantChannelRequest request) {
        PaymentChannelMappingService.MerchantChannelResult result = 
            paymentChannelMappingService.enableMerchantChannels(
                request.getMerchantNo(), 
                request.getApplyNo(), 
                request.getChannelMask(), 
                request.getMerchantType());
        return Result.success(200, "处理完成", result);
    }

    @GetMapping("/merchant/{merchantNo}/channels")
    @Operation(summary = "获取商户已开通的支付通道")
    public Result<Set<String>> getMerchantEnabledChannels(
            @PathVariable @Parameter(description = "商户号") String merchantNo) {
        Set<String> channels = paymentChannelMappingService.getMerchantEnabledChannels(merchantNo);
        return Result.success(200, "获取成功", channels);
    }

    @GetMapping("/merchant/{merchantNo}/support/{channelCode}")
    @Operation(summary = "检查商户是否支持指定支付通道")
    public Result<Boolean> isMerchantChannelSupported(
            @PathVariable @Parameter(description = "商户号") String merchantNo,
            @PathVariable @Parameter(description = "通道代码") String channelCode) {
        boolean supported = paymentChannelMappingService.isMerchantChannelSupported(merchantNo, channelCode);
        return Result.success(200, "检查完成", supported);
    }

    @PostMapping("/sync-merchant-channels")
    @Operation(summary = "同步商户通道到支付网关")
    public Result<Boolean> syncMerchantChannels(
            @RequestBody SyncMerchantChannelRequest request) {
        boolean result = paymentChannelMappingService.syncMerchantChannelsToPaymentGateway(
            request.getMerchantNo(), request.getChannelMask());
        return Result.success(200, "同步完成", result);
    }

    /**
     * 开通商户通道请求
     */
    public static class EnableMerchantChannelRequest {
        private String merchantNo;
        private String applyNo;
        private int channelMask;
        private String merchantType;
        
        // Getters and Setters
        public String getMerchantNo() { return merchantNo; }
        public void setMerchantNo(String merchantNo) { this.merchantNo = merchantNo; }
        
        public String getApplyNo() { return applyNo; }
        public void setApplyNo(String applyNo) { this.applyNo = applyNo; }
        
        public int getChannelMask() { return channelMask; }
        public void setChannelMask(int channelMask) { this.channelMask = channelMask; }
        
        public String getMerchantType() { return merchantType; }
        public void setMerchantType(String merchantType) { this.merchantType = merchantType; }
    }

    /**
     * 同步商户通道请求
     */
    public static class SyncMerchantChannelRequest {
        private String merchantNo;
        private int channelMask;
        
        // Getters and Setters
        public String getMerchantNo() { return merchantNo; }
        public void setMerchantNo(String merchantNo) { this.merchantNo = merchantNo; }
        
        public int getChannelMask() { return channelMask; }
        public void setChannelMask(int channelMask) { this.channelMask = channelMask; }
    }
}