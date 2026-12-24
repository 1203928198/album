-- ============================================================================
-- 迁移版本: V20260917_002__add_shop_list_page_size_config.sql
-- 功能: 店铺商品列表（风格4 列表式）每页显示条数配置 —— 初始数据
-- 背景（需求）: 新增两个 system_config 配置项，分别控制风格4 列表式展示下
--   1) 置顶列表每页条数（shop_list_pinned_page_size）：横向滚动，向右滚到底续加载下一页
--   2) 普通列表每页条数（shop_list_normal_page_size）：竖向滚动，向下滚到底续加载下一页
--   C 端经公开接口 GET /config/shop-list-page-size 读取；管理端仅写 DB，不关心读取方。
-- 处理: 仅插入初始默认值（10）。以 config_key 唯一索引判断，已存在（含管理端已修改过值）
--   则跳过，重复执行不会覆盖已有配置值。
-- 说明: 本脚本幂等，可重复执行。执行前可用下面语句确认是否已存在：
--   SELECT * FROM system_config
--    WHERE config_key IN ('shop_list_pinned_page_size','shop_list_normal_page_size');
-- 取值约定: 与后端 SystemConfigServiceImpl 的默认值/越界收敛区间一致（默认 10，范围 1-100）。
-- ============================================================================

-- 1) 置顶列表每页条数
INSERT INTO system_config (group_data, name, config_key, config_value, config_desc)
SELECT 16,
       '店铺列表置顶区每页条数',
       'shop_list_pinned_page_size',
       '10',
       '店铺商品列表风格4（列表式）置顶区每页显示的商品数量，横向滚动到底时加载下一页，范围 1-100'
FROM DUAL
WHERE NOT EXISTS (
    SELECT 1 FROM system_config WHERE config_key = 'shop_list_pinned_page_size'
);

-- 2) 普通列表每页条数
INSERT INTO system_config (group_data, name, config_key, config_value, config_desc)
SELECT 16,
       '店铺列表普通区每页条数',
       'shop_list_normal_page_size',
       '10',
       '店铺商品列表风格4（列表式）普通区每页显示的商品数量，向下滚动到底时加载下一页，范围 1-100'
FROM DUAL
WHERE NOT EXISTS (
    SELECT 1 FROM system_config WHERE config_key = 'shop_list_normal_page_size'
);

-- 回滚语句（如需撤销本次配置项）
-- DELETE FROM system_config
--  WHERE config_key IN ('shop_list_pinned_page_size','shop_list_normal_page_size');
