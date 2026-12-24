-- =============================================================
-- 搜图与统计性能优化：统计相关索引（低峰执行，可重复执行安全）
-- 适用库：ht_db
-- 说明：MySQL 8.0 不支持 CREATE INDEX IF NOT EXISTS，
--       本脚本为"手工执行一次"的迁移（本工程未自动集成 Flyway 执行）。
--       已存在的同名索引会先 DROP 再重建，避免重复执行报错。
-- 涉及接口：
--   管理端首页统计（订单表全时段/今日聚合、访问日志计数）
--   商家端首页/趋势统计（seller_id + create_time 区间聚合）
--   财务指标（交易流水按账户类型/业务类型聚合）
-- =============================================================

-- 1) order_info：管理端"总销售额/今日销售额/客单价/订单数"按 (deleted, order_status, pay_time) 过滤
DROP INDEX IF EXISTS idx_order_del_status_paytime ON order_info;
ALTER TABLE order_info
    ADD INDEX idx_order_del_status_paytime (deleted, order_status, pay_time);

-- 2) order_info：商家端销售/趋势按 (seller_id, deleted, order_status, create_time) 过滤与分组
DROP INDEX IF EXISTS idx_order_seller_del_status_ctime ON order_info;
ALTER TABLE order_info
    ADD INDEX idx_order_seller_del_status_ctime (seller_id, deleted, order_status, create_time);

-- 3) user_visit_log：按类型+日期统计（管理端访问量图表），避免全表 COUNT
DROP INDEX IF EXISTS idx_visit_type_date ON user_visit_log;
ALTER TABLE user_visit_log
    ADD INDEX idx_visit_type_date (visit_type, visit_date);

-- 4) transaction_record：自营/佣金已结算金额按 (account_type, status, business_type) 过滤
DROP INDEX IF EXISTS idx_tr_acct_status_biz ON transaction_record;
ALTER TABLE transaction_record
    ADD INDEX idx_tr_acct_status_biz (account_type, status, business_type);

-- 5) wallet_account：自营/佣金提现金额按 account_type 聚合（表通常很小，仅在需要时启用；保留注释以说明意图）
DROP INDEX IF EXISTS idx_wa_acct_total_withdraw ON wallet_account;
ALTER TABLE wallet_account
    ADD INDEX idx_wa_acct_total_withdraw (account_type, total_withdraw_cent);

-- 执行后可验证：
--   EXPLAIN SELECT COALESCE(SUM(total_amount),0) FROM order_info WHERE deleted=0 AND order_status>=1 AND pay_time IS NOT NULL AND pay_time >= '2026-09-03 00:00:00' AND pay_time < '2026-09-04 00:00:00';
--   EXPLAIN SELECT COALESCE(SUM(total_amount),0) FROM order_info WHERE deleted=0 AND seller_id=1 AND order_status IN (1,2,3) AND create_time >= '2026-08-01 00:00:00' AND create_time < '2026-09-01 00:00:00';
