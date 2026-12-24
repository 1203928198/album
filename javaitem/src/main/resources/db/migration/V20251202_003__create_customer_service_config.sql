-- 客服配置表
CREATE TABLE `customer_service_config` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `service_type` varchar(20) NOT NULL COMMENT '客服类型：QQ, WECHAT, PHONE, EMAIL',
  `service_value` varchar(200) NOT NULL COMMENT '客服信息（QQ号、微信号、手机号、邮箱）',
  `service_name` varchar(50) DEFAULT NULL COMMENT '客服名称',
  `is_enabled` tinyint DEFAULT 1 COMMENT '是否启用：0=禁用，1=启用',
  `sort_order` int DEFAULT 0 COMMENT '排序顺序',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` tinyint DEFAULT 0 COMMENT '逻辑删除：0=正常，1=已删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_service_type` (`service_type`),
  KEY `idx_sort_order` (`sort_order`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='客服配置表';

-- 插入默认客服配置
INSERT INTO `customer_service_config` (`service_type`, `service_value`, `service_name`, `is_enabled`, `sort_order`)
VALUES
  ('QQ', '123456789', 'QQ客服', 1, 1),
  ('WECHAT', 'wxid_abc123', '微信客服', 1, 2),
  ('PHONE', '400-888-8888', '客服热线', 1, 3),
  ('EMAIL', 'service@example.com', '邮箱客服', 1, 4);
