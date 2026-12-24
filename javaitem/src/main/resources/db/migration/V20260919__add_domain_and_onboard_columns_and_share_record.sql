-- ============================================================================
-- 迁移版本: V20260919__add_domain_and_onboard_columns_and_share_record.sql
-- 目的: 补齐三处"线上库有、源码里没有建表/加列脚本"的对象缺口，使从零重建的环境
--       不会在运行期抛 Unknown column / Table doesn't exist。
--
-- 背景（逐条核对过源码，缺口确认如下）:
--   1) shop_link_domain_config 缺 dns_record / audit_mode / verification_path 三列。
--      实体 src/main/java/com/example/ht/shop/entity/ShopLinkDomainConfig.java:25-32 已声明
--      @TableField("dns_record") / ("audit_mode") / ("verification_path")，而建表脚本
--      V20260609__create_shop_link_domain_config.sql 只有 domain_name/base_url/enabled/
--      is_default/sort_order/remark/时间列，db/migration 全仓无该表的增量脚本。
--      后果: MyBatis-Plus 依据实体生成的 SELECT/INSERT/UPDATE 必带这三列，缺列即抛
--      Unknown column 'dns_record' → 自有域名配置的读写（ShopLinkDomainConfigServiceImpl、
--      CustomDomainAuditServiceImpl、ShopController:431-432 的公开配置接口）直接 500。
--   2) merchant_onboard 缺 wx_config_status / wx_config_retry_count / wx_config_req_seq_id /
--      wx_config_trigger_time / wx_config_error 五列。
--      实体 src/main/java/com/example/ht/onboard/entity/MerchantOnboard.java:279-299 已声明
--      wxConfigStatus / wxConfigReqSeqId / wxConfigTriggerTime / wxConfigError /
--      wxConfigRetryCount（无 @TableField，靠下划线映射），但 db/migration 下没有任何
--      merchant_onboard 相关脚本；这五列只出现在过期快照 doc/sql/ht_db.sql:1083-1087。
--      后果: MerchantOnboardServiceImpl:5053/5080 的
--      apply("ifnull(wx_config_retry_count,0) < {0}") 与 :5085 的
--      setSql("wx_config_retry_count = ifnull(wx_config_retry_count,0) + 1") 一旦缺列整条
--      SQL 报错，微信商户配置的自动重试整体失败；基于实体的其它查询/更新同理会带全部列。
--   3) product_share_record 全仓没有建表脚本（搜索 "CREATE TABLE ... product_share_record" 0 命中），
--      但 ProductShareRecordMapper（@TableName("product_share_record")）在用它：
--        * ProductShareRecordMapper:25-28 的
--          INSERT INTO product_share_record (user_id, product_id, create_time)
--          VALUES (...) ON DUPLICATE KEY UPDATE create_time = NOW()
--        * ProductShareRecordMapper:33-41 的 selectShareTimeByProductIds
--          （唯一调用点 ProductServiceImpl:1629，被该类 8 处商品列表查询共用的
--           enrichShareTime 调用：1603/2022/2084/2127/3139/3187/3264/3279）
--        * 分享统计直接 FROM product_share_record psr：AdminStatisticsMapper.xml:377-401、
--          DashboardStatisticsMapper.xml:97-103、SellerStatisticsMapper.xml:257-327
--      后果: 商品"是否已分享/分享时间"标记失效，管理端与卖家端的分享人数、分享次数、
--      朋友圈分享次数、微信分享次数全部不可用（SQL 直接报 Table doesn't exist）。
--      另注: V20260912__statistics_metrics_indexes.sql 第 9 条本意是给本表补索引，但它带
--      "表不存在则跳过"保护；重建时该脚本先于本脚本执行，必然跳过，故本脚本把索引一并补上。
--
-- 处理: 幂等 DDL —— 加列/加索引前先查 information_schema，已存在则输出提示并跳过；
--       建表用 CREATE TABLE IF NOT EXISTS。只增不删：不 DROP、不 MODIFY、不改已有列的
--       类型/默认值、不动任何数据。
--
-- 类型依据（不猜测类型）:
--   * 第 1) 组三列与第 2) 组五列的定义逐字取自线上结构快照 doc/sql/ht_db.sql
--     （shop_link_domain_config:1958-1960，merchant_onboard:1083-1087），
--     ALTER 不写 CHARACTER SET/COLLATE，让其继承各表自身字符集，避免与既有列不一致。
--   * 第 3) 组在快照中也不存在，按实体 + Mapper 的确定性用法推导，依据见该节注释。
--
-- 执行方式: 本项目未集成 Flyway/Liquibase，db/migration 下的 SQL 需人工在目标库执行，
--       且需按版本号顺序执行（本脚本假定前面的建表脚本已执行过）：
--         mysql -h<host> -P<port> -u<user> -p <db_name> < V20260919__add_domain_and_onboard_columns_and_share_record.sql
--       脚本可安全重复执行：已有这些列/表的库上不会报 1060 Duplicate column、
--       1050 Table exists、1061 Duplicate key name。
--
-- 回滚语句在文件末尾（默认注释掉，不回滚数据）。
-- ============================================================================


