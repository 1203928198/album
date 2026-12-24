-- =====================================================
-- 添加用户背景图字段
-- 版本: V1.0.1
-- 日期: 2025-11-30
-- 描述: 为 sys_user 表添加 background_image_name 字段，用于存储用户个人主页背景图
-- =====================================================

-- 添加 background_image_name 字段
ALTER TABLE `sys_user`
ADD COLUMN `background_image_name` VARCHAR(255) NULL DEFAULT NULL COMMENT '背景图文件名'
AFTER `memo`;

-- 添加索引以提高查询性能（可选）
-- CREATE INDEX idx_background_image ON sys_user(background_image_name);

-- 回滚脚本（如需回滚，请手动执行以下语句）
-- ALTER TABLE `sys_user` DROP COLUMN `background_image_name`;
