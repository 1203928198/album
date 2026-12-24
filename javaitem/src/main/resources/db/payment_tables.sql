-- 支付模块数据库表结构设计
-- 基于现有 transaction_record、recharge_record 等表进行支付闭环增强
-- 创建时间: 2025-01-XX
-- 数据库: MySQL 8.0+

USE ht_db;

-- ================== 支付核心表 ==================

-- 1. 支付订单表（核心表）
CREATE TABLE IF NOT EXISTS `payment_order` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `pay_order_no` varchar(64) NOT NULL COMMENT '支付订单号（系统生成）',
  `biz_order_no` varchar(64) NOT NULL COMMENT '业务订单号（关联order_info.order_no）',
  `user_id` bigint(20) NOT NULL COMMENT '付款用户ID',
  `merchant_id` bigint(20) DEFAULT NULL COMMENT '收款商户ID（商家进件后的用户ID）',
  `merchant_no` varchar(64) DEFAULT NULL COMMENT '商户号（进件后的商户号）',
  `payment_amount` decimal(15,2) NOT NULL COMMENT '支付金额',
  `actual_amount` decimal(15,2) DEFAULT NULL COMMENT '实际支付金额（可能有优惠）',
  `currency` varchar(8) DEFAULT 'CNY' COMMENT '币种',
  `pay_method` varchar(32) NOT NULL COMMENT '支付方式：WECHAT_MP,ALIPAY_MP,BALANCE等',
  `pay_scene` varchar(32) DEFAULT NULL COMMENT '支付场景：MINI_PROGRAM,APP,H5,PC等',
  `pay_status` tinyint(4) NOT NULL DEFAULT '1' COMMENT '支付状态：1-待支付，2-支付中，3-支付成功，4-支付失败，5-已关闭，6-已退款',
  `third_pay_no` varchar(128) DEFAULT NULL COMMENT '第三方支付流水号',
  `prepay_id` varchar(128) DEFAULT NULL COMMENT '预支付交易会话标识',
  `pay_params` text COMMENT '支付参数JSON（调起支付所需参数）',
  `pay_time` datetime DEFAULT NULL COMMENT '支付完成时间',
  `expire_time` datetime DEFAULT NULL COMMENT '订单过期时间',
  `notify_url` varchar(255) DEFAULT NULL COMMENT '异步通知地址',
  `return_url` varchar(255) DEFAULT NULL COMMENT '同步跳转地址',
  `subject` varchar(255) DEFAULT NULL COMMENT '支付主题',
  `body` varchar(500) DEFAULT NULL COMMENT '支付描述',
  `attach` varchar(255) DEFAULT NULL COMMENT '附加数据',
  `client_ip` varchar(64) DEFAULT NULL COMMENT '客户端IP',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `callback_count` int(11) DEFAULT '0' COMMENT '回调次数统计',
  `last_callback_time` datetime DEFAULT NULL COMMENT '最后回调时间',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_pay_order_no` (`pay_order_no`),
  KEY `idx_biz_order_no` (`biz_order_no`),
  KEY `idx_user_id` (`user_id`),
  KEY `idx_merchant_id` (`merchant_id`),
  KEY `idx_pay_status` (`pay_status`),
  KEY `idx_pay_method` (`pay_method`),
  KEY `idx_third_pay_no` (`third_pay_no`),
  KEY `idx_create_time` (`create_time`),
  KEY `idx_expire_time` (`expire_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='支付订单表';

