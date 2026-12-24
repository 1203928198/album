-- =============================================================
-- ES 同步统计（管理端「ES同步统计」页）V2 统计口径改造 · 索引
-- =============================================================
-- 背景：
--   统计口径从「单一 ES 聚合」改为「DB 分组为分母 + ES 聚合为分子」，
--   需要按 source_type / category_id 对 sys_product 做分组统计（767 万行 / 17.8 GB）。
--
-- 性能红线（交付文档实测）：
--   COUNT(*) WHERE deleted=0            16,330 ms
--   LIKE '%x%'                         277,097 ms
--   source_type=2 无索引过滤            24,069 ms
-- 因此这里新增覆盖索引，禁止任何整表扫描。
--
-- 执行要求：**低峰期执行**。以下语句均为 ONLINE DDL
--   （ALGORITHM=INPLACE, LOCK=NONE），执行期间不阻塞读写，
--   但 767 万行建索引仍需数分钟 IO，请避开业务高峰。
-- 若不支持 INPLACE（如 MySQL 5.6 且索引过宽），请去掉 ALGORITHM/LOCK 子句重试。
-- =============================================================

-- 1) 按商品类型（source_type）分组统计总数：采集/搬家/一键转存/批量转存/自动转存/手动发布/未标记
--    deleted 前置：所有统计都带 deleted = 0，前置可让优化器直接走覆盖索引
ALTER TABLE sys_product
  ADD INDEX idx_deleted_source_type (deleted, source_type),
  ALGORITHM=INPLACE, LOCK=NONE;

-- 2) 按分类（category_id）分组统计总数 + 分类统计列表回表
--    注：原有 idx_category_id (category_id) 不含 deleted，分组时仍需回表判断 deleted，
--    这里用 (deleted, category_id) 保证「已归类商品数 / 每个分类商品数」为覆盖索引扫描
ALTER TABLE sys_product
  ADD INDEX idx_deleted_category (deleted, category_id),
  ALGORITHM=INPLACE, LOCK=NONE;

-- 3) 用户列表「大分类数 / 小分类数」：product_category 体量小，毫秒级
ALTER TABLE product_category
  ADD INDEX idx_user_level (user_id, level),
  ALGORITHM=INPLACE, LOCK=NONE;

-- =============================================================
-- 校验：确认索引已建立（可选，人工执行）
-- =============================================================
-- SHOW INDEX FROM sys_product WHERE Key_name IN ('idx_deleted_source_type', 'idx_deleted_category');
-- SHOW INDEX FROM product_category WHERE Key_name = 'idx_user_level';
--
-- 执行计划自检（可选，人工执行，确认 key 命中的是本次新增索引）：
-- EXPLAIN SELECT source_type, COUNT(*) FROM sys_product WHERE deleted = 0 GROUP BY source_type;
-- EXPLAIN SELECT category_id, COUNT(*) FROM sys_product WHERE deleted = 0 GROUP BY category_id;
-- EXPLAIN SELECT user_id, level, COUNT(*) FROM product_category GROUP BY user_id, level;
