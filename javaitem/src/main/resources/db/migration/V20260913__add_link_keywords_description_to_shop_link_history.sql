-- ============================================================================
-- 迁移版本: V20260913__add_link_keywords_description_to_shop_link_history.sql
-- 背景（需求16）: 实体 ShopLinkHistory 声明了 link_keywords / link_description 两个字段
--   （commit 59b73285「店铺链接增加标题、图标、关键词和描述字段」），但该版本只为实体加了字段，
--   仓库里没有任何 DDL/迁移脚本创建这两个列（doc/sql/ht_db.sql、docs/sql/* 中的建表语句
--   也只有 link_title / link_icon）。
-- 后果: 一旦商家填写关键词/描述，MyBatis-Plus 生成的 INSERT/UPDATE 会带上不存在的列，
--   直接抛 SQLException（Unknown column 'link_keywords'）→ 保存 500；
--   已存在行的清空保存走显式 set（含 null 列）同样会命中缺失列。
-- 处理: 幂等补列（已存在则跳过），长度上限与接口校验保持一致（60/100/200/500）。
-- 说明: 本脚本幂等，可重复执行；执行前可用下面的语句确认是否已存在：
--   SELECT COLUMN_NAME FROM information_schema.COLUMNS
--    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'shop_link_history';
-- ============================================================================

-- 1) link_keywords（≤100，与 POST /shop/update 的校验一致）
SET @ddl := (
    SELECT IF(COUNT(*) = 0,
              'ALTER TABLE `shop_link_history` ADD COLUMN `link_keywords` VARCHAR(100) NULL DEFAULT NULL COMMENT ''相册链接关键词'' AFTER `link_icon`',
              'SELECT ''link_keywords already exists, skipped'' AS migration_note')
      FROM information_schema.COLUMNS
     WHERE TABLE_SCHEMA = DATABASE()
       AND TABLE_NAME = 'shop_link_history'
       AND COLUMN_NAME = 'link_keywords'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 2) link_description（≤200，与 POST /shop/update 的校验一致）
SET @ddl := (
    SELECT IF(COUNT(*) = 0,
              'ALTER TABLE `shop_link_history` ADD COLUMN `link_description` VARCHAR(200) NULL DEFAULT NULL COMMENT ''相册链接描述'' AFTER `link_keywords`',
              'SELECT ''link_description already exists, skipped'' AS migration_note')
      FROM information_schema.COLUMNS
     WHERE TABLE_SCHEMA = DATABASE()
       AND TABLE_NAME = 'shop_link_history'
       AND COLUMN_NAME = 'link_description'
);
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 3) 兜底校验（列已就位后应返回 4 行：link_title / link_icon / link_keywords / link_description）
-- SELECT COLUMN_NAME, COLUMN_TYPE, IS_NULLABLE, COLUMN_COMMENT
--   FROM information_schema.COLUMNS
--  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'shop_link_history'
--  ORDER BY ORDINAL_POSITION;

-- 回滚语句
-- ALTER TABLE `shop_link_history` DROP COLUMN `link_keywords`;
-- ALTER TABLE `shop_link_history` DROP COLUMN `link_description`;
