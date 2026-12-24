-- ES 采集配置初始化（写入 system_config，group_data = 17）
--
-- 使用说明：
--   1. 本工程未启用 Flyway，本脚本需在目标库手动执行一次。
--   2. 使用 INSERT IGNORE：已存在的 config_key 不会被覆盖，可安全重复执行。
--   3. ES 地址为"两条链路合并后"的唯一地址，原值分别为：
--        原 spring.elasticsearch.uris      = http://localhost:9200
--        原 image-search.elasticsearch-url = https://es.100xc.top
--      此处统一取线上集群地址。本地开发若要连本机 ES，请在管理端改为 http://localhost:9200。
--   4. 开关值取自迁移前 application-dev.yml（enabled / product-enabled / category-enabled 均为 true）。
--      生产环境如与 dev 不同，请在管理端「系统设置 → ES采集配置」调整。
--   5. es_collect_enabled 沿用迁移前状态（原 feature.canal.enabled 缺失即关闭），
--      即当前 Canal 采集未运行；如需启用，请在管理端打开并重启 Java。
--
-- 回滚：DELETE FROM system_config WHERE group_data = 17;

INSERT IGNORE INTO system_config
    (group_data, name, config_key, config_value, config_desc, create_time, update_time)
VALUES
    (17, 'ES采集配置', 'es_collect_uri',                   'https://es.100xc.top',                        'ES 服务地址',                NOW(), NOW()),
    (17, 'ES采集配置', 'es_collect_username',              'es_app',                                      'ES 账号',                    NOW(), NOW()),
    (17, 'ES采集配置', 'es_collect_password',              'EsApp2026',                                   'ES 密码',                    NOW(), NOW()),
    (17, 'ES采集配置', 'es_collect_conn_timeout_ms',       '5000',                                        '连接超时(ms)',                NOW(), NOW()),
    (17, 'ES采集配置', 'es_collect_socket_timeout_ms',     '30000',                                       '读取超时(ms)',                NOW(), NOW()),
    (17, 'ES采集配置', 'es_collect_canal_server',          '210.16.181.197:11111',                         'Canal 服务地址',              NOW(), NOW()),
    (17, 'ES采集配置', 'es_collect_canal_destination',     'example',                                     'Canal destination',          NOW(), NOW()),
    (17, 'ES采集配置', 'es_collect_canal_username',        '',                                            'Canal 账号',                  NOW(), NOW()),
    (17, 'ES采集配置', 'es_collect_canal_password',        '',                                            'Canal 密码',                  NOW(), NOW()),
    (17, 'ES采集配置', 'es_collect_canal_batch_size',      '1000',                                        '同步批量大小',                NOW(), NOW()),
    (17, 'ES采集配置', 'es_collect_canal_filter',          '.*\\.sys_product,.*\\.product_category',      '订阅表 filter',               NOW(), NOW()),
    (17, 'ES采集配置', 'es_collect_enabled',               'false',                                       '启用采集（需重启生效）',        NOW(), NOW()),
    (17, 'ES采集配置', 'es_collect_es_enabled',            'true',                                        'ES 查询总开关（立即生效）',     NOW(), NOW()),
    (17, 'ES采集配置', 'es_collect_es_product_enabled',    'true',                                        '商品索引开关（立即生效）',      NOW(), NOW()),
    (17, 'ES采集配置', 'es_collect_es_category_enabled',   'true',                                        '分类索引开关（立即生效）',      NOW(), NOW()),
    (17, 'ES采集配置', 'es_collect_es_fallback_enabled',   'true',                                        '查询失败降级 MySQL（立即生效）', NOW(), NOW());
