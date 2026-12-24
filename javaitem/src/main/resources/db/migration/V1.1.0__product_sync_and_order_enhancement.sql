-- =====================================================
-- 商品同步和订单管理增强
-- 版本: V1.1.0
-- 日期: 2025-11-30
-- 描述: 添加商品同步任务表、订单平台介入表、完善订单状态
-- =====================================================

-- 1. 商品同步任务表
CREATE TABLE IF NOT EXISTS `product_sync_task` (
  `id` BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '任务ID',
  `task_no` VARCHAR(32) UNIQUE NOT NULL COMMENT '任务编号',
  `user_id` BIGINT NOT NULL COMMENT '用户ID',
  `source_type` VARCHAR(20) NOT NULL COMMENT '来源类型: taobao, pinduoduo, 1688, generic',
  `source_url` VARCHAR(500) NOT NULL COMMENT '来源URL',
  `total_count` INT DEFAULT 0 COMMENT '总数量',
  `success_count` INT DEFAULT 0 COMMENT '成功数量',
  `failed_count` INT DEFAULT 0 COMMENT '失败数量',
  `status` TINYINT DEFAULT 0 COMMENT '状态: 0-待处理, 1-处理中, 2-成功, 3-部分失败, 4-失败',
  `price_strategy` VARCHAR(50) COMMENT '加价策略: fixed_10, percent_20, range_10_50',
  `error_message` TEXT COMMENT '错误信息',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  INDEX `idx_user_id` (`user_id`),
  INDEX `idx_task_no` (`task_no`),
  INDEX `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品同步任务表';

-- 2. 商品解析结果表
CREATE TABLE IF NOT EXISTS `product_parse_result` (
  `id` BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT 'ID',
  `task_id` BIGINT NOT NULL COMMENT '任务ID',
  `source_url` VARCHAR(500) NOT NULL COMMENT '来源URL',
  `product_title` VARCHAR(200) COMMENT '商品标题',
  `product_desc` TEXT COMMENT '商品描述',
  `original_price` DECIMAL(10,2) COMMENT '原价',
  `final_price` DECIMAL(10,2) COMMENT '最终价格（应用策略后）',
  `main_image` VARCHAR(500) COMMENT '主图URL',
  `detail_images` TEXT COMMENT '详情图URL列表（JSON）',
  `specs` TEXT COMMENT '规格数据（JSON）',
  `stock` INT DEFAULT 0 COMMENT '库存',
  `parse_status` TINYINT DEFAULT 0 COMMENT '解析状态: 0-待解析, 1-解析中, 2-成功, 3-失败',
  `sync_status` TINYINT DEFAULT 0 COMMENT '同步状态: 0-待同步, 1-同步中, 2-成功, 3-失败',
  `product_id` BIGINT COMMENT '同步后的商品ID',
  `error_message` TEXT COMMENT '错误信息',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  INDEX `idx_task_id` (`task_id`),
  INDEX `idx_product_id` (`product_id`),
  INDEX `idx_parse_status` (`parse_status`),
  INDEX `idx_sync_status` (`sync_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品解析结果表';

-- 3. 订单平台介入表
CREATE TABLE IF NOT EXISTS `order_intervention` (
  `id` BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '介入ID',
  `intervention_no` VARCHAR(32) UNIQUE NOT NULL COMMENT '介入编号',
  `order_no` VARCHAR(32) NOT NULL COMMENT '订单号',
  `order_id` BIGINT NOT NULL COMMENT '订单ID',
  `applicant_id` BIGINT NOT NULL COMMENT '申请人ID (买家或卖家)',
  `applicant_type` TINYINT NOT NULL COMMENT '申请人类型: 1-买家, 2-卖家',
  `reason_type` VARCHAR(50) NOT NULL COMMENT '介入原因类型',
  `reason_desc` TEXT COMMENT '介入原因描述',
  `evidence_images` TEXT COMMENT '证据图片（JSON数组）',
  `evidence_desc` TEXT COMMENT '证据说明',
  `status` TINYINT DEFAULT 0 COMMENT '状态: 0-待受理, 1-受理中, 2-判决中, 3-已判决',
  `handler_admin_id` BIGINT COMMENT '处理管理员ID',
  `judgment_result` TINYINT COMMENT '判决结果: 1-支持买家, 2-支持卖家, 3-各退一步',
  `judgment_desc` TEXT COMMENT '判决说明',
  `judgment_time` DATETIME COMMENT '判决时间',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  INDEX `idx_intervention_no` (`intervention_no`),
  INDEX `idx_order_no` (`order_no`),
  INDEX `idx_order_id` (`order_id`),
  INDEX `idx_applicant` (`applicant_id`, `applicant_type`),
  INDEX `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='订单平台介入表';

-- 4. 订单状态变更日志表
CREATE TABLE IF NOT EXISTS `order_state_log` (
  `id` BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT 'ID',
  `order_id` BIGINT NOT NULL COMMENT '订单ID',
  `order_no` VARCHAR(32) NOT NULL COMMENT '订单号',
  `from_status` TINYINT NOT NULL COMMENT '原状态',
  `to_status` TINYINT NOT NULL COMMENT '目标状态',
  `operator_id` BIGINT COMMENT '操作人ID',
  `operator_type` TINYINT COMMENT '操作人类型: 1-买家, 2-卖家, 3-系统, 4-管理员',
  `remark` VARCHAR(500) COMMENT '备注',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  INDEX `idx_order_id` (`order_id`),
  INDEX `idx_order_no` (`order_no`),
  INDEX `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='订单状态变更日志表';

-- 5. 退款订单表（完善）
CREATE TABLE IF NOT EXISTS `refund_order` (
  `id` BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '退款ID',
  `refund_no` VARCHAR(32) UNIQUE NOT NULL COMMENT '退款编号',
  `order_no` VARCHAR(32) NOT NULL COMMENT '订单号',
  `order_id` BIGINT NOT NULL COMMENT '订单ID',
  `user_id` BIGINT NOT NULL COMMENT '买家ID',
  `seller_id` BIGINT NOT NULL COMMENT '卖家ID',
  `refund_type` TINYINT NOT NULL COMMENT '退款类型: 1-仅退款, 2-退货退款',
  `refund_reason` VARCHAR(200) COMMENT '退款原因',
  `refund_amount` DECIMAL(10,2) NOT NULL COMMENT '退款金额',
  `evidence_images` TEXT COMMENT '证据图片（JSON）',
  `description` TEXT COMMENT '退款说明',
  `status` TINYINT DEFAULT 0 COMMENT '状态: 0-申请中, 1-同意, 2-拒绝, 3-退款中, 4-已退款',
  `seller_response` VARCHAR(500) COMMENT '卖家回复',
  `seller_response_time` DATETIME COMMENT '卖家回复时间',
  `refund_time` DATETIME COMMENT '退款完成时间',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  INDEX `idx_refund_no` (`refund_no`),
  INDEX `idx_order_no` (`order_no`),
  INDEX `idx_user_id` (`user_id`),
  INDEX `idx_seller_id` (`seller_id`),
  INDEX `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='退款订单表';

-- 6. 为order_info表添加version字段（乐观锁）
ALTER TABLE `order_info` ADD COLUMN IF NOT EXISTS `version` INT DEFAULT 0 COMMENT '版本号（乐观锁）' AFTER `order_status`;

-- 回滚脚本（如需回滚，请手动执行以下语句）
-- DROP TABLE IF EXISTS `product_sync_task`;
-- DROP TABLE IF EXISTS `product_parse_result`;
-- DROP TABLE IF EXISTS `order_intervention`;
-- DROP TABLE IF EXISTS `order_state_log`;
-- DROP TABLE IF EXISTS `refund_order`;
-- ALTER TABLE `order_info` DROP COLUMN `version`;
