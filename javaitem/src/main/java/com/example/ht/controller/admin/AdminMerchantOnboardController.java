package com.example.ht.controller.admin;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.ht.common.Result;
import com.example.ht.onboard.dto.OnboardStatusTransitionDTO;
import com.example.ht.onboard.entity.MerchantOnboard;
import com.example.ht.onboard.mapper.MerchantOnboardMapper;
import com.example.ht.onboard.service.MerchantOnboardStateMachineService;
import com.example.ht.onboard.service.PaymentChannelMappingService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Parameter;

import javax.validation.Valid;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.util.*;

/**
 * 管理端商家进件审核控制器
 * 
 * @author ht
 * @since 2024-01-01
 */
@RestController
@RequestMapping("/admin/merchant-onboard")
@RequiredArgsConstructor
@Tag(name = "Admin Merchant Onboard", description = "管理端商家进件审核接口")
public class AdminMerchantOnboardController {

    private final MerchantOnboardMapper onboardMapper;
    private final MerchantOnboardStateMachineService stateMachineService;
    private final PaymentChannelMappingService paymentChannelMappingService;

    @GetMapping("/list")
    @Operation(summary = "分页查询商家进件列表")
    public Result<IPage<MerchantOnboardListVO>> list(
            @RequestParam(defaultValue = "1") @Parameter(description = "页码") int current,
            @RequestParam(defaultValue = "10") @Parameter(description = "每页大小") int size,
            @RequestParam(required = false) @Parameter(description = "申请单号") String applyNo,
            @RequestParam(required = false) @Parameter(description = "商户号") String merchantNo,
            @RequestParam(required = false) @Parameter(description = "用户ID") Long userId,
            @RequestParam(required = false) @Parameter(description = "商家名称") String merchantName,
            @RequestParam(required = false) @Parameter(description = "商家类型") String merchantType,
            @RequestParam(required = false) @Parameter(description = "状态") String status,
            @RequestParam(required = false) @Parameter(description = "开始时间") 
                @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") Date startTime,
            @RequestParam(required = false) @Parameter(description = "结束时间") 
                @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") Date endTime) {
        
        // 构建查询条件
        LambdaQueryWrapper<MerchantOnboard> wrapper = new LambdaQueryWrapper<MerchantOnboard>()
            .like(StringUtils.hasText(applyNo), MerchantOnboard::getApplyNo, applyNo)
            .like(StringUtils.hasText(merchantNo), MerchantOnboard::getMerchantNo, merchantNo)
            .eq(userId != null, MerchantOnboard::getUserId, userId)
            .like(StringUtils.hasText(merchantName), MerchantOnboard::getMerchantName, merchantName)
            .eq(StringUtils.hasText(merchantType), MerchantOnboard::getMerchantType, merchantType)
            .eq(StringUtils.hasText(status), MerchantOnboard::getStatus, status)
            .ge(startTime != null, MerchantOnboard::getCreateTime, startTime)
            .le(endTime != null, MerchantOnboard::getCreateTime, endTime)
            .orderByDesc(MerchantOnboard::getCreateTime);
        
        // 分页查询
        Page<MerchantOnboard> page = new Page<>(current, size);
        IPage<MerchantOnboard> pageResult = onboardMapper.selectPage(page, wrapper);
        
        // 转换为VO
        IPage<MerchantOnboardListVO> voPage = pageResult.convert(this::convertToListVO);
        
        return Result.success(200, "查询成功", voPage);
    }

    @GetMapping("/detail/{applyNo}")
    @Operation(summary = "查询商家进件详情")
    public Result<MerchantOnboardDetailVO> detail(
            @PathVariable @Parameter(description = "申请单号") String applyNo) {
        
        MerchantOnboard onboard = onboardMapper.selectOne(
            new LambdaQueryWrapper<MerchantOnboard>()
                .eq(MerchantOnboard::getApplyNo, applyNo)
        );
        
        if (onboard == null) {
            return Result.error(404, "进件申请不存在");
        }
        
        MerchantOnboardDetailVO vo = convertToDetailVO(onboard);
        return Result.success(200, "查询成功", vo);
    }

