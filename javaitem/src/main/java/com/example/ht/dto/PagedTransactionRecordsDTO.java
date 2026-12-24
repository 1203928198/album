package com.example.ht.dto;

import lombok.Data;

import java.util.List;

/**
 * 分页结果DTO
 * 
 * @author ht
 * @since 2024-01-01
 */
@Data
public class PagedTransactionRecordsDTO {

    /**
     * 交易记录列表
     */
    private List<TransactionRecordDTO> records;

    /**
     * 总记录数
     */
    private Long total;

    /**
     * 当前页码
     */
    private Integer page;

    /**
     * 每页大小
     */
    private Integer size;

    /**
     * 总页数
     */
    private Integer totalPages;

    /**
     * 是否有下一页
     */
    private Boolean hasNext;

    /**
     * 是否有上一页
     */
    private Boolean hasPrevious;

    /**
     * 统计信息（可选）
     */
    private TransactionStatisticsDTO statistics;

    public PagedTransactionRecordsDTO() {}

    public PagedTransactionRecordsDTO(List<TransactionRecordDTO> records, Long total, Integer page, Integer size) {
        this.records = records;
        this.total = total;
        this.page = page;
        this.size = size;
        this.totalPages = (int) Math.ceil((double) total / size);
        this.hasNext = page < totalPages;
        this.hasPrevious = page > 1;
    }
}