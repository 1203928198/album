package com.example.ht.storage.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 云空间用量轻量视图：只含首页 / 个人中心展示配额所需的字段。
 *
 * 数据取自 {@code user.used_storage_bytes} 冗余字段（写入与删除时增量维护），
 * 不扫 {@code sys_doc}，因此恒定毫秒级返回，适合高频调用；
 * 需要图片 / 视频分项、可清理空间等明细时仍走 {@code /storage/overview}。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StorageUsageDTO {

    /** 已用空间(字节) */
    private Long usedBytes;

    /** 总空间(字节) */
    private Long totalBytes;

    /** 使用率(%) */
    private Double usagePercent;

    /** 已用空间显示(如 "403.70GB") */
    private String usedDisplay;

    /** 总空间显示(如 "206GB") */
    private String totalDisplay;
}
