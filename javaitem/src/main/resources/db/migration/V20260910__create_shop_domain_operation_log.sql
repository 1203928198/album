-- 店铺自定义域名操作历史（需求11.1-10：解绑域名 + 管理端存历史记录）
CREATE TABLE IF NOT EXISTS shop_domain_operation_log (
  id BIGINT NOT NULL AUTO_INCREMENT,
  shop_id BIGINT NOT NULL COMMENT '店铺ID',
  user_id BIGINT NOT NULL COMMENT '店主用户ID',
  action VARCHAR(16) NOT NULL COMMENT '操作 BIND=绑定 UNBIND=解绑 CHANGE=更换域名',
  domain_name VARCHAR(255) NULL COMMENT '涉及域名（解绑=原域名）',
  operator VARCHAR(32) NOT NULL DEFAULT 'merchant' COMMENT '操作方 merchant/admin',
  remark VARCHAR(500) NULL,
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_shop_domain_log (user_id, create_time),
  KEY idx_shop_domain_log_shop (shop_id, create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='店铺自定义域名操作历史';
