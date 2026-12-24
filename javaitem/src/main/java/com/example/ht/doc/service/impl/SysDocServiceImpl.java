package com.example.ht.doc.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.ht.config.LocalFileConfig;
import com.example.ht.doc.entity.SysDoc;
import com.example.ht.doc.mapper.SysDocMapper;
import com.example.ht.doc.service.SysDocService;
import com.example.ht.exception.BusinessException;
import com.example.ht.newdata.service.SystemConfigService;
import com.example.ht.service.FileUploadService;
import com.example.ht.storage.service.UserStorageService;
import com.example.ht.storage.util.DocSizeEstimator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.util.StringUtils;
import org.springframework.transaction.support.TransactionTemplate;
import lombok.extern.slf4j.Slf4j;

import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
public class SysDocServiceImpl extends ServiceImpl<SysDocMapper, SysDoc> implements SysDocService {

    private static final int OOS_INSERT_TRANSACTION_BATCH_SIZE = 200;

    private final LocalFileConfig localFileConfig;
    private final SystemConfigService systemConfigService;
    private final FileUploadService fileUploadService;
    private final UserStorageService userStorageService;
    /** 每 200 条文档独立提交，绝不加入调用方可能存在的长事务。 */
    private final TransactionTemplate oosInsertTransactionTemplate;

