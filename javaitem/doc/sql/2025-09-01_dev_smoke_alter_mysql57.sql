-- MySQL 5.7 兼容版：仅使用 information_schema + 动态SQL，幂等执行
-- 目标库：请先执行 USE ht_db;

-- sys_user.create_time
SET @exists := (SELECT COUNT(*) FROM information_schema.COLUMNS 
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_user' AND COLUMN_NAME = 'create_time');
SET @sql := IF(@exists = 0, 'ALTER TABLE sys_user ADD COLUMN `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT ''创建时间'' AFTER `status`;', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- sys_user.update_time
SET @exists := (SELECT COUNT(*) FROM information_schema.COLUMNS 
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_user' AND COLUMN_NAME = 'update_time');
SET @sql := IF(@exists = 0, 'ALTER TABLE sys_user ADD COLUMN `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT ''更新时间'' AFTER `create_time`;', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- sys_user.openid
SET @exists := (SELECT COUNT(*) FROM information_schema.COLUMNS 
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_user' AND COLUMN_NAME = 'openid');
SET @sql := IF(@exists = 0, 'ALTER TABLE sys_user ADD COLUMN `openid` varchar(64) NOT NULL DEFAULT '''' COMMENT ''微信openid'' AFTER `update_time`;', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- sys_user.unionid
SET @exists := (SELECT COUNT(*) FROM information_schema.COLUMNS 
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_user' AND COLUMN_NAME = 'unionid');
SET @sql := IF(@exists = 0, 'ALTER TABLE sys_user ADD COLUMN `unionid` varchar(64) NULL DEFAULT NULL COMMENT ''微信unionid'' AFTER `openid`;', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- sys_user.avatar_name
SET @exists := (SELECT COUNT(*) FROM information_schema.COLUMNS 
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_user' AND COLUMN_NAME = 'avatar_name');
SET @sql := IF(@exists = 0, 'ALTER TABLE sys_user ADD COLUMN `avatar_name` varchar(128) NULL DEFAULT NULL COMMENT ''头像文件名'' AFTER `unionid`;', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- sys_user.avatar_url
SET @exists := (SELECT COUNT(*) FROM information_schema.COLUMNS 
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_user' AND COLUMN_NAME = 'avatar_url');
SET @sql := IF(@exists = 0, 'ALTER TABLE sys_user ADD COLUMN `avatar_url` varchar(512) NULL DEFAULT NULL COMMENT ''头像URL'' AFTER `avatar_name`;', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- sys_user.gender
SET @exists := (SELECT COUNT(*) FROM information_schema.COLUMNS 
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_user' AND COLUMN_NAME = 'gender');
SET @sql := IF(@exists = 0, 'ALTER TABLE sys_user ADD COLUMN `gender` tinyint NULL DEFAULT 0 COMMENT ''性别：0未知1男2女'' AFTER `avatar_url`;', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- sys_user.country
SET @exists := (SELECT COUNT(*) FROM information_schema.COLUMNS 
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_user' AND COLUMN_NAME = 'country');
SET @sql := IF(@exists = 0, 'ALTER TABLE sys_user ADD COLUMN `country` varchar(64) NOT NULL DEFAULT '''' COMMENT ''国家'' AFTER `gender`;', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- sys_user.province
SET @exists := (SELECT COUNT(*) FROM information_schema.COLUMNS 
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_user' AND COLUMN_NAME = 'province');
SET @sql := IF(@exists = 0, 'ALTER TABLE sys_user ADD COLUMN `province` varchar(64) NOT NULL DEFAULT '''' COMMENT ''省份'' AFTER `country`;', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- sys_user.city
SET @exists := (SELECT COUNT(*) FROM information_schema.COLUMNS 
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_user' AND COLUMN_NAME = 'city');
SET @sql := IF(@exists = 0, 'ALTER TABLE sys_user ADD COLUMN `city` varchar(64) NOT NULL DEFAULT '''' COMMENT ''城市'' AFTER `province`;', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- sys_user.deleted
SET @exists := (SELECT COUNT(*) FROM information_schema.COLUMNS 
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_user' AND COLUMN_NAME = 'deleted');
SET @sql := IF(@exists = 0, 'ALTER TABLE sys_user ADD COLUMN `deleted` tinyint NOT NULL DEFAULT 0 COMMENT ''逻辑删除：0未删1已删'' AFTER `city`;', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- openid 索引
SET @exists := (SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_user' AND INDEX_NAME = 'idx_sys_user_openid');
SET @sql := IF(@exists = 0, 'CREATE INDEX idx_sys_user_openid ON sys_user(`openid`);', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- payment_callback.dead
SET @exists := (SELECT COUNT(*) FROM information_schema.COLUMNS 
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'payment_callback' AND COLUMN_NAME = 'dead');
SET @sql := IF(@exists = 0, 'ALTER TABLE payment_callback ADD COLUMN `dead` tinyint NULL DEFAULT 0 COMMENT ''是否死信'' AFTER `process_result`;', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- payment_callback.last_retry_time
SET @exists := (SELECT COUNT(*) FROM information_schema.COLUMNS 
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'payment_callback' AND COLUMN_NAME = 'last_retry_time');
SET @sql := IF(@exists = 0, 'ALTER TABLE payment_callback ADD COLUMN `last_retry_time` datetime NULL DEFAULT NULL COMMENT ''上次重试时间'' AFTER `dead`;', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- payment_callback.retry_count
SET @exists := (SELECT COUNT(*) FROM information_schema.COLUMNS 
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'payment_callback' AND COLUMN_NAME = 'retry_count');
SET @sql := IF(@exists = 0, 'ALTER TABLE payment_callback ADD COLUMN `retry_count` int NULL DEFAULT 0 COMMENT ''重试次数'' AFTER `last_retry_time`;', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

