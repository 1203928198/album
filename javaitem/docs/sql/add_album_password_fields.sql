-- 添加相册访问密码功能所需的数据库字段
-- 执行时间: 2025-12-03
-- 目标表: sys_user

USE `ht_db`;

-- 1. 为sys_user表添加相册访问控制字段
ALTER TABLE `sys_user`
ADD COLUMN `album_visibility` TINYINT NOT NULL DEFAULT 0 COMMENT '相册可见性：0=所有人可见，1=密码访问' AFTER `agent_level`,
ADD COLUMN `album_password` VARCHAR(255) NULL DEFAULT NULL COMMENT '相册访问密码（加密存储）' AFTER `album_visibility`,
ADD INDEX `idx_album_visibility` (`album_visibility`);

-- 2. 注释说明
-- album_visibility:
--   0 = 所有人可见（默认）
--   1 = 密码访问（需要输入密码才能查看相册）
--
-- album_password:
--   使用BCrypt加密存储
--   前端输入4-6位数字
--   NULL表示未设置密码

-- 3. 验证表结构
SELECT
    COLUMN_NAME,
    DATA_TYPE,
    COLUMN_DEFAULT,
    IS_NULLABLE,
    COLUMN_COMMENT
FROM
    INFORMATION_SCHEMA.COLUMNS
WHERE
    TABLE_SCHEMA = 'ht_db'
    AND TABLE_NAME = 'sys_user'
    AND COLUMN_NAME IN ('album_visibility', 'album_password');
