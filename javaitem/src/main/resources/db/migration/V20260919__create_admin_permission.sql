-- ============================================================================
-- 迁移版本: V20260919__create_admin_permission.sql
-- 目的: 为"后台子管理员权限分配"提供持久化存储表 admin_permission，
--       取代此前 AdminPermissionServiceImpl 里的 JVM 内存 Map。
--
-- 背景（修复甲方第 5 条「修复管理端管理员权限：正常分配子管理员权限」）:
--   1) 原实现 AdminPermissionServiceImpl 用 ConcurrentHashMap<Integer, Set<String>>
--      保存"adminId → 已分配权限编码集合"，全仓没有任何建表脚本/实体/Mapper，
--      生产库 ht_db 里也没有任何权限相关表（已用
--      information_schema 核对：like '%perm%' 命中 0 张）。
--      后果一：后端进程一重启，所有子管理员的权限分配全部丢失，界面回显又变回
--      "未配置（默认全部权限）"，等于权限分配根本不生效；
--      后果二：新建的子管理员一律回到"未配置=全通"，无法真正限制。
--   2) 因此本脚本新增 admin_permission 表（一行一个权限码），由
--      AdminPermissionServiceImpl 改写为数据库读写，实现重启不丢。
--
-- 表结构说明:
--   * admin_id + permission_code 唯一（uk_admin_code）：保证"先删后插"的幂等保存
--     不会产生重复行，也支持重复执行同一份授予清单。
--   * 不设外键：与 admin_user 的关联在应用层校验（删除管理员时一并清理其权限行由
--     服务层负责），避免给既有库引入外键约束带来的运维阻塞。
--   * 一行一个权限码（而不是一列逗号分隔字符串）：便于按权限码做条件查询与后续扩展，
--     并让 UNIQUE KEY 承担去重职责。
--   * 权限编码列长度 64 足够容纳当前 PermissionService 里的全部常量
--     （最长 'statistics:view' / 'payment:manage' 等均 < 32 字符）。
--
-- ★ 语义保留（关键，绝不能改）:
--   本脚本不插入任何初始数据，也不回填任何管理员的权限。
--   admin_permission 中"没有某管理员的任何行"= 该管理员从未被显式配置过权限，
--   服务层据此维持改动前的旧行为：**未显式配置 ⇒ 等同全部权限**。
--   这是为了兼容历史后台账号——生产库当前 admin_user 只有 1 个账号
--   （id=1, user_name=q63571037），若建表后把"无记录"当成"无权限"，
--   该账号会被立刻锁死在后台外。超管账号（user_name ∈ admin/root/administrator）
--   由代码硬编码恒通，与本表无关。
--   另注：interface 里"显式配置为空集合（界面上把勾选全部取消后保存）"表示
--   "该管理员无任何细分权限"，与"从未配置"是两种状态。表结构用一行保留编码
--   '__none__'（AdminPermissionService.NO_PERMISSION_SENTINEL）表达前者，
--   由服务层写入并在对外查询时过滤，业务侧不会看到该编码。
--
-- 执行方式: 本项目未集成 Flyway/Liquibase，db/migration 下的 SQL 需人工在目标库执行：
--         mysql -h<host> -P<port> -u<user> -p <db_name> < V20260919__create_admin_permission.sql
--   脚本可安全重复执行：CREATE TABLE IF NOT EXISTS 已存在时输出 warning 后跳过，
--   不会报 1050 Table exists，也不会改动任何已有表/列/数据（只增不删）。
--
-- 回滚语句在文件末尾（默认注释掉，不回滚数据）。
-- ============================================================================

-- ----------------------------------------------------------------------------
-- admin_permission：后台子管理员权限分配表（一行 = 授予某个管理员一个权限码）
--
--   id              自增主键
--   admin_id        管理员ID，对应 admin_user.id（int）
--   permission_code 权限编码，取值来自 PermissionService.PERM_* 常量；
--                   保留编码 '__none__' 表示"已显式配置但不授予任何权限"
--   create_time     首次授予时间
--   update_time     该行最后修改时间
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS admin_permission (
  id INT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  admin_id INT NOT NULL COMMENT '管理员ID，对应 admin_user.id',
  permission_code VARCHAR(64) NOT NULL COMMENT '权限编码（PermissionService 常量）；__none__ 表示已配置但不授予任何权限',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间',
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '记录最后修改时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_admin_code (admin_id, permission_code) COMMENT '同一管理员同一权限码只允许一行',
  KEY idx_admin_permission_admin (admin_id) COMMENT '按管理员查询其权限集合'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='后台子管理员权限分配表';

-- ----------------------------------------------------------------------------
-- 不插入任何初始数据：
--   admin_permission 无行 = "未显式配置" = 等同全部权限（兼容旧账号，见文件头说明）。
--   若在此处为现有管理员回填权限行，等于立即对这些账号做权限收紧，
--   会把现有后台账号锁死，故本脚本严格不写数据。
-- ----------------------------------------------------------------------------

-- ----------------------------------------------------------------------------
-- 可选校验（默认注释，需要时手工执行）：
--   -- 确认表已建好
--   SHOW CREATE TABLE admin_permission\G
--   -- 确认没有任何管理员被误配置（应为空结果）
--   SELECT * FROM admin_permission;
-- ----------------------------------------------------------------------------

-- ----------------------------------------------------------------------------
-- 回滚（默认注释掉，需要时手工执行；会删除已分配的全部权限配置，请先备份）：
--   DROP TABLE IF EXISTS admin_permission;
-- ----------------------------------------------------------------------------
