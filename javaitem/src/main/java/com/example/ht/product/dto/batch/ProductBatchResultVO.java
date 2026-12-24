package com.example.ht.product.dto.batch;

import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 商品批量操作统一返回结构（商家端）
 *
 * <p>兼容既有批量接口的 successCount/failedCount/failedIds 字段，
 * 同时按 50.1-7 需求补充 successIds 与 failReasons（逐商品失败原因）用于操作拦截提示。</p>
 *
 * @author ht
 * @since 2026-09-04
 */
@Data
public class ProductBatchResultVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 请求商品总数（去重后） */
    private Integer totalCount;

    /** 成功商品数 */
    private Integer successCount;

    /** 失败商品数 */
    private Integer failedCount;

    /** 成功商品ID列表 */
    private List<Long> successIds = new ArrayList<>();

    /** 失败商品ID列表 */
    private List<Long> failedIds = new ArrayList<>();

    /** 失败原因明细（productId + reason），与 failedIds 一一对应 */
    private List<FailReason> failReasons = new ArrayList<>();

    /**
     * 单项失败原因
     */
    @Data
    public static class FailReason implements Serializable {
        private static final long serialVersionUID = 1L;

        /** 商品ID */
        private Long productId;

        /** 可读失败原因（用于前端拦截提示） */
        private String reason;

        public static FailReason of(Long productId, String reason) {
            FailReason item = new FailReason();
            item.setProductId(productId);
            item.setReason(reason);
            return item;
        }
    }

    public void addSuccess(Long productId) {
        if (productId == null) {
            return;
        }
        this.successIds.add(productId);
    }

    public void addFail(Long productId, String reason) {
        if (productId == null) {
            return;
        }
        this.failedIds.add(productId);
        this.failReasons.add(FailReason.of(productId, reason));
    }

    public ProductBatchResultVO finish() {
        this.successCount = this.successIds == null ? 0 : this.successIds.size();
        this.failedCount = this.failedIds == null ? 0 : this.failedIds.size();
        this.totalCount = this.successCount + this.failedCount;
        return this;
    }
}
