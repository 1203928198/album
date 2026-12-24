CREATE TABLE IF NOT EXISTS `shop_link_domain_config` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `domain_name` varchar(100) NOT NULL COMMENT '域名名称',
  `base_url` varchar(255) NOT NULL COMMENT '店铺链接主域名，含协议',
  `enabled` tinyint(1) NOT NULL DEFAULT 1 COMMENT '是否启用',
  `is_default` tinyint(1) NOT NULL DEFAULT 0 COMMENT '是否默认显示',
  `sort_order` int NOT NULL DEFAULT 0 COMMENT '排序',
  `remark` varchar(255) DEFAULT NULL COMMENT '备注',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_enabled_default` (`enabled`, `is_default`),
  KEY `idx_sort_order` (`sort_order`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='店铺链接主域名配置';

INSERT INTO `shop_link_domain_config`
(`domain_name`, `base_url`, `enabled`, `is_default`, `sort_order`, `remark`)
SELECT '默认店铺链接域名', 'https://3.wwyxc.xyz', 1, 1, 0, '系统默认店铺分享域名'
WHERE NOT EXISTS (SELECT 1 FROM `shop_link_domain_config` WHERE `is_default` = 1);
