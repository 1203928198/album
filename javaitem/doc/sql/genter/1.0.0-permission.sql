-- ============================================================================
-- 文件: 1.0.0-permission.sql
-- 主题: 后台管理员权限体系整改（甲方三条要求）所需的库表变更与数据迁移
--
-- 对应要求:
--   1) 全部 /admin 开头后台接口增加管理员权限校验，普通用户禁止访问；
--   2) 子管理员权限：完整支持分配全部子菜单；分配完成登录才展示对应菜单，
--      未分配菜单隐藏；后端同步权限校验；
--   3) 注释登录界面的开发登录入口；右上角头像区域删除权限分配入口。
--
-- 其中第 1、3 条是纯代码改动（Spring Security 路径 + 拦截器 + 前端入口），不涉及库表。
-- 第 2 条需要两张"账"：
--   a. 权限关系表 admin_permission —— 若目标库还没有，本脚本负责建；
--   b. 旧粗粒度权限码 → 新菜单级权限码的迁移 —— 见文末「二、数据迁移」。
--
-- 执行方式（本项目未接 Flyway/Liquibase，需人工执行）:
--   mysql -h<host> -P<port> -u<user> -p <db_name> < 1.0.0-permission.sql
--
-- 幂等性: 建表用 CREATE TABLE IF NOT EXISTS；数据迁移每条都带 NOT EXISTS 判重，
--         重复执行不会产生重复行（表上还有 uk_admin_code 唯一键双保险）。
-- 安全性: 只增不删。本脚本不会删除任何已有的 admin_user / admin_permission 数据。
--
-- ★ 先读「〇、执行前判断」——它给出"这个库到底要不要跑本脚本"的判断条件与决策表。
-- ============================================================================


-- ----------------------------------------------------------------------------
-- 〇、执行前判断：这个库要不要跑本脚本？
--
-- 本脚本只做两件事，所以"要不要跑"只由两个客观条件决定，与代码版本无关
-- （代码里已内置"旧码→新码"的运行时兼容映射，不跑本脚本功能也是对的）：
--
--   条件① 目标库有没有 admin_permission 表？
--          没有 → **必须跑**（第一节建表）。否则管理端一保存权限就报"表不存在"，
--                 权限分配功能整个不可用。
--          有   → 第一节是空操作（CREATE TABLE IF NOT EXISTS），继续看条件②。
--
--   条件② 表里有没有"旧粗码"行（细分前的 system:settings/move:config 等，
--          以及更早的 user:manage/order:manage/system:config 等）？
--          没有 → 第二节 2.1~2.4 影响 0 行，本脚本可整份跳过。
--          有   → 建议执行第二节：把旧码展开成菜单级码，让"库里存的"与"界面勾选的"一致。
--                 2.1~2.4 必跑；2.5 属可选规范化，先跑 3.5 看会命中谁再决定。
--
-- 判断用的 SQL（复制执行即可；注意**表不存在时第 2、3 条会报 1146，先跑第 1 条**）：
--
--   1) 表是否存在：0 = 不存在（需执行本脚本），1 = 已存在
--   SELECT COUNT(*) AS table_exists FROM information_schema.tables
--   WHERE table_schema = DATABASE() AND table_name = 'admin_permission';
--
--   2) 是否还有需要展开的旧码：空结果 = 不需要迁移
--      （只列真正会被 2.x 展开的码；data:export 等现行码故意不放进来，避免误判）
--   SELECT permission_code, COUNT(*) AS rows_cnt,
--          GROUP_CONCAT(DISTINCT admin_id) AS admin_ids
--   FROM admin_permission
--   WHERE permission_code IN (
--       'system:settings','move:config','product:catalog','order:refund',   -- 细分前粗码
--       'user:manage','order:manage','system:config',                       -- 八码时代粗码
--       'product:manage','payment:manage','admin:manage','statistics:view'
--   )
--   GROUP BY permission_code ORDER BY permission_code;
--
--   3) 是否有孤儿权限行（admin_user 里已删除、权限行还在）
--   SELECT p.admin_id, COUNT(*) AS orphan_rows
--   FROM admin_permission p LEFT JOIN admin_user u ON u.id = p.admin_id
--   WHERE u.id IS NULL GROUP BY p.admin_id;
--
-- 决策表（按上面三条查询的结果对号入座）：
--   ① 表不存在                          → 跑「一」建表 + 「二」迁移（二基本是空转，安全）
--   ② 表存在 & 无旧码 & 无孤儿          → **不用跑**（开发库当前就是这种：45 行全是新码）
--   ③ 表存在 & 有旧码                  → 跑「二」2.1~2.4；再跑 3.5，按需追加 2.5
--   ④ 表存在 & 只有孤儿行（旧码都在孤儿身上） → 只跑 3.7 的 DELETE 清孤儿行即可
--
-- 参考：开发库 ht_db（2026-10-20 核对）→ 表已存在；旧码只剩 admin_id=13 的 3 行
--       （user:manage/order:manage/system:config），而 13 号在 admin_user 里已不存在，
--       属孤儿数据 → 该库执行本脚本不会改变任何"有效账号"的权限，可选择不跑。
-- ----------------------------------------------------------------------------


