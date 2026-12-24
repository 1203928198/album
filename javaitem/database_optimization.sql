-- 数据库表结构优化脚本
-- 用于支持完整的钱包和商家进件功能

USE ht_db;

-- 1. 创建钱包账户表 (wallet_account) - 支持多账户类型
CREATE TABLE IF NOT EXISTS wallet_account (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    account_type TINYINT NOT NULL COMMENT '账户类型：1-自营账户，2-佣金账户',
    balance DECIMAL(12,2) DEFAULT 0.00 COMMENT '账户余额（元）',
    balance_cent BIGINT DEFAULT 0 COMMENT '账户余额（分）',
    pending_amount DECIMAL(12,2) DEFAULT 0.00 COMMENT '待结算金额（元）',
    pending_amount_cent BIGINT DEFAULT 0 COMMENT '待结算金额（分）',
    frozen_amount DECIMAL(12,2) DEFAULT 0.00 COMMENT '冻结金额（元）',
    frozen_amount_cent BIGINT DEFAULT 0 COMMENT '冻结金额（分）',
    total_income DECIMAL(12,2) DEFAULT 0.00 COMMENT '累计收入（元）',
    total_income_cent BIGINT DEFAULT 0 COMMENT '累计收入（分）',
    total_expense DECIMAL(12,2) DEFAULT 0.00 COMMENT '累计支出（元）',
    total_expense_cent BIGINT DEFAULT 0 COMMENT '累计支出（分）',
    status TINYINT DEFAULT 1 COMMENT '账户状态：1-正常，0-冻结',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_user_account (user_id, account_type),
    INDEX idx_user_id (user_id),
    INDEX idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='钱包账户表';

-- 2. 创建银行卡表 (bank_card) - 重命名并优化
CREATE TABLE IF NOT EXISTS bank_card (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    card_number VARCHAR(20) NOT NULL COMMENT '银行卡号',
    card_holder VARCHAR(50) NOT NULL COMMENT '持卡人姓名',
    bank_name VARCHAR(100) NOT NULL COMMENT '银行名称',
    bank_code VARCHAR(20) COMMENT '银行代码',
    card_type TINYINT DEFAULT 1 COMMENT '卡类型：1-储蓄卡，2-信用卡',
    id_card VARCHAR(20) COMMENT '身份证号',
    mobile VARCHAR(20) COMMENT '预留手机号',
    is_default TINYINT DEFAULT 0 COMMENT '是否默认：1-是，0-否',
    status TINYINT DEFAULT 1 COMMENT '状态：1-正常，0-禁用',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_user_id (user_id),
    INDEX idx_status (status),
    UNIQUE KEY uk_user_card (user_id, card_number)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='银行卡表';

-- 3. 创建提现记录表 (withdraw_record)
CREATE TABLE IF NOT EXISTS withdraw_record (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    withdraw_no VARCHAR(50) NOT NULL UNIQUE COMMENT '提现单号',
    user_id BIGINT NOT NULL,
    account_type TINYINT NOT NULL COMMENT '账户类型：1-自营账户，2-佣金账户',
    amount DECIMAL(12,2) NOT NULL COMMENT '提现金额',
    amount_cent BIGINT NOT NULL COMMENT '提现金额（分）',
    fee DECIMAL(12,2) DEFAULT 0.00 COMMENT '手续费',
    fee_cent BIGINT DEFAULT 0 COMMENT '手续费（分）',
    actual_amount DECIMAL(12,2) NOT NULL COMMENT '实际到账金额',
    actual_amount_cent BIGINT NOT NULL COMMENT '实际到账金额（分）',
    bank_card_id BIGINT NOT NULL COMMENT '银行卡ID',
    bank_card_number VARCHAR(20) NOT NULL COMMENT '银行卡号',
    bank_name VARCHAR(100) NOT NULL COMMENT '银行名称',
    card_holder VARCHAR(50) NOT NULL COMMENT '持卡人姓名',
    status TINYINT DEFAULT 1 COMMENT '状态：1-待审核，2-审核通过，3-处理中，4-已完成，5-已拒绝，6-已取消',
    audit_time DATETIME COMMENT '审核时间',
    audit_remark VARCHAR(500) COMMENT '审核备注',
    transfer_time DATETIME COMMENT '打款时间',
    transfer_remark VARCHAR(500) COMMENT '打款备注',
    operator_id BIGINT COMMENT '操作人ID',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_user_id (user_id),
    INDEX idx_status (status),
    INDEX idx_create_time (create_time),
    UNIQUE KEY uk_withdraw_no (withdraw_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='提现记录表';

-- 4. 创建充值记录表 (recharge_record)
CREATE TABLE IF NOT EXISTS recharge_record (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    recharge_no VARCHAR(50) NOT NULL UNIQUE COMMENT '充值单号',
    user_id BIGINT NOT NULL,
    account_type TINYINT NOT NULL COMMENT '账户类型：1-自营账户，2-佣金账户',
    amount DECIMAL(12,2) NOT NULL COMMENT '充值金额',
    amount_cent BIGINT NOT NULL COMMENT '充值金额（分）',
    payment_method TINYINT NOT NULL COMMENT '支付方式：1-支付宝，2-微信，3-银行卡',
    payment_order_no VARCHAR(50) COMMENT '支付订单号',
    status TINYINT DEFAULT 1 COMMENT '状态：1-待支付，2-支付成功，3-支付失败，4-已取消',
    paid_time DATETIME COMMENT '支付时间',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_user_id (user_id),
    INDEX idx_status (status),
    INDEX idx_create_time (create_time),
    UNIQUE KEY uk_recharge_no (recharge_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='充值记录表';

-- 5. 优化交易记录表 (transaction_record)
-- 检查并添加列
SET @sql = (SELECT IF(
    (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
     WHERE table_name = 'transaction_record'
     AND table_schema = 'ht_db'
     AND column_name = 'account_type') > 0,
    'SELECT "account_type column already exists"',
    'ALTER TABLE transaction_record ADD COLUMN account_type TINYINT DEFAULT 1 COMMENT "账户类型：1-自营账户，2-佣金账户" AFTER user_id'
));
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @sql = (SELECT IF(
    (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
     WHERE table_name = 'transaction_record'
     AND table_schema = 'ht_db'
     AND column_name = 'amount_cent') > 0,
    'SELECT "amount_cent column already exists"',
    'ALTER TABLE transaction_record ADD COLUMN amount_cent BIGINT COMMENT "金额（分）" AFTER amount'
));
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @sql = (SELECT IF(
    (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
     WHERE table_name = 'transaction_record'
     AND table_schema = 'ht_db'
     AND column_name = 'balance_cent') > 0,
    'SELECT "balance_cent column already exists"',
    'ALTER TABLE transaction_record ADD COLUMN balance_cent BIGINT COMMENT "余额（分）" AFTER balance'
));
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @sql = (SELECT IF(
    (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
     WHERE table_name = 'transaction_record'
     AND table_schema = 'ht_db'
     AND column_name = 'business_type') > 0,
    'SELECT "business_type column already exists"',
    'ALTER TABLE transaction_record ADD COLUMN business_type TINYINT COMMENT "业务类型：1-充值，2-消费，3-退款，4-提现，5-转账，6-佣金，7-其他" AFTER transaction_type'
));
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @sql = (SELECT IF(
    (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
     WHERE table_name = 'transaction_record'
     AND table_schema = 'ht_db'
     AND column_name = 'direction') > 0,
    'SELECT "direction column already exists"',
    'ALTER TABLE transaction_record ADD COLUMN direction TINYINT COMMENT "方向：1-收入，2-支出，3-冻结，4-解冻" AFTER business_type'
));
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @sql = (SELECT IF(
    (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
     WHERE table_name = 'transaction_record'
     AND table_schema = 'ht_db'
     AND column_name = 'order_no') > 0,
    'SELECT "order_no column already exists"',
    'ALTER TABLE transaction_record ADD COLUMN order_no VARCHAR(50) COMMENT "关联订单号" AFTER related_id'
));
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 添加索引
CREATE INDEX idx_account_type ON transaction_record (account_type);
CREATE INDEX idx_business_type ON transaction_record (business_type);
CREATE INDEX idx_direction ON transaction_record (direction);

-- 6. 创建商家进件申请表 (merchant_onboard_application)
CREATE TABLE IF NOT EXISTS merchant_onboard_application (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    application_no VARCHAR(50) NOT NULL UNIQUE COMMENT '申请单号',
    user_id BIGINT NOT NULL,
    merchant_name VARCHAR(200) NOT NULL COMMENT '商家名称',
    merchant_type TINYINT NOT NULL COMMENT '商家类型：1-个人，2-企业',
    contact_name VARCHAR(50) NOT NULL COMMENT '联系人姓名',
    contact_phone VARCHAR(20) NOT NULL COMMENT '联系电话',
    contact_email VARCHAR(100) COMMENT '联系邮箱',
    business_address TEXT COMMENT '经营地址',
    business_scope TEXT COMMENT '经营范围',
    credit_code VARCHAR(50) COMMENT '统一社会信用代码',
    legal_person VARCHAR(50) COMMENT '法人代表',
    id_card VARCHAR(20) COMMENT '身份证号',
    status TINYINT DEFAULT 1 COMMENT '状态：1-待提交，2-待审核，3-审核中，4-已通过，5-已拒绝，6-需补件',
    submit_time DATETIME COMMENT '提交时间',
    audit_time DATETIME COMMENT '审核时间',
    audit_remark VARCHAR(1000) COMMENT '审核备注',
    auditor_id BIGINT COMMENT '审核人ID',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_user_id (user_id),
    INDEX idx_status (status),
    INDEX idx_create_time (create_time),
    UNIQUE KEY uk_application_no (application_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商家进件申请表';

-- 7. 创建商家进件附件表 (merchant_onboard_attachment)
CREATE TABLE IF NOT EXISTS merchant_onboard_attachment (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    application_id BIGINT NOT NULL COMMENT '申请ID',
    attachment_type TINYINT NOT NULL COMMENT '附件类型：1-营业执照，2-身份证正面，3-身份证反面，4-银行卡，5-其他',
    file_name VARCHAR(200) NOT NULL COMMENT '文件名',
    file_path VARCHAR(500) NOT NULL COMMENT '文件路径',
    file_size BIGINT COMMENT '文件大小（字节）',
    file_type VARCHAR(50) COMMENT '文件类型',
    upload_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    status TINYINT DEFAULT 1 COMMENT '状态：1-正常，0-已删除',
    INDEX idx_application_id (application_id),
    INDEX idx_attachment_type (attachment_type),
    INDEX idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商家进件附件表';

-- 8. 创建系统配置表 (system_settings)
CREATE TABLE IF NOT EXISTS system_settings (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    setting_key VARCHAR(100) NOT NULL UNIQUE COMMENT '配置键',
    setting_value TEXT COMMENT '配置值',
    setting_type VARCHAR(50) DEFAULT 'STRING' COMMENT '配置类型：STRING,NUMBER,BOOLEAN,JSON',
    description VARCHAR(500) COMMENT '配置描述',
    category VARCHAR(50) DEFAULT 'GENERAL' COMMENT '配置分类',
    is_system TINYINT DEFAULT 0 COMMENT '是否系统配置：1-是，0-否',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_category (category),
    INDEX idx_is_system (is_system)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='系统配置表';

-- 9. 插入默认系统配置
INSERT IGNORE INTO system_settings (setting_key, setting_value, setting_type, description, category, is_system) VALUES
('wallet.withdraw.daily_limit', '50000.00', 'NUMBER', '每日提现限额（元）', 'WALLET', 1),
('wallet.withdraw.min_amount', '10.00', 'NUMBER', '最小提现金额（元）', 'WALLET', 1),
('wallet.withdraw.max_amount', '10000.00', 'NUMBER', '单次最大提现金额（元）', 'WALLET', 1),
('wallet.withdraw.fee_rate', '0.001', 'NUMBER', '提现手续费率', 'WALLET', 1),
('wallet.withdraw.min_fee', '1.00', 'NUMBER', '最小手续费（元）', 'WALLET', 1),
('wallet.withdraw.max_fee', '50.00', 'NUMBER', '最大手续费（元）', 'WALLET', 1),
('merchant.onboard.auto_audit', 'false', 'BOOLEAN', '是否自动审核进件申请', 'MERCHANT', 1),
('merchant.onboard.required_attachments', '[1,2,3,4]', 'JSON', '必需的附件类型', 'MERCHANT', 1);

-- 10. 数据迁移：从旧表迁移数据到新表
-- 迁移钱包数据
INSERT IGNORE INTO wallet_account (user_id, account_type, balance, balance_cent, frozen_amount, frozen_amount_cent, total_income, total_income_cent, total_expense, total_expense_cent, create_time, update_time)
SELECT 
    user_id, 
    1 as account_type, 
    balance, 
    ROUND(balance * 100) as balance_cent,
    frozen_amount, 
    ROUND(frozen_amount * 100) as frozen_amount_cent,
    total_income, 
    ROUND(total_income * 100) as total_income_cent,
    total_expense, 
    ROUND(total_expense * 100) as total_expense_cent,
    create_time, 
    update_time
FROM user_wallet;

-- 迁移银行卡数据
INSERT IGNORE INTO bank_card (user_id, card_number, card_holder, bank_name, card_type, is_default, status, create_time, update_time)
SELECT 
    user_id, 
    card_number, 
    card_holder, 
    bank_name, 
    card_type, 
    is_default, 
    status, 
    create_time, 
    update_time
FROM user_bank_card;

-- 11. 创建索引优化查询性能
CREATE INDEX IF NOT EXISTS idx_transaction_user_time ON transaction_record (user_id, create_time DESC);
CREATE INDEX IF NOT EXISTS idx_transaction_user_type ON transaction_record (user_id, transaction_type);
CREATE INDEX IF NOT EXISTS idx_withdraw_user_status ON withdraw_record (user_id, status);
CREATE INDEX IF NOT EXISTS idx_recharge_user_status ON recharge_record (user_id, status);
CREATE INDEX IF NOT EXISTS idx_merchant_user_status ON merchant_onboard_application (user_id, status);

-- 12. 创建视图简化查询
CREATE OR REPLACE VIEW v_wallet_overview AS
SELECT 
    wa.user_id,
    wa.account_type,
    wa.balance,
    wa.balance_cent,
    wa.frozen_amount,
    wa.frozen_amount_cent,
    wa.total_income,
    wa.total_income_cent,
    wa.total_expense,
    wa.total_expense_cent,
    (wa.balance + wa.frozen_amount) as total_balance,
    (wa.balance_cent + wa.frozen_amount_cent) as total_balance_cent,
    su.username,
    su.nickname
FROM wallet_account wa
LEFT JOIN sys_user su ON wa.user_id = su.id
WHERE wa.status = 1;

-- 13. 创建存储过程用于钱包操作
DELIMITER //

CREATE PROCEDURE IF NOT EXISTS sp_update_wallet_balance(
    IN p_user_id BIGINT,
    IN p_account_type TINYINT,
    IN p_amount_cent BIGINT,
    IN p_transaction_type TINYINT,
    IN p_business_type TINYINT,
    IN p_description VARCHAR(255),
    IN p_order_no VARCHAR(50),
    OUT p_result INT,
    OUT p_message VARCHAR(255)
)
BEGIN
    DECLARE v_current_balance_cent BIGINT DEFAULT 0;
    DECLARE v_new_balance_cent BIGINT DEFAULT 0;
    DECLARE v_transaction_no VARCHAR(50);
    DECLARE EXIT HANDLER FOR SQLEXCEPTION
    BEGIN
        ROLLBACK;
        SET p_result = 0;
        SET p_message = '钱包操作失败';
    END;

    START TRANSACTION;
    
    -- 获取当前余额
    SELECT balance_cent INTO v_current_balance_cent 
    FROM wallet_account 
    WHERE user_id = p_user_id AND account_type = p_account_type FOR UPDATE;
    
    -- 检查余额是否足够（支出时）
    IF p_amount_cent < 0 AND v_current_balance_cent < ABS(p_amount_cent) THEN
        SET p_result = 0;
        SET p_message = '余额不足';
        ROLLBACK;
    ELSE
        -- 更新余额
        SET v_new_balance_cent = v_current_balance_cent + p_amount_cent;
        
        UPDATE wallet_account 
        SET balance_cent = v_new_balance_cent,
            balance = v_new_balance_cent / 100,
            update_time = NOW()
        WHERE user_id = p_user_id AND account_type = p_account_type;
        
        -- 生成交易流水号
        SET v_transaction_no = CONCAT('TXN', DATE_FORMAT(NOW(), '%Y%m%d%H%i%s'), LPAD(CONNECTION_ID(), 6, '0'));
        
        -- 插入交易记录
        INSERT INTO transaction_record (
            user_id, account_type, transaction_no, transaction_type, business_type,
            amount, amount_cent, balance, balance_cent, description, order_no, create_time
        ) VALUES (
            p_user_id, p_account_type, v_transaction_no, p_transaction_type, p_business_type,
            p_amount_cent / 100, p_amount_cent, v_new_balance_cent / 100, v_new_balance_cent,
            p_description, p_order_no, NOW()
        );
        
        SET p_result = 1;
        SET p_message = '操作成功';
        COMMIT;
    END IF;
END //

DELIMITER ;

-- 完成数据库优化
SELECT 'Database optimization completed successfully!' as message;
