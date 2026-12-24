package com.example.ht.storage.service;

import com.example.ht.storage.dto.AutoCleanupConfigDTO;
import com.example.ht.storage.dto.CleanupCategoryDTO;
import com.example.ht.storage.dto.CleanupImageDTO;
import com.example.ht.storage.dto.CleanupResultDTO;
import com.example.ht.storage.dto.RecycleBinItemDTO;
import com.example.ht.storage.dto.StorageOverviewDTO;
import com.example.ht.storage.dto.StorageUsageDTO;
import com.example.ht.common.PageResult;

import java.util.List;

/**
 * 用户存储空间服务
 */
public interface UserStorageService {

    /**
     * 获取存储空间概览
     */
    StorageOverviewDTO getStorageOverview(Long userId);

    /**
     * 获取云空间用量（轻量版）。
     *
     * <p>只读冗余字段与缓存，不扫 sys_doc、不查 ES、不算清理分类，
     * 恒定毫秒级返回，供首页 / 个人中心等高频展示场景使用。</p>
     */
    StorageUsageDTO getStorageUsage(Long userId);

    /**
     * 获取清理分类列表
     */
    List<CleanupCategoryDTO> getCleanupCategories(Long userId);

    /**
     * 获取某分类的可清理图片列表
     */
    PageResult<CleanupImageDTO> getCleanupImages(Long userId, String categoryType, Integer months, int page, int size);

    /**
     * 获取某分类的图片总数
     */
    int getCleanupImagesCount(Long userId, String categoryType, Integer months);

    /**
     * 批量清理图片
     */
    CleanupResultDTO cleanupImages(Long userId, List<Long> docIds);

    /**
     * 检查存储空间是否充足
     * @return true=空间充足, false=空间不足
     */
    boolean checkStorageQuota(Long userId, long requiredBytes);

    /**
     * 更新用户已用存储空间（增量）
     * @param deltaBytes 变化量，正数表示增加，负数表示减少
     */
    void updateUsedStorage(Long userId, long deltaBytes);

    /**
     * 重新计算并同步用户已用存储空间
     */
    void syncUsedStorage(Long userId);

    /**
     * 获取用户存储配额
     */
    long getUserStorageQuota(Long userId);

    /**
     * 获取自动清理配置
     */
    AutoCleanupConfigDTO getAutoCleanupConfig(Long userId);

    /**
     * 保存自动清理配置
     */
    void saveAutoCleanupConfig(Long userId, AutoCleanupConfigDTO config);

    /**
     * 一键清理
     */
    CleanupResultDTO oneClickCleanup(Long userId, int retainMonths, List<Long> excludeProductIds);

    /**
     * 按类别清理（定时任务用）：orphan/duplicate/has_video/upstream_delisted/no_view
     */
    CleanupResultDTO oneClickCleanupByCategories(Long userId, List<String> categories,
                                                 int noViewMonths, List<Long> excludeProductIds);

    /**
     * 获取回收站列表
     */
    List<RecycleBinItemDTO> getRecycleBinList(Long userId, int page, int size);

    /**
     * 获取回收站项目数量
     */
    int getRecycleBinCount(Long userId);

    /**
     * 从回收站恢复图片
     */
    void restoreFromRecycleBin(Long userId, List<Long> recycleBinIds);

    /**
     * 从回收站永久删除
     */
    CleanupResultDTO permanentDelete(Long userId, List<Long> recycleBinIds);

    /**
     * 清空回收站
     */
    CleanupResultDTO emptyRecycleBin(Long userId);
}
