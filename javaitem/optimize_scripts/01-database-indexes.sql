-- HT商城系统数据库索引优化脚本
-- 为核心业务表添加性能索引，提升查询效率

USE ht_db;

-- ==================== 开始索引优化 ====================
SELECT '开始数据库索引优化...' AS status;

-- ==================== 用户表索引 ====================
SELECT '优化用户表索引...' AS status;

-- 用户名唯一索引（如果不存在）
CREATE UNIQUE INDEX IF NOT EXISTS idx_user_username ON sys_user(username);

-- 手机号索引
CREATE INDEX IF NOT EXISTS idx_user_phone ON sys_user(phone);

-- 邮箱索引
CREATE INDEX IF NOT EXISTS idx_user_email ON sys_user(email);

-- 状态和VIP状态组合索引
CREATE INDEX IF NOT EXISTS idx_user_status_vip ON sys_user(status, is_vip);

-- 创建时间索引（用于统计和分页）
CREATE INDEX IF NOT EXISTS idx_user_create_time ON sys_user(create_time);

-- ==================== 商品表索引 ====================
SELECT '优化商品表索引...' AS status;

-- 分类和状态组合索引（商品列表查询）
CREATE INDEX IF NOT EXISTS idx_product_category_status ON product_info(category_id, status);

-- 状态、热门、新品组合索引（首页推荐）
CREATE INDEX IF NOT EXISTS idx_product_status_hot_new ON product_info(status, is_hot, is_new);

-- 商品名称索引（搜索功能）
CREATE INDEX IF NOT EXISTS idx_product_name ON product_info(name);

-- 价格索引（价格排序）
CREATE INDEX IF NOT EXISTS idx_product_price ON product_info(price);

-- 销量索引（销量排序）
CREATE INDEX IF NOT EXISTS idx_product_sales ON product_info(sales);

-- 创建时间索引（新品排序）
CREATE INDEX IF NOT EXISTS idx_product_create_time ON product_info(create_time);

-- 库存索引（库存管理）
CREATE INDEX IF NOT EXISTS idx_product_inventory ON product_info(inventory);

-- ==================== 订单表索引 ====================
SELECT '优化订单表索引...' AS status;

-- 订单号唯一索引
CREATE UNIQUE INDEX IF NOT EXISTS idx_order_no ON sys_order(order_no);

-- 用户ID和状态组合索引（用户订单列表）
CREATE INDEX IF NOT EXISTS idx_order_user_status ON sys_order(user_id, status);

-- 用户ID和创建时间组合索引（用户订单时间排序）
CREATE INDEX IF NOT EXISTS idx_order_user_time ON sys_order(user_id, create_time);

-- 状态和创建时间组合索引（管理后台订单管理）
CREATE INDEX IF NOT EXISTS idx_order_status_time ON sys_order(status, create_time);

-- 支付状态索引
CREATE INDEX IF NOT EXISTS idx_order_pay_status ON sys_order(pay_status);

-- 创建时间索引（订单统计）
CREATE INDEX IF NOT EXISTS idx_order_create_time ON sys_order(create_time);

-- 更新时间索引
CREATE INDEX IF NOT EXISTS idx_order_update_time ON sys_order(update_time);

-- ==================== 订单项表索引 ====================
SELECT '优化订单项表索引...' AS status;

-- 订单号索引（查询订单详情）
CREATE INDEX IF NOT EXISTS idx_order_item_order_no ON order_item(order_no);

-- 商品ID索引（商品销量统计）
CREATE INDEX IF NOT EXISTS idx_order_item_product_id ON order_item(product_id);

-- 订单号和商品ID组合索引
CREATE INDEX IF NOT EXISTS idx_order_item_order_product ON order_item(order_no, product_id);

-- ==================== 支付表索引 ====================
SELECT '优化支付表索引...' AS status;

-- 支付订单号唯一索引
CREATE UNIQUE INDEX IF NOT EXISTS idx_payment_pay_order_no ON payment_order(pay_order_no);

-- 业务订单号索引（关联订单）
CREATE INDEX IF NOT EXISTS idx_payment_biz_order_no ON payment_order(biz_order_no);

-- 支付状态和创建时间组合索引
CREATE INDEX IF NOT EXISTS idx_payment_status_time ON payment_order(pay_status, create_time);

-- 用户ID和支付状态组合索引
CREATE INDEX IF NOT EXISTS idx_payment_user_status ON payment_order(user_id, pay_status);

-- 支付时间索引
CREATE INDEX IF NOT EXISTS idx_payment_pay_time ON payment_order(pay_time);

-- 第三方支付单号索引
CREATE INDEX IF NOT EXISTS idx_payment_third_pay_no ON payment_order(third_pay_no);

-- ==================== 钱包表索引 ====================
SELECT '优化钱包表索引...' AS status;

-- 用户ID和账户类型组合唯一索引
CREATE UNIQUE INDEX IF NOT EXISTS idx_wallet_user_type ON wallet_account(user_id, account_type);

-- 账户状态索引
CREATE INDEX IF NOT EXISTS idx_wallet_status ON wallet_account(status);

-- ==================== 钱包流水表索引 ====================
SELECT '优化钱包流水表索引...' AS status;

-- 用户ID和创建时间组合索引（用户流水查询）
CREATE INDEX IF NOT EXISTS idx_wallet_log_user_time ON wallet_log(user_id, create_time);

-- 账户ID和创建时间组合索引
CREATE INDEX IF NOT EXISTS idx_wallet_log_account_time ON wallet_log(account_id, create_time);

