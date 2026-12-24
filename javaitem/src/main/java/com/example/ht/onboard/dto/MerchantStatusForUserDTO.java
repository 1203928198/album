package com.example.ht.onboard.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;
import java.util.Map;

@Data
@Schema(name = "MerchantStatusForUserDTO", description = "用户端商户状态")
public class MerchantStatusForUserDTO {

    @Schema(description = "申请单号")
    private String applyNo;

    @Schema(description = "商户类型：ENTERPRISE/INDIVIDUAL/PERSONAL")
    private String merchantType;

    @Schema(description = "商户名称")
    private String merchantName;

    // === 整体状态 ===
    @Schema(description = "整体状态码")
    private String overallStatus;

    @Schema(description = "整体状态文案")
    private String overallStatusText;

    @Schema(description = "卡片状态文案")
    private String statusBadgeText;

    @Schema(description = "状态颜色：green/blue/orange/red/gray")
    private String overallStatusColor;

    @Schema(description = "操作提示")
    private String actionTip;

    @Schema(description = "是否可操作（如开通业务）")
    private Boolean canOperate;

    @Schema(description = "是否允许手动重试微信商户绑定")
    private Boolean canRetryWxConfig;

    // === 步骤进度 ===
    @Schema(description = "进度步骤列表")
    private List<StepInfo> steps;

    // === 进件状态 ===
    @Schema(description = "进件状态：SUBMITTED/PENDING/APPROVED/REJECTED/SUPPLEMENTING/FROZEN")
    private String onboardStatus;

    @Schema(description = "进件状态文案")
    private String onboardStatusText;

    @Schema(description = "拒绝原因")
    private String rejectReason;

    // === 业务开通状态 ===
    @Schema(description = "业务开通状态：PENDING/PROCESSING/AUDITING/SUCCESS/FAILED")
    private String busiOpenStatus;

    @Schema(description = "业务开通状态文案")
    private String busiOpenStatusText;

    @Schema(description = "业务开通失败原因")
    private String busiOpenError;

    // === 协议签署 ===
    @Schema(description = "协议签署状态：Y/N/P")
    private String agreementStatus;

    @Schema(description = "协议签署状态文案")
    private String agreementStatusText;

    // === 各渠道状态 ===
    @Schema(description = "微信渠道状态")
    private ChannelStatusInfo wxChannel;

    @Schema(description = "支付宝渠道状态")
    private ChannelStatusInfo aliChannel;

    @Schema(description = "银联二维码渠道状态")
    private ChannelStatusInfo unionChannel;

    @Schema(description = "银行卡渠道状态")
    private ChannelStatusInfo bankChannel;

    // === 汇付信息 ===
    @Schema(description = "汇付客户ID")
    private String huifuId;

    @Schema(description = "汇付商户状态")
    private String merStat;

    @Schema(description = "更新时间")
    private String updateTime;

    /**
     * 步骤信息
     */
    @Data
    public static class StepInfo {
        @Schema(description = "步骤序号")
        private Integer index;

        @Schema(description = "步骤名称")
        private String name;

        @Schema(description = "步骤状态：pending/processing/completed/failed")
        private String status;

        public StepInfo() {}

        public StepInfo(Integer index, String name, String status) {
            this.index = index;
            this.name = name;
            this.status = status;
        }
    }

    /**
     * 渠道状态信息
     */
    @Data
    public static class ChannelStatusInfo {
        @Schema(description = "渠道编码：WX/ALI/UNION/BANK")
        private String code;

        @Schema(description = "渠道名称")
        private String name;

        @Schema(description = "开通状态：Y/R/N/P/null")
        private String status;

        @Schema(description = "状态文案：已开通/待实名认证/开通失败/开通中/未申请")
        private String statusText;

        @Schema(description = "状态颜色")
        private String statusColor;

        @Schema(description = "子商户号")
        private String subMerId;

        // === 微信实名认证相关（仅WX渠道有效）===
        @Schema(description = "实名认证状态码")
        private String realnameStatus;

        @Schema(description = "实名认证状态文案")
        private String realnameStatusText;

        @Schema(description = "实名认证操作提示")
        private String realnameActionTip;

        @Schema(description = "实名认证二维码URL（需要扫码时返回）")
        private String realnameQrcodeUrl;

        @Schema(description = "实名认证展示阶段")
        private String realnameDisplayStage;

        @Schema(description = "实名认证展示文案")
        private String realnameDisplayText;

        @Schema(description = "实名认证展示提示")
        private String realnameDisplayActionTip;

        @Schema(description = "实名认证二维码内容摘要")
        private String realnameQrcodeHash;

        @Schema(description = "是否需要扫码操作")
        private Boolean needScanQrcode;

        @Schema(description = "实名认证相关图片（失败时返回原有图片用于回显）")
        private Map<String, String> realnameImages;

        public ChannelStatusInfo() {}

        public ChannelStatusInfo(String code, String name, String status, String subMerId) {
            this.code = code;
            this.name = name;
            this.status = status;
            this.subMerId = subMerId;
            this.statusText = convertStatusText(status);
            this.statusColor = convertStatusColor(status);
        }

        private String convertStatusText(String status) {
            if (status == null) return "未申请";
            switch (status) {
                case "Y": return "已开通";
                case "R": return "待实名认证";
                case "N": return "开通失败";
                case "P": return "开通中";
                default: return "未知";
            }
        }

        private String convertStatusColor(String status) {
            if (status == null) return "gray";
            switch (status) {
                case "Y": return "green";
                case "R": return "orange";
                case "N": return "red";
                case "P": return "blue";
                default: return "gray";
            }
        }
    }
}
