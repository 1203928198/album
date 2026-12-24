-- 聊天模块数据库表结构升级脚本 V2
-- 适配现有ChatMessage和ChatSession实体

USE ht_db;

-- 创建会话表
CREATE TABLE IF NOT EXISTS `chat_session` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `session_id` varchar(100) NOT NULL COMMENT '会话ID（S{小UserID}_{大UserID}）',
  `user_a` bigint(20) NOT NULL COMMENT '用户A（较小的用户ID）',
  `user_b` bigint(20) NOT NULL COMMENT '用户B（较大的用户ID）',
  `last_msg_id` bigint(20) DEFAULT NULL COMMENT '最后一条消息ID',
  `last_msg_time` datetime DEFAULT NULL COMMENT '最后消息时间',
  `unread_a` int(11) DEFAULT '0' COMMENT '用户A未读数',
  `unread_b` int(11) DEFAULT '0' COMMENT '用户B未读数',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_session_id` (`session_id`),
  KEY `idx_user_a` (`user_a`),
  KEY `idx_user_b` (`user_b`),
  KEY `idx_last_msg_time` (`last_msg_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='聊天会话表';

-- 更新聊天消息表结构（适配现有ChatMessage实体）
DROP TABLE IF EXISTS `chat_message`;
CREATE TABLE `chat_message` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `session_id` varchar(100) NOT NULL COMMENT '会话ID',
  `from_user_id` bigint(20) NOT NULL COMMENT '发送用户ID',
  `to_user_id` bigint(20) NOT NULL COMMENT '接收用户ID',
  `client_msg_id` varchar(100) DEFAULT NULL COMMENT '客户端消息ID（用于幂等去重）',
  `server_msg_id` varchar(100) NOT NULL COMMENT '服务端消息ID',
  `message_type` int(11) DEFAULT '1' COMMENT '消息类型：1-文字，2-图片，3-视频，4-语音',
  `content` text COMMENT '消息内容',
  `media_url` varchar(500) DEFAULT NULL COMMENT '媒体文件URL',
  `duration` int(11) DEFAULT NULL COMMENT '语音/视频时长（秒）',
  `is_read` int(11) DEFAULT '0' COMMENT '是否已读：0-未读，1-已读',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `read_time` datetime DEFAULT NULL COMMENT '阅读时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_server_msg_id` (`server_msg_id`),
  KEY `idx_session_id` (`session_id`),
  KEY `idx_from_user_id` (`from_user_id`),
  KEY `idx_to_user_id` (`to_user_id`),
  KEY `idx_client_msg_id` (`client_msg_id`),
  KEY `idx_create_time` (`create_time`),
  KEY `idx_is_read` (`is_read`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='聊天消息表';

-- 创建信箱表（用于系统通知、订单消息等）
CREATE TABLE IF NOT EXISTS `inbox_item` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint(20) NOT NULL COMMENT '接收用户ID',
  `sender_id` bigint(20) DEFAULT NULL COMMENT '发送用户ID，NULL表示系统消息',
  `item_type` int(11) NOT NULL COMMENT '消息类型：1-系统通知，2-订单消息，3-聊天消息，4-官方公告',
  `title` varchar(200) DEFAULT NULL COMMENT '消息标题',
  `content` text NOT NULL COMMENT '消息内容',
  `extra_data` text COMMENT '扩展数据（JSON格式）',
  `related_id` bigint(20) DEFAULT NULL COMMENT '关联ID（订单ID、聊天消息ID等）',
  `is_read` int(11) DEFAULT '0' COMMENT '是否已读：0-未读，1-已读',
  `priority` int(11) DEFAULT '1' COMMENT '优先级：1-普通，2-重要，3-紧急',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `read_time` datetime DEFAULT NULL COMMENT '阅读时间',
  `expire_time` datetime DEFAULT NULL COMMENT '过期时间',
  PRIMARY KEY (`id`),
  KEY `idx_user_id` (`user_id`),
  KEY `idx_item_type` (`item_type`),
  KEY `idx_is_read` (`is_read`),
  KEY `idx_priority` (`priority`),
  KEY `idx_create_time` (`create_time`),
  KEY `idx_related_id` (`related_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='信箱消息表';

-- 创建在线状态表（用于WebSocket连接管理）
CREATE TABLE IF NOT EXISTS `user_online_status` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint(20) NOT NULL COMMENT '用户ID',
  `session_key` varchar(100) NOT NULL COMMENT 'WebSocket会话标识',
  `online_status` int(11) DEFAULT '1' COMMENT '在线状态：0-离线，1-在线，2-忙碌，3-隐身',
  `last_active_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '最后活跃时间',
  `client_info` varchar(500) DEFAULT NULL COMMENT '客户端信息（IP、设备等）',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_session` (`user_id`, `session_key`),
  KEY `idx_user_id` (`user_id`),
  KEY `idx_online_status` (`online_status`),
  KEY `idx_last_active_time` (`last_active_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户在线状态表';

-- 插入测试数据
INSERT INTO `chat_session` (`session_id`, `user_a`, `user_b`, `unread_a`, `unread_b`) VALUES
('S1_2', 1, 2, 0, 0);

INSERT INTO `chat_message` (`session_id`, `from_user_id`, `to_user_id`, `client_msg_id`, `server_msg_id`, `message_type`, `content`, `is_read`) VALUES
('S1_2', 1, 2, 'c-001', 'MSG001', 1, '你好！', 0),
('S1_2', 2, 1, 'c-002', 'MSG002', 1, '你好，有什么可以帮助你的吗？', 0);

INSERT INTO `inbox_item` (`user_id`, `item_type`, `title`, `content`, `is_read`) VALUES
(1, 1, '欢迎使用聊天功能', '感谢您注册我们的平台，现在您可以与其他用户进行实时聊天了！', 0),
(2, 1, '系统通知', '您的账户已通过认证', 0);