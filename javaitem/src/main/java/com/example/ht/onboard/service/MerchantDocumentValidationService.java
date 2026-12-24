package com.example.ht.onboard.service;

import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

/**
 * 商家进件资料验证服务接口
 * 
 * @author ht
 * @since 2024-01-01
 */
public interface MerchantDocumentValidationService {

    /**
     * 验证商家进件资料
     * 
     * @param merchantType 商家类型：ENTERPRISE-企业，INDIVIDUAL-个体工商户
     * @param documents 上传的文档列表
     * @return 验证结果
     */
    DocumentValidationResult validateDocuments(String merchantType, List<DocumentUploadDTO> documents);

    /**
     * 验证单个文档
     * 
     * @param file 文档文件
     * @param documentType 文档类型
     * @param merchantType 商家类型
     * @return 验证结果
     */
    DocumentValidationResult validateSingleDocument(MultipartFile file, String documentType, String merchantType);

    /**
     * 获取指定商家类型的必需文档类型
     * 
     * @param merchantType 商家类型
     * @return 必需文档类型列表
     */
    List<String> getRequiredDocumentTypes(String merchantType);

    /**
     * 获取文档类型配置
     * 
     * @return 文档类型配置映射
     */
    Map<String, DocumentTypeConfig> getDocumentTypeConfigs();

    /**
     * 检查资料完整性
     * 
     * @param merchantType 商家类型
     * @param submittedDocuments 已提交的文档列表
     * @return 完整性检查结果
     */
    CompletenessCheckResult checkCompleteness(String merchantType, List<String> submittedDocuments);

    /**
     * 文档上传DTO
     */
    class DocumentUploadDTO {
        private String documentType;
        private MultipartFile file;
        private String description;
        
        public DocumentUploadDTO() {}
        
        public DocumentUploadDTO(String documentType, MultipartFile file, String description) {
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
     * 文档验证结果
     */
    class DocumentValidationResult {
        private boolean valid;
        private String errorCode;
        private String errorMessage;
        private List<String> warnings;
        private Map<String, Object> metadata;
        
        public static DocumentValidationResult success() {
            DocumentValidationResult result = new DocumentValidationResult();
            result.valid = true;
            return result;
        }
        
        public static DocumentValidationResult failure(String errorCode, String errorMessage) {
            DocumentValidationResult result = new DocumentValidationResult();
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
        
        public List<String> getWarnings() { return warnings; }
        public void setWarnings(List<String> warnings) { this.warnings = warnings; }
        
        public Map<String, Object> getMetadata() { return metadata; }
        public void setMetadata(Map<String, Object> metadata) { this.metadata = metadata; }
    }

    /**
     * 文档类型配置
     */
    class DocumentTypeConfig {
        private String code;
        private String name;
        private String description;
        private boolean required;
        private List<String> allowedFormats;
        private long maxSizeBytes;
        private boolean ocrRequired;
        private List<String> validationRules;
        
        // Getters and Setters
        public String getCode() { return code; }
        public void setCode(String code) { this.code = code; }
        
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
        
        public boolean isRequired() { return required; }
        public void setRequired(boolean required) { this.required = required; }
        
        public List<String> getAllowedFormats() { return allowedFormats; }
        public void setAllowedFormats(List<String> allowedFormats) { this.allowedFormats = allowedFormats; }
        
        public long getMaxSizeBytes() { return maxSizeBytes; }
        public void setMaxSizeBytes(long maxSizeBytes) { this.maxSizeBytes = maxSizeBytes; }
        
        public boolean isOcrRequired() { return ocrRequired; }
        public void setOcrRequired(boolean ocrRequired) { this.ocrRequired = ocrRequired; }
        
        public List<String> getValidationRules() { return validationRules; }
        public void setValidationRules(List<String> validationRules) { this.validationRules = validationRules; }
    }

    /**
     * 完整性检查结果
     */
    class CompletenessCheckResult {
        private boolean complete;
        private List<String> missingDocuments;
        private List<String> optionalDocuments;
        private double completenessPercentage;
        
        // Getters and Setters
        public boolean isComplete() { return complete; }
        public void setComplete(boolean complete) { this.complete = complete; }
        
        public List<String> getMissingDocuments() { return missingDocuments; }
        public void setMissingDocuments(List<String> missingDocuments) { this.missingDocuments = missingDocuments; }
        
        public List<String> getOptionalDocuments() { return optionalDocuments; }
        public void setOptionalDocuments(List<String> optionalDocuments) { this.optionalDocuments = optionalDocuments; }
        
        public double getCompletenessPercentage() { return completenessPercentage; }
        public void setCompletenessPercentage(double completenessPercentage) { this.completenessPercentage = completenessPercentage; }
    }
}