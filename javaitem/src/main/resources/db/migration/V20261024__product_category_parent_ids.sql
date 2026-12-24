-- =============================================================
-- 商品分类：小分类可被多个大分类关联
-- =============================================================
-- 背景：
--   关系原先只存在 product_category.parent_id（单值），一个小分类被某个一级分类
--   关联后，其它一级分类的选择列表里就查不到它，也无法再绑定。
--
-- 方案：
--   新增 parent_ids 存全部父分类 ID（逗号分隔，首个与 parent_id 一致），
--   parent_id 继续作为「主父」保留，供店铺分类树、统计、搬家等既有口径使用。
--   空集合写空串（不写 NULL，否则 MyBatis-Plus 的 NOT_NULL 更新策略清不掉）。
--
-- 执行方式：本工程未集成 Flyway，需在目标库手工执行一次（低峰期）。
--   ALTER 为 ONLINE DDL（ALGORITHM=INPLACE, LOCK=NONE），不阻塞读写。
-- =============================================================

ALTER TABLE product_category
  ADD COLUMN parent_ids varchar(1000) NULL DEFAULT NULL
    COMMENT '关联的全部父分类ID，逗号分隔，首个与 parent_id 一致（主父）'
    AFTER parent_id,
  ALGORITHM=INPLACE, LOCK=NONE;

-- 回填存量单父关系。
-- update_time = update_time 用于抑制 ON UPDATE CURRENT_TIMESTAMP：
-- 分类兜底巡检按 MAX(update_time) 与 ES 文档时间水位比对（阈值 30 分钟），
-- 若回填把 update_time 全部刷新，会被误判为「分类同步停摆」并触发告警。
UPDATE product_category
   SET parent_ids = CAST(parent_id AS CHAR),
       update_time = update_time
 WHERE parent_id IS NOT NULL AND parent_id > 0;