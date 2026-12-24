CREATE TABLE IF NOT EXISTS `new_product_subscription` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `user_id` BIGINT NOT NULL COMMENT '订阅者用户ID',
    `shop_user_id` BIGINT NOT NULL COMMENT '店铺用户ID',
    `status` INT NOT NULL DEFAULT 1 COMMENT '状态：1-已订阅 0-已取消',
    `remain_count` INT NOT NULL DEFAULT 0 COMMENT '剩余通知次数',
    `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
    `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_user_shop` (`user_id`, `shop_user_id`),
    KEY `idx_shop_user_id` (`shop_user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='上新订阅表';
