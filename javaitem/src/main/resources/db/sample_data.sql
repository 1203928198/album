-- 钱包系统示例数据插入脚本
-- 用于测试和演示系统功能

USE ht_wallet;

-- 插入示例用户钱包账户
INSERT INTO `wallet_account` (`user_id`, `account_type`, `balance`, `pending_amount`, `frozen_amount`, `total_income`, `total_withdraw`, `status`) VALUES
(1001, 1, 1580.50, 320.00, 0.00, 5000.00, 1000.00, 1),
(1001, 2, 888.50, 400.00, 0.00, 2000.00, 500.00, 1),
(1002, 1, 2500.00, 150.00, 0.00, 8000.00, 2000.00, 1),
(1002, 2, 1200.00, 300.00, 0.00, 3000.00, 800.00, 1);

-- 插入示例银行卡
INSERT INTO `bank_card` (`user_id`, `bank_name`, `card_number`, `holder_name`, `id_card_number`, `phone_number`, `is_default`, `status`) VALUES
(1001, '工商银行', '6222021234567890123', '张三', '110101199001011234', '13800138001', 1, 1),
(1001, '建设银行', '6227001234567890123', '张三', '110101199001011234', '13800138001', 0, 1),
(1002, '农业银行', '6228481234567890123', '李四', '110101199002022345', '13800138002', 1, 1);

-- 插入示例交易记录
INSERT INTO `transaction_record` (`user_id`, `account_type`, `transaction_type`, `business_type`, `amount`, `before_balance`, `after_balance`, `order_no`, `description`, `status`) VALUES
(1001, 2, 1, 2, 128.50, 760.00, 888.50, 'CM202305150001', '佣金收入', 1),
(1001, 1, 1, 1, 299.00, 1281.50, 1580.50, 'SO202305140001', '商品销售', 1),
(1001, 1, 2, 4, 500.00, 2080.50, 1580.50, 'WD202305100001', '提现到银行卡', 1),
(1002, 1, 1, 1, 1500.00, 1000.00, 2500.00, 'SO202305160001', '商品销售', 1),
(1002, 2, 1, 2, 200.00, 1000.00, 1200.00, 'CM202305160001', '佣金收入', 1);

-- 插入示例提现记录
INSERT INTO `withdraw_record` (`withdraw_no`, `user_id`, `account_type`, `amount`, `fee`, `actual_amount`, `bank_card_id`, `status`) VALUES
('WD202305100001', 1001, 1, 500.00, 3.00, 497.00, 1, 5),
('WD202305120001', 1002, 2, 300.00, 1.80, 298.20, 3, 5);

-- 插入示例充值记录
INSERT INTO `recharge_record` (`recharge_no`, `user_id`, `amount`, `pay_method`, `status`) VALUES
('RC202305080001', 1001, 1000.00, 1, 3),
('RC202305100001', 1002, 2000.00, 2, 3);

-- 创建视图：用户钱包汇总信息
CREATE VIEW `v_user_wallet_summary` AS
SELECT 
    wa.user_id,
    wa.account_type,
    CASE wa.account_type 
        WHEN 1 THEN '自营账户' 
        WHEN 2 THEN '佣金账户' 
        ELSE '未知账户' 
    END AS account_type_name,
    wa.balance,
    wa.pending_amount,
    wa.frozen_amount,
    wa.total_income,
    wa.total_withdraw,
    wa.status,
    wa.create_time,
    wa.update_time
FROM wallet_account wa;

-- 创建视图：用户银行卡汇总
CREATE VIEW `v_user_bank_card_summary` AS
SELECT 
    bc.user_id,
    bc.id AS card_id,
    bc.bank_name,
    CONCAT(LEFT(bc.card_number, 6), '****', RIGHT(bc.card_number, 4)) AS masked_card_number,
    bc.holder_name,
    bc.is_default,
    bc.status,
    bc.create_time
FROM bank_card bc
WHERE bc.status = 1;
