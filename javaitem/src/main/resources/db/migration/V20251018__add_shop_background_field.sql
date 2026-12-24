-- 为sys_user表添加店铺背景图字段
-- 迁移版本: V20251018__add_shop_background_field.sql

ALTER TABLE `sys_user` 
ADD COLUMN `shop_background_name` VARCHAR(255) DEFAULT NULL COMMENT '店铺背景图文件名' AFTER `memo`;

-- 回滚语句
-- ALTER TABLE `sys_user` DROP COLUMN `shop_background_name`;


