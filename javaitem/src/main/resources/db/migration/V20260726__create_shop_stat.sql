CREATE TABLE IF NOT EXISTS `shop_stat` (
  `shop_id` BIGINT NOT NULL COMMENT '店铺ID，对应shop_info.id',
  `product_total` BIGINT NOT NULL DEFAULT 0 COMMENT '未删除商品总数',
  `new_product_num` BIGINT NOT NULL DEFAULT 0 COMMENT '当前上架商品数（兼容前端上新口径）',
  `popularity` BIGINT NOT NULL DEFAULT 0 COMMENT '真实店铺访问次数',
  `popularity_base` BIGINT NOT NULL DEFAULT 0 COMMENT '后台配置的人气基数',
  `dynamic_num` BIGINT NOT NULL DEFAULT 0 COMMENT '当日新增或更新且仍上架的商品数',
  `stat_date` DATE NOT NULL COMMENT 'dynamic_num对应日期',
  `version` BIGINT NOT NULL DEFAULT 0 COMMENT '统计版本，用于Redis校验',
  `sync_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '最后重算/同步时间',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`shop_id`),
  KEY `idx_shop_stat_sync_time` (`sync_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='店铺统计基准表';

CREATE TABLE IF NOT EXISTS `shop_stat_dynamic_item` (
  `shop_id` BIGINT NOT NULL,
  `stat_date` DATE NOT NULL,
  `product_id` BIGINT NOT NULL,
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`shop_id`, `stat_date`, `product_id`),
  KEY `idx_shop_stat_dynamic_date` (`stat_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='店铺每日动态商品去重表';

INSERT IGNORE INTO `shop_stat_dynamic_item` (`shop_id`, `stat_date`, `product_id`)
SELECT s.id, CURRENT_DATE, p.id
FROM shop_info s
JOIN sys_product p ON p.create_user_id = s.user_id
WHERE p.deleted = 0
  AND p.status = 1
  AND (p.create_time >= CURRENT_DATE OR p.update_time >= CURRENT_DATE);

INSERT INTO `shop_stat` (
  `shop_id`, `product_total`, `new_product_num`, `popularity`,
  `popularity_base`, `dynamic_num`, `stat_date`, `version`, `sync_time`
)
SELECT
  s.id,
  COALESCE(p.product_total, 0),
  COALESCE(p.on_sale_total, 0),
  COALESCE(v.visit_total, 0),
  COALESCE(
    s.base_visit_count,
    (SELECT CAST(config_value AS UNSIGNED)
     FROM system_config
     WHERE config_key = 'global_default_visit_count'
     LIMIT 1),
    0
  ),
  COALESCE(d.today_dynamic_total, 0),
  CURRENT_DATE,
  1,
  NOW()
FROM shop_info s
LEFT JOIN (
  SELECT
    create_user_id,
    SUM(CASE WHEN deleted = 0 THEN 1 ELSE 0 END) AS product_total,
    SUM(CASE WHEN deleted = 0 AND status = 1 THEN 1 ELSE 0 END) AS on_sale_total
  FROM sys_product
  GROUP BY create_user_id
) p ON p.create_user_id = s.user_id
LEFT JOIN (
  SELECT target_id, COUNT(*) AS visit_total
  FROM user_visit_log
  WHERE visit_type = 2
  GROUP BY target_id
) v ON v.target_id = s.id
LEFT JOIN (
  SELECT shop_id, COUNT(*) AS today_dynamic_total
  FROM shop_stat_dynamic_item
  WHERE stat_date = CURRENT_DATE
  GROUP BY shop_id
) d ON d.shop_id = s.id
ON DUPLICATE KEY UPDATE
  `product_total` = VALUES(`product_total`),
  `new_product_num` = VALUES(`new_product_num`),
  `popularity` = VALUES(`popularity`),
  `popularity_base` = VALUES(`popularity_base`),
  `dynamic_num` = VALUES(`dynamic_num`),
  `stat_date` = VALUES(`stat_date`),
  `version` = `version` + 1,
  `sync_time` = VALUES(`sync_time`);
