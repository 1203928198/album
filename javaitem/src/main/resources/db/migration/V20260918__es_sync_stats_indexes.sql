-- =============================================================
-- ES 同步统计（管理端「ES同步统计」页）慢查询优化索引
-- =============================================================

ALTER TABLE sys_product
  ADD INDEX idx_source_type_id (source_type, id),
  ALGORITHM=INPLACE, LOCK=NONE;
