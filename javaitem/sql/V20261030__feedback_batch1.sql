-- First batch: apply before deploying the matching backend. MySQL 5.7/8.x.
-- Additive and repeatable; no business data or historical accounts are removed.
SET NAMES utf8mb4;

SET @feedback_batch1_ddl = IF(
  (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_user' AND column_name='auth_version')=0,
  'ALTER TABLE sys_user ADD COLUMN auth_version BIGINT NOT NULL DEFAULT 0 COMMENT ''User session version after password recovery''',
  'SELECT 1');
PREPARE feedback_batch1_stmt FROM @feedback_batch1_ddl;
EXECUTE feedback_batch1_stmt;
DEALLOCATE PREPARE feedback_batch1_stmt;

CREATE TABLE IF NOT EXISTS sys_user_registration_lock (
  identity_key CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY(identity_key)
) ENGINE=InnoDB COMMENT='Locks for automatic registration by hashed verified identity';

CREATE TABLE IF NOT EXISTS sys_product_viewer (
  product_id BIGINT NOT NULL,
  user_id BIGINT NOT NULL,
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY(product_id,user_id),
  KEY idx_product_viewer_user(user_id,product_id)
) ENGINE=InnoDB COMMENT='Explicit product access grants for viewer mode 2';

-- Existing scheduling structure; action 3 changes visibility only, not shelf status.
CREATE TABLE IF NOT EXISTS sys_product_schedule (
  id BIGINT NOT NULL AUTO_INCREMENT,
  product_id BIGINT NOT NULL,
  user_id BIGINT NOT NULL,
  action TINYINT NOT NULL COMMENT '1 publish, 2 unpublish, 3 make public',
  execute_time DATETIME NOT NULL,
  status TINYINT NOT NULL DEFAULT 0,
  fail_reason VARCHAR(500) DEFAULT NULL,
  executed_time DATETIME DEFAULT NULL,
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY(id),
  KEY idx_schedule_due(status,execute_time),
  KEY idx_schedule_owner_product(user_id,product_id,action,status)
) ENGINE=InnoDB;

-- Preflight only: do not auto-merge accounts. Existing username/phone constraints remain.
SET @feedback_batch1_ddl = IF(
  (SELECT COUNT(*) FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='verification_code' AND index_name='idx_feedback_reset_latest')=0,
  'ALTER TABLE verification_code ADD INDEX idx_feedback_reset_latest(phone,code_type,create_time,id)',
  'SELECT 1');
PREPARE feedback_batch1_stmt FROM @feedback_batch1_ddl;
EXECUTE feedback_batch1_stmt;
DEALLOCATE PREPARE feedback_batch1_stmt;

SHOW INDEX FROM sys_user;
