-- 多包裹表结构（请在测试/预发验证后上线执行）
-- 建表：order_package（订单包裹表）
CREATE TABLE IF NOT EXISTS order_package (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  order_no VARCHAR(64) NOT NULL,
  logistics_company VARCHAR(64) DEFAULT NULL,
  tracking_no VARCHAR(64) DEFAULT NULL,
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT(1) DEFAULT 0,
  INDEX idx_order_no(order_no),
  INDEX idx_deleted(deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 建表：order_package_item（包裹-订单项 关联表）
CREATE TABLE IF NOT EXISTS order_package_item (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  package_id BIGINT NOT NULL,
  order_item_id BIGINT NOT NULL,
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted TINYINT(1) DEFAULT 0,
  INDEX idx_pkg(package_id),
  INDEX idx_item(order_item_id),
  CONSTRAINT fk_order_package_item_pkg FOREIGN KEY (package_id) REFERENCES order_package(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 如尚未加列：为 order_info 增加物流公司与运单号（单包裹兜底）
-- 注意：不同数据库对 IF NOT EXISTS 支持不同，若不支持请手工判断后执行
-- ALTER TABLE order_info ADD COLUMN logistics_company VARCHAR(64) DEFAULT NULL;
-- ALTER TABLE order_info ADD COLUMN tracking_no VARCHAR(64) DEFAULT NULL;

-- 如尚未加列：逻辑删除标记（与代码一致，默认0）
-- ALTER TABLE order_info ADD COLUMN deleted TINYINT(1) DEFAULT 0;
-- ALTER TABLE order_item ADD COLUMN deleted TINYINT(1) DEFAULT 0;

