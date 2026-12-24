package com.example.ht.shop.service;

import org.springframework.web.multipart.MultipartFile;

/**
 * 店铺图片资源校验服务接口
 * 
 * @author ht
 * @since 2024-01-01
 */
public interface ShopImageValidationService {
    
    /**
     * 校验店铺Logo图片
     * 
     * @param file 上传的图片文件
     * @return 校验结果
     */
    ImageValidationResult validateShopLogo(MultipartFile file);
    
    /**
     * 校验店铺Banner图片
     * 
     * @param file 上传的图片文件
     * @return 校验结果
     */
    ImageValidationResult validateShopBanner(MultipartFile file);
    
    /**
     * 校验商品图片
     * 
     * @param file 上传的图片文件
     * @return 校验结果
     */
    ImageValidationResult validateProductImage(MultipartFile file);
    
    /**
     * 通用图片校验
     * 
     * @param file 上传的图片文件
     * @param config 校验配置
     * @return 校验结果
     */
    ImageValidationResult validateImage(MultipartFile file, ImageValidationConfig config);
    
    /**
     * 图片校验结果类
     */
    class ImageValidationResult {
        private boolean valid;
        private String errorCode;
        private String errorMessage;
        private ImageInfo imageInfo;
        
        public static ImageValidationResult success(ImageInfo imageInfo) {
            ImageValidationResult result = new ImageValidationResult();
            result.valid = true;
            result.imageInfo = imageInfo;
            return result;
        }
        
        public static ImageValidationResult failure(String errorCode, String errorMessage) {
            ImageValidationResult result = new ImageValidationResult();
            result.valid = false;
            result.errorCode = errorCode;
            result.errorMessage = errorMessage;
            return result;
        }
        
        // Getters and Setters
        public boolean isValid() { return valid; }
        public void setValid(boolean valid) { this.valid = valid; }
        
        public String getErrorCode() { return errorCode; }
        public void setErrorCode(String errorCode) { this.errorCode = errorCode; }
        
        public String getErrorMessage() { return errorMessage; }
        public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
        
        public ImageInfo getImageInfo() { return imageInfo; }
        public void setImageInfo(ImageInfo imageInfo) { this.imageInfo = imageInfo; }
    }
    
    /**
     * 图片信息类
     */
    class ImageInfo {
        private int width;
        private int height;
        private String format;
        private long size;
        private String mimeType;
        
        public ImageInfo(int width, int height, String format, long size, String mimeType) {
            this.width = width;
            this.height = height;
            this.format = format;
            this.size = size;
            this.mimeType = mimeType;
        }
        
        // Getters and Setters
        public int getWidth() { return width; }
        public void setWidth(int width) { this.width = width; }
        
        public int getHeight() { return height; }
        public void setHeight(int height) { this.height = height; }
        
        public String getFormat() { return format; }
        public void setFormat(String format) { this.format = format; }
        
        public long getSize() { return size; }
        public void setSize(long size) { this.size = size; }
        
        public String getMimeType() { return mimeType; }
        public void setMimeType(String mimeType) { this.mimeType = mimeType; }
    }
    
    /**
     * 图片校验配置类
     */
    class ImageValidationConfig {
        private int minWidth;
        private int maxWidth;
        private int minHeight;
        private int maxHeight;
        private long maxSize;
        private String[] allowedFormats;
        private String[] allowedMimeTypes;
        private boolean requireSquare; // 是否要求正方形
        private double minAspectRatio; // 最小宽高比
        private double maxAspectRatio; // 最大宽高比
        
        public ImageValidationConfig() {
            // 默认配置
            this.minWidth = 1;
            this.maxWidth = 5000;
            this.minHeight = 1;
            this.maxHeight = 5000;
            this.maxSize = 10 * 1024 * 1024; // 10MB
            this.allowedFormats = new String[]{"jpg", "jpeg", "png", "webp"};
            this.allowedMimeTypes = new String[]{"image/jpeg", "image/png", "image/webp"};
            this.requireSquare = false;
            this.minAspectRatio = 0.1;
            this.maxAspectRatio = 10.0;
        }
        
        // 静态工厂方法
        public static ImageValidationConfig forShopLogo() {
            ImageValidationConfig config = new ImageValidationConfig();
            config.minWidth = 100;
            config.maxWidth = 800;
            config.minHeight = 100;
            config.maxHeight = 800;
            config.maxSize = 2 * 1024 * 1024; // 2MB
            config.requireSquare = true; // Logo要求正方形
            return config;
        }
        
        public static ImageValidationConfig forShopBanner() {
            ImageValidationConfig config = new ImageValidationConfig();
            config.minWidth = 800;
            config.maxWidth = 2000;
            config.minHeight = 300;
            config.maxHeight = 800;
            config.maxSize = 5 * 1024 * 1024; // 5MB
            config.minAspectRatio = 2.0; // Banner要求宽高比至少2:1
            config.maxAspectRatio = 4.0; // 最大4:1
            return config;
        }
        
        public static ImageValidationConfig forProductImage() {
            ImageValidationConfig config = new ImageValidationConfig();
            config.minWidth = 300;
            config.maxWidth = 2000;
            config.minHeight = 300;
            config.maxHeight = 2000;
            config.maxSize = 3 * 1024 * 1024; // 3MB
            config.minAspectRatio = 0.8; // 商品图片宽高比范围较宽
            config.maxAspectRatio = 1.5;
            return config;
        }
        
        // Getters and Setters
        public int getMinWidth() { return minWidth; }
        public void setMinWidth(int minWidth) { this.minWidth = minWidth; }
        
        public int getMaxWidth() { return maxWidth; }
        public void setMaxWidth(int maxWidth) { this.maxWidth = maxWidth; }
        
        public int getMinHeight() { return minHeight; }
        public void setMinHeight(int minHeight) { this.minHeight = minHeight; }
        
        public int getMaxHeight() { return maxHeight; }
        public void setMaxHeight(int maxHeight) { this.maxHeight = maxHeight; }
        
        public long getMaxSize() { return maxSize; }
        public void setMaxSize(long maxSize) { this.maxSize = maxSize; }
        
        public String[] getAllowedFormats() { return allowedFormats; }
        public void setAllowedFormats(String[] allowedFormats) { this.allowedFormats = allowedFormats; }
        
        public String[] getAllowedMimeTypes() { return allowedMimeTypes; }
        public void setAllowedMimeTypes(String[] allowedMimeTypes) { this.allowedMimeTypes = allowedMimeTypes; }
        
        public boolean isRequireSquare() { return requireSquare; }
        public void setRequireSquare(boolean requireSquare) { this.requireSquare = requireSquare; }
        
        public double getMinAspectRatio() { return minAspectRatio; }
        public void setMinAspectRatio(double minAspectRatio) { this.minAspectRatio = minAspectRatio; }
        
        public double getMaxAspectRatio() { return maxAspectRatio; }
        public void setMaxAspectRatio(double maxAspectRatio) { this.maxAspectRatio = maxAspectRatio; }
    }
}