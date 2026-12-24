-- 自提功能扩展：仓库名称、核销码、地图坐标、订单核销快照
-- 执行前请确认库名；列若已存在请跳过对应语句

-- A. pickup_point 扩展
ALTER TABLE `pickup_point`
    ADD COLUMN `warehouse_name` VARCHAR(100) DEFAULT NULL COMMENT '仓库名称' AFTER `name`,
    ADD COLUMN `verify_code` VARCHAR(32) DEFAULT NULL COMMENT '自提核销码（店铺维护）' AFTER `business_hours`,
    ADD COLUMN `latitude` DECIMAL(10,6) DEFAULT NULL COMMENT '纬度' AFTER `verify_code`,
    ADD COLUMN `longitude` DECIMAL(10,6) DEFAULT NULL COMMENT '经度' AFTER `latitude`;

-- B. order_info 自提核销快照
ALTER TABLE `order_info`
    ADD COLUMN `pickup_point_address` VARCHAR(255) DEFAULT NULL COMMENT '提货点地址快照' AFTER `pickup_point_name`,
    ADD COLUMN `pickup_point_phone` VARCHAR(20) DEFAULT NULL COMMENT '提货点电话快照' AFTER `pickup_point_address`,
    ADD COLUMN `pickup_warehouse_name` VARCHAR(100) DEFAULT NULL COMMENT '仓库名称快照' AFTER `pickup_point_phone`,
    ADD COLUMN `pickup_verify_code` VARCHAR(32) DEFAULT NULL COMMENT '自提核销码快照' AFTER `pickup_contact_phone`,
    ADD COLUMN `pickup_verified` TINYINT(1) DEFAULT 0 COMMENT '是否已核销 0否1是' AFTER `pickup_verify_code`,
    ADD COLUMN `pickup_verify_time` DATETIME DEFAULT NULL COMMENT '核销时间' AFTER `pickup_verified`,
    ADD COLUMN `pickup_latitude` DECIMAL(10,6) DEFAULT NULL COMMENT '提货点纬度快照' AFTER `pickup_verify_time`,
    ADD COLUMN `pickup_longitude` DECIMAL(10,6) DEFAULT NULL COMMENT '提货点经度快照' AFTER `pickup_latitude`;