-- ============================================================================
-- 1) shop_link_domain_config：补 dns_record / audit_mode / verification_path
--    列顺序对齐线上快照（base_url → dns_record → audit_mode → verification_path → enabled）。
--    列定义取自 doc/sql/ht_db.sql:1958-1960：
--      dns_record        varchar(255) NULL                          自有域名需要解析到的IP地址
--      audit_mode        varchar(20)  NOT NULL DEFAULT 'MANUAL'     自有域名审核模式：AUTO/MANUAL
--      verification_path varchar(255) NOT NULL DEFAULT '/'          自动审核访问路径
--    默认值与代码一致：ShopLinkDomainConfigServiceImpl:144 默认写 MANUAL，:166-167 只接受
--    AUTO/MANUAL；CustomDomainAuditServiceImpl:191-194 缺省也回落到 MANUAL。
-- ============================================================================

-- 1.1 dns_record
SET @tbl_exists := (SELECT COUNT(*) FROM information_schema.TABLES
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'shop_link_domain_config');
SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'shop_link_domain_config'
                      AND COLUMN_NAME = 'dns_record');
SET @ddl := IF(@tbl_exists = 0,
    'SELECT ''shop_link_domain_config not found: run V20260609__create_shop_link_domain_config.sql first, then re-run this file'' AS migration_note',
    IF(@col_exists = 0,
       'ALTER TABLE `shop_link_domain_config` ADD COLUMN `dns_record` VARCHAR(255) NULL DEFAULT NULL COMMENT ''自有域名需要解析到的IP地址'' AFTER `base_url`',
       'SELECT ''shop_link_domain_config.dns_record already exists, skipped'' AS migration_note'));
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 1.2 audit_mode
SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'shop_link_domain_config'
                      AND COLUMN_NAME = 'audit_mode');
SET @ddl := IF(@tbl_exists = 0,
    'SELECT ''shop_link_domain_config not found, audit_mode skipped'' AS migration_note',
    IF(@col_exists = 0,
       'ALTER TABLE `shop_link_domain_config` ADD COLUMN `audit_mode` VARCHAR(20) NOT NULL DEFAULT ''MANUAL'' COMMENT ''自有域名审核模式：AUTO/MANUAL'' AFTER `dns_record`',
       'SELECT ''shop_link_domain_config.audit_mode already exists, skipped'' AS migration_note'));
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 1.3 verification_path
SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'shop_link_domain_config'
                      AND COLUMN_NAME = 'verification_path');
SET @ddl := IF(@tbl_exists = 0,
    'SELECT ''shop_link_domain_config not found, verification_path skipped'' AS migration_note',
    IF(@col_exists = 0,
       'ALTER TABLE `shop_link_domain_config` ADD COLUMN `verification_path` VARCHAR(255) NOT NULL DEFAULT ''/'' COMMENT ''自动审核访问路径'' AFTER `audit_mode`',
       'SELECT ''shop_link_domain_config.verification_path already exists, skipped'' AS migration_note'));
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;


-- ============================================================================
-- 2) merchant_onboard：补五个 wx_config_* 列
--    列定义取自 doc/sql/ht_db.sql:1083-1087：
--      wx_config_status      varchar(32) NULL   微信商户配置状态
--      wx_config_req_seq_id  varchar(64) NULL   微信商户配置请求流水
--      wx_config_trigger_time datetime   NULL   微信商户配置触发时间
--      wx_config_error       varchar(512) NULL  微信商户配置失败原因
--      wx_config_retry_count int         NULL   微信商户配置自动重试次数
--    与实体 MerchantOnboard.java:279-299 的 String / String / Date / String / Integer 一致。
--    说明: 这里刻意不写 AFTER 锚定列。db/migration 里没有任何 merchant_onboard 脚本
--      （该表整体只出现在过期快照与 docs/sql/ht_db_full_schema.sql），重建库上很可能缺
--      wx_reject_reason 等锚定列，写 AFTER 会以 1054 Unknown column 中断整个脚本；
--      列顺序对 MyBatis-Plus 无影响，故追加到表尾。
--    说明: 表不存在时给出明确提示并跳过（整表 DDL 不属本次缺口范围，避免与既有快照冲突）。
-- ============================================================================

