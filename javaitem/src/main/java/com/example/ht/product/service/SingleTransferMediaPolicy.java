package com.example.ht.product.service;

import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.ht.common.ErrorCode;
import com.example.ht.doc.entity.SysDoc;
import com.example.ht.doc.service.SysDocService;
import com.example.ht.exception.BusinessException;
import com.example.ht.newdata.service.SystemConfigService;
import com.example.ht.product.dto.ProductRequest;
import com.example.ht.product.entity.Product;
import com.example.ht.product.entity.ProductSpec;
import com.example.ht.product.mapper.ProductMapper;
import com.example.ht.product.mapper.ProductSpecMapper;
import com.example.ht.user.entity.User;
import com.example.ht.user.mapper.UserMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.util.StringUtils;

import java.net.URI;
import java.util.*;

/** 单商品转存只验证已有引用，不下载、上传、复制或保护源文件。每个请求独立持有校验上下文。 */
@RequiredArgsConstructor
public class SingleTransferMediaPolicy {
    private static final ObjectMapper MEDIA_JSON = new ObjectMapper();
    private final ProductMapper productMapper;
    private final ProductSpecMapper productSpecMapper;
    private final UserMapper userMapper;
    private final SysDocService docService;
    private final SystemConfigService systemConfigService;

    public static boolean isReferenceTransfer(Product product) {
        return product != null && Integer.valueOf(2).equals(product.getSourceType())
                && positiveId(product.getSourceProductId()) != null;
    }

    public ValidatedMedia prepare(ProductRequest request, Long userId, Product existing) {
        boolean savedTransfer = isReferenceTransfer(existing);
        if (request == null || (!Integer.valueOf(2).equals(request.getSourceType()) && !savedTransfer)) return null;
        Long sourceId = positiveId(request.getSourceProductId());
        if (sourceId == null && savedTransfer && !StringUtils.hasText(request.getSourceProductId())) sourceId = positiveId(existing.getSourceProductId());
        if (sourceId == null) throw invalid("单商品转存必须指定有效来源商品");
        if (savedTransfer && !sourceId.equals(positiveId(existing.getSourceProductId()))) throw invalid("不能修改已转存商品的来源");
        if (savedTransfer && request.getSourceType() != null && request.getSourceType() != 2) throw invalid("不能修改单商品转存来源类型");

        Context context = new Context(userId);
        // 已保存的本人商品是其原引用的可信依据；上家删除后仍可编辑，不新增上下游联动。
        if (savedTransfer && Objects.equals(existing.getCreateUserId(), userId)) context.collect(existing);
        Product source = productMapper.selectById(sourceId);
        if (canReadSource(source, userId)) context.collect(source);
        else if (!savedTransfer) throw new BusinessException(ErrorCode.FORBIDDEN, "来源商品不存在或无权访问");
        context.addDocumentUrls();
        context.preloadOwnDocuments(request);

        MediaList images = context.validateList(request.getImageList(), request.getImageDocIds(), savedTransfer ? existing.getImageList() : null, savedTransfer ? existing.getImageDocIds() : null);
        MediaList details = context.validateList(request.getDetailList(), request.getDetailDocIds(), savedTransfer ? existing.getDetailList() : null, savedTransfer ? existing.getDetailDocIds() : null);
        List<String> types = request.getImageMediaTypes();
        if (types != null && types.size() != images.urls.size()) throw invalid("图片媒体类型必须与资源列表对齐");
        if (types != null) for (String type : types) if (!"image".equals(type) && !"video".equals(type)) throw invalid("图片媒体类型不合法");
        if (request.getSpecDetailList() != null) for (ProductRequest.SpecDetailInfo spec : request.getSpecDetailList()) {
            if (spec == null || spec.getImage() == null) continue;
            List<String> urls = new ArrayList<>();
            for (String url : spec.getImage()) {
                context.validateReference(url, null);
                urls.add(context.canonical(url));
            }
            spec.setImage(urls);
        }

        int coverIndex = -1;
        for (int index = 0; index < images.urls.size(); index++) {
            SysDoc doc = context.document(images.ids.get(index));
            boolean video = (types != null && "video".equals(types.get(index)))
                    || (doc != null && doc.getMimeType() != null && doc.getMimeType().startsWith("video/"))
                    || isVideo(images.urls.get(index));
            if (!video && coverIndex < 0) coverIndex = index;
            if (request.getMainImageDocId() != null && request.getMainImageDocId().equals(images.ids.get(index)) && video) throw invalid("视频不能作为商品图片主图");
        }
        // 明确选择的有效图片可保留；未选择时不跳过第一张无docId的外链图。
        if (request.getMainImageDocId() != null) {
            int selected = images.ids.indexOf(request.getMainImageDocId());
            if (selected < 0) throw invalid("主图必须属于商品图片列表");
            coverIndex = selected;
        }
        return new ValidatedMedia(sourceId, images, details, coverIndex);
    }

