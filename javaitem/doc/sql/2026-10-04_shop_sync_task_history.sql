-- 需求58：自动转存逐规则运行历史。仅保存，需部署时人工执行；不回填伪造旧任务。
CREATE TABLE IF NOT EXISTS shop_sync_task (
  id BIGINT NOT NULL AUTO_INCREMENT,
  rule_id BIGINT NOT NULL,
  start_time DATETIME NOT NULL,
  complete_time DATETIME NULL,
  status TINYINT NOT NULL COMMENT '1执行中 2本轮执行完成 3本轮异常 4扫描已下发，商品结果见同步日志',
  error_msg TEXT NULL,
  PRIMARY KEY (id),
  INDEX idx_rule_start (rule_id, start_time),
  INDEX idx_start (start_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='自动转存规则运行任务历史';
-- shop_sync_log保持兼容，不新增task_id。商品统计按源商品ID去重。
