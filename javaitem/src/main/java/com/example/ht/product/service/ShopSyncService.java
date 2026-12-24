package com.example.ht.product.service;

import com.example.ht.product.dto.ShopSyncRuleDTO;
import com.example.ht.product.entity.ShopSyncLog;
import com.example.ht.product.entity.ShopSyncRule;

import java.util.List;
import java.util.Map;

public interface ShopSyncService {

    /**
     * 获取用户的所有同步规则
     */
    List<ShopSyncRuleDTO> getUserSyncRules(Long userId);

    /**
     * 获取特定店铺的同步规则
     */
    ShopSyncRuleDTO getShopSyncRule(Long userId, Long sourceShopId);

    /**
     * 保存或更新同步规则
     */
    Long saveOrUpdateSyncRule(Long userId, ShopSyncRuleDTO ruleDTO);

    /**
     * 删除同步规则
     */
    boolean deleteSyncRule(Long userId, Long ruleId);

    /**
     * 启用/停用同步规则
     */
    boolean toggleSyncRuleStatus(Long userId, Long ruleId, Boolean enabled);

    /**
     * 获取同步日志
     */
    Map<String, Object> getSyncLogs(Long userId, Integer page, Integer size,
                                    Integer syncType, Integer status, String startDate, String endDate);

    /**
     * 确认同步操作
     */
    boolean confirmSyncOperation(Long userId, Long logId, Boolean confirm);

    ShopSyncRuleDTO getRule(Long userId, Long sourceShopId);

    /**
     * 手动触发一次「上新同步检查」。
     *
     * <p>【2026-10-30 合并冲突解决｜兼容双方】9.10websock 分支重构 SyncService 时删掉了该声明，
     * 但 genter/1.0.0 侧的实现（ShopSyncServiceImpl#triggerSyncCheck，含自动转存恢复）仍在使用，
     * 不补回会导致 @Override 编译失败、且「手动检查同步」入口功能缺失。</p>
     */
    Boolean triggerSyncCheck(Long userId, Long sourceShopId);

    /**
     * 新商品发布后的「自动转存」入口（由 ShopSyncOnProductCreatedListener 在主事务提交后异步调用）。
     *
     * <p>【2026-10-30 合并冲突解决｜兼容双方】同上：实现保留在 genter/1.0.0 侧，声明需同步补回。</p>
     *
     * @param sourceShopId    源店铺的用户 ID（即发布该商品的账号）
     * @param sourceProductId 源商品 ID
     */
    void triggerNewProductSyncOnProductCreated(Long sourceShopId, Long sourceProductId);


}
