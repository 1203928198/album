CREATE TABLE IF NOT EXISTS `product_attr_tag` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `tag_type` tinyint(1) NOT NULL COMMENT '标签类型：1-规格，2-颜色',
  `name` varchar(50) NOT NULL COMMENT '标签名称',
  `color_hex` varchar(16) DEFAULT NULL COMMENT '颜色值（HEX），仅颜色类可用',
  `is_system` tinyint(1) NOT NULL DEFAULT '0' COMMENT '是否系统内置：0-否，1-是',
  `owner_user_id` bigint(20) NOT NULL DEFAULT '0' COMMENT '所属用户ID：0-系统内置，其它-用户自定义',
  `sort_order` int(11) NOT NULL DEFAULT '0' COMMENT '排序',
  `status` tinyint(1) NOT NULL DEFAULT '1' COMMENT '状态：0-禁用，1-启用',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` tinyint(1) NOT NULL DEFAULT '0' COMMENT '逻辑删除标识：0-未删除，1-已删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_type_owner_name_deleted` (`tag_type`, `owner_user_id`, `name`, `deleted`),
  KEY `idx_type_owner` (`tag_type`, `owner_user_id`),
  KEY `idx_system` (`tag_type`, `is_system`),
  KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品规格/颜色标签库';

INSERT INTO `product_attr_tag` (`tag_type`, `name`, `color_hex`, `is_system`, `owner_user_id`, `sort_order`, `status`, `deleted`)
VALUES
  (2, '黑色', '#000000', 1, 0, 10, 1, 0),
  (2, '白色', '#FFFFFF', 1, 0, 20, 1, 0),
  (2, '红色', '#FF0000', 1, 0, 30, 1, 0),
  (2, '蓝色', '#0000FF', 1, 0, 40, 1, 0),
  (1, 'S', NULL, 1, 0, 10, 1, 0),
  (1, 'M', NULL, 1, 0, 20, 1, 0),
  (1, 'L', NULL, 1, 0, 30, 1, 0),
  (1, 'XL', NULL, 1, 0, 40, 1, 0)
ON DUPLICATE KEY UPDATE
  `color_hex` = VALUES(`color_hex`),
  `sort_order` = VALUES(`sort_order`),
  `status` = VALUES(`status`),
  `deleted` = VALUES(`deleted`);
