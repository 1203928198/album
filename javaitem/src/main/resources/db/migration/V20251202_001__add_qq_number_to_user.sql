-- 为sys_user表添加qq_number字段
ALTER TABLE sys_user
ADD COLUMN qq_number VARCHAR(50) DEFAULT NULL COMMENT 'QQ号' AFTER wx_number;
