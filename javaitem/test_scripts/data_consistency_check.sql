-- HT商城数据一致性检查SQL脚本
-- 检查订单、支付、库存、钱包等关键业务数据的一致性

USE ht_db;

-- ==================== 基础数据检查 ====================
SELECT '=== 基础数据统计 ===' AS check_type;

SELECT 
    '用户数据' AS table_name,
    COUNT(*) AS total_count,
    COUNT(CASE WHEN status = 1 THEN 1 END) AS active_count,
    COUNT(CASE WHEN is_vip = 1 THEN 1 END) AS vip_count
FROM sys_user;

SELECT 
    '商品数据' AS table_name,
    COUNT(*) AS total_count,
    COUNT(CASE WHEN status = 1 THEN 1 END) AS active_count,
    SUM(CASE WHEN inventory IS NOT NULL THEN inventory ELSE 0 END) AS total_inventory
FROM product_info;

SELECT 
    '订单数据' AS table_name,
    COUNT(*) AS total_count,
    COUNT(CASE WHEN status = 1 THEN 1 END) AS pending_count,
    COUNT(CASE WHEN status = 2 THEN 1 END) AS paid_count,
    COUNT(CASE WHEN status = 3 THEN 1 END) AS shipped_count,
    COUNT(CASE WHEN status = 4 THEN 1 END) AS completed_count,
    COUNT(CASE WHEN status = 5 THEN 1 END) AS cancelled_count
FROM sys_order;

-- ==================== 订单与支付一致性检查 ====================
SELECT '=== 订单与支付一致性检查 ===' AS check_type;

-- 检查已支付订单是否都有对应的支付记录
SELECT 
    '已支付订单缺少支付记录' AS issue_type,
    COUNT(*) AS issue_count
FROM sys_order o
LEFT JOIN payment_order p ON o.order_no = p.biz_order_no
WHERE o.status = 2 AND p.id IS NULL;

-- 检查支付成功但订单状态不正确的情况
SELECT 
    '支付成功但订单状态异常' AS issue_type,
    COUNT(*) AS issue_count
FROM payment_order p
INNER JOIN sys_order o ON p.biz_order_no = o.order_no
WHERE p.pay_status = 3 AND o.status NOT IN (2, 3, 4);

-- 检查订单金额与支付金额不一致的情况
SELECT 
    '订单金额与支付金额不一致' AS issue_type,
    COUNT(*) AS issue_count
FROM sys_order o
INNER JOIN payment_order p ON o.order_no = p.biz_order_no
WHERE ABS(o.total_amount - p.pay_amount) > 1; -- 允许1分的误差

-- ==================== 库存一致性检查 ====================
SELECT '=== 库存一致性检查 ===' AS check_type;

-- 检查负库存商品
SELECT 
    '负库存商品' AS issue_type,
    COUNT(*) AS issue_count
FROM product_info
WHERE inventory < 0;

-- 显示负库存商品详情
SELECT 
    id,
    name,
    inventory,
    status
FROM product_info
WHERE inventory < 0
LIMIT 10;

-- 检查订单项与商品库存的逻辑一致性（简化检查）
SELECT 
    '可能的库存异常' AS issue_type,
    COUNT(DISTINCT oi.product_id) AS affected_products
FROM order_item oi
INNER JOIN sys_order o ON oi.order_no = o.order_no
INNER JOIN product_info p ON oi.product_id = p.id
WHERE o.status IN (2, 3, 4) -- 已支付、已发货、已完成的订单
AND p.inventory < 0; -- 但商品库存为负

-- ==================== 钱包一致性检查 ====================
SELECT '=== 钱包一致性检查 ===' AS check_type;

-- 检查钱包余额是否为负
SELECT 
    '负余额钱包' AS issue_type,
    COUNT(*) AS issue_count
FROM wallet_account
WHERE balance < 0;

-- 检查钱包账户与用户的对应关系
SELECT 
    '孤立钱包账户' AS issue_type,
    COUNT(*) AS issue_count
FROM wallet_account w
LEFT JOIN sys_user u ON w.user_id = u.id
WHERE u.id IS NULL;

