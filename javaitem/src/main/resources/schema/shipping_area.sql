CREATE TABLE IF NOT EXISTS `shipping_area` (
    `id` BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    `template_id` BIGINT NOT NULL COMMENT '运费模板ID',
    `name` VARCHAR(100) COMMENT '区域名称',
    `provinces` TEXT COMMENT '省份列表(JSON)',
    `type` VARCHAR(20) COMMENT '运费类型(free/fixed/byQuantity/byWeight)',
    `fixed_price` DECIMAL(10,2) COMMENT '固定运费',
    `free_threshold` DECIMAL(10,2) COMMENT '包邮门槛',
    `condition_free` TINYINT(1) DEFAULT 0 COMMENT '是否条件包邮',
    `max_quantity` INT COMMENT '按件数-最大件数',
    `base_fee` DECIMAL(10,2) COMMENT '基础运费',
    `add_quantity` INT DEFAULT 1 COMMENT '每增加件数',
    `add_fee` DECIMAL(10,2) COMMENT '增加运费',
    `max_weight` DECIMAL(10,2) COMMENT '按重量-最大重量(kg)',
    `add_weight` DECIMAL(10,2) COMMENT '每增加重量(kg)',
    `sort_order` INT DEFAULT 0 COMMENT '排序',
    `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted` TINYINT(1) DEFAULT 0 COMMENT '删除标记(0未删除/1已删除)',
    INDEX `idx_template_id` (`template_id`),
    INDEX `idx_deleted` (`deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='运费区域表';

ALTER TABLE `delivery_template`
    ADD COLUMN `require_id_card` TINYINT(1) DEFAULT 0 COMMENT '是否需要身份证' AFTER `is_default`,
    ADD COLUMN `not_delivery_areas` TEXT COMMENT '不配送区域(JSON)' AFTER `require_id_card`;