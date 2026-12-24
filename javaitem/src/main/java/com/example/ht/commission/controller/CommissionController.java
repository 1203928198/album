package com.example.ht.commission.controller;

import com.example.ht.commission.dto.*;
import com.example.ht.commission.service.CommissionService;
import com.example.ht.common.PageResult;
import com.example.ht.common.Result;
import com.example.ht.dto.LocalFileUploadDTO;
import com.example.ht.dto.LocalFileUploadResultDTO;
import com.example.ht.dto.WechatWithdrawResponseDTO;
import com.example.ht.membership.service.CommissionConfigService;
import com.example.ht.newdata.service.SystemConfigService;
import com.example.ht.security.SecurityUserUtil;
import com.example.ht.service.LocalFileUploadService;
import com.example.ht.user.service.WeChatService;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.web.multipart.MultipartFile;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import javax.validation.constraints.Max;
import javax.validation.constraints.Min;

/**
 * 推荐返佣控制器
 *
 * @author Sky
 * @since 2025-10-17
 * @update BlackJack 2026-01-12 增加返佣功能状态查询接口
 */
@Slf4j
@RestController
@RequestMapping("/commission")
@RequiredArgsConstructor
@Tag(name = "Commission", description = "推荐返佣接口")
public class CommissionController {

    private final CommissionService commissionService;
    private final CommissionConfigService commissionConfigService;
    private final WeChatService weChatService;
    private final LocalFileUploadService localFileUploadService;
    private final SystemConfigService systemConfigService;

    /**
     * 检查返佣功能状态
     *
     * @return 返佣功能状态信息
     * @author BlackJack
     * @date 2026-01-12
     */
    @Operation(summary = "检查返佣功能状态", description = "检查返佣功能是否启用")
    @GetMapping("/status")
    public Result<Map<String, Object>> getCommissionStatus() {
        log.info("检查返佣功能状态");
        
        boolean enabled = commissionConfigService.isCommissionEnabled();
        Map<String, Object> result = new HashMap<>();
        result.put("enabled", enabled);
        
        return Result.success(result);
    }

    @Operation(summary = "获取我的推荐码", description = "获取当前用户的推荐码和推荐信息")
    @GetMapping("/referral-code")
    public Result<ReferralCodeDTO> getReferralCode(Authentication authentication) {
        Long userId = Long.valueOf(authentication.getName());
        log.info("获取用户 {} 的推荐码", userId);

        ReferralCodeDTO referralCode = commissionService.getReferralCode(userId);
        return Result.success(referralCode);
    }

    @Operation(summary = "生成推荐小程序码", description = "生成当前用户的推荐小程序码图片")
    @GetMapping("/referral-qrcode")
    public Result<Map<String, Object>> generateReferralQrCode(Authentication authentication) {
        Long userId = Long.valueOf(authentication.getName());
        log.info("生成用户 {} 的推荐小程序码", userId);

        try {
            // 1. 获取用户的推荐码
            ReferralCodeDTO referralCode = commissionService.getReferralCode(userId);
            if (referralCode == null || referralCode.getReferralCode() == null) {
                return Result.error(500, "获取推荐码失败");
            }

            // 2. 生成场景值（推荐码作为场景参数）
            String scene = "ref=" + referralCode.getReferralCode();
            String pagePath = "pages/index/index"; // 首页路径

            log.info("开始生成推荐小程序码，userId: {}, scene: {}", userId, scene);

            // 3. 调用微信API生成小程序码
            byte[] qrCodeBytes = weChatService.generateWxaCodeUnlimited(
                    scene, pagePath, 430, false, null
            );

            if (qrCodeBytes == null || qrCodeBytes.length == 0) {
                log.error("生成小程序码失败，返回空数据");
                return Result.error(500, "生成二维码失败");
            }

            log.info("微信小程序码生成成功，大小: {} bytes", qrCodeBytes.length);

            // 4. 上传到本地文件服务
            LocalFileUploadResultDTO uploadResult = uploadReferralQrCodeToFileService(userId, qrCodeBytes);
            if (uploadResult == null || !Boolean.TRUE.equals(uploadResult.getSuccess())) {
                return Result.error(500, "上传二维码失败");
            }

            log.info("推荐二维码上传成功，URL: {}", uploadResult.getFilePath());

            // 5. 返回结果
            Map<String, Object> result = new HashMap<>();
            result.put("qrcodeUrl", uploadResult.getFilePath());
            result.put("referralCode", referralCode.getReferralCode());
            result.put("scene", scene);
            result.put("pagePath", pagePath);

            return Result.success(result);

        } catch (Exception e) {
            log.error("生成推荐小程序码异常，userId: {}", userId, e);
            return Result.error(500, "生成二维码失败: " + e.getMessage());
        }
    }

