package com.example.ht.onboard.service.impl;

import com.example.ht.onboard.service.MerchantDocumentValidationService;
import com.example.ht.service.FileSecurityService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import javax.annotation.PostConstruct;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 商家进件资料验证服务实现类
 * 
 * @author ht
 * @since 2024-01-01
 */
@Slf4j
@org.springframework.context.annotation.Primary
@Service
public class MerchantDocumentValidationServiceImpl implements MerchantDocumentValidationService {

    @Autowired
    private FileSecurityService fileSecurityService;

    // 文档类型配置映射
    private Map<String, DocumentTypeConfig> documentTypeConfigs;
    
    // 商家类型必需文档映射
    private Map<String, List<String>> requiredDocumentsByType;

    @PostConstruct
    public void init() {
        initDocumentTypeConfigs();
        initRequiredDocumentsByType();
    }

    @Override
    public DocumentValidationResult validateDocuments(String merchantType, List<DocumentUploadDTO> documents) {
        log.info("开始验证商家进件资料，商家类型：{}，文档数量：{}", merchantType, documents.size());
        
        try {
            // 1. 验证商家类型
            if (!isValidMerchantType(merchantType)) {
                return DocumentValidationResult.failure("INVALID_MERCHANT_TYPE", "不支持的商家类型：" + merchantType);
            }

            // 2. 验证文档数量
            if (documents == null || documents.isEmpty()) {
                return DocumentValidationResult.failure("NO_DOCUMENTS", "未提供任何文档");
            }

            // 3. 验证每个文档
            List<String> warnings = new ArrayList<>();
            Map<String, Object> metadata = new HashMap<>();
            Set<String> submittedDocumentTypes = new HashSet<>();

            for (DocumentUploadDTO doc : documents) {
                // 验证单个文档
                DocumentValidationResult singleResult = validateSingleDocument(
                    doc.getFile(), doc.getDocumentType(), merchantType);
                
                if (!singleResult.isValid()) {
                    return singleResult; // 如果有文档验证失败，直接返回失败结果
                }
                
                if (singleResult.getWarnings() != null) {
                    warnings.addAll(singleResult.getWarnings());
                }
                
                submittedDocumentTypes.add(doc.getDocumentType());
            }

            // 4. 检查资料完整性
            CompletenessCheckResult completenessResult = checkCompleteness(
                merchantType, new ArrayList<>(submittedDocumentTypes));
            
            metadata.put("completeness", completenessResult);

            // 5. 返回验证结果
            DocumentValidationResult result = DocumentValidationResult.success();
            result.setWarnings(warnings);
            result.setMetadata(metadata);
            
            log.info("商家进件资料验证完成，结果：成功，完整度：{}%", 
                completenessResult.getCompletenessPercentage());
            
            return result;

        } catch (Exception e) {
            log.error("商家进件资料验证异常", e);
            return DocumentValidationResult.failure("VALIDATION_ERROR", "资料验证过程中发生异常：" + e.getMessage());
        }
    }

