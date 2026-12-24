-- 动态首页系统数据库迁移脚本
-- 创建时间: 2025-08-29
-- 版本: V20250829__create_feed_system.sql

-- 1. 用户动态主表
CREATE TABLE `user_feed` (
    `id` BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '动态ID',
    `user_id` BIGINT NOT NULL COMMENT '发布动态的用户ID',
    `feed_type` TINYINT NOT NULL COMMENT '动态类型：1-商品上架, 2-商品购买, 3-关注用户, 4-店铺更新, 5-系统推荐',
    `content_type` TINYINT NOT NULL COMMENT '内容类型：1-商品, 2-用户, 3-店铺, 4-订单',
    `content_id` BIGINT NOT NULL COMMENT '关联内容ID（商品ID/用户ID/店铺ID/订单ID）',
    `title` VARCHAR(200) NOT NULL COMMENT '动态标题',
    `content` TEXT COMMENT '动态详细内容',
    `images` JSON COMMENT '动态图片列表',
    `extra_data` JSON COMMENT '扩展数据（价格、数量等）',
    `privacy_level` TINYINT DEFAULT 1 COMMENT '隐私级别：1-公开, 2-好友可见, 3-私密',
    `like_count` INT DEFAULT 0 COMMENT '点赞数',
    `comment_count` INT DEFAULT 0 COMMENT '评论数',
    `share_count` INT DEFAULT 0 COMMENT '分享数',
    `view_count` INT DEFAULT 0 COMMENT '查看数',
    `is_hot` TINYINT DEFAULT 0 COMMENT '是否热门：0-否, 1-是',
    `hot_score` DECIMAL(10,2) DEFAULT 0 COMMENT '热门分数',
    `status` TINYINT DEFAULT 1 COMMENT '状态：1-正常, 0-已删除',
    `create_time` DATETIME NOT NULL COMMENT '创建时间',
    `update_time` DATETIME NOT NULL COMMENT '更新时间',
    
    INDEX `idx_user_id_time` (`user_id`, `create_time` DESC),
    INDEX `idx_feed_type_time` (`feed_type`, `create_time` DESC), 
    INDEX `idx_hot_score` (`is_hot`, `hot_score` DESC, `create_time` DESC),
    INDEX `idx_content` (`content_type`, `content_id`),
    INDEX `idx_status_time` (`status`, `create_time` DESC)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户动态表';

-- 2. 动态时间线表
CREATE TABLE `user_timeline` (
    `id` BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '时间线ID',
    `user_id` BIGINT NOT NULL COMMENT '用户ID',
    `feed_id` BIGINT NOT NULL COMMENT '动态ID',
    `feed_user_id` BIGINT NOT NULL COMMENT '动态发布者ID',
    `feed_type` TINYINT NOT NULL COMMENT '动态类型',
    `timeline_type` TINYINT NOT NULL COMMENT '时间线类型：1-关注动态, 2-推荐动态, 3-热门动态',
    `score` DECIMAL(10,2) DEFAULT 0 COMMENT '推荐分数',
    `is_read` TINYINT DEFAULT 0 COMMENT '是否已读：0-未读, 1-已读',
    `create_time` DATETIME NOT NULL COMMENT '创建时间',
    
    UNIQUE KEY `uk_user_feed` (`user_id`, `feed_id`),
    INDEX `idx_user_timeline_type` (`user_id`, `timeline_type`, `create_time` DESC),
    INDEX `idx_user_score` (`user_id`, `score` DESC, `create_time` DESC),
    INDEX `idx_feed_id` (`feed_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户时间线表';

-- 3. 动态互动表
CREATE TABLE `feed_interaction` (
    `id` BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '互动ID',
    `feed_id` BIGINT NOT NULL COMMENT '动态ID',
    `user_id` BIGINT NOT NULL COMMENT '互动用户ID',
    `interaction_type` TINYINT NOT NULL COMMENT '互动类型：1-点赞, 2-评论, 3-分享, 4-收藏',
    `content` TEXT COMMENT '互动内容（评论内容）',
    `create_time` DATETIME NOT NULL COMMENT '创建时间',
    
    UNIQUE KEY `uk_feed_user_type` (`feed_id`, `user_id`, `interaction_type`),
    INDEX `idx_feed_type` (`feed_id`, `interaction_type`),
    INDEX `idx_user_time` (`user_id`, `create_time` DESC)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='动态互动表';

-- 4. 动态统计表
CREATE TABLE `feed_statistics` (
    `id` BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT 'ID',
    `user_id` BIGINT NOT NULL COMMENT '用户ID',
    `stat_date` DATE NOT NULL COMMENT '统计日期',
    `publish_count` INT DEFAULT 0 COMMENT '发布动态数',
    `product_publish_count` INT DEFAULT 0 COMMENT '商品上架数',
    `product_purchase_count` INT DEFAULT 0 COMMENT '商品购买数',
    `follow_count` INT DEFAULT 0 COMMENT '关注数',
    `like_received_count` INT DEFAULT 0 COMMENT '获得点赞数',
    `comment_received_count` INT DEFAULT 0 COMMENT '获得评论数',
    `view_received_count` INT DEFAULT 0 COMMENT '获得浏览数',
    `create_time` DATETIME NOT NULL COMMENT '创建时间',
    `update_time` DATETIME NOT NULL COMMENT '更新时间',
    
    UNIQUE KEY `uk_user_date` (`user_id`, `stat_date`),
    INDEX `idx_stat_date` (`stat_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='动态统计表';

-- 创建动态相关的触发器和存储过程

-- 触发器：当动态被互动时，自动更新动态统计
DELIMITER ;;

CREATE TRIGGER `tr_feed_interaction_insert` 
AFTER INSERT ON `feed_interaction` 
FOR EACH ROW 
BEGIN
    -- 更新动态表的统计数据
    CASE NEW.interaction_type
        WHEN 1 THEN -- 点赞
            UPDATE user_feed SET like_count = like_count + 1 WHERE id = NEW.feed_id;
        WHEN 2 THEN -- 评论
            UPDATE user_feed SET comment_count = comment_count + 1 WHERE id = NEW.feed_id;
        WHEN 3 THEN -- 分享
            UPDATE user_feed SET share_count = share_count + 1 WHERE id = NEW.feed_id;
        ELSE 
            -- 其他类型暂不处理
            BEGIN END;
    END CASE;
    
    -- 更新热门分数 (简单算法：点赞*1 + 评论*2 + 分享*3)
    UPDATE user_feed 
    SET hot_score = like_count * 1 + comment_count * 2 + share_count * 3,
        is_hot = CASE WHEN (like_count * 1 + comment_count * 2 + share_count * 3) > 10 THEN 1 ELSE 0 END
    WHERE id = NEW.feed_id;
END;;

CREATE TRIGGER `tr_feed_interaction_delete` 
AFTER DELETE ON `feed_interaction` 
FOR EACH ROW 
BEGIN
    -- 减少动态表的统计数据
    CASE OLD.interaction_type
        WHEN 1 THEN -- 取消点赞
            UPDATE user_feed SET like_count = GREATEST(like_count - 1, 0) WHERE id = OLD.feed_id;
        WHEN 2 THEN -- 删除评论
            UPDATE user_feed SET comment_count = GREATEST(comment_count - 1, 0) WHERE id = OLD.feed_id;
        WHEN 3 THEN -- 取消分享
            UPDATE user_feed SET share_count = GREATEST(share_count - 1, 0) WHERE id = OLD.feed_id;
        ELSE 
            BEGIN END;
    END CASE;
    
    -- 重新计算热门分数
    UPDATE user_feed 
    SET hot_score = like_count * 1 + comment_count * 2 + share_count * 3,
        is_hot = CASE WHEN (like_count * 1 + comment_count * 2 + share_count * 3) > 10 THEN 1 ELSE 0 END
    WHERE id = OLD.feed_id;
END;;

-- 触发器：当动态被查看时，自动增加浏览数
CREATE TRIGGER `tr_feed_view_update` 
BEFORE UPDATE ON `user_feed` 
FOR EACH ROW 
BEGIN
    -- 如果view_count发生变化，更新update_time
    IF OLD.view_count != NEW.view_count THEN
        SET NEW.update_time = NOW();
    END IF;
END;;

DELIMITER ;

-- 存储过程：批量生成用户时间线
DELIMITER ;;

CREATE PROCEDURE `sp_generate_user_timeline`(
    IN p_user_id BIGINT,
    IN p_limit_count INT
)
BEGIN
    DECLARE done INT DEFAULT FALSE;
    DECLARE v_followee_id BIGINT;
    DECLARE cur_followers CURSOR FOR 
        SELECT followee_id FROM user_follow 
        WHERE follower_id = p_user_id AND status = 1;
    DECLARE CONTINUE HANDLER FOR NOT FOUND SET done = TRUE;
    
    -- 清空用户现有时间线
    DELETE FROM user_timeline WHERE user_id = p_user_id;
    
    -- 插入关注用户的动态到时间线
    OPEN cur_followers;
    followers_loop: LOOP
        FETCH cur_followers INTO v_followee_id;
        IF done THEN
            LEAVE followers_loop;
        END IF;
        
        INSERT INTO user_timeline (user_id, feed_id, feed_user_id, feed_type, timeline_type, score, create_time)
        SELECT 
            p_user_id,
            f.id,
            f.user_id,
            f.feed_type,
            1, -- 关注动态
            1.0, -- 基础分数
            f.create_time
        FROM user_feed f
        WHERE f.user_id = v_followee_id 
            AND f.status = 1
            AND f.privacy_level <= 2 -- 公开或好友可见
        ORDER BY f.create_time DESC
        LIMIT p_limit_count;
    END LOOP;
    CLOSE cur_followers;
    
    -- 插入热门动态到时间线
    INSERT INTO user_timeline (user_id, feed_id, feed_user_id, feed_type, timeline_type, score, create_time)
    SELECT 
        p_user_id,
        f.id,
        f.user_id,
        f.feed_type,
        3, -- 热门动态
        f.hot_score,
        f.create_time
    FROM user_feed f
    WHERE f.is_hot = 1 
        AND f.status = 1
        AND f.privacy_level = 1 -- 仅公开动态
        AND NOT EXISTS (
            SELECT 1 FROM user_timeline t 
            WHERE t.user_id = p_user_id AND t.feed_id = f.id
        )
    ORDER BY f.hot_score DESC, f.create_time DESC
    LIMIT p_limit_count;
    
END;;

DELIMITER ;

-- 插入一些测试数据（可选）
-- INSERT INTO user_feed (user_id, feed_type, content_type, content_id, title, content, create_time, update_time) 
-- VALUES 
-- (1, 1, 1, 1, '我上架了一个新商品', '这是一个很棒的商品，大家快来看看！', NOW(), NOW()),
-- (2, 1, 1, 2, '新品发布', '限时特价，错过就没有了！', NOW(), NOW()),
-- (1, 3, 2, 2, '关注了新用户', '发现了一个有趣的店铺', NOW(), NOW());

-- 创建动态类型常量表（用于代码生成和文档）
CREATE TABLE `feed_type_config` (
    `type_code` TINYINT PRIMARY KEY COMMENT '类型代码',
    `type_name` VARCHAR(50) NOT NULL COMMENT '类型名称',
    `type_desc` VARCHAR(200) COMMENT '类型描述',
    `is_enabled` TINYINT DEFAULT 1 COMMENT '是否启用',
    `create_time` DATETIME NOT NULL COMMENT '创建时间'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='动态类型配置表';

INSERT INTO `feed_type_config` VALUES
(1, 'PRODUCT_PUBLISH', '商品上架动态', 1, NOW()),
(2, 'PRODUCT_PURCHASE', '商品购买动态', 1, NOW()),
(3, 'USER_FOLLOW', '用户关注动态', 1, NOW()),
(4, 'SHOP_UPDATE', '店铺更新动态', 1, NOW()),
(5, 'SYSTEM_RECOMMEND', '系统推荐动态', 1, NOW());