    @Operation(summary = "生成指定页面的推荐小程序码", description = "生成带拉新功能的小程序码，可指定扫码后跳转的页面路径")
    @GetMapping("/referral-qrcode/page")
    public Result<Map<String, Object>> generateReferralQrCodeForPage(
            @Parameter(description = "目标页面路径") @RequestParam String page,
            Authentication authentication) {
        Long userId = Long.valueOf(authentication.getName());
        log.info("生成用户 {} 的指定页面推荐小程序码，目标页面: {}", userId, page);

        try {
            // 1. 获取用户的推荐码
            ReferralCodeDTO referralCode = commissionService.getReferralCode(userId);
            if (referralCode == null || referralCode.getReferralCode() == null) {
                return Result.error(500, "获取推荐码失败");
            }

            // 2. 生成场景值（推荐码 + 用户ID）
            String scene = "ref=" + referralCode.getReferralCode() + "&u=" + userId;
            String pagePath = page;

            log.info("开始生成指定页面推荐小程序码，userId: {}, scene: {}, pagePath: {}", userId, scene, pagePath);

            // 3. 调用微信API生成小程序码
            byte[] qrCodeBytes = weChatService.generateWxaCodeUnlimited(
                    scene, pagePath, 430, false, null
            );

            if (qrCodeBytes == null || qrCodeBytes.length == 0) {
                log.error("生成小程序码失败，返回空数据");
                return Result.error(500, "生成二维码失败");
            }

            log.info("微信小程序码生成成功，大小: {} bytes", qrCodeBytes.length);

            // 4. 上传到本地文件服务
            LocalFileUploadResultDTO uploadResult = uploadReferralQrCodeToFileService(userId, qrCodeBytes);
            if (uploadResult == null || !Boolean.TRUE.equals(uploadResult.getSuccess())) {
                return Result.error(500, "上传二维码失败");
            }

            log.info("指定页面推荐二维码上传成功，URL: {}", uploadResult.getFilePath());

            // 5. 返回结果
            Map<String, Object> result = new HashMap<>();
            result.put("qrcodeUrl", uploadResult.getFilePath());
            result.put("referralCode", referralCode.getReferralCode());
            result.put("scene", scene);
            result.put("pagePath", pagePath);

            return Result.success(result);

        } catch (Exception e) {
            log.error("生成指定页面推荐小程序码异常，userId: {}", userId, e);
            return Result.error(500, "生成二维码失败: " + e.getMessage());
        }
    }

    /**
     * 上传推荐二维码到文件服务
     */
    private LocalFileUploadResultDTO uploadReferralQrCodeToFileService(Long userId, byte[] qrCodeBytes) {
        try {
            // 1. 创建MultipartFile对象
            MultipartFile multipartFile = new ByteArrayMultipartFile(
                    qrCodeBytes,
                    "qrcode.png",
                    "referral_qrcode_" + userId + "_" + System.currentTimeMillis() + ".png",
                    "image/png"
            );

            // 2. 构建文件路径
            String datePath = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy/MM/dd"));
            String filePath = "qrcode/referral/" + userId + "/" + datePath;

            // 3. 创建DTO对象
            LocalFileUploadDTO uploadDTO = new LocalFileUploadDTO();
            uploadDTO.setFile(multipartFile);
            uploadDTO.setPath(filePath);
            uploadDTO.setDateBasedStorage(false);
            uploadDTO.setKeepOriginalName(false);
            uploadDTO.setFileType("qrcode");
            uploadDTO.setBusinessType("commission_referral");
            uploadDTO.setUserId(userId);

            // 4. 调用文件上传服务
            LocalFileUploadResultDTO uploadResult = localFileUploadService.uploadFile(uploadDTO);

            if (uploadResult != null && Boolean.TRUE.equals(uploadResult.getSuccess())) {
                log.info("推荐二维码上传成功，文件路径: {}", uploadResult.getFilePath());
            } else {
                log.error("推荐二维码上传失败，错误信息: {}",
                        uploadResult != null ? uploadResult.getErrorMessage() : "上传结果为空");
            }
            return uploadResult;

        } catch (Exception e) {
            log.error("上传推荐二维码异常", e);
            return null;
        }
    }