-- ----------------------------------------------------------------------------
-- 一、建表：admin_permission（一行 = 授予某个管理员一个权限码）
--
-- 与 V20260919__create_admin_permission.sql 完全一致，这里重复写一遍是为了
-- 让"只拿到本文件"的运维同学也能一次建好，不必再去翻历史迁移。
--
-- 字段说明:
--   admin_id        管理员ID，对应 admin_user.id
--   permission_code 权限编码，取值见 PermissionService.PERM_* / AdminPermissionCatalog；
--                   保留编码 '__none__' 表示"已显式配置但不授予任何权限"
--   create_time/update_time 记录时间戳
-- 唯一键 uk_admin_code(admin_id, permission_code) 让"先删后插"的覆盖式保存可重复执行。
--
-- ★ 语义（务必不要改）：某管理员在此表中"一行都没有" = 从未被显式配置 = **等同全部权限**。
--   这是为了兼容历史后台账号（改动前所有后台账号事实上都拥有全部权限）。
--   正因为如此，本脚本不会给任何现存账号补默认权限行 —— 一补就等于立刻收紧权限。
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS admin_permission (
  id INT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  admin_id INT NOT NULL COMMENT '管理员ID，对应 admin_user.id',
  permission_code VARCHAR(64) NOT NULL COMMENT '权限编码；__none__ 表示已配置但不授予任何权限',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间',
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '记录最后修改时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_admin_code (admin_id, permission_code) COMMENT '同一管理员同一权限码只允许一行',
  KEY idx_admin_permission_admin (admin_id) COMMENT '按管理员查询其权限集合'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='后台子管理员权限分配表';


-- ----------------------------------------------------------------------------
-- 二、数据迁移：旧"接口簇"级权限码 → 新"菜单级"权限码
--
-- 背景：改造前可分配清单只有 38 条粗码，其中
--   * system:settings   一个码 = 系统设置页 + 三方配置下 14 个页面
--   * move:config       一个码 = 一键搬家 / 抓取源 / 自动搬家 / 商品抓取 4 个页面
--   * product:catalog   顺带代表"评价管理"
--   * order:refund      顺带代表"订单投诉"
-- 现在拆成一菜单一个码。如果不做迁移，那么"只分配过 system:settings 的子管理员"
-- 上线后仍然能看到这些菜单（代码里做了旧码兼容映射），但管理端勾选框里全是空的，
-- 管理员一保存就把对方的权限清空了 —— 所以这里把旧码显式展开成新码，
-- 让"库里存的权限"和"界面上回显的勾选"保持一致。
--
-- 注意：只迁移"已经显式配置过"的管理员；从未配置过的账号本来就不该有行。
-- ----------------------------------------------------------------------------

-- 2.1 system:settings → 三方配置下 14 个菜单码
INSERT INTO admin_permission (admin_id, permission_code)
SELECT a.admin_id, 'config:sms' FROM admin_permission a
WHERE a.permission_code = 'system:settings'
  AND NOT EXISTS (SELECT 1 FROM admin_permission b WHERE b.admin_id = a.admin_id AND b.permission_code = 'config:sms');

INSERT INTO admin_permission (admin_id, permission_code)
SELECT a.admin_id, 'config:cloud-storage' FROM admin_permission a
WHERE a.permission_code = 'system:settings'
  AND NOT EXISTS (SELECT 1 FROM admin_permission b WHERE b.admin_id = a.admin_id AND b.permission_code = 'config:cloud-storage');

INSERT INTO admin_permission (admin_id, permission_code)
SELECT a.admin_id, 'config:wechat-identify' FROM admin_permission a
WHERE a.permission_code = 'system:settings'
  AND NOT EXISTS (SELECT 1 FROM admin_permission b WHERE b.admin_id = a.admin_id AND b.permission_code = 'config:wechat-identify');

INSERT INTO admin_permission (admin_id, permission_code)
SELECT a.admin_id, 'config:wechat' FROM admin_permission a
WHERE a.permission_code = 'system:settings'
  AND NOT EXISTS (SELECT 1 FROM admin_permission b WHERE b.admin_id = a.admin_id AND b.permission_code = 'config:wechat');

INSERT INTO admin_permission (admin_id, permission_code)
SELECT a.admin_id, 'config:move-notification' FROM admin_permission a
WHERE a.permission_code = 'system:settings'
  AND NOT EXISTS (SELECT 1 FROM admin_permission b WHERE b.admin_id = a.admin_id AND b.permission_code = 'config:move-notification');

INSERT INTO admin_permission (admin_id, permission_code)
SELECT a.admin_id, 'config:miniapp-auth' FROM admin_permission a
WHERE a.permission_code = 'system:settings'
  AND NOT EXISTS (SELECT 1 FROM admin_permission b WHERE b.admin_id = a.admin_id AND b.permission_code = 'config:miniapp-auth');

INSERT INTO admin_permission (admin_id, permission_code)
SELECT a.admin_id, 'config:marketing-download' FROM admin_permission a
WHERE a.permission_code = 'system:settings'
  AND NOT EXISTS (SELECT 1 FROM admin_permission b WHERE b.admin_id = a.admin_id AND b.permission_code = 'config:marketing-download');

INSERT INTO admin_permission (admin_id, permission_code)
SELECT a.admin_id, 'config:marketing-follow' FROM admin_permission a
WHERE a.permission_code = 'system:settings'
  AND NOT EXISTS (SELECT 1 FROM admin_permission b WHERE b.admin_id = a.admin_id AND b.permission_code = 'config:marketing-follow');

INSERT INTO admin_permission (admin_id, permission_code)
SELECT a.admin_id, 'config:marketing-share' FROM admin_permission a
WHERE a.permission_code = 'system:settings'
  AND NOT EXISTS (SELECT 1 FROM admin_permission b WHERE b.admin_id = a.admin_id AND b.permission_code = 'config:marketing-share');

INSERT INTO admin_permission (admin_id, permission_code)
SELECT a.admin_id, 'config:domain' FROM admin_permission a
WHERE a.permission_code = 'system:settings'
  AND NOT EXISTS (SELECT 1 FROM admin_permission b WHERE b.admin_id = a.admin_id AND b.permission_code = 'config:domain');

INSERT INTO admin_permission (admin_id, permission_code)
SELECT a.admin_id, 'config:platform-domain' FROM admin_permission a
WHERE a.permission_code = 'system:settings'
  AND NOT EXISTS (SELECT 1 FROM admin_permission b WHERE b.admin_id = a.admin_id AND b.permission_code = 'config:platform-domain');

INSERT INTO admin_permission (admin_id, permission_code)
SELECT a.admin_id, 'config:shop-popularity' FROM admin_permission a
WHERE a.permission_code = 'system:settings'
  AND NOT EXISTS (SELECT 1 FROM admin_permission b WHERE b.admin_id = a.admin_id AND b.permission_code = 'config:shop-popularity');

INSERT INTO admin_permission (admin_id, permission_code)
SELECT a.admin_id, 'config:shop-list-page-size' FROM admin_permission a
WHERE a.permission_code = 'system:settings'
  AND NOT EXISTS (SELECT 1 FROM admin_permission b WHERE b.admin_id = a.admin_id AND b.permission_code = 'config:shop-list-page-size');

INSERT INTO admin_permission (admin_id, permission_code)
SELECT a.admin_id, 'config:shop-link-default' FROM admin_permission a
WHERE a.permission_code = 'system:settings'
  AND NOT EXISTS (SELECT 1 FROM admin_permission b WHERE b.admin_id = a.admin_id AND b.permission_code = 'config:shop-link-default');

-- 2.2 move:config → 搬家相关 4 个菜单码
INSERT INTO admin_permission (admin_id, permission_code)
SELECT a.admin_id, 'move:one-click' FROM admin_permission a
WHERE a.permission_code = 'move:config'
  AND NOT EXISTS (SELECT 1 FROM admin_permission b WHERE b.admin_id = a.admin_id AND b.permission_code = 'move:one-click');

INSERT INTO admin_permission (admin_id, permission_code)
SELECT a.admin_id, 'move:fetch-config' FROM admin_permission a
WHERE a.permission_code = 'move:config'
  AND NOT EXISTS (SELECT 1 FROM admin_permission b WHERE b.admin_id = a.admin_id AND b.permission_code = 'move:fetch-config');

INSERT INTO admin_permission (admin_id, permission_code)
SELECT a.admin_id, 'move:auto-scan' FROM admin_permission a
WHERE a.permission_code = 'move:config'
  AND NOT EXISTS (SELECT 1 FROM admin_permission b WHERE b.admin_id = a.admin_id AND b.permission_code = 'move:auto-scan');

INSERT INTO admin_permission (admin_id, permission_code)
SELECT a.admin_id, 'move:api-token' FROM admin_permission a
WHERE a.permission_code = 'move:config'
  AND NOT EXISTS (SELECT 1 FROM admin_permission b WHERE b.admin_id = a.admin_id AND b.permission_code = 'move:api-token');

-- 2.3 product:catalog → 评价管理（改造前 OrderReview 菜单挂在 product:catalog 下）
INSERT INTO admin_permission (admin_id, permission_code)
SELECT a.admin_id, 'order:review' FROM admin_permission a
WHERE a.permission_code = 'product:catalog'
  AND NOT EXISTS (SELECT 1 FROM admin_permission b WHERE b.admin_id = a.admin_id AND b.permission_code = 'order:review');

-- 2.4 order:refund → 订单投诉（改造前 OrderComplaint 菜单挂在 order:refund 下）
INSERT INTO admin_permission (admin_id, permission_code)
SELECT a.admin_id, 'order:complaint' FROM admin_permission a
WHERE a.permission_code = 'order:refund'
  AND NOT EXISTS (SELECT 1 FROM admin_permission b WHERE b.admin_id = a.admin_id AND b.permission_code = 'order:complaint');


-- ----------------------------------------------------------------------------
-- 2.5【可选·规范化】"八码时代"的老权限码 → 菜单级权限码
--
-- 说明：这是比 2.1~2.4 更早的一批粗码（user:manage / order:manage / system:config /
-- product:manage / payment:manage / admin:manage / statistics:view），
-- 开发库 admin_id=13 就是这种账号（3 行：user:manage + order:manage + system:config）。
--
-- ★ 先读完再决定跑不跑：
--   代码里 AdminPermissionServiceImpl#hasLegacyParentPermission 已经做了"旧码→新码"的
--   运行时映射，所以**不跑这段，功能也是对的**（菜单照常显示、接口照常放行）。
--   跑它的意义只有一个：把"实际拥有的权限"落成显式的行，
--   让管理端回显、DBA 查询统计、以及以后删掉兼容映射时都不用再靠代码兜。
--
-- 副作用：跑完后这些管理员从"未规范化/旧码"变成"已显式配置 N 条"，
--         权限范围不变（严格按下面的映射等价展开），但行数会变多。
-- 建议：先跑 3.5 的查询看清会命中哪些人，再决定是否执行 2.5。
-- ----------------------------------------------------------------------------

-- 2.5.1 system:config → 三方配置 14 个菜单码
INSERT INTO admin_permission (admin_id, permission_code)
SELECT a.admin_id, x.code FROM admin_permission a
JOIN (
  SELECT 'config:sms' AS code UNION ALL SELECT 'config:cloud-storage' UNION ALL
  SELECT 'config:wechat-identify' UNION ALL SELECT 'config:wechat' UNION ALL
  SELECT 'config:move-notification' UNION ALL SELECT 'config:miniapp-auth' UNION ALL
  SELECT 'config:marketing-download' UNION ALL SELECT 'config:marketing-follow' UNION ALL
  SELECT 'config:marketing-share' UNION ALL SELECT 'config:domain' UNION ALL
  SELECT 'config:platform-domain' UNION ALL SELECT 'config:shop-popularity' UNION ALL
  SELECT 'config:shop-list-page-size' UNION ALL SELECT 'config:shop-link-default'
) x
WHERE a.permission_code = 'system:config'
  AND NOT EXISTS (SELECT 1 FROM admin_permission b WHERE b.admin_id = a.admin_id AND b.permission_code = x.code);

-- 2.5.2 user:manage → 用户管理 4 个菜单码
INSERT INTO admin_permission (admin_id, permission_code)
SELECT a.admin_id, x.code FROM admin_permission a
JOIN (SELECT 'user:list' AS code UNION ALL SELECT 'merchant:manage' UNION ALL
      SELECT 'agent:manage' UNION ALL SELECT 'merchant:onboard') x
WHERE a.permission_code = 'user:manage'
  AND NOT EXISTS (SELECT 1 FROM admin_permission b WHERE b.admin_id = a.admin_id AND b.permission_code = x.code);

-- 2.5.3 order:manage → 订单管理 5 个菜单码
INSERT INTO admin_permission (admin_id, permission_code)
SELECT a.admin_id, x.code FROM admin_permission a
JOIN (SELECT 'order:list' AS code UNION ALL SELECT 'order:complaint' UNION ALL
      SELECT 'order:review' UNION ALL SELECT 'order:refund' UNION ALL
      SELECT 'order:intervention') x
WHERE a.permission_code = 'order:manage'
  AND NOT EXISTS (SELECT 1 FROM admin_permission b WHERE b.admin_id = a.admin_id AND b.permission_code = x.code);

-- 2.5.4 product:manage → 商品/搜图/同步/搬家/ES/OCR 相关菜单码
INSERT INTO admin_permission (admin_id, permission_code)
SELECT a.admin_id, x.code FROM admin_permission a
JOIN (SELECT 'product:catalog' AS code UNION ALL
      SELECT 'image-search:service' UNION ALL SELECT 'image-search:stats' UNION ALL
      SELECT 'image-search:workers' UNION ALL SELECT 'image-search:config' UNION ALL
      SELECT 'sync:rules' UNION ALL SELECT 'sync:tasks' UNION ALL
      SELECT 'move:one-click' UNION ALL SELECT 'move:fetch-config' UNION ALL
      SELECT 'move:auto-scan' UNION ALL SELECT 'move:api-token' UNION ALL
      SELECT 'es:collect' UNION ALL SELECT 'es:stats' UNION ALL SELECT 'es:fallback' UNION ALL
      SELECT 'ocr:stats' UNION ALL SELECT 'ocr:transfer-stats') x
WHERE a.permission_code = 'product:manage'
  AND NOT EXISTS (SELECT 1 FROM admin_permission b WHERE b.admin_id = a.admin_id AND b.permission_code = x.code);

-- 2.5.5 payment:manage → 财务 6 个菜单码
INSERT INTO admin_permission (admin_id, permission_code)
SELECT a.admin_id, x.code FROM admin_permission a
JOIN (SELECT 'finance:transactions' AS code UNION ALL SELECT 'finance:self-income' UNION ALL
      SELECT 'finance:commission' UNION ALL SELECT 'finance:commission-withdrawal' UNION ALL
      SELECT 'finance:statement' UNION ALL SELECT 'finance:payment-info') x
WHERE a.permission_code = 'payment:manage'
  AND NOT EXISTS (SELECT 1 FROM admin_permission b WHERE b.admin_id = a.admin_id AND b.permission_code = x.code);

-- 2.5.6 admin:manage → 管理员管理 3 个菜单码
INSERT INTO admin_permission (admin_id, permission_code)
SELECT a.admin_id, x.code FROM admin_permission a
JOIN (SELECT 'admin:accounts' AS code UNION ALL SELECT 'admin:online' UNION ALL
      SELECT 'admin:login-history') x
WHERE a.permission_code = 'admin:manage'
  AND NOT EXISTS (SELECT 1 FROM admin_permission b WHERE b.admin_id = a.admin_id AND b.permission_code = x.code);

-- 2.5.7 statistics:view → 数据统计 3 个菜单码
INSERT INTO admin_permission (admin_id, permission_code)
SELECT a.admin_id, x.code FROM admin_permission a
JOIN (SELECT 'dashboard:overview' AS code UNION ALL SELECT 'dashboard:hot-products' UNION ALL
      SELECT 'dashboard:deal-users') x
WHERE a.permission_code = 'statistics:view'
  AND NOT EXISTS (SELECT 1 FROM admin_permission b WHERE b.admin_id = a.admin_id AND b.permission_code = x.code);


-- ----------------------------------------------------------------------------
-- 三、执行后校验（建议手工跑一遍）
-- ----------------------------------------------------------------------------
-- 3.1 表结构（应为 1 行 DDL，含 uk_admin_code）
-- SHOW CREATE TABLE admin_permission\G
--
-- 3.2 现有管理员及其权限条数（0 条 = 未配置 = 等同全部权限，属于正常历史状态）
-- SELECT u.id, u.user_name, u.real_name, COUNT(p.id) AS perm_rows
-- FROM admin_user u LEFT JOIN admin_permission p ON p.admin_id = u.id
-- GROUP BY u.id, u.user_name, u.real_name ORDER BY u.id;
--
-- 3.3 迁移结果抽查：应能看到 config:*/move:* 等新码
-- SELECT admin_id, permission_code FROM admin_permission
-- WHERE permission_code LIKE 'config:%' OR permission_code LIKE 'move:%'
-- ORDER BY admin_id, permission_code;
--
-- 3.4 是否存在"已配置但没有任何有效权限"的管理员（只可能是人工把勾选全取消）
-- SELECT admin_id FROM admin_permission GROUP BY admin_id
-- HAVING SUM(CASE WHEN permission_code <> '__none__' THEN 1 ELSE 0 END) = 0;
--
-- 3.5 跑 2.5 之前先看会命中谁：持有"八码时代"粗码的管理员
-- SELECT p.admin_id, u.user_name, p.permission_code
-- FROM admin_permission p LEFT JOIN admin_user u ON u.id = p.admin_id
-- WHERE p.permission_code IN ('user:manage','order:manage','system:config',
--                             'product:manage','payment:manage','admin:manage','statistics:view')
-- ORDER BY p.admin_id, p.permission_code;
--
-- 3.6 每个管理员"旧码/新码"混用情况一览（判断是否已规范化完成）
-- SELECT admin_id,
--        SUM(permission_code LIKE '%:manage' OR permission_code IN ('system:config','statistics:view')) AS legacy_rows,
--        SUM(permission_code NOT LIKE '%:manage' AND permission_code NOT IN ('system:config','statistics:view')) AS menu_rows
-- FROM admin_permission GROUP BY admin_id ORDER BY admin_id;
--
-- 3.7 孤儿权限行（admin_user 里已不存在的管理员）：开发库当前有 1 个（admin_id=13，3 行旧码）
-- SELECT p.admin_id, COUNT(*) AS orphan_rows
-- FROM admin_permission p LEFT JOIN admin_user u ON u.id = p.admin_id
-- WHERE u.id IS NULL GROUP BY p.admin_id;
-- 确认后可清理（只删孤儿行，不动现有管理员的权限）：
-- DELETE p FROM admin_permission p LEFT JOIN admin_user u ON u.id = p.admin_id WHERE u.id IS NULL;


-- ----------------------------------------------------------------------------
-- 四、回滚（默认注释，仅回滚本次"数据迁移"，不删表）
--   2.1~2.4 展开出来的码可以按码精确删除（下列清单）；
--   2.5 展开出来的码在表里与"正常分配"的码完全同值，无法按码区分，
--   若要回滚 2.5，请用**执行本脚本之前的表备份**（mysqldump 单表即可），不要用下面的 DELETE。
-- ----------------------------------------------------------------------------
-- DELETE FROM admin_permission WHERE permission_code IN (
--   'config:sms','config:cloud-storage','config:wechat-identify','config:wechat',
--   'config:move-notification','config:miniapp-auth','config:marketing-download',
--   'config:marketing-follow','config:marketing-share','config:domain',
--   'config:platform-domain','config:shop-popularity','config:shop-list-page-size',
--   'config:shop-link-default',
--   'move:one-click','move:fetch-config','move:auto-scan','move:api-token',
--   'order:review','order:complaint'
-- );
--
-- 若要连表一起删（会丢失全部权限配置，务必先备份）:
-- DROP TABLE IF EXISTS admin_permission;
-- ----------------------------------------------------------------------------
