-- =============================================================
-- 统计口径修复配套索引（手工执行一次；本工程未集成 Flyway 自动执行）
-- 适用库：ht_db（MySQL 8.0 / MariaDB 均可安全重复执行）
--
-- 背景：小程序端 /user/seller/statistics 与管理端 /admin/statistics/dashboard
--       已改为“少量聚合 SQL 的真实口径统计”，本脚本补齐这些聚合所需的联合索引，
--       避免窗口统计退化为全表扫描。
--
-- 幂等写法说明：MySQL 8.0 既不支持 CREATE INDEX IF NOT EXISTS，
--   也不支持 DROP INDEX IF EXISTS（后者是 MariaDB 语法，沿用旧脚本会导致整段中断）。
--   因此这里统一用 information_schema 判断 + PREPARE 动态执行，任何环境重复执行都不会报错。
-- =============================================================

-- 1) order_info：窗口内“已支付且未取消”订单聚合
--    条件：deleted + pay_status IN (1,2,3) + order_status NOT IN (0,4,15,16) + pay_time 区间
SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'order_info'
                      AND INDEX_NAME = 'idx_order_pay_status_time');
SET @ddl := IF(@idx_exists = 0,
    'ALTER TABLE order_info ADD INDEX idx_order_pay_status_time (deleted, pay_status, order_status, pay_time)',
    'DO 0');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 2) transaction_record：资金流入/流出/入账按业务类型 + 状态 + 时间聚合（平台级）
SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'transaction_record'
                      AND INDEX_NAME = 'idx_tr_biz_status_time');
SET @ddl := IF(@idx_exists = 0,
    'ALTER TABLE transaction_record ADD INDEX idx_tr_biz_status_time (business_type, status, create_time)',
    'DO 0');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 3) transaction_record：卖家维度资金统计（充值/提现/入账，user_id 优先）
SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'transaction_record'
                      AND INDEX_NAME = 'idx_tr_user_biz_status_time');
SET @ddl := IF(@idx_exists = 0,
    'ALTER TABLE transaction_record ADD INDEX idx_tr_user_biz_status_time (user_id, business_type, status, create_time)',
    'DO 0');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 4) refund_order：资金流出（订单退款，退款成功按退款完成时间归窗口）
SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'refund_order'
                      AND INDEX_NAME = 'idx_ro_status_time');
SET @ddl := IF(@idx_exists = 0,
    'ALTER TABLE refund_order ADD INDEX idx_ro_status_time (refund_status, refund_time)',
    'DO 0');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 5) commission_record：佣金（给商家）按用户 + 状态 + 结算时间聚合
SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'commission_record'
                      AND INDEX_NAME = 'idx_cr_user_status_settle');
SET @ddl := IF(@idx_exists = 0,
    'ALTER TABLE commission_record ADD INDEX idx_cr_user_status_settle (user_id, status, settle_time)',
    'DO 0');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 6) order_item：商品销量/利润按订单号关联 order_info（product_id 索引见
--    V20260911__create_daily_statement.sql 的 idx_order_item_product，此处不重复建）

-- 7) user_visit_log：访问人数/次数/看货人数按创建时间聚合（窗口统计以 create_time 为主过滤列；
--    另见 V20260911 的 (visit_type, target_id, create_time) 卖家维度索引）
SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'user_visit_log'
                      AND INDEX_NAME = 'idx_uvl_time_type_target');
SET @ddl := IF(@idx_exists = 0,
    'ALTER TABLE user_visit_log ADD INDEX idx_uvl_time_type_target (create_time, visit_type, target_id)',
    'DO 0');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 8) share_log：分享人数/次数/朋友圈/微信分享按创建时间 + 目标聚合
SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'share_log'
                      AND INDEX_NAME = 'idx_sl_time_target');
SET @ddl := IF(@idx_exists = 0,
    'ALTER TABLE share_log ADD INDEX idx_sl_time_target (create_time, share_target, is_successful)',
    'DO 0');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 9) product_share_record：商品分享历史按创建时间统计（表不存在时跳过，不报错）
SET @tbl_exists := (SELECT COUNT(*) FROM information_schema.TABLES
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'product_share_record');
SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'product_share_record'
                      AND INDEX_NAME = 'idx_psr_time_user');
SET @ddl := IF(@tbl_exists = 0, 'DO 0',
    IF(@idx_exists = 0,
       'ALTER TABLE product_share_record ADD INDEX idx_psr_time_user (create_time, user_id, product_id)',
       'DO 0'));
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 10) order_complaint：售后投诉窗口统计（管理端 + 卖家端）
SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'order_complaint'
                      AND INDEX_NAME = 'idx_oc_create_time');
SET @ddl := IF(@idx_exists = 0,
    'ALTER TABLE order_complaint ADD INDEX idx_oc_create_time (create_time)',
    'DO 0');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 11) order_info：卖家自己的热销商品/交易用户（/user/seller/*）按卖家 + 已支付口径 + pay_time 窗口聚合
--     （V20260912 第 1 条的 (deleted,pay_status,order_status,pay_time) 未含 seller_id，
--      V20260911 的 idx_order_seller_del_paytime 为 (seller_id,deleted,pay_time)，缺少支付状态列）
SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'order_info'
                      AND INDEX_NAME = 'idx_order_seller_pay_status_time');
SET @ddl := IF(@idx_exists = 0,
    'ALTER TABLE order_info ADD INDEX idx_order_seller_pay_status_time (seller_id, deleted, pay_status, order_status, pay_time)',
    'DO 0');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 12) refund_order：卖家成交用户的“售后数/退款金额”按卖家聚合到买家（user_id 分组）
SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'refund_order'
                      AND INDEX_NAME = 'idx_ro_seller_user_status_time');
SET @ddl := IF(@idx_exists = 0,
    'ALTER TABLE refund_order ADD INDEX idx_ro_seller_user_status_time (seller_id, user_id, refund_status, refund_time)',
    'DO 0');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 13) order_item：热销商品/交易用户利润按 order_no 关联 order_info（V20260911 只建了 product_id 索引）
SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'order_item'
                      AND INDEX_NAME = 'idx_order_item_order_no');
SET @ddl := IF(@idx_exists = 0,
    'ALTER TABLE order_item ADD INDEX idx_order_item_order_no (order_no)',
    'DO 0');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 执行后可用 EXPLAIN 验证（示例）：
--   EXPLAIN SELECT SUM(total_amount) FROM order_info
--     WHERE deleted = 0 AND pay_status IN (1,2,3) AND order_status NOT IN (0,4,15,16)
--       AND pay_time >= '2026-09-01 00:00:00' AND pay_time < '2026-09-02 00:00:00';
