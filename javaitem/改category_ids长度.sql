ALTER TABLE sys_product
  DROP INDEX idx_category_ids_user_del_status_pinned_ctime;

  ALTER TABLE sys_product
  MODIFY COLUMN category_ids VARCHAR(2000)
  CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci
  GENERATED ALWAYS AS (
    json_unquote(json_extract(category_list, _gbk'$[*].id'))
  ) VIRTUAL
  COMMENT '分类ID列表（用于索引）';

  ALTER TABLE sys_product
  ADD INDEX idx_category_ids_user_del_status_pinned_ctime (
    category_ids(500),
    create_user_id,
    deleted,
    status DESC,
    is_pinned DESC,
    create_time DESC
  );