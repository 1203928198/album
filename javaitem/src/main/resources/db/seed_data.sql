-- HT商城系统种子数据
-- 包含管理员账号、测试用户、商品、会员套餐等基础数据

USE ht_db;

-- ==================== 管理员账号 ====================
-- 密码: admin123 (BCrypt加密后的值)
INSERT INTO `sys_user` (`id`, `username`, `password`, `nickname`, `avatar`, `email`, `phone`, `gender`, `status`, `is_vip`, `create_time`) VALUES
(1, 'admin', '$2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iKyF5PjPJSiMtdoYpyWuDtDi1.Lm', '系统管理员', NULL, 'admin@ht.com', '13800000001', 1, 1, 1, NOW()),
(2, 'test', '$2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iKyF5PjPJSiMtdoYpyWuDtDi1.Lm', '测试用户', NULL, 'test@ht.com', '13800000002', 1, 1, 0, NOW()),
(3, 'demo', '$2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iKyF5PjPJSiMtdoYpyWuDtDi1.Lm', '演示用户', NULL, 'demo@ht.com', '13800000003', 2, 1, 0, NOW());

-- ==================== 用户地址 ====================
INSERT INTO `sys_user_address` (`user_id`, `receiver_name`, `receiver_phone`, `province`, `city`, `district`, `detail_address`, `is_default`) VALUES
(2, '测试用户', '13800000002', '北京市', '北京市', '朝阳区', '朝阳路123号', 1),
(3, '演示用户', '13800000003', '上海市', '上海市', '浦东新区', '世纪大道456号', 1);

-- ==================== 商品分类 ====================
INSERT INTO `product_category` (`id`, `name`, `parent_id`, `level`, `sort_order`, `status`) VALUES
(1, '数码电子', 0, 1, 1, 1),
(2, '服装鞋帽', 0, 1, 2, 1),
(3, '家居生活', 0, 1, 3, 1),
(4, '手机通讯', 1, 2, 1, 1),
(5, '电脑办公', 1, 2, 2, 1),
(6, '男装', 2, 2, 1, 1),
(7, '女装', 2, 2, 2, 1);

-- ==================== 测试商品 ====================
INSERT INTO `product_info` (`id`, `name`, `description`, `category_id`, `price`, `original_price`, `stock`, `sales`, `main_image`, `detail_images`, `status`, `is_hot`, `is_new`, `create_time`) VALUES
(1, 'iPhone 15 Pro', '苹果iPhone 15 Pro 256GB 深空黑色', 4, 899900, 999900, 100, 0, '/uploads/products/iphone15pro.jpg', '["/uploads/products/iphone15pro_1.jpg","/uploads/products/iphone15pro_2.jpg"]', 1, 1, 1, NOW()),
(2, 'MacBook Pro 14英寸', 'Apple MacBook Pro 14英寸 M3芯片 16GB+512GB', 5, 1599900, 1799900, 50, 0, '/uploads/products/macbook14.jpg', '["/uploads/products/macbook14_1.jpg","/uploads/products/macbook14_2.jpg"]', 1, 1, 0, NOW()),
(3, '经典白衬衫', '100%纯棉商务休闲白衬衫', 6, 19900, 29900, 200, 0, '/uploads/products/shirt.jpg', '["/uploads/products/shirt_1.jpg","/uploads/products/shirt_2.jpg"]', 1, 0, 1, NOW()),
(4, '时尚连衣裙', '春夏新款雪纺连衣裙', 7, 15900, 19900, 150, 0, '/uploads/products/dress.jpg', '["/uploads/products/dress_1.jpg","/uploads/products/dress_2.jpg"]', 1, 1, 1, NOW()),
(5, '智能扫地机器人', '全自动扫地拖地一体机', 3, 159900, 199900, 80, 0, '/uploads/products/robot.jpg', '["/uploads/products/robot_1.jpg","/uploads/products/robot_2.jpg"]', 1, 1, 0, NOW());

-- ==================== 会员套餐 ====================
INSERT INTO `card_package` (`id`, `name`, `description`, `price`, `original_price`, `duration_days`, `benefits`, `status`, `sort_order`, `create_time`) VALUES
(1, '月度会员', '享受会员专属价格和服务', 2900, 3900, 30, '{"discount": 0.95, "free_shipping": true, "priority_support": true}', 1, 1, NOW()),
(2, '季度会员', '三个月会员套餐，更优惠', 7900, 11700, 90, '{"discount": 0.9, "free_shipping": true, "priority_support": true, "exclusive_products": true}', 1, 2, NOW()),
(3, '年度会员', '一年会员套餐，最划算', 29900, 46800, 365, '{"discount": 0.85, "free_shipping": true, "priority_support": true, "exclusive_products": true, "birthday_gift": true}', 1, 3, NOW());

