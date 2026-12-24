package com.example.ht.service.impl;

import com.example.ht.service.ImageSearchService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/**
 * 图片搜索服务实现类
 * 
 * @author ht
 * @since 2024-01-01
 */
@Slf4j
@Service
public class ImageSearchServiceImpl implements ImageSearchService {
    
    private static final List<String> VALID_IMAGE_TYPES = Arrays.asList(
            "image/jpeg", "image/jpg", "image/png", "image/gif", "image/bmp", "image/webp"
    );
    
    private static final long MAX_IMAGE_SIZE = 10 * 1024 * 1024; // 10MB
    
    @Override
    public List<Long> searchSimilarProducts(MultipartFile image, double threshold) {
        try {
            log.info("开始以图搜图，文件大小: {} bytes, 相似度阈值: {}", 
                    image.getSize(), threshold);
            
            // 验证图片格式
            if (!isValidImageFormat(image)) {
                throw new IllegalArgumentException("不支持的图片格式");
            }
            
            // 提取上传图片的特征
            double[] uploadedImageFeatures = extractFeaturesFromUploadedImage(image);
            
            // 模拟搜索相似商品
            List<Long> similarProductIds = findSimilarProductsByFeatures(uploadedImageFeatures, threshold);
            
            log.info("以图搜图完成，找到 {} 个相似商品", similarProductIds.size());
            return similarProductIds;
            
        } catch (Exception e) {
            log.error("以图搜图失败", e);
            throw new RuntimeException("以图搜图失败: " + e.getMessage());
        }
    }
    
    @Override
    public double calculateSimilarity(String image1Url, String image2Url) {
        try {
            // 提取两个图片的特征
            double[] features1 = extractFeatures(image1Url);
            double[] features2 = extractFeatures(image2Url);
            
            // 计算余弦相似度
            return calculateCosineSimilarity(features1, features2);
            
        } catch (Exception e) {
            log.error("计算图片相似度失败: image1={}, image2={}", image1Url, image2Url, e);
            return 0.0;
        }
    }
    
    @Override
    public double[] extractFeatures(String imageUrl) {
        // 模拟特征提取，返回一个128维特征向量
        log.debug("提取图片特征: {}", imageUrl);
        
        Random random = new Random(imageUrl.hashCode());
        double[] features = new double[128];
        for (int i = 0; i < features.length; i++) {
            features[i] = random.nextGaussian();
        }
        return features;
    }
    
    @Override
    public void saveImageFeatures(Long productId, String imageUrl, double[] features) {
        try {
            log.debug("保存图片特征: productId={}, imageUrl={}, featureSize={}", 
                    productId, imageUrl, features.length);
        } catch (Exception e) {
            log.error("保存图片特征失败: productId={}, imageUrl={}", productId, imageUrl, e);
        }
    }
    
    @Override
    public boolean isValidImageFormat(MultipartFile image) {
        if (image == null || image.isEmpty()) {
            return false;
        }
        
        // 检查文件大小
        if (image.getSize() > MAX_IMAGE_SIZE) {
            log.warn("图片文件过大: {} bytes", image.getSize());
            return false;
        }
        
        // 检查MIME类型
        String contentType = image.getContentType();
        if (contentType == null || !VALID_IMAGE_TYPES.contains(contentType.toLowerCase())) {
            log.warn("不支持的图片格式: {}", contentType);
            return false;
        }
        
        // 检查文件扩展名
        String filename = image.getOriginalFilename();
        if (filename != null) {
            String extension = filename.toLowerCase();
            boolean hasValidExtension = extension.endsWith(".jpg") || 
                                      extension.endsWith(".jpeg") || 
                                      extension.endsWith(".png") || 
                                      extension.endsWith(".gif") || 
                                      extension.endsWith(".bmp") || 
                                      extension.endsWith(".webp");
            if (!hasValidExtension) {
                log.warn("文件扩展名无效: {}", filename);
                return false;
            }
        }
        
        return true;
    }
    
    /**
     * 从上传的图片文件中提取特征
     */
    private double[] extractFeaturesFromUploadedImage(MultipartFile image) {
        try {
            // 模拟特征提取
            String filename = image.getOriginalFilename();
            Random random = new Random(filename != null ? filename.hashCode() : 0);
            
            double[] features = new double[128];
            for (int i = 0; i < features.length; i++) {
                features[i] = random.nextGaussian();
            }
            
            log.debug("从上传图片提取特征完成，特征维度: {}", features.length);
            return features;
            
        } catch (Exception e) {
            log.error("提取上传图片特征失败", e);
            throw new RuntimeException("特征提取失败");
        }
    }
    
    /**
     * 根据特征向量查找相似商品
     */
    private List<Long> findSimilarProductsByFeatures(double[] features, double threshold) {
        // 模拟返回一些商品ID
        List<Long> similarProducts = new ArrayList<>();
        
        // 基于特征的哈希值模拟相似商品
        Random random = new Random(Arrays.hashCode(features));
        int count = random.nextInt(10) + 1; // 1-10个相似商品
        
        for (int i = 0; i < count; i++) {
            long productId = random.nextInt(1000) + 1; // 1-1000的商品ID
            similarProducts.add(productId);
        }
        
        return similarProducts;
    }
    
    /**
     * 计算两个向量的余弦相似度
     */
    private double calculateCosineSimilarity(double[] vector1, double[] vector2) {
        if (vector1.length != vector2.length) {
            throw new IllegalArgumentException("向量维度不匹配");
        }
        
        double dotProduct = 0.0;
        double norm1 = 0.0;
        double norm2 = 0.0;
        
        for (int i = 0; i < vector1.length; i++) {
            dotProduct += vector1[i] * vector2[i];
            norm1 += vector1[i] * vector1[i];
            norm2 += vector2[i] * vector2[i];
        }
        
        double denominator = Math.sqrt(norm1) * Math.sqrt(norm2);
        if (denominator == 0) {
            return 0.0;
        }
        
        return dotProduct / denominator;
    }
}