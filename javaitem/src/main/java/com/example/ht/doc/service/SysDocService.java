package com.example.ht.doc.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.example.ht.doc.entity.SysDoc;

import java.util.Collection;
import java.util.List;
import java.util.Map;

public interface SysDocService extends IService<SysDoc> {

    Long createLocalImageDoc(Long ownerUserId, Integer sourceType, String localKey, String originalName, String mimeType, Long sizeBytes);

    Long createLocalImageDoc(Long ownerUserId, Integer sourceType, String localKey, String originalName, String mimeType, Long sizeBytes, String sha256);

    Long createCosImageDoc(Long ownerUserId, Integer sourceType, String cosKey, String originalName, String mimeType, Long sizeBytes);

    Long createCosImageDoc(Long ownerUserId, Integer sourceType, String cosKey, String originalName, String mimeType, Long sizeBytes, String sha256);
    Long createOosImageDoc(Long ownerUserId, Integer sourceType, String osKey, String originalName, String mimeType, Long sizeBytes);

    /**
     * 批量创建 OOS 图片文档：先批量查询已存在的 oss_key，不存在的批量插入
     * @param ownerUserId 所属用户
     * @param sourceType 来源类型
     * @param items 每项包含 osKey, originalName(可null), mimeType(可null), sizeBytes(可null)
     * @return oss_key → docId 映射
     */
    Map<String, Long> batchCreateOosImageDocs(Long ownerUserId, Integer sourceType, List<OosImageItem> items);

    /**
     * OOS 图片项 DTO
     */
    class OosImageItem {
        private final String osKey;
        private final String originalName;
        private final String mimeType;
        private final Long sizeBytes;

        public OosImageItem(String osKey, String originalName, String mimeType, Long sizeBytes) {
            this.osKey = osKey;
            this.originalName = originalName;
            this.mimeType = mimeType;
            this.sizeBytes = sizeBytes;
        }
        public String getOsKey() { return osKey; }
        public String getOriginalName() { return originalName; }
        public String getMimeType() { return mimeType; }
        public Long getSizeBytes() { return sizeBytes; }
    }

    /**
     * 慢速方法
     * 每次读取 baseDomain
     */
    String resolveAccessUrl(SysDoc doc);

    /**
     * 快速方法
     * 提前缓存 baseDomain
     */
    String resolveAccessUrl(SysDoc doc, String baseDomain);


    /**
     * 慢速方法
     * 每次读取 baseDomain
     * 批量解析图片访问URL
     * @param docIds
     * @return
     */
    Map<Long, String> resolveAccessUrlByIds(Collection<Long> docIds);

    /**
     * 快速方法
     * 提前缓存 baseDomain
     * 批量解析图片访问URL
     * @param docIds
     * @return
     */
    Map<Long, String> resolveAccessUrlByIds(Collection<Long> docIds, String baseDomain);

    /**
     * 解析图片访问URL（忽略deleted状态，用于回收站图片预览）
     */
    Map<Long, String> resolveAccessUrlByIdsIgnoreDeleted(Collection<Long> docIds);

    boolean markDocUnavailable(Long docId);
}
