-- =============================================================
-- 「店铺统计」页 ES 降级到主库：粉丝数查询索引
-- =============================================================

ALTER TABLE user_follow
  ADD INDEX idx_following_status (following_id, status),
  ALGORITHM=INPLACE, LOCK=NONE;
