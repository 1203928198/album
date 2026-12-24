-- sys_product 是数 GB 级核心大表，新增可选字段和索引会导致大量 IO，
-- 甚至在低配 MySQL 上长时间阻塞业务。改用稀疏绑定表，迁移可即时完成。
CREATE TABLE IF NOT EXISTS `sys_product_delivery_template_binding` (
    `product_id` BIGINT NOT NULL COMMENT '商品ID',
    `delivery_template_id` BIGINT NOT NULL COMMENT '运费模板ID',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`product_id`),
    KEY `idx_delivery_template_id` (`delivery_template_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品单独运费模板绑定';
