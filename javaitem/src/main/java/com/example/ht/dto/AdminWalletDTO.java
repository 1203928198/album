package com.example.ht.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.Min;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 管理后台钱包相关DTO集合
 * 
 * @author ht
 * @since 2024-01-01
 */
public class AdminWalletDTO {

    /**
     * 管理后台钱包账户DTO
     */
    @Data
    @Schema(name = "AdminWalletAccountDTO", description = "管理后台钱包账户DTO")
    public static class AdminWalletAccountDTO {
        @Schema(description = "账户ID")
        private Long id;

        @Schema(description = "用户ID")
        private Long userId;

        @Schema(description = "用户昵称")
        private String userNickname;

        @Schema(description = "用户手机号")
        private String userPhone;

        @Schema(description = "账户类型：1-自营账户，2-佣金账户")
        private Integer accountType;

        @Schema(description = "账户类型文本")
        private String accountTypeText;

        @Schema(description = "账户余额")
        private BigDecimal balance;

        @Schema(description = "待结算金额")
        private BigDecimal pendingAmount;

        @Schema(description = "冻结金额")
        private BigDecimal frozenAmount;

        @Schema(description = "累计收入")
        private BigDecimal totalIncome;

        @Schema(description = "累计支出")
        private BigDecimal totalExpense;

        @Schema(description = "账户状态：1-正常，0-冻结")
        private Integer status;

        @Schema(description = "账户状态文本")
        private String statusText;

        @Schema(description = "创建时间")
        private String createTime;

        @Schema(description = "更新时间")
        private String updateTime;

        @Schema(description = "最后交易时间")
        private String lastTransactionTime;
    }

    /**
     * 管理后台钱包账户查询DTO
     */
    @Data
    @Schema(name = "AdminWalletAccountQueryDTO", description = "管理后台钱包账户查询DTO")
    public static class AdminWalletAccountQueryDTO {
        @Schema(description = "页码")
        private Integer page = 1;

        @Schema(description = "每页大小")
        private Integer size = 20;

        @Schema(description = "关键词搜索（用户昵称/手机号）")
        private String keyword;

        @Schema(description = "账户类型：1-自营账户，2-佣金账户")
        private Integer accountType;

        @Schema(description = "账户状态：1-正常，0-冻结")
        private Integer status;

        @Schema(description = "最小余额")
        private BigDecimal minBalance;

        @Schema(description = "最大余额")
        private BigDecimal maxBalance;

        @Schema(description = "开始时间")
        private String startTime;

        @Schema(description = "结束时间")
        private String endTime;

        @Schema(description = "排序字段：balance,totalIncome,createTime")
        private String sortBy = "createTime";

        @Schema(description = "排序方向：asc,desc")
        private String sortOrder = "desc";
    }

    /**
     * 管理后台交易记录DTO
     */
    @Data
    @Schema(name = "AdminTransactionRecordDTO", description = "管理后台交易记录DTO")
    public static class AdminTransactionRecordDTO {
        @Schema(description = "记录ID")
        private Long id;

        @Schema(description = "用户ID")
        private Long userId;

        @Schema(description = "用户昵称")
        private String userNickname;

        @Schema(description = "用户手机号")
        private String userPhone;

        @Schema(description = "账户类型")
        private Integer accountType;

        @Schema(description = "账户类型文本")
        private String accountTypeText;

        @Schema(description = "交易类型")
        private Integer transactionType;

        @Schema(description = "交易类型文本")
        private String transactionTypeText;

        @Schema(description = "业务类型")
        private Integer businessType;

        @Schema(description = "业务类型文本")
        private String businessTypeText;

        @Schema(description = "交易金额")
        private BigDecimal amount;

        @Schema(description = "交易前余额")
        private BigDecimal beforeBalance;

        @Schema(description = "交易后余额")
        private BigDecimal afterBalance;

        @Schema(description = "关联订单号")
        private String orderNo;

        @Schema(description = "交易描述")
        private String description;

        @Schema(description = "创建时间")
        private String createTime;

        @Schema(description = "风险等级：LOW,MEDIUM,HIGH")
        private String riskLevel;

        @Schema(description = "是否异常")
        private Boolean abnormal;
    }

    /**
     * 管理后台交易记录查询DTO
     */
    @Data
    @Schema(name = "AdminTransactionRecordQueryDTO", description = "管理后台交易记录查询DTO")
    public static class AdminTransactionRecordQueryDTO {
        @Schema(description = "页码")
        private Integer page = 1;

        @Schema(description = "每页大小")
        private Integer size = 20;

        @Schema(description = "关键词搜索（用户昵称/手机号/订单号）")
        private String keyword;