    /**
     * 内部类：用于将byte[]转换为MultipartFile
     */
    private static class ByteArrayMultipartFile implements MultipartFile {
        private final byte[] content;
        private final String name;
        private final String originalFilename;
        private final String contentType;

        public ByteArrayMultipartFile(byte[] content, String name, String originalFilename, String contentType) {
            this.content = content;
            this.name = name;
            this.originalFilename = originalFilename;
            this.contentType = contentType;
        }

        @Override
        public String getName() {
            return name;
        }

        @Override
        public String getOriginalFilename() {
            return originalFilename;
        }

        @Override
        public String getContentType() {
            return contentType;
        }

        @Override
        public boolean isEmpty() {
            return content == null || content.length == 0;
        }

        @Override
        public long getSize() {
            return content.length;
        }

        @Override
        public byte[] getBytes() {
            return content;
        }

        @Override
        public java.io.InputStream getInputStream() {
            return new java.io.ByteArrayInputStream(content);
        }

        @Override
        public void transferTo(java.io.File dest) throws IllegalStateException {
            try {
                java.nio.file.Files.write(dest.toPath(), content);
            } catch (Exception e) {
                throw new IllegalStateException("Failed to write file", e);
            }
        }
    }

    @Operation(summary = "绑定推荐人", description = "通过推荐码绑定推荐人")
    @PostMapping("/bind-referrer")
    public Result<Boolean> bindReferrer(
            @Valid @RequestBody BindReferrerDTO bindDTO,
            Authentication authentication) {

        Long userId = Long.valueOf(authentication.getName());
        log.info("用户 {} 绑定推荐人，推荐码: {}", userId, bindDTO.getReferralCode());

        boolean success = commissionService.bindReferrer(userId, bindDTO);
        return Result.success(success);
    }

    @Operation(summary = "获取推荐统计", description = "获取当前用户的推荐统计信息")
    @GetMapping("/referral-stats")
    public Result<ReferralStatsDTO> getReferralStats(Authentication authentication) {
        Long userId = Long.valueOf(authentication.getName());
        log.info("获取用户 {} 的推荐统计", userId);

        ReferralStatsDTO stats = commissionService.getReferralStats(userId);
        return Result.success(stats);
    }

    @Operation(summary = "获取推荐用户列表", description = "分页查询当前用户的推荐用户列表")
    @GetMapping("/referral-list")
    public Result<PageResult<ReferralStatsDTO.ReferralUserDTO>> getReferralList(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") @Min(1) Integer page,
            @Parameter(description = "页大小") @RequestParam(defaultValue = "20") @Min(1) @Max(100) Integer size,
            Authentication authentication) {
        Long userId = Long.valueOf(authentication.getName());
        log.info("获取用户 {} 的推荐用户列表，页码: {}", userId, page);

        PageResult<ReferralStatsDTO.ReferralUserDTO> result = commissionService.getReferralList(userId, page, size);
        return Result.success(result);
    }

    @Operation(summary = "获取佣金汇总", description = "获取当前用户的佣金汇总信息")
    @GetMapping("/summary")
    public Result<CommissionSummaryDTO> getCommissionSummary(Authentication authentication) {
        Long userId = Long.valueOf(authentication.getName());
        log.info("获取用户 {} 的佣金汇总", userId);

        CommissionSummaryDTO summary = commissionService.getCommissionSummary(userId);
        return Result.success(summary);
    }

    @Operation(summary = "获取佣金收入列表", description = "分页查询用户的佣金收入记录")
    @GetMapping("/earnings")
    public Result<PageResult<CommissionEarningsDTO>> getEarningsList(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") @Min(1) Integer page,
            @Parameter(description = "页大小") @RequestParam(defaultValue = "20") @Min(1) @Max(100) Integer size,
            @Parameter(description = "佣金类型") @RequestParam(required = false) String commissionType,
            @Parameter(description = "状态") @RequestParam(required = false) Integer status,
            Authentication authentication) {

        Long userId = Long.valueOf(authentication.getName());
        log.info("获取用户 {} 的佣金收入列表，页码: {}", userId, page);

        PageResult<CommissionEarningsDTO> result = commissionService.getEarningsList(
                userId, page, size, commissionType, status);
        return Result.success(result);
    }

