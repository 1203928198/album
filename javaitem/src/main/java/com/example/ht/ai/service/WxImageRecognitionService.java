package com.example.ht.ai.service;

import com.example.ht.ai.dto.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * 微信图像识别服务接口
 */
public interface WxImageRecognitionService {

    /**
     * 身份证识别
     * @param image 图片
     * @param isFront true=正面，false=反面
     */
    IdCardOcrResult idCardOcr(MultipartFile image, Boolean isFront);

    /**
     * 银行卡识别
     */
    BankCardOcrResult bankCardOcr(MultipartFile image);

    /**
     * 营业执照识别
     */
    BusinessLicenseOcrResult bizLicenseOcr(MultipartFile image);

    /**
     * 驾驶证识别
     */
    DrivingLicenseOcrResult drivingLicenseOcr(MultipartFile image);

    /**
     * 行驶证识别
     */
    VehicleLicenseOcrResult vehicleLicenseOcr(MultipartFile image);
}
