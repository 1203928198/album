-- 添加Cent字段迁移脚本
-- 执行说明：将金额字段迁移到以分为单位存储
-- 执行前请备份数据库！

-- 1. 为wallet_account表添加Cent字段
ALTER TABLE `wallet_account` 
ADD COLUMN IF NOT EXISTS `balance_cent` BIGINT(20) NOT NULL DEFAULT 0 COMMENT '账户余额（分）' AFTER `account_type`,
ADD COLUMN IF NOT EXISTS `pending_amount_cent` BIGINT(20) NOT NULL DEFAULT 0 COMMENT '待结算金额（分）' AFTER `balance_cent`,
ADD COLUMN IF NOT EXISTS `frozen_amount_cent` BIGINT(20) NOT NULL DEFAULT 0 COMMENT '冻结金额（分）' AFTER `pending_amount_cent`,
ADD COLUMN IF NOT EXISTS `total_income_cent` BIGINT(20) NOT NULL DEFAULT 0 COMMENT '累计收入（分）' AFTER `frozen_amount_cent`,
ADD COLUMN IF NOT EXISTS `total_withdraw_cent` BIGINT(20) NOT NULL DEFAULT 0 COMMENT '累计提现（分）' AFTER `total_income_cent`;

-- 2. 如果旧字段存在数据，迁移到Cent字段（元 * 100 = 分）
UPDATE `wallet_account` SET 
`balance_cent` = IFNULL(ROUND(`balance` * 100), 0),
`pending_amount_cent` = IFNULL(ROUND(`pending_amount` * 100), 0),
`frozen_amount_cent` = IFNULL(ROUND(`frozen_amount` * 100), 0),
`total_income_cent` = IFNULL(ROUND(`total_income` * 100), 0),
`total_withdraw_cent` = IFNULL(ROUND(`total_withdraw` * 100), 0)
WHERE `balance_cent` = 0 AND `pending_amount_cent` = 0;

-- 3. 删除旧的金额字段（可选，建议先验证数据正确后再执行）
-- ALTER TABLE `wallet_account` 
-- DROP COLUMN IF EXISTS `balance`,
-- DROP COLUMN IF EXISTS `pending_amount`,
-- DROP COLUMN IF EXISTS `frozen_amount`,
-- DROP COLUMN IF EXISTS `total_income`,
-- DROP COLUMN IF EXISTS `total_withdraw`;

-- 4. 创建索引优化查询
CREATE INDEX IF NOT EXISTS `idx_wallet_balance_cent` ON `wallet_account` (`balance_cent`);
CREATE INDEX IF NOT EXISTS `idx_wallet_user_balance` ON `wallet_account` (`user_id`, `balance_cent`);

-- 5. 验证数据迁移结果
-- 检查是否有数据未正确迁移
SELECT 
    COUNT(*) as total_accounts,
    SUM(CASE WHEN balance_cent IS NULL OR balance_cent = 0 THEN 1 ELSE 0 END) as zero_balance_count,
    MIN(balance_cent) as min_balance_cent,
    MAX(balance_cent) as max_balance_cent,
    AVG(balance_cent) as avg_balance_cent
FROM wallet_account;

-- 显示前10条记录用于人工检查
SELECT 
    id, 
    user_id, 
    account_type,
    balance_cent,
    pending_amount_cent,
    frozen_amount_cent,
    create_time
FROM wallet_account 
LIMIT 10;

COMMIT;



