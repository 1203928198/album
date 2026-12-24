-- 运费模板、分类弹窗风格、订单实名信息数据库变更汇总
-- 适用：MySQL 5.7+
-- 注意：
-- 1. 执行前请先备份数据库。
-- 2. MySQL 5.7 的 ADD COLUMN 不支持 IF NOT EXISTS。
-- 3. 已经执行过对应迁移的数据库不要重复执行 ALTER TABLE。

SET NAMES utf8mb4;

-- ============================================================
-- 一、运费模板
-- ============================================================

-- 1. 运费区域规则：支持固定运费、按件数、按重量和地区规则。
CREATE TABLE IF NOT EXISTS `shipping_area` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `template_id` BIGINT NOT NULL COMMENT '运费模板ID',
    `name` VARCHAR(100) DEFAULT NULL COMMENT '区域名称',
    `provinces` TEXT COMMENT '省份列表(JSON)',
    `type` VARCHAR(20) DEFAULT NULL COMMENT '运费类型：free/fixed/byQuantity/byWeight',
    `fixed_price` DECIMAL(10,2) DEFAULT NULL COMMENT '固定运费',
    `free_threshold` DECIMAL(10,2) DEFAULT NULL COMMENT '包邮门槛',
    `condition_free` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否条件包邮：0-否，1-是',
    `max_quantity` INT DEFAULT NULL COMMENT '按件数计算的基础件数',
    `base_fee` DECIMAL(10,2) DEFAULT NULL COMMENT '基础运费',
    `add_quantity` INT NOT NULL DEFAULT 1 COMMENT '每增加件数',
    `add_fee` DECIMAL(10,2) DEFAULT NULL COMMENT '续件或续重运费',
    `max_weight` DECIMAL(10,2) DEFAULT NULL COMMENT '按重量计算的基础重量(kg)',
    `add_weight` DECIMAL(10,2) DEFAULT NULL COMMENT '每增加重量(kg)',
    `sort_order` INT NOT NULL DEFAULT 0 COMMENT '排序',
    `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '删除标记：0-正常，1-删除',
    PRIMARY KEY (`id`),
    KEY `idx_template_id` (`template_id`),
    KEY `idx_deleted` (`deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='运费区域表';

-- 2. 运费模板增加实名要求和不配送地区。
ALTER TABLE `delivery_template`
    ADD COLUMN `require_id_card` TINYINT(1) NOT NULL DEFAULT 0
        COMMENT '是否要求买家填写实名信息：0-否，1-是' AFTER `is_default`,
    ADD COLUMN `not_delivery_areas` TEXT
        COMMENT '不配送地区(JSON)' AFTER `require_id_card`;

-- 3. 商品绑定卖家自己的运费模板；为空时使用店铺默认模板。
-- 不在数 GB 级 sys_product 上增列/建索引，避免长时间 DDL 拖慢整个业务库。
CREATE TABLE IF NOT EXISTS `sys_product_delivery_template_binding` (
    `product_id` BIGINT NOT NULL COMMENT '商品ID',
    `delivery_template_id` BIGINT NOT NULL COMMENT '运费模板ID',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`product_id`),
    KEY `idx_delivery_template_id` (`delivery_template_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品单独运费模板绑定';

-- ============================================================
-- 二、商品分类弹窗风格
-- ============================================================

-- style1：默认高度；style2：展开高度。该偏好按用户全局保存。
ALTER TABLE `sys_user_pref`
    ADD COLUMN `category_sheet_style` VARCHAR(8) NOT NULL DEFAULT 'style1'
        COMMENT '商品分类弹窗风格：style1|style2' AFTER `view_mode`;

-- ============================================================
-- 三、订单实名信息
-- ============================================================

-- 是否要求实名由商品选中的运费模板决定。
-- 身份证号仅保存 AES-GCM 密文，不保存明文。
ALTER TABLE `order_info`
    ADD COLUMN `identity_required` TINYINT(1) NOT NULL DEFAULT 0
        COMMENT '是否需要买家实名信息：0-否，1-是' AFTER `receiver_info`,
    ADD COLUMN `buyer_real_name` VARCHAR(64) DEFAULT NULL
        COMMENT '买家实名姓名' AFTER `identity_required`,
    ADD COLUMN `buyer_id_card_ciphertext` VARCHAR(512) DEFAULT NULL
        COMMENT '买家身份证号（AES-GCM密文）' AFTER `buyer_real_name`;

-- ============================================================
-- 四、执行后结构检查
-- ============================================================

SHOW CREATE TABLE `shipping_area`;
SHOW COLUMNS FROM `delivery_template` LIKE 'require_id_card';
SHOW COLUMNS FROM `delivery_template` LIKE 'not_delivery_areas';
SHOW CREATE TABLE `sys_product_delivery_template_binding`;
SHOW COLUMNS FROM `sys_user_pref` LIKE 'category_sheet_style';
SHOW COLUMNS FROM `order_info` LIKE 'identity_required';
SHOW COLUMNS FROM `order_info` LIKE 'buyer_real_name';
SHOW COLUMNS FROM `order_info` LIKE 'buyer_id_card_ciphertext';