    @Override
    public DocumentValidationResult validateSingleDocument(MultipartFile file, String documentType, String merchantType) {
        log.debug("验证单个文档，类型：{}，商家类型：{}", documentType, merchantType);
        
        try {
            // 1. 基础参数验证
            if (file == null || file.isEmpty()) {
                return DocumentValidationResult.failure("FILE_EMPTY", "文档文件为空");
            }

            if (!StringUtils.hasText(documentType)) {
                return DocumentValidationResult.failure("DOCUMENT_TYPE_EMPTY", "文档类型不能为空");
            }

            // 2. 获取文档类型配置
            DocumentTypeConfig config = documentTypeConfigs.get(documentType);
            if (config == null) {
                return DocumentValidationResult.failure("UNKNOWN_DOCUMENT_TYPE", "未知的文档类型：" + documentType);
            }

            // 3. 检查文档类型是否适用于当前商家类型
            if (!isDocumentTypeApplicable(documentType, merchantType)) {
                return DocumentValidationResult.failure("DOCUMENT_TYPE_NOT_APPLICABLE", 
                    String.format("文档类型 %s 不适用于商家类型 %s", documentType, merchantType));
            }

            // 4. 文件安全校验
            FileSecurityService.FileSecurityResult securityResult = fileSecurityService.validateFile(file);
            if (!securityResult.isValid()) {
                return DocumentValidationResult.failure("FILE_SECURITY_FAILED", 
                    "文件安全校验失败：" + securityResult.getErrorMessage());
            }

            // 5. 文件格式校验
            String fileName = file.getOriginalFilename();
            if (!isAllowedFormat(fileName, config.getAllowedFormats())) {
                return DocumentValidationResult.failure("INVALID_FILE_FORMAT", 
                    String.format("文件格式不支持，允许的格式：%s", String.join(", ", config.getAllowedFormats())));
            }

            // 6. 文件大小校验
            if (file.getSize() > config.getMaxSizeBytes()) {
                return DocumentValidationResult.failure("FILE_SIZE_EXCEEDED", 
                    String.format("文件大小超出限制，最大允许：%d MB", config.getMaxSizeBytes() / (1024 * 1024)));
            }

            // 7. 内容校验（如果需要OCR）
            List<String> warnings = new ArrayList<>();
            if (config.isOcrRequired()) {
                warnings.add("该文档类型需要进行OCR识别验证，请确保文档清晰可读");
            }

            // 8. 应用特殊验证规则
            DocumentValidationResult ruleResult = applyValidationRules(file, config.getValidationRules());
            if (!ruleResult.isValid()) {
                return ruleResult;
            }

            if (ruleResult.getWarnings() != null) {
                warnings.addAll(ruleResult.getWarnings());
            }

            DocumentValidationResult result = DocumentValidationResult.success();
            result.setWarnings(warnings);
            
            log.debug("单个文档验证成功，类型：{}", documentType);
            return result;

        } catch (Exception e) {
            log.error("单个文档验证异常，类型：" + documentType, e);
            return DocumentValidationResult.failure("VALIDATION_ERROR", "文档验证过程中发生异常：" + e.getMessage());
        }
    }

    @Override
    public List<String> getRequiredDocumentTypes(String merchantType) {
        return requiredDocumentsByType.getOrDefault(merchantType, Collections.emptyList());
    }

    @Override
    public Map<String, DocumentTypeConfig> getDocumentTypeConfigs() {
        return new HashMap<>(documentTypeConfigs);
    }

    @Override
    public CompletenessCheckResult checkCompleteness(String merchantType, List<String> submittedDocuments) {
        log.debug("检查资料完整性，商家类型：{}，已提交文档：{}", merchantType, submittedDocuments);
        
        CompletenessCheckResult result = new CompletenessCheckResult();
        
        List<String> requiredDocs = getRequiredDocumentTypes(merchantType);
        Set<String> submittedSet = new HashSet<>(submittedDocuments);
        
        // 计算缺失的必需文档
        List<String> missingDocs = requiredDocs.stream()
            .filter(doc -> !submittedSet.contains(doc))
            .collect(Collectors.toList());
        
        // 计算可选文档（已提交但非必需的文档）
        List<String> optionalDocs = submittedDocuments.stream()
            .filter(doc -> !requiredDocs.contains(doc))
            .collect(Collectors.toList());
        
        // 计算完整度百分比
        double completenessPercentage = requiredDocs.isEmpty() ? 100.0 : 
            ((double)(requiredDocs.size() - missingDocs.size()) / requiredDocs.size()) * 100.0;
        
        result.setComplete(missingDocs.isEmpty());
        result.setMissingDocuments(missingDocs);
        result.setOptionalDocuments(optionalDocs);
        result.setCompletenessPercentage(Math.round(completenessPercentage * 100.0) / 100.0);
        
        log.debug("完整性检查结果：{}%，缺失：{}", result.getCompletenessPercentage(), missingDocs);
        
        return result;
    }

