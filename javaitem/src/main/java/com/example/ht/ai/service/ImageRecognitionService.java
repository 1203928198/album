package com.example.ht.ai.service;

import com.alibaba.fastjson2.JSONObject;
import com.example.ht.ai.dto.*;

import java.util.HashMap;
import java.util.List;

/**
 * 图像识别服务接口
 * 
 * @author Sky
 * @since 2025-10-17
 */
public interface ImageRecognitionService {

    /**
     * 商品图像识别
     * 
     * @param imageUrl 图片URL
     * @return 识别结果列表
     */
    List<ImageRecognitionResult> recognizeProduct(String imageUrl);

    /**
     * 通用物体识别
     * 
     * @param imageUrl 图片URL
     * @return 识别结果列表
     */
    List<ImageRecognitionResult> recognizeObject(String imageUrl);

    /**
     * 商品相似度搜索（以图搜图优化版）
     * 
     * @param imageUrl 图片URL
     * @param topN 返回前N个最相似的商品
     * @return 相似商品ID列表
     */
    List<Long> searchSimilarProducts(String imageUrl, Integer topN);

    /**
     * 文字识别OCR
     * 
     * @param imageUrl 图片URL
     * @return 识别的文字内容
     */
    String recognizeText(String imageUrl);

    /**
     * 图片质量检测
     * 
     * @param imageUrl 图片URL
     * @return 质量评分（0-100）
     */
    Integer detectImageQuality(String imageUrl);

    /**
     * 检索照片入库
     *
     * @param file 照片二进制
     * @param id 参数
     */
    void importImage(byte[] file, Long id);
    void importImage(String image, Long id);

    /**
     * 检索图片
     *
     * @param file 图片二进制
     * @return 商品id列表
     */
    SearchImageResult searchImage(byte[] file);
    SearchImageResult searchImage(String image);

    /**
     * 检索图片
     *
     * @param file 图片二进制
     * @param pageNo 页码
     * @param pageSize 页数
     * @return 商品id列表
     */
    SearchImageResult searchImage(byte[] file, int pageNo, int pageSize);

    /**
     * 检索图片
     *
     * @param file 图片二进制
     * @param options 参数
     * @return 商品id列表
     */
    SearchImageResult searchImage(byte[] file, HashMap<String, String> options);
    SearchImageResult searchImage(String image, HashMap<String, String> options);

    /**
     * 更新图片
     *
     * @param file 图片二进制
     * @param id 参数
     */
    void updateImage(byte[] file, List<Long> id);
    void updateImage(String image, List<Long> id);

    /**
     * 删除图片
     *
     * @param file 图片二进制
     */
    void deletedImage(byte[] file, Long id);
    void deletedImage(String image, Long id);

    /**
     * 检索完全相同的照片
     * @param file 照片文件
     * @return 商品id列表
     */
    List<Long> findSameImage(byte[] file);

    /**
     * 检索完全相同的照片
     * @param image 照片链接
     * @return 商品id列表
     */
    List<Long> findSameImage(String image);

    /**
     * 身份证识别
     *
     * @param file 身份证文件
     * @param isFront 是否是正面 true-身份证含照片的一面 false-身份证带国徽的一面
     * @return 识别结果
     */
    IdCardOcrResult idCardOcr(byte[] file, Boolean isFront);

    /**
     * 银行卡识别
     *
     * @param file 银行卡文件
     * @return 结果
     */
    BankCardOcrResult bankCardOcr(byte[] file);

    /**
     * 营业执照识别
     *
     * @param file 营业执照文件
     * @return 结果
     */
    BusinessLicenseOcrResult businessLicenseOcr(byte[] file);

    /**
     * 条形码识别
     * @param file 条形码文件
     * @return 结果
     */
    QrcodeOcrResult qrcodeOcr(byte[] file);

    /**
     * 快递单面识别
     * @param file 文件
     * @return 结果
     */
    List<WaybillOcrResult> waybillOcr(byte[] file);

}