        @Schema(description = "用户ID")
        private Long userId;

        @Schema(description = "账户类型")
        private Integer accountType;

        @Schema(description = "交易类型")
        private Integer transactionType;

        @Schema(description = "业务类型")
        private Integer businessType;

        @Schema(description = "最小金额")
        private BigDecimal minAmount;

        @Schema(description = "最大金额")
        private BigDecimal maxAmount;

        @Schema(description = "开始时间")
        private String startTime;

        @Schema(description = "结束时间")
        private String endTime;

        @Schema(description = "风险等级")
        private String riskLevel;

        @Schema(description = "是否只查询异常记录")
        private Boolean abnormalOnly;

        @Schema(description = "排序字段")
        private String sortBy = "createTime";

        @Schema(description = "排序方向")
        private String sortOrder = "desc";
    }

    /**
     * 管理后台提现记录DTO
     */
    @Data
    @Schema(name = "AdminWithdrawRecordDTO", description = "管理后台提现记录DTO")
    public static class AdminWithdrawRecordDTO {
        @Schema(description = "提现记录ID")
        private Long id;

        @Schema(description = "提现单号")
        private String withdrawNo;

        @Schema(description = "用户ID")
        private Long userId;

        @Schema(description = "用户昵称")
        private String userNickname;

        @Schema(description = "用户手机号")
        private String userPhone;

        @Schema(description = "账户类型")
        private Integer accountType;

        @Schema(description = "账户类型文本")
        private String accountTypeText;

        @Schema(description = "提现金额")
        private BigDecimal amount;

        @Schema(description = "手续费")
        private BigDecimal fee;

        @Schema(description = "实际到账金额")
        private BigDecimal actualAmount;

        @Schema(description = "银行卡信息")
        private String bankCardInfo;

        @Schema(description = "提现状态")
        private String status;

        @Schema(description = "提现状态文本")
        private String statusText;

        @Schema(description = "审核人ID")
        private Long reviewerId;

        @Schema(description = "审核人")
        private String reviewerName;

        @Schema(description = "审核时间")
        private String reviewTime;

        @Schema(description = "审核备注")
        private String reviewRemark;

        @Schema(description = "拒绝原因")
        private String rejectReason;

        @Schema(description = "申请时间")
        private String createTime;

        @Schema(description = "完成时间")
        private String completeTime;

        @Schema(description = "风险等级")
        private String riskLevel;
    }

    /**
     * 管理后台提现记录查询DTO
     */
    @Data
    @Schema(name = "AdminWithdrawRecordQueryDTO", description = "管理后台提现记录查询DTO")
    public static class AdminWithdrawRecordQueryDTO {
        @Schema(description = "页码")
        private Integer page = 1;

        @Schema(description = "每页大小")
        private Integer size = 20;

        @Schema(description = "关键词搜索（用户昵称/手机号/提现单号）")
        private String keyword;

        @Schema(description = "用户ID")
        private Long userId;

        @Schema(description = "账户类型")
        private Integer accountType;

        @Schema(description = "提现状态")
        private String status;

        @Schema(description = "最小金额")
        private BigDecimal minAmount;

        @Schema(description = "最大金额")
        private BigDecimal maxAmount;

        @Schema(description = "开始时间")
        private String startTime;

        @Schema(description = "结束时间")
        private String endTime;

        @Schema(description = "风险等级")
        private String riskLevel;

        @Schema(description = "审核人ID")
        private Long reviewerId;

        @Schema(description = "排序字段")
        private String sortBy = "createTime";

        @Schema(description = "排序方向")
        private String sortOrder = "desc";
    }

    /**
     * 管理后台提现审核DTO
     */
    @Data
    @Schema(name = "AdminWithdrawReviewDTO", description = "管理后台提现审核DTO")
    public static class AdminWithdrawReviewDTO {
        @NotBlank
        @Schema(description = "审核结果：APPROVED-通过，REJECTED-拒绝")
        private String reviewResult;

        @Schema(description = "审核备注")
        private String reviewRemark;

        @Schema(description = "拒绝原因（审核拒绝时必填）")
        private String rejectReason;

        @Schema(description = "审核人ID")
        private Long reviewerId;
    }

    /**
     * 管理后台批量提现审核DTO
     */
    @Data
    @Schema(name = "AdminWithdrawBatchReviewDTO", description = "管理后台批量提现审核DTO")
    public static class AdminWithdrawBatchReviewDTO {
        @NotNull
        @Schema(description = "提现记录ID列表")
        private List<Long> withdrawIds;

        @NotBlank
        @Schema(description = "审核结果：APPROVED-通过，REJECTED-拒绝")
        private String reviewResult;

