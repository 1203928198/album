package com.example.ht.util;

import cn.hutool.json.JSONUtil;
import com.example.ht.product.entity.Product;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * 商品媒体口径工具（2026-10-29 新增）。
 *
 * <p><b>解决什么问题</b>：商品图库允许"视频 + 图片"混排（例如一键转存/发布时第 1 个素材是视频、
 * 第 2 个是图片）。多个写入路径（发布 / 编辑 / 店铺自动同步 / 后端转存）此前都把
 * {@code main_image}、{@code main_image_doc_id} 直接取图库第一项，于是**视频被当成主图**：
 * 商品列表的缩略图变成视频（甚至空白）、分享卡片取不到可用图片；
 * 图搜侧也只有视频 doc 可当候选图（视频无法向量化）→ 表现为"图片识别不到"。</p>
 *
 * <p><b>口径</b>：只要图库里存在<b>一张真正的图片</b>，主图就必须是它（取第一张非视频项）；
 * 全都是视频时保持原样（纯视频商品的封面由
 * {@code ProductServiceImpl#scheduleVideoCoverAfterCommit} 抽帧后补）。</p>
 *
 * <p><b>为什么做成纯内存工具</b>：它只读 {@code imageList} / {@code imageDocIds} 字符串，
 * 不做任何 DB/文件 IO，因此可以在数据库事务里安全调用（不会像 FFmpeg 那样把事务拉长）。</p>
 *
 * @since 2026-10-29
 */
public final class ProductMediaSupport {

    /** 视频扩展名（与 ProductServiceImpl / 前端 isVideoUrl 口径一致） */
    private static final List<String> VIDEO_EXTS = Arrays.asList(
            ".mp4", ".mov", ".m4v", ".avi", ".mkv", ".webm", ".wmv", ".3gp", ".m3u8");

    private ProductMediaSupport() {
    }

    /**
     * 判断 URL 是否为视频（按后缀，忽略查询串与大小写）。
     *
     * @param url 媒体地址
     * @return true=视频
     */
    public static boolean isVideoUrl(String url) {
        if (!StringUtils.hasText(url)) {
            return false;
        }
        String path = url.split("\\?")[0].toLowerCase(Locale.ROOT);
        for (String ext : VIDEO_EXTS) {
            if (path.endsWith(ext)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 取图库里第一张"非视频"图片地址。
     *
     * @param urls 图库地址列表（可为 null）
     * @return 图片地址；没有图片时返回 null
     */
    public static String firstImageUrl(List<String> urls) {
        if (urls == null || urls.isEmpty()) {
            return null;
        }
        for (String url : urls) {
            if (StringUtils.hasText(url) && !isVideoUrl(url)) {
                return url;
            }
        }
        return null;
    }

    /**
     * 让主图优先指向"图片"：若图库里有图片、而当前主图是视频（或为空），就把主图改成第一张图片。
     *
     * <p>修改内容：{@code mainImage}（URL）与 {@code mainImageDocId}（与图库下标对齐时同步）。
     * 全视频图库不做任何改动，交由纯视频封面流程处理。</p>
     *
     * @param product 待保存的商品（原地修改，可为 null）
     * @return 是否发生了修改（便于调用方决定要不要刷新索引/ES）
     */
    public static boolean preferImageMain(Product product) {
        if (product == null) {
            return false;
        }
        List<String> urls = parseStringList(product.getImageList());
        if (urls.isEmpty()) {
            return false;
        }
        int imageIndex = -1;
        for (int i = 0; i < urls.size(); i++) {
            String url = urls.get(i);
            if (StringUtils.hasText(url) && !isVideoUrl(url)) {
                imageIndex = i;
                break;
            }
        }
        if (imageIndex < 0) {
            // 图库里没有图片（纯视频商品）：保持原样
            return false;
        }
        String currentMain = product.getMainImage();
        if (StringUtils.hasText(currentMain) && !isVideoUrl(currentMain)) {
            // 主图已经是图片，无需处理
            return false;
        }
        product.setMainImage(urls.get(imageIndex));
        List<Long> docIds = parseLongList(product.getImageDocIds());
        // 只有"地址与 docId 一一对齐"时才能把主图 doc 一起改，否则只改 URL，避免 doc 与图库错位
        if (docIds.size() == urls.size() && docIds.get(imageIndex) != null) {
            product.setMainImageDocId(docIds.get(imageIndex));
        }
        return true;
    }

    /** 解析 JSON 字符串数组，失败/空返回空列表 */
    public static List<String> parseStringList(String json) {
        if (!StringUtils.hasText(json)) {
            return new ArrayList<>();
        }
        try {
            return JSONUtil.toList(JSONUtil.parseArray(json), String.class);
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    /** 解析 JSON 数字数组，失败/空返回空列表 */
    public static List<Long> parseLongList(String json) {
        if (!StringUtils.hasText(json)) {
            return new ArrayList<>();
        }
        try {
            return JSONUtil.toList(JSONUtil.parseArray(json), Long.class);
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }
}