    @Operation(summary = "获取累计佣金", description = "获取用户累计佣金总额")
    @GetMapping("/earnings/total")
    public Result<java.math.BigDecimal> getTotalEarnings(Authentication authentication) {
        Long userId = Long.valueOf(authentication.getName());
        log.info("获取用户 {} 的累计佣金", userId);

        CommissionSummaryDTO summary = commissionService.getCommissionSummary(userId);
        return Result.success(summary.getTotalCommission());
    }

    @Operation(summary = "获取可提现佣金", description = "获取用户当前可提现的佣金余额")
    @GetMapping("/earnings/withdrawable")
    public Result<java.math.BigDecimal> getWithdrawableBalance(Authentication authentication) {
        Long userId = Long.valueOf(authentication.getName());
        log.info("获取用户 {} 的可提现余额", userId);

        CommissionSummaryDTO summary = commissionService.getCommissionSummary(userId);
        return Result.success(summary.getAvailableBalance());
    }

    @Operation(summary = "申请提现", description = "申请将佣金提现到银行卡或微信")
    @PostMapping("/withdraw")
    public Result<WechatWithdrawResponseDTO> applyWithdraw(
            @Valid @RequestBody CommissionWithdrawDTO withdrawDTO,
            Authentication authentication) {

        Long userId = Long.valueOf(authentication.getName());
        log.info("用户 {} 申请佣金提现，金额: {}", userId, withdrawDTO.getWithdrawAmount());

        WechatWithdrawResponseDTO withdrawNo = commissionService.applyWithdraw(userId, withdrawDTO);
        return Result.success(withdrawNo);
    }

    @Operation(summary = "获取代理商卡密收益账户信息",
            description = "获取代理商卡密销售、下级分成、团队奖励的收益汇总")
    @GetMapping("/agent/account")
    public Result<AgentCardEarningsSummaryDTO> getAgentCardAccount(Authentication authentication) {
        Long userId = Long.valueOf(authentication.getName());
        log.info("获取用户 {} 的代理商卡密收益账户信息", userId);

        AgentCardEarningsSummaryDTO summary = commissionService.getAgentCardEarningsSummary(userId);
        return Result.success(summary);
    }

    @Operation(summary = "获取代理商卡密收益明细列表",
            description = "分页查询代理商卡密相关的收益记录（卡密销售、下级分成、团队奖励）")
    @GetMapping("/agent/earnings")
    public Result<PageResult<CommissionEarningsDTO>> getAgentCardEarnings(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") @Min(1) Integer page,
            @Parameter(description = "页大小") @RequestParam(defaultValue = "20") @Min(1) @Max(100) Integer size,
            @Parameter(description = "状态") @RequestParam(required = false) Integer status,
            @Parameter(description = "来源类型") @RequestParam(required = false) Integer sourceType,
            @Parameter(description = "开始时间") @RequestParam(required = false) String startTime,
            @Parameter(description = "结束时间") @RequestParam(required = false) String endTime,
            Authentication authentication) {
        
        Long userId = Long.valueOf(authentication.getName());
        log.info("获取用户 {} 的代理商卡密收益列表，状态: {}, 来源类型: {}", userId, status, sourceType);

        LocalDateTime start = null;
        LocalDateTime end = null;
        
        if (startTime != null && !startTime.trim().isEmpty()) {
            start = parseDateTime(startTime, "开始时间");
        }
        
        if (endTime != null && !endTime.trim().isEmpty()) {
            end = parseDateTime(endTime, "结束时间");
        }

        PageResult<CommissionEarningsDTO> result = commissionService.getAgentCardEarningsList(
                userId, page, size, status, sourceType, start, end
        );
        return Result.success(result);
    }

    @Operation(summary = "获取提现记录", description = "分页查询用户的提现记录")
    @GetMapping("/withdraw/records")
    public Result<PageResult<CommissionWithdrawRecordDTO>> getWithdrawRecords(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") @Min(1) Integer page,
            @Parameter(description = "页大小") @RequestParam(defaultValue = "20") @Min(1) @Max(100) Integer size,
            @Parameter(description = "状态") @RequestParam(required = false) Integer status,
            Authentication authentication) {

        Long userId = Long.valueOf(authentication.getName());
        log.info("获取用户 {} 的提现记录，页码: {}", userId, page);

        PageResult<CommissionWithdrawRecordDTO> result = commissionService.getWithdrawRecords(
                userId, page, size, status);
        return Result.success(result);
    }

