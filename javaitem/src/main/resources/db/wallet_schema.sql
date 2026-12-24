-- 钱包系统数据库建表脚本
-- 创建时间: 2024-01-01
-- 数据库: MySQL 8.0+

-- 创建数据库
CREATE DATABASE IF NOT EXISTS ht_wallet DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

USE ht_wallet;

-- 1. 钱包账户表
CREATE TABLE `wallet_account` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint(20) NOT NULL COMMENT '用户ID',
  `account_type` tinyint(4) NOT NULL COMMENT '账户类型：1-自营账户，2-佣金账户',
  `balance` decimal(15,2) NOT NULL DEFAULT '0.00' COMMENT '账户余额',
  `pending_amount` decimal(15,2) NOT NULL DEFAULT '0.00' COMMENT '待结算金额',
  `frozen_amount` decimal(15,2) NOT NULL DEFAULT '0.00' COMMENT '冻结金额',
  `total_income` decimal(15,2) NOT NULL DEFAULT '0.00' COMMENT '累计收入',
  `total_withdraw` decimal(15,2) NOT NULL DEFAULT '0.00' COMMENT '累计提现',
  `status` tinyint(4) NOT NULL DEFAULT '1' COMMENT '状态：1-正常，0-冻结',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_account_type` (`user_id`, `account_type`),
  KEY `idx_user_id` (`user_id`),
  KEY `idx_account_type` (`account_type`),
  KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='钱包账户表';

-- 2. 银行卡表
CREATE TABLE `bank_card` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint(20) NOT NULL COMMENT '用户ID',
  `bank_name` varchar(100) NOT NULL COMMENT '银行名称',
  `card_number` varchar(30) NOT NULL COMMENT '银行卡号',
  `holder_name` varchar(50) NOT NULL COMMENT '持卡人姓名',
  `id_card_number` varchar(20) NOT NULL COMMENT '持卡人身份证号',
  `phone_number` varchar(20) NOT NULL COMMENT '银行预留手机号',
  `is_default` tinyint(4) NOT NULL DEFAULT '0' COMMENT '是否为默认卡：1-默认，0-非默认',
  `status` tinyint(4) NOT NULL DEFAULT '1' COMMENT '状态：1-正常，0-冻结',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_user_id` (`user_id`),
  KEY `idx_card_number` (`card_number`),
  KEY `idx_is_default` (`is_default`),
  KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='银行卡表';

