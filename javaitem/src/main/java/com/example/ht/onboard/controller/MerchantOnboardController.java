package com.example.ht.onboard.controller;

import com.alibaba.fastjson.JSONObject;
import com.example.ht.common.Result;
import com.example.ht.dto.merchant.EnterpriseMerchantRequest;
import com.example.ht.dto.merchant.IndividualMerchantRequest;
import com.example.ht.dto.merchant.MerchantModifyRequest;
import com.example.ht.dto.merchant.PersonalMerchantRequest;
import com.example.ht.onboard.dto.OnboardApplyDTO;
import com.example.ht.onboard.dto.OnboardDetailDTO;
import com.example.ht.onboard.dto.OnboardResubmitDTO;
import com.example.ht.onboard.dto.OnboardStatusDTO;
import com.example.ht.onboard.dto.MerchantStatusForUserDTO;
import com.example.ht.onboard.dto.WxRealnameRetryRequest;
import com.example.ht.onboard.entity.MerchantAttachment;
import com.example.ht.onboard.entity.MerchantOnboard;
import com.example.ht.onboard.service.MerchantAttachmentService;
import com.example.ht.onboard.service.MerchantDocumentValidationService;
import com.example.ht.onboard.service.MerchantOnboardService;
import com.example.ht.security.SecurityUserUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;


@RestController
@RequestMapping("/merchant/onboard")
@RequiredArgsConstructor
@Tag(name = "Onboard", description = "商家进件接口")
@Slf4j
public class MerchantOnboardController {

    private final MerchantOnboardService onboardService;
    private final MerchantAttachmentService attachmentService;
    private final MerchantDocumentValidationService documentValidationService;

