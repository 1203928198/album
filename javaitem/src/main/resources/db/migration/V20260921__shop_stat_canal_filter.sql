-- shop_stat 表纳入 Canal 订阅（店铺统计 shop_stat_view 秒级同步）
--
-- =============================================================
-- 背景
-- =============================================================
--   小程序「我的 → 店铺统计」页（subpages/mine/dataStats）的 6 个指标全部读 ES 索引
--   shop_stat_view：我的粉丝 fans_count / 今日上新 dynamic_num / 全部数量 new_product_num /
--   人气值 popularity / 人气基数 popularity_base / 今日动态 dynamic_num。
--
--   改造前该索引没有任何 Canal 消费者，只靠「业务代码投 Redis 脏集合 + 5 秒轮询
--   syncPendingShopStatViews + 每日 02:20 全量 syncAllShopStatView」维护。
--
--   本次新增 ShopStatCanalHandler（com.example.ht.canal.ShopStatCanalHandler），订阅
--   shop_stat 表 binlog，实现秒级刷新；同时把 user_follow 一并补齐——V20260917 初始化
--   脚本写入的 filter 不含 user_follow，导致 UserFollowCanalHandler 收不到事件，
--   粉丝数同样无法秒级刷新。
--
-- =============================================================
-- 使用说明
-- =============================================================
--   1. 本工程未启用 Flyway，本脚本需在目标库【手动执行一次】。
--   2. 采用「缺失才追加」的幂等写法（NOT LIKE + CONCAT），可重复执行，
--      且不会覆盖运维在管理端自行追加的其它订阅表。
--   3. filter 属连接类参数（restartRequired = true），执行后必须【重启 Java】才生效。
--      也可直接到管理端「系统设置 → ES采集配置 → 订阅表 filter」手工添加，
--      效果等价，同样需要重启。
--   4. 同时须确认「启用采集」（es_collect_enabled）= true，否则 Canal handler 不会注册。
--   5. 预期结果（filter 归一为四张表，顺序不敏感）：
--        .*\.sys_product,.*\.product_category,.*\.user_follow,.*\.shop_stat
--
-- =============================================================
-- 回滚
-- =============================================================
--   从 filter 中删除 .*\.shop_stat（可按需一并删除 .*\.user_follow）并重启 Java，
--   功能退化为改造前的 5 秒轮询 + 每日全量，无数据回归；代码与 handler 可保留不删。
--   回滚 SQL 参考：
--     UPDATE system_config
--     SET config_value = REPLACE(config_value, ',.*\\.shop_stat', ''), update_time = NOW()
--     WHERE group_data = 17 AND config_key = 'es_collect_canal_filter';
--
-- system_config 列：group_data, name, config_key, config_value, config_desc, create_time, update_time
-- =============================================================

-- 1) 补齐 user_follow（旧值可能不含；粉丝数秒级刷新依赖它）
--    注：LIKE 模式中的 \_ 为转义下划线，避免 _ 被当作单字符通配符
UPDATE system_config
SET config_value = IF(config_value IS NULL OR config_value = '',
                      '.*\\.user_follow',
                      CONCAT(config_value, ',.*\\.user_follow')),
    update_time  = NOW()
WHERE group_data = 17
  AND config_key = 'es_collect_canal_filter'
  AND config_value NOT LIKE '%user\\_follow%';

-- 2) 追加 shop_stat（本次新增；店铺统计各指标秒级刷新依赖它）
UPDATE system_config
SET config_value = IF(config_value IS NULL OR config_value = '',
                      '.*\\.shop_stat',
                      CONCAT(config_value, ',.*\\.shop_stat')),
    update_time  = NOW()
WHERE group_data = 17
  AND config_key = 'es_collect_canal_filter'
  AND config_value NOT LIKE '%shop\\_stat%';

-- 校验：执行后应能看到 filter 包含 shop_stat 与 user_follow
-- SELECT config_key, config_value FROM system_config
--  WHERE group_data = 17 AND config_key = 'es_collect_canal_filter';
