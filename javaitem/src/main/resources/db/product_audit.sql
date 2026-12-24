-- 商品审核表
CREATE TABLE IF NOT EXISTS `product_audit` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `product_id` bigint(20) NOT NULL COMMENT '商品ID',
  `audit_status` tinyint(1) DEFAULT '0' COMMENT '审核状态：0-待审核，1-审核通过，2-审核拒绝',
  `auditor_id` bigint(20) DEFAULT NULL COMMENT '审核人ID',
  `audit_time` datetime DEFAULT NULL COMMENT '审核时间',
  `audit_comment` varchar(500) DEFAULT NULL COMMENT '审核意见',
  `violation_type` tinyint(1) DEFAULT NULL COMMENT '违规类型：1-标题违规，2-图片违规，3-描述违规，4-价格违规，5-分类违规',
  `violation_reason` text COMMENT '违规原因详情',
  `detection_result` text COMMENT '系统检测结果（JSON格式）',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` tinyint(1) DEFAULT '0' COMMENT '逻辑删除标识：0-未删除，1-已删除',
  PRIMARY KEY (`id`),
  KEY `idx_product_id` (`product_id`),
  KEY `idx_audit_status` (`audit_status`),
  KEY `idx_auditor_id` (`auditor_id`),
  KEY `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品审核记录表';

-- 审核配置表
CREATE TABLE IF NOT EXISTS `audit_config` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `config_key` varchar(100) NOT NULL COMMENT '配置键',
  `config_value` text COMMENT '配置值',
  `config_desc` varchar(255) DEFAULT NULL COMMENT '配置描述',
  `config_type` varchar(50) DEFAULT 'string' COMMENT '配置类型：string,number,boolean,json',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_config_key` (`config_key`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='审核配置表';

-- 插入默认审核配置
INSERT INTO `audit_config` (`config_key`, `config_value`, `config_desc`, `config_type`) VALUES
('auto_audit_enabled', 'true', '是否启用自动审核', 'boolean'),
('sensitive_words_enabled', 'true', '是否启用敏感词检测', 'boolean'),
('image_detection_enabled', 'true', '是否启用图片检测', 'boolean'),
('price_detection_enabled', 'true', '是否启用价格检测', 'boolean'),
('duplicate_detection_enabled', 'false', '是否启用重复内容检测', 'boolean'),
('vip_user_priority', '1', 'VIP用户审核优先级', 'number'),
('normal_user_priority', '2', '普通用户审核优先级', 'number'),
('new_user_priority', '3', '新用户审核优先级', 'number'),
('max_pending_days', '7', '最大待审核天数', 'number'),
('auto_approve_threshold', '0.8', '自动通过阈值', 'number')
ON DUPLICATE KEY UPDATE `config_value` = VALUES(`config_value`);

-- 敏感词表
CREATE TABLE IF NOT EXISTS `sensitive_words` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `word` varchar(100) NOT NULL COMMENT '敏感词',
  `category` varchar(50) DEFAULT NULL COMMENT '分类',
  `level` tinyint(1) DEFAULT '1' COMMENT '等级：1-一般，2-严重，3-严重违规',
  `status` tinyint(1) DEFAULT '1' COMMENT '状态：0-禁用，1-启用',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_word` (`word`),
  KEY `idx_category` (`category`),
  KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='敏感词表';

-- 插入一些示例敏感词
INSERT INTO `sensitive_words` (`word`, `category`, `level`) VALUES
('假货', '商品质量', 2),
('盗版', '版权', 2),
('走私', '违法', 3),
('违禁', '违法', 3),
('毒品', '违法', 3),
('枪支', '违法', 3),
('爆炸', '违法', 3),
('政治', '敏感', 2),
('色情', '违法', 3),
('赌博', '违法', 3),
('最好', '极限词', 1),
('第一', '极限词', 1),
('唯一', '极限词', 1),
('最佳', '极限词', 1),
('最优', '极限词', 1)
ON DUPLICATE KEY UPDATE `category` = VALUES(`category`);

-- 添加商品审核状态字段到商品表（如果不存在）
ALTER TABLE `sys_product` 
ADD COLUMN `audit_status` tinyint(1) DEFAULT '0' COMMENT '审核状态：0-待审核，1-审核通过，2-审核拒绝' AFTER `status`,
ADD INDEX `idx_audit_status` (`audit_status`);