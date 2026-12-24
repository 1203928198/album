-- ============================================
-- 数据库字段补充脚本
-- 用于修复实体类与数据库表结构不匹配的问题
-- 创建时间: 2025-12-04
-- ============================================

USE `ht_shop`;

-- 1. 为 user_online_status 表添加缺失的字段
-- 添加 client_type 字段（客户端类型：web/mini_program/app等）
ALTER TABLE `user_online_status`
ADD COLUMN `client_type` VARCHAR(50) NULL COMMENT '客户端类型：web/mini_program/app/h5' AFTER `last_active_time`;

-- 添加 client_info 字段（客户端详细信息，如浏览器UA、小程序版本等）
ALTER TABLE `user_online_status`
ADD COLUMN `client_info` VARCHAR(500) NULL COMMENT '客户端信息（User-Agent、版本号等）' AFTER `client_type`;

-- 为新增字段添加索引（可选，根据查询需求）
-- ALTER TABLE `user_online_status` ADD INDEX `idx_client_type` (`client_type`);

-- ============================================
-- 执行完成后的验证SQL
-- ============================================
-- 查看表结构确认字段已添加
SHOW CREATE TABLE `user_online_status`;

-- 查看字段详情
DESCRIBE `user_online_status`;

-- ============================================
-- 回滚脚本（如需回滚，取消注释执行）
-- ============================================
-- ALTER TABLE `user_online_status` DROP COLUMN `client_type`;
-- ALTER TABLE `user_online_status` DROP COLUMN `client_info`;
