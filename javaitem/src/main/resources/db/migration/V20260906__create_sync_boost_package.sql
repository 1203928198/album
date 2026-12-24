-- 同步加速套餐（需求10.1：购买可优先加速 / 管理端加速套餐自定义）
CREATE TABLE IF NOT EXISTS sync_boost_package (
  id BIGINT NOT NULL AUTO_INCREMENT,
  name VARCHAR(64) NOT NULL COMMENT '套餐名称',
  price_cent BIGINT NOT NULL DEFAULT 0 COMMENT '价格（分）',
  days INT NOT NULL DEFAULT 30 COMMENT '时长（天）',
  level TINYINT NOT NULL DEFAULT 1 COMMENT '加速级别 1普通 2优先 3极速',
  sort_no INT NOT NULL DEFAULT 0 COMMENT '排序',
  status TINYINT NOT NULL DEFAULT 1 COMMENT '1启用 0停用',
  remark VARCHAR(255) NULL,
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_boost_status (status, sort_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='同步加速套餐';

-- 商家开通/续期记录（每用户生效到 expire_time）
CREATE TABLE IF NOT EXISTS sync_boost_grant (
  id BIGINT NOT NULL AUTO_INCREMENT,
  user_id BIGINT NOT NULL COMMENT '商家用户ID',
  package_id BIGINT NOT NULL COMMENT '套餐ID',
  level TINYINT NOT NULL DEFAULT 1 COMMENT '开通时加速级别',
  expire_time DATETIME NULL COMMENT '到期时间',
  source VARCHAR(32) NOT NULL DEFAULT 'admin' COMMENT '来源 admin=管理端开通',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_boost_grant_user (user_id, expire_time),
  KEY idx_boost_grant_pkg (package_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='同步加速开通记录';
