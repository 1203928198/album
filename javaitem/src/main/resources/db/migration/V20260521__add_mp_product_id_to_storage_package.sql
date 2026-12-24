ALTER TABLE `storage_package`
    ADD COLUMN `mp_product_id` VARCHAR(32) NULL
        COMMENT '微信虚拟支付商品ID（用于微信支付场景）'
        AFTER `duration_value`,
    ADD UNIQUE INDEX `mp_product_id` (`mp_product_id`);