    private boolean canReadSource(Product source, Long userId) {
        if (source == null || source.getCreateUserId() == null || Objects.equals(source.getCreateUserId(), userId)
                || !Integer.valueOf(1).equals(source.getStatus()) || (source.getDeleted() != null && source.getDeleted() != 0)) return false;
        String viewer = source.getViewer();
        if (StringUtils.hasText(viewer) && !"0".equals(viewer.trim()) && !"所有人可见".equals(viewer.trim())) return false;
        User owner = userMapper.selectById(source.getCreateUserId());
        if (owner == null || (owner.getDeleted() != null && owner.getDeleted() != 0) || (owner.getStatus() != null && owner.getStatus() != 1)) return false;
        return true;
    }

    private final class Context {
        private final Long userId;
        private final String fileBase;
        private final Set<String> allowedUrls = new HashSet<>();
        private final Set<Long> allowedIds = new HashSet<>();
        private final Map<String, Set<Long>> allowedPairs = new HashMap<>();
        private final Map<Long, SysDoc> documents = new HashMap<>();
        private final Set<String> ownUrls = new HashSet<>();

        private Context(Long userId) { this.userId = userId; this.fileBase = systemConfigService.getFileBaseUrl(); }

        private void collect(Product product) {
            collectList(product.getImageList(), product.getImageDocIds());
            collectList(product.getDetailList(), product.getDetailDocIds());
            allow(product.getMainImage(), product.getMainImageDocId());
            if (product.getMainImageDocId() != null) allowedIds.add(product.getMainImageDocId());
            JSONArray specs = array(product.getSpecDetailList());
            for (Object value : specs) if (value instanceof JSONObject) collectList(((JSONObject) value).getStr("image"), null);
            List<ProductSpec> rows = productSpecMapper.selectByProductId(product.getId());
            if (rows != null) for (ProductSpec spec : rows) if (spec != null) collectList(spec.getImage(), null);
        }

        private void collectList(String urlsJson, String idsJson) {
            JSONArray urls = mediaArray(urlsJson), ids = array(idsJson);
            for (Object id : ids) { Long value = positiveId(String.valueOf(id)); if (value != null) allowedIds.add(value); }
            for (int index = 0; index < urls.size(); index++) {
                Object value = urls.get(index);
                Long id = ids.size() == urls.size() ? positiveId(String.valueOf(ids.get(index))) : null;
                if (value instanceof JSONObject) {
                    JSONObject object = (JSONObject) value;
                    Long objectId = positiveId(object.getStr("docId"));
                    Long mediaId = objectId == null ? id : objectId;
                    if (mediaId != null) allowedIds.add(mediaId);
                    boolean originalFound = false;
                    // 与前端原资源字段优先顺序一致：展示url不能借用filePath中视频的docId。
                    for (String key : Arrays.asList("filePath", "fileUrl", "url", "src", "path", "image", "img")) {
                        String url = object.getStr(key);
                        if (!StringUtils.hasText(url)) continue;
                        allow(url, originalFound ? null : mediaId);
                        originalFound = true;
                    }
                    for (String key : Arrays.asList("coverUrl", "thumbUrl", "poster", "thumbnailUrl", "cover", "refCoverUrl", "referenceCoverUrl", "videoCoverUrl")) allow(object.getStr(key), null);
                } else if (value != null) allow(String.valueOf(value), id);
            }
        }

        private void allow(String url, Long id) {
            if (!StringUtils.hasText(url)) return;
            String key = canonical(url);
            allowedUrls.add(key);
            if (id != null) allowedPairs.computeIfAbsent(key, ignored -> new HashSet<>()).add(id);
            String cover = localVideoCover(url);
            if (cover != null) allowedUrls.add(canonical(cover));
        }

        private void addDocumentUrls() {
            if (allowedIds.isEmpty()) return;
            Map<Long, String> urls = docService.resolveAccessUrlByIds(allowedIds);
            if (urls != null) urls.forEach((id, url) -> allow(url, id));
        }

        private SysDoc document(Long id) {
            if (id == null) return null;
            if (!documents.containsKey(id)) documents.put(id, docService.getById(id));
            return documents.get(id);
        }

