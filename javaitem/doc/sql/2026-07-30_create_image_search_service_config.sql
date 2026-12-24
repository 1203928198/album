CREATE TABLE IF NOT EXISTS image_search_service_config (
  id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  service_name VARCHAR(64) NOT NULL COMMENT '服务名称',
  service_code VARCHAR(64) NOT NULL COMMENT '服务编码',
  base_url VARCHAR(255) NOT NULL COMMENT '搜图服务基础地址',
  search_products_path VARCHAR(255) NOT NULL DEFAULT '/image-proud/search/products'
    COMMENT '商品搜图接口路径',
  enabled TINYINT NOT NULL DEFAULT 1 COMMENT '是否启用：0禁用，1启用',
  is_default TINYINT NOT NULL DEFAULT 0 COMMENT '是否默认服务：0否，1是',
  timeout_ms INT NOT NULL DEFAULT 3000 COMMENT '请求超时时间，单位毫秒',
  remark VARCHAR(255) NULL DEFAULT NULL COMMENT '备注',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
    COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_service_code (service_code),
  KEY idx_enabled_default (enabled, is_default)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='搜图服务配置表' ROW_FORMAT=DYNAMIC;
