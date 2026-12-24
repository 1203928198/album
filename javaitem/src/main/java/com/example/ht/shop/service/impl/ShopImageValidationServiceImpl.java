package com.example.ht.shop.service.impl;

import com.example.ht.service.FileSecurityService;
import com.example.ht.shop.service.ShopImageValidationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;

/**
 * 店铺图片资源校验服务实现类
 * 
 * @author ht
 * @since 2024-01-01
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ShopImageValidationServiceImpl implements ShopImageValidationService {
    
    private final FileSecurityService fileSecurityService;
    
    @Override
    public ImageValidationResult validateShopLogo(MultipartFile file) {
        return validateImage(file, ImageValidationConfig.forShopLogo());
    }
    
    @Override
    public ImageValidationResult validateShopBanner(MultipartFile file) {
        return validateImage(file, ImageValidationConfig.forShopBanner());
    }
    
    @Override
    public ImageValidationResult validateProductImage(MultipartFile file) {
        return validateImage(file, ImageValidationConfig.forProductImage());
    }
    
    @Override
    public ImageValidationResult validateImage(MultipartFile file, ImageValidationConfig config) {
        try {
            // 1. 基础文件安全校验
            FileSecurityService.FileSecurityResult securityResult = fileSecurityService.validateFile(file);
            if (!securityResult.isValid()) {
                return ImageValidationResult.failure("SECURITY_VALIDATION_FAILED", 
                    "文件安全校验失败：" + securityResult.getErrorMessage());
            }
            
            // 2. 文件大小校验
            if (file.getSize() > config.getMaxSize()) {
                return ImageValidationResult.failure("FILE_SIZE_EXCEEDED", 
                    String.format("文件大小超出限制，最大允许 %.1f MB", config.getMaxSize() / (1024.0 * 1024.0)));
            }
            
            // 3. MIME类型校验
            String contentType = file.getContentType();
            if (contentType == null || !Arrays.asList(config.getAllowedMimeTypes()).contains(contentType)) {
                return ImageValidationResult.failure("INVALID_MIME_TYPE", 
                    "不支持的图片格式，支持的格式：" + String.join(", ", config.getAllowedMimeTypes()));
            }
            
            // 4. 文件扩展名校验
            String fileName = file.getOriginalFilename();
            if (fileName == null || !isValidImageExtension(fileName, config.getAllowedFormats())) {
                return ImageValidationResult.failure("INVALID_FILE_EXTENSION", 
                    "不支持的文件扩展名，支持的格式：" + String.join(", ", config.getAllowedFormats()));
            }
            
            // 5. 读取图片信息
            ImageInfo imageInfo;
            try (InputStream inputStream = file.getInputStream()) {
                BufferedImage image = ImageIO.read(inputStream);
                if (image == null) {
                    return ImageValidationResult.failure("INVALID_IMAGE_FILE", 
                        "无法读取图片文件，可能文件已损坏或不是有效的图片格式");
                }
                
                String format = getImageFormat(fileName);
                imageInfo = new ImageInfo(
                    image.getWidth(), 
                    image.getHeight(), 
                    format, 
                    file.getSize(), 
                    contentType
                );
            }
            
            // 6. 图片尺寸校验
            ImageValidationResult sizeResult = validateImageSize(imageInfo, config);
            if (!sizeResult.isValid()) {
                return sizeResult;
            }
            
            // 7. 宽高比校验
            ImageValidationResult aspectRatioResult = validateAspectRatio(imageInfo, config);
            if (!aspectRatioResult.isValid()) {
                return aspectRatioResult;
            }
            
            log.debug("图片校验成功: {}x{}, 大小: {} bytes, 格式: {}", 
                imageInfo.getWidth(), imageInfo.getHeight(), imageInfo.getSize(), imageInfo.getFormat());
            
            return ImageValidationResult.success(imageInfo);
            
        } catch (IOException e) {
            log.error("读取图片文件时发生异常", e);
            return ImageValidationResult.failure("IMAGE_READ_ERROR", 
                "读取图片文件失败：" + e.getMessage());
        } catch (Exception e) {
            log.error("图片校验时发生异常", e);
            return ImageValidationResult.failure("VALIDATION_ERROR", 
                "图片校验失败：" + e.getMessage());
        }
    }
    
    /**
     * 校验文件扩展名
     */
    private boolean isValidImageExtension(String fileName, String[] allowedFormats) {
        if (fileName == null || fileName.isEmpty()) {
            return false;
        }
        
        int lastDotIndex = fileName.lastIndexOf('.');
        if (lastDotIndex == -1 || lastDotIndex == fileName.length() - 1) {
            return false;
        }
        
        String extension = fileName.substring(lastDotIndex + 1).toLowerCase();
        return Arrays.asList(allowedFormats).contains(extension);
    }
    
    /**
     * 获取图片格式
     */
    private String getImageFormat(String fileName) {
        if (fileName == null || fileName.isEmpty()) {
            return "unknown";
        }
        
        int lastDotIndex = fileName.lastIndexOf('.');
        if (lastDotIndex == -1 || lastDotIndex == fileName.length() - 1) {
            return "unknown";
        }
        
        return fileName.substring(lastDotIndex + 1).toLowerCase();
    }
    
    /**
     * 校验图片尺寸
     */
    private ImageValidationResult validateImageSize(ImageInfo imageInfo, ImageValidationConfig config) {
        int width = imageInfo.getWidth();
        int height = imageInfo.getHeight();
        
        // 宽度校验
        if (width < config.getMinWidth()) {
            return ImageValidationResult.failure("IMAGE_WIDTH_TOO_SMALL", 
                String.format("图片宽度过小，最小要求 %d 像素，当前 %d 像素", config.getMinWidth(), width));
        }
        
        if (width > config.getMaxWidth()) {
            return ImageValidationResult.failure("IMAGE_WIDTH_TOO_LARGE", 
                String.format("图片宽度过大，最大允许 %d 像素，当前 %d 像素", config.getMaxWidth(), width));
        }
        
        // 高度校验
        if (height < config.getMinHeight()) {
            return ImageValidationResult.failure("IMAGE_HEIGHT_TOO_SMALL", 
                String.format("图片高度过小，最小要求 %d 像素，当前 %d 像素", config.getMinHeight(), height));
        }
        
        if (height > config.getMaxHeight()) {
            return ImageValidationResult.failure("IMAGE_HEIGHT_TOO_LARGE", 
                String.format("图片高度过大，最大允许 %d 像素，当前 %d 像素", config.getMaxHeight(), height));
        }
        
        // 正方形校验
        if (config.isRequireSquare() && width != height) {
            return ImageValidationResult.failure("IMAGE_NOT_SQUARE", 
                String.format("图片必须是正方形，当前尺寸 %dx%d", width, height));
        }
        
        return ImageValidationResult.success(imageInfo);
    }
    
    /**
     * 校验宽高比
     */
    private ImageValidationResult validateAspectRatio(ImageInfo imageInfo, ImageValidationConfig config) {
        int width = imageInfo.getWidth();
        int height = imageInfo.getHeight();
        
        if (height == 0) {
            return ImageValidationResult.failure("IMAGE_INVALID_DIMENSIONS", "图片尺寸无效");
        }
        
        double aspectRatio = (double) width / height;
        
        if (aspectRatio < config.getMinAspectRatio()) {
            return ImageValidationResult.failure("IMAGE_ASPECT_RATIO_TOO_SMALL", 
                String.format("图片宽高比过小，最小要求 %.2f，当前 %.2f", config.getMinAspectRatio(), aspectRatio));
        }
        
        if (aspectRatio > config.getMaxAspectRatio()) {
            return ImageValidationResult.failure("IMAGE_ASPECT_RATIO_TOO_LARGE", 
                String.format("图片宽高比过大，最大允许 %.2f，当前 %.2f", config.getMaxAspectRatio(), aspectRatio));
        }
        
        return ImageValidationResult.success(imageInfo);
    }
}