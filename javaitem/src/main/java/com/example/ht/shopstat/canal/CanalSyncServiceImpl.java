package com.example.ht.shopstat.canal;

import com.example.ht.shopstat.service.ShopStatService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

/**
 * Canal 增量同步链路预留实现（需求 6）。
 *
 * <p><b>当前行为</b>：将收到的单店变更写入统计模块的 Redis dirty set，由全天运行的
 * 增量任务合并后同步 ES；真实 Canal 接入时只需把 binlog 载荷中的 shopId/userId 调用
 * 本接口，不会触发全量同步。</p>
 *
 * <p>启用开关：{@code feature.canal.enabled}（默认 false，配置占位；
 * 接入真实 Canal 后置 true 并注册 binlog 监听器）。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CanalSyncServiceImpl implements CanalSyncService {

    /** 延迟注入避免循环依赖（统计模块写路径可能反查本服务）。 */
    @Lazy
    private final ShopStatService shopStatService;

    @Override
    public void onShopStatChanged(Long shopId) {
        if (shopId == null) {
            return;
        }
        shopStatService.queueShopStatViewSync(shopId);
    }

    @Override
    public void onProductChanged(Long userId) {
        if (userId == null) {
            return;
        }
        shopStatService.queueShopStatViewSyncByUserId(userId);
    }

    @Override
    public void onFollowerChanged(Long userId) {
        if (userId == null) {
            return;
        }
        shopStatService.queueShopStatViewSyncByUserId(userId);
    }

    @Override
    public void rebuildAll() {
        fullSync("全量重建");
    }

    private void fullSync(String reason) {
        try {
            shopStatService.syncAllShopStatView();
            log.debug("[canal-pre] 同步完成，原因: {}", reason);
        } catch (Exception e) {
            log.warn("[canal-pre] 同步失败，原因: {}", reason, e);
        }
    }
}
