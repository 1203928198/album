-- 商品表
CREATE TABLE `sys_product` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `name` varchar(200) NOT NULL COMMENT '商品名称',
  `description` text COMMENT '商品描述',
  `image_list` json COMMENT '商品图片列表',
  `detail_list` json COMMENT '商品详情图列表',
  `viewer` varchar(100) DEFAULT NULL COMMENT '谁可以看',
  `category_list` json COMMENT '标签分类列表',
  `source_list` json COMMENT '来源列表',
  `barcode` varchar(100) DEFAULT NULL COMMENT '条形码',
  `product_code` varchar(100) DEFAULT NULL COMMENT '货号',
  `delivery_method` varchar(10) DEFAULT 'a' COMMENT '发货方式：a-固定值，b-包邮，c-根据买家距离估算',
  `fixed_price` decimal(10,2) DEFAULT '0.00' COMMENT '固定运费',
  `price` decimal(10,2) DEFAULT '0.00' COMMENT '售价',
  `price_type` int(1) DEFAULT '1' COMMENT '售价可见性类型：1-公开，2-私密，3-部分可见，4-不给谁看',
  `price_users` json COMMENT '售价可见用户列表',
  `price1` decimal(10,2) DEFAULT '0.00' COMMENT '拿货价',
  `price1_type` int(1) DEFAULT '2' COMMENT '拿货价可见性类型',
  `price1_users` json COMMENT '拿货价可见用户列表',
  `price2` decimal(10,2) DEFAULT '0.00' COMMENT '批发价',
  `price2_type` int(1) DEFAULT '1' COMMENT '批发价可见性类型',
  `price2_users` json COMMENT '批发价可见用户列表',
  `price3` decimal(10,2) DEFAULT '0.00' COMMENT '打包价',
  `price3_type` int(1) DEFAULT '1' COMMENT '打包价可见性类型',
  `price3_users` json COMMENT '打包价可见用户列表',
  `price4` decimal(10,2) DEFAULT '0.00' COMMENT '代发价',
  `price4_type` int(1) DEFAULT '1' COMMENT '代发价可见性类型',
  `price4_users` json COMMENT '代发价可见用户列表',
  `price_markup_type` varchar(20) DEFAULT 'fixed' COMMENT '加价类型：fixed-固定值，ratio-按比例',
  `price_markup_fixed` decimal(10,2) DEFAULT '0.00' COMMENT '固定加价值',
  `price_markup_ratio` decimal(5,2) DEFAULT '0.00' COMMENT '按比例加价百分比',
  `hide_desc_price` tinyint(1) DEFAULT '0' COMMENT '屏蔽商品描述价格',
  `auto_fill_price` tinyint(1) DEFAULT '1' COMMENT '提取商品描述价格填写',
  `hide_contact` tinyint(1) DEFAULT '0' COMMENT '屏蔽联系方式/微信号',
  `inventory` int(11) DEFAULT '0' COMMENT '库存',
  `weight` decimal(8,3) DEFAULT '0.000' COMMENT '重量（kg）',
  `remark` text COMMENT '备注',
  `remark_type` int(1) DEFAULT '1' COMMENT '备注可见性类型',
  `remark_users` json COMMENT '备注可见用户列表',
  `spec_list` json COMMENT '规格列表',
  `spec_detail_list` json COMMENT '规格详情列表',
  `status` int(1) DEFAULT '0' COMMENT '商品状态：0-草稿，1-已发布，2-已下架',
  `create_user_id` bigint(20) NOT NULL COMMENT '创建者ID',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` int(1) DEFAULT '0' COMMENT '逻辑删除标识：0-未删除，1-已删除',
  
  -- 生成列，用于支持JSON字段的索引
  `category_ids` varchar(500) GENERATED ALWAYS AS (
    JSON_UNQUOTE(JSON_EXTRACT(category_list, '$[*].id'))
  ) VIRTUAL COMMENT '分类ID列表（用于索引）',
  `source_ids` varchar(500) GENERATED ALWAYS AS (
    JSON_UNQUOTE(JSON_EXTRACT(source_list, '$[*].id'))
  ) VIRTUAL COMMENT '来源ID列表（用于索引）',
  
  PRIMARY KEY (`id`),
  KEY `idx_create_user_id` (`create_user_id`),
  KEY `idx_status` (`status`),
  KEY `idx_create_time` (`create_time`),
  KEY `idx_name` (`name`),
  KEY `idx_barcode` (`barcode`),
  KEY `idx_product_code` (`product_code`),
  KEY `idx_category_ids` (`category_ids`),
  KEY `idx_source_ids` (`source_ids`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品表';

-- 单商品运费模板是稀疏配置，独立存储避免为 sys_product 大表增列和大索引。
CREATE TABLE `sys_product_delivery_template_binding` (
  `product_id` bigint(20) NOT NULL COMMENT '商品ID',
  `delivery_template_id` bigint(20) NOT NULL COMMENT '运费模板ID',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`product_id`),
  KEY `idx_delivery_template_id` (`delivery_template_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品单独运费模板绑定';

-- 插入测试数据（可选）
INSERT INTO `sys_product` (
  `name`, 
  `description`, 
  `price`, 
  `inventory`, 
  `status`, 
  `create_user_id`, 
  `create_time`, 
  `update_time`
) VALUES (
  '测试商品', 
  '这是一个测试商品描述', 
  99.99, 
  100, 
  1, 
  1, 
  NOW(), 
  NOW()
);
