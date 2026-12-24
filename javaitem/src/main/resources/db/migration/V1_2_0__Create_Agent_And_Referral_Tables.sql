-- ==========================================
-- 代理商与推荐返佣系统数据库迁移脚本
-- Agent & Referral Commission System Migration
-- 版本: V1.2.0
-- 创建时间: 2025-12-01
-- ==========================================

-- ==================== 代理商相关表 ====================

-- 1. 代理商订单表
CREATE TABLE IF NOT EXISTS `agent_order` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `order_no` VARCHAR(32) NOT NULL COMMENT '订单号',
  `user_id` BIGINT NOT NULL COMMENT '用户ID',
  `package_id` BIGINT NOT NULL COMMENT '代理商套餐ID',
  `package_name` VARCHAR(100) NOT NULL COMMENT '套餐名称',
  `order_amount` DECIMAL(10,2) NOT NULL DEFAULT 0.00 COMMENT '订单金额',
  `discount_amount` DECIMAL(10,2) DEFAULT 0.00 COMMENT '折扣金额',
  `actual_amount` DECIMAL(10,2) NOT NULL DEFAULT 0.00 COMMENT '实付金额',
  `payment_method` TINYINT DEFAULT 1 COMMENT '支付方式：1=微信，2=支付宝，3=余额',
  `payment_status` TINYINT DEFAULT 0 COMMENT '支付状态：0=待支付，1=已支付，2=已取消',
  `payment_time` DATETIME DEFAULT NULL COMMENT '支付时间',
  `order_status` TINYINT DEFAULT 0 COMMENT '订单状态：0=待支付，1=已完成，2=已取消',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` TINYINT DEFAULT 0 COMMENT '逻辑删除：0=未删除，1=已删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_order_no` (`order_no`),
  KEY `idx_user_id` (`user_id`),
  KEY `idx_package_id` (`package_id`),
  KEY `idx_payment_status` (`payment_status`),
  KEY `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='代理商订单表';

-- 2. 代理商卡密库存表
CREATE TABLE IF NOT EXISTS `agent_card_inventory` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` BIGINT NOT NULL COMMENT '代理商用户ID',
  `card_package_id` BIGINT NOT NULL COMMENT '会员套餐ID',
  `package_name` VARCHAR(100) NOT NULL COMMENT '套餐名称',
  `card_no` VARCHAR(50) NOT NULL COMMENT '卡密号',
  `card_password` VARCHAR(50) NOT NULL COMMENT '卡密密码',
  `source_type` TINYINT DEFAULT 1 COMMENT '来源类型：1=购买套餐赠送，2=批量购买',
  `source_order_no` VARCHAR(32) DEFAULT NULL COMMENT '来源订单号',
  `status` TINYINT DEFAULT 0 COMMENT '状态：0=未使用，1=已使用，2=已赠送，3=已过期',
  `discount_price` DECIMAL(10,2) DEFAULT NULL COMMENT '批发折扣价',
  `original_price` DECIMAL(10,2) DEFAULT NULL COMMENT '原价',
  `used_by_user_id` BIGINT DEFAULT NULL COMMENT '使用者用户ID',
  `used_time` DATETIME DEFAULT NULL COMMENT '使用时间',
  `expire_time` DATETIME DEFAULT NULL COMMENT '过期时间',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_card_no` (`card_no`),
  KEY `idx_user_id` (`user_id`),
  `idx_status` (`status`),
  KEY `idx_card_package_id` (`card_package_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='代理商卡密库存表';

-- 3. 卡密使用记录表
CREATE TABLE IF NOT EXISTS `card_use_record` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `card_id` BIGINT NOT NULL COMMENT '卡密ID',
  `card_no` VARCHAR(50) NOT NULL COMMENT '卡密号',
  `agent_user_id` BIGINT DEFAULT NULL COMMENT '代理商用户ID',
  `use_user_id` BIGINT NOT NULL COMMENT '使用者用户ID',
  `package_id` BIGINT NOT NULL COMMENT '套餐ID',
  `package_name` VARCHAR(100) NOT NULL COMMENT '套餐名称',
  `duration_days` INT DEFAULT 0 COMMENT '开通天数',
  `use_type` TINYINT DEFAULT 1 COMMENT '使用类型：1=自己使用，2=代理商赠送',
  `use_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '使用时间',
  `expire_time` DATETIME DEFAULT NULL COMMENT '到期时间',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`id`),
  KEY `idx_card_no` (`card_no`),
  KEY `idx_agent_user_id` (`agent_user_id`),
  KEY `idx_use_user_id` (`use_user_id`),
  KEY `idx_use_time` (`use_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='卡密使用记录表';

-- ==================== 推荐返佣相关表 ====================

-- 4. 用户推荐关系表
CREATE TABLE IF NOT EXISTS `user_referral` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` BIGINT NOT NULL COMMENT '用户ID（下级）',
  `referrer_id` BIGINT NOT NULL COMMENT '推荐人ID（上级）',
  `referral_source` TINYINT DEFAULT 1 COMMENT '推荐来源：1=邀请链接，2=店铺分享链接，3=二维码',
  `invite_code` VARCHAR(50) DEFAULT NULL COMMENT '邀请码',
  `shop_id` BIGINT DEFAULT NULL COMMENT '店铺ID（如果通过店铺链接）',
  `referral_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '推荐时间',
  `first_purchase_time` DATETIME DEFAULT NULL COMMENT '首次购买时间',
  `total_commission` DECIMAL(10,2) DEFAULT 0.00 COMMENT '累计返佣金额',
  `status` TINYINT DEFAULT 1 COMMENT '状态：1=有效，2=无效',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_id` (`user_id`),
  KEY `idx_referrer_id` (`referrer_id`),
  KEY `idx_referral_time` (`referral_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户推荐关系表';

