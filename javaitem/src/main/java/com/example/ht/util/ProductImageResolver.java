package com.example.ht.util;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;

/**
 * 商品图片取值工具（管理端与小程序端热销商品共用）。
 *
 * <p>甲方反馈“热销商品看不出是什么商品”，因此两端统一图片回退链：
 * {@code sys_product.image_list} 首张图片 → {@code sys_product.main_image}(cover)
 * → 订单明细快照图 {@code order_item.product_image}。返回原始路径，由前端统一补全域名。</p>
 *
 * <p>image_list 兼容两种历史写法：JSON 数组（元素为字符串，或含
 * {@code fileUrl/url/imageUrl/src/path/cover/coverUrl} 的对象），以及逗号分隔的纯文本；
 * 首项为视频文件时跳过继续取下一张。</p>
 *
 * @author ht
 * @since 2026-09-14
 */
public final class ProductImageResolver {

    /** 图片对象型 image_list 元素中可能承载地址的键（按优先级） */
    private static final String[] IMAGE_URL_KEYS = {"fileUrl", "url", "imageUrl", "src", "path", "cover", "coverUrl"};

    /** 视频扩展名（image_list 首项可能是视频，取首图时跳过） */
    private static final String[] VIDEO_EXTENSIONS = {".mp4", ".mov", ".m4v", ".avi", ".mkv", ".webm"};

    private ProductImageResolver() {
    }

    /**
     * 按回退链取商品图片：image_list 首图 → main_image(cover) → 订单明细快照图。
     *
     * @param imageList  sys_product.image_list 原始值（JSON 或逗号分隔文本，可空）
     * @param mainImage  sys_product.main_image（可空）
     * @param orderImage order_item.product_image 订单快照（可空）
     * @return 命中优先级最高的图片地址；三路都为空时返回 null
     */
    public static String resolve(String imageList, String mainImage, String orderImage) {
        String first = firstImageFromImageList(imageList);
        if (first != null) {
            return first;
        }
        if (isNotBlank(mainImage)) {
            return mainImage.trim();
        }
        if (isNotBlank(orderImage)) {
            // 订单明细快照同样是历史写入的 JSON 数组文本（如 ["https://..."]），复用同一套解析，
            // 否则前端会拿到整串 ["..."] 当成图片地址，列表里就是一张裂图（甲方“看不出是什么商品”）。
            String snapshot = firstImageFromImageList(orderImage);
            return snapshot != null ? snapshot : orderImage.trim();
        }
        return null;
    }

    /**
     * 从 image_list 原始值取第一张非视频图片地址：
     * 支持 JSON 数组（元素为字符串或含 fileUrl/url/... 的对象），也兼容逗号分隔的纯文本。
     */
    public static String firstImageFromImageList(String raw) {
        if (!isNotBlank(raw)) {
            return null;
        }
        String text = raw.trim();

        if (text.startsWith("[")) {
            try {
                JSONArray array = JSON.parseArray(text);
                for (int i = 0; i < array.size(); i++) {
                    String candidate = extractImageUrl(array.get(i));
                    if (candidate != null && !isVideoLike(candidate)) {
                        return candidate;
                    }
                }
                return null;
            } catch (Exception e) {
                // 解析失败降级为文本拆分（与旧实现一致，不抛错）
            }
        }

        for (String part : text.split(",")) {
            String candidate = part.trim();
            if (!candidate.isEmpty() && !isVideoLike(candidate)) {
                return candidate;
            }
        }
        return null;
    }

    /**
     * 从 image_list 的单个元素中取出图片地址（元素可能是字符串，也可能是包含地址字段的对象）
     */
    private static String extractImageUrl(Object item) {
        if (item == null) {
            return null;
        }
        if (item instanceof CharSequence) {
            String value = item.toString().trim();
            return value.isEmpty() ? null : value;
        }
        if (item instanceof JSONObject) {
            JSONObject object = (JSONObject) item;
            for (String key : IMAGE_URL_KEYS) {
                Object value = object.get(key);
                if (value != null && isNotBlank(String.valueOf(value))) {
                    return String.valueOf(value).trim();
                }
            }
        }
        return null;
    }

    private static boolean isVideoLike(String url) {
        String lower = url.toLowerCase();
        for (String extension : VIDEO_EXTENSIONS) {
            if (lower.contains(extension)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isNotBlank(String text) {
        return text != null && !text.trim().isEmpty();
    }
}