    @PostMapping("/enterprise")
    @Operation(summary = "提交企业进件申请")
    public Result<String> applyEnterprise(@RequestBody @Validated EnterpriseMerchantRequest request) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) return Result.error(401, "未登录");
        String applyNo = onboardService.applyEnterprise(request, userId);
        return Result.success(200, "申请已提交", applyNo);
    }

    @PostMapping("/individual")
    @Operation(summary = "提交个体户进件申请")
    public Result<String> applyIndividual(@RequestBody @Validated IndividualMerchantRequest request) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) return Result.error(401, "未登录");
        String applyNo = onboardService.applyIndividual(request, userId);
        return Result.success(200, "申请已提交", applyNo);
    }

    @PostMapping("/personal")
    @Operation(summary = "提交个人进件申请")
    public Result<String> applyPersonal(@RequestBody @Validated PersonalMerchantRequest request) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) return Result.error(401, "未登录");
        String applyNo = onboardService.applyPersonal(request, userId);
        return Result.success(200, "申请已提交", applyNo);
    }

    @PostMapping("/merchantUploadFile")
    public Result<String> merchantUploadFile(@RequestParam("file") MultipartFile file, String fileType) {
        String res = onboardService.merchantUploadFile(file, fileType);
        return Result.success(res);
    }

    @GetMapping("/getMerchant")
    @Operation(summary = "获取商户信息")
    public Result<MerchantOnboard> getMerchant(@RequestParam String type) {
        return Result.success(onboardService.getMerchant(type));
    }

    @PostMapping("/apply")
    @Operation(summary = "提交进件申请")
    public Result<String> apply(@RequestBody @Validated OnboardApplyDTO dto) {
        String applyNo = onboardService.apply(dto);
        return Result.success(200, "申请已提交", applyNo);
    }

    @GetMapping("/status")
    @Operation(summary = "查询进件状态")
    public Result<OnboardStatusDTO> status(@RequestParam Long userId) {
        return Result.success(200, "OK", onboardService.status(userId));
    }

    @GetMapping("/detail")
    @Operation(summary = "查询进件详情")
    public Result<OnboardDetailDTO> detail(@RequestParam String applyNo) {
        return Result.success(200, "OK", onboardService.detail(applyNo));
    }

    @PostMapping("/resubmit")
    @Operation(summary = "补件重新提交")
    public Result<String> resubmit(@RequestBody @Validated OnboardResubmitDTO dto) {
        return Result.success(200, "补件已提交", onboardService.resubmit(dto));
    }

    // ==================== 附件管理接口 ====================

    @PostMapping("/attachment/upload")
    @Operation(summary = "上传单个进件附件")
    public Result<MerchantAttachment> uploadAttachment(
            @Parameter(description = "申请单号") @RequestParam String applyNo,
            @Parameter(description = "文档类型") @RequestParam String documentType,
            @Parameter(description = "文件") @RequestParam("file") MultipartFile file,
            @Parameter(description = "描述") @RequestParam(required = false) String description) {

        MerchantAttachment attachment = attachmentService.uploadAttachment(applyNo, documentType, file, description);
        return Result.success(200, "附件上传成功", attachment);
    }

    @PostMapping("/attachment/upload/batch")
    @Operation(summary = "批量上传进件附件")
    public Result<List<MerchantAttachment>> uploadAttachments(
            @Parameter(description = "申请单号") @RequestParam String applyNo,
            @Parameter(description = "文档类型列表") @RequestParam List<String> documentTypes,
            @Parameter(description = "文件列表") @RequestParam("files") List<MultipartFile> files,
            @Parameter(description = "描述列表") @RequestParam(required = false) List<String> descriptions) {

        // 构建上传DTO列表
        List<MerchantAttachmentService.AttachmentUploadDTO> uploadDTOs = new java.util.ArrayList<>();
        for (int i = 0; i < files.size(); i++) {
            String docType = i < documentTypes.size() ? documentTypes.get(i) : "OTHER";
            String desc = descriptions != null && i < descriptions.size() ? descriptions.get(i) : null;
            uploadDTOs.add(new MerchantAttachmentService.AttachmentUploadDTO(docType, files.get(i), desc));
        }

        List<MerchantAttachment> attachments = attachmentService.uploadAttachments(applyNo, uploadDTOs);
        return Result.success(200, "附件批量上传成功", attachments);
    }

    @GetMapping("/attachment/list")
    @Operation(summary = "获取进件附件列表")
    public Result<List<MerchantAttachment>> getAttachments(
            @Parameter(description = "申请单号") @RequestParam String applyNo,
            @Parameter(description = "文档类型（可选）") @RequestParam(required = false) String documentType) {

        List<MerchantAttachment> attachments;
        if (documentType != null) {
            attachments = attachmentService.getAttachmentsByType(applyNo, documentType);
        } else {
            attachments = attachmentService.getAttachmentsByApplyNo(applyNo);
        }

        return Result.success(200, "获取附件列表成功", attachments);
    }

    @DeleteMapping("/attachment/{attachmentId}")
    @Operation(summary = "删除进件附件")
    public Result<Boolean> deleteAttachment(
            @Parameter(description = "附件ID") @PathVariable Long attachmentId) {

        boolean success = attachmentService.deleteAttachment(attachmentId);
        return Result.success(200, "附件删除成功", success);
    }

    @PostMapping("/attachment/{attachmentId}/replace")
    @Operation(summary = "替换进件附件")
    public Result<MerchantAttachment> replaceAttachment(
            @Parameter(description = "附件ID") @PathVariable Long attachmentId,
            @Parameter(description = "新文件") @RequestParam("file") MultipartFile file,
            @Parameter(description = "描述") @RequestParam(required = false) String description) {

        MerchantAttachment attachment = attachmentService.replaceAttachment(attachmentId, file, description);
        return Result.success(200, "附件替换成功", attachment);
    }

    @GetMapping("/attachment/{attachmentId}/download")
    @Operation(summary = "获取附件下载链接")
    public Result<String> getDownloadUrl(
            @Parameter(description = "附件ID") @PathVariable Long attachmentId) {

        String downloadUrl = attachmentService.getDownloadUrl(attachmentId);
        return Result.success(200, "获取下载链接成功", downloadUrl);
    }

    @GetMapping("/attachment/validate")
    @Operation(summary = "验证附件完整性")
    public Result<MerchantAttachmentService.AttachmentValidationResult> validateAttachments(
            @Parameter(description = "申请单号") @RequestParam String applyNo,
            @Parameter(description = "商家类型") @RequestParam String merchantType) {

        MerchantAttachmentService.AttachmentValidationResult result =
                attachmentService.validateAttachmentCompleteness(applyNo, merchantType);
        return Result.success(200, "附件完整性验证完成", result);
    }

    // ==================== 文档验证接口 ====================

    @GetMapping("/document/types")
    @Operation(summary = "获取文档类型配置")
    public Result<Map<String, MerchantDocumentValidationService.DocumentTypeConfig>> getDocumentTypes() {
        Map<String, MerchantDocumentValidationService.DocumentTypeConfig> configs =
                documentValidationService.getDocumentTypeConfigs();
        return Result.success(200, "获取文档类型配置成功", configs);
    }

    @GetMapping("/document/required")
    @Operation(summary = "获取必需文档类型")
    public Result<List<String>> getRequiredDocuments(
            @Parameter(description = "商家类型") @RequestParam String merchantType) {

        List<String> requiredDocs = documentValidationService.getRequiredDocumentTypes(merchantType);
        return Result.success(200, "获取必需文档类型成功", requiredDocs);
    }

    @PostMapping("/document/validate")
    @Operation(summary = "验证单个文档")
    public Result<MerchantDocumentValidationService.DocumentValidationResult> validateDocument(
            @Parameter(description = "文档类型") @RequestParam String documentType,
            @Parameter(description = "商家类型") @RequestParam String merchantType,
            @Parameter(description = "文件") @RequestParam("file") MultipartFile file) {

        MerchantDocumentValidationService.DocumentValidationResult result =
                documentValidationService.validateSingleDocument(file, documentType, merchantType);
        return Result.success(200, "文档验证完成", result);
    }

    @GetMapping("/queryApplyStatus")
    @Operation(summary = "查询申请单审核状态")
    public Result<Map<String, Object>> queryApplyStatus(
            @Parameter(description = "商户类型: PERSONAL/INDIVIDUAL/ENTERPRISE") @RequestParam String type) {
        return onboardService.queryApplyStatus(type);
    }

    // ==================== 商户业务开通接口 ====================

    @PostMapping("/openBusi")
    @Operation(summary = "商户业务开通", description = "为已审核通过的商户开通支付业务（微信、支付宝等）")
    public Result<String> openMerchantBusi(
            @Parameter(description = "汇付客户ID（可选，不传则取最新商户）") @RequestParam(required = false) String huifuId,
            @Parameter(description = "是否开通微信（Y/N，默认Y）") @RequestParam(required = false, defaultValue = "Y") String enableWx,
            @Parameter(description = "是否开通支付宝（Y/N，默认N）") @RequestParam(required = false, defaultValue = "N") String enableAli,
            @Parameter(description = "是否开通银联二维码（Y/N，默认N）") @RequestParam(required = false, defaultValue = "N") String enableUnion,
            @Parameter(description = "是否开通银行卡（Y/N，默认N）") @RequestParam(required = false, defaultValue = "N") String enableBank) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) return Result.error(401, "未登录");
        return onboardService.openMerchantBusi(userId, huifuId, enableWx, enableAli, enableUnion, enableBank);
    }

    @PostMapping("/openBusiByType")
    @Operation(summary = "按商户类型开通业务", description = "根据当前用户和商户类型开通支付业务")
    public Result<String> openMerchantBusiByType(
            @Parameter(description = "商户类型: PERSONAL/INDIVIDUAL/ENTERPRISE") @RequestParam String type,
            @Parameter(description = "要开通的业务类型列表（可选）") @RequestParam(required = false) List<String> busiTypes) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) return Result.error(401, "未登录");
        // 直接使用当前用户ID开通业务
        return onboardService.openMerchantBusi(userId, busiTypes);
    }

    @GetMapping("/queryMerchantBasicdata")
    @Operation(summary = "查询商户详细信息", description = "从汇付查询商户详细信息，并自动同步渠道状态到数据库")
    public Result<Map<String, Object>> queryMerchantBasicdata(
            @Parameter(description = "汇付客户ID") @RequestParam String huifuId) {
        return onboardService.queryAndSyncMerchantBasicdata(huifuId);
    }

    @GetMapping("/wxRealNameAuth")
    @Operation(summary = "微信实名认证", description = "对已入驻微信的商户进行实名认证")
    public Result<String> wxRealNameAuth(
            @Parameter(description = "汇付客户ID") @RequestParam String huifuId) {
        return onboardService.wxRealNameAuth(huifuId);
    }

    @GetMapping("/wxRealNameAuthQuery")
    @Operation(summary = "微信实名认证状态查询", description = "查询商户微信实名认证状态，并自动同步到数据库")
    public Result<Map<String, Object>> wxRealNameAuthQuery(
            @Parameter(description = "汇付客户ID") @RequestParam String huifuId) {
        return onboardService.queryAndSyncWxRealNameAuthStatus(huifuId);
    }

    // ==================== 支付宝实名认证接口 ====================

    @GetMapping("/aliRealNameAuth")
    @Operation(summary = "支付宝实名认证", description = "对已入驻支付宝的商户进行实名认证")
    public Result<String> aliRealNameAuth(
            @Parameter(description = "汇付客户ID") @RequestParam String huifuId) {
        return onboardService.aliRealNameAuth(huifuId);
    }

    @GetMapping("/aliRealNameAuthQuery")
    @Operation(summary = "支付宝实名认证状态查询", description = "查询商户支付宝实名认证状态，并自动同步到数据库")
    public Result<Map<String, Object>> aliRealNameAuthQuery(
            @Parameter(description = "汇付客户ID") @RequestParam String huifuId) {
        return onboardService.queryAndSyncAliRealNameAuthStatus(huifuId);
    }

    @PostMapping("/wxMerchantConfig")
    @Operation(summary = "微信商户配置", description = "配置微信公众号和小程序支付的APPID和授权目录，一旦配置成功不支持修改和删除")
    public Result<String> wxMerchantConfig(
            @Parameter(description = "汇付客户ID（可选，不传则取当前用户最新商户）") @RequestParam(required = false) String huifuId,
            @Parameter(description = "业务开通类型：01-公众号支付，02-小程序支付，03-公众号+小程序") @RequestParam(defaultValue = "02") String feeType,
            @Parameter(description = "微信小程序APPID（可选，不传则使用渠道商配置）") @RequestParam(required = false) String wxAppletAppId) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) return Result.error(401, "未登录");
        return onboardService.wxMerchantConfig(userId, huifuId, feeType, wxAppletAppId);
    }

    @PostMapping("/retryWxMerchantConfig")
    @Operation(summary = "手动重试微信商户绑定",
            description = "当微信商户绑定失败（WX_CONFIG_FAILED）时，用户可通过此接口重新触发")
    public Result<String> retryWxMerchantConfig(
            @Parameter(description = "商户类型: PERSONAL/INDIVIDUAL/ENTERPRISE") @RequestParam String type) {
        return onboardService.retryWxMerchantConfig(type);
    }

    // ==================== 用户端状态查询接口 ====================

    @GetMapping("/userStatus")
    @Operation(summary = "获取用户端商户状态", description = "整合所有状态信息，返回用户友好的状态展示")
    public Result<MerchantStatusForUserDTO> getUserStatus(
            @Parameter(description = "商户类型: PERSONAL/INDIVIDUAL/ENTERPRISE")
            @RequestParam String type) {
        MerchantStatusForUserDTO status = onboardService.getUserStatus(type);
        return Result.success(200, "OK", status);
    }

    @GetMapping("/userStatusAll")
    @Operation(summary = "获取用户所有类型的商户状态", description = "一次返回个人、个体户、企业三种类型的状态")
    public Result<Map<String, MerchantStatusForUserDTO>> getUserStatusAll() {
        Map<String, MerchantStatusForUserDTO> result = onboardService.getUserStatusAll();
        return Result.success(200, "OK", result);
    }

    // ==================== 商户信息修改接口 ====================

    @PostMapping("/modify/{type}")
    @Operation(summary = "商户基本信息修改", description = "用于进件被驳回或需要补件时修改商户信息")
    public Result<String> modifyMerchant(
            @Parameter(description = "商户类型: PERSONAL/INDIVIDUAL/ENTERPRISE") @PathVariable String type,
            @RequestBody EnterpriseMerchantRequest request) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) return Result.error(401, "未登录");
        return onboardService.modifyMerchant(request, type);
    }

    @PostMapping("/retryWxRealNameAuth")
    @Operation(summary = "重新上传图片并重试微信实名认证")
    public Result<String> retryWxRealNameAuth(@RequestBody WxRealnameRetryRequest request) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) return Result.error(401, "未登录");
        return onboardService.retryWxRealNameAuth(request);
    }

}
