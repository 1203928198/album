ALTER TABLE `admin_package`
    ADD COLUMN `mp_product_id` VARCHAR(32) NULL
        COMMENT '微信虚拟支付商品ID（用于微信支付场景）'
        AFTER `icon_doc_id`,
    ADD UNIQUE INDEX `mp_product_id` (`mp_product_id`);