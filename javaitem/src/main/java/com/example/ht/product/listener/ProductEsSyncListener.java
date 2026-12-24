package com.example.ht.product.listener;

import com.example.ht.product.service.EsFullSyncRunner;
import com.example.ht.product.service.FullSyncTrigger;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * 应用启动后按需自动同步商品和分类到 ES。
 *
 * <p><b>只做一件事：决定是否启动。</b>执行体统一交给 {@link EsFullSyncRunner}，
 * 与管理端「全量同步」开关、手动接口 {@code /product/es-sync/sync-all} 共用同一份循环体、
 * 同一把分布式锁、同一个进度文件与同一套轮次统计，避免两条实现各自演化导致口径不一致。</p>
 *
 * <p><b>开关独立</b>：是否启动由「重启时自动同步」（{@code es.collect.full-sync-on-boot}）决定，
 * 与「全量同步」任务开关（{@code es.collect.full-sync-enabled}）相互独立 ——
 * 后者是「此刻是否跑一轮」，本开关是「重启时要不要跑」，是常驻策略，永不被自动关闭。</p>
 *
 * <p>开关值在启动期由 {@code EsCollectEnvironmentPostProcessor} 从 system_config 注入
 * Environment（本阶段 DataSource 尚未就绪，不能直接读库），因此<b>修改后需重启生效</b>。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ProductEsSyncListener implements ApplicationListener<ApplicationReadyEvent> {

    private final EsFullSyncRunner esFullSyncRunner;

    @Override
    public void onApplicationEvent(ApplicationReadyEvent event) {
        Environment environment = event.getApplicationContext().getEnvironment();
        boolean fullSyncOnBoot = Boolean.parseBoolean(
                environment.getProperty("es.collect.full-sync-on-boot", "false"));
        if (!fullSyncOnBoot) {
            log.info("「重启时自动同步」开关未开启，跳过启动自动同步"
                    + "（如需启用，请到「系统设置 → ES采集配置」打开「重启时自动同步」并重启后端）");
            return;
        }
        log.info("「重启时自动同步」开关已开启，应用启动完成，准备在后台线程异步同步商品和分类到ES");
        esFullSyncRunner.start(FullSyncTrigger.STARTUP);
    }
}