    /**
     * 获取待确认收款的提现转账信息（V3商家转账）
     * 用户在提现记录页看到"处理中"的记录时，点击"确认收款"调用此接口获取packageInfo
     */
    @Operation(summary = "获取提现转账确认信息", description = "获取处理中的提现记录的V3转账packageInfo，用于调起微信确认收款")
    @GetMapping("/withdraw/{withdrawId}/transfer-package")
    public Result<Map<String, String>> getTransferPackage(
            @Parameter(description = "提现记录ID") @PathVariable Long withdrawId,
            Authentication authentication) {

        Long userId = Long.valueOf(authentication.getName());
        log.info("用户 {} 获取提现转账确认信息: withdrawId={}", userId, withdrawId);

        // 查询提现记录
        com.example.ht.commission.entity.CommissionWithdraw withdraw =
                commissionService.getWithdrawByIdForUser(userId, withdrawId);
        if (withdraw == null) {
            return Result.error("提现记录不存在");
        }

        // 安全检查：只能查自己的提现记录
        if (!withdraw.getUserId().equals(userId)) {
            return Result.error("无权访问此提现记录");
        }

        // 只有处理中的记录才有packageInfo
        if (!com.example.ht.commission.entity.CommissionWithdraw.STATUS_PROCESSING.equals(withdraw.getStatus())) {
            return Result.error("当前提现状态无需确认收款");
        }

        if (Boolean.TRUE.equals(withdraw.getUserConfirmed())) {
            return Result.error("该提现已确认收款，无需重复操作");
        }

        // 检查packageInfo是否存在
        if (withdraw.getPackageInfo() == null || withdraw.getPackageInfo().isEmpty()) {
            return Result.error("转账信息不存在，请联系客服");
        }

        Map<String, String> transferInfo = new HashMap<>();
        transferInfo.put("packageInfo", withdraw.getPackageInfo());
        transferInfo.put("mchId", systemConfigService.getConfigValueByKey("wechat_pay_config_code"));
        transferInfo.put("appId", systemConfigService.getConfigValueByKey("wechat_pay_config_appid"));

        return Result.success(transferInfo);
    }

    @Operation(summary = "手动结算佣金", description = "手动触发待结算佣金的结算（管理员接口）")
    @PostMapping("/settle")
    public Result<Void> settlePendingCommissions(
            @Parameter(description = "用户ID") @RequestParam(required = false) Long userId,
            Authentication authentication) {

        if (!SecurityUserUtil.isBackofficeAdministrator()) {
            return Result.error(403, "无管理员权限");
        }

        log.info("管理员手动结算佣金，用户: {}", userId);
        commissionService.settlePendingCommissions(userId);
        return Result.success();
    }

    @Operation(summary = "获取返佣规则", description = "获取所有套餐的返佣规则信息及弹窗配置")
    @GetMapping("/commission-rules")
    public Result<Map<String, Object>> getCommissionRules() {
        log.info("获取返佣规则列表");

        List<CommissionRuleDTO> rules = commissionService.getCommissionRules();

        // 读取弹窗配置
        String tipEnabled = systemConfigService.getConfigValueByKey("commission_tip_enabled");
        String tipContent = systemConfigService.getConfigValueByKey("commission_tip_content");

        Map<String, Object> result = new HashMap<>();
        result.put("rules", rules);
        result.put("tipEnabled", "true".equals(tipEnabled));
        result.put("tipContent", tipContent != null ? tipContent : "");
        return Result.success(result);
    }