        private void preloadOwnDocuments(ProductRequest request) {
            List<Long> ids = new ArrayList<>();
            if (request.getImageDocIds() != null) ids.addAll(request.getImageDocIds());
            if (request.getDetailDocIds() != null) ids.addAll(request.getDetailDocIds());
            for (Long id : ids) registerOwn(document(id));
            Set<String> unknownUrls = new HashSet<>();
            if (request.getImageList() != null) unknownUrls.addAll(request.getImageList());
            if (request.getDetailList() != null) unknownUrls.addAll(request.getDetailList());
            if (request.getSpecDetailList() != null) for (ProductRequest.SpecDetailInfo spec : request.getSpecDetailList()) if (spec != null && spec.getImage() != null) unknownUrls.addAll(spec.getImage());
            Set<String> keys = new HashSet<>();
            for (String url : unknownUrls) if (StringUtils.hasText(url) && !allowedUrls.contains(canonical(url)) && !ownUrls.contains(canonical(url))) {
                keys.add(url); keys.add(canonical(url));
                try {
                    String path = URI.create(canonical(url)).getPath();
                    if (path != null) {
                        keys.add(path); keys.add(path.replaceFirst("^/", ""));
                        for (String prefix : Arrays.asList("/api/files/", "/files/", "/api/uploads/", "/uploads/")) if (path.startsWith(prefix)) keys.add(path.substring(prefix.length()));
                    }
                } catch (IllegalArgumentException ignored) { }
            }
            if (!keys.isEmpty()) {
                QueryWrapper<SysDoc> query = new QueryWrapper<SysDoc>().eq("owner_user_id", userId).eq("deleted", 0)
                        .and(group -> group.in("local_key", keys).or().in("cos_key", keys).or().in("oss_key", keys));
                List<SysDoc> owned = docService.list(query);
                if (owned != null) for (SysDoc doc : owned) registerOwn(doc);
            }
        }

        private void registerOwn(SysDoc doc) {
            if (!activeOwned(doc)) return;
            String url = docService.resolveAccessUrl(doc);
            if (StringUtils.hasText(url)) {
                ownUrls.add(canonical(url));
                String cover = localVideoCover(url);
                if (doc.getMimeType() != null && doc.getMimeType().startsWith("video/") && cover != null) ownUrls.add(canonical(cover));
            }
        }

        private boolean activeOwned(SysDoc doc) {
            return doc != null && Objects.equals(userId, doc.getOwnerUserId())
                    && (doc.getDeleted() == null || doc.getDeleted() == 0) && (doc.getStatus() == null || doc.getStatus() == 1);
        }

        private MediaList validateList(List<String> rawUrls, List<Long> rawIds, String savedUrls, String savedIds) {
            // 未提交沿用本人已保存的列表；显式空数组仍表示清空，不混淆这两种编辑操作。
            if (rawUrls == null && rawIds == null && StringUtils.hasText(savedUrls)) {
                rawUrls = new ArrayList<>();
                for (Object value : mediaArray(savedUrls)) rawUrls.add(value == null ? null : String.valueOf(value));
                JSONArray storedIds = array(savedIds);
                if (storedIds.size() == rawUrls.size()) {
                    rawIds = new ArrayList<>();
                    for (int index = 0; index < storedIds.size(); index++) rawIds.add(storedIds.getLong(index));
                }
            }
            List<String> urls = rawUrls == null ? new ArrayList<>() : new ArrayList<>(rawUrls);
            List<Long> ids = rawIds == null ? new ArrayList<>() : new ArrayList<>(rawIds);
            if (rawUrls == null && !ids.isEmpty()) for (Long id : ids) urls.add(docService.resolveAccessUrl(document(id)));
            if (rawIds == null) ids = new ArrayList<>(Collections.nCopies(urls.size(), null));
            if (urls.size() != ids.size()) throw invalid("媒体URL与docId必须等长对齐");
            for (int index = 0; index < urls.size(); index++) {
                String url = urls.get(index);
                validateReference(url, ids.get(index));
                // 校验前不借用客户端域名；校验后相对引用补可信站点，绝对外链保留签名与片段。
                urls.set(index, canonical(url));
            }
            return new MediaList(urls, ids);
        }

        private void validateReference(String url, Long id) {
            if (!StringUtils.hasText(url)) throw invalid("媒体引用不能为空");
            String key = canonical(url);
            if (!(key.startsWith("http://") || key.startsWith("https://") || key.startsWith("/"))) throw invalid("媒体引用不是有效的远程资源");
            if (id != null) {
                if (id <= 0) throw invalid("媒体docId不合法");
                Set<Long> pairs = allowedPairs.get(key);
                if (allowedUrls.contains(key) && allowedIds.contains(id) && pairs != null && pairs.contains(id)) return;
                SysDoc doc = document(id);
                if (activeOwned(doc) && ownUrls.contains(key)
                        && key.equals(canonical(docService.resolveAccessUrl(doc)))) return;
                throw invalid("媒体docId与来源或本人上传资源不匹配");
            }
            if (!allowedUrls.contains(key) && !ownUrls.contains(key)) throw invalid("媒体引用不属于来源商品或本人已上传资源");
        }

