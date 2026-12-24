-- 金额字段分存储迁移脚本
-- 执行时间: 2024-01-01
-- 说明: 将所有金额字段从decimal(15,2)改为bigint，以分为单位存储

USE ht_wallet;

-- 1. 钱包账户表金额字段迁移
-- 备份原始数据（可选）
CREATE TABLE IF NOT EXISTS `wallet_account_backup` AS SELECT * FROM `wallet_account`;

-- 新增分存储字段
ALTER TABLE `wallet_account` 
ADD COLUMN `balance_cent` bigint(20) NOT NULL DEFAULT 0 COMMENT '账户余额（分）' AFTER `balance`,
ADD COLUMN `pending_amount_cent` bigint(20) NOT NULL DEFAULT 0 COMMENT '待结算金额（分）' AFTER `pending_amount`,
ADD COLUMN `frozen_amount_cent` bigint(20) NOT NULL DEFAULT 0 COMMENT '冻结金额（分）' AFTER `frozen_amount`,
ADD COLUMN `total_income_cent` bigint(20) NOT NULL DEFAULT 0 COMMENT '累计收入（分）' AFTER `total_income`,
ADD COLUMN `total_withdraw_cent` bigint(20) NOT NULL DEFAULT 0 COMMENT '累计提现（分）' AFTER `total_withdraw`;

-- 迁移数据：将元转换为分
UPDATE `wallet_account` SET 
`balance_cent` = ROUND(`balance` * 100),
`pending_amount_cent` = ROUND(`pending_amount` * 100),
`frozen_amount_cent` = ROUND(`frozen_amount` * 100),
`total_income_cent` = ROUND(`total_income` * 100),
`total_withdraw_cent` = ROUND(`total_withdraw` * 100);

-- 删除原字段（谨慎操作，建议先验证数据）
-- ALTER TABLE `wallet_account` 
-- DROP COLUMN `balance`,
-- DROP COLUMN `pending_amount`,
-- DROP COLUMN `frozen_amount`,
-- DROP COLUMN `total_income`,
-- DROP COLUMN `total_withdraw`;

-- 重命名新字段（可选，或者直接使用新字段名）
-- ALTER TABLE `wallet_account`
-- CHANGE `balance_cent` `balance` bigint(20) NOT NULL DEFAULT 0 COMMENT '账户余额（分）',
-- CHANGE `pending_amount_cent` `pending_amount` bigint(20) NOT NULL DEFAULT 0 COMMENT '待结算金额（分）',
-- CHANGE `frozen_amount_cent` `frozen_amount` bigint(20) NOT NULL DEFAULT 0 COMMENT '冻结金额（分）',
-- CHANGE `total_income_cent` `total_income` bigint(20) NOT NULL DEFAULT 0 COMMENT '累计收入（分）',
-- CHANGE `total_withdraw_cent` `total_withdraw` bigint(20) NOT NULL DEFAULT 0 COMMENT '累计提现（分）';

-- 2. 交易记录表金额字段迁移
CREATE TABLE IF NOT EXISTS `transaction_record_backup` AS SELECT * FROM `transaction_record`;

ALTER TABLE `transaction_record` 
ADD COLUMN `amount_cent` bigint(20) NOT NULL DEFAULT 0 COMMENT '交易金额（分）' AFTER `amount`,
ADD COLUMN `before_balance_cent` bigint(20) NOT NULL DEFAULT 0 COMMENT '交易前余额（分）' AFTER `before_balance`,
ADD COLUMN `after_balance_cent` bigint(20) NOT NULL DEFAULT 0 COMMENT '交易后余额（分）' AFTER `after_balance`;

UPDATE `transaction_record` SET 
`amount_cent` = ROUND(`amount` * 100),
`before_balance_cent` = ROUND(`before_balance` * 100),
`after_balance_cent` = ROUND(`after_balance` * 100);

-- 3. 提现记录表金额字段迁移
CREATE TABLE IF NOT EXISTS `withdraw_record_backup` AS SELECT * FROM `withdraw_record`;

ALTER TABLE `withdraw_record` 
ADD COLUMN `amount_cent` bigint(20) NOT NULL DEFAULT 0 COMMENT '提现金额（分）' AFTER `amount`,
ADD COLUMN `fee_cent` bigint(20) NOT NULL DEFAULT 0 COMMENT '手续费（分）' AFTER `fee`,
ADD COLUMN `actual_amount_cent` bigint(20) NOT NULL DEFAULT 0 COMMENT '实际到账金额（分）' AFTER `actual_amount`;

UPDATE `withdraw_record` SET 
`amount_cent` = ROUND(`amount` * 100),
`fee_cent` = ROUND(`fee` * 100),
`actual_amount_cent` = ROUND(`actual_amount` * 100);

-- 4. 充值记录表金额字段迁移
CREATE TABLE IF NOT EXISTS `recharge_record_backup` AS SELECT * FROM `recharge_record`;

ALTER TABLE `recharge_record` 
ADD COLUMN `amount_cent` bigint(20) NOT NULL DEFAULT 0 COMMENT '充值金额（分）' AFTER `amount`;

UPDATE `recharge_record` SET 
`amount_cent` = ROUND(`amount` * 100);

-- 5. 创建金额相关的索引
CREATE INDEX `idx_wallet_balance_cent` ON `wallet_account` (`balance_cent`);
CREATE INDEX `idx_transaction_amount_cent` ON `transaction_record` (`amount_cent`);
CREATE INDEX `idx_withdraw_amount_cent` ON `withdraw_record` (`amount_cent`);

-- 6. 验证数据迁移（可选的检查脚本）
-- SELECT 
--     COUNT(*) as total_records,
--     SUM(CASE WHEN ABS(balance - balance_cent/100) > 0.01 THEN 1 ELSE 0 END) as balance_mismatch,
--     SUM(CASE WHEN ABS(pending_amount - pending_amount_cent/100) > 0.01 THEN 1 ELSE 0 END) as pending_mismatch
-- FROM wallet_account;

-- 7. 系统配置表金额字段也需要迁移
UPDATE `system_config` 
SET `config_value` = CAST(ROUND(CAST(`config_value` AS DECIMAL(10,2)) * 100) AS CHAR)
WHERE `config_key` IN ('withdraw_min_amount', 'withdraw_max_amount', 'daily_withdraw_limit');

-- 添加新的分单位配置
INSERT INTO `system_config` (`config_key`, `config_value`, `config_desc`) VALUES
('withdraw_min_fee_cent', '200', '提现最小手续费（分）'),
('withdraw_max_fee_cent', '5000', '提现最大手续费（分）')
ON DUPLICATE KEY UPDATE 
`config_value` = VALUES(`config_value`),
`config_desc` = VALUES(`config_desc`);

COMMIT;