    @PostMapping("/review")
    @Operation(summary = "审核商家进件")
    public Result<String> review(@RequestBody @Valid ReviewRequest request) {
        
        // 查询进件信息
        MerchantOnboard onboard = onboardMapper.selectOne(
            new LambdaQueryWrapper<MerchantOnboard>()
                .eq(MerchantOnboard::getApplyNo, request.getApplyNo())
        );
        
        if (onboard == null) {
            return Result.error(404, "进件申请不存在");
        }
        
        // 检查当前状态是否可以审核
        if (!MerchantOnboardStateMachineService.STATUS_PENDING.equals(onboard.getStatus()) &&
            !MerchantOnboardStateMachineService.STATUS_SUBMITTED.equals(onboard.getStatus())) {
            return Result.error(400, "当前状态不允许审核，状态：" + stateMachineService.getStatusDescription(onboard.getStatus()));
        }
        
        // 构建状态转换参数
        OnboardStatusTransitionDTO transitionDTO;
        String targetStatus;
        
        if ("APPROVE".equals(request.getReviewResult())) {
            targetStatus = MerchantOnboardStateMachineService.STATUS_APPROVED;
            transitionDTO = OnboardStatusTransitionDTO.forApproval(
                request.getReviewerId(),
                request.getReviewerName(),
                request.getComment(),
                onboard.getMerchantNo(),
                request.getChannelMask()
            );
        } else if ("REJECT".equals(request.getReviewResult())) {
            targetStatus = MerchantOnboardStateMachineService.STATUS_REJECTED;
            transitionDTO = OnboardStatusTransitionDTO.forRejection(
                request.getReviewerId(),
                request.getReviewerName(),
                request.getComment(),
                request.getRejectReasonCode()
            );
        } else if ("SUPPLEMENT".equals(request.getReviewResult())) {
            targetStatus = MerchantOnboardStateMachineService.STATUS_SUPPLEMENTING;
            transitionDTO = OnboardStatusTransitionDTO.forSupplement(
                request.getReviewerId(),
                request.getReviewerName(),
                request.getComment()
            );
        } else {
            return Result.error(400, "无效的审核结果：" + request.getReviewResult());
        }
        
        // 执行状态转换
        boolean success = stateMachineService.executeTransition(onboard, targetStatus, transitionDTO);
        if (!success) {
            return Result.error(500, "状态转换失败");
        }
        
        // 更新审核信息
        onboard.setReviewerId(request.getReviewerId());
        onboard.setReviewerName(request.getReviewerName());
        onboard.setReviewTime(new Date());
        onboard.setReviewComment(request.getComment());
        
        // 保存更新
        onboardMapper.updateById(onboard);
        
        String message = "APPROVE".equals(request.getReviewResult()) ? "审核通过" : 
                        "REJECT".equals(request.getReviewResult()) ? "审核拒绝" : "要求补件";
        
        return Result.success(200, message + "成功", onboard.getApplyNo());
    }

    @PostMapping("/batch-review")
    @Operation(summary = "批量审核商家进件")
    public Result<BatchReviewResult> batchReview(@RequestBody @Valid BatchReviewRequest request) {

        BatchReviewResult result = new BatchReviewResult();
        List<String> successList = new ArrayList<>();
        List<BatchReviewResult.FailureItem> failureList = new ArrayList<>();

        for (String applyNo : request.getApplyNos()) {
            try {
                ReviewRequest reviewRequest = new ReviewRequest();
                reviewRequest.setApplyNo(applyNo);
                reviewRequest.setReviewResult(request.getReviewResult());
                reviewRequest.setReviewerId(request.getReviewerId());
                reviewRequest.setReviewerName(request.getReviewerName());
                reviewRequest.setComment(request.getComment());
                reviewRequest.setRejectReasonCode(request.getRejectReasonCode());
                reviewRequest.setChannelMask(request.getChannelMask());

                Result<String> reviewResult = review(reviewRequest);
                if (reviewResult.getCode() == 200) {
                    successList.add(applyNo);
                } else {
                    failureList.add(new BatchReviewResult.FailureItem(applyNo, reviewResult.getMessage()));
                }
            } catch (Exception e) {
                failureList.add(new BatchReviewResult.FailureItem(applyNo, e.getMessage()));
            }
        }

        result.setSuccessCount(successList.size());
        result.setFailureCount(failureList.size());
        result.setSuccessApplyNos(successList);
        result.setFailures(failureList);

        String message = String.format("批量审核完成，成功%d个，失败%d个", result.getSuccessCount(), result.getFailureCount());
        return Result.success(200, message, result);
    }

