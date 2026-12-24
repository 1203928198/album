-- 店铺装修配置表新增字段：开屏海报、参数配置
-- 创建时间: 2026-10-20

SET NAMES utf8mb4;

ALTER TABLE `shop_decorate`
  ADD COLUMN `splash_poster` json DEFAULT NULL COMMENT '开屏海报配置（JSON格式）' AFTER `module_list`,
  ADD COLUMN `param_config` json DEFAULT NULL COMMENT '参数配置（JSON格式）' AFTER `splash_poster`;
