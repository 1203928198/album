package com.example.ht.ai.controller;

import com.example.ht.ai.dto.*;
import com.example.ht.ai.service.ImageRecognitionService;
import com.example.ht.common.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * 图像识别控制器
 * 只在配置了百度AI时才启用
 *
 * @author Sky
 * @since 2025-10-17
 */
@Slf4j
@RestController
@RequestMapping("/ai")
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "baidu_aip.search_image", name = "app_id")
@Tag(name = "AI Image Recognition", description = "AI图像识别接口")
public class ImageRecognitionController {

    private final ImageRecognitionService imageRecognitionService;

    @Operation(summary = "商品图像识别", description = "识别图片中的商品信息")
    @PostMapping("/recognize/product")
    public Result<List<ImageRecognitionResult>> recognizeProduct(
            @RequestBody Map<String, String> request) {
        
        String imageUrl = request.get("imageUrl");
        log.info("商品图像识别: imageUrl={}", imageUrl);

        if (imageUrl == null || imageUrl.isEmpty()) {
            return Result.error(400, "图片URL不能为空");
        }

        List<ImageRecognitionResult> results = imageRecognitionService.recognizeProduct(imageUrl);
        return Result.success(results);
    }

    @Operation(summary = "通用物体识别", description = "识别图片中的物体")
    @PostMapping("/recognize/object")
    public Result<List<ImageRecognitionResult>> recognizeObject(
            @RequestBody Map<String, String> request) {
        
        String imageUrl = request.get("imageUrl");
        log.info("通用物体识别: imageUrl={}", imageUrl);

        if (imageUrl == null || imageUrl.isEmpty()) {
            return Result.error(400, "图片URL不能为空");
        }

        List<ImageRecognitionResult> results = imageRecognitionService.recognizeObject(imageUrl);
        return Result.success(results);
    }

    @Operation(summary = "以图搜图", description = "根据图片搜索相似商品")
    @PostMapping("/search/similar")
    public Result<List<Long>> searchSimilar(
            @RequestBody Map<String, Object> request) {
        
        String imageUrl = (String) request.get("imageUrl");
        Integer topN = request.get("topN") != null ? 
                Integer.parseInt(request.get("topN").toString()) : 20;
        
        log.info("以图搜图: imageUrl={}, topN={}", imageUrl, topN);

        if (imageUrl == null || imageUrl.isEmpty()) {
            return Result.error(400, "图片URL不能为空");
        }

        List<Long> productIds = imageRecognitionService.searchSimilarProducts(imageUrl, topN);
        return Result.success(productIds);
    }

    @Operation(summary = "OCR文字识别", description = "识别图片中的文字内容")
    @PostMapping("/ocr/text")
    public Result<String> ocrText(
            @RequestBody Map<String, String> request) {
        
        String imageUrl = request.get("imageUrl");
        log.info("OCR文字识别: imageUrl={}", imageUrl);

        if (imageUrl == null || imageUrl.isEmpty()) {
            return Result.error(400, "图片URL不能为空");
        }

        String text = imageRecognitionService.recognizeText(imageUrl);
        return Result.success(text);
    }

    @Operation(summary = "图片质量检测", description = "检测图片质量评分")
    @PostMapping("/detect/quality")
    public Result<Integer> detectQuality(
            @RequestBody Map<String, String> request) {
        
        String imageUrl = request.get("imageUrl");
        log.info("图片质量检测: imageUrl={}", imageUrl);

        if (imageUrl == null || imageUrl.isEmpty()) {
            return Result.error(400, "图片URL不能为空");
        }

        Integer quality = imageRecognitionService.detectImageQuality(imageUrl);
        return Result.success(quality);
    }

    /**
     * 身份证识别
     */
    @PostMapping("/idCardRecognize")
    public Result<IdCardOcrResult> idCardRecognize(@RequestParam("image") MultipartFile image,
                                                   @RequestParam("isFront") Boolean isFront) {
        IdCardOcrResult idCardOcrResult;
        try {
            idCardOcrResult = imageRecognitionService.idCardOcr(image.getBytes(), isFront);
        } catch (IOException e) {
            return Result.error("文件异常，无法解析");
        }
        return Result.success(idCardOcrResult);
    }

    /**
     * 银行卡解析
     */
    @PostMapping("/bankCardRecognize")
    public Result<BankCardOcrResult> bankCardRecognize(@RequestParam("image") MultipartFile image) {
        BankCardOcrResult bankCardOcrResult;
        try {
            bankCardOcrResult = imageRecognitionService.bankCardOcr(image.getBytes());
        } catch (IOException e) {
            return Result.error("文件异常，无法解析");
        }
        return Result.success(bankCardOcrResult);
    }

    /**
     * 营业执照解析
     */
    @PostMapping("/businessLicenseRecognize")
    public Result<BusinessLicenseOcrResult> businessLicenseRecognize(@RequestParam("image") MultipartFile image) {
        BusinessLicenseOcrResult businessLicenseOcrResult;
        try {
            businessLicenseOcrResult = imageRecognitionService.businessLicenseOcr(image.getBytes());
        } catch (IOException e) {
            return Result.error("文件异常，无法解析");
        }
        return Result.success(businessLicenseOcrResult);
    }

    /**
     * 条码解析
     */
    @PostMapping("/qrcodeOcrRecognize")
    public Result<QrcodeOcrResult> qrcodeOcrRecognize(@RequestParam("image") MultipartFile file) {
        QrcodeOcrResult qrcodeOcrResult;
        try {
            qrcodeOcrResult = imageRecognitionService.qrcodeOcr(file.getBytes());
        } catch (IOException e) {
            return Result.error("文件异常，无法解析");
        }
        return Result.success(qrcodeOcrResult);
    }

    /**
     * 快递单面解析
     */
    @PostMapping("/waybillOcrRecognize")
    public Result<List<WaybillOcrResult>> waybillOcrRecognize(@RequestParam("image") MultipartFile file) {
        List<WaybillOcrResult> waybillOcrResult;
        try {
            waybillOcrResult = imageRecognitionService.waybillOcr(file.getBytes());
        } catch (IOException e) {
            return Result.error("文件异常，无法解析");
        }
        return Result.success(waybillOcrResult);
    }
}