-- 检查用户是否都有钱包账户
SELECT 
    '缺少钱包账户的用户' AS issue_type,
    COUNT(*) AS issue_count
FROM sys_user u
LEFT JOIN wallet_account w ON u.id = w.user_id AND w.account_type = 1
WHERE u.status = 1 AND w.id IS NULL;

-- ==================== 订单项一致性检查 ====================
SELECT '=== 订单项一致性检查 ===' AS check_type;

-- 检查订单项总金额与订单总金额是否一致
SELECT 
    '订单金额不一致' AS issue_type,
    COUNT(*) AS issue_count
FROM (
    SELECT 
        o.order_no,
        o.total_amount AS order_total,
        COALESCE(SUM(oi.total_amount), 0) AS items_total
    FROM sys_order o
    LEFT JOIN order_item oi ON o.order_no = oi.order_no
    GROUP BY o.order_no, o.total_amount
    HAVING ABS(o.total_amount - COALESCE(SUM(oi.total_amount), 0)) > 1
) AS inconsistent_orders;

-- 检查孤立的订单项（没有对应订单）
SELECT 
    '孤立订单项' AS issue_type,
    COUNT(*) AS issue_count
FROM order_item oi
LEFT JOIN sys_order o ON oi.order_no = o.order_no
WHERE o.id IS NULL;

-- ==================== 用户地址一致性检查 ====================
SELECT '=== 用户地址一致性检查 ===' AS check_type;

-- 检查孤立的用户地址
SELECT 
    '孤立用户地址' AS issue_type,
    COUNT(*) AS issue_count
FROM sys_user_address a
LEFT JOIN sys_user u ON a.user_id = u.id
WHERE u.id IS NULL;

-- 检查用户是否有多个默认地址
SELECT 
    '多个默认地址的用户' AS issue_type,
    COUNT(*) AS issue_count
FROM (
    SELECT user_id
    FROM sys_user_address
    WHERE is_default = 1
    GROUP BY user_id
    HAVING COUNT(*) > 1
) AS multi_default;

-- ==================== 时间一致性检查 ====================
SELECT '=== 时间一致性检查 ===' AS check_type;

-- 检查创建时间晚于更新时间的记录
SELECT 
    '订单时间异常' AS issue_type,
    COUNT(*) AS issue_count
FROM sys_order
WHERE create_time > update_time;

SELECT 
    '支付时间异常' AS issue_type,
    COUNT(*) AS issue_count
FROM payment_order
WHERE create_time > update_time
OR (pay_time IS NOT NULL AND pay_time < create_time);

-- ==================== 状态一致性检查 ====================
SELECT '=== 状态一致性检查 ===' AS check_type;

-- 检查已删除但状态仍为正常的记录
SELECT 
    '删除状态异常的商品' AS issue_type,
    COUNT(*) AS issue_count
FROM product_info
WHERE deleted = 1 AND status = 1;

-- 检查状态值是否在合法范围内
SELECT 
    '订单状态异常' AS issue_type,
    COUNT(*) AS issue_count
FROM sys_order
WHERE status NOT IN (1, 2, 3, 4, 5);

SELECT 
    '支付状态异常' AS issue_type,
    COUNT(*) AS issue_count
FROM payment_order
WHERE pay_status NOT IN (1, 2, 3, 4);

-- ==================== 汇总报告 ====================
SELECT '=== 数据一致性检查汇总 ===' AS check_type;

SELECT 
    NOW() AS check_time,
    '数据一致性检查完成' AS status,
    '请关注上述检查结果中issue_count > 0的项目' AS note;

-- 显示最近的一些关键业务数据
SELECT '最近10个订单状态' AS info;
SELECT 
    order_no,
    status,
    total_amount,
    create_time
FROM sys_order
ORDER BY create_time DESC
LIMIT 10;

SELECT '最近10个支付记录' AS info;
SELECT 
    pay_order_no,
    biz_order_no,
    pay_status,
    pay_amount,
    pay_time
FROM payment_order
ORDER BY create_time DESC
LIMIT 10;