-- ==================== 钱包账户 ====================
INSERT INTO `wallet_account` (`user_id`, `account_type`, `balance`, `pending_amount`, `frozen_amount`, `total_income`, `total_withdraw`, `status`, `create_time`) VALUES
(1, 1, 0, 0, 0, 0, 0, 1, NOW()),
(1, 2, 0, 0, 0, 0, 0, 1, NOW()),
(2, 1, 100000, 0, 0, 100000, 0, 1, NOW()),
(2, 2, 0, 0, 0, 0, 0, 1, NOW()),
(3, 1, 50000, 0, 0, 50000, 0, 1, NOW()),
(3, 2, 0, 0, 0, 0, 0, 1, NOW());

-- ==================== 银行卡信息 ====================
INSERT INTO `bank_card` (`user_id`, `bank_name`, `card_number`, `holder_name`, `id_card_number`, `phone_number`, `is_default`, `status`, `create_time`) VALUES
(2, '工商银行', '6222021234567890123', '测试用户', '110101199001011234', '13800000002', 1, 1, NOW()),
(3, '建设银行', '6227001234567890456', '演示用户', '110101199002022345', '13800000003', 1, 1, NOW());

-- ==================== 系统配置 ====================
INSERT INTO `sys_config` (`config_key`, `config_value`, `description`, `create_time`) VALUES
('system.name', 'HT商城系统', '系统名称', NOW()),
('system.version', '1.0.0', '系统版本', NOW()),
('payment.sandbox_mode', 'true', '支付沙箱模式', NOW()),
('file.upload.max_size', '10485760', '文件上传最大大小(10MB)', NOW()),
('user.default_avatar', '/static/images/default_avatar.png', '用户默认头像', NOW());

-- ==================== 优惠券模板 ====================
INSERT INTO `coupon` (`id`, `name`, `type`, `discount_amount`, `discount_percent`, `min_order_amount`, `max_discount_amount`, `total_count`, `used_count`, `start_time`, `end_time`, `status`, `create_time`) VALUES
(1, '新用户专享', 1, 1000, NULL, 5000, NULL, 1000, 0, NOW(), DATE_ADD(NOW(), INTERVAL 30 DAY), 1, NOW()),
(2, '满减优惠券', 1, 2000, NULL, 10000, NULL, 500, 0, NOW(), DATE_ADD(NOW(), INTERVAL 30 DAY), 1, NOW()),
(3, '会员专享9折', 2, NULL, 10, 0, 5000, 200, 0, NOW(), DATE_ADD(NOW(), INTERVAL 30 DAY), 1, NOW());

-- ==================== 商家店铺 ====================
INSERT INTO `shop_info` (`id`, `user_id`, `shop_name`, `shop_logo`, `shop_banner`, `description`, `contact_phone`, `business_hours`, `status`, `create_time`) VALUES
(1, 1, 'HT官方旗舰店', '/uploads/shops/official_logo.jpg', '/uploads/shops/official_banner.jpg', 'HT商城官方旗舰店，品质保证', '400-888-8888', '09:00-22:00', 1, NOW()),
(2, 2, '测试数码店', '/uploads/shops/digital_logo.jpg', '/uploads/shops/digital_banner.jpg', '专业数码产品销售', '13800000002', '10:00-20:00', 1, NOW());

-- ==================== 商品规格 ====================
INSERT INTO `product_spec` (`product_id`, `spec_name`, `spec_value`, `price_diff`, `stock`, `create_time`) VALUES
(1, '颜色', '深空黑色', 0, 50, NOW()),
(1, '颜色', '银色', 0, 30, NOW()),
(1, '颜色', '金色', 0, 20, NOW()),
(1, '存储', '256GB', 0, 60, NOW()),
(1, '存储', '512GB', 20000, 30, NOW()),
(1, '存储', '1TB', 40000, 10, NOW());

-- 提交事务
COMMIT;

-- 显示插入结果
SELECT '数据初始化完成' AS status;
SELECT COUNT(*) AS user_count FROM sys_user;
SELECT COUNT(*) AS product_count FROM product_info;
SELECT COUNT(*) AS package_count FROM card_package;
