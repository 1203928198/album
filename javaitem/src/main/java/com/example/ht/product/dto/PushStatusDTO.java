package com.example.ht.product.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class PushStatusDTO {
    private Boolean hasPushedToday;   // 今日是否已推送
    private Integer pushCount;        // 今日已推送次数/商品数
    private Integer remainingCount;   // 剩余可推送次数
    private Boolean canPushToday;     // 今日是否还能推送
    private Integer maxPushCount = 10; // 最大推送数量（默认10）

    // 可选的推送历史信息
    private LocalDateTime lastPushTime; // 上次推送时间
    private Integer todayPushLimit = 1; // 今日推送次数限制（默认1次）
}