-- 管理员操作码：新建管理员时由应用层强制填写，并以 BCrypt 哈希保存。
-- 历史管理员暂留空字符串，避免迁移时为旧账号伪造操作码；后续可通过短信重置流程补齐。
ALTER TABLE admin_user
    ADD COLUMN operation_password VARCHAR(100) NOT NULL DEFAULT '' COMMENT '管理员操作码 BCrypt 哈希' AFTER password;