    @PostMapping("/update-info")
    @Operation(summary = "修改商家进件资料")
    public Result<String> updateInfo(@RequestBody @Valid UpdateInfoRequest request) {

        // 查询进件信息
        MerchantOnboard onboard = onboardMapper.selectOne(
            new LambdaQueryWrapper<MerchantOnboard>()
                .eq(MerchantOnboard::getApplyNo, request.getApplyNo())
        );

        if (onboard == null) {
            return Result.error(404, "进件申请不存在");
        }

        // 更新商家资料
        if (request.getMerchantName() != null) {
            onboard.setMerchantName(request.getMerchantName());
        }
        if (request.getShortName() != null) {
            onboard.setShortName(request.getShortName());
        }
        if (request.getMcc() != null) {
            onboard.setMcc(request.getMcc());
        }
        if (request.getProvince() != null) {
            onboard.setProvince(request.getProvince());
        }
        if (request.getCity() != null) {
            onboard.setCity(request.getCity());
        }
        if (request.getDistrict() != null) {
            onboard.setDistrict(request.getDistrict());
        }
        if (request.getAddress() != null) {
            onboard.setAddress(request.getAddress());
        }

        // 记录修改原因
        String updateRemark = String.format("管理员修改资料：%s", request.getEditReason());
        onboard.setReviewComment(
            (onboard.getReviewComment() != null ? onboard.getReviewComment() + "\n" : "") + updateRemark
        );

        // 保存更新
        onboard.setUpdateTime(new Date());
        onboardMapper.updateById(onboard);

        return Result.success(200, "商家资料修改成功", onboard.getApplyNo());
    }

    @GetMapping("/statistics")
    @Operation(summary = "获取进件审核统计数据")
    public Result<Map<String, Object>> statistics() {
        Map<String, Object> stats = new HashMap<>();
        
        // 按状态统计
        Map<String, Long> statusStats = new HashMap<>();
        statusStats.put("SUBMITTED", countByStatus(MerchantOnboardStateMachineService.STATUS_SUBMITTED));
        statusStats.put("PENDING", countByStatus(MerchantOnboardStateMachineService.STATUS_PENDING));
        statusStats.put("APPROVED", countByStatus(MerchantOnboardStateMachineService.STATUS_APPROVED));
        statusStats.put("REJECTED", countByStatus(MerchantOnboardStateMachineService.STATUS_REJECTED));
        statusStats.put("SUPPLEMENTING", countByStatus(MerchantOnboardStateMachineService.STATUS_SUPPLEMENTING));
        statusStats.put("FROZEN", countByStatus(MerchantOnboardStateMachineService.STATUS_FROZEN));
        
        stats.put("statusStatistics", statusStats);
        
        // 按商户类型统计
        Map<String, Long> typeStats = new HashMap<>();
        typeStats.put("ENTERPRISE", countByMerchantType("ENTERPRISE"));
        typeStats.put("INDIVIDUAL", countByMerchantType("INDIVIDUAL"));
        
        stats.put("typeStatistics", typeStats);
        
        // 今日新增
        Calendar today = Calendar.getInstance();
        today.set(Calendar.HOUR_OF_DAY, 0);
        today.set(Calendar.MINUTE, 0);
        today.set(Calendar.SECOND, 0);
        today.set(Calendar.MILLISECOND, 0);
        
        long todayCount = onboardMapper.selectCount(
            new LambdaQueryWrapper<MerchantOnboard>()
                .ge(MerchantOnboard::getCreateTime, today.getTime())
        );
        
        stats.put("todayCount", todayCount);
        
        return Result.success(200, "获取成功", stats);
    }

    /**
     * 转换为列表VO
     */
    private MerchantOnboardListVO convertToListVO(MerchantOnboard onboard) {
        MerchantOnboardListVO vo = new MerchantOnboardListVO();
        vo.setApplyNo(onboard.getApplyNo());
        vo.setMerchantNo(onboard.getMerchantNo());
        vo.setUserId(onboard.getUserId());
        vo.setMerchantName(onboard.getMerchantName());
        vo.setMerchantType(onboard.getMerchantType());
        vo.setStatus(onboard.getStatus());
        vo.setStatusDesc(stateMachineService.getStatusDescription(onboard.getStatus()));
        vo.setChannelMask(onboard.getChannelMask());
        vo.setReviewerName(onboard.getReviewerName());
        vo.setReviewTime(onboard.getReviewTime());
        vo.setCreateTime(onboard.getCreateTime());
        vo.setUpdateTime(onboard.getUpdateTime());
        
        // 获取启用的支付通道
        if (onboard.getChannelMask() != null && onboard.getChannelMask() > 0) {
            vo.setEnabledChannels(paymentChannelMappingService.getEnabledChannels(onboard.getChannelMask()));
        }
        
        return vo;
    }

