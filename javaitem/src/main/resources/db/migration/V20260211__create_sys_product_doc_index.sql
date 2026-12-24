CREATE TABLE IF NOT EXISTS sys_product_doc_index (
  id BIGINT NOT NULL AUTO_INCREMENT,
  product_id BIGINT NOT NULL,
  doc_id BIGINT NOT NULL,
  role TINYINT NOT NULL,
  sort_num INT NOT NULL DEFAULT 0,
  product_status TINYINT NOT NULL DEFAULT 0,
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_product_doc_role_sort (product_id, doc_id, role, sort_num),
  KEY idx_doc_status (doc_id, product_status),
  KEY idx_product (product_id),
  KEY idx_status_update (product_status, update_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
