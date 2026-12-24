-- =============================================================
-- 需求6：管理端「支付信息查看」只读接口 查询索引 —— MySQL 8.x 安全修正版（只增不删，可重复执行安全）
-- 适用库：ht_db
-- 对应原脚本：V20260903__admin_payment_info_query_indexes.sql
--
-- 【为什么需要本文件】
--   原脚本 V20260903__admin_payment_info_query_indexes.sql 使用了 MariaDB 专有语法：
--       DROP INDEX IF EXISTS <索引名> ON <表名>;
--   线上数据库实测为 MySQL 8.4.10。MySQL 既不支持 CREATE INDEX IF NOT EXISTS，
--   也不支持 DROP INDEX IF EXISTS（后者为 MariaDB 语法），直接执行报：
--       ERROR 1064 (42000): You have an error in your SQL syntax ... near 'IF EXISTS ...'
--   由于该 DROP 是原脚本的**首条语句**，而 mysql 客户端在批处理模式下遇错即中止，
--   结果是整个脚本在第 1 条语句处中断，**4 个索引一个都建不成**。
--   因此新增本修正版：索引名与列定义**逐字沿用原脚本**，仅替换幂等写法。
--
-- 【幂等写法】information_schema 判断 + PREPARE/EXECUTE
--     · 表不存在   → 跳过该条（不报错，也不中断后续语句）
--     · 索引已存在 → 跳过（重复执行安全）
--     · 索引不存在 → 执行 ALTER TABLE ... ADD INDEX
--   （与本目录 V20260903__p0_1_statistics_indexes.sql、
--     V20260903__vector_sync_status_query_indexes.sql、V20260912__statistics_metrics_indexes.sql 一致）
--
-- 【只增不删】
--   本脚本不含任何 DROP 语句。若线上已存在同名索引但列构成与预期不同，
--   本脚本会因其「已存在」而跳过，**不会自动 DROP 重建**；
--   若确需调整定义，请人工核对后单独处理（先 DROP 再 ADD），不要依赖本脚本。
--
-- 【执行方式】本工程未集成 Flyway 自动执行，需人工在低峰期执行一次：
--   mysql -u<user> -p<pass> ht_db < V20260919__admin_payment_info_query_indexes_mysql8.sql
--
-- 【索引清单（与原脚本完全一致）】
--   接口路径：
--     GET /api/admin/payment-info/list     （默认 ORDER BY create_time DESC，
--                                           条件含 pay_status/pay_method/user_id + create_time 区间）
--     GET /api/admin/payment-info/stats    （同一筛选条件的聚合，含按 pay_status 过滤与退款单关联子查询）
--     GET /api/admin/payment-info/{paymentId}（主键查，无需额外索引）
--   1) payment_order.idx_po_paystatus_ctime   (pay_status, create_time)
--      —— 原单列 idx_pay_status / idx_create_time 无法同时满足「等值 pay_status + 范围 create_time」，
--         组合索引可让 ORDER BY create_time 走索引、避免 filesort（列表分页高频路径）。
--   2) payment_order.idx_po_paymethod_ctime   (pay_method, create_time)
--      —— 管理端常见筛选「支付渠道 + 时间区间」（列表按 create_time DESC）。
--   3) payment_order.idx_po_user_ctime        (user_id, create_time)
--      —— 管理端按「用户 + 时间区间」筛选（覆盖 idx_user_id 单列索引场景）。
--   4) refund_order.idx_ro_payno_refundstatus (pay_order_no, refund_status)
--      —— 列表行「最近一条退款单状态」子查询 与 详情「退款记录列表」均以
--         refund_order.pay_order_no = payment_order.pay_order_no 关联并按 create_time 倒序取最新；
--         现有 idx_pay_order_no 已可支撑，增加 (pay_order_no, refund_status) 供统计聚合
--         （汇总卡片：按命中支付单关联退款单中 refund_status=3 的退款金额合计）过滤直达。
--
-- 【说明（关键字检索，按需核对，不重复建索引）】
--   * keyword 对 pay_order_no / biz_order_no / channel_trade_no / third_pay_no 使用 '%kw%'
--     前后模糊匹配，无法走 B+ 树索引（表数据量到百万级后建议引入全文索引或 ES 检索，此处仅保留说明）。
--   * keyword 中的「用户关键字」通过 EXISTS(SELECT 1 FROM sys_user ...) 命中 sys_user 主键 id，
--     无需新增索引。
-- =============================================================

-- 1) payment_order：状态 + 时间区间 + 按 create_time 排序（列表分页高频路径）
SET @tbl_exists := (SELECT COUNT(*) FROM information_schema.TABLES
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'payment_order');
SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'payment_order'
                      AND INDEX_NAME = 'idx_po_paystatus_ctime');
SET @ddl := IF(@tbl_exists > 0 AND @idx_exists = 0,
    'ALTER TABLE payment_order ADD INDEX idx_po_paystatus_ctime (pay_status, create_time)',
    'DO 0');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 2) payment_order：支付渠道 + 时间区间（列表按 create_time DESC）
SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'payment_order'
                      AND INDEX_NAME = 'idx_po_paymethod_ctime');
SET @ddl := IF(@tbl_exists > 0 AND @idx_exists = 0,
    'ALTER TABLE payment_order ADD INDEX idx_po_paymethod_ctime (pay_method, create_time)',
    'DO 0');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 3) payment_order：按「用户 + 时间区间」筛选
SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'payment_order'
                      AND INDEX_NAME = 'idx_po_user_ctime');
SET @ddl := IF(@tbl_exists > 0 AND @idx_exists = 0,
    'ALTER TABLE payment_order ADD INDEX idx_po_user_ctime (user_id, create_time)',
    'DO 0');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 4) refund_order：pay_order_no + refund_status（统计聚合过滤直达）
SET @tbl_exists := (SELECT COUNT(*) FROM information_schema.TABLES
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'refund_order');
SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'refund_order'
                      AND INDEX_NAME = 'idx_ro_payno_refundstatus');
SET @ddl := IF(@tbl_exists > 0 AND @idx_exists = 0,
    'ALTER TABLE refund_order ADD INDEX idx_ro_payno_refundstatus (pay_order_no, refund_status)',
    'DO 0');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 执行后可验证（应返回 4 行）：
--   SELECT TABLE_NAME, INDEX_NAME, GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX)
--     FROM information_schema.STATISTICS
--    WHERE TABLE_SCHEMA = DATABASE()
--      AND INDEX_NAME IN ('idx_po_paystatus_ctime','idx_po_paymethod_ctime',
--                         'idx_po_user_ctime','idx_ro_payno_refundstatus')
--    GROUP BY TABLE_NAME, INDEX_NAME;
-- 执行后可用 EXPLAIN 验证（示例）：
--   EXPLAIN SELECT po.id FROM payment_order po WHERE po.pay_status=3 AND po.create_time >= '2026-09-01 00:00:00'
--           AND po.create_time <= '2026-09-03 23:59:59' ORDER BY po.create_time DESC LIMIT 20;
--   EXPLAIN SELECT ro.refund_status FROM refund_order ro WHERE ro.pay_order_no='PAYxxxx'
--           ORDER BY ro.create_time DESC, ro.id DESC LIMIT 1;