        @Schema(description = "审核备注")
        private String reviewRemark;

        @Schema(description = "拒绝原因（审核拒绝时必填）")
        private String rejectReason;

        @Schema(description = "审核人ID")
        private Long reviewerId;
    }

    /**
     * 管理后台银行卡DTO
     */
    @Data
    @Schema(name = "AdminBankCardDTO", description = "管理后台银行卡DTO")
    public static class AdminBankCardDTO {
        @Schema(description = "银行卡ID")
        private Long id;

        @Schema(description = "用户ID")
        private Long userId;

        @Schema(description = "用户昵称")
        private String userNickname;

        @Schema(description = "用户手机号")
        private String userPhone;

        @Schema(description = "银行名称")
        private String bankName;

        @Schema(description = "银行卡号（脱敏）")
        private String cardNumber;

        @Schema(description = "持卡人姓名")
        private String holderName;

        @Schema(description = "是否默认卡")
        private Integer isDefault;

        @Schema(description = "卡片状态")
        private Integer status;

        @Schema(description = "卡片状态文本")
        private String statusText;

        @Schema(description = "创建时间")
        private String createTime;

        @Schema(description = "最后使用时间")
        private String lastUsedTime;

        @Schema(description = "提现次数")
        private Integer withdrawCount;

        @Schema(description = "提现金额")
        private BigDecimal withdrawAmount;
    }

    /**
     * 管理后台银行卡查询DTO
     */
    @Data
    @Schema(name = "AdminBankCardQueryDTO", description = "管理后台银行卡查询DTO")
    public static class AdminBankCardQueryDTO {
        @Schema(description = "页码")
        private Integer page = 1;

        @Schema(description = "每页大小")
        private Integer size = 20;

        @Schema(description = "关键词搜索（用户昵称/手机号/持卡人姓名）")
        private String keyword;

        @Schema(description = "用户ID")
        private Long userId;

        @Schema(description = "银行名称")
        private String bankName;

        @Schema(description = "卡片状态")
        private Integer status;

        @Schema(description = "是否默认卡")
        private Integer isDefault;

        @Schema(description = "开始时间")
        private String startTime;

        @Schema(description = "结束时间")
        private String endTime;

        @Schema(description = "排序字段")
        private String sortBy = "createTime";

        @Schema(description = "排序方向")
        private String sortOrder = "desc";
    }

    /**
     * 管理后台银行卡更新DTO
     */
    @Data
    @Schema(name = "AdminBankCardUpdateDTO", description = "管理后台银行卡更新DTO")
    public static class AdminBankCardUpdateDTO {
        @NotNull
        @Schema(description = "卡片状态：1-正常，0-冻结")
        private Integer status;

        @Schema(description = "操作原因")
        private String reason;

        @Schema(description = "操作人ID")
        private Long operatorId;
    }

    /**
     * 管理后台钱包余额调整DTO
     */
    @Data
    @Schema(name = "AdminWalletAdjustDTO", description = "管理后台钱包余额调整DTO")
    public static class AdminWalletAdjustDTO {
        @NotNull
        @Schema(description = "账户ID")
        private Long accountId;

        @NotNull
        @Schema(description = "调整类型：INCREASE-增加，DECREASE-减少")
        private String adjustType;

        @NotNull
        @Min(value = 1, message = "调整金额必须大于0")
        @Schema(description = "调整金额（分）")
        private Long adjustAmountCent;

        @NotBlank
        @Schema(description = "调整原因")
        private String reason;

        @Schema(description = "操作人ID")
        private Long operatorId;

        @Schema(description = "备注")
        private String remark;
    }

    /**
     * 管理后台钱包冻结DTO
     */
    @Data
    @Schema(name = "AdminWalletFreezeDTO", description = "管理后台钱包冻结DTO")
    public static class AdminWalletFreezeDTO {
        @NotNull
        @Schema(description = "操作类型：FREEZE-冻结，UNFREEZE-解冻")
        private String operation;

        @NotBlank
        @Schema(description = "操作原因")
        private String reason;

        @Schema(description = "操作人ID")
        private Long operatorId;

        @Schema(description = "备注")
        private String remark;
    }

    /**
     * 管理后台财务报表查询DTO
     */
    @Data
    @Schema(name = "AdminFinancialReportQueryDTO", description = "管理后台财务报表查询DTO")
    public static class AdminFinancialReportQueryDTO {
        @Schema(description = "报表类型：DAILY-日报，WEEKLY-周报，MONTHLY-月报")
        private String reportType = "DAILY";

        @Schema(description = "开始时间")
        private String startTime;

