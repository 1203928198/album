-- ============================================================================
-- 文件: 1.0.0.sql
-- 主题: 管理员账号能力（需求 4）所需的库表变更
--       与同目录 1.0.0-permission.sql（权限体系）同属 1.0.0 版本，两者无依赖、可分别执行。
--
-- 对应需求:
--   1) 支持编辑账号密码、手机号、操作密码；
--   2) 新增登录历史记录、IP访问限制、地区访问限制；
--   3) 所有保存类操作按钮，强制校验操作密码；
--   4) 重置登录密码、操作密码（系统管理员/子管理员），复用现有短信验证码校验；
--   5) 查看在线登录人员、在线IP，支持强制踢指定用户下线。
--
-- 执行方式（本项目未接 Flyway/Liquibase，需人工执行）:
--   mysql -h<host> -P<port> -u<user> -p <db_name> < 1.0.0.sql
--
-- 幂等性: 加列前查 information_schema（MySQL 5.7 无 ADD COLUMN IF NOT EXISTS）；
--         建表用 CREATE TABLE IF NOT EXISTS。可重复执行。
-- 安全性: 只增不删，不改动任何已有数据。
-- 备份提醒: 本脚本含 DDL，MySQL 对 DDL 会隐式提交，执行中途无法整体回滚，执行前请备份。
-- ============================================================================


-- ============================================================================
-- 五、管理员账号能力（需求 4）
--
-- 对应需求：
--   1) 支持编辑账号密码、手机号、操作密码；
--   2) 新增登录历史记录、IP访问限制、地区访问限制；
--   3) 所有保存类操作按钮，强制校验操作密码；
--   4) 重置登录密码、操作密码（系统管理员/子管理员），复用现有短信验证码校验；
--   5) 查看在线登录人员、在线IP，支持强制踢指定用户下线。
--
-- 说明：1) 3) 4) 5) 的逻辑全在代码里，不需要新增业务表；
--   需要的库对象只有下面 4 项，且**应用启动时也会自动补列/建表**
--   （AdminAccessRestrictionSchemaInitializer / AdminLoginHistoryService / AdminOnlineSessionService）。
--   本节 SQL 是给"部署前先把库准备好、不等应用启动"的场景用的兜底，与启动逻辑完全等价。
--
-- 幂等性：
--   MySQL 5.7 不支持 ADD COLUMN IF NOT EXISTS，因此下面用 information_schema 判断 +
--   PREPARE 动态执行；建表统一 CREATE TABLE IF NOT EXISTS。整节可重复执行。
-- ============================================================================