-- 3. 交易记录表
CREATE TABLE `transaction_record` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint(20) NOT NULL COMMENT '用户ID',
  `account_type` tinyint(4) NOT NULL COMMENT '账户类型：1-自营账户，2-佣金账户',
  `transaction_type` tinyint(4) NOT NULL COMMENT '交易类型：1-收入，2-支出，3-冻结，4-解冻',
  `business_type` tinyint(4) NOT NULL COMMENT '业务类型：1-商品销售，2-佣金收入，3-充值，4-提现，5-退款，6-其他',
  `amount` decimal(15,2) NOT NULL COMMENT '交易金额',
  `before_balance` decimal(15,2) NOT NULL COMMENT '交易前余额',
  `after_balance` decimal(15,2) NOT NULL COMMENT '交易后余额',
  `order_no` varchar(64) DEFAULT NULL COMMENT '关联订单号',
  `description` varchar(255) NOT NULL COMMENT '交易描述',
  `status` tinyint(4) NOT NULL DEFAULT '1' COMMENT '状态：1-成功，0-失败，2-处理中',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_user_id` (`user_id`),
  KEY `idx_account_type` (`account_type`),
  KEY `idx_transaction_type` (`transaction_type`),
  KEY `idx_business_type` (`business_type`),
  KEY `idx_order_no` (`order_no`),
  KEY `idx_create_time` (`create_time`),
  KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='交易记录表';

-- 4. 提现记录表
CREATE TABLE `withdraw_record` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `withdraw_no` varchar(64) NOT NULL COMMENT '提现单号',
  `user_id` bigint(20) NOT NULL COMMENT '用户ID',
  `account_type` tinyint(4) NOT NULL COMMENT '账户类型：1-自营账户，2-佣金账户',
  `amount` decimal(15,2) NOT NULL COMMENT '提现金额',
  `fee` decimal(15,2) NOT NULL DEFAULT '0.00' COMMENT '手续费',
  `actual_amount` decimal(15,2) NOT NULL COMMENT '实际到账金额',
  `bank_card_id` bigint(20) NOT NULL COMMENT '银行卡ID',
  `status` tinyint(4) NOT NULL DEFAULT '1' COMMENT '提现状态：1-申请中，2-审核通过，3-审核拒绝，4-打款中，5-已完成，6-已取消',
  `auditor_id` bigint(20) DEFAULT NULL COMMENT '审核人ID',
  `audit_time` datetime DEFAULT NULL COMMENT '审核时间',
  `audit_remark` varchar(500) DEFAULT NULL COMMENT '审核备注',
  `transfer_time` datetime DEFAULT NULL COMMENT '打款时间',
  `transfer_remark` varchar(500) DEFAULT NULL COMMENT '打款备注',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '申请时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_withdraw_no` (`withdraw_no`),
  KEY `idx_user_id` (`user_id`),
  KEY `idx_account_type` (`account_type`),
  KEY `idx_bank_card_id` (`bank_card_id`),
  KEY `idx_status` (`status`),
  KEY `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='提现记录表';

-- 5. 充值记录表
CREATE TABLE `recharge_record` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `recharge_no` varchar(64) NOT NULL COMMENT '充值单号',
  `user_id` bigint(20) NOT NULL COMMENT '用户ID',
  `amount` decimal(15,2) NOT NULL COMMENT '充值金额',
  `pay_method` tinyint(4) NOT NULL COMMENT '支付方式：1-微信支付，2-支付宝，3-银行卡',
  `third_party_order_no` varchar(64) DEFAULT NULL COMMENT '第三方支付单号',
  `status` tinyint(4) NOT NULL DEFAULT '1' COMMENT '充值状态：1-待支付，2-支付中，3-支付成功，4-支付失败，5-已取消',
  `pay_time` datetime DEFAULT NULL COMMENT '支付时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '申请时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_recharge_no` (`recharge_no`),
  KEY `idx_user_id` (`user_id`),
  KEY `idx_pay_method` (`pay_method`),
  KEY `idx_status` (`status`),
  KEY `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='充值记录表';

-- 6. 系统配置表
CREATE TABLE `system_config` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `config_key` varchar(100) NOT NULL COMMENT '配置键',
  `config_value` text NOT NULL COMMENT '配置值',
  `config_desc` varchar(255) DEFAULT NULL COMMENT '配置描述',
  `status` tinyint(4) NOT NULL DEFAULT '1' COMMENT '状态：1-启用，0-禁用',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_config_key` (`config_key`),
  KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='系统配置表';

-- 插入初始数据
INSERT INTO `system_config` (`config_key`, `config_value`, `config_desc`) VALUES
('withdraw_fee_rate', '0.006', '提现手续费率'),
('withdraw_min_amount', '100.00', '提现最小金额'),
('withdraw_max_amount', '50000.00', '提现最大金额'),
('settlement_cycle', '7', '结算周期（天）'),
('daily_withdraw_limit', '100000.00', '每日提现限额');

-- 创建索引优化查询性能
CREATE INDEX `idx_wallet_user_status` ON `wallet_account` (`user_id`, `status`);
CREATE INDEX `idx_transaction_user_time` ON `transaction_record` (`user_id`, `create_time`);
CREATE INDEX `idx_withdraw_user_status` ON `withdraw_record` (`user_id`, `status`);
CREATE INDEX `idx_recharge_user_status` ON `recharge_record` (`user_id`, `status`);
