package com.example.ht.storage.util;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * 云空间文件字节估算：真实 size_bytes 优先，缺失时按素材类型取实测中位数。
 *
 * 判定规则和估值常量必须与 {@code StorageMapper.xml} 中的
 * {@code docIsImage} / {@code docIsVideo} 两段 {@code <sql>} 严格一致。
 * SQL 侧负责「全量聚合」，本类负责「增量记账」，两边口径必须相同，
 * 否则概览数字与增量累加的 {@code user.used_storage_bytes} 会互相漂移。
 * 修改任意一侧务必同步另一侧。
 *
 * 外链（搬家 / 一键转发）记录写入时 {@code size_bytes} 为 NULL、{@code ext} 为 NULL，
 * {@code mime_type} 只存裸扩展名（jpg / mp4），因此判定必须同时认裸值。
 */
public final class DocSizeEstimator {

    /** 图片缺失字节估算值：实测中位 30.49KB，取 30KB */
    public static final long IMAGE_BYTES = 30720L;

    /** 视频缺失字节估算值：实测中位 2.38MB，取 2.4MB */
    public static final long VIDEO_BYTES = 2516582L;

    private static final Set<String> IMAGE_EXTS = unmodifiable(
            "jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif",
            "avif", "svg", "ico", "tiff", "tif");

    private static final Set<String> VIDEO_EXTS = unmodifiable(
            "mp4", "mov", "avi", "mkv", "flv", "wmv", "m4v", "webm",
            "3gp", "mpeg", "mpg", "rmvb");

    private DocSizeEstimator() {
    }

    /**
     * 计算单个文件应计入云空间的字节数。
     *
     * @param mimeType  文件类型，可能是标准 MIME（image/jpeg）或裸扩展名（jpg）
     * @param ext       扩展名（不带点），外链场景为 null
     * @param sizeBytes 真实字节数，外链场景为 null
     * @return 应计入的字节数：有真实值用真实值，否则按类型估算，未知类型计 0
     */
    public static long estimate(String mimeType, String ext, Long sizeBytes) {
        if (sizeBytes != null && sizeBytes > 0) {
            return sizeBytes;
        }
        if (isImage(mimeType, ext)) {
            return IMAGE_BYTES;
        }
        if (isVideo(mimeType, ext)) {
            return VIDEO_BYTES;
        }
        return 0L;
    }

    /** 是否图片：{@code mime_type LIKE 'image/%'} 或扩展名命中图片白名单 */
    public static boolean isImage(String mimeType, String ext) {
        if (mimeType != null && mimeType.toLowerCase(Locale.ROOT).startsWith("image/")) {
            return true;
        }
        return IMAGE_EXTS.contains(token(mimeType, ext));
    }

    /** 是否视频：{@code mime_type LIKE 'video/%'} 或扩展名命中视频白名单 */
    public static boolean isVideo(String mimeType, String ext) {
        if (mimeType != null && mimeType.toLowerCase(Locale.ROOT).startsWith("video/")) {
            return true;
        }
        return VIDEO_EXTS.contains(token(mimeType, ext));
    }

    /** 对齐 SQL 的 {@code LOWER(COALESCE(NULLIF(ext,''), mime_type, ''))} */
    private static String token(String mimeType, String ext) {
        String value = (ext != null && !ext.trim().isEmpty()) ? ext : mimeType;
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    private static Set<String> unmodifiable(String... values) {
        return Collections.unmodifiableSet(new HashSet<>(Arrays.asList(values)));
    }
}
