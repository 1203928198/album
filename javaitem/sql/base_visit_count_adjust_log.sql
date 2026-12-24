-- 店铺人气基数调整日志表
CREATE TABLE IF NOT EXISTS `base_visit_count_adjust_log` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `user_id` BIGINT NOT NULL COMMENT '用户ID（店主）',
    `username` VARCHAR(100) DEFAULT NULL COMMENT '用户名',
    `shop_name` VARCHAR(200) DEFAULT NULL COMMENT '店铺名称',
    `before_value` INT DEFAULT NULL COMMENT '变更前的值',
    `delta` INT DEFAULT NULL COMMENT '增减值（正=增加，负=减少）',
    `after_value` INT DEFAULT NULL COMMENT '变更后的值',
    `operator_id` BIGINT DEFAULT NULL COMMENT '操作人ID（管理员）',
    `operator_name` VARCHAR(100) DEFAULT NULL COMMENT '操作人名称',
    `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
    `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    INDEX `idx_user_id` (`user_id`),
    INDEX `idx_shop_name` (`shop_name`),
    INDEX `idx_username` (`username`),
    INDEX `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='店铺人气基数调整日志表';
