-- 清理示例数据（谨慎执行，仅清理本次演示相关的行）
SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS=0;
DELETE FROM shopping_cart WHERE user_id IN (SELECT id FROM sys_user WHERE openid IN ('demo_buyer'));
DELETE FROM order_item WHERE order_no LIKE 'O%';
DELETE FROM order_info WHERE order_no LIKE 'O%';
DELETE FROM sys_product WHERE name LIKE '演示商品%';
DELETE FROM sys_user_address WHERE user_id IN (SELECT id FROM sys_user WHERE openid IN ('demo_buyer'));
DELETE FROM sys_user WHERE openid IN ('demo_buyer','demo_seller');
SET FOREIGN_KEY_CHECKS=1;

-- 插入用户（买家/卖家），密码使用BCrypt(123456)
INSERT INTO sys_user (username, password, nickname, email, phone, status, create_time, update_time, openid, unionid, avatar_name, avatar_url, gender, country, province, city, deleted)
VALUES
('buyer1', '$2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iAt6Z5EHsM8lE9lBOsl7iKTVEFDi', '演示买家', 'buyer1@example.com', '13800000001', 1, NOW(), NOW(), 'demo_buyer', NULL, NULL, '', 0, '中国', '江苏', '南京', 0),
('seller1', '$2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iAt6Z5EHsM8lE9lBOsl7iKTVEFDi', '演示商家', 'seller1@example.com', '13800000002', 1, NOW(), NOW(), 'demo_seller', NULL, NULL, '', 0, '中国', '江苏', '南京', 0);

-- 记录用户ID
SET @buyer_id = (SELECT id FROM sys_user WHERE openid='demo_buyer' LIMIT 1);
SET @seller_id = (SELECT id FROM sys_user WHERE openid='demo_seller' LIMIT 1);

-- 插入地址（买家）
INSERT INTO sys_user_address (user_id, name, phone, province, city, area, address, is_default, create_time, update_time, deleted)
VALUES
(@buyer_id, '张三', '13800000001', '江苏省', '南京市', '鼓楼区', '中央路100号', 1, NOW(), NOW(), 0),
(@buyer_id, '李四', '13800000001', '江苏省', '南京市', '玄武区', '珠江路200号', 0, NOW(), NOW(), 0);

-- 插入商品（发布态，库存充足，图片使用前端静态默认图）
INSERT INTO sys_product (name, description, image_list, detail_list, viewer, category_list, price, price_type, inventory, status, create_user_id, create_time, update_time, deleted)
VALUES
('演示商品A', '纯棉T恤，舒适透气', '["/static/default-goods.png"]', '["/static/default-goods.png"]', 'PUBLIC', '["夏季","上衣"]', 59.90, 1, 999, 1, @seller_id, NOW(), NOW(), 0),
('演示商品B', '蓝牙耳机，降噪好音质', '["/static/default-goods.png"]', '["/static/default-goods.png"]', 'PUBLIC', '["数码","耳机"]', 199.00, 1, 500, 1, @seller_id, NOW(), NOW(), 0),
('演示商品C', '运动水杯，安全材质', '["/static/default-goods.png"]', '["/static/default-goods.png"]', 'PUBLIC', '["运动","户外"]', 39.90, 1, 800, 1, @seller_id, NOW(), NOW(), 0);

-- 记录商品ID
SET @p1 = (SELECT id FROM sys_product WHERE name='演示商品A' LIMIT 1);
SET @p2 = (SELECT id FROM sys_product WHERE name='演示商品B' LIMIT 1);
SET @p3 = (SELECT id FROM sys_product WHERE name='演示商品C' LIMIT 1);

-- 预置购物车（买家，选中两条）
INSERT INTO shopping_cart (user_id, product_id, product_spec, quantity, selected, create_time, update_time)
VALUES
(@buyer_id, @p1, '颜色:白|尺码:L', 2, 1, NOW(), NOW()),
(@buyer_id, @p2, '颜色:黑|版本:标准', 1, 1, NOW(), NOW());

-- 可选：预置一笔历史订单（已完成），含两条订单项，便于订单列表/详情演示
SET @order_no_demo = CONCAT('O', UNIX_TIMESTAMP(), FLOOR(RAND()*9000+1000));
INSERT INTO order_info (order_no, user_id, seller_id, product_id, product_name, product_image, product_spec, quantity, unit_price, total_amount, order_status, address_id, receiver_info, remark, create_time, update_time, pay_time)
VALUES (@order_no_demo, @buyer_id, @seller_id, @p1, '演示商品A', '/static/default-goods.png', '颜色:白|尺码:L', 1, 59.90, 259.90, 3, (SELECT id FROM sys_user_address WHERE user_id=@buyer_id AND is_default=1 LIMIT 1), '{"name":"张三","phone":"13800000001","province":"江苏省","city":"南京市","area":"鼓楼区","address":"中央路100号"}', '历史订单示例', NOW(), NOW(), DATE_SUB(NOW(), INTERVAL 1 DAY));
INSERT INTO order_item (order_no, product_id, product_name, product_image, product_spec, quantity, unit_price, total_amount, create_time)
VALUES
(@order_no_demo, @p1, '演示商品A', '/static/default-goods.png', '颜色:白|尺码:L', 1, 59.90, 59.90, NOW()),
(@order_no_demo, @p2, '演示商品B', '/static/default-goods.png', '颜色:黑|版本:标准', 1, 199.00, 199.00, NOW());

-- （可选）预置支付订单（支付成功）
-- INSERT INTO payment_order (...)

-- 输出核对
SELECT 'buyer_id' AS k, @buyer_id AS v UNION ALL
SELECT 'seller_id', @seller_id UNION ALL
SELECT 'p1', @p1 UNION ALL
SELECT 'p2', @p2 UNION ALL
SELECT 'p3', @p3 UNION ALL
SELECT 'order_demo', @order_no_demo;

