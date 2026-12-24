package com.example.ht.payment.controller;

import com.example.ht.common.Result;
import com.example.ht.payment.dto.HuifuKycRequestDTO;
import com.example.ht.payment.dto.HuifuKycResponseDTO;
import com.example.ht.payment.service.HuifuKycService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 可选暴露的KYC接口（按需启用）。
 * 注意：若需与文档URL完全一致，请提供文档中的确切URL，我将逐字对齐。
 */
@RestController
@RequestMapping("/payment/kyc")
@RequiredArgsConstructor
@Tag(name = "Payment-KYC")
public class KycController {

    private final HuifuKycService huifuKycService;

    @PostMapping("/huifu")
    @Operation(summary = "汇付KYC认证（直调）")
    public Result<HuifuKycResponseDTO> kyc(@RequestBody HuifuKycRequestDTO request) {
        HuifuKycResponseDTO resp = huifuKycService.kyc(request);
        return Result.success(resp);
    }
}

