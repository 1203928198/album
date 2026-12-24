-- =============================================================
-- 自营每日对账单（daily_statement）
-- 需求：为每个自营账户（wallet_account.account_type = 1）生成"按自然日"的对账单，
--       涵盖 成交额 / 退款 / 拿货价成本 / 利润 / 充值 / 提现 / 佣金 / 资金加减 / 钱包快照。
-- 生成入口：
--   定时任务 com.example.ht.statement.task.DailyStatementTask（每小时整点，生成时间为前一天的账）
--   管理端接口 POST /admin/daily-statement/generate（手工补/重生成）
-- 适用库：ht_db
-- 说明：本脚本为"手工执行一次"的迁移（本工程未自动集成 Flyway 执行）。
--       索引部分统一使用 information_schema 判断 + PREPARE 动态执行，
--       在 MySQL 8.0 / MariaDB 上重复执行均为安全（不会因索引已存在而中断）。
-- =============================================================

-- 1) 对账单主表：唯一键 (user_id, account_type, stat_date) 保证同一天同一账户只有一条，
--    配合 INSERT ... ON DUPLICATE KEY UPDATE 实现重复生成幂等（多实例并发同样安全）
CREATE TABLE IF NOT EXISTS daily_statement (
  id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  stat_date DATE NOT NULL COMMENT '对账日期（自然日，账务归属日）',
  user_id BIGINT NOT NULL COMMENT '自营账户所属用户ID',
  account_type TINYINT NOT NULL DEFAULT 1 COMMENT '账户类型 1-自营账户',
  order_amount DECIMAL(15,2) NOT NULL DEFAULT 0.00 COMMENT '当日成交额（元，order_info.total_amount 口径）',
  order_count INT NOT NULL DEFAULT 0 COMMENT '当日成交订单数（order_info 笔数）',
  refund_amount DECIMAL(15,2) NOT NULL DEFAULT 0.00 COMMENT '当日订单退款金额（元，refund_order 退款成功口径）',
  cost_amount DECIMAL(15,2) NOT NULL DEFAULT 0.00 COMMENT '当日拿货价成本（元，order_item 数量 × sys_product.price1）',
  profit_amount DECIMAL(15,2) NOT NULL DEFAULT 0.00 COMMENT '当日利润（元）= 商品成交额 - 拿货价成本',
  recharge_amount DECIMAL(15,2) NOT NULL DEFAULT 0.00 COMMENT '当日充值（元，transaction_record business_type=3）',
  withdraw_amount DECIMAL(15,2) NOT NULL DEFAULT 0.00 COMMENT '当日提现（元，transaction_record business_type=4）',
  commission_amount DECIMAL(15,2) NOT NULL DEFAULT 0.00 COMMENT '当日佣金入账（元，commission_record 已结算/已提现）',
  fund_in_amount DECIMAL(15,2) NOT NULL DEFAULT 0.00 COMMENT '当日资金加（元，business_type IN 1,2,3 成功流水）',
  fund_out_amount DECIMAL(15,2) NOT NULL DEFAULT 0.00 COMMENT '当日资金减（元，business_type IN 4,5 成功流水）',
  fund_adjust_amount DECIMAL(15,2) NOT NULL DEFAULT 0.00 COMMENT '当日资金加减（元）= 资金加 - 资金减',
  pending_settlement_amount DECIMAL(15,2) NOT NULL DEFAULT 0.00 COMMENT '生成时点钱包待结算快照（元，wallet_account.pending_amount_cent）',
  settled_amount DECIMAL(15,2) NOT NULL DEFAULT 0.00 COMMENT '生成时点已结算待打款快照（元，balance_cent + frozen_amount_cent）',
  settlement_status TINYINT NOT NULL DEFAULT 0 COMMENT '结算状态 0-待结算 1-已结算',
  remark VARCHAR(255) NULL COMMENT '备注',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_daily_statement_user_date (user_id, account_type, stat_date),
  KEY idx_daily_statement_date (stat_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='自营每日对账单';

-- 2) 动态配置：对账单生成时间（小时，0-23），修改后无需重启即可生效
--    system_config.group_data = 7（提现设置/代理商）
INSERT INTO system_config (group_data, name, config_key, config_value, config_desc) VALUES (7, '提现设置_对账单生成时间', 'daily_statement_hour', '2', '自营每日对账单生成时间(小时,0-23,默认2点)') ON DUPLICATE KEY UPDATE name = VALUES(name), config_desc = VALUES(config_desc);

-- 3) 性能索引：对账单生成按 (卖家, 时间窗口) 聚合，数据量增长后避免全表扫描
--    幂等写法：MySQL 8.0 既不支持 CREATE INDEX IF NOT EXISTS，也不支持 DROP INDEX IF EXISTS
--    （后者为 MariaDB 语法，沿用旧脚本 V20260903__statistics_indexes.sql 在 MySQL 上会中断），
--    故统一用 information_schema 判断 + PREPARE 动态执行，重复执行安全。

-- 3.1) order_info：成交额/成交单数按 (seller_id, deleted, pay_time) 过滤
SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'order_info'
                      AND INDEX_NAME = 'idx_order_seller_del_paytime');
SET @ddl := IF(@idx_exists = 0,
    'ALTER TABLE order_info ADD INDEX idx_order_seller_del_paytime (seller_id, deleted, pay_time)',
    'DO 0');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 3.2) refund_order：退款金额按 (seller_id, refund_status, refund_time) 过滤
SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'refund_order'
                      AND INDEX_NAME = 'idx_refund_seller_status_time');
SET @ddl := IF(@idx_exists = 0,
    'ALTER TABLE refund_order ADD INDEX idx_refund_seller_status_time (seller_id, refund_status, refund_time)',
    'DO 0');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 3.3) order_item：成本聚合按商品关联 sys_product.price1
SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'order_item'
                      AND INDEX_NAME = 'idx_order_item_product');
SET @ddl := IF(@idx_exists = 0,
    'ALTER TABLE order_item ADD INDEX idx_order_item_product (product_id)',
    'DO 0');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 3.4) user_visit_log：按类型+目标+时间统计（看货/访问量，卖家维度）
SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'user_visit_log'
                      AND INDEX_NAME = 'idx_visit_type_target_time');
SET @ddl := IF(@idx_exists = 0,
    'ALTER TABLE user_visit_log ADD INDEX idx_visit_type_target_time (visit_type, target_id, create_time)',
    'DO 0');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 3.5) order_complaint：按店铺+时间统计售后投诉
SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'order_complaint'
                      AND INDEX_NAME = 'idx_complaint_shop_time');
SET @ddl := IF(@idx_exists = 0,
    'ALTER TABLE order_complaint ADD INDEX idx_complaint_shop_time (shop_id, create_time)',
    'DO 0');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 执行后可验证：
--   EXPLAIN SELECT COALESCE(SUM(o.total_amount), 0), COUNT(*) FROM order_info o
--     WHERE o.deleted = 0 AND o.seller_id = 1 AND o.pay_status IN (1,2,3) AND o.pay_time IS NOT NULL
--       AND o.pay_time >= '2026-09-10 00:00:00' AND o.pay_time < '2026-09-11 00:00:00' AND o.order_status NOT IN (0,4,15,16);
--   EXPLAIN SELECT COALESCE(SUM(r.refund_amount), 0) FROM refund_order r
--     WHERE r.seller_id = 1 AND r.refund_status = 3
--       AND r.refund_time >= '2026-09-10 00:00:00' AND r.refund_time < '2026-09-11 00:00:00';
