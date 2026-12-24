-- ============================================================
-- 50.1-7 商家端商品批量管理：商品定时上/下架任务表
-- 需求：商家端批量设定"定时上架/定时下架"，由后台扫描任务到点执行。
-- 说明：
--   1) 本项目此前无任何"定时上/下架"模型（仅商品推送上新过期 push_* 时间窗口，
--      语义不同），故新建本表承载"待执行记录 + 状态机"。
--   2) 执行体复用既有批量上/下架逻辑（ProductServiceImpl.batchPublishProducts /
--      batchUnpublishProducts），本表只负责"计划时刻 + 执行状态"。
--   3) 扫描任务：product/task/ProductScheduleScanTask（@Scheduled，每30秒）。
--      多实例并发安全：单条任务先"认领 0->1（条件更新 status=0）"，再执行、再置 2。
-- 人工执行：在目标库执行本脚本（不依赖 Flyway/自动迁移，仅随项目提供）。
-- ============================================================

CREATE TABLE IF NOT EXISTS `sys_product_schedule` (
  `id`            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `product_id`    BIGINT       NOT NULL COMMENT '商品ID(sys_product.id)',
  `user_id`       BIGINT       NOT NULL COMMENT '操作商家ID(=商品属主 sys_product.create_user_id)',
  `action`        TINYINT      NOT NULL COMMENT '定时动作：1-定时上架，2-定时下架',
  `execute_time`  DATETIME     NOT NULL COMMENT '计划执行时间',
  `status`        TINYINT      NOT NULL DEFAULT 0 COMMENT '执行状态：0-待执行，1-执行中(已认领)，2-已执行(尽力执行，失败原因见fail_reason)，3-已取消',
  `fail_reason`   VARCHAR(500) NULL     DEFAULT NULL COMMENT '尽力执行但失败时的原因',
  `executed_time` DATETIME     NULL     DEFAULT NULL COMMENT '实际执行时间',
  `create_time`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_user_status` (`user_id`, `status`),
  KEY `idx_product` (`product_id`),
  KEY `idx_due_scan` (`status`, `execute_time`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '商品定时上下架任务表(50.1-7)';
