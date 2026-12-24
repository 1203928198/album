-- HT 全量数据库初始化脚本 (面向库: ht_db)
-- 数据库: MySQL 8+
-- 本脚本会创建数据库 ht_db、为本机 root 账号授权（如已有可忽略错误），并创建所有核心业务表与少量初始化数据。

-- 1) 创建数据库与授权
CREATE DATABASE IF NOT EXISTS `ht_db` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- 创建/修改本地 root 账号口令并授权（可选）
CREATE USER IF NOT EXISTS 'root'@'localhost' IDENTIFIED BY '123456';
ALTER USER 'root'@'localhost' IDENTIFIED BY '123456';
GRANT ALL PRIVILEGES ON `ht_db`.* TO 'root'@'localhost' WITH GRANT OPTION;
FLUSH PRIVILEGES;

USE `ht_db`;

-- 2) 用户/账号模块
CREATE TABLE IF NOT EXISTS `sys_user` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `username` varchar(50) NOT NULL COMMENT '用户名',
  `password` varchar(100) NOT NULL COMMENT '密码(加密)',
  `nickname` varchar(50) DEFAULT NULL COMMENT '昵称',
  `avatar_url` varchar(500) DEFAULT NULL COMMENT '头像URL',
  `email` varchar(100) DEFAULT NULL,
  `phone` varchar(20) DEFAULT NULL,
  `gender` tinyint DEFAULT 0 COMMENT '0未知1男2女',
  `country` varchar(50) DEFAULT NULL,`province` varchar(50) DEFAULT NULL,`city` varchar(50) DEFAULT NULL,
  `openid` varchar(100) DEFAULT NULL,`unionid` varchar(100) DEFAULT NULL,
  `status` tinyint DEFAULT 1 COMMENT '0禁用1启用',
  `is_vip` tinyint DEFAULT 0 COMMENT '是否VIP',
  `vip_expire_time` datetime DEFAULT NULL,
  `is_online` tinyint DEFAULT 0,
  `last_login_time` datetime DEFAULT NULL,`last_login_ip` varchar(50) DEFAULT NULL,
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,`update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted` tinyint DEFAULT 0,
  PRIMARY KEY (`id`), UNIQUE KEY `uk_username`(`username`), UNIQUE KEY `uk_openid`(`openid`), KEY `idx_phone`(`phone`), KEY `idx_status`(`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表';

CREATE TABLE IF NOT EXISTS `sys_user_address` (
  `id` bigint NOT NULL AUTO_INCREMENT,`user_id` bigint NOT NULL,`receiver_name` varchar(50) NOT NULL,`receiver_phone` varchar(20) NOT NULL,
  `province` varchar(50) NOT NULL,`city` varchar(50) NOT NULL,`district` varchar(50) NOT NULL,`detail_address` varchar(255) NOT NULL,
  `is_default` tinyint DEFAULT 0,`create_time` datetime DEFAULT CURRENT_TIMESTAMP,`update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`), KEY `idx_user_id`(`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户地址表';


-- 用户偏好表（视图切换 buy/sell 持久化）
CREATE TABLE IF NOT EXISTS `sys_user_pref` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL,
  `view_mode` varchar(10) NOT NULL DEFAULT 'buy' COMMENT 'buy/sell',
  `pref_json` text NULL COMMENT '扩展偏好(JSON): 默认排序/消息免打扰等',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`), UNIQUE KEY `uk_user_id`(`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户偏好';

-- 3) 店铺模块
CREATE TABLE IF NOT EXISTS `shop_info` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL,
  `shop_name` varchar(100) NOT NULL,
  `shop_logo` varchar(255) DEFAULT NULL,
  `shop_desc` text,
  `shop_link` varchar(100) DEFAULT NULL,
  `custom_domain` varchar(100) DEFAULT NULL,
  `shop_qr_code` varchar(255) DEFAULT NULL,
  `shop_status` tinyint DEFAULT 1,
  `is_verified` tinyint DEFAULT 0,
  `banner_json` json DEFAULT NULL,
  `theme` varchar(40) DEFAULT 'default',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_id`(`user_id`),
  UNIQUE KEY `uk_shop_link`(`shop_link`),
  UNIQUE KEY `uk_custom_domain`(`custom_domain`),
  KEY `idx_status`(`shop_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='店铺信息表';

