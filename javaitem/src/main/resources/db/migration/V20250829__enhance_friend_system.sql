-- 好友关系系统数据库迁移脚本
-- 版本: V20250829__enhance_friend_system.sql

USE ht_db;

-- ==================== 删除旧的好友关系表 ====================
DROP TABLE IF EXISTS `user_friend`;

-- ==================== 创建新的用户关注关系表 ====================
CREATE TABLE `user_follow` (
    `id` BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键ID',
    `follower_id` BIGINT NOT NULL COMMENT '关注者用户ID',
    `followee_id` BIGINT NOT NULL COMMENT '被关注者用户ID',
    `status` TINYINT NOT NULL DEFAULT 1 COMMENT '关注状态: 1-正常关注, 0-已取消',
    `follow_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '关注时间',
    `unfollow_time` DATETIME NULL COMMENT '取消关注时间',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    
    -- 索引设计
    UNIQUE KEY `uk_follower_followee` (`follower_id`, `followee_id`) COMMENT '防止重复关注',
    INDEX `idx_follower_id_status` (`follower_id`, `status`) COMMENT '查询我关注的用户',
    INDEX `idx_followee_id_status` (`followee_id`, `status`) COMMENT '查询关注我的用户',
    INDEX `idx_follow_time` (`follow_time`) COMMENT '按关注时间排序'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户关注关系表';

-- ==================== 创建用户统计表 ====================
CREATE TABLE `user_stats` (
    `id` BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键ID',
    `user_id` BIGINT NOT NULL UNIQUE COMMENT '用户ID',
    `follow_count` INT NOT NULL DEFAULT 0 COMMENT '关注数量',
    `fans_count` INT NOT NULL DEFAULT 0 COMMENT '粉丝数量',
    `mutual_follow_count` INT NOT NULL DEFAULT 0 COMMENT '相互关注数量',
    `today_follow_count` INT NOT NULL DEFAULT 0 COMMENT '今日关注数量',
    `last_follow_time` DATETIME NULL COMMENT '最后关注时间',
    `dynamic_count` INT NOT NULL DEFAULT 0 COMMENT '动态数量',
    `like_received_count` INT NOT NULL DEFAULT 0 COMMENT '获赞总数',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    
    INDEX `idx_user_id` (`user_id`),
    INDEX `idx_follow_count` (`follow_count`),
    INDEX `idx_fans_count` (`fans_count`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户统计信息表';

-- ==================== 为现有用户创建统计记录 ====================
INSERT INTO `user_stats` (`user_id`) 
SELECT `id` FROM `sys_user` WHERE `deleted` = 0;

-- ==================== 增强 sys_user 表 ====================
-- 添加社交相关字段
ALTER TABLE `sys_user` 
ADD COLUMN `view_mode` TINYINT DEFAULT 1 COMMENT '视图模式: 1-买家模式, 2-卖家模式' AFTER `is_online`,
ADD COLUMN `privacy_settings` JSON NULL COMMENT '隐私设置: 关注列表可见性等' AFTER `view_mode`,
ADD COLUMN `social_tags` JSON NULL COMMENT '社交标签: 兴趣、标签等' AFTER `privacy_settings`;

-- ==================== 增强动态表 ====================
-- 为动态表添加更多字段
ALTER TABLE `user_dynamic` 
ADD COLUMN `visibility` TINYINT DEFAULT 1 COMMENT '可见性: 1-公开, 2-仅好友, 3-私密' AFTER `dynamic_type`,
ADD COLUMN `location` VARCHAR(100) NULL COMMENT '地理位置' AFTER `images`,
ADD COLUMN `tags` JSON NULL COMMENT '动态标签' AFTER `location`,
ADD COLUMN `is_pinned` TINYINT DEFAULT 0 COMMENT '是否置顶: 0-否, 1-是' AFTER `tags`,
ADD COLUMN `deleted` TINYINT DEFAULT 0 COMMENT '逻辑删除: 0-正常, 1-已删除' AFTER `is_pinned`;

-- 添加索引
ALTER TABLE `user_dynamic` 
ADD INDEX `idx_visibility` (`visibility`),
ADD INDEX `idx_is_pinned_create_time` (`is_pinned`, `create_time`);

-- ==================== 创建好友推荐表 ====================
CREATE TABLE `friend_recommendation` (
    `id` BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键ID',
    `user_id` BIGINT NOT NULL COMMENT '用户ID',
    `recommended_user_id` BIGINT NOT NULL COMMENT '推荐的用户ID',
    `recommendation_type` TINYINT NOT NULL DEFAULT 1 COMMENT '推荐类型: 1-共同好友, 2-兴趣相似, 3-地理位置, 4-购买行为',
    `score` DECIMAL(5,3) NOT NULL DEFAULT 0.000 COMMENT '推荐分数',
    `reason` VARCHAR(200) NULL COMMENT '推荐理由',
    `mutual_friends_count` INT DEFAULT 0 COMMENT '共同好友数量',
    `status` TINYINT DEFAULT 1 COMMENT '状态: 1-有效, 0-无效',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    
    UNIQUE KEY `uk_user_recommended` (`user_id`, `recommended_user_id`),
    INDEX `idx_user_id_score` (`user_id`, `score` DESC),
    INDEX `idx_status_create_time` (`status`, `create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='好友推荐表';

-- ==================== 创建用户行为日志表 ====================
CREATE TABLE `user_behavior_log` (
    `id` BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键ID',
    `user_id` BIGINT NOT NULL COMMENT '用户ID',
    `behavior_type` TINYINT NOT NULL COMMENT '行为类型: 1-关注, 2-取消关注, 3-查看资料, 4-进入聊天',
    `target_user_id` BIGINT NULL COMMENT '目标用户ID',
    `target_type` TINYINT NULL COMMENT '目标类型: 1-用户, 2-商品, 3-动态',
    `target_id` BIGINT NULL COMMENT '目标ID',
    `extra_data` JSON NULL COMMENT '额外数据',
    `ip_address` VARCHAR(50) NULL COMMENT 'IP地址',
    `user_agent` VARCHAR(500) NULL COMMENT '用户代理',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    
    INDEX `idx_user_id_create_time` (`user_id`, `create_time`),
    INDEX `idx_behavior_type` (`behavior_type`),
    INDEX `idx_target_user_id` (`target_user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户行为日志表';

-- ==================== 创建触发器维护统计数据 ====================

-- 关注时更新统计数据的触发器
DELIMITER $$

CREATE TRIGGER `tr_follow_insert` 
AFTER INSERT ON `user_follow` 
FOR EACH ROW
BEGIN
    IF NEW.status = 1 THEN
        -- 更新关注者的关注数
        UPDATE `user_stats` 
        SET `follow_count` = `follow_count` + 1,
            `today_follow_count` = `today_follow_count` + 1,
            `last_follow_time` = NEW.follow_time
        WHERE `user_id` = NEW.follower_id;
        
        -- 更新被关注者的粉丝数
        UPDATE `user_stats` 
        SET `fans_count` = `fans_count` + 1
        WHERE `user_id` = NEW.followee_id;
        
        -- 检查是否形成相互关注
        IF EXISTS (
            SELECT 1 FROM `user_follow` 
            WHERE `follower_id` = NEW.followee_id 
            AND `followee_id` = NEW.follower_id 
            AND `status` = 1
        ) THEN
            -- 更新相互关注数
            UPDATE `user_stats` 
            SET `mutual_follow_count` = `mutual_follow_count` + 1
            WHERE `user_id` IN (NEW.follower_id, NEW.followee_id);
        END IF;
    END IF;
END$$

-- 取消关注时更新统计数据的触发器
CREATE TRIGGER `tr_follow_update` 
AFTER UPDATE ON `user_follow` 
FOR EACH ROW
BEGIN
    IF OLD.status = 1 AND NEW.status = 0 THEN
        -- 更新关注者的关注数
        UPDATE `user_stats` 
        SET `follow_count` = GREATEST(`follow_count` - 1, 0)
        WHERE `user_id` = NEW.follower_id;
        
        -- 更新被关注者的粉丝数
        UPDATE `user_stats` 
        SET `fans_count` = GREATEST(`fans_count` - 1, 0)
        WHERE `user_id` = NEW.followee_id;
        
        -- 检查是否破坏相互关注关系
        IF EXISTS (
            SELECT 1 FROM `user_follow` 
            WHERE `follower_id` = NEW.followee_id 
            AND `followee_id` = NEW.follower_id 
            AND `status` = 1
        ) THEN
            -- 更新相互关注数
            UPDATE `user_stats` 
            SET `mutual_follow_count` = GREATEST(`mutual_follow_count` - 1, 0)
            WHERE `user_id` IN (NEW.follower_id, NEW.followee_id);
        END IF;
    END IF;
END$$

DELIMITER ;

-- ==================== 添加错误码到 ErrorCode 枚举所需的常量 ====================
-- 注意：这些错误码需要在 Java 代码的 ErrorCode 枚举中添加

-- 好友关系相关错误码 (10001-10099)
-- FRIEND_ALREADY_FOLLOWED(10001, "已关注该用户")
-- FRIEND_NOT_FOLLOWED(10002, "未关注该用户") 
-- FRIEND_CANNOT_FOLLOW_SELF(10003, "不能关注自己")
-- FRIEND_FOLLOW_LIMIT_EXCEEDED(10004, "关注数量已达上限")
-- FRIEND_DAILY_LIMIT_EXCEEDED(10005, "今日关注次数已达上限")
-- FRIEND_USER_NOT_FOUND(10006, "用户不存在")
-- FRIEND_PERMISSION_DENIED(10007, "权限不足")

-- ==================== 创建示例数据 ====================

-- 创建一些测试用户的统计数据（如果sys_user表中有数据的话）
-- 这里暂时注释掉，实际使用时可以根据需要打开

/*
-- 为测试用户添加一些关注关系
INSERT INTO `user_follow` (`follower_id`, `followee_id`) VALUES 
(1, 2), (1, 3), (2, 1), (2, 3), (3, 1);

-- 添加一些推荐数据
INSERT INTO `friend_recommendation` (`user_id`, `recommended_user_id`, `recommendation_type`, `score`, `reason`) VALUES
(1, 4, 2, 0.85, '兴趣相似'),
(1, 5, 1, 0.92, '有2个共同好友'),
(2, 4, 3, 0.75, '地理位置相近');
*/
