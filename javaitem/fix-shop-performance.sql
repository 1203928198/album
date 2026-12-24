-- ============================================
-- javaitem 店铺首页性能修复：添加缺失索引
-- ============================================

-- 1. shop_info 表：shop_link 字段缺索引（导致 selectByLink 全表扫描 600ms+）
ALTER TABLE shop_info ADD INDEX idx_shop_link (shop_link);

-- 2. shop_link_history 表：shop_link 字段缺索引（导致历史查询 130ms+）
ALTER TABLE shop_link_history ADD INDEX idx_shop_link (shop_link);

-- 3. shop_link_history 表：shop_id 字段也应该建索引（用于关联查询）
ALTER TABLE shop_link_history ADD INDEX idx_shop_id (shop_id);

-- 4. shop_decorate 表：shop_id 字段缺索引
ALTER TABLE shop_decorate ADD INDEX idx_shop_id (shop_id);

-- 5. shop_recommend_product 表：user_id 字段缺索引（导致推荐商品查询变慢）
ALTER TABLE shop_recommend_product ADD INDEX idx_user_id (user_id);

-- 可选：检查索引是否已存在（MySQL 8.0+）
-- SELECT * FROM information_schema.statistics WHERE table_name = 'shop_info' AND column_name = 'shop_link';

-- 执行后可以用 EXPLAIN 验证查询是否使用了索引
-- EXPLAIN SELECT * FROM shop_info WHERE shop_link = 'abc123' LIMIT 1;
