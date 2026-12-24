-- 增量脚本：视图切换与店铺装修字段
USE `ht_db`;

-- 1) 用户偏好（视图切换）
CREATE TABLE IF NOT EXISTS `sys_user_pref` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL,
  `view_mode` varchar(10) NOT NULL DEFAULT 'buy' COMMENT 'buy/sell',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`), UNIQUE KEY `uk_user_id`(`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户偏好';

-- 2) 店铺装修字段（若已存在则忽略）
ALTER TABLE `shop_info`
  ADD COLUMN `banner_json` JSON NULL,
  ADD COLUMN `theme` varchar(40) DEFAULT 'default';

-- 3) 偏好扩展字段
ALTER TABLE `sys_user_pref`
  ADD COLUMN IF NOT EXISTS `pref_json` text NULL COMMENT '扩展偏好(JSON): 默认排序/消息免打扰等';



-- 4) 店铺推荐商品关系表
CREATE TABLE IF NOT EXISTS `shop_recommend_product` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL,
  `product_id` bigint NOT NULL,
  `sort` int DEFAULT 0,
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_user` (`user_id`),
  KEY `idx_product` (`product_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='店铺推荐商品关系';

