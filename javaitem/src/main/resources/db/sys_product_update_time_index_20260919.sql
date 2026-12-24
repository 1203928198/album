-- ============================================================================
-- sys_product 的 update_time 单列索引
-- —— 「ES 采集兜底巡检」的「更新时间水位」增强项（可选，非必需）
--
-- 【背景】
--   CanalEsFallbackTask 的兜底巡检默认只比对主键水位 MAX(id)，只能发现
--   「新增被漏」，发现不了「已有商品的更新被漏」。
--
--   要覆盖后者，需要数据库侧能低成本取 MAX(update_time)。但 sys_product 现有索引
--       idx_product_stats_update_time (create_user_id, status, deleted, update_time)
--   以 create_user_id 打头，不满足 MAX(update_time) 的索引优化条件；
--   未建索引时执行 SELECT MAX(update_time) 会全表扫描 769 万行 / 17.8GB。
--
-- 【使用方式】
--   1) 低峰期手动执行本脚本建索引；
--   2) 把 CanalEsFallbackTask.UPDATE_TIME_WATERMARK_ENABLED 置为 true 后重新部署；
--   3) 若不打算开启该增强项（仅靠主键水位即可满足需求），可完全跳过本脚本。
-- ============================================================================

CREATE INDEX idx_product_update_time ON sys_product (update_time);