    /**
     * 初始化文档类型配置
     */
    private void initDocumentTypeConfigs() {
        documentTypeConfigs = new HashMap<>();
        
        // 企业营业执照
        DocumentTypeConfig businessLicense = new DocumentTypeConfig();
        businessLicense.setCode("BUSINESS_LICENSE");
        businessLicense.setName("营业执照");
        businessLicense.setDescription("企业营业执照副本或个体工商户营业执照");
        businessLicense.setRequired(true);
        businessLicense.setAllowedFormats(Arrays.asList("jpg", "jpeg", "png", "pdf"));
        businessLicense.setMaxSizeBytes(5 * 1024 * 1024); // 5MB
        businessLicense.setOcrRequired(true);
        businessLicense.setValidationRules(Arrays.asList("CHECK_EXPIRY_DATE", "CHECK_BUSINESS_SCOPE"));
        documentTypeConfigs.put("BUSINESS_LICENSE", businessLicense);
        
        // 法人身份证
        DocumentTypeConfig legalIdCard = new DocumentTypeConfig();
        legalIdCard.setCode("LEGAL_ID_CARD");
        legalIdCard.setName("法人身份证");
        legalIdCard.setDescription("法人代表身份证正反面");
        legalIdCard.setRequired(true);
        legalIdCard.setAllowedFormats(Arrays.asList("jpg", "jpeg", "png"));
        legalIdCard.setMaxSizeBytes(3 * 1024 * 1024); // 3MB
        legalIdCard.setOcrRequired(true);
        legalIdCard.setValidationRules(Arrays.asList("CHECK_ID_CARD_VALIDITY", "CHECK_FRONT_BACK"));
        documentTypeConfigs.put("LEGAL_ID_CARD", legalIdCard);
        
        // 开户许可证
        DocumentTypeConfig bankPermit = new DocumentTypeConfig();
        bankPermit.setCode("BANK_PERMIT");
        bankPermit.setName("开户许可证");
        bankPermit.setDescription("银行开户许可证");
        bankPermit.setRequired(true);
        bankPermit.setAllowedFormats(Arrays.asList("jpg", "jpeg", "png", "pdf"));
        bankPermit.setMaxSizeBytes(5 * 1024 * 1024);
        bankPermit.setOcrRequired(false);
        bankPermit.setValidationRules(Collections.emptyList());
        documentTypeConfigs.put("BANK_PERMIT", bankPermit);
        
        // 组织机构代码证
        DocumentTypeConfig orgCode = new DocumentTypeConfig();
        orgCode.setCode("ORG_CODE");
        orgCode.setName("组织机构代码证");
        orgCode.setDescription("组织机构代码证");
        orgCode.setRequired(false);
        orgCode.setAllowedFormats(Arrays.asList("jpg", "jpeg", "png", "pdf"));
        orgCode.setMaxSizeBytes(5 * 1024 * 1024);
        orgCode.setOcrRequired(false);
        orgCode.setValidationRules(Collections.emptyList());
        documentTypeConfigs.put("ORG_CODE", orgCode);
        
        // 税务登记证
        DocumentTypeConfig taxCert = new DocumentTypeConfig();
        taxCert.setCode("TAX_CERT");
        taxCert.setName("税务登记证");
        taxCert.setDescription("税务登记证");
        taxCert.setRequired(false);
        taxCert.setAllowedFormats(Arrays.asList("jpg", "jpeg", "png", "pdf"));
        taxCert.setMaxSizeBytes(5 * 1024 * 1024);
        taxCert.setOcrRequired(false);
        taxCert.setValidationRules(Collections.emptyList());
        documentTypeConfigs.put("TAX_CERT", taxCert);
        
        // 经营场所证明
        DocumentTypeConfig businessAddress = new DocumentTypeConfig();
        businessAddress.setCode("BUSINESS_ADDRESS");
        businessAddress.setName("经营场所证明");
        businessAddress.setDescription("经营场所租赁合同或房产证");
        businessAddress.setRequired(false);
        businessAddress.setAllowedFormats(Arrays.asList("jpg", "jpeg", "png", "pdf"));
        businessAddress.setMaxSizeBytes(10 * 1024 * 1024);
        businessAddress.setOcrRequired(false);
        businessAddress.setValidationRules(Collections.emptyList());
        documentTypeConfigs.put("BUSINESS_ADDRESS", businessAddress);
        
        // 授权委托书
        DocumentTypeConfig authorization = new DocumentTypeConfig();
        authorization.setCode("AUTHORIZATION");
        authorization.setName("授权委托书");
        authorization.setDescription("法人授权委托书（非法人本人办理时需要）");
        authorization.setRequired(false);
        authorization.setAllowedFormats(Arrays.asList("jpg", "jpeg", "png", "pdf"));
        authorization.setMaxSizeBytes(5 * 1024 * 1024);
        authorization.setOcrRequired(false);
        authorization.setValidationRules(Collections.emptyList());
        documentTypeConfigs.put("AUTHORIZATION", authorization);
    }