    /**
     * 获取佣金明细列表（按结算状态分类展示）
     */
    @Operation(summary = "获取佣金明细列表", description = "按结算状态分类展示佣金明细")
    @GetMapping("/detail/list")
    public Result<PageResult<CommissionDetailVO>> getCommissionDetailList(CommissionDetailQueryDTO query) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error("用户未登录");
        }
        return Result.success(commissionService.getCommissionDetailList(userId, query));
    }

    /**
     * 解析时间字符串，支持多种格式
     */
    private LocalDateTime parseDateTime(String dateTimeStr, String fieldName) {
        if (dateTimeStr == null || dateTimeStr.trim().isEmpty()) {
            return null;
        }
        
        // 支持的格式列表
        String[] patterns = {
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd'T'HH:mm:ss",
            "yyyy-MM-dd HH:mm:ss.SSS",
            "yyyy-MM-dd'T'HH:mm:ss.SSS",
            "yyyy-MM-dd"
        };
        
        for (String pattern : patterns) {
            try {
                return LocalDateTime.parse(dateTimeStr, DateTimeFormatter.ofPattern(pattern));
            } catch (Exception e) {
                // 继续尝试下一个格式
            }
        }
        
        // 如果所有格式都失败，记录警告并返回null
        log.warn("解析{}失败: {}, 支持格式: yyyy-MM-dd HH:mm:ss, yyyy-MM-dd'T'HH:mm:ss, yyyy-MM-dd",
                fieldName, dateTimeStr);
        return null;
    }

    // ==================== V3 商家转账回调 ====================

    /**
     * V3商家转账结果回调通知
     * 微信在转账到达终态（SUCCESS/FAIL/CANCELLED）时会POST到此接口
     * 请求体为JSON，其中resource字段使用AEAD_AES_256_GCM加密
     *
     * 该接口不需要鉴权（微信服务器回调）
     */
    @Operation(summary = "V3商家转账回调", description = "接收微信V3商家转账结果通知")
    @PostMapping("/withdraw/v3notify")
    public Map<String, String> handleV3TransferNotify(
            @RequestBody String requestBody) {

        log.info("[V3回调] 收到微信转账通知: {}", requestBody);
        Map<String, String> response = new HashMap<>();

        try {
            com.alibaba.fastjson2.JSONObject notification = com.alibaba.fastjson2.JSON.parseObject(requestBody);
            String eventType = notification.getString("event_type");
            log.info("[V3回调] event_type: {}", eventType);

            // 仅处理转账相关事件
            if (!"MCHTRANSFER.BILL.FINISHED".equals(eventType)
                    && !"MCHTRANSFER.BILL.ACCEPTED".equals(eventType)) {
                log.info("[V3回调] 非转账终态事件({})，返回成功", eventType);
                response.put("code", "SUCCESS");
                response.put("message", "成功");
                return response;
            }

            // 解密resource
            com.alibaba.fastjson2.JSONObject resource = notification.getJSONObject("resource");
            if (resource == null) {
                log.warn("[V3回调] resource为空");
                response.put("code", "SUCCESS");
                response.put("message", "成功");
                return response;
            }

            String algorithm = resource.getString("algorithm");
            String nonce = resource.getString("nonce");
            String ciphertext = resource.getString("ciphertext");
            String associatedData = resource.getString("associated_data");

            log.info("[V3回调] 开始解密: algorithm={}, nonce={}", algorithm, nonce);

            // 用APIv3密钥解密
            String decryptedJson = commissionService.decryptV3Notification(nonce, ciphertext, associatedData);
            log.info("[V3回调] 解密结果: {}", decryptedJson);

            // 解析转账结果
            com.alibaba.fastjson2.JSONObject transferResult = com.alibaba.fastjson2.JSON.parseObject(decryptedJson);
            String outBillNo = transferResult.getString("out_bill_no");
            String transferBillNo = transferResult.getString("transfer_bill_no");
            String state = transferResult.getString("state");
            String failReason = transferResult.getString("fail_reason");

            // 处理业务
            commissionService.handleV3TransferCallback(outBillNo, transferBillNo, state, failReason);

            response.put("code", "SUCCESS");
            response.put("message", "成功");

        } catch (Exception e) {
            log.error("[V3回调] 处理通知异常", e);
            // 返回成功，避免微信反复重试（业务失败已记录日志，可人工处理）
            response.put("code", "SUCCESS");
            response.put("message", "成功");
        }

        return response;
    }

    /**
     * 用户确认收款（V3商家转账）
     */
    @Operation(summary = "确认收款", description = "用户确认收款后通知后端，避免重复显示确认按钮")
    @PostMapping("/withdraw/{withdrawId}/confirm")
    public Result<Boolean> confirmWithdraw(
            @Parameter(description = "提现记录ID") @PathVariable Long withdrawId,
            Authentication authentication) {

        Long userId = Long.valueOf(authentication.getName());
        log.info("用户 {} 确认收款: withdrawId={}", userId, withdrawId);

        boolean success = commissionService.confirmWithdraw(userId, withdrawId);
        return Result.success(success);
    }
}
