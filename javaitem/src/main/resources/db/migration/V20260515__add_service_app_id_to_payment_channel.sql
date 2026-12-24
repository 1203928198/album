-- 为 payment_channel_config 表添加 service_app_id 字段
-- 用于存储微信服务号的应用ID，在H5支付场景下使用

ALTER TABLE `payment_channel_config`
ADD COLUMN `service_app_id` VARCHAR(100) NULL COMMENT '服务号应用ID（用于微信服务号支付场景）' AFTER `app_secret`;