        @Schema(description = "结束时间")
        private String endTime;

        @Schema(description = "账户类型")
        private Integer accountType;

        @Schema(description = "业务类型")
        private Integer businessType;

        @Schema(description = "是否包含详细数据")
        private Boolean includeDetails = false;
    }

    /**
     * 管理后台财务报表DTO
     */
    @Data
    @Schema(name = "AdminFinancialReportDTO", description = "管理后台财务报表DTO")
    public static class AdminFinancialReportDTO {
        @Schema(description = "报表类型")
        private String reportType;

        @Schema(description = "统计期间")
        private String period;

        @Schema(description = "总收入")
        private BigDecimal totalIncome;

        @Schema(description = "总支出")
        private BigDecimal totalExpense;

        @Schema(description = "净流入")
        private BigDecimal netInflow;

        @Schema(description = "提现总额")
        private BigDecimal totalWithdraw;

        @Schema(description = "手续费收入")
        private BigDecimal feeIncome;

        @Schema(description = "交易笔数")
        private Long transactionCount;

        @Schema(description = "活跃用户数")
        private Long activeUserCount;

        @Schema(description = "详细数据")
        private List<Map<String, Object>> detailData;

        @Schema(description = "趋势数据")
        private Map<String, Object> trendData;
    }

    /**
     * 管理后台异常交易DTO
     */
    @Data
    @Schema(name = "AdminAbnormalTransactionDTO", description = "管理后台异常交易DTO")
    public static class AdminAbnormalTransactionDTO {
        @Schema(description = "交易ID")
        private Long transactionId;

        @Schema(description = "用户ID")
        private Long userId;

        @Schema(description = "用户昵称")
        private String userNickname;

        @Schema(description = "异常类型")
        private String abnormalType;

        @Schema(description = "异常类型文本")
        private String abnormalTypeText;

        @Schema(description = "风险等级")
        private String riskLevel;

        @Schema(description = "交易金额")
        private BigDecimal amount;

        @Schema(description = "异常原因")
        private String abnormalReason;

        @Schema(description = "处理状态：PENDING-待处理，PROCESSED-已处理，IGNORED-已忽略")
        private String handleStatus;

        @Schema(description = "处理结果")
        private String handleResult;

        @Schema(description = "处理人")
        private String handlerName;

        @Schema(description = "处理时间")
        private String handleTime;

        @Schema(description = "发现时间")
        private String createTime;
    }

    /**
     * 管理后台异常交易查询DTO
     */
    @Data
    @Schema(name = "AdminAbnormalTransactionQueryDTO", description = "管理后台异常交易查询DTO")
    public static class AdminAbnormalTransactionQueryDTO {
        @Schema(description = "页码")
        private Integer page = 1;

        @Schema(description = "每页大小")
        private Integer size = 20;

        @Schema(description = "关键词搜索")
        private String keyword;

        @Schema(description = "用户ID")
        private Long userId;

        @Schema(description = "异常类型")
        private String abnormalType;

        @Schema(description = "风险等级")
        private String riskLevel;

        @Schema(description = "处理状态")
        private String handleStatus;

        @Schema(description = "开始时间")
        private String startTime;

        @Schema(description = "结束时间")
        private String endTime;

        @Schema(description = "排序字段")
        private String sortBy = "createTime";

        @Schema(description = "排序方向")
        private String sortOrder = "desc";
    }

    /**
     * 管理后台异常交易处理DTO
     */
    @Data
    @Schema(name = "AdminAbnormalTransactionHandleDTO", description = "管理后台异常交易处理DTO")
    public static class AdminAbnormalTransactionHandleDTO {
        @NotBlank
        @Schema(description = "处理结果：NORMAL-标记正常，FREEZE-冻结账户，RESTRICT-限制交易")
        private String handleResult;

        @Schema(description = "处理备注")
        private String handleRemark;

        @Schema(description = "处理人ID")
        private Long handlerId;
    }

    /**
     * 管理后台财务数据导出DTO
     */
    @Data
    @Schema(name = "AdminFinancialExportDTO", description = "管理后台财务数据导出DTO")
    public static class AdminFinancialExportDTO {
        @NotBlank
        @Schema(description = "导出类型：TRANSACTION-交易记录，WITHDRAW-提现记录，WALLET-钱包账户")
        private String exportType;

        @Schema(description = "开始时间")
        private String startTime;

        @Schema(description = "结束时间")
        private String endTime;

        @Schema(description = "导出格式：EXCEL,CSV")
        private String format = "EXCEL";

        @Schema(description = "过滤条件")
        private Map<String, Object> filters;

        @Schema(description = "导出人ID")
        private Long exporterId;
    }
}