    /**
     * docId → 访问URL 的解析缓存。
     *
     * 背景：商品列表的"组装增强"里 B6.DocURL解析 实测 35~400ms——docId 只差 40~50 个，
     * 耗时全在一次远程 MySQL 查询的往返上（开发库在 210.16.181.197）。而 doc 的存储键
     * （localKey / cosKey / ossKey / storageType）写入后基本不再变化，URL 只由它们拼出来，
     * 所以按 docId 缓存是安全的。命中后这一步直接降到 0ms。
     * 按访问顺序淘汰，容量有上限；TTL 取 5 分钟，即使有存储迁移也能很快自愈。
     */
    private static final long DOC_URL_CACHE_TTL_MS = 5 * 60 * 1000L;
    private static final int DOC_URL_CACHE_MAX_SIZE = 20000;
    private final Map<String, CachedDocUrl> docUrlCache =
            Collections.synchronizedMap(new LinkedHashMap<String, CachedDocUrl>(1024, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, CachedDocUrl> eldest) {
                    return size() > DOC_URL_CACHE_MAX_SIZE;
                }
            });

    private static final class CachedDocUrl {
        final String url;
        final long expireAt;

        CachedDocUrl(String url, long expireAt) {
            this.url = url;
            this.expireAt = expireAt;
        }
    }

    private static String docUrlCacheKey(String baseDomain, Long docId) {
        return (baseDomain == null ? "" : baseDomain) + "#" + docId;
    }

    public SysDocServiceImpl(LocalFileConfig localFileConfig,
                             SystemConfigService systemConfigService,
                             FileUploadService fileUploadService,
                             UserStorageService userStorageService,
                             PlatformTransactionManager transactionManager) {
        this.localFileConfig = localFileConfig;
        this.systemConfigService = systemConfigService;
        this.fileUploadService = fileUploadService;
        this.userStorageService = userStorageService;
        this.oosInsertTransactionTemplate = new TransactionTemplate(transactionManager);
        this.oosInsertTransactionTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @Override
    public Long createLocalImageDoc(Long ownerUserId, Integer sourceType, String localKey, String originalName, String mimeType, Long sizeBytes) {
        return createLocalImageDoc(ownerUserId, sourceType, localKey, originalName, mimeType, sizeBytes, null);
    }

    @Override
    public Long createLocalImageDoc(Long ownerUserId, Integer sourceType, String localKey, String originalName, String mimeType, Long sizeBytes, String sha256) {
        String ext = extractExt(originalName);
        // 记账口径：真实大小优先，缺失时按类型估算（与 StorageMapper.xml 的聚合口径同源）
        long accountedBytes = DocSizeEstimator.estimate(mimeType, ext, sizeBytes);

        // 检查存储空间是否充足（仅商品图片 sourceType=3 校验）
        if (sourceType != null && sourceType == 3 && ownerUserId != null && accountedBytes > 0) {
            if (!userStorageService.checkStorageQuota(ownerUserId, accountedBytes)) {
                throw new BusinessException(400, "存储空间不足，请清理空间或升级套餐");
            }
        }

        SysDoc doc = new SysDoc();
        doc.setOwnerUserId(ownerUserId);
        doc.setSourceType(sourceType);
        doc.setStorageType(1);
        doc.setLocalKey(normalizeKey(localKey));
        doc.setOriginalName(originalName);
        doc.setMimeType(mimeType);
        doc.setExt(ext);
        doc.setSizeBytes(sizeBytes);
        doc.setSha256(sha256);
        doc.setPhash(computePhashIfImage(mimeType, localKey));
        doc.setStatus(1);
        doc.setDeleted(0);
        save(doc);

        // 更新已用存储空间：size_bytes 为 NULL 时按估算值计入，否则这条永远记 0
        if (ownerUserId != null) {
            userStorageService.updateUsedStorage(ownerUserId, accountedBytes);
        }

        return doc.getId();
    }

    @Override
    public Long createCosImageDoc(Long ownerUserId, Integer sourceType, String cosKey, String originalName, String mimeType, Long sizeBytes) {
        return createCosImageDoc(ownerUserId, sourceType, cosKey, originalName, mimeType, sizeBytes, null);
    }
    @Override
    public Long createOosImageDoc(Long ownerUserId, Integer sourceType, String oosKey, String originalName, String mimeType, Long sizeBytes) {
        //如果用户链接已存在，不再重复创建，但依旧要返回id
        SysDoc doc1=getOne(new QueryWrapper<SysDoc>().eq("oss_key",oosKey));
        if(doc1!=null){
            return doc1.getId();
        }
        String ext = extractExt(originalName);
        SysDoc doc = new SysDoc();
        doc.setOwnerUserId(ownerUserId);
        doc.setSourceType(sourceType);
        doc.setStorageType(2);
        doc.setOssKey(oosKey!=null?normalizeKey(oosKey):null);
        doc.setOriginalName(originalName);
        doc.setMimeType(mimeType);
        doc.setExt(ext);
        doc.setSizeBytes(sizeBytes);
        doc.setSha256(null);
        doc.setPhash(mimeType!=null&&oosKey!=null?computePhashIfImage(mimeType, oosKey):null);
        doc.setStatus(1);
        doc.setDeleted(0);
        save(doc);

        // 外链素材同样占用户云空间配额：这条路径历史上完全没记账，补上
        // （已存在直接返回的分支不记账，避免同一条链接重复累加）
        if (ownerUserId != null) {
            userStorageService.updateUsedStorage(ownerUserId,
                    DocSizeEstimator.estimate(mimeType, ext, sizeBytes));
        }

        return doc.getId();
    }

    //批量创建 OOS 文档，避免逐张图 SELECT+INSERT 的 N 次 DB 交互
    @Override
    public Map<String, Long> batchCreateOosImageDocs(Long ownerUserId, Integer sourceType, List<OosImageItem> items) {
        if (items == null || items.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<String, Long> result = new LinkedHashMap<>(items.size() * 2);

        // 1. 收集所有
        Set<String> normalizedKeys = new LinkedHashSet<>();
        Map<String, String> rawToNormalized = new HashMap<>(items.size() * 2);
        for (OosImageItem item : items) {
            if (item.getOsKey() == null || item.getOsKey().trim().isEmpty()) continue;
            String normalized = normalizeKey(item.getOsKey());
            normalizedKeys.add(normalized);
            rawToNormalized.put(item.getOsKey(), normalized);
        }
        if (normalizedKeys.isEmpty()) {
            return result;
        }

        // 2. 批量查询已存在的
        Map<String, Long> existingKeyToId = new HashMap<>(normalizedKeys.size() * 2);
        List<String> keyList = new ArrayList<>(normalizedKeys);
        int batchSize = 500;
        for (int i = 0; i < keyList.size(); i += batchSize) {
            int end = Math.min(i + batchSize, keyList.size());
            List<String> subKeys = keyList.subList(i, end);
            List<SysDoc> existingDocs = list(new QueryWrapper<SysDoc>()
                    .in("oss_key", subKeys)
                    .select("id", "oss_key"));
            for (SysDoc doc : existingDocs) {
                if (doc.getOssKey() != null) {
                    existingKeyToId.put(doc.getOssKey(), doc.getId());
                }
            }
        }

        // 3. 不存在的批量创建
        List<SysDoc> newDocs = new ArrayList<>();
        Map<String, OosImageItem> normalizedToItem = new HashMap<>(items.size() * 2);
        for (OosImageItem item : items) {
            if (item.getOsKey() == null || item.getOsKey().trim().isEmpty()) continue;
            String normalized = rawToNormalized.get(item.getOsKey());
            normalizedToItem.put(normalized, item);
        }

        // 本次真实新建的文档应计入的字节合计：已存在的 oss_key 走上面的 continue 分支，不重复计
        long accountedTotal = 0L;
        for (String normalized : normalizedKeys) {
            if (existingKeyToId.containsKey(normalized)) {
                result.put(normalized, existingKeyToId.get(normalized));
                continue;
            }
            OosImageItem item = normalizedToItem.get(normalized);
            String ext = extractExt(item.getOriginalName());
            SysDoc doc = new SysDoc();
            doc.setOwnerUserId(ownerUserId);
            doc.setSourceType(sourceType);
            doc.setStorageType(2);
            doc.setOssKey(normalized);
            doc.setOriginalName(item.getOriginalName());
            doc.setMimeType(item.getMimeType());
            doc.setExt(ext);
            doc.setSizeBytes(item.getSizeBytes());
            doc.setSha256(null);
            // 批量场景跳过
            doc.setPhash(null);
            doc.setStatus(1);
            doc.setDeleted(0);
            newDocs.add(doc);
            accountedTotal += DocSizeEstimator.estimate(item.getMimeType(), ext, item.getSizeBytes());
        }

        // 批量插入新文档（多值INSERT，比 saveBatch 逐条INSERT 快数倍）
        if (!newDocs.isEmpty()) {
            for (int i = 0; i < newDocs.size(); i += OOS_INSERT_TRANSACTION_BATCH_SIZE) {
                int end = Math.min(i + OOS_INSERT_TRANSACTION_BATCH_SIZE, newDocs.size());
                List<SysDoc> subList = new ArrayList<>(newDocs.subList(i, end));
                oosInsertTransactionTemplate.executeWithoutResult(
                        status -> insertBatchWithSplitFallback(subList, false));
            }
        }

        // 4. 批量查询新插入文档的 id（insertBatchSomeColumn 不回填 id）
        if (!newDocs.isEmpty()) {
            List<String> newOssKeys = new ArrayList<>(newDocs.size());
            for (SysDoc doc : newDocs) {
                if (doc.getOssKey() != null) {
                    newOssKeys.add(doc.getOssKey());
                }
            }
            if (!newOssKeys.isEmpty()) {
                for (int i = 0; i < newOssKeys.size(); i += 500) {
                    int end = Math.min(i + 500, newOssKeys.size());
                    List<SysDoc> insertedDocs = list(new QueryWrapper<SysDoc>()
                            .in("oss_key", newOssKeys.subList(i, end))
                            .select("id", "oss_key"));
                    for (SysDoc doc : insertedDocs) {
                        if (doc.getOssKey() != null) {
                            result.put(doc.getOssKey(), doc.getId());
                        }
                    }
                }
            }
        }

        // 批量外链同样占用户云空间：按本次真实新建条数一次性累加。
        // 这里是搬家和一键转发（494 万条外链）的主要入口，历史上完全没有记账，
        // 导致 user.used_storage_bytes 对这些素材长期停留为 0。
        if (ownerUserId != null && accountedTotal > 0) {
            userStorageService.updateUsedStorage(ownerUserId, accountedTotal);
        }

        return result;
    }

    private boolean insertBatchWithSplitFallback(List<SysDoc> docs, boolean splitRetry) {
        if (docs == null || docs.isEmpty()) {
            return true;
        }
        try {
            baseMapper.insertBatchSomeColumn(docs);
            return true;
        } catch (Exception e) {
            if (docs.size() == 1) {
                SysDoc doc = docs.get(0);
                try {
                    save(doc);
                    return true;
                } catch (Exception ex) {
                    log.error("插入文档失败, ossKey={}", doc.getOssKey(), ex);
                    throw ex;
                }
            }
            int mid = docs.size() / 2;
            log.warn("批量插入文档失败，拆分批次重试, size={}, retry={}, error={}",
                    docs.size(), splitRetry, e.getMessage());
            insertBatchWithSplitFallback(new ArrayList<>(docs.subList(0, mid)), true);
            insertBatchWithSplitFallback(new ArrayList<>(docs.subList(mid, docs.size())), true);
            return true;
        }
    }

    @Override
    public Long createCosImageDoc(Long ownerUserId, Integer sourceType, String cosKey, String originalName, String mimeType, Long sizeBytes, String sha256) {
        String ext = extractExt(originalName);
        // 记账口径：真实大小优先，缺失时按类型估算（与 StorageMapper.xml 的聚合口径同源）
        long accountedBytes = DocSizeEstimator.estimate(mimeType, ext, sizeBytes);

        // 检查存储空间是否充足（仅商品图片 sourceType=3 校验）
        if (sourceType != null && sourceType == 3 && ownerUserId != null && accountedBytes > 0) {
            if (!userStorageService.checkStorageQuota(ownerUserId, accountedBytes)) {
                throw new BusinessException(400, "存储空间不足，请清理空间或升级套餐");
            }
        }

        SysDoc doc = new SysDoc();
        doc.setOwnerUserId(ownerUserId);
        doc.setSourceType(sourceType);
        doc.setStorageType(2);
        doc.setCosKey(normalizeKey(cosKey));
        doc.setOriginalName(originalName);
        doc.setMimeType(mimeType);
        doc.setExt(ext);
        doc.setSizeBytes(sizeBytes);
        doc.setSha256(sha256);
        doc.setPhash(computePhashIfImage(mimeType, cosKey));
        doc.setStatus(1);
        doc.setDeleted(0);
        save(doc);

        // 更新已用存储空间：size_bytes 为 NULL 时按估算值计入，否则这条永远记 0
        if (ownerUserId != null) {
            userStorageService.updateUsedStorage(ownerUserId, accountedBytes);
        }

        return doc.getId();
    }

    @Override
    public String resolveAccessUrl(SysDoc doc) {
        if (doc == null) {
            return null;
        }
        Integer status = doc.getStatus();
        if (status != null && status != 1) {
            return null;
        }
        Integer deleted = doc.getDeleted();
        if (deleted != null && deleted != 0) {
            return null;
        }

        Integer storageType = doc.getStorageType();
        if (storageType == null) {
            return null;
        }

        if (storageType == 1) {
            return buildLocalAccessUrl(doc.getLocalKey());
        }
        if (storageType == 2) {
            return resolveCosOrOssUrl(doc);
        }
        if (storageType == 3) {
            return StringUtils.hasText(doc.getOssKey()) ? doc.getOssKey() : null;
        }

        return null;
    }


    @Override
    public String resolveAccessUrl(SysDoc doc, String baseDomain) {
        if (doc == null) {
            return null;
        }
        Integer status = doc.getStatus();
        if (status != null && status != 1) {
            return null;
        }
        Integer deleted = doc.getDeleted();
        if (deleted != null && deleted != 0) {
            return null;
        }

        Integer storageType = doc.getStorageType();
        if (storageType == null) {
            return null;
        }

        if (storageType == 1) {
            return buildLocalAccessUrl(doc.getLocalKey(), baseDomain);
        }
        if (storageType == 2) {
            return resolveCosOrOssUrl(doc);
        }
        if (storageType == 3) {
            return StringUtils.hasText(doc.getOssKey()) ? doc.getOssKey() : null;
        }

        return null;
    }

    /**
     * storage_type=2 的访问地址解析：cos_key 优先，缺失时用 oss_key 兜底。
     *
     * <p>线上 sys_doc 中 storage_type=2 的 5,616,787 行 cos_key 全部为空、URL 直接存放在
     * oss_key（外部同步图片，全部为完整 http(s) 地址）。原实现只读 cos_key 导致这些文档的
     * accessUrl 恒为 null（商品明细图片列永远显示"无（文档删除/失效）"），故补 oss_key 兜底链。
     *
     * <p>oss_key 已是完整访问地址，直接返回（与 storage_type=3 语义一致），不能再交给
     * {@code getFileUrl} 拼接；仅当历史数据里出现裸 key 时才回落到 getFileUrl 生成。
     */
    private String resolveCosOrOssUrl(SysDoc doc) {
        if (StringUtils.hasText(doc.getCosKey())) {
            return fileUploadService.getFileUrl(doc.getCosKey());
        }
        String ossKey = doc.getOssKey();
        if (!StringUtils.hasText(ossKey)) {
            return null;
        }
        if (isAbsoluteUrl(ossKey)) {
            return ossKey;
        }
        return fileUploadService.getFileUrl(ossKey);
    }

    private static boolean isAbsoluteUrl(String value) {
        return value.regionMatches(true, 0, "http://", 0, 7)
                || value.regionMatches(true, 0, "https://", 0, 8)
                || value.startsWith("//");
    }

    @Override
    public Map<Long, String> resolveAccessUrlByIds(Collection<Long> docIds) {
        if (docIds == null || docIds.isEmpty()) {
            return new HashMap<>();
        }

        List<SysDoc> docs = listByIds(docIds);
        Map<Long, String> result = new HashMap<>(Math.max(16, docs.size() * 2));
        for (SysDoc doc : docs) {
            result.put(doc.getId(), resolveAccessUrl(doc));
        }
        return result;
    }
    @Override
    public Map<Long, String> resolveAccessUrlByIds(Collection<Long> docIds, String baseDomain) {
        if (docIds == null || docIds.isEmpty()) {
            return new HashMap<>();
        }

        Map<Long, String> result = new HashMap<>(Math.max(16, docIds.size() * 2));
        List<Long> missing = new ArrayList<>(docIds.size());
        long now = System.currentTimeMillis();
        for (Long docId : docIds) {
            if (docId == null) {
                continue;
            }
            CachedDocUrl cached = docUrlCache.get(docUrlCacheKey(baseDomain, docId));
            if (cached != null && now < cached.expireAt) {
                result.put(docId, cached.url);
            } else {
                missing.add(docId);
            }
        }
        // 全部命中缓存：省掉这次远程 MySQL 往返（商品列表组装增强里最重的一步）
        if (missing.isEmpty()) {
            return result;
        }

        List<SysDoc> docs = listByIds(missing);
        long expireAt = now + DOC_URL_CACHE_TTL_MS;
        for (SysDoc doc : docs) {
            String url = resolveAccessUrl(doc, baseDomain);
            result.put(doc.getId(), url);
            docUrlCache.put(docUrlCacheKey(baseDomain, doc.getId()), new CachedDocUrl(url, expireAt));
        }
        return result;
    }

    @Override
    public Map<Long, String> resolveAccessUrlByIdsIgnoreDeleted(Collection<Long> docIds) {
        if (docIds == null || docIds.isEmpty()) {
            return new HashMap<>();
        }

        List<SysDoc> docs = baseMapper.selectByIdsIgnoreDeleted(new java.util.ArrayList<>(docIds));
        Map<Long, String> result = new HashMap<>(Math.max(16, docs.size() * 2));
        for (SysDoc doc : docs) {
            String url = resolveAccessUrlIgnoreDeleted(doc);
            result.put(doc.getId(), url);
        }
        return result;
    }

    /**
     * 解析图片URL（忽略deleted状态，用于回收站预览）
     */
    private String resolveAccessUrlIgnoreDeleted(SysDoc doc) {
        if (doc == null) {
            return null;
        }
        Integer storageType = doc.getStorageType();
        if (storageType == null) {
            return null;
        }
        if (storageType == 1) {
            return buildLocalAccessUrl(doc.getLocalKey());
        }
        if (storageType == 2) {
            // 与 resolveAccessUrl / resolveAccessUrl(doc, baseDomain) 同口径：
            // 本环境 storage_type=2 的文档 cos_key 全空、oss_key 才是真实地址，
            // 只读 cos_key 会让回收站预览恒为 null（同款缺陷，一并修）。
            return resolveCosOrOssUrl(doc);
        }
        if (storageType == 3) {
            return StringUtils.hasText(doc.getOssKey()) ? doc.getOssKey() : null;
        }
        return null;
    }

    @Override
    public boolean markDocUnavailable(Long docId) {
        if (docId == null) {
            return false;
        }
        return lambdaUpdate()
                .set(SysDoc::getStatus, 0)
                .eq(SysDoc::getId, docId)
                .update();
    }

    private String buildLocalAccessUrl(String localKey) {
        if (!StringUtils.hasText(localKey)) {
            return null;
        }

        String relativePath = "/" + normalizeKey(localKey);

        // 从统一域名配置获取文件基础URL
        String fileBaseUrl = systemConfigService.getFileBaseUrl();
        if (StringUtils.hasText(fileBaseUrl)) {
            return fileBaseUrl + relativePath;
        }

        // 降级：使用本地配置
        String protocol = "http";
        String serverAddress = localFileConfig.getServerAddress();
        String serverPort = localFileConfig.getServerPort();
        String contextPath = localFileConfig.getContextPath();
        String urlPrefix = localFileConfig.getUrlPrefix();

        StringBuilder baseUrl = new StringBuilder();
        baseUrl.append(protocol).append("://").append(serverAddress);
        if (!"80".equals(serverPort)) {
            baseUrl.append(":").append(serverPort);
        }
        if (StringUtils.hasText(contextPath)) {
            baseUrl.append(contextPath);
        }
        baseUrl.append(urlPrefix).append(relativePath);
        return baseUrl.toString();
    }

    private String buildLocalAccessUrl(String localKey, String baseDomain) {
        if (!StringUtils.hasText(localKey)) {
            return null;
        }

        String relativePath = "/" + normalizeKey(localKey);

        // 从统一域名配置获取文件基础URL
        String fileBaseUrl = systemConfigService.getFileBaseUrl(baseDomain);
        if (StringUtils.hasText(fileBaseUrl)) {
            return fileBaseUrl + relativePath;
        }

        // 降级：使用本地配置
        String protocol = "http";
        String serverAddress = localFileConfig.getServerAddress();
        String serverPort = localFileConfig.getServerPort();
        String contextPath = localFileConfig.getContextPath();
        String urlPrefix = localFileConfig.getUrlPrefix();

        StringBuilder baseUrl = new StringBuilder();
        baseUrl.append(protocol).append("://").append(serverAddress);
        if (!"80".equals(serverPort)) {
            baseUrl.append(":").append(serverPort);
        }
        if (StringUtils.hasText(contextPath)) {
            baseUrl.append(contextPath);
        }
        baseUrl.append(urlPrefix).append(relativePath);
        return baseUrl.toString();
    }

    private static String normalizeKey(String key) {
        if (!StringUtils.hasText(key)) {
            return key;
        }
        String normalized = key.trim().replace("\\", "/");
        while (normalized.startsWith("/")) {
            normalized = normalized.substring(1);
        }
        return normalized;
    }

    private static String extractExt(String fileName) {
        if (!StringUtils.hasText(fileName)) {
            return null;
        }
        int dotIndex = fileName.lastIndexOf('.');
        if (dotIndex < 0 || dotIndex == fileName.length() - 1) {
            return null;
        }
        return fileName.substring(dotIndex + 1).toLowerCase();
    }

    /**
     * 如果是图片类型，从本地文件读取并计算 pHash
     * 计算失败返回 null，不影响上传流程
     */
    private Long computePhashIfImage(String mimeType, String key) {
        if (mimeType == null || !mimeType.startsWith("image/")) {
            return null;
        }
        try {
            String normalized = normalizeKey(key);
            if (normalized == null) return null;

            // 尝试从本地文件读取
            java.io.File file = new java.io.File(
                    localFileConfig.getUploadPath(), normalized);
            if (file.exists()) {
                java.awt.image.BufferedImage image = javax.imageio.ImageIO.read(file);
                return com.example.ht.common.util.PerceptualHashUtil.computePhash(image);
            }
            return null;
        } catch (Exception e) {
            // pHash 计算失败不影响上传
            return null;
        }
    }
}