    /**
     * 转换为详情VO
     */
    private MerchantOnboardDetailVO convertToDetailVO(MerchantOnboard onboard) {
        MerchantOnboardDetailVO vo = new MerchantOnboardDetailVO();
        // 复制基本信息（这里省略具体字段复制，实际应包含所有字段）
        vo.setApplyNo(onboard.getApplyNo());
        vo.setMerchantNo(onboard.getMerchantNo());
        vo.setUserId(onboard.getUserId());
        vo.setMerchantName(onboard.getMerchantName());
        vo.setShortName(onboard.getShortName());
        vo.setMerchantType(onboard.getMerchantType());
        vo.setMcc(onboard.getMcc());
        vo.setProvince(onboard.getProvince());
        vo.setCity(onboard.getCity());
        vo.setDistrict(onboard.getDistrict());
        vo.setAddress(onboard.getAddress());
        vo.setStatus(onboard.getStatus());
        vo.setStatusDesc(stateMachineService.getStatusDescription(onboard.getStatus()));
        vo.setChannelMask(onboard.getChannelMask());
        vo.setRejectReason(onboard.getRejectReason());
        vo.setReviewerId(onboard.getReviewerId());
        vo.setReviewerName(onboard.getReviewerName());
        vo.setReviewTime(onboard.getReviewTime());
        vo.setReviewComment(onboard.getReviewComment());
        vo.setSupplementCount(onboard.getSupplementCount());
        vo.setCreateTime(onboard.getCreateTime());
        vo.setUpdateTime(onboard.getUpdateTime());
        
        // 获取启用的支付通道
        if (onboard.getChannelMask() != null && onboard.getChannelMask() > 0) {
            vo.setEnabledChannels(paymentChannelMappingService.getEnabledChannels(onboard.getChannelMask()));
        }
        
        // 获取状态转换历史（如果需要的话，这里可以扩展）
        vo.setCanReview(MerchantOnboardStateMachineService.STATUS_PENDING.equals(onboard.getStatus()) ||
                       MerchantOnboardStateMachineService.STATUS_SUBMITTED.equals(onboard.getStatus()));
        vo.setCanSupplement(stateMachineService.canSupplement(onboard.getStatus()));
        vo.setIsFinalStatus(stateMachineService.isFinalStatus(onboard.getStatus()));
        
        return vo;
    }

    /**
     * 按状态统计数量
     */
    private Long countByStatus(String status) {
        return onboardMapper.selectCount(
            new LambdaQueryWrapper<MerchantOnboard>()
                .eq(MerchantOnboard::getStatus, status)
        );
    }

    /**
     * 按商户类型统计数量
     */
    private Long countByMerchantType(String merchantType) {
        return onboardMapper.selectCount(
            new LambdaQueryWrapper<MerchantOnboard>()
                .eq(MerchantOnboard::getMerchantType, merchantType)
        );
    }

    // ==================== 内部类定义 ====================

    /**
     * 列表视图对象
     */
    public static class MerchantOnboardListVO {
        private String applyNo;
        private String merchantNo;
        private Long userId;
        private String merchantName;
        private String merchantType;
        private String status;
        private String statusDesc;
        private Integer channelMask;
        private String reviewerName;
        private Date reviewTime;
        private Date createTime;
        private Date updateTime;
        private List<PaymentChannelMappingService.PaymentChannelInfo> enabledChannels;
        
        // Getters and Setters
        public String getApplyNo() { return applyNo; }
        public void setApplyNo(String applyNo) { this.applyNo = applyNo; }
        
        public String getMerchantNo() { return merchantNo; }
        public void setMerchantNo(String merchantNo) { this.merchantNo = merchantNo; }
        
        public Long getUserId() { return userId; }
        public void setUserId(Long userId) { this.userId = userId; }
        
        public String getMerchantName() { return merchantName; }
        public void setMerchantName(String merchantName) { this.merchantName = merchantName; }
        
        public String getMerchantType() { return merchantType; }
        public void setMerchantType(String merchantType) { this.merchantType = merchantType; }
        
        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }
        
