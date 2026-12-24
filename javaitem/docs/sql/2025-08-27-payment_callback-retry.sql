-- 支付回调失败重试增强（新增字段）
-- 数据库：ht_db
-- 说明：为 payment_callback 表增加重试次数、最后重试时间、死信标记字段

ALTER TABLE `payment_callback`
  ADD COLUMN `retry_count` int NOT NULL DEFAULT 0 COMMENT '重试次数' AFTER `process_msg`,
  ADD COLUMN `last_retry_time` datetime DEFAULT NULL COMMENT '最后重试时间' AFTER `retry_count`,
  ADD COLUMN `dead` tinyint(1) NOT NULL DEFAULT 0 COMMENT '是否进入死信（不再重试）' AFTER `last_retry_time`;

-- 回滚语句（如需）
-- ALTER TABLE `payment_callback`
--   DROP COLUMN `dead`,
--   DROP COLUMN `last_retry_time`,
--   DROP COLUMN `retry_count`;

