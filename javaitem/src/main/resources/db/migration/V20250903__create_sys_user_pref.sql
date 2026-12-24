-- 创建用户偏好表（视图切换 buy|sell 持久化）
CREATE TABLE IF NOT EXISTS `sys_user_pref` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `view_mode` varchar(8) NOT NULL DEFAULT 'buy' COMMENT '视图偏好：buy|sell',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户偏好表';