        public String getStatusDesc() { return statusDesc; }
        public void setStatusDesc(String statusDesc) { this.statusDesc = statusDesc; }
        
        public Integer getChannelMask() { return channelMask; }
        public void setChannelMask(Integer channelMask) { this.channelMask = channelMask; }
        
        public String getReviewerName() { return reviewerName; }
        public void setReviewerName(String reviewerName) { this.reviewerName = reviewerName; }
        
        public Date getReviewTime() { return reviewTime; }
        public void setReviewTime(Date reviewTime) { this.reviewTime = reviewTime; }
        
        public Date getCreateTime() { return createTime; }
        public void setCreateTime(Date createTime) { this.createTime = createTime; }
        
        public Date getUpdateTime() { return updateTime; }
        public void setUpdateTime(Date updateTime) { this.updateTime = updateTime; }
        
        public List<PaymentChannelMappingService.PaymentChannelInfo> getEnabledChannels() { return enabledChannels; }
        public void setEnabledChannels(List<PaymentChannelMappingService.PaymentChannelInfo> enabledChannels) { 
            this.enabledChannels = enabledChannels; 
        }
    }

    /**
     * 详情视图对象
     */
    public static class MerchantOnboardDetailVO extends MerchantOnboardListVO {
        private String shortName;
        private String mcc;
        private String province;
        private String city;
        private String district;
        private String address;
        private String rejectReason;
        private Long reviewerId;
        private String reviewComment;
        private Integer supplementCount;
        private boolean canReview;
        private boolean canSupplement;
        private boolean isFinalStatus;
        
        // Getters and Setters
        public String getShortName() { return shortName; }
        public void setShortName(String shortName) { this.shortName = shortName; }
        
        public String getMcc() { return mcc; }
        public void setMcc(String mcc) { this.mcc = mcc; }
        
        public String getProvince() { return province; }
        public void setProvince(String province) { this.province = province; }
        
        public String getCity() { return city; }
        public void setCity(String city) { this.city = city; }
        
        public String getDistrict() { return district; }
        public void setDistrict(String district) { this.district = district; }
        
        public String getAddress() { return address; }
        public void setAddress(String address) { this.address = address; }
        
        public String getRejectReason() { return rejectReason; }
        public void setRejectReason(String rejectReason) { this.rejectReason = rejectReason; }
        
        public Long getReviewerId() { return reviewerId; }
        public void setReviewerId(Long reviewerId) { this.reviewerId = reviewerId; }
        
        public String getReviewComment() { return reviewComment; }
        public void setReviewComment(String reviewComment) { this.reviewComment = reviewComment; }
        
        public Integer getSupplementCount() { return supplementCount; }
        public void setSupplementCount(Integer supplementCount) { this.supplementCount = supplementCount; }
        
        public boolean isCanReview() { return canReview; }
        public void setCanReview(boolean canReview) { this.canReview = canReview; }
        
        public boolean isCanSupplement() { return canSupplement; }
        public void setCanSupplement(boolean canSupplement) { this.canSupplement = canSupplement; }
        
        public boolean isFinalStatus() { return isFinalStatus; }
        public void setIsFinalStatus(boolean finalStatus) { isFinalStatus = finalStatus; }
    }

    /**
     * 审核请求
     */
    public static class ReviewRequest {
        @NotBlank(message = "申请单号不能为空")
        private String applyNo;
        
        @NotBlank(message = "审核结果不能为空")
        private String reviewResult; // APPROVE, REJECT, SUPPLEMENT
        
        @NotNull(message = "审核人ID不能为空")
        private Long reviewerId;
        
        @NotBlank(message = "审核人姓名不能为空")
        private String reviewerName;
        
        private String comment;
        private String rejectReasonCode;
        private Integer channelMask;
        
        // Getters and Setters
        public String getApplyNo() { return applyNo; }
        public void setApplyNo(String applyNo) { this.applyNo = applyNo; }
        
        public String getReviewResult() { return reviewResult; }
        public void setReviewResult(String reviewResult) { this.reviewResult = reviewResult; }
        
        public Long getReviewerId() { return reviewerId; }
        public void setReviewerId(Long reviewerId) { this.reviewerId = reviewerId; }
        
        public String getReviewerName() { return reviewerName; }
        public void setReviewerName(String reviewerName) { this.reviewerName = reviewerName; }
        
        public String getComment() { return comment; }
        public void setComment(String comment) { this.comment = comment; }
        
        public String getRejectReasonCode() { return rejectReasonCode; }
        public void setRejectReasonCode(String rejectReasonCode) { this.rejectReasonCode = rejectReasonCode; }
        
        public Integer getChannelMask() { return channelMask; }
        public void setChannelMask(Integer channelMask) { this.channelMask = channelMask; }
    }

    /**
     * 批量审核请求
     */
    public static class BatchReviewRequest {
        @NotNull(message = "申请单号列表不能为空")
        private List<String> applyNos;
        
        @NotBlank(message = "审核结果不能为空")
        private String reviewResult;
        
        @NotNull(message = "审核人ID不能为空")
        private Long reviewerId;
        
        @NotBlank(message = "审核人姓名不能为空")
        private String reviewerName;
        
        private String comment;
        private String rejectReasonCode;
        private Integer channelMask;
        
        // Getters and Setters
        public List<String> getApplyNos() { return applyNos; }
        public void setApplyNos(List<String> applyNos) { this.applyNos = applyNos; }
        
        public String getReviewResult() { return reviewResult; }
        public void setReviewResult(String reviewResult) { this.reviewResult = reviewResult; }
        
        public Long getReviewerId() { return reviewerId; }
        public void setReviewerId(Long reviewerId) { this.reviewerId = reviewerId; }
        
        public String getReviewerName() { return reviewerName; }
        public void setReviewerName(String reviewerName) { this.reviewerName = reviewerName; }
        
        public String getComment() { return comment; }
        public void setComment(String comment) { this.comment = comment; }
        
        public String getRejectReasonCode() { return rejectReasonCode; }
        public void setRejectReasonCode(String rejectReasonCode) { this.rejectReasonCode = rejectReasonCode; }
        
        public Integer getChannelMask() { return channelMask; }
        public void setChannelMask(Integer channelMask) { this.channelMask = channelMask; }
    }

    /**
     * 批量审核结果
     */
    public static class BatchReviewResult {
        private int successCount;
        private int failureCount;
        private List<String> successApplyNos;
        private List<FailureItem> failures;
        
        public static class FailureItem {
            private String applyNo;
            private String reason;
            
            public FailureItem() {}
            
            public FailureItem(String applyNo, String reason) {
                this.applyNo = applyNo;
                this.reason = reason;
            }
            
            public String getApplyNo() { return applyNo; }
            public void setApplyNo(String applyNo) { this.applyNo = applyNo; }
            
            public String getReason() { return reason; }
            public void setReason(String reason) { this.reason = reason; }
        }
        
        // Getters and Setters
        public int getSuccessCount() { return successCount; }
        public void setSuccessCount(int successCount) { this.successCount = successCount; }
        
        public int getFailureCount() { return failureCount; }
        public void setFailureCount(int failureCount) { this.failureCount = failureCount; }
        
        public List<String> getSuccessApplyNos() { return successApplyNos; }
        public void setSuccessApplyNos(List<String> successApplyNos) { this.successApplyNos = successApplyNos; }
        
        public List<FailureItem> getFailures() { return failures; }
        public void setFailures(List<FailureItem> failures) { this.failures = failures; }
    }

    /**
     * 修改资料请求
     */
    public static class UpdateInfoRequest {
        @NotBlank(message = "申请单号不能为空")
        private String applyNo;

        private String merchantName;
        private String shortName;
        private String mcc;
        private String province;
        private String city;
        private String district;
        private String address;

        @NotBlank(message = "修改原因不能为空")
        private String editReason;

        // Getters and Setters
        public String getApplyNo() { return applyNo; }
        public void setApplyNo(String applyNo) { this.applyNo = applyNo; }

        public String getMerchantName() { return merchantName; }
        public void setMerchantName(String merchantName) { this.merchantName = merchantName; }

        public String getShortName() { return shortName; }
        public void setShortName(String shortName) { this.shortName = shortName; }

        public String getMcc() { return mcc; }
        public void setMcc(String mcc) { this.mcc = mcc; }

        public String getProvince() { return province; }
        public void setProvince(String province) { this.province = province; }

        public String getCity() { return city; }
        public void setCity(String city) { this.city = city; }

        public String getDistrict() { return district; }
        public void setDistrict(String district) { this.district = district; }

        public String getAddress() { return address; }
        public void setAddress(String address) { this.address = address; }

        public String getEditReason() { return editReason; }
        public void setEditReason(String editReason) { this.editReason = editReason; }
    }
}