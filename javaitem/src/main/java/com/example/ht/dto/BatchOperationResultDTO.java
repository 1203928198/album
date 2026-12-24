package com.example.ht.dto;

import lombok.Data;

import java.util.List;

/**
 * 批量操作结果DTO
 * 
 * @author ht
 * @since 2024-01-01
 */
@Data
public class BatchOperationResultDTO {

    /**
     * 总计数量
     */
    private Integer totalCount;

    /**
     * 成功数量
     */
    private Integer successCount;

    /**
     * 失败数量
     */
    private Integer failureCount;

    /**
     * 跳过数量
     */
    private Integer skippedCount;

    /**
     * 成功的商品ID列表
     */
    private List<Long> successProductIds;

    /**
     * 失败的商品详情
     */
    private List<FailureDetail> failureDetails;

    /**
     * 兼容方法：设置失败详情列表
     */
    public void setFailures(List<FailureDetail> failures) {
        this.failureDetails = failures;
    }

    /**
     * 兼容方法：获取失败详情列表
     */
    public List<FailureDetail> getFailures() {
        return this.failureDetails;
    }

    /**
     * 操作是否完全成功
     */
    private Boolean allSuccess;

    /**
     * 操作批次号
     */
    private String batchNumber;

    /**
     * 处理耗时（毫秒）
     */
    private Long processingTime;

    /**
     * 失败详情（支持商品操作和订单操作）
     */
    @Data
    public static class FailureDetail {
        /**
         * 商品ID（商品操作时使用）
         */
        private Long productId;

        /**
         * 商品名称
         */
        private String productName;

        /**
         * 订单ID（订单操作时使用）
         */
        private Long orderId;

        /**
         * 订单号（订单操作时使用）
         */
        private String orderNo;

        /**
         * 失败原因
         */
        private String failureReason;

        /**
         * 失败原因（兼容别名）
         */
        public void setReason(String reason) {
            this.failureReason = reason;
        }

        public String getReason() {
            return this.failureReason;
        }

        /**
         * 错误码
         */
        private String errorCode;

        public FailureDetail() {}

        public FailureDetail(Long productId, String productName, String failureReason, String errorCode) {
            this.productId = productId;
            this.productName = productName;
            this.failureReason = failureReason;
            this.errorCode = errorCode;
        }
    }
}