SET @tbl_exists := (SELECT COUNT(*) FROM information_schema.TABLES
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'merchant_onboard');

-- 2.1 wx_config_status
SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'merchant_onboard'
                      AND COLUMN_NAME = 'wx_config_status');
SET @ddl := IF(@tbl_exists = 0,
    'SELECT ''merchant_onboard not found: latest wx_config_* columns skipped'' AS migration_note',
    IF(@col_exists = 0,
       'ALTER TABLE `merchant_onboard` ADD COLUMN `wx_config_status` VARCHAR(32) NULL DEFAULT NULL COMMENT ''微信商户配置状态''',
       'SELECT ''merchant_onboard.wx_config_status already exists, skipped'' AS migration_note'));
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 2.2 wx_config_req_seq_id
SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'merchant_onboard'
                      AND COLUMN_NAME = 'wx_config_req_seq_id');
SET @ddl := IF(@tbl_exists = 0,
    'SELECT ''merchant_onboard not found, wx_config_req_seq_id skipped'' AS migration_note',
    IF(@col_exists = 0,
       'ALTER TABLE `merchant_onboard` ADD COLUMN `wx_config_req_seq_id` VARCHAR(64) NULL DEFAULT NULL COMMENT ''微信商户配置请求流水''',
       'SELECT ''merchant_onboard.wx_config_req_seq_id already exists, skipped'' AS migration_note'));
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 2.3 wx_config_trigger_time
SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'merchant_onboard'
                      AND COLUMN_NAME = 'wx_config_trigger_time');
SET @ddl := IF(@tbl_exists = 0,
    'SELECT ''merchant_onboard not found, wx_config_trigger_time skipped'' AS migration_note',
    IF(@col_exists = 0,
       'ALTER TABLE `merchant_onboard` ADD COLUMN `wx_config_trigger_time` DATETIME NULL DEFAULT NULL COMMENT ''微信商户配置触发时间''',
       'SELECT ''merchant_onboard.wx_config_trigger_time already exists, skipped'' AS migration_note'));
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 2.4 wx_config_error
SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'merchant_onboard'
                      AND COLUMN_NAME = 'wx_config_error');
SET @ddl := IF(@tbl_exists = 0,
    'SELECT ''merchant_onboard not found, wx_config_error skipped'' AS migration_note',
    IF(@col_exists = 0,
       'ALTER TABLE `merchant_onboard` ADD COLUMN `wx_config_error` VARCHAR(512) NULL DEFAULT NULL COMMENT ''微信商户配置失败原因''',
       'SELECT ''merchant_onboard.wx_config_error already exists, skipped'' AS migration_note'));
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 2.5 wx_config_retry_count（MerchantOnboardServiceImpl:5053/5080/5085 直接用该列做重试判定与自增）
SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'merchant_onboard'
                      AND COLUMN_NAME = 'wx_config_retry_count');
SET @ddl := IF(@tbl_exists = 0,
    'SELECT ''merchant_onboard not found, wx_config_retry_count skipped'' AS migration_note',
    IF(@col_exists = 0,
       'ALTER TABLE `merchant_onboard` ADD COLUMN `wx_config_retry_count` INT NULL DEFAULT NULL COMMENT ''微信商户配置自动重试次数''',
       'SELECT ''merchant_onboard.wx_config_retry_count already exists, skipped'' AS migration_note'));
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;


