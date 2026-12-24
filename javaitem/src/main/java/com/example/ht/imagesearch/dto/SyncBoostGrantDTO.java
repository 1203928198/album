package com.example.ht.imagesearch.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 同步加速 DTO（用户端“我的加速”当前生效中权益展示）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SyncBoostGrantDTO {

    /** 开通记录ID（sync_boost_grant.id） */
    private Long id;

    /** 用户ID */
    private Long userId;

    /** 套餐ID */
    private Long packageId;

    /** 套餐名称 */
    private String packageName;

    /** 加速级别 1普通 2优先 3极速 */
    private Integer level;

    /** 加速级别展示文本 */
    private String levelText;

    /** 到期时间 */
    private LocalDateTime expireTime;

    /** 剩余天数 */
    private Long remainingDays;

    /** 来源（注意：自助购买当前复用管理端 grant 逻辑，新开通记录 source 亦为 admin） */
    private String source;
}
