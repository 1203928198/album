-- 动态“全部”流 ES 改造的数据库配套索引。
-- 项目当前未自动执行 Flyway；上线前请由 DBA 在对应数据库执行一次。

-- 旧读路径、ES 全量灌入校验及时间排序的辅助索引。
ALTER TABLE `user_dynamic`
    ADD INDEX `idx_user_dynamic_create_id` (`create_time`, `id`),
    ADD INDEX `idx_user_dynamic_like_create_id` (`like_count`, `create_time`, `id`);

-- ES 返回一页动态后，按当前用户批量补充点赞/评论状态。
ALTER TABLE `dynamic_like`
    ADD INDEX `idx_dynamic_like_user_dynamic` (`user_id`, `dynamic_id`);

ALTER TABLE `dynamic_comment`
    ADD INDEX `idx_dynamic_comment_user_dynamic` (`user_id`, `dynamic_id`);

-- 关注流尚保留 MySQL 查询，给后续渐进迁移保留正确索引。
ALTER TABLE `user_follow`
    ADD INDEX `idx_user_follow_follower_status_following` (`follower_id`, `status`, `following_id`);
