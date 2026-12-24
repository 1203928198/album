-- 数据库迁移脚本：将商品表的desc字段重命名为description
-- 执行前请备份数据库

-- 1. 添加新字段
ALTER TABLE `sys_product` ADD COLUMN `description` text COMMENT '商品描述' AFTER `name`;

-- 2. 将旧数据复制到新字段（如果desc字段存在且有数据）
-- 注意：如果desc字段不存在，这一步会报错，可以忽略
UPDATE `sys_product` SET `description` = `desc` WHERE `desc` IS NOT NULL;

-- 3. 删除旧字段
ALTER TABLE `sys_product` DROP COLUMN `desc`;

-- 4. 验证表结构
DESCRIBE `sys_product`;
