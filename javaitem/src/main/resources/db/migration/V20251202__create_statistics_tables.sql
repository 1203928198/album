-- 用户访问日志表
CREATE TABLE IF NOT EXISTS `user_visit_log` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint DEFAULT NULL COMMENT '用户ID（未登录为NULL）',
  `visit_type` tinyint NOT NULL COMMENT '访问类型：1=浏览商品，2=浏览店铺，3=浏览动态',
  `target_id` bigint DEFAULT NULL COMMENT '目标ID（商品ID、店铺ID、动态ID）',
  `page_url` varchar(500) DEFAULT NULL COMMENT '访问页面URL',
  `referrer_url` varchar(500) DEFAULT NULL COMMENT '来源URL',
  `device_type` varchar(50) DEFAULT NULL COMMENT '设备类型',
  `ip_address` varchar(50) DEFAULT NULL COMMENT 'IP地址',
  `user_agent` varchar(500) DEFAULT NULL COMMENT '用户代理',
  `visit_date` date NOT NULL COMMENT '访问日期',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_user_id` (`user_id`),
  KEY `idx_visit_date` (`visit_date`),
  KEY `idx_target` (`visit_type`, `target_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户访问日志表';

-- 用户访问统计表（按日期聚合）
CREATE TABLE IF NOT EXISTS `user_visit_stats` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `stat_date` date NOT NULL COMMENT '统计日期',
  `visit_user_count` int DEFAULT 0 COMMENT '访问人数（UV）',
  `visit_count` int DEFAULT 0 COMMENT '访问次数（PV）',
  `new_user_count` int DEFAULT 0 COMMENT '新用户数',
  `avg_visit_duration` int DEFAULT 0 COMMENT '平均访问时长（秒）',
  `bounce_rate` decimal(5,2) DEFAULT 0.00 COMMENT '跳出率',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_stat_date` (`stat_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户访问统计表';

-- 分享日志表
CREATE TABLE IF NOT EXISTS `share_log` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '分享用户ID',
  `share_type` tinyint NOT NULL COMMENT '分享类型：1=商品，2=店铺，3=动态，4=邀请码',
  `share_target` varchar(20) NOT NULL COMMENT '分享目标：WECHAT=微信好友，MOMENTS=朋友圈，QQ，QZONE，WEIBO',
  `target_id` bigint DEFAULT NULL COMMENT '目标ID',
  `share_url` varchar(500) DEFAULT NULL COMMENT '分享链接',
  `share_title` varchar(200) DEFAULT NULL COMMENT '分享标题',
  `share_desc` varchar(500) DEFAULT NULL COMMENT '分享描述',
  `share_image` varchar(500) DEFAULT NULL COMMENT '分享图片',
  `is_successful` tinyint DEFAULT 1 COMMENT '是否成功：1=是，0=否',
  `click_count` int DEFAULT 0 COMMENT '点击次数',
  `share_date` date NOT NULL COMMENT '分享日期',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_user_id` (`user_id`),
  KEY `idx_share_date` (`share_date`),
  KEY `idx_share_target` (`share_target`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='分享日志表';

-- 分享统计表（按日期聚合）
CREATE TABLE IF NOT EXISTS `share_stats` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `stat_date` date NOT NULL COMMENT '统计日期',
  `total_share_count` int DEFAULT 0 COMMENT '总分享次数',
  `moments_share_count` int DEFAULT 0 COMMENT '朋友圈分享次数',
  `wechat_share_count` int DEFAULT 0 COMMENT '微信好友分享次数',
  `qq_share_count` int DEFAULT 0 COMMENT 'QQ分享次数',
  `share_user_count` int DEFAULT 0 COMMENT '分享人数',
  `total_click_count` int DEFAULT 0 COMMENT '总点击次数',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_stat_date` (`stat_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='分享统计表';

-- 售后投诉表
CREATE TABLE IF NOT EXISTS `order_complaint` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `complaint_no` varchar(50) NOT NULL COMMENT '投诉单号',
  `order_id` bigint NOT NULL COMMENT '订单ID',
  `order_no` varchar(50) NOT NULL COMMENT '订单号',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `shop_id` bigint DEFAULT NULL COMMENT '店铺ID',
  `complaint_type` tinyint NOT NULL COMMENT '投诉类型：1=商品质量，2=物流问题，3=服务态度，4=虚假宣传，5=其他',
  `complaint_reason` varchar(500) NOT NULL COMMENT '投诉原因',
  `complaint_images` text COMMENT '投诉图片（JSON数组）',
  `refund_amount` decimal(10,2) DEFAULT NULL COMMENT '申请退款金额',
  `status` tinyint DEFAULT 1 COMMENT '状态：1=待处理，2=处理中，3=已判决，4=已关闭',
  `judge_result` tinyint DEFAULT NULL COMMENT '判决结果：1=买家胜诉，2=卖家胜诉，3=部分退款',
  `judge_reason` varchar(500) DEFAULT NULL COMMENT '判决理由',
  `judge_user_id` bigint DEFAULT NULL COMMENT '判决人ID',
  `judge_time` datetime DEFAULT NULL COMMENT '判决时间',
  `contact_phone` varchar(20) DEFAULT NULL COMMENT '联系电话',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_complaint_no` (`complaint_no`),
  KEY `idx_order_id` (`order_id`),
  KEY `idx_user_id` (`user_id`),
  KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='售后投诉表';
