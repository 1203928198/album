-- 自动清理配置：支持按类别定时清理（孤立/重复/含视频/上游已下架/近N月无浏览）
-- cleanup_categories 为空时兼容旧逻辑（仅按月清理图文）
ALTER TABLE storage_auto_cleanup_config
    ADD COLUMN cleanup_categories VARCHAR(64) NOT NULL DEFAULT '' COMMENT '定时清理类别JSON数组: orphan/duplicate/has_video/upstream_delisted/no_view，空=旧逻辑',
    ADD COLUMN no_view_months INT NOT NULL DEFAULT 6 COMMENT '近N个月无浏览类别阈值';
