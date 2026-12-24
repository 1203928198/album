-- ES 全量同步「一轮（开启 → 关闭）」统计
-- ==================== 1. product_sync_batch 扩展列 ====================

ALTER TABLE product_sync_batch
    ADD COLUMN trigger_source VARCHAR(16) DEFAULT NULL
        COMMENT '触发来源：switch-管理端开关 / manual-手动接口 / startup-启动自动' AFTER error_message,
    ADD COLUMN outcome VARCHAR(16) DEFAULT NULL
        COMMENT '结束方式：completed / stopped / failed / skipped' AFTER trigger_source,
    ADD COLUMN start_last_id BIGINT DEFAULT NULL
        COMMENT '本轮起点商品ID，非 NULL 表示续跑' AFTER outcome,
    ADD COLUMN end_last_id BIGINT DEFAULT NULL
        COMMENT '本轮终点商品ID' AFTER start_last_id;


-- ==================== 2. 本轮 × 分类聚合明细 ====================

CREATE TABLE IF NOT EXISTS product_sync_batch_category (
    id            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    batch_id      BIGINT UNSIGNED NOT NULL COMMENT '所属轮次（product_sync_batch.id）',
    category_id   BIGINT          NOT NULL COMMENT '分类ID，0 表示未归类',
    category_name VARCHAR(128)    NOT NULL DEFAULT '' COMMENT '分类名（冗余快照，分类改名/删除后历史轮次仍可读）',
    parent_id     BIGINT          NOT NULL DEFAULT 0 COMMENT '父分类ID，0 表示一级（大分类）',
    `level`       TINYINT         NOT NULL DEFAULT 1 COMMENT '层级：1-大分类，2-小分类（按 parent_id 推导，与 level 字段脏数据无关）',
    total_count   INT             NOT NULL DEFAULT 0 COMMENT '本轮该分类处理的商品数',
    success_count INT             NOT NULL DEFAULT 0 COMMENT '本轮成功数',
    failed_count  INT             NOT NULL DEFAULT 0 COMMENT '本轮失败数',
    delete_count  INT             NOT NULL DEFAULT 0 COMMENT '其中已删除商品数',
    create_time   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_batch (batch_id),
    KEY idx_batch_level (batch_id, `level`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='ES全量同步轮次-分类聚合明细';


-- ==================== 3. 「重启时自动全量同步」开关 ====================

-- 上一步无结果时再执行：
INSERT INTO system_config
    (group_data, name, config_key, config_value, config_desc, create_time, update_time)
VALUES
    (17, 'ES采集配置', 'es_collect_full_sync_on_boot', 'false',
     '重启时自动全量同步（需重启生效，与「全量同步」开关相互独立）', NOW(), NOW());
