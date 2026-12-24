package com.example.ht.ai.util;

import lombok.extern.slf4j.Slf4j;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.net.URI;

/**
 * 图片质量检测工具类
 * 
 * @author ht
 * @since 2025-10-16
 */
@Slf4j
public class ImageQualityDetector {

    /**
     * 综合检测图片质量
     * 
     * @param imageUrl 图片URL
     * @return 质量评分 (0-100)
     */
    public static Integer detectQuality(String imageUrl) {
        try {
            BufferedImage image = downloadImage(imageUrl);
            if (image == null) {
                return 50; // 默认中等质量
            }

            // 1. 分辨率评分 (30%)
            int resolutionScore = calculateResolutionScore(image);
            
            // 2. 清晰度评分 (40%)
            int sharpnessScore = calculateSharpnessScore(image);
            
            // 3. 亮度评分 (20%)
            int brightnessScore = calculateBrightnessScore(image);
            
            // 4. 尺寸合理性评分 (10%)
            int sizeScore = calculateSizeScore(image);

            // 综合评分
            int finalScore = (int) (
                    resolutionScore * 0.3 + 
                    sharpnessScore * 0.4 + 
                    brightnessScore * 0.2 + 
                    sizeScore * 0.1
            );

            log.info("图片质量检测完成: url={}, resolution={}, sharpness={}, brightness={}, size={}, final={}", 
                    imageUrl, resolutionScore, sharpnessScore, brightnessScore, sizeScore, finalScore);

            return Math.max(0, Math.min(100, finalScore)); // 限制在0-100范围

        } catch (Exception e) {
            log.error("图片质量检测失败: url={}, error={}", imageUrl, e.getMessage());
            return 60; // 异常时返回中等质量
        }
    }

    /**
     * 下载图片
     */
    private static BufferedImage downloadImage(String imageUrl) {
        try {
            URI uri = URI.create(imageUrl);
            return ImageIO.read(uri.toURL().openStream());
        } catch (Exception e) {
            log.error("图片下载失败: url={}", imageUrl, e);
            return null;
        }
    }

    /**
     * 计算分辨率评分
     * 高分辨率图片得分更高
     */
    private static int calculateResolutionScore(BufferedImage image) {
        int width = image.getWidth();
        int height = image.getHeight();
        long totalPixels = (long) width * height;

        // 分辨率评分标准
        if (totalPixels >= 4000000) { // >= 4MP (2000x2000)
            return 100;
        } else if (totalPixels >= 2000000) { // >= 2MP (1414x1414)
            return 90;
        } else if (totalPixels >= 1000000) { // >= 1MP (1000x1000)
            return 80;
        } else if (totalPixels >= 500000) { // >= 0.5MP (707x707)
            return 70;
        } else if (totalPixels >= 250000) { // >= 0.25MP (500x500)
            return 60;
        } else {
            return 40; // 分辨率太低
        }
    }

    /**
     * 计算清晰度评分（基于拉普拉斯算子）
     * 检测图片边缘锐利度
     */
    private static int calculateSharpnessScore(BufferedImage image) {
        int width = image.getWidth();
        int height = image.getHeight();

        // 转换为灰度图
        BufferedImage grayImage = toGrayscale(image);

        // 采样检测（避免计算量过大）
        int sampleSize = Math.min(200, Math.min(width, height));
        int stepX = Math.max(1, width / sampleSize);
        int stepY = Math.max(1, height / sampleSize);

        double variance = 0.0;
        int count = 0;

        // 使用拉普拉斯算子计算方差
        for (int y = 1; y < height - 1; y += stepY) {
            for (int x = 1; x < width - 1; x += stepX) {
                int center = getGrayValue(grayImage, x, y);
                
                // 拉普拉斯算子（4邻域）
                int top = getGrayValue(grayImage, x, y - 1);
                int bottom = getGrayValue(grayImage, x, y + 1);
                int left = getGrayValue(grayImage, x - 1, y);
                int right = getGrayValue(grayImage, x + 1, y);
                
                int laplacian = Math.abs(4 * center - top - bottom - left - right);
                variance += laplacian * laplacian;
                count++;
            }
        }

        variance = count > 0 ? variance / count : 0;

        // 方差越大，图片越清晰
        if (variance >= 10000) {
            return 100;
        } else if (variance >= 5000) {
            return 90;
        } else if (variance >= 2000) {
            return 80;
        } else if (variance >= 1000) {
            return 70;
        } else if (variance >= 500) {
            return 60;
        } else {
            return 40; // 图片模糊
        }
    }

    /**
     * 计算亮度评分
     * 亮度适中的图片得分更高
     */
    private static int calculateBrightnessScore(BufferedImage image) {
        int width = image.getWidth();
        int height = image.getHeight();

        // 采样计算平均亮度
        int sampleSize = 100;
        int stepX = Math.max(1, width / sampleSize);
        int stepY = Math.max(1, height / sampleSize);

        long totalBrightness = 0;
        int count = 0;

        for (int y = 0; y < height; y += stepY) {
            for (int x = 0; x < width; x += stepX) {
                int rgb = image.getRGB(x, y);
                int r = (rgb >> 16) & 0xFF;
                int g = (rgb >> 8) & 0xFF;
                int b = rgb & 0xFF;
                
                // 计算亮度（加权平均）
                int brightness = (int) (0.299 * r + 0.587 * g + 0.114 * b);
                totalBrightness += brightness;
                count++;
            }
        }

        int avgBrightness = count > 0 ? (int) (totalBrightness / count) : 128;

        // 理想亮度范围：80-180
        if (avgBrightness >= 80 && avgBrightness <= 180) {
            // 越接近128越好
            int deviation = Math.abs(avgBrightness - 128);
            return 100 - (deviation / 2);
        } else if (avgBrightness < 50) {
            return 40; // 太暗
        } else if (avgBrightness > 200) {
            return 40; // 过曝
        } else {
            return 60; // 一般
        }
    }

    /**
     * 计算尺寸合理性评分
     * 检查图片宽高比和尺寸
     */
    private static int calculateSizeScore(BufferedImage image) {
        int width = image.getWidth();
        int height = image.getHeight();

        // 检查是否为极端比例
        double aspectRatio = (double) width / height;
        
        if (aspectRatio < 0.2 || aspectRatio > 5.0) {
            return 50; // 比例异常
        } else if (aspectRatio >= 0.5 && aspectRatio <= 2.0) {
            return 100; // 比例合理
        } else {
            return 80; // 比例可接受
        }
    }

    /**
     * 转换为灰度图
     */
    private static BufferedImage toGrayscale(BufferedImage image) {
        int width = image.getWidth();
        int height = image.getHeight();
        BufferedImage gray = new BufferedImage(width, height, BufferedImage.TYPE_BYTE_GRAY);
        
        Graphics2D g2d = gray.createGraphics();
        g2d.drawImage(image, 0, 0, null);
        g2d.dispose();
        
        return gray;
    }

    /**
     * 获取灰度值
     */
    private static int getGrayValue(BufferedImage grayImage, int x, int y) {
        int rgb = grayImage.getRGB(x, y);
        return rgb & 0xFF; // 灰度图的R=G=B
    }
}

