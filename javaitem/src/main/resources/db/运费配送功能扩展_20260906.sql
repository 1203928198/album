-- ============================================================
-- 运费配送功能扩展 20260906
-- 说明：模板级配送开关/提示语 + 条件包邮满X件 + 店铺提货点 + 订单配送快照
-- 权限：老板已确认允许测试库直接加字段；本脚本为一次性补丁，请勿重复执行
-- ============================================================

-- A. delivery_template 加列（模板级配送开关/提示语）
ALTER TABLE `delivery_template`
    ADD COLUMN `express_enabled` TINYINT(1) DEFAULT 1 COMMENT '支持快递开关（快递/快运/物流/跑腿）',
    ADD COLUMN `pickup_enabled` TINYINT(1) DEFAULT 0 COMMENT '支持自提开关',
    ADD COLUMN `express_order_tip` VARCHAR(500) COMMENT '快递下单提示语',
    ADD COLUMN `pickup_order_tip` VARCHAR(500) COMMENT '自提下单提示语',
    ADD COLUMN `pickup_need_contact` TINYINT(1) DEFAULT 0 COMMENT '自提客户姓名/手机号必填开关';

-- B. shipping_area 加列（条件包邮-满X件）
ALTER TABLE `shipping_area`
    ADD COLUMN `free_quantity` INT DEFAULT 0 COMMENT '条件包邮件数阈值，0=不按件数';

-- C. 新建 pickup_point（店铺级提货点）
CREATE TABLE IF NOT EXISTS `pickup_point` (
                                               `id` BIGINT AUTO_INCREMENT PRIMARY KEY,
                                               `user_id` BIGINT NOT NULL COMMENT '所属店铺用户ID',
                                               `name` VARCHAR(100) COMMENT '提货点名称',
                                               `phone` VARCHAR(20) COMMENT '联系电话',
                                               `province` VARCHAR(50) COMMENT '省',
                                               `city` VARCHAR(50) COMMENT '市',
                                               `area` VARCHAR(50) COMMENT '区',
                                               `address` VARCHAR(255) COMMENT '详细地址',
                                               `business_hours` VARCHAR(100) COMMENT '营业时间',
                                               `is_default` TINYINT(1) DEFAULT 0 COMMENT '默认提货点',
                                               `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
                                               `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
                                               `deleted` TINYINT(1) DEFAULT 0 COMMENT '逻辑删除'
    );
CREATE INDEX `idx_pickup_point_user` ON `pickup_point` (`user_id`, `deleted`);

-- D. order_info 加列（订单配送快照）
ALTER TABLE `order_info`
    ADD COLUMN `delivery_type` VARCHAR(20) DEFAULT 'express' COMMENT '配送方式 express/pickup',
    ADD COLUMN `pickup_point_id` BIGINT COMMENT '提货点ID快照',
    ADD COLUMN `pickup_point_name` VARCHAR(100) COMMENT '提货点名称快照',
    ADD COLUMN `pickup_contact_name` VARCHAR(50) COMMENT '自提客户姓名',
    ADD COLUMN `pickup_contact_phone` VARCHAR(20) COMMENT '自提客户手机号';