-- ----------------------------------------------------------------------------
-- 5.1 admin_user.operation_password：操作密码（保存类操作的操作码，BCrypt 存储）
--
-- 缺这列的直接后果：AdminOperationCodeInterceptor 取不到哈希，
-- 所有 POST/PUT/DELETE 都会被判"当前管理员尚未设置操作码"，后台完全无法保存数据。
-- ----------------------------------------------------------------------------
SET @ddl = (SELECT IF(
  (SELECT COUNT(*) FROM information_schema.COLUMNS
   WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='admin_user' AND COLUMN_NAME='operation_password') = 0,
  'ALTER TABLE admin_user ADD COLUMN operation_password VARCHAR(100) NULL COMMENT ''操作密码（BCrypt，保存类操作用）''',
  'SELECT 1'));
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ----------------------------------------------------------------------------
-- 5.2 admin_user.ip_restriction / region_restriction：登录 IP 与地区白名单
--
-- 存法：逗号、分号或换行分隔的多条规则。
--   ip_restriction      支持精确 IP、通配（192.168.1.*）、CIDR（10.0.0.0/8）
--   region_restriction  支持中文或拼音（如 "广东,深圳" / "guangdong"）
-- 为空表示不限制。校验发生在登录时（AdminLoginAccessService），命中不了直接 403。
-- ----------------------------------------------------------------------------
SET @ddl = (SELECT IF(
  (SELECT COUNT(*) FROM information_schema.COLUMNS
   WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='admin_user' AND COLUMN_NAME='ip_restriction') = 0,
  'ALTER TABLE admin_user ADD COLUMN ip_restriction VARCHAR(1000) NULL COMMENT ''允许登录的IP白名单''',
  'SELECT 1'));
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @ddl = (SELECT IF(
  (SELECT COUNT(*) FROM information_schema.COLUMNS
   WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='admin_user' AND COLUMN_NAME='region_restriction') = 0,
  'ALTER TABLE admin_user ADD COLUMN region_restriction VARCHAR(500) NULL COMMENT ''允许登录的地区白名单''',
  'SELECT 1'));
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ----------------------------------------------------------------------------
-- 5.3 admin_login_history：登录历史（每次登录成功写一条：账号、IP、设备、时间）
--     管理端「管理员管理 → 登录历史记录」查询这张表。
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS admin_login_history (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  admin_id INT NOT NULL COMMENT '管理员ID，对应 admin_user.id',
  ip_address VARCHAR(64) NOT NULL DEFAULT '' COMMENT '登录IP（取 X-Forwarded-For 首个或 remoteAddr）',
  user_agent VARCHAR(500) NOT NULL DEFAULT '' COMMENT '设备/浏览器 UA',
  login_time DATETIME NOT NULL COMMENT '登录时间',
  INDEX idx_admin_login_time (admin_id, login_time),
  INDEX idx_login_time (login_time),
  INDEX idx_login_ip (ip_address)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='管理端登录历史';

-- ----------------------------------------------------------------------------
-- 5.4 admin_online_session：在线会话（在线人员列表 / 强制下线）
--
-- 一行 = 一个已签发且未过期的管理端 token。token 只存 SHA-256 摘要，不存明文。
-- revoked=1 表示已被强制下线；JwtAuthenticationFilter 每个请求都会比对 revoked 集合，
-- 因此踢人后旧 token 立刻失效，不需要等它自然过期。
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS admin_online_session (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  token_hash CHAR(64) NOT NULL UNIQUE COMMENT 'token 的 SHA-256',
  admin_id INT NOT NULL COMMENT '管理员ID',
  ip_address VARCHAR(64) NOT NULL DEFAULT '' COMMENT '最近一次请求的IP',
  user_agent VARCHAR(500) NOT NULL DEFAULT '' COMMENT '设备信息',
  login_time DATETIME NOT NULL COMMENT 'token 签发时间',
  last_seen_time DATETIME NOT NULL COMMENT '最近活跃时间',
  expire_time DATETIME NOT NULL COMMENT 'token 过期时间',
  revoked TINYINT NOT NULL DEFAULT 0 COMMENT '0=在线 1=已强制下线',
  revoked_time DATETIME NULL COMMENT '被踢下线时间',
  INDEX idx_admin_online (admin_id, revoked, last_seen_time),
  INDEX idx_online_expire (expire_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='管理端在线登录会话';

-- ----------------------------------------------------------------------------
-- 5.5 执行后校验（按需手工执行）
-- ----------------------------------------------------------------------------
-- 5.5.1 admin_user 上四个与"账号能力"相关的列是否齐全（应为 4 行）
-- SELECT COLUMN_NAME, COLUMN_TYPE FROM information_schema.COLUMNS
-- WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='admin_user'
--   AND COLUMN_NAME IN ('password','operation_password','ip_restriction','region_restriction');
--
-- 5.5.2 有没有管理员还没设操作密码（NULL/空 → 该账号所有保存操作都会被拒）
-- SELECT id, user_name, real_name FROM admin_user
-- WHERE operation_password IS NULL OR operation_password = '';
--
-- 5.5.3 登录历史最近 20 条（确认 record 生效）
-- SELECT h.id, u.user_name, h.ip_address, h.login_time
-- FROM admin_login_history h LEFT JOIN admin_user u ON u.id = h.admin_id
-- ORDER BY h.login_time DESC LIMIT 20;
--
-- 5.5.4 当前在线会话（与后台"在线人员统计"同口径：未吊销、未过期、5 分钟内有活动）
-- SELECT s.admin_id, u.user_name, s.ip_address, s.login_time, s.last_seen_time
-- FROM admin_online_session s LEFT JOIN admin_user u ON u.id = s.admin_id
-- WHERE s.revoked = 0 AND s.expire_time > NOW()
--   AND s.last_seen_time >= DATE_SUB(NOW(), INTERVAL 5 MINUTE)
-- ORDER BY s.last_seen_time DESC;
-- ----------------------------------------------------------------------------

-- ============================================================================
-- 6. 管理端用户列表查询性能优化（配套代码：AdminUserServiceImpl.getUserList 批量化改造）
-- ============================================================================
-- 6.1 sys_user 复合索引：覆盖"状态筛选 + 按注册时间排序"的默认列表查询
--     典型查询：WHERE deleted=0 [AND status=?] ORDER BY create_time DESC LIMIT offset,size
--     原有 idx_status / idx_create_time 为单列索引，组合条件时优化器只能二选一，
--     复合索引可按 (status, create_time) 直接定位并有序读取，避免 filesort。
--     注意：MySQL 不支持 ADD INDEX IF NOT EXISTS，执行前先核对是否已存在：
--     SHOW INDEX FROM sys_user;  -- 若已有同名或同列组合索引，跳过本条
-- ============================================================================
ALTER TABLE `sys_user`
    ADD INDEX `idx_status_create_time` (`status`, `create_time`) USING BTREE;

-- ----------------------------------------------------------------------------
-- 6.2 执行后校验（按需手工执行）
-- ----------------------------------------------------------------------------
-- 6.2.1 索引是否创建成功（应能看到 idx_status_create_time）
-- SHOW INDEX FROM sys_user WHERE Key_name = 'idx_status_create_time';
--
-- 6.2.2 默认列表查询执行计划（应命中 idx_status_create_time 或 idx_create_time，type>=range/ref）
-- EXPLAIN SELECT id FROM sys_user WHERE deleted = 0 ORDER BY create_time DESC LIMIT 0, 20;
-- ----------------------------------------------------------------------------

-- ============================================================================
-- 7. 平台公告（admin_article）查询索引（2026-10-21 新增）
--
-- 对应需求：修复公告管理 —— 区分正确展示卖家公告、买家公告（小程序「信箱 → 官方通知」）。
--
-- 背景：
--   管理端「公告发布」写 admin_article，小程序官方通知此前只读 inbox_item（用户站内信），
--   两套数据不互通，管理员发布的买家/卖家公告在小程序端不可见。新增公开接口
--   GET /public/announcements 与 GET /public/announcements/unread-count 后，
--   每次打开官方通知页/信箱首页都会执行：
--     SELECT ... FROM admin_article
--     WHERE status = 0 AND audience = ?
--     ORDER BY is_top DESC, publish_time DESC, update_time DESC
--     LIMIT offset, size
--   该表原先只有主键索引，本节补一个覆盖"等值筛选 + 排序"的复合索引。
--
-- 改动内容：
--   admin_article 增加索引 idx_admin_article_status_audience_top (status, audience, is_top, publish_time)
--     status/audience 承担等值过滤（索引前缀），is_top/publish_time 承担排序，
--     可避免 filesort。公告表量级很小，收益是查询计划稳定，不涉及数据变更。
--
-- 幂等性：
--   MySQL 不支持 ADD INDEX IF NOT EXISTS，故用 information_schema 判断索引是否已存在，
--   已存在则跳过（打印 skip 提示）；可重复执行。
-- 安全性：只增索引，不改列、不删数据、不动任何已有数据。
-- 配套代码：AdminArticleService#getPublishedAnnouncements（固定 status=0 + audience 匹配）
-- ============================================================================
SET @ddl = (SELECT IF(
  (SELECT COUNT(*) FROM information_schema.STATISTICS
   WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='admin_article'
     AND INDEX_NAME='idx_admin_article_status_audience_top') = 0,
  'ALTER TABLE `admin_article` ADD INDEX `idx_admin_article_status_audience_top` (`status`, `audience`, `is_top`, `publish_time`)',
  'SELECT ''skip: idx_admin_article_status_audience_top 已存在'' AS note'));
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ----------------------------------------------------------------------------
-- 7.1 执行后校验（按需手工执行）
-- ----------------------------------------------------------------------------
-- 7.1.1 索引是否创建成功（应有 4 行，按 SEQ_IN_INDEX 1..4 为 status/audience/is_top/publish_time）
-- SELECT INDEX_NAME, SEQ_IN_INDEX, COLUMN_NAME FROM information_schema.STATISTICS
-- WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='admin_article'
--   AND INDEX_NAME='idx_admin_article_status_audience_top'
-- ORDER BY SEQ_IN_INDEX;
--
-- 7.1.2 官方通知页查询执行计划（应与接口 SQL 同形，确认命中新索引、无 Using filesort）
-- EXPLAIN SELECT id, title, publish_time FROM admin_article
-- WHERE status = 0 AND audience = 2
-- ORDER BY is_top DESC, publish_time DESC, update_time DESC LIMIT 0, 10;
-- ----------------------------------------------------------------------------

-- ============================================================================
-- 8. 店铺级访客按钮登录模式（2026-10-22 新增）
--
-- 对应需求：店铺按钮两种访问模式可配置，且按每个店铺独立配置。
--   模式1：点击订单/关注/一键转存/批量转存/自动转存/购物车/商品详情/加购/时间组，
--          唤起 Web 登录弹窗；
--   模式2：点击上述按钮直接跳转小程序。
--
-- 设计口径：
--   shop_info.button_login_mode      NULL=跟随平台默认；1=需要登录；2=跳转小程序
--   shop_info.button_jump_app_id     店铺级目标小程序 appId；NULL/空=跟随平台默认
--   shop_info.button_jump_paths      店铺级 action→路径 JSON；NULL/空=跟随平台默认
--
-- 读取优先级：店铺覆盖 > system_config 平台默认 > 代码内置默认。
-- 存量店铺三列均为 NULL，因此无需回填，行为与上线前完全一致。
-- 小程序端保存“跟随平台默认”时写入 NULL，不写 0，避免把平台默认值固化到店铺行。
--
-- 幂等性：
--   MySQL 5.7 不支持 ADD COLUMN IF NOT EXISTS，使用 information_schema 判断 + PREPARE，
--   三列均存在时执行 SELECT 1，可重复执行。
-- 安全性：只新增可空列，不改列、不删数据、不改变任何存量记录。
-- 执行顺序：必须在部署本次后端代码之前执行；否则 ShopInfo 映射会因缺列报错。
-- ============================================================================

-- ----------------------------------------------------------------------------
-- 8.1 shop_info.button_login_mode：店铺级登录模式
-- ----------------------------------------------------------------------------
SET @ddl = (SELECT IF(
  (SELECT COUNT(*) FROM information_schema.COLUMNS
   WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='shop_info' AND COLUMN_NAME='button_login_mode') = 0,
  'ALTER TABLE `shop_info` ADD COLUMN `button_login_mode` TINYINT NULL DEFAULT NULL COMMENT ''访客按钮登录模式：NULL=跟随平台默认，1=需要登录，2=跳转小程序''',
  'SELECT 1'));
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ----------------------------------------------------------------------------
-- 8.2 shop_info.button_jump_app_id：店铺级目标小程序 appId
-- ----------------------------------------------------------------------------
SET @ddl = (SELECT IF(
  (SELECT COUNT(*) FROM information_schema.COLUMNS
   WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='shop_info' AND COLUMN_NAME='button_jump_app_id') = 0,
  'ALTER TABLE `shop_info` ADD COLUMN `button_jump_app_id` VARCHAR(64) NULL DEFAULT NULL COMMENT ''店铺级访客按钮跳转小程序 appId；NULL/空=跟随平台默认''',
  'SELECT 1'));
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ----------------------------------------------------------------------------
-- 8.3 shop_info.button_jump_paths：店铺级按钮路径覆盖表（JSON）
-- ----------------------------------------------------------------------------
SET @ddl = (SELECT IF(
  (SELECT COUNT(*) FROM information_schema.COLUMNS
   WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='shop_info' AND COLUMN_NAME='button_jump_paths') = 0,
  'ALTER TABLE `shop_info` ADD COLUMN `button_jump_paths` TEXT NULL COMMENT ''店铺级访客按钮跳转路径 JSON：action→小程序路径；NULL/空=跟随平台默认''',
  'SELECT 1'));
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ----------------------------------------------------------------------------
-- 8.4 执行后校验（按需手工执行）
-- ----------------------------------------------------------------------------
-- 8.4.1 三列是否创建成功（应返回 3 行）
-- SELECT COLUMN_NAME, COLUMN_TYPE, IS_NULLABLE, COLUMN_DEFAULT
-- FROM information_schema.COLUMNS
-- WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='shop_info'
--   AND COLUMN_NAME IN ('button_login_mode','button_jump_app_id','button_jump_paths')
-- ORDER BY COLUMN_NAME;
--
-- 8.4.2 存量数据是否全部保持跟随平台默认（应全部为 NULL）
-- SELECT COUNT(*) AS total,
--        SUM(button_login_mode IS NULL) AS follow_platform,
--        SUM(button_login_mode = 1) AS mode_login,
--        SUM(button_login_mode = 2) AS mode_jump
-- FROM shop_info;
--
-- 8.4.3 两店铺独立配置抽查（把 a、b 换成实际 shop_link）
-- SELECT id, user_id, shop_link, button_login_mode, button_jump_app_id, button_jump_paths
-- FROM shop_info WHERE shop_link IN ('a','b');
-- ----------------------------------------------------------------------------

-- ============================================================================
-- 9. 外链 Web 店铺置顶商品展示（需求三-9，2026-10-23 新增）
--
-- 需求背景：
--   「9. Bug修复：…… 置顶商品web展示异常 ……」
--   外链 Web 店铺（H5 短链 / 自有域名）的访客没有 token，而置顶区原先调用的是
--   店主侧需登录接口 GET /product/user/{userId}/pinned —— 该接口不在 JWT 匿名白名单，
--   被拦后 pinnedProducts 恒为空：置顶区只能靠首屏列表里恰好带 isPinned 的几件凑，
--   超过一页的置顶看不到，「加载全部商品」进入的置顶列表页（dateProducts?mode=pinned）
--   也直接空白。
--
-- 本次改动（代码侧，不含库表变更）：
--   1) 后端新增公开只读接口 GET /public/shop/{shopLink}/pinned?page=&size=
--      （PublicShopController#pinned），复用 ProductService#getPinnedProductsByUserIdWithEs，
--      匿名视角 currentUserId 固定传 null；
--   2) 前端 my-shop 在「分享进店会话」下把置顶请求切到该公开接口，
--      店主本人 / 已登录访客仍走原 /product/user/{id}/pinned。
--
-- 为什么本文件没有 DDL / DML：
--   置顶状态复用既有 sys_product.is_pinned 列与 ES 商品索引的 isPinned 字段，
--   不需要新增表、列或索引；/public/** 已在 JwtAuthenticationFilter 与
--   SimpleSecurityConfig 的匿名白名单内，也不需要改权限配置。
--   => 本节无 SQL 需要执行，仅作版本留痕，保证 1.0.0 版本的需求与代码可对应。
--
-- 影响范围：只读接口，不写库、不改存量数据、不影响小程序/APP 端逻辑。
-- 幂等性：无语句可执行，重复执行本文件不会产生任何副作用。
-- 执行顺序：与 8 节相同 —— 先执行脚本，再部署后端代码（本节无需等待执行结果）。
--
-- 执行后校验（按需手工执行，把 <shopLink> 换成实际相册后缀）：
--   -- 9.1 公开置顶接口应返回 200 且 data.products 为数组（匿名、不带 Authorization）
--   -- curl -s "https://<api域名>/api/public/shop/<shopLink>/pinned?page=1&size=10"
--   --
--   -- 9.2 店铺确实存在置顶商品时，接口条数应与库内一致（可选，核对数据源）
--   -- SELECT COUNT(*) FROM sys_product
--   -- WHERE create_user_id = (SELECT user_id FROM shop_info WHERE shop_link = '<shopLink>')
--   --   AND is_pinned = 1 AND status = 1 AND deleted = 0;
--   --
--   -- 9.3 私密店铺（相册设密）应返回 403，不泄漏商品数据
--   -- SELECT user_id, album_visibility, (album_password IS NOT NULL AND album_password <> '') AS need_pwd
--   -- FROM sys_user
--   -- WHERE id = (SELECT user_id FROM shop_info WHERE shop_link = '<shopLink>');
-- ----------------------------------------------------------------------------


-- ============================================================================
-- 10. 本地环境造数数据（2026-10-26，仅 local，勿在生产/测试执行）
--
-- 需求背景：
--   本地 ht_db（isc-mysql-1 / 127.0.0.1:13307）里 sys_user 的 12 个账号来自 dev，
--   但商品数据几乎为空（仅 1054 名下 5 条，且 name 为空、无主图、product_category 为 0），
--   无法联调商品列表排序/置顶/分类筛选/搜图链路。dev 源库 210.16.181.197:3306
--   当前不可达（宿主机与容器内均为 Connection refused，而 Redis 6379 可达），
--   因此改为按表结构本地造数，而非从 dev 复制。
--
-- 本次生成的数据规模（每个用户 100 条）：
--   product_category 300 条（12 用户 × 5 大类 × (1 大类 + 4 小类)）
--   shop_info        12 条（补齐 9 个原本没有店铺的用户）
--   sys_product    1200 条（12 × 100；90 上架 + 5 下架 + 3 删除 + 2 已推送；
--                           每 10 条 1 条置顶；约 30% 带 颜色×尺码 规格）
--   sys_doc        1272 条（= 生成图片数，local_key 唯一）
--   sys_product_doc_index 3623 条（每商品 2~4 张图）
--   product_spec   2880 条
--   image_search_image_fact 3623 条（sync_status=0，交给 worker 编码）
--   image_search_sync_task  3623 条（待消费任务）
--
-- ⚠️ 三个必须知道的坑（首次执行时都踩过，已在本节修正）：
--   1) sys_doc 有唯一键 uk_doc_local_key(local_key)：同一张图只能对应一条 doc。
--      若每个商品都新建 doc，超过图片数后会撞键被 ON DUPLICATE KEY 折叠，
--      表现为"SQL 插入 3623 条，库里只有 1272 条"。正确做法是一图一 doc，多商品复用。
--   2) sys_product.source_type 必须为 5（手动发布），不能为 9。
--      搜图 worker 取源行时用 COALESCE(p.source_type,9)，看到 9 会直接判
--      sync_status=3（invalid）跳过编码，商品图永远进不了 Qdrant。
--   3) 图片必须每张内容不同（本次用色偏 + 编号水印改造）。Qdrant 按 content_sha256
--      去重，直接复用 53 张原图只会得到 53 个向量，测不出"按商品搜图"。
--
-- 幂等性：
--   全部写入走 INSERT ... ON DUPLICATE KEY UPDATE，按显式主键（商品 7000001 起、
--   doc 20000001 起、分类 20001 起）与唯一键判断，重复执行不会产生重复数据；
--   清理见第 10.3 节，按 "[MOCK]" 前缀与专用图片目录精确删除，可重复执行。
--
-- 影响范围：仅 local。不修改 sys_user；不触碰 dev/线上；执行前建议先备份。
--   执行顺序：10.3 清理（可选）→ 10.1 分类/店铺 → 10.2 商品/图片/索引/事实 → 10.4 校验。
--   完整可执行脚本已移出本版本库目录（2026-10-26：4.1MB 纯数据不适合放 doc/sql/genter，
--   本目录按约定只放“一个分支一个 SQL 文件”），现存档于：
--     output/本地造数-20261026/mockdata_01_reset.sql  （清理，按 [MOCK] 标记精确删除）
--     output/本地造数-20261026/mockdata_02_data.sql   （写入，1200 条商品 + 3623 条关联）
--   配套说明见 output/本地造数说明.md。
-- ============================================================================

-- ----------------------------------------------------------------------------
-- 10.1 分类与店铺
--
-- 为什么要重建店铺：shop_info 只有 3 条，其余 9 个用户没有店铺，
-- 商品列表/店铺页在无店铺时会走异常分支，联调前必须先补齐。
-- ----------------------------------------------------------------------------
-- INSERT INTO product_category(id,user_id,parent_id,parent_ids,category_name,sort_order,status,level,create_time,update_time)
-- VALUES
--   -- 大类（level=1，parent_id=0，parent_ids='0'）
--   (20001,1052,0,'0','[MOCK]鞋类',0,1,1,NOW(),NOW()),
--   -- 小类（level=2，parent_ids='0,<大类id>'）
--   (20006,1052,20001,'0,20001','[MOCK]运动鞋',0,1,2,NOW(),NOW())
--   -- …… 其余用户同理，完整 300 条见 output/本地造数-20261026/mockdata_02_data.sql
-- ON DUPLICATE KEY UPDATE category_name=VALUES(category_name), parent_id=VALUES(parent_id),
--   parent_ids=VALUES(parent_ids), sort_order=VALUES(sort_order), level=VALUES(level), status=1;

-- INSERT INTO shop_info(user_id,shop_name,shop_link,shop_status,product_sort,create_time,update_time)
-- VALUES (1052,'[MOCK]店铺1052','mock-shop-1052',1,'updated',NOW(),NOW())
-- ON DUPLICATE KEY UPDATE shop_name=VALUES(shop_name);

-- ----------------------------------------------------------------------------
-- 10.2 商品 / 图片 / 索引 / 事实 / 同步任务
--
-- 各表字段取值要点（与业务代码口径一致，改动前请先看对应注释）：
--   sys_product.image_list     留 NULL，读接口会按 image_doc_ids 解析成可访问 URL
--                              （与现有样例 811201 一致）；
--   sys_product.main_image     留 NULL（同样由 main_image_doc_id 解析）；
--   sys_product.source_type    5 = 手动发布（见上文坑 2，绝不能填 9）；
--   sys_product.category_list  JSON 数组 [{id,name}]，两级（大类 + 小类）；
--   product_spec.spec_key      唯一键 uk_product_spec 的组成部分，按
--                              ProductSpecServiceImpl#generateSpecKey 拼成
--                              '规则:<尺码>,颜色:<颜色>'，否则同商品多条规格互相覆盖；
--   image_search_image_fact    由 sys_product_doc_index + sys_doc + sys_product 关联回填，
--                              index_id 必须等于 pdi.id（worker 据此定位）；
--   image_search_sync_task     task_key = CONCAT('index:', pdi.id)，与
--                              ImageSearchSyncTaskPublisher 的拼法逐字一致。
--
-- 图片落盘（先落文件再写库，否则 worker 取图 404）：
--   uploads/images/product/2026/10/26/mock-*.jpg
--   对应 local_key = images/product/2026/10/26/mock-*.jpg
--   isc-imgserver 的 /api/files/images/ alias 已指向 ../uploads/images，
--   宿主与容器内取图均应返回 200。
-- ----------------------------------------------------------------------------
-- 完整 INSERT 语句见 output/本地造数-20261026/mockdata_02_data.sql（约 4.1MB，1200 条商品 + 3623 条关联）。

-- 事实表与任务表用"关联回填"写法，避免手工维护 id 对应关系：
-- INSERT INTO image_search_image_fact(index_id,product_id,doc_id,owner_user_id,source_type,ext,
--   is_video,product_deleted,doc_deleted,sync_status,content_sha256,embedding_status,
--   image_bytes,image_width,image_height,embed_max_pixels,create_time,update_time)
-- SELECT pdi.id,pdi.product_id,pdi.doc_id,d.owner_user_id,5,d.ext,0,0,0,0,
--        d.sha256,0,d.size_bytes,d.width,d.height,4096000,NOW(),NOW()
-- FROM sys_product_doc_index pdi
-- JOIN sys_product p ON p.id = pdi.product_id
-- JOIN sys_doc d ON d.id = pdi.doc_id
-- WHERE p.name LIKE '[MOCK]%'
-- ON DUPLICATE KEY UPDATE sync_status=0, embedding_status=0, source_type=VALUES(source_type),
--   product_deleted=0, doc_deleted=0, content_sha256=VALUES(content_sha256), error_type=NULL;

-- INSERT INTO image_search_sync_task(task_key,task_type,index_id,product_id,doc_id,status,
--   retry_count,next_retry_time,create_time,update_time,event_version)
-- SELECT CONCAT('index:', f.index_id),'index',f.index_id,f.product_id,f.doc_id,0,0,NOW(),NOW(),NOW(),1
-- FROM image_search_image_fact f
-- JOIN sys_product p ON p.id = f.product_id
-- WHERE p.name LIKE '[MOCK]%'
-- ON DUPLICATE KEY UPDATE status=0, retry_count=0, next_retry_time=NOW(), last_error=NULL,
--   event_version=event_version+1, update_time=NOW();

-- ----------------------------------------------------------------------------
-- 10.3 清理（需要重置本地造数时执行；按标记精确删除，不影响原有数据）
--
-- 标记1：商品名/分类名/店铺名以 [MOCK] 开头
-- 标记2：sys_doc.local_key 位于 images/product/2026/10/26/
-- 注意顺序：先删任务与事实，再删索引/商品/doc，避免悬空引用；
--   不用 TRUNCATE，不按 id 范围删，避免误伤既有数据。
-- ----------------------------------------------------------------------------
-- START TRANSACTION;
-- DELETE FROM image_search_sync_task
--  WHERE task_key IN (SELECT CONCAT('index:', pdi.id) FROM sys_product_doc_index pdi
--                     JOIN sys_product p ON p.id = pdi.product_id
--                     JOIN sys_doc d ON d.id = pdi.doc_id
--                     WHERE p.name LIKE '[MOCK]%' OR d.local_key LIKE 'images/product/2026/10/26/%');
-- DELETE f FROM image_search_image_fact f
--   JOIN sys_product p ON p.id = f.product_id WHERE p.name LIKE '[MOCK]%';
-- DELETE pdi FROM sys_product_doc_index pdi
--   JOIN sys_product p ON p.id = pdi.product_id WHERE p.name LIKE '[MOCK]%';
-- DELETE FROM product_spec WHERE product_id IN (SELECT id FROM sys_product WHERE name LIKE '[MOCK]%');
-- DELETE FROM sys_product WHERE name LIKE '[MOCK]%';
-- DELETE FROM sys_doc WHERE local_key LIKE 'images/product/2026/10/26/%';
-- DELETE FROM product_category WHERE category_name LIKE '[MOCK]%';
-- DELETE FROM shop_info WHERE shop_name LIKE '[MOCK]%';
-- COMMIT;
-- 图片文件：删除目录 uploads/images/product/2026/10/26/ 下的 mock-*.jpg
-- 向量：worker 侧随 fact 删除后由 reconcile 清理；如需立即清可删除 Qdrant 中
--   对应 qdrant_point_id 的点（先备份）。

-- ----------------------------------------------------------------------------
-- 10.4 执行后校验
--   -- 10.4.1 每个用户必须恰好 100 条
--   SELECT create_user_id, COUNT(*) FROM sys_product WHERE name LIKE '[MOCK]%'
--    GROUP BY create_user_id ORDER BY create_user_id;          -- 期望 12 行，每行 100
--   -- 10.4.2 状态分布（每用户：97 存活 / 92 上架 / 10 置顶 / 2 已推送）
--   SELECT create_user_id, SUM(deleted=0) alive, SUM(deleted=0 AND status=1) on_sale,
--          SUM(is_pinned=1) pinned, SUM(push_status=1) pushed
--     FROM sys_product WHERE name LIKE '[MOCK]%' GROUP BY create_user_id;
--   -- 10.4.3 JSON 列必须是数组（若为 STRING 说明 SQL 被二次转义）
--   SELECT COUNT(*) FROM sys_product WHERE name LIKE '[MOCK]%'
--     AND (JSON_TYPE(category_list) <> 'ARRAY' OR JSON_TYPE(source_list) <> 'ARRAY');  -- 期望 0
--   -- 10.4.4 doc 与图片数量、唯一键无冲突
--   SELECT COUNT(*) total, COUNT(DISTINCT local_key) uniq
--     FROM sys_doc WHERE local_key LIKE 'images/product/2026/10/26/%';       -- 两者相等
--   -- 10.4.5 搜图事实与任务
--   SELECT sync_status, COUNT(*) FROM image_search_image_fact
--    WHERE product_id >= 7000000 GROUP BY sync_status;  -- 最终期望 1 占多数，0/2/3 为 0
--   SELECT status, COUNT(*) FROM image_search_sync_task
--    WHERE index_id BETWEEN 1401590445 AND 1401594067 GROUP BY status;      -- 最终期望 2
--   -- 10.4.6 Qdrant 向量数（宿主执行）
--   -- curl -s http://127.0.0.1:16333/collections/isc_product_image_embeddings_v1
--   --   返回 points_count，应接近 sys_doc 的图片数
--   -- 10.4.7 商品图可访问（任取一条）
--   -- curl -I http://127.0.0.1:19999/api/files/<local_key>   期望 200
-- ----------------------------------------------------------------------------


-- ============================================================================
-- 11. 官网设置（admin-panel → 设置 → 官网设置，config group=3）分组丢失修复
--     （2026-10-30 新增；配套代码：
--        javaitem  SystemConfigServiceImpl#updateSystemConfigBatch
--        admin-panel src/views/setting/official-website/index.vue)
--
-- 需求背景（甲方反馈）：在「官网设置」页填完内容点「保存设置」，提示保存成功，刷新页面却是空的。
-- 根因（已在本机库实测确认）：
--   1) system_config 里 13 条 website_* 的 group_data 均为 NULL；
--   2) 该管理页读取走 GET /admin/system-config/by-group/3（按分组查），所以永远读不到这几行；
--   3) /batch-update 对已存在的行只更新 config_value、不碰分组，于是"保存成功"也不会把分组补上
--      （早期前端保存时没提交 groupData，新增分支就把行插成了 NULL）。
--
-- 影响范围：仅 system_config 中 config_key 以 website_ 开头的 13 行（官网配置，group=3）。
--   不动其它分组（5/8/9/10/11/12/13/17）的任何行，也不改动任何 config_value。
--
-- 幂等性：
--   · 11.1 用 INSERT IGNORE + uk_config_key 唯一索引，行已存在则跳过，重复执行不产生新行；
--   · 11.2 只更新 group_data 不为 3 的行，重复执行影响行数为 0；两句都不覆盖已有 config_value。
--   · 因此本文件可在 local / test / prod 重复执行。
--
-- 执行后校验：见 11.3（期望 13 行且 group_data 全为 3）。
-- 回滚：见 11.4（把分组改回 NULL；页面代码修复后一般不需要回滚）。
-- ============================================================================

-- ----------------------------------------------------------------------------
-- 11.1 补齐缺失的官网配置行（已存在则跳过，不动已有值）
-- ----------------------------------------------------------------------------
INSERT IGNORE INTO `system_config` (`group_data`, `name`, `config_key`, `config_value`, `config_desc`)
SELECT 3, x.name, x.config_key, x.config_value, x.name
  FROM (
        SELECT '官网配置_网站名称' AS name, 'website_name' AS config_key, '' AS config_value
  UNION ALL SELECT '官网配置_网站简称', 'website_abbreviation', ''
  UNION ALL SELECT '官网配置_网站LOGO', 'website_logo', ''
  UNION ALL SELECT '官网配置_浏览器小图标', 'website_favicon', ''
  UNION ALL SELECT '官网配置_网站描述', 'website_describe', ''
  UNION ALL SELECT '官网配置_关键词', 'website_keyword', ''
  UNION ALL SELECT '官网配置_站点开关', 'website_is_open', 'open'
  UNION ALL SELECT '官网配置_站点关闭提示', 'website_close_tips', ''
  UNION ALL SELECT '官网配置_版权所有', 'website_copyright', ''
  UNION ALL SELECT '官网配置_ICP备案号', 'website_icp', ''
  UNION ALL SELECT '官网配置_公安备案号', 'website_police', ''
  UNION ALL SELECT '官网配置_ICP经营许可证号', 'website_oprate', ''
  UNION ALL SELECT '官网配置_百度统计ID', 'website_statistics', ''
       ) x;

-- ----------------------------------------------------------------------------
-- 11.2 已存在但分组为空/错位的行：只修分组，不动配置值
-- ----------------------------------------------------------------------------
UPDATE `system_config`
   SET group_data = 3
 WHERE config_key IN ('website_name', 'website_abbreviation', 'website_logo', 'website_favicon',
                      'website_describe', 'website_keyword', 'website_is_open', 'website_close_tips',
                      'website_copyright', 'website_icp', 'website_police', 'website_oprate',
                      'website_statistics')
   AND (group_data IS NULL OR group_data <> 3);

-- ----------------------------------------------------------------------------
-- 11.3 执行后校验（按需手工执行）
-- ----------------------------------------------------------------------------
-- 11.3.1 官网配置的分组分布（期望只有一行：group_data=3, rows_cnt=13）
-- SELECT group_data, COUNT(*) AS rows_cnt
--   FROM `system_config` WHERE config_key LIKE 'website\_%' GROUP BY group_data;
-- 11.3.2 总数（期望 13）
-- SELECT COUNT(*) AS total FROM `system_config` WHERE config_key LIKE 'website\_%' AND group_data = 3;
-- 11.3.3 页面链路（管理端登录后）：GET /admin/system-config/by-group/3 应返回 13 条
--       并能在「设置 → 官网设置」页正常回显；此前环境里该接口返回空数组。

-- ----------------------------------------------------------------------------
-- 11.4 回滚（一般不需要）
-- ----------------------------------------------------------------------------
-- UPDATE `system_config` SET group_data = NULL
--  WHERE group_data = 3
--    AND config_key IN ('website_name', 'website_abbreviation', 'website_logo', 'website_favicon',
--                       'website_describe', 'website_keyword', 'website_is_open', 'website_close_tips',
--                       'website_copyright', 'website_icp', 'website_police', 'website_oprate',
--                       'website_statistics');
-- ============================================================================
-- 12. 【搜图】索引行 → 向量同步任务 补发（2026-11-01，genter/1.0.0）
-- ============================================================================
-- 12.1 需求背景
--   现象：管理端「商品图片明细」里，批量导入（搬家 / 自动转存 / 补建索引）写进来的
--         图片没有向量，也看不到排队；概览却显示 pending=0、健康。
--   原因：同步任务队列的播种器 sys（vector-service 的 enqueue_pending_index_tasks）
--         **只从 image_search_image_fact 表驱动**，而 fact 行只能由「worker 处理任务」
--         或「管理端全量重建」产生 —— 形成 fact → task → fact 闭环。凡是绕过 Java
--         发布器（ImageSearchSyncTaskPublisher）写入的索引行，既没有任务行、也没有
--         fact 行，系统里任何环节都看不到它（"隐形"）。
--   实测（2026-11-01，test 库）：
--         * 当天新增 sys_product_doc_index 889,888 行，其中 879,062 行没有 fact 行；
--         * 这 879,062 行里只有 4,652 行有任务，874,410 行零任务零 fact；
--         * 对照：同日 source_type=4（自动转存，走 Java 发布器）的 4,614 行 100% 有任务，
--           证明不是全局开关问题，而是批量写入路径漏了发布。
--   本 SQL 是一次性数据补发；配套的长期修复在 vector-service 侧
--   （enqueue_index_row_tasks，索引行兜底播种，按 index_id 水位增量跑）。
--
-- 12.2 影响范围
--   写入 image_search_sync_task（只 INSERT，不改既有行）。
--   读 sys_product_doc_index / sys_product / sys_doc / image_search_image_fact。
--   test 库表名：image_search_sync_task_test / image_search_image_fact_test。
--
-- 12.3 幂等性
--   用 INSERT IGNORE + task_key = CONCAT('index:', pdi.id)（uk_task_key 唯一）。
--   重复执行不会产生重复任务，也不会重置任何已有任务状态（进行中/已完成/死信都不动）。
--
-- 12.4 执行方式（必须分批，禁止一次性全表跑）
--   ① 先数一遍待补行数（按 id 区间统计，确认量级）
--      SELECT COUNT(*) FROM sys_product_doc_index pdi
--        JOIN sys_product p ON p.id = pdi.product_id
--        JOIN sys_doc d ON d.id = pdi.doc_id
--        LEFT JOIN image_search_image_fact_test fact ON fact.index_id = pdi.id
--       WHERE pdi.id BETWEEN :from_id AND :to_id
--         AND COALESCE(p.deleted, 0) = 0
--         AND fact.index_id IS NULL;
--   ② 按 id 区间每批 5 万行补发（区间由①的结果决定，循环执行）
--      INSERT IGNORE INTO image_search_sync_task_test(
--        task_key, task_type, index_id, product_id, doc_id, status, next_retry_time
--      )
--      SELECT CONCAT('index:', pdi.id), 'index', pdi.id, pdi.product_id, pdi.doc_id, 0, NOW()
--        FROM sys_product_doc_index pdi
--        JOIN sys_product p ON p.id = pdi.product_id
--        JOIN sys_doc d ON d.id = pdi.doc_id
--        LEFT JOIN image_search_image_fact_test fact ON fact.index_id = pdi.id
--       WHERE pdi.id >= :from_id AND pdi.id < :to_id
--         AND COALESCE(p.deleted, 0) = 0
--         AND fact.index_id IS NULL;
--   ③ 施工顺序限制（重要）：
--      若待补数据指向的第三方图床仍在封禁状态（实测 xcimg.szwego.com 对 dev 出口 IP
--      返回 HTTP 567），**不要**一次性补发全量（87 万条）——那只会让 worker 把产能
--      继续烧在必然失败的下载上。先补「可下载来源」（local_key 非空，即自有存储）的行，
--      等 vector-service 的域名熔断上线 + 出口 IP 问题解决后，再补外链图。
--      仅补自有存储的写法：在②的 WHERE 里加 AND COALESCE(d.local_key, '') <> ''
--
-- 12.5 执行后校验
--   -- 待补行数应持续下降（把 :from_id / :to_id 换成统计区间）
--   -- 任务队列里这些 index 应逐批转为 status=2（完成）或 status=4（死信）
--   SELECT t.status, COUNT(*) FROM image_search_sync_task_test t
--     JOIN sys_product_doc_index pdi ON pdi.id = t.index_id
--    WHERE pdi.id >= :from_id AND pdi.id < :to_id
--    GROUP BY t.status;
--
-- 12.6 回滚
--   补发的任务行可以按 id 区间删除（只删本批次产生的、且仍为待处理的行）：
--   DELETE t FROM image_search_sync_task_test t
--     JOIN sys_product_doc_index pdi ON pdi.id = t.index_id
--    WHERE pdi.id >= :from_id AND pdi.id < :to_id
--      AND t.status = 0;
--   已进入完成/死信状态的行不必回滚（它们只影响该行自己的同步状态）。
-- ============================================================================