        private String canonical(String url) {
            if (!StringUtils.hasText(url)) return "";
            String value = url.trim();
            if (value.startsWith("//")) return "https:" + value;
            if (value.startsWith("http://") || value.startsWith("https://")) return value;
            if (!StringUtils.hasText(fileBase)) return value;
            String base = fileBase.replaceAll("/+$", "");
            try {
                URI uri = URI.create(base);
                if (value.startsWith("/api/files/") || value.startsWith("/api/uploads/")) return uri.getScheme() + "://" + uri.getRawAuthority() + value;
                if (value.startsWith("/files/")) return base.replaceFirst("/api/files$|/files$", "") + value;
                if (value.startsWith("/uploads/")) return base.replaceFirst("/files$", "") + value;
                if (value.startsWith("/")) return uri.getScheme() + "://" + uri.getRawAuthority() + value;
                return base + "/" + value.replaceFirst("^/", "");
            } catch (IllegalArgumentException ignored) { return value; }
        }

        private String localVideoCover(String url) {
            String value = canonical(url);
            if (!StringUtils.hasText(fileBase) || !value.matches("(?i).*\\.(mp4|mov|m4v|avi|mkv|webm)$")) return null;
            try {
                URI source = URI.create(value), base = URI.create(fileBase);
                if (!Objects.equals(source.getScheme(), base.getScheme()) || !Objects.equals(source.getRawAuthority(), base.getRawAuthority()) || !source.getPath().contains("/files/")) return null;
                return value.replaceFirst("(?i)\\.(mp4|mov|m4v|avi|mkv|webm)$", ".jpeg");
            } catch (IllegalArgumentException ignored) { return null; }
        }
    }

    @RequiredArgsConstructor
    private static final class MediaList { private final List<String> urls; private final List<Long> ids; }

    @RequiredArgsConstructor
    public static final class ValidatedMedia {
        private final Long sourceId;
        private final MediaList images;
        private final MediaList details;
        private final int coverIndex;
        public Long getMainImageDocId() { return coverIndex < 0 ? null : images.ids.get(coverIndex); }
        public void applyTo(Product product) {
            product.setSourceType(2); product.setSourceProductId(String.valueOf(sourceId)); product.setProductOldId(String.valueOf(sourceId));
            product.setImageList(JSONUtil.toJsonStr(images.urls)); product.setImageDocIds(serializeIds(images.ids));
            product.setDetailList(JSONUtil.toJsonStr(details.urls)); product.setDetailDocIds(serializeIds(details.ids));
            product.setMainImage(coverIndex < 0 ? "" : images.urls.get(coverIndex)); product.setMainImageDocId(getMainImageDocId());
        }
    }

    private static String serializeIds(List<Long> ids) {
        StringJoiner result = new StringJoiner(",", "[", "]");
        for (Long id : ids) result.add(id == null ? "null" : id.toString());
        return result.toString();
    }

    private static JSONArray array(String value) { try { return StringUtils.hasText(value) ? JSONUtil.parseArray(value) : new JSONArray(); } catch (RuntimeException ignored) { return new JSONArray(); } }
    /** 只解析服务端来源中已存在的历史格式，不给请求中的陌生URL增加授权。 */
    private static JSONArray mediaArray(String value) {
        if (!StringUtils.hasText(value)) return new JSONArray();
        String text = value.trim();
        for (int depth = 0; depth < 3; depth++) {
            try {
                if (text.startsWith("[")) return JSONUtil.parseArray(text);
                if (text.startsWith("{")) {
                    JSONArray result = new JSONArray(); result.add(JSONUtil.parseObj(text)); return result;
                }
                if (text.startsWith("\"")) { text = MEDIA_JSON.readValue(text, String.class).trim(); continue; }
            } catch (Exception ignored) { return new JSONArray(); }
            break;
        }
        JSONArray result = new JSONArray();
        for (String url : text.split("(?i),\\s*(?=(?:https?://|//|/(?:api/)?(?:files|uploads)/|/static/))")) if (StringUtils.hasText(url)) result.add(url.trim());
        return result;
    }
    private static Long positiveId(String value) { try { long id = Long.parseLong(value); return id > 0 ? id : null; } catch (RuntimeException ignored) { return null; } }
    private static boolean isVideo(String url) {
        if (url == null) return false;
        String withoutHash = url.split("#", 2)[0];
        if (withoutHash.matches("(?i).*[?&](?:ci-process=snapshot|x-oss-process=video(?:/|%2f)snapshot)(?:[,&/].*|$)")) return false;
        return url.split("[?#]", 2)[0].matches("(?i).*\\.(mp4|mov|m4v|avi|mkv|webm|m3u8|flv|wmv|3gp|rmvb|rm)$");
    }
    private static BusinessException invalid(String message) { return new BusinessException(ErrorCode.BAD_REQUEST, message); }
}
