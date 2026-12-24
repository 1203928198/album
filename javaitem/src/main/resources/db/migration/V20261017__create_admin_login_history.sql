CREATE TABLE IF NOT EXISTS admin_login_history (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  admin_id INT NOT NULL COMMENT '管理员ID',
  ip_address VARCHAR(64) NOT NULL DEFAULT '' COMMENT '登录IP',
  user_agent VARCHAR(500) NOT NULL DEFAULT '' COMMENT '浏览器和设备信息',
  login_time DATETIME NOT NULL COMMENT '登录时间',
  KEY idx_admin_login_time (admin_id, login_time),
  KEY idx_login_time (login_time),
  KEY idx_login_ip (ip_address)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='管理端登录历史';
