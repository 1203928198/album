-- ============================================================
-- 商品来源用户ID映射表（供应商追溯新增数据源）
-- 背景：products ES 索引数据量巨大，无法新增 source_user_id 字段，
--       故新建独立小表 sys_product_source_user 存储 product_id -> source_user_id 映射。
-- 使用：供应商追溯查询（getSupplierIdsByUserId）优先查本表；ES/MySQL 原有写入逻辑保留。
-- 变更：新增 user_id 字段（商品所属用户，冗余 sys_product.create_user_id），
--       查询时直接按 user_id 过滤，无需再 JOIN sys_product。
-- 变更：source_user_id 由 BIGINT 改为 VARCHAR(512)，存储来源用户信息 JSON 数组字符串，
--       示例：[{"id":"1171","nickname":"小然123"}]（id 为被转存商品的创建用户ID），
--       需同时修改已有字段类型并删除 source_user_id 索引（JSON 字符串无索引价值）。
-- ============================================================

-- 1. 建表（首次执行）
CREATE TABLE IF NOT EXISTS `sys_product_source_user` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `product_id` BIGINT NOT NULL COMMENT '商品ID（对应 sys_product.id）',
  `user_id` BIGINT DEFAULT NULL COMMENT '用户ID（商品所属用户，对应 sys_product.create_user_id）',
  `source_user_id` VARCHAR(512) DEFAULT NULL COMMENT '来源用户信息JSON数组（示例：[{"id":"1171","nickname":"小然123"}]）',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_product_id` (`product_id`),
  KEY `idx_user_id` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品来源用户ID映射表（供应商追溯）';

-- 2. 存量表结构变更（已执行过 1 的表执行）
-- ALTER TABLE `sys_product_source_user`
--   MODIFY COLUMN `source_user_id` VARCHAR(512) DEFAULT NULL COMMENT '来源用户信息JSON数组（示例：[{"id":"1171","nickname":"小然123"}]）',
--   DROP INDEX `idx_source_user_id`;
