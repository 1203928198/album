-- 店铺展示风格：three-grid-a 等超过 10 字符；shop.theme 装修串 buildTheme 截到 64。
-- MySQL 8.0 无 ADD COLUMN IF NOT EXISTS，用 information_schema 保证幂等。

SET @ddl = IF(
  EXISTS(SELECT 1 FROM information_schema.COLUMNS
         WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_user_pref'
           AND COLUMN_NAME = 'good_detail_style'),
  'SELECT ''sys_user_pref.good_detail_style exists''',
  'ALTER TABLE `sys_user_pref` ADD COLUMN `good_detail_style` varchar(16) NULL DEFAULT ''style1'' COMMENT ''商品详情页风格 style1|style2'' AFTER `category_sheet_style`');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @ddl = IF(
  EXISTS(SELECT 1 FROM information_schema.COLUMNS
         WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_user_pref'
           AND COLUMN_NAME = 'preview_style'),
  'ALTER TABLE `sys_user_pref` MODIFY COLUMN `preview_style` varchar(32) NULL DEFAULT NULL COMMENT ''店铺商品预览风格''',
  'ALTER TABLE `sys_user_pref` ADD COLUMN `preview_style` varchar(32) NULL DEFAULT NULL COMMENT ''店铺商品预览风格'' AFTER `good_detail_style`');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @ddl = IF(
  EXISTS(SELECT 1 FROM information_schema.COLUMNS
         WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'shop_info'
           AND COLUMN_NAME = 'theme'),
  'ALTER TABLE `shop_info` MODIFY COLUMN `theme` varchar(64) NULL DEFAULT ''default'' COMMENT ''店铺主题/展示风格''',
  'SELECT ''shop_info.theme missing''');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;
