-- 自有域名（相册网址绑定自有域名）部署链路缺表/缺列补齐脚本
-- 背景：ShopDomainDeployTask(@TableName("shop_domain_deploy_task"))、ShopInfo.customDomainDeployStatus
--       等字段在仓库里没有任何建表/加列脚本（doc/sql 的 schema 快照只到 custom_domain_audit_time），
--       如果目标库没手工执行过 DDL，"审核通过 → 写部署任务"这一步会直接抛 SQL 异常，
--       表现为：审核状态变成了 APPROVED，但 shop_domain_deploy_task 没有任何行、
--       custom_domain_deploy_status 也不会变成 PENDING_DEPLOY。
--
-- 本脚本可重复执行（CREATE TABLE IF NOT EXISTS + information_schema 判断后动态 ALTER）。

-- ============================ 1. 部署任务表 ============================
CREATE TABLE IF NOT EXISTS `shop_domain_deploy_task` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `shop_id` bigint NOT NULL COMMENT '店铺ID',
  `user_id` bigint NULL DEFAULT NULL COMMENT '店主用户ID',
  `action` varchar(16) NOT NULL COMMENT 'DEPLOY=部署/更新域名配置 REMOVE=解绑移除域名配置',
  `domain` varchar(255) NOT NULL COMMENT '目标域名',
  `protocol` varchar(8) NOT NULL DEFAULT 'https' COMMENT 'http / https',
  `cert_doc_id` bigint NULL DEFAULT NULL COMMENT 'HTTPS 证书文件ID(sys_doc.id)',
  `private_key_doc_id` bigint NULL DEFAULT NULL COMMENT 'HTTPS 私钥文件ID(sys_doc.id)',
  `status` varchar(16) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/PROCESSING/SUCCESS/FAILED/CANCELLED',
  `worker_id` varchar(64) NULL DEFAULT NULL COMMENT '领取任务的部署器实例',
  `config_version` varchar(32) NULL DEFAULT NULL COMMENT '配置版本号(yyyyMMddHHmmss)，同时作为证书目录名',
  `error_message` varchar(1000) NULL DEFAULT NULL COMMENT '失败原因',
  `retry_count` int NOT NULL DEFAULT 0 COMMENT '重试次数',
  `claimed_time` datetime NULL DEFAULT NULL COMMENT '被领取时间',
  `finished_time` datetime NULL DEFAULT NULL COMMENT '完成时间',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_deploy_task_status` (`status`, `id`),
  KEY `idx_deploy_task_shop` (`shop_id`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='自有域名部署任务（部署器每5秒领取一次）';

-- ============================ 2. shop_info 缺列补齐 ============================
-- MySQL 8.0 不支持 ADD COLUMN IF NOT EXISTS，这里用 information_schema 判断后再动态执行，保证幂等。

SET @ddl = IF(
  EXISTS(SELECT 1 FROM information_schema.COLUMNS
         WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'shop_info'
           AND COLUMN_NAME = 'custom_domain_protocol'),
  'SELECT ''shop_info.custom_domain_protocol exists''',
  'ALTER TABLE `shop_info` ADD COLUMN `custom_domain_protocol` varchar(8) NULL DEFAULT NULL COMMENT ''自有域名协议 http/https'' AFTER `custom_domain`');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @ddl = IF(
  EXISTS(SELECT 1 FROM information_schema.COLUMNS
         WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'shop_info'
           AND COLUMN_NAME = 'custom_domain_cert_doc_id'),
  'SELECT ''shop_info.custom_domain_cert_doc_id exists''',
  'ALTER TABLE `shop_info` ADD COLUMN `custom_domain_cert_doc_id` bigint NULL DEFAULT NULL COMMENT ''HTTPS 证书文件ID'' AFTER `custom_domain_protocol`');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @ddl = IF(
  EXISTS(SELECT 1 FROM information_schema.COLUMNS
         WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'shop_info'
           AND COLUMN_NAME = 'custom_domain_private_key_doc_id'),
  'SELECT ''shop_info.custom_domain_private_key_doc_id exists''',
  'ALTER TABLE `shop_info` ADD COLUMN `custom_domain_private_key_doc_id` bigint NULL DEFAULT NULL COMMENT ''HTTPS 私钥文件ID'' AFTER `custom_domain_cert_doc_id`');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @ddl = IF(
  EXISTS(SELECT 1 FROM information_schema.COLUMNS
         WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'shop_info'
           AND COLUMN_NAME = 'custom_domain_deploy_status'),
  'SELECT ''shop_info.custom_domain_deploy_status exists''',
  'ALTER TABLE `shop_info` ADD COLUMN `custom_domain_deploy_status` varchar(20) NULL DEFAULT NULL COMMENT ''部署状态 PENDING_DEPLOY/ACTIVE/DEPLOY_FAILED'' AFTER `custom_domain_audit_time`');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @ddl = IF(
  EXISTS(SELECT 1 FROM information_schema.COLUMNS
         WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'shop_info'
           AND COLUMN_NAME = 'custom_domain_deploy_reason'),
  'SELECT ''shop_info.custom_domain_deploy_reason exists''',
  'ALTER TABLE `shop_info` ADD COLUMN `custom_domain_deploy_reason` varchar(500) NULL DEFAULT NULL COMMENT ''部署结果说明'' AFTER `custom_domain_deploy_status`');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @ddl = IF(
  EXISTS(SELECT 1 FROM information_schema.COLUMNS
         WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'shop_info'
           AND COLUMN_NAME = 'custom_domain_deploy_time'),
  'SELECT ''shop_info.custom_domain_deploy_time exists''',
  'ALTER TABLE `shop_info` ADD COLUMN `custom_domain_deploy_time` datetime NULL DEFAULT NULL COMMENT ''部署结果时间'' AFTER `custom_domain_deploy_reason`');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 域名占用判断（ShopInfoMapper.selectCount(custom_domain = ?) ）走全表扫描，补一个索引
SET @ddl = IF(
  EXISTS(SELECT 1 FROM information_schema.STATISTICS
         WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'shop_info'
           AND INDEX_NAME = 'idx_custom_domain'),
  'SELECT ''shop_info.idx_custom_domain exists''',
  'ALTER TABLE `shop_info` ADD INDEX `idx_custom_domain` (`custom_domain`)');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;