-- 业务类型索引
CREATE INDEX IF NOT EXISTS idx_wallet_log_biz_type ON wallet_log(biz_type);

-- 业务订单号索引
CREATE INDEX IF NOT EXISTS idx_wallet_log_biz_no ON wallet_log(biz_order_no);

-- ==================== 用户地址表索引 ====================
SELECT '优化用户地址表索引...' AS status;

-- 用户ID索引
CREATE INDEX IF NOT EXISTS idx_address_user_id ON sys_user_address(user_id);

-- 用户ID和默认地址组合索引
CREATE INDEX IF NOT EXISTS idx_address_user_default ON sys_user_address(user_id, is_default);

-- ==================== 购物车表索引 ====================
SELECT '优化购物车表索引...' AS status;

-- 用户ID索引
CREATE INDEX IF NOT EXISTS idx_cart_user_id ON shopping_cart(user_id);

-- 用户ID和商品ID组合索引（防重复加购）
CREATE INDEX IF NOT EXISTS idx_cart_user_product ON shopping_cart(user_id, product_id);

-- 商品ID索引
CREATE INDEX IF NOT EXISTS idx_cart_product_id ON shopping_cart(product_id);

-- ==================== 商品分类表索引 ====================
SELECT '优化商品分类表索引...' AS status;

-- 父级分类ID索引
CREATE INDEX IF NOT EXISTS idx_category_parent_id ON product_category(parent_id);

-- 层级索引
CREATE INDEX IF NOT EXISTS idx_category_level ON product_category(level);

-- 排序索引
CREATE INDEX IF NOT EXISTS idx_category_sort ON product_category(sort_order);

-- 状态索引
CREATE INDEX IF NOT EXISTS idx_category_status ON product_category(status);

-- ==================== 优惠券表索引 ====================
SELECT '优化优惠券表索引...' AS status;

-- 优惠券类型索引
CREATE INDEX IF NOT EXISTS idx_coupon_type ON coupon(type);

-- 状态和时间组合索引（有效优惠券查询）
CREATE INDEX IF NOT EXISTS idx_coupon_status_time ON coupon(status, start_time, end_time);

-- 创建时间索引
CREATE INDEX IF NOT EXISTS idx_coupon_create_time ON coupon(create_time);

-- ==================== 用户优惠券表索引 ====================
SELECT '优化用户优惠券表索引...' AS status;

-- 用户ID和状态组合索引
CREATE INDEX IF NOT EXISTS idx_user_coupon_user_status ON user_coupon(user_id, status);

-- 优惠券ID索引
CREATE INDEX IF NOT EXISTS idx_user_coupon_coupon_id ON user_coupon(coupon_id);

-- 使用时间索引
CREATE INDEX IF NOT EXISTS idx_user_coupon_use_time ON user_coupon(use_time);

-- ==================== 会员卡包表索引 ====================
SELECT '优化会员卡包表索引...' AS status;

-- 状态和排序组合索引
CREATE INDEX IF NOT EXISTS idx_card_package_status_sort ON card_package(status, sort_order);

-- 价格索引
CREATE INDEX IF NOT EXISTS idx_card_package_price ON card_package(price);

-- ==================== 用户会员表索引 ====================
SELECT '优化用户会员表索引...' AS status;

-- 用户ID索引
CREATE INDEX IF NOT EXISTS idx_user_membership_user_id ON user_membership(user_id);

-- 状态和到期时间组合索引
CREATE INDEX IF NOT EXISTS idx_user_membership_status_expire ON user_membership(status, expire_time);

-- 卡包ID索引
CREATE INDEX IF NOT EXISTS idx_user_membership_package_id ON user_membership(package_id);

-- ==================== 系统配置表索引 ====================
SELECT '优化系统配置表索引...' AS status;

-- 配置键唯一索引
CREATE UNIQUE INDEX IF NOT EXISTS idx_config_key ON sys_config(config_key);

-- ==================== 文件上传表索引 ====================
SELECT '优化文件上传表索引...' AS status;

-- 用户ID索引
CREATE INDEX IF NOT EXISTS idx_file_user_id ON file_upload(user_id);

-- 文件类型索引
CREATE INDEX IF NOT EXISTS idx_file_type ON file_upload(file_type);

-- 创建时间索引
CREATE INDEX IF NOT EXISTS idx_file_create_time ON file_upload(create_time);

-- 文件路径索引
CREATE INDEX IF NOT EXISTS idx_file_path ON file_upload(file_path);

-- ==================== 索引优化完成 ====================
SELECT '数据库索引优化完成！' AS status;

-- 显示索引统计信息
SELECT 
    TABLE_NAME as '表名',
    INDEX_NAME as '索引名',
    COLUMN_NAME as '列名',
    SEQ_IN_INDEX as '序号',
    NON_UNIQUE as '非唯一'
FROM information_schema.STATISTICS 
WHERE TABLE_SCHEMA = 'ht_db' 
AND INDEX_NAME != 'PRIMARY'
ORDER BY TABLE_NAME, INDEX_NAME, SEQ_IN_INDEX;

-- 显示表大小统计
SELECT 
    TABLE_NAME as '表名',
    TABLE_ROWS as '行数',
    ROUND(DATA_LENGTH/1024/1024, 2) as '数据大小(MB)',
    ROUND(INDEX_LENGTH/1024/1024, 2) as '索引大小(MB)',
    ROUND((DATA_LENGTH + INDEX_LENGTH)/1024/1024, 2) as '总大小(MB)'
FROM information_schema.TABLES 
WHERE TABLE_SCHEMA = 'ht_db'
ORDER BY (DATA_LENGTH + INDEX_LENGTH) DESC;
