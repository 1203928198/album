package com.example.ht.feed.search;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 动态首页 ES 搜索配置。
 *
 * <p>首次上线时保持 {@code es-read-enabled=false}，管理员完成全量灌入后再打开读开关，
 * 避免索引尚未准备好时把历史动态误显示为空。</p>
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "dynamic-feed")
public class DynamicFeedSearchProperties {

    private boolean esSyncEnabled = true;
    private boolean esReadEnabled = false;
    private String esIndex = "user_dynamic_v1";
    private int syncBatchSize = 500;
    private int backfillBatchSize = 1000;
    private int maxPageSize = 50;
    private int indexShards = 3;
    private int indexReplicas = 1;
    private int pollDelayMs = 5000;
}
