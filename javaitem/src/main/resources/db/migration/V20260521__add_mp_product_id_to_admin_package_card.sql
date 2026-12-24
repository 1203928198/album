ALTER TABLE `admin_package_card`
    ADD COLUMN `mp_product_id` VARCHAR(32) NULL
        COMMENT '微信虚拟支付商品ID（用于微信支付场景）'
        AFTER `estimated_rebate`,
    ADD UNIQUE INDEX `uk_mp_product_id` (`mp_product_id`);