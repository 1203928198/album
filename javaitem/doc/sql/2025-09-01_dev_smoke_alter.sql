-- HT 后端 本地联调冒烟最小化结构补齐脚本
-- 目的：
--  1) 支持 /auth/devLogin 直登：sys_user 需存在 openid 等字段
--  2) 减少支付定时任务报错：payment_callback 需存在 dead/last_retry_time/retry_count
-- 注意：先在测试/本地库执行，生产环境请经DBA评审

/* =========================
   方案A：MySQL 8.0+（推荐）
   - 支持 IF NOT EXISTS
   - 一次性执行即可，已幂等
========================= */

-- sys_user 表字段补齐（若不存在则新增）
ALTER TABLE sys_user
  ADD COLUMN IF NOT EXISTS `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间' AFTER `status`,
  ADD COLUMN IF NOT EXISTS `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间' AFTER `create_time`,
  ADD COLUMN IF NOT EXISTS `openid` varchar(64) NOT NULL DEFAULT '' COMMENT '微信openid' AFTER `update_time`,
  ADD COLUMN IF NOT EXISTS `unionid` varchar(64) NULL DEFAULT NULL COMMENT '微信unionid' AFTER `openid`,
  ADD COLUMN IF NOT EXISTS `avatar_name` varchar(128) NULL DEFAULT NULL COMMENT '头像文件名' AFTER `unionid`,
  ADD COLUMN IF NOT EXISTS `avatar_url` varchar(512) NULL DEFAULT NULL COMMENT '头像URL' AFTER `avatar_name`,
  ADD COLUMN IF NOT EXISTS `gender` tinyint NULL DEFAULT 0 COMMENT '性别：0未知1男2女' AFTER `avatar_url`,
  ADD COLUMN IF NOT EXISTS `country` varchar(64) NOT NULL DEFAULT '' COMMENT '国家' AFTER `gender`,
  ADD COLUMN IF NOT EXISTS `province` varchar(64) NOT NULL DEFAULT '' COMMENT '省份' AFTER `country`,
  ADD COLUMN IF NOT EXISTS `city` varchar(64) NOT NULL DEFAULT '' COMMENT '城市' AFTER `province`,
  ADD COLUMN IF NOT EXISTS `deleted` tinyint NOT NULL DEFAULT 0 COMMENT '逻辑删除：0未删1已删' AFTER `city`;

-- （可选）索引补齐
-- MySQL 8.0.21+ 支持 CREATE INDEX IF NOT EXISTS；若版本不支持，请改用信息_schema判断
-- CREATE INDEX IF NOT EXISTS idx_sys_user_openid ON sys_user(openid);

-- payment_callback 表字段补齐（若不存在则新增）
ALTER TABLE payment_callback
  ADD COLUMN IF NOT EXISTS `dead` tinyint NULL DEFAULT 0 COMMENT '是否死信' AFTER `process_result`,
  ADD COLUMN IF NOT EXISTS `last_retry_time` datetime NULL DEFAULT NULL COMMENT '上次重试时间' AFTER `dead`,
  ADD COLUMN IF NOT EXISTS `retry_count` int NULL DEFAULT 0 COMMENT '重试次数' AFTER `last_retry_time`;


/* =========================
   方案B：MySQL 5.7 兼容写法
   - 通过 information_schema 判断后再执行 ALTER
   - 可多次执行，幂等
========================= */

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

-- （可选）为 openid 建索引（MySQL 5.7 无 IF NOT EXISTS，先判断后创建）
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

-- 结束
-- 执行完成后，可再次运行冒烟：
-- 1) POST http://localhost:9999/api/auth/devLogin?openid=dev001&nickname=Augment
-- 2) 将返回的 token 放入 Authorization: Bearer <token>，POST http://localhost:9999/api/auth/validateToken

