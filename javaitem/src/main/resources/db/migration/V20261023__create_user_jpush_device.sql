-- 用户极光推送设备绑定（一用户可多设备）
CREATE TABLE IF NOT EXISTS user_jpush_device (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL COMMENT '用户ID',
    registration_id VARCHAR(64) NOT NULL COMMENT '极光 Registration ID',
    platform VARCHAR(16) DEFAULT 'android' COMMENT 'android/ios',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_registration_id (registration_id),
    KEY idx_user_id (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户极光推送设备';
