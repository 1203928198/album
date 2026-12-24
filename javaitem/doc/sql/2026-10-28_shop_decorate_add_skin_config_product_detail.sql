-- 店铺装修配置表新增字段：皮肤配置、商品详情页配置
-- 创建时间: 2026-10-28

SET NAMES utf8mb4;

ALTER TABLE `shop_decorate`
  ADD COLUMN `skin_config` json DEFAULT NULL COMMENT '皮肤配置（JSON格式）' AFTER `param_config`,
  ADD COLUMN `product_detail` json DEFAULT NULL COMMENT '商品详情页配置（JSON格式）' AFTER `skin_config`;
