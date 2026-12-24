package com.example.ht.service;

import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 图片搜索服务接口
 * 
 * @author ht
 * @since 2024-01-01
 */
public interface ImageSearchService {
    
    /**
     * 根据上传的图片提取特征并搜索相似商品
     * 
     * @param image 上传的图片文件
     * @param threshold 相似度阈值
     * @return 相似商品ID列表（按相似度降序）
     */
    List<Long> searchSimilarProducts(MultipartFile image, double threshold);
    
    /**
     * 计算两个图片的相似度
     * 
     * @param image1Url 图片1的URL
     * @param image2Url 图片2的URL
     * @return 相似度分数（0-1，1表示完全相同）
     */
    double calculateSimilarity(String image1Url, String image2Url);
    
    /**
     * 提取图片特征
     * 
     * @param imageUrl 图片URL
     * @return 图片特征向量
     */
    double[] extractFeatures(String imageUrl);
    
    /**
     * 保存图片特征到缓存或数据库
     * 
     * @param productId 商品ID
     * @param imageUrl 图片URL
     * @param features 特征向量
     */
    void saveImageFeatures(Long productId, String imageUrl, double[] features);
    
    /**
     * 验证图片文件格式
     * 
     * @param image 图片文件
     * @return 是否是有效的图片格式
     */
    boolean isValidImageFormat(MultipartFile image);
}