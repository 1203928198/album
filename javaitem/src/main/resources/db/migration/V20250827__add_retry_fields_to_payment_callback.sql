-- 添加回调失败重试与死信字段
ALTER TABLE `payment_callback`
  ADD COLUMN `retry_count` int NOT NULL DEFAULT 0 COMMENT '重试次数' AFTER `process_msg`,
  ADD COLUMN `last_retry_time` datetime DEFAULT NULL COMMENT '最后重试时间' AFTER `retry_count`,
  ADD COLUMN `dead` tinyint(1) NOT NULL DEFAULT 0 COMMENT '是否进入死信（不再重试）' AFTER `last_retry_time`;

