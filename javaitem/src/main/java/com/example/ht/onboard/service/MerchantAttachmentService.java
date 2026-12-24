package com.example.ht.onboard.service;

import com.example.ht.onboard.entity.MerchantAttachment;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 商家附件管理服务接口
 * 
 * @author ht
 * @since 2024-01-01
 */
public interface MerchantAttachmentService {

    /**
     * 上传商家进件附件
     * 
     * @param applyNo 申请单号
     * @param documentType 文档类型
     * @param file 文件
     * @param description 描述
     * @return 附件信息
     */
    MerchantAttachment uploadAttachment(String applyNo, String documentType, MultipartFile file, String description);

    /**
     * 批量上传商家进件附件
     * 
     * @param applyNo 申请单号
     * @param attachments 附件列表
     * @return 附件信息列表
     */
    List<MerchantAttachment> uploadAttachments(String applyNo, List<AttachmentUploadDTO> attachments);

    /**
     * 根据申请单号获取附件列表
     * 
     * @param applyNo 申请单号
     * @return 附件列表
     */
    List<MerchantAttachment> getAttachmentsByApplyNo(String applyNo);

    /**
     * 根据申请单号和文档类型获取附件
     * 
     * @param applyNo 申请单号
     * @param documentType 文档类型
     * @return 附件列表
     */
    List<MerchantAttachment> getAttachmentsByType(String applyNo, String documentType);

    /**
     * 删除附件
     * 
     * @param attachmentId 附件ID
     * @return 是否删除成功
     */
    boolean deleteAttachment(Long attachmentId);

    /**
     * 替换附件
     * 
     * @param attachmentId 原附件ID
     * @param file 新文件
     * @param description 描述
     * @return 新的附件信息
     */
    MerchantAttachment replaceAttachment(Long attachmentId, MultipartFile file, String description);

    /**
     * 验证附件完整性
     * 
     * @param applyNo 申请单号
     * @param merchantType 商家类型
     * @return 验证结果
     */
    AttachmentValidationResult validateAttachmentCompleteness(String applyNo, String merchantType);

    /**
     * 获取附件下载URL
     * 
     * @param attachmentId 附件ID
     * @return 下载URL
     */
    String getDownloadUrl(Long attachmentId);

    /**
     * 附件上传DTO
     */
    class AttachmentUploadDTO {
        private String documentType;
        private MultipartFile file;
        private String description;
        
        public AttachmentUploadDTO() {}
        
        public AttachmentUploadDTO(String documentType, MultipartFile file, String description) {
            this.documentType = documentType;
            this.file = file;
            this.description = description;
        }
        
        // Getters and Setters
        public String getDocumentType() { return documentType; }
        public void setDocumentType(String documentType) { this.documentType = documentType; }
        
        public MultipartFile getFile() { return file; }
        public void setFile(MultipartFile file) { this.file = file; }
        
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
    }

    /**
     * 附件验证结果
     */
    class AttachmentValidationResult {
        private boolean complete;
        private String status;
        private List<String> missingDocuments;
        private List<String> invalidDocuments;
        private double completenessPercentage;
        private String message;
        
        // Getters and Setters
        public boolean isComplete() { return complete; }
        public void setComplete(boolean complete) { this.complete = complete; }
        
        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }
        
        public List<String> getMissingDocuments() { return missingDocuments; }
        public void setMissingDocuments(List<String> missingDocuments) { this.missingDocuments = missingDocuments; }
        
        public List<String> getInvalidDocuments() { return invalidDocuments; }
        public void setInvalidDocuments(List<String> invalidDocuments) { this.invalidDocuments = invalidDocuments; }
        
        public double getCompletenessPercentage() { return completenessPercentage; }
        public void setCompletenessPercentage(double completenessPercentage) { this.completenessPercentage = completenessPercentage; }
        
        public String getMessage() { return message; }
        public void setMessage(String message) { this.message = message; }
    }
}