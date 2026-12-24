-- 修复 user_follow 表 following_id / followee_id 字段不一致问题

SET @db := DATABASE();

SET @has_following_id := (
    SELECT COUNT(*)
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'user_follow' AND COLUMN_NAME = 'following_id'
);

SET @has_followee_id := (
    SELECT COUNT(*)
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'user_follow' AND COLUMN_NAME = 'followee_id'
);

SET @sql_add_following_id := IF(
    @has_following_id = 0,
    'ALTER TABLE `user_follow` ADD COLUMN `following_id` BIGINT NULL COMMENT ''被关注者ID'' AFTER `follower_id`',
    'SELECT 1'
);
PREPARE stmt FROM @sql_add_following_id;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @sql_add_followee_id := IF(
    @has_followee_id = 0,
    'ALTER TABLE `user_follow` ADD COLUMN `followee_id` BIGINT NULL COMMENT ''被关注者用户ID'' AFTER `following_id`',
    'SELECT 1'
);
PREPARE stmt FROM @sql_add_followee_id;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

UPDATE `user_follow`
SET `following_id` = `followee_id`
WHERE (`following_id` IS NULL OR `following_id` = 0) AND `followee_id` IS NOT NULL AND `followee_id` <> 0;

UPDATE `user_follow`
SET `followee_id` = `following_id`
WHERE (`followee_id` IS NULL OR `followee_id` = 0) AND `following_id` IS NOT NULL AND `following_id` <> 0;

SET @sql_following_not_null := (
    SELECT IF(
        EXISTS(
            SELECT 1
            FROM information_schema.COLUMNS
            WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'user_follow' AND COLUMN_NAME = 'following_id' AND IS_NULLABLE = 'YES'
        ),
        'ALTER TABLE `user_follow` MODIFY COLUMN `following_id` BIGINT NOT NULL COMMENT ''被关注者ID''',
        'SELECT 1'
    )
);
PREPARE stmt FROM @sql_following_not_null;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @sql_followee_not_null := (
    SELECT IF(
        EXISTS(
            SELECT 1
            FROM information_schema.COLUMNS
            WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'user_follow' AND COLUMN_NAME = 'followee_id' AND IS_NULLABLE = 'YES'
        ),
        'ALTER TABLE `user_follow` MODIFY COLUMN `followee_id` BIGINT NOT NULL COMMENT ''被关注者用户ID''',
        'SELECT 1'
    )
);
PREPARE stmt FROM @sql_followee_not_null;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

