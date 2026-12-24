package com.example.ht.commission.dto;

import lombok.Data;

@Data
public class CommissionDetailQueryDTO {
    private Integer page = 1;
    private Integer pageSize = 20;
    private Integer status;        // 0-待结算 1-已结算 2-已扣除
    private Integer settleType;    // 1-会员返现 2-交易佣金
    private String startTime;
    private String endTime;
}
