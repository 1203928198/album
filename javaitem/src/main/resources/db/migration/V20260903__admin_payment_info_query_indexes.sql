-- =============================================================
-- 需求6：管理端“支付信息查看”只读接口 查询性能优化（建议索引，人工低峰执行一次即可，可重复执行安全）
-- 适用库：ht_db
-- 说明：与同目录 V20260903__statistics_indexes.sql 等相同模式：
--       本工程未自动集成 Flyway 执行，本文件为"手工执行一次"的迁移脚本（不加表、不改表结构）。
--       已存在的同名索引会先 DROP 再重建，避免重复执行报错。
-- 涉及新接口：
--   GET /api/admin/payment-info/list    （默认 ORDER BY create_time DESC，条件含 pay_status/pay_method/user_id + create_time 区间）
--   GET /api/admin/payment-info/stats   （同一筛选条件的聚合，含按 pay_status 过滤与退款单关联子查询）
--   GET /api/admin/payment-info/{paymentId}（主键查，无需额外索引）
-- 现状依据（doc/sql/ht_db.sql）：
--   payment_order 已有单列索引：uk_pay_order_no / idx_biz_order_no / idx_user_id / idx_pay_status /
--     idx_pay_method / idx_third_pay_no / idx_create_time / idx_expire_time / idx_payment_order_channel_trade_no
--   refund_order   已有单列索引：uk_refund_no / idx_pay_order_no / idx_biz_order_no / idx_user_id ...
--   sys_user 关联字段主键 id（LEFT JOIN 命中主键，无需新增）
-- =============================================================

-- 1) payment_order：管理端常见筛选 "状态 + 时间区间 + 按 create_time 排序"
--    原单列 idx_pay_status / idx_create_time 无法同时满足"等值 pay_status + 范围 create_time"，
--    组合索引可让 ORDER BY create_time 走索引、避免 filesort（列表分页高频路径）。
DROP INDEX IF EXISTS idx_po_paystatus_ctime ON payment_order;
ALTER TABLE payment_order
    ADD INDEX idx_po_paystatus_ctime (pay_status, create_time);

-- 2) payment_order：管理端常见筛选 "支付渠道 + 时间区间"（列表按 create_time DESC）
DROP INDEX IF EXISTS idx_po_paymethod_ctime ON payment_order;
ALTER TABLE payment_order
    ADD INDEX idx_po_paymethod_ctime (pay_method, create_time);

-- 3) payment_order：管理端按"用户 + 时间区间"筛选（覆盖 idx_user_id 单列索引场景）
DROP INDEX IF EXISTS idx_po_user_ctime ON payment_order;
ALTER TABLE payment_order
    ADD INDEX idx_po_user_ctime (user_id, create_time);

-- 4) refund_order：列表行"最近一条退款单状态"子查询 与 详情"退款记录列表"
--    均以 refund_order.pay_order_no = payment_order.pay_order_no 关联并按 create_time 倒序取最新，
--    现有 idx_pay_order_no 已可支撑；增加 (pay_order_no, refund_status) 供统计聚合
--    （汇总卡片：按命中支付单关联退款单中 refund_status=3 的退款金额合计）过滤直达。
DROP INDEX IF EXISTS idx_ro_payno_refundstatus ON refund_order;
ALTER TABLE refund_order
    ADD INDEX idx_ro_payno_refundstatus (pay_order_no, refund_status);

-- 说明（关键字检索，按需核对，不重复建索引）：
--   * keyword 对 pay_order_no / biz_order_no / channel_trade_no / third_pay_no 使用 '%kw%' 前后模糊匹配，
--     无法走 B+ 树索引（表数据量到百万级后建议引入全文索引或 ES 检索，此处仅保留说明）。
--   * keyword 中的"用户关键字"通过 EXISTS(SELECT 1 FROM sys_user ...) 命中 sys_user 主键 id，
--     无需新增索引。
--   * 若某环境 payment_order.create_time 区分度低导致分页深翻页慢，可评估按 (create_time, id) 复合
--     排序的游标分页改造（本接口当前为 LIMIT offset 分页）。

-- 执行后可验证：
--   EXPLAIN SELECT po.id FROM payment_order po WHERE po.pay_status=3 AND po.create_time >= '2026-09-01 00:00:00'
--           AND po.create_time <= '2026-09-03 23:59:59' ORDER BY po.create_time DESC LIMIT 20;
--   EXPLAIN SELECT ro.refund_status FROM refund_order ro WHERE ro.pay_order_no='PAYxxxx'
--           ORDER BY ro.create_time DESC, ro.id DESC LIMIT 1;
