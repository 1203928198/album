-- 支付KYC记录表
CREATE TABLE IF NOT EXISTS `payment_kyc_record` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint(20) NOT NULL COMMENT '用户ID',
  `out_order_id` varchar(64) NOT NULL COMMENT '外部请求单号',
  `name` varchar(50) NOT NULL COMMENT '姓名',
  `cert_type` varchar(8) NOT NULL COMMENT '证件类型',
  `cert_no` varchar(32) NOT NULL COMMENT '证件号码',
  `mobile` varchar(20) DEFAULT NULL COMMENT '手机号',
  `channel` varchar(32) NOT NULL DEFAULT 'HUIPU' COMMENT '渠道',
  `channel_trans_no` varchar(64) DEFAULT NULL COMMENT '渠道流水号',
  `status` tinyint(1) NOT NULL DEFAULT 0 COMMENT '0-待处理 1-通过 2-拒绝',
  `reason` varchar(255) DEFAULT NULL COMMENT '拒绝原因/说明',
  `raw_resp_json` text COMMENT '原始响应JSON',
  `retry_count` int(11) NOT NULL DEFAULT 0 COMMENT '重试次数',
  `expire_time` datetime DEFAULT NULL COMMENT '有效期',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_user_status_time` (`user_id`, `status`, `create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='支付KYC记录表';