-- 4) 商品模块
CREATE TABLE IF NOT EXISTS `product_category` (
  `id` bigint NOT NULL AUTO_INCREMENT,`parent_id` bigint DEFAULT 0,`category_name` varchar(50) NOT NULL,`category_icon` varchar(255) DEFAULT NULL,
  `sort_order` int DEFAULT 0,`status` tinyint DEFAULT 1,`create_time` datetime DEFAULT CURRENT_TIMESTAMP,`update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`), KEY `idx_parent_id`(`parent_id`), KEY `idx_status`(`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品分类表';

CREATE TABLE IF NOT EXISTS `product_info` (
  `id` bigint NOT NULL AUTO_INCREMENT,`user_id` bigint NOT NULL,`category_id` bigint NOT NULL,
  `product_name` varchar(200) NOT NULL,`product_desc` text,`product_images` text,`main_image` varchar(255) DEFAULT NULL,
  `price` decimal(10,2) NOT NULL,`original_price` decimal(10,2) DEFAULT NULL,`stock` int DEFAULT 0,
  `sales_count` int DEFAULT 0,`view_count` int DEFAULT 0,`like_count` int DEFAULT 0,
  `product_status` tinyint DEFAULT 1,`is_recommend` tinyint DEFAULT 0,`is_hot` tinyint DEFAULT 0,
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,`update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,`deleted` tinyint DEFAULT 0,
  PRIMARY KEY (`id`), KEY `idx_user_id`(`user_id`), KEY `idx_category_id`(`category_id`), KEY `idx_status`(`product_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品表';

CREATE TABLE IF NOT EXISTS `product_spec` (
  `id` bigint NOT NULL AUTO_INCREMENT,`product_id` bigint NOT NULL,`spec_name` varchar(50) NOT NULL,`spec_value` varchar(100) NOT NULL,
  `price_adjustment` decimal(10,2) DEFAULT 0.00,`stock` int DEFAULT 0,`create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`), KEY `idx_product_id`(`product_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品规格表';

-- 5) 社交/动态
CREATE TABLE IF NOT EXISTS `user_friend` (
  `id` bigint NOT NULL AUTO_INCREMENT,`user_id` bigint NOT NULL,`friend_id` bigint NOT NULL,`friend_type` tinyint DEFAULT 1,`create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`), UNIQUE KEY `uk_user_friend`(`user_id`,`friend_id`), KEY `idx_user_id`(`user_id`), KEY `idx_friend_id`(`friend_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='好友关系表';

CREATE TABLE IF NOT EXISTS `user_dynamic` (
  `id` bigint NOT NULL AUTO_INCREMENT,`user_id` bigint NOT NULL,`dynamic_type` tinyint DEFAULT 1,`content` text,`images` text,`product_id` bigint DEFAULT NULL,
  `like_count` int DEFAULT 0,`comment_count` int DEFAULT 0,`share_count` int DEFAULT 0,`create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`), KEY `idx_user_id`(`user_id`), KEY `idx_type`(`dynamic_type`), KEY `idx_ctime`(`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='动态表';

CREATE TABLE IF NOT EXISTS `dynamic_like` (
  `id` bigint NOT NULL AUTO_INCREMENT,`dynamic_id` bigint NOT NULL,`user_id` bigint NOT NULL,`create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`), UNIQUE KEY `uk_dynamic_user`(`dynamic_id`,`user_id`), KEY `idx_dynamic_id`(`dynamic_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='动态点赞表';

CREATE TABLE IF NOT EXISTS `dynamic_comment` (
  `id` bigint NOT NULL AUTO_INCREMENT,`dynamic_id` bigint NOT NULL,`user_id` bigint NOT NULL,`parent_id` bigint DEFAULT 0,`content` text NOT NULL,`create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`), KEY `idx_dynamic_id`(`dynamic_id`), KEY `idx_parent_id`(`parent_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='动态评论表';

-- 6) 订单/购物车
CREATE TABLE IF NOT EXISTS `order_info` (
  `id` bigint NOT NULL AUTO_INCREMENT,`order_no` varchar(50) NOT NULL,`user_id` bigint NOT NULL,`seller_id` bigint NOT NULL,
  `product_id` bigint NOT NULL,`product_name` varchar(200) NOT NULL,`product_image` varchar(255) DEFAULT NULL,`product_spec` varchar(100) DEFAULT NULL,
  `quantity` int NOT NULL,`unit_price` decimal(10,2) NOT NULL,`total_amount` decimal(10,2) NOT NULL,
  `order_status` tinyint DEFAULT 0,`pay_time` datetime DEFAULT NULL,`ship_time` datetime DEFAULT NULL,`receive_time` datetime DEFAULT NULL,
  `cancel_time` datetime DEFAULT NULL,`cancel_reason` varchar(255) DEFAULT NULL,
  `address_id` bigint DEFAULT NULL,`receiver_info` text,`remark` varchar(255) DEFAULT NULL,
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,`update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`), UNIQUE KEY `uk_order_no`(`order_no`), KEY `idx_user_id`(`user_id`), KEY `idx_seller_id`(`seller_id`), KEY `idx_status`(`order_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='订单表';

CREATE TABLE IF NOT EXISTS `shopping_cart` (
  `id` bigint NOT NULL AUTO_INCREMENT,`user_id` bigint NOT NULL,`product_id` bigint NOT NULL,`product_spec` varchar(100) DEFAULT NULL,
  `quantity` int NOT NULL,`selected` tinyint DEFAULT 1,`create_time` datetime DEFAULT CURRENT_TIMESTAMP,`update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`), UNIQUE KEY `uk_user_product_spec`(`user_id`,`product_id`,`product_spec`), KEY `idx_user_id`(`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='购物车表';

-- 7) 财务/钱包
CREATE TABLE IF NOT EXISTS `user_wallet` (
  `id` bigint NOT NULL AUTO_INCREMENT,`user_id` bigint NOT NULL,`balance` decimal(12,2) DEFAULT 0.00,`frozen_amount` decimal(12,2) DEFAULT 0.00,
  `total_income` decimal(12,2) DEFAULT 0.00,`total_expense` decimal(12,2) DEFAULT 0.00,
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,`update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`), UNIQUE KEY `uk_user_id`(`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户钱包';

CREATE TABLE IF NOT EXISTS `user_bank_card` (
  `id` bigint NOT NULL AUTO_INCREMENT,`user_id` bigint NOT NULL,`card_number` varchar(20) NOT NULL,`card_holder` varchar(50) NOT NULL,
  `bank_name` varchar(100) NOT NULL,`card_type` tinyint DEFAULT 1,`is_default` tinyint DEFAULT 0,`status` tinyint DEFAULT 1,
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,`update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`), KEY `idx_user_id`(`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户银行卡';

CREATE TABLE IF NOT EXISTS `transaction_record` (
  `id` bigint NOT NULL AUTO_INCREMENT,`user_id` bigint NOT NULL,`transaction_no` varchar(50) NOT NULL,
  `transaction_type` tinyint NOT NULL COMMENT '1充值2提现3收入4支出5退款',
  `amount` decimal(12,2) NOT NULL,`balance` decimal(12,2) NOT NULL,`description` varchar(255) DEFAULT NULL,
  `business_type` tinyint DEFAULT NULL,`related_id` bigint DEFAULT NULL,`status` tinyint DEFAULT 1,
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,`update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`), UNIQUE KEY `uk_transaction_no`(`transaction_no`), KEY `idx_user_id`(`user_id`), KEY `idx_type`(`transaction_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='交易记录';

-- 8) 卡密/会员
CREATE TABLE IF NOT EXISTS `card_package` (
  `id` bigint NOT NULL AUTO_INCREMENT,`package_name` varchar(100) NOT NULL,`package_desc` text,`price` decimal(10,2) NOT NULL,
  `duration_days` int NOT NULL,`benefits` text,`status` tinyint DEFAULT 1,
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,`update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`), KEY `idx_status`(`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='卡密套餐';

CREATE TABLE IF NOT EXISTS `user_card` (
  `id` bigint NOT NULL AUTO_INCREMENT,`user_id` bigint NOT NULL,`package_id` bigint NOT NULL,`card_no` varchar(50) NOT NULL,`card_password` varchar(50) NOT NULL,
  `start_time` datetime DEFAULT NULL,`end_time` datetime DEFAULT NULL,`status` tinyint DEFAULT 0,
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,`update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`), UNIQUE KEY `uk_card_no`(`card_no`), KEY `idx_user_id`(`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户卡密';

-- 9) 消息/聊天/信箱
CREATE TABLE IF NOT EXISTS `message_info` (
  `id` bigint NOT NULL AUTO_INCREMENT,`user_id` bigint NOT NULL,`sender_id` bigint DEFAULT 0,
  `message_type` tinyint NOT NULL COMMENT '1系统2订单3聊天4公告',`title` varchar(100) DEFAULT NULL,`content` text NOT NULL,
  `is_read` tinyint DEFAULT 0,`create_time` datetime DEFAULT CURRENT_TIMESTAMP,`read_time` datetime DEFAULT NULL,
  PRIMARY KEY (`id`), KEY `idx_user_id`(`user_id`), KEY `idx_type`(`message_type`), KEY `idx_is_read`(`is_read`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='消息';

CREATE TABLE IF NOT EXISTS `chat_session` (
  `id` bigint NOT NULL AUTO_INCREMENT,`session_id` varchar(64) NOT NULL,`user_a` bigint NOT NULL,`user_b` bigint NOT NULL,
  `last_msg_id` bigint DEFAULT NULL,`last_msg_time` datetime DEFAULT NULL,`unread_a` int DEFAULT 0,`unread_b` int DEFAULT 0,
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,`update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`), UNIQUE KEY `uk_session_id`(`session_id`), UNIQUE KEY `uk_pair`(`user_a`,`user_b`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='会话表(单聊)';

CREATE TABLE IF NOT EXISTS `chat_message` (
  `id` bigint NOT NULL AUTO_INCREMENT,`session_id` varchar(64) DEFAULT NULL,`from_user_id` bigint NOT NULL,`to_user_id` bigint NOT NULL,
  `client_msg_id` varchar(64) DEFAULT NULL,`server_msg_id` varchar(64) DEFAULT NULL,
  `message_type` tinyint DEFAULT 1 COMMENT '1文字2图片3视频4语音',`content` text NOT NULL,`media_url` varchar(255) DEFAULT NULL,`duration` int DEFAULT NULL,
  `is_read` tinyint DEFAULT 0,`create_time` datetime DEFAULT CURRENT_TIMESTAMP,`read_time` datetime DEFAULT NULL,
  PRIMARY KEY (`id`), KEY `idx_from`(`from_user_id`), KEY `idx_to`(`to_user_id`), KEY `idx_ctime`(`create_time`), KEY `idx_session`(`session_id`), UNIQUE KEY `uk_client_dup`(`from_user_id`,`client_msg_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='聊天消息表';

CREATE TABLE IF NOT EXISTS `inbox_item` (
  `id` bigint NOT NULL AUTO_INCREMENT,`user_id` bigint NOT NULL,`biz_type` tinyint NOT NULL COMMENT '1系统2订单3动态4私信',`biz_id` bigint DEFAULT NULL,
  `title` varchar(100) DEFAULT NULL,`content` text,`is_read` tinyint DEFAULT 0,`create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`), KEY `idx_user`(`user_id`), KEY `idx_biz`(`biz_type`,`biz_id`), KEY `idx_read`(`is_read`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='信箱聚合';

-- 10) 商家进件/商户配置
CREATE TABLE IF NOT EXISTS `merchant_onboard` (
  `id` bigint NOT NULL AUTO_INCREMENT,`apply_no` varchar(50) NOT NULL,`user_id` bigint NOT NULL,
  `merchant_type` varchar(20) NOT NULL,`merchant_name` varchar(200) NOT NULL,`short_name` varchar(100) DEFAULT NULL,
  `mcc` varchar(10) NOT NULL,`province` varchar(50) DEFAULT NULL,`city` varchar(50) DEFAULT NULL,`district` varchar(50) DEFAULT NULL,`address` varchar(255) DEFAULT NULL,
  `status` varchar(40) NOT NULL DEFAULT 'SUBMITTED',`channel_mask` int DEFAULT 0,
  `reject_reason` varchar(255) DEFAULT NULL,`create_time` datetime DEFAULT CURRENT_TIMESTAMP,`update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`), UNIQUE KEY `uk_apply_no`(`apply_no`), KEY `idx_user_id`(`user_id`), KEY `idx_status`(`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='进件主表';

CREATE TABLE IF NOT EXISTS `merchant_onboard_detail` (
  `id` bigint NOT NULL AUTO_INCREMENT,`apply_no` varchar(50) NOT NULL,`version` int NOT NULL DEFAULT 1,`payload_json` longtext,
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`), KEY `idx_apply_no`(`apply_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='进件明细(JSON存档)';

CREATE TABLE IF NOT EXISTS `merchant_account` (
  `id` bigint NOT NULL AUTO_INCREMENT,`user_id` bigint NOT NULL,`channel` varchar(40) NOT NULL,`merchant_no` varchar(64) NOT NULL,
  `rate_plan` varchar(40) DEFAULT NULL,`status` tinyint DEFAULT 1,`config_json` text,`create_time` datetime DEFAULT CURRENT_TIMESTAMP,`update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`), UNIQUE KEY `uk_channel_mch`(`channel`,`merchant_no`), KEY `idx_user_channel`(`user_id`,`channel`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='渠道商户配置';

CREATE TABLE IF NOT EXISTS `merchant_attachment` (
  `id` bigint NOT NULL AUTO_INCREMENT,`apply_no` varchar(50) NOT NULL,`type` varchar(50) NOT NULL,`uri` varchar(500) NOT NULL,`hash` varchar(128) DEFAULT NULL,
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP, PRIMARY KEY (`id`), KEY `idx_apply_type`(`apply_no`,`type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='进件附件';

-- 11) 系统配置
CREATE TABLE IF NOT EXISTS `system_config` (
  `id` bigint NOT NULL AUTO_INCREMENT,`config_key` varchar(100) NOT NULL,`config_value` text,`config_desc` varchar(255) DEFAULT NULL,
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,`update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`), UNIQUE KEY `uk_config_key`(`config_key`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='系统配置';

-- 12) 初始数据
INSERT INTO `sys_user` (`username`,`password`,`nickname`,`email`,`status`,`is_vip`) VALUES
('admin','$2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iAt6Z5EHsM8lE9lBOsl7iKTVEFDi','系统管理员','admin@example.com',1,1)
ON DUPLICATE KEY UPDATE `nickname`='系统管理员';
INSERT INTO `sys_user` (`username`,`password`,`nickname`,`email`,`status`,`is_vip`) VALUES
('test','$2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iAt6Z5EHsM8lE9lBOsl7iKTVEFDi','测试用户','test@example.com',1,0)
ON DUPLICATE KEY UPDATE `nickname`='测试用户';

INSERT INTO `product_category` (`parent_id`,`category_name`,`sort_order`) VALUES
(0,'数码电子',1),(0,'服装鞋帽',2),(0,'家居用品',3),(0,'美妆护肤',4),(0,'食品饮料',5)
ON DUPLICATE KEY UPDATE `category_name`=VALUES(`category_name`);

INSERT INTO `system_config` (`config_key`,`config_value`,`config_desc`) VALUES
('site_name','HT-Platform','网站名称')
ON DUPLICATE KEY UPDATE `config_value`='HT-Platform';

-- 导入完成

