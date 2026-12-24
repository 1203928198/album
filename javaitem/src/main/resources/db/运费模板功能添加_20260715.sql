-- 创建运费区域表
CREATE TABLE IF NOT EXISTS `shipping_area` (
                                               `id` BIGINT AUTO_INCREMENT PRIMARY KEY,
                                               `template_id` BIGINT NOT NULL,
                                               `name` VARCHAR(100),
    `provinces` TEXT,
    `type` VARCHAR(20),
    `fixed_price` DECIMAL(10,2),
    `free_threshold` DECIMAL(10,2),
    `condition_free` TINYINT(1) DEFAULT 0,
    `max_quantity` INT,
    `base_fee` DECIMAL(10,2),
    `add_quantity` INT DEFAULT 1,
    `add_fee` DECIMAL(10,2),
    `max_weight` DECIMAL(10,2),
    `add_weight` DECIMAL(10,2),
    `sort_order` INT DEFAULT 0,
    `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
    `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    `deleted` TINYINT(1) DEFAULT 0
    );

-- 修改运费模板表
ALTER TABLE `delivery_template`
    ADD COLUMN `require_id_card` TINYINT(1) DEFAULT 0,
    ADD COLUMN `not_delivery_areas` TEXT;