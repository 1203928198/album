package com.example.ht.dto;

import lombok.Data;

import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;
import java.util.List;

/**
 * 批量商品操作请求DTO
 * 
 * @author ht
 * @since 2024-01-01
 */
@Data
public class BatchProductOperationDTO {

    /**
     * 商品ID列表
     */
    @NotEmpty(message = "商品ID列表不能为空")
    @Size(max = 100, message = "批量操作最多支持100个商品")
    private List<Long> productIds;

    /**
     * 操作类型：1-批量上架，2-批量下架，3-批量删除
     */
    @NotNull(message = "操作类型不能为空")
    private Integer operationType;

    /**
     * 操作原因
     */
    @Size(max = 500, message = "操作原因不能超过500字符")
    private String reason;

    /**
     * 幂等性标识
     */
    private String idempotentKey;

    /**
     * 操作人ID（系统自动填充）
     */
    private Long operatorId;

    /**
     * 是否强制操作（忽略状态校验）
     */
    private Boolean forceOperation = false;
}