-- 2. 支付回调记录表（用于幂等和审计）
CREATE TABLE IF NOT EXISTS `payment_callback` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `pay_order_no` varchar(64) NOT NULL COMMENT '支付订单号',
  `callback_type` varchar(32) NOT NULL COMMENT '回调类型：PAY_SUCCESS,PAY_FAIL,REFUND_SUCCESS等',
  `channel` varchar(32) NOT NULL COMMENT '支付渠道：WECHAT,ALIPAY等',
  `third_pay_no` varchar(128) DEFAULT NULL COMMENT '第三方支付流水号',
  `callback_data` text NOT NULL COMMENT '回调原始数据',
  `signature` varchar(512) DEFAULT NULL COMMENT '回调签名',
  `verify_result` tinyint(4) DEFAULT '0' COMMENT '验签结果：0-未验证，1-验证成功，2-验证失败',
  `process_result` tinyint(4) DEFAULT '0' COMMENT '处理结果：0-未处理，1-处理成功，2-处理失败',
  `process_msg` varchar(500) DEFAULT NULL COMMENT '处理结果消息',
  `retry_count` int NOT NULL DEFAULT 0 COMMENT '重试次数',
  `last_retry_time` datetime DEFAULT NULL COMMENT '最后重试时间',
  `dead` tinyint(1) NOT NULL DEFAULT 0 COMMENT '是否进入死信（不再重试）',
  `client_ip` varchar(64) DEFAULT NULL COMMENT '回调来源IP',
  `user_agent` varchar(500) DEFAULT NULL COMMENT 'User-Agent',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_pay_order_no` (`pay_order_no`),
  KEY `idx_callback_type` (`callback_type`),
  KEY `idx_channel` (`channel`),
  KEY `idx_third_pay_no` (`third_pay_no`),
  KEY `idx_create_time` (`create_time`),
  KEY `idx_verify_result` (`verify_result`),
  KEY `idx_process_result` (`process_result`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='支付回调记录表';

-- 3. 退款订单表
CREATE TABLE IF NOT EXISTS `refund_order` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `refund_no` varchar(64) NOT NULL COMMENT '退款单号',
  `pay_order_no` varchar(64) NOT NULL COMMENT '原支付订单号',
  `biz_order_no` varchar(64) NOT NULL COMMENT '业务订单号',
  `user_id` bigint(20) NOT NULL COMMENT '申请退款用户ID',
  `refund_amount` decimal(15,2) NOT NULL COMMENT '退款金额',
  `refund_reason` varchar(255) DEFAULT NULL COMMENT '退款原因',
  `refund_status` tinyint(4) NOT NULL DEFAULT '1' COMMENT '退款状态：1-申请中，2-退款中，3-退款成功，4-退款失败，5-已关闭',
  `third_refund_no` varchar(128) DEFAULT NULL COMMENT '第三方退款流水号',
  `refund_time` datetime DEFAULT NULL COMMENT '退款完成时间',
  `operator_id` bigint(20) DEFAULT NULL COMMENT '操作人ID（管理员审核）',
  `audit_time` datetime DEFAULT NULL COMMENT '审核时间',
  `audit_remark` varchar(500) DEFAULT NULL COMMENT '审核备注',
  `notify_url` varchar(255) DEFAULT NULL COMMENT '退款通知地址',
  `callback_count` int(11) DEFAULT '0' COMMENT '回调次数统计',
  `last_callback_time` datetime DEFAULT NULL COMMENT '最后回调时间',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_refund_no` (`refund_no`),
  KEY `idx_pay_order_no` (`pay_order_no`),
  KEY `idx_biz_order_no` (`biz_order_no`),
  KEY `idx_user_id` (`user_id`),
  KEY `idx_refund_status` (`refund_status`),
  KEY `idx_third_refund_no` (`third_refund_no`),
  KEY `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='退款订单表';

-- ================== 支付配置表 ==================

-- 4. 支付渠道配置表
CREATE TABLE IF NOT EXISTS `payment_channel_config` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `channel_code` varchar(32) NOT NULL COMMENT '渠道编码：WECHAT_MP,ALIPAY_MP等',
  `channel_name` varchar(100) NOT NULL COMMENT '渠道名称',
  `merchant_no` varchar(64) NOT NULL COMMENT '商户号',
  `app_id` varchar(64) DEFAULT NULL COMMENT '应用ID',
  `app_secret` varchar(255) DEFAULT NULL COMMENT '应用密钥',
  `private_key` text COMMENT '私钥',
  `public_key` text COMMENT '公钥',
  `sign_type` varchar(16) DEFAULT 'RSA2' COMMENT '签名方式',
  `gateway_url` varchar(255) DEFAULT NULL COMMENT '网关地址',
  `notify_url` varchar(255) DEFAULT NULL COMMENT '默认通知地址',
  `is_enabled` tinyint(4) NOT NULL DEFAULT '1' COMMENT '是否启用：0-禁用，1-启用',
  `sort_order` int(11) DEFAULT '0' COMMENT '排序',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_channel_code` (`channel_code`),
  KEY `idx_is_enabled` (`is_enabled`),
  KEY `idx_sort_order` (`sort_order`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='支付渠道配置表';

-- ================== 现有表结构优化 ==================

-- 5. 优化现有 order_info 表，增加支付相关字段
-- 注意：先检查字段是否存在，然后添加
SET @sql = '';
SELECT COUNT(*) INTO @exist FROM information_schema.columns 
WHERE table_schema = 'ht_db' AND table_name = 'order_info' AND column_name = 'pay_order_no';
SET @sql = IF(@exist > 0, 'SELECT "pay_order_no already exists"', 
  'ALTER TABLE `order_info` ADD COLUMN `pay_order_no` varchar(64) DEFAULT NULL COMMENT "支付订单号" AFTER `total_amount`');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SELECT COUNT(*) INTO @exist FROM information_schema.columns 
WHERE table_schema = 'ht_db' AND table_name = 'order_info' AND column_name = 'pay_method';
SET @sql = IF(@exist > 0, 'SELECT "pay_method already exists"', 
  'ALTER TABLE `order_info` ADD COLUMN `pay_method` varchar(32) DEFAULT NULL COMMENT "支付方式" AFTER `pay_order_no`');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SELECT COUNT(*) INTO @exist FROM information_schema.columns 
WHERE table_schema = 'ht_db' AND table_name = 'order_info' AND column_name = 'pay_status';
SET @sql = IF(@exist > 0, 'SELECT "pay_status already exists"', 
  'ALTER TABLE `order_info` ADD COLUMN `pay_status` tinyint(4) DEFAULT 0 COMMENT "支付状态：0-未支付，1-已支付，2-部分退款，3-全额退款" AFTER `pay_method`');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SELECT COUNT(*) INTO @exist FROM information_schema.columns 
WHERE table_schema = 'ht_db' AND table_name = 'order_info' AND column_name = 'refund_amount';
SET @sql = IF(@exist > 0, 'SELECT "refund_amount already exists"', 
  'ALTER TABLE `order_info` ADD COLUMN `refund_amount` decimal(10,2) DEFAULT 0.00 COMMENT "已退款金额" AFTER `pay_status`');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SELECT COUNT(*) INTO @exist FROM information_schema.columns 
WHERE table_schema = 'ht_db' AND table_name = 'order_info' AND column_name = 'refund_time';
SET @sql = IF(@exist > 0, 'SELECT "refund_time already exists"', 
  'ALTER TABLE `order_info` ADD COLUMN `refund_time` datetime DEFAULT NULL COMMENT "退款完成时间" AFTER `refund_amount`');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 为新增字段添加索引（检查是否存在）
SET @sql = (SELECT IF((SELECT COUNT(*) FROM information_schema.statistics 
  WHERE table_schema = 'ht_db' AND table_name = 'order_info' AND index_name = 'idx_pay_order_no') > 0, 
  'SELECT "idx_pay_order_no already exists"', 
  'CREATE INDEX `idx_pay_order_no` ON `order_info` (`pay_order_no`)'));
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = (SELECT IF((SELECT COUNT(*) FROM information_schema.statistics 
  WHERE table_schema = 'ht_db' AND table_name = 'order_info' AND index_name = 'idx_pay_status') > 0, 
  'SELECT "idx_pay_status already exists"', 
  'CREATE INDEX `idx_pay_status` ON `order_info` (`pay_status`)'));
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ================== 初始化数据 ==================

-- 插入支付渠道配置示例数据
INSERT INTO `payment_channel_config` (`channel_code`, `channel_name`, `merchant_no`, `app_id`, `is_enabled`, `sort_order`, `remark`) VALUES
('WECHAT_MP', 'WeChat Mini Program', 'MCH_WECHAT_DEMO', 'wx_app_id_demo', 1, 1, 'WeChat Mini Program Payment'),
('ALIPAY_MP', 'Alipay Mini Program', 'MCH_ALIPAY_DEMO', 'alipay_app_id_demo', 1, 2, 'Alipay Mini Program Payment'),
('BALANCE', 'Balance Payment', 'PLATFORM_WALLET', '', 1, 3, 'Platform Wallet Balance Payment')
ON DUPLICATE KEY UPDATE 
  `channel_name` = VALUES(`channel_name`),
  `update_time` = CURRENT_TIMESTAMP;

-- ================== 创建索引优化 ==================

-- 为支付相关查询创建复合索引
CREATE INDEX `idx_payment_user_status_time` ON `payment_order` (`user_id`, `pay_status`, `create_time`);
CREATE INDEX `idx_payment_merchant_status_time` ON `payment_order` (`merchant_id`, `pay_status`, `create_time`);
CREATE INDEX `idx_callback_order_type_time` ON `payment_callback` (`pay_order_no`, `callback_type`, `create_time`);
CREATE INDEX `idx_refund_user_status_time` ON `refund_order` (`user_id`, `refund_status`, `create_time`);

-- ================== 字段注释说明 ==================
-- payment_order.pay_status 状态流转：
-- 1-待支付 -> 2-支付中 -> 3-支付成功/4-支付失败
-- 3-支付成功 -> 6-已退款（部分或全额）
-- 任何状态 -> 5-已关闭（超时或主动关闭）

-- payment_callback.callback_type 类型说明：
-- PAY_SUCCESS: 支付成功通知
-- PAY_FAIL: 支付失败通知  
-- REFUND_SUCCESS: 退款成功通知
-- REFUND_FAIL: 退款失败通知

-- refund_order.refund_status 状态流转：
-- 1-申请中 -> 2-退款中 -> 3-退款成功/4-退款失败
-- 任何状态 -> 5-已关闭（撤销申请）