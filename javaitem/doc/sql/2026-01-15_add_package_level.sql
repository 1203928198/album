-- ============================================================
-- 会员套餐等级控制 - 数据库变更脚本
-- @author BlackJack
-- @date 2026-01-15
-- ============================================================

-- 1. 为 admin_package 表添加 level 字段（允许NULL，唯一约束）
ALTER TABLE admin_package 
    ADD COLUMN level INT DEFAULT NULL COMMENT '套餐等级，数字越大等级越高，不可重复';

-- 2. 添加唯一索引 uk_level
ALTER TABLE admin_package 
    ADD UNIQUE INDEX uk_level (level);

-- 3. 更新现有套餐的level值（云相册=1，商城版=2，企业版=3）
-- 注意：根据实际套餐名称调整WHERE条件
UPDATE admin_package SET level = 1 WHERE package_name LIKE '%云相册%';
UPDATE admin_package SET level = 2 WHERE package_name LIKE '%商城%';
UPDATE admin_package SET level = 3 WHERE package_name LIKE '%企业%';

-- 验证更新结果
SELECT id, package_name, level FROM admin_package ORDER BY level;
