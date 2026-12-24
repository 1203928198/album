package com.example.ht.chat.service.impl;

import com.example.ht.chat.service.ChatMediaSecurityService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * 聊天媒体安全校验服务实现类
 * 
 * @author ht
 * @since 2024-01-01
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ChatMediaSecurityServiceImpl implements ChatMediaSecurityService {
    
    // 允许的图片格式
    private static final String[] ALLOWED_IMAGE_TYPES = {
        "image/jpeg", "image/png", "image/gif", "image/webp"
    };
    
    // 允许的音频格式
    private static final String[] ALLOWED_AUDIO_TYPES = {
        "audio/mpeg", "audio/mp4", "audio/wav", "audio/ogg"
    };
    
    // 允许的视频格式
    private static final String[] ALLOWED_VIDEO_TYPES = {
        "video/mp4", "video/mpeg", "video/quicktime", "video/x-msvideo"
    };
    
    // 文件大小限制
    private static final long MAX_IMAGE_SIZE = 10 * 1024 * 1024; // 10MB
    private static final long MAX_AUDIO_SIZE = 50 * 1024 * 1024; // 50MB
    private static final long MAX_VIDEO_SIZE = 200 * 1024 * 1024; // 200MB
    
    @Override
    public SecurityValidationResult validateMediaFile(MultipartFile file, MediaType mediaType, Long userId) {
        if (file == null || file.isEmpty()) {
            return SecurityValidationResult.reject("文件为空", 0.0);
        }
        
        try {
            // 1. 基础格式检查
            String[] allowedTypes;
            long maxSize;
            
            switch (mediaType) {
                case IMAGE:
                    allowedTypes = ALLOWED_IMAGE_TYPES;
                    maxSize = MAX_IMAGE_SIZE;
                    break;
                case AUDIO:
                    allowedTypes = ALLOWED_AUDIO_TYPES;
                    maxSize = MAX_AUDIO_SIZE;
                    break;
                case VIDEO:
                    allowedTypes = ALLOWED_VIDEO_TYPES;
                    maxSize = MAX_VIDEO_SIZE;
                    break;
                default:
                    return SecurityValidationResult.reject("不支持的媒体类型", 0.0);
            }
            
            if (!checkFileFormat(file, allowedTypes, maxSize)) {
                return SecurityValidationResult.reject("文件格式或大小不符合要求", 0.0);
            }
            
            // 2. 安全性检查
            byte[] fileData = file.getBytes();
            if (!checkFileSecurity(fileData, mediaType)) {
                return SecurityValidationResult.reject("文件安全检查未通过", 0.0);
            }
            
            // 3. 内容审核
            SecurityValidationResult auditResult = auditMediaContent(fileData, mediaType);
            if (!auditResult.isPassed()) {
                return auditResult;
            }
            
            log.info("媒体文件校验通过: userId={}, mediaType={}, fileName={}", 
                userId, mediaType, file.getOriginalFilename());
            
            return SecurityValidationResult.pass();
            
        } catch (Exception e) {
            log.error("媒体文件校验失败: userId={}, fileName={}", userId, file.getOriginalFilename(), e);
            return SecurityValidationResult.reject("文件校验过程中发生错误", 0.0);
        }
    }
    
    @Override
    public SecurityValidationResult validateMediaUrl(String mediaUrl, MediaType mediaType, Long userId) {
        if (mediaUrl == null || mediaUrl.trim().isEmpty()) {
            return SecurityValidationResult.reject("媒体URL为空", 0.0);
        }
        
        try {
            // 这里可以实现URL的安全检查逻辑
            // 例如：检查域名白名单、URL格式等
            
            // 简单的URL格式检查
            if (!mediaUrl.startsWith("http://") && !mediaUrl.startsWith("https://")) {
                return SecurityValidationResult.reject("无效的URL格式", 0.0);
            }
            
            // 检查是否为可信域名
            if (!isUrlFromTrustedDomain(mediaUrl)) {
                return SecurityValidationResult.reject("不受信任的域名", 0.8);
            }
            
            log.info("媒体URL校验通过: userId={}, mediaType={}, url={}", userId, mediaType, mediaUrl);
            return SecurityValidationResult.pass();
            
        } catch (Exception e) {
            log.error("媒体URL校验失败: userId={}, url={}", userId, mediaUrl, e);
            return SecurityValidationResult.reject("URL校验过程中发生错误", 0.0);
        }
    }
    
    @Override
    public SecurityValidationResult auditImageContent(byte[] imageData) {
        try {
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(imageData));
            if (image == null) {
                return SecurityValidationResult.reject("无法解析图片", 0.0);
            }
            
            // 1. 基本属性检查
            int width = image.getWidth();
            int height = image.getHeight();
            
            if (width < 10 || height < 10) {
                return SecurityValidationResult.reject("图片尺寸过小", 0.9);
            }
            
            if (width > 4096 || height > 4096) {
                return SecurityValidationResult.reject("图片尺寸过大", 0.9);
            }
            
            // 2. 内容审核（这里可以集成第三方AI审核服务）
            SecurityValidationResult contentAudit = auditImageContentByAI(imageData);
            if (!contentAudit.isPassed()) {
                return contentAudit;
            }
            
            return SecurityValidationResult.pass();
            
        } catch (Exception e) {
            log.error("图片内容审核失败", e);
            return SecurityValidationResult.reject("图片审核过程中发生错误", 0.0);
        }
    }
    
    @Override
    public SecurityValidationResult auditAudioContent(byte[] audioData) {
        try {
            // 音频内容审核逻辑
            // 可以集成语音识别和敏感词检测
            
            // 1. 基本格式检查
            if (audioData.length < 1024) {
                return SecurityValidationResult.reject("音频文件过小", 0.9);
            }
            
            // 2. 时长检查（需要音频解析库）
            // 这里简化处理，实际应该解析音频元数据
            
            // 3. 内容审核（语音转文本 + 敏感词检测）
            SecurityValidationResult speechAudit = auditAudioContentByAI(audioData);
            if (!speechAudit.isPassed()) {
                return speechAudit;
            }
            
            return SecurityValidationResult.pass();
            
        } catch (Exception e) {
            log.error("音频内容审核失败", e);
            return SecurityValidationResult.reject("音频审核过程中发生错误", 0.0);
        }
    }
    
    @Override
    public SecurityValidationResult auditVideoContent(byte[] videoData) {
        try {
            // 视频内容审核逻辑
            // 可以提取关键帧进行图像审核，提取音轨进行语音审核
            
            // 1. 基本格式检查
            if (videoData.length < 10240) {
                return SecurityValidationResult.reject("视频文件过小", 0.9);
            }
            
            // 2. 视频帧审核（提取关键帧）
            SecurityValidationResult frameAudit = auditVideoFramesByAI(videoData);
            if (!frameAudit.isPassed()) {
                return frameAudit;
            }
            
            // 3. 音轨审核（提取音频）
            SecurityValidationResult audioAudit = auditVideoAudioByAI(videoData);
            if (!audioAudit.isPassed()) {
                return audioAudit;
            }
            
            return SecurityValidationResult.pass();
            
        } catch (Exception e) {
            log.error("视频内容审核失败", e);
            return SecurityValidationResult.reject("视频审核过程中发生错误", 0.0);
        }
    }
    
    @Override
    public boolean checkFileFormat(MultipartFile file, String[] allowedTypes, long maxSize) {
        try {
            // 1. 文件大小检查
            if (file.getSize() > maxSize) {
                log.warn("文件大小超出限制: size={}, maxSize={}", file.getSize(), maxSize);
                return false;
            }
            
            // 2. MIME类型检查
            String contentType = file.getContentType();
            if (contentType == null || !Arrays.asList(allowedTypes).contains(contentType)) {
                log.warn("不支持的文件类型: contentType={}", contentType);
                return false;
            }
            
            // 3. 文件扩展名检查
            String originalFilename = file.getOriginalFilename();
            if (originalFilename == null) {
                log.warn("文件名为空");
                return false;
            }
            
            String extension = getFileExtension(originalFilename).toLowerCase();
            if (!isValidExtension(extension, allowedTypes)) {
                log.warn("不支持的文件扩展名: extension={}", extension);
                return false;
            }
            
            return true;
            
        } catch (Exception e) {
            log.error("文件格式检查失败", e);
            return false;
        }
    }
    
    @Override
    public Map<String, Object> getMediaMetadata(MultipartFile file) {
        Map<String, Object> metadata = new HashMap<>();
        
        try {
            metadata.put("originalFilename", file.getOriginalFilename());
            metadata.put("contentType", file.getContentType());
            metadata.put("size", file.getSize());
            
            // 根据文件类型提取特定的元数据
            if (file.getContentType() != null && file.getContentType().startsWith("image/")) {
                BufferedImage image = ImageIO.read(file.getInputStream());
                if (image != null) {
                    metadata.put("width", image.getWidth());
                    metadata.put("height", image.getHeight());
                    metadata.put("colorModel", image.getColorModel().toString());
                }
            }
            
            return metadata;
            
        } catch (Exception e) {
            log.error("获取媒体元数据失败", e);
            metadata.put("error", "获取元数据失败: " + e.getMessage());
            return metadata;
        }
    }
    
    private SecurityValidationResult auditMediaContent(byte[] mediaData, MediaType mediaType) {
        switch (mediaType) {
            case IMAGE:
                return auditImageContent(mediaData);
            case AUDIO:
                return auditAudioContent(mediaData);
            case VIDEO:
                return auditVideoContent(mediaData);
            default:
                return SecurityValidationResult.reject("不支持的媒体类型", 0.0);
        }
    }
    
    private boolean checkFileSecurity(byte[] fileData, MediaType mediaType) {
        // 1. 文件头检查
        if (!checkFileHeader(fileData, mediaType)) {
            return false;
        }
        
        // 2. 恶意内容检查
        if (containsMaliciousContent(fileData)) {
            return false;
        }
        
        return true;
    }
    
    private boolean checkFileHeader(byte[] fileData, MediaType mediaType) {
        if (fileData.length < 8) {
            return false;
        }
        
        // 检查文件魔数（文件头）
        switch (mediaType) {
            case IMAGE:
                return checkImageHeader(fileData);
            case AUDIO:
                return checkAudioHeader(fileData);
            case VIDEO:
                return checkVideoHeader(fileData);
            default:
                return false;
        }
    }
    
    private boolean checkImageHeader(byte[] data) {
        // JPEG: FF D8 FF
        if (data.length >= 3 && data[0] == (byte) 0xFF && data[1] == (byte) 0xD8 && data[2] == (byte) 0xFF) {
            return true;
        }
        // PNG: 89 50 4E 47 0D 0A 1A 0A
        if (data.length >= 8 && data[0] == (byte) 0x89 && data[1] == 0x50 && 
            data[2] == 0x4E && data[3] == 0x47) {
            return true;
        }
        // GIF: 47 49 46 38
        if (data.length >= 4 && data[0] == 0x47 && data[1] == 0x49 && 
            data[2] == 0x46 && data[3] == 0x38) {
            return true;
        }
        return false;
    }
    
    private boolean checkAudioHeader(byte[] data) {
        // MP3: FF FB 或 FF F3 或 FF F2
        if (data.length >= 2 && data[0] == (byte) 0xFF && 
            (data[1] == (byte) 0xFB || data[1] == (byte) 0xF3 || data[1] == (byte) 0xF2)) {
            return true;
        }
        // WAV: 52 49 46 46
        if (data.length >= 4 && data[0] == 0x52 && data[1] == 0x49 && 
            data[2] == 0x46 && data[3] == 0x46) {
            return true;
        }
        return false;
    }
    
    private boolean checkVideoHeader(byte[] data) {
        // MP4: 00 00 00 ?? 66 74 79 70
        if (data.length >= 8 && data[4] == 0x66 && data[5] == 0x74 && 
            data[6] == 0x79 && data[7] == 0x70) {
            return true;
        }
        // AVI: 52 49 46 46
        if (data.length >= 4 && data[0] == 0x52 && data[1] == 0x49 && 
            data[2] == 0x46 && data[3] == 0x46) {
            return true;
        }
        return false;
    }
    
    private boolean containsMaliciousContent(byte[] fileData) {
        // 简单的恶意内容检测
        String dataString = new String(fileData).toLowerCase();
        
        // 检查是否包含脚本标签
        if (dataString.contains("<script") || dataString.contains("javascript:")) {
            return true;
        }
        
        // 检查是否包含可执行文件特征
        if (dataString.contains("mz") && dataString.contains("pe")) {
            return true;
        }
        
        return false;
    }
    
    // 以下方法模拟AI审核服务调用
    private SecurityValidationResult auditImageContentByAI(byte[] imageData) {
        // 这里应该调用第三方AI审核服务
        // 例如：阿里云内容安全、腾讯云天御、百度AI等
        
        // 模拟审核结果
        double riskScore = Math.random();
        if (riskScore > 0.8) {
            return SecurityValidationResult.reject("图片包含不当内容", riskScore);
        }
        
        return SecurityValidationResult.pass();
    }
    
    private SecurityValidationResult auditAudioContentByAI(byte[] audioData) {
        // 模拟语音转文本 + 敏感词检测
        double riskScore = Math.random();
        if (riskScore > 0.85) {
            return SecurityValidationResult.reject("音频包含敏感内容", riskScore);
        }
        
        return SecurityValidationResult.pass();
    }
    
    private SecurityValidationResult auditVideoFramesByAI(byte[] videoData) {
        // 模拟视频帧提取和审核
        double riskScore = Math.random();
        if (riskScore > 0.8) {
            return SecurityValidationResult.reject("视频画面包含不当内容", riskScore);
        }
        
        return SecurityValidationResult.pass();
    }
    
    private SecurityValidationResult auditVideoAudioByAI(byte[] videoData) {
        // 模拟视频音轨提取和审核
        double riskScore = Math.random();
        if (riskScore > 0.85) {
            return SecurityValidationResult.reject("视频音频包含敏感内容", riskScore);
        }
        
        return SecurityValidationResult.pass();
    }
    
    private boolean isUrlFromTrustedDomain(String url) {
        // 检查URL是否来自可信域名
        String[] trustedDomains = {
            "oss.example.com",
            "cdn.example.com",
            "static.example.com"
        };
        
        for (String domain : trustedDomains) {
            if (url.contains(domain)) {
                return true;
            }
        }
        
        return false;
    }
    
    private String getFileExtension(String filename) {
        int lastDotIndex = filename.lastIndexOf('.');
        if (lastDotIndex == -1) {
            return "";
        }
        return filename.substring(lastDotIndex + 1);
    }
    
    private boolean isValidExtension(String extension, String[] allowedTypes) {
        // 根据MIME类型推断允许的扩展名
        for (String type : allowedTypes) {
            if (type.equals("image/jpeg") && (extension.equals("jpg") || extension.equals("jpeg"))) {
                return true;
            }
            if (type.equals("image/png") && extension.equals("png")) {
                return true;
            }
            if (type.equals("image/gif") && extension.equals("gif")) {
                return true;
            }
            if (type.equals("audio/mpeg") && extension.equals("mp3")) {
                return true;
            }
            if (type.equals("video/mp4") && extension.equals("mp4")) {
                return true;
            }
            // 更多扩展名映射...
        }
        return false;
    }
}