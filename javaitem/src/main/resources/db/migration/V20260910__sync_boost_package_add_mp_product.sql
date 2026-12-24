-- 加速套餐增加微信虚拟支付道具商品ID（用于小程序自助购买拉起 requestVirtualPayment）
ALTER TABLE sync_boost_package
  ADD COLUMN mp_product_id VARCHAR(128) NULL COMMENT '微信虚拟支付道具商品ID' AFTER remark;
