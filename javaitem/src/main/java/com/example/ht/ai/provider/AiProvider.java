package com.example.ht.ai.provider;

import com.example.ht.ai.dto.ImageRecognitionResult;

import java.util.List;

/**
 * AI服务提供商接口
 * 
 * @author Sky
 * @since 2025-10-17
 */
public interface AiProvider {

    /**
     * 图像识别
     * 
     * @param imageUrl 图片URL
     * @return 识别结果
     */
    List<ImageRecognitionResult> recognizeImage(String imageUrl);

    /**
     * OCR文字识别
     * 
     * @param imageUrl 图片URL
     * @return 识别的文字
     */
    String ocrText(String imageUrl);

    /**
     * 获取服务商名称
     */
    String getProviderName();
}