-- 5. 返佣配置表
CREATE TABLE IF NOT EXISTS `referral_config` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `config_type` TINYINT NOT NULL COMMENT '配置类型：1=会员返佣，2=交易手续费返佣',
  `config_name` VARCHAR(100) NOT NULL COMMENT '配置名称',
  `package_id` BIGINT DEFAULT NULL COMMENT '会员套餐ID（会员返佣用）',
  `commission_rate` DECIMAL(5,4) NOT NULL DEFAULT 0.0000 COMMENT '返佣比例（0-1之间，0.3表示30%）',
  `max_commission` DECIMAL(10,2) DEFAULT NULL COMMENT '单笔最高返佣金额',
  `min_commission` DECIMAL(10,2) DEFAULT 0.01 COMMENT '单笔最低返佣金额',
  `valid_days` INT DEFAULT 180 COMMENT '有效天数（下级注册后多少天内有效）',
  `settlement_type` TINYINT DEFAULT 1 COMMENT '结算类型：1=实时结算，2=延迟结算',
  `settlement_days` INT DEFAULT 0 COMMENT '结算延迟天数',
  `status` TINYINT DEFAULT 1 COMMENT '状态：0=禁用，1=启用',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注说明',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_config_type` (`config_type`),
  KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='返佣配置表';

-- 6. 返佣记录表
CREATE TABLE IF NOT EXISTS `commission_record` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `record_no` VARCHAR(32) NOT NULL COMMENT '记录编号',
  `referrer_id` BIGINT NOT NULL COMMENT '推荐人ID（获得返佣者）',
  `user_id` BIGINT NOT NULL COMMENT '下级用户ID',
  `commission_type` TINYINT NOT NULL COMMENT '返佣类型：1=会员返佣，2=交易手续费返佣',
  `source_order_no` VARCHAR(32) NOT NULL COMMENT '来源订单号',
  `package_id` BIGINT DEFAULT NULL COMMENT '套餐ID（会员返佣用）',
  `order_amount` DECIMAL(10,2) NOT NULL DEFAULT 0.00 COMMENT '订单金额',
  `commission_rate` DECIMAL(5,4) NOT NULL DEFAULT 0.0000 COMMENT '返佣比例',
  `commission_amount` DECIMAL(10,2) NOT NULL DEFAULT 0.00 COMMENT '返佣金额',
  `settlement_status` TINYINT DEFAULT 0 COMMENT '结算状态：0=待结算，1=已结算，2=已取消',
  `settlement_time` DATETIME DEFAULT NULL COMMENT '结算时间',
  `cancel_reason` VARCHAR(500) DEFAULT NULL COMMENT '取消原因',
  `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_record_no` (`record_no`),
  KEY `idx_referrer_id` (`referrer_id`),
  KEY `idx_user_id` (`user_id`),
  KEY `idx_source_order_no` (`source_order_no`),
  KEY `idx_settlement_status` (`settlement_status`),
  KEY `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='返佣记录表';

-- 7. 返佣公告表
CREATE TABLE IF NOT EXISTS `referral_announcement` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `title` VARCHAR(200) NOT NULL COMMENT '公告标题',
  `content` TEXT NOT NULL COMMENT '公告内容',
  `announcement_type` TINYINT DEFAULT 1 COMMENT '公告类型：1=系统公告，2=规则说明',
  `sort_order` INT DEFAULT 0 COMMENT '排序',
  `status` TINYINT DEFAULT 1 COMMENT '状态：0=禁用，1=启用',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_status` (`status`),
  KEY `idx_sort_order` (`sort_order`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='返佣公告表';

-- ==================== 表结构修改 ====================

-- 为用户表添加邀请码字段
ALTER TABLE `sys_user`
ADD COLUMN `invite_code` VARCHAR(50) DEFAULT NULL COMMENT '邀请码' AFTER `vip_expire_time`,
ADD COLUMN `is_agent` TINYINT DEFAULT 0 COMMENT '是否代理商：0=否，1=是' AFTER `is_vip`,
ADD COLUMN `agent_level` TINYINT DEFAULT 0 COMMENT '代理商等级：0=非代理商，1-5=代理商等级' AFTER `is_agent`,
ADD UNIQUE KEY `uk_invite_code` (`invite_code`);

-- ==================== 初始数据插入 ====================

-- 插入默认返佣配置
INSERT INTO `referral_config` (`config_type`, `config_name`, `package_id`, `commission_rate`, `max_commission`, `valid_days`, `settlement_type`, `status`, `remark`)
VALUES
(1, '会员套餐默认返佣', NULL, 0.3000, 100.00, 180, 1, 1, '邀请好友购买会员套餐可获得实付金额30%的返佣'),
(2, '交易手续费返佣', NULL, 0.0500, NULL, 180, 1, 1, '下级用户交易手续费的5%作为返佣');

-- 插入默认返佣公告
INSERT INTO `referral_announcement` (`title`, `content`, `announcement_type`, `sort_order`, `status`)
VALUES
('推荐返佣规则说明', '1. 邀请好友注册并购买会员，您可获得最高30%的现金返佣\n2. 好友通过您的店铺链接注册，也算您的下级客户\n3. 返佣有效期为注册后180天内\n4. 返佣实时到账，可随时提现', 2, 1, 1),
('会员返佣说明', '好友购买会员套餐后，您将获得实付金额的30%作为返佣，最高100元/笔', 2, 2, 1);

-- ==========================================
-- 迁移脚本结束
-- ==========================================
