-- 支付模块数据库表结构 - 简化版
USE ht_db;

-- 支付订单表
CREATE TABLE IF NOT EXISTS `payment_order` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT,
  `pay_order_no` varchar(64) NOT NULL,
  `biz_order_no` varchar(64) NOT NULL,
  `user_id` bigint(20) NOT NULL,
  `merchant_id` bigint(20) DEFAULT NULL,
  `merchant_no` varchar(64) DEFAULT NULL,
  `payment_amount` decimal(15,2) NOT NULL,
  `actual_amount` decimal(15,2) DEFAULT NULL,
  `currency` varchar(8) DEFAULT 'CNY',
  `pay_method` varchar(32) NOT NULL,
  `pay_scene` varchar(32) DEFAULT NULL,
  `pay_status` tinyint(4) NOT NULL DEFAULT 1,
  `third_pay_no` varchar(128) DEFAULT NULL,
  `prepay_id` varchar(128) DEFAULT NULL,
  `pay_params` text,
  `pay_time` datetime DEFAULT NULL,
  `expire_time` datetime DEFAULT NULL,
  `subject` varchar(255) DEFAULT NULL,
  `body` varchar(500) DEFAULT NULL,
  `client_ip` varchar(64) DEFAULT NULL,
  `callback_count` int(11) DEFAULT 0,
  `last_callback_time` datetime DEFAULT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_pay_order_no` (`pay_order_no`),
  KEY `idx_biz_order_no` (`biz_order_no`),
  KEY `idx_user_id` (`user_id`),
  KEY `idx_pay_status` (`pay_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 支付回调记录表
CREATE TABLE IF NOT EXISTS `payment_callback` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT,
  `pay_order_no` varchar(64) NOT NULL,
  `callback_type` varchar(32) NOT NULL,
  `channel` varchar(32) NOT NULL,
  `third_pay_no` varchar(128) DEFAULT NULL,
  `callback_data` text NOT NULL,
  `signature` varchar(512) DEFAULT NULL,
  `verify_result` tinyint(4) DEFAULT 0,
  `process_result` tinyint(4) DEFAULT 0,
  `process_msg` varchar(500) DEFAULT NULL,
  `retry_count` int NOT NULL DEFAULT 0,
  `last_retry_time` datetime DEFAULT NULL,
  `dead` tinyint(1) NOT NULL DEFAULT 0,
  `client_ip` varchar(64) DEFAULT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_pay_order_no` (`pay_order_no`),
  KEY `idx_callback_type` (`callback_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 退款订单表
CREATE TABLE IF NOT EXISTS `refund_order` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT,
  `refund_no` varchar(64) NOT NULL,
  `pay_order_no` varchar(64) NOT NULL,
  `biz_order_no` varchar(64) NOT NULL,
  `user_id` bigint(20) NOT NULL,
  `refund_amount` decimal(15,2) NOT NULL,
  `refund_reason` varchar(255) DEFAULT NULL,
  `refund_status` tinyint(4) NOT NULL DEFAULT 1,
  `third_refund_no` varchar(128) DEFAULT NULL,
  `refund_time` datetime DEFAULT NULL,
  `operator_id` bigint(20) DEFAULT NULL,
  `audit_time` datetime DEFAULT NULL,
  `audit_remark` varchar(500) DEFAULT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_refund_no` (`refund_no`),
  KEY `idx_pay_order_no` (`pay_order_no`),
  KEY `idx_user_id` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 支付渠道配置表
CREATE TABLE IF NOT EXISTS `payment_channel_config` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT,
  `channel_code` varchar(32) NOT NULL,
  `channel_name` varchar(100) NOT NULL,
  `merchant_no` varchar(64) NOT NULL,
  `app_id` varchar(64) DEFAULT NULL,
  `app_secret` varchar(255) DEFAULT NULL,
  `private_key` text,
  `public_key` text,
  `sign_type` varchar(16) DEFAULT 'RSA2',
  `is_enabled` tinyint(4) NOT NULL DEFAULT 1,
  `sort_order` int(11) DEFAULT 0,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_channel_code` (`channel_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 插入初始配置数据
INSERT INTO `payment_channel_config` (`channel_code`, `channel_name`, `merchant_no`, `app_id`, `is_enabled`, `sort_order`) VALUES
('WECHAT_MP', 'WeChat Mini Program', 'MCH_WECHAT_DEMO', 'wx_app_id_demo', 1, 1),
('ALIPAY_MP', 'Alipay Mini Program', 'MCH_ALIPAY_DEMO', 'alipay_app_id_demo', 1, 2),
('BALANCE', 'Balance Payment', 'PLATFORM_WALLET', '', 1, 3)
ON DUPLICATE KEY UPDATE channel_name = VALUES(channel_name);