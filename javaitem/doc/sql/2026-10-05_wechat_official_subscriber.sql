-- 在javaitem业务库执行；不修改sys_user.openid（它属于小程序/已有登录应用）。
CREATE TABLE IF NOT EXISTS wechat_official_subscriber (
    app_id VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    open_id VARCHAR(128) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    union_id VARCHAR(128) CHARACTER SET ascii COLLATE ascii_bin DEFAULT NULL,
    subscribed TINYINT NOT NULL DEFAULT 0,
    event_time BIGINT NOT NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (app_id, open_id),
    KEY idx_official_union_subscribed (app_id, union_id, subscribed)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
