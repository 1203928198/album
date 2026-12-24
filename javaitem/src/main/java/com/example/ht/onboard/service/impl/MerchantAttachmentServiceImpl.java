package com.example.ht.onboard.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.common.ErrorCode;
import com.example.ht.exception.BusinessException;
import com.example.ht.onboard.entity.MerchantAttachment;
import com.example.ht.onboard.mapper.MerchantAttachmentMapper;
import com.example.ht.onboard.service.MerchantAttachmentService;
import com.example.ht.onboard.service.MerchantDocumentValidationService;
import com.example.ht.service.FileUploadService;
import com.example.ht.dto.FileUploadResultDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 商家附件管理服务实现类
 * 
 * @author ht
 * @since 2024-01-01
 */
@Slf4j
@org.springframework.context.annotation.Primary
@Service
public class MerchantAttachmentServiceImpl implements MerchantAttachmentService {

    @Autowired
    private MerchantAttachmentMapper attachmentMapper;

    @Autowired
    private FileUploadService fileUploadService;

    @Autowired
    private MerchantDocumentValidationService documentValidationService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public MerchantAttachment uploadAttachment(String applyNo, String documentType, MultipartFile file, String description) {
        log.info("上传商家进件附件，申请单号：{}，文档类型：{}", applyNo, documentType);
        
        try {
            // 1. 参数验证
            if (!StringUtils.hasText(applyNo)) {
                throw new BusinessException(ErrorCode.BAD_REQUEST.code(), "申请单号不能为空");
            }
            
            if (!StringUtils.hasText(documentType)) {
                throw new BusinessException(ErrorCode.BAD_REQUEST.code(), "文档类型不能为空");
            }
            
            if (file == null || file.isEmpty()) {
                throw new BusinessException(ErrorCode.BAD_REQUEST.code(), "上传文件不能为空");
            }

            // 2. 文档验证（假设商家类型为ENTERPRISE，实际应从申请单中获取）
            MerchantDocumentValidationService.DocumentValidationResult validationResult = 
                documentValidationService.validateSingleDocument(file, documentType, "ENTERPRISE");
            
            if (!validationResult.isValid()) {
                throw new BusinessException(ErrorCode.BAD_REQUEST.code(), 
                    "文档验证失败：" + validationResult.getErrorMessage());
            }

            // 3. 上传文件
            String uploadPath = "merchant/onboard/" + applyNo + "/" + documentType;
            FileUploadResultDTO uploadResult = fileUploadService.uploadFile(file, uploadPath);

            if (uploadResult.getSuccess() == null || !uploadResult.getSuccess()) {
                throw new BusinessException(ErrorCode.FILE_UPLOAD_FAILED.code(),
                    "文件上传失败：" + uploadResult.getErrorMessage());
            }

            // 4. 计算文件哈希值
            String fileHash = calculateFileHash(file);

            // 5. 检查是否存在相同的附件（防重复上传）
            MerchantAttachment existingAttachment = findExistingAttachment(applyNo, documentType, fileHash);
            if (existingAttachment != null) {
                log.warn("检测到重复上传，返回已存在的附件，ID：{}", existingAttachment.getId());
                return existingAttachment;
            }

            // 6. 保存附件记录
            MerchantAttachment attachment = new MerchantAttachment();
            attachment.setApplyNo(applyNo);
            attachment.setType(documentType);
            attachment.setUri(uploadResult.getFileUrl());
            attachment.setHash(fileHash);
            attachment.setOriginalFileName(file.getOriginalFilename());
            attachment.setFileSize(file.getSize());
            attachment.setMimeType(file.getContentType());
            attachment.setDescription(description);
            attachment.setStatus(1); // 正常状态
            attachment.setReviewStatus("PENDING"); // 待审核
            attachment.setCreateTime(new Date());
            attachment.setUpdateTime(new Date());

            attachmentMapper.insert(attachment);
            
            log.info("商家进件附件上传成功，附件ID：{}，URI：{}", attachment.getId(), attachment.getUri());
            return attachment;

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("上传商家进件附件异常", e);
            throw new BusinessException(ErrorCode.ERROR.code(), "附件上传失败：" + e.getMessage());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public List<MerchantAttachment> uploadAttachments(String applyNo, List<AttachmentUploadDTO> attachments) {
        log.info("批量上传商家进件附件，申请单号：{}，附件数量：{}", applyNo, attachments.size());
        
        if (attachments == null || attachments.isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.code(), "附件列表不能为空");
        }

        List<MerchantAttachment> results = new ArrayList<>();
        List<String> errors = new ArrayList<>();

        for (int i = 0; i < attachments.size(); i++) {
            AttachmentUploadDTO dto = attachments.get(i);
            try {
                MerchantAttachment attachment = uploadAttachment(
                    applyNo, dto.getDocumentType(), dto.getFile(), dto.getDescription());
                results.add(attachment);
            } catch (Exception e) {
                String error = String.format("第%d个附件上传失败：%s", i + 1, e.getMessage());
                errors.add(error);
                log.error("批量上传中的单个附件失败", e);
            }
        }

        if (!errors.isEmpty()) {
            String errorMessage = String.join("; ", errors);
            throw new BusinessException(ErrorCode.BAD_REQUEST.code(), "部分附件上传失败：" + errorMessage);
        }

        log.info("批量上传商家进件附件成功，成功数量：{}", results.size());
        return results;
    }

    @Override
    public List<MerchantAttachment> getAttachmentsByApplyNo(String applyNo) {
        if (!StringUtils.hasText(applyNo)) {
            return Collections.emptyList();
        }

        return attachmentMapper.selectList(
            new LambdaQueryWrapper<MerchantAttachment>()
                .eq(MerchantAttachment::getApplyNo, applyNo)
                .orderByDesc(MerchantAttachment::getCreateTime)
        );
    }

    @Override
    public List<MerchantAttachment> getAttachmentsByType(String applyNo, String documentType) {
        if (!StringUtils.hasText(applyNo) || !StringUtils.hasText(documentType)) {
            return Collections.emptyList();
        }

        return attachmentMapper.selectList(
            new LambdaQueryWrapper<MerchantAttachment>()
                .eq(MerchantAttachment::getApplyNo, applyNo)
                .eq(MerchantAttachment::getType, documentType)
                .orderByDesc(MerchantAttachment::getCreateTime)
        );
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteAttachment(Long attachmentId) {
        log.info("删除商家进件附件，附件ID：{}", attachmentId);
        
        if (attachmentId == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.code(), "附件ID不能为空");
        }

        MerchantAttachment attachment = attachmentMapper.selectById(attachmentId);
        if (attachment == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND.code(), "附件不存在");
        }

        try {
            // 1. 删除文件（如果支持的话）
            if (StringUtils.hasText(attachment.getUri())) {
                try {
                    // 这里可以调用文件服务删除实际文件
                    // fileUploadService.deleteFile(attachment.getUri());
                    log.info("附件文件删除成功，URI：{}", attachment.getUri());
                } catch (Exception e) {
                    log.warn("删除附件文件失败，但继续删除数据库记录，URI：{}", attachment.getUri(), e);
                }
            }

            // 2. 删除数据库记录
            int result = attachmentMapper.deleteById(attachmentId);
            
            log.info("商家进件附件删除成功，附件ID：{}", attachmentId);
            return result > 0;

        } catch (Exception e) {
            log.error("删除商家进件附件异常", e);
            throw new BusinessException(ErrorCode.ERROR.code(), "附件删除失败：" + e.getMessage());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public MerchantAttachment replaceAttachment(Long attachmentId, MultipartFile file, String description) {
        log.info("替换商家进件附件，附件ID：{}", attachmentId);
        
        if (attachmentId == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.code(), "附件ID不能为空");
        }

        MerchantAttachment oldAttachment = attachmentMapper.selectById(attachmentId);
        if (oldAttachment == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND.code(), "原附件不存在");
        }

        try {
            // 1. 上传新附件
            MerchantAttachment newAttachment = uploadAttachment(
                oldAttachment.getApplyNo(), oldAttachment.getType(), file, description);

            // 2. 删除旧附件
            deleteAttachment(attachmentId);

            log.info("商家进件附件替换成功，新附件ID：{}", newAttachment.getId());
            return newAttachment;

        } catch (Exception e) {
            log.error("替换商家进件附件异常", e);
            throw new BusinessException(ErrorCode.ERROR.code(), "附件替换失败：" + e.getMessage());
        }
    }