-- ============================================================================
-- 3) product_share_record：补建表脚本（幂等建表）
--    列依据（无快照可抄，逐条来自代码的确定性用法，非猜测）:
--      * 实体 ProductShareRecord.java:21-31 只声明 id（IdType.AUTO 自增主键）、user_id、
--        product_id、create_time（fill = FieldFill.INSERT），再无其它列。
--      * ProductShareRecordMapper:25-28 的
--          INSERT INTO product_share_record (user_id, product_id, create_time)
--          VALUES (...) ON DUPLICATE KEY UPDATE create_time = NOW()
--        ⇒ (user_id, product_id) 必须有唯一键，否则 upsert 语义（ProductShareLogService.java:19
--          所述"同一用户同一商品只保留最近一次分享时间"）失效、每次分享都会插入重复行；
--          故建表时带 UNIQUE KEY uk_user_product。
--      * 统计 SQL 只引用 psr.user_id / psr.product_id / psr.create_time
--        （AdminStatisticsMapper.xml:377-401、DashboardStatisticsMapper.xml:97-103、
--          SellerStatisticsMapper.xml:257-327），无其它列。
--      * create_time 用 datetime DEFAULT CURRENT_TIMESTAMP：与同类日志表一致
--        （V20251202__create_statistics_tables.sql 的 share_log / user_visit_log），
--        且 Mapper 插入时显式给 NOW()，两者不冲突。
--    注意: 唯一键只在"建表"时创建。若某个已有库上该表存在但缺唯一键，本脚本不会自动补
--      （旧数据可能已有重复行，加唯一键会以 1062 失败，且属于行为变更）——请先用下面
--      注释里的查询确认无重复后，再由人工决定加键：
--        SELECT user_id, product_id, COUNT(*) c FROM product_share_record
--         GROUP BY user_id, product_id HAVING c > 1;
--      索引 idx_psr_time_user (create_time, user_id, product_id) 与
--      V20260912__statistics_metrics_indexes.sql 第 9 条同名同列，这里同时按幂等方式补齐。
-- ============================================================================

CREATE TABLE IF NOT EXISTS `product_share_record` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '分享用户ID',
  `product_id` bigint NOT NULL COMMENT '商品ID',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '最近一次分享时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_product` (`user_id`, `product_id`),
  KEY `idx_psr_time_user` (`create_time`, `user_id`, `product_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品分享记录（同一用户同一商品只保留最近一次分享时间）';

-- 3.1 兜底：已有表但缺 idx_psr_time_user 时补索引（V20260912 第 9 条会因"建表在本脚本之后"而跳过）
SET @tbl_exists := (SELECT COUNT(*) FROM information_schema.TABLES
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'product_share_record');
SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'product_share_record'
                      AND INDEX_NAME = 'idx_psr_time_user');
SET @ddl := IF(@tbl_exists = 0, 'DO 0',
    IF(@idx_exists = 0,
       'ALTER TABLE `product_share_record` ADD INDEX `idx_psr_time_user` (`create_time`, `user_id`, `product_id`)',
       'DO 0'));
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;


-- ============================================================================
-- 4) 兜底校验（人工执行时可打开确认结果；不影响业务）
-- ============================================================================
-- 4.1 shop_link_domain_config 应包含 11 列（含 dns_record / audit_mode / verification_path）
-- SELECT COLUMN_NAME, COLUMN_TYPE, IS_NULLABLE, COLUMN_DEFAULT
--   FROM information_schema.COLUMNS
--  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'shop_link_domain_config'
--  ORDER BY ORDINAL_POSITION;
-- 4.2 merchant_onboard 应包含 wx_config_status/wx_config_req_seq_id/wx_config_trigger_time/wx_config_error/wx_config_retry_count
-- SELECT COLUMN_NAME, COLUMN_TYPE, IS_NULLABLE
--   FROM information_schema.COLUMNS
--  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'merchant_onboard'
--    AND COLUMN_NAME LIKE 'wx_config_%'
--  ORDER BY ORDINAL_POSITION;
-- 4.3 product_share_record 应存在，且有 uk_user_product 唯一键与 idx_psr_time_user 索引
-- SHOW CREATE TABLE `product_share_record`;

-- ============================================================================
-- 回滚语句（默认注释；只增不删原则下一般不需要回滚，且回滚会丢数据）
-- ============================================================================
-- ALTER TABLE `shop_link_domain_config` DROP COLUMN `verification_path`;
-- ALTER TABLE `shop_link_domain_config` DROP COLUMN `audit_mode`;
-- ALTER TABLE `shop_link_domain_config` DROP COLUMN `dns_record`;
-- ALTER TABLE `merchant_onboard` DROP COLUMN `wx_config_retry_count`;
-- ALTER TABLE `merchant_onboard` DROP COLUMN `wx_config_error`;
-- ALTER TABLE `merchant_onboard` DROP COLUMN `wx_config_trigger_time`;
-- ALTER TABLE `merchant_onboard` DROP COLUMN `wx_config_req_seq_id`;
-- ALTER TABLE `merchant_onboard` DROP COLUMN `wx_config_status`;
-- DROP TABLE IF EXISTS `product_share_record`;
