-- 店铺装修配置表
-- 创建时间: 2026-07-05

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- ----------------------------
-- Table structure for shop_decorate
-- ----------------------------
CREATE TABLE IF NOT EXISTS `shop_decorate` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `shop_id` bigint(20) NOT NULL COMMENT '店铺ID，关联 sys_user.id',
  `sign_board` json DEFAULT NULL COMMENT '店铺招牌配置（JSON格式）',
  `all_product` json DEFAULT NULL COMMENT '全部商品配置（JSON格式）',
  `module_list` json DEFAULT NULL COMMENT '模块列表配置（JSON格式）',
  `splash_poster` json DEFAULT NULL COMMENT '开屏海报配置（JSON格式）',
  `param_config` json DEFAULT NULL COMMENT '参数配置（JSON格式）',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_shop_id` (`shop_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='店铺装修配置表';

SET FOREIGN_KEY_CHECKS = 1;