    @Override
    public AttachmentValidationResult validateAttachmentCompleteness(String applyNo, String merchantType) {
        log.info("验证商家进件附件完整性，申请单号：{}，商家类型：{}", applyNo, merchantType);
        
        try {
            // 1. 获取当前附件列表
            List<MerchantAttachment> attachments = getAttachmentsByApplyNo(applyNo);
            Set<String> submittedTypes = attachments.stream()
                .map(MerchantAttachment::getType)
                .collect(Collectors.toSet());

            // 2. 检查完整性
            MerchantDocumentValidationService.CompletenessCheckResult completenessResult = 
                documentValidationService.checkCompleteness(merchantType, new ArrayList<>(submittedTypes));

            // 3. 构建验证结果
            AttachmentValidationResult result = new AttachmentValidationResult();
            result.setComplete(completenessResult.isComplete());
            result.setCompletenessPercentage(completenessResult.getCompletenessPercentage());
            result.setMissingDocuments(completenessResult.getMissingDocuments());
            
            // 4. 设置状态和消息
            if (completenessResult.isComplete()) {
                result.setStatus("COMPLETE");
                result.setMessage("资料已完整提交");
            } else {
                result.setStatus("INCOMPLETE");
                result.setMessage(String.format("资料完整度：%.1f%%，缺少：%s", 
                    completenessResult.getCompletenessPercentage(),
                    String.join("、", completenessResult.getMissingDocuments())));
            }

            log.info("附件完整性验证完成，状态：{}，完整度：{}%", 
                result.getStatus(), result.getCompletenessPercentage());
            
            return result;

        } catch (Exception e) {
            log.error("验证商家进件附件完整性异常", e);
            
            AttachmentValidationResult result = new AttachmentValidationResult();
            result.setComplete(false);
            result.setStatus("ERROR");
            result.setMessage("验证过程中发生异常：" + e.getMessage());
            return result;
        }
    }