    /**
     * 初始化商家类型必需文档映射
     */
    private void initRequiredDocumentsByType() {
        requiredDocumentsByType = new HashMap<>();
        
        // 企业类型必需文档
        requiredDocumentsByType.put("ENTERPRISE", Arrays.asList(
            "BUSINESS_LICENSE",
            "LEGAL_ID_CARD", 
            "BANK_PERMIT"
        ));
        
        // 个体工商户必需文档
        requiredDocumentsByType.put("INDIVIDUAL", Arrays.asList(
            "BUSINESS_LICENSE",
            "LEGAL_ID_CARD"
        ));
    }

    /**
     * 验证商家类型是否有效
     */
    private boolean isValidMerchantType(String merchantType) {
        return "ENTERPRISE".equals(merchantType) || "INDIVIDUAL".equals(merchantType);
    }

    /**
     * 检查文档类型是否适用于指定商家类型
     */
    private boolean isDocumentTypeApplicable(String documentType, String merchantType) {
        // 所有文档类型都适用于企业
        if ("ENTERPRISE".equals(merchantType)) {
            return documentTypeConfigs.containsKey(documentType);
        }
        
        // 个体工商户只需要基本文档
        if ("INDIVIDUAL".equals(merchantType)) {
            return Arrays.asList("BUSINESS_LICENSE", "LEGAL_ID_CARD", "BUSINESS_ADDRESS", "AUTHORIZATION")
                .contains(documentType);
        }
        
        return false;
    }

    /**
     * 检查文件格式是否允许
     */
    private boolean isAllowedFormat(String fileName, List<String> allowedFormats) {
        if (fileName == null || allowedFormats == null || allowedFormats.isEmpty()) {
            return false;
        }
        
        String extension = getFileExtension(fileName).toLowerCase();
        return allowedFormats.stream()
            .anyMatch(format -> ("." + format.toLowerCase()).equals(extension));
    }

    /**
     * 获取文件扩展名
     */
    private String getFileExtension(String fileName) {
        if (fileName == null || fileName.isEmpty()) {
            return "";
        }
        
        int lastDotIndex = fileName.lastIndexOf(".");
        if (lastDotIndex > 0 && lastDotIndex < fileName.length() - 1) {
            return fileName.substring(lastDotIndex);
        }
        return "";
    }

    /**
     * 应用验证规则
     */
    private DocumentValidationResult applyValidationRules(MultipartFile file, List<String> rules) {
        if (rules == null || rules.isEmpty()) {
            return DocumentValidationResult.success();
        }
        
        List<String> warnings = new ArrayList<>();
        
        for (String rule : rules) {
            switch (rule) {
                case "CHECK_EXPIRY_DATE":
                    warnings.add("请确认证件在有效期内");
                    break;
                case "CHECK_BUSINESS_SCOPE":
                    warnings.add("请确认营业范围与实际经营内容相符");
                    break;
                case "CHECK_ID_CARD_VALIDITY":
                    warnings.add("请确认身份证清晰可见且在有效期内");
                    break;
                case "CHECK_FRONT_BACK":
                    warnings.add("请同时上传身份证正反面照片");
                    break;
                default:
                    log.debug("未知的验证规则：{}", rule);
                    break;
            }
        }
        
        DocumentValidationResult result = DocumentValidationResult.success();
        result.setWarnings(warnings);
        return result;
    }
}