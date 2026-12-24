-- 营销配置表及历史记录表初始化脚本
-- 创建时间: 2026-06-08

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- ----------------------------
-- Table structure for marketing_config
-- ----------------------------
CREATE TABLE IF NOT EXISTS `marketing_config` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT,
  `config_type` varchar(50) NOT NULL COMMENT '配置类型: CLIENT_DOWNLOAD, WECHAT_FOLLOW',
  `config_content` text NOT NULL COMMENT 'JSON格式内容',
  `is_enabled` tinyint(1) NOT NULL DEFAULT '1' COMMENT '0.禁用 1.启用',
  `version` int(11) NOT NULL DEFAULT '1' COMMENT '版本号',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `idx_config_type` (`config_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='营销配置表';

-- ----------------------------
-- Table structure for marketing_config_history
-- ----------------------------
CREATE TABLE IF NOT EXISTS `marketing_config_history` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT,
  `config_id` bigint(20) NOT NULL,
  `config_type` varchar(50) NOT NULL,
  `config_content` text NOT NULL,
  `version` int(11) NOT NULL,
  `remark` varchar(255) DEFAULT NULL,
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_config_id` (`config_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='配置历史表';

SET FOREIGN_KEY_CHECKS = 1;
