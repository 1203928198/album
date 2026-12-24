package com.example.ht.ai.controller;

import com.example.ht.ai.dto.*;
import com.example.ht.ai.service.WxImageRecognitionService;
import com.example.ht.common.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * 微信图像识别控制器
 */
@Slf4j
@RestController
@RequestMapping("/ai/wx")
@RequiredArgsConstructor
@Tag(name = "微信图像识别", description = "基于微信开放平台的OCR识别接口")
public class WxImageRecognitionController {

    private final WxImageRecognitionService wxImageRecognitionService;

    @Operation(summary = "身份证识别")
    @PostMapping("/idcard")
    public Result<IdCardOcrResult> idCardOcr(
            @RequestParam("image") MultipartFile image,
            @RequestParam("isFront") Boolean isFront) {
        return Result.success(wxImageRecognitionService.idCardOcr(image, isFront));
    }

    @Operation(summary = "银行卡识别")
    @PostMapping("/bankcard")
    public Result<BankCardOcrResult> bankCardOcr(
            @RequestParam("image") MultipartFile image) {
        return Result.success(wxImageRecognitionService.bankCardOcr(image));
    }

    @Operation(summary = "营业执照识别")
    @PostMapping("/bizlicense")
    public Result<BusinessLicenseOcrResult> bizLicenseOcr(
            @RequestParam("image") MultipartFile image) {
        return Result.success(wxImageRecognitionService.bizLicenseOcr(image));
    }

    @Operation(summary = "营业执照识别")
    @PostMapping("/yingyeimage")
    public Result<BusinessLicenseOcrResult> yingyeimage(
            @RequestParam("image") MultipartFile image) {
        return Result.success(wxImageRecognitionService.bizLicenseOcr(image));
    }

    @Operation(summary = "驾驶证识别")
    @PostMapping("/drivinglicense")
    public Result<DrivingLicenseOcrResult> drivingLicenseOcr(
            @RequestParam("image") MultipartFile image) {
        return Result.success(wxImageRecognitionService.drivingLicenseOcr(image));
    }

    @Operation(summary = "行驶证识别")
    @PostMapping("/driving")
    public Result<VehicleLicenseOcrResult> vehicleLicenseOcr(
            @RequestParam("image") MultipartFile image) {
        return Result.success(wxImageRecognitionService.vehicleLicenseOcr(image));
    }
}
