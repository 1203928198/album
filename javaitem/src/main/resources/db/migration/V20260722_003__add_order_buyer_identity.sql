-- 订单清关实名信息：身份证号只保存 AES-GCM 密文，密钥由服务端环境变量提供。
ALTER TABLE `order_info`
    ADD COLUMN `identity_required` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否需要买家实名信息：0-否，1-是' AFTER `receiver_info`,
    ADD COLUMN `buyer_real_name` VARCHAR(64) NULL COMMENT '买家清关实名姓名' AFTER `identity_required`,
    ADD COLUMN `buyer_id_card_ciphertext` VARCHAR(512) NULL COMMENT '买家身份证号（AES-GCM密文）' AFTER `buyer_real_name`;
