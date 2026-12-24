package com.example.ht.storage.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 重复图片检测候选行（只含查重必需字段，避免连表）。
 *
 * <p>重复检测原先在 SQL 里用相关子查询做两两比对（{@code BIT_COUNT(a.phash ^ b.phash)}），
 * 文件数 n 时是 n² 次比较，且进入页面要跑两遍（列表 + 总数），实测 1000+ 文件即卡住数秒。
 * 现在改为一次性取出本用户所有带哈希的图片，在 Java 内完成分组（毫秒级），
 * 再按页取明细，因此需要一个轻量投影。</p>
 */
@Data
public class DuplicateCandidateDTO {

    /** sys_doc.id */
    private Long docId;

    /** 感知哈希（64bit，可为空） */
    private Long phash;

    /** 内容哈希（完全相同判重用，可为空） */
    private String sha256;

    /** 文件大小（字节） */
    private Long sizeBytes;

    /** 创建时间（组内排序用） */
    private LocalDateTime createTime;
}
