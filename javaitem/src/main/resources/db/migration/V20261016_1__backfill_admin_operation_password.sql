-- 只为尚未设置操作码的历史管理员补默认值 111111，不覆盖已经设置的操作码。
-- 下方为 BCrypt strength=10 哈希，应用层仍使用 PasswordEncoder.matches 校验。
UPDATE admin_user
SET operation_password = '$2a$10$RZ9cWLYmlblatY1cpmpvcuYl6CrOQTcgXgO3pmdPFhd2wEjFP/c2O'
WHERE operation_password IS NULL OR TRIM(operation_password) = '';