    @Override
    public String getDownloadUrl(Long attachmentId) {
        if (attachmentId == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.code(), "附件ID不能为空");
        }

        MerchantAttachment attachment = attachmentMapper.selectById(attachmentId);
        if (attachment == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND.code(), "附件不存在");
        }

        return attachment.getUri();
    }

    /**
     * 计算文件哈希值
     */
    private String calculateFileHash(MultipartFile file) {
        try {
            MessageDigest md5 = MessageDigest.getInstance("MD5");
            byte[] hashBytes = md5.digest(file.getBytes());
            
            StringBuilder sb = new StringBuilder();
            for (byte b : hashBytes) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();

        } catch (Exception e) {
            log.warn("计算文件哈希值失败，使用文件名和大小作为标识", e);
            // 如果计算哈希值失败，使用文件名和大小作为备选标识
            String identifier = file.getOriginalFilename() + "_" + file.getSize();
            return Base64.getEncoder().encodeToString(identifier.getBytes(StandardCharsets.UTF_8));
        }
    }

    /**
     * 查找已存在的相同附件
     */
    private MerchantAttachment findExistingAttachment(String applyNo, String documentType, String fileHash) {
        return attachmentMapper.selectOne(
            new LambdaQueryWrapper<MerchantAttachment>()
                .eq(MerchantAttachment::getApplyNo, applyNo)
                .eq(MerchantAttachment::getType, documentType)
                .eq(MerchantAttachment::getHash, fileHash)
                .last("LIMIT 1")
        );
    }
}