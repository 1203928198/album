-- 迁移 sys_user_address 表结构至代码期望的字段命名
USE ht_db;

-- 如果存在 receiver_name/receiver_phone/district/detail_address 列，则重命名为 name/phone/area/address
SET @exists := (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_user_address' AND column_name='receiver_name');
SET @sql := IF(@exists>0, 'ALTER TABLE sys_user_address CHANGE COLUMN receiver_name name VARCHAR(64) NOT NULL;', 'SELECT 1;');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @exists := (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_user_address' AND column_name='receiver_phone');
SET @sql := IF(@exists>0, 'ALTER TABLE sys_user_address CHANGE COLUMN receiver_phone phone VARCHAR(32) NOT NULL;', 'SELECT 1;');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @exists := (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_user_address' AND column_name='district');
SET @sql := IF(@exists>0, 'ALTER TABLE sys_user_address CHANGE COLUMN district area VARCHAR(64) NOT NULL;', 'SELECT 1;');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @exists := (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_user_address' AND column_name='detail_address');
SET @sql := IF(@exists>0, 'ALTER TABLE sys_user_address CHANGE COLUMN detail_address address VARCHAR(255) NOT NULL;', 'SELECT 1;');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 若无 deleted 列，则新增
SET @exists := (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_user_address' AND column_name='deleted');
SET @sql := IF(@exists=0, 'ALTER TABLE sys_user_address ADD COLUMN deleted TINYINT DEFAULT 0 AFTER update_time;', 'SELECT 1;');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 调整列类型及默认值与期望一致（可多次执行安全）
ALTER TABLE sys_user_address 
  MODIFY COLUMN name VARCHAR(64) NOT NULL,
  MODIFY COLUMN phone VARCHAR(32) NOT NULL,
  MODIFY COLUMN province VARCHAR(64) NULL,
  MODIFY COLUMN city VARCHAR(64) NULL,
  MODIFY COLUMN area VARCHAR(64) NULL,
  MODIFY COLUMN address VARCHAR(255) NOT NULL,
  MODIFY COLUMN is_default TINYINT DEFAULT 0,
  MODIFY COLUMN update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP;

