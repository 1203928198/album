-- 2026-06-12：为 shop_info 表增加店铺人气基数字段
-- 店铺人气 = 真实访问数 + 店铺基数（若店铺未配置则走全局默认基数）

SET @base_visit_count_exists := (
    SELECT COUNT(*)
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'shop_info'
      AND COLUMN_NAME = 'base_visit_count'
);

SET @alter_sql := IF(
    @base_visit_count_exists = 0,
    'ALTER TABLE `shop_info` ADD COLUMN `base_visit_count` INT(11) NULL DEFAULT NULL COMMENT ''店铺人气基数（用于和真实访问数合并展示）'' AFTER `shop_name`',
    'SELECT ''base_visit_count already exists'' AS message'
);

PREPARE stmt FROM @alter_sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
