/*
 Navicat Premium Dump SQL

 Source Server         : 39.105.154.80
 Source Server Type    : MySQL
 Source Server Version : 80035 (8.0.35)
 Source Host           : 39.105.154.80:3306
 Source Schema         : ht_db_test

 Target Server Type    : MySQL
 Target Server Version : 80035 (8.0.35)
 File Encoding         : 65001

 Date: 18/12/2025 21:33:20
*/

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- ----------------------------
-- Table structure for admin_article
-- ----------------------------
DROP TABLE IF EXISTS `admin_article`;
CREATE TABLE `admin_article`  (
  `id` int NOT NULL AUTO_INCREMENT COMMENT '内容唯一标识',
  `title` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '标题',
  `content` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL COMMENT '内容（长文本）',
  `publish_time` datetime NULL DEFAULT NULL COMMENT '发布时间（未发布时可为空）',
  `status` tinyint(1) NOT NULL DEFAULT 0 COMMENT '状态（1=启用，0=禁用）',
  `is_top` tinyint(1) NOT NULL DEFAULT 0 COMMENT '是否置顶（1=置顶，0=不置顶）',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '记录最后修改时间',
  PRIMARY KEY (`id`) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 9 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '内容表（文章/公告等）' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of admin_article
-- ----------------------------
INSERT INTO `admin_article` VALUES (5, '测试', '测试111', '2025-10-30 00:00:00', 0, 1, '2025-10-02 15:32:31', '2025-10-02 15:32:31');
INSERT INTO `admin_article` VALUES (6, '123456789', '测试广告的', '2025-10-09 00:00:00', 0, 0, '2025-10-16 20:46:59', '2025-10-27 15:32:22');
INSERT INTO `admin_article` VALUES (7, 'cs1243', '4646466', NULL, 0, 1, '2025-10-16 21:13:02', '2025-10-16 21:13:02');
INSERT INTO `admin_article` VALUES (8, '14344646646116', '14646464', '2025-10-30 19:47:24', 0, 1, '2025-10-31 03:47:25', '2025-10-31 03:47:25');

-- ----------------------------
-- Table structure for admin_card_secret
-- ----------------------------
DROP TABLE IF EXISTS `admin_card_secret`;
CREATE TABLE `admin_card_secret`  (
  `id` int NOT NULL AUTO_INCREMENT COMMENT '卡密记录唯一标识',
  `member_id` int NOT NULL COMMENT '会员ID（关联会员表主键）',
  `agent_id` int NOT NULL COMMENT '代理商ID（关联代理商表主键）',
  `package_id` int NULL DEFAULT NULL COMMENT '关联会员套餐表ID（关联套餐表主键）',
  `user_id` int NULL DEFAULT NULL COMMENT '所属用户ID（关联用户表主键，如购买者/持有者）',
  `card_account` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '卡密账户（如卡号）',
  `card_password` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '卡密密码（明码存储，注意实际业务需评估安全性）',
  `is_activated` tinyint(1) NOT NULL DEFAULT 0 COMMENT '状态（1=已激活，0=未激活）',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '记录最后修改时间',
  `deleted` int NULL DEFAULT 0,
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_card_account`(`card_account` ASC) USING BTREE COMMENT '卡密账户唯一，避免重复卡号',
  INDEX `idx_member_id`(`member_id` ASC) USING BTREE COMMENT '按会员ID查询索引',
  INDEX `idx_agent_id`(`agent_id` ASC) USING BTREE COMMENT '按代理商ID查询索引',
  INDEX `idx_package_id`(`package_id` ASC) USING BTREE COMMENT '按套餐ID查询索引',
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE COMMENT '按所属用户ID查询索引',
  INDEX `idx_is_activated`(`is_activated` ASC) USING BTREE COMMENT '按激活状态查询索引'
) ENGINE = InnoDB AUTO_INCREMENT = 64 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '卡密信息表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of admin_card_secret
-- ----------------------------
INSERT INTO `admin_card_secret` VALUES (61, 5, 5, 5, NULL, '4HLPoYmPlW', 'rtyq4g8suj', 0, '2025-10-03 18:58:59', '2025-10-03 18:58:59', 0);
INSERT INTO `admin_card_secret` VALUES (62, 3, 8, 8, NULL, 'TZkOURBrrN', 'mlbyhqme4r', 0, '2025-10-03 19:00:48', '2025-10-03 19:00:48', 0);
INSERT INTO `admin_card_secret` VALUES (63, 5, 8, 8, NULL, 'VSeduc6AQ4', '3hwc7zmr77', 0, '2025-10-03 19:00:48', '2025-10-03 19:00:48', 0);

-- ----------------------------
-- Table structure for admin_complaint_order
-- ----------------------------
DROP TABLE IF EXISTS `admin_complaint_order`;
CREATE TABLE `admin_complaint_order`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '自增主键',
  `order_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '原订单号（关联交易系统订单）',
  `user_name` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '用户名称',
  `merchant_name` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '商家名称',
  `product_name` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '商品名称',
  `order_amount` decimal(10, 2) NOT NULL COMMENT '订单金额（单位：元）',
  `complaint_type` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '投诉类型（如：质量问题、虚假宣传等）',
  `complaint_content` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '投诉详细内容',
  `negotiation_countdown` int NULL DEFAULT NULL COMMENT '协商倒计时（单位：分钟，NULL表示无需协商）',
  `complaint_order_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '投诉订单号（唯一标识投诉单）',
  `payment_method` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '支付方式（如：微信支付、支付宝等）',
  `product_info_json` json NULL COMMENT '商品信息JSON（存储规格、属性等详细信息）',
  `handle_status` enum('处理中','判决买家胜利','判决商家胜利') CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '处理中' COMMENT '处理状态',
  `judgment_amount` decimal(10, 2) NULL DEFAULT NULL COMMENT '判决金额（单位：元，处理完成后填写）',
  `judgment_reason` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL COMMENT '判决理由（处理完成后填写）',
  `platform_notice` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '平台通知内容（如：已通知双方处理结果）',
  `order_status` enum('原来状态','退货退款','仅退款') CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '订单状态（投诉后订单的状态变化）',
  `deleted` int NULL DEFAULT NULL COMMENT '逻辑删除',
  `create_time` datetime NULL DEFAULT NULL COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT NULL COMMENT '修改时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_complaint_order_no`(`complaint_order_no` ASC) USING BTREE COMMENT '投诉订单号唯一索引',
  INDEX `idx_order_no`(`order_no` ASC) USING BTREE COMMENT '原订单号索引，用于关联查询',
  INDEX `idx_handle_status`(`handle_status` ASC) USING BTREE COMMENT '处理状态索引，用于筛选待处理/已处理订单'
) ENGINE = InnoDB AUTO_INCREMENT = 2 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '电商平台投诉订单表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of admin_complaint_order
-- ----------------------------
INSERT INTO `admin_complaint_order` VALUES (1, '121', '121', '12', '121', 1.00, '1', '12', 12, '12', '12', NULL, '处理中', NULL, NULL, NULL, '原来状态', 0, NULL, NULL);

-- ----------------------------
-- Table structure for admin_domain_info
-- ----------------------------
DROP TABLE IF EXISTS `admin_domain_info`;
CREATE TABLE `admin_domain_info`  (
  `id` int NOT NULL AUTO_INCREMENT COMMENT '自增主键',
  `domain` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '域名',
  `type` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '类型',
  `ssl_status` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT 'SSL状态',
  `status` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '状态',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `modify_time` datetime NULL DEFAULT NULL COMMENT '修改时间',
  PRIMARY KEY (`id`) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 5 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '域名信息表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of admin_domain_info
-- ----------------------------
INSERT INTO `admin_domain_info` VALUES (1, 'www.com.com', 'primary', NULL, '0', '2025-10-02 17:05:26', '2025-10-02 17:42:05');
INSERT INTO `admin_domain_info` VALUES (2, 'www.com', 'primary', NULL, '0', '2025-10-02 17:06:46', '2025-10-02 17:42:04');
INSERT INTO `admin_domain_info` VALUES (3, 'www.ccom', 'primary', NULL, '0', '2025-10-02 17:09:23', '2025-11-07 00:15:56');

-- ----------------------------
-- Table structure for admin_level
-- ----------------------------
DROP TABLE IF EXISTS `admin_level`;
CREATE TABLE `admin_level`  (
  `id` int NOT NULL AUTO_INCREMENT COMMENT '等级唯一标识',
  `level_name` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '等级名称（如：铜牌代理、黄金会员）',
  `commission_ratio` decimal(5, 2) NOT NULL COMMENT '佣金比例（百分比，如15.00=15%）',
  `min_sales` decimal(12, 2) NOT NULL DEFAULT 0.00 COMMENT '最低销售额（达到此金额可升级/维持等级）',
  `application_requirements` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL COMMENT '申请要求（文本描述，如资质、审核条件等）',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '记录最后修改时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_level_name`(`level_name` ASC) USING BTREE COMMENT '等级名称唯一，避免重复定义'
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '等级规则表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of admin_level
-- ----------------------------

-- ----------------------------
-- Table structure for admin_member_agent_card
-- ----------------------------
DROP TABLE IF EXISTS `admin_member_agent_card`;
CREATE TABLE `admin_member_agent_card`  (
  `id` int NOT NULL AUTO_INCREMENT COMMENT '记录唯一标识',
  `member_id` int NOT NULL COMMENT '会员ID（关联会员表主键）',
  `agent_id` int NOT NULL COMMENT '关联代理商ID（关联代理商表主键）',
  `card_count` int NOT NULL DEFAULT 0 COMMENT '卡密数量',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '记录最后修改时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_member_agent`(`member_id` ASC, `agent_id` ASC) USING BTREE COMMENT '会员与代理商的关联关系唯一，避免重复记录',
  INDEX `idx_member_id`(`member_id` ASC) USING BTREE COMMENT '按会员ID查询索引',
  INDEX `idx_agent_id`(`agent_id` ASC) USING BTREE COMMENT '按代理商ID查询索引',
  INDEX `idx_member_agent`(`member_id` ASC, `agent_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 68 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '会员-代理商卡密关联表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of admin_member_agent_card
-- ----------------------------
INSERT INTO `admin_member_agent_card` VALUES (47, 3, 8, 4, '2025-10-10 20:09:10', '2025-10-10 20:09:10');
INSERT INTO `admin_member_agent_card` VALUES (48, 5, 8, 4, '2025-10-10 20:09:10', '2025-10-10 20:09:10');
INSERT INTO `admin_member_agent_card` VALUES (50, 3, 26, 1, '2025-10-10 21:47:39', '2025-10-10 21:47:39');
INSERT INTO `admin_member_agent_card` VALUES (57, 5, 5, 5, '2025-10-23 19:54:28', '2025-10-23 19:54:28');
INSERT INTO `admin_member_agent_card` VALUES (58, 11, 5, 1, '2025-10-23 19:54:28', '2025-10-23 19:54:28');
INSERT INTO `admin_member_agent_card` VALUES (59, 12, 5, 1, '2025-10-23 19:54:28', '2025-10-23 19:54:28');
INSERT INTO `admin_member_agent_card` VALUES (60, 13, 5, 3, '2025-10-23 19:54:28', '2025-10-23 19:54:28');
INSERT INTO `admin_member_agent_card` VALUES (61, 2, 24, 4, '2025-10-23 19:54:28', '2025-10-23 19:54:28');
INSERT INTO `admin_member_agent_card` VALUES (62, 11, 24, 5, '2025-10-23 19:54:28', '2025-10-23 19:54:28');
INSERT INTO `admin_member_agent_card` VALUES (63, 12, 24, 5, '2025-10-23 19:54:28', '2025-10-23 19:54:28');
INSERT INTO `admin_member_agent_card` VALUES (64, 13, 24, 5, '2025-10-23 19:54:28', '2025-10-23 19:54:28');
INSERT INTO `admin_member_agent_card` VALUES (67, 2, 25, 1, '2025-10-31 05:42:30', '2025-10-31 05:42:30');

-- ----------------------------
-- Table structure for admin_package
-- ----------------------------
DROP TABLE IF EXISTS `admin_package`;
CREATE TABLE `admin_package`  (
  `id` int NOT NULL AUTO_INCREMENT COMMENT '套餐唯一标识',
  `package_name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '套餐名称',
  `price` decimal(10, 2) NOT NULL COMMENT '套餐价格（精确到分）',
  `valid_days` int NOT NULL COMMENT '有效期（天数，如30=30天）',
  `privileges` json NULL COMMENT '特权信息（JSON字符串，如{\"discount\": \"9折\", \"free_shipping\": true}）',
  `description` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '套餐描述',
  `status` tinyint(1) NOT NULL DEFAULT 1 COMMENT '状态（1=启用，0=禁用）',
  `rebate_ratio` decimal(5, 2) NULL DEFAULT 0.00 COMMENT '返佣比例（百分比，如10.00=10%）',
  `estimated_rebate` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '预计返佣金额（根据价格和返佣比例计算）',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '记录最后修改时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_package_name`(`package_name` ASC) USING BTREE COMMENT '套餐名称唯一，避免重复',
  INDEX `idx_status`(`status` ASC) USING BTREE COMMENT '按状态查询套餐索引'
) ENGINE = InnoDB AUTO_INCREMENT = 14 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '套餐信息表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of admin_package
-- ----------------------------
INSERT INTO `admin_package` VALUES (2, '月度会员', 1.00, 30, '[]', '月度会员', 0, 0.60, 0.27, '2025-10-01 20:10:36', '2025-10-21 23:10:49');
INSERT INTO `admin_package` VALUES (3, '季度会员', 120.00, 30, '[]', '季度会员', 0, 0.00, 0.00, '2025-10-02 13:31:04', '2025-10-21 23:10:49');
INSERT INTO `admin_package` VALUES (4, '年度会员', 200.00, 30, '[]', '年度会员', 0, 0.00, 0.00, '2025-10-02 13:31:26', '2025-10-21 23:10:49');
INSERT INTO `admin_package` VALUES (5, 'vip会员', 1000.00, 30, '[]', 'vip会员', 0, 0.70, 7.00, '2025-10-02 13:31:41', '2025-10-21 23:10:49');
INSERT INTO `admin_package` VALUES (11, '相册版会员', 0.10, 30, '[\"300G云空间\", \"基础相册管理\"]', '享受基础云存储和相册管理功能', 1, 5.00, 4.95, '2025-10-21 21:53:24', '2025-10-21 23:11:59');
INSERT INTO `admin_package` VALUES (12, '商城版会员', 0.20, 90, '[\"1T云空间\", \"高级相册管理\", \"店铺装修\", \"商品展示\"]', '享受更大云存储、高级相册管理和部分电商功能', 1, 10.00, 19.90, '2025-10-21 21:53:24', '2025-10-21 23:12:06');
INSERT INTO `admin_package` VALUES (13, '企业版会员', 0.30, 365, '[\"无限云空间\", \"所有高级功能\", \"专属客服\", \"优先处理\"]', '享受无限云存储、所有高级功能和专属客服', 1, 15.00, 0.04, '2025-10-21 21:53:24', '2025-10-27 15:37:05');

-- ----------------------------
-- Table structure for admin_package_card
-- ----------------------------
DROP TABLE IF EXISTS `admin_package_card`;
CREATE TABLE `admin_package_card`  (
  `id` int NOT NULL AUTO_INCREMENT COMMENT '记录唯一标识',
  `package_name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '套餐名称',
  `package_price` decimal(10, 2) NOT NULL COMMENT '套餐价格（精确到分）',
  `card_count` int NOT NULL DEFAULT 0 COMMENT '包含卡密数量（关联会员套餐表的卡密数量总和）',
  `description` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '套餐描述',
  `status` tinyint(1) NOT NULL DEFAULT 1 COMMENT '套餐状态（1=启用，0=禁用）',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '记录最后修改时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_package_name`(`package_name` ASC) USING BTREE COMMENT '套餐名称唯一，避免重复',
  INDEX `idx_status`(`status` ASC) USING BTREE COMMENT '按状态查询套餐索引',
  INDEX `idx_card_count`(`card_count` ASC) USING BTREE COMMENT '按卡密数量查询索引'
) ENGINE = InnoDB AUTO_INCREMENT = 32 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '套餐卡密关联表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of admin_package_card
-- ----------------------------
INSERT INTO `admin_package_card` VALUES (25, '222', 2.00, 1, '', 0, '2025-10-10 20:09:09', '2025-10-31 05:42:30');
INSERT INTO `admin_package_card` VALUES (27, '123', 0.00, 1, '', 0, '2025-10-31 05:42:30', '2025-10-31 05:42:30');

-- ----------------------------
-- Table structure for admin_reply
-- ----------------------------
DROP TABLE IF EXISTS `admin_reply`;
CREATE TABLE `admin_reply`  (
  `id` int NOT NULL AUTO_INCREMENT COMMENT '回复记录唯一标识',
  `content` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '回复内容',
  `is_top` tinyint(1) NOT NULL DEFAULT 0 COMMENT '是否置顶（1=置顶，0=不置顶）',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '回复创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '回复最后修改时间',
  `deleted` int NULL DEFAULT NULL COMMENT '逻辑删除 \n',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_is_top`(`is_top` ASC) USING BTREE COMMENT '按置顶状态查询索引',
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE COMMENT '按创建时间排序查询索引'
) ENGINE = InnoDB AUTO_INCREMENT = 7 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '自动回复信息表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of admin_reply
-- ----------------------------
INSERT INTO `admin_reply` VALUES (1, '这是一条常用信息', 0, '2025-09-30 22:50:25', '2025-11-07 00:16:36', 0);
INSERT INTO `admin_reply` VALUES (2, '向对方会觉得返还借款没地方', 0, '2025-09-30 23:40:44', '2025-11-07 00:16:31', 0);
INSERT INTO `admin_reply` VALUES (3, '岁的法国还是法国海军的', 1, '2025-09-30 23:40:48', '2025-09-30 23:59:34', 1);
INSERT INTO `admin_reply` VALUES (4, '的返回酒店房间', 1, '2025-09-30 23:40:51', '2025-09-30 23:59:27', 1);
INSERT INTO `admin_reply` VALUES (5, 'srtujsrtyietyd', 0, '2025-10-01 16:59:10', '2025-11-07 00:16:34', 0);
INSERT INTO `admin_reply` VALUES (6, 'drfjhsdfgj', 1, '2025-10-01 16:59:13', '2025-11-07 00:16:37', 0);

-- ----------------------------
-- Table structure for admin_user
-- ----------------------------
DROP TABLE IF EXISTS `admin_user`;
CREATE TABLE `admin_user`  (
  `id` int NOT NULL AUTO_INCREMENT COMMENT '用户唯一标识',
  `user_name` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '登录账户（用户名）',
  `password` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '登录密码（建议存储加密后的值）',
  `real_name` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '用户真实姓名',
  `gender` tinyint(1) NULL DEFAULT NULL COMMENT '性别（1=男，2=女，0=未知）',
  `phone` char(11) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '手机号码',
  `email` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '电子邮箱',
  `status` tinyint(1) NOT NULL DEFAULT 1 COMMENT '账号状态（1=正常，0=禁用）',
  `last_login_time` datetime NULL DEFAULT NULL COMMENT '最后登录时间',
  `remark` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '备注信息',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '记录最后修改时间',
  `avatar` varchar(90) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '头像',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_username`(`user_name` ASC) USING BTREE COMMENT '用户名唯一'
) ENGINE = InnoDB AUTO_INCREMENT = 8 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '用户信息表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of admin_user
-- ----------------------------
INSERT INTO `admin_user` VALUES (1, 'admin', '$2a$12$LJCLaxIjO8E1n9VbHORoxOpYd.BU84AvYxRc66q1tWWa6ZFwKL7Um', '管理员', 0, '13369459890', '452345@qq.com', 0, '2025-09-30 13:35:26', NULL, '2025-09-30 01:03:59', '2025-11-17 14:34:28', 'http://localhost:9999/api/files/images/2025/10/04/f5a2bdd751a04525acc102617b018a78.jpg');
INSERT INTO `admin_user` VALUES (7, 'qwer', '$2a$10$mk2AlKaCFOS1..034TgZM.xulL3BUgmzprJCgA2wEg2uIAz3HyqH.', '11', 0, '', '', 0, NULL, NULL, '2025-10-31 05:47:39', '2025-11-17 14:29:56', NULL);

-- ----------------------------
-- Table structure for audit_log
-- ----------------------------
DROP TABLE IF EXISTS `audit_log`;
CREATE TABLE `audit_log`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NULL DEFAULT NULL COMMENT '操作用户ID',
  `username` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '操作用户名',
  `operation` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '操作类型',
  `method` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '方法名',
  `params` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL COMMENT '请求参数',
  `result` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL COMMENT '返回结果',
  `ip` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT 'IP地址',
  `location` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '操作地点',
  `execution_time` bigint NULL DEFAULT NULL COMMENT '执行时长(毫秒)',
  `status` tinyint NULL DEFAULT NULL COMMENT '状态:0失败1成功',
  `error_msg` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL COMMENT '错误信息',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '审计日志表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of audit_log
-- ----------------------------

-- ----------------------------
-- Table structure for card_package
-- ----------------------------
DROP TABLE IF EXISTS `card_package`;
CREATE TABLE `card_package`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `package_name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '套餐名称',
  `package_desc` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL COMMENT '套餐描述',
  `price` decimal(10, 2) NOT NULL COMMENT '套餐价格',
  `duration_days` int NOT NULL COMMENT '有效期（天）',
  `benefits` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL COMMENT '套餐权益，JSON格式',
  `status` tinyint(1) NULL DEFAULT 1 COMMENT '状态：0-禁用，1-启用',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `admin_package_id` int NULL DEFAULT NULL,
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 4 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '卡密套餐表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of card_package
-- ----------------------------
INSERT INTO `card_package` VALUES (1, '基础会员', '基础会员权益', 0.01, 30, '[\"商品上架\", \"基础客服\"]', 1, '2025-08-26 19:26:40', '2025-10-21 21:16:05', NULL);
INSERT INTO `card_package` VALUES (2, '高级会员', '高级会员权益', 0.10, 90, '[\"商品上架\", \"高级客服\", \"数据分析\"]', 1, '2025-08-26 19:26:40', '2025-10-21 21:16:00', NULL);
INSERT INTO `card_package` VALUES (3, 'VIP会员', 'VIP会员权益', 399.00, 180, '[\"商品上架\", \"VIP客服\", \"数据分析\", \"优先推荐\"]', 1, '2025-08-26 19:26:40', '2025-08-26 19:26:40', NULL);

-- ----------------------------
-- Table structure for chat_message
-- ----------------------------
DROP TABLE IF EXISTS `chat_message`;
CREATE TABLE `chat_message`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `session_id` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '会话ID',
  `from_user_id` bigint NOT NULL COMMENT '发送用户ID',
  `to_user_id` bigint NOT NULL COMMENT '接收用户ID',
  `client_msg_id` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '客户端消息ID（用于幂等去重）',
  `server_msg_id` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '服务端消息ID',
  `message_type` int NULL DEFAULT 1 COMMENT '消息类型：1-文字，2-图片，3-视频，4-语音',
  `content` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL COMMENT '消息内容',
  `media_url` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '媒体文件URL',
  `duration` int NULL DEFAULT NULL COMMENT '语音/视频时长（秒）',
  `is_read` int NULL DEFAULT 0 COMMENT '是否已读：0-未读，1-已读',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `read_time` datetime NULL DEFAULT NULL COMMENT '阅读时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_server_msg_id`(`server_msg_id` ASC) USING BTREE,
  INDEX `idx_session_id`(`session_id` ASC) USING BTREE,
  INDEX `idx_from_user_id`(`from_user_id` ASC) USING BTREE,
  INDEX `idx_to_user_id`(`to_user_id` ASC) USING BTREE,
  INDEX `idx_client_msg_id`(`client_msg_id` ASC) USING BTREE,
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE,
  INDEX `idx_is_read`(`is_read` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 42 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '聊天消息表（存储具体聊天内容）' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of chat_message
-- ----------------------------
INSERT INTO `chat_message` VALUES (1, 'S85_212', 85, 212, '17607934846703bheh27of', 'MSG1979537467769307136', 1, '仨', NULL, NULL, 0, '2025-10-18 21:18:05', NULL);
INSERT INTO `chat_message` VALUES (2, 'S85_212', 85, 212, '1760793508700xfqyx6fvg', 'MSG1979537568172556288', 1, '你好', NULL, NULL, 0, '2025-10-18 21:18:29', NULL);
INSERT INTO `chat_message` VALUES (10, 'S85_212', 85, 212, '17607999130296tdbwtv3m', 'MSG1979564430558912512', 2, NULL, '/uploads/chat/media/85/image/2025/10/18/fa3a2aa53461480c9f58a3deabfde394.png', 0, 0, '2025-10-18 23:05:13', NULL);
INSERT INTO `chat_message` VALUES (11, 'S85_212', 85, 212, '1760801272971527joj6md', 'MSG1979570133969297408', 1, '富含丰富和', NULL, NULL, 0, '2025-10-18 23:27:53', NULL);
INSERT INTO `chat_message` VALUES (12, 'S85_212', 212, 85, '1760965771371fnt1dt3gt', 'MSG1980260091675713536', 1, 'ccc', NULL, NULL, 0, '2025-10-20 21:09:32', NULL);
INSERT INTO `chat_message` VALUES (13, 'S85_212', 85, 212, '1761065128097gxeh0b65n', 'MSG1980676823338852352', 2, NULL, '/uploads/chat/media/85/image/2025/10/22/439818a939b147669bb640c1b6dab811.png', 0, 0, '2025-10-22 00:45:29', NULL);
INSERT INTO `chat_message` VALUES (14, 'S85_212', 85, 212, '1761066111787qu89gw565', 'MSG1980680948692783104', 2, NULL, '/uploads/chat/media/85/image/2025/10/22/542b3b8f836c4d13af5a755a9c220bd5.png', 0, 0, '2025-10-22 01:01:52', NULL);
INSERT INTO `chat_message` VALUES (15, 'S85_212', 85, 212, '1761105819579zbk65dft5', 'MSG1980847522401718272', 1, '您好，您的商品已经发货了，请注意查收并及时确认收货哦。订单编号 O17611011476263559', NULL, NULL, 0, '2025-10-22 12:03:46', NULL);
INSERT INTO `chat_message` VALUES (16, 'S84_85', 85, 84, '1761232731577414pxdmu1', 'MSG1981379804896346112', 1, '你好', NULL, NULL, 0, '2025-10-23 23:18:52', NULL);
INSERT INTO `chat_message` VALUES (17, 'S84_85', 85, 84, '1761239925144fxv3c9igb', 'MSG1981409976517316608', 1, '你好', NULL, NULL, 0, '2025-10-24 01:18:46', NULL);
INSERT INTO `chat_message` VALUES (18, 'S85_212', 85, 212, '176123993416607wpcnl7g', 'MSG1981410014052143104', 1, '你好', NULL, NULL, 0, '2025-10-24 01:18:55', NULL);
INSERT INTO `chat_message` VALUES (19, 'S85_212', 85, 212, '17612402387049vhqtxe2s', 'MSG1981411291326763008', 1, '晚上好', NULL, NULL, 0, '2025-10-24 01:23:59', NULL);
INSERT INTO `chat_message` VALUES (20, 'S85_212', 85, 212, '1761315681151eq6exjpg9', 'MSG1981727727298760704', 1, '呢', NULL, NULL, 0, '2025-10-24 22:21:24', NULL);
INSERT INTO `chat_message` VALUES (21, 'S82_213', 82, 213, '1761320451442krb8wdece', 'MSG1981747725639569408', 1, '1', NULL, NULL, 0, '2025-10-24 23:40:52', NULL);
INSERT INTO `chat_message` VALUES (22, 'S82_213', 82, 213, '176132046691358hek6m7v', 'MSG1981747790504480768', 1, '44646', NULL, NULL, 0, '2025-10-24 23:41:07', NULL);
INSERT INTO `chat_message` VALUES (23, 'S82_213', 82, 213, '1761320504090jfk81h2td', 'MSG1981747946520006656', 1, '114', NULL, NULL, 0, '2025-10-24 23:41:44', NULL);
INSERT INTO `chat_message` VALUES (24, 'S212_213', 212, 213, '1761320581778yy7zvhn3u', 'MSG1981748280734732288', 1, '你好', NULL, NULL, 0, '2025-10-24 23:43:04', NULL);
INSERT INTO `chat_message` VALUES (25, 'S82_213', 82, 213, '1761320675619ceu1df66c', 'MSG1981748665964777472', 1, '2', NULL, NULL, 0, '2025-10-24 23:44:36', NULL);
INSERT INTO `chat_message` VALUES (26, 'S82_213', 82, 213, '1761320679219bc784cob2', 'MSG1981748681060077568', 1, '434', NULL, NULL, 0, '2025-10-24 23:44:39', NULL);
INSERT INTO `chat_message` VALUES (27, 'S82_213', 213, 82, '1761475902409tgahvr4s9', 'MSG1982399739585961984', 1, '111', NULL, NULL, 0, '2025-10-26 18:51:44', NULL);
INSERT INTO `chat_message` VALUES (28, 'S82_213', 213, 82, '1761475913088gw4udb6d1', 'MSG1982399781398978560', 1, '测试', NULL, NULL, 0, '2025-10-26 18:51:54', NULL);
INSERT INTO `chat_message` VALUES (29, 'S212_213', 213, 212, '1761475923495on3z4ej3o', 'MSG1982399824285736960', 1, '你好', NULL, NULL, 0, '2025-10-26 18:52:04', NULL);
INSERT INTO `chat_message` VALUES (30, 'S82_213', 1, 213, 'admin_1761550403166_77382k47w', 'MSG1982712229810622464', 1, '1', NULL, NULL, 0, '2025-10-27 15:33:27', NULL);
INSERT INTO `chat_message` VALUES (31, 'S82_213', 82, 213, '1761669861148nsk242nq6', 'MSG1983213256141910016', 1, '1', NULL, NULL, 0, '2025-10-29 00:44:21', NULL);
INSERT INTO `chat_message` VALUES (32, 'S82_213', 82, 213, '17616698927843i7v3y9nf', 'MSG1983213388694499328', 1, ' 鬼谷八荒', NULL, NULL, 0, '2025-10-29 00:44:53', NULL);
INSERT INTO `chat_message` VALUES (33, 'S82_213', 82, 213, '17616698991548nqcyirwm', 'MSG1983213415424798720', 1, '2665', NULL, NULL, 0, '2025-10-29 00:44:59', NULL);
INSERT INTO `chat_message` VALUES (34, 'S82_213', 82, 213, '176170683753652z549l7q', 'MSG1983368346970566656', 1, '1', NULL, NULL, 0, '2025-10-29 11:00:38', NULL);
INSERT INTO `chat_message` VALUES (35, 'S82_213', 82, 213, '1761707298917s980tdcfn', 'MSG1983370281723310080', 1, '11', NULL, NULL, 0, '2025-10-29 11:08:19', NULL);
INSERT INTO `chat_message` VALUES (36, 'S82_213', 82, 213, '1761853965769ik9gq4geg', 'MSG1983985447431254016', 1, '11', NULL, NULL, 0, '2025-10-31 03:52:46', NULL);
INSERT INTO `chat_message` VALUES (37, 'S82_213', 82, 213, '1761853972514yn6ynp138', 'MSG1983985475587616768', 1, '1234', NULL, NULL, 0, '2025-10-31 03:52:53', NULL);
INSERT INTO `chat_message` VALUES (38, 'S82_213', 82, 213, '1761859177251dbw9w2c5v', 'MSG1984007305258020864', 1, '1', NULL, NULL, 0, '2025-10-31 05:19:37', NULL);
INSERT INTO `chat_message` VALUES (39, 'S82_213', 82, 213, '176185917980862huabkc3', 'MSG1984007315978661888', 1, '12345677', NULL, NULL, 0, '2025-10-31 05:19:40', NULL);
INSERT INTO `chat_message` VALUES (40, 'S82_213', 82, 213, '1761859190152x3nl6crdn', 'MSG1984007359381319680', 1, '134346', NULL, NULL, 0, '2025-10-31 05:19:50', NULL);
INSERT INTO `chat_message` VALUES (41, 'S82_213', 82, 213, '1762816042101n75z8rhtl', 'MSG1988020687455858688', 1, '123', NULL, NULL, 0, '2025-11-11 07:07:22', NULL);

-- ----------------------------
-- Table structure for chat_session
-- ----------------------------
DROP TABLE IF EXISTS `chat_session`;
CREATE TABLE `chat_session`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `session_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `user_a` bigint NOT NULL,
  `user_b` bigint NOT NULL,
  `last_msg_id` bigint NULL DEFAULT NULL,
  `last_msg_time` datetime NULL DEFAULT NULL,
  `unread_a` int NULL DEFAULT 0,
  `unread_b` int NULL DEFAULT 0,
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_session_id`(`session_id` ASC) USING BTREE,
  UNIQUE INDEX `uk_pair`(`user_a` ASC, `user_b` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 6 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '会话表(单聊 管理聊天会话和未读数)' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of chat_session
-- ----------------------------
INSERT INTO `chat_session` VALUES (1, 'S1_2', 1, 2, NULL, NULL, 0, 0, '2025-09-02 12:06:55', '2025-09-02 12:06:55');
INSERT INTO `chat_session` VALUES (2, 'S85_212', 85, 212, 20, '2025-10-24 22:21:24', 0, 0, '2025-10-18 21:18:05', '2025-10-27 17:44:24');
INSERT INTO `chat_session` VALUES (3, 'S84_85', 84, 85, 17, '2025-10-24 01:18:46', 2, 0, '2025-10-23 23:18:53', '2025-10-27 17:44:21');
INSERT INTO `chat_session` VALUES (4, 'S82_213', 82, 213, 41, '2025-11-11 07:07:22', 0, 11, '2025-10-24 23:40:52', '2025-11-11 07:07:46');
INSERT INTO `chat_session` VALUES (5, 'S212_213', 212, 213, 29, '2025-10-26 18:52:04', 1, 0, '2025-10-24 23:43:04', '2025-10-26 18:52:26');

-- ----------------------------
-- Table structure for commission_account
-- ----------------------------
DROP TABLE IF EXISTS `commission_account`;
CREATE TABLE `commission_account`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `total_commission` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '累计佣金',
  `available_balance` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '可提现余额',
  `frozen_balance` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '冻结余额',
  `withdrawn_amount` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '已提现金额',
  `version` int NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `user_id`(`user_id` ASC) USING BTREE,
  UNIQUE INDEX `uk_user_id`(`user_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 135 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '佣金账户表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of commission_account
-- ----------------------------
INSERT INTO `commission_account` VALUES (1, 1, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (2, 2, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (3, 3, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (4, 8, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (5, 9, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (6, 45, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (7, 46, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (8, 47, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (9, 48, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (10, 49, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (11, 50, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (12, 51, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (13, 52, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (14, 53, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (15, 54, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (16, 55, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (17, 56, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (18, 57, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (19, 58, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (20, 59, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (21, 60, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (22, 61, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (23, 62, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (24, 63, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (25, 64, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (26, 65, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (27, 66, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (28, 67, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (29, 68, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (30, 69, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (31, 70, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (32, 71, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (33, 72, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (34, 73, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (35, 74, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (36, 75, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (37, 76, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (38, 77, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (39, 82, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (40, 83, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (41, 84, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (42, 85, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (43, 86, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (44, 87, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (45, 88, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (46, 89, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (47, 90, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (48, 91, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (49, 92, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (50, 93, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (51, 94, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (52, 95, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (53, 96, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (54, 97, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (55, 102, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (56, 174, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (57, 175, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (58, 176, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (59, 177, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (60, 178, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (61, 179, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (62, 180, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (63, 181, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (64, 182, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (65, 183, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (66, 184, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (67, 185, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (68, 186, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (69, 187, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (70, 188, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (71, 189, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (72, 190, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (73, 191, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (74, 192, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (75, 193, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (76, 212, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `commission_account` VALUES (128, 213, 0.00, 0.00, 0.00, 0.00, 0, '2025-10-21 23:28:31', '2025-10-21 23:28:31');
INSERT INTO `commission_account` VALUES (129, 235, 0.00, 0.00, 0.00, 0.00, 0, '2025-11-04 21:12:27', '2025-11-04 21:12:27');
INSERT INTO `commission_account` VALUES (130, 238, 0.00, 0.00, 0.00, 0.00, 0, '2025-11-05 19:50:21', '2025-11-05 19:50:21');
INSERT INTO `commission_account` VALUES (131, 236, 0.00, 0.00, 0.00, 0.00, 0, '2025-11-05 20:41:25', '2025-11-05 20:41:25');
INSERT INTO `commission_account` VALUES (132, 241, 0.00, 0.00, 0.00, 0.00, 0, '2025-11-05 23:32:35', '2025-11-05 23:32:35');
INSERT INTO `commission_account` VALUES (133, 244, 0.00, 0.00, 0.00, 0.00, 0, '2025-11-09 08:46:34', '2025-11-09 08:46:34');
INSERT INTO `commission_account` VALUES (134, 234, 0.00, 0.00, 0.00, 0.00, 0, '2025-11-09 11:06:30', '2025-11-09 11:06:30');

-- ----------------------------
-- Table structure for commission_daily_stats
-- ----------------------------
DROP TABLE IF EXISTS `commission_daily_stats`;
CREATE TABLE `commission_daily_stats`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `stat_date` date NOT NULL COMMENT '统计日期',
  `new_referral_count` int NULL DEFAULT 0 COMMENT '新增推荐人数',
  `new_direct_referral_count` int NULL DEFAULT 0 COMMENT '新增直推人数',
  `new_indirect_referral_count` int NULL DEFAULT 0 COMMENT '新增间推人数',
  `total_commission_amount` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '当日佣金总额',
  `direct_commission_amount` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '当日直推佣金',
  `indirect_commission_amount` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '当日间推佣金',
  `settled_commission_count` int NULL DEFAULT 0 COMMENT '当日结算佣金笔数',
  `withdraw_application_count` int NULL DEFAULT 0 COMMENT '当日提现申请笔数',
  `withdraw_application_amount` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '当日提现申请金额',
  `withdraw_completed_count` int NULL DEFAULT 0 COMMENT '当日提现完成笔数',
  `withdraw_completed_amount` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '当日提现完成金额',
  `active_referrer_count` int NULL DEFAULT 0 COMMENT '活跃推荐人数',
  `avg_commission_amount` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '平均每笔佣金金额',
  `commission_conversion_rate` decimal(5, 4) NULL DEFAULT 0.0000 COMMENT '佣金转化率',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_stat_date`(`stat_date` ASC) USING BTREE COMMENT '统计日期唯一索引',
  INDEX `idx_stat_date`(`stat_date` ASC) USING BTREE COMMENT '统计日期索引'
) ENGINE = InnoDB AUTO_INCREMENT = 45 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '佣金每日统计表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of commission_daily_stats
-- ----------------------------
INSERT INTO `commission_daily_stats` VALUES (1, '2025-10-20', 0, 0, 0, 0.00, 0.00, 0.00, 0, 0, 0.00, 0, 0.00, 0, 0.00, 0.0000, '2025-10-21 01:00:01', '2025-10-21 01:00:01');
INSERT INTO `commission_daily_stats` VALUES (2, '2025-10-21', 1, 1, 0, 0.00, 0.00, 0.00, 0, 0, 0.00, 0, 0.00, 0, 0.00, 0.0000, '2025-10-22 01:00:01', '2025-10-22 01:00:01');
INSERT INTO `commission_daily_stats` VALUES (3, '2025-10-23', 0, 0, 0, 0.00, 0.00, 0.00, 0, 0, 0.00, 0, 0.00, 0, 0.00, 0.0000, '2025-10-24 01:00:01', '2025-10-24 01:00:01');
INSERT INTO `commission_daily_stats` VALUES (5, '2025-10-24', 0, 0, 0, 0.00, 0.00, 0.00, 0, 0, 0.00, 0, 0.00, 0, 0.00, 0.0000, '2025-10-25 01:00:00', '2025-10-25 01:00:00');
INSERT INTO `commission_daily_stats` VALUES (6, '2025-10-25', 0, 0, 0, 0.00, 0.00, 0.00, 0, 0, 0.00, 0, 0.00, 0, 0.00, 0.0000, '2025-10-26 01:00:00', '2025-10-26 01:00:00');
INSERT INTO `commission_daily_stats` VALUES (7, '2025-10-26', 0, 0, 0, 0.00, 0.00, 0.00, 0, 0, 0.00, 0, 0.00, 0, 0.00, 0.0000, '2025-10-27 01:00:00', '2025-10-27 01:00:00');
INSERT INTO `commission_daily_stats` VALUES (8, '2025-10-27', 0, 0, 0, 0.00, 0.00, 0.00, 0, 0, 0.00, 0, 0.00, 0, 0.00, 0.0000, '2025-10-28 01:00:00', '2025-10-28 01:00:00');
INSERT INTO `commission_daily_stats` VALUES (9, '2025-10-28', 0, 0, 0, 0.00, 0.00, 0.00, 0, 0, 0.00, 0, 0.00, 0, 0.00, 0.0000, '2025-10-29 01:00:00', '2025-10-29 01:00:00');
INSERT INTO `commission_daily_stats` VALUES (10, '2025-10-29', 0, 0, 0, 0.00, 0.00, 0.00, 0, 0, 0.00, 0, 0.00, 0, 0.00, 0.0000, '2025-10-30 01:00:00', '2025-10-30 01:00:00');
INSERT INTO `commission_daily_stats` VALUES (11, '2025-10-30', 0, 0, 0, 0.00, 0.00, 0.00, 0, 0, 0.00, 0, 0.00, 0, 0.00, 0.0000, '2025-10-31 01:00:00', '2025-10-31 01:00:00');
INSERT INTO `commission_daily_stats` VALUES (12, '2025-10-31', 0, 0, 0, 0.00, 0.00, 0.00, 0, 0, 0.00, 0, 0.00, 0, 0.00, 0.0000, '2025-11-01 01:00:00', '2025-11-01 01:00:00');
INSERT INTO `commission_daily_stats` VALUES (13, '2025-11-01', 0, 0, 0, 0.00, 0.00, 0.00, 0, 0, 0.00, 0, 0.00, 0, 0.00, 0.0000, '2025-11-02 01:00:00', '2025-11-02 01:00:00');
INSERT INTO `commission_daily_stats` VALUES (14, '2025-11-02', 0, 0, 0, 0.00, 0.00, 0.00, 0, 0, 0.00, 0, 0.00, 0, 0.00, 0.0000, '2025-11-03 01:00:00', '2025-11-03 01:00:00');
INSERT INTO `commission_daily_stats` VALUES (15, '2025-11-03', 0, 0, 0, 0.00, 0.00, 0.00, 0, 0, 0.00, 0, 0.00, 0, 0.00, 0.0000, '2025-11-04 01:00:00', '2025-11-04 01:00:00');
INSERT INTO `commission_daily_stats` VALUES (16, '2025-11-04', 1, 1, 0, 0.00, 0.00, 0.00, 0, 0, 0.00, 0, 0.00, 0, 0.00, 0.0000, '2025-11-05 01:00:00', '2025-11-05 01:00:00');
INSERT INTO `commission_daily_stats` VALUES (17, '2025-11-05', 3, 3, 0, 0.00, 0.00, 0.00, 0, 0, 0.00, 0, 0.00, 0, 0.00, 0.0000, '2025-11-06 01:00:00', '2025-11-06 01:00:00');
INSERT INTO `commission_daily_stats` VALUES (18, '2025-11-06', 0, 0, 0, 0.00, 0.00, 0.00, 0, 0, 0.00, 0, 0.00, 0, 0.00, 0.0000, '2025-11-07 01:00:00', '2025-11-07 01:00:00');
INSERT INTO `commission_daily_stats` VALUES (19, '2025-11-07', 0, 0, 0, 0.00, 0.00, 0.00, 0, 0, 0.00, 0, 0.00, 0, 0.00, 0.0000, '2025-11-08 01:00:00', '2025-11-08 01:00:00');
INSERT INTO `commission_daily_stats` VALUES (20, '2025-11-08', 0, 0, 0, 0.00, 0.00, 0.00, 0, 0, 0.00, 0, 0.00, 0, 0.00, 0.0000, '2025-11-09 01:00:01', '2025-11-09 01:00:01');
INSERT INTO `commission_daily_stats` VALUES (21, '2025-11-09', 2, 2, 0, 0.00, 0.00, 0.00, 0, 0, 0.00, 0, 0.00, 0, 0.00, 0.0000, '2025-11-10 01:00:00', '2025-11-10 01:00:00');
INSERT INTO `commission_daily_stats` VALUES (22, '2025-11-10', 0, 0, 0, 0.00, 0.00, 0.00, 0, 0, 0.00, 0, 0.00, 0, 0.00, 0.0000, '2025-11-11 01:00:00', '2025-11-11 01:00:00');
INSERT INTO `commission_daily_stats` VALUES (24, '2025-11-11', 0, 0, 0, 0.00, 0.00, 0.00, 0, 0, 0.00, 0, 0.00, 0, 0.00, 0.0000, '2025-11-12 01:00:00', '2025-11-12 01:00:00');
INSERT INTO `commission_daily_stats` VALUES (25, '2025-11-12', 0, 0, 0, 0.00, 0.00, 0.00, 0, 0, 0.00, 0, 0.00, 0, 0.00, 0.0000, '2025-11-13 01:00:00', '2025-11-13 01:00:00');
INSERT INTO `commission_daily_stats` VALUES (26, '2025-11-13', 0, 0, 0, 0.00, 0.00, 0.00, 0, 0, 0.00, 0, 0.00, 0, 0.00, 0.0000, '2025-11-14 01:00:00', '2025-11-14 01:00:00');
INSERT INTO `commission_daily_stats` VALUES (27, '2025-11-14', 0, 0, 0, 0.00, 0.00, 0.00, 0, 0, 0.00, 0, 0.00, 0, 0.00, 0.0000, '2025-11-15 01:00:00', '2025-11-15 01:00:00');
INSERT INTO `commission_daily_stats` VALUES (28, '2025-11-15', 0, 0, 0, 0.00, 0.00, 0.00, 0, 0, 0.00, 0, 0.00, 0, 0.00, 0.0000, '2025-11-16 01:00:00', '2025-11-16 01:00:00');
INSERT INTO `commission_daily_stats` VALUES (29, '2025-11-16', 0, 0, 0, 0.00, 0.00, 0.00, 0, 0, 0.00, 0, 0.00, 0, 0.00, 0.0000, '2025-11-17 01:00:00', '2025-11-17 01:00:00');
INSERT INTO `commission_daily_stats` VALUES (30, '2025-11-17', 0, 0, 0, 0.00, 0.00, 0.00, 0, 0, 0.00, 0, 0.00, 0, 0.00, 0.0000, '2025-11-18 01:00:00', '2025-11-18 01:00:00');
INSERT INTO `commission_daily_stats` VALUES (31, '2025-11-27', 0, 0, 0, 0.00, 0.00, 0.00, 0, 0, 0.00, 0, 0.00, 0, 0.00, 0.0000, '2025-11-28 01:00:00', '2025-11-28 01:00:00');
INSERT INTO `commission_daily_stats` VALUES (32, '2025-11-28', 0, 0, 0, 0.00, 0.00, 0.00, 0, 0, 0.00, 0, 0.00, 0, 0.00, 0.0000, '2025-11-29 01:00:00', '2025-11-29 01:00:00');
INSERT INTO `commission_daily_stats` VALUES (33, '2025-11-29', 0, 0, 0, 0.00, 0.00, 0.00, 0, 0, 0.00, 0, 0.00, 0, 0.00, 0.0000, '2025-11-30 01:00:00', '2025-11-30 01:00:00');
INSERT INTO `commission_daily_stats` VALUES (34, '2025-11-30', 0, 0, 0, 0.00, 0.00, 0.00, 0, 0, 0.00, 0, 0.00, 0, 0.00, 0.0000, '2025-12-01 01:00:00', '2025-12-01 01:00:00');
INSERT INTO `commission_daily_stats` VALUES (35, '2025-12-01', 0, 0, 0, 0.00, 0.00, 0.00, 0, 0, 0.00, 0, 0.00, 0, 0.00, 0.0000, '2025-12-02 01:00:00', '2025-12-02 01:00:00');
INSERT INTO `commission_daily_stats` VALUES (36, '2025-12-02', 0, 0, 0, 0.00, 0.00, 0.00, 0, 0, 0.00, 0, 0.00, 0, 0.00, 0.0000, '2025-12-03 01:00:00', '2025-12-03 01:00:00');
INSERT INTO `commission_daily_stats` VALUES (37, '2025-12-03', 0, 0, 0, 0.00, 0.00, 0.00, 0, 0, 0.00, 0, 0.00, 0, 0.00, 0.0000, '2025-12-04 01:00:00', '2025-12-04 01:00:00');
INSERT INTO `commission_daily_stats` VALUES (38, '2025-12-04', 0, 0, 0, 0.00, 0.00, 0.00, 0, 0, 0.00, 0, 0.00, 0, 0.00, 0.0000, '2025-12-05 01:00:00', '2025-12-05 01:00:00');
INSERT INTO `commission_daily_stats` VALUES (39, '2025-12-09', 0, 0, 0, 0.00, 0.00, 0.00, 0, 0, 0.00, 0, 0.00, 0, 0.00, 0.0000, '2025-12-10 01:00:00', '2025-12-10 01:00:00');
INSERT INTO `commission_daily_stats` VALUES (40, '2025-12-10', 0, 0, 0, 0.00, 0.00, 0.00, 0, 0, 0.00, 0, 0.00, 0, 0.00, 0.0000, '2025-12-11 01:00:06', '2025-12-11 01:00:06');
INSERT INTO `commission_daily_stats` VALUES (41, '2025-12-12', 0, 0, 0, 0.00, 0.00, 0.00, 0, 0, 0.00, 0, 0.00, 0, 0.00, 0.0000, '2025-12-13 00:59:59', '2025-12-13 00:59:59');
INSERT INTO `commission_daily_stats` VALUES (42, '2025-12-13', 0, 0, 0, 0.00, 0.00, 0.00, 0, 0, 0.00, 0, 0.00, 0, 0.00, 0.0000, '2025-12-14 01:00:11', '2025-12-14 01:00:11');
INSERT INTO `commission_daily_stats` VALUES (43, '2025-12-15', 0, 0, 0, 0.00, 0.00, 0.00, 0, 0, 0.00, 0, 0.00, 0, 0.00, 0.0000, '2025-12-16 01:00:01', '2025-12-16 01:00:01');
INSERT INTO `commission_daily_stats` VALUES (44, '2025-12-17', 0, 0, 0, 0.00, 0.00, 0.00, 0, 0, 0.00, 0, 0.00, 0, 0.00, 0.0000, '2025-12-18 01:00:01', '2025-12-18 01:00:01');

-- ----------------------------
-- Table structure for commission_record
-- ----------------------------
DROP TABLE IF EXISTS `commission_record`;
CREATE TABLE `commission_record`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '获得佣金的用户ID',
  `order_no` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '关联订单号',
  `source_user_id` bigint NOT NULL COMMENT '产生佣金的用户ID',
  `source_type` tinyint(1) NOT NULL COMMENT '佣金来源：1-邮件注册，2-邮件购买，3-会员升级，4-商品交易',
  `source_id` bigint NOT NULL COMMENT '来源ID（邮件ID、会员ID等）',
  `commission_type` tinyint(1) NOT NULL COMMENT '佣金类型：1-固定金额，2-百分比',
  `commission_rate` decimal(5, 4) NULL DEFAULT NULL COMMENT '佣金比例（0.0001-1.0000）',
  `base_amount` decimal(10, 2) NOT NULL COMMENT '基础金额',
  `commission_amount` decimal(10, 2) NOT NULL COMMENT '佣金金额',
  `commission_level` tinyint(1) NULL DEFAULT 1 COMMENT '佣金层级：1-一级，2-二级，3-三级',
  `status` tinyint(1) NULL DEFAULT 0 COMMENT '状态：0-待结算，1-已结算，2-已提取',
  `settle_time` datetime NULL DEFAULT NULL COMMENT '结算时间',
  `remark` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '备注',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_source_user_id`(`source_user_id` ASC) USING BTREE,
  INDEX `idx_source_type`(`source_type` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE,
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '存储商品退货记录' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of commission_record
-- ----------------------------

-- ----------------------------
-- Table structure for commission_rule
-- ----------------------------
DROP TABLE IF EXISTS `commission_rule`;
CREATE TABLE `commission_rule`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `rule_name` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '规则名称',
  `source_type` tinyint(1) NOT NULL COMMENT '佣金来源：1-邮件注册，2-邮件购买，3-会员升级，4-商品交易',
  `level` tinyint(1) NOT NULL COMMENT '佣金层级',
  `commission_type` tinyint(1) NOT NULL COMMENT '佣金类型：1-固定金额，2-百分比',
  `commission_value` decimal(10, 4) NOT NULL COMMENT '佣金值（金额或比例）',
  `min_amount` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '最小触发金额',
  `max_commission` decimal(10, 2) NULL DEFAULT NULL COMMENT '单次最大佣金金额',
  `valid_days` int NULL DEFAULT 30 COMMENT '有效期的天数',
  `status` tinyint(1) NULL DEFAULT 1 COMMENT '状态：0-禁用，1-启用',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_source_type`(`source_type` ASC) USING BTREE,
  INDEX `idx_level`(`level` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 7 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '退货规则和策略配置' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of commission_rule
-- ----------------------------
INSERT INTO `commission_rule` VALUES (1, 'Invite Register Level1', 1, 1, 1, 10.0000, 0.00, 10.00, 7, 1, '2025-09-03 11:51:53', '2025-09-03 11:51:53');
INSERT INTO `commission_rule` VALUES (2, 'Invite Register Level2', 1, 2, 1, 5.0000, 0.00, 5.00, 7, 1, '2025-09-03 11:51:53', '2025-09-03 11:51:53');
INSERT INTO `commission_rule` VALUES (3, 'Invite Purchase Level1', 2, 1, 2, 0.0500, 10.00, 100.00, 30, 1, '2025-09-03 11:51:53', '2025-09-03 11:51:53');
INSERT INTO `commission_rule` VALUES (4, 'Invite Purchase Level2', 2, 2, 2, 0.0200, 10.00, 50.00, 30, 1, '2025-09-03 11:51:53', '2025-09-03 11:51:53');
INSERT INTO `commission_rule` VALUES (5, 'Membership Upgrade Level1', 3, 1, 2, 0.1000, 50.00, 200.00, 30, 1, '2025-09-03 11:51:53', '2025-09-03 11:51:53');
INSERT INTO `commission_rule` VALUES (6, 'Membership Upgrade Level2', 3, 2, 2, 0.0500, 50.00, 100.00, 30, 1, '2025-09-03 11:51:53', '2025-09-03 11:51:53');

-- ----------------------------
-- Table structure for commission_withdraw
-- ----------------------------
DROP TABLE IF EXISTS `commission_withdraw`;
CREATE TABLE `commission_withdraw`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `withdraw_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '提现单号',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `withdraw_amount` decimal(10, 2) NOT NULL COMMENT '提现金额',
  `fee_amount` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '手续费',
  `actual_amount` decimal(10, 2) NOT NULL COMMENT '实际到账金额',
  `withdraw_type` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT 'BANK_CARD' COMMENT '提现方式：BANK_CARD-银行卡，WECHAT-微信',
  `bank_card_id` bigint NULL DEFAULT NULL COMMENT '银行卡ID',
  `account_no` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '收款账号',
  `account_name` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '收款人姓名',
  `status` tinyint NULL DEFAULT 0 COMMENT '状态：0-待审核，1-处理中，2-已完成，3-已拒绝，4-已取消',
  `audit_time` datetime NULL DEFAULT NULL COMMENT '审核时间',
  `audit_user_id` bigint NULL DEFAULT NULL COMMENT '审核人ID',
  `complete_time` datetime NULL DEFAULT NULL COMMENT '完成时间',
  `reject_reason` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '拒绝原因',
  `remark` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '备注',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '申请时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `withdraw_no`(`withdraw_no` ASC) USING BTREE,
  UNIQUE INDEX `uk_withdraw_no`(`withdraw_no` ASC) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE,
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '佣金提现表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of commission_withdraw
-- ----------------------------

-- ----------------------------
-- Table structure for customer_service_config
-- ----------------------------
DROP TABLE IF EXISTS `customer_service_config`;
CREATE TABLE `customer_service_config`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `config_key` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '配置键',
  `config_value` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL COMMENT '配置值',
  `config_type` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '配置类型',
  `description` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '描述',
  `is_enabled` tinyint NULL DEFAULT 1 COMMENT '是否启用',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_config_key`(`config_key` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '客服配置表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of customer_service_config
-- ----------------------------

-- ----------------------------
-- Table structure for customer_tag
-- ----------------------------
DROP TABLE IF EXISTS `customer_tag`;
CREATE TABLE `customer_tag`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '标签ID',
  `name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '标签名称',
  `user_id` bigint NOT NULL COMMENT '创建者ID（店主ID）',
  `description` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '标签描述',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` tinyint(1) NOT NULL DEFAULT 0 COMMENT '是否删除 0-未删除 1-已删除',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_name`(`name` ASC) USING BTREE,
  INDEX `idx_deleted`(`deleted` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 2 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '客户标签表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of customer_tag
-- ----------------------------
INSERT INTO `customer_tag` VALUES (1, '标签1-外部2', 85, NULL, '2025-10-19 17:28:59', '2025-10-19 17:28:59', 0);

-- ----------------------------
-- Table structure for customer_tag_member
-- ----------------------------
DROP TABLE IF EXISTS `customer_tag_member`;
CREATE TABLE `customer_tag_member`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `tag_id` bigint NOT NULL COMMENT '标签ID',
  `customer_id` bigint NOT NULL COMMENT '客户ID（粉丝ID）',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `deleted` tinyint(1) NOT NULL DEFAULT 0 COMMENT '是否删除 0-未删除 1-已删除',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_tag_customer`(`tag_id` ASC, `customer_id` ASC) USING BTREE,
  INDEX `idx_tag_id`(`tag_id` ASC) USING BTREE,
  INDEX `idx_customer_id`(`customer_id` ASC) USING BTREE,
  INDEX `idx_deleted`(`deleted` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 7 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '客户标签成员关联表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of customer_tag_member
-- ----------------------------
INSERT INTO `customer_tag_member` VALUES (6, 1, 82, '2025-12-15 16:26:30', 0);

-- ----------------------------
-- Table structure for dynamic_comment
-- ----------------------------
DROP TABLE IF EXISTS `dynamic_comment`;
CREATE TABLE `dynamic_comment`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `dynamic_id` bigint NOT NULL COMMENT '动态ID',
  `user_id` bigint NOT NULL COMMENT '评论用户ID',
  `parent_id` bigint NULL DEFAULT 0 COMMENT '父评论ID，0表示一级评论',
  `content` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '评论内容',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_dynamic_id`(`dynamic_id` ASC) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_parent_id`(`parent_id` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '动态评论表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of dynamic_comment
-- ----------------------------

-- ----------------------------
-- Table structure for dynamic_like
-- ----------------------------
DROP TABLE IF EXISTS `dynamic_like`;
CREATE TABLE `dynamic_like`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `dynamic_id` bigint NOT NULL COMMENT '动态ID',
  `user_id` bigint NOT NULL COMMENT '点赞用户ID',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_dynamic_user`(`dynamic_id` ASC, `user_id` ASC) USING BTREE,
  INDEX `idx_dynamic_id`(`dynamic_id` ASC) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 2 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '动态点赞表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of dynamic_like
-- ----------------------------

-- ----------------------------
-- Table structure for inbox_item
-- ----------------------------
DROP TABLE IF EXISTS `inbox_item`;
CREATE TABLE `inbox_item`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '接收用户ID',
  `sender_id` bigint NULL DEFAULT NULL COMMENT '发送用户ID，NULL表示系统消息',
  `item_type` tinyint NOT NULL COMMENT '消息类型：1-系统通知，2-订单消息，3-聊天消息，4-官方公告',
  `title` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '消息标题',
  `content` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '消息内容',
  `extra_data` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL COMMENT '扩展数据（JSON格式）',
  `related_id` varbinary(255) NULL DEFAULT NULL COMMENT '关联ID（订单ID、聊天消息ID等）',
  `is_read` tinyint NOT NULL DEFAULT 0 COMMENT '是否已读：0-未读，1-已读',
  `priority` tinyint NOT NULL DEFAULT 1 COMMENT '优先级：1-普通，2-重要，3-紧急',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `read_time` datetime NULL DEFAULT NULL COMMENT '阅读时间',
  `expire_time` datetime NULL DEFAULT NULL COMMENT '过期时间',
  `biz_type` tinyint NOT NULL COMMENT '业务类型：1系统2订单3动态4私信',
  `biz_id` bigint NULL DEFAULT NULL COMMENT '业务ID',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_sender_id`(`sender_id` ASC) USING BTREE,
  INDEX `idx_item_type`(`item_type` ASC) USING BTREE,
  INDEX `idx_is_read`(`is_read` ASC) USING BTREE,
  INDEX `idx_priority`(`priority` ASC) USING BTREE,
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1981341785514475521 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '信箱消息表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of inbox_item
-- ----------------------------
INSERT INTO `inbox_item` VALUES (1980623689849675776, 212, NULL, 2, '订单状态更新', '您的订单 O17610417961936468 已完成', NULL, NULL, 0, 2, '2025-10-21 21:14:21', NULL, NULL, 0, NULL);
INSERT INTO `inbox_item` VALUES (1980623690432684032, 85, NULL, 2, '订单状态更新', '您的订单 O17610417961936468 已完成', NULL, NULL, 1, 2, '2025-10-21 21:14:21', '2025-10-23 22:42:17', NULL, 0, NULL);
INSERT INTO `inbox_item` VALUES (1980643094054768640, 85, NULL, 2, '订单状态更新', '您的订单 O17610570220315457 已完成', NULL, NULL, 1, 2, '2025-10-21 22:31:27', '2025-10-23 22:42:16', NULL, 0, NULL);
INSERT INTO `inbox_item` VALUES (1980643094600028160, 212, NULL, 2, '订单状态更新', '您的订单 O17610570220315457 已完成', NULL, NULL, 0, 2, '2025-10-21 22:31:27', NULL, NULL, 0, NULL);
INSERT INTO `inbox_item` VALUES (1980848040192741376, 212, NULL, 2, '订单状态更新', '您的订单 O17611011476263559 已完成', NULL, NULL, 0, 2, '2025-10-22 12:05:50', NULL, NULL, 0, NULL);
INSERT INTO `inbox_item` VALUES (1980848040679280640, 85, NULL, 2, '订单状态更新', '您的订单 O17611011476263559 已完成', NULL, NULL, 1, 2, '2025-10-22 12:05:50', '2025-10-23 22:42:28', NULL, 0, NULL);
INSERT INTO `inbox_item` VALUES (1980849258734522368, 212, NULL, 2, '订单状态更新', '您的订单 O17610640875059734 已完成', NULL, NULL, 0, 2, '2025-10-22 12:10:40', NULL, NULL, 0, NULL);
INSERT INTO `inbox_item` VALUES (1980849259258810368, 85, NULL, 2, '订单状态更新', '您的订单 O17610640875059734 已完成', NULL, NULL, 1, 2, '2025-10-22 12:10:40', '2025-10-23 22:42:39', NULL, 0, NULL);
INSERT INTO `inbox_item` VALUES (1980984999493910528, 212, NULL, 2, '订单状态更新', '您的订单 O17611385337758237 已完成', NULL, NULL, 0, 2, '2025-10-22 21:10:03', NULL, NULL, 0, NULL);
INSERT INTO `inbox_item` VALUES (1980985000051752960, 85, NULL, 2, '订单状态更新', '您的订单 O17611385337758237 已完成', NULL, NULL, 1, 2, '2025-10-22 21:10:04', '2025-10-23 22:41:54', NULL, 0, NULL);
INSERT INTO `inbox_item` VALUES (1980988683359502336, 212, NULL, 2, '订单状态更新', '您的订单 O17611394197674973 已完成', NULL, NULL, 0, 2, '2025-10-22 21:24:42', NULL, NULL, 0, NULL);
INSERT INTO `inbox_item` VALUES (1980988683887984640, 85, NULL, 2, '订单状态更新', '您的订单 O17611394197674973 已完成', NULL, NULL, 1, 2, '2025-10-22 21:24:42', '2025-10-23 22:41:53', NULL, 0, NULL);
INSERT INTO `inbox_item` VALUES (1981341784847581184, 85, NULL, 2, '订单状态更新', '您的订单 O17612236654943539 状态更新为 待发货', NULL, 0x4F3137363132323336363534393433353339, 1, 2, '2025-10-23 20:47:48', '2025-10-23 22:34:23', NULL, 0, NULL);
INSERT INTO `inbox_item` VALUES (1981341785514475520, 85, NULL, 2, '订单状态更新', '您的订单 O17612236654943539 状态更新为 待发货', NULL, 0x4F3137363132323336363534393433353339, 1, 2, '2025-10-23 20:47:48', '2025-10-23 22:34:30', NULL, 0, NULL);

-- ----------------------------
-- Table structure for invite_relation
-- ----------------------------
DROP TABLE IF EXISTS `invite_relation`;
CREATE TABLE `invite_relation`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '涓婚敭ID',
  `inviter_id` bigint NOT NULL COMMENT '閭??浜虹敤鎴稩D',
  `invitee_id` bigint NOT NULL COMMENT '琚?個璇蜂汉鐢ㄦ埛ID',
  `invite_code` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '閭??鐮',
  `invite_channel` tinyint(1) NULL DEFAULT 1 COMMENT '閭??娓犻亾锛?-鍒嗕韩閾炬帴锛?-浜岀淮鐮侊紝3-鐩存帴杈撳叆',
  `level` tinyint(1) NULL DEFAULT 1 COMMENT '閭??灞傜骇锛?-鐩存帴閭??锛?-闂存帴閭??',
  `status` tinyint(1) NULL DEFAULT 1 COMMENT '鐘舵?锛?-鏃犳晥锛?-鏈夋晥',
  `register_time` datetime NULL DEFAULT NULL COMMENT '琚?個璇蜂汉娉ㄥ唽鏃堕棿',
  `first_order_time` datetime NULL DEFAULT NULL COMMENT '棣栨?涓嬪崟鏃堕棿',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '鍒涘缓鏃堕棿',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '鏇存柊鏃堕棿',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_invitee`(`invitee_id` ASC) USING BTREE,
  INDEX `idx_inviter_id`(`inviter_id` ASC) USING BTREE,
  INDEX `idx_invite_code`(`invite_code` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE,
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '邮件联系人关系' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of invite_relation
-- ----------------------------

-- ----------------------------
-- Table structure for merchant_account
-- ----------------------------
DROP TABLE IF EXISTS `merchant_account`;
CREATE TABLE `merchant_account`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL,
  `channel` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `merchant_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `rate_plan` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL,
  `status` tinyint NULL DEFAULT 1,
  `config_json` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL,
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_channel_mch`(`channel` ASC, `merchant_no` ASC) USING BTREE,
  INDEX `idx_user_channel`(`user_id` ASC, `channel` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '支付渠道商户配置' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of merchant_account
-- ----------------------------

-- ----------------------------
-- Table structure for merchant_attachment
-- ----------------------------
DROP TABLE IF EXISTS `merchant_attachment`;
CREATE TABLE `merchant_attachment`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `apply_no` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `type` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `uri` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `hash` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL,
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_apply_type`(`apply_no` ASC, `type` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '进件申请的附件文件' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of merchant_attachment
-- ----------------------------

-- ----------------------------
-- Table structure for merchant_onboard
-- ----------------------------
DROP TABLE IF EXISTS `merchant_onboard`;
CREATE TABLE `merchant_onboard`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `apply_no` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `user_id` bigint NOT NULL,
  `merchant_type` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `merchant_name` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `short_name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL,
  `mcc` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `province` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL,
  `city` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL,
  `district` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL,
  `address` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL,
  `status` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'SUBMITTED',
  `channel_mask` int NULL DEFAULT 0,
  `reject_reason` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL,
  `reject_reason_code` varchar(300) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT 'reject_reason_code',
  `merchant_no` varchar(300) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '商户号',
  `huifu_id` varchar(300) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '商户号（斗拱）',
  `reviewer_id` bigint NULL DEFAULT NULL COMMENT '审核人id',
  `reviewer_Name` varchar(300) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '审核人姓名',
  `review_Time` datetime NULL DEFAULT NULL COMMENT '审核时间',
  `review_Comment` int NULL DEFAULT NULL COMMENT '审核备注',
  `status_Change_Time` datetime NULL DEFAULT NULL COMMENT '上次状态变更时间',
  `supplement_Count` int NULL DEFAULT NULL COMMENT '补件次数',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_apply_no`(`apply_no` ASC) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 4 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '进件申请的主要信息' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of merchant_onboard
-- ----------------------------
INSERT INTO `merchant_onboard` VALUES (3, 'ONB1975904395877896192', 94, 'INDIVIDUAL', '张红艳', 'admin', 'H5311L', '110000', '110100', '110106', '甘肃省民乐县民联乡苏庄村一组', 'SUBMITTED', 0, NULL, NULL, 'M1975904395877896193', '6666000180001368', NULL, NULL, NULL, NULL, NULL, NULL, '2025-10-08 20:41:33', '2025-10-09 23:23:39');

-- ----------------------------
-- Table structure for merchant_onboard_detail
-- ----------------------------
DROP TABLE IF EXISTS `merchant_onboard_detail`;
CREATE TABLE `merchant_onboard_detail`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `apply_no` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `version` int NOT NULL DEFAULT 1,
  `payload_json` longtext CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL,
  `result_json` longtext CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL COMMENT '返回数据存储',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_apply_no`(`apply_no` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 4 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '进件申请的详细信息（JSON格式存储）' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of merchant_onboard_detail
-- ----------------------------
INSERT INTO `merchant_onboard_detail` VALUES (3, 'ONB1975904395877896192', 1, '{\"shortName\":\"张红艳\",\"reqSeqId\":\"1759927161700snwgns140\",\"reqDate\":\"20251008\",\"upperHuifuId\":\"6666000169961295\",\"regName\":\"张红艳\",\"mcc\":\"H5311L\",\"sceneType\":\"ALL\",\"provId\":\"110000\",\"areaId\":\"110100\",\"districtId\":\"110106\",\"detailAddr\":\"甘肃省民乐县民联乡苏庄村一组\",\"legalCertNo\":\"620722200603221848\",\"legalCertBeginDate\":\"20250530\",\"legalCertValidityType\":\"0\",\"legalCertEndDate\":\"20350530\",\"legalAddr\":\"甘肃省民乐县民联乡苏庄村一组\",\"legalCertBackPic\":\"https://123.wwyxc.cn/api/files/pictures/2025/10/07/4d3f4c533dd241ba911c88fd98489472.jpg\",\"legalCertFrontPic\":\"https://123.wwyxc.cn/api/files/pictures/2025/10/07/80656ec736d34e888f56a26152b0b700.jpg\",\"contactMobileNo\":\"15160852147\",\"contactEmail\":\"15160852147@qq.com\",\"cardInfo\":{\"branchCode\":\"1234\",\"certNo\":\"\",\"certType\":\"00\",\"areaId\":\"110100\",\"cardName\":\"张红艳\",\"certEndDate\":\"\",\"cardType\":\"0\",\"cardNo\":\"6228480897106541575\",\"provId\":\"110000\"},\"settleCardFrontPic\":\"https://123.wwyxc.cn/api/files/pictures/2025/10/07/6ccbcba2cf394e698f0950c66bb63afb.jpg\",\"loginName\":\"admin\",\"storeHeaderPic\":\"https://123.wwyxc.cn/api/files/pictures/2025/10/07/a7f07fdf9642414593b844629c798b8a.jpg\",\"storeIndoorPic\":\"https://123.wwyxc.cn/api/files/pictures/2025/10/07/e267e02309b345a18029ee9fa3063d5c.jpg\",\"storeCashierDeskPic\":\"https://123.wwyxc.cn/api/files/pictures/2025/10/07/b7c85b94c76248839f3cae21a8cb63b9.jpg\",\"merchantType\":\"INDIVIDUAL\",\"applyNo\":\"ONB1975899369512026112\",\"region\":[\"北京市\",\"北京市\",\"丰台区\"]}', '{\"token_no\":\"10059017084\",\"resp_desc\":\"成功\",\"resp_code\":\"00000000\",\"huifu_id\":\"6666000180059573\"}', '2025-10-08 20:41:33');

-- ----------------------------
-- Table structure for message_info
-- ----------------------------
DROP TABLE IF EXISTS `message_info`;
CREATE TABLE `message_info`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '接收用户ID',
  `sender_id` bigint NOT NULL DEFAULT 0 COMMENT '发送用户ID，0表示系统消息',
  `message_type` tinyint NOT NULL COMMENT '消息类型：1-系统通知，2-订单消息，3-聊天消息，4-官方公告',
  `title` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '消息标题',
  `content` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '消息内容',
  `is_read` tinyint NOT NULL DEFAULT 0 COMMENT '是否已读：0-未读，1-已读',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `read_time` datetime NULL DEFAULT NULL COMMENT '阅读时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_sender_id`(`sender_id` ASC) USING BTREE,
  INDEX `idx_message_type`(`message_type` ASC) USING BTREE,
  INDEX `idx_is_read`(`is_read` ASC) USING BTREE,
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 28 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '消息信息表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of message_info
-- ----------------------------

-- ----------------------------
-- Table structure for migration_log
-- ----------------------------
DROP TABLE IF EXISTS `migration_log`;
CREATE TABLE `migration_log`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `version` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `description` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL,
  `script_name` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL,
  `status` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL,
  `execute_time` datetime NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `idx_version`(`version` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 4 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '数据库迁移日志表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of migration_log
-- ----------------------------
INSERT INTO `migration_log` VALUES (1, 'V1.5.0', 'Ultimate Fix for ht_db_test: Add all missing fields', 'V1.5.0__Fix_ht_db_test.sql', 'SUCCESS', '2025-12-05 22:29:52');
INSERT INTO `migration_log` VALUES (2, 'V1.6.0', 'Fix sys_product missing fields: category_id, main_image', 'V1.6.0__Fix_sys_product_missing_fields.sql', 'SUCCESS', '2025-12-06 09:32:02');
INSERT INTO `migration_log` VALUES (3, 'V1.7.0', 'Comprehensive Fix: bank_card, sys_product fields, and 8 missing tables', 'V1.7.0__Comprehensive_Database_Fix.sql', 'SUCCESS', '2025-12-06 10:00:14');

-- ----------------------------
-- Table structure for operation_log
-- ----------------------------
DROP TABLE IF EXISTS `operation_log`;
CREATE TABLE `operation_log`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `module` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '模块',
  `operation` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '操作',
  `user_id` bigint NULL DEFAULT NULL COMMENT '用户ID',
  `username` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '用户名',
  `content` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '操作内容',
  `ip` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT 'IP地址',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_module`(`module` ASC) USING BTREE,
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '操作日志表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of operation_log
-- ----------------------------

-- ----------------------------
-- Table structure for order_info
-- ----------------------------
DROP TABLE IF EXISTS `order_info`;
CREATE TABLE `order_info`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `order_type` int NULL DEFAULT NULL COMMENT '订单类型 1.商品 2.会员 3.代理商',
  `order_no` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '订单号',
  `user_id` bigint NOT NULL COMMENT '买家用户ID',
  `seller_id` bigint NOT NULL COMMENT '卖家用户ID',
  `product_id` bigint NOT NULL COMMENT '商品ID',
  `product_name` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '商品名称',
  `product_image` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '商品图片',
  `product_spec` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '商品规格',
  `quantity` int NOT NULL COMMENT '购买数量',
  `unit_price` decimal(10, 2) NOT NULL COMMENT '单价',
  `total_amount` decimal(10, 2) NOT NULL COMMENT '总金额',
  `pay_order_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '鏀?粯璁㈠崟鍙',
  `pay_method` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '鏀?粯鏂瑰紡',
  `pay_status` tinyint NULL DEFAULT 0 COMMENT '鏀?粯鐘舵?锛?-鏈?敮浠橈紝1-宸叉敮浠橈紝2-閮ㄥ垎閫??锛?-鍏ㄩ?閫??',
  `refund_amount` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '宸查?娆鹃噾棰',
  `refund_time` datetime NULL DEFAULT NULL COMMENT '閫??瀹屾垚鏃堕棿',
  `order_status` tinyint(1) NULL DEFAULT 0 COMMENT '  // 0-待付款，1-已付款，2-付款失败，3-待发货，4-待收货，5-已完成，6-已取消，7-退款中，8-已退款，9-部分退款',
  `pay_time` datetime NULL DEFAULT NULL COMMENT '支付时间',
  `ship_time` datetime NULL DEFAULT NULL COMMENT '发货时间',
  `receive_time` datetime NULL DEFAULT NULL COMMENT '收货时间',
  `cancel_time` datetime NULL DEFAULT NULL COMMENT '取消时间',
  `cancel_reason` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '取消原因',
  `address_id` bigint NULL DEFAULT NULL COMMENT '收货地址ID',
  `receiver_info` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL COMMENT '收货人信息，JSON格式',
  `remark` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL COMMENT '订单备注（JSON格式，包含退款信息、退货物流信息等）',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` tinyint(1) NULL DEFAULT 0 COMMENT '逻辑删除标识：0-未删除，1-已删除',
  `logistics_company` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '物流公司（单包裹）',
  `tracking_no` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '运单号',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_order_no`(`order_no` ASC) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_seller_id`(`seller_id` ASC) USING BTREE,
  INDEX `idx_order_status`(`order_status` ASC) USING BTREE,
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE,
  INDEX `idx_pay_order_no`(`pay_order_no` ASC) USING BTREE,
  INDEX `idx_pay_status`(`pay_status` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 154 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '订单信息表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of order_info
-- ----------------------------
INSERT INTO `order_info` VALUES (1, 1, 'O17567355093829', 8, 9, 1, '演示商品A', '/static/default-goods.png', '颜色:白|尺码:L', 1, 59.90, 259.90, NULL, NULL, 0, 0.00, NULL, 3, '2025-08-31 22:05:09', NULL, NULL, NULL, NULL, 1, '{\"name\":\"张三\",\"phone\":\"13800000001\",\"province\":\"江苏省\",\"city\":\"南京市\",\"area\":\"鼓楼区\",\"address\":\"中央路100号\"}', '历史订单示例', '2025-09-01 22:05:09', '2025-10-01 09:23:52', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (2, 1, 'SO202509020001', 2, 31, 1, '纯棉T恤 男款', NULL, NULL, 2, 79.90, 159.80, NULL, NULL, 0, 0.00, NULL, 3, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, '2025-08-23 12:13:50', '2025-10-01 09:23:52', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (3, 1, 'SO202509020002', 3, 32, 2, '运动跑鞋', NULL, NULL, 1, 399.00, 399.00, NULL, NULL, 0, 0.00, NULL, 1, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, '2025-08-28 12:13:50', '2025-10-01 09:23:51', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (7, 2, 'O17592910539215483', 94, 0, 0, 'Boos', NULL, NULL, 1, 38.00, 0.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-云相册', '2025-10-01 11:57:34', '2025-10-01 11:57:34', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (8, 2, 'O17592915158463394', 94, 0, 0, 'Boos', NULL, NULL, 1, 38.00, 0.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-云相册', '2025-10-01 12:05:16', '2025-10-01 12:05:16', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (9, 2, 'O17592915295125859', 94, 0, 0, 'Boos', NULL, NULL, 1, 38.00, 0.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-云相册', '2025-10-01 12:05:30', '2025-10-01 12:05:30', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (10, 2, 'O17592916165748097', 94, 0, 0, 'Boos', NULL, NULL, 1, 38.00, 0.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-云相册', '2025-10-01 12:06:57', '2025-10-01 12:06:57', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (11, 2, 'O17592916765843398', 94, 0, 0, 'Boos', NULL, NULL, 1, 38.00, 0.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-云相册', '2025-10-01 12:07:57', '2025-10-01 12:07:57', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (12, 2, 'O17592917781188978', 94, 0, 0, 'Boos', NULL, NULL, 1, 38.00, 0.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-云相册', '2025-10-01 12:09:38', '2025-10-01 12:09:38', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (13, 2, 'O17592918177527384', 94, 0, 0, 'Boos', NULL, NULL, 1, 38.00, 0.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-云相册', '2025-10-01 12:10:18', '2025-10-01 12:10:18', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (14, 2, 'O17592918279821722', 94, 0, 0, 'Boos', NULL, NULL, 1, 38.00, 0.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-云相册', '2025-10-01 12:10:28', '2025-10-01 12:10:28', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (15, 2, 'O17592919490832791', 94, 0, 0, 'Boos', NULL, NULL, 1, 38.00, 0.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-云相册', '2025-10-01 12:12:29', '2025-10-01 12:12:29', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (16, 2, 'O17592920070164132', 94, 0, 0, 'Boos', NULL, NULL, 1, 38.00, 0.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-云相册', '2025-10-01 12:13:27', '2025-10-01 12:13:27', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (17, 2, 'O17592920402694394', 94, 0, 0, 'Boos', NULL, NULL, 1, 38.00, 0.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-云相册', '2025-10-01 12:14:00', '2025-10-01 12:14:00', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (18, 2, 'O17592920458428523', 94, 0, 0, 'Boos', NULL, NULL, 1, 38.00, 0.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-云相册', '2025-10-01 12:14:06', '2025-10-01 12:14:06', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (19, 2, 'O17592940191226240', 94, 0, 0, 'Boos', NULL, NULL, 1, 38.00, 0.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-云相册', '2025-10-01 12:46:59', '2025-10-01 12:46:59', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (20, 2, 'O17592940267895090', 94, 0, 0, 'Boos', NULL, NULL, 1, 38.00, 0.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-云相册', '2025-10-01 12:47:07', '2025-10-01 12:47:07', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (21, 2, 'O17592946140949809', 94, 0, 0, 'Boos', NULL, NULL, 1, 38.00, 0.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-云相册', '2025-10-01 12:56:54', '2025-10-01 12:56:54', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (22, 2, 'O17592947547369868', 94, 0, 0, 'Boos', NULL, NULL, 1, 38.00, 0.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-云相册', '2025-10-01 12:59:15', '2025-10-01 12:59:15', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (23, 2, 'O17592949522688903', 94, 0, 0, 'Boos', NULL, NULL, 1, 38.00, 0.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-云相册', '2025-10-01 13:02:32', '2025-10-01 13:02:32', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (24, 2, 'O17592951534407123', 94, 0, 0, 'Boos', NULL, NULL, 1, 38.00, 0.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-云相册', '2025-10-01 13:05:53', '2025-10-01 13:05:53', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (25, 2, 'O17592952090094493', 94, 0, 0, 'Boos', NULL, NULL, 1, 38.00, 0.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-云相册', '2025-10-01 13:06:49', '2025-10-01 13:06:49', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (26, 2, 'O17592957496994237', 94, 0, 0, 'Boos', NULL, NULL, 1, 38.00, 38.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-云相册', '2025-10-01 13:15:50', '2025-10-01 13:15:50', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (27, 2, 'O17592965040567326', 94, 0, 0, 'Boos', NULL, NULL, 1, 38.00, 38.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-云相册', '2025-10-01 13:28:24', '2025-10-01 13:28:24', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (28, 2, 'O17592968242202325', 94, 0, 0, 'Boos', NULL, NULL, 1, 38.00, 38.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-云相册', '2025-10-01 13:33:44', '2025-10-01 13:33:44', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (29, 2, 'O17592971008707211', 94, 0, 0, 'Boos', NULL, NULL, 1, 38.00, 38.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-云相册', '2025-10-01 13:38:21', '2025-10-01 13:38:21', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (30, 2, 'O17592974198114329', 94, 0, 0, 'Boos', NULL, NULL, 1, 38.00, 38.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-云相册', '2025-10-01 13:43:40', '2025-10-01 13:43:40', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (31, 2, 'O17592974682434713', 94, 0, 0, 'Boos', NULL, NULL, 1, 38.00, 38.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-云相册', '2025-10-01 13:44:28', '2025-10-01 13:44:28', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (32, 2, 'O17592975252663084', 94, 0, 0, 'Boos', NULL, NULL, 1, 38.00, 38.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-云相册', '2025-10-01 13:45:25', '2025-10-01 13:45:25', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (33, 2, 'O17592976648381669', 94, 0, 0, 'Boos', NULL, NULL, 1, 38.00, 38.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-云相册', '2025-10-01 13:47:45', '2025-10-01 13:47:45', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (34, 2, 'O17592976783409019', 94, 0, 0, 'Boos', NULL, NULL, 1, 38.00, 38.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-云相册', '2025-10-01 13:47:58', '2025-10-01 13:47:58', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (35, 2, 'O17592977444292473', 94, 0, 0, 'Boos', NULL, NULL, 1, 38.00, 38.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-云相册', '2025-10-01 13:49:04', '2025-10-01 13:49:04', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (36, 2, 'O17592977791573800', 94, 0, 0, 'Boos', NULL, NULL, 1, 38.00, 38.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-云相册', '2025-10-01 13:49:39', '2025-10-01 13:49:39', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (37, 2, 'O17592980298265190', 94, 0, 0, 'Boos', NULL, NULL, 1, 38.00, 38.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-云相册', '2025-10-01 13:53:50', '2025-10-01 13:53:50', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (38, 2, 'O17592987256488803', 94, 0, 1, 'Boos', NULL, NULL, 1, 108.00, 108.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-商城版', '2025-10-01 14:05:26', '2025-10-01 14:05:26', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (39, 2, 'O17592987965559989', 94, 0, 0, 'Boos', NULL, NULL, 1, 38.00, 38.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-云相册', '2025-10-01 14:06:37', '2025-10-01 14:06:37', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (40, 2, 'O17592989060953089', 94, 0, 0, 'Boos', NULL, NULL, 1, 38.00, 38.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-云相册', '2025-10-01 14:08:26', '2025-10-01 14:08:26', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (41, 2, 'O17592992928343910', 94, 0, 0, 'Boos', NULL, NULL, 1, 38.00, 38.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-云相册', '2025-10-01 14:14:53', '2025-10-01 14:14:53', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (42, 2, 'O17593011182064769', 94, 0, 0, 'Boos', NULL, NULL, 1, 0.01, 0.01, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-云相册', '2025-10-01 14:45:18', '2025-10-01 14:45:18', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (43, 2, 'O17593025182204103', 94, 0, 0, 'Boos', NULL, NULL, 1, 0.01, 0.01, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-云相册', '2025-10-01 15:08:38', '2025-10-01 15:08:38', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (44, 2, 'O17597306615014949', 94, 0, 0, 'Boos', NULL, NULL, 1, 38.00, 38.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-云相册', '2025-10-06 14:04:22', '2025-10-06 14:04:22', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (45, 2, 'O17597306980204761', 94, 0, 0, 'Boos', NULL, NULL, 1, 38.00, 38.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-云相册', '2025-10-06 14:04:58', '2025-10-06 14:04:58', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (46, 2, 'O17597307080042946', 94, 0, 0, 'Boos', NULL, NULL, 1, 38.00, 38.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-云相册', '2025-10-06 14:05:08', '2025-10-06 14:05:08', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (47, 2, 'O17597367618016617', 94, 0, 0, 'Boos', NULL, NULL, 1, 45.00, 45.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-undefined', '2025-10-06 15:46:02', '2025-10-06 15:46:02', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (48, 2, 'O17597582013919632', 94, 0, 2, 'Boos', NULL, NULL, 1, 45.00, 45.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-月度会员', '2025-10-06 21:43:21', '2025-10-06 21:43:21', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (49, 3, 'O17597582162005938', 94, 0, 5, 'Boos', NULL, NULL, 1, 4.00, 4.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '代理商-测试', '2025-10-06 21:43:36', '2025-10-06 21:43:36', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (50, 2, 'O17598059798139076', 94, 0, 2, 'Boos', NULL, NULL, 1, 45.00, 45.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-月度会员', '2025-10-07 10:59:40', '2025-10-07 10:59:40', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (51, 2, 'O17598059852115824', 94, 0, 2, 'Boos', NULL, NULL, 1, 45.00, 45.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-月度会员', '2025-10-07 10:59:45', '2025-10-07 10:59:45', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (52, 3, 'O17598063704183302', 85, 0, 5, 'Boos', NULL, NULL, 1, 4.00, 4.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '代理商-测试', '2025-10-07 11:06:10', '2025-10-07 11:06:10', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (53, 2, 'O17598063920321834', 85, 0, 2, 'Boos', NULL, NULL, 1, 45.00, 45.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-月度会员', '2025-10-07 11:06:32', '2025-10-07 11:06:32', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (54, 2, 'O17598071987555208', 82, 0, 3, 'Boos', NULL, NULL, 1, 120.00, 120.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-季度会员', '2025-10-07 11:19:59', '2025-10-07 11:19:59', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (55, 2, 'O17598072070115086', 82, 0, 2, 'Boos', NULL, NULL, 1, 45.00, 45.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-月度会员', '2025-10-07 11:20:07', '2025-10-07 11:20:07', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (56, 3, 'O17598072350123899', 82, 0, 5, 'Boos', NULL, NULL, 1, 4.00, 4.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '代理商-测试', '2025-10-07 11:20:35', '2025-10-07 11:20:35', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (57, 3, 'O17598072429997005', 82, 0, 5, 'Boos', NULL, NULL, 1, 4.00, 4.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '代理商-测试', '2025-10-07 11:20:43', '2025-10-07 11:20:43', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (58, 3, 'O17598072516959464', 82, 0, 5, 'Boos', NULL, NULL, 1, 4.00, 4.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '代理商-测试', '2025-10-07 11:20:52', '2025-10-07 11:20:52', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (59, 2, 'O17598073297102973', 82, 0, 2, 'Boos', NULL, NULL, 1, 45.00, 45.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-月度会员', '2025-10-07 11:22:10', '2025-10-07 11:22:10', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (60, 2, 'O17598095115739786', 82, 0, 2, 'Boos', NULL, NULL, 1, 45.00, 45.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-月度会员', '2025-10-07 11:58:32', '2025-10-07 11:58:32', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (61, 3, 'O17598095346229673', 82, 0, 5, 'Boos', NULL, NULL, 1, 4.00, 4.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '代理商-测试', '2025-10-07 11:58:55', '2025-10-07 11:58:55', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (62, 2, 'O17598121736239793', 82, 0, 2, 'Boos', NULL, NULL, 1, 45.00, 45.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-月度会员', '2025-10-07 12:42:54', '2025-10-07 12:42:54', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (63, 2, 'O17598121785475372', 82, 0, 5, 'Boos', NULL, NULL, 1, 1000.00, 1000.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-vip会员', '2025-10-07 12:42:59', '2025-10-07 12:42:59', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (64, 3, 'O17598121853313302', 82, 0, 5, 'Boos', NULL, NULL, 1, 4.00, 4.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '代理商-测试', '2025-10-07 12:43:05', '2025-10-07 12:43:05', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (65, 2, 'O17598230711591847', 94, 0, 2, 'Boos', NULL, NULL, 1, 45.00, 45.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-月度会员', '2025-10-07 15:44:31', '2025-10-07 15:44:31', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (66, 2, 'O17598232310093059', 94, 0, 2, 'Boos', NULL, NULL, 1, 0.01, 0.01, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-月度会员', '2025-10-07 15:47:11', '2025-10-07 15:47:11', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (67, 3, 'O17598273397895532', 82, 0, 5, 'Boos', NULL, NULL, 1, 4.00, 4.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '代理商-测试', '2025-10-07 16:55:40', '2025-10-07 16:55:40', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (68, 2, 'O17598273466305457', 82, 0, 2, 'Boos', NULL, NULL, 1, 0.01, 0.01, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-月度会员', '2025-10-07 16:55:47', '2025-10-07 16:55:47', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (69, 2, 'O17598312724421877', 82, 0, 2, 'Boos', NULL, NULL, 1, 0.01, 0.01, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-月度会员', '2025-10-07 18:01:12', '2025-10-07 18:01:12', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (70, 2, 'O17598370275134358', 82, 0, 2, 'Boos', NULL, NULL, 1, 0.01, 0.01, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-月度会员', '2025-10-07 19:37:08', '2025-10-07 19:37:08', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (71, 3, 'O17598722655491946', 82, 0, 5, 'Boos', NULL, NULL, 1, 4.00, 4.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '代理商-测试', '2025-10-08 05:24:26', '2025-10-08 05:24:26', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (72, 2, 'O17598733812209072', 82, 0, 2, 'Boos', NULL, NULL, 1, 0.01, 0.01, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-月度会员', '2025-10-08 05:43:01', '2025-10-08 05:43:01', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (73, 3, 'O17598733918674016', 82, 0, 5, 'Boos', NULL, NULL, 1, 4.00, 4.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '代理商-测试', '2025-10-08 05:43:12', '2025-10-08 05:43:12', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (74, 2, 'O17599068211962631', 82, 0, 2, 'Boos', NULL, NULL, 1, 0.01, 0.01, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-月度会员', '2025-10-08 15:00:21', '2025-10-08 15:00:21', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (75, 2, 'O17599068289262814', 82, 0, 2, 'Boos', NULL, NULL, 1, 0.01, 0.01, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-月度会员', '2025-10-08 15:00:29', '2025-10-08 15:00:29', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (76, 2, 'O17599257023715483', 82, 0, 2, 'Boos', NULL, NULL, 1, 0.01, 0.01, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-月度会员', '2025-10-08 20:15:02', '2025-10-08 20:15:02', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (77, 2, 'O17599498642683388', 82, 0, 2, 'Boos', NULL, NULL, 1, 0.01, 0.01, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-月度会员', '2025-10-09 02:57:44', '2025-10-09 02:57:44', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (79, 2, 'O17599595137192729', 82, 0, 5, 'Boos', NULL, NULL, 1, 1000.00, 1000.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-vip会员', '2025-10-09 05:38:34', '2025-10-09 05:38:34', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (80, 2, 'O17601900879979874', 188, 0, 2, 'Boos', NULL, NULL, 1, 0.01, 0.01, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-月度会员', '2025-10-11 21:41:28', '2025-10-11 21:41:28', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (81, 2, 'O17602760202664818', 82, 0, 3, 'Boos', NULL, NULL, 1, 120.00, 120.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-季度会员', '2025-10-12 21:33:40', '2025-10-12 21:33:40', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (82, 2, 'O17605334984132174', 193, 0, 2, 'Boos', NULL, NULL, 1, 0.01, 0.01, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-月度会员', '2025-10-15 21:04:58', '2025-10-15 21:04:58', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (83, 3, 'O17605335297937293', 193, 0, 5, 'Boos', NULL, NULL, 1, 4.00, 4.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '代理商-测试123', '2025-10-15 21:05:30', '2025-10-15 21:05:30', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (84, 2, 'O17605509750311938', 82, 0, 3, 'Boos', NULL, NULL, 1, 120.00, 120.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-季度会员', '2025-10-16 01:56:15', '2025-10-16 01:56:15', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (85, 2, 'O17605509855588978', 82, 0, 2, 'Boos', NULL, NULL, 1, 0.01, 0.01, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-月度会员', '2025-10-16 01:56:26', '2025-10-16 01:56:26', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (86, 2, 'O17605509913674234', 82, 0, 2, 'Boos', NULL, NULL, 1, 0.01, 0.01, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-月度会员', '2025-10-16 01:56:31', '2025-10-16 01:56:31', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (87, 2, 'O17605530126249259', 82, 0, 2, 'Boos', NULL, NULL, 1, 0.01, 0.01, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-月度会员', '2025-10-16 02:30:13', '2025-10-16 02:30:13', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (88, 2, 'O17608805804092664', 82, 0, 2, 'Boos', NULL, NULL, 1, 1.00, 1.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-月度会员', '2025-10-19 21:29:40', '2025-10-19 21:29:40', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (89, 1, 'O17608823033412795', 85, 85, 97, '哈哈哈哈', '[]', '黑色 / 36', 1, 10.00, 10.00, NULL, NULL, 0, 0.00, NULL, 3, '2025-10-20 09:48:28', NULL, NULL, NULL, NULL, 15, '{\"name\":\"炸怀镇112\",\"phone\":\"2123\",\"province\":\"北京市\",\"city\":\"市辖区\",\"area\":\"丰台区\",\"address\":\"大大实打实\"}', '', '2025-10-19 21:58:23', '2025-10-20 09:48:28', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (90, 1, 'O17608834250744275', 85, 85, 97, '哈哈哈哈', '[]', '黑色 / 36', 1, 10.00, 10.00, NULL, NULL, 0, 0.00, NULL, 3, '2025-10-19 22:17:07', NULL, NULL, NULL, NULL, 15, '{\"name\":\"炸怀镇112\",\"phone\":\"2123\",\"province\":\"北京市\",\"city\":\"市辖区\",\"area\":\"丰台区\",\"address\":\"大大实打实\"}', '', '2025-10-19 22:17:05', '2025-10-19 22:17:07', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (91, 1, 'O17608834921021194', 85, 85, 97, '哈哈哈哈', '[]', '黑色 / 36', 1, 10.00, 10.00, NULL, NULL, 0, 0.00, NULL, 4, '2025-10-19 22:18:14', '2025-10-21 17:25:04', NULL, NULL, NULL, 15, '{\"name\":\"炸怀镇112\",\"phone\":\"2123\",\"province\":\"北京市\",\"city\":\"市辖区\",\"area\":\"丰台区\",\"address\":\"大大实打实\"}', '', '2025-10-19 22:18:12', '2025-10-21 17:25:04', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (92, 2, 'O17608938150625498', 82, 0, 2, 'Boos', NULL, NULL, 1, 1.00, 1.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-月度会员', '2025-10-20 01:10:15', '2025-10-20 01:10:15', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (93, 1, 'O17609488080493009', 85, 85, 91, '王商品1', '[]', '黑色 / 36', 1, 20.00, 20.00, NULL, NULL, 0, 0.00, NULL, 4, '2025-10-20 16:26:50', '2025-10-21 17:49:14', NULL, NULL, NULL, 15, '{\"name\":\"炸怀镇112\",\"phone\":\"2123\",\"province\":\"北京市\",\"city\":\"市辖区\",\"area\":\"丰台区\",\"address\":\"大大实打实\"}', '', '2025-10-20 16:26:48', '2025-10-21 17:49:14', 0, '顺丰速运', NULL);
INSERT INTO `order_info` VALUES (94, 1, 'O17609491820997768', 85, 85, 91, '王商品1', '[]', '黑色 / 36', 1, 20.00, 20.00, NULL, NULL, 0, 0.00, NULL, 4, '2025-10-20 16:33:04', '2025-10-20 21:17:26', NULL, NULL, NULL, 15, '{\"name\":\"炸怀镇112\",\"phone\":\"2123\",\"province\":\"北京市\",\"city\":\"市辖区\",\"area\":\"丰台区\",\"address\":\"大大实打实\"}', '', '2025-10-20 16:33:02', '2025-10-20 21:17:26', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (95, 1, 'O17609520722397455', 85, 85, 91, '王商品1', '[]', '黑色 / 36', 1, 20.00, 20.00, NULL, NULL, 0, 0.00, NULL, 4, '2025-10-20 17:21:14', '2025-10-20 20:26:23', NULL, NULL, NULL, 15, '{\"name\":\"炸怀镇112\",\"phone\":\"2123\",\"province\":\"北京市\",\"city\":\"市辖区\",\"area\":\"丰台区\",\"address\":\"大大实打实\"}', '', '2025-10-20 17:21:12', '2025-10-20 20:26:23', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (96, 1, 'O17609540773364793', 85, 212, 88, '王商品1cs', '[]', '黑色 / 36', 1, 1.00, 1.00, NULL, NULL, 0, 0.00, NULL, 3, '2025-10-20 17:54:41', NULL, NULL, NULL, NULL, 15, '{\"name\":\"炸怀镇112\",\"phone\":\"2123\",\"province\":\"北京市\",\"city\":\"市辖区\",\"area\":\"丰台区\",\"address\":\"大大实打实\"}', '', '2025-10-20 17:54:37', '2025-10-20 17:54:41', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (97, 1, 'O17609660718304544', 85, 212, 88, '王商品1cs', '[]', '黑色 / 36', 1, 1.00, 1.00, NULL, NULL, 0, 0.00, NULL, 3, '2025-10-20 21:14:34', NULL, NULL, NULL, NULL, 17, '{\"name\":\"ggfg\",\"phone\":\"54778\",\"province\":\"北京市\",\"city\":\"市辖区\",\"area\":\"朝阳区\",\"address\":\"kbkl\"}', '', '2025-10-20 21:14:32', '2025-10-20 21:14:34', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (98, 2, 'O17609749423624950', 85, 0, 2, 'Boos', NULL, NULL, 1, 1.00, 1.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-月度会员', '2025-10-20 23:42:22', '2025-10-20 23:42:22', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (99, 2, 'O17610008133885122', 82, 0, 2, 'Boos', NULL, NULL, 1, 1.00, 1.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-月度会员', '2025-10-21 06:53:33', '2025-10-21 06:53:33', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (100, 1, 'O17610417961936468', 212, 85, 91, '王商品12', '[]', '黑色 / 36', 1, 20.00, 20.00, NULL, NULL, 0, 0.00, NULL, 5, '2025-10-21 18:16:38', '2025-10-21 19:01:11', '2025-10-21 21:14:20', NULL, '不想要了', 18, '{\"name\":\"问问\",\"phone\":\"1816161661\",\"province\":\"北京市\",\"city\":\"市辖区\",\"area\":\"东城区\",\"address\":\"我去恶趣味\"}', '{\"rejectReason\":\"商品无质量问题\",\"rejectTime\":\"2025-10-22 21:07:57\"}', '2025-10-21 18:16:36', '2025-10-22 21:07:57', 0, '京东物流', '31231');
INSERT INTO `order_info` VALUES (101, 2, 'O17610517668523894', 213, 0, 3, 'Boos', NULL, NULL, 1, 399.00, 120.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-VIP会员', '2025-10-21 21:02:47', '2025-10-21 21:02:47', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (102, 2, 'O17610524062306368', 213, 0, 2, 'Boos', NULL, NULL, 1, 199.00, 1.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-高级会员', '2025-10-21 21:13:26', '2025-10-21 21:13:26', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (103, 2, 'O17610524835119398', 213, 0, 2, 'Boos', NULL, NULL, 1, 0.01, 1.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-高级会员', '2025-10-21 21:14:44', '2025-10-21 21:14:44', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (104, 2, 'O17610525801423822', 213, 0, 2, 'Boos', NULL, NULL, 1, 0.10, 1.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-高级会员', '2025-10-21 21:16:20', '2025-10-21 21:16:20', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (105, 2, 'O17610527124699988', 213, 0, 2, 'Boos', NULL, NULL, 1, 0.10, 1.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-高级会员', '2025-10-21 21:18:32', '2025-10-21 21:18:32', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (106, 1, 'O17610570220315457', 85, 212, 88, '王商品1cs', '[\"/uploads/images/avatar/2025/10/21/03ed3f3817b7431e83b64b4e1e34dfe5.png\"]', '黑色 / 36', 1, 1.00, 1.00, NULL, NULL, 0, 0.00, NULL, 8, '2025-10-21 22:30:24', '2025-10-21 22:31:00', '2025-10-21 22:31:26', NULL, '不想要了', 17, '{\"name\":\"ggfg\",\"phone\":\"54778\",\"province\":\"北京市\",\"city\":\"市辖区\",\"area\":\"朝阳区\",\"address\":\"kbkl\"}', '{\"reason\":\"不想要了\",\"amount\":\"1\",\"type\":\"仅退款\",\"time\":\"2025-10-21 22:31:58\"}', '2025-10-21 22:30:22', '2025-10-21 22:33:13', 0, '韵达快递', '211');
INSERT INTO `order_info` VALUES (107, 2, 'O17610594843412863', 213, 0, 11, '基础会员', NULL, NULL, 1, 99.00, 99.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-基础会员', '2025-10-21 23:11:24', '2025-10-21 23:11:24', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (108, 2, 'O17610595482776521', 213, 0, 11, '相册版会员', NULL, NULL, 1, 0.10, 0.10, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-相册版会员', '2025-10-21 23:12:28', '2025-10-21 23:12:28', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (109, 1, 'O17610623224122920', 212, 85, 91, '王商品12', '[]', '黑色 / 36', 1, 20.00, 20.00, NULL, NULL, 0, 0.00, NULL, 3, '2025-10-21 23:58:44', NULL, NULL, NULL, NULL, 19, '{\"name\":\"发的是多少\",\"phone\":\"23123123\",\"province\":\"北京市\",\"city\":\"市辖区\",\"area\":\"东城区\",\"address\":\"3大撒大撒\"}', '我要买！！！', '2025-10-21 23:58:42', '2025-10-21 23:58:44', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (110, 1, 'O17610637390145530', 212, 85, 91, '王商品12', '[\"/uploads/images/avatar/2025/10/22/2722db36b44d4a7b9f9835ff0ec27342.png\"]', '黑色 / 36', 1, 20.00, 20.00, NULL, NULL, 0, 0.00, NULL, 4, '2025-10-22 00:22:21', '2025-10-22 01:30:17', NULL, NULL, NULL, 19, '{\"name\":\"发的是多少\",\"phone\":\"23123123\",\"province\":\"北京市\",\"city\":\"市辖区\",\"area\":\"东城区\",\"address\":\"3大撒大撒\"}', '', '2025-10-22 00:22:19', '2025-10-22 01:30:17', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (111, 1, 'O17610640875059734', 212, 85, 91, '王商品12', '[\"/uploads/images/avatar/2025/10/22/2722db36b44d4a7b9f9835ff0ec27342.png\"]', '黑色 / 36', 1, 20.00, 20.00, NULL, NULL, 0, 0.00, NULL, 5, '2025-10-22 00:28:12', '2025-10-22 01:29:55', '2025-10-22 12:10:40', NULL, NULL, 19, '{\"name\":\"发的是多少\",\"phone\":\"23123123\",\"province\":\"北京市\",\"city\":\"市辖区\",\"area\":\"东城区\",\"address\":\"3大撒大撒\"}', '', '2025-10-22 00:28:08', '2025-10-22 12:10:40', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (112, 2, 'O17610667861061183', 213, 0, 11, '相册版会员', NULL, NULL, 1, 0.10, 0.10, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-相册版会员', '2025-10-22 01:13:06', '2025-10-22 01:13:06', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (113, 2, 'O17610668887356033', 213, 0, 11, '相册版会员', NULL, NULL, 1, 0.10, 0.10, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-相册版会员', '2025-10-22 01:14:49', '2025-10-22 01:14:49', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (114, 2, 'O17610674777222903', 213, 0, 11, '相册版会员', NULL, NULL, 1, 0.10, 0.10, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-相册版会员', '2025-10-22 01:24:38', '2025-10-22 01:24:38', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (115, 2, 'O17610746711965442', 82, 0, 11, 'Boos', NULL, NULL, 1, 0.10, 0.10, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-相册版会员', '2025-10-22 03:24:31', '2025-10-22 03:24:31', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (116, 1, 'O17611011476263559', 212, 85, 91, '王商品12', '[\"/uploads/images/avatar/2025/10/22/2722db36b44d4a7b9f9835ff0ec27342.png\"]', '黑色 / 36', 1, 20.00, 20.00, NULL, NULL, 0, 0.00, NULL, 8, '2025-10-22 10:45:50', '2025-10-22 10:46:33', '2025-10-22 12:05:50', NULL, '质量问题', 19, '{\"name\":\"发的是多少\",\"phone\":\"23123123\",\"province\":\"北京市\",\"city\":\"市辖区\",\"area\":\"东城区\",\"address\":\"3大撒大撒\"}', '{\"reason\":\"质量问题\",\"amount\":\"20\",\"type\":\"退货退款\",\"description\":\"垃圾\",\"proofImages\":\"/uploads/refund/2025/10/22/49cb0e2c02054faa81d8c8b572ecd34a.png\",\"time\":\"2025-10-22 15:40:24\",\"approveTime\":\"2025-10-22 20:57:53\",\"refundedAmount\":\"20\"}', '2025-10-22 10:45:48', '2025-10-22 20:57:54', 0, 'STO', '1111111');
INSERT INTO `order_info` VALUES (117, 1, 'O17611385337758237', 212, 85, 91, '王商品12', '[\"/uploads/images/avatar/2025/10/22/2722db36b44d4a7b9f9835ff0ec27342.png\"]', '黑色 / 36', 1, 20.00, 20.00, NULL, NULL, 0, 0.00, NULL, 5, '2025-10-22 21:08:56', '2025-10-22 21:09:39', '2025-10-22 21:10:03', NULL, '不想要了', 19, '{\"name\":\"发的是多少\",\"phone\":\"23123123\",\"province\":\"北京市\",\"city\":\"市辖区\",\"area\":\"东城区\",\"address\":\"3大撒大撒\"}', '{\"reason\":\"不想要了\",\"amount\":\"20\",\"type\":\"仅退款\",\"description\":\"\",\"proofImages\":\"\",\"time\":\"2025-10-22 21:10:13\",\"rejectReason\":\"不符合退款条件\",\"rejectTime\":\"2025-10-22 21:22:48\"}', '2025-10-22 21:08:54', '2025-10-22 21:22:48', 0, '中通快递', '76753042586549');
INSERT INTO `order_info` VALUES (118, 1, 'O17611394197674973', 212, 85, 91, '王商品12', '[\"/uploads/images/avatar/2025/10/22/2722db36b44d4a7b9f9835ff0ec27342.png\"]', '黑色 / 36', 1, 20.00, 20.00, NULL, NULL, 0, 0.00, NULL, 5, '2025-10-22 21:23:42', '2025-10-22 21:24:21', '2025-10-22 21:24:41', NULL, '不想要了', 19, '{\"name\":\"发的是多少\",\"phone\":\"23123123\",\"province\":\"北京市\",\"city\":\"市辖区\",\"area\":\"东城区\",\"address\":\"3大撒大撒\"}', '{\"reason\":\"不想要了\",\"amount\":\"20\",\"type\":\"仅退款\",\"description\":\"\",\"proofImages\":\"\",\"time\":\"2025-10-22 21:25:03\"}', '2025-10-22 21:23:40', '2025-10-22 21:27:56', 0, '中通快递', '76753042586549');
INSERT INTO `order_info` VALUES (119, 1, 'O17611396991036491', 212, 85, 91, '王商品12', '[\"/uploads/images/avatar/2025/10/22/2722db36b44d4a7b9f9835ff0ec27342.png\"]', '黑色 / 36', 1, 20.00, 20.00, NULL, NULL, 0, 0.00, NULL, 3, '2025-10-22 21:28:21', NULL, NULL, NULL, NULL, 19, '{\"name\":\"发的是多少\",\"phone\":\"23123123\",\"province\":\"北京市\",\"city\":\"市辖区\",\"area\":\"东城区\",\"address\":\"3大撒大撒\"}', '', '2025-10-22 21:28:19', '2025-10-22 21:28:21', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (120, 2, 'O17611416590817423', 213, 0, 11, '相册版会员', NULL, NULL, 1, 0.10, 0.10, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-相册版会员', '2025-10-22 22:00:59', '2025-10-22 22:00:59', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (123, 1, 'O17611416811353886', 85, 85, 100, '猫', '[\"/uploads/images/avatar/2025/10/22/199f0df1972b43f0995c8e5c2e5938fc.jpg\"]', '', 1, 30.00, 30.00, NULL, NULL, 0, 0.00, NULL, 3, '2025-10-22 22:01:23', NULL, NULL, NULL, NULL, 17, '{\"name\":\"ggfg\",\"phone\":\"54778\",\"province\":\"北京市\",\"city\":\"市辖区\",\"area\":\"朝阳区\",\"address\":\"kbkl\"}', '', '2025-10-22 22:01:21', '2025-10-22 22:01:23', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (125, 1, 'O17611430383197176', 212, 85, 91, '王商品12', '[\"/uploads/images/avatar/2025/10/22/2722db36b44d4a7b9f9835ff0ec27342.png\"]', '黑色 / 36', 1, 20.00, 20.00, NULL, NULL, 0, 0.00, NULL, 8, '2025-10-22 22:24:00', NULL, NULL, NULL, '不想要了', 19, '{\"name\":\"发的是多少\",\"phone\":\"23123123\",\"province\":\"北京市\",\"city\":\"市辖区\",\"area\":\"东城区\",\"address\":\"3大撒大撒\"}', '{\"reason\":\"不想要了\",\"amount\":\"20\",\"type\":\"退货退款\",\"description\":\"\",\"proofImages\":\"\",\"time\":\"2025-10-22 22:24:40\",\"approveTime\":\"2025-10-22 22:24:58\",\"approveType\":\"退货退款\",\"returnLogisticsCompany\":\"YTO\",\"returnTrackingNo\":\"s32423\",\"returnShipTime\":\"2025-10-22 23:24:06\",\"returnAddress\":\"dsfssd\",\"sellerConfirmTime\":\"2025-10-22 23:24:43\",\"refundedAmount\":\"20\"}', '2025-10-22 22:23:58', '2025-10-22 23:24:44', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (126, 1, 'O17612214087939152', 85, 85, 100, '猫', '[\"/uploads/images/avatar/2025/10/22/199f0df1972b43f0995c8e5c2e5938fc.jpg\"]', '', 1, 30.00, 30.00, NULL, NULL, 0, 0.00, NULL, 3, '2025-10-23 20:10:11', NULL, NULL, NULL, NULL, 17, '{\"name\":\"ggfg\",\"phone\":\"54778\",\"province\":\"北京市\",\"city\":\"市辖区\",\"area\":\"朝阳区\",\"address\":\"kbkl\"}', '', '2025-10-23 20:10:09', '2025-10-23 20:10:11', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (127, 1, 'O17612236654943539', 85, 85, 100, '猫', '[\"/uploads/images/avatar/2025/10/22/199f0df1972b43f0995c8e5c2e5938fc.jpg\"]', '', 1, 30.00, 30.00, NULL, NULL, 0, 0.00, NULL, 4, '2025-10-23 20:47:48', '2025-10-24 00:56:33', NULL, NULL, NULL, 17, '{\"name\":\"ggfg\",\"phone\":\"54778\",\"province\":\"北京市\",\"city\":\"市辖区\",\"area\":\"朝阳区\",\"address\":\"kbkl\"}', '{\"name\":\"成都润宝仓\",\"phone\":\"19180579617\",\"address\":\"四川省成都市新都区燕塘路307号润宝物流0库9-11号门\"}', '2025-10-23 20:47:45', '2025-10-24 00:56:33', 0, '顺丰速运', '76752797368815');
INSERT INTO `order_info` VALUES (131, 3, 'O17612258887003712', 82, 0, 5, 'Boos', NULL, NULL, 1, 188.00, 188.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '代理商-测试123', '2025-10-23 21:24:49', '2025-10-23 21:24:49', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (133, 4, 'O17612278120806750', 213, 0, 11, '相册版会员', NULL, NULL, 1, 0.10, 0.10, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员卡密购买', '2025-10-23 21:56:52', '2025-10-23 21:56:52', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (134, 3, 'O17612445614124580', 82, 0, 5, 'Boos', NULL, NULL, 1, 188.00, 188.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '代理商-测试123', '2025-10-24 02:36:01', '2025-10-24 02:36:01', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (135, 3, 'O17613015973449341', 82, 0, 5, '测试123', NULL, NULL, 1, 188.00, 188.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '代理商套餐购买', '2025-10-24 18:26:37', '2025-10-24 18:26:37', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (136, 4, 'O17613016137966786', 82, 0, 13, '企业版会员', NULL, NULL, 1, 0.30, 0.30, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员卡密购买', '2025-10-24 18:26:54', '2025-10-24 18:26:54', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (137, 2, 'O17613116682175733', 82, 0, 11, '相册版会员', NULL, NULL, 1, 0.10, 0.10, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-相册版会员', '2025-10-24 21:14:28', '2025-10-24 21:14:28', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (138, 2, 'O17613116741433014', 82, 0, 11, '相册版会员', NULL, NULL, 1, 0.10, 0.10, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-相册版会员', '2025-10-24 21:14:34', '2025-10-24 21:14:34', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (139, 3, 'O17613120041535078', 82, 0, 24, '代理商套餐1', NULL, NULL, 1, 0.10, 0.10, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '代理商套餐购买', '2025-10-24 21:20:04', '2025-10-24 21:20:04', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (140, 2, 'O17613130155221490', 193, 0, 11, '相册版会员', NULL, NULL, 1, 0.10, 0.10, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-相册版会员', '2025-10-24 21:36:56', '2025-10-24 21:36:56', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (141, 2, 'O17613130241051621', 193, 0, 11, '相册版会员', NULL, NULL, 1, 0.10, 0.10, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-相册版会员', '2025-10-24 21:37:04', '2025-10-24 21:37:04', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (142, 2, 'O17613132751476432', 193, 0, 11, '相册版会员', NULL, NULL, 1, 0.10, 0.10, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-相册版会员', '2025-10-24 21:41:15', '2025-10-24 21:41:15', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (143, 3, 'O17613326225536343', 82, 0, 5, '测试123', NULL, NULL, 1, 188.00, 188.00, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '代理商套餐购买', '2025-10-25 03:03:43', '2025-10-25 03:03:43', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (144, 2, 'O17617059059771202', 82, 0, 11, '相册版会员', NULL, NULL, 1, 0.10, 0.10, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-相册版会员', '2025-10-29 10:45:06', '2025-10-29 10:45:06', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (145, 2, 'O17617518327918831', 82, 0, 11, '相册版会员', NULL, NULL, 1, 0.10, 0.10, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-相册版会员', '2025-10-29 23:30:33', '2025-10-29 23:30:33', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (146, 2, 'O17617521750232462', 82, 0, 11, '相册版会员', NULL, NULL, 1, 0.10, 0.10, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-相册版会员', '2025-10-29 23:36:15', '2025-10-29 23:36:15', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (147, 2, 'O17618546361675953', 82, 0, 11, '相册版会员', NULL, NULL, 1, 0.10, 0.10, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-相册版会员', '2025-10-31 04:03:56', '2025-10-31 04:03:56', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (148, 3, 'O17618550219279279', 82, 0, 24, '代理商套餐1', NULL, NULL, 1, 0.10, 0.10, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '代理商套餐购买', '2025-10-31 04:10:22', '2025-10-31 04:10:22', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (149, 2, 'O17621781676802873', 82, 0, 12, '商城版会员', NULL, NULL, 1, 0.20, 0.20, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-商城版会员', '2025-11-03 21:56:08', '2025-11-03 21:56:08', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (150, 2, 'O17622630508573540', 235, 0, 13, '企业版会员', NULL, NULL, 1, 0.30, 0.30, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-企业版会员', '2025-11-04 21:30:51', '2025-11-04 21:30:51', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (151, 2, 'O17622630640399933', 235, 0, 11, '相册版会员', NULL, NULL, 1, 0.10, 0.10, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-相册版会员', '2025-11-04 21:31:04', '2025-11-04 21:31:04', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (152, 2, 'O17623531085527082', 82, 0, 11, '相册版会员', NULL, NULL, 1, 0.10, 0.10, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-相册版会员', '2025-11-05 22:31:49', '2025-11-05 22:31:49', 0, NULL, NULL);
INSERT INTO `order_info` VALUES (153, 2, 'O17626977457013758', 82, 0, 11, '相册版会员', NULL, NULL, 1, 0.10, 0.10, NULL, NULL, 0, 0.00, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, '会员-相册版会员', '2025-11-09 22:15:46', '2025-11-09 22:15:46', 0, NULL, NULL);

-- ----------------------------
-- Table structure for order_intervention
-- ----------------------------
DROP TABLE IF EXISTS `order_intervention`;
CREATE TABLE `order_intervention`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `order_id` bigint NOT NULL COMMENT '订单ID',
  `order_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '订单号',
  `intervention_type` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '干预类型',
  `reason` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '干预原因',
  `operator_id` bigint NULL DEFAULT NULL COMMENT '操作人ID',
  `operator_name` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '操作人姓名',
  `result` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '处理结果',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_order_id`(`order_id` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '订单人工干预表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of order_intervention
-- ----------------------------

-- ----------------------------
-- Table structure for order_item
-- ----------------------------
DROP TABLE IF EXISTS `order_item`;
CREATE TABLE `order_item`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `order_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `product_id` bigint NOT NULL,
  `product_name` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `product_image` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL,
  `product_spec` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL,
  `quantity` int NOT NULL,
  `unit_price` decimal(10, 2) NOT NULL,
  `total_amount` decimal(12, 2) NOT NULL,
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_order_no`(`order_no` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 122 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '订单商品明细表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of order_item
-- ----------------------------
INSERT INTO `order_item` VALUES (1, 'O17567355093829', 1, '演示商品A', '/static/default-goods.png', '颜色:白|尺码:L', 1, 59.90, 59.90, '2025-09-01 22:05:09');
INSERT INTO `order_item` VALUES (2, 'O17567355093829', 2, '演示商品B', '/static/default-goods.png', '颜色:黑|版本:标准', 1, 199.00, 199.00, '2025-09-01 22:05:09');
INSERT INTO `order_item` VALUES (3, 'O17592910539215483', 0, 'Boos', NULL, '300G空间/无限图文', 1, 38.00, 38.00, '2025-10-01 11:57:34');
INSERT INTO `order_item` VALUES (4, 'O17592915158463394', 0, 'Boos', NULL, '300G空间/无限图文', 1, 38.00, 38.00, '2025-10-01 12:05:16');
INSERT INTO `order_item` VALUES (5, 'O17592915295125859', 0, 'Boos', NULL, '300G空间/无限图文', 1, 38.00, 38.00, '2025-10-01 12:05:30');
INSERT INTO `order_item` VALUES (6, 'O17592916165748097', 0, 'Boos', NULL, '300G空间/无限图文', 1, 38.00, 38.00, '2025-10-01 12:06:57');
INSERT INTO `order_item` VALUES (7, 'O17592916765843398', 0, 'Boos', NULL, '300G空间/无限图文', 1, 38.00, 38.00, '2025-10-01 12:07:57');
INSERT INTO `order_item` VALUES (8, 'O17592917781188978', 0, 'Boos', NULL, '300G空间/无限图文', 1, 38.00, 38.00, '2025-10-01 12:09:38');
INSERT INTO `order_item` VALUES (9, 'O17592918177527384', 0, 'Boos', NULL, '300G空间/无限图文', 1, 38.00, 38.00, '2025-10-01 12:10:18');
INSERT INTO `order_item` VALUES (10, 'O17592918279821722', 0, 'Boos', NULL, '300G空间/无限图文', 1, 38.00, 38.00, '2025-10-01 12:10:28');
INSERT INTO `order_item` VALUES (11, 'O17592919490832791', 0, 'Boos', NULL, '300G空间/无限图文', 1, 38.00, 38.00, '2025-10-01 12:12:29');
INSERT INTO `order_item` VALUES (12, 'O17592920070164132', 0, 'Boos', NULL, '300G空间/无限图文', 1, 38.00, 38.00, '2025-10-01 12:13:27');
INSERT INTO `order_item` VALUES (13, 'O17592920402694394', 0, 'Boos', NULL, '300G空间/无限图文', 1, 38.00, 38.00, '2025-10-01 12:14:00');
INSERT INTO `order_item` VALUES (14, 'O17592920458428523', 0, 'Boos', NULL, '300G空间/无限图文', 1, 38.00, 38.00, '2025-10-01 12:14:06');
INSERT INTO `order_item` VALUES (15, 'O17592940191226240', 0, 'Boos', NULL, '300G空间/无限图文', 1, 38.00, 38.00, '2025-10-01 12:46:59');
INSERT INTO `order_item` VALUES (16, 'O17592940267895090', 0, 'Boos', NULL, '300G空间/无限图文', 1, 38.00, 38.00, '2025-10-01 12:47:07');
INSERT INTO `order_item` VALUES (17, 'O17592946140949809', 0, 'Boos', NULL, '300G空间/无限图文', 1, 38.00, 38.00, '2025-10-01 12:56:54');
INSERT INTO `order_item` VALUES (18, 'O17592947547369868', 0, 'Boos', NULL, '300G空间/无限图文', 1, 38.00, 38.00, '2025-10-01 12:59:15');
INSERT INTO `order_item` VALUES (19, 'O17592949522688903', 0, 'Boos', NULL, '300G空间/无限图文', 1, 38.00, 38.00, '2025-10-01 13:02:32');
INSERT INTO `order_item` VALUES (20, 'O17592951534407123', 0, 'Boos', NULL, '300G空间/无限图文', 1, 38.00, 38.00, '2025-10-01 13:05:54');
INSERT INTO `order_item` VALUES (21, 'O17592952090094493', 0, 'Boos', NULL, '300G空间/无限图文', 1, 38.00, 38.00, '2025-10-01 13:06:49');
INSERT INTO `order_item` VALUES (22, 'O17592957496994237', 0, 'Boos', NULL, '300G空间/无限图文', 1, 38.00, 38.00, '2025-10-01 13:15:50');
INSERT INTO `order_item` VALUES (23, 'O17592965040567326', 0, 'Boos', NULL, '300G空间/无限图文', 1, 38.00, 38.00, '2025-10-01 13:28:24');
INSERT INTO `order_item` VALUES (24, 'O17592968242202325', 0, 'Boos', NULL, '300G空间/无限图文', 1, 38.00, 38.00, '2025-10-01 13:33:44');
INSERT INTO `order_item` VALUES (25, 'O17592971008707211', 0, 'Boos', NULL, '300G空间/无限图文', 1, 38.00, 38.00, '2025-10-01 13:38:21');
INSERT INTO `order_item` VALUES (26, 'O17592974198114329', 0, 'Boos', NULL, '300G空间/无限图文', 1, 38.00, 38.00, '2025-10-01 13:43:40');
INSERT INTO `order_item` VALUES (27, 'O17592974682434713', 0, 'Boos', NULL, '300G空间/无限图文', 1, 38.00, 38.00, '2025-10-01 13:44:28');
INSERT INTO `order_item` VALUES (28, 'O17592975252663084', 0, 'Boos', NULL, '300G空间/无限图文', 1, 38.00, 38.00, '2025-10-01 13:45:25');
INSERT INTO `order_item` VALUES (29, 'O17592976648381669', 0, 'Boos', NULL, '300G空间/无限图文', 1, 38.00, 38.00, '2025-10-01 13:47:45');
INSERT INTO `order_item` VALUES (30, 'O17592976783409019', 0, 'Boos', NULL, '300G空间/无限图文', 1, 38.00, 38.00, '2025-10-01 13:47:58');
INSERT INTO `order_item` VALUES (31, 'O17592977444292473', 0, 'Boos', NULL, '300G空间/无限图文', 1, 38.00, 38.00, '2025-10-01 13:49:05');
INSERT INTO `order_item` VALUES (32, 'O17592977791573800', 0, 'Boos', NULL, '300G空间/无限图文', 1, 38.00, 38.00, '2025-10-01 13:49:39');
INSERT INTO `order_item` VALUES (33, 'O17592980298265190', 0, 'Boos', NULL, '300G空间/无限图文', 1, 38.00, 38.00, '2025-10-01 13:53:50');
INSERT INTO `order_item` VALUES (34, 'O17592987256488803', 1, '演示商品A', NULL, '1T空间/无限图文', 1, 108.00, 108.00, '2025-10-01 14:05:26');
INSERT INTO `order_item` VALUES (35, 'O17592987965559989', 0, 'Boos', NULL, '300G空间/无限图文', 1, 38.00, 38.00, '2025-10-01 14:06:37');
INSERT INTO `order_item` VALUES (36, 'O17592989060953089', 0, 'Boos', NULL, '300G空间/无限图文', 1, 38.00, 38.00, '2025-10-01 14:08:26');
INSERT INTO `order_item` VALUES (37, 'O17592992928343910', 0, 'Boos', NULL, '300G空间/无限图文', 1, 38.00, 38.00, '2025-10-01 14:14:53');
INSERT INTO `order_item` VALUES (38, 'O17593011182064769', 0, 'Boos', NULL, '300G空间/无限图文', 1, 0.01, 0.01, '2025-10-01 14:45:18');
INSERT INTO `order_item` VALUES (39, 'O17593025182204103', 0, 'Boos', NULL, '300G空间/无限图文', 1, 0.01, 0.01, '2025-10-01 15:08:38');
INSERT INTO `order_item` VALUES (40, 'O17597306615014949', 0, 'Boos', NULL, '300G空间/无限图文', 1, 38.00, 38.00, '2025-10-06 14:04:22');
INSERT INTO `order_item` VALUES (41, 'O17597306980204761', 0, 'Boos', NULL, '300G空间/无限图文', 1, 38.00, 38.00, '2025-10-06 14:04:58');
INSERT INTO `order_item` VALUES (42, 'O17597307080042946', 0, 'Boos', NULL, '300G空间/无限图文', 1, 38.00, 38.00, '2025-10-06 14:05:08');
INSERT INTO `order_item` VALUES (43, 'O17597367618016617', 0, 'Boos', NULL, NULL, 1, 45.00, 45.00, '2025-10-06 15:46:02');
INSERT INTO `order_item` VALUES (44, 'O17597582013919632', 2, '演示商品B', NULL, '[]', 1, 45.00, 45.00, '2025-10-06 21:43:22');
INSERT INTO `order_item` VALUES (45, 'O17597582162005938', 5, '运动跑鞋', NULL, 'dfh', 1, 4.00, 4.00, '2025-10-06 21:43:36');
INSERT INTO `order_item` VALUES (46, 'O17598059798139076', 2, '演示商品B', NULL, '[]', 1, 45.00, 45.00, '2025-10-07 10:59:40');
INSERT INTO `order_item` VALUES (47, 'O17598059852115824', 2, '演示商品B', NULL, '[]', 1, 45.00, 45.00, '2025-10-07 10:59:45');
INSERT INTO `order_item` VALUES (48, 'O17598063704183302', 5, '运动跑鞋', NULL, 'dfh', 1, 4.00, 4.00, '2025-10-07 11:06:10');
INSERT INTO `order_item` VALUES (49, 'O17598063920321834', 2, '演示商品B', NULL, '[]', 1, 45.00, 45.00, '2025-10-07 11:06:32');
INSERT INTO `order_item` VALUES (50, 'O17598071987555208', 3, '演示商品C', NULL, '[]', 1, 120.00, 120.00, '2025-10-07 11:19:59');
INSERT INTO `order_item` VALUES (51, 'O17598072070115086', 2, '演示商品B', NULL, '[]', 1, 45.00, 45.00, '2025-10-07 11:20:07');
INSERT INTO `order_item` VALUES (52, 'O17598072350123899', 5, '运动跑鞋', NULL, 'dfh', 1, 4.00, 4.00, '2025-10-07 11:20:35');
INSERT INTO `order_item` VALUES (53, 'O17598072429997005', 5, '运动跑鞋', NULL, 'dfh', 1, 4.00, 4.00, '2025-10-07 11:20:43');
INSERT INTO `order_item` VALUES (54, 'O17598072516959464', 5, '运动跑鞋', NULL, 'dfh', 1, 4.00, 4.00, '2025-10-07 11:20:52');
INSERT INTO `order_item` VALUES (55, 'O17598073297102973', 2, '演示商品B', NULL, '[]', 1, 45.00, 45.00, '2025-10-07 11:22:10');
INSERT INTO `order_item` VALUES (56, 'O17598095115739786', 2, '演示商品B', NULL, '[]', 1, 45.00, 45.00, '2025-10-07 11:58:32');
INSERT INTO `order_item` VALUES (57, 'O17598095346229673', 5, '运动跑鞋', NULL, 'dfh', 1, 4.00, 4.00, '2025-10-07 11:58:55');
INSERT INTO `order_item` VALUES (58, 'O17598121736239793', 2, '演示商品B', NULL, '[]', 1, 45.00, 45.00, '2025-10-07 12:42:54');
INSERT INTO `order_item` VALUES (59, 'O17598121785475372', 5, '运动跑鞋', NULL, '[]', 1, 1000.00, 1000.00, '2025-10-07 12:42:59');
INSERT INTO `order_item` VALUES (60, 'O17598121853313302', 5, '运动跑鞋', NULL, 'dfh', 1, 4.00, 4.00, '2025-10-07 12:43:05');
INSERT INTO `order_item` VALUES (61, 'O17598230711591847', 2, '演示商品B', NULL, '[]', 1, 45.00, 45.00, '2025-10-07 15:44:31');
INSERT INTO `order_item` VALUES (62, 'O17598232310093059', 2, '演示商品B', NULL, '[]', 1, 0.01, 0.01, '2025-10-07 15:47:11');
INSERT INTO `order_item` VALUES (63, 'O17598273397895532', 5, '运动跑鞋', NULL, 'dfh', 1, 4.00, 4.00, '2025-10-07 16:55:40');
INSERT INTO `order_item` VALUES (64, 'O17598273466305457', 2, '演示商品B', NULL, '[]', 1, 0.01, 0.01, '2025-10-07 16:55:47');
INSERT INTO `order_item` VALUES (65, 'O17598312724421877', 2, '演示商品B', NULL, '[]', 1, 0.01, 0.01, '2025-10-07 18:01:12');
INSERT INTO `order_item` VALUES (66, 'O17598370275134358', 2, '演示商品B', NULL, '[]', 1, 0.01, 0.01, '2025-10-07 19:37:08');
INSERT INTO `order_item` VALUES (67, 'O17598722655491946', 5, '运动跑鞋', NULL, 'dfh', 1, 4.00, 4.00, '2025-10-08 05:24:26');
INSERT INTO `order_item` VALUES (68, 'O17598733812209072', 2, '演示商品B', NULL, '[]', 1, 0.01, 0.01, '2025-10-08 05:43:01');
INSERT INTO `order_item` VALUES (69, 'O17598733918674016', 5, '运动跑鞋', NULL, 'dfh', 1, 4.00, 4.00, '2025-10-08 05:43:12');
INSERT INTO `order_item` VALUES (70, 'O17599068211962631', 2, '演示商品B', NULL, '[]', 1, 0.01, 0.01, '2025-10-08 15:00:21');
INSERT INTO `order_item` VALUES (71, 'O17599068289262814', 2, '演示商品B', NULL, '[]', 1, 0.01, 0.01, '2025-10-08 15:00:29');
INSERT INTO `order_item` VALUES (72, 'O17599257023715483', 2, '演示商品B', NULL, '[]', 1, 0.01, 0.01, '2025-10-08 20:15:02');
INSERT INTO `order_item` VALUES (73, 'O17599498642683388', 2, '演示商品B', NULL, '[]', 1, 0.01, 0.01, '2025-10-09 02:57:44');
INSERT INTO `order_item` VALUES (74, 'O17599595137192729', 5, '运动跑鞋', NULL, '[]', 1, 1000.00, 1000.00, '2025-10-09 05:38:34');
INSERT INTO `order_item` VALUES (75, 'O17601900879979874', 2, '演示商品B', NULL, '[]', 1, 0.01, 0.01, '2025-10-11 21:41:28');
INSERT INTO `order_item` VALUES (76, 'O17602760202664818', 3, '演示商品C', NULL, '[]', 1, 120.00, 120.00, '2025-10-12 21:33:40');
INSERT INTO `order_item` VALUES (77, 'O17605334984132174', 2, '演示商品B', NULL, '[]', 1, 0.01, 0.01, '2025-10-15 21:04:58');
INSERT INTO `order_item` VALUES (78, 'O17605335297937293', 5, '运动跑鞋', NULL, 'dfh', 1, 4.00, 4.00, '2025-10-15 21:05:30');
INSERT INTO `order_item` VALUES (79, 'O17605509750311938', 3, '演示商品C', NULL, '[]', 1, 120.00, 120.00, '2025-10-16 01:56:15');
INSERT INTO `order_item` VALUES (80, 'O17605509855588978', 2, '演示商品B', NULL, '[]', 1, 0.01, 0.01, '2025-10-16 01:56:26');
INSERT INTO `order_item` VALUES (81, 'O17605509913674234', 2, '演示商品B', NULL, '[]', 1, 0.01, 0.01, '2025-10-16 01:56:31');
INSERT INTO `order_item` VALUES (82, 'O17605530126249259', 2, '演示商品B', NULL, '[]', 1, 0.01, 0.01, '2025-10-16 02:30:13');
INSERT INTO `order_item` VALUES (83, 'O17608805804092664', 2, '演示商品B', NULL, '[]', 1, 1.00, 1.00, '2025-10-19 21:29:40');
INSERT INTO `order_item` VALUES (84, 'O17608823033412795', 97, '哈哈哈哈', '[]', '黑色 / 36', 1, 10.00, 10.00, '2025-10-19 21:58:24');
INSERT INTO `order_item` VALUES (85, 'O17608834250744275', 97, '哈哈哈哈', '[]', '黑色 / 36', 1, 10.00, 10.00, '2025-10-19 22:17:05');
INSERT INTO `order_item` VALUES (86, 'O17608834921021194', 97, '哈哈哈哈', '[]', '黑色 / 36', 1, 10.00, 10.00, '2025-10-19 22:18:12');
INSERT INTO `order_item` VALUES (87, 'O17608938150625498', 2, '演示商品B', NULL, '[]', 1, 1.00, 1.00, '2025-10-20 01:10:15');
INSERT INTO `order_item` VALUES (88, 'O17609488080493009', 91, '王商品1', '[]', '黑色 / 36', 1, 20.00, 20.00, '2025-10-20 16:26:48');
INSERT INTO `order_item` VALUES (89, 'O17609491820997768', 91, '王商品1', '[]', '黑色 / 36', 1, 20.00, 20.00, '2025-10-20 16:33:03');
INSERT INTO `order_item` VALUES (90, 'O17609520722397455', 91, '王商品1', '[]', '黑色 / 36', 1, 20.00, 20.00, '2025-10-20 17:21:13');
INSERT INTO `order_item` VALUES (91, 'O17609540773364793', 88, '王商品1cs', '[]', '黑色 / 36', 1, 1.00, 1.00, '2025-10-20 17:54:38');
INSERT INTO `order_item` VALUES (92, 'O17609660718304544', 88, '王商品1cs', '[]', '黑色 / 36', 1, 1.00, 1.00, '2025-10-20 21:14:32');
INSERT INTO `order_item` VALUES (93, 'O17609749423624950', 2, '演示商品B', NULL, '[]', 1, 1.00, 1.00, '2025-10-20 23:42:23');
INSERT INTO `order_item` VALUES (94, 'O17610008133885122', 2, '演示商品B', NULL, '[]', 1, 1.00, 1.00, '2025-10-21 06:53:33');
INSERT INTO `order_item` VALUES (95, 'O17610417961936468', 91, '王商品12', '[]', '黑色 / 36', 1, 20.00, 20.00, '2025-10-21 18:16:37');
INSERT INTO `order_item` VALUES (96, 'O17610517668523894', 3, '演示商品C', NULL, '', 1, 399.00, 399.00, '2025-10-21 21:02:47');
INSERT INTO `order_item` VALUES (97, 'O17610524062306368', 2, '演示商品B', NULL, '', 1, 199.00, 199.00, '2025-10-21 21:13:27');
INSERT INTO `order_item` VALUES (98, 'O17610524835119398', 2, '演示商品B', NULL, '', 1, 0.01, 0.01, '2025-10-21 21:14:44');
INSERT INTO `order_item` VALUES (99, 'O17610525801423822', 2, '演示商品B', NULL, '', 1, 0.10, 0.10, '2025-10-21 21:16:21');
INSERT INTO `order_item` VALUES (100, 'O17610527124699988', 2, '演示商品B', NULL, '', 1, 0.10, 0.10, '2025-10-21 21:18:34');
INSERT INTO `order_item` VALUES (101, 'O17610570220315457', 88, '王商品1cs', '[\"/uploads/images/avatar/2025/10/21/03ed3f3817b7431e83b64b4e1e34dfe5.png\"]', '黑色 / 36', 1, 1.00, 1.00, '2025-10-21 22:30:22');
INSERT INTO `order_item` VALUES (102, 'O17610594843412863', 11, '商品测试1', NULL, '300G云空间、基础相册管理', 1, 99.00, 99.00, '2025-10-21 23:11:25');
INSERT INTO `order_item` VALUES (103, 'O17610595482776521', 11, '商品测试1', NULL, '300G云空间、基础相册管理', 1, 0.10, 0.10, '2025-10-21 23:12:29');
INSERT INTO `order_item` VALUES (104, 'O17610623224122920', 91, '王商品12', '[]', '黑色 / 36', 1, 20.00, 20.00, '2025-10-21 23:58:43');
INSERT INTO `order_item` VALUES (105, 'O17610637390145530', 91, '王商品12', '[\"[\\\"/uploads/images/avatar/2025/10/22/2722db36b44d4a7b9f9835ff0ec27342.png\\\"]\"]', '黑色 / 36', 1, 20.00, 20.00, '2025-10-22 00:22:19');
INSERT INTO `order_item` VALUES (106, 'O17610640875059734', 91, '王商品12', '[\"/uploads/images/avatar/2025/10/22/2722db36b44d4a7b9f9835ff0ec27342.png\"]', '黑色 / 36', 1, 20.00, 20.00, '2025-10-22 00:28:08');
INSERT INTO `order_item` VALUES (107, 'O17610667861061183', 11, '商品测试1', NULL, '300G云空间、基础相册管理', 1, 0.10, 0.10, '2025-10-22 01:13:07');
INSERT INTO `order_item` VALUES (108, 'O17610668887356033', 11, '商品测试1', NULL, '300G云空间、基础相册管理', 1, 0.10, 0.10, '2025-10-22 01:14:49');
INSERT INTO `order_item` VALUES (109, 'O17610674777222903', 11, '商品测试1', NULL, '300G云空间、基础相册管理', 1, 0.10, 0.10, '2025-10-22 01:24:38');
INSERT INTO `order_item` VALUES (110, 'O17610746711965442', 11, '商品测试1', NULL, '[\"300G云空间\", \"基础相册管理\"]', 1, 0.10, 0.10, '2025-10-22 03:24:31');
INSERT INTO `order_item` VALUES (111, 'O17611011476263559', 91, '王商品12', '[\"/uploads/images/avatar/2025/10/22/2722db36b44d4a7b9f9835ff0ec27342.png\"]', '黑色 / 36', 1, 20.00, 20.00, '2025-10-22 10:45:48');
INSERT INTO `order_item` VALUES (112, 'O17611385337758237', 91, '王商品12', '[\"/uploads/images/avatar/2025/10/22/2722db36b44d4a7b9f9835ff0ec27342.png\"]', '黑色 / 36', 1, 20.00, 20.00, '2025-10-22 21:08:54');
INSERT INTO `order_item` VALUES (113, 'O17611394197674973', 91, '王商品12', '[\"/uploads/images/avatar/2025/10/22/2722db36b44d4a7b9f9835ff0ec27342.png\"]', '黑色 / 36', 1, 20.00, 20.00, '2025-10-22 21:23:40');
INSERT INTO `order_item` VALUES (114, 'O17611396991036491', 91, '王商品12', '[\"/uploads/images/avatar/2025/10/22/2722db36b44d4a7b9f9835ff0ec27342.png\"]', '黑色 / 36', 1, 20.00, 20.00, '2025-10-22 21:28:20');
INSERT INTO `order_item` VALUES (115, 'O17611416590817423', 11, '商品测试1', '[\"/uploads/images/avatar/2025/09/09/0145f9a440aa4722beac9d4582d8309f.png\", \"/uploads/images/avatar/2025/09/09/63d31b0dc9404725bc7a9f8ab6fa65d9.png\", \"/uploads/images/avatar/2025/09/09/d0fcd11769454757bcc40ba91bd110da.png\"]', '[\"300G云空间\", \"基础相册管理\"]', 1, 0.10, 0.10, '2025-10-22 22:01:00');
INSERT INTO `order_item` VALUES (116, 'O17611416811353886', 100, '猫', '[\"/uploads/images/avatar/2025/10/22/199f0df1972b43f0995c8e5c2e5938fc.jpg\"]', '', 1, 30.00, 30.00, '2025-10-22 22:01:22');
INSERT INTO `order_item` VALUES (117, 'O17611430383197176', 91, '王商品12', '[\"/uploads/images/avatar/2025/10/22/2722db36b44d4a7b9f9835ff0ec27342.png\"]', '黑色 / 36', 1, 20.00, 20.00, '2025-10-22 22:23:59');
INSERT INTO `order_item` VALUES (118, 'O17612214087939152', 100, '猫', '[\"/uploads/images/avatar/2025/10/22/199f0df1972b43f0995c8e5c2e5938fc.jpg\"]', '', 1, 30.00, 30.00, '2025-10-23 20:10:09');
INSERT INTO `order_item` VALUES (119, 'O17612236654943539', 100, '猫', '[\"/uploads/images/avatar/2025/10/22/199f0df1972b43f0995c8e5c2e5938fc.jpg\"]', '', 1, 30.00, 30.00, '2025-10-23 20:47:46');
INSERT INTO `order_item` VALUES (120, 'O17612258887003712', 5, '运动跑鞋', NULL, 'dfh', 1, 188.00, 188.00, '2025-10-23 21:24:49');
INSERT INTO `order_item` VALUES (121, 'O17612445614124580', 5, '运动跑鞋', NULL, 'dfh', 1, 188.00, 188.00, '2025-10-24 02:36:01');

-- ----------------------------
-- Table structure for order_package
-- ----------------------------
DROP TABLE IF EXISTS `order_package`;
CREATE TABLE `order_package`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `order_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '订单号',
  `logistics_company` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '物流公司',
  `tracking_no` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '快递单号/运单号',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` tinyint(1) NOT NULL DEFAULT 0 COMMENT '逻辑删除标识(0:未删除,1:已删除)',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_order_no`(`order_no` ASC) USING BTREE,
  INDEX `idx_tracking_no`(`tracking_no` ASC) USING BTREE,
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 8 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '订单包裹表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of order_package
-- ----------------------------
INSERT INTO `order_package` VALUES (1, 'O17609488080493009', '顺丰速运', '11111', '2025-10-21 17:49:14', '2025-10-21 18:11:57', 0);
INSERT INTO `order_package` VALUES (2, 'O17610417961936468', '中通快递', '76753042586549', '2025-10-21 19:01:11', '2025-10-21 20:35:11', 0);
INSERT INTO `order_package` VALUES (3, 'O17610570220315457', '中通快递', '76753042586549', '2025-10-21 22:31:00', '2025-10-22 10:41:31', 0);
INSERT INTO `order_package` VALUES (4, 'O17611011476263559', '中通快递', '76753042586549', '2025-10-22 10:46:33', '2025-10-22 10:46:33', 0);
INSERT INTO `order_package` VALUES (5, 'O17611385337758237', '中通快递', '76753042586549', '2025-10-22 21:09:39', '2025-10-22 21:09:39', 0);
INSERT INTO `order_package` VALUES (6, 'O17611394197674973', '中通快递', '76753042586549', '2025-10-22 21:24:20', '2025-10-22 21:24:20', 0);
INSERT INTO `order_package` VALUES (7, 'O17612236654943539', '顺丰速运', '76752797368815', '2025-10-24 00:56:33', '2025-10-24 00:56:33', 0);

-- ----------------------------
-- Table structure for order_package_item
-- ----------------------------
DROP TABLE IF EXISTS `order_package_item`;
CREATE TABLE `order_package_item`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `package_id` bigint NOT NULL COMMENT '包裹ID',
  `order_item_id` bigint NOT NULL COMMENT '订单项ID',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` tinyint(1) NOT NULL DEFAULT 0 COMMENT '逻辑删除标识(0:未删除,1:已删除)',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_package_id`(`package_id` ASC) USING BTREE,
  INDEX `idx_order_item_id`(`order_item_id` ASC) USING BTREE,
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE,
  CONSTRAINT `fk_order_package_item_order_item` FOREIGN KEY (`order_item_id`) REFERENCES `order_item` (`id`) ON DELETE CASCADE ON UPDATE RESTRICT,
  CONSTRAINT `fk_order_package_item_package` FOREIGN KEY (`package_id`) REFERENCES `order_package` (`id`) ON DELETE CASCADE ON UPDATE RESTRICT
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '订单包裹项关联表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of order_package_item
-- ----------------------------

-- ----------------------------
-- Table structure for order_state_log
-- ----------------------------
DROP TABLE IF EXISTS `order_state_log`;
CREATE TABLE `order_state_log`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `order_id` bigint NOT NULL COMMENT '订单ID',
  `order_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '订单号',
  `from_state` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '原状态',
  `to_state` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '目标状态',
  `event` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '触发事件',
  `operator_id` bigint NULL DEFAULT NULL COMMENT '操作人ID',
  `operator_name` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '操作人姓名',
  `remark` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '备注',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_order_id`(`order_id` ASC) USING BTREE,
  INDEX `idx_order_no`(`order_no` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '订单状态日志表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of order_state_log
-- ----------------------------

-- ----------------------------
-- Table structure for payment_callback
-- ----------------------------
DROP TABLE IF EXISTS `payment_callback`;
CREATE TABLE `payment_callback`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '涓婚敭ID',
  `pay_order_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '鏀?粯璁㈠崟鍙',
  `callback_type` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '鍥炶皟绫诲瀷锛歅AY_SUCCESS,PAY_FAIL,REFUND_SUCCESS绛',
  `channel` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '鏀?粯娓犻亾锛歐ECHAT,ALIPAY绛',
  `third_pay_no` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '绗?笁鏂规敮浠樻祦姘村彿',
  `callback_data` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '鍥炶皟鍘熷?鏁版嵁',
  `signature` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '鍥炶皟绛惧悕',
  `verify_result` tinyint NULL DEFAULT 0 COMMENT '楠岀?缁撴灉锛?-鏈?獙璇侊紝1-楠岃瘉鎴愬姛锛?-楠岃瘉澶辫触',
  `process_result` tinyint NULL DEFAULT 0 COMMENT '澶勭悊缁撴灉锛?-鏈??鐞嗭紝1-澶勭悊鎴愬姛锛?-澶勭悊澶辫触',
  `dead` tinyint NULL DEFAULT 0 COMMENT '是否死信',
  `last_retry_time` datetime NULL DEFAULT NULL COMMENT '涓婃?閲嶈瘯鏃堕棿',
  `retry_count` int NULL DEFAULT 0 COMMENT '閲嶈瘯娆℃暟',
  `process_msg` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '澶勭悊缁撴灉娑堟伅',
  `client_ip` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '鍥炶皟鏉ユ簮IP',
  `user_agent` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT 'User-Agent',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '鍒涘缓鏃堕棿',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_pay_order_no`(`pay_order_no` ASC) USING BTREE,
  INDEX `idx_callback_type`(`callback_type` ASC) USING BTREE,
  INDEX `idx_channel`(`channel` ASC) USING BTREE,
  INDEX `idx_third_pay_no`(`third_pay_no` ASC) USING BTREE,
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE,
  INDEX `idx_verify_result`(`verify_result` ASC) USING BTREE,
  INDEX `idx_process_result`(`process_result` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '支付回调通知记录' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of payment_callback
-- ----------------------------

-- ----------------------------
-- Table structure for payment_channel_config
-- ----------------------------
DROP TABLE IF EXISTS `payment_channel_config`;
CREATE TABLE `payment_channel_config`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `channel_code` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '渠道编码（如 WECHAT_MP“微信公众号”、ALIPAY“支付宝”），系统内唯一标记渠道',
  `channel_name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '渠道名称（如 “微信支付”“支付宝 APP 支付”），方便人工识别',
  `merchant_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '商户号（各渠道对应的商户唯一编号，如微信 / 支付宝商户号）',
  `app_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '应用 ID（渠道关联的应用标识，如微信公众号的appid）',
  `app_secret` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '应用秘钥（用于接口鉴权、签名，如微信的appSecret）',
  `private_key` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL COMMENT '私钥 / 公钥（用于加密、签名、验签等安全场景，如 RSA 密钥对）',
  `public_key` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL COMMENT '私钥 / 公钥（用于加密、签名、验签等安全场景，如 RSA 密钥对）',
  `sign_type` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT 'RSA2' COMMENT '签名类型（如 MD5/RSA，指定渠道的签名算法）',
  `gateway_url` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '网关地址（发起渠道请求的目标接口，如支付接口地址）',
  `notify_url` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '回调地址（渠道异步通知结果的地址，如支付成功后通知业务系统的地址）。',
  `is_enabled` tinyint NOT NULL DEFAULT 1 COMMENT '是否启用（1启用、0禁用，控制渠道是否可被系统使用）',
  `sort_order` int NULL DEFAULT 0 COMMENT '排序值（用于渠道列表的展示顺序）',
  `remark` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '备注（渠道的额外说明）。',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建、最后更新的时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '记录创建、最后更新的时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_channel_code`(`channel_code` ASC) USING BTREE,
  INDEX `idx_is_enabled`(`is_enabled` ASC) USING BTREE,
  INDEX `idx_sort_order`(`sort_order` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 4 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '支付渠道参数配置' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of payment_channel_config
-- ----------------------------
INSERT INTO `payment_channel_config` VALUES (1, 'WECHAT_MP', 'WeChat Mini Program', 'MCH_WECHAT_DEMO', 'wx_app_id_demo', NULL, NULL, NULL, 'RSA2', NULL, NULL, 1, 1, NULL, '2025-08-27 01:17:58', '2025-08-27 01:17:58');
INSERT INTO `payment_channel_config` VALUES (2, 'ALIPAY_MP', 'Alipay Mini Program', 'MCH_ALIPAY_DEMO', 'alipay_app_id_demo', NULL, NULL, NULL, 'RSA2', NULL, NULL, 1, 2, NULL, '2025-08-27 01:17:58', '2025-08-27 01:17:58');
INSERT INTO `payment_channel_config` VALUES (3, 'BALANCE', 'Balance Payment', 'PLATFORM_WALLET', '', NULL, NULL, NULL, 'RSA2', NULL, NULL, 1, 3, NULL, '2025-08-27 01:17:58', '2025-08-27 01:17:58');

-- ----------------------------
-- Table structure for payment_order
-- ----------------------------
DROP TABLE IF EXISTS `payment_order`;
CREATE TABLE `payment_order`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '涓婚敭ID',
  `pay_order_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '支付订单好',
  `biz_order_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '业务订单号',
  `user_id` bigint NOT NULL COMMENT '用户id',
  `merchant_id` bigint NULL DEFAULT NULL COMMENT '商户id',
  `merchant_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '商户号',
  `payment_amount` decimal(15, 2) NOT NULL COMMENT '支付金额',
  `actual_amount` decimal(15, 2) NULL DEFAULT NULL COMMENT '实际支付金额',
  `currency` varchar(8) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT 'CNY' COMMENT '货币',
  `pay_method` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '支付方式：WECHAT_MP,ALIPAY_MP,BALANCE等',
  `pay_scene` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '支付场景：MINI_PROGRAM,APP,H5,PC等',
  `pay_status` tinyint NOT NULL DEFAULT 1 COMMENT '支付状态：1-待支付，2-支付中，3-支付成功，4-支付失败，5-已关闭，6-已退款',
  `third_pay_no` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '第三方支付流水号',
  `prepay_id` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '棰勬敮浠樹氦鏄撲細璇濇爣璇',
  `pay_params` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL COMMENT '鏀?粯鍙傛暟JSON锛堣皟璧锋敮浠樻墍闇?弬鏁帮級',
  `pay_time` datetime NULL DEFAULT NULL COMMENT '鏀?粯瀹屾垚鏃堕棿',
  `expire_time` datetime NULL DEFAULT NULL COMMENT '璁㈠崟杩囨湡鏃堕棿',
  `notify_url` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '寮傛?閫氱煡鍦板潃',
  `return_url` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '鍚屾?璺宠浆鍦板潃',
  `subject` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '鏀?粯涓婚?',
  `body` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '鏀?粯鎻忚堪',
  `attach` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '闄勫姞鏁版嵁',
  `client_ip` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '瀹㈡埛绔疘P',
  `remark` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '澶囨敞',
  `callback_count` int NULL DEFAULT 0 COMMENT '鍥炶皟娆℃暟缁熻?',
  `last_callback_time` datetime NULL DEFAULT NULL COMMENT '鏈?悗鍥炶皟鏃堕棿',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '鍒涘缓鏃堕棿',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '鏇存柊鏃堕棿',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_pay_order_no`(`pay_order_no` ASC) USING BTREE,
  INDEX `idx_biz_order_no`(`biz_order_no` ASC) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_merchant_id`(`merchant_id` ASC) USING BTREE,
  INDEX `idx_pay_status`(`pay_status` ASC) USING BTREE,
  INDEX `idx_pay_method`(`pay_method` ASC) USING BTREE,
  INDEX `idx_third_pay_no`(`third_pay_no` ASC) USING BTREE,
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE,
  INDEX `idx_expire_time`(`expire_time` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 140 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '支付交易订单' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of payment_order
-- ----------------------------
INSERT INTO `payment_order` VALUES (1, 'PAY1759291617188e8364cdf', 'O17592916165748097', 94, NULL, 'MCH_WECHAT_DEMO', 0.00, 0.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1759291617286', '{\"amount\":\"0.00\",\"payOrderNo\":\"PAY1759291617188e8364cdf\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1759291617286\",\"body\":\"订单号:O17592916165748097\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-01 12:36:57', NULL, NULL, '订单支付-Boos', '订单号:O17592916165748097', NULL, '192.168.1.8', NULL, 0, NULL, '2025-10-01 12:06:57', '2025-10-01 12:06:57');
INSERT INTO `payment_order` VALUES (2, 'PAY17592916772492df27bf7', 'O17592916765843398', 94, NULL, 'MCH_WECHAT_DEMO', 0.00, 0.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1759291677341', '{\"amount\":\"0.00\",\"payOrderNo\":\"PAY17592916772492df27bf7\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1759291677341\",\"body\":\"订单号:O17592916765843398\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-01 12:37:57', NULL, NULL, '订单支付-Boos', '订单号:O17592916765843398', NULL, '192.168.1.4', NULL, 0, NULL, '2025-10-01 12:07:57', '2025-10-01 12:07:57');
INSERT INTO `payment_order` VALUES (3, 'PAY1759291778688d01b1f75', 'O17592917781188978', 94, NULL, 'MCH_WECHAT_DEMO', 0.00, 0.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1759291778769', '{\"amount\":\"0.00\",\"payOrderNo\":\"PAY1759291778688d01b1f75\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1759291778769\",\"body\":\"订单号:O17592917781188978\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-01 12:39:39', NULL, NULL, '订单支付-Boos', '订单号:O17592917781188978', NULL, '192.168.1.8', NULL, 0, NULL, '2025-10-01 12:09:39', '2025-10-01 12:09:39');
INSERT INTO `payment_order` VALUES (4, 'PAY17592918184414e6553ee', 'O17592918177527384', 94, NULL, 'MCH_WECHAT_DEMO', 0.00, 0.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1759291818579', '{\"amount\":\"0.00\",\"payOrderNo\":\"PAY17592918184414e6553ee\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1759291818579\",\"body\":\"订单号:O17592918177527384\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-01 12:40:18', NULL, NULL, '订单支付-Boos', '订单号:O17592918177527384', NULL, '192.168.1.4', NULL, 0, NULL, '2025-10-01 12:10:18', '2025-10-01 12:10:18');
INSERT INTO `payment_order` VALUES (5, 'PAY1759291828601858b1468', 'O17592918279821722', 94, NULL, 'MCH_WECHAT_DEMO', 0.00, 0.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1759291828677', '{\"amount\":\"0.00\",\"payOrderNo\":\"PAY1759291828601858b1468\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1759291828677\",\"body\":\"订单号:O17592918279821722\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-01 12:40:29', NULL, NULL, '订单支付-Boos', '订单号:O17592918279821722', NULL, '192.168.1.4', NULL, 0, NULL, '2025-10-01 12:10:29', '2025-10-01 12:10:29');
INSERT INTO `payment_order` VALUES (6, 'PAY175929194970435d62890', 'O17592919490832791', 94, NULL, 'MCH_WECHAT_DEMO', 0.00, 0.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1759291949778', '{\"amount\":\"0.00\",\"payOrderNo\":\"PAY175929194970435d62890\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1759291949778\",\"body\":\"订单号:O17592919490832791\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-01 12:42:30', NULL, NULL, '订单支付-Boos', '订单号:O17592919490832791', NULL, '192.168.1.8', NULL, 0, NULL, '2025-10-01 12:12:30', '2025-10-01 12:12:30');
INSERT INTO `payment_order` VALUES (7, 'PAY175929200754932d55d8a', 'O17592920070164132', 94, NULL, 'MCH_WECHAT_DEMO', 0.00, 0.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1759292007628', '{\"amount\":\"0.00\",\"payOrderNo\":\"PAY175929200754932d55d8a\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1759292007628\",\"body\":\"订单号:O17592920070164132\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-01 12:43:28', NULL, NULL, '订单支付-Boos', '订单号:O17592920070164132', NULL, '192.168.1.8', NULL, 0, NULL, '2025-10-01 12:13:28', '2025-10-01 12:13:28');
INSERT INTO `payment_order` VALUES (8, 'PAY17592920408780486534d', 'O17592920402694394', 94, NULL, 'MCH_WECHAT_DEMO', 0.00, 0.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1759292040951', '{\"amount\":\"0.00\",\"payOrderNo\":\"PAY17592920408780486534d\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1759292040951\",\"body\":\"订单号:O17592920402694394\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-01 12:44:01', NULL, NULL, '订单支付-Boos', '订单号:O17592920402694394', NULL, '192.168.1.4', NULL, 0, NULL, '2025-10-01 12:14:01', '2025-10-01 12:14:01');
INSERT INTO `payment_order` VALUES (9, 'PAY1759292046379aba7a224', 'O17592920458428523', 94, NULL, 'MCH_WECHAT_DEMO', 0.00, 0.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1759292046447', '{\"amount\":\"0.00\",\"payOrderNo\":\"PAY1759292046379aba7a224\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1759292046447\",\"body\":\"订单号:O17592920458428523\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-01 12:44:06', NULL, NULL, '订单支付-Boos', '订单号:O17592920458428523', NULL, '192.168.1.4', NULL, 0, NULL, '2025-10-01 12:14:06', '2025-10-01 12:14:06');
INSERT INTO `payment_order` VALUES (21, 'PAY1759297420400fadf20b5', 'O17592974198114329', 94, NULL, 'MCH_WECHAT_DEMO', 38.00, 38.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1759297420522', '{\"amount\":\"38.00\",\"payOrderNo\":\"PAY1759297420400fadf20b5\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1759297420522\",\"body\":\"订单号:O17592974198114329\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-01 14:13:40', NULL, NULL, '订单支付-Boos', '订单号:O17592974198114329', NULL, '192.168.1.8', NULL, 0, NULL, '2025-10-01 13:43:40', '2025-10-01 13:43:40');
INSERT INTO `payment_order` VALUES (22, 'PAY1759297468835931b7c19', 'O17592974682434713', 94, NULL, 'MCH_WECHAT_DEMO', 38.00, 38.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1759297468961', '{\"amount\":\"38.00\",\"payOrderNo\":\"PAY1759297468835931b7c19\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1759297468961\",\"body\":\"订单号:O17592974682434713\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-01 14:14:29', NULL, NULL, '订单支付-Boos', '订单号:O17592974682434713', NULL, '192.168.1.8', NULL, 0, NULL, '2025-10-01 13:44:29', '2025-10-01 13:44:29');
INSERT INTO `payment_order` VALUES (23, 'PAY1759297525798da2d701a', 'O17592975252663084', 94, NULL, 'MCH_WECHAT_DEMO', 38.00, 38.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1759297525905', '{\"amount\":\"38.00\",\"payOrderNo\":\"PAY1759297525798da2d701a\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1759297525905\",\"body\":\"订单号:O17592975252663084\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-01 14:15:26', NULL, NULL, '订单支付-Boos', '订单号:O17592975252663084', NULL, '192.168.1.8', NULL, 0, NULL, '2025-10-01 13:45:26', '2025-10-01 13:45:26');
INSERT INTO `payment_order` VALUES (24, 'PAY17592976654466fb4c317', 'O17592976648381669', 94, NULL, 'MCH_WECHAT_DEMO', 38.00, 38.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1759297665577', '{\"amount\":\"38.00\",\"payOrderNo\":\"PAY17592976654466fb4c317\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1759297665577\",\"body\":\"订单号:O17592976648381669\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-01 14:17:45', NULL, NULL, '订单支付-Boos', '订单号:O17592976648381669', NULL, '192.168.1.8', NULL, 0, NULL, '2025-10-01 13:47:45', '2025-10-01 13:47:45');
INSERT INTO `payment_order` VALUES (25, 'PAY175929767887198475f2e', 'O17592976783409019', 94, NULL, 'MCH_WECHAT_DEMO', 38.00, 38.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1759297678992', '{\"amount\":\"38.00\",\"payOrderNo\":\"PAY175929767887198475f2e\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1759297678992\",\"body\":\"订单号:O17592976783409019\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-01 14:17:59', NULL, NULL, '订单支付-Boos', '订单号:O17592976783409019', NULL, '192.168.1.8', NULL, 0, NULL, '2025-10-01 13:47:59', '2025-10-01 13:47:59');
INSERT INTO `payment_order` VALUES (26, 'PAY1759297744969e6913ac4', 'O17592977444292473', 94, NULL, 'MCH_WECHAT_DEMO', 38.00, 38.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1759297745071', '{\"amount\":\"38.00\",\"payOrderNo\":\"PAY1759297744969e6913ac4\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1759297745071\",\"body\":\"订单号:O17592977444292473\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-01 14:19:05', NULL, NULL, '订单支付-Boos', '订单号:O17592977444292473', NULL, '192.168.1.8', NULL, 0, NULL, '2025-10-01 13:49:05', '2025-10-01 13:49:05');
INSERT INTO `payment_order` VALUES (27, 'PAY175929777969860fc4943', 'O17592977791573800', 94, NULL, 'MCH_WECHAT_DEMO', 38.00, 38.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1759297780058', '{\"amount\":\"38.00\",\"payOrderNo\":\"PAY175929777969860fc4943\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1759297780058\",\"body\":\"订单号:O17592977791573800\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-01 14:19:40', NULL, NULL, '订单支付-Boos', '订单号:O17592977791573800', NULL, '192.168.1.4', NULL, 0, NULL, '2025-10-01 13:49:40', '2025-10-01 13:49:40');
INSERT INTO `payment_order` VALUES (28, 'PAY1759298030326af85acf3', 'O17592980298265190', 94, NULL, 'MCH_WECHAT_DEMO', 38.00, 38.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1759298030430', '{\"amount\":\"38.00\",\"payOrderNo\":\"PAY1759298030326af85acf3\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1759298030430\",\"body\":\"订单号:O17592980298265190\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-01 14:23:50', NULL, NULL, '订单支付-Boos', '订单号:O17592980298265190', NULL, '192.168.1.4', NULL, 0, NULL, '2025-10-01 13:53:50', '2025-10-01 13:53:50');
INSERT INTO `payment_order` VALUES (29, 'PAY17592987261951e88b234', 'O17592987256488803', 94, NULL, 'MCH_WECHAT_DEMO', 108.00, 108.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1759298726297', '{\"amount\":\"108.00\",\"payOrderNo\":\"PAY17592987261951e88b234\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1759298726297\",\"body\":\"订单号:O17592987256488803\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-01 14:35:26', NULL, NULL, '订单支付-Boos', '订单号:O17592987256488803', NULL, '192.168.1.8', NULL, 0, NULL, '2025-10-01 14:05:26', '2025-10-01 14:05:26');
INSERT INTO `payment_order` VALUES (30, 'PAY1759298797164ae8a8468', 'O17592987965559989', 94, NULL, 'MCH_WECHAT_DEMO', 38.00, 38.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1759298797271', '{\"amount\":\"38.00\",\"payOrderNo\":\"PAY1759298797164ae8a8468\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1759298797271\",\"body\":\"订单号:O17592987965559989\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-01 14:36:37', NULL, NULL, '订单支付-Boos', '订单号:O17592987965559989', NULL, '192.168.1.4', NULL, 0, NULL, '2025-10-01 14:06:37', '2025-10-01 14:06:37');
INSERT INTO `payment_order` VALUES (31, 'PAY17592989067573deabd50', 'O17592989060953089', 94, NULL, 'MCH_WECHAT_DEMO', 38.00, 38.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1759298906877', '{\"amount\":\"38.00\",\"payOrderNo\":\"PAY17592989067573deabd50\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1759298906877\",\"body\":\"订单号:O17592989060953089\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-01 14:38:27', NULL, NULL, '订单支付-Boos', '订单号:O17592989060953089', NULL, '192.168.1.4', NULL, 0, NULL, '2025-10-01 14:08:27', '2025-10-01 14:08:27');
INSERT INTO `payment_order` VALUES (32, 'PAY175929929346141e69329', 'O17592992928343910', 94, NULL, 'MCH_WECHAT_DEMO', 38.00, 38.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1759299293564', '{\"amount\":\"38.00\",\"payOrderNo\":\"PAY175929929346141e69329\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1759299293564\",\"body\":\"订单号:O17592992928343910\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-01 14:44:53', NULL, NULL, '订单支付-Boos', '订单号:O17592992928343910', NULL, '192.168.1.4', NULL, 0, NULL, '2025-10-01 14:14:53', '2025-10-01 14:14:53');
INSERT INTO `payment_order` VALUES (33, 'PAY17593011238407e62601f', 'O17593011182064769', 94, NULL, 'MCH_WECHAT_DEMO', 0.01, 0.01, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1759301123954', '{\"amount\":\"0.01\",\"payOrderNo\":\"PAY17593011238407e62601f\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1759301123954\",\"body\":\"订单号:O17593011182064769\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-01 15:15:24', NULL, NULL, '订单支付-Boos', '订单号:O17593011182064769', NULL, '192.168.1.8', NULL, 0, NULL, '2025-10-01 14:45:24', '2025-10-01 14:45:24');
INSERT INTO `payment_order` VALUES (34, 'PAY1759302518816b32317b4', 'O17593025182204103', 94, NULL, 'MCH_WECHAT_DEMO', 0.01, 0.01, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1759302518937', '{\"amount\":\"0.01\",\"payOrderNo\":\"PAY1759302518816b32317b4\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1759302518937\",\"body\":\"订单号:O17593025182204103\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-01 15:38:39', NULL, NULL, '订单支付-Boos', '订单号:O17593025182204103', NULL, '192.168.1.4', NULL, 0, NULL, '2025-10-01 15:08:39', '2025-10-01 15:08:39');
INSERT INTO `payment_order` VALUES (35, 'PAY1759730662089609eb713', 'O17597306615014949', 94, NULL, 'MCH_WECHAT_DEMO', 38.00, 38.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1759730662201', '{\"amount\":\"38.00\",\"payOrderNo\":\"PAY1759730662089609eb713\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1759730662201\",\"body\":\"订单号:O17597306615014949\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-06 14:34:22', NULL, NULL, '订单支付-Boos', '订单号:O17597306615014949', NULL, '192.168.1.2', NULL, 0, NULL, '2025-10-06 14:04:22', '2025-10-06 14:04:22');
INSERT INTO `payment_order` VALUES (36, 'PAY1759730698534461224f7', 'O17597306980204761', 94, NULL, 'MCH_WECHAT_DEMO', 38.00, 38.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1759730698666', '{\"amount\":\"38.00\",\"payOrderNo\":\"PAY1759730698534461224f7\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1759730698666\",\"body\":\"订单号:O17597306980204761\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-06 14:34:59', NULL, NULL, '订单支付-Boos', '订单号:O17597306980204761', NULL, '192.168.1.4', NULL, 0, NULL, '2025-10-06 14:04:59', '2025-10-06 14:04:59');
INSERT INTO `payment_order` VALUES (37, 'PAY175973070854018bccbd2', 'O17597307080042946', 94, NULL, 'MCH_WECHAT_DEMO', 38.00, 38.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1759730708642', '{\"amount\":\"38.00\",\"payOrderNo\":\"PAY175973070854018bccbd2\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1759730708642\",\"body\":\"订单号:O17597307080042946\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-06 14:35:09', NULL, NULL, '订单支付-Boos', '订单号:O17597307080042946', NULL, '192.168.1.4', NULL, 0, NULL, '2025-10-06 14:05:09', '2025-10-06 14:05:09');
INSERT INTO `payment_order` VALUES (38, 'PAY175973676232008c1318f', 'O17597367618016617', 94, NULL, 'MCH_WECHAT_DEMO', 45.00, 45.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1759736762432', '{\"amount\":\"45.00\",\"payOrderNo\":\"PAY175973676232008c1318f\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1759736762432\",\"body\":\"订单号:O17597367618016617\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-06 16:16:02', NULL, NULL, '订单支付-Boos', '订单号:O17597367618016617', NULL, '192.168.1.2', NULL, 0, NULL, '2025-10-06 15:46:02', '2025-10-06 15:46:02');
INSERT INTO `payment_order` VALUES (39, 'PAY17597582025790c8e6b8b', 'O17597582013919632', 94, NULL, 'MCH_WECHAT_DEMO', 45.00, 45.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1759758202991', '{\"amount\":\"45.00\",\"payOrderNo\":\"PAY17597582025790c8e6b8b\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1759758202991\",\"body\":\"订单号:O17597582013919632\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-06 22:13:23', NULL, NULL, '订单支付-Boos', '订单号:O17597582013919632', NULL, '192.168.1.2', NULL, 0, NULL, '2025-10-06 21:43:23', '2025-10-06 21:43:23');
INSERT INTO `payment_order` VALUES (40, 'PAY17597582168459558b9aa', 'O17597582162005938', 94, NULL, 'MCH_WECHAT_DEMO', 4.00, 4.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1759758216952', '{\"amount\":\"4.00\",\"payOrderNo\":\"PAY17597582168459558b9aa\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1759758216952\",\"body\":\"订单号:O17597582162005938\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-06 22:13:37', NULL, NULL, '订单支付-Boos', '订单号:O17597582162005938', NULL, '192.168.1.2', NULL, 0, NULL, '2025-10-06 21:43:37', '2025-10-06 21:43:37');
INSERT INTO `payment_order` VALUES (41, 'PAY17598059799113dd839ee', 'O17598059798139076', 94, NULL, 'MCH_WECHAT_DEMO', 45.00, 45.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1759805979922', '{\"amount\":\"45.00\",\"payOrderNo\":\"PAY17598059799113dd839ee\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1759805979922\",\"body\":\"订单号:O17598059798139076\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-07 11:29:40', NULL, NULL, '订单支付-Boos', '订单号:O17598059798139076', NULL, '42.92.60.43', NULL, 0, NULL, '2025-10-07 10:59:40', '2025-10-07 10:59:40');
INSERT INTO `payment_order` VALUES (42, 'PAY1759805985367d51a91ea', 'O17598059852115824', 94, NULL, 'MCH_WECHAT_DEMO', 45.00, 45.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1759805985376', '{\"amount\":\"45.00\",\"payOrderNo\":\"PAY1759805985367d51a91ea\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1759805985376\",\"body\":\"订单号:O17598059852115824\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-07 11:29:45', NULL, NULL, '订单支付-Boos', '订单号:O17598059852115824', NULL, '42.92.60.43', NULL, 0, NULL, '2025-10-07 10:59:45', '2025-10-07 10:59:45');
INSERT INTO `payment_order` VALUES (43, 'PAY1759806370558fa5f6604', 'O17598063704183302', 85, NULL, 'MCH_WECHAT_DEMO', 4.00, 4.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1759806370568', '{\"amount\":\"4.00\",\"payOrderNo\":\"PAY1759806370558fa5f6604\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1759806370568\",\"body\":\"订单号:O17598063704183302\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-07 11:36:11', NULL, NULL, '订单支付-Boos', '订单号:O17598063704183302', NULL, '39.144.197.23', NULL, 0, NULL, '2025-10-07 11:06:11', '2025-10-07 11:06:11');
INSERT INTO `payment_order` VALUES (44, 'PAY17598063921762ce3e433', 'O17598063920321834', 85, NULL, 'MCH_WECHAT_DEMO', 45.00, 45.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1759806392185', '{\"amount\":\"45.00\",\"payOrderNo\":\"PAY17598063921762ce3e433\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1759806392185\",\"body\":\"订单号:O17598063920321834\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-07 11:36:32', NULL, NULL, '订单支付-Boos', '订单号:O17598063920321834', NULL, '39.144.197.23', NULL, 0, NULL, '2025-10-07 11:06:32', '2025-10-07 11:06:32');
INSERT INTO `payment_order` VALUES (45, 'PAY17598071988604826fe93', 'O17598071987555208', 82, NULL, 'MCH_WECHAT_DEMO', 120.00, 120.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1759807198868', '{\"amount\":\"120.00\",\"payOrderNo\":\"PAY17598071988604826fe93\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1759807198868\",\"body\":\"订单号:O17598071987555208\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-07 11:49:59', NULL, NULL, '订单支付-Boos', '订单号:O17598071987555208', NULL, '124.88.79.17', NULL, 0, NULL, '2025-10-07 11:19:59', '2025-10-07 11:19:59');
INSERT INTO `payment_order` VALUES (46, 'PAY17598072071140bbca3b4', 'O17598072070115086', 82, NULL, 'MCH_WECHAT_DEMO', 45.00, 45.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1759807207122', '{\"amount\":\"45.00\",\"payOrderNo\":\"PAY17598072071140bbca3b4\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1759807207122\",\"body\":\"订单号:O17598072070115086\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-07 11:50:07', NULL, NULL, '订单支付-Boos', '订单号:O17598072070115086', NULL, '124.88.79.17', NULL, 0, NULL, '2025-10-07 11:20:07', '2025-10-07 11:20:07');
INSERT INTO `payment_order` VALUES (47, 'PAY175980723520855f9792d', 'O17598072350123899', 82, NULL, 'MCH_WECHAT_DEMO', 4.00, 4.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1759807235216', '{\"amount\":\"4.00\",\"payOrderNo\":\"PAY175980723520855f9792d\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1759807235216\",\"body\":\"订单号:O17598072350123899\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-07 11:50:35', NULL, NULL, '订单支付-Boos', '订单号:O17598072350123899', NULL, '124.88.79.17', NULL, 0, NULL, '2025-10-07 11:20:35', '2025-10-07 11:20:35');
INSERT INTO `payment_order` VALUES (48, 'PAY17598072431159444a0b6', 'O17598072429997005', 82, NULL, 'MCH_WECHAT_DEMO', 4.00, 4.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1759807243123', '{\"amount\":\"4.00\",\"payOrderNo\":\"PAY17598072431159444a0b6\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1759807243123\",\"body\":\"订单号:O17598072429997005\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-07 11:50:43', NULL, NULL, '订单支付-Boos', '订单号:O17598072429997005', NULL, '124.88.79.17', NULL, 0, NULL, '2025-10-07 11:20:43', '2025-10-07 11:20:43');
INSERT INTO `payment_order` VALUES (49, 'PAY1759807251807276a2f4e', 'O17598072516959464', 82, NULL, 'MCH_WECHAT_DEMO', 4.00, 4.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1759807251816', '{\"amount\":\"4.00\",\"payOrderNo\":\"PAY1759807251807276a2f4e\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1759807251816\",\"body\":\"订单号:O17598072516959464\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-07 11:50:52', NULL, NULL, '订单支付-Boos', '订单号:O17598072516959464', NULL, '124.88.79.17', NULL, 0, NULL, '2025-10-07 11:20:52', '2025-10-07 11:20:52');
INSERT INTO `payment_order` VALUES (50, 'PAY17598073298183a455155', 'O17598073297102973', 82, NULL, 'MCH_WECHAT_DEMO', 45.00, 45.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1759807329826', '{\"amount\":\"45.00\",\"payOrderNo\":\"PAY17598073298183a455155\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1759807329826\",\"body\":\"订单号:O17598073297102973\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-07 11:52:10', NULL, NULL, '订单支付-Boos', '订单号:O17598073297102973', NULL, '124.88.79.17', NULL, 0, NULL, '2025-10-07 11:22:10', '2025-10-07 11:22:10');
INSERT INTO `payment_order` VALUES (51, 'PAY1759809511660751c2d45', 'O17598095115739786', 82, NULL, 'MCH_WECHAT_DEMO', 45.00, 45.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1759809511665', '{\"amount\":\"45.00\",\"payOrderNo\":\"PAY1759809511660751c2d45\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1759809511665\",\"body\":\"订单号:O17598095115739786\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-07 12:28:32', NULL, NULL, '订单支付-Boos', '订单号:O17598095115739786', NULL, '124.88.79.17', NULL, 0, NULL, '2025-10-07 11:58:32', '2025-10-07 11:58:32');
INSERT INTO `payment_order` VALUES (52, 'PAY175980953472364d58c49', 'O17598095346229673', 82, NULL, 'MCH_WECHAT_DEMO', 4.00, 4.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1759809534728', '{\"amount\":\"4.00\",\"payOrderNo\":\"PAY175980953472364d58c49\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1759809534728\",\"body\":\"订单号:O17598095346229673\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-07 12:28:55', NULL, NULL, '订单支付-Boos', '订单号:O17598095346229673', NULL, '124.88.79.17', NULL, 0, NULL, '2025-10-07 11:58:55', '2025-10-07 11:58:55');
INSERT INTO `payment_order` VALUES (53, 'PAY175981217373198a5600c', 'O17598121736239793', 82, NULL, 'MCH_WECHAT_DEMO', 45.00, 45.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1759812173739', '{\"amount\":\"45.00\",\"payOrderNo\":\"PAY175981217373198a5600c\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1759812173739\",\"body\":\"订单号:O17598121736239793\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-07 13:12:54', NULL, NULL, '订单支付-Boos', '订单号:O17598121736239793', NULL, '124.88.79.17', NULL, 0, NULL, '2025-10-07 12:42:54', '2025-10-07 12:42:54');
INSERT INTO `payment_order` VALUES (54, 'PAY1759812178649a2d1d400', 'O17598121785475372', 82, NULL, 'MCH_WECHAT_DEMO', 1000.00, 1000.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1759812178657', '{\"amount\":\"1000.00\",\"payOrderNo\":\"PAY1759812178649a2d1d400\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1759812178657\",\"body\":\"订单号:O17598121785475372\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-07 13:12:59', NULL, NULL, '订单支付-Boos', '订单号:O17598121785475372', NULL, '124.88.79.17', NULL, 0, NULL, '2025-10-07 12:42:59', '2025-10-07 12:42:59');
INSERT INTO `payment_order` VALUES (55, 'PAY1759812185429ec7484d5', 'O17598121853313302', 82, NULL, 'MCH_WECHAT_DEMO', 4.00, 4.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1759812185437', '{\"amount\":\"4.00\",\"payOrderNo\":\"PAY1759812185429ec7484d5\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1759812185437\",\"body\":\"订单号:O17598121853313302\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-07 13:13:05', NULL, NULL, '订单支付-Boos', '订单号:O17598121853313302', NULL, '124.88.79.17', NULL, 0, NULL, '2025-10-07 12:43:05', '2025-10-07 12:43:05');
INSERT INTO `payment_order` VALUES (56, 'PAY1759823071260b7f6c793', 'O17598230711591847', 94, NULL, 'MCH_WECHAT_DEMO', 45.00, 45.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1759823071266', '{\"amount\":\"45.00\",\"payOrderNo\":\"PAY1759823071260b7f6c793\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1759823071266\",\"body\":\"订单号:O17598230711591847\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-07 16:14:31', NULL, NULL, '订单支付-Boos', '订单号:O17598230711591847', NULL, '124.152.13.0', NULL, 0, NULL, '2025-10-07 15:44:31', '2025-10-07 15:44:31');
INSERT INTO `payment_order` VALUES (57, 'PAY17598232311238f4a31e4', 'O17598232310093059', 94, NULL, 'MCH_WECHAT_DEMO', 0.01, 0.01, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1759823231131', '{\"amount\":\"0.01\",\"payOrderNo\":\"PAY17598232311238f4a31e4\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1759823231131\",\"body\":\"订单号:O17598232310093059\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-07 16:17:11', NULL, NULL, '订单支付-Boos', '订单号:O17598232310093059', NULL, '124.152.13.0', NULL, 0, NULL, '2025-10-07 15:47:11', '2025-10-07 15:47:11');
INSERT INTO `payment_order` VALUES (58, 'PAY1759827339918ea012d09', 'O17598273397895532', 82, NULL, 'MCH_WECHAT_DEMO', 4.00, 4.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1759827339937', '{\"amount\":\"4.00\",\"payOrderNo\":\"PAY1759827339918ea012d09\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1759827339937\",\"body\":\"订单号:O17598273397895532\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-07 17:25:40', NULL, NULL, '订单支付-Boos', '订单号:O17598273397895532', NULL, '124.88.79.17', NULL, 0, NULL, '2025-10-07 16:55:40', '2025-10-07 16:55:40');
INSERT INTO `payment_order` VALUES (59, 'PAY1759827346761df6d48c0', 'O17598273466305457', 82, NULL, 'MCH_WECHAT_DEMO', 0.01, 0.01, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1759827346767', '{\"amount\":\"0.01\",\"payOrderNo\":\"PAY1759827346761df6d48c0\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1759827346767\",\"body\":\"订单号:O17598273466305457\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-07 17:25:47', NULL, NULL, '订单支付-Boos', '订单号:O17598273466305457', NULL, '124.88.79.17', NULL, 0, NULL, '2025-10-07 16:55:47', '2025-10-07 16:55:47');
INSERT INTO `payment_order` VALUES (60, 'PAY1759831272581525f7003', 'O17598312724421877', 82, NULL, 'MCH_WECHAT_DEMO', 0.01, 0.01, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1759831272593', '{\"amount\":\"0.01\",\"payOrderNo\":\"PAY1759831272581525f7003\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1759831272593\",\"body\":\"订单号:O17598312724421877\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-07 18:31:13', NULL, NULL, '订单支付-Boos', '订单号:O17598312724421877', NULL, '43.242.152.239', NULL, 0, NULL, '2025-10-07 18:01:13', '2025-10-07 18:01:13');
INSERT INTO `payment_order` VALUES (61, 'PAY1759837027644c5737ea2', 'O17598370275134358', 82, NULL, 'MCH_WECHAT_DEMO', 0.01, 0.01, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1759837027654', '{\"amount\":\"0.01\",\"payOrderNo\":\"PAY1759837027644c5737ea2\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1759837027654\",\"body\":\"订单号:O17598370275134358\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-07 20:07:08', NULL, NULL, '订单支付-Boos', '订单号:O17598370275134358', NULL, '43.242.152.239', NULL, 0, NULL, '2025-10-07 19:37:08', '2025-10-07 19:37:08');
INSERT INTO `payment_order` VALUES (62, 'PAY17598722656887d86a3d6', 'O17598722655491946', 82, NULL, 'MCH_WECHAT_DEMO', 4.00, 4.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1759872265702', '{\"amount\":\"4.00\",\"payOrderNo\":\"PAY17598722656887d86a3d6\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1759872265702\",\"body\":\"订单号:O17598722655491946\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-08 05:54:26', NULL, NULL, '订单支付-Boos', '订单号:O17598722655491946', NULL, '124.88.79.17', NULL, 0, NULL, '2025-10-08 05:24:26', '2025-10-08 05:24:26');
INSERT INTO `payment_order` VALUES (63, 'PAY1759873381344c4ac7126', 'O17598733812209072', 82, NULL, 'MCH_WECHAT_DEMO', 0.01, 0.01, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1759873381354', '{\"amount\":\"0.01\",\"payOrderNo\":\"PAY1759873381344c4ac7126\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1759873381354\",\"body\":\"订单号:O17598733812209072\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-08 06:13:01', NULL, NULL, '订单支付-Boos', '订单号:O17598733812209072', NULL, '124.88.79.17', NULL, 0, NULL, '2025-10-08 05:43:01', '2025-10-08 05:43:01');
INSERT INTO `payment_order` VALUES (64, 'PAY17598733919999a9e4fb9', 'O17598733918674016', 82, NULL, 'MCH_WECHAT_DEMO', 4.00, 4.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1759873392007', '{\"amount\":\"4.00\",\"payOrderNo\":\"PAY17598733919999a9e4fb9\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1759873392007\",\"body\":\"订单号:O17598733918674016\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-08 06:13:12', NULL, NULL, '订单支付-Boos', '订单号:O17598733918674016', NULL, '124.88.79.17', NULL, 0, NULL, '2025-10-08 05:43:12', '2025-10-08 05:43:12');
INSERT INTO `payment_order` VALUES (65, 'PAY175990682128531307d04', 'O17599068211962631', 82, NULL, 'MCH_WECHAT_DEMO', 0.01, 0.01, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1759906821290', '{\"amount\":\"0.01\",\"payOrderNo\":\"PAY175990682128531307d04\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1759906821290\",\"body\":\"订单号:O17599068211962631\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-08 15:30:21', NULL, NULL, '订单支付-Boos', '订单号:O17599068211962631', NULL, '124.88.79.17', NULL, 0, NULL, '2025-10-08 15:00:21', '2025-10-08 15:00:21');
INSERT INTO `payment_order` VALUES (66, 'PAY175990682901294910e70', 'O17599068289262814', 82, NULL, 'MCH_WECHAT_DEMO', 0.01, 0.01, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1759906829017', '{\"amount\":\"0.01\",\"payOrderNo\":\"PAY175990682901294910e70\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1759906829017\",\"body\":\"订单号:O17599068289262814\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-08 15:30:29', NULL, NULL, '订单支付-Boos', '订单号:O17599068289262814', NULL, '124.88.79.17', NULL, 0, NULL, '2025-10-08 15:00:29', '2025-10-08 15:00:29');
INSERT INTO `payment_order` VALUES (67, 'PAY1759925702523e6f29c88', 'O17599257023715483', 82, NULL, 'MCH_WECHAT_DEMO', 0.01, 0.01, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1759925702536', '{\"amount\":\"0.01\",\"payOrderNo\":\"PAY1759925702523e6f29c88\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1759925702536\",\"body\":\"订单号:O17599257023715483\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-08 20:45:03', NULL, NULL, '订单支付-Boos', '订单号:O17599257023715483', NULL, '116.178.120.30', NULL, 0, NULL, '2025-10-08 20:15:03', '2025-10-08 20:15:03');
INSERT INTO `payment_order` VALUES (68, 'PAY1759949864384af739e58', 'O17599498642683388', 82, NULL, 'MCH_WECHAT_DEMO', 0.01, 0.01, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1759949864398', '{\"amount\":\"0.01\",\"payOrderNo\":\"PAY1759949864384af739e58\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1759949864398\",\"body\":\"订单号:O17599498642683388\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-09 03:27:44', NULL, NULL, '订单支付-Boos', '订单号:O17599498642683388', NULL, '124.88.79.17', NULL, 0, NULL, '2025-10-09 02:57:44', '2025-10-09 02:57:44');
INSERT INTO `payment_order` VALUES (69, 'PAY1759959513833a44d8bfa', 'O17599595137192729', 82, NULL, 'MCH_WECHAT_DEMO', 1000.00, 1000.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1759959513840', '{\"amount\":\"1000.00\",\"payOrderNo\":\"PAY1759959513833a44d8bfa\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1759959513840\",\"body\":\"订单号:O17599595137192729\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-09 06:08:34', NULL, NULL, '订单支付-Boos', '订单号:O17599595137192729', NULL, '124.88.79.17', NULL, 0, NULL, '2025-10-09 05:38:34', '2025-10-09 05:38:34');
INSERT INTO `payment_order` VALUES (70, 'PAY1760190088158724f87cd', 'O17601900879979874', 188, NULL, 'MCH_WECHAT_DEMO', 0.01, 0.01, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1760190088167', '{\"amount\":\"0.01\",\"payOrderNo\":\"PAY1760190088158724f87cd\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1760190088167\",\"body\":\"订单号:O17601900879979874\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-11 22:11:28', NULL, NULL, '订单支付-Boos', '订单号:O17601900879979874', NULL, '112.97.46.26', NULL, 0, NULL, '2025-10-11 21:41:28', '2025-10-11 21:41:28');
INSERT INTO `payment_order` VALUES (71, 'PAY17602760204047387b2b9', 'O17602760202664818', 82, NULL, 'MCH_WECHAT_DEMO', 120.00, 120.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1760276020417', '{\"amount\":\"120.00\",\"payOrderNo\":\"PAY17602760204047387b2b9\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1760276020417\",\"body\":\"订单号:O17602760202664818\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-12 22:03:40', NULL, NULL, '订单支付-Boos', '订单号:O17602760202664818', NULL, '221.7.7.33', NULL, 0, NULL, '2025-10-12 21:33:40', '2025-10-12 21:33:40');
INSERT INTO `payment_order` VALUES (72, 'PAY17605334985593b37032a', 'O17605334984132174', 193, NULL, 'MCH_WECHAT_DEMO', 0.01, 0.01, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1760533498567', '{\"amount\":\"0.01\",\"payOrderNo\":\"PAY17605334985593b37032a\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1760533498567\",\"body\":\"订单号:O17605334984132174\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-15 21:34:59', NULL, NULL, '订单支付-Boos', '订单号:O17605334984132174', NULL, '223.160.193.173', NULL, 0, NULL, '2025-10-15 21:04:59', '2025-10-15 21:04:59');
INSERT INTO `payment_order` VALUES (73, 'PAY176053352993102421d6d', 'O17605335297937293', 193, NULL, 'MCH_WECHAT_DEMO', 4.00, 4.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1760533529939', '{\"amount\":\"4.00\",\"payOrderNo\":\"PAY176053352993102421d6d\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1760533529939\",\"body\":\"订单号:O17605335297937293\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-15 21:35:30', NULL, NULL, '订单支付-Boos', '订单号:O17605335297937293', NULL, '223.160.193.173', NULL, 0, NULL, '2025-10-15 21:05:30', '2025-10-15 21:05:30');
INSERT INTO `payment_order` VALUES (74, 'PAY1760550975163b9a830ec', 'O17605509750311938', 82, NULL, 'MCH_WECHAT_DEMO', 120.00, 120.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1760550975172', '{\"amount\":\"120.00\",\"payOrderNo\":\"PAY1760550975163b9a830ec\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1760550975172\",\"body\":\"订单号:O17605509750311938\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-16 02:26:15', NULL, NULL, '订单支付-Boos', '订单号:O17605509750311938', NULL, '116.178.172.236', NULL, 0, NULL, '2025-10-16 01:56:15', '2025-10-16 01:56:15');
INSERT INTO `payment_order` VALUES (75, 'PAY1760550985710fa82a728', 'O17605509855588978', 82, NULL, 'MCH_WECHAT_DEMO', 0.01, 0.01, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1760550985718', '{\"amount\":\"0.01\",\"payOrderNo\":\"PAY1760550985710fa82a728\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1760550985718\",\"body\":\"订单号:O17605509855588978\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-16 02:26:26', NULL, NULL, '订单支付-Boos', '订单号:O17605509855588978', NULL, '116.178.172.236', NULL, 0, NULL, '2025-10-16 01:56:26', '2025-10-16 01:56:26');
INSERT INTO `payment_order` VALUES (76, 'PAY1760550991519cbe7c1cc', 'O17605509913674234', 82, NULL, 'MCH_WECHAT_DEMO', 0.01, 0.01, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1760550991530', '{\"amount\":\"0.01\",\"payOrderNo\":\"PAY1760550991519cbe7c1cc\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1760550991530\",\"body\":\"订单号:O17605509913674234\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-16 02:26:32', NULL, NULL, '订单支付-Boos', '订单号:O17605509913674234', NULL, '116.178.172.236', NULL, 0, NULL, '2025-10-16 01:56:32', '2025-10-16 01:56:32');
INSERT INTO `payment_order` VALUES (77, 'PAY17605530127926b661848', 'O17605530126249259', 82, NULL, 'MCH_WECHAT_DEMO', 0.01, 0.01, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1760553012803', '{\"amount\":\"0.01\",\"payOrderNo\":\"PAY17605530127926b661848\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1760553012803\",\"body\":\"订单号:O17605530126249259\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-16 03:00:13', NULL, NULL, '订单支付-Boos', '订单号:O17605530126249259', NULL, '116.178.172.236', NULL, 0, NULL, '2025-10-16 02:30:13', '2025-10-16 02:30:13');
INSERT INTO `payment_order` VALUES (78, 'PAY1760880580570c8c24f12', 'O17608805804092664', 82, NULL, 'MCH_WECHAT_DEMO', 1.00, 1.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1760880580578', '{\"amount\":\"1.00\",\"payOrderNo\":\"PAY1760880580570c8c24f12\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1760880580578\",\"body\":\"订单号:O17608805804092664\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-19 21:59:41', NULL, NULL, '订单支付-Boos', '订单号:O17608805804092664', NULL, '116.178.193.21', NULL, 0, NULL, '2025-10-19 21:29:41', '2025-10-19 21:29:41');
INSERT INTO `payment_order` VALUES (80, 'PAY176088342602495fdda96', 'O17608834250744275', 85, NULL, NULL, 10.00, 10.00, 'CNY', 'BALANCE', 'MINI_PROGRAM', 2, 'BALTXN176088342644413f8c0', NULL, NULL, '2025-10-19 22:17:07', '2025-10-19 22:47:06', NULL, NULL, '订单支付-哈哈哈哈', '订单号:O17608834250744275', NULL, '192.168.1.3', NULL, 0, NULL, '2025-10-19 22:17:06', '2025-10-19 22:17:06');
INSERT INTO `payment_order` VALUES (81, 'PAY17608834929659798fe30', 'O17608834921021194', 85, NULL, NULL, 10.00, 10.00, 'CNY', 'BALANCE', 'MINI_PROGRAM', 2, 'BALTXN17608834933273ae476', NULL, NULL, '2025-10-19 22:18:14', '2025-10-19 22:48:13', NULL, NULL, '订单支付-哈哈哈哈', '订单号:O17608834921021194', NULL, '192.168.1.3', NULL, 0, NULL, '2025-10-19 22:18:13', '2025-10-19 22:18:13');
INSERT INTO `payment_order` VALUES (82, 'PAY17608938151882f582575', 'O17608938150625498', 82, NULL, 'MCH_WECHAT_DEMO', 1.00, 1.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1760893815196', '{\"amount\":\"1.00\",\"payOrderNo\":\"PAY17608938151882f582575\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1760893815196\",\"body\":\"订单号:O17608938150625498\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-20 01:40:15', NULL, NULL, '订单支付-Boos', '订单号:O17608938150625498', NULL, '124.88.72.43', NULL, 0, NULL, '2025-10-20 01:10:15', '2025-10-20 01:10:15');
INSERT INTO `payment_order` VALUES (83, 'PAY1760924906743877474a8', 'O17608823033412795', 85, NULL, NULL, 10.00, 10.00, 'CNY', 'BALANCE', 'MINI_PROGRAM', 2, 'BALTXN17609249073635f4074', NULL, NULL, '2025-10-20 09:48:28', '2025-10-20 10:18:27', NULL, NULL, '订单支付-哈哈哈哈', '订单号:O17608823033412795', NULL, '0:0:0:0:0:0:0:1', NULL, 0, NULL, '2025-10-20 09:48:27', '2025-10-20 09:48:27');
INSERT INTO `payment_order` VALUES (84, 'PAY1760948809043b741cea1', 'O17609488080493009', 85, NULL, NULL, 20.00, 20.00, 'CNY', 'BALANCE', 'MINI_PROGRAM', 2, 'BALTXN1760948809476f0be0a', NULL, NULL, '2025-10-20 16:26:50', '2025-10-20 16:56:49', NULL, NULL, '订单支付-王商品1', '订单号:O17609488080493009', NULL, '192.168.175.106', NULL, 0, NULL, '2025-10-20 16:26:49', '2025-10-20 16:26:49');
INSERT INTO `payment_order` VALUES (85, 'PAY1760949183049973502ae', 'O17609491820997768', 85, NULL, NULL, 20.00, 20.00, 'CNY', 'BALANCE', 'MINI_PROGRAM', 2, 'BALTXN1760949183444183ae8', NULL, NULL, '2025-10-20 16:33:04', '2025-10-20 17:03:03', NULL, NULL, '订单支付-王商品1', '订单号:O17609491820997768', NULL, '192.168.175.106', NULL, 0, NULL, '2025-10-20 16:33:03', '2025-10-20 16:33:03');
INSERT INTO `payment_order` VALUES (86, 'PAY17609520732003d2c7037', 'O17609520722397455', 85, NULL, NULL, 20.00, 20.00, 'CNY', 'BALANCE', 'MINI_PROGRAM', 2, 'BALTXN1760952073585a42b0c', NULL, NULL, '2025-10-20 17:21:14', '2025-10-20 17:51:13', NULL, NULL, '订单支付-王商品1', '订单号:O17609520722397455', NULL, '192.168.175.106', NULL, 0, NULL, '2025-10-20 17:21:13', '2025-10-20 17:21:13');
INSERT INTO `payment_order` VALUES (87, 'PAY176095407924631a73eb9', 'O17609540773364793', 85, NULL, NULL, 1.00, 1.00, 'CNY', 'BALANCE', 'MINI_PROGRAM', 2, 'BALTXN1760954080094112031', NULL, NULL, '2025-10-20 17:54:40', '2025-10-20 18:24:39', NULL, NULL, '订单支付-王商品1cs', '订单号:O17609540773364793', NULL, '192.168.175.106', NULL, 0, NULL, '2025-10-20 17:54:39', '2025-10-20 17:54:39');
INSERT INTO `payment_order` VALUES (88, 'PAY176096607281870997ed6', 'O17609660718304544', 85, NULL, NULL, 1.00, 1.00, 'CNY', 'BALANCE', 'MINI_PROGRAM', 2, 'BALTXN1760966073225aca1e6', NULL, NULL, '2025-10-20 21:14:33', '2025-10-20 21:44:33', NULL, NULL, '订单支付-王商品1cs', '订单号:O17609660718304544', NULL, '192.168.1.3', NULL, 0, NULL, '2025-10-20 21:14:33', '2025-10-20 21:14:33');
INSERT INTO `payment_order` VALUES (89, 'PAY1760974943285cbc99266', 'O17609749423624950', 85, NULL, 'MCH_WECHAT_DEMO', 1.00, 1.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1760974943442', '{\"amount\":\"1.00\",\"payOrderNo\":\"PAY1760974943285cbc99266\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1760974943442\",\"body\":\"订单号:O17609749423624950\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-21 00:12:23', NULL, NULL, '订单支付-Boos', '订单号:O17609749423624950', NULL, '0:0:0:0:0:0:0:1', NULL, 0, NULL, '2025-10-20 23:42:23', '2025-10-20 23:42:23');
INSERT INTO `payment_order` VALUES (90, 'PAY176100081350063b2d8e1', 'O17610008133885122', 82, NULL, 'MCH_WECHAT_DEMO', 1.00, 1.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1761000813510', '{\"amount\":\"1.00\",\"payOrderNo\":\"PAY176100081350063b2d8e1\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1761000813510\",\"body\":\"订单号:O17610008133885122\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-21 07:23:34', NULL, NULL, '订单支付-Boos', '订单号:O17610008133885122', NULL, '124.88.79.7', NULL, 0, NULL, '2025-10-21 06:53:34', '2025-10-21 06:53:34');
INSERT INTO `payment_order` VALUES (91, 'PAY17610417971427d26fb3f', 'O17610417961936468', 212, NULL, NULL, 20.00, 20.00, 'CNY', 'BALANCE', 'MINI_PROGRAM', 2, 'BALTXN1761041797515878c36', NULL, NULL, '2025-10-21 18:16:38', '2025-10-21 18:46:37', NULL, NULL, '订单支付-王商品12', '订单号:O17610417961936468', NULL, '192.168.1.3', NULL, 0, NULL, '2025-10-21 18:16:37', '2025-10-21 18:16:37');
INSERT INTO `payment_order` VALUES (92, 'PAY17610517678539cfad2eb', 'O17610517668523894', 213, NULL, 'MCH_WECHAT_DEMO', 120.00, 120.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1761051768083', '{\"amount\":\"120.00\",\"payOrderNo\":\"PAY17610517678539cfad2eb\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1761051768083\",\"body\":\"订单号:O17610517668523894\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-21 21:32:48', NULL, NULL, '订单支付-Boos', '订单号:O17610517668523894', NULL, '0:0:0:0:0:0:0:1', NULL, 0, NULL, '2025-10-21 21:02:48', '2025-10-21 21:02:48');
INSERT INTO `payment_order` VALUES (93, 'PAY17610524072310c5e4014', 'O17610524062306368', 213, NULL, 'MCH_WECHAT_DEMO', 1.00, 1.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1761052407416', '{\"amount\":\"1.00\",\"payOrderNo\":\"PAY17610524072310c5e4014\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1761052407416\",\"body\":\"订单号:O17610524062306368\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-21 21:43:27', NULL, NULL, '订单支付-Boos', '订单号:O17610524062306368', NULL, '0:0:0:0:0:0:0:1', NULL, 0, NULL, '2025-10-21 21:13:27', '2025-10-21 21:13:27');
INSERT INTO `payment_order` VALUES (94, 'PAY176105248490764d55a08', 'O17610524835119398', 213, NULL, 'MCH_WECHAT_DEMO', 1.00, 1.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1761052485147', '{\"amount\":\"1.00\",\"payOrderNo\":\"PAY176105248490764d55a08\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1761052485147\",\"body\":\"订单号:O17610524835119398\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-21 21:44:45', NULL, NULL, '订单支付-Boos', '订单号:O17610524835119398', NULL, '0:0:0:0:0:0:0:1', NULL, 0, NULL, '2025-10-21 21:14:45', '2025-10-21 21:14:45');
INSERT INTO `payment_order` VALUES (95, 'PAY176105258116715cce069', 'O17610525801423822', 213, NULL, 'MCH_WECHAT_DEMO', 1.00, 1.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1761052581340', '{\"amount\":\"1.00\",\"payOrderNo\":\"PAY176105258116715cce069\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1761052581340\",\"body\":\"订单号:O17610525801423822\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-21 21:46:21', NULL, NULL, '订单支付-Boos', '订单号:O17610525801423822', NULL, '0:0:0:0:0:0:0:1', NULL, 0, NULL, '2025-10-21 21:16:21', '2025-10-21 21:16:21');
INSERT INTO `payment_order` VALUES (96, 'PAY17610527162458faff848', 'O17610527124699988', 213, NULL, 'MCH_WECHAT_DEMO', 1.00, 1.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1761052716482', '{\"amount\":\"1.00\",\"payOrderNo\":\"PAY17610527162458faff848\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1761052716482\",\"body\":\"订单号:O17610527124699988\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-21 21:48:36', NULL, NULL, '订单支付-Boos', '订单号:O17610527124699988', NULL, '0:0:0:0:0:0:0:1', NULL, 0, NULL, '2025-10-21 21:18:36', '2025-10-21 21:18:36');
INSERT INTO `payment_order` VALUES (97, 'PAY1761057023046ded0ad58', 'O17610570220315457', 85, NULL, NULL, 1.00, 1.00, 'CNY', 'BALANCE', 'MINI_PROGRAM', 2, 'BALTXN17610570234412e92d2', NULL, NULL, '2025-10-21 22:30:24', '2025-10-21 23:00:23', NULL, NULL, '订单支付-王商品1cs', '订单号:O17610570220315457', NULL, '192.168.1.3', NULL, 0, NULL, '2025-10-21 22:30:23', '2025-10-21 22:30:23');
INSERT INTO `payment_order` VALUES (98, 'PAY17610594852831dbbd781', 'O17610594843412863', 213, NULL, 'MCH_WECHAT_DEMO', 99.00, 99.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1761059485447', '{\"amount\":\"99.00\",\"payOrderNo\":\"PAY17610594852831dbbd781\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-基础会员\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1761059485447\",\"body\":\"订单号:O17610594843412863\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-21 23:41:25', NULL, NULL, '订单支付-基础会员', '订单号:O17610594843412863', NULL, '0:0:0:0:0:0:0:1', NULL, 0, NULL, '2025-10-21 23:11:25', '2025-10-21 23:11:25');
INSERT INTO `payment_order` VALUES (99, 'PAY176105954920947cb710c', 'O17610595482776521', 213, NULL, 'MCH_WECHAT_DEMO', 0.10, 0.10, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1761059549375', '{\"amount\":\"0.10\",\"payOrderNo\":\"PAY176105954920947cb710c\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-相册版会员\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1761059549375\",\"body\":\"订单号:O17610595482776521\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-21 23:42:29', NULL, NULL, '订单支付-相册版会员', '订单号:O17610595482776521', NULL, '0:0:0:0:0:0:0:1', NULL, 0, NULL, '2025-10-21 23:12:29', '2025-10-21 23:12:29');
INSERT INTO `payment_order` VALUES (100, 'PAY17610623234674fca6f30', 'O17610623224122920', 212, NULL, NULL, 20.00, 20.00, 'CNY', 'BALANCE', 'MINI_PROGRAM', 2, 'BALTXN17610623238868580bf', NULL, NULL, '2025-10-21 23:58:44', '2025-10-22 00:28:43', NULL, NULL, '订单支付-王商品12', '订单号:O17610623224122920', NULL, '192.168.1.3', NULL, 0, NULL, '2025-10-21 23:58:43', '2025-10-21 23:58:43');
INSERT INTO `payment_order` VALUES (101, 'PAY17610637398893735e79d', 'O17610637390145530', 212, NULL, NULL, 20.00, 20.00, 'CNY', 'BALANCE', 'MINI_PROGRAM', 2, 'BALTXN176106374023568d4dc', NULL, NULL, '2025-10-22 00:22:20', '2025-10-22 00:52:20', NULL, NULL, '订单支付-王商品12', '订单号:O17610637390145530', NULL, '192.168.1.3', NULL, 0, NULL, '2025-10-22 00:22:20', '2025-10-22 00:22:20');
INSERT INTO `payment_order` VALUES (102, 'PAY17610640897257b97d9f9', 'O17610640875059734', 212, NULL, NULL, 20.00, 20.00, 'CNY', 'BALANCE', 'MINI_PROGRAM', 2, 'BALTXN176106409079209a1bb', NULL, NULL, '2025-10-22 00:28:11', '2025-10-22 00:58:10', NULL, NULL, '订单支付-王商品12', '订单号:O17610640875059734', NULL, '192.168.1.3', NULL, 0, NULL, '2025-10-22 00:28:10', '2025-10-22 00:28:10');
INSERT INTO `payment_order` VALUES (103, 'PAY176106678719445565d9e', 'O17610667861061183', 213, NULL, 'MCH_WECHAT_DEMO', 0.10, 0.10, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1761066787386', '{\"amount\":\"0.10\",\"payOrderNo\":\"PAY176106678719445565d9e\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-相册版会员\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1761066787386\",\"body\":\"订单号:O17610667861061183\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-22 01:43:07', NULL, NULL, '订单支付-相册版会员', '订单号:O17610667861061183', NULL, '0:0:0:0:0:0:0:1', NULL, 0, NULL, '2025-10-22 01:13:07', '2025-10-22 01:13:07');
INSERT INTO `payment_order` VALUES (104, 'PAY1761066889832bbd68a92', 'O17610668887356033', 213, NULL, 'MCH_WECHAT_DEMO', 0.10, 0.10, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1761066890010', '{\"amount\":\"0.10\",\"payOrderNo\":\"PAY1761066889832bbd68a92\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-相册版会员\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1761066890010\",\"body\":\"订单号:O17610668887356033\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-22 01:44:50', NULL, NULL, '订单支付-相册版会员', '订单号:O17610668887356033', NULL, '0:0:0:0:0:0:0:1', NULL, 0, NULL, '2025-10-22 01:14:50', '2025-10-22 01:14:50');
INSERT INTO `payment_order` VALUES (105, 'PAY176106747916262c35b7c', 'O17610674777222903', 213, NULL, 'MCH_WECHAT_DEMO', 0.10, 0.10, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1761067479443', '{\"amount\":\"0.10\",\"payOrderNo\":\"PAY176106747916262c35b7c\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-相册版会员\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1761067479443\",\"body\":\"订单号:O17610674777222903\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-22 01:54:39', NULL, NULL, '订单支付-相册版会员', '订单号:O17610674777222903', NULL, '0:0:0:0:0:0:0:1', NULL, 0, NULL, '2025-10-22 01:24:39', '2025-10-22 01:24:39');
INSERT INTO `payment_order` VALUES (106, 'PAY176107467130337609698', 'O17610746711965442', 82, NULL, 'MCH_WECHAT_DEMO', 0.10, 0.10, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1761074671311', '{\"amount\":\"0.10\",\"payOrderNo\":\"PAY176107467130337609698\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1761074671311\",\"body\":\"订单号:O17610746711965442\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-22 03:54:31', NULL, NULL, '订单支付-Boos', '订单号:O17610746711965442', NULL, '124.88.79.7', NULL, 0, NULL, '2025-10-22 03:24:31', '2025-10-22 03:24:31');
INSERT INTO `payment_order` VALUES (107, 'PAY1761101148654739f91aa', 'O17611011476263559', 212, NULL, NULL, 20.00, 20.00, 'CNY', 'BALANCE', 'MINI_PROGRAM', 2, 'BALTXN176110114906214141e', NULL, NULL, '2025-10-22 10:45:49', '2025-10-22 11:15:49', NULL, NULL, '订单支付-王商品12', '订单号:O17611011476263559', NULL, '192.168.99.174', NULL, 0, NULL, '2025-10-22 10:45:49', '2025-10-22 10:45:49');
INSERT INTO `payment_order` VALUES (108, 'PAY176113853481781fe9f4f', 'O17611385337758237', 212, NULL, NULL, 20.00, 20.00, 'CNY', 'BALANCE', 'MINI_PROGRAM', 2, 'BALTXN1761138535252de9d96', NULL, NULL, '2025-10-22 21:08:56', '2025-10-22 21:38:55', NULL, NULL, '订单支付-王商品12', '订单号:O17611385337758237', NULL, '192.168.1.3', NULL, 0, NULL, '2025-10-22 21:08:55', '2025-10-22 21:08:55');
INSERT INTO `payment_order` VALUES (109, 'PAY176113942076940dc9c6c', 'O17611394197674973', 212, NULL, NULL, 20.00, 20.00, 'CNY', 'BALANCE', 'MINI_PROGRAM', 2, 'BALTXN1761139421152ce46f4', NULL, NULL, '2025-10-22 21:23:41', '2025-10-22 21:53:41', NULL, NULL, '订单支付-王商品12', '订单号:O17611394197674973', NULL, '192.168.1.3', NULL, 0, NULL, '2025-10-22 21:23:41', '2025-10-22 21:23:41');
INSERT INTO `payment_order` VALUES (110, 'PAY1761139700110087439f1', 'O17611396991036491', 212, NULL, NULL, 20.00, 20.00, 'CNY', 'BALANCE', 'MINI_PROGRAM', 2, 'BALTXN1761139700471d4934a', NULL, NULL, '2025-10-22 21:28:21', '2025-10-22 21:58:20', NULL, NULL, '订单支付-王商品12', '订单号:O17611396991036491', NULL, '192.168.1.3', NULL, 0, NULL, '2025-10-22 21:28:20', '2025-10-22 21:28:20');
INSERT INTO `payment_order` VALUES (111, 'PAY17611416603615295f75e', 'O17611416590817423', 213, NULL, 'MCH_WECHAT_DEMO', 0.10, 0.10, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1761141660644', '{\"amount\":\"0.10\",\"payOrderNo\":\"PAY17611416603615295f75e\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-相册版会员\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1761141660644\",\"body\":\"订单号:O17611416590817423\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-22 22:31:00', NULL, NULL, '订单支付-相册版会员', '订单号:O17611416590817423', NULL, '0:0:0:0:0:0:0:1', NULL, 0, NULL, '2025-10-22 22:01:00', '2025-10-22 22:01:00');
INSERT INTO `payment_order` VALUES (112, 'PAY176114168231791d0a339', 'O17611416811353886', 85, NULL, NULL, 30.00, 30.00, 'CNY', 'BALANCE', 'MINI_PROGRAM', 2, 'BALTXN1761141682793de5f04', NULL, NULL, '2025-10-22 22:01:23', '2025-10-22 22:31:22', NULL, NULL, '订单支付-猫', '订单号:O17611416811353886', NULL, '127.0.0.1', NULL, 0, NULL, '2025-10-22 22:01:22', '2025-10-22 22:01:22');
INSERT INTO `payment_order` VALUES (113, 'PAY176114303927822c5c480', 'O17611430383197176', 212, NULL, NULL, 20.00, 20.00, 'CNY', 'BALANCE', 'MINI_PROGRAM', 2, 'BALTXN17611430396868e6cc9', NULL, NULL, '2025-10-22 22:24:00', '2025-10-22 22:53:59', NULL, NULL, '订单支付-王商品12', '订单号:O17611430383197176', NULL, '192.168.1.3', NULL, 0, NULL, '2025-10-22 22:23:59', '2025-10-22 22:23:59');
INSERT INTO `payment_order` VALUES (114, 'PAY1761221409843de40f309', 'O17612214087939152', 85, NULL, NULL, 30.00, 30.00, 'CNY', 'BALANCE', 'MINI_PROGRAM', 2, 'BALTXN1761221410260fa8b92', NULL, NULL, '2025-10-23 20:10:11', '2025-10-23 20:40:10', NULL, NULL, '订单支付-猫', '订单号:O17612214087939152', NULL, '127.0.0.1', NULL, 0, NULL, '2025-10-23 20:10:10', '2025-10-23 20:10:10');
INSERT INTO `payment_order` VALUES (115, 'PAY1761223666601dc32be36', 'O17612236654943539', 85, NULL, NULL, 30.00, 30.00, 'CNY', 'BALANCE', 'MINI_PROGRAM', 2, 'BALTXN17612236670429f8475', NULL, NULL, '2025-10-23 20:47:47', '2025-10-23 21:17:47', NULL, NULL, '订单支付-猫', '订单号:O17612236654943539', NULL, '127.0.0.1', NULL, 0, NULL, '2025-10-23 20:47:47', '2025-10-23 20:47:47');
INSERT INTO `payment_order` VALUES (117, 'PAY1761225888867bd9b9615', 'O17612258887003712', 82, NULL, 'MCH_WECHAT_DEMO', 188.00, 188.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1761225888875', '{\"amount\":\"188.00\",\"payOrderNo\":\"PAY1761225888867bd9b9615\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1761225888875\",\"body\":\"订单号:O17612258887003712\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-23 21:54:49', NULL, NULL, '订单支付-Boos', '订单号:O17612258887003712', NULL, '116.178.120.11', NULL, 0, NULL, '2025-10-23 21:24:49', '2025-10-23 21:24:49');
INSERT INTO `payment_order` VALUES (119, 'PAY1761227812462e5e72ab0', 'O17612278120806750', 213, NULL, 'MCH_WECHAT_DEMO', 0.10, 0.10, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1761227812632', '{\"amount\":\"0.10\",\"payOrderNo\":\"PAY1761227812462e5e72ab0\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-相册版会员\",\"openid\":\"CARD_PURCHASE:11:1\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1761227812632\",\"body\":\"订单号:O17612278120806750\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-23 22:26:52', NULL, NULL, '订单支付-相册版会员', '订单号:O17612278120806750', 'CARD_PURCHASE:11:1', '0:0:0:0:0:0:0:1', NULL, 0, NULL, '2025-10-23 21:56:52', '2025-10-23 21:56:52');
INSERT INTO `payment_order` VALUES (120, 'PAY17612445615778a7e206a', 'O17612445614124580', 82, NULL, 'MCH_WECHAT_DEMO', 188.00, 188.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1761244561585', '{\"amount\":\"188.00\",\"payOrderNo\":\"PAY17612445615778a7e206a\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-Boos\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1761244561585\",\"body\":\"订单号:O17612445614124580\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-24 03:06:02', NULL, NULL, '订单支付-Boos', '订单号:O17612445614124580', NULL, '124.88.64.122', NULL, 0, NULL, '2025-10-24 02:36:02', '2025-10-24 02:36:02');
INSERT INTO `payment_order` VALUES (121, 'PAY176130159737109960299', 'O17613015973449341', 82, NULL, 'MCH_WECHAT_DEMO', 188.00, 188.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1761301597386', '{\"amount\":\"188.00\",\"payOrderNo\":\"PAY176130159737109960299\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-测试123\",\"openid\":\"AGENT_PURCHASE:5:1\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1761301597386\",\"body\":\"订单号:O17613015973449341\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-24 18:56:37', NULL, NULL, '订单支付-测试123', '订单号:O17613015973449341', 'AGENT_PURCHASE:5:1', '124.88.64.122', NULL, 0, NULL, '2025-10-24 18:26:37', '2025-10-24 18:26:37');
INSERT INTO `payment_order` VALUES (122, 'PAY1761301613818d5b53357', 'O17613016137966786', 82, NULL, 'MCH_WECHAT_DEMO', 0.30, 0.30, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1761301613827', '{\"amount\":\"0.30\",\"payOrderNo\":\"PAY1761301613818d5b53357\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-企业版会员\",\"openid\":\"CARD_PURCHASE:13:1\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1761301613827\",\"body\":\"订单号:O17613016137966786\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-24 18:56:54', NULL, NULL, '订单支付-企业版会员', '订单号:O17613016137966786', 'CARD_PURCHASE:13:1', '124.88.64.122', NULL, 0, NULL, '2025-10-24 18:26:54', '2025-10-24 18:26:54');
INSERT INTO `payment_order` VALUES (123, 'PAY1761311668325085e006b', 'O17613116682175733', 82, NULL, 'MCH_WECHAT_DEMO', 0.10, 0.10, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1761311668336', '{\"amount\":\"0.10\",\"payOrderNo\":\"PAY1761311668325085e006b\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-相册版会员\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1761311668336\",\"body\":\"订单号:O17613116682175733\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-24 21:44:28', NULL, NULL, '订单支付-相册版会员', '订单号:O17613116682175733', NULL, '124.88.64.122', NULL, 0, NULL, '2025-10-24 21:14:28', '2025-10-24 21:14:28');
INSERT INTO `payment_order` VALUES (124, 'PAY1761311674232a7ee8805', 'O17613116741433014', 82, NULL, 'MCH_WECHAT_DEMO', 0.10, 0.10, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1761311674240', '{\"amount\":\"0.10\",\"payOrderNo\":\"PAY1761311674232a7ee8805\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-相册版会员\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1761311674240\",\"body\":\"订单号:O17613116741433014\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-24 21:44:34', NULL, NULL, '订单支付-相册版会员', '订单号:O17613116741433014', NULL, '124.88.64.122', NULL, 0, NULL, '2025-10-24 21:14:34', '2025-10-24 21:14:34');
INSERT INTO `payment_order` VALUES (125, 'PAY1761312004179fb355ce7', 'O17613120041535078', 82, NULL, 'MCH_WECHAT_DEMO', 0.10, 0.10, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1761312004190', '{\"amount\":\"0.10\",\"payOrderNo\":\"PAY1761312004179fb355ce7\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-代理商套餐1\",\"openid\":\"AGENT_PURCHASE:24:1\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1761312004190\",\"body\":\"订单号:O17613120041535078\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-24 21:50:04', NULL, NULL, '订单支付-代理商套餐1', '订单号:O17613120041535078', 'AGENT_PURCHASE:24:1', '124.88.64.122', NULL, 0, NULL, '2025-10-24 21:20:04', '2025-10-24 21:20:04');
INSERT INTO `payment_order` VALUES (126, 'PAY1761313015653baf28ef0', 'O17613130155221490', 193, NULL, 'MCH_WECHAT_DEMO', 0.10, 0.10, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1761313015662', '{\"amount\":\"0.10\",\"payOrderNo\":\"PAY1761313015653baf28ef0\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-相册版会员\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1761313015662\",\"body\":\"订单号:O17613130155221490\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-24 22:06:56', NULL, NULL, '订单支付-相册版会员', '订单号:O17613130155221490', NULL, '223.160.194.142', NULL, 0, NULL, '2025-10-24 21:36:56', '2025-10-24 21:36:56');
INSERT INTO `payment_order` VALUES (127, 'PAY1761313024217d795b95d', 'O17613130241051621', 193, NULL, 'MCH_WECHAT_DEMO', 0.10, 0.10, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1761313024225', '{\"amount\":\"0.10\",\"payOrderNo\":\"PAY1761313024217d795b95d\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-相册版会员\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1761313024225\",\"body\":\"订单号:O17613130241051621\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-24 22:07:04', NULL, NULL, '订单支付-相册版会员', '订单号:O17613130241051621', NULL, '223.160.194.142', NULL, 0, NULL, '2025-10-24 21:37:04', '2025-10-24 21:37:04');
INSERT INTO `payment_order` VALUES (128, 'PAY1761313275260f3e71add', 'O17613132751476432', 193, NULL, 'MCH_WECHAT_DEMO', 0.10, 0.10, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1761313275273', '{\"amount\":\"0.10\",\"payOrderNo\":\"PAY1761313275260f3e71add\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-相册版会员\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1761313275273\",\"body\":\"订单号:O17613132751476432\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-24 22:11:15', NULL, NULL, '订单支付-相册版会员', '订单号:O17613132751476432', NULL, '223.160.194.142', NULL, 0, NULL, '2025-10-24 21:41:15', '2025-10-24 21:41:15');
INSERT INTO `payment_order` VALUES (129, 'PAY1761332622566cca288a5', 'O17613326225536343', 82, NULL, 'MCH_WECHAT_DEMO', 188.00, 188.00, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1761332622571', '{\"amount\":\"188.00\",\"payOrderNo\":\"PAY1761332622566cca288a5\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-测试123\",\"openid\":\"AGENT_PURCHASE:5:1\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1761332622571\",\"body\":\"订单号:O17613326225536343\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-25 03:33:43', NULL, NULL, '订单支付-测试123', '订单号:O17613326225536343', 'AGENT_PURCHASE:5:1', '116.178.120.27', NULL, 0, NULL, '2025-10-25 03:03:43', '2025-10-25 03:03:43');
INSERT INTO `payment_order` VALUES (130, 'PAY1761705906222ea3447b7', 'O17617059059771202', 82, NULL, 'MCH_WECHAT_DEMO', 0.10, 0.10, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1761705906236', '{\"amount\":\"0.10\",\"payOrderNo\":\"PAY1761705906222ea3447b7\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-相册版会员\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1761705906236\",\"body\":\"订单号:O17617059059771202\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-29 11:15:06', NULL, NULL, '订单支付-相册版会员', '订单号:O17617059059771202', NULL, '116.178.155.8', NULL, 0, NULL, '2025-10-29 10:45:06', '2025-10-29 10:45:06');
INSERT INTO `payment_order` VALUES (131, 'PAY17617518328846a35dfb8', 'O17617518327918831', 82, NULL, 'MCH_WECHAT_DEMO', 0.10, 0.10, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1761751832892', '{\"amount\":\"0.10\",\"payOrderNo\":\"PAY17617518328846a35dfb8\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-相册版会员\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1761751832892\",\"body\":\"订单号:O17617518327918831\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-30 00:00:33', NULL, NULL, '订单支付-相册版会员', '订单号:O17617518327918831', NULL, '116.178.156.98', NULL, 0, NULL, '2025-10-29 23:30:33', '2025-10-29 23:30:33');
INSERT INTO `payment_order` VALUES (132, 'PAY17617521751111f61dde5', 'O17617521750232462', 82, NULL, 'MCH_WECHAT_DEMO', 0.10, 0.10, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1761752175118', '{\"amount\":\"0.10\",\"payOrderNo\":\"PAY17617521751111f61dde5\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-相册版会员\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1761752175118\",\"body\":\"订单号:O17617521750232462\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-30 00:06:15', NULL, NULL, '订单支付-相册版会员', '订单号:O17617521750232462', NULL, '116.178.156.98', NULL, 0, NULL, '2025-10-29 23:36:15', '2025-10-29 23:36:15');
INSERT INTO `payment_order` VALUES (133, 'PAY1761854636258124268e5', 'O17618546361675953', 82, NULL, 'MCH_WECHAT_DEMO', 0.10, 0.10, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1761854636266', '{\"amount\":\"0.10\",\"payOrderNo\":\"PAY1761854636258124268e5\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-相册版会员\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1761854636266\",\"body\":\"订单号:O17618546361675953\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-31 04:33:56', NULL, NULL, '订单支付-相册版会员', '订单号:O17618546361675953', NULL, '116.178.156.98', NULL, 0, NULL, '2025-10-31 04:03:56', '2025-10-31 04:03:56');
INSERT INTO `payment_order` VALUES (134, 'PAY1761855021946c4c4ef8b', 'O17618550219279279', 82, NULL, 'MCH_WECHAT_DEMO', 0.10, 0.10, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1761855021954', '{\"amount\":\"0.10\",\"payOrderNo\":\"PAY1761855021946c4c4ef8b\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-代理商套餐1\",\"openid\":\"AGENT_PURCHASE:24:1\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1761855021954\",\"body\":\"订单号:O17618550219279279\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-10-31 04:40:22', NULL, NULL, '订单支付-代理商套餐1', '订单号:O17618550219279279', 'AGENT_PURCHASE:24:1', '116.178.156.98', NULL, 0, NULL, '2025-10-31 04:10:22', '2025-10-31 04:10:22');
INSERT INTO `payment_order` VALUES (135, 'PAY1762178167812d5780d21', 'O17621781676802873', 82, NULL, 'MCH_WECHAT_DEMO', 0.20, 0.20, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1762178167820', '{\"amount\":\"0.20\",\"payOrderNo\":\"PAY1762178167812d5780d21\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-商城版会员\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1762178167820\",\"body\":\"订单号:O17621781676802873\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-11-03 22:26:08', NULL, NULL, '订单支付-商城版会员', '订单号:O17621781676802873', NULL, '116.178.122.58', NULL, 0, NULL, '2025-11-03 21:56:08', '2025-11-03 21:56:08');
INSERT INTO `payment_order` VALUES (136, 'PAY176226305095238280810', 'O17622630508573540', 235, NULL, 'MCH_WECHAT_DEMO', 0.30, 0.30, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1762263050970', '{\"amount\":\"0.30\",\"payOrderNo\":\"PAY176226305095238280810\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-企业版会员\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1762263050970\",\"body\":\"订单号:O17622630508573540\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-11-04 22:00:51', NULL, NULL, '订单支付-企业版会员', '订单号:O17622630508573540', NULL, '119.137.2.25', NULL, 0, NULL, '2025-11-04 21:30:51', '2025-11-04 21:30:51');
INSERT INTO `payment_order` VALUES (137, 'PAY1762263064137d05f1c32', 'O17622630640399933', 235, NULL, 'MCH_WECHAT_DEMO', 0.10, 0.10, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1762263064149', '{\"amount\":\"0.10\",\"payOrderNo\":\"PAY1762263064137d05f1c32\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-相册版会员\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1762263064149\",\"body\":\"订单号:O17622630640399933\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-11-04 22:01:04', NULL, NULL, '订单支付-相册版会员', '订单号:O17622630640399933', NULL, '119.137.2.25', NULL, 0, NULL, '2025-11-04 21:31:04', '2025-11-04 21:31:04');
INSERT INTO `payment_order` VALUES (138, 'PAY1762353108667df0025a1', 'O17623531085527082', 82, NULL, 'MCH_WECHAT_DEMO', 0.10, 0.10, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1762353108673', '{\"amount\":\"0.10\",\"payOrderNo\":\"PAY1762353108667df0025a1\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-相册版会员\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1762353108673\",\"body\":\"订单号:O17623531085527082\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-11-05 23:01:49', NULL, NULL, '订单支付-相册版会员', '订单号:O17623531085527082', NULL, '116.178.122.42', NULL, 0, NULL, '2025-11-05 22:31:49', '2025-11-05 22:31:49');
INSERT INTO `payment_order` VALUES (139, 'PAY1762697745921750531a9', 'O17626977457013758', 82, NULL, 'MCH_WECHAT_DEMO', 0.10, 0.10, 'CNY', 'WECHAT_MP', 'MINI_PROGRAM', 1, NULL, 'wx_prepay_1762697745926', '{\"amount\":\"0.10\",\"payOrderNo\":\"PAY1762697745921750531a9\",\"payMethod\":\"WECHAT_MP\",\"subject\":\"订单支付-相册版会员\",\"appId\":\"wx_app_id_demo\",\"prepayId\":\"wx_prepay_1762697745926\",\"body\":\"订单号:O17626977457013758\",\"merchantNo\":\"MCH_WECHAT_DEMO\"}', NULL, '2025-11-09 22:45:46', NULL, NULL, '订单支付-相册版会员', '订单号:O17626977457013758', NULL, '116.178.172.60', NULL, 0, NULL, '2025-11-09 22:15:46', '2025-11-09 22:15:46');

-- ----------------------------
-- Table structure for product_category
-- ----------------------------
DROP TABLE IF EXISTS `product_category`;
CREATE TABLE `product_category`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '用户ID,关联sys_user表',
  `parent_id` bigint NULL DEFAULT 0 COMMENT '父分类ID，0表示一级分类',
  `category_name` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '分类名称',
  `category_icon` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '分类图标',
  `sort_order` int NULL DEFAULT 0 COMMENT '排序',
  `status` tinyint(1) NULL DEFAULT 1 COMMENT '状态：0-禁用，1-启用',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `level` tinyint NOT NULL DEFAULT 1 COMMENT '分类级别：1-一级分类，2-二级分类',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_parent_id`(`parent_id` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 61 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '商品分类表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of product_category
-- ----------------------------
INSERT INTO `product_category` VALUES (1, 84, 0, '数码电子', '/uploads/images/avatar/2025/09/09/650bcf8f7f4d4522ae6237990ec1524e.png', 1, 1, '2025-08-26 19:26:40', '2025-09-10 22:53:24', 1);
INSERT INTO `product_category` VALUES (2, 84, 0, '服装鞋帽', '/uploads/images/avatar/2025/09/09/650bcf8f7f4d4522ae6237990ec1524e.png', 2, 1, '2025-08-26 19:26:40', '2025-09-14 19:48:40', 1);
INSERT INTO `product_category` VALUES (3, 0, 0, '家居用品', '/uploads/images/avatar/2025/09/09/650bcf8f7f4d4522ae6237990ec1524e.png', 3, 1, '2025-08-26 19:26:40', '2025-09-10 12:46:56', 1);
INSERT INTO `product_category` VALUES (4, 0, 0, '美妆护肤', '/uploads/images/avatar/2025/09/09/650bcf8f7f4d4522ae6237990ec1524e.png', 4, 1, '2025-08-26 19:26:40', '2025-09-10 12:46:56', 1);
INSERT INTO `product_category` VALUES (5, 0, 0, '食品饮料', '/uploads/images/avatar/2025/09/09/650bcf8f7f4d4522ae6237990ec1524e.png', 5, 1, '2025-08-26 19:26:40', '2025-09-10 12:46:56', 1);
INSERT INTO `product_category` VALUES (6, 84, 1, '手机数码3', '/uploads/images/avatar/2025/09/09/650bcf8f7f4d4522ae6237990ec1524e.png', 1, 1, '2025-08-26 19:26:40', '2025-09-14 20:48:53', 2);
INSERT INTO `product_category` VALUES (7, 84, 1, '电脑办公3', '/uploads/images/avatar/2025/09/14/4a9cd4f7152c435c875b9ec5cab0e8ef.jpg', 2, 1, '2025-08-26 19:26:40', '2025-09-14 20:48:53', 2);
INSERT INTO `product_category` VALUES (8, 84, 2, '男装', '/uploads/images/avatar/2025/09/09/650bcf8f7f4d4522ae6237990ec1524e.png', 1, 1, '2025-08-26 19:26:40', '2025-09-14 20:48:53', 2);
INSERT INTO `product_category` VALUES (9, 84, 2, '女装', '/uploads/images/avatar/2025/09/09/650bcf8f7f4d4522ae6237990ec1524e.png', 2, 1, '2025-08-26 19:26:40', '2025-09-14 20:48:53', 2);
INSERT INTO `product_category` VALUES (10, 84, 2, '鞋靴', '/uploads/images/avatar/2025/09/09/650bcf8f7f4d4522ae6237990ec1524e.png', 3, 1, '2025-08-26 19:26:40', '2025-09-14 20:48:53', 2);
INSERT INTO `product_category` VALUES (12, 84, 1, '分类1', '/uploads/images/avatar/2025/09/14/97c9974177284b7a814351655ea075bf.jpg', 1, 1, '2025-09-14 16:38:55', '2025-09-14 20:48:53', 2);
INSERT INTO `product_category` VALUES (13, 84, 1, '分类2', '/uploads/images/avatar/2025/09/14/6b696a0003184c249471e75c01417651.jpg', 1, 1, '2025-09-14 16:40:19', '2025-09-14 20:48:53', 2);
INSERT INTO `product_category` VALUES (14, 84, 1, '111', '/uploads/images/avatar/2025/09/14/41abbf017ce84768a5f7cfd4448d31b7.jpg', 1, 1, '2025-09-14 17:18:43', '2025-09-14 20:48:53', 2);
INSERT INTO `product_category` VALUES (27, 85, 0, '~1', NULL, 1, 1, '2025-09-16 17:20:19', '2025-09-16 17:20:19', 2);
INSERT INTO `product_category` VALUES (28, 85, 0, '~2', NULL, 1, 1, '2025-09-16 17:20:26', '2025-09-16 17:20:26', 2);
INSERT INTO `product_category` VALUES (36, 94, 37, '测试', NULL, 1, 1, '2025-09-23 22:27:05', '2025-09-23 22:27:05', 2);
INSERT INTO `product_category` VALUES (37, 94, 0, '测试', NULL, 0, 1, '2025-09-23 22:27:19', '2025-09-23 22:27:19', 1);
INSERT INTO `product_category` VALUES (38, 82, 0, '2', '/uploads/images/avatar/2025/10/07/b122e9bb96c142a3a356580a0595bbe1.jpg', 1, 1, '2025-09-26 04:19:22', '2025-09-26 04:19:22', 2);
INSERT INTO `product_category` VALUES (43, 174, 0, '1', NULL, 0, 1, '2025-10-10 23:12:26', '2025-10-10 23:12:26', 1);
INSERT INTO `product_category` VALUES (44, 174, 43, '123', NULL, 1, 1, '2025-10-10 23:12:43', '2025-10-10 23:12:43', 2);
INSERT INTO `product_category` VALUES (46, 85, 0, '哈哈哈哈', NULL, 0, 1, '2025-10-18 13:42:12', '2025-10-18 13:42:12', 1);
INSERT INTO `product_category` VALUES (47, 85, 0, '哇哇哇1', NULL, 0, 1, '2025-10-18 13:42:23', '2025-10-18 13:42:23', 1);
INSERT INTO `product_category` VALUES (48, 85, 50, '哈哈哈哈个', NULL, 1, 1, '2025-10-18 13:42:50', '2025-10-18 13:42:50', 2);
INSERT INTO `product_category` VALUES (49, 85, 50, '哈哈哈哈1', NULL, 1, 1, '2025-10-18 13:43:10', '2025-10-18 13:43:10', 2);
INSERT INTO `product_category` VALUES (50, 85, 0, '吱吱吱吱', NULL, 0, 1, '2025-10-18 13:43:58', '2025-10-18 13:43:58', 1);
INSERT INTO `product_category` VALUES (51, 85, 0, '1111', NULL, 1, 1, '2025-10-18 13:47:15', '2025-10-18 13:47:15', 2);
INSERT INTO `product_category` VALUES (53, 85, 0, '一级1', NULL, 0, 1, '2025-10-18 14:18:18', '2025-10-18 14:18:18', 1);
INSERT INTO `product_category` VALUES (54, 85, 53, '二级1', '/uploads/images/category/2025/10/18/4a73e1adb9654bdeafc44ba69d0d8482.png', 1, 1, '2025-10-18 14:18:18', '2025-10-18 14:18:18', 2);
INSERT INTO `product_category` VALUES (55, 85, 46, '111', '/uploads/images/category/2025/10/18/8f1515cd34a6427d8f2d1d7cdc341248.png', 0, 1, '2025-10-18 14:22:29', '2025-10-18 14:22:29', 2);
INSERT INTO `product_category` VALUES (56, 85, 0, '10.24', NULL, 0, 1, '2025-10-24 22:28:00', '2025-10-24 22:28:00', 1);
INSERT INTO `product_category` VALUES (57, 213, 0, '一级分类', NULL, 0, 1, '2025-10-26 13:50:18', '2025-10-26 13:50:18', 1);
INSERT INTO `product_category` VALUES (58, 213, 57, '二级分类', '/uploads/images/avatar/2025/10/26/6f86cb8965ee448da2d852bf65a46393.jpg', 1, 1, '2025-10-26 13:50:30', '2025-10-26 13:50:30', 2);
INSERT INTO `product_category` VALUES (59, 82, 0, '2', '', 0, 1, '2025-11-08 10:44:55', '2025-11-08 10:44:55', 2);
INSERT INTO `product_category` VALUES (60, 82, 0, '11', '', 0, 1, '2025-11-11 07:22:19', '2025-11-11 07:22:19', 2);

-- ----------------------------
-- Table structure for product_collection
-- ----------------------------
DROP TABLE IF EXISTS `product_collection`;
CREATE TABLE `product_collection`  (
  `user_id` bigint NOT NULL COMMENT '用户id',
  `product_id` bigint NOT NULL COMMENT '商品id',
  `create_time` datetime NULL DEFAULT NULL COMMENT '创建时间',
  PRIMARY KEY (`user_id`, `product_id`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '商品收藏' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of product_collection
-- ----------------------------
INSERT INTO `product_collection` VALUES (82, 16, '2025-10-07 16:44:48');
INSERT INTO `product_collection` VALUES (82, 30, '2025-10-07 19:47:26');
INSERT INTO `product_collection` VALUES (82, 101, '2025-10-25 03:02:26');
INSERT INTO `product_collection` VALUES (85, 15, '2025-10-17 02:32:31');
INSERT INTO `product_collection` VALUES (85, 86, '2025-12-13 23:08:34');
INSERT INTO `product_collection` VALUES (85, 88, '2025-10-19 14:56:30');
INSERT INTO `product_collection` VALUES (85, 90, '2025-10-20 23:25:46');
INSERT INTO `product_collection` VALUES (85, 98, '2025-10-21 00:13:11');
INSERT INTO `product_collection` VALUES (85, 104, '2025-10-24 22:28:21');
INSERT INTO `product_collection` VALUES (85, 115, '2025-10-27 17:51:15');
INSERT INTO `product_collection` VALUES (85, 116, '2025-10-27 18:37:53');
INSERT INTO `product_collection` VALUES (94, 13, NULL);
INSERT INTO `product_collection` VALUES (213, 101, '2025-10-26 15:15:11');
INSERT INTO `product_collection` VALUES (235, 100, '2025-11-04 21:33:19');
INSERT INTO `product_collection` VALUES (242, 144, '2025-11-06 11:46:23');
INSERT INTO `product_collection` VALUES (242, 146, '2025-11-06 11:46:51');

-- ----------------------------
-- Table structure for product_info
-- ----------------------------
DROP TABLE IF EXISTS `product_info`;
CREATE TABLE `product_info`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '发布用户ID',
  `category_id` bigint NOT NULL COMMENT '分类ID',
  `product_name` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '商品名称',
  `product_desc` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL COMMENT '商品描述',
  `product_images` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL COMMENT '商品图片，JSON格式',
  `main_image` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '主图',
  `price` decimal(10, 2) NOT NULL COMMENT '价格',
  `original_price` decimal(10, 2) NULL DEFAULT NULL COMMENT '原价',
  `stock` int NULL DEFAULT 0 COMMENT '库存',
  `sales_count` int NULL DEFAULT 0 COMMENT '销量',
  `view_count` int NULL DEFAULT 0 COMMENT '浏览量',
  `like_count` int NULL DEFAULT 0 COMMENT '点赞数',
  `product_status` tinyint(1) NULL DEFAULT 1 COMMENT '商品状态：0-下架，1-上架，2-售罄',
  `is_recommend` tinyint(1) NULL DEFAULT 0 COMMENT '是否推荐：0-否，1-是',
  `is_hot` tinyint(1) NULL DEFAULT 0 COMMENT '是否热门：0-否，1-是',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` tinyint(1) NULL DEFAULT 0 COMMENT '逻辑删除标识：0-未删除，1-已删除',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_category_id`(`category_id` ASC) USING BTREE,
  INDEX `idx_product_status`(`product_status` ASC) USING BTREE,
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '商品信息表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of product_info
-- ----------------------------

-- ----------------------------
-- Table structure for product_like
-- ----------------------------
DROP TABLE IF EXISTS `product_like`;
CREATE TABLE `product_like`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `product_id` bigint NOT NULL COMMENT '商品ID',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_user_product`(`user_id` ASC, `product_id` ASC) USING BTREE COMMENT '用户商品唯一索引',
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE COMMENT '用户ID索引',
  INDEX `idx_product_id`(`product_id` ASC) USING BTREE COMMENT '商品ID索引'
) ENGINE = InnoDB AUTO_INCREMENT = 25 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '商品点赞表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of product_like
-- ----------------------------
INSERT INTO `product_like` VALUES (17, 85, 97, '2025-10-21 00:02:50', '2025-10-21 00:02:50');
INSERT INTO `product_like` VALUES (22, 213, 101, '2025-10-24 16:44:52', '2025-10-24 16:44:52');
INSERT INTO `product_like` VALUES (23, 213, 100, '2025-10-24 16:44:57', '2025-10-24 16:44:57');
INSERT INTO `product_like` VALUES (24, 82, 101, '2025-10-24 18:22:41', '2025-10-24 18:22:41');

-- ----------------------------
-- Table structure for product_parse_result
-- ----------------------------
DROP TABLE IF EXISTS `product_parse_result`;
CREATE TABLE `product_parse_result`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `task_id` bigint NULL DEFAULT NULL COMMENT '任务ID',
  `product_name` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '商品名称',
  `product_desc` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL COMMENT '商品描述',
  `price` decimal(10, 2) NULL DEFAULT NULL COMMENT '价格',
  `images` json NULL COMMENT '图片列表',
  `specs` json NULL COMMENT '规格信息',
  `raw_data` longtext CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL COMMENT '原始数据',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_task_id`(`task_id` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '商品解析结果表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of product_parse_result
-- ----------------------------

-- ----------------------------
-- Table structure for product_spec
-- ----------------------------
DROP TABLE IF EXISTS `product_spec`;
CREATE TABLE `product_spec`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `product_id` bigint NOT NULL COMMENT '商品ID',
  `spec_key` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '规格组合键(如:颜色:黑色,尺码:36)',
  `spec_name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '规格名称(如:颜色)',
  `spec_value` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '规格值(如:黑色)',
  `sub_spec_name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '子规格名称(如:尺码)',
  `sub_spec_value` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '子规格值(如:36)',
  `price` decimal(10, 2) NULL DEFAULT NULL COMMENT '售价',
  `price1` decimal(10, 2) NULL DEFAULT NULL COMMENT '拿货价',
  `price2` decimal(10, 2) NULL DEFAULT NULL COMMENT '批发价',
  `price3` decimal(10, 2) NULL DEFAULT NULL COMMENT '打包价',
  `price4` decimal(10, 2) NULL DEFAULT NULL COMMENT '代发价',
  `stock` int NULL DEFAULT 0 COMMENT '库存',
  `weight` decimal(10, 2) NULL DEFAULT NULL COMMENT '重量(kg)',
  `image` json NULL COMMENT '规格图片',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_product_spec`(`product_id` ASC, `spec_key` ASC) USING BTREE,
  INDEX `idx_product_id`(`product_id` ASC) USING BTREE,
  INDEX `idx_spec_key`(`spec_key` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 148 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '商品规格表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of product_spec
-- ----------------------------
INSERT INTO `product_spec` VALUES (49, 13, '颜色:黑,尺码:36', '颜色', '黑', '尺码', '36', 10.00, 0.00, 0.00, 0.00, 0.00, 0, 0.00, '[\"/uploads/images/avatar/2025/09/14/d3734da7a2cb44138d369b23544af62a.png\", \"/uploads/images/avatar/2025/09/14/d6a559b816ce491a8a4374848627b8a7.png\"]', '2025-09-16 14:02:50', '2025-09-16 14:02:50');
INSERT INTO `product_spec` VALUES (50, 13, '颜色:蓝,尺码:36', '颜色', '蓝', '尺码', '36', 30.00, 0.00, 0.00, 0.00, 0.00, 0, 0.00, '[\"/uploads/images/avatar/2025/09/14/6bc13df7d39f443896370b83900f367a.png\"]', '2025-09-16 14:02:50', '2025-09-16 14:02:50');
INSERT INTO `product_spec` VALUES (64, 16, '颜色:黑色,尺码:41', '颜色', '黑色', '尺码', '41', 210.00, 0.00, 0.00, 0.00, 0.00, 10, 5.00, '[\"/uploads/images/avatar/2025/09/16/68043efc5360488ea4338084284dd1ee.png\", \"/uploads/images/avatar/2025/09/16/f3d82c2e7fb34c7aa1ad039d20cd18d0.png\"]', '2025-09-16 16:24:58', '2025-09-16 16:24:58');
INSERT INTO `product_spec` VALUES (65, 16, '颜色:白色,尺码:41', '颜色', '白色', '尺码', '41', 150.00, 10.00, 20.00, 30.00, 40.00, 5, 10.00, '[]', '2025-09-16 16:24:58', '2025-09-16 16:24:58');
INSERT INTO `product_spec` VALUES (66, 15, '颜色:黑,尺码:37', '颜色', '黑', '尺码', '37', 110.00, 0.00, 0.00, 0.00, 0.00, 10, 0.00, '[]', '2025-09-17 10:55:05', '2025-09-17 10:55:05');
INSERT INTO `product_spec` VALUES (67, 15, '颜色:黑,尺码:38', '颜色', '黑', '尺码', '38', 110.00, 0.00, 0.00, 0.00, 0.00, 0, 0.00, '[]', '2025-09-17 10:55:05', '2025-09-17 10:55:05');
INSERT INTO `product_spec` VALUES (68, 15, '颜色:蓝,尺码:37', '颜色', '蓝', '尺码', '37', 110.00, 0.00, 0.00, 0.00, 0.00, 10, 0.00, '[]', '2025-09-17 10:55:05', '2025-09-17 10:55:05');
INSERT INTO `product_spec` VALUES (69, 15, '颜色:蓝,尺码:38', '颜色', '蓝', '尺码', '38', 110.00, 0.00, 0.00, 0.00, 0.00, 10, 0.00, '[]', '2025-09-17 10:55:05', '2025-09-17 10:55:05');
INSERT INTO `product_spec` VALUES (70, 18, '颜色:黑色,规格:36', '颜色', '黑色', '规格', '36', 0.00, 0.00, 0.00, 0.00, 0.00, 0, 0.00, '[]', '2025-09-19 00:21:59', '2025-09-19 00:21:59');
INSERT INTO `product_spec` VALUES (71, 18, '颜色:黑色,规格:37', '颜色', '黑色', '规格', '37', 0.00, 0.00, 0.00, 0.00, 0.00, 0, 0.00, '[]', '2025-09-19 00:22:00', '2025-09-19 00:22:00');
INSERT INTO `product_spec` VALUES (72, 18, '颜色:白色,规格:36', '颜色', '白色', '规格', '36', 0.00, 0.00, 0.00, 0.00, 0.00, 0, 0.00, '[]', '2025-09-19 00:22:00', '2025-09-19 00:22:00');
INSERT INTO `product_spec` VALUES (73, 18, '颜色:白色,规格:37', '颜色', '白色', '规格', '37', 0.00, 0.00, 0.00, 0.00, 0.00, 0, 0.00, '[]', '2025-09-19 00:22:00', '2025-09-19 00:22:00');
INSERT INTO `product_spec` VALUES (74, 22, '颜色:黑色,尺码:41', '颜色', '黑色', '尺码', '41', 210.00, 0.00, 0.00, 0.00, 0.00, 10, 5.00, '[\"/uploads/images/avatar/2025/09/16/68043efc5360488ea4338084284dd1ee.png\", \"/uploads/images/avatar/2025/09/16/f3d82c2e7fb34c7aa1ad039d20cd18d0.png\"]', '2025-09-29 19:52:40', '2025-09-29 19:52:40');
INSERT INTO `product_spec` VALUES (75, 22, '颜色:白色,尺码:41', '颜色', '白色', '尺码', '41', 150.00, 10.00, 20.00, 30.00, 40.00, 5, 10.00, '[]', '2025-09-29 19:52:41', '2025-09-29 19:52:41');
INSERT INTO `product_spec` VALUES (76, 26, '颜色:黑色,尺码:41', '颜色', '黑色', '尺码', '41', 210.00, 0.00, 0.00, 0.00, 0.00, 10, 5.00, '[\"/uploads/images/avatar/2025/09/16/68043efc5360488ea4338084284dd1ee.png\", \"/uploads/images/avatar/2025/09/16/f3d82c2e7fb34c7aa1ad039d20cd18d0.png\"]', '2025-10-07 11:01:42', '2025-10-07 11:01:42');
INSERT INTO `product_spec` VALUES (77, 26, '颜色:白色,尺码:41', '颜色', '白色', '尺码', '41', 150.00, 10.00, 20.00, 30.00, 40.00, 5, 10.00, '[]', '2025-10-07 11:01:42', '2025-10-07 11:01:42');
INSERT INTO `product_spec` VALUES (78, 30, '颜色:白色,规格:37', '颜色', '白色', '规格', '37', 0.00, 0.00, 0.00, 0.00, 0.00, 0, 0.00, '[]', '2025-10-07 11:11:03', '2025-10-07 11:11:03');
INSERT INTO `product_spec` VALUES (79, 38, '颜色:黑色,规格:37', '颜色', '黑色', '规格', '37', 0.00, 0.00, 0.00, 0.00, 0.00, 0, 0.00, '[]', '2025-10-10 22:59:25', '2025-10-10 22:59:25');
INSERT INTO `product_spec` VALUES (80, 70, '颜色:黑色,规格:37', '颜色', '黑色', '规格', '37', 0.00, 0.00, 0.00, 0.00, 0.00, 0, 0.00, '[]', '2025-10-16 22:06:59', '2025-10-16 22:06:59');
INSERT INTO `product_spec` VALUES (93, 82, '颜色:黑色,规格:36', '颜色', '黑色', '规格', '36', 0.00, 0.00, 0.00, 0.00, 0.00, 0, 0.00, '[]', '2025-10-18 15:40:40', '2025-10-18 15:40:40');
INSERT INTO `product_spec` VALUES (98, 81, '颜色:黑色,规格:36', '颜色', '黑色', '规格', '36', 0.00, 0.00, 0.00, 0.00, 0.00, 0, 0.00, '[]', '2025-10-18 16:11:55', '2025-10-18 16:11:55');
INSERT INTO `product_spec` VALUES (99, 81, '颜色:紫色,规格:36', '颜色', '紫色', '规格', '36', 0.00, 0.00, 0.00, 0.00, 0.00, 0, 0.00, '[]', '2025-10-18 16:11:56', '2025-10-18 16:11:56');
INSERT INTO `product_spec` VALUES (102, 97, '颜色:黑色,规格:36', '颜色', '黑色', '规格', '36', 10.00, 20.00, 30.00, 40.00, 50.00, 60, 70.00, '[]', '2025-10-19 18:51:24', '2025-10-19 18:51:24');
INSERT INTO `product_spec` VALUES (107, 88, '颜色:黑色,规格:36', '颜色', '黑色', '规格', '36', 1.00, 2.00, 4.00, 5.00, 6.00, 7, 8.00, '[]', '2025-10-21 16:18:03', '2025-10-21 16:18:03');
INSERT INTO `product_spec` VALUES (109, 91, '颜色:黑色,规格:36', '颜色', '黑色', '规格', '36', 20.00, 10.00, 9.00, 8.00, 7.00, 100, 9.00, '[]', '2025-10-22 00:00:27', '2025-10-22 00:00:27');
INSERT INTO `product_spec` VALUES (110, 104, '颜色:黑色,规格:36', '颜色', '黑色', '规格', '36', 0.00, 0.00, 0.00, 0.00, 0.00, 0, 0.00, '[\"/uploads/images/avatar/2025/10/24/78d27ee7265c450ab0bed936f140a359.jpg\"]', '2025-10-24 22:20:51', '2025-10-24 22:20:51');
INSERT INTO `product_spec` VALUES (111, 101, '颜色:黑色,规格:36', '颜色', '黑色', '规格', '36', 10.00, 20.00, 30.00, 40.00, 50.00, 60, 70.00, '[]', '2025-10-26 14:28:39', '2025-10-26 14:28:39');
INSERT INTO `product_spec` VALUES (116, 115, '颜色:黑色,规格:36', '颜色', '黑色', '规格', '36', 0.00, 0.00, 0.00, 0.00, 0.00, 0, 0.00, '[]', '2025-10-27 17:33:06', '2025-10-27 17:33:06');
INSERT INTO `product_spec` VALUES (117, 115, '颜色:黑色,规格:37', '颜色', '黑色', '规格', '37', 0.00, 0.00, 0.00, 0.00, 0.00, 0, 0.00, '[]', '2025-10-27 17:33:06', '2025-10-27 17:33:06');
INSERT INTO `product_spec` VALUES (118, 115, '颜色:白色,规格:36', '颜色', '白色', '规格', '36', 0.00, 0.00, 0.00, 0.00, 0.00, 0, 0.00, '[]', '2025-10-27 17:33:06', '2025-10-27 17:33:06');
INSERT INTO `product_spec` VALUES (119, 115, '颜色:白色,规格:37', '颜色', '白色', '规格', '37', 0.00, 0.00, 0.00, 0.00, 0.00, 0, 0.00, '[]', '2025-10-27 17:33:06', '2025-10-27 17:33:06');
INSERT INTO `product_spec` VALUES (122, 120, '颜色:黑色,规格:36', '颜色', '黑色', '规格', '36', 0.00, 0.00, 0.00, 0.00, 0.00, 0, 0.00, '[]', '2025-10-30 05:37:17', '2025-10-30 05:37:17');
INSERT INTO `product_spec` VALUES (123, 130, '颜色:黑色,规格:36', '颜色', '黑色', '规格', '36', 0.00, 0.00, 0.00, 0.00, 0.00, 0, 0.00, '[]', '2025-11-04 21:36:01', '2025-11-04 21:36:01');
INSERT INTO `product_spec` VALUES (124, 130, '颜色:黑色,规格:37', '颜色', '黑色', '规格', '37', 0.00, 0.00, 0.00, 0.00, 0.00, 0, 0.00, '[]', '2025-11-04 21:36:01', '2025-11-04 21:36:01');
INSERT INTO `product_spec` VALUES (125, 130, '颜色:白色,规格:36', '颜色', '白色', '规格', '36', 0.00, 0.00, 0.00, 0.00, 0.00, 0, 0.00, '[]', '2025-11-04 21:36:01', '2025-11-04 21:36:01');
INSERT INTO `product_spec` VALUES (126, 130, '颜色:白色,规格:37', '颜色', '白色', '规格', '37', 0.00, 0.00, 0.00, 0.00, 0.00, 0, 0.00, '[]', '2025-11-04 21:36:01', '2025-11-04 21:36:01');
INSERT INTO `product_spec` VALUES (131, 144, '颜色:黑色,规格:36', '颜色', '黑色', '规格', '36', 0.00, 0.00, 0.00, 0.00, 0.00, 0, 0.00, '[]', '2025-11-06 01:23:12', '2025-11-06 01:23:12');
INSERT INTO `product_spec` VALUES (132, 144, '颜色:黑色,规格:37', '颜色', '黑色', '规格', '37', 0.00, 0.00, 0.00, 0.00, 0.00, 0, 0.00, '[]', '2025-11-06 01:23:12', '2025-11-06 01:23:12');
INSERT INTO `product_spec` VALUES (133, 144, '颜色:白色,规格:36', '颜色', '白色', '规格', '36', 0.00, 0.00, 0.00, 0.00, 0.00, 0, 0.00, '[]', '2025-11-06 01:23:12', '2025-11-06 01:23:12');
INSERT INTO `product_spec` VALUES (134, 144, '颜色:白色,规格:37', '颜色', '白色', '规格', '37', 0.00, 0.00, 0.00, 0.00, 0.00, 0, 0.00, '[]', '2025-11-06 01:23:12', '2025-11-06 01:23:12');
INSERT INTO `product_spec` VALUES (135, 145, '颜色:黑色,规格:36', '颜色', '黑色', '规格', '36', 0.00, 0.00, 0.00, 0.00, 0.00, 0, 0.00, '[]', '2025-11-06 01:23:34', '2025-11-06 01:23:34');
INSERT INTO `product_spec` VALUES (136, 145, '颜色:黑色,规格:37', '颜色', '黑色', '规格', '37', 0.00, 0.00, 0.00, 0.00, 0.00, 0, 0.00, '[]', '2025-11-06 01:23:34', '2025-11-06 01:23:34');
INSERT INTO `product_spec` VALUES (137, 145, '颜色:白色,规格:36', '颜色', '白色', '规格', '36', 0.00, 0.00, 0.00, 0.00, 0.00, 0, 0.00, '[]', '2025-11-06 01:23:34', '2025-11-06 01:23:34');
INSERT INTO `product_spec` VALUES (138, 145, '颜色:白色,规格:37', '颜色', '白色', '规格', '37', 0.00, 0.00, 0.00, 0.00, 0.00, 0, 0.00, '[]', '2025-11-06 01:23:34', '2025-11-06 01:23:34');
INSERT INTO `product_spec` VALUES (139, 126, '颜色:黑色,规格:36', '颜色', '黑色', '规格', '36', 0.00, 0.00, 0.00, 0.00, 0.00, 0, 0.00, '[]', '2025-11-11 07:19:00', '2025-11-11 07:19:00');
INSERT INTO `product_spec` VALUES (144, 116, 'null:白色,null:36', '颜色', '白色', '尺码', '36', 0.00, 0.00, 0.00, 0.00, 0.00, 0, 0.00, '[]', '2025-12-15 18:17:47', '2025-12-15 18:17:47');
INSERT INTO `product_spec` VALUES (145, 116, 'null:白色,null:37', '颜色', '白色', '尺码', '37', 0.00, 0.00, 0.00, 0.00, 0.00, 0, 0.00, '[]', '2025-12-15 18:17:47', '2025-12-15 18:17:47');
INSERT INTO `product_spec` VALUES (146, 116, 'null:黑色,null:36', '颜色', '黑色', '尺码', '36', 0.00, 0.00, 0.00, 0.00, 0.00, 0, 0.00, '[]', '2025-12-15 18:17:47', '2025-12-15 18:17:47');
INSERT INTO `product_spec` VALUES (147, 116, 'null:黑色,null:37', '颜色', '黑色', '尺码', '37', 0.00, 0.00, 0.00, 0.00, 0.00, 0, 0.00, '[]', '2025-12-15 18:17:47', '2025-12-15 18:17:47');

-- ----------------------------
-- Table structure for product_sync_task
-- ----------------------------
DROP TABLE IF EXISTS `product_sync_task`;
CREATE TABLE `product_sync_task`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `task_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '任务编号',
  `source_url` varchar(1000) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '来源URL',
  `source_type` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '来源类型',
  `status` tinyint NULL DEFAULT 0 COMMENT '状态:0待处理1处理中2成功3失败',
  `product_id` bigint NULL DEFAULT NULL COMMENT '关联商品ID',
  `error_msg` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL COMMENT '错误信息',
  `retry_count` int NULL DEFAULT 0 COMMENT '重试次数',
  `create_user_id` bigint NULL DEFAULT NULL COMMENT '创建人ID',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_task_no`(`task_no` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '商品同步任务表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of product_sync_task
-- ----------------------------

-- ----------------------------
-- Table structure for recharge_record
-- ----------------------------
DROP TABLE IF EXISTS `recharge_record`;
CREATE TABLE `recharge_record`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID（自增）',
  `recharge_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '充值单号（唯一标识一次充值）',
  `user_id` bigint NOT NULL COMMENT '用户ID（关联用户表）',
  `amount` decimal(10, 2) NOT NULL COMMENT '充值金额（元，保留2位小数）',
  `pay_method` tinyint NOT NULL COMMENT '支付方式：1-微信支付，2-支付宝，3-银行卡',
  `third_party_order_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '第三方支付单号（如微信/支付宝订单号）',
  `status` tinyint NOT NULL COMMENT '充值状态：1-待支付，2-支付中，3-支付成功，4-支付失败，5-已取消',
  `pay_time` datetime NULL DEFAULT NULL COMMENT '支付时间',
  `remark` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '备注信息',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '申请时间（自动生成）',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（自动生成）',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_recharge_no`(`recharge_no` ASC) USING BTREE COMMENT '充值单号唯一索引',
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE COMMENT '用户ID查询索引',
  INDEX `idx_status`(`status` ASC) USING BTREE COMMENT '充值状态查询索引',
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE COMMENT '申请时间排序索引'
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '充值记录表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of recharge_record
-- ----------------------------

-- ----------------------------
-- Table structure for referral_stats
-- ----------------------------
DROP TABLE IF EXISTS `referral_stats`;
CREATE TABLE `referral_stats`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `direct_referral_count` int NULL DEFAULT 0 COMMENT '直推人数',
  `indirect_referral_count` int NULL DEFAULT 0 COMMENT '间推人数',
  `total_referral_count` int NULL DEFAULT 0 COMMENT '总推荐人数',
  `active_referral_count` int NULL DEFAULT 0 COMMENT '活跃推荐人数（30天内有订单）',
  `total_commission` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '累计佣金',
  `month_commission` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '本月佣金',
  `stat_date` date NULL DEFAULT NULL COMMENT '统计日期（用于月度统计）',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_user_date`(`user_id` ASC, `stat_date` ASC) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '推荐统计表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of referral_stats
-- ----------------------------

-- ----------------------------
-- Table structure for refund_order
-- ----------------------------
DROP TABLE IF EXISTS `refund_order`;
CREATE TABLE `refund_order`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '涓婚敭ID',
  `refund_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '閫??鍗曞彿',
  `pay_order_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '鍘熸敮浠樿?鍗曞彿',
  `biz_order_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '涓氬姟璁㈠崟鍙',
  `user_id` bigint NOT NULL COMMENT '鐢宠?閫??鐢ㄦ埛ID',
  `refund_amount` decimal(15, 2) NOT NULL COMMENT '閫??閲戦?',
  `refund_reason` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '閫??鍘熷洜',
  `refund_status` tinyint NOT NULL DEFAULT 1 COMMENT '閫??鐘舵?锛?-鐢宠?涓?紝2-閫??涓?紝3-閫??鎴愬姛锛?-閫??澶辫触锛?-宸插叧闂',
  `third_refund_no` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '绗?笁鏂归?娆炬祦姘村彿',
  `refund_time` datetime NULL DEFAULT NULL COMMENT '閫??瀹屾垚鏃堕棿',
  `operator_id` bigint NULL DEFAULT NULL COMMENT '鎿嶄綔浜篒D锛堢?鐞嗗憳瀹℃牳锛',
  `audit_time` datetime NULL DEFAULT NULL COMMENT '瀹℃牳鏃堕棿',
  `audit_remark` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '瀹℃牳澶囨敞',
  `notify_url` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '閫??閫氱煡鍦板潃',
  `callback_count` int NULL DEFAULT 0 COMMENT '鍥炶皟娆℃暟缁熻?',
  `last_callback_time` datetime NULL DEFAULT NULL COMMENT '鏈?悗鍥炶皟鏃堕棿',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '鍒涘缓鏃堕棿',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '鏇存柊鏃堕棿',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_refund_no`(`refund_no` ASC) USING BTREE,
  INDEX `idx_pay_order_no`(`pay_order_no` ASC) USING BTREE,
  INDEX `idx_biz_order_no`(`biz_order_no` ASC) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_refund_status`(`refund_status` ASC) USING BTREE,
  INDEX `idx_third_refund_no`(`third_refund_no` ASC) USING BTREE,
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '退款申请订单' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of refund_order
-- ----------------------------

-- ----------------------------
-- Table structure for shop_info
-- ----------------------------
DROP TABLE IF EXISTS `shop_info`;
CREATE TABLE `shop_info`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '店主用户ID',
  `shop_name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '店铺名称',
  `shop_logo` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '店铺logo',
  `shop_desc` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL COMMENT '店铺描述',
  `shop_link` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '店铺链接后缀',
  `custom_domain` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '自定义域名',
  `shop_qr_code` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '店铺二维码',
  `shop_status` tinyint(1) NULL DEFAULT 1 COMMENT '店铺状态：0-关闭，1-营业中',
  `is_verified` tinyint(1) NULL DEFAULT 0 COMMENT '是否认证：0-否，1-是',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `banner_json` json NULL,
  `theme` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT 'default',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_user_id`(`user_id` ASC) USING BTREE,
  UNIQUE INDEX `uk_shop_link`(`shop_link` ASC) USING BTREE,
  INDEX `idx_shop_status`(`shop_status` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '店铺信息表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of shop_info
-- ----------------------------

-- ----------------------------
-- Table structure for shopping_cart
-- ----------------------------
DROP TABLE IF EXISTS `shopping_cart`;
CREATE TABLE `shopping_cart`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `product_id` bigint NOT NULL COMMENT '商品ID',
  `product_spec` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '商品规格',
  `quantity` int NOT NULL COMMENT '数量',
  `selected` tinyint(1) NULL DEFAULT 1 COMMENT '是否选中：0-否，1-是',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_user_product_spec`(`user_id` ASC, `product_id` ASC, `product_spec` ASC) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 28 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '购物车表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of shopping_cart
-- ----------------------------
INSERT INTO `shopping_cart` VALUES (1, 8, 1, '颜色:白|尺码:L', 2, 1, '2025-09-01 22:05:09', '2025-09-01 22:05:09');
INSERT INTO `shopping_cart` VALUES (2, 8, 2, '颜色:黑|版本:标准', 1, 1, '2025-09-01 22:05:09', '2025-09-01 22:05:09');
INSERT INTO `shopping_cart` VALUES (3, 2, 1, '颜色:黑色|尺码:M', 1, 1, '2025-09-02 12:13:50', '2025-09-02 12:13:50');
INSERT INTO `shopping_cart` VALUES (4, 2, 2, '颜色:灰色|尺码:41', 2, 1, '2025-09-02 12:13:50', '2025-09-02 12:13:50');
INSERT INTO `shopping_cart` VALUES (5, 3, 1, '颜色:白色|尺码:M', 1, 1, '2025-09-02 12:13:50', '2025-09-02 12:13:50');
INSERT INTO `shopping_cart` VALUES (16, 93, 16, '颜色:白色|尺码:41', 1, 1, '2025-09-17 21:47:09', '2025-09-17 21:47:09');
INSERT INTO `shopping_cart` VALUES (17, 93, 15, '颜色:蓝|尺码:38', 1, 1, '2025-09-17 21:47:27', '2025-09-17 21:47:27');
INSERT INTO `shopping_cart` VALUES (18, 89, 16, '颜色:白色|尺码:41', 1, 1, '2025-09-17 22:19:25', '2025-09-17 22:19:32');
INSERT INTO `shopping_cart` VALUES (19, 82, 15, '颜色:蓝|尺码:38', 1, 1, '2025-09-17 22:33:05', '2025-10-09 01:56:17');
INSERT INTO `shopping_cart` VALUES (20, 82, 15, '颜色:黑|尺码:37', 1, 1, '2025-09-18 20:57:30', '2025-09-18 20:57:30');
INSERT INTO `shopping_cart` VALUES (21, 94, 16, '颜色:黑色|尺码:41', 2, 1, '2025-09-28 11:34:09', '2025-09-28 11:34:09');
INSERT INTO `shopping_cart` VALUES (22, 94, 26, '颜色:黑色|尺码:41', 1, 1, '2025-10-07 15:39:58', '2025-10-07 15:39:58');
INSERT INTO `shopping_cart` VALUES (24, 85, 88, '颜色:黑色|尺码:36', 2, 1, '2025-10-20 20:37:51', '2025-12-10 00:07:26');
INSERT INTO `shopping_cart` VALUES (25, 212, 91, '黑色 / 36', 2, 1, '2025-10-22 15:25:20', '2025-10-22 15:28:20');
INSERT INTO `shopping_cart` VALUES (26, 85, 100, '颜色:null|尺码:null', 1, 1, '2025-10-22 22:06:15', '2025-10-22 22:06:15');
INSERT INTO `shopping_cart` VALUES (27, 213, 101, '颜色:黑色|尺码:36', 1, 1, '2025-10-26 14:10:56', '2025-10-26 14:10:56');

-- ----------------------------
-- Table structure for sms_log
-- ----------------------------
DROP TABLE IF EXISTS `sms_log`;
CREATE TABLE `sms_log`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `phone` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '手机号',
  `content` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL COMMENT '短信内容',
  `sms_type` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '短信类型：VERIFY_CODE, ORDER_NOTIFY, VIP_EXPIRE',
  `template_id` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '模板ID',
  `template_params` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL COMMENT '模板参数（JSON格式）',
  `send_status` tinyint NULL DEFAULT 2 COMMENT '发送状态：0-失败，1-成功，2-发送中',
  `message_id` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '第三方消息ID',
  `error_msg` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '错误信息',
  `user_id` bigint NULL DEFAULT NULL COMMENT '用户ID',
  `ip_address` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT 'IP地址',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_phone`(`phone` ASC) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 4 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '短信日志表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of sms_log
-- ----------------------------
INSERT INTO `sms_log` VALUES (1, '15670370320', '验证码：679921', 'VERIFY_CODE', 'SMS_123456', '{code=679921, expire=5}', 1, NULL, NULL, NULL, NULL, '2025-11-09 01:12:06');
INSERT INTO `sms_log` VALUES (2, '15670370320', '验证码：634960', 'VERIFY_CODE', 'SMS_123456', '{code=634960, expire=5}', 0, NULL, NULL, NULL, NULL, '2025-11-09 01:34:50');
INSERT INTO `sms_log` VALUES (3, '15670370320', '验证码：368935', 'VERIFY_CODE', 'SMS_123456', '{code=368935, expire=5}', 0, NULL, NULL, NULL, NULL, '2025-11-10 09:22:49');

-- ----------------------------
-- Table structure for sys_product
-- ----------------------------
DROP TABLE IF EXISTS `sys_product`;
CREATE TABLE `sys_product`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `name` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '商品名称',
  `description` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL COMMENT '商品描述',
  `image_list` json NULL COMMENT '商品图片列表',
  `detail_list` json NULL COMMENT '商品详情图列表',
  `viewer` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '谁可以看',
  `category_list` json NULL COMMENT '标签分类列表',
  `source_list` json NULL COMMENT '来源列表',
  `barcode` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '条形码',
  `product_code` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '货号',
  `delivery_method` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT 'a' COMMENT '发货方式：a-固定价值，b-包邮，c-根据买家距离估算',
  `fixed_price` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '固定运费',
  `price` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '售价',
  `price_type` int NULL DEFAULT 1 COMMENT '售价可见性类型：1-公开，2-私密，3-部分可见，4-不给谁看',
  `price_users` json NULL COMMENT '售价可见用户列表',
  `price1` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '拿货价',
  `price1_type` int NULL DEFAULT 2 COMMENT '拿货价可见性类型',
  `price1_users` json NULL COMMENT '拿货价可见用户列表',
  `price2` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '批发价',
  `price2_type` int NULL DEFAULT 1 COMMENT '批发价可见性类型',
  `price2_users` json NULL COMMENT '批发价可见用户列表',
  `price3` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '打包价',
  `price3_type` int NULL DEFAULT 1 COMMENT '打包价可见性类型',
  `price3_users` json NULL COMMENT '打包价可见用户列表',
  `price4` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '代发价',
  `price4_type` int NULL DEFAULT 1 COMMENT '代发价可见性类型',
  `price4_users` json NULL COMMENT '代发价可见用户列表',
  `price_markup_type` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT 'fixed' COMMENT '加价类型：fixed-固定价值，ratio-按比率',
  `price_markup_fixed` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '固定加价值',
  `price_markup_ratio` decimal(5, 2) NULL DEFAULT 0.00 COMMENT '按比率加价百分比',
  `hide_desc_price` tinyint(1) NULL DEFAULT 0 COMMENT '屏蔽商品描述价格',
  `auto_fill_price` tinyint(1) NULL DEFAULT 1 COMMENT '提取商品描述价格填写',
  `hide_contact` tinyint(1) NULL DEFAULT 0 COMMENT '屏蔽联系方式/微信号',
  `inventory` int NULL DEFAULT 0 COMMENT '库存',
  `category_id` bigint NULL DEFAULT NULL COMMENT '分类ID（外键关联）',
  `main_image` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '商品主图URL',
  `weight` decimal(8, 3) NULL DEFAULT 0.000 COMMENT '重量（Kg）',
  `remark` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL COMMENT '备注',
  `remark_type` int NULL DEFAULT 1 COMMENT '备注可见性类型',
  `remark_users` json NULL COMMENT '备注可见用户列表',
  `spec_list` json NULL COMMENT '规格列表',
  `spec_detail_list` json NULL COMMENT '规格详情列表',
  `status` int NULL DEFAULT 0 COMMENT '商品状态：0-草稿，1-已发布，2-已下架',
  `create_user_id` bigint NOT NULL COMMENT '创建者ID',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` int NULL DEFAULT 0 COMMENT '逻辑删除标识：0-未删除，1-已删除',
  `category_ids` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci GENERATED ALWAYS AS (json_unquote(json_extract(`category_list`,_gbk'$[*].id'))) VIRTUAL COMMENT '分类ID列表（用于索引）' NULL,
  `source_ids` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci GENERATED ALWAYS AS (json_unquote(json_extract(`source_list`,_gbk'$[*].id'))) VIRTUAL COMMENT '来源ID列表（用于索引）' NULL,
  `is_pinned` tinyint(1) NOT NULL DEFAULT 0,
  `push_view` int NULL DEFAULT NULL COMMENT '推送可见 1.自己可见 2.所有人可见',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_create_user_id`(`create_user_id` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE,
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE,
  INDEX `idx_name`(`name` ASC) USING BTREE,
  INDEX `idx_barcode`(`barcode` ASC) USING BTREE,
  INDEX `idx_product_code`(`product_code` ASC) USING BTREE,
  INDEX `idx_category_id`(`category_id` ASC) USING BTREE,
  INDEX `idx_category_ids`(`category_ids` ASC) USING BTREE,
  INDEX `idx_source_ids`(`source_ids` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 152 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '商品信息管理' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of sys_product
-- ----------------------------
INSERT INTO `sys_product` VALUES (1, '演示商品A', '纯棉T恤，舒适透气', '[\"images/avatar/2025/09/08/946cf5d8703343edb3a485299798ed3c.png\"]', '[\"images/avatar/2025/09/08/946cf5d8703343edb3a485299798ed3c.png\"]', 'PUBLIC', '[]', '[]', NULL, NULL, 'a', 0.00, 99.00, 1, NULL, 0.00, 2, NULL, 0.00, 1, NULL, 0.00, 1, NULL, 0.00, 1, NULL, 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, NULL, 1, NULL, '[{\"key\": \"color\", \"title\": \"颜色\", \"children\": [{\"name\": \"黑\", \"isChecked\": true}, {\"name\": \"蓝\", \"isChecked\": true}]}, {\"key\": \"spec\", \"title\": \"规格\", \"children\": [{\"name\": \"36\", \"isChecked\": true}, {\"name\": \"37\", \"isChecked\": true}]}]', '[{\"image\": [\"/uploads/images/avatar/2025/09/14/d3734da7a2cb44138d369b23544af62a.png\", \"/uploads/images/avatar/2025/09/14/d6a559b816ce491a8a4374848627b8a7.png\"], \"price\": 10, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"黑\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"36\"}, {\"image\": [\"/uploads/images/avatar/2025/09/14/e0a3aa43206049c9b8e5727fcda7923a.png\"], \"price\": 20, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"黑\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"37\"}, {\"image\": [\"/uploads/images/avatar/2025/09/14/6bc13df7d39f443896370b83900f367a.png\"], \"price\": 30, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"蓝\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"36\"}, {\"image\": [\"/uploads/images/avatar/2025/09/14/a365ed8e1d2947d98013e06fc2d08326.png\", \"/uploads/images/avatar/2025/09/14/9d2e22d8d6b7409a8196e6c41af7e8c7.png\"], \"price\": 40, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"蓝\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"37\"}]', 1, 1, '2025-09-01 22:05:09', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 1, NULL);
INSERT INTO `sys_product` VALUES (2, '演示商品B', '蓝牙耳机，降噪好音质', '[\"images/avatar/2025/09/08/946cf5d8703343edb3a485299798ed3c.png\"]', '[\"images/avatar/2025/09/08/946cf5d8703343edb3a485299798ed3c.png\"]', 'PUBLIC', '[{\"id\": 12, \"name\": \"分类1\"}]', '[]', NULL, NULL, 'a', 0.00, 99.00, 1, NULL, 0.00, 2, NULL, 0.00, 1, NULL, 0.00, 1, NULL, 0.00, 1, NULL, 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, NULL, 1, NULL, '[{\"key\": \"color\", \"title\": \"颜色\", \"children\": [{\"name\": \"黑\", \"isChecked\": true}, {\"name\": \"蓝\", \"isChecked\": true}]}, {\"key\": \"spec\", \"title\": \"规格\", \"children\": [{\"name\": \"36\", \"isChecked\": true}, {\"name\": \"37\", \"isChecked\": true}]}]', '[{\"image\": [\"/uploads/images/avatar/2025/09/14/d3734da7a2cb44138d369b23544af62a.png\", \"/uploads/images/avatar/2025/09/14/d6a559b816ce491a8a4374848627b8a7.png\"], \"price\": 10, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"黑\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"36\"}, {\"image\": [\"/uploads/images/avatar/2025/09/14/e0a3aa43206049c9b8e5727fcda7923a.png\"], \"price\": 20, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"黑\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"37\"}, {\"image\": [\"/uploads/images/avatar/2025/09/14/6bc13df7d39f443896370b83900f367a.png\"], \"price\": 30, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"蓝\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"36\"}, {\"image\": [\"/uploads/images/avatar/2025/09/14/a365ed8e1d2947d98013e06fc2d08326.png\", \"/uploads/images/avatar/2025/09/14/9d2e22d8d6b7409a8196e6c41af7e8c7.png\"], \"price\": 40, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"蓝\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"37\"}]', 1, 84, '2025-09-01 22:05:09', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (3, '演示商品C', '运动水杯，安全材质', '[\"images/avatar/2025/09/08/946cf5d8703343edb3a485299798ed3c.png\"]', '[\"images/avatar/2025/09/08/946cf5d8703343edb3a485299798ed3c.png\"]', 'PUBLIC', '[]', '[]', NULL, NULL, 'a', 0.00, 99.00, 1, NULL, 0.00, 2, NULL, 0.00, 1, NULL, 0.00, 1, NULL, 0.00, 1, NULL, 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, NULL, 1, NULL, '[{\"key\": \"color\", \"title\": \"颜色\", \"children\": [{\"name\": \"黑\", \"isChecked\": true}, {\"name\": \"蓝\", \"isChecked\": true}]}, {\"key\": \"spec\", \"title\": \"规格\", \"children\": [{\"name\": \"36\", \"isChecked\": true}, {\"name\": \"37\", \"isChecked\": true}]}]', '[{\"image\": [\"/uploads/images/avatar/2025/09/14/d3734da7a2cb44138d369b23544af62a.png\", \"/uploads/images/avatar/2025/09/14/d6a559b816ce491a8a4374848627b8a7.png\"], \"price\": 10, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"黑\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"36\"}, {\"image\": [\"/uploads/images/avatar/2025/09/14/e0a3aa43206049c9b8e5727fcda7923a.png\"], \"price\": 20, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"黑\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"37\"}, {\"image\": [\"/uploads/images/avatar/2025/09/14/6bc13df7d39f443896370b83900f367a.png\"], \"price\": 30, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"蓝\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"36\"}, {\"image\": [\"/uploads/images/avatar/2025/09/14/a365ed8e1d2947d98013e06fc2d08326.png\", \"/uploads/images/avatar/2025/09/14/9d2e22d8d6b7409a8196e6c41af7e8c7.png\"], \"price\": 40, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"蓝\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"37\"}]', 1, 84, '2025-09-01 22:05:09', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (4, '纯棉T恤 男款', '舒适透气，夏季必备', '[\"images/avatar/2025/09/08/946cf5d8703343edb3a485299798ed3c.png\", \"images/avatar/2025/09/08/946cf5d8703343edb3a485299798ed3c.png\"]', '[\"images/avatar/2025/09/08/946cf5d8703343edb3a485299798ed3c.png\"]', NULL, '[{\"id\": 12, \"name\": \"分类1\"}]', '[{\"id\": 1, \"name\": \"自营\"}]', NULL, NULL, 'a', 0.00, 99.00, 1, NULL, 0.00, 2, NULL, 0.00, 1, NULL, 0.00, 1, NULL, 0.00, 1, NULL, 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, NULL, 1, NULL, '[{\"key\": \"color\", \"title\": \"颜色\", \"children\": [{\"name\": \"黑\", \"isChecked\": true}, {\"name\": \"蓝\", \"isChecked\": true}]}, {\"key\": \"spec\", \"title\": \"规格\", \"children\": [{\"name\": \"36\", \"isChecked\": true}, {\"name\": \"37\", \"isChecked\": true}]}]', '[{\"image\": [\"/uploads/images/avatar/2025/09/14/d3734da7a2cb44138d369b23544af62a.png\", \"/uploads/images/avatar/2025/09/14/d6a559b816ce491a8a4374848627b8a7.png\"], \"price\": 10, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"黑\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"36\"}, {\"image\": [\"/uploads/images/avatar/2025/09/14/e0a3aa43206049c9b8e5727fcda7923a.png\"], \"price\": 20, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"黑\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"37\"}, {\"image\": [\"/uploads/images/avatar/2025/09/14/6bc13df7d39f443896370b83900f367a.png\"], \"price\": 30, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"蓝\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"36\"}, {\"image\": [\"/uploads/images/avatar/2025/09/14/a365ed8e1d2947d98013e06fc2d08326.png\", \"/uploads/images/avatar/2025/09/14/9d2e22d8d6b7409a8196e6c41af7e8c7.png\"], \"price\": 40, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"蓝\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"37\"}]', 2, 84, '2025-09-02 12:13:50', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (5, '运动跑鞋', '缓震透气，跑步健身必备', '[\"images/avatar/2025/09/08/946cf5d8703343edb3a485299798ed3c.png\", \"images/avatar/2025/09/08/946cf5d8703343edb3a485299798ed3c.png\", \"images/avatar/2025/09/08/946cf5d8703343edb3a485299798ed3c.png\", \"images/avatar/2025/09/08/946cf5d8703343edb3a485299798ed3c.png\", \"images/avatar/2025/09/08/946cf5d8703343edb3a485299798ed3c.png\"]', '[\"images/avatar/2025/09/08/946cf5d8703343edb3a485299798ed3c.png\"]', NULL, '[{\"id\": 12, \"name\": \"分类1\"}]', '[{\"id\": 2, \"name\": \"供应商A\"}]', NULL, NULL, 'a', 0.00, 99.00, 1, NULL, 0.00, 2, NULL, 0.00, 1, NULL, 0.00, 1, NULL, 0.00, 1, NULL, 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, NULL, 1, NULL, '[{\"key\": \"color\", \"title\": \"颜色\", \"children\": [{\"name\": \"黑\", \"isChecked\": true}, {\"name\": \"蓝\", \"isChecked\": true}]}, {\"key\": \"spec\", \"title\": \"规格\", \"children\": [{\"name\": \"36\", \"isChecked\": true}, {\"name\": \"37\", \"isChecked\": true}]}]', '[{\"image\": [\"/uploads/images/avatar/2025/09/14/d3734da7a2cb44138d369b23544af62a.png\", \"/uploads/images/avatar/2025/09/14/d6a559b816ce491a8a4374848627b8a7.png\"], \"price\": 10, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"黑\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"36\"}, {\"image\": [\"/uploads/images/avatar/2025/09/14/e0a3aa43206049c9b8e5727fcda7923a.png\"], \"price\": 20, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"黑\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"37\"}, {\"image\": [\"/uploads/images/avatar/2025/09/14/6bc13df7d39f443896370b83900f367a.png\"], \"price\": 30, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"蓝\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"36\"}, {\"image\": [\"/uploads/images/avatar/2025/09/14/a365ed8e1d2947d98013e06fc2d08326.png\", \"/uploads/images/avatar/2025/09/14/9d2e22d8d6b7409a8196e6c41af7e8c7.png\"], \"price\": 40, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"蓝\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"37\"}]', 1, 84, '2025-09-02 12:13:50', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (11, '商品测试1', 'Data都是昂的阿萨打撒是的昂的阿松大撒 昂的昂的撒阿松大萨达昂的阿萨阿松大啊打打赏打倒萨阿萨打倒萨昂的撒', '[\"/uploads/images/avatar/2025/09/09/0145f9a440aa4722beac9d4582d8309f.png\", \"/uploads/images/avatar/2025/09/09/63d31b0dc9404725bc7a9f8ab6fa65d9.png\", \"/uploads/images/avatar/2025/09/09/d0fcd11769454757bcc40ba91bd110da.png\"]', '[\"images/avatar/2025/09/08/946cf5d8703343edb3a485299798ed3c.png\"]', '0', '[]', '[{\"id\": 1, \"name\": \"来源1\"}, {\"id\": 2, \"name\": \"来源2\"}]', '111', '222', 'a', 0.00, 99.00, 1, '[]', 50.00, 2, '[]', 40.00, 1, '[]', 30.00, 1, '[]', 80.00, 1, '[]', 'fixed', 0.00, 0.00, 1, 1, 1, 100, NULL, NULL, 5.000, '无', 1, '[]', '[{\"key\": \"color\", \"title\": \"颜色\", \"children\": [{\"name\": \"黑\", \"isChecked\": true}, {\"name\": \"蓝\", \"isChecked\": true}]}, {\"key\": \"spec\", \"title\": \"规格\", \"children\": [{\"name\": \"36\", \"isChecked\": true}, {\"name\": \"37\", \"isChecked\": true}]}]', '[{\"image\": [\"/uploads/images/avatar/2025/09/14/d3734da7a2cb44138d369b23544af62a.png\", \"/uploads/images/avatar/2025/09/14/d6a559b816ce491a8a4374848627b8a7.png\"], \"price\": 10, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"黑\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"36\"}, {\"image\": [\"/uploads/images/avatar/2025/09/14/e0a3aa43206049c9b8e5727fcda7923a.png\"], \"price\": 20, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"黑\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"37\"}, {\"image\": [\"/uploads/images/avatar/2025/09/14/6bc13df7d39f443896370b83900f367a.png\"], \"price\": 30, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"蓝\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"36\"}, {\"image\": [\"/uploads/images/avatar/2025/09/14/a365ed8e1d2947d98013e06fc2d08326.png\", \"/uploads/images/avatar/2025/09/14/9d2e22d8d6b7409a8196e6c41af7e8c7.png\"], \"price\": 40, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"蓝\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"37\"}]', 1, 85, '2025-09-09 14:57:28', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (12, '商品测试2', '商品型号：1111', '[\"/uploads/images/avatar/2025/09/09/0145f9a440aa4722beac9d4582d8309f.png\", \"/uploads/images/avatar/2025/09/09/63d31b0dc9404725bc7a9f8ab6fa65d9.png\", \"/uploads/images/avatar/2025/09/09/d0fcd11769454757bcc40ba91bd110da.png\"]', '[\"/uploads/images/avatar/2025/09/09/e3c0628b46504ab89c1ac6552a3ab7d1.png\", \"/uploads/images/avatar/2025/09/09/3828f666e9a54945bb7366868f536678.png\", \"/uploads/images/avatar/2025/09/09/d6af6491fcaf42c4abfd2f2b234c4264.png\", \"/uploads/images/avatar/2025/09/09/f343641f95ff45aaa426cad7215e00c6.png\"]', '0', '[]', '[{\"id\": 1, \"name\": \"来源1\"}, {\"id\": 2, \"name\": \"来源2\"}]', '111', '222', 'a', 0.00, 99.00, 1, '[]', 50.00, 2, '[]', 40.00, 1, '[]', 30.00, 1, '[]', 80.00, 1, '[]', 'fixed', 0.00, 0.00, 1, 1, 1, 100, NULL, NULL, 5.000, '无', 1, '[]', '[{\"key\": \"color\", \"title\": \"颜色\", \"children\": [{\"name\": \"黑\", \"isChecked\": true}, {\"name\": \"蓝\", \"isChecked\": true}]}, {\"key\": \"spec\", \"title\": \"规格\", \"children\": [{\"name\": \"36\", \"isChecked\": true}, {\"name\": \"37\", \"isChecked\": true}]}]', '[{\"image\": [\"/uploads/images/avatar/2025/09/14/d3734da7a2cb44138d369b23544af62a.png\", \"/uploads/images/avatar/2025/09/14/d6a559b816ce491a8a4374848627b8a7.png\"], \"price\": 10, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"黑\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"36\"}, {\"image\": [\"/uploads/images/avatar/2025/09/14/e0a3aa43206049c9b8e5727fcda7923a.png\"], \"price\": 20, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"黑\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"37\"}, {\"image\": [\"/uploads/images/avatar/2025/09/14/6bc13df7d39f443896370b83900f367a.png\"], \"price\": 30, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"蓝\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"36\"}, {\"image\": [\"/uploads/images/avatar/2025/09/14/a365ed8e1d2947d98013e06fc2d08326.png\", \"/uploads/images/avatar/2025/09/14/9d2e22d8d6b7409a8196e6c41af7e8c7.png\"], \"price\": 40, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"蓝\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"37\"}]', 2, 85, '2025-09-09 14:58:01', '2025-12-10 22:38:41', 1, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (13, 'cease', '1111111111111111111', '[\"/uploads/images/avatar/2025/09/09/650bcf8f7f4d4522ae6237990ec1524e.png\"]', '[\"/uploads/images/avatar/2025/09/09/b7831d67f46f48e88dd70cadc569a264.png\"]', '0', '[]', '[]', '222', '342', 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 1, 1, 1, 100, NULL, NULL, 0.000, '1', 1, '[]', '[{\"key\": \"color\", \"title\": \"颜色\", \"children\": [{\"name\": \"黑\", \"isChecked\": true}, {\"name\": \"蓝\", \"isChecked\": true}]}, {\"key\": \"spec\", \"title\": \"规格\", \"children\": [{\"name\": \"36\", \"isChecked\": true}]}]', '[{\"image\": [\"/uploads/images/avatar/2025/09/14/d3734da7a2cb44138d369b23544af62a.png\", \"/uploads/images/avatar/2025/09/14/d6a559b816ce491a8a4374848627b8a7.png\"], \"price\": 10, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"黑\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"36\"}, {\"image\": [\"/uploads/images/avatar/2025/09/14/6bc13df7d39f443896370b83900f367a.png\"], \"price\": 30, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"蓝\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"36\"}]', 1, 85, '2025-09-09 15:33:32', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (14, '333', '修改的商品', '[\"/uploads/images/avatar/2025/09/09/b10df7295a6b49ecad30ece81cece678.png\", \"/uploads/images/avatar/2025/09/09/0a788322dc404c8e93dfc8c36b0e0491.png\"]', '[\"/uploads/images/avatar/2025/09/09/029a5563bd1b44aa82c8f8047ef119f1.jpg\"]', '0', '[]', '[{\"id\": 2, \"name\": \"来源2\"}, {\"id\": 1, \"name\": \"来源1\"}]', '111', '222', 'a', 0.00, 99.00, 1, '[]', 102.00, 2, '[]', 103.00, 1, '[]', 104.00, 1, '[]', 105.00, 1, '[]', 'fixed', 0.00, 0.00, 1, 1, 1, 100, NULL, NULL, 23.000, '为', 1, '[]', '[{\"key\": \"color\", \"title\": \"颜色\", \"children\": [{\"name\": \"黑\", \"isChecked\": true}, {\"name\": \"蓝\", \"isChecked\": true}]}, {\"key\": \"spec\", \"title\": \"规格\", \"children\": [{\"name\": \"36\", \"isChecked\": true}, {\"name\": \"37\", \"isChecked\": true}]}]', '[{\"image\": [\"/uploads/images/avatar/2025/09/14/d3734da7a2cb44138d369b23544af62a.png\", \"/uploads/images/avatar/2025/09/14/d6a559b816ce491a8a4374848627b8a7.png\"], \"price\": 10, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"黑\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"36\"}, {\"image\": [\"/uploads/images/avatar/2025/09/14/e0a3aa43206049c9b8e5727fcda7923a.png\"], \"price\": 20, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"黑\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"37\"}, {\"image\": [\"/uploads/images/avatar/2025/09/14/6bc13df7d39f443896370b83900f367a.png\"], \"price\": 30, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"蓝\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"36\"}, {\"image\": [\"/uploads/images/avatar/2025/09/14/a365ed8e1d2947d98013e06fc2d08326.png\", \"/uploads/images/avatar/2025/09/14/9d2e22d8d6b7409a8196e6c41af7e8c7.png\"], \"price\": 40, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"蓝\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"37\"}]', 2, 85, '2025-09-09 15:40:00', '2025-12-10 22:38:41', 1, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (15, '测试9~14~1', '秒送', '[\"/uploads/images/avatar/2025/09/14/76cc39f8cfc647b5bf8c1974be0eeba0.png\"]', '[]', '', '[]', '[{\"id\": 84}]', NULL, NULL, 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[{\"key\": \"color\", \"title\": \"颜色\", \"children\": [{\"name\": \"黑\", \"isChecked\": true}, {\"name\": \"蓝\", \"isChecked\": true}]}, {\"key\": \"spec\", \"title\": \"规格\", \"children\": [{\"name\": \"37\", \"isChecked\": true}, {\"name\": \"38\", \"isChecked\": true}]}]', '[{\"image\": [], \"price\": 110, \"stock\": 10, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"黑\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"37\"}, {\"image\": [], \"price\": 110, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"黑\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"38\"}, {\"image\": [], \"price\": 110, \"stock\": 10, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"蓝\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"37\"}, {\"image\": [], \"price\": 110, \"stock\": 10, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"蓝\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"38\"}]', 1, 85, '2025-09-14 13:53:04', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (16, '测试9~14~3', '采纳', '[\"/uploads/images/avatar/2025/09/27/ff8716e564ec4cd9bc27f0c20fd1a678.jpg\"]', '[\"/uploads/images/avatar/2025/09/29/eab7a907ff9e4024a7891500b8ffd1de.jpg\", \"/uploads/images/avatar/2025/09/29/4ff656267c8242bb9558e2084be82633.jpg\"]', '0', '[]', '[{\"id\": 84}]', '1', '2', 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 5.000, '', 1, '[]', '[{\"key\": \"color\", \"title\": \"颜色\", \"children\": [{\"name\": \"黑色\", \"isChecked\": true}, {\"name\": \"白色\", \"isChecked\": true}]}, {\"key\": \"spec\", \"title\": \"规格\", \"children\": [{\"name\": \"41\", \"isChecked\": true}]}]', '[{\"image\": [\"/uploads/images/avatar/2025/09/16/68043efc5360488ea4338084284dd1ee.png\", \"/uploads/images/avatar/2025/09/16/f3d82c2e7fb34c7aa1ad039d20cd18d0.png\"], \"price\": 210, \"stock\": 10, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 5, \"specName\": \"颜色\", \"specValue\": \"黑色\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"41\"}, {\"image\": [], \"price\": 150, \"stock\": 5, \"price1\": 10, \"price2\": 20, \"price3\": 30, \"price4\": 40, \"weight\": 10, \"specName\": \"颜色\", \"specValue\": \"白色\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"41\"}]', 1, 85, '2025-09-14 15:27:32', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (17, '1', '1', NULL, '[]', '', '[]', '[]', NULL, NULL, 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[]', NULL, 1, 82, '2025-09-17 18:58:15', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (18, '测试商品', '测试一下这个商品', '[\"/uploads/images/avatar/2025/09/19/8fec5134df294529928a40d05c07de9f.png\"]', '[]', '0', '[{\"id\": 27}]', '[{\"id\": 84}]', 'true', 'true', 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '2', 1, '[]', '[{\"key\": \"color\", \"title\": \"颜色\", \"children\": [{\"name\": \"黑色\", \"isChecked\": true}, {\"name\": \"白色\", \"isChecked\": true}]}, {\"key\": \"spec\", \"title\": \"规格\", \"children\": [{\"name\": \"36\", \"isChecked\": true}, {\"name\": \"37\", \"isChecked\": true}]}]', '[{\"image\": [], \"price\": 0, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"黑色\", \"subSpecName\": \"规格\", \"subSpecValue\": \"36\"}, {\"image\": [], \"price\": 0, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"黑色\", \"subSpecName\": \"规格\", \"subSpecValue\": \"37\"}, {\"image\": [], \"price\": 0, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"白色\", \"subSpecName\": \"规格\", \"subSpecValue\": \"36\"}, {\"image\": [], \"price\": 0, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"白色\", \"subSpecName\": \"规格\", \"subSpecValue\": \"37\"}]', 0, 85, '2025-09-19 00:22:00', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (19, '烦烦烦烦烦烦', '顶顶顶顶顶顶顶', '[\"/uploads/2025/09/22/f949a2d3d8b14b7f9e2659112f9bce12.jpg\"]', '[\"/uploads/2025/09/22/fce1f4bd8e43448e815eac27ba9fbed2.jpg\"]', '', '[{\"id\": 27, \"name\": \"~1\"}, {\"id\": 28, \"name\": \"~2\"}]', '[]', '11111111111111111111111', '111111111111111111', 'a', 2.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 11.00, 0.00, 0, 0, 1, 100, NULL, NULL, 1.000, '顶顶顶顶顶顶顶顶顶顶顶顶顶顶顶顶顶v', 1, '[]', NULL, NULL, 0, 1, '2025-09-22 13:01:06', '2025-12-10 22:38:41', 1, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (20, '测试 顶顶顶', '政府的合格证对符合符合', '[\"/uploads/images/avatar/2025/09/28/824e6b6434714d3bbbccc960eabd1b33.jpg\", \"/uploads/images/avatar/2025/09/28/46a2a077e5d54a8da395212bfc5aa74e.jpg\"]', '[\"/uploads/2025/09/22/ac3a2c21c4654605af0dc3b980f35eea.jpg\"]', '', '[{\"id\": 27, \"name\": \"~1\"}, {\"id\": 28, \"name\": \"~2\"}, {\"id\": 32, \"name\": \"1\"}]', '[]', '222222222222222222222', '2222222222222', 'a', 0.00, 99.00, 2, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 22.00, 0.00, 0, 0, 0, 100, NULL, NULL, 1.000, '酷酷酷酷酷酷酷酷酷酷酷酷酷酷酷', 1, '[]', NULL, NULL, 1, 1, '2025-09-24 13:03:33', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (21, '123', '123', '[\"/uploads/images/avatar/2025/09/24/0c0a89d2d9a7450a9b66a6c6bd18e69d.jpeg\"]', '[]', '0', '[{\"id\": 36}]', '[]', NULL, NULL, 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[]', NULL, 1, 94, '2025-09-24 17:57:42', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, 2);
INSERT INTO `sys_product` VALUES (22, '测试9~14~3', '采纳', '[\"/uploads/images/avatar/2025/09/27/ff8716e564ec4cd9bc27f0c20fd1a678.jpg\"]', '[\"/uploads/images/avatar/2025/09/29/eab7a907ff9e4024a7891500b8ffd1de.jpg\", \"/uploads/images/avatar/2025/09/29/4ff656267c8242bb9558e2084be82633.jpg\"]', '0', '[]', '[]', '1', '2', 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 5.000, '', 1, '[]', '[{\"key\": \"color\", \"title\": \"颜色\", \"children\": [{\"name\": \"黑色\", \"isChecked\": true}, {\"name\": \"白色\", \"isChecked\": true}]}, {\"key\": \"spec\", \"title\": \"规格\", \"children\": [{\"name\": \"41\", \"isChecked\": true}]}]', '[{\"image\": [\"/uploads/images/avatar/2025/09/16/68043efc5360488ea4338084284dd1ee.png\", \"/uploads/images/avatar/2025/09/16/f3d82c2e7fb34c7aa1ad039d20cd18d0.png\"], \"price\": 210, \"stock\": 10, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 5, \"specName\": \"颜色\", \"specValue\": \"黑色\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"41\"}, {\"image\": [], \"price\": 150, \"stock\": 5, \"price1\": 10, \"price2\": 20, \"price3\": 30, \"price4\": 40, \"weight\": 10, \"specName\": \"颜色\", \"specValue\": \"白色\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"41\"}]', 1, 94, '2025-09-14 15:27:32', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (23, '1', '1', '[]', '[]', '0', '[]', '[]', '', '2', 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[]', NULL, 0, 82, '2025-10-07 10:56:43', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (24, '2', '1', NULL, '[]', '', '[]', '[]', NULL, NULL, 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[]', NULL, 0, 82, '2025-10-07 10:58:22', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (25, '测试9~14~3', '采纳', '[\"/uploads/images/avatar/2025/09/27/ff8716e564ec4cd9bc27f0c20fd1a678.jpg\"]', '[\"/uploads/images/avatar/2025/09/29/eab7a907ff9e4024a7891500b8ffd1de.jpg\", \"/uploads/images/avatar/2025/09/29/4ff656267c8242bb9558e2084be82633.jpg\"]', '0', '[]', '[{\"id\": 84}]', '1', '2', 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 5.000, '', 1, '[]', '[{\"key\": \"color\", \"title\": \"颜色\", \"children\": [{\"name\": \"黑色\", \"isChecked\": true}, {\"name\": \"白色\", \"isChecked\": true}]}, {\"key\": \"spec\", \"title\": \"规格\", \"children\": [{\"name\": \"41\", \"isChecked\": true}]}]', '[{\"image\": [\"/uploads/images/avatar/2025/09/16/68043efc5360488ea4338084284dd1ee.png\", \"/uploads/images/avatar/2025/09/16/f3d82c2e7fb34c7aa1ad039d20cd18d0.png\"], \"price\": 210, \"stock\": 10, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 5, \"specName\": \"颜色\", \"specValue\": \"黑色\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"41\"}, {\"image\": [], \"price\": 150, \"stock\": 5, \"price1\": 10, \"price2\": 20, \"price3\": 30, \"price4\": 40, \"weight\": 10, \"specName\": \"颜色\", \"specValue\": \"白色\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"41\"}]', 1, 82, '2025-10-07 10:59:24', '2025-12-10 22:38:41', 1, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (26, '测试9~14~3', '采纳', '[\"/uploads/images/avatar/2025/09/27/ff8716e564ec4cd9bc27f0c20fd1a678.jpg\", \"/uploads/images/avatar/2025/10/07/6af4c820d787467ba8137d3b2f08953f.jpg\"]', '[\"/uploads/images/avatar/2025/09/29/eab7a907ff9e4024a7891500b8ffd1de.jpg\", \"/uploads/images/avatar/2025/09/29/4ff656267c8242bb9558e2084be82633.jpg\"]', '0', '[{\"id\": 38, \"name\": \"2\"}]', '[]', '1', '2', 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 5.000, '', 1, '[]', '[{\"key\": \"color\", \"title\": \"颜色\", \"children\": [{\"name\": \"黑色\", \"isChecked\": true}, {\"name\": \"白色\", \"isChecked\": true}]}, {\"key\": \"spec\", \"title\": \"规格\", \"children\": [{\"name\": \"41\", \"isChecked\": true}]}]', '[{\"image\": [\"/uploads/images/avatar/2025/09/16/68043efc5360488ea4338084284dd1ee.png\", \"/uploads/images/avatar/2025/09/16/f3d82c2e7fb34c7aa1ad039d20cd18d0.png\"], \"price\": 210, \"stock\": 10, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 5, \"specName\": \"颜色\", \"specValue\": \"黑色\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"41\"}, {\"image\": [], \"price\": 150, \"stock\": 5, \"price1\": 10, \"price2\": 20, \"price3\": 30, \"price4\": 40, \"weight\": 10, \"specName\": \"颜色\", \"specValue\": \"白色\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"41\"}]', 1, 82, '2025-10-07 10:59:25', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, 2);
INSERT INTO `sys_product` VALUES (27, '2', '2', NULL, '[]', '', '[]', '[]', NULL, NULL, 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[]', NULL, 0, 82, '2025-10-07 10:59:53', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (28, '2', '2', NULL, '[]', '', '[]', '[]', NULL, NULL, 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[]', NULL, 0, 82, '2025-10-07 11:02:04', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (29, '2', '2', NULL, '[]', '', '[]', '[]', NULL, NULL, 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[]', NULL, 0, 82, '2025-10-07 11:02:49', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (30, '2', '💰400\nAMIRI 2025SS秋冬新款前后logo印花连帽卫衣。 作为vtg风格的领头品牌，这款卫衣左前方和正后方分别印着极具古着风格的字母logo标识，面料采用高支全棉230克毛绒轻拉毛处理后水洗定型使面料柔软而有立体感。尺码：M-3XL\nM码    胸围112    肩', '[\"/uploads/images/avatar/2025/10/07/ce9e54cdb67742b79b7e0d011c0e6fd5.jpg\", \"/uploads/images/avatar/2025/10/07/c3867b9d45684f6693ab60d145d18a9e.jpg\", \"/uploads/images/avatar/2025/10/07/739d2a6b581545678d220cd04e7958fb.jpg\", \"/uploads/images/avatar/2025/10/07/13b8ae63f5154d9b8bfcfa9e4e298f19.jpg\", \"/uploads/images/avatar/2025/10/07/ac1ef5832c244a93905d3ac0b3447626.jpg\", \"/uploads/images/avatar/2025/10/07/ac549c789f754b48b43b2832c7583aa5.jpg\", \"/uploads/images/avatar/2025/10/07/04c98871bb874f0ba3c6375bbe6dd977.jpg\", \"/uploads/images/avatar/2025/10/07/fcc9a01f12a64ad4aa09d036208824ca.jpg\", \"/uploads/images/avatar/2025/10/07/d48172e1d97948599d7e34da076d3801.jpg\"]', '[]', '', '[{\"id\": 38, \"name\": \"2\"}]', '[{\"id\": 85}]', NULL, 'true', 'a', 0.00, 99.00, 1, '[]', 2.00, 2, '[]', 3.00, 1, '[]', 4.00, 1, '[]', 5.00, 1, '[]', 'fixed', 0.00, 0.00, 1, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[{\"key\": \"color\", \"title\": \"颜色\", \"children\": [{\"name\": \"白色\", \"isChecked\": true}]}, {\"key\": \"spec\", \"title\": \"规格\", \"children\": [{\"name\": \"37\", \"isChecked\": true}]}]', '[{\"image\": [], \"price\": 0, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"白色\", \"subSpecName\": \"规格\", \"subSpecValue\": \"37\"}]', 0, 82, '2025-10-07 11:11:04', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (31, '测试9~14~3', '采纳', '[\"/uploads/images/avatar/2025/09/27/ff8716e564ec4cd9bc27f0c20fd1a678.jpg\"]', '[\"/uploads/images/avatar/2025/09/29/eab7a907ff9e4024a7891500b8ffd1de.jpg\", \"/uploads/images/avatar/2025/09/29/4ff656267c8242bb9558e2084be82633.jpg\"]', '0', '[{\"id\": 38, \"name\": \"2\"}]', '[{\"id\": 84}]', '1', '2', 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 5.000, '', 1, '[]', '[{\"key\": \"color\", \"title\": \"颜色\", \"children\": [{\"name\": \"黑色\", \"isChecked\": true}, {\"name\": \"白色\", \"isChecked\": true}]}, {\"key\": \"spec\", \"title\": \"规格\", \"children\": [{\"name\": \"41\", \"isChecked\": true}]}]', '[{\"image\": [\"/uploads/images/avatar/2025/09/16/68043efc5360488ea4338084284dd1ee.png\", \"/uploads/images/avatar/2025/09/16/f3d82c2e7fb34c7aa1ad039d20cd18d0.png\"], \"price\": 210, \"stock\": 10, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 5, \"specName\": \"颜色\", \"specValue\": \"黑色\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"41\"}, {\"image\": [], \"price\": 150, \"stock\": 5, \"price1\": 10, \"price2\": 20, \"price3\": 30, \"price4\": 40, \"weight\": 10, \"specName\": \"颜色\", \"specValue\": \"白色\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"41\"}]', 1, 82, '2025-10-07 16:45:40', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, 2);
INSERT INTO `sys_product` VALUES (32, '测试9~14~3', '采纳', '[\"/uploads/images/avatar/2025/09/27/ff8716e564ec4cd9bc27f0c20fd1a678.jpg\"]', '[\"/uploads/images/avatar/2025/09/29/eab7a907ff9e4024a7891500b8ffd1de.jpg\", \"/uploads/images/avatar/2025/09/29/4ff656267c8242bb9558e2084be82633.jpg\"]', '0', '[{\"id\": 38, \"name\": \"2\"}]', '[{\"id\": 84}]', '1', '2', 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 5.000, '', 1, '[]', '[{\"key\": \"color\", \"title\": \"颜色\", \"children\": [{\"name\": \"黑色\", \"isChecked\": true}, {\"name\": \"白色\", \"isChecked\": true}]}, {\"key\": \"spec\", \"title\": \"规格\", \"children\": [{\"name\": \"41\", \"isChecked\": true}]}]', '[{\"image\": [\"/uploads/images/avatar/2025/09/16/68043efc5360488ea4338084284dd1ee.png\", \"/uploads/images/avatar/2025/09/16/f3d82c2e7fb34c7aa1ad039d20cd18d0.png\"], \"price\": 210, \"stock\": 10, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 5, \"specName\": \"颜色\", \"specValue\": \"黑色\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"41\"}, {\"image\": [], \"price\": 150, \"stock\": 5, \"price1\": 10, \"price2\": 20, \"price3\": 30, \"price4\": 40, \"weight\": 10, \"specName\": \"颜色\", \"specValue\": \"白色\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"41\"}]', 1, 82, '2025-10-07 16:45:42', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, 2);
INSERT INTO `sys_product` VALUES (33, '测试9~14~3', '采纳', '[\"/uploads/images/avatar/2025/09/27/ff8716e564ec4cd9bc27f0c20fd1a678.jpg\"]', '[\"/uploads/images/avatar/2025/09/29/eab7a907ff9e4024a7891500b8ffd1de.jpg\", \"/uploads/images/avatar/2025/09/29/4ff656267c8242bb9558e2084be82633.jpg\"]', '0', '[{\"id\": 38, \"name\": \"2\"}]', '[{\"id\": 84}]', '1', '2', 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 5.000, '', 1, '[]', '[{\"key\": \"color\", \"title\": \"颜色\", \"children\": [{\"name\": \"黑色\", \"isChecked\": true}, {\"name\": \"白色\", \"isChecked\": true}]}, {\"key\": \"spec\", \"title\": \"规格\", \"children\": [{\"name\": \"41\", \"isChecked\": true}]}]', '[{\"image\": [\"/uploads/images/avatar/2025/09/16/68043efc5360488ea4338084284dd1ee.png\", \"/uploads/images/avatar/2025/09/16/f3d82c2e7fb34c7aa1ad039d20cd18d0.png\"], \"price\": 210, \"stock\": 10, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 5, \"specName\": \"颜色\", \"specValue\": \"黑色\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"41\"}, {\"image\": [], \"price\": 150, \"stock\": 5, \"price1\": 10, \"price2\": 20, \"price3\": 30, \"price4\": 40, \"weight\": 10, \"specName\": \"颜色\", \"specValue\": \"白色\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"41\"}]', 2, 82, '2025-10-07 16:45:43', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, 2);
INSERT INTO `sys_product` VALUES (34, '2', '1', NULL, '[]', '', '[]', '[]', NULL, NULL, 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[]', NULL, 0, 82, '2025-10-07 18:04:40', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (35, '11', '11', '[]', '[]', '0', '[]', '[]', '', '', 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[]', NULL, 0, 82, '2025-10-07 19:49:06', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (36, '2', '2', NULL, '[]', '', '[]', '[]', NULL, NULL, 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[]', NULL, 0, 82, '2025-10-08 20:13:18', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (37, '2', '1', NULL, '[]', '', '[]', '[]', NULL, NULL, 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[]', NULL, 0, 176, '2025-10-09 01:46:14', '2025-12-10 22:38:41', 1, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (38, '123', '123456', '[\"/uploads/images/avatar/2025/10/10/18838f076df24bfcbbe596265b0be776.jpg\", \"/uploads/images/avatar/2025/10/10/77eba3ff75504b73a7d25b9062416e87.jpg\"]', '[\"/uploads/images/avatar/2025/10/10/1c6214135a5a4585b8d5004acb528ef2.jpg\", \"/uploads/images/avatar/2025/10/10/ea7e61e5b5fe41d8abedef3f1e47b977.jpg\"]', '0', '[]', '[]', '123', '1', 'b', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[{\"key\": \"color\", \"title\": \"颜色\", \"children\": [{\"name\": \"黑色\", \"isChecked\": true}]}, {\"key\": \"spec\", \"title\": \"规格\", \"children\": [{\"name\": \"37\", \"isChecked\": true}]}]', '[{\"image\": [], \"price\": 0, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"黑色\", \"subSpecName\": \"规格\", \"subSpecValue\": \"37\"}]', 0, 174, '2025-10-10 22:59:25', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (39, '332', '1258', NULL, '[]', '', '[]', '[]', NULL, NULL, 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[]', NULL, 1, 174, '2025-10-10 23:00:27', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (40, '阿斯顿发给我撒旦发个', '微软亚太微软因为', '[\"/uploads/images/avatar/2025/10/10/578148d14b954c4780e5c352e893d61c.jpg\", \"/uploads/images/avatar/2025/10/10/d550f1f98ec142819c1bf85fffcd2117.jpg\"]', '[]', '', '[]', '[]', NULL, NULL, 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[]', NULL, 0, 174, '2025-10-10 23:11:41', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (41, '斯蒂芬干哈岁的法国', '啊士大夫敢死队风格和', '[\"/uploads/images/avatar/2025/10/10/83306a2726e7443699587cfb3e4959c7.jpg\"]', '[]', '', '[{\"id\": 44, \"name\": \"123\"}]', '[]', NULL, NULL, 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[]', NULL, 1, 174, '2025-10-10 23:13:38', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (42, '测试 顶顶顶', '政府的合格证对符合符合', '[\"/uploads/images/avatar/2025/10/03/0e7e20fd26394c3eaf07fd9c926a175a.jpg\", \"/uploads/images/avatar/2025/10/03/1f161c258e904f0cbd6ac3d76a92a048.jpg\"]', '[\"/uploads/2025/09/22/ac3a2c21c4654605af0dc3b980f35eea.jpg\"]', '', '[{\"id\": 27, \"name\": \"~1\"}, {\"id\": 28, \"name\": \"~2\"}, {\"id\": 32, \"name\": \"1\"}]', '[]', '222222222222222222222', '2222222222222', 'a', 0.00, 99.00, 2, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 22.00, 0.00, 0, 0, 0, 100, NULL, NULL, 1.000, '酷酷酷酷酷酷酷酷酷酷酷酷酷酷酷', 1, '[]', NULL, NULL, 1, 85, '2025-10-11 22:20:54', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (43, '提交了', 'ing叽里呱啦', NULL, '[]', '', '[]', '[]', NULL, NULL, 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[]', NULL, 0, 174, '2025-10-12 19:34:12', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (44, '就加了', '拉布布', '[\"/uploads/images/avatar/2025/10/12/e55abb5dfe984f489d7589a07fdfe8be.jpg\"]', '[]', '', '[]', '[]', NULL, NULL, 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[]', NULL, 0, 174, '2025-10-12 19:35:20', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (45, '测试 顶顶顶', '政府的合格证对符合符合', '[\"/uploads/images/avatar/2025/10/03/0e7e20fd26394c3eaf07fd9c926a175a.jpg\", \"/uploads/images/avatar/2025/10/03/1f161c258e904f0cbd6ac3d76a92a048.jpg\"]', '[\"/uploads/2025/09/22/ac3a2c21c4654605af0dc3b980f35eea.jpg\"]', '', '[{\"id\": 27, \"name\": \"~1\"}, {\"id\": 28, \"name\": \"~2\"}, {\"id\": 32, \"name\": \"1\"}]', '[]', '222222222222222222222', '2222222222222', 'a', 0.00, 99.00, 2, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 22.00, 0.00, 0, 0, 0, 100, NULL, NULL, 1.000, '酷酷酷酷酷酷酷酷酷酷酷酷酷酷酷', 1, '[]', NULL, NULL, 1, 82, '2025-10-12 21:33:18', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, 2);
INSERT INTO `sys_product` VALUES (46, '测试 顶顶顶', '政府的合格证对符合符合', '[\"/uploads/images/avatar/2025/10/03/0e7e20fd26394c3eaf07fd9c926a175a.jpg\", \"/uploads/images/avatar/2025/10/03/1f161c258e904f0cbd6ac3d76a92a048.jpg\"]', '[\"/uploads/2025/09/22/ac3a2c21c4654605af0dc3b980f35eea.jpg\"]', '', '[{\"id\": 27, \"name\": \"~1\"}, {\"id\": 28, \"name\": \"~2\"}, {\"id\": 32, \"name\": \"1\"}]', '[]', '222222222222222222222', '2222222222222', 'a', 0.00, 99.00, 2, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 22.00, 0.00, 0, 0, 0, 100, NULL, NULL, 1.000, '酷酷酷酷酷酷酷酷酷酷酷酷酷酷酷', 1, '[]', NULL, NULL, 1, 82, '2025-10-12 21:33:20', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, 2);
INSERT INTO `sys_product` VALUES (47, '测试 顶顶顶', '政府的合格证对符合符合', '[\"/uploads/images/avatar/2025/10/03/0e7e20fd26394c3eaf07fd9c926a175a.jpg\", \"/uploads/images/avatar/2025/10/03/1f161c258e904f0cbd6ac3d76a92a048.jpg\"]', '[\"/uploads/2025/09/22/ac3a2c21c4654605af0dc3b980f35eea.jpg\"]', '', '[{\"id\": 27, \"name\": \"~1\"}, {\"id\": 28, \"name\": \"~2\"}, {\"id\": 32, \"name\": \"1\"}]', '[]', '222222222222222222222', '2222222222222', 'a', 0.00, 99.00, 2, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 22.00, 0.00, 0, 0, 0, 100, NULL, NULL, 1.000, '酷酷酷酷酷酷酷酷酷酷酷酷酷酷酷', 1, '[]', NULL, NULL, 1, 82, '2025-10-12 21:33:21', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, 2);
INSERT INTO `sys_product` VALUES (48, 'test', 'test', '[\"/uploads/images/avatar/2025/10/15/9096700326584e729b25ff8d5d963904.jpg\"]', '[]', '0', '[]', '[]', NULL, NULL, 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[]', NULL, 0, 193, '2025-10-15 21:03:37', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (49, '测试', '测试', '[\"/uploads/images/avatar/2025/10/15/b8018264ddab469d98838bece50e7a00.jpg\"]', '[]', '0', '[]', '[]', NULL, NULL, 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[]', NULL, 0, 194, '2025-10-15 21:04:08', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (50, '测试 顶顶顶', '政府的合格证对符合符合', '[\"/uploads/images/avatar/2025/10/03/0e7e20fd26394c3eaf07fd9c926a175a.jpg\", \"/uploads/images/avatar/2025/10/03/1f161c258e904f0cbd6ac3d76a92a048.jpg\"]', '[\"/uploads/2025/09/22/ac3a2c21c4654605af0dc3b980f35eea.jpg\"]', '', '[{\"id\": 27, \"name\": \"~1\"}, {\"id\": 28, \"name\": \"~2\"}, {\"id\": 32, \"name\": \"1\"}]', '[]', '222222222222222222222', '2222222222222', 'a', 0.00, 99.00, 2, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 22.00, 0.00, 0, 0, 0, 100, NULL, NULL, 1.000, '酷酷酷酷酷酷酷酷酷酷酷酷酷酷酷', 1, '[]', NULL, NULL, 1, 82, '2025-10-16 17:08:39', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, 2);
INSERT INTO `sys_product` VALUES (51, '测试 顶顶顶', '政府的合格证对符合符合', '[\"/uploads/images/avatar/2025/10/03/0e7e20fd26394c3eaf07fd9c926a175a.jpg\", \"/uploads/images/avatar/2025/10/03/1f161c258e904f0cbd6ac3d76a92a048.jpg\"]', '[\"/uploads/2025/09/22/ac3a2c21c4654605af0dc3b980f35eea.jpg\"]', '', '[{\"id\": 27, \"name\": \"~1\"}, {\"id\": 28, \"name\": \"~2\"}, {\"id\": 32, \"name\": \"1\"}]', '[]', '222222222222222222222', '2222222222222', 'a', 0.00, 99.00, 2, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 22.00, 0.00, 0, 0, 0, 100, NULL, NULL, 1.000, '酷酷酷酷酷酷酷酷酷酷酷酷酷酷酷', 1, '[]', NULL, NULL, 1, 82, '2025-10-16 20:35:18', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, 2);
INSERT INTO `sys_product` VALUES (52, '测试 顶顶顶', '政府的合格证对符合符合', '[\"/uploads/images/avatar/2025/10/03/0e7e20fd26394c3eaf07fd9c926a175a.jpg\", \"/uploads/images/avatar/2025/10/03/1f161c258e904f0cbd6ac3d76a92a048.jpg\"]', '[\"/uploads/2025/09/22/ac3a2c21c4654605af0dc3b980f35eea.jpg\"]', '', '[{\"id\": 27, \"name\": \"~1\"}, {\"id\": 28, \"name\": \"~2\"}, {\"id\": 32, \"name\": \"1\"}]', '[]', '222222222222222222222', '2222222222222', 'a', 0.00, 99.00, 2, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 22.00, 0.00, 0, 0, 0, 100, NULL, NULL, 1.000, '酷酷酷酷酷酷酷酷酷酷酷酷酷酷酷', 1, '[]', NULL, NULL, 1, 82, '2025-10-16 20:35:19', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, 2);
INSERT INTO `sys_product` VALUES (53, '测试 顶顶顶', '政府的合格证对符合符合', '[\"/uploads/images/avatar/2025/10/03/0e7e20fd26394c3eaf07fd9c926a175a.jpg\", \"/uploads/images/avatar/2025/10/03/1f161c258e904f0cbd6ac3d76a92a048.jpg\"]', '[\"/uploads/2025/09/22/ac3a2c21c4654605af0dc3b980f35eea.jpg\"]', '', '[{\"id\": 27, \"name\": \"~1\"}, {\"id\": 28, \"name\": \"~2\"}, {\"id\": 32, \"name\": \"1\"}]', '[]', '222222222222222222222', '2222222222222', 'a', 0.00, 99.00, 2, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 22.00, 0.00, 0, 0, 0, 100, NULL, NULL, 1.000, '酷酷酷酷酷酷酷酷酷酷酷酷酷酷酷', 1, '[]', NULL, NULL, 1, 82, '2025-10-16 20:35:19', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, 2);
INSERT INTO `sys_product` VALUES (54, '测试 顶顶顶', '政府的合格证对符合符合', '[\"/uploads/images/avatar/2025/10/03/0e7e20fd26394c3eaf07fd9c926a175a.jpg\", \"/uploads/images/avatar/2025/10/03/1f161c258e904f0cbd6ac3d76a92a048.jpg\"]', '[\"/uploads/2025/09/22/ac3a2c21c4654605af0dc3b980f35eea.jpg\"]', '', '[{\"id\": 27, \"name\": \"~1\"}, {\"id\": 28, \"name\": \"~2\"}, {\"id\": 32, \"name\": \"1\"}]', '[]', '222222222222222222222', '2222222222222', 'a', 0.00, 99.00, 2, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 22.00, 0.00, 0, 0, 0, 100, NULL, NULL, 1.000, '酷酷酷酷酷酷酷酷酷酷酷酷酷酷酷', 1, '[]', NULL, NULL, 1, 82, '2025-10-16 20:35:19', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, 2);
INSERT INTO `sys_product` VALUES (55, '测试 顶顶顶', '政府的合格证对符合符合', '[\"/uploads/images/avatar/2025/10/03/0e7e20fd26394c3eaf07fd9c926a175a.jpg\", \"/uploads/images/avatar/2025/10/03/1f161c258e904f0cbd6ac3d76a92a048.jpg\"]', '[\"/uploads/2025/09/22/ac3a2c21c4654605af0dc3b980f35eea.jpg\"]', '', '[{\"id\": 27, \"name\": \"~1\"}, {\"id\": 28, \"name\": \"~2\"}, {\"id\": 32, \"name\": \"1\"}]', '[]', '222222222222222222222', '2222222222222', 'a', 0.00, 99.00, 2, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 22.00, 0.00, 0, 0, 0, 100, NULL, NULL, 1.000, '酷酷酷酷酷酷酷酷酷酷酷酷酷酷酷', 1, '[]', NULL, NULL, 1, 82, '2025-10-16 20:38:04', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, 2);
INSERT INTO `sys_product` VALUES (56, '测试 顶顶顶', '政府的合格证对符合符合', '[\"/uploads/images/avatar/2025/10/03/0e7e20fd26394c3eaf07fd9c926a175a.jpg\", \"/uploads/images/avatar/2025/10/03/1f161c258e904f0cbd6ac3d76a92a048.jpg\"]', '[\"/uploads/2025/09/22/ac3a2c21c4654605af0dc3b980f35eea.jpg\"]', '', '[{\"id\": 27, \"name\": \"~1\"}, {\"id\": 28, \"name\": \"~2\"}, {\"id\": 32, \"name\": \"1\"}]', '[]', '222222222222222222222', '2222222222222', 'a', 0.00, 99.00, 2, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 22.00, 0.00, 0, 0, 0, 100, NULL, NULL, 1.000, '酷酷酷酷酷酷酷酷酷酷酷酷酷酷酷', 1, '[]', NULL, NULL, 1, 82, '2025-10-16 20:38:05', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, 2);
INSERT INTO `sys_product` VALUES (57, '测试 顶顶顶', '政府的合格证对符合符合', '[\"/uploads/images/avatar/2025/10/03/0e7e20fd26394c3eaf07fd9c926a175a.jpg\", \"/uploads/images/avatar/2025/10/03/1f161c258e904f0cbd6ac3d76a92a048.jpg\"]', '[\"/uploads/2025/09/22/ac3a2c21c4654605af0dc3b980f35eea.jpg\"]', '', '[{\"id\": 27, \"name\": \"~1\"}, {\"id\": 28, \"name\": \"~2\"}, {\"id\": 32, \"name\": \"1\"}]', '[]', '222222222222222222222', '2222222222222', 'a', 0.00, 99.00, 2, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 22.00, 0.00, 0, 0, 0, 100, NULL, NULL, 1.000, '酷酷酷酷酷酷酷酷酷酷酷酷酷酷酷', 1, '[]', NULL, NULL, 1, 82, '2025-10-16 20:38:05', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, 2);
INSERT INTO `sys_product` VALUES (58, '测试 顶顶顶', '政府的合格证对符合符合', '[\"/uploads/images/avatar/2025/10/03/0e7e20fd26394c3eaf07fd9c926a175a.jpg\", \"/uploads/images/avatar/2025/10/03/1f161c258e904f0cbd6ac3d76a92a048.jpg\"]', '[\"/uploads/2025/09/22/ac3a2c21c4654605af0dc3b980f35eea.jpg\"]', '', '[{\"id\": 27, \"name\": \"~1\"}, {\"id\": 28, \"name\": \"~2\"}, {\"id\": 32, \"name\": \"1\"}]', '[]', '222222222222222222222', '2222222222222', 'a', 0.00, 99.00, 2, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 22.00, 0.00, 0, 0, 0, 100, NULL, NULL, 1.000, '酷酷酷酷酷酷酷酷酷酷酷酷酷酷酷', 1, '[]', NULL, NULL, 1, 82, '2025-10-16 20:38:05', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, 2);
INSERT INTO `sys_product` VALUES (59, '测试 顶顶顶', '政府的合格证对符合符合', '[\"/uploads/images/avatar/2025/10/03/0e7e20fd26394c3eaf07fd9c926a175a.jpg\", \"/uploads/images/avatar/2025/10/03/1f161c258e904f0cbd6ac3d76a92a048.jpg\"]', '[\"/uploads/2025/09/22/ac3a2c21c4654605af0dc3b980f35eea.jpg\"]', '', '[{\"id\": 27, \"name\": \"~1\"}, {\"id\": 28, \"name\": \"~2\"}, {\"id\": 32, \"name\": \"1\"}]', '[]', '222222222222222222222', '2222222222222', 'a', 0.00, 99.00, 2, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 22.00, 0.00, 0, 0, 0, 100, NULL, NULL, 1.000, '酷酷酷酷酷酷酷酷酷酷酷酷酷酷酷', 1, '[]', NULL, NULL, 1, 82, '2025-10-16 20:38:06', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, 2);
INSERT INTO `sys_product` VALUES (60, '测试 顶顶顶', '政府的合格证对符合符合', '[\"/uploads/images/avatar/2025/10/03/0e7e20fd26394c3eaf07fd9c926a175a.jpg\", \"/uploads/images/avatar/2025/10/03/1f161c258e904f0cbd6ac3d76a92a048.jpg\"]', '[\"/uploads/2025/09/22/ac3a2c21c4654605af0dc3b980f35eea.jpg\"]', '', '[{\"id\": 27, \"name\": \"~1\"}, {\"id\": 28, \"name\": \"~2\"}, {\"id\": 32, \"name\": \"1\"}]', '[]', '222222222222222222222', '2222222222222', 'a', 0.00, 99.00, 2, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 22.00, 0.00, 0, 0, 0, 100, NULL, NULL, 1.000, '酷酷酷酷酷酷酷酷酷酷酷酷酷酷酷', 1, '[]', NULL, NULL, 1, 82, '2025-10-16 20:38:06', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, 2);
INSERT INTO `sys_product` VALUES (61, '测试 顶顶顶', '政府的合格证对符合符合', '[\"/uploads/images/avatar/2025/10/03/0e7e20fd26394c3eaf07fd9c926a175a.jpg\", \"/uploads/images/avatar/2025/10/03/1f161c258e904f0cbd6ac3d76a92a048.jpg\"]', '[\"/uploads/2025/09/22/ac3a2c21c4654605af0dc3b980f35eea.jpg\"]', '', '[{\"id\": 27, \"name\": \"~1\"}, {\"id\": 28, \"name\": \"~2\"}, {\"id\": 32, \"name\": \"1\"}]', '[]', '222222222222222222222', '2222222222222', 'a', 0.00, 99.00, 2, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 22.00, 0.00, 0, 0, 0, 100, NULL, NULL, 1.000, '酷酷酷酷酷酷酷酷酷酷酷酷酷酷酷', 1, '[]', NULL, NULL, 1, 82, '2025-10-16 20:38:06', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, 2);
INSERT INTO `sys_product` VALUES (62, '测试 顶顶顶', '政府的合格证对符合符合', '[\"/uploads/images/avatar/2025/10/03/0e7e20fd26394c3eaf07fd9c926a175a.jpg\", \"/uploads/images/avatar/2025/10/03/1f161c258e904f0cbd6ac3d76a92a048.jpg\"]', '[\"/uploads/2025/09/22/ac3a2c21c4654605af0dc3b980f35eea.jpg\"]', '', '[{\"id\": 27, \"name\": \"~1\"}, {\"id\": 28, \"name\": \"~2\"}, {\"id\": 32, \"name\": \"1\"}]', '[]', '222222222222222222222', '2222222222222', 'a', 0.00, 99.00, 2, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 22.00, 0.00, 0, 0, 0, 100, NULL, NULL, 1.000, '酷酷酷酷酷酷酷酷酷酷酷酷酷酷酷', 1, '[]', NULL, NULL, 1, 82, '2025-10-16 20:38:06', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, 2);
INSERT INTO `sys_product` VALUES (63, '测试 顶顶顶', '政府的合格证对符合符合', '[\"/uploads/images/avatar/2025/10/03/0e7e20fd26394c3eaf07fd9c926a175a.jpg\", \"/uploads/images/avatar/2025/10/03/1f161c258e904f0cbd6ac3d76a92a048.jpg\"]', '[\"/uploads/2025/09/22/ac3a2c21c4654605af0dc3b980f35eea.jpg\"]', '', '[{\"id\": 27, \"name\": \"~1\"}, {\"id\": 28, \"name\": \"~2\"}, {\"id\": 32, \"name\": \"1\"}]', '[]', '222222222222222222222', '2222222222222', 'a', 0.00, 99.00, 2, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 22.00, 0.00, 0, 0, 0, 100, NULL, NULL, 1.000, '酷酷酷酷酷酷酷酷酷酷酷酷酷酷酷', 1, '[]', NULL, NULL, 1, 82, '2025-10-16 20:38:06', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, 2);
INSERT INTO `sys_product` VALUES (64, '1', '发布测试视频4346646464  18块钱', NULL, '[]', '', '[]', '[]', NULL, NULL, 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 1, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[]', NULL, 1, 82, '2025-10-16 20:40:40', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (65, '2', 'cssp', NULL, '[]', '', '[]', '[]', NULL, NULL, 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[]', NULL, 0, 176, '2025-10-16 20:44:17', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (66, '1', '123456789', NULL, '[]', '', '[]', '[]', NULL, NULL, 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[]', NULL, 0, 176, '2025-10-16 20:45:16', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (67, '123456', '现在上架商品', NULL, '[]', '', '[]', '[]', NULL, NULL, 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[]', NULL, 0, 176, '2025-10-16 20:50:56', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (68, 'y22', '1', NULL, '[]', '', '[]', '[]', NULL, NULL, 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[]', NULL, 0, 176, '2025-10-16 21:12:41', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (69, 'ttttt', 'test', '[\"/uploads/images/avatar/2025/10/16/01712a342f28410bb7564e724cba239b.png\"]', '[]', '0', '[]', '[]', NULL, NULL, 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[]', NULL, 0, 195, '2025-10-16 21:18:54', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (70, 'ad', 'aa', NULL, '[]', '0', '[]', '[]', NULL, 'true', 'a', 1000.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 1, 1, 1, 100, NULL, NULL, 0.000, '', 1, '[]', '[{\"key\": \"color\", \"title\": \"颜色\", \"children\": [{\"name\": \"黑色\", \"isChecked\": true}]}, {\"key\": \"spec\", \"title\": \"规格\", \"children\": [{\"name\": \"37\", \"isChecked\": true}]}]', '[{\"image\": [], \"price\": 0, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"黑色\", \"subSpecName\": \"规格\", \"subSpecValue\": \"37\"}]', 0, 195, '2025-10-16 22:06:59', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (71, '运动跑鞋', '缓震透气，跑步健身必备', '[\"images/avatar/2025/09/08/946cf5d8703343edb3a485299798ed3c.png\", \"images/avatar/2025/09/08/946cf5d8703343edb3a485299798ed3c.png\", \"images/avatar/2025/09/08/946cf5d8703343edb3a485299798ed3c.png\", \"images/avatar/2025/09/08/946cf5d8703343edb3a485299798ed3c.png\", \"images/avatar/2025/09/08/946cf5d8703343edb3a485299798ed3c.png\"]', '[\"images/avatar/2025/09/08/946cf5d8703343edb3a485299798ed3c.png\"]', NULL, '[{\"id\": 12, \"name\": \"分类1\"}]', '[{\"id\": 2, \"name\": \"供应商A\"}]', NULL, NULL, 'a', 0.00, 99.00, 1, NULL, 0.00, 2, NULL, 0.00, 1, NULL, 0.00, 1, NULL, 0.00, 1, NULL, 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, NULL, 1, NULL, '[{\"key\": \"color\", \"title\": \"颜色\", \"children\": [{\"name\": \"黑\", \"isChecked\": true}, {\"name\": \"蓝\", \"isChecked\": true}]}, {\"key\": \"spec\", \"title\": \"规格\", \"children\": [{\"name\": \"36\", \"isChecked\": true}, {\"name\": \"37\", \"isChecked\": true}]}]', '[{\"image\": [\"/uploads/images/avatar/2025/09/14/d3734da7a2cb44138d369b23544af62a.png\", \"/uploads/images/avatar/2025/09/14/d6a559b816ce491a8a4374848627b8a7.png\"], \"price\": 10, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"黑\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"36\"}, {\"image\": [\"/uploads/images/avatar/2025/09/14/e0a3aa43206049c9b8e5727fcda7923a.png\"], \"price\": 20, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"黑\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"37\"}, {\"image\": [\"/uploads/images/avatar/2025/09/14/6bc13df7d39f443896370b83900f367a.png\"], \"price\": 30, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"蓝\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"36\"}, {\"image\": [\"/uploads/images/avatar/2025/09/14/a365ed8e1d2947d98013e06fc2d08326.png\", \"/uploads/images/avatar/2025/09/14/9d2e22d8d6b7409a8196e6c41af7e8c7.png\"], \"price\": 40, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"蓝\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"37\"}]', 1, 85, '2025-10-16 23:46:37', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (72, '运动跑鞋', '缓震透气，跑步健身必备', '[\"images/avatar/2025/09/08/946cf5d8703343edb3a485299798ed3c.png\", \"images/avatar/2025/09/08/946cf5d8703343edb3a485299798ed3c.png\", \"images/avatar/2025/09/08/946cf5d8703343edb3a485299798ed3c.png\", \"images/avatar/2025/09/08/946cf5d8703343edb3a485299798ed3c.png\", \"images/avatar/2025/09/08/946cf5d8703343edb3a485299798ed3c.png\"]', '[\"images/avatar/2025/09/08/946cf5d8703343edb3a485299798ed3c.png\"]', NULL, '[{\"id\": 12, \"name\": \"分类1\"}]', '[{\"id\": 2, \"name\": \"供应商A\"}]', NULL, NULL, 'a', 0.00, 99.00, 1, NULL, 0.00, 2, NULL, 0.00, 1, NULL, 0.00, 1, NULL, 0.00, 1, NULL, 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, NULL, 1, NULL, '[{\"key\": \"color\", \"title\": \"颜色\", \"children\": [{\"name\": \"黑\", \"isChecked\": true}, {\"name\": \"蓝\", \"isChecked\": true}]}, {\"key\": \"spec\", \"title\": \"规格\", \"children\": [{\"name\": \"36\", \"isChecked\": true}, {\"name\": \"37\", \"isChecked\": true}]}]', '[{\"image\": [\"/uploads/images/avatar/2025/09/14/d3734da7a2cb44138d369b23544af62a.png\", \"/uploads/images/avatar/2025/09/14/d6a559b816ce491a8a4374848627b8a7.png\"], \"price\": 10, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"黑\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"36\"}, {\"image\": [\"/uploads/images/avatar/2025/09/14/e0a3aa43206049c9b8e5727fcda7923a.png\"], \"price\": 20, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"黑\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"37\"}, {\"image\": [\"/uploads/images/avatar/2025/09/14/6bc13df7d39f443896370b83900f367a.png\"], \"price\": 30, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"蓝\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"36\"}, {\"image\": [\"/uploads/images/avatar/2025/09/14/a365ed8e1d2947d98013e06fc2d08326.png\", \"/uploads/images/avatar/2025/09/14/9d2e22d8d6b7409a8196e6c41af7e8c7.png\"], \"price\": 40, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"蓝\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"37\"}]', 1, 85, '2025-10-16 23:46:53', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (73, '演示商品C', '运动水杯，安全材质', '[\"images/avatar/2025/09/08/946cf5d8703343edb3a485299798ed3c.png\"]', '[\"images/avatar/2025/09/08/946cf5d8703343edb3a485299798ed3c.png\"]', 'PUBLIC', '[]', '[]', NULL, NULL, 'a', 0.00, 99.00, 1, NULL, 0.00, 2, NULL, 0.00, 1, NULL, 0.00, 1, NULL, 0.00, 1, NULL, 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, NULL, 1, NULL, '[{\"key\": \"color\", \"title\": \"颜色\", \"children\": [{\"name\": \"黑\", \"isChecked\": true}, {\"name\": \"蓝\", \"isChecked\": true}]}, {\"key\": \"spec\", \"title\": \"规格\", \"children\": [{\"name\": \"36\", \"isChecked\": true}, {\"name\": \"37\", \"isChecked\": true}]}]', '[{\"image\": [\"/uploads/images/avatar/2025/09/14/d3734da7a2cb44138d369b23544af62a.png\", \"/uploads/images/avatar/2025/09/14/d6a559b816ce491a8a4374848627b8a7.png\"], \"price\": 10, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"黑\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"36\"}, {\"image\": [\"/uploads/images/avatar/2025/09/14/e0a3aa43206049c9b8e5727fcda7923a.png\"], \"price\": 20, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"黑\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"37\"}, {\"image\": [\"/uploads/images/avatar/2025/09/14/6bc13df7d39f443896370b83900f367a.png\"], \"price\": 30, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"蓝\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"36\"}, {\"image\": [\"/uploads/images/avatar/2025/09/14/a365ed8e1d2947d98013e06fc2d08326.png\", \"/uploads/images/avatar/2025/09/14/9d2e22d8d6b7409a8196e6c41af7e8c7.png\"], \"price\": 40, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"蓝\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"37\"}]', 1, 85, '2025-10-16 23:47:30', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (74, '测试 顶顶顶', '政府的合格证对符合符合', '[\"/uploads/images/avatar/2025/09/28/824e6b6434714d3bbbccc960eabd1b33.jpg\", \"/uploads/images/avatar/2025/09/28/46a2a077e5d54a8da395212bfc5aa74e.jpg\"]', '[\"/uploads/2025/09/22/ac3a2c21c4654605af0dc3b980f35eea.jpg\"]', '', '[{\"id\": 27, \"name\": \"~1\"}, {\"id\": 28, \"name\": \"~2\"}, {\"id\": 32, \"name\": \"1\"}]', '[]', '222222222222222222222', '2222222222222', 'a', 0.00, 99.00, 2, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 22.00, 0.00, 0, 0, 0, 100, NULL, NULL, 1.000, '酷酷酷酷酷酷酷酷酷酷酷酷酷酷酷', 1, '[]', NULL, NULL, 1, 85, '2025-10-17 19:50:51', '2025-12-10 22:38:41', 1, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (75, '照片', '这是测试照片', '[\"/uploads/images/avatar/2025/10/17/a0ee9d0ea3214f0ba8507f454e4b123e.jpg\"]', '[]', '0', '[]', '[]', NULL, NULL, 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[]', NULL, 0, 193, '2025-10-17 23:51:30', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (79, '测试', '测试', '[\"/uploads/2025/10/18/d5803524c5ba4de4b8169b84f6cb906e.png\"]', '[]', '0', '[]', '[]', NULL, NULL, 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[]', NULL, 0, 85, '2025-10-18 11:14:30', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (80, '测试', '测试', '[\"/uploads/images/avatar/2025/10/18/5079e1932bc0489d885806411eb92dee.png\"]', '[]', '0', '[]', '[]', NULL, NULL, 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[]', NULL, 0, 85, '2025-10-18 14:14:29', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (81, '皮肤-吴', '条形码：11111，货号：222，商品名称：皮肤-网址', '[\"/uploads/images/avatar/2025/10/18/f2e3ce5441a5448b8da83545b6fd9efa.png\"]', '[\"/uploads/images/avatar/2025/10/18/807bbc9251b949508950f30e6ee204be.png\"]', '0', '[{\"id\": 55}]', '[{\"id\": 84}]', '11', '2222', 'b', 0.00, 99.00, 1, '[]', 10.00, 2, '[]', 20.00, 1, '[]', 5.00, 1, '[]', 6.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '备战吴', 1, '[]', '[{\"key\": \"color\", \"title\": \"颜色\", \"children\": [{\"name\": \"黑色\", \"isChecked\": true}, {\"name\": \"紫色\", \"isChecked\": true}]}, {\"key\": \"spec\", \"title\": \"规格\", \"children\": [{\"name\": \"36\", \"isChecked\": true}]}]', '[{\"image\": [], \"price\": 0, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"黑色\", \"subSpecName\": \"规格\", \"subSpecValue\": \"36\"}, {\"image\": [], \"price\": 0, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"紫色\", \"subSpecName\": \"规格\", \"subSpecValue\": \"36\"}]', 1, 85, '2025-10-18 14:55:30', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (82, '333', '制作住', '[]', '[]', '0', '[{\"id\": 55}]', '[{\"id\": 84}]', '111', '222', 'b', 0.00, 99.00, 1, '[]', 20.00, 2, '[]', 30.00, 1, '[]', 40.00, 1, '[]', 50.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '80', 1, '[]', '[{\"key\": \"color\", \"title\": \"颜色\", \"children\": [{\"name\": \"黑色\", \"isChecked\": true}]}, {\"key\": \"spec\", \"title\": \"规格\", \"children\": [{\"name\": \"36\", \"isChecked\": true}]}]', '[{\"image\": [], \"price\": 0, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"黑色\", \"subSpecName\": \"规格\", \"subSpecValue\": \"36\"}]', 1, 85, '2025-10-18 15:30:46', '2025-12-10 22:38:41', 1, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (83, '猫', '猫', '[\"/uploads/images/avatar/2025/10/18/3aabb89372d3481facb2f3af69474649.jpg\", \"/uploads/images/avatar/2025/10/18/ece6c1b805d04f58b12b493bd2a2fd86.jpg\"]', '[]', '0', '[]', '[]', '', '', 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[]', NULL, 1, 85, '2025-10-18 15:33:26', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (84, '猫猫', '猫猫', '[\"/uploads/images/avatar/2025/10/18/37f98ca06c674eb7bfd7b3f65f0c5a07.jpg\"]', '[]', '0', '[]', '[]', NULL, NULL, 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[]', NULL, 1, 85, '2025-10-18 15:34:26', '2025-12-15 18:14:45', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (85, '猫t', '猫猫', '[\"/uploads/images/avatar/2025/10/18/f741f287b270489ab6dad0302ace7732.jpg\"]', '[]', '0', '[]', '[]', NULL, NULL, 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[]', NULL, 2, 85, '2025-10-18 15:37:00', '2025-12-15 18:14:34', 1, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (86, '猫猫毛', '猫猫毛', '[\"/uploads/images/avatar/2025/10/18/49cffd3c6cdb4aff8f59292fc830da10.jpg\"]', '[]', '1', '[{\"id\": 48, \"categoryName\": \"哈哈哈哈个\"}]', '[]', '', '', 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[]', NULL, 1, 85, '2025-10-18 15:42:21', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (87, 'v的撒就是v的环境', 'v的撒就是v的环境', '[\"/uploads/images/avatar/2025/10/18/47baf3df51494f4e8b4e4ceeb094504a.jpg\"]', '[]', '0', '[]', '[]', '', '', 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[]', NULL, 1, 85, '2025-10-18 15:44:32', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (88, '王商品1cs', '王商品1', '[\"/uploads/images/avatar/2025/10/21/03ed3f3817b7431e83b64b4e1e34dfe5.png\"]', '[\"/uploads/images/avatar/2025/10/21/f95129222efe4ac09cf80904759f6e71.png\"]', '0', '[]', '[]', '1111', '2222', 'b', 0.00, 99.00, 1, '[]', 40.00, 2, '[]', 50.00, 1, '[]', 60.00, 1, '[]', 70.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 8.000, '备注', 1, '[]', '[{\"key\": \"color\", \"title\": \"颜色\", \"children\": [{\"name\": \"黑色\", \"isChecked\": true}]}, {\"key\": \"spec\", \"title\": \"规格\", \"children\": [{\"name\": \"36\", \"isChecked\": true}]}]', '[{\"image\": [], \"price\": 1, \"stock\": 7, \"price1\": 2, \"price2\": 4, \"price3\": 5, \"price4\": 6, \"weight\": 8, \"specName\": \"颜色\", \"specValue\": \"黑色\", \"subSpecName\": \"规格\", \"subSpecValue\": \"36\"}]', 1, 212, '2025-10-18 18:02:53', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (89, '王商品1', '王商品1', NULL, '[\"/uploads/images/avatar/2025/10/18/ffd3d5e2a795465caee15163ae54992b.jpg\"]', '0', '[]', '[]', '1111', '2222', 'b', 0.00, 99.00, 1, '[]', 40.00, 2, '[]', 50.00, 1, '[]', 60.00, 1, '[]', 70.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '备注', 1, '[]', '[{\"key\": \"color\", \"title\": \"颜色\", \"children\": [{\"name\": \"黑色\", \"isChecked\": true}]}, {\"key\": \"spec\", \"title\": \"规格\", \"children\": [{\"name\": \"36\", \"isChecked\": true}]}]', '[{\"image\": [], \"price\": 0, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"黑色\", \"subSpecName\": \"规格\", \"subSpecValue\": \"36\"}]', 1, 85, '2025-10-18 23:16:52', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (90, '王商品1', '王商品1', NULL, '[\"/uploads/images/avatar/2025/10/18/ffd3d5e2a795465caee15163ae54992b.jpg\"]', '0', '[]', '[]', '1111', '2222', 'b', 0.00, 99.00, 1, '[]', 40.00, 2, '[]', 50.00, 1, '[]', 60.00, 1, '[]', 70.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '备注', 1, '[]', '[{\"key\": \"color\", \"title\": \"颜色\", \"children\": [{\"name\": \"黑色\", \"isChecked\": true}]}, {\"key\": \"spec\", \"title\": \"规格\", \"children\": [{\"name\": \"36\", \"isChecked\": true}]}]', '[{\"image\": [], \"price\": 0, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"黑色\", \"subSpecName\": \"规格\", \"subSpecValue\": \"36\"}]', 1, 85, '2025-10-18 23:16:55', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (91, '王商品12', '王商品12', '[\"/uploads/images/avatar/2025/10/22/2722db36b44d4a7b9f9835ff0ec27342.png\"]', '[\"/uploads/images/avatar/2025/10/22/4f442be9389a4befa9d04b03abf83a78.png\"]', '0', '[]', '[]', '1111', '2222', 'b', 0.00, 99.00, 1, '[]', 40.00, 2, '[]', 50.00, 1, '[]', 60.00, 1, '[]', 70.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 9.000, '备注', 1, '[]', '[{\"key\": \"color\", \"title\": \"颜色\", \"children\": [{\"name\": \"黑色\", \"isChecked\": true}]}, {\"key\": \"spec\", \"title\": \"规格\", \"children\": [{\"name\": \"36\", \"isChecked\": true}]}]', '[{\"image\": [], \"price\": 20, \"stock\": 100, \"price1\": 10, \"price2\": 9, \"price3\": 8, \"price4\": 7, \"weight\": 9, \"specName\": \"颜色\", \"specValue\": \"黑色\", \"subSpecName\": \"规格\", \"subSpecValue\": \"36\"}]', 1, 85, '2025-10-18 23:17:02', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (97, '哈哈哈哈', '制作住', '[]', '[]', '0', '[]', '[]', '11', '22', 'a', 0.00, 99.00, 3, '[\"标签1-外部\"]', 20.00, 2, '[]', 30.00, 1, '[]', 40.00, 1, '[]', 50.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 70.000, '', 1, '[]', '[{\"key\": \"color\", \"title\": \"颜色\", \"children\": [{\"name\": \"黑色\", \"isChecked\": true}]}, {\"key\": \"spec\", \"title\": \"规格\", \"children\": [{\"name\": \"36\", \"isChecked\": true}]}]', '[{\"image\": [], \"price\": 10, \"stock\": 60, \"price1\": 20, \"price2\": 30, \"price3\": 40, \"price4\": 50, \"weight\": 70, \"specName\": \"颜色\", \"specValue\": \"黑色\", \"subSpecName\": \"规格\", \"subSpecValue\": \"36\"}]', 1, 85, '2025-10-19 18:50:45', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (98, '哈哈哈哈', '制作住', '[]', '[]', '0', '[]', '[]', '11', '22', 'a', 0.00, 99.00, 3, '[\"标签1-外部\"]', 20.00, 2, '[]', 30.00, 1, '[]', 40.00, 1, '[]', 50.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 70.000, '', 1, '[]', '[{\"key\": \"color\", \"title\": \"颜色\", \"children\": [{\"name\": \"黑色\", \"isChecked\": true}]}, {\"key\": \"spec\", \"title\": \"规格\", \"children\": [{\"name\": \"36\", \"isChecked\": true}]}]', '[{\"image\": [], \"price\": 10, \"stock\": 60, \"price1\": 20, \"price2\": 30, \"price3\": 40, \"price4\": 50, \"weight\": 70, \"specName\": \"颜色\", \"specValue\": \"黑色\", \"subSpecName\": \"规格\", \"subSpecValue\": \"36\"}]', 1, 85, '2025-10-20 22:38:42', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (99, '猫儿猫儿', '猫咪', '[\"/uploads/images/avatar/2025/10/22/43dcc93a9d924eb09e7c2dd170908836.jpg\"]', '[]', '0', '[]', '[]', '', '', 'a', 0.00, 99.00, 1, '[]', 5.00, 2, '[]', 5.00, 1, '[]', 5.00, 1, '[]', 3.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[]', NULL, 1, 85, '2025-10-22 21:51:38', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (100, '猫', '帽儿破', '[\"/uploads/images/avatar/2025/10/22/199f0df1972b43f0995c8e5c2e5938fc.jpg\"]', '[]', '0', '[]', '[]', NULL, NULL, 'a', 0.00, 99.00, 1, '[]', 30.00, 2, '[]', 30.00, 1, '[]', 30.00, 1, '[]', 30.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 5.000, '', 1, '[]', '[]', NULL, 1, 85, '2025-10-22 22:00:51', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (101, '哈哈哈哈', '制作住', '[\"/uploads/images/avatar/2025/10/26/98509dbf02bb46528156571d13bde0f6.jpg\"]', '[]', '0', '[]', '[]', '11', '22', 'a', 0.00, 99.00, 3, '[\"标签1-外部\"]', 20.00, 2, '[]', 30.00, 1, '[]', 40.00, 1, '[]', 50.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 70.000, '', 1, '[]', '[{\"key\": \"color\", \"title\": \"颜色\", \"children\": [{\"name\": \"黑色\", \"isChecked\": true}]}, {\"key\": \"spec\", \"title\": \"规格\", \"children\": [{\"name\": \"36\", \"isChecked\": true}]}]', '[{\"image\": [], \"price\": 10, \"stock\": 60, \"price1\": 20, \"price2\": 30, \"price3\": 40, \"price4\": 50, \"weight\": 70, \"specName\": \"颜色\", \"specValue\": \"黑色\", \"subSpecName\": \"规格\", \"subSpecValue\": \"36\"}]', 1, 213, '2025-10-24 15:55:38', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (102, '1', '供💰480羽绒服\nMLB 刺绣小logo图案宽松拉链长袖几何图案灰黑拼色立领 男女同款 \n\n品牌文化：MLB是韩国F&F旗下街头生活运动品牌 拥有26年经典传统，是街头文化和国际生活方式的领导者。MLB品牌以浓郁的棒球文化为背景，以美国街头时尚文化为元素，成为潮流运动领域的领导', NULL, '[]', '0', '[]', '[]', '', '', 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[]', NULL, 0, 82, '2025-10-24 18:25:01', '2025-12-10 22:38:41', 1, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (103, '11', '11111', '[\"/uploads/images/avatar/2025/10/24/7846fb093c924cdc9908092d57868c36.jpg\", \"/uploads/images/avatar/2025/10/24/ed68403d393e43f4b2d68e7ef3a7cf33.jpg\", \"/uploads/images/avatar/2025/10/24/851385d6336d4c5b972269b5007b1238.jpg\"]', '[]', '0', '[]', '[]', '', '', 'a', 0.00, 99.00, 1, '[]', 2.00, 2, '[]', 3.00, 1, '[]', 4.00, 1, '[]', 5.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[]', NULL, 2, 82, '2025-10-24 18:51:02', '2025-12-10 22:38:41', 1, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (104, '你好', '宝贝', '[\"/uploads/images/avatar/2025/10/24/27a90c7eee9740e3831384e4530efedb.jpg\"]', '[\"/uploads/images/avatar/2025/10/24/41a60004ccd1409fbe9c3422174550d1.jpg\", \"/uploads/images/avatar/2025/10/24/30fe4b447a4646c3adcf90cdcc58a7ea.jpg\"]', '0', '[{\"id\": 55}]', '[{\"id\": 84}]', '123', '456', 'a', 10.00, 99.00, 1, '[]', 160.00, 2, '[]', 120.00, 1, '[]', 100.00, 1, '[]', 170.00, 1, '[]', 'fixed', 0.00, 0.00, 1, 1, 1, 100, NULL, NULL, 0.000, '耐克', 1, '[]', '[{\"key\": \"color\", \"title\": \"颜色\", \"children\": [{\"name\": \"黑色\", \"isChecked\": true}]}, {\"key\": \"spec\", \"title\": \"规格\", \"children\": [{\"name\": \"36\", \"isChecked\": true}]}]', '[{\"image\": [\"/uploads/images/avatar/2025/10/24/78d27ee7265c450ab0bed936f140a359.jpg\"], \"price\": 0, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"黑色\", \"subSpecName\": \"规格\", \"subSpecValue\": \"36\"}]', 0, 85, '2025-10-24 22:20:52', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (105, '1111', '1111', '[]', '[]', '0', '[]', '[]', '', '', 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[]', NULL, 0, 85, '2025-10-24 23:47:49', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (106, '111', '111', '[]', '[]', '0', '[]', '[]', '', '', 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[]', NULL, 0, 85, '2025-10-24 23:52:28', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (109, '1111', '111', '[\"https://cs-file-1314610277.cos.ap-nanjing.myqcloud.com/images/product/8c1265a695fb4bcaa6c70f4fd66a5ea1.jpg\"]', '[\"https://cs-file-1314610277.cos.ap-nanjing.myqcloud.com/images/product/detail/22c3dc309d8547efa51ca14a22c84a72.jpg\"]', '0', '[]', '[]', '', '', 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[]', NULL, 0, 85, '2025-10-25 00:24:23', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (110, '2', '2', NULL, '[]', '0', '[]', '[]', '', '', 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[]', NULL, 2, 82, '2025-10-25 03:05:04', '2025-12-10 22:38:41', 1, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (111, '1', '1', NULL, '[]', '0', '[]', '[]', '', '', 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[]', NULL, 2, 82, '2025-10-25 21:05:23', '2025-12-10 22:38:41', 1, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (112, '1', '1', '[]', '[]', '1', '[]', '[]', '', '', 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[]', NULL, 2, 82, '2025-10-25 21:05:25', '2025-12-10 22:38:41', 1, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (113, '测试', '测试', '[\"/uploads/images/avatar/2025/10/26/1a430f4b4879467588497dfd2c6c6548.png\", \"/uploads/images/avatar/2025/10/26/6a7b8c0a00874046a57dd7d09833da20.png\", \"/uploads/images/avatar/2025/10/26/caa4e1eed60b4a7b8fe6afb2ef0d415c.png\", \"/uploads/images/avatar/2025/10/26/ef971dc3525744ae82c41be6d0b21ed2.png\", \"/uploads/images/avatar/2025/10/26/05163ed3f374478cbf3a648044dafb55.png\"]', '[]', '', '[]', '[]', NULL, NULL, 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[]', NULL, 0, 213, '2025-10-26 15:14:27', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (114, '王商品1cs', '王商品1', '[\"/uploads/images/avatar/2025/10/21/03ed3f3817b7431e83b64b4e1e34dfe5.png\"]', '[\"/uploads/images/avatar/2025/10/21/f95129222efe4ac09cf80904759f6e71.png\"]', '0', '[]', '[]', '1111', '2222', 'b', 0.00, 99.00, 1, '[]', 40.00, 2, '[]', 50.00, 1, '[]', 60.00, 1, '[]', 70.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 8.000, '备注', 1, '[]', '[{\"key\": \"color\", \"title\": \"颜色\", \"children\": [{\"name\": \"黑色\", \"isChecked\": true}]}, {\"key\": \"spec\", \"title\": \"规格\", \"children\": [{\"name\": \"36\", \"isChecked\": true}]}]', '[{\"image\": [], \"price\": 1, \"stock\": 7, \"price1\": 2, \"price2\": 4, \"price3\": 5, \"price4\": 6, \"weight\": 8, \"specName\": \"颜色\", \"specValue\": \"黑色\", \"subSpecName\": \"规格\", \"subSpecValue\": \"36\"}]', 1, 213, '2025-10-26 15:43:30', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (115, '测试', '核心搭载「云核」科技中底，采用超临界物理发泡技术。能量回馈率高达85%，每一次落地，都能感受到仿佛踩在云端的柔软与下一秒就被温柔推起的弹力。实验室数据表明，它能有效减少30%的膝关节冲击力。', '[\"/uploads/images/avatar/2025/10/27/50a0fb1f5c1447a1a1fd16123d705ba9.png\"]', '[\"/uploads/images/avatar/2025/10/27/33723e377183428f8859bd5cbe4c85e8.png\"]', '0', '[{\"id\": 46}, {\"id\": 47}]', '[{\"id\": 212}]', '122', '123', 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[{\"key\": \"color\", \"title\": \"颜色\", \"children\": [{\"name\": \"黑色\", \"isChecked\": true}, {\"name\": \"白色\", \"isChecked\": true}]}, {\"key\": \"spec\", \"title\": \"规格\", \"children\": [{\"name\": \"36\", \"isChecked\": true}, {\"name\": \"37\", \"isChecked\": true}]}]', '[{\"image\": [], \"price\": 0, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"黑色\", \"subSpecName\": \"规格\", \"subSpecValue\": \"36\"}, {\"image\": [], \"price\": 0, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"黑色\", \"subSpecName\": \"规格\", \"subSpecValue\": \"37\"}, {\"image\": [], \"price\": 0, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"白色\", \"subSpecName\": \"规格\", \"subSpecValue\": \"36\"}, {\"image\": [], \"price\": 0, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"白色\", \"subSpecName\": \"规格\", \"subSpecValue\": \"37\"}]', 1, 85, '2025-10-27 17:32:28', '2025-12-13 22:41:41', 0, DEFAULT, DEFAULT, 0, 2);
INSERT INTO `sys_product` VALUES (116, '测试333333', '核心搭载「云核」科技中底，采用超临界物理发泡技术。能量回馈率高达85%，每一次落地，都能感受到仿佛踩在云端的柔软与下一秒就被温柔推起的弹力。实验室数据表明，它能有效减少30%的膝关节冲击力。', '[\"/uploads/images/avatar/2025/10/27/50a0fb1f5c1447a1a1fd16123d705ba9.png\"]', '[\"/uploads/images/avatar/2025/10/27/33723e377183428f8859bd5cbe4c85e8.png\"]', '0', '[]', '[]', '122', '123', 'a', 5.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 0, NULL, NULL, 0.000, '', 1, '[]', '[{\"key\": \"color\", \"title\": \"颜色\", \"children\": [{\"name\": \"黑色\", \"isChecked\": true}, {\"name\": \"白色\", \"isChecked\": true}]}, {\"key\": \"spec\", \"title\": \"规格\", \"children\": [{\"name\": \"36\", \"isChecked\": true}, {\"name\": \"37\", \"isChecked\": true}]}]', '[{\"image\": [], \"price\": 0, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specValue\": \"白色\", \"subSpecValue\": \"36\"}, {\"image\": [], \"price\": 0, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specValue\": \"白色\", \"subSpecValue\": \"37\"}, {\"image\": [], \"price\": 0, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specValue\": \"黑色\", \"subSpecValue\": \"36\"}, {\"image\": [], \"price\": 0, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specValue\": \"黑色\", \"subSpecValue\": \"37\"}]', 1, 85, '2025-10-27 18:01:09', '2025-12-15 18:17:58', 0, DEFAULT, DEFAULT, 1, 2);
INSERT INTO `sys_product` VALUES (117, '王商品1', '王商品1', NULL, '[\"/uploads/images/avatar/2025/10/18/ffd3d5e2a795465caee15163ae54992b.jpg\"]', '0', '[]', '[]', '1111', '2222', 'b', 0.00, 99.00, 1, '[]', 40.00, 2, '[]', 50.00, 1, '[]', 60.00, 1, '[]', 70.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '备注', 1, '[]', '[{\"key\": \"color\", \"title\": \"颜色\", \"children\": [{\"name\": \"黑色\", \"isChecked\": true}]}, {\"key\": \"spec\", \"title\": \"规格\", \"children\": [{\"name\": \"36\", \"isChecked\": true}]}]', '[{\"image\": [], \"price\": 0, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"黑色\", \"subSpecName\": \"规格\", \"subSpecValue\": \"36\"}]', 1, 216, '2025-10-28 23:11:18', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (118, '王商品1', '王商品1', NULL, '[\"/uploads/images/avatar/2025/10/18/ffd3d5e2a795465caee15163ae54992b.jpg\"]', '0', '[]', '[]', '1111', '2222', 'b', 0.00, 99.00, 1, '[]', 40.00, 2, '[]', 50.00, 1, '[]', 60.00, 1, '[]', 70.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '备注', 1, '[]', '[{\"key\": \"color\", \"title\": \"颜色\", \"children\": [{\"name\": \"黑色\", \"isChecked\": true}]}, {\"key\": \"spec\", \"title\": \"规格\", \"children\": [{\"name\": \"36\", \"isChecked\": true}]}]', '[{\"image\": [], \"price\": 0, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"黑色\", \"subSpecName\": \"规格\", \"subSpecValue\": \"36\"}]', 1, 216, '2025-10-28 23:11:21', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (119, '王商品1', '王商品1', NULL, '[\"/uploads/images/avatar/2025/10/18/ffd3d5e2a795465caee15163ae54992b.jpg\"]', '0', '[]', '[]', '1111', '2222', 'b', 0.00, 99.00, 1, '[]', 40.00, 2, '[]', 50.00, 1, '[]', 60.00, 1, '[]', 70.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '备注', 1, '[]', '[{\"key\": \"color\", \"title\": \"颜色\", \"children\": [{\"name\": \"黑色\", \"isChecked\": true}]}, {\"key\": \"spec\", \"title\": \"规格\", \"children\": [{\"name\": \"36\", \"isChecked\": true}]}]', '[{\"image\": [], \"price\": 0, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"黑色\", \"subSpecName\": \"规格\", \"subSpecValue\": \"36\"}]', 1, 216, '2025-10-28 23:11:22', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (120, '1', '1', '[]', '[]', '0', '[]', '[{\"id\": 216}]', '', '', 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[{\"key\": \"color\", \"title\": \"颜色\", \"children\": [{\"name\": \"黑色\", \"isChecked\": true}]}, {\"key\": \"spec\", \"title\": \"规格\", \"children\": [{\"name\": \"36\", \"isChecked\": true}]}]', '[{\"image\": [], \"price\": 0, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"黑色\", \"subSpecName\": \"规格\", \"subSpecValue\": \"36\"}]', 1, 82, '2025-10-29 00:20:04', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (121, '王商品1', '王商品1', NULL, '[\"/uploads/images/avatar/2025/10/18/ffd3d5e2a795465caee15163ae54992b.jpg\"]', '0', '[]', '[]', '1111', '2222', 'b', 0.00, 99.00, 1, '[]', 40.00, 2, '[]', 50.00, 1, '[]', 60.00, 1, '[]', 70.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '备注', 1, '[]', '[{\"key\": \"color\", \"title\": \"颜色\", \"children\": [{\"name\": \"黑色\", \"isChecked\": true}]}, {\"key\": \"spec\", \"title\": \"规格\", \"children\": [{\"name\": \"36\", \"isChecked\": true}]}]', '[{\"image\": [], \"price\": 0, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"黑色\", \"subSpecName\": \"规格\", \"subSpecValue\": \"36\"}]', 2, 82, '2025-10-29 10:59:14', '2025-12-10 22:38:41', 1, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (122, '2', '1', '[]', '[]', '0', '[]', '[]', '', '', 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[]', NULL, 0, 82, '2025-10-30 03:00:03', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (123, '1', '🈴💰308\n【公司级】萨洛蒙（Salomon）男女款 城市轻户外防水透气舒适耐磨休闲穿搭运动鞋 透气潮流穿搭日常休闲老爹鞋 XT-6 EXPANSE 香草色 萨洛蒙的户外休闲运动鞋以舒适性著称。鞋垫采用高回弹材料，能够有效缓解足部压力，长时间穿着也不会感到疲劳。鞋面设计贴', '[\"/uploads/images/avatar/2025/10/30/7bb1cad772a84826ae31889fdb315ba4.jpg\", \"/uploads/images/avatar/2025/10/30/abe3aa36840a4f8bb661795c72715241.jpg\", \"/uploads/images/avatar/2025/10/30/454083bc9d80422892ce7558c638dbe2.jpg\", \"/uploads/images/avatar/2025/10/30/c125649ce485462ebd8b7da535bdbb8c.jpg\", \"/uploads/images/avatar/2025/10/30/e3134e211cbc49e1abe8a5b1f168e2dd.jpg\", \"/uploads/images/avatar/2025/10/30/b2e893c6e5de437484a3a5093b0dea40.jpg\"]', '[\"/uploads/images/avatar/2025/10/30/fb75813581f348afbdcde5c82c18aaa8.jpg\", \"/uploads/images/avatar/2025/10/30/ea167eaea0ad4ccbbb76617dfb2b91ca.jpg\"]', '0', '[]', '[]', '35', '40', 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 0, 0, 100, NULL, NULL, 20.000, '123', 1, '[]', '[]', NULL, 0, 82, '2025-10-30 04:03:53', '2025-12-10 22:38:41', 1, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (124, '2', '2', NULL, '[]', '0', '[]', '[]', '', '', 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[]', NULL, 0, 82, '2025-10-31 03:33:47', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (125, '1', '1', '[]', '[]', '0', '[]', '[{\"id\": 216}]', '', '', 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[{\"key\": \"color\", \"title\": \"颜色\", \"children\": [{\"name\": \"黑色\", \"isChecked\": true}]}, {\"key\": \"spec\", \"title\": \"规格\", \"children\": [{\"name\": \"36\", \"isChecked\": true}]}]', '[{\"image\": [], \"price\": 0, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"黑色\", \"subSpecName\": \"规格\", \"subSpecValue\": \"36\"}]', 1, 82, '2025-10-31 04:18:52', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (126, '1', '1', '[]', '[]', '0', '[]', '[{\"id\": 216}]', '', '', 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[{\"key\": \"color\", \"title\": \"颜色\", \"children\": [{\"name\": \"黑色\", \"isChecked\": true}]}, {\"key\": \"spec\", \"title\": \"规格\", \"children\": [{\"name\": \"36\", \"isChecked\": true}]}]', '[{\"image\": [], \"price\": 0, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"黑色\", \"subSpecName\": \"规格\", \"subSpecValue\": \"36\"}]', 1, 82, '2025-10-31 04:18:54', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (127, '太阳', '太阳', '[\"/uploads/images/avatar/2025/10/31/3a8054b3f19c470fb74319794c1de087.jpg\"]', '[]', '0', '[{\"id\": 38}]', '[]', '', '', 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[]', NULL, 0, 82, '2025-10-31 05:00:16', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (128, '1', '1', '[]', '[]', '0', '[]', '[{\"id\": 216}]', '', '', 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[{\"key\": \"color\", \"title\": \"颜色\", \"children\": [{\"name\": \"黑色\", \"isChecked\": true}]}, {\"key\": \"spec\", \"title\": \"规格\", \"children\": [{\"name\": \"36\", \"isChecked\": true}]}]', '[{\"image\": [], \"price\": 0, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"黑色\", \"subSpecName\": \"规格\", \"subSpecValue\": \"36\"}]', 1, 228, '2025-11-03 20:18:03', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (129, '1', '1', '[]', '[]', '0', '[]', '[{\"id\": 216}]', '', '', 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[{\"key\": \"color\", \"title\": \"颜色\", \"children\": [{\"name\": \"黑色\", \"isChecked\": true}]}, {\"key\": \"spec\", \"title\": \"规格\", \"children\": [{\"name\": \"36\", \"isChecked\": true}]}]', '[{\"image\": [], \"price\": 0, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"黑色\", \"subSpecName\": \"规格\", \"subSpecValue\": \"36\"}]', 1, 230, '2025-11-03 21:48:23', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (130, '测试商品', '测试商品', '[\"/uploads/images/avatar/2025/11/04/bb89900ec5354574a0f4ae3dcb90268e.jpg\"]', '[]', '0', '[]', '[{\"id\": 216}]', '', '', 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 1, 0, 1, 100, NULL, NULL, 0.000, '100', 1, '[]', '[{\"key\": \"color\", \"title\": \"颜色\", \"children\": [{\"name\": \"黑色\", \"isChecked\": true}, {\"name\": \"白色\", \"isChecked\": true}]}, {\"key\": \"spec\", \"title\": \"规格\", \"children\": [{\"name\": \"36\", \"isChecked\": true}, {\"name\": \"37\", \"isChecked\": true}]}]', '[{\"image\": [], \"price\": 0, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"黑色\", \"subSpecName\": \"规格\", \"subSpecValue\": \"36\"}, {\"image\": [], \"price\": 0, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"黑色\", \"subSpecName\": \"规格\", \"subSpecValue\": \"37\"}, {\"image\": [], \"price\": 0, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"白色\", \"subSpecName\": \"规格\", \"subSpecValue\": \"36\"}, {\"image\": [], \"price\": 0, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"白色\", \"subSpecName\": \"规格\", \"subSpecValue\": \"37\"}]', 1, 235, '2025-11-04 21:36:02', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (131, '测试商品', '测试测试阿斯蒂芬', '[]', '[]', '0', '[]', '[]', '', '', 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[]', NULL, 1, 236, '2025-11-05 21:41:30', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (132, '测试', '测试', '[\"/uploads/images/avatar/2025/11/05/98d0bfc0910c42579ac2bf1a9900ba31.jpg\"]', '[]', '0', '[]', '[]', '', '', 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[]', NULL, 0, 93, '2025-11-05 22:43:12', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (133, '测试商品', '测试测试阿斯蒂芬', '[]', '[]', '0', '[]', '[]', '', '', 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[]', NULL, 1, 236, '2025-11-05 23:15:49', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (134, '测试商品', '测试测试阿斯蒂芬', '[]', '[]', '0', '[]', '[]', '', '', 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[]', NULL, 1, 236, '2025-11-05 23:16:11', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (135, '测试商品', '测试测试阿斯蒂芬', '[]', '[]', '0', '[]', '[]', '', '', 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[]', NULL, 1, 236, '2025-11-05 23:16:11', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (136, '测试商品', '测试测试阿斯蒂芬', '[]', '[]', '0', '[]', '[]', '', '', 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[]', NULL, 1, 236, '2025-11-05 23:16:14', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (137, '测试商品', '测试测试阿斯蒂芬', '[]', '[]', '0', '[]', '[]', '', '', 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[]', NULL, 1, 242, '2025-11-05 23:34:44', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (138, '测试商品', '测试测试阿斯蒂芬', '[]', '[]', '0', '[]', '[]', '', '', 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[]', NULL, 1, 237, '2025-11-05 23:50:53', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (139, '测试商品', '测试测试阿斯蒂芬', '[]', '[]', '0', '[]', '[]', '', '', 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[]', NULL, 1, 237, '2025-11-05 23:50:55', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (140, '测试商品', '测试测试阿斯蒂芬', '[]', '[]', '0', '[]', '[]', '', '', 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[]', NULL, 1, 237, '2025-11-05 23:50:59', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (141, '4444', 'Neil Young出生于加拿大多伦多，父亲是加拿大著名的体育记者Scott Young。在双亲离异之后，Neil Young跟随母亲来到了Winnipeg。正如那个时代的很多年轻人一样，Neil Young从小就自学吉他，并在高中时开始组乐队。在有过不少组乐队的经验之后.', '[\"/uploads/images/avatar/2025/11/06/da9633550649473f8e46ab53e29b6186.jpg\"]', '[]', '0', '[]', '[]', '', '', 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '阿斯顿发生', 1, '[]', '[]', NULL, 1, 236, '2025-11-06 00:16:10', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (142, '3333', 'Neil Young出生于加拿大多伦多，父亲是加拿大著名的体育记者Scott Young。在双亲离异之后，Neil Young跟随母亲来到了Winnipeg。正如那个时代的很多年轻人一样，Neil Young从小就自学吉他，并在高中时开始组乐队。在有过不少组乐队的经验之后.', '[\"/uploads/images/avatar/2025/11/06/da9633550649473f8e46ab53e29b6186.jpg\"]', '[]', '0', '[]', '[]', '', '', 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '阿斯顿发生', 1, '[]', '[]', NULL, 1, 236, '2025-11-06 00:20:14', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (143, '1111', 'Neil Young出生于加拿大多伦多，父亲是加拿大著名的体育记者Scott Young。在双亲离异之后，Neil Young跟随母亲来到了Winnipeg。正如那个时代的很多年轻人一样，Neil Young从小就自学吉他，并在高中时开始组乐队。在有过不少组乐队的经验之后.', '[\"/uploads/images/avatar/2025/11/06/da9633550649473f8e46ab53e29b6186.jpg\"]', '[]', '0', '[]', '[]', '', '', 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '阿斯顿发生', 1, '[]', '[]', NULL, 2, 236, '2025-11-06 00:20:15', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (144, '1111', 'Neil Young出生于加拿大多伦多，父亲是加拿大著名的体育记者Scott Young。在双亲离异之后，Neil Young跟随母亲来到了Winnipeg。正如那个时代的很多年轻人一样，Neil Young从小就自学吉他，并在高中时开始组乐队。在有过不少组乐队的经验之后.', '[\"/uploads/images/avatar/2025/11/06/da9633550649473f8e46ab53e29b6186.jpg\"]', '[]', '0', '[]', '[]', '', '', 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '阿斯顿发生', 1, '[]', '[{\"key\": \"color\", \"title\": \"颜色\", \"children\": [{\"name\": \"黑色\", \"isChecked\": true}, {\"name\": \"白色\", \"isChecked\": true}]}, {\"key\": \"spec\", \"title\": \"规格\", \"children\": [{\"name\": \"36\", \"isChecked\": true}, {\"name\": \"37\", \"isChecked\": true}]}, {\"key\": \"spec\", \"title\": \"型号\", \"children\": [{\"name\": \"XXL\", \"isChecked\": true}, {\"name\": \"XXLLL\", \"isChecked\": true}]}]', '[{\"image\": [], \"price\": 0, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"黑色\", \"subSpecName\": \"规格\", \"subSpecValue\": \"36\"}, {\"image\": [], \"price\": 0, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"黑色\", \"subSpecName\": \"规格\", \"subSpecValue\": \"37\"}, {\"image\": [], \"price\": 0, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"白色\", \"subSpecName\": \"规格\", \"subSpecValue\": \"36\"}, {\"image\": [], \"price\": 0, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"白色\", \"subSpecName\": \"规格\", \"subSpecValue\": \"37\"}]', 1, 236, '2025-11-06 00:20:44', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (145, '22222', 'Neil Young出生于加拿大多伦多，父亲是加拿大著名的体育记者Scott Young。在双亲离异之后，Neil Young跟随母亲来到了Winnipeg。正如那个时代的很多年轻人一样，Neil Young从小就自学吉他，并在高中时开始组乐队。在有过不少组乐队的经验之后.', '[\"/uploads/images/avatar/2025/11/06/da9633550649473f8e46ab53e29b6186.jpg\"]', '[]', '0', '[]', '[]', '', '', 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '阿斯顿发生', 1, '[]', '[{\"key\": \"color\", \"title\": \"颜色\", \"children\": [{\"name\": \"黑色\", \"isChecked\": true}, {\"name\": \"白色\", \"isChecked\": true}]}, {\"key\": \"spec\", \"title\": \"规格\", \"children\": [{\"name\": \"36\", \"isChecked\": true}, {\"name\": \"37\", \"isChecked\": true}]}, {\"key\": \"spec\", \"title\": \"型号\", \"children\": [{\"name\": \"XXL\", \"isChecked\": true}, {\"name\": \"XXLLL\", \"isChecked\": true}]}]', '[{\"image\": [], \"price\": 0, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"黑色\", \"subSpecName\": \"规格\", \"subSpecValue\": \"36\"}, {\"image\": [], \"price\": 0, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"黑色\", \"subSpecName\": \"规格\", \"subSpecValue\": \"37\"}, {\"image\": [], \"price\": 0, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"白色\", \"subSpecName\": \"规格\", \"subSpecValue\": \"36\"}, {\"image\": [], \"price\": 0, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"白色\", \"subSpecName\": \"规格\", \"subSpecValue\": \"37\"}]', 1, 236, '2025-11-06 00:20:44', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (146, '运动跑鞋', '缓震透气，跑步健身必备', '[\"images/avatar/2025/09/08/946cf5d8703343edb3a485299798ed3c.png\", \"images/avatar/2025/09/08/946cf5d8703343edb3a485299798ed3c.png\", \"images/avatar/2025/09/08/946cf5d8703343edb3a485299798ed3c.png\", \"images/avatar/2025/09/08/946cf5d8703343edb3a485299798ed3c.png\", \"images/avatar/2025/09/08/946cf5d8703343edb3a485299798ed3c.png\"]', '[\"images/avatar/2025/09/08/946cf5d8703343edb3a485299798ed3c.png\"]', NULL, '[{\"id\": 12, \"name\": \"分类1\"}]', '[{\"id\": 2, \"name\": \"供应商A\"}]', NULL, NULL, 'a', 0.00, 99.00, 1, NULL, 0.00, 2, NULL, 0.00, 1, NULL, 0.00, 1, NULL, 0.00, 1, NULL, 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, NULL, 1, NULL, '[{\"key\": \"color\", \"title\": \"颜色\", \"children\": [{\"name\": \"黑\", \"isChecked\": true}, {\"name\": \"蓝\", \"isChecked\": true}]}, {\"key\": \"spec\", \"title\": \"规格\", \"children\": [{\"name\": \"36\", \"isChecked\": true}, {\"name\": \"37\", \"isChecked\": true}]}]', '[{\"image\": [\"/uploads/images/avatar/2025/09/14/d3734da7a2cb44138d369b23544af62a.png\", \"/uploads/images/avatar/2025/09/14/d6a559b816ce491a8a4374848627b8a7.png\"], \"price\": 10, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"黑\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"36\"}, {\"image\": [\"/uploads/images/avatar/2025/09/14/e0a3aa43206049c9b8e5727fcda7923a.png\"], \"price\": 20, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"黑\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"37\"}, {\"image\": [\"/uploads/images/avatar/2025/09/14/6bc13df7d39f443896370b83900f367a.png\"], \"price\": 30, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"蓝\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"36\"}, {\"image\": [\"/uploads/images/avatar/2025/09/14/a365ed8e1d2947d98013e06fc2d08326.png\", \"/uploads/images/avatar/2025/09/14/9d2e22d8d6b7409a8196e6c41af7e8c7.png\"], \"price\": 40, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"蓝\", \"subSpecName\": \"尺码\", \"subSpecValue\": \"37\"}]', 1, 235, '2025-11-06 00:27:01', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (147, '1111', 'Neil Young出生于加拿大多伦多，父亲是加拿大著名的体育记者Scott Young。在双亲离异之后，Neil Young跟随母亲来到了Winnipeg。正如那个时代的很多年轻人一样，Neil Young从小就自学吉他，并在高中时开始组乐队。在有过不少组乐队的经验之后.', '[\"/uploads/images/avatar/2025/11/06/da9633550649473f8e46ab53e29b6186.jpg\"]', '[]', '0', '[]', '[]', '', '', 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '阿斯顿发生', 1, '[]', '[{\"key\": \"color\", \"title\": \"颜色\", \"children\": [{\"name\": \"黑色\", \"isChecked\": true}, {\"name\": \"白色\", \"isChecked\": true}]}, {\"key\": \"spec\", \"title\": \"规格\", \"children\": [{\"name\": \"36\", \"isChecked\": true}, {\"name\": \"37\", \"isChecked\": true}]}, {\"key\": \"spec\", \"title\": \"型号\", \"children\": [{\"name\": \"XXL\", \"isChecked\": true}, {\"name\": \"XXLLL\", \"isChecked\": true}]}]', '[{\"image\": [], \"price\": 0, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"黑色\", \"subSpecName\": \"规格\", \"subSpecValue\": \"36\"}, {\"image\": [], \"price\": 0, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"黑色\", \"subSpecName\": \"规格\", \"subSpecValue\": \"37\"}, {\"image\": [], \"price\": 0, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"白色\", \"subSpecName\": \"规格\", \"subSpecValue\": \"36\"}, {\"image\": [], \"price\": 0, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"白色\", \"subSpecName\": \"规格\", \"subSpecValue\": \"37\"}]', 1, 238, '2025-11-06 21:17:22', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (148, '1111', 'Neil Young出生于加拿大多伦多，父亲是加拿大著名的体育记者Scott Young。在双亲离异之后，Neil Young跟随母亲来到了Winnipeg。正如那个时代的很多年轻人一样，Neil Young从小就自学吉他，并在高中时开始组乐队。在有过不少组乐队的经验之后.', '[\"/uploads/images/avatar/2025/11/06/da9633550649473f8e46ab53e29b6186.jpg\"]', '[]', '0', '[]', '[]', '', '', 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '阿斯顿发生', 1, '[]', '[{\"key\": \"color\", \"title\": \"颜色\", \"children\": [{\"name\": \"黑色\", \"isChecked\": true}, {\"name\": \"白色\", \"isChecked\": true}]}, {\"key\": \"spec\", \"title\": \"规格\", \"children\": [{\"name\": \"36\", \"isChecked\": true}, {\"name\": \"37\", \"isChecked\": true}]}, {\"key\": \"spec\", \"title\": \"型号\", \"children\": [{\"name\": \"XXL\", \"isChecked\": true}, {\"name\": \"XXLLL\", \"isChecked\": true}]}]', '[{\"image\": [], \"price\": 0, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"黑色\", \"subSpecName\": \"规格\", \"subSpecValue\": \"36\"}, {\"image\": [], \"price\": 0, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"黑色\", \"subSpecName\": \"规格\", \"subSpecValue\": \"37\"}, {\"image\": [], \"price\": 0, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"白色\", \"subSpecName\": \"规格\", \"subSpecValue\": \"36\"}, {\"image\": [], \"price\": 0, \"stock\": 0, \"price1\": 0, \"price2\": 0, \"price3\": 0, \"price4\": 0, \"weight\": 0, \"specName\": \"颜色\", \"specValue\": \"白色\", \"subSpecName\": \"规格\", \"subSpecValue\": \"37\"}]', 1, 238, '2025-11-06 21:17:23', '2025-12-10 22:38:41', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (149, '2', '1', '[\"/uploads/images/avatar/2025/11/08/83992f23f1a34a4f922b504794e4e81a.jpg\", \"/uploads/images/avatar/2025/11/08/6c827d1e41f44dc7a83d037a55757ad9.jpg\", \"/uploads/images/avatar/2025/11/08/8f16daf6bb1c423caf127023a1231d39.jpg\", \"/uploads/images/avatar/2025/11/08/590d4bd4ca9d4fc0ace9e9c836129b3b.jpg\"]', '[]', '0', '[]', '[]', '', '', 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[]', NULL, 0, 82, '2025-11-08 10:43:49', '2025-12-10 07:02:23', 0, DEFAULT, DEFAULT, 1, NULL);
INSERT INTO `sys_product` VALUES (150, '2', '1', '[\"/uploads/images/avatar/2025/11/08/83992f23f1a34a4f922b504794e4e81a.jpg\", \"/uploads/images/avatar/2025/11/08/6c827d1e41f44dc7a83d037a55757ad9.jpg\", \"/uploads/images/avatar/2025/11/08/8f16daf6bb1c423caf127023a1231d39.jpg\", \"/uploads/images/avatar/2025/11/08/590d4bd4ca9d4fc0ace9e9c836129b3b.jpg\"]', '[]', '0', '[]', '[]', '', '', 'a', 0.00, 99.00, 1, '[]', 0.00, 2, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 0.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 100, NULL, NULL, 0.000, '', 1, '[]', '[]', NULL, 0, 85, '2025-12-13 10:34:02', '2025-12-13 10:34:02', 0, DEFAULT, DEFAULT, 0, NULL);
INSERT INTO `sys_product` VALUES (151, '高销量产品', '这是一款很牛的产品', '[\"/uploads/images/avatar/2025/12/15/089b5ea6fae9440191c3a67f102207ca.png\"]', '[\"/uploads/images/avatar/2025/12/15/6318d0f1a73b4a16b84689b4e9460f4d.png\"]', '0', '[{\"id\": 48}, {\"id\": 51}]', '[{\"id\": 212}]', NULL, NULL, 'a', 8.00, 10.00, 1, '[]', 10.00, 2, '[]', 20.00, 1, '[]', 20.00, 1, '[]', 22.00, 1, '[]', 'fixed', 0.00, 0.00, 0, 1, 0, 50, NULL, NULL, 20.000, '23123', 1, '[]', '[]', NULL, 0, 85, '2025-12-15 18:17:11', '2025-12-15 18:17:11', 0, DEFAULT, DEFAULT, 0, NULL);

-- ----------------------------
-- Table structure for sys_region
-- ----------------------------
DROP TABLE IF EXISTS `sys_region`;
CREATE TABLE `sys_region`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `code` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '行政区划代码',
  `name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '名称',
  `parent_code` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '父级行政区划代码',
  `level` tinyint NOT NULL COMMENT '级别：1=省，2=市，3=区县',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_code`(`code` ASC) USING BTREE,
  INDEX `idx_parent`(`parent_code` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 3458 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '中国行政区划表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of sys_region
-- ----------------------------
INSERT INTO `sys_region` VALUES (1, '110000', '北京', NULL, 1);
INSERT INTO `sys_region` VALUES (2, '110100', '北京市', '110000', 2);
INSERT INTO `sys_region` VALUES (3, '110101', '东城区', '110100', 3);
INSERT INTO `sys_region` VALUES (4, '110102', '西城区', '110100', 3);
INSERT INTO `sys_region` VALUES (5, '110105', '朝阳区', '110100', 3);
INSERT INTO `sys_region` VALUES (6, '110106', '丰台区', '110100', 3);
INSERT INTO `sys_region` VALUES (7, '110107', '石景山区', '110100', 3);
INSERT INTO `sys_region` VALUES (8, '110108', '海淀区', '110100', 3);
INSERT INTO `sys_region` VALUES (9, '110109', '门头沟区', '110100', 3);
INSERT INTO `sys_region` VALUES (10, '110111', '房山区', '110100', 3);
INSERT INTO `sys_region` VALUES (11, '110112', '通州区', '110100', 3);
INSERT INTO `sys_region` VALUES (12, '110113', '顺义区', '110100', 3);
INSERT INTO `sys_region` VALUES (13, '110114', '昌平区', '110100', 3);
INSERT INTO `sys_region` VALUES (14, '110115', '大兴区', '110100', 3);
INSERT INTO `sys_region` VALUES (15, '110116', '怀柔区', '110100', 3);
INSERT INTO `sys_region` VALUES (16, '110117', '平谷区', '110100', 3);
INSERT INTO `sys_region` VALUES (17, '110118', '密云区', '110100', 3);
INSERT INTO `sys_region` VALUES (18, '110119', '延庆区', '110100', 3);
INSERT INTO `sys_region` VALUES (19, '120000', '天津', NULL, 1);
INSERT INTO `sys_region` VALUES (20, '120100', '天津市', '120000', 2);
INSERT INTO `sys_region` VALUES (21, '120101', '和平区', '120100', 3);
INSERT INTO `sys_region` VALUES (22, '120102', '河东区', '120100', 3);
INSERT INTO `sys_region` VALUES (23, '120103', '河西区', '120100', 3);
INSERT INTO `sys_region` VALUES (24, '120104', '南开区', '120100', 3);
INSERT INTO `sys_region` VALUES (25, '120105', '河北区', '120100', 3);
INSERT INTO `sys_region` VALUES (26, '120106', '红桥区', '120100', 3);
INSERT INTO `sys_region` VALUES (27, '120110', '东丽区', '120100', 3);
INSERT INTO `sys_region` VALUES (28, '120111', '西青区', '120100', 3);
INSERT INTO `sys_region` VALUES (29, '120112', '津南区', '120100', 3);
INSERT INTO `sys_region` VALUES (30, '120113', '北辰区', '120100', 3);
INSERT INTO `sys_region` VALUES (31, '120114', '武清区', '120100', 3);
INSERT INTO `sys_region` VALUES (32, '120115', '宝坻区', '120100', 3);
INSERT INTO `sys_region` VALUES (33, '120116', '滨海新区', '120100', 3);
INSERT INTO `sys_region` VALUES (34, '120117', '宁河区', '120100', 3);
INSERT INTO `sys_region` VALUES (35, '120118', '静海区', '120100', 3);
INSERT INTO `sys_region` VALUES (36, '120119', '蓟州区', '120100', 3);
INSERT INTO `sys_region` VALUES (37, '130000', '河北省', NULL, 1);
INSERT INTO `sys_region` VALUES (38, '130100', '石家庄市', '130000', 2);
INSERT INTO `sys_region` VALUES (39, '130102', '长安区', '130100', 3);
INSERT INTO `sys_region` VALUES (40, '130104', '桥西区', '130100', 3);
INSERT INTO `sys_region` VALUES (41, '130105', '新华区', '130100', 3);
INSERT INTO `sys_region` VALUES (42, '130107', '井陉矿区', '130100', 3);
INSERT INTO `sys_region` VALUES (43, '130108', '裕华区', '130100', 3);
INSERT INTO `sys_region` VALUES (44, '130109', '藁城区', '130100', 3);
INSERT INTO `sys_region` VALUES (45, '130110', '鹿泉区', '130100', 3);
INSERT INTO `sys_region` VALUES (46, '130111', '栾城区', '130100', 3);
INSERT INTO `sys_region` VALUES (47, '130121', '井陉县', '130100', 3);
INSERT INTO `sys_region` VALUES (48, '130123', '正定县', '130100', 3);
INSERT INTO `sys_region` VALUES (49, '130125', '行唐县', '130100', 3);
INSERT INTO `sys_region` VALUES (50, '130126', '灵寿县', '130100', 3);
INSERT INTO `sys_region` VALUES (51, '130127', '高邑县', '130100', 3);
INSERT INTO `sys_region` VALUES (52, '130128', '深泽县', '130100', 3);
INSERT INTO `sys_region` VALUES (53, '130129', '赞皇县', '130100', 3);
INSERT INTO `sys_region` VALUES (54, '130130', '无极县', '130100', 3);
INSERT INTO `sys_region` VALUES (55, '130131', '平山县', '130100', 3);
INSERT INTO `sys_region` VALUES (56, '130132', '元氏县', '130100', 3);
INSERT INTO `sys_region` VALUES (57, '130133', '赵县', '130100', 3);
INSERT INTO `sys_region` VALUES (58, '130171', '石家庄高新技术产业开发区', '130100', 3);
INSERT INTO `sys_region` VALUES (59, '130172', '石家庄循环化工园区', '130100', 3);
INSERT INTO `sys_region` VALUES (60, '130181', '辛集市', '130100', 3);
INSERT INTO `sys_region` VALUES (61, '130183', '晋州市', '130100', 3);
INSERT INTO `sys_region` VALUES (62, '130184', '新乐市', '130100', 3);
INSERT INTO `sys_region` VALUES (63, '130200', '唐山市', '130000', 2);
INSERT INTO `sys_region` VALUES (64, '130202', '路南区', '130200', 3);
INSERT INTO `sys_region` VALUES (65, '130203', '路北区', '130200', 3);
INSERT INTO `sys_region` VALUES (66, '130204', '古冶区', '130200', 3);
INSERT INTO `sys_region` VALUES (67, '130205', '开平区', '130200', 3);
INSERT INTO `sys_region` VALUES (68, '130207', '丰南区', '130200', 3);
INSERT INTO `sys_region` VALUES (69, '130208', '丰润区', '130200', 3);
INSERT INTO `sys_region` VALUES (70, '130209', '曹妃甸区', '130200', 3);
INSERT INTO `sys_region` VALUES (71, '130224', '滦南县', '130200', 3);
INSERT INTO `sys_region` VALUES (72, '130225', '乐亭县', '130200', 3);
INSERT INTO `sys_region` VALUES (73, '130227', '迁西县', '130200', 3);
INSERT INTO `sys_region` VALUES (74, '130229', '玉田县', '130200', 3);
INSERT INTO `sys_region` VALUES (75, '130271', '河北唐山芦台经济开发区', '130200', 3);
INSERT INTO `sys_region` VALUES (76, '130272', '唐山市汉沽管理区', '130200', 3);
INSERT INTO `sys_region` VALUES (77, '130273', '唐山高新技术产业开发区', '130200', 3);
INSERT INTO `sys_region` VALUES (78, '130274', '河北唐山海港经济开发区', '130200', 3);
INSERT INTO `sys_region` VALUES (79, '130281', '遵化市', '130200', 3);
INSERT INTO `sys_region` VALUES (80, '130283', '迁安市', '130200', 3);
INSERT INTO `sys_region` VALUES (81, '130284', '滦州市', '130200', 3);
INSERT INTO `sys_region` VALUES (82, '130300', '秦皇岛市', '130000', 2);
INSERT INTO `sys_region` VALUES (83, '130302', '海港区', '130300', 3);
INSERT INTO `sys_region` VALUES (84, '130303', '山海关区', '130300', 3);
INSERT INTO `sys_region` VALUES (85, '130304', '北戴河区', '130300', 3);
INSERT INTO `sys_region` VALUES (86, '130306', '抚宁区', '130300', 3);
INSERT INTO `sys_region` VALUES (87, '130321', '青龙满族自治县', '130300', 3);
INSERT INTO `sys_region` VALUES (88, '130322', '昌黎县', '130300', 3);
INSERT INTO `sys_region` VALUES (89, '130324', '卢龙县', '130300', 3);
INSERT INTO `sys_region` VALUES (90, '130371', '秦皇岛市经济技术开发区', '130300', 3);
INSERT INTO `sys_region` VALUES (91, '130372', '北戴河新区', '130300', 3);
INSERT INTO `sys_region` VALUES (92, '130400', '邯郸市', '130000', 2);
INSERT INTO `sys_region` VALUES (93, '130402', '邯山区', '130400', 3);
INSERT INTO `sys_region` VALUES (94, '130403', '丛台区', '130400', 3);
INSERT INTO `sys_region` VALUES (95, '130404', '复兴区', '130400', 3);
INSERT INTO `sys_region` VALUES (96, '130406', '峰峰矿区', '130400', 3);
INSERT INTO `sys_region` VALUES (97, '130407', '肥乡区', '130400', 3);
INSERT INTO `sys_region` VALUES (98, '130408', '永年区', '130400', 3);
INSERT INTO `sys_region` VALUES (99, '130423', '临漳县', '130400', 3);
INSERT INTO `sys_region` VALUES (100, '130424', '成安县', '130400', 3);
INSERT INTO `sys_region` VALUES (101, '130425', '大名县', '130400', 3);
INSERT INTO `sys_region` VALUES (102, '130426', '涉县', '130400', 3);
INSERT INTO `sys_region` VALUES (103, '130427', '磁县', '130400', 3);
INSERT INTO `sys_region` VALUES (104, '130430', '邱县', '130400', 3);
INSERT INTO `sys_region` VALUES (105, '130431', '鸡泽县', '130400', 3);
INSERT INTO `sys_region` VALUES (106, '130432', '广平县', '130400', 3);
INSERT INTO `sys_region` VALUES (107, '130433', '馆陶县', '130400', 3);
INSERT INTO `sys_region` VALUES (108, '130434', '魏县', '130400', 3);
INSERT INTO `sys_region` VALUES (109, '130435', '曲周县', '130400', 3);
INSERT INTO `sys_region` VALUES (110, '130471', '邯郸经济技术开发区', '130400', 3);
INSERT INTO `sys_region` VALUES (111, '130473', '邯郸冀南新区', '130400', 3);
INSERT INTO `sys_region` VALUES (112, '130481', '武安市', '130400', 3);
INSERT INTO `sys_region` VALUES (113, '130500', '邢台市', '130000', 2);
INSERT INTO `sys_region` VALUES (114, '130502', '襄都区', '130500', 3);
INSERT INTO `sys_region` VALUES (115, '130503', '信都区', '130500', 3);
INSERT INTO `sys_region` VALUES (116, '130505', '任泽区', '130500', 3);
INSERT INTO `sys_region` VALUES (117, '130506', '南和区', '130500', 3);
INSERT INTO `sys_region` VALUES (118, '130522', '临城县', '130500', 3);
INSERT INTO `sys_region` VALUES (119, '130523', '内丘县', '130500', 3);
INSERT INTO `sys_region` VALUES (120, '130524', '柏乡县', '130500', 3);
INSERT INTO `sys_region` VALUES (121, '130525', '隆尧县', '130500', 3);
INSERT INTO `sys_region` VALUES (122, '130528', '宁晋县', '130500', 3);
INSERT INTO `sys_region` VALUES (123, '130529', '巨鹿县', '130500', 3);
INSERT INTO `sys_region` VALUES (124, '130530', '新河县', '130500', 3);
INSERT INTO `sys_region` VALUES (125, '130531', '广宗县', '130500', 3);
INSERT INTO `sys_region` VALUES (126, '130532', '平乡县', '130500', 3);
INSERT INTO `sys_region` VALUES (127, '130533', '威县', '130500', 3);
INSERT INTO `sys_region` VALUES (128, '130534', '清河县', '130500', 3);
INSERT INTO `sys_region` VALUES (129, '130535', '临西县', '130500', 3);
INSERT INTO `sys_region` VALUES (130, '130571', '河北邢台经济开发区', '130500', 3);
INSERT INTO `sys_region` VALUES (131, '130581', '南宫市', '130500', 3);
INSERT INTO `sys_region` VALUES (132, '130582', '沙河市', '130500', 3);
INSERT INTO `sys_region` VALUES (133, '130600', '保定市', '130000', 2);
INSERT INTO `sys_region` VALUES (134, '130602', '竞秀区', '130600', 3);
INSERT INTO `sys_region` VALUES (135, '130606', '莲池区', '130600', 3);
INSERT INTO `sys_region` VALUES (136, '130607', '满城区', '130600', 3);
INSERT INTO `sys_region` VALUES (137, '130608', '清苑区', '130600', 3);
INSERT INTO `sys_region` VALUES (138, '130609', '徐水区', '130600', 3);
INSERT INTO `sys_region` VALUES (139, '130623', '涞水县', '130600', 3);
INSERT INTO `sys_region` VALUES (140, '130624', '阜平县', '130600', 3);
INSERT INTO `sys_region` VALUES (141, '130626', '定兴县', '130600', 3);
INSERT INTO `sys_region` VALUES (142, '130627', '唐县', '130600', 3);
INSERT INTO `sys_region` VALUES (143, '130628', '高阳县', '130600', 3);
INSERT INTO `sys_region` VALUES (144, '130629', '容城县', '130600', 3);
INSERT INTO `sys_region` VALUES (145, '130630', '涞源县', '130600', 3);
INSERT INTO `sys_region` VALUES (146, '130631', '望都县', '130600', 3);
INSERT INTO `sys_region` VALUES (147, '130632', '安新县', '130600', 3);
INSERT INTO `sys_region` VALUES (148, '130633', '易县', '130600', 3);
INSERT INTO `sys_region` VALUES (149, '130634', '曲阳县', '130600', 3);
INSERT INTO `sys_region` VALUES (150, '130635', '蠡县', '130600', 3);
INSERT INTO `sys_region` VALUES (151, '130636', '顺平县', '130600', 3);
INSERT INTO `sys_region` VALUES (152, '130637', '博野县', '130600', 3);
INSERT INTO `sys_region` VALUES (153, '130638', '雄县', '130600', 3);
INSERT INTO `sys_region` VALUES (154, '130671', '保定高新技术产业开发区', '130600', 3);
INSERT INTO `sys_region` VALUES (155, '130672', '保定白沟新城', '130600', 3);
INSERT INTO `sys_region` VALUES (156, '130681', '涿州市', '130600', 3);
INSERT INTO `sys_region` VALUES (157, '130682', '定州市', '130600', 3);
INSERT INTO `sys_region` VALUES (158, '130683', '安国市', '130600', 3);
INSERT INTO `sys_region` VALUES (159, '130684', '高碑店市', '130600', 3);
INSERT INTO `sys_region` VALUES (160, '130700', '张家口市', '130000', 2);
INSERT INTO `sys_region` VALUES (161, '130702', '桥东区', '130700', 3);
INSERT INTO `sys_region` VALUES (162, '130703', '桥西区', '130700', 3);
INSERT INTO `sys_region` VALUES (163, '130705', '宣化区', '130700', 3);
INSERT INTO `sys_region` VALUES (164, '130706', '下花园区', '130700', 3);
INSERT INTO `sys_region` VALUES (165, '130708', '万全区', '130700', 3);
INSERT INTO `sys_region` VALUES (166, '130709', '崇礼区', '130700', 3);
INSERT INTO `sys_region` VALUES (167, '130722', '张北县', '130700', 3);
INSERT INTO `sys_region` VALUES (168, '130723', '康保县', '130700', 3);
INSERT INTO `sys_region` VALUES (169, '130724', '沽源县', '130700', 3);
INSERT INTO `sys_region` VALUES (170, '130725', '尚义县', '130700', 3);
INSERT INTO `sys_region` VALUES (171, '130726', '蔚县', '130700', 3);
INSERT INTO `sys_region` VALUES (172, '130727', '阳原县', '130700', 3);
INSERT INTO `sys_region` VALUES (173, '130728', '怀安县', '130700', 3);
INSERT INTO `sys_region` VALUES (174, '130730', '怀来县', '130700', 3);
INSERT INTO `sys_region` VALUES (175, '130731', '涿鹿县', '130700', 3);
INSERT INTO `sys_region` VALUES (176, '130732', '赤城县', '130700', 3);
INSERT INTO `sys_region` VALUES (177, '130771', '张家口经济开发区', '130700', 3);
INSERT INTO `sys_region` VALUES (178, '130772', '张家口市察北管理区', '130700', 3);
INSERT INTO `sys_region` VALUES (179, '130773', '张家口市塞北管理区', '130700', 3);
INSERT INTO `sys_region` VALUES (180, '130800', '承德市', '130000', 2);
INSERT INTO `sys_region` VALUES (181, '130802', '双桥区', '130800', 3);
INSERT INTO `sys_region` VALUES (182, '130803', '双滦区', '130800', 3);
INSERT INTO `sys_region` VALUES (183, '130804', '鹰手营子矿区', '130800', 3);
INSERT INTO `sys_region` VALUES (184, '130821', '承德县', '130800', 3);
INSERT INTO `sys_region` VALUES (185, '130822', '兴隆县', '130800', 3);
INSERT INTO `sys_region` VALUES (186, '130824', '滦平县', '130800', 3);
INSERT INTO `sys_region` VALUES (187, '130825', '隆化县', '130800', 3);
INSERT INTO `sys_region` VALUES (188, '130826', '丰宁满族自治县', '130800', 3);
INSERT INTO `sys_region` VALUES (189, '130827', '宽城满族自治县', '130800', 3);
INSERT INTO `sys_region` VALUES (190, '130828', '围场满族蒙古族自治县', '130800', 3);
INSERT INTO `sys_region` VALUES (191, '130871', '承德高新技术产业开发区', '130800', 3);
INSERT INTO `sys_region` VALUES (192, '130881', '平泉市', '130800', 3);
INSERT INTO `sys_region` VALUES (193, '130900', '沧州市', '130000', 2);
INSERT INTO `sys_region` VALUES (194, '130902', '新华区', '130900', 3);
INSERT INTO `sys_region` VALUES (195, '130903', '运河区', '130900', 3);
INSERT INTO `sys_region` VALUES (196, '130921', '沧县', '130900', 3);
INSERT INTO `sys_region` VALUES (197, '130922', '青县', '130900', 3);
INSERT INTO `sys_region` VALUES (198, '130923', '东光县', '130900', 3);
INSERT INTO `sys_region` VALUES (199, '130924', '海兴县', '130900', 3);
INSERT INTO `sys_region` VALUES (200, '130925', '盐山县', '130900', 3);
INSERT INTO `sys_region` VALUES (201, '130926', '肃宁县', '130900', 3);
INSERT INTO `sys_region` VALUES (202, '130927', '南皮县', '130900', 3);
INSERT INTO `sys_region` VALUES (203, '130928', '吴桥县', '130900', 3);
INSERT INTO `sys_region` VALUES (204, '130929', '献县', '130900', 3);
INSERT INTO `sys_region` VALUES (205, '130930', '孟村回族自治县', '130900', 3);
INSERT INTO `sys_region` VALUES (206, '130971', '河北沧州经济开发区', '130900', 3);
INSERT INTO `sys_region` VALUES (207, '130972', '沧州高新技术产业开发区', '130900', 3);
INSERT INTO `sys_region` VALUES (208, '130973', '沧州渤海新区', '130900', 3);
INSERT INTO `sys_region` VALUES (209, '130981', '泊头市', '130900', 3);
INSERT INTO `sys_region` VALUES (210, '130982', '任丘市', '130900', 3);
INSERT INTO `sys_region` VALUES (211, '130983', '黄骅市', '130900', 3);
INSERT INTO `sys_region` VALUES (212, '130984', '河间市', '130900', 3);
INSERT INTO `sys_region` VALUES (213, '131000', '廊坊市', '130000', 2);
INSERT INTO `sys_region` VALUES (214, '131002', '安次区', '131000', 3);
INSERT INTO `sys_region` VALUES (215, '131003', '广阳区', '131000', 3);
INSERT INTO `sys_region` VALUES (216, '131022', '固安县', '131000', 3);
INSERT INTO `sys_region` VALUES (217, '131023', '永清县', '131000', 3);
INSERT INTO `sys_region` VALUES (218, '131024', '香河县', '131000', 3);
INSERT INTO `sys_region` VALUES (219, '131025', '大城县', '131000', 3);
INSERT INTO `sys_region` VALUES (220, '131026', '文安县', '131000', 3);
INSERT INTO `sys_region` VALUES (221, '131028', '大厂回族自治县', '131000', 3);
INSERT INTO `sys_region` VALUES (222, '131071', '廊坊经济技术开发区', '131000', 3);
INSERT INTO `sys_region` VALUES (223, '131081', '霸州市', '131000', 3);
INSERT INTO `sys_region` VALUES (224, '131082', '三河市', '131000', 3);
INSERT INTO `sys_region` VALUES (225, '131100', '衡水市', '130000', 2);
INSERT INTO `sys_region` VALUES (226, '131102', '桃城区', '131100', 3);
INSERT INTO `sys_region` VALUES (227, '131103', '冀州区', '131100', 3);
INSERT INTO `sys_region` VALUES (228, '131121', '枣强县', '131100', 3);
INSERT INTO `sys_region` VALUES (229, '131122', '武邑县', '131100', 3);
INSERT INTO `sys_region` VALUES (230, '131123', '武强县', '131100', 3);
INSERT INTO `sys_region` VALUES (231, '131124', '饶阳县', '131100', 3);
INSERT INTO `sys_region` VALUES (232, '131125', '安平县', '131100', 3);
INSERT INTO `sys_region` VALUES (233, '131126', '故城县', '131100', 3);
INSERT INTO `sys_region` VALUES (234, '131127', '景县', '131100', 3);
INSERT INTO `sys_region` VALUES (235, '131128', '阜城县', '131100', 3);
INSERT INTO `sys_region` VALUES (236, '131171', '河北衡水高新技术产业开发区', '131100', 3);
INSERT INTO `sys_region` VALUES (237, '131172', '衡水滨湖新区', '131100', 3);
INSERT INTO `sys_region` VALUES (238, '131182', '深州市', '131100', 3);
INSERT INTO `sys_region` VALUES (239, '140000', '山西省', NULL, 1);
INSERT INTO `sys_region` VALUES (240, '140100', '太原市', '140000', 2);
INSERT INTO `sys_region` VALUES (241, '140105', '小店区', '140100', 3);
INSERT INTO `sys_region` VALUES (242, '140106', '迎泽区', '140100', 3);
INSERT INTO `sys_region` VALUES (243, '140107', '杏花岭区', '140100', 3);
INSERT INTO `sys_region` VALUES (244, '140108', '尖草坪区', '140100', 3);
INSERT INTO `sys_region` VALUES (245, '140109', '万柏林区', '140100', 3);
INSERT INTO `sys_region` VALUES (246, '140110', '晋源区', '140100', 3);
INSERT INTO `sys_region` VALUES (247, '140121', '清徐县', '140100', 3);
INSERT INTO `sys_region` VALUES (248, '140122', '阳曲县', '140100', 3);
INSERT INTO `sys_region` VALUES (249, '140123', '娄烦县', '140100', 3);
INSERT INTO `sys_region` VALUES (250, '140171', '山西转型综合改革示范区', '140100', 3);
INSERT INTO `sys_region` VALUES (251, '140181', '古交市', '140100', 3);
INSERT INTO `sys_region` VALUES (252, '140200', '大同市', '140000', 2);
INSERT INTO `sys_region` VALUES (253, '140212', '新荣区', '140200', 3);
INSERT INTO `sys_region` VALUES (254, '140213', '平城区', '140200', 3);
INSERT INTO `sys_region` VALUES (255, '140214', '云冈区', '140200', 3);
INSERT INTO `sys_region` VALUES (256, '140215', '云州区', '140200', 3);
INSERT INTO `sys_region` VALUES (257, '140221', '阳高县', '140200', 3);
INSERT INTO `sys_region` VALUES (258, '140222', '天镇县', '140200', 3);
INSERT INTO `sys_region` VALUES (259, '140223', '广灵县', '140200', 3);
INSERT INTO `sys_region` VALUES (260, '140224', '灵丘县', '140200', 3);
INSERT INTO `sys_region` VALUES (261, '140225', '浑源县', '140200', 3);
INSERT INTO `sys_region` VALUES (262, '140226', '左云县', '140200', 3);
INSERT INTO `sys_region` VALUES (263, '140271', '山西大同经济开发区', '140200', 3);
INSERT INTO `sys_region` VALUES (264, '140300', '阳泉市', '140000', 2);
INSERT INTO `sys_region` VALUES (265, '140302', '城区', '140300', 3);
INSERT INTO `sys_region` VALUES (266, '140303', '矿区', '140300', 3);
INSERT INTO `sys_region` VALUES (267, '140311', '郊区', '140300', 3);
INSERT INTO `sys_region` VALUES (268, '140321', '平定县', '140300', 3);
INSERT INTO `sys_region` VALUES (269, '140322', '盂县', '140300', 3);
INSERT INTO `sys_region` VALUES (270, '140400', '长治市', '140000', 2);
INSERT INTO `sys_region` VALUES (271, '140403', '潞州区', '140400', 3);
INSERT INTO `sys_region` VALUES (272, '140404', '上党区', '140400', 3);
INSERT INTO `sys_region` VALUES (273, '140405', '屯留区', '140400', 3);
INSERT INTO `sys_region` VALUES (274, '140406', '潞城区', '140400', 3);
INSERT INTO `sys_region` VALUES (275, '140423', '襄垣县', '140400', 3);
INSERT INTO `sys_region` VALUES (276, '140425', '平顺县', '140400', 3);
INSERT INTO `sys_region` VALUES (277, '140426', '黎城县', '140400', 3);
INSERT INTO `sys_region` VALUES (278, '140427', '壶关县', '140400', 3);
INSERT INTO `sys_region` VALUES (279, '140428', '长子县', '140400', 3);
INSERT INTO `sys_region` VALUES (280, '140429', '武乡县', '140400', 3);
INSERT INTO `sys_region` VALUES (281, '140430', '沁县', '140400', 3);
INSERT INTO `sys_region` VALUES (282, '140431', '沁源县', '140400', 3);
INSERT INTO `sys_region` VALUES (283, '140471', '山西长治高新技术产业园区', '140400', 3);
INSERT INTO `sys_region` VALUES (284, '140500', '晋城市', '140000', 2);
INSERT INTO `sys_region` VALUES (285, '140502', '城区', '140500', 3);
INSERT INTO `sys_region` VALUES (286, '140521', '沁水县', '140500', 3);
INSERT INTO `sys_region` VALUES (287, '140522', '阳城县', '140500', 3);
INSERT INTO `sys_region` VALUES (288, '140524', '陵川县', '140500', 3);
INSERT INTO `sys_region` VALUES (289, '140525', '泽州县', '140500', 3);
INSERT INTO `sys_region` VALUES (290, '140581', '高平市', '140500', 3);
INSERT INTO `sys_region` VALUES (291, '140600', '朔州市', '140000', 2);
INSERT INTO `sys_region` VALUES (292, '140602', '朔城区', '140600', 3);
INSERT INTO `sys_region` VALUES (293, '140603', '平鲁区', '140600', 3);
INSERT INTO `sys_region` VALUES (294, '140621', '山阴县', '140600', 3);
INSERT INTO `sys_region` VALUES (295, '140622', '应县', '140600', 3);
INSERT INTO `sys_region` VALUES (296, '140623', '右玉县', '140600', 3);
INSERT INTO `sys_region` VALUES (297, '140671', '山西朔州经济开发区', '140600', 3);
INSERT INTO `sys_region` VALUES (298, '140681', '怀仁市', '140600', 3);
INSERT INTO `sys_region` VALUES (299, '140700', '晋中市', '140000', 2);
INSERT INTO `sys_region` VALUES (300, '140702', '榆次区', '140700', 3);
INSERT INTO `sys_region` VALUES (301, '140703', '太谷区', '140700', 3);
INSERT INTO `sys_region` VALUES (302, '140721', '榆社县', '140700', 3);
INSERT INTO `sys_region` VALUES (303, '140722', '左权县', '140700', 3);
INSERT INTO `sys_region` VALUES (304, '140723', '和顺县', '140700', 3);
INSERT INTO `sys_region` VALUES (305, '140724', '昔阳县', '140700', 3);
INSERT INTO `sys_region` VALUES (306, '140725', '寿阳县', '140700', 3);
INSERT INTO `sys_region` VALUES (307, '140727', '祁县', '140700', 3);
INSERT INTO `sys_region` VALUES (308, '140728', '平遥县', '140700', 3);
INSERT INTO `sys_region` VALUES (309, '140729', '灵石县', '140700', 3);
INSERT INTO `sys_region` VALUES (310, '140781', '介休市', '140700', 3);
INSERT INTO `sys_region` VALUES (311, '140800', '运城市', '140000', 2);
INSERT INTO `sys_region` VALUES (312, '140802', '盐湖区', '140800', 3);
INSERT INTO `sys_region` VALUES (313, '140821', '临猗县', '140800', 3);
INSERT INTO `sys_region` VALUES (314, '140822', '万荣县', '140800', 3);
INSERT INTO `sys_region` VALUES (315, '140823', '闻喜县', '140800', 3);
INSERT INTO `sys_region` VALUES (316, '140824', '稷山县', '140800', 3);
INSERT INTO `sys_region` VALUES (317, '140825', '新绛县', '140800', 3);
INSERT INTO `sys_region` VALUES (318, '140826', '绛县', '140800', 3);
INSERT INTO `sys_region` VALUES (319, '140827', '垣曲县', '140800', 3);
INSERT INTO `sys_region` VALUES (320, '140828', '夏县', '140800', 3);
INSERT INTO `sys_region` VALUES (321, '140829', '平陆县', '140800', 3);
INSERT INTO `sys_region` VALUES (322, '140830', '芮城县', '140800', 3);
INSERT INTO `sys_region` VALUES (323, '140881', '永济市', '140800', 3);
INSERT INTO `sys_region` VALUES (324, '140882', '河津市', '140800', 3);
INSERT INTO `sys_region` VALUES (325, '140900', '忻州市', '140000', 2);
INSERT INTO `sys_region` VALUES (326, '140902', '忻府区', '140900', 3);
INSERT INTO `sys_region` VALUES (327, '140921', '定襄县', '140900', 3);
INSERT INTO `sys_region` VALUES (328, '140922', '五台县', '140900', 3);
INSERT INTO `sys_region` VALUES (329, '140923', '代县', '140900', 3);
INSERT INTO `sys_region` VALUES (330, '140924', '繁峙县', '140900', 3);
INSERT INTO `sys_region` VALUES (331, '140925', '宁武县', '140900', 3);
INSERT INTO `sys_region` VALUES (332, '140926', '静乐县', '140900', 3);
INSERT INTO `sys_region` VALUES (333, '140927', '神池县', '140900', 3);
INSERT INTO `sys_region` VALUES (334, '140928', '五寨县', '140900', 3);
INSERT INTO `sys_region` VALUES (335, '140929', '岢岚县', '140900', 3);
INSERT INTO `sys_region` VALUES (336, '140930', '河曲县', '140900', 3);
INSERT INTO `sys_region` VALUES (337, '140931', '保德县', '140900', 3);
INSERT INTO `sys_region` VALUES (338, '140932', '偏关县', '140900', 3);
INSERT INTO `sys_region` VALUES (339, '140971', '五台山风景名胜区', '140900', 3);
INSERT INTO `sys_region` VALUES (340, '140981', '原平市', '140900', 3);
INSERT INTO `sys_region` VALUES (341, '141000', '临汾市', '140000', 2);
INSERT INTO `sys_region` VALUES (342, '141002', '尧都区', '141000', 3);
INSERT INTO `sys_region` VALUES (343, '141021', '曲沃县', '141000', 3);
INSERT INTO `sys_region` VALUES (344, '141022', '翼城县', '141000', 3);
INSERT INTO `sys_region` VALUES (345, '141023', '襄汾县', '141000', 3);
INSERT INTO `sys_region` VALUES (346, '141024', '洪洞县', '141000', 3);
INSERT INTO `sys_region` VALUES (347, '141025', '古县', '141000', 3);
INSERT INTO `sys_region` VALUES (348, '141026', '安泽县', '141000', 3);
INSERT INTO `sys_region` VALUES (349, '141027', '浮山县', '141000', 3);
INSERT INTO `sys_region` VALUES (350, '141028', '吉县', '141000', 3);
INSERT INTO `sys_region` VALUES (351, '141029', '乡宁县', '141000', 3);
INSERT INTO `sys_region` VALUES (352, '141030', '大宁县', '141000', 3);
INSERT INTO `sys_region` VALUES (353, '141031', '隰县', '141000', 3);
INSERT INTO `sys_region` VALUES (354, '141032', '永和县', '141000', 3);
INSERT INTO `sys_region` VALUES (355, '141033', '蒲县', '141000', 3);
INSERT INTO `sys_region` VALUES (356, '141034', '汾西县', '141000', 3);
INSERT INTO `sys_region` VALUES (357, '141081', '侯马市', '141000', 3);
INSERT INTO `sys_region` VALUES (358, '141082', '霍州市', '141000', 3);
INSERT INTO `sys_region` VALUES (359, '141100', '吕梁市', '140000', 2);
INSERT INTO `sys_region` VALUES (360, '141102', '离石区', '141100', 3);
INSERT INTO `sys_region` VALUES (361, '141121', '文水县', '141100', 3);
INSERT INTO `sys_region` VALUES (362, '141122', '交城县', '141100', 3);
INSERT INTO `sys_region` VALUES (363, '141123', '兴县', '141100', 3);
INSERT INTO `sys_region` VALUES (364, '141124', '临县', '141100', 3);
INSERT INTO `sys_region` VALUES (365, '141125', '柳林县', '141100', 3);
INSERT INTO `sys_region` VALUES (366, '141126', '石楼县', '141100', 3);
INSERT INTO `sys_region` VALUES (367, '141127', '岚县', '141100', 3);
INSERT INTO `sys_region` VALUES (368, '141128', '方山县', '141100', 3);
INSERT INTO `sys_region` VALUES (369, '141129', '中阳县', '141100', 3);
INSERT INTO `sys_region` VALUES (370, '141130', '交口县', '141100', 3);
INSERT INTO `sys_region` VALUES (371, '141181', '孝义市', '141100', 3);
INSERT INTO `sys_region` VALUES (372, '141182', '汾阳市', '141100', 3);
INSERT INTO `sys_region` VALUES (373, '150000', '内蒙古自治区', NULL, 1);
INSERT INTO `sys_region` VALUES (374, '150100', '呼和浩特市', '150000', 2);
INSERT INTO `sys_region` VALUES (375, '150102', '新城区', '150100', 3);
INSERT INTO `sys_region` VALUES (376, '150103', '回民区', '150100', 3);
INSERT INTO `sys_region` VALUES (377, '150104', '玉泉区', '150100', 3);
INSERT INTO `sys_region` VALUES (378, '150105', '赛罕区', '150100', 3);
INSERT INTO `sys_region` VALUES (379, '150121', '土默特左旗', '150100', 3);
INSERT INTO `sys_region` VALUES (380, '150122', '托克托县', '150100', 3);
INSERT INTO `sys_region` VALUES (381, '150123', '和林格尔县', '150100', 3);
INSERT INTO `sys_region` VALUES (382, '150124', '清水河县', '150100', 3);
INSERT INTO `sys_region` VALUES (383, '150125', '武川县', '150100', 3);
INSERT INTO `sys_region` VALUES (384, '150172', '呼和浩特经济技术开发区', '150100', 3);
INSERT INTO `sys_region` VALUES (385, '150200', '包头市', '150000', 2);
INSERT INTO `sys_region` VALUES (386, '150202', '东河区', '150200', 3);
INSERT INTO `sys_region` VALUES (387, '150203', '昆都仑区', '150200', 3);
INSERT INTO `sys_region` VALUES (388, '150204', '青山区', '150200', 3);
INSERT INTO `sys_region` VALUES (389, '150205', '石拐区', '150200', 3);
INSERT INTO `sys_region` VALUES (390, '150206', '白云鄂博矿区', '150200', 3);
INSERT INTO `sys_region` VALUES (391, '150207', '九原区', '150200', 3);
INSERT INTO `sys_region` VALUES (392, '150221', '土默特右旗', '150200', 3);
INSERT INTO `sys_region` VALUES (393, '150222', '固阳县', '150200', 3);
INSERT INTO `sys_region` VALUES (394, '150223', '达尔罕茂明安联合旗', '150200', 3);
INSERT INTO `sys_region` VALUES (395, '150271', '包头稀土高新技术产业开发区', '150200', 3);
INSERT INTO `sys_region` VALUES (396, '150300', '乌海市', '150000', 2);
INSERT INTO `sys_region` VALUES (397, '150302', '海勃湾区', '150300', 3);
INSERT INTO `sys_region` VALUES (398, '150303', '海南区', '150300', 3);
INSERT INTO `sys_region` VALUES (399, '150304', '乌达区', '150300', 3);
INSERT INTO `sys_region` VALUES (400, '150400', '赤峰市', '150000', 2);
INSERT INTO `sys_region` VALUES (401, '150402', '红山区', '150400', 3);
INSERT INTO `sys_region` VALUES (402, '150403', '元宝山区', '150400', 3);
INSERT INTO `sys_region` VALUES (403, '150404', '松山区', '150400', 3);
INSERT INTO `sys_region` VALUES (404, '150421', '阿鲁科尔沁旗', '150400', 3);
INSERT INTO `sys_region` VALUES (405, '150422', '巴林左旗', '150400', 3);
INSERT INTO `sys_region` VALUES (406, '150423', '巴林右旗', '150400', 3);
INSERT INTO `sys_region` VALUES (407, '150424', '林西县', '150400', 3);
INSERT INTO `sys_region` VALUES (408, '150425', '克什克腾旗', '150400', 3);
INSERT INTO `sys_region` VALUES (409, '150426', '翁牛特旗', '150400', 3);
INSERT INTO `sys_region` VALUES (410, '150428', '喀喇沁旗', '150400', 3);
INSERT INTO `sys_region` VALUES (411, '150429', '宁城县', '150400', 3);
INSERT INTO `sys_region` VALUES (412, '150430', '敖汉旗', '150400', 3);
INSERT INTO `sys_region` VALUES (413, '150500', '通辽市', '150000', 2);
INSERT INTO `sys_region` VALUES (414, '150502', '科尔沁区', '150500', 3);
INSERT INTO `sys_region` VALUES (415, '150521', '科尔沁左翼中旗', '150500', 3);
INSERT INTO `sys_region` VALUES (416, '150522', '科尔沁左翼后旗', '150500', 3);
INSERT INTO `sys_region` VALUES (417, '150523', '开鲁县', '150500', 3);
INSERT INTO `sys_region` VALUES (418, '150524', '库伦旗', '150500', 3);
INSERT INTO `sys_region` VALUES (419, '150525', '奈曼旗', '150500', 3);
INSERT INTO `sys_region` VALUES (420, '150526', '扎鲁特旗', '150500', 3);
INSERT INTO `sys_region` VALUES (421, '150571', '通辽经济技术开发区', '150500', 3);
INSERT INTO `sys_region` VALUES (422, '150581', '霍林郭勒市', '150500', 3);
INSERT INTO `sys_region` VALUES (423, '150600', '鄂尔多斯市', '150000', 2);
INSERT INTO `sys_region` VALUES (424, '150602', '东胜区', '150600', 3);
INSERT INTO `sys_region` VALUES (425, '150603', '康巴什区', '150600', 3);
INSERT INTO `sys_region` VALUES (426, '150621', '达拉特旗', '150600', 3);
INSERT INTO `sys_region` VALUES (427, '150622', '准格尔旗', '150600', 3);
INSERT INTO `sys_region` VALUES (428, '150623', '鄂托克前旗', '150600', 3);
INSERT INTO `sys_region` VALUES (429, '150624', '鄂托克旗', '150600', 3);
INSERT INTO `sys_region` VALUES (430, '150625', '杭锦旗', '150600', 3);
INSERT INTO `sys_region` VALUES (431, '150626', '乌审旗', '150600', 3);
INSERT INTO `sys_region` VALUES (432, '150627', '伊金霍洛旗', '150600', 3);
INSERT INTO `sys_region` VALUES (433, '150700', '呼伦贝尔市', '150000', 2);
INSERT INTO `sys_region` VALUES (434, '150702', '海拉尔区', '150700', 3);
INSERT INTO `sys_region` VALUES (435, '150703', '扎赉诺尔区', '150700', 3);
INSERT INTO `sys_region` VALUES (436, '150721', '阿荣旗', '150700', 3);
INSERT INTO `sys_region` VALUES (437, '150722', '莫力达瓦达斡尔族自治旗', '150700', 3);
INSERT INTO `sys_region` VALUES (438, '150723', '鄂伦春自治旗', '150700', 3);
INSERT INTO `sys_region` VALUES (439, '150724', '鄂温克族自治旗', '150700', 3);
INSERT INTO `sys_region` VALUES (440, '150725', '陈巴尔虎旗', '150700', 3);
INSERT INTO `sys_region` VALUES (441, '150726', '新巴尔虎左旗', '150700', 3);
INSERT INTO `sys_region` VALUES (442, '150727', '新巴尔虎右旗', '150700', 3);
INSERT INTO `sys_region` VALUES (443, '150781', '满洲里市', '150700', 3);
INSERT INTO `sys_region` VALUES (444, '150782', '牙克石市', '150700', 3);
INSERT INTO `sys_region` VALUES (445, '150783', '扎兰屯市', '150700', 3);
INSERT INTO `sys_region` VALUES (446, '150784', '额尔古纳市', '150700', 3);
INSERT INTO `sys_region` VALUES (447, '150785', '根河市', '150700', 3);
INSERT INTO `sys_region` VALUES (448, '150800', '巴彦淖尔市', '150000', 2);
INSERT INTO `sys_region` VALUES (449, '150802', '临河区', '150800', 3);
INSERT INTO `sys_region` VALUES (450, '150821', '五原县', '150800', 3);
INSERT INTO `sys_region` VALUES (451, '150822', '磴口县', '150800', 3);
INSERT INTO `sys_region` VALUES (452, '150823', '乌拉特前旗', '150800', 3);
INSERT INTO `sys_region` VALUES (453, '150824', '乌拉特中旗', '150800', 3);
INSERT INTO `sys_region` VALUES (454, '150825', '乌拉特后旗', '150800', 3);
INSERT INTO `sys_region` VALUES (455, '150826', '杭锦后旗', '150800', 3);
INSERT INTO `sys_region` VALUES (456, '150900', '乌兰察布市', '150000', 2);
INSERT INTO `sys_region` VALUES (457, '150902', '集宁区', '150900', 3);
INSERT INTO `sys_region` VALUES (458, '150921', '卓资县', '150900', 3);
INSERT INTO `sys_region` VALUES (459, '150922', '化德县', '150900', 3);
INSERT INTO `sys_region` VALUES (460, '150923', '商都县', '150900', 3);
INSERT INTO `sys_region` VALUES (461, '150924', '兴和县', '150900', 3);
INSERT INTO `sys_region` VALUES (462, '150925', '凉城县', '150900', 3);
INSERT INTO `sys_region` VALUES (463, '150926', '察哈尔右翼前旗', '150900', 3);
INSERT INTO `sys_region` VALUES (464, '150927', '察哈尔右翼中旗', '150900', 3);
INSERT INTO `sys_region` VALUES (465, '150928', '察哈尔右翼后旗', '150900', 3);
INSERT INTO `sys_region` VALUES (466, '150929', '四子王旗', '150900', 3);
INSERT INTO `sys_region` VALUES (467, '150981', '丰镇市', '150900', 3);
INSERT INTO `sys_region` VALUES (468, '152200', '兴安盟', '150000', 2);
INSERT INTO `sys_region` VALUES (469, '152201', '乌兰浩特市', '152200', 3);
INSERT INTO `sys_region` VALUES (470, '152202', '阿尔山市', '152200', 3);
INSERT INTO `sys_region` VALUES (471, '152221', '科尔沁右翼前旗', '152200', 3);
INSERT INTO `sys_region` VALUES (472, '152222', '科尔沁右翼中旗', '152200', 3);
INSERT INTO `sys_region` VALUES (473, '152223', '扎赉特旗', '152200', 3);
INSERT INTO `sys_region` VALUES (474, '152224', '突泉县', '152200', 3);
INSERT INTO `sys_region` VALUES (475, '152500', '锡林郭勒盟', '150000', 2);
INSERT INTO `sys_region` VALUES (476, '152501', '二连浩特市', '152500', 3);
INSERT INTO `sys_region` VALUES (477, '152502', '锡林浩特市', '152500', 3);
INSERT INTO `sys_region` VALUES (478, '152522', '阿巴嘎旗', '152500', 3);
INSERT INTO `sys_region` VALUES (479, '152523', '苏尼特左旗', '152500', 3);
INSERT INTO `sys_region` VALUES (480, '152524', '苏尼特右旗', '152500', 3);
INSERT INTO `sys_region` VALUES (481, '152525', '东乌珠穆沁旗', '152500', 3);
INSERT INTO `sys_region` VALUES (482, '152526', '西乌珠穆沁旗', '152500', 3);
INSERT INTO `sys_region` VALUES (483, '152527', '太仆寺旗', '152500', 3);
INSERT INTO `sys_region` VALUES (484, '152528', '镶黄旗', '152500', 3);
INSERT INTO `sys_region` VALUES (485, '152529', '正镶白旗', '152500', 3);
INSERT INTO `sys_region` VALUES (486, '152530', '正蓝旗', '152500', 3);
INSERT INTO `sys_region` VALUES (487, '152531', '多伦县', '152500', 3);
INSERT INTO `sys_region` VALUES (488, '152571', '乌拉盖管委会', '152500', 3);
INSERT INTO `sys_region` VALUES (489, '152900', '阿拉善盟', '150000', 2);
INSERT INTO `sys_region` VALUES (490, '152921', '阿拉善左旗', '152900', 3);
INSERT INTO `sys_region` VALUES (491, '152922', '阿拉善右旗', '152900', 3);
INSERT INTO `sys_region` VALUES (492, '152923', '额济纳旗', '152900', 3);
INSERT INTO `sys_region` VALUES (493, '152971', '内蒙古阿拉善高新技术产业开发区', '152900', 3);
INSERT INTO `sys_region` VALUES (494, '210000', '辽宁省', NULL, 1);
INSERT INTO `sys_region` VALUES (495, '210100', '沈阳市', '210000', 2);
INSERT INTO `sys_region` VALUES (496, '210102', '和平区', '210100', 3);
INSERT INTO `sys_region` VALUES (497, '210103', '沈河区', '210100', 3);
INSERT INTO `sys_region` VALUES (498, '210104', '大东区', '210100', 3);
INSERT INTO `sys_region` VALUES (499, '210105', '皇姑区', '210100', 3);
INSERT INTO `sys_region` VALUES (500, '210106', '铁西区', '210100', 3);
INSERT INTO `sys_region` VALUES (501, '210111', '苏家屯区', '210100', 3);
INSERT INTO `sys_region` VALUES (502, '210112', '浑南区', '210100', 3);
INSERT INTO `sys_region` VALUES (503, '210113', '沈北新区', '210100', 3);
INSERT INTO `sys_region` VALUES (504, '210114', '于洪区', '210100', 3);
INSERT INTO `sys_region` VALUES (505, '210115', '辽中区', '210100', 3);
INSERT INTO `sys_region` VALUES (506, '210123', '康平县', '210100', 3);
INSERT INTO `sys_region` VALUES (507, '210124', '法库县', '210100', 3);
INSERT INTO `sys_region` VALUES (508, '210181', '新民市', '210100', 3);
INSERT INTO `sys_region` VALUES (509, '210200', '大连市', '210000', 2);
INSERT INTO `sys_region` VALUES (510, '210202', '中山区', '210200', 3);
INSERT INTO `sys_region` VALUES (511, '210203', '西岗区', '210200', 3);
INSERT INTO `sys_region` VALUES (512, '210204', '沙河口区', '210200', 3);
INSERT INTO `sys_region` VALUES (513, '210211', '甘井子区', '210200', 3);
INSERT INTO `sys_region` VALUES (514, '210212', '旅顺口区', '210200', 3);
INSERT INTO `sys_region` VALUES (515, '210213', '金州区', '210200', 3);
INSERT INTO `sys_region` VALUES (516, '210214', '普兰店区', '210200', 3);
INSERT INTO `sys_region` VALUES (517, '210224', '长海县', '210200', 3);
INSERT INTO `sys_region` VALUES (518, '210281', '瓦房店市', '210200', 3);
INSERT INTO `sys_region` VALUES (519, '210283', '庄河市', '210200', 3);
INSERT INTO `sys_region` VALUES (520, '210300', '鞍山市', '210000', 2);
INSERT INTO `sys_region` VALUES (521, '210302', '铁东区', '210300', 3);
INSERT INTO `sys_region` VALUES (522, '210303', '铁西区', '210300', 3);
INSERT INTO `sys_region` VALUES (523, '210304', '立山区', '210300', 3);
INSERT INTO `sys_region` VALUES (524, '210311', '千山区', '210300', 3);
INSERT INTO `sys_region` VALUES (525, '210321', '台安县', '210300', 3);
INSERT INTO `sys_region` VALUES (526, '210323', '岫岩满族自治县', '210300', 3);
INSERT INTO `sys_region` VALUES (527, '210381', '海城市', '210300', 3);
INSERT INTO `sys_region` VALUES (528, '210400', '抚顺市', '210000', 2);
INSERT INTO `sys_region` VALUES (529, '210402', '新抚区', '210400', 3);
INSERT INTO `sys_region` VALUES (530, '210403', '东洲区', '210400', 3);
INSERT INTO `sys_region` VALUES (531, '210404', '望花区', '210400', 3);
INSERT INTO `sys_region` VALUES (532, '210411', '顺城区', '210400', 3);
INSERT INTO `sys_region` VALUES (533, '210421', '抚顺县', '210400', 3);
INSERT INTO `sys_region` VALUES (534, '210422', '新宾满族自治县', '210400', 3);
INSERT INTO `sys_region` VALUES (535, '210423', '清原满族自治县', '210400', 3);
INSERT INTO `sys_region` VALUES (536, '210500', '本溪市', '210000', 2);
INSERT INTO `sys_region` VALUES (537, '210502', '平山区', '210500', 3);
INSERT INTO `sys_region` VALUES (538, '210503', '溪湖区', '210500', 3);
INSERT INTO `sys_region` VALUES (539, '210504', '明山区', '210500', 3);
INSERT INTO `sys_region` VALUES (540, '210505', '南芬区', '210500', 3);
INSERT INTO `sys_region` VALUES (541, '210521', '本溪满族自治县', '210500', 3);
INSERT INTO `sys_region` VALUES (542, '210522', '桓仁满族自治县', '210500', 3);
INSERT INTO `sys_region` VALUES (543, '210600', '丹东市', '210000', 2);
INSERT INTO `sys_region` VALUES (544, '210602', '元宝区', '210600', 3);
INSERT INTO `sys_region` VALUES (545, '210603', '振兴区', '210600', 3);
INSERT INTO `sys_region` VALUES (546, '210604', '振安区', '210600', 3);
INSERT INTO `sys_region` VALUES (547, '210624', '宽甸满族自治县', '210600', 3);
INSERT INTO `sys_region` VALUES (548, '210681', '东港市', '210600', 3);
INSERT INTO `sys_region` VALUES (549, '210682', '凤城市', '210600', 3);
INSERT INTO `sys_region` VALUES (550, '210700', '锦州市', '210000', 2);
INSERT INTO `sys_region` VALUES (551, '210702', '古塔区', '210700', 3);
INSERT INTO `sys_region` VALUES (552, '210703', '凌河区', '210700', 3);
INSERT INTO `sys_region` VALUES (553, '210711', '太和区', '210700', 3);
INSERT INTO `sys_region` VALUES (554, '210726', '黑山县', '210700', 3);
INSERT INTO `sys_region` VALUES (555, '210727', '义县', '210700', 3);
INSERT INTO `sys_region` VALUES (556, '210781', '凌海市', '210700', 3);
INSERT INTO `sys_region` VALUES (557, '210782', '北镇市', '210700', 3);
INSERT INTO `sys_region` VALUES (558, '210800', '营口市', '210000', 2);
INSERT INTO `sys_region` VALUES (559, '210802', '站前区', '210800', 3);
INSERT INTO `sys_region` VALUES (560, '210803', '西市区', '210800', 3);
INSERT INTO `sys_region` VALUES (561, '210804', '鲅鱼圈区', '210800', 3);
INSERT INTO `sys_region` VALUES (562, '210811', '老边区', '210800', 3);
INSERT INTO `sys_region` VALUES (563, '210881', '盖州市', '210800', 3);
INSERT INTO `sys_region` VALUES (564, '210882', '大石桥市', '210800', 3);
INSERT INTO `sys_region` VALUES (565, '210900', '阜新市', '210000', 2);
INSERT INTO `sys_region` VALUES (566, '210902', '海州区', '210900', 3);
INSERT INTO `sys_region` VALUES (567, '210903', '新邱区', '210900', 3);
INSERT INTO `sys_region` VALUES (568, '210904', '太平区', '210900', 3);
INSERT INTO `sys_region` VALUES (569, '210905', '清河门区', '210900', 3);
INSERT INTO `sys_region` VALUES (570, '210911', '细河区', '210900', 3);
INSERT INTO `sys_region` VALUES (571, '210921', '阜新蒙古族自治县', '210900', 3);
INSERT INTO `sys_region` VALUES (572, '210922', '彰武县', '210900', 3);
INSERT INTO `sys_region` VALUES (573, '211000', '辽阳市', '210000', 2);
INSERT INTO `sys_region` VALUES (574, '211002', '白塔区', '211000', 3);
INSERT INTO `sys_region` VALUES (575, '211003', '文圣区', '211000', 3);
INSERT INTO `sys_region` VALUES (576, '211004', '宏伟区', '211000', 3);
INSERT INTO `sys_region` VALUES (577, '211005', '弓长岭区', '211000', 3);
INSERT INTO `sys_region` VALUES (578, '211011', '太子河区', '211000', 3);
INSERT INTO `sys_region` VALUES (579, '211021', '辽阳县', '211000', 3);
INSERT INTO `sys_region` VALUES (580, '211081', '灯塔市', '211000', 3);
INSERT INTO `sys_region` VALUES (581, '211100', '盘锦市', '210000', 2);
INSERT INTO `sys_region` VALUES (582, '211102', '双台子区', '211100', 3);
INSERT INTO `sys_region` VALUES (583, '211103', '兴隆台区', '211100', 3);
INSERT INTO `sys_region` VALUES (584, '211104', '大洼区', '211100', 3);
INSERT INTO `sys_region` VALUES (585, '211122', '盘山县', '211100', 3);
INSERT INTO `sys_region` VALUES (586, '211200', '铁岭市', '210000', 2);
INSERT INTO `sys_region` VALUES (587, '211202', '银州区', '211200', 3);
INSERT INTO `sys_region` VALUES (588, '211204', '清河区', '211200', 3);
INSERT INTO `sys_region` VALUES (589, '211221', '铁岭县', '211200', 3);
INSERT INTO `sys_region` VALUES (590, '211223', '西丰县', '211200', 3);
INSERT INTO `sys_region` VALUES (591, '211224', '昌图县', '211200', 3);
INSERT INTO `sys_region` VALUES (592, '211281', '调兵山市', '211200', 3);
INSERT INTO `sys_region` VALUES (593, '211282', '开原市', '211200', 3);
INSERT INTO `sys_region` VALUES (594, '211300', '朝阳市', '210000', 2);
INSERT INTO `sys_region` VALUES (595, '211302', '双塔区', '211300', 3);
INSERT INTO `sys_region` VALUES (596, '211303', '龙城区', '211300', 3);
INSERT INTO `sys_region` VALUES (597, '211321', '朝阳县', '211300', 3);
INSERT INTO `sys_region` VALUES (598, '211322', '建平县', '211300', 3);
INSERT INTO `sys_region` VALUES (599, '211324', '喀喇沁左翼蒙古族自治县', '211300', 3);
INSERT INTO `sys_region` VALUES (600, '211381', '北票市', '211300', 3);
INSERT INTO `sys_region` VALUES (601, '211382', '凌源市', '211300', 3);
INSERT INTO `sys_region` VALUES (602, '211400', '葫芦岛市', '210000', 2);
INSERT INTO `sys_region` VALUES (603, '211402', '连山区', '211400', 3);
INSERT INTO `sys_region` VALUES (604, '211403', '龙港区', '211400', 3);
INSERT INTO `sys_region` VALUES (605, '211404', '南票区', '211400', 3);
INSERT INTO `sys_region` VALUES (606, '211421', '绥中县', '211400', 3);
INSERT INTO `sys_region` VALUES (607, '211422', '建昌县', '211400', 3);
INSERT INTO `sys_region` VALUES (608, '211481', '兴城市', '211400', 3);
INSERT INTO `sys_region` VALUES (609, '220000', '吉林省', NULL, 1);
INSERT INTO `sys_region` VALUES (610, '220100', '长春市', '220000', 2);
INSERT INTO `sys_region` VALUES (611, '220102', '南关区', '220100', 3);
INSERT INTO `sys_region` VALUES (612, '220103', '宽城区', '220100', 3);
INSERT INTO `sys_region` VALUES (613, '220104', '朝阳区', '220100', 3);
INSERT INTO `sys_region` VALUES (614, '220105', '二道区', '220100', 3);
INSERT INTO `sys_region` VALUES (615, '220106', '绿园区', '220100', 3);
INSERT INTO `sys_region` VALUES (616, '220112', '双阳区', '220100', 3);
INSERT INTO `sys_region` VALUES (617, '220113', '九台区', '220100', 3);
INSERT INTO `sys_region` VALUES (618, '220122', '农安县', '220100', 3);
INSERT INTO `sys_region` VALUES (619, '220171', '长春经济技术开发区', '220100', 3);
INSERT INTO `sys_region` VALUES (620, '220172', '长春净月高新技术产业开发区', '220100', 3);
INSERT INTO `sys_region` VALUES (621, '220173', '长春高新技术产业开发区', '220100', 3);
INSERT INTO `sys_region` VALUES (622, '220174', '长春汽车经济技术开发区', '220100', 3);
INSERT INTO `sys_region` VALUES (623, '220182', '榆树市', '220100', 3);
INSERT INTO `sys_region` VALUES (624, '220183', '德惠市', '220100', 3);
INSERT INTO `sys_region` VALUES (625, '220184', '公主岭市', '220100', 3);
INSERT INTO `sys_region` VALUES (626, '220200', '吉林市', '220000', 2);
INSERT INTO `sys_region` VALUES (627, '220202', '昌邑区', '220200', 3);
INSERT INTO `sys_region` VALUES (628, '220203', '龙潭区', '220200', 3);
INSERT INTO `sys_region` VALUES (629, '220204', '船营区', '220200', 3);
INSERT INTO `sys_region` VALUES (630, '220211', '丰满区', '220200', 3);
INSERT INTO `sys_region` VALUES (631, '220221', '永吉县', '220200', 3);
INSERT INTO `sys_region` VALUES (632, '220271', '吉林经济开发区', '220200', 3);
INSERT INTO `sys_region` VALUES (633, '220272', '吉林高新技术产业开发区', '220200', 3);
INSERT INTO `sys_region` VALUES (634, '220273', '吉林中国新加坡食品区', '220200', 3);
INSERT INTO `sys_region` VALUES (635, '220281', '蛟河市', '220200', 3);
INSERT INTO `sys_region` VALUES (636, '220282', '桦甸市', '220200', 3);
INSERT INTO `sys_region` VALUES (637, '220283', '舒兰市', '220200', 3);
INSERT INTO `sys_region` VALUES (638, '220284', '磐石市', '220200', 3);
INSERT INTO `sys_region` VALUES (639, '220300', '四平市', '220000', 2);
INSERT INTO `sys_region` VALUES (640, '220302', '铁西区', '220300', 3);
INSERT INTO `sys_region` VALUES (641, '220303', '铁东区', '220300', 3);
INSERT INTO `sys_region` VALUES (642, '220322', '梨树县', '220300', 3);
INSERT INTO `sys_region` VALUES (643, '220323', '伊通满族自治县', '220300', 3);
INSERT INTO `sys_region` VALUES (644, '220382', '双辽市', '220300', 3);
INSERT INTO `sys_region` VALUES (645, '220400', '辽源市', '220000', 2);
INSERT INTO `sys_region` VALUES (646, '220402', '龙山区', '220400', 3);
INSERT INTO `sys_region` VALUES (647, '220403', '西安区', '220400', 3);
INSERT INTO `sys_region` VALUES (648, '220421', '东丰县', '220400', 3);
INSERT INTO `sys_region` VALUES (649, '220422', '东辽县', '220400', 3);
INSERT INTO `sys_region` VALUES (650, '220500', '通化市', '220000', 2);
INSERT INTO `sys_region` VALUES (651, '220502', '东昌区', '220500', 3);
INSERT INTO `sys_region` VALUES (652, '220503', '二道江区', '220500', 3);
INSERT INTO `sys_region` VALUES (653, '220521', '通化县', '220500', 3);
INSERT INTO `sys_region` VALUES (654, '220523', '辉南县', '220500', 3);
INSERT INTO `sys_region` VALUES (655, '220524', '柳河县', '220500', 3);
INSERT INTO `sys_region` VALUES (656, '220581', '梅河口市', '220500', 3);
INSERT INTO `sys_region` VALUES (657, '220582', '集安市', '220500', 3);
INSERT INTO `sys_region` VALUES (658, '220600', '白山市', '220000', 2);
INSERT INTO `sys_region` VALUES (659, '220602', '浑江区', '220600', 3);
INSERT INTO `sys_region` VALUES (660, '220605', '江源区', '220600', 3);
INSERT INTO `sys_region` VALUES (661, '220621', '抚松县', '220600', 3);
INSERT INTO `sys_region` VALUES (662, '220622', '靖宇县', '220600', 3);
INSERT INTO `sys_region` VALUES (663, '220623', '长白朝鲜族自治县', '220600', 3);
INSERT INTO `sys_region` VALUES (664, '220681', '临江市', '220600', 3);
INSERT INTO `sys_region` VALUES (665, '220700', '松原市', '220000', 2);
INSERT INTO `sys_region` VALUES (666, '220702', '宁江区', '220700', 3);
INSERT INTO `sys_region` VALUES (667, '220721', '前郭尔罗斯蒙古族自治县', '220700', 3);
INSERT INTO `sys_region` VALUES (668, '220722', '长岭县', '220700', 3);
INSERT INTO `sys_region` VALUES (669, '220723', '乾安县', '220700', 3);
INSERT INTO `sys_region` VALUES (670, '220771', '吉林松原经济开发区', '220700', 3);
INSERT INTO `sys_region` VALUES (671, '220781', '扶余市', '220700', 3);
INSERT INTO `sys_region` VALUES (672, '220800', '白城市', '220000', 2);
INSERT INTO `sys_region` VALUES (673, '220802', '洮北区', '220800', 3);
INSERT INTO `sys_region` VALUES (674, '220821', '镇赉县', '220800', 3);
INSERT INTO `sys_region` VALUES (675, '220822', '通榆县', '220800', 3);
INSERT INTO `sys_region` VALUES (676, '220871', '吉林白城经济开发区', '220800', 3);
INSERT INTO `sys_region` VALUES (677, '220881', '洮南市', '220800', 3);
INSERT INTO `sys_region` VALUES (678, '220882', '大安市', '220800', 3);
INSERT INTO `sys_region` VALUES (679, '222400', '延边朝鲜族自治州', '220000', 2);
INSERT INTO `sys_region` VALUES (680, '222401', '延吉市', '222400', 3);
INSERT INTO `sys_region` VALUES (681, '222402', '图们市', '222400', 3);
INSERT INTO `sys_region` VALUES (682, '222403', '敦化市', '222400', 3);
INSERT INTO `sys_region` VALUES (683, '222404', '珲春市', '222400', 3);
INSERT INTO `sys_region` VALUES (684, '222405', '龙井市', '222400', 3);
INSERT INTO `sys_region` VALUES (685, '222406', '和龙市', '222400', 3);
INSERT INTO `sys_region` VALUES (686, '222424', '汪清县', '222400', 3);
INSERT INTO `sys_region` VALUES (687, '222426', '安图县', '222400', 3);
INSERT INTO `sys_region` VALUES (688, '230000', '黑龙江省', NULL, 1);
INSERT INTO `sys_region` VALUES (689, '230100', '哈尔滨市', '230000', 2);
INSERT INTO `sys_region` VALUES (690, '230102', '道里区', '230100', 3);
INSERT INTO `sys_region` VALUES (691, '230103', '南岗区', '230100', 3);
INSERT INTO `sys_region` VALUES (692, '230104', '道外区', '230100', 3);
INSERT INTO `sys_region` VALUES (693, '230108', '平房区', '230100', 3);
INSERT INTO `sys_region` VALUES (694, '230109', '松北区', '230100', 3);
INSERT INTO `sys_region` VALUES (695, '230110', '香坊区', '230100', 3);
INSERT INTO `sys_region` VALUES (696, '230111', '呼兰区', '230100', 3);
INSERT INTO `sys_region` VALUES (697, '230112', '阿城区', '230100', 3);
INSERT INTO `sys_region` VALUES (698, '230113', '双城区', '230100', 3);
INSERT INTO `sys_region` VALUES (699, '230123', '依兰县', '230100', 3);
INSERT INTO `sys_region` VALUES (700, '230124', '方正县', '230100', 3);
INSERT INTO `sys_region` VALUES (701, '230125', '宾县', '230100', 3);
INSERT INTO `sys_region` VALUES (702, '230126', '巴彦县', '230100', 3);
INSERT INTO `sys_region` VALUES (703, '230127', '木兰县', '230100', 3);
INSERT INTO `sys_region` VALUES (704, '230128', '通河县', '230100', 3);
INSERT INTO `sys_region` VALUES (705, '230129', '延寿县', '230100', 3);
INSERT INTO `sys_region` VALUES (706, '230183', '尚志市', '230100', 3);
INSERT INTO `sys_region` VALUES (707, '230184', '五常市', '230100', 3);
INSERT INTO `sys_region` VALUES (708, '230200', '齐齐哈尔市', '230000', 2);
INSERT INTO `sys_region` VALUES (709, '230202', '龙沙区', '230200', 3);
INSERT INTO `sys_region` VALUES (710, '230203', '建华区', '230200', 3);
INSERT INTO `sys_region` VALUES (711, '230204', '铁锋区', '230200', 3);
INSERT INTO `sys_region` VALUES (712, '230205', '昂昂溪区', '230200', 3);
INSERT INTO `sys_region` VALUES (713, '230206', '富拉尔基区', '230200', 3);
INSERT INTO `sys_region` VALUES (714, '230207', '碾子山区', '230200', 3);
INSERT INTO `sys_region` VALUES (715, '230208', '梅里斯达斡尔族区', '230200', 3);
INSERT INTO `sys_region` VALUES (716, '230221', '龙江县', '230200', 3);
INSERT INTO `sys_region` VALUES (717, '230223', '依安县', '230200', 3);
INSERT INTO `sys_region` VALUES (718, '230224', '泰来县', '230200', 3);
INSERT INTO `sys_region` VALUES (719, '230225', '甘南县', '230200', 3);
INSERT INTO `sys_region` VALUES (720, '230227', '富裕县', '230200', 3);
INSERT INTO `sys_region` VALUES (721, '230229', '克山县', '230200', 3);
INSERT INTO `sys_region` VALUES (722, '230230', '克东县', '230200', 3);
INSERT INTO `sys_region` VALUES (723, '230231', '拜泉县', '230200', 3);
INSERT INTO `sys_region` VALUES (724, '230281', '讷河市', '230200', 3);
INSERT INTO `sys_region` VALUES (725, '230300', '鸡西市', '230000', 2);
INSERT INTO `sys_region` VALUES (726, '230302', '鸡冠区', '230300', 3);
INSERT INTO `sys_region` VALUES (727, '230303', '恒山区', '230300', 3);
INSERT INTO `sys_region` VALUES (728, '230304', '滴道区', '230300', 3);
INSERT INTO `sys_region` VALUES (729, '230305', '梨树区', '230300', 3);
INSERT INTO `sys_region` VALUES (730, '230306', '城子河区', '230300', 3);
INSERT INTO `sys_region` VALUES (731, '230307', '麻山区', '230300', 3);
INSERT INTO `sys_region` VALUES (732, '230321', '鸡东县', '230300', 3);
INSERT INTO `sys_region` VALUES (733, '230381', '虎林市', '230300', 3);
INSERT INTO `sys_region` VALUES (734, '230382', '密山市', '230300', 3);
INSERT INTO `sys_region` VALUES (735, '230400', '鹤岗市', '230000', 2);
INSERT INTO `sys_region` VALUES (736, '230402', '向阳区', '230400', 3);
INSERT INTO `sys_region` VALUES (737, '230403', '工农区', '230400', 3);
INSERT INTO `sys_region` VALUES (738, '230404', '南山区', '230400', 3);
INSERT INTO `sys_region` VALUES (739, '230405', '兴安区', '230400', 3);
INSERT INTO `sys_region` VALUES (740, '230406', '东山区', '230400', 3);
INSERT INTO `sys_region` VALUES (741, '230407', '兴山区', '230400', 3);
INSERT INTO `sys_region` VALUES (742, '230421', '萝北县', '230400', 3);
INSERT INTO `sys_region` VALUES (743, '230422', '绥滨县', '230400', 3);
INSERT INTO `sys_region` VALUES (744, '230500', '双鸭山市', '230000', 2);
INSERT INTO `sys_region` VALUES (745, '230502', '尖山区', '230500', 3);
INSERT INTO `sys_region` VALUES (746, '230503', '岭东区', '230500', 3);
INSERT INTO `sys_region` VALUES (747, '230505', '四方台区', '230500', 3);
INSERT INTO `sys_region` VALUES (748, '230506', '宝山区', '230500', 3);
INSERT INTO `sys_region` VALUES (749, '230521', '集贤县', '230500', 3);
INSERT INTO `sys_region` VALUES (750, '230522', '友谊县', '230500', 3);
INSERT INTO `sys_region` VALUES (751, '230523', '宝清县', '230500', 3);
INSERT INTO `sys_region` VALUES (752, '230524', '饶河县', '230500', 3);
INSERT INTO `sys_region` VALUES (753, '230600', '大庆市', '230000', 2);
INSERT INTO `sys_region` VALUES (754, '230602', '萨尔图区', '230600', 3);
INSERT INTO `sys_region` VALUES (755, '230603', '龙凤区', '230600', 3);
INSERT INTO `sys_region` VALUES (756, '230604', '让胡路区', '230600', 3);
INSERT INTO `sys_region` VALUES (757, '230605', '红岗区', '230600', 3);
INSERT INTO `sys_region` VALUES (758, '230606', '大同区', '230600', 3);
INSERT INTO `sys_region` VALUES (759, '230621', '肇州县', '230600', 3);
INSERT INTO `sys_region` VALUES (760, '230622', '肇源县', '230600', 3);
INSERT INTO `sys_region` VALUES (761, '230623', '林甸县', '230600', 3);
INSERT INTO `sys_region` VALUES (762, '230624', '杜尔伯特蒙古族自治县', '230600', 3);
INSERT INTO `sys_region` VALUES (763, '230671', '大庆高新技术产业开发区', '230600', 3);
INSERT INTO `sys_region` VALUES (764, '230700', '伊春市', '230000', 2);
INSERT INTO `sys_region` VALUES (765, '230717', '伊美区', '230700', 3);
INSERT INTO `sys_region` VALUES (766, '230718', '乌翠区', '230700', 3);
INSERT INTO `sys_region` VALUES (767, '230719', '友好区', '230700', 3);
INSERT INTO `sys_region` VALUES (768, '230722', '嘉荫县', '230700', 3);
INSERT INTO `sys_region` VALUES (769, '230723', '汤旺县', '230700', 3);
INSERT INTO `sys_region` VALUES (770, '230724', '丰林县', '230700', 3);
INSERT INTO `sys_region` VALUES (771, '230725', '大箐山县', '230700', 3);
INSERT INTO `sys_region` VALUES (772, '230726', '南岔县', '230700', 3);
INSERT INTO `sys_region` VALUES (773, '230751', '金林区', '230700', 3);
INSERT INTO `sys_region` VALUES (774, '230781', '铁力市', '230700', 3);
INSERT INTO `sys_region` VALUES (775, '230800', '佳木斯市', '230000', 2);
INSERT INTO `sys_region` VALUES (776, '230803', '向阳区', '230800', 3);
INSERT INTO `sys_region` VALUES (777, '230804', '前进区', '230800', 3);
INSERT INTO `sys_region` VALUES (778, '230805', '东风区', '230800', 3);
INSERT INTO `sys_region` VALUES (779, '230811', '郊区', '230800', 3);
INSERT INTO `sys_region` VALUES (780, '230822', '桦南县', '230800', 3);
INSERT INTO `sys_region` VALUES (781, '230826', '桦川县', '230800', 3);
INSERT INTO `sys_region` VALUES (782, '230828', '汤原县', '230800', 3);
INSERT INTO `sys_region` VALUES (783, '230881', '同江市', '230800', 3);
INSERT INTO `sys_region` VALUES (784, '230882', '富锦市', '230800', 3);
INSERT INTO `sys_region` VALUES (785, '230883', '抚远市', '230800', 3);
INSERT INTO `sys_region` VALUES (786, '230900', '七台河市', '230000', 2);
INSERT INTO `sys_region` VALUES (787, '230902', '新兴区', '230900', 3);
INSERT INTO `sys_region` VALUES (788, '230903', '桃山区', '230900', 3);
INSERT INTO `sys_region` VALUES (789, '230904', '茄子河区', '230900', 3);
INSERT INTO `sys_region` VALUES (790, '230921', '勃利县', '230900', 3);
INSERT INTO `sys_region` VALUES (791, '231000', '牡丹江市', '230000', 2);
INSERT INTO `sys_region` VALUES (792, '231002', '东安区', '231000', 3);
INSERT INTO `sys_region` VALUES (793, '231003', '阳明区', '231000', 3);
INSERT INTO `sys_region` VALUES (794, '231004', '爱民区', '231000', 3);
INSERT INTO `sys_region` VALUES (795, '231005', '西安区', '231000', 3);
INSERT INTO `sys_region` VALUES (796, '231025', '林口县', '231000', 3);
INSERT INTO `sys_region` VALUES (797, '231071', '牡丹江经济技术开发区', '231000', 3);
INSERT INTO `sys_region` VALUES (798, '231081', '绥芬河市', '231000', 3);
INSERT INTO `sys_region` VALUES (799, '231083', '海林市', '231000', 3);
INSERT INTO `sys_region` VALUES (800, '231084', '宁安市', '231000', 3);
INSERT INTO `sys_region` VALUES (801, '231085', '穆棱市', '231000', 3);
INSERT INTO `sys_region` VALUES (802, '231086', '东宁市', '231000', 3);
INSERT INTO `sys_region` VALUES (803, '231100', '黑河市', '230000', 2);
INSERT INTO `sys_region` VALUES (804, '231102', '爱辉区', '231100', 3);
INSERT INTO `sys_region` VALUES (805, '231123', '逊克县', '231100', 3);
INSERT INTO `sys_region` VALUES (806, '231124', '孙吴县', '231100', 3);
INSERT INTO `sys_region` VALUES (807, '231181', '北安市', '231100', 3);
INSERT INTO `sys_region` VALUES (808, '231182', '五大连池市', '231100', 3);
INSERT INTO `sys_region` VALUES (809, '231183', '嫩江市', '231100', 3);
INSERT INTO `sys_region` VALUES (810, '231200', '绥化市', '230000', 2);
INSERT INTO `sys_region` VALUES (811, '231202', '北林区', '231200', 3);
INSERT INTO `sys_region` VALUES (812, '231221', '望奎县', '231200', 3);
INSERT INTO `sys_region` VALUES (813, '231222', '兰西县', '231200', 3);
INSERT INTO `sys_region` VALUES (814, '231223', '青冈县', '231200', 3);
INSERT INTO `sys_region` VALUES (815, '231224', '庆安县', '231200', 3);
INSERT INTO `sys_region` VALUES (816, '231225', '明水县', '231200', 3);
INSERT INTO `sys_region` VALUES (817, '231226', '绥棱县', '231200', 3);
INSERT INTO `sys_region` VALUES (818, '231281', '安达市', '231200', 3);
INSERT INTO `sys_region` VALUES (819, '231282', '肇东市', '231200', 3);
INSERT INTO `sys_region` VALUES (820, '231283', '海伦市', '231200', 3);
INSERT INTO `sys_region` VALUES (821, '232700', '大兴安岭地区', '230000', 2);
INSERT INTO `sys_region` VALUES (822, '232701', '漠河市', '232700', 3);
INSERT INTO `sys_region` VALUES (823, '232721', '呼玛县', '232700', 3);
INSERT INTO `sys_region` VALUES (824, '232722', '塔河县', '232700', 3);
INSERT INTO `sys_region` VALUES (825, '232761', '加格达奇区', '232700', 3);
INSERT INTO `sys_region` VALUES (826, '232762', '松岭区', '232700', 3);
INSERT INTO `sys_region` VALUES (827, '232763', '新林区', '232700', 3);
INSERT INTO `sys_region` VALUES (828, '232764', '呼中区', '232700', 3);
INSERT INTO `sys_region` VALUES (829, '310000', '上海', NULL, 1);
INSERT INTO `sys_region` VALUES (830, '310100', '上海市', '310000', 2);
INSERT INTO `sys_region` VALUES (831, '310101', '黄浦区', '310100', 3);
INSERT INTO `sys_region` VALUES (832, '310104', '徐汇区', '310100', 3);
INSERT INTO `sys_region` VALUES (833, '310105', '长宁区', '310100', 3);
INSERT INTO `sys_region` VALUES (834, '310106', '静安区', '310100', 3);
INSERT INTO `sys_region` VALUES (835, '310107', '普陀区', '310100', 3);
INSERT INTO `sys_region` VALUES (836, '310109', '虹口区', '310100', 3);
INSERT INTO `sys_region` VALUES (837, '310110', '杨浦区', '310100', 3);
INSERT INTO `sys_region` VALUES (838, '310112', '闵行区', '310100', 3);
INSERT INTO `sys_region` VALUES (839, '310113', '宝山区', '310100', 3);
INSERT INTO `sys_region` VALUES (840, '310114', '嘉定区', '310100', 3);
INSERT INTO `sys_region` VALUES (841, '310115', '浦东新区', '310100', 3);
INSERT INTO `sys_region` VALUES (842, '310116', '金山区', '310100', 3);
INSERT INTO `sys_region` VALUES (843, '310117', '松江区', '310100', 3);
INSERT INTO `sys_region` VALUES (844, '310118', '青浦区', '310100', 3);
INSERT INTO `sys_region` VALUES (845, '310120', '奉贤区', '310100', 3);
INSERT INTO `sys_region` VALUES (846, '310151', '崇明区', '310100', 3);
INSERT INTO `sys_region` VALUES (847, '320000', '江苏省', NULL, 1);
INSERT INTO `sys_region` VALUES (848, '320100', '南京市', '320000', 2);
INSERT INTO `sys_region` VALUES (849, '320102', '玄武区', '320100', 3);
INSERT INTO `sys_region` VALUES (850, '320104', '秦淮区', '320100', 3);
INSERT INTO `sys_region` VALUES (851, '320105', '建邺区', '320100', 3);
INSERT INTO `sys_region` VALUES (852, '320106', '鼓楼区', '320100', 3);
INSERT INTO `sys_region` VALUES (853, '320111', '浦口区', '320100', 3);
INSERT INTO `sys_region` VALUES (854, '320113', '栖霞区', '320100', 3);
INSERT INTO `sys_region` VALUES (855, '320114', '雨花台区', '320100', 3);
INSERT INTO `sys_region` VALUES (856, '320115', '江宁区', '320100', 3);
INSERT INTO `sys_region` VALUES (857, '320116', '六合区', '320100', 3);
INSERT INTO `sys_region` VALUES (858, '320117', '溧水区', '320100', 3);
INSERT INTO `sys_region` VALUES (859, '320118', '高淳区', '320100', 3);
INSERT INTO `sys_region` VALUES (860, '320200', '无锡市', '320000', 2);
INSERT INTO `sys_region` VALUES (861, '320205', '锡山区', '320200', 3);
INSERT INTO `sys_region` VALUES (862, '320206', '惠山区', '320200', 3);
INSERT INTO `sys_region` VALUES (863, '320211', '滨湖区', '320200', 3);
INSERT INTO `sys_region` VALUES (864, '320213', '梁溪区', '320200', 3);
INSERT INTO `sys_region` VALUES (865, '320214', '新吴区', '320200', 3);
INSERT INTO `sys_region` VALUES (866, '320281', '江阴市', '320200', 3);
INSERT INTO `sys_region` VALUES (867, '320282', '宜兴市', '320200', 3);
INSERT INTO `sys_region` VALUES (868, '320300', '徐州市', '320000', 2);
INSERT INTO `sys_region` VALUES (869, '320302', '鼓楼区', '320300', 3);
INSERT INTO `sys_region` VALUES (870, '320303', '云龙区', '320300', 3);
INSERT INTO `sys_region` VALUES (871, '320305', '贾汪区', '320300', 3);
INSERT INTO `sys_region` VALUES (872, '320311', '泉山区', '320300', 3);
INSERT INTO `sys_region` VALUES (873, '320312', '铜山区', '320300', 3);
INSERT INTO `sys_region` VALUES (874, '320321', '丰县', '320300', 3);
INSERT INTO `sys_region` VALUES (875, '320322', '沛县', '320300', 3);
INSERT INTO `sys_region` VALUES (876, '320324', '睢宁县', '320300', 3);
INSERT INTO `sys_region` VALUES (877, '320371', '徐州经济技术开发区', '320300', 3);
INSERT INTO `sys_region` VALUES (878, '320381', '新沂市', '320300', 3);
INSERT INTO `sys_region` VALUES (879, '320382', '邳州市', '320300', 3);
INSERT INTO `sys_region` VALUES (880, '320400', '常州市', '320000', 2);
INSERT INTO `sys_region` VALUES (881, '320402', '天宁区', '320400', 3);
INSERT INTO `sys_region` VALUES (882, '320404', '钟楼区', '320400', 3);
INSERT INTO `sys_region` VALUES (883, '320411', '新北区', '320400', 3);
INSERT INTO `sys_region` VALUES (884, '320412', '武进区', '320400', 3);
INSERT INTO `sys_region` VALUES (885, '320413', '金坛区', '320400', 3);
INSERT INTO `sys_region` VALUES (886, '320481', '溧阳市', '320400', 3);
INSERT INTO `sys_region` VALUES (887, '320500', '苏州市', '320000', 2);
INSERT INTO `sys_region` VALUES (888, '320505', '虎丘区', '320500', 3);
INSERT INTO `sys_region` VALUES (889, '320506', '吴中区', '320500', 3);
INSERT INTO `sys_region` VALUES (890, '320507', '相城区', '320500', 3);
INSERT INTO `sys_region` VALUES (891, '320508', '姑苏区', '320500', 3);
INSERT INTO `sys_region` VALUES (892, '320509', '吴江区', '320500', 3);
INSERT INTO `sys_region` VALUES (893, '320571', '苏州工业园区', '320500', 3);
INSERT INTO `sys_region` VALUES (894, '320581', '常熟市', '320500', 3);
INSERT INTO `sys_region` VALUES (895, '320582', '张家港市', '320500', 3);
INSERT INTO `sys_region` VALUES (896, '320583', '昆山市', '320500', 3);
INSERT INTO `sys_region` VALUES (897, '320585', '太仓市', '320500', 3);
INSERT INTO `sys_region` VALUES (898, '320600', '南通市', '320000', 2);
INSERT INTO `sys_region` VALUES (899, '320612', '通州区', '320600', 3);
INSERT INTO `sys_region` VALUES (900, '320613', '崇川区', '320600', 3);
INSERT INTO `sys_region` VALUES (901, '320614', '海门区', '320600', 3);
INSERT INTO `sys_region` VALUES (902, '320623', '如东县', '320600', 3);
INSERT INTO `sys_region` VALUES (903, '320671', '南通经济技术开发区', '320600', 3);
INSERT INTO `sys_region` VALUES (904, '320681', '启东市', '320600', 3);
INSERT INTO `sys_region` VALUES (905, '320682', '如皋市', '320600', 3);
INSERT INTO `sys_region` VALUES (906, '320685', '海安市', '320600', 3);
INSERT INTO `sys_region` VALUES (907, '320700', '连云港市', '320000', 2);
INSERT INTO `sys_region` VALUES (908, '320703', '连云区', '320700', 3);
INSERT INTO `sys_region` VALUES (909, '320706', '海州区', '320700', 3);
INSERT INTO `sys_region` VALUES (910, '320707', '赣榆区', '320700', 3);
INSERT INTO `sys_region` VALUES (911, '320722', '东海县', '320700', 3);
INSERT INTO `sys_region` VALUES (912, '320723', '灌云县', '320700', 3);
INSERT INTO `sys_region` VALUES (913, '320724', '灌南县', '320700', 3);
INSERT INTO `sys_region` VALUES (914, '320771', '连云港经济技术开发区', '320700', 3);
INSERT INTO `sys_region` VALUES (915, '320772', '连云港高新技术产业开发区', '320700', 3);
INSERT INTO `sys_region` VALUES (916, '320800', '淮安市', '320000', 2);
INSERT INTO `sys_region` VALUES (917, '320803', '淮安区', '320800', 3);
INSERT INTO `sys_region` VALUES (918, '320804', '淮阴区', '320800', 3);
INSERT INTO `sys_region` VALUES (919, '320812', '清江浦区', '320800', 3);
INSERT INTO `sys_region` VALUES (920, '320813', '洪泽区', '320800', 3);
INSERT INTO `sys_region` VALUES (921, '320826', '涟水县', '320800', 3);
INSERT INTO `sys_region` VALUES (922, '320830', '盱眙县', '320800', 3);
INSERT INTO `sys_region` VALUES (923, '320831', '金湖县', '320800', 3);
INSERT INTO `sys_region` VALUES (924, '320871', '淮安经济技术开发区', '320800', 3);
INSERT INTO `sys_region` VALUES (925, '320900', '盐城市', '320000', 2);
INSERT INTO `sys_region` VALUES (926, '320902', '亭湖区', '320900', 3);
INSERT INTO `sys_region` VALUES (927, '320903', '盐都区', '320900', 3);
INSERT INTO `sys_region` VALUES (928, '320904', '大丰区', '320900', 3);
INSERT INTO `sys_region` VALUES (929, '320921', '响水县', '320900', 3);
INSERT INTO `sys_region` VALUES (930, '320922', '滨海县', '320900', 3);
INSERT INTO `sys_region` VALUES (931, '320923', '阜宁县', '320900', 3);
INSERT INTO `sys_region` VALUES (932, '320924', '射阳县', '320900', 3);
INSERT INTO `sys_region` VALUES (933, '320925', '建湖县', '320900', 3);
INSERT INTO `sys_region` VALUES (934, '320971', '盐城经济技术开发区', '320900', 3);
INSERT INTO `sys_region` VALUES (935, '320981', '东台市', '320900', 3);
INSERT INTO `sys_region` VALUES (936, '321000', '扬州市', '320000', 2);
INSERT INTO `sys_region` VALUES (937, '321002', '广陵区', '321000', 3);
INSERT INTO `sys_region` VALUES (938, '321003', '邗江区', '321000', 3);
INSERT INTO `sys_region` VALUES (939, '321012', '江都区', '321000', 3);
INSERT INTO `sys_region` VALUES (940, '321023', '宝应县', '321000', 3);
INSERT INTO `sys_region` VALUES (941, '321071', '扬州经济技术开发区', '321000', 3);
INSERT INTO `sys_region` VALUES (942, '321081', '仪征市', '321000', 3);
INSERT INTO `sys_region` VALUES (943, '321084', '高邮市', '321000', 3);
INSERT INTO `sys_region` VALUES (944, '321100', '镇江市', '320000', 2);
INSERT INTO `sys_region` VALUES (945, '321102', '京口区', '321100', 3);
INSERT INTO `sys_region` VALUES (946, '321111', '润州区', '321100', 3);
INSERT INTO `sys_region` VALUES (947, '321112', '丹徒区', '321100', 3);
INSERT INTO `sys_region` VALUES (948, '321171', '镇江新区', '321100', 3);
INSERT INTO `sys_region` VALUES (949, '321181', '丹阳市', '321100', 3);
INSERT INTO `sys_region` VALUES (950, '321182', '扬中市', '321100', 3);
INSERT INTO `sys_region` VALUES (951, '321183', '句容市', '321100', 3);
INSERT INTO `sys_region` VALUES (952, '321200', '泰州市', '320000', 2);
INSERT INTO `sys_region` VALUES (953, '321202', '海陵区', '321200', 3);
INSERT INTO `sys_region` VALUES (954, '321203', '高港区', '321200', 3);
INSERT INTO `sys_region` VALUES (955, '321204', '姜堰区', '321200', 3);
INSERT INTO `sys_region` VALUES (956, '321271', '泰州医药高新技术产业开发区', '321200', 3);
INSERT INTO `sys_region` VALUES (957, '321281', '兴化市', '321200', 3);
INSERT INTO `sys_region` VALUES (958, '321282', '靖江市', '321200', 3);
INSERT INTO `sys_region` VALUES (959, '321283', '泰兴市', '321200', 3);
INSERT INTO `sys_region` VALUES (960, '321300', '宿迁市', '320000', 2);
INSERT INTO `sys_region` VALUES (961, '321302', '宿城区', '321300', 3);
INSERT INTO `sys_region` VALUES (962, '321311', '宿豫区', '321300', 3);
INSERT INTO `sys_region` VALUES (963, '321322', '沭阳县', '321300', 3);
INSERT INTO `sys_region` VALUES (964, '321323', '泗阳县', '321300', 3);
INSERT INTO `sys_region` VALUES (965, '321324', '泗洪县', '321300', 3);
INSERT INTO `sys_region` VALUES (966, '321371', '宿迁经济技术开发区', '321300', 3);
INSERT INTO `sys_region` VALUES (967, '330000', '浙江省', NULL, 1);
INSERT INTO `sys_region` VALUES (968, '330100', '杭州市', '330000', 2);
INSERT INTO `sys_region` VALUES (969, '330102', '上城区', '330100', 3);
INSERT INTO `sys_region` VALUES (970, '330105', '拱墅区', '330100', 3);
INSERT INTO `sys_region` VALUES (971, '330106', '西湖区', '330100', 3);
INSERT INTO `sys_region` VALUES (972, '330108', '滨江区', '330100', 3);
INSERT INTO `sys_region` VALUES (973, '330109', '萧山区', '330100', 3);
INSERT INTO `sys_region` VALUES (974, '330110', '余杭区', '330100', 3);
INSERT INTO `sys_region` VALUES (975, '330111', '富阳区', '330100', 3);
INSERT INTO `sys_region` VALUES (976, '330112', '临安区', '330100', 3);
INSERT INTO `sys_region` VALUES (977, '330113', '临平区', '330100', 3);
INSERT INTO `sys_region` VALUES (978, '330114', '钱塘区', '330100', 3);
INSERT INTO `sys_region` VALUES (979, '330122', '桐庐县', '330100', 3);
INSERT INTO `sys_region` VALUES (980, '330127', '淳安县', '330100', 3);
INSERT INTO `sys_region` VALUES (981, '330182', '建德市', '330100', 3);
INSERT INTO `sys_region` VALUES (982, '330200', '宁波市', '330000', 2);
INSERT INTO `sys_region` VALUES (983, '330203', '海曙区', '330200', 3);
INSERT INTO `sys_region` VALUES (984, '330205', '江北区', '330200', 3);
INSERT INTO `sys_region` VALUES (985, '330206', '北仑区', '330200', 3);
INSERT INTO `sys_region` VALUES (986, '330211', '镇海区', '330200', 3);
INSERT INTO `sys_region` VALUES (987, '330212', '鄞州区', '330200', 3);
INSERT INTO `sys_region` VALUES (988, '330213', '奉化区', '330200', 3);
INSERT INTO `sys_region` VALUES (989, '330225', '象山县', '330200', 3);
INSERT INTO `sys_region` VALUES (990, '330226', '宁海县', '330200', 3);
INSERT INTO `sys_region` VALUES (991, '330281', '余姚市', '330200', 3);
INSERT INTO `sys_region` VALUES (992, '330282', '慈溪市', '330200', 3);
INSERT INTO `sys_region` VALUES (993, '330300', '温州市', '330000', 2);
INSERT INTO `sys_region` VALUES (994, '330302', '鹿城区', '330300', 3);
INSERT INTO `sys_region` VALUES (995, '330303', '龙湾区', '330300', 3);
INSERT INTO `sys_region` VALUES (996, '330304', '瓯海区', '330300', 3);
INSERT INTO `sys_region` VALUES (997, '330305', '洞头区', '330300', 3);
INSERT INTO `sys_region` VALUES (998, '330324', '永嘉县', '330300', 3);
INSERT INTO `sys_region` VALUES (999, '330326', '平阳县', '330300', 3);
INSERT INTO `sys_region` VALUES (1000, '330327', '苍南县', '330300', 3);
INSERT INTO `sys_region` VALUES (1001, '330328', '文成县', '330300', 3);
INSERT INTO `sys_region` VALUES (1002, '330329', '泰顺县', '330300', 3);
INSERT INTO `sys_region` VALUES (1003, '330381', '瑞安市', '330300', 3);
INSERT INTO `sys_region` VALUES (1004, '330382', '乐清市', '330300', 3);
INSERT INTO `sys_region` VALUES (1005, '330383', '龙港市', '330300', 3);
INSERT INTO `sys_region` VALUES (1006, '330400', '嘉兴市', '330000', 2);
INSERT INTO `sys_region` VALUES (1007, '330402', '南湖区', '330400', 3);
INSERT INTO `sys_region` VALUES (1008, '330411', '秀洲区', '330400', 3);
INSERT INTO `sys_region` VALUES (1009, '330421', '嘉善县', '330400', 3);
INSERT INTO `sys_region` VALUES (1010, '330424', '海盐县', '330400', 3);
INSERT INTO `sys_region` VALUES (1011, '330481', '海宁市', '330400', 3);
INSERT INTO `sys_region` VALUES (1012, '330482', '平湖市', '330400', 3);
INSERT INTO `sys_region` VALUES (1013, '330483', '桐乡市', '330400', 3);
INSERT INTO `sys_region` VALUES (1014, '330500', '湖州市', '330000', 2);
INSERT INTO `sys_region` VALUES (1015, '330502', '吴兴区', '330500', 3);
INSERT INTO `sys_region` VALUES (1016, '330503', '南浔区', '330500', 3);
INSERT INTO `sys_region` VALUES (1017, '330521', '德清县', '330500', 3);
INSERT INTO `sys_region` VALUES (1018, '330522', '长兴县', '330500', 3);
INSERT INTO `sys_region` VALUES (1019, '330523', '安吉县', '330500', 3);
INSERT INTO `sys_region` VALUES (1020, '330600', '绍兴市', '330000', 2);
INSERT INTO `sys_region` VALUES (1021, '330602', '越城区', '330600', 3);
INSERT INTO `sys_region` VALUES (1022, '330603', '柯桥区', '330600', 3);
INSERT INTO `sys_region` VALUES (1023, '330604', '上虞区', '330600', 3);
INSERT INTO `sys_region` VALUES (1024, '330624', '新昌县', '330600', 3);
INSERT INTO `sys_region` VALUES (1025, '330681', '诸暨市', '330600', 3);
INSERT INTO `sys_region` VALUES (1026, '330683', '嵊州市', '330600', 3);
INSERT INTO `sys_region` VALUES (1027, '330700', '金华市', '330000', 2);
INSERT INTO `sys_region` VALUES (1028, '330702', '婺城区', '330700', 3);
INSERT INTO `sys_region` VALUES (1029, '330703', '金东区', '330700', 3);
INSERT INTO `sys_region` VALUES (1030, '330723', '武义县', '330700', 3);
INSERT INTO `sys_region` VALUES (1031, '330726', '浦江县', '330700', 3);
INSERT INTO `sys_region` VALUES (1032, '330727', '磐安县', '330700', 3);
INSERT INTO `sys_region` VALUES (1033, '330781', '兰溪市', '330700', 3);
INSERT INTO `sys_region` VALUES (1034, '330782', '义乌市', '330700', 3);
INSERT INTO `sys_region` VALUES (1035, '330783', '东阳市', '330700', 3);
INSERT INTO `sys_region` VALUES (1036, '330784', '永康市', '330700', 3);
INSERT INTO `sys_region` VALUES (1037, '330800', '衢州市', '330000', 2);
INSERT INTO `sys_region` VALUES (1038, '330802', '柯城区', '330800', 3);
INSERT INTO `sys_region` VALUES (1039, '330803', '衢江区', '330800', 3);
INSERT INTO `sys_region` VALUES (1040, '330822', '常山县', '330800', 3);
INSERT INTO `sys_region` VALUES (1041, '330824', '开化县', '330800', 3);
INSERT INTO `sys_region` VALUES (1042, '330825', '龙游县', '330800', 3);
INSERT INTO `sys_region` VALUES (1043, '330881', '江山市', '330800', 3);
INSERT INTO `sys_region` VALUES (1044, '330900', '舟山市', '330000', 2);
INSERT INTO `sys_region` VALUES (1045, '330902', '定海区', '330900', 3);
INSERT INTO `sys_region` VALUES (1046, '330903', '普陀区', '330900', 3);
INSERT INTO `sys_region` VALUES (1047, '330921', '岱山县', '330900', 3);
INSERT INTO `sys_region` VALUES (1048, '330922', '嵊泗县', '330900', 3);
INSERT INTO `sys_region` VALUES (1049, '331000', '台州市', '330000', 2);
INSERT INTO `sys_region` VALUES (1050, '331002', '椒江区', '331000', 3);
INSERT INTO `sys_region` VALUES (1051, '331003', '黄岩区', '331000', 3);
INSERT INTO `sys_region` VALUES (1052, '331004', '路桥区', '331000', 3);
INSERT INTO `sys_region` VALUES (1053, '331022', '三门县', '331000', 3);
INSERT INTO `sys_region` VALUES (1054, '331023', '天台县', '331000', 3);
INSERT INTO `sys_region` VALUES (1055, '331024', '仙居县', '331000', 3);
INSERT INTO `sys_region` VALUES (1056, '331081', '温岭市', '331000', 3);
INSERT INTO `sys_region` VALUES (1057, '331082', '临海市', '331000', 3);
INSERT INTO `sys_region` VALUES (1058, '331083', '玉环市', '331000', 3);
INSERT INTO `sys_region` VALUES (1059, '331100', '丽水市', '330000', 2);
INSERT INTO `sys_region` VALUES (1060, '331102', '莲都区', '331100', 3);
INSERT INTO `sys_region` VALUES (1061, '331121', '青田县', '331100', 3);
INSERT INTO `sys_region` VALUES (1062, '331122', '缙云县', '331100', 3);
INSERT INTO `sys_region` VALUES (1063, '331123', '遂昌县', '331100', 3);
INSERT INTO `sys_region` VALUES (1064, '331124', '松阳县', '331100', 3);
INSERT INTO `sys_region` VALUES (1065, '331125', '云和县', '331100', 3);
INSERT INTO `sys_region` VALUES (1066, '331126', '庆元县', '331100', 3);
INSERT INTO `sys_region` VALUES (1067, '331127', '景宁畲族自治县', '331100', 3);
INSERT INTO `sys_region` VALUES (1068, '331181', '龙泉市', '331100', 3);
INSERT INTO `sys_region` VALUES (1069, '340000', '安徽省', NULL, 1);
INSERT INTO `sys_region` VALUES (1070, '340100', '合肥市', '340000', 2);
INSERT INTO `sys_region` VALUES (1071, '340102', '瑶海区', '340100', 3);
INSERT INTO `sys_region` VALUES (1072, '340103', '庐阳区', '340100', 3);
INSERT INTO `sys_region` VALUES (1073, '340104', '蜀山区', '340100', 3);
INSERT INTO `sys_region` VALUES (1074, '340111', '包河区', '340100', 3);
INSERT INTO `sys_region` VALUES (1075, '340121', '长丰县', '340100', 3);
INSERT INTO `sys_region` VALUES (1076, '340122', '肥东县', '340100', 3);
INSERT INTO `sys_region` VALUES (1077, '340123', '肥西县', '340100', 3);
INSERT INTO `sys_region` VALUES (1078, '340124', '庐江县', '340100', 3);
INSERT INTO `sys_region` VALUES (1079, '340171', '合肥高新技术产业开发区', '340100', 3);
INSERT INTO `sys_region` VALUES (1080, '340172', '合肥经济技术开发区', '340100', 3);
INSERT INTO `sys_region` VALUES (1081, '340173', '合肥新站高新技术产业开发区', '340100', 3);
INSERT INTO `sys_region` VALUES (1082, '340181', '巢湖市', '340100', 3);
INSERT INTO `sys_region` VALUES (1083, '340200', '芜湖市', '340000', 2);
INSERT INTO `sys_region` VALUES (1084, '340202', '镜湖区', '340200', 3);
INSERT INTO `sys_region` VALUES (1085, '340207', '鸠江区', '340200', 3);
INSERT INTO `sys_region` VALUES (1086, '340209', '弋江区', '340200', 3);
INSERT INTO `sys_region` VALUES (1087, '340210', '湾沚区', '340200', 3);
INSERT INTO `sys_region` VALUES (1088, '340212', '繁昌区', '340200', 3);
INSERT INTO `sys_region` VALUES (1089, '340223', '南陵县', '340200', 3);
INSERT INTO `sys_region` VALUES (1090, '340271', '芜湖经济技术开发区', '340200', 3);
INSERT INTO `sys_region` VALUES (1091, '340272', '安徽芜湖三山经济开发区', '340200', 3);
INSERT INTO `sys_region` VALUES (1092, '340281', '无为市', '340200', 3);
INSERT INTO `sys_region` VALUES (1093, '340300', '蚌埠市', '340000', 2);
INSERT INTO `sys_region` VALUES (1094, '340302', '龙子湖区', '340300', 3);
INSERT INTO `sys_region` VALUES (1095, '340303', '蚌山区', '340300', 3);
INSERT INTO `sys_region` VALUES (1096, '340304', '禹会区', '340300', 3);
INSERT INTO `sys_region` VALUES (1097, '340311', '淮上区', '340300', 3);
INSERT INTO `sys_region` VALUES (1098, '340321', '怀远县', '340300', 3);
INSERT INTO `sys_region` VALUES (1099, '340322', '五河县', '340300', 3);
INSERT INTO `sys_region` VALUES (1100, '340323', '固镇县', '340300', 3);
INSERT INTO `sys_region` VALUES (1101, '340371', '蚌埠市高新技术开发区', '340300', 3);
INSERT INTO `sys_region` VALUES (1102, '340372', '蚌埠市经济开发区', '340300', 3);
INSERT INTO `sys_region` VALUES (1103, '340400', '淮南市', '340000', 2);
INSERT INTO `sys_region` VALUES (1104, '340402', '大通区', '340400', 3);
INSERT INTO `sys_region` VALUES (1105, '340403', '田家庵区', '340400', 3);
INSERT INTO `sys_region` VALUES (1106, '340404', '谢家集区', '340400', 3);
INSERT INTO `sys_region` VALUES (1107, '340405', '八公山区', '340400', 3);
INSERT INTO `sys_region` VALUES (1108, '340406', '潘集区', '340400', 3);
INSERT INTO `sys_region` VALUES (1109, '340421', '凤台县', '340400', 3);
INSERT INTO `sys_region` VALUES (1110, '340422', '寿县', '340400', 3);
INSERT INTO `sys_region` VALUES (1111, '340500', '马鞍山市', '340000', 2);
INSERT INTO `sys_region` VALUES (1112, '340503', '花山区', '340500', 3);
INSERT INTO `sys_region` VALUES (1113, '340504', '雨山区', '340500', 3);
INSERT INTO `sys_region` VALUES (1114, '340506', '博望区', '340500', 3);
INSERT INTO `sys_region` VALUES (1115, '340521', '当涂县', '340500', 3);
INSERT INTO `sys_region` VALUES (1116, '340522', '含山县', '340500', 3);
INSERT INTO `sys_region` VALUES (1117, '340523', '和县', '340500', 3);
INSERT INTO `sys_region` VALUES (1118, '340600', '淮北市', '340000', 2);
INSERT INTO `sys_region` VALUES (1119, '340602', '杜集区', '340600', 3);
INSERT INTO `sys_region` VALUES (1120, '340603', '相山区', '340600', 3);
INSERT INTO `sys_region` VALUES (1121, '340604', '烈山区', '340600', 3);
INSERT INTO `sys_region` VALUES (1122, '340621', '濉溪县', '340600', 3);
INSERT INTO `sys_region` VALUES (1123, '340700', '铜陵市', '340000', 2);
INSERT INTO `sys_region` VALUES (1124, '340705', '铜官区', '340700', 3);
INSERT INTO `sys_region` VALUES (1125, '340706', '义安区', '340700', 3);
INSERT INTO `sys_region` VALUES (1126, '340711', '郊区', '340700', 3);
INSERT INTO `sys_region` VALUES (1127, '340722', '枞阳县', '340700', 3);
INSERT INTO `sys_region` VALUES (1128, '340800', '安庆市', '340000', 2);
INSERT INTO `sys_region` VALUES (1129, '340802', '迎江区', '340800', 3);
INSERT INTO `sys_region` VALUES (1130, '340803', '大观区', '340800', 3);
INSERT INTO `sys_region` VALUES (1131, '340811', '宜秀区', '340800', 3);
INSERT INTO `sys_region` VALUES (1132, '340822', '怀宁县', '340800', 3);
INSERT INTO `sys_region` VALUES (1133, '340825', '太湖县', '340800', 3);
INSERT INTO `sys_region` VALUES (1134, '340826', '宿松县', '340800', 3);
INSERT INTO `sys_region` VALUES (1135, '340827', '望江县', '340800', 3);
INSERT INTO `sys_region` VALUES (1136, '340828', '岳西县', '340800', 3);
INSERT INTO `sys_region` VALUES (1137, '340871', '安徽安庆经济开发区', '340800', 3);
INSERT INTO `sys_region` VALUES (1138, '340881', '桐城市', '340800', 3);
INSERT INTO `sys_region` VALUES (1139, '340882', '潜山市', '340800', 3);
INSERT INTO `sys_region` VALUES (1140, '341000', '黄山市', '340000', 2);
INSERT INTO `sys_region` VALUES (1141, '341002', '屯溪区', '341000', 3);
INSERT INTO `sys_region` VALUES (1142, '341003', '黄山区', '341000', 3);
INSERT INTO `sys_region` VALUES (1143, '341004', '徽州区', '341000', 3);
INSERT INTO `sys_region` VALUES (1144, '341021', '歙县', '341000', 3);
INSERT INTO `sys_region` VALUES (1145, '341022', '休宁县', '341000', 3);
INSERT INTO `sys_region` VALUES (1146, '341023', '黟县', '341000', 3);
INSERT INTO `sys_region` VALUES (1147, '341024', '祁门县', '341000', 3);
INSERT INTO `sys_region` VALUES (1148, '341100', '滁州市', '340000', 2);
INSERT INTO `sys_region` VALUES (1149, '341102', '琅琊区', '341100', 3);
INSERT INTO `sys_region` VALUES (1150, '341103', '南谯区', '341100', 3);
INSERT INTO `sys_region` VALUES (1151, '341122', '来安县', '341100', 3);
INSERT INTO `sys_region` VALUES (1152, '341124', '全椒县', '341100', 3);
INSERT INTO `sys_region` VALUES (1153, '341125', '定远县', '341100', 3);
INSERT INTO `sys_region` VALUES (1154, '341126', '凤阳县', '341100', 3);
INSERT INTO `sys_region` VALUES (1155, '341171', '中新苏滁高新技术产业开发区', '341100', 3);
INSERT INTO `sys_region` VALUES (1156, '341172', '滁州经济技术开发区', '341100', 3);
INSERT INTO `sys_region` VALUES (1157, '341181', '天长市', '341100', 3);
INSERT INTO `sys_region` VALUES (1158, '341182', '明光市', '341100', 3);
INSERT INTO `sys_region` VALUES (1159, '341200', '阜阳市', '340000', 2);
INSERT INTO `sys_region` VALUES (1160, '341202', '颍州区', '341200', 3);
INSERT INTO `sys_region` VALUES (1161, '341203', '颍东区', '341200', 3);
INSERT INTO `sys_region` VALUES (1162, '341204', '颍泉区', '341200', 3);
INSERT INTO `sys_region` VALUES (1163, '341221', '临泉县', '341200', 3);
INSERT INTO `sys_region` VALUES (1164, '341222', '太和县', '341200', 3);
INSERT INTO `sys_region` VALUES (1165, '341225', '阜南县', '341200', 3);
INSERT INTO `sys_region` VALUES (1166, '341226', '颍上县', '341200', 3);
INSERT INTO `sys_region` VALUES (1167, '341271', '阜阳合肥现代产业园区', '341200', 3);
INSERT INTO `sys_region` VALUES (1168, '341272', '阜阳经济技术开发区', '341200', 3);
INSERT INTO `sys_region` VALUES (1169, '341282', '界首市', '341200', 3);
INSERT INTO `sys_region` VALUES (1170, '341300', '宿州市', '340000', 2);
INSERT INTO `sys_region` VALUES (1171, '341302', '埇桥区', '341300', 3);
INSERT INTO `sys_region` VALUES (1172, '341321', '砀山县', '341300', 3);
INSERT INTO `sys_region` VALUES (1173, '341322', '萧县', '341300', 3);
INSERT INTO `sys_region` VALUES (1174, '341323', '灵璧县', '341300', 3);
INSERT INTO `sys_region` VALUES (1175, '341324', '泗县', '341300', 3);
INSERT INTO `sys_region` VALUES (1176, '341371', '宿州马鞍山现代产业园区', '341300', 3);
INSERT INTO `sys_region` VALUES (1177, '341372', '宿州经济技术开发区', '341300', 3);
INSERT INTO `sys_region` VALUES (1178, '341500', '六安市', '340000', 2);
INSERT INTO `sys_region` VALUES (1179, '341502', '金安区', '341500', 3);
INSERT INTO `sys_region` VALUES (1180, '341503', '裕安区', '341500', 3);
INSERT INTO `sys_region` VALUES (1181, '341504', '叶集区', '341500', 3);
INSERT INTO `sys_region` VALUES (1182, '341522', '霍邱县', '341500', 3);
INSERT INTO `sys_region` VALUES (1183, '341523', '舒城县', '341500', 3);
INSERT INTO `sys_region` VALUES (1184, '341524', '金寨县', '341500', 3);
INSERT INTO `sys_region` VALUES (1185, '341525', '霍山县', '341500', 3);
INSERT INTO `sys_region` VALUES (1186, '341600', '亳州市', '340000', 2);
INSERT INTO `sys_region` VALUES (1187, '341602', '谯城区', '341600', 3);
INSERT INTO `sys_region` VALUES (1188, '341621', '涡阳县', '341600', 3);
INSERT INTO `sys_region` VALUES (1189, '341622', '蒙城县', '341600', 3);
INSERT INTO `sys_region` VALUES (1190, '341623', '利辛县', '341600', 3);
INSERT INTO `sys_region` VALUES (1191, '341700', '池州市', '340000', 2);
INSERT INTO `sys_region` VALUES (1192, '341702', '贵池区', '341700', 3);
INSERT INTO `sys_region` VALUES (1193, '341721', '东至县', '341700', 3);
INSERT INTO `sys_region` VALUES (1194, '341722', '石台县', '341700', 3);
INSERT INTO `sys_region` VALUES (1195, '341723', '青阳县', '341700', 3);
INSERT INTO `sys_region` VALUES (1196, '341800', '宣城市', '340000', 2);
INSERT INTO `sys_region` VALUES (1197, '341802', '宣州区', '341800', 3);
INSERT INTO `sys_region` VALUES (1198, '341821', '郎溪县', '341800', 3);
INSERT INTO `sys_region` VALUES (1199, '341823', '泾县', '341800', 3);
INSERT INTO `sys_region` VALUES (1200, '341824', '绩溪县', '341800', 3);
INSERT INTO `sys_region` VALUES (1201, '341825', '旌德县', '341800', 3);
INSERT INTO `sys_region` VALUES (1202, '341871', '宣城市经济开发区', '341800', 3);
INSERT INTO `sys_region` VALUES (1203, '341881', '宁国市', '341800', 3);
INSERT INTO `sys_region` VALUES (1204, '341882', '广德市', '341800', 3);
INSERT INTO `sys_region` VALUES (1205, '350000', '福建省', NULL, 1);
INSERT INTO `sys_region` VALUES (1206, '350100', '福州市', '350000', 2);
INSERT INTO `sys_region` VALUES (1207, '350102', '鼓楼区', '350100', 3);
INSERT INTO `sys_region` VALUES (1208, '350103', '台江区', '350100', 3);
INSERT INTO `sys_region` VALUES (1209, '350104', '仓山区', '350100', 3);
INSERT INTO `sys_region` VALUES (1210, '350105', '马尾区', '350100', 3);
INSERT INTO `sys_region` VALUES (1211, '350111', '晋安区', '350100', 3);
INSERT INTO `sys_region` VALUES (1212, '350112', '长乐区', '350100', 3);
INSERT INTO `sys_region` VALUES (1213, '350121', '闽侯县', '350100', 3);
INSERT INTO `sys_region` VALUES (1214, '350122', '连江县', '350100', 3);
INSERT INTO `sys_region` VALUES (1215, '350123', '罗源县', '350100', 3);
INSERT INTO `sys_region` VALUES (1216, '350124', '闽清县', '350100', 3);
INSERT INTO `sys_region` VALUES (1217, '350125', '永泰县', '350100', 3);
INSERT INTO `sys_region` VALUES (1218, '350128', '平潭县', '350100', 3);
INSERT INTO `sys_region` VALUES (1219, '350181', '福清市', '350100', 3);
INSERT INTO `sys_region` VALUES (1220, '350200', '厦门市', '350000', 2);
INSERT INTO `sys_region` VALUES (1221, '350203', '思明区', '350200', 3);
INSERT INTO `sys_region` VALUES (1222, '350205', '海沧区', '350200', 3);
INSERT INTO `sys_region` VALUES (1223, '350206', '湖里区', '350200', 3);
INSERT INTO `sys_region` VALUES (1224, '350211', '集美区', '350200', 3);
INSERT INTO `sys_region` VALUES (1225, '350212', '同安区', '350200', 3);
INSERT INTO `sys_region` VALUES (1226, '350213', '翔安区', '350200', 3);
INSERT INTO `sys_region` VALUES (1227, '350300', '莆田市', '350000', 2);
INSERT INTO `sys_region` VALUES (1228, '350302', '城厢区', '350300', 3);
INSERT INTO `sys_region` VALUES (1229, '350303', '涵江区', '350300', 3);
INSERT INTO `sys_region` VALUES (1230, '350304', '荔城区', '350300', 3);
INSERT INTO `sys_region` VALUES (1231, '350305', '秀屿区', '350300', 3);
INSERT INTO `sys_region` VALUES (1232, '350322', '仙游县', '350300', 3);
INSERT INTO `sys_region` VALUES (1233, '350400', '三明市', '350000', 2);
INSERT INTO `sys_region` VALUES (1234, '350404', '三元区', '350400', 3);
INSERT INTO `sys_region` VALUES (1235, '350405', '沙县区', '350400', 3);
INSERT INTO `sys_region` VALUES (1236, '350421', '明溪县', '350400', 3);
INSERT INTO `sys_region` VALUES (1237, '350423', '清流县', '350400', 3);
INSERT INTO `sys_region` VALUES (1238, '350424', '宁化县', '350400', 3);
INSERT INTO `sys_region` VALUES (1239, '350425', '大田县', '350400', 3);
INSERT INTO `sys_region` VALUES (1240, '350426', '尤溪县', '350400', 3);
INSERT INTO `sys_region` VALUES (1241, '350428', '将乐县', '350400', 3);
INSERT INTO `sys_region` VALUES (1242, '350429', '泰宁县', '350400', 3);
INSERT INTO `sys_region` VALUES (1243, '350430', '建宁县', '350400', 3);
INSERT INTO `sys_region` VALUES (1244, '350481', '永安市', '350400', 3);
INSERT INTO `sys_region` VALUES (1245, '350500', '泉州市', '350000', 2);
INSERT INTO `sys_region` VALUES (1246, '350502', '鲤城区', '350500', 3);
INSERT INTO `sys_region` VALUES (1247, '350503', '丰泽区', '350500', 3);
INSERT INTO `sys_region` VALUES (1248, '350504', '洛江区', '350500', 3);
INSERT INTO `sys_region` VALUES (1249, '350505', '泉港区', '350500', 3);
INSERT INTO `sys_region` VALUES (1250, '350521', '惠安县', '350500', 3);
INSERT INTO `sys_region` VALUES (1251, '350524', '安溪县', '350500', 3);
INSERT INTO `sys_region` VALUES (1252, '350525', '永春县', '350500', 3);
INSERT INTO `sys_region` VALUES (1253, '350526', '德化县', '350500', 3);
INSERT INTO `sys_region` VALUES (1254, '350527', '金门县', '350500', 3);
INSERT INTO `sys_region` VALUES (1255, '350581', '石狮市', '350500', 3);
INSERT INTO `sys_region` VALUES (1256, '350582', '晋江市', '350500', 3);
INSERT INTO `sys_region` VALUES (1257, '350583', '南安市', '350500', 3);
INSERT INTO `sys_region` VALUES (1258, '350600', '漳州市', '350000', 2);
INSERT INTO `sys_region` VALUES (1259, '350602', '芗城区', '350600', 3);
INSERT INTO `sys_region` VALUES (1260, '350603', '龙文区', '350600', 3);
INSERT INTO `sys_region` VALUES (1261, '350604', '龙海区', '350600', 3);
INSERT INTO `sys_region` VALUES (1262, '350605', '长泰区', '350600', 3);
INSERT INTO `sys_region` VALUES (1263, '350622', '云霄县', '350600', 3);
INSERT INTO `sys_region` VALUES (1264, '350623', '漳浦县', '350600', 3);
INSERT INTO `sys_region` VALUES (1265, '350624', '诏安县', '350600', 3);
INSERT INTO `sys_region` VALUES (1266, '350626', '东山县', '350600', 3);
INSERT INTO `sys_region` VALUES (1267, '350627', '南靖县', '350600', 3);
INSERT INTO `sys_region` VALUES (1268, '350628', '平和县', '350600', 3);
INSERT INTO `sys_region` VALUES (1269, '350629', '华安县', '350600', 3);
INSERT INTO `sys_region` VALUES (1270, '350700', '南平市', '350000', 2);
INSERT INTO `sys_region` VALUES (1271, '350702', '延平区', '350700', 3);
INSERT INTO `sys_region` VALUES (1272, '350703', '建阳区', '350700', 3);
INSERT INTO `sys_region` VALUES (1273, '350721', '顺昌县', '350700', 3);
INSERT INTO `sys_region` VALUES (1274, '350722', '浦城县', '350700', 3);
INSERT INTO `sys_region` VALUES (1275, '350723', '光泽县', '350700', 3);
INSERT INTO `sys_region` VALUES (1276, '350724', '松溪县', '350700', 3);
INSERT INTO `sys_region` VALUES (1277, '350725', '政和县', '350700', 3);
INSERT INTO `sys_region` VALUES (1278, '350781', '邵武市', '350700', 3);
INSERT INTO `sys_region` VALUES (1279, '350782', '武夷山市', '350700', 3);
INSERT INTO `sys_region` VALUES (1280, '350783', '建瓯市', '350700', 3);
INSERT INTO `sys_region` VALUES (1281, '350800', '龙岩市', '350000', 2);
INSERT INTO `sys_region` VALUES (1282, '350802', '新罗区', '350800', 3);
INSERT INTO `sys_region` VALUES (1283, '350803', '永定区', '350800', 3);
INSERT INTO `sys_region` VALUES (1284, '350821', '长汀县', '350800', 3);
INSERT INTO `sys_region` VALUES (1285, '350823', '上杭县', '350800', 3);
INSERT INTO `sys_region` VALUES (1286, '350824', '武平县', '350800', 3);
INSERT INTO `sys_region` VALUES (1287, '350825', '连城县', '350800', 3);
INSERT INTO `sys_region` VALUES (1288, '350881', '漳平市', '350800', 3);
INSERT INTO `sys_region` VALUES (1289, '350900', '宁德市', '350000', 2);
INSERT INTO `sys_region` VALUES (1290, '350902', '蕉城区', '350900', 3);
INSERT INTO `sys_region` VALUES (1291, '350921', '霞浦县', '350900', 3);
INSERT INTO `sys_region` VALUES (1292, '350922', '古田县', '350900', 3);
INSERT INTO `sys_region` VALUES (1293, '350923', '屏南县', '350900', 3);
INSERT INTO `sys_region` VALUES (1294, '350924', '寿宁县', '350900', 3);
INSERT INTO `sys_region` VALUES (1295, '350925', '周宁县', '350900', 3);
INSERT INTO `sys_region` VALUES (1296, '350926', '柘荣县', '350900', 3);
INSERT INTO `sys_region` VALUES (1297, '350981', '福安市', '350900', 3);
INSERT INTO `sys_region` VALUES (1298, '350982', '福鼎市', '350900', 3);
INSERT INTO `sys_region` VALUES (1299, '360000', '江西省', NULL, 1);
INSERT INTO `sys_region` VALUES (1300, '360100', '南昌市', '360000', 2);
INSERT INTO `sys_region` VALUES (1301, '360102', '东湖区', '360100', 3);
INSERT INTO `sys_region` VALUES (1302, '360103', '西湖区', '360100', 3);
INSERT INTO `sys_region` VALUES (1303, '360104', '青云谱区', '360100', 3);
INSERT INTO `sys_region` VALUES (1304, '360111', '青山湖区', '360100', 3);
INSERT INTO `sys_region` VALUES (1305, '360112', '新建区', '360100', 3);
INSERT INTO `sys_region` VALUES (1306, '360113', '红谷滩区', '360100', 3);
INSERT INTO `sys_region` VALUES (1307, '360121', '南昌县', '360100', 3);
INSERT INTO `sys_region` VALUES (1308, '360123', '安义县', '360100', 3);
INSERT INTO `sys_region` VALUES (1309, '360124', '进贤县', '360100', 3);
INSERT INTO `sys_region` VALUES (1310, '360200', '景德镇市', '360000', 2);
INSERT INTO `sys_region` VALUES (1311, '360202', '昌江区', '360200', 3);
INSERT INTO `sys_region` VALUES (1312, '360203', '珠山区', '360200', 3);
INSERT INTO `sys_region` VALUES (1313, '360222', '浮梁县', '360200', 3);
INSERT INTO `sys_region` VALUES (1314, '360281', '乐平市', '360200', 3);
INSERT INTO `sys_region` VALUES (1315, '360300', '萍乡市', '360000', 2);
INSERT INTO `sys_region` VALUES (1316, '360302', '安源区', '360300', 3);
INSERT INTO `sys_region` VALUES (1317, '360313', '湘东区', '360300', 3);
INSERT INTO `sys_region` VALUES (1318, '360321', '莲花县', '360300', 3);
INSERT INTO `sys_region` VALUES (1319, '360322', '上栗县', '360300', 3);
INSERT INTO `sys_region` VALUES (1320, '360323', '芦溪县', '360300', 3);
INSERT INTO `sys_region` VALUES (1321, '360400', '九江市', '360000', 2);
INSERT INTO `sys_region` VALUES (1322, '360402', '濂溪区', '360400', 3);
INSERT INTO `sys_region` VALUES (1323, '360403', '浔阳区', '360400', 3);
INSERT INTO `sys_region` VALUES (1324, '360404', '柴桑区', '360400', 3);
INSERT INTO `sys_region` VALUES (1325, '360423', '武宁县', '360400', 3);
INSERT INTO `sys_region` VALUES (1326, '360424', '修水县', '360400', 3);
INSERT INTO `sys_region` VALUES (1327, '360425', '永修县', '360400', 3);
INSERT INTO `sys_region` VALUES (1328, '360426', '德安县', '360400', 3);
INSERT INTO `sys_region` VALUES (1329, '360428', '都昌县', '360400', 3);
INSERT INTO `sys_region` VALUES (1330, '360429', '湖口县', '360400', 3);
INSERT INTO `sys_region` VALUES (1331, '360430', '彭泽县', '360400', 3);
INSERT INTO `sys_region` VALUES (1332, '360481', '瑞昌市', '360400', 3);
INSERT INTO `sys_region` VALUES (1333, '360482', '共青城市', '360400', 3);
INSERT INTO `sys_region` VALUES (1334, '360483', '庐山市', '360400', 3);
INSERT INTO `sys_region` VALUES (1335, '360500', '新余市', '360000', 2);
INSERT INTO `sys_region` VALUES (1336, '360502', '渝水区', '360500', 3);
INSERT INTO `sys_region` VALUES (1337, '360521', '分宜县', '360500', 3);
INSERT INTO `sys_region` VALUES (1338, '360600', '鹰潭市', '360000', 2);
INSERT INTO `sys_region` VALUES (1339, '360602', '月湖区', '360600', 3);
INSERT INTO `sys_region` VALUES (1340, '360603', '余江区', '360600', 3);
INSERT INTO `sys_region` VALUES (1341, '360681', '贵溪市', '360600', 3);
INSERT INTO `sys_region` VALUES (1342, '360700', '赣州市', '360000', 2);
INSERT INTO `sys_region` VALUES (1343, '360702', '章贡区', '360700', 3);
INSERT INTO `sys_region` VALUES (1344, '360703', '南康区', '360700', 3);
INSERT INTO `sys_region` VALUES (1345, '360704', '赣县区', '360700', 3);
INSERT INTO `sys_region` VALUES (1346, '360722', '信丰县', '360700', 3);
INSERT INTO `sys_region` VALUES (1347, '360723', '大余县', '360700', 3);
INSERT INTO `sys_region` VALUES (1348, '360724', '上犹县', '360700', 3);
INSERT INTO `sys_region` VALUES (1349, '360725', '崇义县', '360700', 3);
INSERT INTO `sys_region` VALUES (1350, '360726', '安远县', '360700', 3);
INSERT INTO `sys_region` VALUES (1351, '360728', '定南县', '360700', 3);
INSERT INTO `sys_region` VALUES (1352, '360729', '全南县', '360700', 3);
INSERT INTO `sys_region` VALUES (1353, '360730', '宁都县', '360700', 3);
INSERT INTO `sys_region` VALUES (1354, '360731', '于都县', '360700', 3);
INSERT INTO `sys_region` VALUES (1355, '360732', '兴国县', '360700', 3);
INSERT INTO `sys_region` VALUES (1356, '360733', '会昌县', '360700', 3);
INSERT INTO `sys_region` VALUES (1357, '360734', '寻乌县', '360700', 3);
INSERT INTO `sys_region` VALUES (1358, '360735', '石城县', '360700', 3);
INSERT INTO `sys_region` VALUES (1359, '360781', '瑞金市', '360700', 3);
INSERT INTO `sys_region` VALUES (1360, '360783', '龙南市', '360700', 3);
INSERT INTO `sys_region` VALUES (1361, '360800', '吉安市', '360000', 2);
INSERT INTO `sys_region` VALUES (1362, '360802', '吉州区', '360800', 3);
INSERT INTO `sys_region` VALUES (1363, '360803', '青原区', '360800', 3);
INSERT INTO `sys_region` VALUES (1364, '360821', '吉安县', '360800', 3);
INSERT INTO `sys_region` VALUES (1365, '360822', '吉水县', '360800', 3);
INSERT INTO `sys_region` VALUES (1366, '360823', '峡江县', '360800', 3);
INSERT INTO `sys_region` VALUES (1367, '360824', '新干县', '360800', 3);
INSERT INTO `sys_region` VALUES (1368, '360825', '永丰县', '360800', 3);
INSERT INTO `sys_region` VALUES (1369, '360826', '泰和县', '360800', 3);
INSERT INTO `sys_region` VALUES (1370, '360827', '遂川县', '360800', 3);
INSERT INTO `sys_region` VALUES (1371, '360828', '万安县', '360800', 3);
INSERT INTO `sys_region` VALUES (1372, '360829', '安福县', '360800', 3);
INSERT INTO `sys_region` VALUES (1373, '360830', '永新县', '360800', 3);
INSERT INTO `sys_region` VALUES (1374, '360881', '井冈山市', '360800', 3);
INSERT INTO `sys_region` VALUES (1375, '360900', '宜春市', '360000', 2);
INSERT INTO `sys_region` VALUES (1376, '360902', '袁州区', '360900', 3);
INSERT INTO `sys_region` VALUES (1377, '360921', '奉新县', '360900', 3);
INSERT INTO `sys_region` VALUES (1378, '360922', '万载县', '360900', 3);
INSERT INTO `sys_region` VALUES (1379, '360923', '上高县', '360900', 3);
INSERT INTO `sys_region` VALUES (1380, '360924', '宜丰县', '360900', 3);
INSERT INTO `sys_region` VALUES (1381, '360925', '靖安县', '360900', 3);
INSERT INTO `sys_region` VALUES (1382, '360926', '铜鼓县', '360900', 3);
INSERT INTO `sys_region` VALUES (1383, '360981', '丰城市', '360900', 3);
INSERT INTO `sys_region` VALUES (1384, '360982', '樟树市', '360900', 3);
INSERT INTO `sys_region` VALUES (1385, '360983', '高安市', '360900', 3);
INSERT INTO `sys_region` VALUES (1386, '361000', '抚州市', '360000', 2);
INSERT INTO `sys_region` VALUES (1387, '361002', '临川区', '361000', 3);
INSERT INTO `sys_region` VALUES (1388, '361003', '东乡区', '361000', 3);
INSERT INTO `sys_region` VALUES (1389, '361021', '南城县', '361000', 3);
INSERT INTO `sys_region` VALUES (1390, '361022', '黎川县', '361000', 3);
INSERT INTO `sys_region` VALUES (1391, '361023', '南丰县', '361000', 3);
INSERT INTO `sys_region` VALUES (1392, '361024', '崇仁县', '361000', 3);
INSERT INTO `sys_region` VALUES (1393, '361025', '乐安县', '361000', 3);
INSERT INTO `sys_region` VALUES (1394, '361026', '宜黄县', '361000', 3);
INSERT INTO `sys_region` VALUES (1395, '361027', '金溪县', '361000', 3);
INSERT INTO `sys_region` VALUES (1396, '361028', '资溪县', '361000', 3);
INSERT INTO `sys_region` VALUES (1397, '361030', '广昌县', '361000', 3);
INSERT INTO `sys_region` VALUES (1398, '361100', '上饶市', '360000', 2);
INSERT INTO `sys_region` VALUES (1399, '361102', '信州区', '361100', 3);
INSERT INTO `sys_region` VALUES (1400, '361103', '广丰区', '361100', 3);
INSERT INTO `sys_region` VALUES (1401, '361104', '广信区', '361100', 3);
INSERT INTO `sys_region` VALUES (1402, '361123', '玉山县', '361100', 3);
INSERT INTO `sys_region` VALUES (1403, '361124', '铅山县', '361100', 3);
INSERT INTO `sys_region` VALUES (1404, '361125', '横峰县', '361100', 3);
INSERT INTO `sys_region` VALUES (1405, '361126', '弋阳县', '361100', 3);
INSERT INTO `sys_region` VALUES (1406, '361127', '余干县', '361100', 3);
INSERT INTO `sys_region` VALUES (1407, '361128', '鄱阳县', '361100', 3);
INSERT INTO `sys_region` VALUES (1408, '361129', '万年县', '361100', 3);
INSERT INTO `sys_region` VALUES (1409, '361130', '婺源县', '361100', 3);
INSERT INTO `sys_region` VALUES (1410, '361181', '德兴市', '361100', 3);
INSERT INTO `sys_region` VALUES (1411, '370000', '山东省', NULL, 1);
INSERT INTO `sys_region` VALUES (1412, '370100', '济南市', '370000', 2);
INSERT INTO `sys_region` VALUES (1413, '370102', '历下区', '370100', 3);
INSERT INTO `sys_region` VALUES (1414, '370103', '市中区', '370100', 3);
INSERT INTO `sys_region` VALUES (1415, '370104', '槐荫区', '370100', 3);
INSERT INTO `sys_region` VALUES (1416, '370105', '天桥区', '370100', 3);
INSERT INTO `sys_region` VALUES (1417, '370112', '历城区', '370100', 3);
INSERT INTO `sys_region` VALUES (1418, '370113', '长清区', '370100', 3);
INSERT INTO `sys_region` VALUES (1419, '370114', '章丘区', '370100', 3);
INSERT INTO `sys_region` VALUES (1420, '370115', '济阳区', '370100', 3);
INSERT INTO `sys_region` VALUES (1421, '370116', '莱芜区', '370100', 3);
INSERT INTO `sys_region` VALUES (1422, '370117', '钢城区', '370100', 3);
INSERT INTO `sys_region` VALUES (1423, '370124', '平阴县', '370100', 3);
INSERT INTO `sys_region` VALUES (1424, '370126', '商河县', '370100', 3);
INSERT INTO `sys_region` VALUES (1425, '370171', '济南高新技术产业开发区', '370100', 3);
INSERT INTO `sys_region` VALUES (1426, '370200', '青岛市', '370000', 2);
INSERT INTO `sys_region` VALUES (1427, '370202', '市南区', '370200', 3);
INSERT INTO `sys_region` VALUES (1428, '370203', '市北区', '370200', 3);
INSERT INTO `sys_region` VALUES (1429, '370211', '黄岛区', '370200', 3);
INSERT INTO `sys_region` VALUES (1430, '370212', '崂山区', '370200', 3);
INSERT INTO `sys_region` VALUES (1431, '370213', '李沧区', '370200', 3);
INSERT INTO `sys_region` VALUES (1432, '370214', '城阳区', '370200', 3);
INSERT INTO `sys_region` VALUES (1433, '370215', '即墨区', '370200', 3);
INSERT INTO `sys_region` VALUES (1434, '370271', '青岛高新技术产业开发区', '370200', 3);
INSERT INTO `sys_region` VALUES (1435, '370281', '胶州市', '370200', 3);
INSERT INTO `sys_region` VALUES (1436, '370283', '平度市', '370200', 3);
INSERT INTO `sys_region` VALUES (1437, '370285', '莱西市', '370200', 3);
INSERT INTO `sys_region` VALUES (1438, '370300', '淄博市', '370000', 2);
INSERT INTO `sys_region` VALUES (1439, '370302', '淄川区', '370300', 3);
INSERT INTO `sys_region` VALUES (1440, '370303', '张店区', '370300', 3);
INSERT INTO `sys_region` VALUES (1441, '370304', '博山区', '370300', 3);
INSERT INTO `sys_region` VALUES (1442, '370305', '临淄区', '370300', 3);
INSERT INTO `sys_region` VALUES (1443, '370306', '周村区', '370300', 3);
INSERT INTO `sys_region` VALUES (1444, '370321', '桓台县', '370300', 3);
INSERT INTO `sys_region` VALUES (1445, '370322', '高青县', '370300', 3);
INSERT INTO `sys_region` VALUES (1446, '370323', '沂源县', '370300', 3);
INSERT INTO `sys_region` VALUES (1447, '370400', '枣庄市', '370000', 2);
INSERT INTO `sys_region` VALUES (1448, '370402', '市中区', '370400', 3);
INSERT INTO `sys_region` VALUES (1449, '370403', '薛城区', '370400', 3);
INSERT INTO `sys_region` VALUES (1450, '370404', '峄城区', '370400', 3);
INSERT INTO `sys_region` VALUES (1451, '370405', '台儿庄区', '370400', 3);
INSERT INTO `sys_region` VALUES (1452, '370406', '山亭区', '370400', 3);
INSERT INTO `sys_region` VALUES (1453, '370481', '滕州市', '370400', 3);
INSERT INTO `sys_region` VALUES (1454, '370500', '东营市', '370000', 2);
INSERT INTO `sys_region` VALUES (1455, '370502', '东营区', '370500', 3);
INSERT INTO `sys_region` VALUES (1456, '370503', '河口区', '370500', 3);
INSERT INTO `sys_region` VALUES (1457, '370505', '垦利区', '370500', 3);
INSERT INTO `sys_region` VALUES (1458, '370522', '利津县', '370500', 3);
INSERT INTO `sys_region` VALUES (1459, '370523', '广饶县', '370500', 3);
INSERT INTO `sys_region` VALUES (1460, '370571', '东营经济技术开发区', '370500', 3);
INSERT INTO `sys_region` VALUES (1461, '370572', '东营港经济开发区', '370500', 3);
INSERT INTO `sys_region` VALUES (1462, '370600', '烟台市', '370000', 2);
INSERT INTO `sys_region` VALUES (1463, '370602', '芝罘区', '370600', 3);
INSERT INTO `sys_region` VALUES (1464, '370611', '福山区', '370600', 3);
INSERT INTO `sys_region` VALUES (1465, '370612', '牟平区', '370600', 3);
INSERT INTO `sys_region` VALUES (1466, '370613', '莱山区', '370600', 3);
INSERT INTO `sys_region` VALUES (1467, '370614', '蓬莱区', '370600', 3);
INSERT INTO `sys_region` VALUES (1468, '370671', '烟台高新技术产业开发区', '370600', 3);
INSERT INTO `sys_region` VALUES (1469, '370672', '烟台经济技术开发区', '370600', 3);
INSERT INTO `sys_region` VALUES (1470, '370681', '龙口市', '370600', 3);
INSERT INTO `sys_region` VALUES (1471, '370682', '莱阳市', '370600', 3);
INSERT INTO `sys_region` VALUES (1472, '370683', '莱州市', '370600', 3);
INSERT INTO `sys_region` VALUES (1473, '370685', '招远市', '370600', 3);
INSERT INTO `sys_region` VALUES (1474, '370686', '栖霞市', '370600', 3);
INSERT INTO `sys_region` VALUES (1475, '370687', '海阳市', '370600', 3);
INSERT INTO `sys_region` VALUES (1476, '370700', '潍坊市', '370000', 2);
INSERT INTO `sys_region` VALUES (1477, '370702', '潍城区', '370700', 3);
INSERT INTO `sys_region` VALUES (1478, '370703', '寒亭区', '370700', 3);
INSERT INTO `sys_region` VALUES (1479, '370704', '坊子区', '370700', 3);
INSERT INTO `sys_region` VALUES (1480, '370705', '奎文区', '370700', 3);
INSERT INTO `sys_region` VALUES (1481, '370724', '临朐县', '370700', 3);
INSERT INTO `sys_region` VALUES (1482, '370725', '昌乐县', '370700', 3);
INSERT INTO `sys_region` VALUES (1483, '370772', '潍坊滨海经济技术开发区', '370700', 3);
INSERT INTO `sys_region` VALUES (1484, '370781', '青州市', '370700', 3);
INSERT INTO `sys_region` VALUES (1485, '370782', '诸城市', '370700', 3);
INSERT INTO `sys_region` VALUES (1486, '370783', '寿光市', '370700', 3);
INSERT INTO `sys_region` VALUES (1487, '370784', '安丘市', '370700', 3);
INSERT INTO `sys_region` VALUES (1488, '370785', '高密市', '370700', 3);
INSERT INTO `sys_region` VALUES (1489, '370786', '昌邑市', '370700', 3);
INSERT INTO `sys_region` VALUES (1490, '370800', '济宁市', '370000', 2);
INSERT INTO `sys_region` VALUES (1491, '370811', '任城区', '370800', 3);
INSERT INTO `sys_region` VALUES (1492, '370812', '兖州区', '370800', 3);
INSERT INTO `sys_region` VALUES (1493, '370826', '微山县', '370800', 3);
INSERT INTO `sys_region` VALUES (1494, '370827', '鱼台县', '370800', 3);
INSERT INTO `sys_region` VALUES (1495, '370828', '金乡县', '370800', 3);
INSERT INTO `sys_region` VALUES (1496, '370829', '嘉祥县', '370800', 3);
INSERT INTO `sys_region` VALUES (1497, '370830', '汶上县', '370800', 3);
INSERT INTO `sys_region` VALUES (1498, '370831', '泗水县', '370800', 3);
INSERT INTO `sys_region` VALUES (1499, '370832', '梁山县', '370800', 3);
INSERT INTO `sys_region` VALUES (1500, '370871', '济宁高新技术产业开发区', '370800', 3);
INSERT INTO `sys_region` VALUES (1501, '370881', '曲阜市', '370800', 3);
INSERT INTO `sys_region` VALUES (1502, '370883', '邹城市', '370800', 3);
INSERT INTO `sys_region` VALUES (1503, '370900', '泰安市', '370000', 2);
INSERT INTO `sys_region` VALUES (1504, '370902', '泰山区', '370900', 3);
INSERT INTO `sys_region` VALUES (1505, '370911', '岱岳区', '370900', 3);
INSERT INTO `sys_region` VALUES (1506, '370921', '宁阳县', '370900', 3);
INSERT INTO `sys_region` VALUES (1507, '370923', '东平县', '370900', 3);
INSERT INTO `sys_region` VALUES (1508, '370982', '新泰市', '370900', 3);
INSERT INTO `sys_region` VALUES (1509, '370983', '肥城市', '370900', 3);
INSERT INTO `sys_region` VALUES (1510, '371000', '威海市', '370000', 2);
INSERT INTO `sys_region` VALUES (1511, '371002', '环翠区', '371000', 3);
INSERT INTO `sys_region` VALUES (1512, '371003', '文登区', '371000', 3);
INSERT INTO `sys_region` VALUES (1513, '371071', '威海火炬高技术产业开发区', '371000', 3);
INSERT INTO `sys_region` VALUES (1514, '371072', '威海经济技术开发区', '371000', 3);
INSERT INTO `sys_region` VALUES (1515, '371073', '威海临港经济技术开发区', '371000', 3);
INSERT INTO `sys_region` VALUES (1516, '371082', '荣成市', '371000', 3);
INSERT INTO `sys_region` VALUES (1517, '371083', '乳山市', '371000', 3);
INSERT INTO `sys_region` VALUES (1518, '371100', '日照市', '370000', 2);
INSERT INTO `sys_region` VALUES (1519, '371102', '东港区', '371100', 3);
INSERT INTO `sys_region` VALUES (1520, '371103', '岚山区', '371100', 3);
INSERT INTO `sys_region` VALUES (1521, '371121', '五莲县', '371100', 3);
INSERT INTO `sys_region` VALUES (1522, '371122', '莒县', '371100', 3);
INSERT INTO `sys_region` VALUES (1523, '371171', '日照经济技术开发区', '371100', 3);
INSERT INTO `sys_region` VALUES (1524, '371300', '临沂市', '370000', 2);
INSERT INTO `sys_region` VALUES (1525, '371302', '兰山区', '371300', 3);
INSERT INTO `sys_region` VALUES (1526, '371311', '罗庄区', '371300', 3);
INSERT INTO `sys_region` VALUES (1527, '371312', '河东区', '371300', 3);
INSERT INTO `sys_region` VALUES (1528, '371321', '沂南县', '371300', 3);
INSERT INTO `sys_region` VALUES (1529, '371322', '郯城县', '371300', 3);
INSERT INTO `sys_region` VALUES (1530, '371323', '沂水县', '371300', 3);
INSERT INTO `sys_region` VALUES (1531, '371324', '兰陵县', '371300', 3);
INSERT INTO `sys_region` VALUES (1532, '371325', '费县', '371300', 3);
INSERT INTO `sys_region` VALUES (1533, '371326', '平邑县', '371300', 3);
INSERT INTO `sys_region` VALUES (1534, '371327', '莒南县', '371300', 3);
INSERT INTO `sys_region` VALUES (1535, '371328', '蒙阴县', '371300', 3);
INSERT INTO `sys_region` VALUES (1536, '371329', '临沭县', '371300', 3);
INSERT INTO `sys_region` VALUES (1537, '371371', '临沂高新技术产业开发区', '371300', 3);
INSERT INTO `sys_region` VALUES (1538, '371400', '德州市', '370000', 2);
INSERT INTO `sys_region` VALUES (1539, '371402', '德城区', '371400', 3);
INSERT INTO `sys_region` VALUES (1540, '371403', '陵城区', '371400', 3);
INSERT INTO `sys_region` VALUES (1541, '371422', '宁津县', '371400', 3);
INSERT INTO `sys_region` VALUES (1542, '371423', '庆云县', '371400', 3);
INSERT INTO `sys_region` VALUES (1543, '371424', '临邑县', '371400', 3);
INSERT INTO `sys_region` VALUES (1544, '371425', '齐河县', '371400', 3);
INSERT INTO `sys_region` VALUES (1545, '371426', '平原县', '371400', 3);
INSERT INTO `sys_region` VALUES (1546, '371427', '夏津县', '371400', 3);
INSERT INTO `sys_region` VALUES (1547, '371428', '武城县', '371400', 3);
INSERT INTO `sys_region` VALUES (1548, '371471', '德州天衢新区', '371400', 3);
INSERT INTO `sys_region` VALUES (1549, '371481', '乐陵市', '371400', 3);
INSERT INTO `sys_region` VALUES (1550, '371482', '禹城市', '371400', 3);
INSERT INTO `sys_region` VALUES (1551, '371500', '聊城市', '370000', 2);
INSERT INTO `sys_region` VALUES (1552, '371502', '东昌府区', '371500', 3);
INSERT INTO `sys_region` VALUES (1553, '371503', '茌平区', '371500', 3);
INSERT INTO `sys_region` VALUES (1554, '371521', '阳谷县', '371500', 3);
INSERT INTO `sys_region` VALUES (1555, '371522', '莘县', '371500', 3);
INSERT INTO `sys_region` VALUES (1556, '371524', '东阿县', '371500', 3);
INSERT INTO `sys_region` VALUES (1557, '371525', '冠县', '371500', 3);
INSERT INTO `sys_region` VALUES (1558, '371526', '高唐县', '371500', 3);
INSERT INTO `sys_region` VALUES (1559, '371581', '临清市', '371500', 3);
INSERT INTO `sys_region` VALUES (1560, '371600', '滨州市', '370000', 2);
INSERT INTO `sys_region` VALUES (1561, '371602', '滨城区', '371600', 3);
INSERT INTO `sys_region` VALUES (1562, '371603', '沾化区', '371600', 3);
INSERT INTO `sys_region` VALUES (1563, '371621', '惠民县', '371600', 3);
INSERT INTO `sys_region` VALUES (1564, '371622', '阳信县', '371600', 3);
INSERT INTO `sys_region` VALUES (1565, '371623', '无棣县', '371600', 3);
INSERT INTO `sys_region` VALUES (1566, '371625', '博兴县', '371600', 3);
INSERT INTO `sys_region` VALUES (1567, '371681', '邹平市', '371600', 3);
INSERT INTO `sys_region` VALUES (1568, '371700', '菏泽市', '370000', 2);
INSERT INTO `sys_region` VALUES (1569, '371702', '牡丹区', '371700', 3);
INSERT INTO `sys_region` VALUES (1570, '371703', '定陶区', '371700', 3);
INSERT INTO `sys_region` VALUES (1571, '371721', '曹县', '371700', 3);
INSERT INTO `sys_region` VALUES (1572, '371722', '单县', '371700', 3);
INSERT INTO `sys_region` VALUES (1573, '371723', '成武县', '371700', 3);
INSERT INTO `sys_region` VALUES (1574, '371724', '巨野县', '371700', 3);
INSERT INTO `sys_region` VALUES (1575, '371725', '郓城县', '371700', 3);
INSERT INTO `sys_region` VALUES (1576, '371726', '鄄城县', '371700', 3);
INSERT INTO `sys_region` VALUES (1577, '371728', '东明县', '371700', 3);
INSERT INTO `sys_region` VALUES (1578, '371771', '菏泽经济技术开发区', '371700', 3);
INSERT INTO `sys_region` VALUES (1579, '371772', '菏泽高新技术开发区', '371700', 3);
INSERT INTO `sys_region` VALUES (1580, '410000', '河南省', NULL, 1);
INSERT INTO `sys_region` VALUES (1581, '410100', '郑州市', '410000', 2);
INSERT INTO `sys_region` VALUES (1582, '410102', '中原区', '410100', 3);
INSERT INTO `sys_region` VALUES (1583, '410103', '二七区', '410100', 3);
INSERT INTO `sys_region` VALUES (1584, '410104', '管城回族区', '410100', 3);
INSERT INTO `sys_region` VALUES (1585, '410105', '金水区', '410100', 3);
INSERT INTO `sys_region` VALUES (1586, '410106', '上街区', '410100', 3);
INSERT INTO `sys_region` VALUES (1587, '410108', '惠济区', '410100', 3);
INSERT INTO `sys_region` VALUES (1588, '410122', '中牟县', '410100', 3);
INSERT INTO `sys_region` VALUES (1589, '410171', '郑州经济技术开发区', '410100', 3);
INSERT INTO `sys_region` VALUES (1590, '410172', '郑州高新技术产业开发区', '410100', 3);
INSERT INTO `sys_region` VALUES (1591, '410173', '郑州航空港经济综合实验区', '410100', 3);
INSERT INTO `sys_region` VALUES (1592, '410181', '巩义市', '410100', 3);
INSERT INTO `sys_region` VALUES (1593, '410182', '荥阳市', '410100', 3);
INSERT INTO `sys_region` VALUES (1594, '410183', '新密市', '410100', 3);
INSERT INTO `sys_region` VALUES (1595, '410184', '新郑市', '410100', 3);
INSERT INTO `sys_region` VALUES (1596, '410185', '登封市', '410100', 3);
INSERT INTO `sys_region` VALUES (1597, '410200', '开封市', '410000', 2);
INSERT INTO `sys_region` VALUES (1598, '410202', '龙亭区', '410200', 3);
INSERT INTO `sys_region` VALUES (1599, '410203', '顺河回族区', '410200', 3);
INSERT INTO `sys_region` VALUES (1600, '410204', '鼓楼区', '410200', 3);
INSERT INTO `sys_region` VALUES (1601, '410205', '禹王台区', '410200', 3);
INSERT INTO `sys_region` VALUES (1602, '410212', '祥符区', '410200', 3);
INSERT INTO `sys_region` VALUES (1603, '410221', '杞县', '410200', 3);
INSERT INTO `sys_region` VALUES (1604, '410222', '通许县', '410200', 3);
INSERT INTO `sys_region` VALUES (1605, '410223', '尉氏县', '410200', 3);
INSERT INTO `sys_region` VALUES (1606, '410225', '兰考县', '410200', 3);
INSERT INTO `sys_region` VALUES (1607, '410300', '洛阳市', '410000', 2);
INSERT INTO `sys_region` VALUES (1608, '410302', '老城区', '410300', 3);
INSERT INTO `sys_region` VALUES (1609, '410303', '西工区', '410300', 3);
INSERT INTO `sys_region` VALUES (1610, '410304', '瀍河回族区', '410300', 3);
INSERT INTO `sys_region` VALUES (1611, '410305', '涧西区', '410300', 3);
INSERT INTO `sys_region` VALUES (1612, '410307', '偃师区', '410300', 3);
INSERT INTO `sys_region` VALUES (1613, '410308', '孟津区', '410300', 3);
INSERT INTO `sys_region` VALUES (1614, '410311', '洛龙区', '410300', 3);
INSERT INTO `sys_region` VALUES (1615, '410323', '新安县', '410300', 3);
INSERT INTO `sys_region` VALUES (1616, '410324', '栾川县', '410300', 3);
INSERT INTO `sys_region` VALUES (1617, '410325', '嵩县', '410300', 3);
INSERT INTO `sys_region` VALUES (1618, '410326', '汝阳县', '410300', 3);
INSERT INTO `sys_region` VALUES (1619, '410327', '宜阳县', '410300', 3);
INSERT INTO `sys_region` VALUES (1620, '410328', '洛宁县', '410300', 3);
INSERT INTO `sys_region` VALUES (1621, '410329', '伊川县', '410300', 3);
INSERT INTO `sys_region` VALUES (1622, '410371', '洛阳高新技术产业开发区', '410300', 3);
INSERT INTO `sys_region` VALUES (1623, '410400', '平顶山市', '410000', 2);
INSERT INTO `sys_region` VALUES (1624, '410402', '新华区', '410400', 3);
INSERT INTO `sys_region` VALUES (1625, '410403', '卫东区', '410400', 3);
INSERT INTO `sys_region` VALUES (1626, '410404', '石龙区', '410400', 3);
INSERT INTO `sys_region` VALUES (1627, '410411', '湛河区', '410400', 3);
INSERT INTO `sys_region` VALUES (1628, '410421', '宝丰县', '410400', 3);
INSERT INTO `sys_region` VALUES (1629, '410422', '叶县', '410400', 3);
INSERT INTO `sys_region` VALUES (1630, '410423', '鲁山县', '410400', 3);
INSERT INTO `sys_region` VALUES (1631, '410425', '郏县', '410400', 3);
INSERT INTO `sys_region` VALUES (1632, '410471', '平顶山高新技术产业开发区', '410400', 3);
INSERT INTO `sys_region` VALUES (1633, '410472', '平顶山市城乡一体化示范区', '410400', 3);
INSERT INTO `sys_region` VALUES (1634, '410481', '舞钢市', '410400', 3);
INSERT INTO `sys_region` VALUES (1635, '410482', '汝州市', '410400', 3);
INSERT INTO `sys_region` VALUES (1636, '410500', '安阳市', '410000', 2);
INSERT INTO `sys_region` VALUES (1637, '410502', '文峰区', '410500', 3);
INSERT INTO `sys_region` VALUES (1638, '410503', '北关区', '410500', 3);
INSERT INTO `sys_region` VALUES (1639, '410505', '殷都区', '410500', 3);
INSERT INTO `sys_region` VALUES (1640, '410506', '龙安区', '410500', 3);
INSERT INTO `sys_region` VALUES (1641, '410522', '安阳县', '410500', 3);
INSERT INTO `sys_region` VALUES (1642, '410523', '汤阴县', '410500', 3);
INSERT INTO `sys_region` VALUES (1643, '410526', '滑县', '410500', 3);
INSERT INTO `sys_region` VALUES (1644, '410527', '内黄县', '410500', 3);
INSERT INTO `sys_region` VALUES (1645, '410571', '安阳高新技术产业开发区', '410500', 3);
INSERT INTO `sys_region` VALUES (1646, '410581', '林州市', '410500', 3);
INSERT INTO `sys_region` VALUES (1647, '410600', '鹤壁市', '410000', 2);
INSERT INTO `sys_region` VALUES (1648, '410602', '鹤山区', '410600', 3);
INSERT INTO `sys_region` VALUES (1649, '410603', '山城区', '410600', 3);
INSERT INTO `sys_region` VALUES (1650, '410611', '淇滨区', '410600', 3);
INSERT INTO `sys_region` VALUES (1651, '410621', '浚县', '410600', 3);
INSERT INTO `sys_region` VALUES (1652, '410622', '淇县', '410600', 3);
INSERT INTO `sys_region` VALUES (1653, '410671', '鹤壁经济技术开发区', '410600', 3);
INSERT INTO `sys_region` VALUES (1654, '410700', '新乡市', '410000', 2);
INSERT INTO `sys_region` VALUES (1655, '410702', '红旗区', '410700', 3);
INSERT INTO `sys_region` VALUES (1656, '410703', '卫滨区', '410700', 3);
INSERT INTO `sys_region` VALUES (1657, '410704', '凤泉区', '410700', 3);
INSERT INTO `sys_region` VALUES (1658, '410711', '牧野区', '410700', 3);
INSERT INTO `sys_region` VALUES (1659, '410721', '新乡县', '410700', 3);
INSERT INTO `sys_region` VALUES (1660, '410724', '获嘉县', '410700', 3);
INSERT INTO `sys_region` VALUES (1661, '410725', '原阳县', '410700', 3);
INSERT INTO `sys_region` VALUES (1662, '410726', '延津县', '410700', 3);
INSERT INTO `sys_region` VALUES (1663, '410727', '封丘县', '410700', 3);
INSERT INTO `sys_region` VALUES (1664, '410771', '新乡高新技术产业开发区', '410700', 3);
INSERT INTO `sys_region` VALUES (1665, '410772', '新乡经济技术开发区', '410700', 3);
INSERT INTO `sys_region` VALUES (1666, '410773', '新乡市平原城乡一体化示范区', '410700', 3);
INSERT INTO `sys_region` VALUES (1667, '410781', '卫辉市', '410700', 3);
INSERT INTO `sys_region` VALUES (1668, '410782', '辉县市', '410700', 3);
INSERT INTO `sys_region` VALUES (1669, '410783', '长垣市', '410700', 3);
INSERT INTO `sys_region` VALUES (1670, '410800', '焦作市', '410000', 2);
INSERT INTO `sys_region` VALUES (1671, '410802', '解放区', '410800', 3);
INSERT INTO `sys_region` VALUES (1672, '410803', '中站区', '410800', 3);
INSERT INTO `sys_region` VALUES (1673, '410804', '马村区', '410800', 3);
INSERT INTO `sys_region` VALUES (1674, '410811', '山阳区', '410800', 3);
INSERT INTO `sys_region` VALUES (1675, '410821', '修武县', '410800', 3);
INSERT INTO `sys_region` VALUES (1676, '410822', '博爱县', '410800', 3);
INSERT INTO `sys_region` VALUES (1677, '410823', '武陟县', '410800', 3);
INSERT INTO `sys_region` VALUES (1678, '410825', '温县', '410800', 3);
INSERT INTO `sys_region` VALUES (1679, '410871', '焦作城乡一体化示范区', '410800', 3);
INSERT INTO `sys_region` VALUES (1680, '410882', '沁阳市', '410800', 3);
INSERT INTO `sys_region` VALUES (1681, '410883', '孟州市', '410800', 3);
INSERT INTO `sys_region` VALUES (1682, '410900', '濮阳市', '410000', 2);
INSERT INTO `sys_region` VALUES (1683, '410902', '华龙区', '410900', 3);
INSERT INTO `sys_region` VALUES (1684, '410922', '清丰县', '410900', 3);
INSERT INTO `sys_region` VALUES (1685, '410923', '南乐县', '410900', 3);
INSERT INTO `sys_region` VALUES (1686, '410926', '范县', '410900', 3);
INSERT INTO `sys_region` VALUES (1687, '410927', '台前县', '410900', 3);
INSERT INTO `sys_region` VALUES (1688, '410928', '濮阳县', '410900', 3);
INSERT INTO `sys_region` VALUES (1689, '410971', '河南濮阳工业园区', '410900', 3);
INSERT INTO `sys_region` VALUES (1690, '410972', '濮阳经济技术开发区', '410900', 3);
INSERT INTO `sys_region` VALUES (1691, '411000', '许昌市', '410000', 2);
INSERT INTO `sys_region` VALUES (1692, '411002', '魏都区', '411000', 3);
INSERT INTO `sys_region` VALUES (1693, '411003', '建安区', '411000', 3);
INSERT INTO `sys_region` VALUES (1694, '411024', '鄢陵县', '411000', 3);
INSERT INTO `sys_region` VALUES (1695, '411025', '襄城县', '411000', 3);
INSERT INTO `sys_region` VALUES (1696, '411071', '许昌经济技术开发区', '411000', 3);
INSERT INTO `sys_region` VALUES (1697, '411081', '禹州市', '411000', 3);
INSERT INTO `sys_region` VALUES (1698, '411082', '长葛市', '411000', 3);
INSERT INTO `sys_region` VALUES (1699, '411100', '漯河市', '410000', 2);
INSERT INTO `sys_region` VALUES (1700, '411102', '源汇区', '411100', 3);
INSERT INTO `sys_region` VALUES (1701, '411103', '郾城区', '411100', 3);
INSERT INTO `sys_region` VALUES (1702, '411104', '召陵区', '411100', 3);
INSERT INTO `sys_region` VALUES (1703, '411121', '舞阳县', '411100', 3);
INSERT INTO `sys_region` VALUES (1704, '411122', '临颍县', '411100', 3);
INSERT INTO `sys_region` VALUES (1705, '411171', '漯河经济技术开发区', '411100', 3);
INSERT INTO `sys_region` VALUES (1706, '411200', '三门峡市', '410000', 2);
INSERT INTO `sys_region` VALUES (1707, '411202', '湖滨区', '411200', 3);
INSERT INTO `sys_region` VALUES (1708, '411203', '陕州区', '411200', 3);
INSERT INTO `sys_region` VALUES (1709, '411221', '渑池县', '411200', 3);
INSERT INTO `sys_region` VALUES (1710, '411224', '卢氏县', '411200', 3);
INSERT INTO `sys_region` VALUES (1711, '411271', '河南三门峡经济开发区', '411200', 3);
INSERT INTO `sys_region` VALUES (1712, '411281', '义马市', '411200', 3);
INSERT INTO `sys_region` VALUES (1713, '411282', '灵宝市', '411200', 3);
INSERT INTO `sys_region` VALUES (1714, '411300', '南阳市', '410000', 2);
INSERT INTO `sys_region` VALUES (1715, '411302', '宛城区', '411300', 3);
INSERT INTO `sys_region` VALUES (1716, '411303', '卧龙区', '411300', 3);
INSERT INTO `sys_region` VALUES (1717, '411321', '南召县', '411300', 3);
INSERT INTO `sys_region` VALUES (1718, '411322', '方城县', '411300', 3);
INSERT INTO `sys_region` VALUES (1719, '411323', '西峡县', '411300', 3);
INSERT INTO `sys_region` VALUES (1720, '411324', '镇平县', '411300', 3);
INSERT INTO `sys_region` VALUES (1721, '411325', '内乡县', '411300', 3);
INSERT INTO `sys_region` VALUES (1722, '411326', '淅川县', '411300', 3);
INSERT INTO `sys_region` VALUES (1723, '411327', '社旗县', '411300', 3);
INSERT INTO `sys_region` VALUES (1724, '411328', '唐河县', '411300', 3);
INSERT INTO `sys_region` VALUES (1725, '411329', '新野县', '411300', 3);
INSERT INTO `sys_region` VALUES (1726, '411330', '桐柏县', '411300', 3);
INSERT INTO `sys_region` VALUES (1727, '411371', '南阳高新技术产业开发区', '411300', 3);
INSERT INTO `sys_region` VALUES (1728, '411372', '南阳市城乡一体化示范区', '411300', 3);
INSERT INTO `sys_region` VALUES (1729, '411381', '邓州市', '411300', 3);
INSERT INTO `sys_region` VALUES (1730, '411400', '商丘市', '410000', 2);
INSERT INTO `sys_region` VALUES (1731, '411402', '梁园区', '411400', 3);
INSERT INTO `sys_region` VALUES (1732, '411403', '睢阳区', '411400', 3);
INSERT INTO `sys_region` VALUES (1733, '411421', '民权县', '411400', 3);
INSERT INTO `sys_region` VALUES (1734, '411422', '睢县', '411400', 3);
INSERT INTO `sys_region` VALUES (1735, '411423', '宁陵县', '411400', 3);
INSERT INTO `sys_region` VALUES (1736, '411424', '柘城县', '411400', 3);
INSERT INTO `sys_region` VALUES (1737, '411425', '虞城县', '411400', 3);
INSERT INTO `sys_region` VALUES (1738, '411426', '夏邑县', '411400', 3);
INSERT INTO `sys_region` VALUES (1739, '411471', '豫东综合物流产业聚集区', '411400', 3);
INSERT INTO `sys_region` VALUES (1740, '411472', '河南商丘经济开发区', '411400', 3);
INSERT INTO `sys_region` VALUES (1741, '411481', '永城市', '411400', 3);
INSERT INTO `sys_region` VALUES (1742, '411500', '信阳市', '410000', 2);
INSERT INTO `sys_region` VALUES (1743, '411502', '浉河区', '411500', 3);
INSERT INTO `sys_region` VALUES (1744, '411503', '平桥区', '411500', 3);
INSERT INTO `sys_region` VALUES (1745, '411521', '罗山县', '411500', 3);
INSERT INTO `sys_region` VALUES (1746, '411522', '光山县', '411500', 3);
INSERT INTO `sys_region` VALUES (1747, '411523', '新县', '411500', 3);
INSERT INTO `sys_region` VALUES (1748, '411524', '商城县', '411500', 3);
INSERT INTO `sys_region` VALUES (1749, '411525', '固始县', '411500', 3);
INSERT INTO `sys_region` VALUES (1750, '411526', '潢川县', '411500', 3);
INSERT INTO `sys_region` VALUES (1751, '411527', '淮滨县', '411500', 3);
INSERT INTO `sys_region` VALUES (1752, '411528', '息县', '411500', 3);
INSERT INTO `sys_region` VALUES (1753, '411571', '信阳高新技术产业开发区', '411500', 3);
INSERT INTO `sys_region` VALUES (1754, '411600', '周口市', '410000', 2);
INSERT INTO `sys_region` VALUES (1755, '411602', '川汇区', '411600', 3);
INSERT INTO `sys_region` VALUES (1756, '411603', '淮阳区', '411600', 3);
INSERT INTO `sys_region` VALUES (1757, '411621', '扶沟县', '411600', 3);
INSERT INTO `sys_region` VALUES (1758, '411622', '西华县', '411600', 3);
INSERT INTO `sys_region` VALUES (1759, '411623', '商水县', '411600', 3);
INSERT INTO `sys_region` VALUES (1760, '411624', '沈丘县', '411600', 3);
INSERT INTO `sys_region` VALUES (1761, '411625', '郸城县', '411600', 3);
INSERT INTO `sys_region` VALUES (1762, '411627', '太康县', '411600', 3);
INSERT INTO `sys_region` VALUES (1763, '411628', '鹿邑县', '411600', 3);
INSERT INTO `sys_region` VALUES (1764, '411671', '河南周口经济开发区', '411600', 3);
INSERT INTO `sys_region` VALUES (1765, '411681', '项城市', '411600', 3);
INSERT INTO `sys_region` VALUES (1766, '411700', '驻马店市', '410000', 2);
INSERT INTO `sys_region` VALUES (1767, '411702', '驿城区', '411700', 3);
INSERT INTO `sys_region` VALUES (1768, '411721', '西平县', '411700', 3);
INSERT INTO `sys_region` VALUES (1769, '411722', '上蔡县', '411700', 3);
INSERT INTO `sys_region` VALUES (1770, '411723', '平舆县', '411700', 3);
INSERT INTO `sys_region` VALUES (1771, '411724', '正阳县', '411700', 3);
INSERT INTO `sys_region` VALUES (1772, '411725', '确山县', '411700', 3);
INSERT INTO `sys_region` VALUES (1773, '411726', '泌阳县', '411700', 3);
INSERT INTO `sys_region` VALUES (1774, '411727', '汝南县', '411700', 3);
INSERT INTO `sys_region` VALUES (1775, '411728', '遂平县', '411700', 3);
INSERT INTO `sys_region` VALUES (1776, '411729', '新蔡县', '411700', 3);
INSERT INTO `sys_region` VALUES (1777, '411771', '河南驻马店经济开发区', '411700', 3);
INSERT INTO `sys_region` VALUES (1778, '419001', '济源市', '410000', 2);
INSERT INTO `sys_region` VALUES (1779, '419001', '济源市', '419001', 3);
INSERT INTO `sys_region` VALUES (1780, '420000', '湖北省', NULL, 1);
INSERT INTO `sys_region` VALUES (1781, '420100', '武汉市', '420000', 2);
INSERT INTO `sys_region` VALUES (1782, '420102', '江岸区', '420100', 3);
INSERT INTO `sys_region` VALUES (1783, '420103', '江汉区', '420100', 3);
INSERT INTO `sys_region` VALUES (1784, '420104', '硚口区', '420100', 3);
INSERT INTO `sys_region` VALUES (1785, '420105', '汉阳区', '420100', 3);
INSERT INTO `sys_region` VALUES (1786, '420106', '武昌区', '420100', 3);
INSERT INTO `sys_region` VALUES (1787, '420107', '青山区', '420100', 3);
INSERT INTO `sys_region` VALUES (1788, '420111', '洪山区', '420100', 3);
INSERT INTO `sys_region` VALUES (1789, '420112', '东西湖区', '420100', 3);
INSERT INTO `sys_region` VALUES (1790, '420113', '汉南区', '420100', 3);
INSERT INTO `sys_region` VALUES (1791, '420114', '蔡甸区', '420100', 3);
INSERT INTO `sys_region` VALUES (1792, '420115', '江夏区', '420100', 3);
INSERT INTO `sys_region` VALUES (1793, '420116', '黄陂区', '420100', 3);
INSERT INTO `sys_region` VALUES (1794, '420117', '新洲区', '420100', 3);
INSERT INTO `sys_region` VALUES (1795, '420200', '黄石市', '420000', 2);
INSERT INTO `sys_region` VALUES (1796, '420202', '黄石港区', '420200', 3);
INSERT INTO `sys_region` VALUES (1797, '420203', '西塞山区', '420200', 3);
INSERT INTO `sys_region` VALUES (1798, '420204', '下陆区', '420200', 3);
INSERT INTO `sys_region` VALUES (1799, '420205', '铁山区', '420200', 3);
INSERT INTO `sys_region` VALUES (1800, '420222', '阳新县', '420200', 3);
INSERT INTO `sys_region` VALUES (1801, '420281', '大冶市', '420200', 3);
INSERT INTO `sys_region` VALUES (1802, '420300', '十堰市', '420000', 2);
INSERT INTO `sys_region` VALUES (1803, '420302', '茅箭区', '420300', 3);
INSERT INTO `sys_region` VALUES (1804, '420303', '张湾区', '420300', 3);
INSERT INTO `sys_region` VALUES (1805, '420304', '郧阳区', '420300', 3);
INSERT INTO `sys_region` VALUES (1806, '420322', '郧西县', '420300', 3);
INSERT INTO `sys_region` VALUES (1807, '420323', '竹山县', '420300', 3);
INSERT INTO `sys_region` VALUES (1808, '420324', '竹溪县', '420300', 3);
INSERT INTO `sys_region` VALUES (1809, '420325', '房县', '420300', 3);
INSERT INTO `sys_region` VALUES (1810, '420381', '丹江口市', '420300', 3);
INSERT INTO `sys_region` VALUES (1811, '420500', '宜昌市', '420000', 2);
INSERT INTO `sys_region` VALUES (1812, '420502', '西陵区', '420500', 3);
INSERT INTO `sys_region` VALUES (1813, '420503', '伍家岗区', '420500', 3);
INSERT INTO `sys_region` VALUES (1814, '420504', '点军区', '420500', 3);
INSERT INTO `sys_region` VALUES (1815, '420505', '猇亭区', '420500', 3);
INSERT INTO `sys_region` VALUES (1816, '420506', '夷陵区', '420500', 3);
INSERT INTO `sys_region` VALUES (1817, '420525', '远安县', '420500', 3);
INSERT INTO `sys_region` VALUES (1818, '420526', '兴山县', '420500', 3);
INSERT INTO `sys_region` VALUES (1819, '420527', '秭归县', '420500', 3);
INSERT INTO `sys_region` VALUES (1820, '420528', '长阳土家族自治县', '420500', 3);
INSERT INTO `sys_region` VALUES (1821, '420529', '五峰土家族自治县', '420500', 3);
INSERT INTO `sys_region` VALUES (1822, '420581', '宜都市', '420500', 3);
INSERT INTO `sys_region` VALUES (1823, '420582', '当阳市', '420500', 3);
INSERT INTO `sys_region` VALUES (1824, '420583', '枝江市', '420500', 3);
INSERT INTO `sys_region` VALUES (1825, '420600', '襄阳市', '420000', 2);
INSERT INTO `sys_region` VALUES (1826, '420602', '襄城区', '420600', 3);
INSERT INTO `sys_region` VALUES (1827, '420606', '樊城区', '420600', 3);
INSERT INTO `sys_region` VALUES (1828, '420607', '襄州区', '420600', 3);
INSERT INTO `sys_region` VALUES (1829, '420624', '南漳县', '420600', 3);
INSERT INTO `sys_region` VALUES (1830, '420625', '谷城县', '420600', 3);
INSERT INTO `sys_region` VALUES (1831, '420626', '保康县', '420600', 3);
INSERT INTO `sys_region` VALUES (1832, '420682', '老河口市', '420600', 3);
INSERT INTO `sys_region` VALUES (1833, '420683', '枣阳市', '420600', 3);
INSERT INTO `sys_region` VALUES (1834, '420684', '宜城市', '420600', 3);
INSERT INTO `sys_region` VALUES (1835, '420700', '鄂州市', '420000', 2);
INSERT INTO `sys_region` VALUES (1836, '420702', '梁子湖区', '420700', 3);
INSERT INTO `sys_region` VALUES (1837, '420703', '华容区', '420700', 3);
INSERT INTO `sys_region` VALUES (1838, '420704', '鄂城区', '420700', 3);
INSERT INTO `sys_region` VALUES (1839, '420800', '荆门市', '420000', 2);
INSERT INTO `sys_region` VALUES (1840, '420802', '东宝区', '420800', 3);
INSERT INTO `sys_region` VALUES (1841, '420804', '掇刀区', '420800', 3);
INSERT INTO `sys_region` VALUES (1842, '420822', '沙洋县', '420800', 3);
INSERT INTO `sys_region` VALUES (1843, '420881', '钟祥市', '420800', 3);
INSERT INTO `sys_region` VALUES (1844, '420882', '京山市', '420800', 3);
INSERT INTO `sys_region` VALUES (1845, '420900', '孝感市', '420000', 2);
INSERT INTO `sys_region` VALUES (1846, '420902', '孝南区', '420900', 3);
INSERT INTO `sys_region` VALUES (1847, '420921', '孝昌县', '420900', 3);
INSERT INTO `sys_region` VALUES (1848, '420922', '大悟县', '420900', 3);
INSERT INTO `sys_region` VALUES (1849, '420923', '云梦县', '420900', 3);
INSERT INTO `sys_region` VALUES (1850, '420981', '应城市', '420900', 3);
INSERT INTO `sys_region` VALUES (1851, '420982', '安陆市', '420900', 3);
INSERT INTO `sys_region` VALUES (1852, '420984', '汉川市', '420900', 3);
INSERT INTO `sys_region` VALUES (1853, '421000', '荆州市', '420000', 2);
INSERT INTO `sys_region` VALUES (1854, '421002', '沙市区', '421000', 3);
INSERT INTO `sys_region` VALUES (1855, '421003', '荆州区', '421000', 3);
INSERT INTO `sys_region` VALUES (1856, '421022', '公安县', '421000', 3);
INSERT INTO `sys_region` VALUES (1857, '421024', '江陵县', '421000', 3);
INSERT INTO `sys_region` VALUES (1858, '421071', '荆州经济技术开发区', '421000', 3);
INSERT INTO `sys_region` VALUES (1859, '421081', '石首市', '421000', 3);
INSERT INTO `sys_region` VALUES (1860, '421083', '洪湖市', '421000', 3);
INSERT INTO `sys_region` VALUES (1861, '421087', '松滋市', '421000', 3);
INSERT INTO `sys_region` VALUES (1862, '421088', '监利市', '421000', 3);
INSERT INTO `sys_region` VALUES (1863, '421100', '黄冈市', '420000', 2);
INSERT INTO `sys_region` VALUES (1864, '421102', '黄州区', '421100', 3);
INSERT INTO `sys_region` VALUES (1865, '421121', '团风县', '421100', 3);
INSERT INTO `sys_region` VALUES (1866, '421122', '红安县', '421100', 3);
INSERT INTO `sys_region` VALUES (1867, '421123', '罗田县', '421100', 3);
INSERT INTO `sys_region` VALUES (1868, '421124', '英山县', '421100', 3);
INSERT INTO `sys_region` VALUES (1869, '421125', '浠水县', '421100', 3);
INSERT INTO `sys_region` VALUES (1870, '421126', '蕲春县', '421100', 3);
INSERT INTO `sys_region` VALUES (1871, '421127', '黄梅县', '421100', 3);
INSERT INTO `sys_region` VALUES (1872, '421171', '龙感湖管理区', '421100', 3);
INSERT INTO `sys_region` VALUES (1873, '421181', '麻城市', '421100', 3);
INSERT INTO `sys_region` VALUES (1874, '421182', '武穴市', '421100', 3);
INSERT INTO `sys_region` VALUES (1875, '421200', '咸宁市', '420000', 2);
INSERT INTO `sys_region` VALUES (1876, '421202', '咸安区', '421200', 3);
INSERT INTO `sys_region` VALUES (1877, '421221', '嘉鱼县', '421200', 3);
INSERT INTO `sys_region` VALUES (1878, '421222', '通城县', '421200', 3);
INSERT INTO `sys_region` VALUES (1879, '421223', '崇阳县', '421200', 3);
INSERT INTO `sys_region` VALUES (1880, '421224', '通山县', '421200', 3);
INSERT INTO `sys_region` VALUES (1881, '421281', '赤壁市', '421200', 3);
INSERT INTO `sys_region` VALUES (1882, '421300', '随州市', '420000', 2);
INSERT INTO `sys_region` VALUES (1883, '421303', '曾都区', '421300', 3);
INSERT INTO `sys_region` VALUES (1884, '421321', '随县', '421300', 3);
INSERT INTO `sys_region` VALUES (1885, '421381', '广水市', '421300', 3);
INSERT INTO `sys_region` VALUES (1886, '422800', '恩施土家族苗族自治州', '420000', 2);
INSERT INTO `sys_region` VALUES (1887, '422801', '恩施市', '422800', 3);
INSERT INTO `sys_region` VALUES (1888, '422802', '利川市', '422800', 3);
INSERT INTO `sys_region` VALUES (1889, '422822', '建始县', '422800', 3);
INSERT INTO `sys_region` VALUES (1890, '422823', '巴东县', '422800', 3);
INSERT INTO `sys_region` VALUES (1891, '422825', '宣恩县', '422800', 3);
INSERT INTO `sys_region` VALUES (1892, '422826', '咸丰县', '422800', 3);
INSERT INTO `sys_region` VALUES (1893, '422827', '来凤县', '422800', 3);
INSERT INTO `sys_region` VALUES (1894, '422828', '鹤峰县', '422800', 3);
INSERT INTO `sys_region` VALUES (1895, '429004', '仙桃市', '420000', 2);
INSERT INTO `sys_region` VALUES (1896, '429004', '仙桃市', '429004', 3);
INSERT INTO `sys_region` VALUES (1897, '429005', '潜江市', '420000', 2);
INSERT INTO `sys_region` VALUES (1898, '429005', '潜江市', '429005', 3);
INSERT INTO `sys_region` VALUES (1899, '429006', '天门市', '420000', 2);
INSERT INTO `sys_region` VALUES (1900, '429006', '天门市', '429006', 3);
INSERT INTO `sys_region` VALUES (1901, '429021', '神农架林区', '420000', 2);
INSERT INTO `sys_region` VALUES (1902, '429021', '神农架林区', '429021', 3);
INSERT INTO `sys_region` VALUES (1903, '430000', '湖南省', NULL, 1);
INSERT INTO `sys_region` VALUES (1904, '430100', '长沙市', '430000', 2);
INSERT INTO `sys_region` VALUES (1905, '430102', '芙蓉区', '430100', 3);
INSERT INTO `sys_region` VALUES (1906, '430103', '天心区', '430100', 3);
INSERT INTO `sys_region` VALUES (1907, '430104', '岳麓区', '430100', 3);
INSERT INTO `sys_region` VALUES (1908, '430105', '开福区', '430100', 3);
INSERT INTO `sys_region` VALUES (1909, '430111', '雨花区', '430100', 3);
INSERT INTO `sys_region` VALUES (1910, '430112', '望城区', '430100', 3);
INSERT INTO `sys_region` VALUES (1911, '430121', '长沙县', '430100', 3);
INSERT INTO `sys_region` VALUES (1912, '430181', '浏阳市', '430100', 3);
INSERT INTO `sys_region` VALUES (1913, '430182', '宁乡市', '430100', 3);
INSERT INTO `sys_region` VALUES (1914, '430200', '株洲市', '430000', 2);
INSERT INTO `sys_region` VALUES (1915, '430202', '荷塘区', '430200', 3);
INSERT INTO `sys_region` VALUES (1916, '430203', '芦淞区', '430200', 3);
INSERT INTO `sys_region` VALUES (1917, '430204', '石峰区', '430200', 3);
INSERT INTO `sys_region` VALUES (1918, '430211', '天元区', '430200', 3);
INSERT INTO `sys_region` VALUES (1919, '430212', '渌口区', '430200', 3);
INSERT INTO `sys_region` VALUES (1920, '430223', '攸县', '430200', 3);
INSERT INTO `sys_region` VALUES (1921, '430224', '茶陵县', '430200', 3);
INSERT INTO `sys_region` VALUES (1922, '430225', '炎陵县', '430200', 3);
INSERT INTO `sys_region` VALUES (1923, '430281', '醴陵市', '430200', 3);
INSERT INTO `sys_region` VALUES (1924, '430300', '湘潭市', '430000', 2);
INSERT INTO `sys_region` VALUES (1925, '430302', '雨湖区', '430300', 3);
INSERT INTO `sys_region` VALUES (1926, '430304', '岳塘区', '430300', 3);
INSERT INTO `sys_region` VALUES (1927, '430321', '湘潭县', '430300', 3);
INSERT INTO `sys_region` VALUES (1928, '430371', '湖南湘潭高新技术产业园区', '430300', 3);
INSERT INTO `sys_region` VALUES (1929, '430372', '湘潭昭山示范区', '430300', 3);
INSERT INTO `sys_region` VALUES (1930, '430373', '湘潭九华示范区', '430300', 3);
INSERT INTO `sys_region` VALUES (1931, '430381', '湘乡市', '430300', 3);
INSERT INTO `sys_region` VALUES (1932, '430382', '韶山市', '430300', 3);
INSERT INTO `sys_region` VALUES (1933, '430400', '衡阳市', '430000', 2);
INSERT INTO `sys_region` VALUES (1934, '430405', '珠晖区', '430400', 3);
INSERT INTO `sys_region` VALUES (1935, '430406', '雁峰区', '430400', 3);
INSERT INTO `sys_region` VALUES (1936, '430407', '石鼓区', '430400', 3);
INSERT INTO `sys_region` VALUES (1937, '430408', '蒸湘区', '430400', 3);
INSERT INTO `sys_region` VALUES (1938, '430412', '南岳区', '430400', 3);
INSERT INTO `sys_region` VALUES (1939, '430421', '衡阳县', '430400', 3);
INSERT INTO `sys_region` VALUES (1940, '430422', '衡南县', '430400', 3);
INSERT INTO `sys_region` VALUES (1941, '430423', '衡山县', '430400', 3);
INSERT INTO `sys_region` VALUES (1942, '430424', '衡东县', '430400', 3);
INSERT INTO `sys_region` VALUES (1943, '430426', '祁东县', '430400', 3);
INSERT INTO `sys_region` VALUES (1944, '430471', '衡阳综合保税区', '430400', 3);
INSERT INTO `sys_region` VALUES (1945, '430472', '湖南衡阳高新技术产业园区', '430400', 3);
INSERT INTO `sys_region` VALUES (1946, '430473', '湖南衡阳松木经济开发区', '430400', 3);
INSERT INTO `sys_region` VALUES (1947, '430481', '耒阳市', '430400', 3);
INSERT INTO `sys_region` VALUES (1948, '430482', '常宁市', '430400', 3);
INSERT INTO `sys_region` VALUES (1949, '430500', '邵阳市', '430000', 2);
INSERT INTO `sys_region` VALUES (1950, '430502', '双清区', '430500', 3);
INSERT INTO `sys_region` VALUES (1951, '430503', '大祥区', '430500', 3);
INSERT INTO `sys_region` VALUES (1952, '430511', '北塔区', '430500', 3);
INSERT INTO `sys_region` VALUES (1953, '430522', '新邵县', '430500', 3);
INSERT INTO `sys_region` VALUES (1954, '430523', '邵阳县', '430500', 3);
INSERT INTO `sys_region` VALUES (1955, '430524', '隆回县', '430500', 3);
INSERT INTO `sys_region` VALUES (1956, '430525', '洞口县', '430500', 3);
INSERT INTO `sys_region` VALUES (1957, '430527', '绥宁县', '430500', 3);
INSERT INTO `sys_region` VALUES (1958, '430528', '新宁县', '430500', 3);
INSERT INTO `sys_region` VALUES (1959, '430529', '城步苗族自治县', '430500', 3);
INSERT INTO `sys_region` VALUES (1960, '430581', '武冈市', '430500', 3);
INSERT INTO `sys_region` VALUES (1961, '430582', '邵东市', '430500', 3);
INSERT INTO `sys_region` VALUES (1962, '430600', '岳阳市', '430000', 2);
INSERT INTO `sys_region` VALUES (1963, '430602', '岳阳楼区', '430600', 3);
INSERT INTO `sys_region` VALUES (1964, '430603', '云溪区', '430600', 3);
INSERT INTO `sys_region` VALUES (1965, '430611', '君山区', '430600', 3);
INSERT INTO `sys_region` VALUES (1966, '430621', '岳阳县', '430600', 3);
INSERT INTO `sys_region` VALUES (1967, '430623', '华容县', '430600', 3);
INSERT INTO `sys_region` VALUES (1968, '430624', '湘阴县', '430600', 3);
INSERT INTO `sys_region` VALUES (1969, '430626', '平江县', '430600', 3);
INSERT INTO `sys_region` VALUES (1970, '430671', '岳阳市屈原管理区', '430600', 3);
INSERT INTO `sys_region` VALUES (1971, '430681', '汨罗市', '430600', 3);
INSERT INTO `sys_region` VALUES (1972, '430682', '临湘市', '430600', 3);
INSERT INTO `sys_region` VALUES (1973, '430700', '常德市', '430000', 2);
INSERT INTO `sys_region` VALUES (1974, '430702', '武陵区', '430700', 3);
INSERT INTO `sys_region` VALUES (1975, '430703', '鼎城区', '430700', 3);
INSERT INTO `sys_region` VALUES (1976, '430721', '安乡县', '430700', 3);
INSERT INTO `sys_region` VALUES (1977, '430722', '汉寿县', '430700', 3);
INSERT INTO `sys_region` VALUES (1978, '430723', '澧县', '430700', 3);
INSERT INTO `sys_region` VALUES (1979, '430724', '临澧县', '430700', 3);
INSERT INTO `sys_region` VALUES (1980, '430725', '桃源县', '430700', 3);
INSERT INTO `sys_region` VALUES (1981, '430726', '石门县', '430700', 3);
INSERT INTO `sys_region` VALUES (1982, '430771', '常德市西洞庭管理区', '430700', 3);
INSERT INTO `sys_region` VALUES (1983, '430781', '津市市', '430700', 3);
INSERT INTO `sys_region` VALUES (1984, '430800', '张家界市', '430000', 2);
INSERT INTO `sys_region` VALUES (1985, '430802', '永定区', '430800', 3);
INSERT INTO `sys_region` VALUES (1986, '430811', '武陵源区', '430800', 3);
INSERT INTO `sys_region` VALUES (1987, '430821', '慈利县', '430800', 3);
INSERT INTO `sys_region` VALUES (1988, '430822', '桑植县', '430800', 3);
INSERT INTO `sys_region` VALUES (1989, '430900', '益阳市', '430000', 2);
INSERT INTO `sys_region` VALUES (1990, '430902', '资阳区', '430900', 3);
INSERT INTO `sys_region` VALUES (1991, '430903', '赫山区', '430900', 3);
INSERT INTO `sys_region` VALUES (1992, '430921', '南县', '430900', 3);
INSERT INTO `sys_region` VALUES (1993, '430922', '桃江县', '430900', 3);
INSERT INTO `sys_region` VALUES (1994, '430923', '安化县', '430900', 3);
INSERT INTO `sys_region` VALUES (1995, '430971', '益阳市大通湖管理区', '430900', 3);
INSERT INTO `sys_region` VALUES (1996, '430972', '湖南益阳高新技术产业园区', '430900', 3);
INSERT INTO `sys_region` VALUES (1997, '430981', '沅江市', '430900', 3);
INSERT INTO `sys_region` VALUES (1998, '431000', '郴州市', '430000', 2);
INSERT INTO `sys_region` VALUES (1999, '431002', '北湖区', '431000', 3);
INSERT INTO `sys_region` VALUES (2000, '431003', '苏仙区', '431000', 3);
INSERT INTO `sys_region` VALUES (2001, '431021', '桂阳县', '431000', 3);
INSERT INTO `sys_region` VALUES (2002, '431022', '宜章县', '431000', 3);
INSERT INTO `sys_region` VALUES (2003, '431023', '永兴县', '431000', 3);
INSERT INTO `sys_region` VALUES (2004, '431024', '嘉禾县', '431000', 3);
INSERT INTO `sys_region` VALUES (2005, '431025', '临武县', '431000', 3);
INSERT INTO `sys_region` VALUES (2006, '431026', '汝城县', '431000', 3);
INSERT INTO `sys_region` VALUES (2007, '431027', '桂东县', '431000', 3);
INSERT INTO `sys_region` VALUES (2008, '431028', '安仁县', '431000', 3);
INSERT INTO `sys_region` VALUES (2009, '431081', '资兴市', '431000', 3);
INSERT INTO `sys_region` VALUES (2010, '431100', '永州市', '430000', 2);
INSERT INTO `sys_region` VALUES (2011, '431102', '零陵区', '431100', 3);
INSERT INTO `sys_region` VALUES (2012, '431103', '冷水滩区', '431100', 3);
INSERT INTO `sys_region` VALUES (2013, '431122', '东安县', '431100', 3);
INSERT INTO `sys_region` VALUES (2014, '431123', '双牌县', '431100', 3);
INSERT INTO `sys_region` VALUES (2015, '431124', '道县', '431100', 3);
INSERT INTO `sys_region` VALUES (2016, '431125', '江永县', '431100', 3);
INSERT INTO `sys_region` VALUES (2017, '431126', '宁远县', '431100', 3);
INSERT INTO `sys_region` VALUES (2018, '431127', '蓝山县', '431100', 3);
INSERT INTO `sys_region` VALUES (2019, '431128', '新田县', '431100', 3);
INSERT INTO `sys_region` VALUES (2020, '431129', '江华瑶族自治县', '431100', 3);
INSERT INTO `sys_region` VALUES (2021, '431171', '永州经济技术开发区', '431100', 3);
INSERT INTO `sys_region` VALUES (2022, '431173', '永州市回龙圩管理区', '431100', 3);
INSERT INTO `sys_region` VALUES (2023, '431181', '祁阳市', '431100', 3);
INSERT INTO `sys_region` VALUES (2024, '431200', '怀化市', '430000', 2);
INSERT INTO `sys_region` VALUES (2025, '431202', '鹤城区', '431200', 3);
INSERT INTO `sys_region` VALUES (2026, '431221', '中方县', '431200', 3);
INSERT INTO `sys_region` VALUES (2027, '431222', '沅陵县', '431200', 3);
INSERT INTO `sys_region` VALUES (2028, '431223', '辰溪县', '431200', 3);
INSERT INTO `sys_region` VALUES (2029, '431224', '溆浦县', '431200', 3);
INSERT INTO `sys_region` VALUES (2030, '431225', '会同县', '431200', 3);
INSERT INTO `sys_region` VALUES (2031, '431226', '麻阳苗族自治县', '431200', 3);
INSERT INTO `sys_region` VALUES (2032, '431227', '新晃侗族自治县', '431200', 3);
INSERT INTO `sys_region` VALUES (2033, '431228', '芷江侗族自治县', '431200', 3);
INSERT INTO `sys_region` VALUES (2034, '431229', '靖州苗族侗族自治县', '431200', 3);
INSERT INTO `sys_region` VALUES (2035, '431230', '通道侗族自治县', '431200', 3);
INSERT INTO `sys_region` VALUES (2036, '431271', '怀化市洪江管理区', '431200', 3);
INSERT INTO `sys_region` VALUES (2037, '431281', '洪江市', '431200', 3);
INSERT INTO `sys_region` VALUES (2038, '431300', '娄底市', '430000', 2);
INSERT INTO `sys_region` VALUES (2039, '431302', '娄星区', '431300', 3);
INSERT INTO `sys_region` VALUES (2040, '431321', '双峰县', '431300', 3);
INSERT INTO `sys_region` VALUES (2041, '431322', '新化县', '431300', 3);
INSERT INTO `sys_region` VALUES (2042, '431381', '冷水江市', '431300', 3);
INSERT INTO `sys_region` VALUES (2043, '431382', '涟源市', '431300', 3);
INSERT INTO `sys_region` VALUES (2044, '433100', '湘西土家族苗族自治州', '430000', 2);
INSERT INTO `sys_region` VALUES (2045, '433101', '吉首市', '433100', 3);
INSERT INTO `sys_region` VALUES (2046, '433122', '泸溪县', '433100', 3);
INSERT INTO `sys_region` VALUES (2047, '433123', '凤凰县', '433100', 3);
INSERT INTO `sys_region` VALUES (2048, '433124', '花垣县', '433100', 3);
INSERT INTO `sys_region` VALUES (2049, '433125', '保靖县', '433100', 3);
INSERT INTO `sys_region` VALUES (2050, '433126', '古丈县', '433100', 3);
INSERT INTO `sys_region` VALUES (2051, '433127', '永顺县', '433100', 3);
INSERT INTO `sys_region` VALUES (2052, '433130', '龙山县', '433100', 3);
INSERT INTO `sys_region` VALUES (2053, '440000', '广东省', NULL, 1);
INSERT INTO `sys_region` VALUES (2054, '440100', '广州市', '440000', 2);
INSERT INTO `sys_region` VALUES (2055, '440103', '荔湾区', '440100', 3);
INSERT INTO `sys_region` VALUES (2056, '440104', '越秀区', '440100', 3);
INSERT INTO `sys_region` VALUES (2057, '440105', '海珠区', '440100', 3);
INSERT INTO `sys_region` VALUES (2058, '440106', '天河区', '440100', 3);
INSERT INTO `sys_region` VALUES (2059, '440111', '白云区', '440100', 3);
INSERT INTO `sys_region` VALUES (2060, '440112', '黄埔区', '440100', 3);
INSERT INTO `sys_region` VALUES (2061, '440113', '番禺区', '440100', 3);
INSERT INTO `sys_region` VALUES (2062, '440114', '花都区', '440100', 3);
INSERT INTO `sys_region` VALUES (2063, '440115', '南沙区', '440100', 3);
INSERT INTO `sys_region` VALUES (2064, '440117', '从化区', '440100', 3);
INSERT INTO `sys_region` VALUES (2065, '440118', '增城区', '440100', 3);
INSERT INTO `sys_region` VALUES (2066, '440200', '韶关市', '440000', 2);
INSERT INTO `sys_region` VALUES (2067, '440203', '武江区', '440200', 3);
INSERT INTO `sys_region` VALUES (2068, '440204', '浈江区', '440200', 3);
INSERT INTO `sys_region` VALUES (2069, '440205', '曲江区', '440200', 3);
INSERT INTO `sys_region` VALUES (2070, '440222', '始兴县', '440200', 3);
INSERT INTO `sys_region` VALUES (2071, '440224', '仁化县', '440200', 3);
INSERT INTO `sys_region` VALUES (2072, '440229', '翁源县', '440200', 3);
INSERT INTO `sys_region` VALUES (2073, '440232', '乳源瑶族自治县', '440200', 3);
INSERT INTO `sys_region` VALUES (2074, '440233', '新丰县', '440200', 3);
INSERT INTO `sys_region` VALUES (2075, '440281', '乐昌市', '440200', 3);
INSERT INTO `sys_region` VALUES (2076, '440282', '南雄市', '440200', 3);
INSERT INTO `sys_region` VALUES (2077, '440300', '深圳市', '440000', 2);
INSERT INTO `sys_region` VALUES (2078, '440303', '罗湖区', '440300', 3);
INSERT INTO `sys_region` VALUES (2079, '440304', '福田区', '440300', 3);
INSERT INTO `sys_region` VALUES (2080, '440305', '南山区', '440300', 3);
INSERT INTO `sys_region` VALUES (2081, '440306', '宝安区', '440300', 3);
INSERT INTO `sys_region` VALUES (2082, '440307', '龙岗区', '440300', 3);
INSERT INTO `sys_region` VALUES (2083, '440308', '盐田区', '440300', 3);
INSERT INTO `sys_region` VALUES (2084, '440309', '龙华区', '440300', 3);
INSERT INTO `sys_region` VALUES (2085, '440310', '坪山区', '440300', 3);
INSERT INTO `sys_region` VALUES (2086, '440311', '光明区', '440300', 3);
INSERT INTO `sys_region` VALUES (2087, '440400', '珠海市', '440000', 2);
INSERT INTO `sys_region` VALUES (2088, '440402', '香洲区', '440400', 3);
INSERT INTO `sys_region` VALUES (2089, '440403', '斗门区', '440400', 3);
INSERT INTO `sys_region` VALUES (2090, '440404', '金湾区', '440400', 3);
INSERT INTO `sys_region` VALUES (2091, '440500', '汕头市', '440000', 2);
INSERT INTO `sys_region` VALUES (2092, '440507', '龙湖区', '440500', 3);
INSERT INTO `sys_region` VALUES (2093, '440511', '金平区', '440500', 3);
INSERT INTO `sys_region` VALUES (2094, '440512', '濠江区', '440500', 3);
INSERT INTO `sys_region` VALUES (2095, '440513', '潮阳区', '440500', 3);
INSERT INTO `sys_region` VALUES (2096, '440514', '潮南区', '440500', 3);
INSERT INTO `sys_region` VALUES (2097, '440515', '澄海区', '440500', 3);
INSERT INTO `sys_region` VALUES (2098, '440523', '南澳县', '440500', 3);
INSERT INTO `sys_region` VALUES (2099, '440600', '佛山市', '440000', 2);
INSERT INTO `sys_region` VALUES (2100, '440604', '禅城区', '440600', 3);
INSERT INTO `sys_region` VALUES (2101, '440605', '南海区', '440600', 3);
INSERT INTO `sys_region` VALUES (2102, '440606', '顺德区', '440600', 3);
INSERT INTO `sys_region` VALUES (2103, '440607', '三水区', '440600', 3);
INSERT INTO `sys_region` VALUES (2104, '440608', '高明区', '440600', 3);
INSERT INTO `sys_region` VALUES (2105, '440700', '江门市', '440000', 2);
INSERT INTO `sys_region` VALUES (2106, '440703', '蓬江区', '440700', 3);
INSERT INTO `sys_region` VALUES (2107, '440704', '江海区', '440700', 3);
INSERT INTO `sys_region` VALUES (2108, '440705', '新会区', '440700', 3);
INSERT INTO `sys_region` VALUES (2109, '440781', '台山市', '440700', 3);
INSERT INTO `sys_region` VALUES (2110, '440783', '开平市', '440700', 3);
INSERT INTO `sys_region` VALUES (2111, '440784', '鹤山市', '440700', 3);
INSERT INTO `sys_region` VALUES (2112, '440785', '恩平市', '440700', 3);
INSERT INTO `sys_region` VALUES (2113, '440800', '湛江市', '440000', 2);
INSERT INTO `sys_region` VALUES (2114, '440802', '赤坎区', '440800', 3);
INSERT INTO `sys_region` VALUES (2115, '440803', '霞山区', '440800', 3);
INSERT INTO `sys_region` VALUES (2116, '440804', '坡头区', '440800', 3);
INSERT INTO `sys_region` VALUES (2117, '440811', '麻章区', '440800', 3);
INSERT INTO `sys_region` VALUES (2118, '440823', '遂溪县', '440800', 3);
INSERT INTO `sys_region` VALUES (2119, '440825', '徐闻县', '440800', 3);
INSERT INTO `sys_region` VALUES (2120, '440881', '廉江市', '440800', 3);
INSERT INTO `sys_region` VALUES (2121, '440882', '雷州市', '440800', 3);
INSERT INTO `sys_region` VALUES (2122, '440883', '吴川市', '440800', 3);
INSERT INTO `sys_region` VALUES (2123, '440900', '茂名市', '440000', 2);
INSERT INTO `sys_region` VALUES (2124, '440902', '茂南区', '440900', 3);
INSERT INTO `sys_region` VALUES (2125, '440904', '电白区', '440900', 3);
INSERT INTO `sys_region` VALUES (2126, '440981', '高州市', '440900', 3);
INSERT INTO `sys_region` VALUES (2127, '440982', '化州市', '440900', 3);
INSERT INTO `sys_region` VALUES (2128, '440983', '信宜市', '440900', 3);
INSERT INTO `sys_region` VALUES (2129, '441200', '肇庆市', '440000', 2);
INSERT INTO `sys_region` VALUES (2130, '441202', '端州区', '441200', 3);
INSERT INTO `sys_region` VALUES (2131, '441203', '鼎湖区', '441200', 3);
INSERT INTO `sys_region` VALUES (2132, '441204', '高要区', '441200', 3);
INSERT INTO `sys_region` VALUES (2133, '441223', '广宁县', '441200', 3);
INSERT INTO `sys_region` VALUES (2134, '441224', '怀集县', '441200', 3);
INSERT INTO `sys_region` VALUES (2135, '441225', '封开县', '441200', 3);
INSERT INTO `sys_region` VALUES (2136, '441226', '德庆县', '441200', 3);
INSERT INTO `sys_region` VALUES (2137, '441284', '四会市', '441200', 3);
INSERT INTO `sys_region` VALUES (2138, '441300', '惠州市', '440000', 2);
INSERT INTO `sys_region` VALUES (2139, '441302', '惠城区', '441300', 3);
INSERT INTO `sys_region` VALUES (2140, '441303', '惠阳区', '441300', 3);
INSERT INTO `sys_region` VALUES (2141, '441322', '博罗县', '441300', 3);
INSERT INTO `sys_region` VALUES (2142, '441323', '惠东县', '441300', 3);
INSERT INTO `sys_region` VALUES (2143, '441324', '龙门县', '441300', 3);
INSERT INTO `sys_region` VALUES (2144, '441400', '梅州市', '440000', 2);
INSERT INTO `sys_region` VALUES (2145, '441402', '梅江区', '441400', 3);
INSERT INTO `sys_region` VALUES (2146, '441403', '梅县区', '441400', 3);
INSERT INTO `sys_region` VALUES (2147, '441422', '大埔县', '441400', 3);
INSERT INTO `sys_region` VALUES (2148, '441423', '丰顺县', '441400', 3);
INSERT INTO `sys_region` VALUES (2149, '441424', '五华县', '441400', 3);
INSERT INTO `sys_region` VALUES (2150, '441426', '平远县', '441400', 3);
INSERT INTO `sys_region` VALUES (2151, '441427', '蕉岭县', '441400', 3);
INSERT INTO `sys_region` VALUES (2152, '441481', '兴宁市', '441400', 3);
INSERT INTO `sys_region` VALUES (2153, '441500', '汕尾市', '440000', 2);
INSERT INTO `sys_region` VALUES (2154, '441502', '城区', '441500', 3);
INSERT INTO `sys_region` VALUES (2155, '441521', '海丰县', '441500', 3);
INSERT INTO `sys_region` VALUES (2156, '441523', '陆河县', '441500', 3);
INSERT INTO `sys_region` VALUES (2157, '441581', '陆丰市', '441500', 3);
INSERT INTO `sys_region` VALUES (2158, '441600', '河源市', '440000', 2);
INSERT INTO `sys_region` VALUES (2159, '441602', '源城区', '441600', 3);
INSERT INTO `sys_region` VALUES (2160, '441621', '紫金县', '441600', 3);
INSERT INTO `sys_region` VALUES (2161, '441622', '龙川县', '441600', 3);
INSERT INTO `sys_region` VALUES (2162, '441623', '连平县', '441600', 3);
INSERT INTO `sys_region` VALUES (2163, '441624', '和平县', '441600', 3);
INSERT INTO `sys_region` VALUES (2164, '441625', '东源县', '441600', 3);
INSERT INTO `sys_region` VALUES (2165, '441700', '阳江市', '440000', 2);
INSERT INTO `sys_region` VALUES (2166, '441702', '江城区', '441700', 3);
INSERT INTO `sys_region` VALUES (2167, '441704', '阳东区', '441700', 3);
INSERT INTO `sys_region` VALUES (2168, '441721', '阳西县', '441700', 3);
INSERT INTO `sys_region` VALUES (2169, '441781', '阳春市', '441700', 3);
INSERT INTO `sys_region` VALUES (2170, '441800', '清远市', '440000', 2);
INSERT INTO `sys_region` VALUES (2171, '441802', '清城区', '441800', 3);
INSERT INTO `sys_region` VALUES (2172, '441803', '清新区', '441800', 3);
INSERT INTO `sys_region` VALUES (2173, '441821', '佛冈县', '441800', 3);
INSERT INTO `sys_region` VALUES (2174, '441823', '阳山县', '441800', 3);
INSERT INTO `sys_region` VALUES (2175, '441825', '连山壮族瑶族自治县', '441800', 3);
INSERT INTO `sys_region` VALUES (2176, '441826', '连南瑶族自治县', '441800', 3);
INSERT INTO `sys_region` VALUES (2177, '441881', '英德市', '441800', 3);
INSERT INTO `sys_region` VALUES (2178, '441882', '连州市', '441800', 3);
INSERT INTO `sys_region` VALUES (2179, '441900', '东莞市', '440000', 2);
INSERT INTO `sys_region` VALUES (2180, '441900', '东城街道', '441900', 3);
INSERT INTO `sys_region` VALUES (2181, '441900', '南城街道', '441900', 3);
INSERT INTO `sys_region` VALUES (2182, '441900', '万江街道', '441900', 3);
INSERT INTO `sys_region` VALUES (2183, '441900', '莞城街道', '441900', 3);
INSERT INTO `sys_region` VALUES (2184, '441900', '石碣镇', '441900', 3);
INSERT INTO `sys_region` VALUES (2185, '441900', '石龙镇', '441900', 3);
INSERT INTO `sys_region` VALUES (2186, '441900', '茶山镇', '441900', 3);
INSERT INTO `sys_region` VALUES (2187, '441900', '石排镇', '441900', 3);
INSERT INTO `sys_region` VALUES (2188, '441900', '企石镇', '441900', 3);
INSERT INTO `sys_region` VALUES (2189, '441900', '横沥镇', '441900', 3);
INSERT INTO `sys_region` VALUES (2190, '441900', '桥头镇', '441900', 3);
INSERT INTO `sys_region` VALUES (2191, '441900', '谢岗镇', '441900', 3);
INSERT INTO `sys_region` VALUES (2192, '441900', '东坑镇', '441900', 3);
INSERT INTO `sys_region` VALUES (2193, '441900', '常平镇', '441900', 3);
INSERT INTO `sys_region` VALUES (2194, '441900', '寮步镇', '441900', 3);
INSERT INTO `sys_region` VALUES (2195, '441900', '樟木头镇', '441900', 3);
INSERT INTO `sys_region` VALUES (2196, '441900', '大朗镇', '441900', 3);
INSERT INTO `sys_region` VALUES (2197, '441900', '黄江镇', '441900', 3);
INSERT INTO `sys_region` VALUES (2198, '441900', '清溪镇', '441900', 3);
INSERT INTO `sys_region` VALUES (2199, '441900', '塘厦镇', '441900', 3);
INSERT INTO `sys_region` VALUES (2200, '441900', '凤岗镇', '441900', 3);
INSERT INTO `sys_region` VALUES (2201, '441900', '大岭山镇', '441900', 3);
INSERT INTO `sys_region` VALUES (2202, '441900', '长安镇', '441900', 3);
INSERT INTO `sys_region` VALUES (2203, '441900', '虎门镇', '441900', 3);
INSERT INTO `sys_region` VALUES (2204, '441900', '厚街镇', '441900', 3);
INSERT INTO `sys_region` VALUES (2205, '441900', '沙田镇', '441900', 3);
INSERT INTO `sys_region` VALUES (2206, '441900', '道滘镇', '441900', 3);
INSERT INTO `sys_region` VALUES (2207, '441900', '洪梅镇', '441900', 3);
INSERT INTO `sys_region` VALUES (2208, '441900', '麻涌镇', '441900', 3);
INSERT INTO `sys_region` VALUES (2209, '441900', '望牛墩镇', '441900', 3);
INSERT INTO `sys_region` VALUES (2210, '441900', '中堂镇', '441900', 3);
INSERT INTO `sys_region` VALUES (2211, '441900', '高埗镇', '441900', 3);
INSERT INTO `sys_region` VALUES (2212, '441900', '松山湖', '441900', 3);
INSERT INTO `sys_region` VALUES (2213, '441900', '东莞港', '441900', 3);
INSERT INTO `sys_region` VALUES (2214, '441900', '东莞生态园', '441900', 3);
INSERT INTO `sys_region` VALUES (2215, '441900', '东莞滨海湾新区', '441900', 3);
INSERT INTO `sys_region` VALUES (2216, '442000', '中山市', '440000', 2);
INSERT INTO `sys_region` VALUES (2217, '442000', '石岐街道', '442000', 3);
INSERT INTO `sys_region` VALUES (2218, '442000', '东区街道', '442000', 3);
INSERT INTO `sys_region` VALUES (2219, '442000', '中山港街道', '442000', 3);
INSERT INTO `sys_region` VALUES (2220, '442000', '西区街道', '442000', 3);
INSERT INTO `sys_region` VALUES (2221, '442000', '南区街道', '442000', 3);
INSERT INTO `sys_region` VALUES (2222, '442000', '五桂山街道', '442000', 3);
INSERT INTO `sys_region` VALUES (2223, '442000', '民众街道', '442000', 3);
INSERT INTO `sys_region` VALUES (2224, '442000', '南朗街道', '442000', 3);
INSERT INTO `sys_region` VALUES (2225, '442000', '黄圃镇', '442000', 3);
INSERT INTO `sys_region` VALUES (2226, '442000', '东凤镇', '442000', 3);
INSERT INTO `sys_region` VALUES (2227, '442000', '古镇镇', '442000', 3);
INSERT INTO `sys_region` VALUES (2228, '442000', '沙溪镇', '442000', 3);
INSERT INTO `sys_region` VALUES (2229, '442000', '坦洲镇', '442000', 3);
INSERT INTO `sys_region` VALUES (2230, '442000', '港口镇', '442000', 3);
INSERT INTO `sys_region` VALUES (2231, '442000', '三角镇', '442000', 3);
INSERT INTO `sys_region` VALUES (2232, '442000', '横栏镇', '442000', 3);
INSERT INTO `sys_region` VALUES (2233, '442000', '南头镇', '442000', 3);
INSERT INTO `sys_region` VALUES (2234, '442000', '阜沙镇', '442000', 3);
INSERT INTO `sys_region` VALUES (2235, '442000', '三乡镇', '442000', 3);
INSERT INTO `sys_region` VALUES (2236, '442000', '板芙镇', '442000', 3);
INSERT INTO `sys_region` VALUES (2237, '442000', '大涌镇', '442000', 3);
INSERT INTO `sys_region` VALUES (2238, '442000', '神湾镇', '442000', 3);
INSERT INTO `sys_region` VALUES (2239, '442000', '小榄镇', '442000', 3);
INSERT INTO `sys_region` VALUES (2240, '445100', '潮州市', '440000', 2);
INSERT INTO `sys_region` VALUES (2241, '445102', '湘桥区', '445100', 3);
INSERT INTO `sys_region` VALUES (2242, '445103', '潮安区', '445100', 3);
INSERT INTO `sys_region` VALUES (2243, '445122', '饶平县', '445100', 3);
INSERT INTO `sys_region` VALUES (2244, '445200', '揭阳市', '440000', 2);
INSERT INTO `sys_region` VALUES (2245, '445202', '榕城区', '445200', 3);
INSERT INTO `sys_region` VALUES (2246, '445203', '揭东区', '445200', 3);
INSERT INTO `sys_region` VALUES (2247, '445222', '揭西县', '445200', 3);
INSERT INTO `sys_region` VALUES (2248, '445224', '惠来县', '445200', 3);
INSERT INTO `sys_region` VALUES (2249, '445281', '普宁市', '445200', 3);
INSERT INTO `sys_region` VALUES (2250, '445300', '云浮市', '440000', 2);
INSERT INTO `sys_region` VALUES (2251, '445302', '云城区', '445300', 3);
INSERT INTO `sys_region` VALUES (2252, '445303', '云安区', '445300', 3);
INSERT INTO `sys_region` VALUES (2253, '445321', '新兴县', '445300', 3);
INSERT INTO `sys_region` VALUES (2254, '445322', '郁南县', '445300', 3);
INSERT INTO `sys_region` VALUES (2255, '445381', '罗定市', '445300', 3);
INSERT INTO `sys_region` VALUES (2256, '450000', '广西壮族自治区', NULL, 1);
INSERT INTO `sys_region` VALUES (2257, '450100', '南宁市', '450000', 2);
INSERT INTO `sys_region` VALUES (2258, '450102', '兴宁区', '450100', 3);
INSERT INTO `sys_region` VALUES (2259, '450103', '青秀区', '450100', 3);
INSERT INTO `sys_region` VALUES (2260, '450105', '江南区', '450100', 3);
INSERT INTO `sys_region` VALUES (2261, '450107', '西乡塘区', '450100', 3);
INSERT INTO `sys_region` VALUES (2262, '450108', '良庆区', '450100', 3);
INSERT INTO `sys_region` VALUES (2263, '450109', '邕宁区', '450100', 3);
INSERT INTO `sys_region` VALUES (2264, '450110', '武鸣区', '450100', 3);
INSERT INTO `sys_region` VALUES (2265, '450123', '隆安县', '450100', 3);
INSERT INTO `sys_region` VALUES (2266, '450124', '马山县', '450100', 3);
INSERT INTO `sys_region` VALUES (2267, '450125', '上林县', '450100', 3);
INSERT INTO `sys_region` VALUES (2268, '450126', '宾阳县', '450100', 3);
INSERT INTO `sys_region` VALUES (2269, '450181', '横州市', '450100', 3);
INSERT INTO `sys_region` VALUES (2270, '450200', '柳州市', '450000', 2);
INSERT INTO `sys_region` VALUES (2271, '450202', '城中区', '450200', 3);
INSERT INTO `sys_region` VALUES (2272, '450203', '鱼峰区', '450200', 3);
INSERT INTO `sys_region` VALUES (2273, '450204', '柳南区', '450200', 3);
INSERT INTO `sys_region` VALUES (2274, '450205', '柳北区', '450200', 3);
INSERT INTO `sys_region` VALUES (2275, '450206', '柳江区', '450200', 3);
INSERT INTO `sys_region` VALUES (2276, '450222', '柳城县', '450200', 3);
INSERT INTO `sys_region` VALUES (2277, '450223', '鹿寨县', '450200', 3);
INSERT INTO `sys_region` VALUES (2278, '450224', '融安县', '450200', 3);
INSERT INTO `sys_region` VALUES (2279, '450225', '融水苗族自治县', '450200', 3);
INSERT INTO `sys_region` VALUES (2280, '450226', '三江侗族自治县', '450200', 3);
INSERT INTO `sys_region` VALUES (2281, '450300', '桂林市', '450000', 2);
INSERT INTO `sys_region` VALUES (2282, '450302', '秀峰区', '450300', 3);
INSERT INTO `sys_region` VALUES (2283, '450303', '叠彩区', '450300', 3);
INSERT INTO `sys_region` VALUES (2284, '450304', '象山区', '450300', 3);
INSERT INTO `sys_region` VALUES (2285, '450305', '七星区', '450300', 3);
INSERT INTO `sys_region` VALUES (2286, '450311', '雁山区', '450300', 3);
INSERT INTO `sys_region` VALUES (2287, '450312', '临桂区', '450300', 3);
INSERT INTO `sys_region` VALUES (2288, '450321', '阳朔县', '450300', 3);
INSERT INTO `sys_region` VALUES (2289, '450323', '灵川县', '450300', 3);
INSERT INTO `sys_region` VALUES (2290, '450324', '全州县', '450300', 3);
INSERT INTO `sys_region` VALUES (2291, '450325', '兴安县', '450300', 3);
INSERT INTO `sys_region` VALUES (2292, '450326', '永福县', '450300', 3);
INSERT INTO `sys_region` VALUES (2293, '450327', '灌阳县', '450300', 3);
INSERT INTO `sys_region` VALUES (2294, '450328', '龙胜各族自治县', '450300', 3);
INSERT INTO `sys_region` VALUES (2295, '450329', '资源县', '450300', 3);
INSERT INTO `sys_region` VALUES (2296, '450330', '平乐县', '450300', 3);
INSERT INTO `sys_region` VALUES (2297, '450332', '恭城瑶族自治县', '450300', 3);
INSERT INTO `sys_region` VALUES (2298, '450381', '荔浦市', '450300', 3);
INSERT INTO `sys_region` VALUES (2299, '450400', '梧州市', '450000', 2);
INSERT INTO `sys_region` VALUES (2300, '450403', '万秀区', '450400', 3);
INSERT INTO `sys_region` VALUES (2301, '450405', '长洲区', '450400', 3);
INSERT INTO `sys_region` VALUES (2302, '450406', '龙圩区', '450400', 3);
INSERT INTO `sys_region` VALUES (2303, '450421', '苍梧县', '450400', 3);
INSERT INTO `sys_region` VALUES (2304, '450422', '藤县', '450400', 3);
INSERT INTO `sys_region` VALUES (2305, '450423', '蒙山县', '450400', 3);
INSERT INTO `sys_region` VALUES (2306, '450481', '岑溪市', '450400', 3);
INSERT INTO `sys_region` VALUES (2307, '450500', '北海市', '450000', 2);
INSERT INTO `sys_region` VALUES (2308, '450502', '海城区', '450500', 3);
INSERT INTO `sys_region` VALUES (2309, '450503', '银海区', '450500', 3);
INSERT INTO `sys_region` VALUES (2310, '450512', '铁山港区', '450500', 3);
INSERT INTO `sys_region` VALUES (2311, '450521', '合浦县', '450500', 3);
INSERT INTO `sys_region` VALUES (2312, '450600', '防城港市', '450000', 2);
INSERT INTO `sys_region` VALUES (2313, '450602', '港口区', '450600', 3);
INSERT INTO `sys_region` VALUES (2314, '450603', '防城区', '450600', 3);
INSERT INTO `sys_region` VALUES (2315, '450621', '上思县', '450600', 3);
INSERT INTO `sys_region` VALUES (2316, '450681', '东兴市', '450600', 3);
INSERT INTO `sys_region` VALUES (2317, '450700', '钦州市', '450000', 2);
INSERT INTO `sys_region` VALUES (2318, '450702', '钦南区', '450700', 3);
INSERT INTO `sys_region` VALUES (2319, '450703', '钦北区', '450700', 3);
INSERT INTO `sys_region` VALUES (2320, '450721', '灵山县', '450700', 3);
INSERT INTO `sys_region` VALUES (2321, '450722', '浦北县', '450700', 3);
INSERT INTO `sys_region` VALUES (2322, '450800', '贵港市', '450000', 2);
INSERT INTO `sys_region` VALUES (2323, '450802', '港北区', '450800', 3);
INSERT INTO `sys_region` VALUES (2324, '450803', '港南区', '450800', 3);
INSERT INTO `sys_region` VALUES (2325, '450804', '覃塘区', '450800', 3);
INSERT INTO `sys_region` VALUES (2326, '450821', '平南县', '450800', 3);
INSERT INTO `sys_region` VALUES (2327, '450881', '桂平市', '450800', 3);
INSERT INTO `sys_region` VALUES (2328, '450900', '玉林市', '450000', 2);
INSERT INTO `sys_region` VALUES (2329, '450902', '玉州区', '450900', 3);
INSERT INTO `sys_region` VALUES (2330, '450903', '福绵区', '450900', 3);
INSERT INTO `sys_region` VALUES (2331, '450921', '容县', '450900', 3);
INSERT INTO `sys_region` VALUES (2332, '450922', '陆川县', '450900', 3);
INSERT INTO `sys_region` VALUES (2333, '450923', '博白县', '450900', 3);
INSERT INTO `sys_region` VALUES (2334, '450924', '兴业县', '450900', 3);
INSERT INTO `sys_region` VALUES (2335, '450981', '北流市', '450900', 3);
INSERT INTO `sys_region` VALUES (2336, '451000', '百色市', '450000', 2);
INSERT INTO `sys_region` VALUES (2337, '451002', '右江区', '451000', 3);
INSERT INTO `sys_region` VALUES (2338, '451003', '田阳区', '451000', 3);
INSERT INTO `sys_region` VALUES (2339, '451022', '田东县', '451000', 3);
INSERT INTO `sys_region` VALUES (2340, '451024', '德保县', '451000', 3);
INSERT INTO `sys_region` VALUES (2341, '451026', '那坡县', '451000', 3);
INSERT INTO `sys_region` VALUES (2342, '451027', '凌云县', '451000', 3);
INSERT INTO `sys_region` VALUES (2343, '451028', '乐业县', '451000', 3);
INSERT INTO `sys_region` VALUES (2344, '451029', '田林县', '451000', 3);
INSERT INTO `sys_region` VALUES (2345, '451030', '西林县', '451000', 3);
INSERT INTO `sys_region` VALUES (2346, '451031', '隆林各族自治县', '451000', 3);
INSERT INTO `sys_region` VALUES (2347, '451081', '靖西市', '451000', 3);
INSERT INTO `sys_region` VALUES (2348, '451082', '平果市', '451000', 3);
INSERT INTO `sys_region` VALUES (2349, '451100', '贺州市', '450000', 2);
INSERT INTO `sys_region` VALUES (2350, '451102', '八步区', '451100', 3);
INSERT INTO `sys_region` VALUES (2351, '451103', '平桂区', '451100', 3);
INSERT INTO `sys_region` VALUES (2352, '451121', '昭平县', '451100', 3);
INSERT INTO `sys_region` VALUES (2353, '451122', '钟山县', '451100', 3);
INSERT INTO `sys_region` VALUES (2354, '451123', '富川瑶族自治县', '451100', 3);
INSERT INTO `sys_region` VALUES (2355, '451200', '河池市', '450000', 2);
INSERT INTO `sys_region` VALUES (2356, '451202', '金城江区', '451200', 3);
INSERT INTO `sys_region` VALUES (2357, '451203', '宜州区', '451200', 3);
INSERT INTO `sys_region` VALUES (2358, '451221', '南丹县', '451200', 3);
INSERT INTO `sys_region` VALUES (2359, '451222', '天峨县', '451200', 3);
INSERT INTO `sys_region` VALUES (2360, '451223', '凤山县', '451200', 3);
INSERT INTO `sys_region` VALUES (2361, '451224', '东兰县', '451200', 3);
INSERT INTO `sys_region` VALUES (2362, '451225', '罗城仫佬族自治县', '451200', 3);
INSERT INTO `sys_region` VALUES (2363, '451226', '环江毛南族自治县', '451200', 3);
INSERT INTO `sys_region` VALUES (2364, '451227', '巴马瑶族自治县', '451200', 3);
INSERT INTO `sys_region` VALUES (2365, '451228', '都安瑶族自治县', '451200', 3);
INSERT INTO `sys_region` VALUES (2366, '451229', '大化瑶族自治县', '451200', 3);
INSERT INTO `sys_region` VALUES (2367, '451300', '来宾市', '450000', 2);
INSERT INTO `sys_region` VALUES (2368, '451302', '兴宾区', '451300', 3);
INSERT INTO `sys_region` VALUES (2369, '451321', '忻城县', '451300', 3);
INSERT INTO `sys_region` VALUES (2370, '451322', '象州县', '451300', 3);
INSERT INTO `sys_region` VALUES (2371, '451323', '武宣县', '451300', 3);
INSERT INTO `sys_region` VALUES (2372, '451324', '金秀瑶族自治县', '451300', 3);
INSERT INTO `sys_region` VALUES (2373, '451381', '合山市', '451300', 3);
INSERT INTO `sys_region` VALUES (2374, '451400', '崇左市', '450000', 2);
INSERT INTO `sys_region` VALUES (2375, '451402', '江州区', '451400', 3);
INSERT INTO `sys_region` VALUES (2376, '451421', '扶绥县', '451400', 3);
INSERT INTO `sys_region` VALUES (2377, '451422', '宁明县', '451400', 3);
INSERT INTO `sys_region` VALUES (2378, '451423', '龙州县', '451400', 3);
INSERT INTO `sys_region` VALUES (2379, '451424', '大新县', '451400', 3);
INSERT INTO `sys_region` VALUES (2380, '451425', '天等县', '451400', 3);
INSERT INTO `sys_region` VALUES (2381, '451481', '凭祥市', '451400', 3);
INSERT INTO `sys_region` VALUES (2382, '460000', '海南省', NULL, 1);
INSERT INTO `sys_region` VALUES (2383, '460100', '海口市', '460000', 2);
INSERT INTO `sys_region` VALUES (2384, '460105', '秀英区', '460100', 3);
INSERT INTO `sys_region` VALUES (2385, '460106', '龙华区', '460100', 3);
INSERT INTO `sys_region` VALUES (2386, '460107', '琼山区', '460100', 3);
INSERT INTO `sys_region` VALUES (2387, '460108', '美兰区', '460100', 3);
INSERT INTO `sys_region` VALUES (2388, '460200', '三亚市', '460000', 2);
INSERT INTO `sys_region` VALUES (2389, '460202', '海棠区', '460200', 3);
INSERT INTO `sys_region` VALUES (2390, '460203', '吉阳区', '460200', 3);
INSERT INTO `sys_region` VALUES (2391, '460204', '天涯区', '460200', 3);
INSERT INTO `sys_region` VALUES (2392, '460205', '崖州区', '460200', 3);
INSERT INTO `sys_region` VALUES (2393, '460300', '三沙市', '460000', 2);
INSERT INTO `sys_region` VALUES (2394, '460321', '西沙群岛', '460300', 3);
INSERT INTO `sys_region` VALUES (2395, '460322', '南沙群岛', '460300', 3);
INSERT INTO `sys_region` VALUES (2396, '460323', '中沙群岛的岛礁及其海域', '460300', 3);
INSERT INTO `sys_region` VALUES (2397, '460400', '儋州市', '460000', 2);
INSERT INTO `sys_region` VALUES (2398, '460400', '那大镇', '460400', 3);
INSERT INTO `sys_region` VALUES (2399, '460400', '和庆镇', '460400', 3);
INSERT INTO `sys_region` VALUES (2400, '460400', '南丰镇', '460400', 3);
INSERT INTO `sys_region` VALUES (2401, '460400', '大成镇', '460400', 3);
INSERT INTO `sys_region` VALUES (2402, '460400', '雅星镇', '460400', 3);
INSERT INTO `sys_region` VALUES (2403, '460400', '兰洋镇', '460400', 3);
INSERT INTO `sys_region` VALUES (2404, '460400', '光村镇', '460400', 3);
INSERT INTO `sys_region` VALUES (2405, '460400', '木棠镇', '460400', 3);
INSERT INTO `sys_region` VALUES (2406, '460400', '海头镇', '460400', 3);
INSERT INTO `sys_region` VALUES (2407, '460400', '峨蔓镇', '460400', 3);
INSERT INTO `sys_region` VALUES (2408, '460400', '王五镇', '460400', 3);
INSERT INTO `sys_region` VALUES (2409, '460400', '白马井镇', '460400', 3);
INSERT INTO `sys_region` VALUES (2410, '460400', '中和镇', '460400', 3);
INSERT INTO `sys_region` VALUES (2411, '460400', '排浦镇', '460400', 3);
INSERT INTO `sys_region` VALUES (2412, '460400', '东成镇', '460400', 3);
INSERT INTO `sys_region` VALUES (2413, '460400', '新州镇', '460400', 3);
INSERT INTO `sys_region` VALUES (2414, '460400', '洋浦经济开发区', '460400', 3);
INSERT INTO `sys_region` VALUES (2415, '460400', '华南热作学院', '460400', 3);
INSERT INTO `sys_region` VALUES (2416, '469001', '五指山市', '460000', 2);
INSERT INTO `sys_region` VALUES (2417, '469001', '五指山市', '469001', 3);
INSERT INTO `sys_region` VALUES (2418, '469002', '琼海市', '460000', 2);
INSERT INTO `sys_region` VALUES (2419, '469002', '琼海市', '469002', 3);
INSERT INTO `sys_region` VALUES (2420, '469005', '文昌市', '460000', 2);
INSERT INTO `sys_region` VALUES (2421, '469005', '文昌市', '469005', 3);
INSERT INTO `sys_region` VALUES (2422, '469006', '万宁市', '460000', 2);
INSERT INTO `sys_region` VALUES (2423, '469006', '万宁市', '469006', 3);
INSERT INTO `sys_region` VALUES (2424, '469007', '东方市', '460000', 2);
INSERT INTO `sys_region` VALUES (2425, '469007', '东方市', '469007', 3);
INSERT INTO `sys_region` VALUES (2426, '469021', '定安县', '460000', 2);
INSERT INTO `sys_region` VALUES (2427, '469021', '定安县', '469021', 3);
INSERT INTO `sys_region` VALUES (2428, '469022', '屯昌县', '460000', 2);
INSERT INTO `sys_region` VALUES (2429, '469022', '屯昌县', '469022', 3);
INSERT INTO `sys_region` VALUES (2430, '469023', '澄迈县', '460000', 2);
INSERT INTO `sys_region` VALUES (2431, '469023', '澄迈县', '469023', 3);
INSERT INTO `sys_region` VALUES (2432, '469024', '临高县', '460000', 2);
INSERT INTO `sys_region` VALUES (2433, '469024', '临高县', '469024', 3);
INSERT INTO `sys_region` VALUES (2434, '469025', '白沙黎族自治县', '460000', 2);
INSERT INTO `sys_region` VALUES (2435, '469025', '白沙黎族自治县', '469025', 3);
INSERT INTO `sys_region` VALUES (2436, '469026', '昌江黎族自治县', '460000', 2);
INSERT INTO `sys_region` VALUES (2437, '469026', '昌江黎族自治县', '469026', 3);
INSERT INTO `sys_region` VALUES (2438, '469027', '乐东黎族自治县', '460000', 2);
INSERT INTO `sys_region` VALUES (2439, '469027', '乐东黎族自治县', '469027', 3);
INSERT INTO `sys_region` VALUES (2440, '469028', '陵水黎族自治县', '460000', 2);
INSERT INTO `sys_region` VALUES (2441, '469028', '陵水黎族自治县', '469028', 3);
INSERT INTO `sys_region` VALUES (2442, '469029', '保亭黎族苗族自治县', '460000', 2);
INSERT INTO `sys_region` VALUES (2443, '469029', '保亭黎族苗族自治县', '469029', 3);
INSERT INTO `sys_region` VALUES (2444, '469030', '琼中黎族苗族自治县', '460000', 2);
INSERT INTO `sys_region` VALUES (2445, '469030', '琼中黎族苗族自治县', '469030', 3);
INSERT INTO `sys_region` VALUES (2446, '500000', '重庆', NULL, 1);
INSERT INTO `sys_region` VALUES (2447, '500100', '重庆市辖区', '500000', 2);
INSERT INTO `sys_region` VALUES (2448, '500101', '万州区', '500100', 3);
INSERT INTO `sys_region` VALUES (2449, '500102', '涪陵区', '500100', 3);
INSERT INTO `sys_region` VALUES (2450, '500103', '渝中区', '500100', 3);
INSERT INTO `sys_region` VALUES (2451, '500104', '大渡口区', '500100', 3);
INSERT INTO `sys_region` VALUES (2452, '500105', '江北区', '500100', 3);
INSERT INTO `sys_region` VALUES (2453, '500106', '沙坪坝区', '500100', 3);
INSERT INTO `sys_region` VALUES (2454, '500107', '九龙坡区', '500100', 3);
INSERT INTO `sys_region` VALUES (2455, '500108', '南岸区', '500100', 3);
INSERT INTO `sys_region` VALUES (2456, '500109', '北碚区', '500100', 3);
INSERT INTO `sys_region` VALUES (2457, '500110', '綦江区', '500100', 3);
INSERT INTO `sys_region` VALUES (2458, '500111', '大足区', '500100', 3);
INSERT INTO `sys_region` VALUES (2459, '500112', '渝北区', '500100', 3);
INSERT INTO `sys_region` VALUES (2460, '500113', '巴南区', '500100', 3);
INSERT INTO `sys_region` VALUES (2461, '500114', '黔江区', '500100', 3);
INSERT INTO `sys_region` VALUES (2462, '500115', '长寿区', '500100', 3);
INSERT INTO `sys_region` VALUES (2463, '500116', '江津区', '500100', 3);
INSERT INTO `sys_region` VALUES (2464, '500117', '合川区', '500100', 3);
INSERT INTO `sys_region` VALUES (2465, '500118', '永川区', '500100', 3);
INSERT INTO `sys_region` VALUES (2466, '500119', '南川区', '500100', 3);
INSERT INTO `sys_region` VALUES (2467, '500120', '璧山区', '500100', 3);
INSERT INTO `sys_region` VALUES (2468, '500151', '铜梁区', '500100', 3);
INSERT INTO `sys_region` VALUES (2469, '500152', '潼南区', '500100', 3);
INSERT INTO `sys_region` VALUES (2470, '500153', '荣昌区', '500100', 3);
INSERT INTO `sys_region` VALUES (2471, '500154', '开州区', '500100', 3);
INSERT INTO `sys_region` VALUES (2472, '500155', '梁平区', '500100', 3);
INSERT INTO `sys_region` VALUES (2473, '500156', '武隆区', '500100', 3);
INSERT INTO `sys_region` VALUES (2474, '500200', '重庆市', '500000', 2);
INSERT INTO `sys_region` VALUES (2475, '500229', '城口县', '500200', 3);
INSERT INTO `sys_region` VALUES (2476, '500230', '丰都县', '500200', 3);
INSERT INTO `sys_region` VALUES (2477, '500231', '垫江县', '500200', 3);
INSERT INTO `sys_region` VALUES (2478, '500233', '忠县', '500200', 3);
INSERT INTO `sys_region` VALUES (2479, '500235', '云阳县', '500200', 3);
INSERT INTO `sys_region` VALUES (2480, '500236', '奉节县', '500200', 3);
INSERT INTO `sys_region` VALUES (2481, '500237', '巫山县', '500200', 3);
INSERT INTO `sys_region` VALUES (2482, '500238', '巫溪县', '500200', 3);
INSERT INTO `sys_region` VALUES (2483, '500240', '石柱土家族自治县', '500200', 3);
INSERT INTO `sys_region` VALUES (2484, '500241', '秀山土家族苗族自治县', '500200', 3);
INSERT INTO `sys_region` VALUES (2485, '500242', '酉阳土家族苗族自治县', '500200', 3);
INSERT INTO `sys_region` VALUES (2486, '500243', '彭水苗族土家族自治县', '500200', 3);
INSERT INTO `sys_region` VALUES (2487, '510000', '四川省', NULL, 1);
INSERT INTO `sys_region` VALUES (2488, '510100', '成都市', '510000', 2);
INSERT INTO `sys_region` VALUES (2489, '510104', '锦江区', '510100', 3);
INSERT INTO `sys_region` VALUES (2490, '510105', '青羊区', '510100', 3);
INSERT INTO `sys_region` VALUES (2491, '510106', '金牛区', '510100', 3);
INSERT INTO `sys_region` VALUES (2492, '510107', '武侯区', '510100', 3);
INSERT INTO `sys_region` VALUES (2493, '510108', '成华区', '510100', 3);
INSERT INTO `sys_region` VALUES (2494, '510112', '龙泉驿区', '510100', 3);
INSERT INTO `sys_region` VALUES (2495, '510113', '青白江区', '510100', 3);
INSERT INTO `sys_region` VALUES (2496, '510114', '新都区', '510100', 3);
INSERT INTO `sys_region` VALUES (2497, '510115', '温江区', '510100', 3);
INSERT INTO `sys_region` VALUES (2498, '510116', '双流区', '510100', 3);
INSERT INTO `sys_region` VALUES (2499, '510117', '郫都区', '510100', 3);
INSERT INTO `sys_region` VALUES (2500, '510118', '新津区', '510100', 3);
INSERT INTO `sys_region` VALUES (2501, '510121', '金堂县', '510100', 3);
INSERT INTO `sys_region` VALUES (2502, '510129', '大邑县', '510100', 3);
INSERT INTO `sys_region` VALUES (2503, '510131', '蒲江县', '510100', 3);
INSERT INTO `sys_region` VALUES (2504, '510181', '都江堰市', '510100', 3);
INSERT INTO `sys_region` VALUES (2505, '510182', '彭州市', '510100', 3);
INSERT INTO `sys_region` VALUES (2506, '510183', '邛崃市', '510100', 3);
INSERT INTO `sys_region` VALUES (2507, '510184', '崇州市', '510100', 3);
INSERT INTO `sys_region` VALUES (2508, '510185', '简阳市', '510100', 3);
INSERT INTO `sys_region` VALUES (2509, '510300', '自贡市', '510000', 2);
INSERT INTO `sys_region` VALUES (2510, '510302', '自流井区', '510300', 3);
INSERT INTO `sys_region` VALUES (2511, '510303', '贡井区', '510300', 3);
INSERT INTO `sys_region` VALUES (2512, '510304', '大安区', '510300', 3);
INSERT INTO `sys_region` VALUES (2513, '510311', '沿滩区', '510300', 3);
INSERT INTO `sys_region` VALUES (2514, '510321', '荣县', '510300', 3);
INSERT INTO `sys_region` VALUES (2515, '510322', '富顺县', '510300', 3);
INSERT INTO `sys_region` VALUES (2516, '510400', '攀枝花市', '510000', 2);
INSERT INTO `sys_region` VALUES (2517, '510402', '东区', '510400', 3);
INSERT INTO `sys_region` VALUES (2518, '510403', '西区', '510400', 3);
INSERT INTO `sys_region` VALUES (2519, '510411', '仁和区', '510400', 3);
INSERT INTO `sys_region` VALUES (2520, '510421', '米易县', '510400', 3);
INSERT INTO `sys_region` VALUES (2521, '510422', '盐边县', '510400', 3);
INSERT INTO `sys_region` VALUES (2522, '510500', '泸州市', '510000', 2);
INSERT INTO `sys_region` VALUES (2523, '510502', '江阳区', '510500', 3);
INSERT INTO `sys_region` VALUES (2524, '510503', '纳溪区', '510500', 3);
INSERT INTO `sys_region` VALUES (2525, '510504', '龙马潭区', '510500', 3);
INSERT INTO `sys_region` VALUES (2526, '510521', '泸县', '510500', 3);
INSERT INTO `sys_region` VALUES (2527, '510522', '合江县', '510500', 3);
INSERT INTO `sys_region` VALUES (2528, '510524', '叙永县', '510500', 3);
INSERT INTO `sys_region` VALUES (2529, '510525', '古蔺县', '510500', 3);
INSERT INTO `sys_region` VALUES (2530, '510600', '德阳市', '510000', 2);
INSERT INTO `sys_region` VALUES (2531, '510603', '旌阳区', '510600', 3);
INSERT INTO `sys_region` VALUES (2532, '510604', '罗江区', '510600', 3);
INSERT INTO `sys_region` VALUES (2533, '510623', '中江县', '510600', 3);
INSERT INTO `sys_region` VALUES (2534, '510681', '广汉市', '510600', 3);
INSERT INTO `sys_region` VALUES (2535, '510682', '什邡市', '510600', 3);
INSERT INTO `sys_region` VALUES (2536, '510683', '绵竹市', '510600', 3);
INSERT INTO `sys_region` VALUES (2537, '510700', '绵阳市', '510000', 2);
INSERT INTO `sys_region` VALUES (2538, '510703', '涪城区', '510700', 3);
INSERT INTO `sys_region` VALUES (2539, '510704', '游仙区', '510700', 3);
INSERT INTO `sys_region` VALUES (2540, '510705', '安州区', '510700', 3);
INSERT INTO `sys_region` VALUES (2541, '510722', '三台县', '510700', 3);
INSERT INTO `sys_region` VALUES (2542, '510723', '盐亭县', '510700', 3);
INSERT INTO `sys_region` VALUES (2543, '510725', '梓潼县', '510700', 3);
INSERT INTO `sys_region` VALUES (2544, '510726', '北川羌族自治县', '510700', 3);
INSERT INTO `sys_region` VALUES (2545, '510727', '平武县', '510700', 3);
INSERT INTO `sys_region` VALUES (2546, '510781', '江油市', '510700', 3);
INSERT INTO `sys_region` VALUES (2547, '510800', '广元市', '510000', 2);
INSERT INTO `sys_region` VALUES (2548, '510802', '利州区', '510800', 3);
INSERT INTO `sys_region` VALUES (2549, '510811', '昭化区', '510800', 3);
INSERT INTO `sys_region` VALUES (2550, '510812', '朝天区', '510800', 3);
INSERT INTO `sys_region` VALUES (2551, '510821', '旺苍县', '510800', 3);
INSERT INTO `sys_region` VALUES (2552, '510822', '青川县', '510800', 3);
INSERT INTO `sys_region` VALUES (2553, '510823', '剑阁县', '510800', 3);
INSERT INTO `sys_region` VALUES (2554, '510824', '苍溪县', '510800', 3);
INSERT INTO `sys_region` VALUES (2555, '510900', '遂宁市', '510000', 2);
INSERT INTO `sys_region` VALUES (2556, '510903', '船山区', '510900', 3);
INSERT INTO `sys_region` VALUES (2557, '510904', '安居区', '510900', 3);
INSERT INTO `sys_region` VALUES (2558, '510921', '蓬溪县', '510900', 3);
INSERT INTO `sys_region` VALUES (2559, '510923', '大英县', '510900', 3);
INSERT INTO `sys_region` VALUES (2560, '510981', '射洪市', '510900', 3);
INSERT INTO `sys_region` VALUES (2561, '511000', '内江市', '510000', 2);
INSERT INTO `sys_region` VALUES (2562, '511002', '市中区', '511000', 3);
INSERT INTO `sys_region` VALUES (2563, '511011', '东兴区', '511000', 3);
INSERT INTO `sys_region` VALUES (2564, '511024', '威远县', '511000', 3);
INSERT INTO `sys_region` VALUES (2565, '511025', '资中县', '511000', 3);
INSERT INTO `sys_region` VALUES (2566, '511083', '隆昌市', '511000', 3);
INSERT INTO `sys_region` VALUES (2567, '511100', '乐山市', '510000', 2);
INSERT INTO `sys_region` VALUES (2568, '511102', '市中区', '511100', 3);
INSERT INTO `sys_region` VALUES (2569, '511111', '沙湾区', '511100', 3);
INSERT INTO `sys_region` VALUES (2570, '511112', '五通桥区', '511100', 3);
INSERT INTO `sys_region` VALUES (2571, '511113', '金口河区', '511100', 3);
INSERT INTO `sys_region` VALUES (2572, '511123', '犍为县', '511100', 3);
INSERT INTO `sys_region` VALUES (2573, '511124', '井研县', '511100', 3);
INSERT INTO `sys_region` VALUES (2574, '511126', '夹江县', '511100', 3);
INSERT INTO `sys_region` VALUES (2575, '511129', '沐川县', '511100', 3);
INSERT INTO `sys_region` VALUES (2576, '511132', '峨边彝族自治县', '511100', 3);
INSERT INTO `sys_region` VALUES (2577, '511133', '马边彝族自治县', '511100', 3);
INSERT INTO `sys_region` VALUES (2578, '511181', '峨眉山市', '511100', 3);
INSERT INTO `sys_region` VALUES (2579, '511300', '南充市', '510000', 2);
INSERT INTO `sys_region` VALUES (2580, '511302', '顺庆区', '511300', 3);
INSERT INTO `sys_region` VALUES (2581, '511303', '高坪区', '511300', 3);
INSERT INTO `sys_region` VALUES (2582, '511304', '嘉陵区', '511300', 3);
INSERT INTO `sys_region` VALUES (2583, '511321', '南部县', '511300', 3);
INSERT INTO `sys_region` VALUES (2584, '511322', '营山县', '511300', 3);
INSERT INTO `sys_region` VALUES (2585, '511323', '蓬安县', '511300', 3);
INSERT INTO `sys_region` VALUES (2586, '511324', '仪陇县', '511300', 3);
INSERT INTO `sys_region` VALUES (2587, '511325', '西充县', '511300', 3);
INSERT INTO `sys_region` VALUES (2588, '511381', '阆中市', '511300', 3);
INSERT INTO `sys_region` VALUES (2589, '511400', '眉山市', '510000', 2);
INSERT INTO `sys_region` VALUES (2590, '511402', '东坡区', '511400', 3);
INSERT INTO `sys_region` VALUES (2591, '511403', '彭山区', '511400', 3);
INSERT INTO `sys_region` VALUES (2592, '511421', '仁寿县', '511400', 3);
INSERT INTO `sys_region` VALUES (2593, '511423', '洪雅县', '511400', 3);
INSERT INTO `sys_region` VALUES (2594, '511424', '丹棱县', '511400', 3);
INSERT INTO `sys_region` VALUES (2595, '511425', '青神县', '511400', 3);
INSERT INTO `sys_region` VALUES (2596, '511500', '宜宾市', '510000', 2);
INSERT INTO `sys_region` VALUES (2597, '511502', '翠屏区', '511500', 3);
INSERT INTO `sys_region` VALUES (2598, '511503', '南溪区', '511500', 3);
INSERT INTO `sys_region` VALUES (2599, '511504', '叙州区', '511500', 3);
INSERT INTO `sys_region` VALUES (2600, '511523', '江安县', '511500', 3);
INSERT INTO `sys_region` VALUES (2601, '511524', '长宁县', '511500', 3);
INSERT INTO `sys_region` VALUES (2602, '511525', '高县', '511500', 3);
INSERT INTO `sys_region` VALUES (2603, '511526', '珙县', '511500', 3);
INSERT INTO `sys_region` VALUES (2604, '511527', '筠连县', '511500', 3);
INSERT INTO `sys_region` VALUES (2605, '511528', '兴文县', '511500', 3);
INSERT INTO `sys_region` VALUES (2606, '511529', '屏山县', '511500', 3);
INSERT INTO `sys_region` VALUES (2607, '511600', '广安市', '510000', 2);
INSERT INTO `sys_region` VALUES (2608, '511602', '广安区', '511600', 3);
INSERT INTO `sys_region` VALUES (2609, '511603', '前锋区', '511600', 3);
INSERT INTO `sys_region` VALUES (2610, '511621', '岳池县', '511600', 3);
INSERT INTO `sys_region` VALUES (2611, '511622', '武胜县', '511600', 3);
INSERT INTO `sys_region` VALUES (2612, '511623', '邻水县', '511600', 3);
INSERT INTO `sys_region` VALUES (2613, '511681', '华蓥市', '511600', 3);
INSERT INTO `sys_region` VALUES (2614, '511700', '达州市', '510000', 2);
INSERT INTO `sys_region` VALUES (2615, '511702', '通川区', '511700', 3);
INSERT INTO `sys_region` VALUES (2616, '511703', '达川区', '511700', 3);
INSERT INTO `sys_region` VALUES (2617, '511722', '宣汉县', '511700', 3);
INSERT INTO `sys_region` VALUES (2618, '511723', '开江县', '511700', 3);
INSERT INTO `sys_region` VALUES (2619, '511724', '大竹县', '511700', 3);
INSERT INTO `sys_region` VALUES (2620, '511725', '渠县', '511700', 3);
INSERT INTO `sys_region` VALUES (2621, '511781', '万源市', '511700', 3);
INSERT INTO `sys_region` VALUES (2622, '511800', '雅安市', '510000', 2);
INSERT INTO `sys_region` VALUES (2623, '511802', '雨城区', '511800', 3);
INSERT INTO `sys_region` VALUES (2624, '511803', '名山区', '511800', 3);
INSERT INTO `sys_region` VALUES (2625, '511822', '荥经县', '511800', 3);
INSERT INTO `sys_region` VALUES (2626, '511823', '汉源县', '511800', 3);
INSERT INTO `sys_region` VALUES (2627, '511824', '石棉县', '511800', 3);
INSERT INTO `sys_region` VALUES (2628, '511825', '天全县', '511800', 3);
INSERT INTO `sys_region` VALUES (2629, '511826', '芦山县', '511800', 3);
INSERT INTO `sys_region` VALUES (2630, '511827', '宝兴县', '511800', 3);
INSERT INTO `sys_region` VALUES (2631, '511900', '巴中市', '510000', 2);
INSERT INTO `sys_region` VALUES (2632, '511902', '巴州区', '511900', 3);
INSERT INTO `sys_region` VALUES (2633, '511903', '恩阳区', '511900', 3);
INSERT INTO `sys_region` VALUES (2634, '511921', '通江县', '511900', 3);
INSERT INTO `sys_region` VALUES (2635, '511922', '南江县', '511900', 3);
INSERT INTO `sys_region` VALUES (2636, '511923', '平昌县', '511900', 3);
INSERT INTO `sys_region` VALUES (2637, '512000', '资阳市', '510000', 2);
INSERT INTO `sys_region` VALUES (2638, '512002', '雁江区', '512000', 3);
INSERT INTO `sys_region` VALUES (2639, '512021', '安岳县', '512000', 3);
INSERT INTO `sys_region` VALUES (2640, '512022', '乐至县', '512000', 3);
INSERT INTO `sys_region` VALUES (2641, '513200', '阿坝藏族羌族自治州', '510000', 2);
INSERT INTO `sys_region` VALUES (2642, '513201', '马尔康市', '513200', 3);
INSERT INTO `sys_region` VALUES (2643, '513221', '汶川县', '513200', 3);
INSERT INTO `sys_region` VALUES (2644, '513222', '理县', '513200', 3);
INSERT INTO `sys_region` VALUES (2645, '513223', '茂县', '513200', 3);
INSERT INTO `sys_region` VALUES (2646, '513224', '松潘县', '513200', 3);
INSERT INTO `sys_region` VALUES (2647, '513225', '九寨沟县', '513200', 3);
INSERT INTO `sys_region` VALUES (2648, '513226', '金川县', '513200', 3);
INSERT INTO `sys_region` VALUES (2649, '513227', '小金县', '513200', 3);
INSERT INTO `sys_region` VALUES (2650, '513228', '黑水县', '513200', 3);
INSERT INTO `sys_region` VALUES (2651, '513230', '壤塘县', '513200', 3);
INSERT INTO `sys_region` VALUES (2652, '513231', '阿坝县', '513200', 3);
INSERT INTO `sys_region` VALUES (2653, '513232', '若尔盖县', '513200', 3);
INSERT INTO `sys_region` VALUES (2654, '513233', '红原县', '513200', 3);
INSERT INTO `sys_region` VALUES (2655, '513300', '甘孜藏族自治州', '510000', 2);
INSERT INTO `sys_region` VALUES (2656, '513301', '康定市', '513300', 3);
INSERT INTO `sys_region` VALUES (2657, '513322', '泸定县', '513300', 3);
INSERT INTO `sys_region` VALUES (2658, '513323', '丹巴县', '513300', 3);
INSERT INTO `sys_region` VALUES (2659, '513324', '九龙县', '513300', 3);
INSERT INTO `sys_region` VALUES (2660, '513325', '雅江县', '513300', 3);
INSERT INTO `sys_region` VALUES (2661, '513326', '道孚县', '513300', 3);
INSERT INTO `sys_region` VALUES (2662, '513327', '炉霍县', '513300', 3);
INSERT INTO `sys_region` VALUES (2663, '513328', '甘孜县', '513300', 3);
INSERT INTO `sys_region` VALUES (2664, '513329', '新龙县', '513300', 3);
INSERT INTO `sys_region` VALUES (2665, '513330', '德格县', '513300', 3);
INSERT INTO `sys_region` VALUES (2666, '513331', '白玉县', '513300', 3);
INSERT INTO `sys_region` VALUES (2667, '513332', '石渠县', '513300', 3);
INSERT INTO `sys_region` VALUES (2668, '513333', '色达县', '513300', 3);
INSERT INTO `sys_region` VALUES (2669, '513334', '理塘县', '513300', 3);
INSERT INTO `sys_region` VALUES (2670, '513335', '巴塘县', '513300', 3);
INSERT INTO `sys_region` VALUES (2671, '513336', '乡城县', '513300', 3);
INSERT INTO `sys_region` VALUES (2672, '513337', '稻城县', '513300', 3);
INSERT INTO `sys_region` VALUES (2673, '513338', '得荣县', '513300', 3);
INSERT INTO `sys_region` VALUES (2674, '513400', '凉山彝族自治州', '510000', 2);
INSERT INTO `sys_region` VALUES (2675, '513401', '西昌市', '513400', 3);
INSERT INTO `sys_region` VALUES (2676, '513402', '会理市', '513400', 3);
INSERT INTO `sys_region` VALUES (2677, '513422', '木里藏族自治县', '513400', 3);
INSERT INTO `sys_region` VALUES (2678, '513423', '盐源县', '513400', 3);
INSERT INTO `sys_region` VALUES (2679, '513424', '德昌县', '513400', 3);
INSERT INTO `sys_region` VALUES (2680, '513426', '会东县', '513400', 3);
INSERT INTO `sys_region` VALUES (2681, '513427', '宁南县', '513400', 3);
INSERT INTO `sys_region` VALUES (2682, '513428', '普格县', '513400', 3);
INSERT INTO `sys_region` VALUES (2683, '513429', '布拖县', '513400', 3);
INSERT INTO `sys_region` VALUES (2684, '513430', '金阳县', '513400', 3);
INSERT INTO `sys_region` VALUES (2685, '513431', '昭觉县', '513400', 3);
INSERT INTO `sys_region` VALUES (2686, '513432', '喜德县', '513400', 3);
INSERT INTO `sys_region` VALUES (2687, '513433', '冕宁县', '513400', 3);
INSERT INTO `sys_region` VALUES (2688, '513434', '越西县', '513400', 3);
INSERT INTO `sys_region` VALUES (2689, '513435', '甘洛县', '513400', 3);
INSERT INTO `sys_region` VALUES (2690, '513436', '美姑县', '513400', 3);
INSERT INTO `sys_region` VALUES (2691, '513437', '雷波县', '513400', 3);
INSERT INTO `sys_region` VALUES (2692, '520000', '贵州省', NULL, 1);
INSERT INTO `sys_region` VALUES (2693, '520100', '贵阳市', '520000', 2);
INSERT INTO `sys_region` VALUES (2694, '520102', '南明区', '520100', 3);
INSERT INTO `sys_region` VALUES (2695, '520103', '云岩区', '520100', 3);
INSERT INTO `sys_region` VALUES (2696, '520111', '花溪区', '520100', 3);
INSERT INTO `sys_region` VALUES (2697, '520112', '乌当区', '520100', 3);
INSERT INTO `sys_region` VALUES (2698, '520113', '白云区', '520100', 3);
INSERT INTO `sys_region` VALUES (2699, '520115', '观山湖区', '520100', 3);
INSERT INTO `sys_region` VALUES (2700, '520121', '开阳县', '520100', 3);
INSERT INTO `sys_region` VALUES (2701, '520122', '息烽县', '520100', 3);
INSERT INTO `sys_region` VALUES (2702, '520123', '修文县', '520100', 3);
INSERT INTO `sys_region` VALUES (2703, '520181', '清镇市', '520100', 3);
INSERT INTO `sys_region` VALUES (2704, '520200', '六盘水市', '520000', 2);
INSERT INTO `sys_region` VALUES (2705, '520201', '钟山区', '520200', 3);
INSERT INTO `sys_region` VALUES (2706, '520203', '六枝特区', '520200', 3);
INSERT INTO `sys_region` VALUES (2707, '520204', '水城区', '520200', 3);
INSERT INTO `sys_region` VALUES (2708, '520281', '盘州市', '520200', 3);
INSERT INTO `sys_region` VALUES (2709, '520300', '遵义市', '520000', 2);
INSERT INTO `sys_region` VALUES (2710, '520302', '红花岗区', '520300', 3);
INSERT INTO `sys_region` VALUES (2711, '520303', '汇川区', '520300', 3);
INSERT INTO `sys_region` VALUES (2712, '520304', '播州区', '520300', 3);
INSERT INTO `sys_region` VALUES (2713, '520322', '桐梓县', '520300', 3);
INSERT INTO `sys_region` VALUES (2714, '520323', '绥阳县', '520300', 3);
INSERT INTO `sys_region` VALUES (2715, '520324', '正安县', '520300', 3);
INSERT INTO `sys_region` VALUES (2716, '520325', '道真仡佬族苗族自治县', '520300', 3);
INSERT INTO `sys_region` VALUES (2717, '520326', '务川仡佬族苗族自治县', '520300', 3);
INSERT INTO `sys_region` VALUES (2718, '520327', '凤冈县', '520300', 3);
INSERT INTO `sys_region` VALUES (2719, '520328', '湄潭县', '520300', 3);
INSERT INTO `sys_region` VALUES (2720, '520329', '余庆县', '520300', 3);
INSERT INTO `sys_region` VALUES (2721, '520330', '习水县', '520300', 3);
INSERT INTO `sys_region` VALUES (2722, '520381', '赤水市', '520300', 3);
INSERT INTO `sys_region` VALUES (2723, '520382', '仁怀市', '520300', 3);
INSERT INTO `sys_region` VALUES (2724, '520400', '安顺市', '520000', 2);
INSERT INTO `sys_region` VALUES (2725, '520402', '西秀区', '520400', 3);
INSERT INTO `sys_region` VALUES (2726, '520403', '平坝区', '520400', 3);
INSERT INTO `sys_region` VALUES (2727, '520422', '普定县', '520400', 3);
INSERT INTO `sys_region` VALUES (2728, '520423', '镇宁布依族苗族自治县', '520400', 3);
INSERT INTO `sys_region` VALUES (2729, '520424', '关岭布依族苗族自治县', '520400', 3);
INSERT INTO `sys_region` VALUES (2730, '520425', '紫云苗族布依族自治县', '520400', 3);
INSERT INTO `sys_region` VALUES (2731, '520500', '毕节市', '520000', 2);
INSERT INTO `sys_region` VALUES (2732, '520502', '七星关区', '520500', 3);
INSERT INTO `sys_region` VALUES (2733, '520521', '大方县', '520500', 3);
INSERT INTO `sys_region` VALUES (2734, '520523', '金沙县', '520500', 3);
INSERT INTO `sys_region` VALUES (2735, '520524', '织金县', '520500', 3);
INSERT INTO `sys_region` VALUES (2736, '520525', '纳雍县', '520500', 3);
INSERT INTO `sys_region` VALUES (2737, '520526', '威宁彝族回族苗族自治县', '520500', 3);
INSERT INTO `sys_region` VALUES (2738, '520527', '赫章县', '520500', 3);
INSERT INTO `sys_region` VALUES (2739, '520581', '黔西市', '520500', 3);
INSERT INTO `sys_region` VALUES (2740, '520600', '铜仁市', '520000', 2);
INSERT INTO `sys_region` VALUES (2741, '520602', '碧江区', '520600', 3);
INSERT INTO `sys_region` VALUES (2742, '520603', '万山区', '520600', 3);
INSERT INTO `sys_region` VALUES (2743, '520621', '江口县', '520600', 3);
INSERT INTO `sys_region` VALUES (2744, '520622', '玉屏侗族自治县', '520600', 3);
INSERT INTO `sys_region` VALUES (2745, '520623', '石阡县', '520600', 3);
INSERT INTO `sys_region` VALUES (2746, '520624', '思南县', '520600', 3);
INSERT INTO `sys_region` VALUES (2747, '520625', '印江土家族苗族自治县', '520600', 3);
INSERT INTO `sys_region` VALUES (2748, '520626', '德江县', '520600', 3);
INSERT INTO `sys_region` VALUES (2749, '520627', '沿河土家族自治县', '520600', 3);
INSERT INTO `sys_region` VALUES (2750, '520628', '松桃苗族自治县', '520600', 3);
INSERT INTO `sys_region` VALUES (2751, '522300', '黔西南布依族苗族自治州', '520000', 2);
INSERT INTO `sys_region` VALUES (2752, '522301', '兴义市', '522300', 3);
INSERT INTO `sys_region` VALUES (2753, '522302', '兴仁市', '522300', 3);
INSERT INTO `sys_region` VALUES (2754, '522323', '普安县', '522300', 3);
INSERT INTO `sys_region` VALUES (2755, '522324', '晴隆县', '522300', 3);
INSERT INTO `sys_region` VALUES (2756, '522325', '贞丰县', '522300', 3);
INSERT INTO `sys_region` VALUES (2757, '522326', '望谟县', '522300', 3);
INSERT INTO `sys_region` VALUES (2758, '522327', '册亨县', '522300', 3);
INSERT INTO `sys_region` VALUES (2759, '522328', '安龙县', '522300', 3);
INSERT INTO `sys_region` VALUES (2760, '522600', '黔东南苗族侗族自治州', '520000', 2);
INSERT INTO `sys_region` VALUES (2761, '522601', '凯里市', '522600', 3);
INSERT INTO `sys_region` VALUES (2762, '522622', '黄平县', '522600', 3);
INSERT INTO `sys_region` VALUES (2763, '522623', '施秉县', '522600', 3);
INSERT INTO `sys_region` VALUES (2764, '522624', '三穗县', '522600', 3);
INSERT INTO `sys_region` VALUES (2765, '522625', '镇远县', '522600', 3);
INSERT INTO `sys_region` VALUES (2766, '522626', '岑巩县', '522600', 3);
INSERT INTO `sys_region` VALUES (2767, '522627', '天柱县', '522600', 3);
INSERT INTO `sys_region` VALUES (2768, '522628', '锦屏县', '522600', 3);
INSERT INTO `sys_region` VALUES (2769, '522629', '剑河县', '522600', 3);
INSERT INTO `sys_region` VALUES (2770, '522630', '台江县', '522600', 3);
INSERT INTO `sys_region` VALUES (2771, '522631', '黎平县', '522600', 3);
INSERT INTO `sys_region` VALUES (2772, '522632', '榕江县', '522600', 3);
INSERT INTO `sys_region` VALUES (2773, '522633', '从江县', '522600', 3);
INSERT INTO `sys_region` VALUES (2774, '522634', '雷山县', '522600', 3);
INSERT INTO `sys_region` VALUES (2775, '522635', '麻江县', '522600', 3);
INSERT INTO `sys_region` VALUES (2776, '522636', '丹寨县', '522600', 3);
INSERT INTO `sys_region` VALUES (2777, '522700', '黔南布依族苗族自治州', '520000', 2);
INSERT INTO `sys_region` VALUES (2778, '522701', '都匀市', '522700', 3);
INSERT INTO `sys_region` VALUES (2779, '522702', '福泉市', '522700', 3);
INSERT INTO `sys_region` VALUES (2780, '522722', '荔波县', '522700', 3);
INSERT INTO `sys_region` VALUES (2781, '522723', '贵定县', '522700', 3);
INSERT INTO `sys_region` VALUES (2782, '522725', '瓮安县', '522700', 3);
INSERT INTO `sys_region` VALUES (2783, '522726', '独山县', '522700', 3);
INSERT INTO `sys_region` VALUES (2784, '522727', '平塘县', '522700', 3);
INSERT INTO `sys_region` VALUES (2785, '522728', '罗甸县', '522700', 3);
INSERT INTO `sys_region` VALUES (2786, '522729', '长顺县', '522700', 3);
INSERT INTO `sys_region` VALUES (2787, '522730', '龙里县', '522700', 3);
INSERT INTO `sys_region` VALUES (2788, '522731', '惠水县', '522700', 3);
INSERT INTO `sys_region` VALUES (2789, '522732', '三都水族自治县', '522700', 3);
INSERT INTO `sys_region` VALUES (2790, '530000', '云南省', NULL, 1);
INSERT INTO `sys_region` VALUES (2791, '530100', '昆明市', '530000', 2);
INSERT INTO `sys_region` VALUES (2792, '530102', '五华区', '530100', 3);
INSERT INTO `sys_region` VALUES (2793, '530103', '盘龙区', '530100', 3);
INSERT INTO `sys_region` VALUES (2794, '530111', '官渡区', '530100', 3);
INSERT INTO `sys_region` VALUES (2795, '530112', '西山区', '530100', 3);
INSERT INTO `sys_region` VALUES (2796, '530113', '东川区', '530100', 3);
INSERT INTO `sys_region` VALUES (2797, '530114', '呈贡区', '530100', 3);
INSERT INTO `sys_region` VALUES (2798, '530115', '晋宁区', '530100', 3);
INSERT INTO `sys_region` VALUES (2799, '530124', '富民县', '530100', 3);
INSERT INTO `sys_region` VALUES (2800, '530125', '宜良县', '530100', 3);
INSERT INTO `sys_region` VALUES (2801, '530126', '石林彝族自治县', '530100', 3);
INSERT INTO `sys_region` VALUES (2802, '530127', '嵩明县', '530100', 3);
INSERT INTO `sys_region` VALUES (2803, '530128', '禄劝彝族苗族自治县', '530100', 3);
INSERT INTO `sys_region` VALUES (2804, '530129', '寻甸回族彝族自治县', '530100', 3);
INSERT INTO `sys_region` VALUES (2805, '530181', '安宁市', '530100', 3);
INSERT INTO `sys_region` VALUES (2806, '530300', '曲靖市', '530000', 2);
INSERT INTO `sys_region` VALUES (2807, '530302', '麒麟区', '530300', 3);
INSERT INTO `sys_region` VALUES (2808, '530303', '沾益区', '530300', 3);
INSERT INTO `sys_region` VALUES (2809, '530304', '马龙区', '530300', 3);
INSERT INTO `sys_region` VALUES (2810, '530322', '陆良县', '530300', 3);
INSERT INTO `sys_region` VALUES (2811, '530323', '师宗县', '530300', 3);
INSERT INTO `sys_region` VALUES (2812, '530324', '罗平县', '530300', 3);
INSERT INTO `sys_region` VALUES (2813, '530325', '富源县', '530300', 3);
INSERT INTO `sys_region` VALUES (2814, '530326', '会泽县', '530300', 3);
INSERT INTO `sys_region` VALUES (2815, '530381', '宣威市', '530300', 3);
INSERT INTO `sys_region` VALUES (2816, '530400', '玉溪市', '530000', 2);
INSERT INTO `sys_region` VALUES (2817, '530402', '红塔区', '530400', 3);
INSERT INTO `sys_region` VALUES (2818, '530403', '江川区', '530400', 3);
INSERT INTO `sys_region` VALUES (2819, '530423', '通海县', '530400', 3);
INSERT INTO `sys_region` VALUES (2820, '530424', '华宁县', '530400', 3);
INSERT INTO `sys_region` VALUES (2821, '530425', '易门县', '530400', 3);
INSERT INTO `sys_region` VALUES (2822, '530426', '峨山彝族自治县', '530400', 3);
INSERT INTO `sys_region` VALUES (2823, '530427', '新平彝族傣族自治县', '530400', 3);
INSERT INTO `sys_region` VALUES (2824, '530428', '元江哈尼族彝族傣族自治县', '530400', 3);
INSERT INTO `sys_region` VALUES (2825, '530481', '澄江市', '530400', 3);
INSERT INTO `sys_region` VALUES (2826, '530500', '保山市', '530000', 2);
INSERT INTO `sys_region` VALUES (2827, '530502', '隆阳区', '530500', 3);
INSERT INTO `sys_region` VALUES (2828, '530521', '施甸县', '530500', 3);
INSERT INTO `sys_region` VALUES (2829, '530523', '龙陵县', '530500', 3);
INSERT INTO `sys_region` VALUES (2830, '530524', '昌宁县', '530500', 3);
INSERT INTO `sys_region` VALUES (2831, '530581', '腾冲市', '530500', 3);
INSERT INTO `sys_region` VALUES (2832, '530600', '昭通市', '530000', 2);
INSERT INTO `sys_region` VALUES (2833, '530602', '昭阳区', '530600', 3);
INSERT INTO `sys_region` VALUES (2834, '530621', '鲁甸县', '530600', 3);
INSERT INTO `sys_region` VALUES (2835, '530622', '巧家县', '530600', 3);
INSERT INTO `sys_region` VALUES (2836, '530623', '盐津县', '530600', 3);
INSERT INTO `sys_region` VALUES (2837, '530624', '大关县', '530600', 3);
INSERT INTO `sys_region` VALUES (2838, '530625', '永善县', '530600', 3);
INSERT INTO `sys_region` VALUES (2839, '530626', '绥江县', '530600', 3);
INSERT INTO `sys_region` VALUES (2840, '530627', '镇雄县', '530600', 3);
INSERT INTO `sys_region` VALUES (2841, '530628', '彝良县', '530600', 3);
INSERT INTO `sys_region` VALUES (2842, '530629', '威信县', '530600', 3);
INSERT INTO `sys_region` VALUES (2843, '530681', '水富市', '530600', 3);
INSERT INTO `sys_region` VALUES (2844, '530700', '丽江市', '530000', 2);
INSERT INTO `sys_region` VALUES (2845, '530702', '古城区', '530700', 3);
INSERT INTO `sys_region` VALUES (2846, '530721', '玉龙纳西族自治县', '530700', 3);
INSERT INTO `sys_region` VALUES (2847, '530722', '永胜县', '530700', 3);
INSERT INTO `sys_region` VALUES (2848, '530723', '华坪县', '530700', 3);
INSERT INTO `sys_region` VALUES (2849, '530724', '宁蒗彝族自治县', '530700', 3);
INSERT INTO `sys_region` VALUES (2850, '530800', '普洱市', '530000', 2);
INSERT INTO `sys_region` VALUES (2851, '530802', '思茅区', '530800', 3);
INSERT INTO `sys_region` VALUES (2852, '530821', '宁洱哈尼族彝族自治县', '530800', 3);
INSERT INTO `sys_region` VALUES (2853, '530822', '墨江哈尼族自治县', '530800', 3);
INSERT INTO `sys_region` VALUES (2854, '530823', '景东彝族自治县', '530800', 3);
INSERT INTO `sys_region` VALUES (2855, '530824', '景谷傣族彝族自治县', '530800', 3);
INSERT INTO `sys_region` VALUES (2856, '530825', '镇沅彝族哈尼族拉祜族自治县', '530800', 3);
INSERT INTO `sys_region` VALUES (2857, '530826', '江城哈尼族彝族自治县', '530800', 3);
INSERT INTO `sys_region` VALUES (2858, '530827', '孟连傣族拉祜族佤族自治县', '530800', 3);
INSERT INTO `sys_region` VALUES (2859, '530828', '澜沧拉祜族自治县', '530800', 3);
INSERT INTO `sys_region` VALUES (2860, '530829', '西盟佤族自治县', '530800', 3);
INSERT INTO `sys_region` VALUES (2861, '530900', '临沧市', '530000', 2);
INSERT INTO `sys_region` VALUES (2862, '530902', '临翔区', '530900', 3);
INSERT INTO `sys_region` VALUES (2863, '530921', '凤庆县', '530900', 3);
INSERT INTO `sys_region` VALUES (2864, '530922', '云县', '530900', 3);
INSERT INTO `sys_region` VALUES (2865, '530923', '永德县', '530900', 3);
INSERT INTO `sys_region` VALUES (2866, '530924', '镇康县', '530900', 3);
INSERT INTO `sys_region` VALUES (2867, '530925', '双江拉祜族佤族布朗族傣族自治县', '530900', 3);
INSERT INTO `sys_region` VALUES (2868, '530926', '耿马傣族佤族自治县', '530900', 3);
INSERT INTO `sys_region` VALUES (2869, '530927', '沧源佤族自治县', '530900', 3);
INSERT INTO `sys_region` VALUES (2870, '532300', '楚雄彝族自治州', '530000', 2);
INSERT INTO `sys_region` VALUES (2871, '532301', '楚雄市', '532300', 3);
INSERT INTO `sys_region` VALUES (2872, '532302', '禄丰市', '532300', 3);
INSERT INTO `sys_region` VALUES (2873, '532322', '双柏县', '532300', 3);
INSERT INTO `sys_region` VALUES (2874, '532323', '牟定县', '532300', 3);
INSERT INTO `sys_region` VALUES (2875, '532324', '南华县', '532300', 3);
INSERT INTO `sys_region` VALUES (2876, '532325', '姚安县', '532300', 3);
INSERT INTO `sys_region` VALUES (2877, '532326', '大姚县', '532300', 3);
INSERT INTO `sys_region` VALUES (2878, '532327', '永仁县', '532300', 3);
INSERT INTO `sys_region` VALUES (2879, '532328', '元谋县', '532300', 3);
INSERT INTO `sys_region` VALUES (2880, '532329', '武定县', '532300', 3);
INSERT INTO `sys_region` VALUES (2881, '532500', '红河哈尼族彝族自治州', '530000', 2);
INSERT INTO `sys_region` VALUES (2882, '532501', '个旧市', '532500', 3);
INSERT INTO `sys_region` VALUES (2883, '532502', '开远市', '532500', 3);
INSERT INTO `sys_region` VALUES (2884, '532503', '蒙自市', '532500', 3);
INSERT INTO `sys_region` VALUES (2885, '532504', '弥勒市', '532500', 3);
INSERT INTO `sys_region` VALUES (2886, '532523', '屏边苗族自治县', '532500', 3);
INSERT INTO `sys_region` VALUES (2887, '532524', '建水县', '532500', 3);
INSERT INTO `sys_region` VALUES (2888, '532525', '石屏县', '532500', 3);
INSERT INTO `sys_region` VALUES (2889, '532527', '泸西县', '532500', 3);
INSERT INTO `sys_region` VALUES (2890, '532528', '元阳县', '532500', 3);
INSERT INTO `sys_region` VALUES (2891, '532529', '红河县', '532500', 3);
INSERT INTO `sys_region` VALUES (2892, '532530', '金平苗族瑶族傣族自治县', '532500', 3);
INSERT INTO `sys_region` VALUES (2893, '532531', '绿春县', '532500', 3);
INSERT INTO `sys_region` VALUES (2894, '532532', '河口瑶族自治县', '532500', 3);
INSERT INTO `sys_region` VALUES (2895, '532600', '文山壮族苗族自治州', '530000', 2);
INSERT INTO `sys_region` VALUES (2896, '532601', '文山市', '532600', 3);
INSERT INTO `sys_region` VALUES (2897, '532622', '砚山县', '532600', 3);
INSERT INTO `sys_region` VALUES (2898, '532623', '西畴县', '532600', 3);
INSERT INTO `sys_region` VALUES (2899, '532624', '麻栗坡县', '532600', 3);
INSERT INTO `sys_region` VALUES (2900, '532625', '马关县', '532600', 3);
INSERT INTO `sys_region` VALUES (2901, '532626', '丘北县', '532600', 3);
INSERT INTO `sys_region` VALUES (2902, '532627', '广南县', '532600', 3);
INSERT INTO `sys_region` VALUES (2903, '532628', '富宁县', '532600', 3);
INSERT INTO `sys_region` VALUES (2904, '532800', '西双版纳傣族自治州', '530000', 2);
INSERT INTO `sys_region` VALUES (2905, '532801', '景洪市', '532800', 3);
INSERT INTO `sys_region` VALUES (2906, '532822', '勐海县', '532800', 3);
INSERT INTO `sys_region` VALUES (2907, '532823', '勐腊县', '532800', 3);
INSERT INTO `sys_region` VALUES (2908, '532900', '大理白族自治州', '530000', 2);
INSERT INTO `sys_region` VALUES (2909, '532901', '大理市', '532900', 3);
INSERT INTO `sys_region` VALUES (2910, '532922', '漾濞彝族自治县', '532900', 3);
INSERT INTO `sys_region` VALUES (2911, '532923', '祥云县', '532900', 3);
INSERT INTO `sys_region` VALUES (2912, '532924', '宾川县', '532900', 3);
INSERT INTO `sys_region` VALUES (2913, '532925', '弥渡县', '532900', 3);
INSERT INTO `sys_region` VALUES (2914, '532926', '南涧彝族自治县', '532900', 3);
INSERT INTO `sys_region` VALUES (2915, '532927', '巍山彝族回族自治县', '532900', 3);
INSERT INTO `sys_region` VALUES (2916, '532928', '永平县', '532900', 3);
INSERT INTO `sys_region` VALUES (2917, '532929', '云龙县', '532900', 3);
INSERT INTO `sys_region` VALUES (2918, '532930', '洱源县', '532900', 3);
INSERT INTO `sys_region` VALUES (2919, '532931', '剑川县', '532900', 3);
INSERT INTO `sys_region` VALUES (2920, '532932', '鹤庆县', '532900', 3);
INSERT INTO `sys_region` VALUES (2921, '533100', '德宏傣族景颇族自治州', '530000', 2);
INSERT INTO `sys_region` VALUES (2922, '533102', '瑞丽市', '533100', 3);
INSERT INTO `sys_region` VALUES (2923, '533103', '芒市', '533100', 3);
INSERT INTO `sys_region` VALUES (2924, '533122', '梁河县', '533100', 3);
INSERT INTO `sys_region` VALUES (2925, '533123', '盈江县', '533100', 3);
INSERT INTO `sys_region` VALUES (2926, '533124', '陇川县', '533100', 3);
INSERT INTO `sys_region` VALUES (2927, '533300', '怒江傈僳族自治州', '530000', 2);
INSERT INTO `sys_region` VALUES (2928, '533301', '泸水市', '533300', 3);
INSERT INTO `sys_region` VALUES (2929, '533323', '福贡县', '533300', 3);
INSERT INTO `sys_region` VALUES (2930, '533324', '贡山独龙族怒族自治县', '533300', 3);
INSERT INTO `sys_region` VALUES (2931, '533325', '兰坪白族普米族自治县', '533300', 3);
INSERT INTO `sys_region` VALUES (2932, '533400', '迪庆藏族自治州', '530000', 2);
INSERT INTO `sys_region` VALUES (2933, '533401', '香格里拉市', '533400', 3);
INSERT INTO `sys_region` VALUES (2934, '533422', '德钦县', '533400', 3);
INSERT INTO `sys_region` VALUES (2935, '533423', '维西傈僳族自治县', '533400', 3);
INSERT INTO `sys_region` VALUES (2936, '540000', '西藏自治区', NULL, 1);
INSERT INTO `sys_region` VALUES (2937, '540100', '拉萨市', '540000', 2);
INSERT INTO `sys_region` VALUES (2938, '540102', '城关区', '540100', 3);
INSERT INTO `sys_region` VALUES (2939, '540103', '堆龙德庆区', '540100', 3);
INSERT INTO `sys_region` VALUES (2940, '540104', '达孜区', '540100', 3);
INSERT INTO `sys_region` VALUES (2941, '540121', '林周县', '540100', 3);
INSERT INTO `sys_region` VALUES (2942, '540122', '当雄县', '540100', 3);
INSERT INTO `sys_region` VALUES (2943, '540123', '尼木县', '540100', 3);
INSERT INTO `sys_region` VALUES (2944, '540124', '曲水县', '540100', 3);
INSERT INTO `sys_region` VALUES (2945, '540127', '墨竹工卡县', '540100', 3);
INSERT INTO `sys_region` VALUES (2946, '540171', '格尔木藏青工业园区', '540100', 3);
INSERT INTO `sys_region` VALUES (2947, '540172', '拉萨经济技术开发区', '540100', 3);
INSERT INTO `sys_region` VALUES (2948, '540173', '西藏文化旅游创意园区', '540100', 3);
INSERT INTO `sys_region` VALUES (2949, '540174', '达孜工业园区', '540100', 3);
INSERT INTO `sys_region` VALUES (2950, '540200', '日喀则市', '540000', 2);
INSERT INTO `sys_region` VALUES (2951, '540202', '桑珠孜区', '540200', 3);
INSERT INTO `sys_region` VALUES (2952, '540221', '南木林县', '540200', 3);
INSERT INTO `sys_region` VALUES (2953, '540222', '江孜县', '540200', 3);
INSERT INTO `sys_region` VALUES (2954, '540223', '定日县', '540200', 3);
INSERT INTO `sys_region` VALUES (2955, '540224', '萨迦县', '540200', 3);
INSERT INTO `sys_region` VALUES (2956, '540225', '拉孜县', '540200', 3);
INSERT INTO `sys_region` VALUES (2957, '540226', '昂仁县', '540200', 3);
INSERT INTO `sys_region` VALUES (2958, '540227', '谢通门县', '540200', 3);
INSERT INTO `sys_region` VALUES (2959, '540228', '白朗县', '540200', 3);
INSERT INTO `sys_region` VALUES (2960, '540229', '仁布县', '540200', 3);
INSERT INTO `sys_region` VALUES (2961, '540230', '康马县', '540200', 3);
INSERT INTO `sys_region` VALUES (2962, '540231', '定结县', '540200', 3);
INSERT INTO `sys_region` VALUES (2963, '540232', '仲巴县', '540200', 3);
INSERT INTO `sys_region` VALUES (2964, '540233', '亚东县', '540200', 3);
INSERT INTO `sys_region` VALUES (2965, '540234', '吉隆县', '540200', 3);
INSERT INTO `sys_region` VALUES (2966, '540235', '聂拉木县', '540200', 3);
INSERT INTO `sys_region` VALUES (2967, '540236', '萨嘎县', '540200', 3);
INSERT INTO `sys_region` VALUES (2968, '540237', '岗巴县', '540200', 3);
INSERT INTO `sys_region` VALUES (2969, '540300', '昌都市', '540000', 2);
INSERT INTO `sys_region` VALUES (2970, '540302', '卡若区', '540300', 3);
INSERT INTO `sys_region` VALUES (2971, '540321', '江达县', '540300', 3);
INSERT INTO `sys_region` VALUES (2972, '540322', '贡觉县', '540300', 3);
INSERT INTO `sys_region` VALUES (2973, '540323', '类乌齐县', '540300', 3);
INSERT INTO `sys_region` VALUES (2974, '540324', '丁青县', '540300', 3);
INSERT INTO `sys_region` VALUES (2975, '540325', '察雅县', '540300', 3);
INSERT INTO `sys_region` VALUES (2976, '540326', '八宿县', '540300', 3);
INSERT INTO `sys_region` VALUES (2977, '540327', '左贡县', '540300', 3);
INSERT INTO `sys_region` VALUES (2978, '540328', '芒康县', '540300', 3);
INSERT INTO `sys_region` VALUES (2979, '540329', '洛隆县', '540300', 3);
INSERT INTO `sys_region` VALUES (2980, '540330', '边坝县', '540300', 3);
INSERT INTO `sys_region` VALUES (2981, '540400', '林芝市', '540000', 2);
INSERT INTO `sys_region` VALUES (2982, '540402', '巴宜区', '540400', 3);
INSERT INTO `sys_region` VALUES (2983, '540421', '工布江达县', '540400', 3);
INSERT INTO `sys_region` VALUES (2984, '540422', '米林县', '540400', 3);
INSERT INTO `sys_region` VALUES (2985, '540423', '墨脱县', '540400', 3);
INSERT INTO `sys_region` VALUES (2986, '540424', '波密县', '540400', 3);
INSERT INTO `sys_region` VALUES (2987, '540425', '察隅县', '540400', 3);
INSERT INTO `sys_region` VALUES (2988, '540426', '朗县', '540400', 3);
INSERT INTO `sys_region` VALUES (2989, '540500', '山南市', '540000', 2);
INSERT INTO `sys_region` VALUES (2990, '540502', '乃东区', '540500', 3);
INSERT INTO `sys_region` VALUES (2991, '540521', '扎囊县', '540500', 3);
INSERT INTO `sys_region` VALUES (2992, '540522', '贡嘎县', '540500', 3);
INSERT INTO `sys_region` VALUES (2993, '540523', '桑日县', '540500', 3);
INSERT INTO `sys_region` VALUES (2994, '540524', '琼结县', '540500', 3);
INSERT INTO `sys_region` VALUES (2995, '540525', '曲松县', '540500', 3);
INSERT INTO `sys_region` VALUES (2996, '540526', '措美县', '540500', 3);
INSERT INTO `sys_region` VALUES (2997, '540527', '洛扎县', '540500', 3);
INSERT INTO `sys_region` VALUES (2998, '540528', '加查县', '540500', 3);
INSERT INTO `sys_region` VALUES (2999, '540529', '隆子县', '540500', 3);
INSERT INTO `sys_region` VALUES (3000, '540530', '错那县', '540500', 3);
INSERT INTO `sys_region` VALUES (3001, '540531', '浪卡子县', '540500', 3);
INSERT INTO `sys_region` VALUES (3002, '540600', '那曲市', '540000', 2);
INSERT INTO `sys_region` VALUES (3003, '540602', '色尼区', '540600', 3);
INSERT INTO `sys_region` VALUES (3004, '540621', '嘉黎县', '540600', 3);
INSERT INTO `sys_region` VALUES (3005, '540622', '比如县', '540600', 3);
INSERT INTO `sys_region` VALUES (3006, '540623', '聂荣县', '540600', 3);
INSERT INTO `sys_region` VALUES (3007, '540624', '安多县', '540600', 3);
INSERT INTO `sys_region` VALUES (3008, '540625', '申扎县', '540600', 3);
INSERT INTO `sys_region` VALUES (3009, '540626', '索县', '540600', 3);
INSERT INTO `sys_region` VALUES (3010, '540627', '班戈县', '540600', 3);
INSERT INTO `sys_region` VALUES (3011, '540628', '巴青县', '540600', 3);
INSERT INTO `sys_region` VALUES (3012, '540629', '尼玛县', '540600', 3);
INSERT INTO `sys_region` VALUES (3013, '540630', '双湖县', '540600', 3);
INSERT INTO `sys_region` VALUES (3014, '542500', '阿里地区', '540000', 2);
INSERT INTO `sys_region` VALUES (3015, '542521', '普兰县', '542500', 3);
INSERT INTO `sys_region` VALUES (3016, '542522', '札达县', '542500', 3);
INSERT INTO `sys_region` VALUES (3017, '542523', '噶尔县', '542500', 3);
INSERT INTO `sys_region` VALUES (3018, '542524', '日土县', '542500', 3);
INSERT INTO `sys_region` VALUES (3019, '542525', '革吉县', '542500', 3);
INSERT INTO `sys_region` VALUES (3020, '542526', '改则县', '542500', 3);
INSERT INTO `sys_region` VALUES (3021, '542527', '措勤县', '542500', 3);
INSERT INTO `sys_region` VALUES (3022, '610000', '陕西省', NULL, 1);
INSERT INTO `sys_region` VALUES (3023, '610100', '西安市', '610000', 2);
INSERT INTO `sys_region` VALUES (3024, '610102', '新城区', '610100', 3);
INSERT INTO `sys_region` VALUES (3025, '610103', '碑林区', '610100', 3);
INSERT INTO `sys_region` VALUES (3026, '610104', '莲湖区', '610100', 3);
INSERT INTO `sys_region` VALUES (3027, '610111', '灞桥区', '610100', 3);
INSERT INTO `sys_region` VALUES (3028, '610112', '未央区', '610100', 3);
INSERT INTO `sys_region` VALUES (3029, '610113', '雁塔区', '610100', 3);
INSERT INTO `sys_region` VALUES (3030, '610114', '阎良区', '610100', 3);
INSERT INTO `sys_region` VALUES (3031, '610115', '临潼区', '610100', 3);
INSERT INTO `sys_region` VALUES (3032, '610116', '长安区', '610100', 3);
INSERT INTO `sys_region` VALUES (3033, '610117', '高陵区', '610100', 3);
INSERT INTO `sys_region` VALUES (3034, '610118', '鄠邑区', '610100', 3);
INSERT INTO `sys_region` VALUES (3035, '610122', '蓝田县', '610100', 3);
INSERT INTO `sys_region` VALUES (3036, '610124', '周至县', '610100', 3);
INSERT INTO `sys_region` VALUES (3037, '610200', '铜川市', '610000', 2);
INSERT INTO `sys_region` VALUES (3038, '610202', '王益区', '610200', 3);
INSERT INTO `sys_region` VALUES (3039, '610203', '印台区', '610200', 3);
INSERT INTO `sys_region` VALUES (3040, '610204', '耀州区', '610200', 3);
INSERT INTO `sys_region` VALUES (3041, '610222', '宜君县', '610200', 3);
INSERT INTO `sys_region` VALUES (3042, '610300', '宝鸡市', '610000', 2);
INSERT INTO `sys_region` VALUES (3043, '610302', '渭滨区', '610300', 3);
INSERT INTO `sys_region` VALUES (3044, '610303', '金台区', '610300', 3);
INSERT INTO `sys_region` VALUES (3045, '610304', '陈仓区', '610300', 3);
INSERT INTO `sys_region` VALUES (3046, '610305', '凤翔区', '610300', 3);
INSERT INTO `sys_region` VALUES (3047, '610323', '岐山县', '610300', 3);
INSERT INTO `sys_region` VALUES (3048, '610324', '扶风县', '610300', 3);
INSERT INTO `sys_region` VALUES (3049, '610326', '眉县', '610300', 3);
INSERT INTO `sys_region` VALUES (3050, '610327', '陇县', '610300', 3);
INSERT INTO `sys_region` VALUES (3051, '610328', '千阳县', '610300', 3);
INSERT INTO `sys_region` VALUES (3052, '610329', '麟游县', '610300', 3);
INSERT INTO `sys_region` VALUES (3053, '610330', '凤县', '610300', 3);
INSERT INTO `sys_region` VALUES (3054, '610331', '太白县', '610300', 3);
INSERT INTO `sys_region` VALUES (3055, '610400', '咸阳市', '610000', 2);
INSERT INTO `sys_region` VALUES (3056, '610402', '秦都区', '610400', 3);
INSERT INTO `sys_region` VALUES (3057, '610403', '杨陵区', '610400', 3);
INSERT INTO `sys_region` VALUES (3058, '610404', '渭城区', '610400', 3);
INSERT INTO `sys_region` VALUES (3059, '610422', '三原县', '610400', 3);
INSERT INTO `sys_region` VALUES (3060, '610423', '泾阳县', '610400', 3);
INSERT INTO `sys_region` VALUES (3061, '610424', '乾县', '610400', 3);
INSERT INTO `sys_region` VALUES (3062, '610425', '礼泉县', '610400', 3);
INSERT INTO `sys_region` VALUES (3063, '610426', '永寿县', '610400', 3);
INSERT INTO `sys_region` VALUES (3064, '610428', '长武县', '610400', 3);
INSERT INTO `sys_region` VALUES (3065, '610429', '旬邑县', '610400', 3);
INSERT INTO `sys_region` VALUES (3066, '610430', '淳化县', '610400', 3);
INSERT INTO `sys_region` VALUES (3067, '610431', '武功县', '610400', 3);
INSERT INTO `sys_region` VALUES (3068, '610481', '兴平市', '610400', 3);
INSERT INTO `sys_region` VALUES (3069, '610482', '彬州市', '610400', 3);
INSERT INTO `sys_region` VALUES (3070, '610500', '渭南市', '610000', 2);
INSERT INTO `sys_region` VALUES (3071, '610502', '临渭区', '610500', 3);
INSERT INTO `sys_region` VALUES (3072, '610503', '华州区', '610500', 3);
INSERT INTO `sys_region` VALUES (3073, '610522', '潼关县', '610500', 3);
INSERT INTO `sys_region` VALUES (3074, '610523', '大荔县', '610500', 3);
INSERT INTO `sys_region` VALUES (3075, '610524', '合阳县', '610500', 3);
INSERT INTO `sys_region` VALUES (3076, '610525', '澄城县', '610500', 3);
INSERT INTO `sys_region` VALUES (3077, '610526', '蒲城县', '610500', 3);
INSERT INTO `sys_region` VALUES (3078, '610527', '白水县', '610500', 3);
INSERT INTO `sys_region` VALUES (3079, '610528', '富平县', '610500', 3);
INSERT INTO `sys_region` VALUES (3080, '610581', '韩城市', '610500', 3);
INSERT INTO `sys_region` VALUES (3081, '610582', '华阴市', '610500', 3);
INSERT INTO `sys_region` VALUES (3082, '610600', '延安市', '610000', 2);
INSERT INTO `sys_region` VALUES (3083, '610602', '宝塔区', '610600', 3);
INSERT INTO `sys_region` VALUES (3084, '610603', '安塞区', '610600', 3);
INSERT INTO `sys_region` VALUES (3085, '610621', '延长县', '610600', 3);
INSERT INTO `sys_region` VALUES (3086, '610622', '延川县', '610600', 3);
INSERT INTO `sys_region` VALUES (3087, '610625', '志丹县', '610600', 3);
INSERT INTO `sys_region` VALUES (3088, '610626', '吴起县', '610600', 3);
INSERT INTO `sys_region` VALUES (3089, '610627', '甘泉县', '610600', 3);
INSERT INTO `sys_region` VALUES (3090, '610628', '富县', '610600', 3);
INSERT INTO `sys_region` VALUES (3091, '610629', '洛川县', '610600', 3);
INSERT INTO `sys_region` VALUES (3092, '610630', '宜川县', '610600', 3);
INSERT INTO `sys_region` VALUES (3093, '610631', '黄龙县', '610600', 3);
INSERT INTO `sys_region` VALUES (3094, '610632', '黄陵县', '610600', 3);
INSERT INTO `sys_region` VALUES (3095, '610681', '子长市', '610600', 3);
INSERT INTO `sys_region` VALUES (3096, '610700', '汉中市', '610000', 2);
INSERT INTO `sys_region` VALUES (3097, '610702', '汉台区', '610700', 3);
INSERT INTO `sys_region` VALUES (3098, '610703', '南郑区', '610700', 3);
INSERT INTO `sys_region` VALUES (3099, '610722', '城固县', '610700', 3);
INSERT INTO `sys_region` VALUES (3100, '610723', '洋县', '610700', 3);
INSERT INTO `sys_region` VALUES (3101, '610724', '西乡县', '610700', 3);
INSERT INTO `sys_region` VALUES (3102, '610725', '勉县', '610700', 3);
INSERT INTO `sys_region` VALUES (3103, '610726', '宁强县', '610700', 3);
INSERT INTO `sys_region` VALUES (3104, '610727', '略阳县', '610700', 3);
INSERT INTO `sys_region` VALUES (3105, '610728', '镇巴县', '610700', 3);
INSERT INTO `sys_region` VALUES (3106, '610729', '留坝县', '610700', 3);
INSERT INTO `sys_region` VALUES (3107, '610730', '佛坪县', '610700', 3);
INSERT INTO `sys_region` VALUES (3108, '610800', '榆林市', '610000', 2);
INSERT INTO `sys_region` VALUES (3109, '610802', '榆阳区', '610800', 3);
INSERT INTO `sys_region` VALUES (3110, '610803', '横山区', '610800', 3);
INSERT INTO `sys_region` VALUES (3111, '610822', '府谷县', '610800', 3);
INSERT INTO `sys_region` VALUES (3112, '610824', '靖边县', '610800', 3);
INSERT INTO `sys_region` VALUES (3113, '610825', '定边县', '610800', 3);
INSERT INTO `sys_region` VALUES (3114, '610826', '绥德县', '610800', 3);
INSERT INTO `sys_region` VALUES (3115, '610827', '米脂县', '610800', 3);
INSERT INTO `sys_region` VALUES (3116, '610828', '佳县', '610800', 3);
INSERT INTO `sys_region` VALUES (3117, '610829', '吴堡县', '610800', 3);
INSERT INTO `sys_region` VALUES (3118, '610830', '清涧县', '610800', 3);
INSERT INTO `sys_region` VALUES (3119, '610831', '子洲县', '610800', 3);
INSERT INTO `sys_region` VALUES (3120, '610881', '神木市', '610800', 3);
INSERT INTO `sys_region` VALUES (3121, '610900', '安康市', '610000', 2);
INSERT INTO `sys_region` VALUES (3122, '610902', '汉滨区', '610900', 3);
INSERT INTO `sys_region` VALUES (3123, '610921', '汉阴县', '610900', 3);
INSERT INTO `sys_region` VALUES (3124, '610922', '石泉县', '610900', 3);
INSERT INTO `sys_region` VALUES (3125, '610923', '宁陕县', '610900', 3);
INSERT INTO `sys_region` VALUES (3126, '610924', '紫阳县', '610900', 3);
INSERT INTO `sys_region` VALUES (3127, '610925', '岚皋县', '610900', 3);
INSERT INTO `sys_region` VALUES (3128, '610926', '平利县', '610900', 3);
INSERT INTO `sys_region` VALUES (3129, '610927', '镇坪县', '610900', 3);
INSERT INTO `sys_region` VALUES (3130, '610929', '白河县', '610900', 3);
INSERT INTO `sys_region` VALUES (3131, '610981', '旬阳市', '610900', 3);
INSERT INTO `sys_region` VALUES (3132, '611000', '商洛市', '610000', 2);
INSERT INTO `sys_region` VALUES (3133, '611002', '商州区', '611000', 3);
INSERT INTO `sys_region` VALUES (3134, '611021', '洛南县', '611000', 3);
INSERT INTO `sys_region` VALUES (3135, '611022', '丹凤县', '611000', 3);
INSERT INTO `sys_region` VALUES (3136, '611023', '商南县', '611000', 3);
INSERT INTO `sys_region` VALUES (3137, '611024', '山阳县', '611000', 3);
INSERT INTO `sys_region` VALUES (3138, '611025', '镇安县', '611000', 3);
INSERT INTO `sys_region` VALUES (3139, '611026', '柞水县', '611000', 3);
INSERT INTO `sys_region` VALUES (3140, '620000', '甘肃省', NULL, 1);
INSERT INTO `sys_region` VALUES (3141, '620100', '兰州市', '620000', 2);
INSERT INTO `sys_region` VALUES (3142, '620102', '城关区', '620100', 3);
INSERT INTO `sys_region` VALUES (3143, '620103', '七里河区', '620100', 3);
INSERT INTO `sys_region` VALUES (3144, '620104', '西固区', '620100', 3);
INSERT INTO `sys_region` VALUES (3145, '620105', '安宁区', '620100', 3);
INSERT INTO `sys_region` VALUES (3146, '620111', '红古区', '620100', 3);
INSERT INTO `sys_region` VALUES (3147, '620121', '永登县', '620100', 3);
INSERT INTO `sys_region` VALUES (3148, '620122', '皋兰县', '620100', 3);
INSERT INTO `sys_region` VALUES (3149, '620123', '榆中县', '620100', 3);
INSERT INTO `sys_region` VALUES (3150, '620171', '兰州新区', '620100', 3);
INSERT INTO `sys_region` VALUES (3151, '620200', '嘉峪关市', '620000', 3);
INSERT INTO `sys_region` VALUES (3152, '620300', '金昌市', '620000', 2);
INSERT INTO `sys_region` VALUES (3153, '620302', '金川区', '620300', 3);
INSERT INTO `sys_region` VALUES (3154, '620321', '永昌县', '620300', 3);
INSERT INTO `sys_region` VALUES (3155, '620400', '白银市', '620000', 2);
INSERT INTO `sys_region` VALUES (3156, '620402', '白银区', '620400', 3);
INSERT INTO `sys_region` VALUES (3157, '620403', '平川区', '620400', 3);
INSERT INTO `sys_region` VALUES (3158, '620421', '靖远县', '620400', 3);
INSERT INTO `sys_region` VALUES (3159, '620422', '会宁县', '620400', 3);
INSERT INTO `sys_region` VALUES (3160, '620423', '景泰县', '620400', 3);
INSERT INTO `sys_region` VALUES (3161, '620500', '天水市', '620000', 2);
INSERT INTO `sys_region` VALUES (3162, '620502', '秦州区', '620500', 3);
INSERT INTO `sys_region` VALUES (3163, '620503', '麦积区', '620500', 3);
INSERT INTO `sys_region` VALUES (3164, '620521', '清水县', '620500', 3);
INSERT INTO `sys_region` VALUES (3165, '620522', '秦安县', '620500', 3);
INSERT INTO `sys_region` VALUES (3166, '620523', '甘谷县', '620500', 3);
INSERT INTO `sys_region` VALUES (3167, '620524', '武山县', '620500', 3);
INSERT INTO `sys_region` VALUES (3168, '620525', '张家川回族自治县', '620500', 3);
INSERT INTO `sys_region` VALUES (3169, '620600', '武威市', '620000', 2);
INSERT INTO `sys_region` VALUES (3170, '620602', '凉州区', '620600', 3);
INSERT INTO `sys_region` VALUES (3171, '620621', '民勤县', '620600', 3);
INSERT INTO `sys_region` VALUES (3172, '620622', '古浪县', '620600', 3);
INSERT INTO `sys_region` VALUES (3173, '620623', '天祝藏族自治县', '620600', 3);
INSERT INTO `sys_region` VALUES (3174, '620700', '张掖市', '620000', 2);
INSERT INTO `sys_region` VALUES (3175, '620702', '甘州区', '620700', 3);
INSERT INTO `sys_region` VALUES (3176, '620721', '肃南裕固族自治县', '620700', 3);
INSERT INTO `sys_region` VALUES (3177, '620722', '民乐县', '620700', 3);
INSERT INTO `sys_region` VALUES (3178, '620723', '临泽县', '620700', 3);
INSERT INTO `sys_region` VALUES (3179, '620724', '高台县', '620700', 3);
INSERT INTO `sys_region` VALUES (3180, '620725', '山丹县', '620700', 3);
INSERT INTO `sys_region` VALUES (3181, '620800', '平凉市', '620000', 2);
INSERT INTO `sys_region` VALUES (3182, '620802', '崆峒区', '620800', 3);
INSERT INTO `sys_region` VALUES (3183, '620821', '泾川县', '620800', 3);
INSERT INTO `sys_region` VALUES (3184, '620822', '灵台县', '620800', 3);
INSERT INTO `sys_region` VALUES (3185, '620823', '崇信县', '620800', 3);
INSERT INTO `sys_region` VALUES (3186, '620825', '庄浪县', '620800', 3);
INSERT INTO `sys_region` VALUES (3187, '620826', '静宁县', '620800', 3);
INSERT INTO `sys_region` VALUES (3188, '620881', '华亭市', '620800', 3);
INSERT INTO `sys_region` VALUES (3189, '620900', '酒泉市', '620000', 2);
INSERT INTO `sys_region` VALUES (3190, '620902', '肃州区', '620900', 3);
INSERT INTO `sys_region` VALUES (3191, '620921', '金塔县', '620900', 3);
INSERT INTO `sys_region` VALUES (3192, '620922', '瓜州县', '620900', 3);
INSERT INTO `sys_region` VALUES (3193, '620923', '肃北蒙古族自治县', '620900', 3);
INSERT INTO `sys_region` VALUES (3194, '620924', '阿克塞哈萨克族自治县', '620900', 3);
INSERT INTO `sys_region` VALUES (3195, '620981', '玉门市', '620900', 3);
INSERT INTO `sys_region` VALUES (3196, '620982', '敦煌市', '620900', 3);
INSERT INTO `sys_region` VALUES (3197, '621000', '庆阳市', '620000', 2);
INSERT INTO `sys_region` VALUES (3198, '621002', '西峰区', '621000', 3);
INSERT INTO `sys_region` VALUES (3199, '621021', '庆城县', '621000', 3);
INSERT INTO `sys_region` VALUES (3200, '621022', '环县', '621000', 3);
INSERT INTO `sys_region` VALUES (3201, '621023', '华池县', '621000', 3);
INSERT INTO `sys_region` VALUES (3202, '621024', '合水县', '621000', 3);
INSERT INTO `sys_region` VALUES (3203, '621025', '正宁县', '621000', 3);
INSERT INTO `sys_region` VALUES (3204, '621026', '宁县', '621000', 3);
INSERT INTO `sys_region` VALUES (3205, '621027', '镇原县', '621000', 3);
INSERT INTO `sys_region` VALUES (3206, '621100', '定西市', '620000', 2);
INSERT INTO `sys_region` VALUES (3207, '621102', '安定区', '621100', 3);
INSERT INTO `sys_region` VALUES (3208, '621121', '通渭县', '621100', 3);
INSERT INTO `sys_region` VALUES (3209, '621122', '陇西县', '621100', 3);
INSERT INTO `sys_region` VALUES (3210, '621123', '渭源县', '621100', 3);
INSERT INTO `sys_region` VALUES (3211, '621124', '临洮县', '621100', 3);
INSERT INTO `sys_region` VALUES (3212, '621125', '漳县', '621100', 3);
INSERT INTO `sys_region` VALUES (3213, '621126', '岷县', '621100', 3);
INSERT INTO `sys_region` VALUES (3214, '621200', '陇南市', '620000', 2);
INSERT INTO `sys_region` VALUES (3215, '621202', '武都区', '621200', 3);
INSERT INTO `sys_region` VALUES (3216, '621221', '成县', '621200', 3);
INSERT INTO `sys_region` VALUES (3217, '621222', '文县', '621200', 3);
INSERT INTO `sys_region` VALUES (3218, '621223', '宕昌县', '621200', 3);
INSERT INTO `sys_region` VALUES (3219, '621224', '康县', '621200', 3);
INSERT INTO `sys_region` VALUES (3220, '621225', '西和县', '621200', 3);
INSERT INTO `sys_region` VALUES (3221, '621226', '礼县', '621200', 3);
INSERT INTO `sys_region` VALUES (3222, '621227', '徽县', '621200', 3);
INSERT INTO `sys_region` VALUES (3223, '621228', '两当县', '621200', 3);
INSERT INTO `sys_region` VALUES (3224, '622900', '临夏回族自治州', '620000', 2);
INSERT INTO `sys_region` VALUES (3225, '622901', '临夏市', '622900', 3);
INSERT INTO `sys_region` VALUES (3226, '622921', '临夏县', '622900', 3);
INSERT INTO `sys_region` VALUES (3227, '622922', '康乐县', '622900', 3);
INSERT INTO `sys_region` VALUES (3228, '622923', '永靖县', '622900', 3);
INSERT INTO `sys_region` VALUES (3229, '622924', '广河县', '622900', 3);
INSERT INTO `sys_region` VALUES (3230, '622925', '和政县', '622900', 3);
INSERT INTO `sys_region` VALUES (3231, '622926', '东乡族自治县', '622900', 3);
INSERT INTO `sys_region` VALUES (3232, '622927', '积石山保安族东乡族撒拉族自治县', '622900', 3);
INSERT INTO `sys_region` VALUES (3233, '623000', '甘南藏族自治州', '620000', 2);
INSERT INTO `sys_region` VALUES (3234, '623001', '合作市', '623000', 3);
INSERT INTO `sys_region` VALUES (3235, '623021', '临潭县', '623000', 3);
INSERT INTO `sys_region` VALUES (3236, '623022', '卓尼县', '623000', 3);
INSERT INTO `sys_region` VALUES (3237, '623023', '舟曲县', '623000', 3);
INSERT INTO `sys_region` VALUES (3238, '623024', '迭部县', '623000', 3);
INSERT INTO `sys_region` VALUES (3239, '623025', '玛曲县', '623000', 3);
INSERT INTO `sys_region` VALUES (3240, '623026', '碌曲县', '623000', 3);
INSERT INTO `sys_region` VALUES (3241, '623027', '夏河县', '623000', 3);
INSERT INTO `sys_region` VALUES (3242, '630000', '青海省', NULL, 1);
INSERT INTO `sys_region` VALUES (3243, '630100', '西宁市', '630000', 2);
INSERT INTO `sys_region` VALUES (3244, '630102', '城东区', '630100', 3);
INSERT INTO `sys_region` VALUES (3245, '630103', '城中区', '630100', 3);
INSERT INTO `sys_region` VALUES (3246, '630104', '城西区', '630100', 3);
INSERT INTO `sys_region` VALUES (3247, '630105', '城北区', '630100', 3);
INSERT INTO `sys_region` VALUES (3248, '630106', '湟中区', '630100', 3);
INSERT INTO `sys_region` VALUES (3249, '630121', '大通回族土族自治县', '630100', 3);
INSERT INTO `sys_region` VALUES (3250, '630123', '湟源县', '630100', 3);
INSERT INTO `sys_region` VALUES (3251, '630200', '海东市', '630000', 2);
INSERT INTO `sys_region` VALUES (3252, '630202', '乐都区', '630200', 3);
INSERT INTO `sys_region` VALUES (3253, '630203', '平安区', '630200', 3);
INSERT INTO `sys_region` VALUES (3254, '630222', '民和回族土族自治县', '630200', 3);
INSERT INTO `sys_region` VALUES (3255, '630223', '互助土族自治县', '630200', 3);
INSERT INTO `sys_region` VALUES (3256, '630224', '化隆回族自治县', '630200', 3);
INSERT INTO `sys_region` VALUES (3257, '630225', '循化撒拉族自治县', '630200', 3);
INSERT INTO `sys_region` VALUES (3258, '632200', '海北藏族自治州', '630000', 2);
INSERT INTO `sys_region` VALUES (3259, '632221', '门源回族自治县', '632200', 3);
INSERT INTO `sys_region` VALUES (3260, '632222', '祁连县', '632200', 3);
INSERT INTO `sys_region` VALUES (3261, '632223', '海晏县', '632200', 3);
INSERT INTO `sys_region` VALUES (3262, '632224', '刚察县', '632200', 3);
INSERT INTO `sys_region` VALUES (3263, '632300', '黄南藏族自治州', '630000', 2);
INSERT INTO `sys_region` VALUES (3264, '632301', '同仁市', '632300', 3);
INSERT INTO `sys_region` VALUES (3265, '632322', '尖扎县', '632300', 3);
INSERT INTO `sys_region` VALUES (3266, '632323', '泽库县', '632300', 3);
INSERT INTO `sys_region` VALUES (3267, '632324', '河南蒙古族自治县', '632300', 3);
INSERT INTO `sys_region` VALUES (3268, '632500', '海南藏族自治州', '630000', 2);
INSERT INTO `sys_region` VALUES (3269, '632521', '共和县', '632500', 3);
INSERT INTO `sys_region` VALUES (3270, '632522', '同德县', '632500', 3);
INSERT INTO `sys_region` VALUES (3271, '632523', '贵德县', '632500', 3);
INSERT INTO `sys_region` VALUES (3272, '632524', '兴海县', '632500', 3);
INSERT INTO `sys_region` VALUES (3273, '632525', '贵南县', '632500', 3);
INSERT INTO `sys_region` VALUES (3274, '632600', '果洛藏族自治州', '630000', 2);
INSERT INTO `sys_region` VALUES (3275, '632621', '玛沁县', '632600', 3);
INSERT INTO `sys_region` VALUES (3276, '632622', '班玛县', '632600', 3);
INSERT INTO `sys_region` VALUES (3277, '632623', '甘德县', '632600', 3);
INSERT INTO `sys_region` VALUES (3278, '632624', '达日县', '632600', 3);
INSERT INTO `sys_region` VALUES (3279, '632625', '久治县', '632600', 3);
INSERT INTO `sys_region` VALUES (3280, '632626', '玛多县', '632600', 3);
INSERT INTO `sys_region` VALUES (3281, '632700', '玉树藏族自治州', '630000', 2);
INSERT INTO `sys_region` VALUES (3282, '632701', '玉树市', '632700', 3);
INSERT INTO `sys_region` VALUES (3283, '632722', '杂多县', '632700', 3);
INSERT INTO `sys_region` VALUES (3284, '632723', '称多县', '632700', 3);
INSERT INTO `sys_region` VALUES (3285, '632724', '治多县', '632700', 3);
INSERT INTO `sys_region` VALUES (3286, '632725', '囊谦县', '632700', 3);
INSERT INTO `sys_region` VALUES (3287, '632726', '曲麻莱县', '632700', 3);
INSERT INTO `sys_region` VALUES (3288, '632800', '海西蒙古族藏族自治州', '630000', 2);
INSERT INTO `sys_region` VALUES (3289, '632801', '格尔木市', '632800', 3);
INSERT INTO `sys_region` VALUES (3290, '632802', '德令哈市', '632800', 3);
INSERT INTO `sys_region` VALUES (3291, '632803', '茫崖市', '632800', 3);
INSERT INTO `sys_region` VALUES (3292, '632821', '乌兰县', '632800', 3);
INSERT INTO `sys_region` VALUES (3293, '632822', '都兰县', '632800', 3);
INSERT INTO `sys_region` VALUES (3294, '632823', '天峻县', '632800', 3);
INSERT INTO `sys_region` VALUES (3295, '632857', '大柴旦行政委员会', '632800', 3);
INSERT INTO `sys_region` VALUES (3296, '640000', '宁夏回族自治区', NULL, 1);
INSERT INTO `sys_region` VALUES (3297, '640100', '银川市', '640000', 2);
INSERT INTO `sys_region` VALUES (3298, '640104', '兴庆区', '640100', 3);
INSERT INTO `sys_region` VALUES (3299, '640105', '西夏区', '640100', 3);
INSERT INTO `sys_region` VALUES (3300, '640106', '金凤区', '640100', 3);
INSERT INTO `sys_region` VALUES (3301, '640121', '永宁县', '640100', 3);
INSERT INTO `sys_region` VALUES (3302, '640122', '贺兰县', '640100', 3);
INSERT INTO `sys_region` VALUES (3303, '640181', '灵武市', '640100', 3);
INSERT INTO `sys_region` VALUES (3304, '640200', '石嘴山市', '640000', 2);
INSERT INTO `sys_region` VALUES (3305, '640202', '大武口区', '640200', 3);
INSERT INTO `sys_region` VALUES (3306, '640205', '惠农区', '640200', 3);
INSERT INTO `sys_region` VALUES (3307, '640221', '平罗县', '640200', 3);
INSERT INTO `sys_region` VALUES (3308, '640300', '吴忠市', '640000', 2);
INSERT INTO `sys_region` VALUES (3309, '640302', '利通区', '640300', 3);
INSERT INTO `sys_region` VALUES (3310, '640303', '红寺堡区', '640300', 3);
INSERT INTO `sys_region` VALUES (3311, '640323', '盐池县', '640300', 3);
INSERT INTO `sys_region` VALUES (3312, '640324', '同心县', '640300', 3);
INSERT INTO `sys_region` VALUES (3313, '640381', '青铜峡市', '640300', 3);
INSERT INTO `sys_region` VALUES (3314, '640400', '固原市', '640000', 2);
INSERT INTO `sys_region` VALUES (3315, '640402', '原州区', '640400', 3);
INSERT INTO `sys_region` VALUES (3316, '640422', '西吉县', '640400', 3);
INSERT INTO `sys_region` VALUES (3317, '640423', '隆德县', '640400', 3);
INSERT INTO `sys_region` VALUES (3318, '640424', '泾源县', '640400', 3);
INSERT INTO `sys_region` VALUES (3319, '640425', '彭阳县', '640400', 3);
INSERT INTO `sys_region` VALUES (3320, '640500', '中卫市', '640000', 2);
INSERT INTO `sys_region` VALUES (3321, '640502', '沙坡头区', '640500', 3);
INSERT INTO `sys_region` VALUES (3322, '640521', '中宁县', '640500', 3);
INSERT INTO `sys_region` VALUES (3323, '640522', '海原县', '640500', 3);
INSERT INTO `sys_region` VALUES (3324, '650000', '新疆维吾尔自治区', NULL, 1);
INSERT INTO `sys_region` VALUES (3325, '650100', '乌鲁木齐市', '650000', 2);
INSERT INTO `sys_region` VALUES (3326, '650102', '天山区', '650100', 3);
INSERT INTO `sys_region` VALUES (3327, '650103', '沙依巴克区', '650100', 3);
INSERT INTO `sys_region` VALUES (3328, '650104', '新市区', '650100', 3);
INSERT INTO `sys_region` VALUES (3329, '650105', '水磨沟区', '650100', 3);
INSERT INTO `sys_region` VALUES (3330, '650106', '头屯河区', '650100', 3);
INSERT INTO `sys_region` VALUES (3331, '650107', '达坂城区', '650100', 3);
INSERT INTO `sys_region` VALUES (3332, '650109', '米东区', '650100', 3);
INSERT INTO `sys_region` VALUES (3333, '650121', '乌鲁木齐县', '650100', 3);
INSERT INTO `sys_region` VALUES (3334, '650200', '克拉玛依市', '650000', 2);
INSERT INTO `sys_region` VALUES (3335, '650202', '独山子区', '650200', 3);
INSERT INTO `sys_region` VALUES (3336, '650203', '克拉玛依区', '650200', 3);
INSERT INTO `sys_region` VALUES (3337, '650204', '白碱滩区', '650200', 3);
INSERT INTO `sys_region` VALUES (3338, '650205', '乌尔禾区', '650200', 3);
INSERT INTO `sys_region` VALUES (3339, '650400', '吐鲁番市', '650000', 2);
INSERT INTO `sys_region` VALUES (3340, '650402', '高昌区', '650400', 3);
INSERT INTO `sys_region` VALUES (3341, '650421', '鄯善县', '650400', 3);
INSERT INTO `sys_region` VALUES (3342, '650422', '托克逊县', '650400', 3);
INSERT INTO `sys_region` VALUES (3343, '650500', '哈密市', '650000', 2);
INSERT INTO `sys_region` VALUES (3344, '650502', '伊州区', '650500', 3);
INSERT INTO `sys_region` VALUES (3345, '650521', '巴里坤哈萨克自治县', '650500', 3);
INSERT INTO `sys_region` VALUES (3346, '650522', '伊吾县', '650500', 3);
INSERT INTO `sys_region` VALUES (3347, '652300', '昌吉回族自治州', '650000', 2);
INSERT INTO `sys_region` VALUES (3348, '652301', '昌吉市', '652300', 3);
INSERT INTO `sys_region` VALUES (3349, '652302', '阜康市', '652300', 3);
INSERT INTO `sys_region` VALUES (3350, '652323', '呼图壁县', '652300', 3);
INSERT INTO `sys_region` VALUES (3351, '652324', '玛纳斯县', '652300', 3);
INSERT INTO `sys_region` VALUES (3352, '652325', '奇台县', '652300', 3);
INSERT INTO `sys_region` VALUES (3353, '652327', '吉木萨尔县', '652300', 3);
INSERT INTO `sys_region` VALUES (3354, '652328', '木垒哈萨克自治县', '652300', 3);
INSERT INTO `sys_region` VALUES (3355, '652700', '博尔塔拉蒙古自治州', '650000', 2);
INSERT INTO `sys_region` VALUES (3356, '652701', '博乐市', '652700', 3);
INSERT INTO `sys_region` VALUES (3357, '652702', '阿拉山口市', '652700', 3);
INSERT INTO `sys_region` VALUES (3358, '652722', '精河县', '652700', 3);
INSERT INTO `sys_region` VALUES (3359, '652723', '温泉县', '652700', 3);
INSERT INTO `sys_region` VALUES (3360, '652800', '巴音郭楞蒙古自治州', '650000', 2);
INSERT INTO `sys_region` VALUES (3361, '652801', '库尔勒市', '652800', 3);
INSERT INTO `sys_region` VALUES (3362, '652822', '轮台县', '652800', 3);
INSERT INTO `sys_region` VALUES (3363, '652823', '尉犁县', '652800', 3);
INSERT INTO `sys_region` VALUES (3364, '652824', '若羌县', '652800', 3);
INSERT INTO `sys_region` VALUES (3365, '652825', '且末县', '652800', 3);
INSERT INTO `sys_region` VALUES (3366, '652826', '焉耆回族自治县', '652800', 3);
INSERT INTO `sys_region` VALUES (3367, '652827', '和静县', '652800', 3);
INSERT INTO `sys_region` VALUES (3368, '652828', '和硕县', '652800', 3);
INSERT INTO `sys_region` VALUES (3369, '652829', '博湖县', '652800', 3);
INSERT INTO `sys_region` VALUES (3370, '652871', '库尔勒经济技术开发区', '652800', 3);
INSERT INTO `sys_region` VALUES (3371, '652900', '阿克苏地区', '650000', 2);
INSERT INTO `sys_region` VALUES (3372, '652901', '阿克苏市', '652900', 3);
INSERT INTO `sys_region` VALUES (3373, '652902', '库车市', '652900', 3);
INSERT INTO `sys_region` VALUES (3374, '652922', '温宿县', '652900', 3);
INSERT INTO `sys_region` VALUES (3375, '652924', '沙雅县', '652900', 3);
INSERT INTO `sys_region` VALUES (3376, '652925', '新和县', '652900', 3);
INSERT INTO `sys_region` VALUES (3377, '652926', '拜城县', '652900', 3);
INSERT INTO `sys_region` VALUES (3378, '652927', '乌什县', '652900', 3);
INSERT INTO `sys_region` VALUES (3379, '652928', '阿瓦提县', '652900', 3);
INSERT INTO `sys_region` VALUES (3380, '652929', '柯坪县', '652900', 3);
INSERT INTO `sys_region` VALUES (3381, '653000', '克孜勒苏柯尔克孜自治州', '650000', 2);
INSERT INTO `sys_region` VALUES (3382, '653001', '阿图什市', '653000', 3);
INSERT INTO `sys_region` VALUES (3383, '653022', '阿克陶县', '653000', 3);
INSERT INTO `sys_region` VALUES (3384, '653023', '阿合奇县', '653000', 3);
INSERT INTO `sys_region` VALUES (3385, '653024', '乌恰县', '653000', 3);
INSERT INTO `sys_region` VALUES (3386, '653100', '喀什地区', '650000', 2);
INSERT INTO `sys_region` VALUES (3387, '653101', '喀什市', '653100', 3);
INSERT INTO `sys_region` VALUES (3388, '653121', '疏附县', '653100', 3);
INSERT INTO `sys_region` VALUES (3389, '653122', '疏勒县', '653100', 3);
INSERT INTO `sys_region` VALUES (3390, '653123', '英吉沙县', '653100', 3);
INSERT INTO `sys_region` VALUES (3391, '653124', '泽普县', '653100', 3);
INSERT INTO `sys_region` VALUES (3392, '653125', '莎车县', '653100', 3);
INSERT INTO `sys_region` VALUES (3393, '653126', '叶城县', '653100', 3);
INSERT INTO `sys_region` VALUES (3394, '653127', '麦盖提县', '653100', 3);
INSERT INTO `sys_region` VALUES (3395, '653128', '岳普湖县', '653100', 3);
INSERT INTO `sys_region` VALUES (3396, '653129', '伽师县', '653100', 3);
INSERT INTO `sys_region` VALUES (3397, '653130', '巴楚县', '653100', 3);
INSERT INTO `sys_region` VALUES (3398, '653131', '塔什库尔干塔吉克自治县', '653100', 3);
INSERT INTO `sys_region` VALUES (3399, '653200', '和田地区', '650000', 2);
INSERT INTO `sys_region` VALUES (3400, '653201', '和田市', '653200', 3);
INSERT INTO `sys_region` VALUES (3401, '653221', '和田县', '653200', 3);
INSERT INTO `sys_region` VALUES (3402, '653222', '墨玉县', '653200', 3);
INSERT INTO `sys_region` VALUES (3403, '653223', '皮山县', '653200', 3);
INSERT INTO `sys_region` VALUES (3404, '653224', '洛浦县', '653200', 3);
INSERT INTO `sys_region` VALUES (3405, '653225', '策勒县', '653200', 3);
INSERT INTO `sys_region` VALUES (3406, '653226', '于田县', '653200', 3);
INSERT INTO `sys_region` VALUES (3407, '653227', '民丰县', '653200', 3);
INSERT INTO `sys_region` VALUES (3408, '654000', '伊犁哈萨克自治州', '650000', 2);
INSERT INTO `sys_region` VALUES (3409, '654002', '伊宁市', '654000', 3);
INSERT INTO `sys_region` VALUES (3410, '654003', '奎屯市', '654000', 3);
INSERT INTO `sys_region` VALUES (3411, '654004', '霍尔果斯市', '654000', 3);
INSERT INTO `sys_region` VALUES (3412, '654021', '伊宁县', '654000', 3);
INSERT INTO `sys_region` VALUES (3413, '654022', '察布查尔锡伯自治县', '654000', 3);
INSERT INTO `sys_region` VALUES (3414, '654023', '霍城县', '654000', 3);
INSERT INTO `sys_region` VALUES (3415, '654024', '巩留县', '654000', 3);
INSERT INTO `sys_region` VALUES (3416, '654025', '新源县', '654000', 3);
INSERT INTO `sys_region` VALUES (3417, '654026', '昭苏县', '654000', 3);
INSERT INTO `sys_region` VALUES (3418, '654027', '特克斯县', '654000', 3);
INSERT INTO `sys_region` VALUES (3419, '654028', '尼勒克县', '654000', 3);
INSERT INTO `sys_region` VALUES (3420, '654200', '塔城地区', '650000', 2);
INSERT INTO `sys_region` VALUES (3421, '654201', '塔城市', '654200', 3);
INSERT INTO `sys_region` VALUES (3422, '654202', '乌苏市', '654200', 3);
INSERT INTO `sys_region` VALUES (3423, '654203', '沙湾市', '654200', 3);
INSERT INTO `sys_region` VALUES (3424, '654221', '额敏县', '654200', 3);
INSERT INTO `sys_region` VALUES (3425, '654224', '托里县', '654200', 3);
INSERT INTO `sys_region` VALUES (3426, '654225', '裕民县', '654200', 3);
INSERT INTO `sys_region` VALUES (3427, '654226', '和布克赛尔蒙古自治县', '654200', 3);
INSERT INTO `sys_region` VALUES (3428, '654300', '阿勒泰地区', '650000', 2);
INSERT INTO `sys_region` VALUES (3429, '654301', '阿勒泰市', '654300', 3);
INSERT INTO `sys_region` VALUES (3430, '654321', '布尔津县', '654300', 3);
INSERT INTO `sys_region` VALUES (3431, '654322', '富蕴县', '654300', 3);
INSERT INTO `sys_region` VALUES (3432, '654323', '福海县', '654300', 3);
INSERT INTO `sys_region` VALUES (3433, '654324', '哈巴河县', '654300', 3);
INSERT INTO `sys_region` VALUES (3434, '654325', '青河县', '654300', 3);
INSERT INTO `sys_region` VALUES (3435, '654326', '吉木乃县', '654300', 3);
INSERT INTO `sys_region` VALUES (3436, '659001', '石河子市', '650000', 2);
INSERT INTO `sys_region` VALUES (3437, '659001', '石河子市', '659001', 3);
INSERT INTO `sys_region` VALUES (3438, '659002', '阿拉尔市', '650000', 2);
INSERT INTO `sys_region` VALUES (3439, '659002', '阿拉尔市', '659002', 3);
INSERT INTO `sys_region` VALUES (3440, '659003', '图木舒克市', '650000', 2);
INSERT INTO `sys_region` VALUES (3441, '659003', '图木舒克市', '659003', 3);
INSERT INTO `sys_region` VALUES (3442, '659004', '五家渠市', '650000', 2);
INSERT INTO `sys_region` VALUES (3443, '659004', '五家渠市', '659004', 3);
INSERT INTO `sys_region` VALUES (3444, '659005', '北屯市', '650000', 2);
INSERT INTO `sys_region` VALUES (3445, '659005', '北屯市', '659005', 3);
INSERT INTO `sys_region` VALUES (3446, '659006', '铁门关市', '650000', 2);
INSERT INTO `sys_region` VALUES (3447, '659006', '铁门关市', '659006', 3);
INSERT INTO `sys_region` VALUES (3448, '659007', '双河市', '650000', 2);
INSERT INTO `sys_region` VALUES (3449, '659007', '双河市', '659007', 3);
INSERT INTO `sys_region` VALUES (3450, '659008', '可克达拉市', '650000', 2);
INSERT INTO `sys_region` VALUES (3451, '659008', '可克达拉市', '659008', 3);
INSERT INTO `sys_region` VALUES (3452, '659009', '昆玉市', '650000', 2);
INSERT INTO `sys_region` VALUES (3453, '659009', '昆玉市', '659009', 3);
INSERT INTO `sys_region` VALUES (3454, '659010', '胡杨河市', '650000', 2);
INSERT INTO `sys_region` VALUES (3455, '659010', '胡杨河市', '659010', 3);
INSERT INTO `sys_region` VALUES (3456, '659011', '新星市', '650000', 2);
INSERT INTO `sys_region` VALUES (3457, '659011', '新星市', '659011', 3);

-- ----------------------------
-- Table structure for sys_role
-- ----------------------------
DROP TABLE IF EXISTS `sys_role`;
CREATE TABLE `sys_role`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `role_name` varchar(30) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '角色英文名（ROLE_XXX）',
  `role_desc` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '角色中文描述',
  `sort` int NOT NULL DEFAULT 0 COMMENT '排序值，越小越靠前',
  `deleted` tinyint(1) NOT NULL DEFAULT 0 COMMENT '逻辑删除 0=正常 1=已删',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_role_name`(`role_name` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 3 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '系统角色表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of sys_role
-- ----------------------------
INSERT INTO `sys_role` VALUES (1, '用户', '用户', 0, 0, '2025-11-11 00:35:57', '2025-11-11 00:35:57');
INSERT INTO `sys_role` VALUES (2, '商户', '商户', 0, 0, '2025-11-11 00:36:04', '2025-11-11 00:36:04');

-- ----------------------------
-- Table structure for sys_user
-- ----------------------------
DROP TABLE IF EXISTS `sys_user`;
CREATE TABLE `sys_user`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `username` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '用户名 账号',
  `password` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '密码',
  `nickname` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '昵称',
  `email` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '邮箱',
  `phone` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '手机号',
  `gender` tinyint(1) NULL DEFAULT 0 COMMENT '性别：0-未知，1-男，2-女',
  `country` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '国家',
  `province` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '省份',
  `city` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '城市',
  `birthday` date NULL DEFAULT NULL COMMENT '生日',
  `status` tinyint(1) NULL DEFAULT 1 COMMENT '状态：0-禁用，1-启用',
  `is_vip` tinyint(1) NULL DEFAULT 0 COMMENT '是否VIP会员：0-否，1-是',
  `package_id` bigint NULL DEFAULT NULL COMMENT '套餐id',
  `vip_expire_time` datetime NULL DEFAULT NULL COMMENT 'VIP过期时间',
  `is_online` tinyint(1) NULL DEFAULT 0 COMMENT '在线状态：0-离线，1-在线',
  `last_login_time` datetime NULL DEFAULT NULL COMMENT '最后登录时间',
  `last_login_ip` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '最后登录IP',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `openid` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '微信openid',
  `unionid` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '微信unionid',
  `avatar_name` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL COMMENT '头像文件名',
  `avatar_url` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '店铺头像URL',
  `deleted` tinyint(1) NULL DEFAULT 0 COMMENT '逻辑删除标识：0-未删除，1-已删除',
  `wx_number` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '微信号',
  `memo` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL COMMENT '描述',
  `shop_background_name` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL COMMENT '店铺背景图文件名',
  `is_agent` int NULL DEFAULT 0 COMMENT '是否为代理商：0-否，1-是',
  `agent_level` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '代理商等级',
  `agent_upgrade_time` datetime NULL DEFAULT NULL COMMENT '代理商升级时间',
  `qq_number` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT 'QQ号',
  `background_image_name` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '背景图文件名',
  `invite_code` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '邀请码',
  `album_visibility` tinyint NULL DEFAULT 0 COMMENT '相册可见性：0=所有人可见，1=密码访问',
  `album_password` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '相册访问密码（加密存储）',
  `device` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '登录设备类型',
  `device_info` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '设备详细信息',
  `ip_address` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT 'IP地址',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_username`(`username` ASC) USING BTREE,
  UNIQUE INDEX `uk_phone`(`phone` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE,
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE,
  INDEX `idx_sys_user_openid`(`openid` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 248 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '用户表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of sys_user
-- ----------------------------
INSERT INTO `sys_user` VALUES (1, 'admin', '$2a$10$TTSmiyhDg3KrheARc4GcL.6XtQ.7EWsNjf4RxJRqv/9I7QUeC//RK', '管理员', 'admin@example.com', NULL, 0, '', '', '', NULL, 1, 1, NULL, NULL, 0, NULL, NULL, '2025-08-26 19:26:40', '2025-11-17 16:38:02', '', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (2, 'test', '$2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iAt6Z5EHsM8lE9lBOsl7iKTVEFDi', '测试用户', 'test@example.com', NULL, 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-08-26 19:26:40', '2025-10-02 15:36:37', '', NULL, NULL, NULL, 1, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (3, 'dev_dev001', 'dev-login-placeholder', 'DevInMp', NULL, NULL, 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-09-01 15:48:41', '2025-10-02 15:37:53', 'dev001', NULL, NULL, NULL, 1, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (8, 'buyer1', '$2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iAt6Z5EHsM8lE9lBOsl7iKTVEFDi', 'Buyer', 'buyer1@example.com', '13800000001', 0, '中国', '江苏', '南京', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-09-01 22:05:09', '2025-09-02 01:41:58', 'demo_buyer', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (9, 'seller1', '$2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iAt6Z5EHsM8lE9lBOsl7iKTVEFDi', '演示商家', 'seller1@example.com', '13800000002', 0, '中国', '江苏', '南京', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-09-01 22:05:09', '2025-09-01 22:05:09', 'demo_seller', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (45, 'buyer003', '$2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iAt6Z5EHsM8lE9lBOsl7iKTVEFDi', '买家003', 'buyer003@example.com', '13800000003', 0, '中国', '上海', '上海', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (46, 'buyer004', '$2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iAt6Z5EHsM8lE9lBOsl7iKTVEFDi', '买家004', 'buyer004@example.com', '13800000004', 1, '中国', '浙江', '杭州', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (47, 'buyer005', '$2a$10$7tI6M.poPtpUP8w2.IaBoONC1YA1amJP//j0QgXZLoJU6j7Jw57gy', '买家005', 'buyer005@example.com', '13800000005', 2, '中国', '北京', '北京', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-25 21:57:01', '', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (48, 'buyer006', '', '买家006', 'buyer006@example.com', '13800000006', 1, '中国', '广东', '广州', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (49, 'buyer007', '', '买家007', 'buyer007@example.com', '13800000007', 2, '中国', '广东', '深圳', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (50, 'buyer008', '', '买家008', 'buyer008@example.com', '13800000008', 0, '中国', '四川', '成都', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (51, 'buyer009', '', '买家009', 'buyer009@example.com', '13800000009', 1, '中国', '湖北', '武汉', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (52, 'buyer010', '', '买家010', 'buyer010@example.com', '13800000010', 2, '中国', '河南', '郑州', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (53, 'buyer011', '', '买家011', 'buyer011@example.com', '13800000011', 1, '中国', '河北', '石家庄', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (54, 'buyer012', '', '买家012', 'buyer012@example.com', '13800000012', 2, '中国', '辽宁', '沈阳', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (55, 'buyer013', '', '买家013', 'buyer013@example.com', '13800000013', 0, '中国', '吉林', '长春', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (56, 'buyer014', '', '买家014', 'buyer014@example.com', '13800000014', 1, '中国', '黑龙江', '哈尔滨', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (57, 'buyer015', '', '买家015', 'buyer015@example.com', '13800000015', 2, '中国', '山东', '青岛', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (58, 'buyer016', '', '买家016', 'buyer016@example.com', '13800000016', 1, '中国', '山西', '太原', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (59, 'buyer017', '', '买家017', 'buyer017@example.com', '13800000017', 2, '中国', '陕西', '西安', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (60, 'buyer018', '', '买家018', 'buyer018@example.com', '13800000018', 0, '中国', '云南', '昆明', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (61, 'buyer019', '', '买家019', 'buyer019@example.com', '13800000019', 1, '中国', '贵州', '贵阳', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (62, 'buyer020', '', '买家020', 'buyer020@example.com', '13800000020', 2, '中国', '广西', '南宁', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (63, 'buyer021', '', '买家021', 'buyer021@example.com', '13800000021', 1, '中国', '江西', '南昌', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (64, 'buyer022', '', '买家022', 'buyer022@example.com', '13800000022', 2, '中国', '福建', '厦门', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (65, 'buyer023', '', '买家023', 'buyer023@example.com', '13800000023', 0, '中国', '海南', '海口', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (66, 'buyer024', '', '买家024', 'buyer024@example.com', '13800000024', 1, '中国', '湖南', '长沙', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (67, 'buyer025', '', '买家025', 'buyer025@example.com', '13800000025', 2, '中国', '安徽', '合肥', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (68, 'buyer026', '', '买家026', 'buyer026@example.com', '13800000026', 1, '中国', '重庆', '重庆', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (69, 'buyer027', '', '买家027', 'buyer027@example.com', '13800000027', 2, '中国', '天津', '天津', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (70, 'buyer028', '', '买家028', 'buyer028@example.com', '13800000028', 0, '中国', '甘肃', '兰州', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (71, 'buyer029', '', '买家029', 'buyer029@example.com', '13800000029', 1, '中国', '内蒙古', '呼和浩特', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (72, 'buyer030', '', '买家030', 'buyer030@example.com', '13800000030', 2, '中国', '宁夏', '银川', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (73, 'seller001', '', '卖家001', 'seller001@example.com', '13900000001', 1, '中国', '江苏', '南京', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (74, 'seller002', '', '卖家002', 'seller002@example.com', '13900000002', 2, '中国', '上海', '上海', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (75, 'seller003', '', '卖家003', 'seller003@example.com', '13900000003', 0, '中国', '浙江', '杭州', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (76, 'seller004', '', '卖家004', 'seller004@example.com', '13900000004', 1, '中国', '广东', '深圳', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (77, 'seller005', '', '卖家005', 'seller005@example.com', '13900000005', 2, '中国', '北京', '北京', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (82, 'wx_oChGv7f6', NULL, '微微店铺', NULL, NULL, 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-09-04 16:54:32', '2025-09-05 14:06:07', 'oChGv7f62bqzp1lMhFEJE4SQVxGo', NULL, '/uploads/images/avatar/2025/10/31/ccdcc78825d2474da00793a5640316df.jpg', NULL, 0, NULL, '1111345659868', '/uploads/images/shop-background/2025/10/30/fd1e3d6073554a87828498ea9e66e0ad.jpg', 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (83, 'dev_admin', 'dev-login-placeholder', 'admin', NULL, NULL, 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-09-06 14:28:14', '2025-09-06 14:28:21', 'admin', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (84, 'wx_oChGv7as', '$2a$10$0S3Gv3Jvc2LMK7cLeYAutuLzLMlUyYOaGV4SBH1kaK5G2bzy79HUu', '妮妮', NULL, NULL, 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-09-06 15:10:04', '2025-09-15 16:18:18', 'oChGv7as_kUxdg7qtaHvOpIUXOg8', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (85, 'wx_oChGv7Z3', '$2a$10$0S3Gv3Jvc2LMK7cLeYAutuLzLMlUyYOaGV4SBH1kaK5G2bzy79HUu', '叶飞', '2067529637', '15735629946', 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-09-08 11:24:46', '2025-09-15 16:18:19', 'oChGv7Z3ORAfcnmRYVYkI5uOstX0', NULL, '/uploads/images/avatar/2025/10/27/65cbe22fa55c4d1abd3672f2da5853e3.png', NULL, 0, '15735629946', '我太帅了\n', 'https://cs-file-1314610277.cos.ap-nanjing.myqcloud.com/images/shop-background/a79bee39882741c185fd78e1cb51d51f.png', 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (86, 'wx_e9rXpF_0', NULL, '微信用户', NULL, NULL, 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-09-17 18:32:27', '2025-09-17 18:32:27', 'oChGv7beL0ghQyOh2EXTe9rXpF_0', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (87, 'wx_cdFskNGc', NULL, '微信用户', NULL, NULL, 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-09-17 20:25:40', '2025-09-17 20:25:40', 'oChGv7WrTDzuUlkzBJhkcdFskNGc', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (88, 'wx_cbjDFijI', NULL, '微信用户', NULL, NULL, 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-09-17 20:26:33', '2025-09-17 20:26:33', 'oChGv7RTk0yVggg3VObicbjDFijI', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (89, 'wx_f9TIJQ0A', NULL, '微信用户', NULL, NULL, 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-09-17 20:26:38', '2025-09-25 01:31:18', 'oChGv7WuEoq6hCLQfSVUf9TIJQ0A', NULL, NULL, NULL, 1, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (90, 'wx_0Z-6Q0PU', NULL, '微信用户', NULL, NULL, 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-09-17 20:30:46', '2025-09-17 20:30:46', 'oChGv7VdnnQrV7HP7PMf0Z-6Q0PU', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (91, 'wx_yuvF9gWc', NULL, '微信用户', NULL, NULL, 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-09-17 20:41:27', '2025-09-17 20:41:27', 'oChGv7T6qNC8aixaE0EWyuvF9gWc', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (92, 'wx_1mehN8Aw', NULL, '微信用户', NULL, NULL, 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-09-17 21:03:04', '2025-09-25 19:03:22', 'oChGv7R5FCdd3tlqU-Hr1mehN8Aw', NULL, NULL, NULL, 1, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (93, 'wx_0lxFBuBw', NULL, '微信用户', '45646454', NULL, 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-09-17 21:36:49', '2025-09-17 21:36:49', 'oChGv7X75ZTNbMcKrvRb0lxFBuBw', NULL, NULL, NULL, 0, NULL, '宋明明', NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (94, 'wx_d_1EFDPA', NULL, '微信用户', '3@qq.com', '13365986521', 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-09-17 22:34:58', '2025-11-10 23:36:43', 'oChGv7TI50iLrR871ca7d_1EFDPA', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (95, 'wx_s2i07xc8', NULL, '微信用户', '2@qq.com', '13498569865', 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-09-18 16:54:59', '2025-09-25 01:15:40', 'oChGv7Q5ZmzQ2vlW5tMas2i07xc8', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (96, '测试', '111111', '测试', '3443234234@qq.com', '15734562345', 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-09-22 01:36:09', '2025-09-22 02:04:51', '', NULL, '/uploads/2025/09/22/5013a7a2883a428ab2c3f07e2698afe0.jpg', NULL, 0, NULL, '测试', NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (97, '测试实施', '111111', '测试是', '3242546257@qq.com', '13524521245', 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-09-22 01:41:17', '2025-09-22 03:12:52', '', NULL, '/uploads/2025/09/22/5013a7a2883a428ab2c3f07e2698afe0.jpg', NULL, 1, NULL, 'ce', NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (102, 'dfdsfjjf', '1111111111', '测试申诉', '3242541524@qq.com', '13534562345', 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-09-22 18:37:11', '2025-09-22 18:37:11', '', NULL, '/uploads/2025/09/22/520300b79d5b4934ac9cb523fdc175a2.jpg', NULL, 0, NULL, 'ceshi', NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (174, 'wx_6Rl0kYOk', NULL, '微信用户', NULL, NULL, 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-09-26 22:47:49', '2025-09-26 22:47:49', 'oChGv7Ww3EF5jkLDxxFF6Rl0kYOk', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (175, 'wx_ugEdssH8', NULL, '微信用户', NULL, NULL, 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-10-07 10:57:24', '2025-10-07 10:57:24', 'oChGv7Z3KLgFkAFGQXWZugEdssH8', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (176, 'wx_ILT1LEAw', NULL, '微信用户', NULL, NULL, 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-10-09 01:45:33', '2025-10-30 01:44:20', 'oChGv7Uezpcb0kHL5XmwILT1LEAw', NULL, NULL, NULL, 1, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (177, 'wx_qCfvJAxU', NULL, '微信用户', NULL, NULL, 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-10-09 07:08:35', '2025-10-09 07:08:35', 'oChGv7Slo2hXnTY-GbqcqCfvJAxU', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (178, 'wx_B2u0dbsI', NULL, '微信用户', NULL, NULL, 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-10-09 07:19:52', '2025-10-09 07:19:52', 'oChGv7VAJUTDKCbi14ALB2u0dbsI', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (179, 'wx_nIzKSFCE', NULL, '微信用户', NULL, NULL, 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-10-09 09:00:03', '2025-10-09 09:00:03', 'oChGv7fNSF1cc8E2BvoRnIzKSFCE', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (180, 'wx_pdEhogVs', NULL, '微信用户', NULL, NULL, 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-10-09 14:30:45', '2025-10-09 14:30:45', 'oChGv7TzVnEMPGCtFA1DpdEhogVs', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (181, 'wx_wbk3K2RQ', NULL, '微信用户', NULL, NULL, 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-10-09 17:31:28', '2025-10-09 17:31:28', 'oChGv7VSpkCVceF0m571wbk3K2RQ', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (182, 'wx_jDB3z6w8', NULL, '微信用户', NULL, NULL, 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-10-09 18:06:42', '2025-10-09 18:06:42', 'oChGv7XDo8W4Z5B0nqcajDB3z6w8', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (183, 'wx_c-NPS6ig', NULL, '微信用户', NULL, NULL, 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-10-09 18:16:40', '2025-10-09 18:16:40', 'oChGv7fxV3g8H1CNm1HYc-NPS6ig', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (184, 'wx_ydXOhhK4', NULL, '微信用户', NULL, NULL, 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-10-09 19:52:14', '2025-10-09 19:52:14', 'oChGv7cz3sI1txX7hygjydXOhhK4', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (185, 'wx_gOshTFfc', NULL, '微信用户', NULL, NULL, 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-10-09 20:05:24', '2025-10-09 20:05:24', 'oChGv7RP-wsbAU4ATdTwgOshTFfc', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (186, 'wx_bY2dMgmg', NULL, '微信用户', NULL, NULL, 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-10-09 21:24:02', '2025-10-09 21:24:02', 'oChGv7Zk2l4p2LWyTWYfbY2dMgmg', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (187, 'wx_1N3tQDFM', NULL, '微信用户', NULL, NULL, 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-10-11 20:29:44', '2025-10-11 20:29:44', 'oChGv7fVKv1dpncQ6MGo1N3tQDFM', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (188, 'wx_goH2Fxs4', NULL, '微信用户', NULL, NULL, 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-10-11 21:40:22', '2025-10-11 21:40:22', 'oChGv7f4OJbWLDaF7o91goH2Fxs4', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (189, 'wx_nvQlP-Sc', NULL, '微信用户', NULL, NULL, 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-10-11 21:40:32', '2025-10-11 21:40:32', 'oChGv7QFgJcnNze2VcXonvQlP-Sc', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (190, 'wx_Nn39OYAA', NULL, '微信用户', NULL, NULL, 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-10-11 22:10:04', '2025-10-11 22:10:04', 'oChGv7XBY21oLYnptMKVNn39OYAA', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (191, 'wx_i6EIevHo', NULL, '微信用户', NULL, NULL, 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-10-12 00:19:18', '2025-10-12 00:19:18', 'oChGv7TCebgRyoyn1G93i6EIevHo', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (192, 'wx_1uql-mLQ', NULL, '微信用户', NULL, NULL, 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-10-12 02:40:29', '2025-10-12 02:40:29', 'oChGv7aV3y7l5Ri8UHR51uql-mLQ', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (193, 'wx_eFjPDzoE', NULL, '微信用户', NULL, '15645455656', 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-10-15 20:58:09', '2025-10-15 20:58:09', 'oChGv7f-5v6pwh3aCvameFjPDzoE', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (212, 'wx_fOJsFnYM', '$2a$10$0S3Gv3Jvc2LMK7cLeYAutuLzLMlUyYOaGV4SBH1kaK5G2bzy79HUu', '微信用户', NULL, '18131014701', 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-10-16 23:42:41', '2025-10-20 17:52:03', 'oChGv7ZKBjd6OIOwP33wfOJsFnYM', NULL, '/uploads/images/avatar/2025/10/21/0b21ebb0c6614d9db2a0dba35ff26653.png', NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (213, 'wx_lWr6LxxM', NULL, 'yyyy', NULL, NULL, 0, '', '', '', NULL, 1, 1, 11, '2025-10-31 01:27:48', 0, NULL, NULL, '2025-10-21 08:54:34', '2025-10-22 21:38:27', 'oChGv7WiDsmsnfF2bf-ElWr6LxxM', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (214, 'dev_h5_user', 'dev-login-placeholder', 'H5用户', NULL, NULL, 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-10-23 23:19:12', '2025-10-23 23:19:12', 'h5_user', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (215, 'wx_CLzWP3rg', NULL, '微信用户', NULL, NULL, 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-10-24 03:28:23', '2025-10-24 03:28:23', 'oChGv7RZVIlaIZfvgTjLCLzWP3rg', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (216, 'wx_1P-PweLw', NULL, '微信用户', NULL, NULL, 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-10-28 18:25:32', '2025-10-28 18:25:32', 'oChGv7RFzJL6VYMKmKF41P-PweLw', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (217, 'wx_76c8t-FI', '123456', '微信用户', NULL, NULL, 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-10-29 21:43:52', '2025-11-10 10:56:51', 'oChGv7SAUMbqaUQNXtsS76c8t-FI', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (218, 'wx_AMEqMBXg', '123456', '微信用户', NULL, NULL, 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-10-29 23:14:07', '2025-11-10 10:56:51', 'oChGv7bcNWqonpOGbKP3AMEqMBXg', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (226, 'wx_9x5y-IAs', '123456', '微信用户', NULL, NULL, 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-10-30 21:27:25', '2025-11-10 10:56:50', 'oChGv7ZNADWGCgUjOFtl9x5y-IAs', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (228, 'wx_G_1nr-jU', '123456', '微信用户', NULL, NULL, 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-11-03 20:03:13', '2025-11-10 10:56:50', 'oChGv7cB5ZRSmYvt-EbDG_1nr-jU', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (229, 'wx_kLGlQakM', '123456', '微信用户', NULL, NULL, 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-11-03 20:03:31', '2025-11-10 10:56:50', 'oChGv7YTbd_1e640uWx0kLGlQakM', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (230, 'wx_baUyp-Nw', '123456', '微信用户', NULL, NULL, 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-11-03 21:40:06', '2025-11-10 10:56:50', 'oChGv7Q3sjhnfMiJcQkfbaUyp-Nw', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (231, 'wx_WfIA2Qpc', '123456', '微信用户', NULL, NULL, 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-11-04 16:26:22', '2025-11-10 10:56:50', 'oChGv7bzq9hIEfKi5T0lWfIA2Qpc', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (232, 'wx_adwG2c1o', '123456', '微信用户', NULL, NULL, 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-11-04 18:01:41', '2025-11-10 10:56:50', 'oChGv7flTiUYCor99oYFadwG2c1o', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (233, 'wx_Wr7Ip4mk', '123456', '微信用户', NULL, NULL, 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-11-04 18:58:36', '2025-11-10 10:56:50', 'oChGv7bwEiOEyj2fU2AJWr7Ip4mk', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (234, 'wx_ctPub3VI', '123456', '微信用户', NULL, NULL, 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-11-04 19:09:22', '2025-11-10 10:56:50', 'oChGv7YW5nmWQ844d7oVctPub3VI', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (235, 'wx_2HqEsfWQ', '123456', '微信用户', NULL, NULL, 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-11-04 21:11:17', '2025-11-10 10:56:50', 'oChGv7W15reB18PQBapt2HqEsfWQ', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (236, 'wx_oTilrXD4', '123456', '微信用户', NULL, NULL, 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-11-05 01:46:00', '2025-11-10 10:56:50', 'oChGv7b9SX6fcIXUfQiooTilrXD4', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (237, 'wx_rqcMVTEM', '123456', '微信用户', NULL, NULL, 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-11-05 19:34:01', '2025-11-10 10:56:50', 'oChGv7czCvdr4PqX3uXVrqcMVTEM', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (238, 'wx_oH8BYk4w', '123456', '微信用户', NULL, NULL, 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-11-05 19:50:09', '2025-11-10 10:56:50', 'oChGv7Tuoy4Ss8QKfJSMoH8BYk4w', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (239, 'wx_n-GbDMmY', '123456', '微信用户', NULL, NULL, 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-11-05 20:12:34', '2025-11-10 10:56:49', 'oChGv7Wvff2ATyb2pF78n-GbDMmY', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (240, 'wx_vXNBNcKo', '123456', '微信用户', NULL, NULL, 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-11-05 23:13:10', '2025-11-10 10:56:49', 'oChGv7RCquBsOeCyF6SxvXNBNcKo', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (241, 'wx_0EfD95pY', '123456', '微信用户', NULL, NULL, 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-11-05 23:26:47', '2025-11-10 10:56:49', 'oChGv7eUjlsLrweaIx_Z0EfD95pY', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (242, 'wx_o3p_0wU4', '123456', '微信用户', NULL, NULL, 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-11-05 23:30:09', '2025-11-10 10:56:49', 'oChGv7QlNnZcHPmxYYVHo3p_0wU4', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (243, 'wx_J5dglFds', '123456', '微信用户', '12312@qq.com', '18212312411', 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-11-06 21:40:28', '2025-11-10 23:37:32', 'oChGv7XmAki4F733Y9YaJ5dglFds', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (244, 'wx_zURhZluY', '123456', '微信用户', NULL, NULL, 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-11-08 17:45:45', '2025-11-10 10:56:41', 'oChGv7T9ZMiX6YlDOI6UzURhZluY', NULL, '/uploads/images/avatar/2025/11/08/90d800b465534767a741daf03c0ced17.jpeg', NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (245, '广告位招租', '123', '微信用户', '123123', '18212312412', 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-11-11 00:38:21', '2025-11-11 00:39:21', 'oChGv7T9ZMiX6YlDOI6UzURhZluY', NULL, '/uploads/images/avatar/2025/11/08/90d800b465534767a741daf03c0ced17.jpeg', NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (246, 'wx_CSftdk2k', NULL, '微信用户', NULL, '13526651696', 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-11-16 13:23:19', '2025-11-16 13:23:19', 'oChGv7e1DPqN-hnHQTj-CSftdk2k', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);
INSERT INTO `sys_user` VALUES (247, 'wx_xKyNejuQ', NULL, '微信用户', NULL, NULL, 0, '', '', '', NULL, 1, 0, NULL, NULL, 0, NULL, NULL, '2025-12-05 11:14:48', '2025-12-05 11:14:48', 'oChGv7XkPHN2WCTI_2jcxKyNejuQ', NULL, NULL, NULL, 0, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, NULL);

-- ----------------------------
-- Table structure for sys_user_address
-- ----------------------------
DROP TABLE IF EXISTS `sys_user_address`;
CREATE TABLE `sys_user_address`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `name` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `phone` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `province` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL,
  `city` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL,
  `area` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL,
  `address` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `is_default` tinyint NULL DEFAULT 0,
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted` tinyint NULL DEFAULT 0,
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 28 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '用户地址表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of sys_user_address
-- ----------------------------
INSERT INTO `sys_user_address` VALUES (1, 8, '张三', '13800000001', '江苏省', '南京市', '鼓楼区', '中央路100号', 1, '2025-09-01 22:05:09', '2025-09-01 22:05:09', 0);
INSERT INTO `sys_user_address` VALUES (2, 8, '李四', '13800000001', '江苏省', '南京市', '玄武区', '珠江路200号', 0, '2025-09-01 22:05:09', '2025-09-01 22:05:09', 0);
INSERT INTO `sys_user_address` VALUES (3, 2, '张三', '13800000001', '江苏省', '南京市', '玄武区', '珠江路100号', 1, '2025-09-02 12:13:50', '2025-09-02 12:13:50', 0);
INSERT INTO `sys_user_address` VALUES (4, 2, '张三', '13800000001', '江苏省', '南京市', '鼓楼区', '中山北路200号', 0, '2025-09-02 12:13:50', '2025-09-02 12:13:50', 0);
INSERT INTO `sys_user_address` VALUES (5, 3, '李四', '13800000002', '江苏省', '苏州市', '姑苏区', '观前街8号', 1, '2025-09-02 12:13:50', '2025-09-02 12:13:50', 0);
INSERT INTO `sys_user_address` VALUES (6, 4, '王五', '13800000003', '上海市', '上海市', '浦东新区', '陆家嘴环路1000号', 1, '2025-09-02 12:13:50', '2025-09-02 12:13:50', 0);
INSERT INTO `sys_user_address` VALUES (7, 5, '赵六', '13800000004', '浙江省', '杭州市', '西湖区', '文三路88号', 1, '2025-09-02 12:13:50', '2025-09-02 12:13:50', 0);
INSERT INTO `sys_user_address` VALUES (8, 82, '11', '11', '北京市', '市辖区', '北京市', '11', 0, '2025-09-04 18:29:41', '2025-10-25 03:07:55', 0);
INSERT INTO `sys_user_address` VALUES (9, 94, '张三', '15186254123', '新疆维吾尔自治区', '乌鲁木齐市', '新市区', '小西沟123', 1, '2025-09-30 14:49:36', '2025-09-30 17:36:08', 0);
INSERT INTO `sys_user_address` VALUES (10, 94, '啥', '15160958201', '甘肃省', '天水市', '甘谷县', '八里湾镇马耳峪下面自然村', 0, '2025-09-30 16:42:36', '2025-09-30 17:35:58', 1);
INSERT INTO `sys_user_address` VALUES (11, 94, '啥', '15160958201', '甘肃省', '天水市', '甘谷县', '八里湾镇马耳峪下面自然村', 0, '2025-09-30 17:30:26', '2025-09-30 17:36:02', 1);
INSERT INTO `sys_user_address` VALUES (12, 94, '啥', '15160958201', '甘肃省', '天水市', '甘谷县', '八里湾镇马耳峪下面自然村', 1, '2025-09-30 17:33:13', '2025-09-30 17:36:15', 1);
INSERT INTO `sys_user_address` VALUES (13, 94, '啥', '15160958201', '甘肃省', '天水市', '甘谷县', '八里湾镇马耳峪下面自然村', 0, '2025-09-30 17:36:04', '2025-09-30 17:36:04', 0);
INSERT INTO `sys_user_address` VALUES (14, 82, '杨帅帅', '15699217668', '新疆维吾尔自治区', '乌鲁木齐市', '乌鲁木齐县', '南河路南三巷附近南苑生态小区3期', 0, '2025-10-07 12:05:18', '2025-10-07 12:05:43', 1);
INSERT INTO `sys_user_address` VALUES (15, 85, '炸怀镇112', '13456982541', '北京市', '市辖区', '丰台区', '大大实打实8', 0, '2025-10-19 13:30:44', '2025-12-17 16:53:45', 0);
INSERT INTO `sys_user_address` VALUES (16, 82, '', '', '辽宁省', '沈阳市', '和平区', '11', 0, '2025-10-20 02:32:19', '2025-10-20 02:32:19', 0);
INSERT INTO `sys_user_address` VALUES (17, 85, 'ggfg', '13890238765', '北京市', '市辖区', '朝阳区', '', 1, '2025-10-20 21:12:19', '2025-12-15 16:27:10', 0);
INSERT INTO `sys_user_address` VALUES (18, 212, '问问', '1816161661', '北京市', '市辖区', '东城区', '我去恶趣味', 0, '2025-10-21 18:14:54', '2025-10-21 23:56:35', 0);
INSERT INTO `sys_user_address` VALUES (19, 212, '发的是多少', '23123123', '北京市', '市辖区', '东城区', '3大撒大撒', 1, '2025-10-21 23:18:22', '2025-10-21 23:36:40', 0);
INSERT INTO `sys_user_address` VALUES (20, 82, '杨帅帅', '15699217668', '新疆维吾尔自治区', '乌鲁木齐市', '乌鲁木齐县', '南河路南三巷附近南苑生态小区3期', 1, '2025-10-24 23:51:14', '2025-10-27 23:04:03', 1);
INSERT INTO `sys_user_address` VALUES (21, 213, '测试', '17788889999', '北京市', '市辖区', '东城区', '1', 1, '2025-10-26 15:26:10', '2025-10-26 15:28:08', 1);
INSERT INTO `sys_user_address` VALUES (22, 82, '杨帅帅', '15699217668', '新疆维吾尔自治区', '乌鲁木齐市', '乌鲁木齐县', '南河路南三巷附近南苑生态小区3期', 0, '2025-11-01 19:48:08', '2025-11-11 07:20:04', 1);
INSERT INTO `sys_user_address` VALUES (23, 235, '啦啦', '13255807781', '北京市', '北京市', '东城区', '体育馆路街道把', 1, '2025-11-04 21:24:12', '2025-11-04 21:24:12', 0);
INSERT INTO `sys_user_address` VALUES (24, 236, '', '', '', '', '', '', 1, '2025-11-05 21:22:53', '2025-11-05 21:22:53', 0);
INSERT INTO `sys_user_address` VALUES (25, 234, '谢孟洋', '15670370320', '河南省', '平顶山市', '湛河区', '铁北街3号院', 1, '2025-11-06 21:29:13', '2025-11-06 21:29:13', 0);
INSERT INTO `sys_user_address` VALUES (26, 85, '收货人', '13800000000', '', '', '', '', 0, '2025-12-13 14:13:07', '2025-12-13 20:52:11', 1);
INSERT INTO `sys_user_address` VALUES (27, 85, '收货人', '13800000000', '', '', '', '', 0, '2025-12-13 20:52:29', '2025-12-13 21:04:07', 1);

-- ----------------------------
-- Table structure for sys_user_auth
-- ----------------------------
DROP TABLE IF EXISTS `sys_user_auth`;
CREATE TABLE `sys_user_auth`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `auth_type` tinyint(1) NOT NULL COMMENT '认证类型：1-个人认证，2-企业认证',
  `real_name` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '真实姓名',
  `id_card` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '身份证号',
  `company_name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '企业名称',
  `business_license` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '营业执照URL',
  `auth_status` tinyint(1) NULL DEFAULT 0 COMMENT '认证状态：0-待审核，1-已通过，2-已拒绝',
  `auth_time` datetime NULL DEFAULT NULL COMMENT '认证通过时间',
  `reject_reason` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '拒绝原因',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_auth_status`(`auth_status` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '用户认证表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of sys_user_auth
-- ----------------------------

-- ----------------------------
-- Table structure for sys_user_pref
-- ----------------------------
DROP TABLE IF EXISTS `sys_user_pref`;
CREATE TABLE `sys_user_pref`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL,
  `view_mode` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'buy' COMMENT 'buy/sell',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `pref_json` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL,
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_user_id`(`user_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '用户偏好' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of sys_user_pref
-- ----------------------------

-- ----------------------------
-- Table structure for sys_user_role
-- ----------------------------
DROP TABLE IF EXISTS `sys_user_role`;
CREATE TABLE `sys_user_role`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `role_id` bigint NOT NULL COMMENT '角色ID',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_user_role`(`user_id` ASC, `role_id` ASC) USING BTREE,
  INDEX `idx_role_id`(`role_id` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '用户角色关联表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of sys_user_role
-- ----------------------------

-- ----------------------------
-- Table structure for system_config
-- ----------------------------
DROP TABLE IF EXISTS `system_config`;
CREATE TABLE `system_config`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `group_data` int NULL DEFAULT NULL COMMENT '分组',
  `name` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '配置名称',
  `config_key` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '配置键',
  `config_value` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL COMMENT '配置值',
  `config_desc` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '配置描述',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_config_key`(`config_key` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 94 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '系统配置表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of system_config
-- ----------------------------
INSERT INTO `system_config` VALUES (1, 3, '官网配置_网站名称', 'website_name', 'dfhgsd', '官网配置_网站名称', '2025-08-26 19:26:40', '2025-10-01 14:05:02');
INSERT INTO `system_config` VALUES (2, 3, '官网配置_网站描述', 'website_describe', 'dfghfgh', '官网配置_网站描述', '2025-08-26 19:26:40', '2025-10-01 14:05:02');
INSERT INTO `system_config` VALUES (3, NULL, '默认头像', 'default_avatar', '/static/images/default-avatar.png', '默认头像', '2025-08-26 19:26:40', '2025-10-01 00:47:31');
INSERT INTO `system_config` VALUES (4, NULL, '商品最大图片数量', 'max_product_images', '9', '商品最大图片数量', '2025-08-26 19:26:40', '2025-10-01 00:47:31');
INSERT INTO `system_config` VALUES (5, NULL, '动态最大图片数量', 'max_dynamic_images', '6', '动态最大图片数量', '2025-08-26 19:26:40', '2025-10-01 00:47:31');
INSERT INTO `system_config` VALUES (6, 3, '官网配置_网站简称', 'website_abbreviation', 'dfhdsf', '官网配置_网站简称', '2025-10-01 00:47:31', '2025-10-01 14:05:02');
INSERT INTO `system_config` VALUES (7, 3, '官网配置_logo', 'website_logo', 'http://localhost:9999/api/files/images/2025/10/03/1f161c258e904f0cbd6ac3d76a92a048.jpg', '官网配置_', '2025-10-01 00:47:31', '2025-10-01 14:05:02');
INSERT INTO `system_config` VALUES (8, 3, '官网配置_浏览小图标', 'website_favicon', 'http://localhost:9999/api/files/images/2025/10/03/0e7e20fd26394c3eaf07fd9c926a175a.jpg', '官网配置_浏览小图标', '2025-10-01 00:47:31', '2025-10-01 14:05:02');
INSERT INTO `system_config` VALUES (9, 3, '官网配置_关键词', 'website_keyword', 'dfjdfgj', '官网配置_关键词', '2025-10-01 00:47:31', '2025-10-01 14:05:03');
INSERT INTO `system_config` VALUES (10, 3, '官网配置_站点开关', 'website_is_open', 'close', '官网配置_站点开关', '2025-10-01 00:47:31', '2025-10-01 14:05:02');
INSERT INTO `system_config` VALUES (11, 3, '官网配置_站点关闭提示', 'website_close_tips', 'gfdhjkfghj', '官网配置_站点关闭提示', '2025-10-01 00:47:31', '2025-10-01 14:05:03');
INSERT INTO `system_config` VALUES (12, 3, '官网配置_版权所有', 'website_copyright', 'dfgjdf', '官网配置_版权所有', '2025-10-01 00:47:31', '2025-10-01 14:05:02');
INSERT INTO `system_config` VALUES (13, 3, '官网配置_ICP备案号', 'website_icp', 'dfjdfgh', '官网配置_ICP备案号', '2025-10-01 00:47:31', '2025-10-01 14:05:02');
INSERT INTO `system_config` VALUES (14, 3, '官网配置_公安备案号', 'website_police', 'dfghjdfgh', '官网配置_公安备案号', '2025-10-01 00:47:31', '2025-10-01 14:05:03');
INSERT INTO `system_config` VALUES (15, 3, '官网配置_ICP经营许可证号', 'website_oprate', 'dfgghjgdfghj', '官网配置_ICP经营许可证号', '2025-10-01 00:47:31', '2025-10-01 14:05:02');
INSERT INTO `system_config` VALUES (16, 3, '官网配置_百度统计ID(32位)', 'website_statistics', 'dfhjdfhjfd', '官网配置_百度统计ID(32位)', '2025-10-01 00:47:31', '2025-10-01 14:05:02');
INSERT INTO `system_config` VALUES (17, 4, '用户端操作日志_是否启用', 'log_user_operation_enabled', '1', '用户端操作日志_是否启用', '2025-10-01 00:47:31', '2025-10-01 13:48:19');
INSERT INTO `system_config` VALUES (18, 4, '用户端操作日志_存储天数', 'log_user_operation_store_days', '3', '用户端操作日志_存储天数', '2025-10-01 00:47:31', '2025-10-01 13:48:20');
INSERT INTO `system_config` VALUES (19, 4, '用户端操作日志_记录ip', 'log_user_operation_record_ip', '1', '用户端操作日志_记录ip', '2025-10-01 00:47:31', '2025-10-01 13:48:20');
INSERT INTO `system_config` VALUES (20, 4, '用户端操作日志_记录设备信息', 'log_user_operation_record_device', '1', '用户端操作日志_记录设备信息', '2025-10-01 00:47:32', '2025-10-01 13:48:19');
INSERT INTO `system_config` VALUES (21, 4, '用户端操作日志_记录操作类型', 'log_user_operation_record_types', '[\"login\",\"password\",\"order\",\"payment\",\"profile\"]', '用户端操作日志_记录操作类型', '2025-10-01 00:47:32', '2025-10-01 13:48:20');
INSERT INTO `system_config` VALUES (22, 4, '管理端操作日志_是否启用', 'log_admin_operation_enabled', '1', '管理端操作日志_是否启用', '2025-10-01 00:47:32', '2025-10-01 13:48:20');
INSERT INTO `system_config` VALUES (23, 4, '管理端操作日志_存储天数', 'log_admin_operation_store_days', '20', '管理端操作日志_存储天数', '2025-10-01 00:47:32', '2025-10-01 13:48:19');
INSERT INTO `system_config` VALUES (24, 4, '管理端操作日志_记录ip', 'log_admin_operation_record_ip', '1', '管理端操作日志_记录ip', '2025-10-01 00:47:32', '2025-10-01 13:48:20');
INSERT INTO `system_config` VALUES (25, 4, '管理端操作日志_记录设备信息', 'log_admin_operation_record_device', '1', '管理端操作日志_记录设备信息', '2025-10-01 00:47:32', '2025-10-01 13:48:21');
INSERT INTO `system_config` VALUES (26, 4, '管理端操作日志_记录操作类型', 'log_admin_operation_record_types', '[\"login\",\"withdrawal\"]', '管理端操作日志_记录操作类型', '2025-10-01 00:47:32', '2025-10-01 13:48:21');
INSERT INTO `system_config` VALUES (27, 4, '用户端异常日志_是否启用', 'log_user_exception_enabled', '1', '用户端异常日志_是否启用', '2025-10-01 00:47:32', '2025-10-01 13:48:20');
INSERT INTO `system_config` VALUES (28, 4, '用户端异常日志_存储天数', 'log_user_exception_store_days', '100', '用户端异常日志_存储天数', '2025-10-01 00:47:32', '2025-10-01 13:48:20');
INSERT INTO `system_config` VALUES (29, 4, '用户端异常日志_记录详情信息', 'log_user_exception_record_detail', '1', '用户端异常日志_记录详情信息', '2025-10-01 00:47:32', '2025-10-01 13:48:20');
INSERT INTO `system_config` VALUES (30, 4, '用户端异常日志_异常类型', 'log_user_exception_types', '[\"payment\",\"order\"]', '用户端异常日志_异常类型', '2025-10-01 00:47:32', '2025-10-01 13:48:20');
INSERT INTO `system_config` VALUES (31, 4, '用户端异常日志_异常通知', 'log_user_exception_notification_enabled', '1', '用户端异常日志_异常通知', '2025-10-01 00:47:32', '2025-10-01 13:48:20');
INSERT INTO `system_config` VALUES (32, 4, '用户端异常日志_接收邮箱', 'log_user_exception_notification_email', NULL, '用户端异常日志_接收邮箱', '2025-10-01 00:47:32', '2025-10-01 13:48:20');
INSERT INTO `system_config` VALUES (33, 4, '用户端异常日志_通知级别', 'log_user_exception_notification_level', 'all', '用户端异常日志_通知级别', '2025-10-01 00:47:32', '2025-10-01 13:48:20');
INSERT INTO `system_config` VALUES (34, 4, '管理端异常日志_是否启用', 'log_admin_exception_enabled', '1', '管理端异常日志_是否启用', '2025-10-01 00:47:32', '2025-10-01 13:48:20');
INSERT INTO `system_config` VALUES (35, 4, '管理端异常日志_存储天数', 'log_admin_exception_store_days', '60', '管理端异常日志_存储天数', '2025-10-01 00:47:32', '2025-10-01 13:48:20');
INSERT INTO `system_config` VALUES (36, 4, '管理端异常日志_记录ip', 'log_admin_exception_record_ip', '1', '管理端异常日志_记录ip', '2025-10-01 00:47:32', '2025-10-01 13:48:21');
INSERT INTO `system_config` VALUES (37, 4, '管理端异常日志_异常类型', 'log_admin_exception_types', '[\"login\"]', '管理端异常日志_异常类型', '2025-10-01 00:47:32', '2025-10-01 13:48:20');
INSERT INTO `system_config` VALUES (38, 4, '管理端异常日志_安全告警', 'log_admin_exception_security_alert_enabled', '1', '管理端异常日志_安全告警', '2025-10-01 00:47:32', '2025-10-01 13:48:21');
INSERT INTO `system_config` VALUES (39, 4, '管理端异常日志_告警条件', 'log_admin_exception_security_alert_conditions', '[\"multipleLoginFailure\"]', '管理端异常日志_告警条件', '2025-10-01 00:47:32', '2025-10-01 13:48:20');
INSERT INTO `system_config` VALUES (40, 4, '管理端异常日志_登陆失败阈值', 'log_admin_exception_security_alert_login_failure_threshold', '8', '管理端异常日志_登陆失败阈值', '2025-10-01 00:47:32', '2025-10-01 13:48:20');
INSERT INTO `system_config` VALUES (41, 4, '管理端异常日志_告警接收方式', 'log_admin_exception_security_alert_methods', '[\"sms\"]', '管理端异常日志_告警接收方式', '2025-10-01 00:47:32', '2025-10-01 13:48:20');
INSERT INTO `system_config` VALUES (42, 4, '管理端异常日志_接收邮箱', 'log_admin_exception_security_alert_email', '555@qq.com', '管理端异常日志_接收邮箱', '2025-10-01 00:47:32', '2025-10-01 13:48:20');
INSERT INTO `system_config` VALUES (43, 4, '管理端异常日志_接收手机', 'log_admin_exception_security_alert_phone', '13369459895', '管理端异常日志_接收手机', '2025-10-01 00:47:32', '2025-10-01 13:48:19');
INSERT INTO `system_config` VALUES (44, 5, '基础设置_默认支付方式', 'base_setting_default_method', '0', '基础设置_默认支付方式', '2025-10-01 00:47:32', '2025-10-01 00:49:33');
INSERT INTO `system_config` VALUES (45, 5, '基础设置_支付超时时间', 'base_setting_pay_timeout', '30', '基础设置_支付超时时间', '2025-10-01 00:47:32', '2025-10-01 00:49:33');
INSERT INTO `system_config` VALUES (46, 5, '基础设置_允许的支付方式', 'base_setting_pay_method', '[\"wechat\"]', '基础设置_允许的支付方式', '2025-10-01 00:47:33', '2025-10-01 00:49:33');
INSERT INTO `system_config` VALUES (47, 5, '基础设置_会员购买折扣', 'base_setting_discount', '0.1', '基础设置_会员购买折扣', '2025-10-01 00:47:33', '2025-10-01 00:49:33');
INSERT INTO `system_config` VALUES (48, 5, '基础设置_订单自动关闭', 'base_setting_order_on', '0', '基础设置_订单自动关闭', '2025-10-01 00:47:33', '2025-10-01 12:33:30');
INSERT INTO `system_config` VALUES (49, 5, '微信支付配置_商户号', 'wechat_pay_config_code', '234562346', '微信支付配置_商户号', '2025-10-01 00:47:33', '2025-10-01 11:41:38');
INSERT INTO `system_config` VALUES (50, 5, '微信支付配置_APPID', 'wechat_pay_config_appid', 'fhjdgjdfgj', '微信支付配置_APPID', '2025-10-01 00:47:33', '2025-10-01 00:49:32');
INSERT INTO `system_config` VALUES (51, 5, '微信支付配置_API密匙', 'wechat_pay_config_api_key', 'dfghjkfghkfghkfhjkfghjk', '微信支付配置_API密匙', '2025-10-01 00:47:33', '2025-10-01 00:49:32');
INSERT INTO `system_config` VALUES (52, 5, '微信支付配置_api证书', 'wechat_pay_config_api_ssl', '', '微信支付配置_api证书', '2025-10-01 00:47:33', '2025-10-01 00:49:32');
INSERT INTO `system_config` VALUES (53, 5, '微信支付配置_接口模式', 'wechat_pay_config_interface_mode', '0', '微信支付配置_接口模式', '2025-10-01 00:47:33', '2025-10-01 00:49:32');
INSERT INTO `system_config` VALUES (54, 5, '优惠活动_首次购买折扣开关', 'promotion_first_status', '1', '优惠活动_首次购买折扣开关', '2025-10-01 00:47:33', '2025-10-01 00:49:32');
INSERT INTO `system_config` VALUES (55, 5, '优惠活动_首次购买折扣', 'promotion_first_discount', '0.1', '优惠活动_首次购买折扣', '2025-10-01 00:47:33', '2025-10-01 00:49:33');
INSERT INTO `system_config` VALUES (56, 5, '优惠活动_限时折扣', 'promotion_limit_discount', '1', '优惠活动_限时折扣', '2025-10-01 00:47:33', '2025-10-01 00:49:32');
INSERT INTO `system_config` VALUES (57, 5, '优惠活动_推荐奖励', 'promotion_bonus', '1', '优惠活动_推荐奖励', '2025-10-01 00:47:33', '2025-10-01 00:49:32');
INSERT INTO `system_config` VALUES (58, 5, '优惠活动_推荐人奖励', 'promotion_person_bonus', '25', '优惠活动_推荐人奖励', '2025-10-01 00:47:33', '2025-10-01 00:49:32');
INSERT INTO `system_config` VALUES (59, 5, '优惠活动_被推荐人折扣', 'promotion_discount', '1', '优惠活动_被推荐人折扣', '2025-10-01 00:47:33', '2025-10-01 00:49:32');
INSERT INTO `system_config` VALUES (60, 6, '返佣规则设置_最低提现金额', 'rebate_rule_setting_min_amount', '125', '返佣规则设置_最低提现金额', '2025-10-01 00:47:33', '2025-10-01 00:49:32');
INSERT INTO `system_config` VALUES (61, 6, '返佣规则设置_返佣结算周期', 'rebate_rule_setting_billing_cycle', '0', '返佣规则设置_返佣结算周期', '2025-10-01 00:47:33', '2025-10-01 10:29:57');
INSERT INTO `system_config` VALUES (62, 6, '返佣规则设置_有效期', 'rebate_rule_setting_validity', '12', '返佣规则设置_有效期', '2025-10-01 00:47:33', '2025-10-01 00:49:33');
INSERT INTO `system_config` VALUES (63, 6, '返佣规则设置_佣金冻结时间', 'rebate_rule_setting_freeze_time', '90', '返佣规则设置_佣金冻结时间', '2025-10-01 00:47:33', '2025-10-01 00:49:33');
INSERT INTO `system_config` VALUES (64, 6, '返佣规则设置_邀请人是否必须为会员', 'rebate_rule_setting_is_member', 'true', '返佣规则设置_邀请人是否必须为会员', '2025-10-01 00:47:33', '2025-10-01 10:28:54');
INSERT INTO `system_config` VALUES (65, 6, '返佣规则设置_邀请人数上限', 'rebate_rule_setting_upper_limit', '3', '返佣规则设置_邀请人数上限', '2025-10-01 00:47:33', '2025-10-01 00:49:33');
INSERT INTO `system_config` VALUES (66, 6, '多级返佣设置_启用多级返佣开关', 'multi_level_commission_setting_status', 'true', '多级返佣设置_启用多级返佣开关', '2025-10-01 00:47:33', '2025-10-01 10:28:54');
INSERT INTO `system_config` VALUES (67, 6, '多级返佣设置_二级返佣比例', 'multi_level_commission_setting_two', '100', '多级返佣设置_二级返佣比例', '2025-10-01 00:47:33', '2025-10-01 00:49:33');
INSERT INTO `system_config` VALUES (68, 6, '多级返佣设置_三级返佣比例', 'multi_level_commission_setting_three', '100', '多级返佣设置_三级返佣比例', '2025-10-01 00:47:33', '2025-10-01 00:49:32');
INSERT INTO `system_config` VALUES (69, 6, '推荐返佣状态', 'rebate_status', '0', '推荐返佣状态', '2025-10-01 01:17:06', '2025-10-01 01:18:39');
INSERT INTO `system_config` VALUES (70, 5, '基础设置_代理商购买折扣', 'base_setting_dls_discount', '0.2', '基础设置_代理商购买折扣', '2025-10-01 11:39:55', '2025-10-01 11:39:55');
INSERT INTO `system_config` VALUES (85, 5, '优惠活动_折扣力度', 'promotion_discount_intensity', '0.23', '优惠活动_折扣力度', '2025-10-01 12:22:30', '2025-10-01 13:09:22');
INSERT INTO `system_config` VALUES (86, 5, '优惠活动_开始时间', 'promotion_discount_start_time', '2025-10-29T16:00:00.000Z', '优惠活动_开始时间', '2025-10-01 13:09:22', '2025-10-01 13:09:22');
INSERT INTO `system_config` VALUES (87, 5, '优惠活动_结束时间', 'promotion_discount_end_time', '2025-11-07T16:00:00.000Z', '优惠活动_结束时间', '2025-10-01 13:09:22', '2025-10-01 13:09:22');
INSERT INTO `system_config` VALUES (88, 4, '用户端异常日志_异常通知方式', 'log_user_exception_notification_methods', '[\"email\"]', '用户端异常日志_异常通知方式', '2025-10-01 13:42:06', '2025-10-01 13:48:19');
INSERT INTO `system_config` VALUES (89, 7, '提现设置_最低提现金额', 'withdrawal_settings_min_amount', '102', '提现设置_最低体现金额', '2025-10-01 20:52:34', '2025-10-01 20:52:34');
INSERT INTO `system_config` VALUES (90, 7, '提现设置_处理时间', 'withdrawal_settings_make_time', '34', '提现设置_处理时间', '2025-10-01 20:52:34', '2025-10-01 20:52:34');
INSERT INTO `system_config` VALUES (91, 7, '提现设置_提现手续费', 'withdrawal_settings_handling_fee', '0.05', '提现设置_提现手续费', '2025-10-01 20:52:34', '2025-10-01 20:52:34');
INSERT INTO `system_config` VALUES (92, 7, '提现设置_下级提现返佣比例', 'withdrawal_settings_lower_level_rebate_ratio', '0.65', '提现设置_下级提现返佣比例', '2025-10-01 20:52:34', '2025-10-01 23:53:38');
INSERT INTO `system_config` VALUES (93, 7, '启用代理商功能', 'enable_agent_function', '1', '启用代理商功能', '2025-10-01 23:53:38', '2025-10-01 23:53:38');

-- ----------------------------
-- Table structure for transaction_record
-- ----------------------------
DROP TABLE IF EXISTS `transaction_record`;
CREATE TABLE `transaction_record`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `transaction_no` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '交易流水号',
  `transaction_type` tinyint(1) NOT NULL COMMENT '交易类型：1-充值，2-提现，3-收入，4-支出，5-退款',
  `amount` decimal(12, 2) NOT NULL COMMENT '交易金额',
  `balance` decimal(12, 2) NOT NULL COMMENT '交易后余额',
  `description` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '交易描述',
  `related_id` bigint NULL DEFAULT NULL COMMENT '关联ID（订单ID等）',
  `status` tinyint(1) NULL DEFAULT 1 COMMENT '状态：0-处理中，1-成功，2-失败',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `account_type` int NULL DEFAULT NULL COMMENT '1-自营账户，2-佣金账户',
  `business_type` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '业务类型：1-商品销售，2-佣金收入，3-充值，4-提现，5-退款，6-其他',
  `before_balance_cent` decimal(12, 2) NULL DEFAULT NULL COMMENT '交易前余额',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_transaction_no`(`transaction_no` ASC) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_transaction_type`(`transaction_type` ASC) USING BTREE,
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '交易记录表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of transaction_record
-- ----------------------------

-- ----------------------------
-- Table structure for user_address
-- ----------------------------
DROP TABLE IF EXISTS `user_address`;
CREATE TABLE `user_address`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '地址ID，主键',
  `user_id` bigint NOT NULL COMMENT '用户ID，关联用户表',
  `name` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '收件人姓名',
  `phone` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '联系电话',
  `province` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '省份',
  `city` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '城市',
  `area` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '区/县',
  `address` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '详细地址（门牌号等）',
  `is_default` tinyint(1) NOT NULL DEFAULT 0 COMMENT '是否默认地址：0-否，1-是',
  `created_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE COMMENT '用户ID索引，用于查询用户的所有地址',
  INDEX `idx_user_default`(`user_id` ASC, `is_default` ASC) USING BTREE COMMENT '用户默认地址索引，加速查询默认地址'
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '用户地址管理表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of user_address
-- ----------------------------

-- ----------------------------
-- Table structure for user_album
-- ----------------------------
DROP TABLE IF EXISTS `user_album`;
CREATE TABLE `user_album`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `photo_url` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '照片URL',
  `photo_type` tinyint NULL DEFAULT 1 COMMENT '照片类型：1=普通照片，2=封面照片',
  `sort_order` int NULL DEFAULT 0 COMMENT '排序顺序',
  `title` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '相册标题',
  `cover_image` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '封面图片',
  `images` json NULL COMMENT '图片列表',
  `description` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '描述',
  `is_public` tinyint NULL DEFAULT 1 COMMENT '是否公开:1是0否',
  `view_count` int NULL DEFAULT 0 COMMENT '浏览次数',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` tinyint NULL DEFAULT 0 COMMENT '逻辑删除：0=正常，1=已删除',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_sort_order`(`sort_order` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '用户相册表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of user_album
-- ----------------------------

-- ----------------------------
-- Table structure for user_bank_card
-- ----------------------------
DROP TABLE IF EXISTS `user_bank_card`;
CREATE TABLE `user_bank_card`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `card_number` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '银行卡号',
  `card_holder` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '持卡人姓名',
  `bank_name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '银行名称',
  `card_type` tinyint(1) NULL DEFAULT 1 COMMENT '卡类型：1-储蓄卡，2-信用卡',
  `is_default` tinyint(1) NULL DEFAULT 0 COMMENT '是否默认：0-否，1-是',
  `status` tinyint(1) NULL DEFAULT 1 COMMENT '状态：0-禁用，1-启用',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 2 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '用户银行卡表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of user_bank_card
-- ----------------------------
INSERT INTO `user_bank_card` VALUES (1, 234, '6222031705006124128', '谢孟洋', '工商银行', 1, 1, 1, '2025-11-11 00:32:56', '2025-11-11 00:52:14');

-- ----------------------------
-- Table structure for user_card
-- ----------------------------
DROP TABLE IF EXISTS `user_card`;
CREATE TABLE `user_card`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `package_id` bigint NOT NULL COMMENT '套餐ID',
  `card_no` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '卡密号',
  `card_password` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '卡密密码',
  `start_time` datetime NULL DEFAULT NULL COMMENT '开始时间',
  `end_time` datetime NULL DEFAULT NULL COMMENT '结束时间',
  `status` tinyint(1) NULL DEFAULT 0 COMMENT '状态：0-未使用，1-使用中，2-已过期',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_card_no`(`card_no` ASC) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 2 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '用户卡密表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of user_card
-- ----------------------------
INSERT INTO `user_card` VALUES (1, 213, 11, 'adddas', '12345', NULL, NULL, 1, '2025-10-22 01:28:56', '2025-10-22 01:29:10');

-- ----------------------------
-- Table structure for user_dynamic
-- ----------------------------
DROP TABLE IF EXISTS `user_dynamic`;
CREATE TABLE `user_dynamic`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '发布用户ID',
  `dynamic_type` tinyint(1) NULL DEFAULT 1 COMMENT '动态类型：1-商品上架，2-购买商品，3-普通动态',
  `content` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL COMMENT '动态内容',
  `images` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL COMMENT '动态图片，JSON格式',
  `product_id` bigint NULL DEFAULT NULL COMMENT '关联商品ID',
  `like_count` int NULL DEFAULT 0 COMMENT '点赞数',
  `comment_count` int NULL DEFAULT 0 COMMENT '评论数',
  `share_count` int NULL DEFAULT 0 COMMENT '分享数',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_dynamic_type`(`dynamic_type` ASC) USING BTREE,
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 5 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '用户动态表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of user_dynamic
-- ----------------------------
INSERT INTO `user_dynamic` VALUES (1, 85, 3, '嘿嘿嘿', '[\"https://123.wwyxc.cn/api/files/images/avatar/2025/10/17/116af007916f443ea2be3e8ac6fc0337.png\"]', NULL, 0, 0, 0, '2025-10-17 10:46:08');
INSERT INTO `user_dynamic` VALUES (2, 85, 1, '不错', NULL, 20, 0, 0, 0, '2025-10-17 15:14:57');
INSERT INTO `user_dynamic` VALUES (3, 85, 2, '哈哈哈哈', NULL, 20, 0, 0, 0, '2025-10-17 21:10:09');
INSERT INTO `user_dynamic` VALUES (4, 85, 3, 'hhhh1', NULL, NULL, 0, 0, 0, '2025-10-18 02:01:47');

-- ----------------------------
-- Table structure for user_follow
-- ----------------------------
DROP TABLE IF EXISTS `user_follow`;
CREATE TABLE `user_follow`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `follower_id` bigint NOT NULL COMMENT '关注者ID',
  `following_id` bigint NOT NULL COMMENT '被关注者ID',
  `follow_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '关注时间',
  `remark` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '备注',
  `is_mutual` tinyint(1) NULL DEFAULT 0 COMMENT '是否互相关注：0-否，1-是',
  `status` tinyint(1) NULL DEFAULT 1 COMMENT '状态：0-已取消，1-关注中',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `followee_id` bigint NOT NULL COMMENT '被关注者用户ID',
  `unfollow_time` datetime NULL DEFAULT NULL COMMENT '取消关注时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_follower_following`(`follower_id` ASC, `following_id` ASC) USING BTREE,
  INDEX `idx_follower_id`(`follower_id` ASC) USING BTREE,
  INDEX `idx_following_id`(`following_id` ASC) USING BTREE,
  INDEX `idx_is_mutual`(`is_mutual` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 21 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '用户关注关系表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of user_follow
-- ----------------------------
INSERT INTO `user_follow` VALUES (3, 85, 84, '2025-10-18 02:11:25', NULL, 0, 0, '2025-09-11 19:24:31', '2025-10-24 22:29:07', 0, NULL);
INSERT INTO `user_follow` VALUES (8, 85, 1, '2025-09-18 23:55:59', NULL, 0, 0, '2025-09-18 23:55:59', '2025-09-18 23:56:13', 0, NULL);
INSERT INTO `user_follow` VALUES (9, 82, 85, '2025-10-07 19:48:05', NULL, 1, 0, '2025-09-18 23:58:30', '2025-10-24 18:25:46', 0, NULL);
INSERT INTO `user_follow` VALUES (10, 94, 85, '2025-09-23 22:50:09', NULL, 0, 1, '2025-09-23 22:50:09', '2025-09-23 22:50:09', 0, NULL);
INSERT INTO `user_follow` VALUES (11, 94, 82, '2025-10-07 19:49:43', NULL, 0, 1, '2025-09-23 22:51:04', '2025-10-07 19:49:43', 0, NULL);
INSERT INTO `user_follow` VALUES (12, 85, 212, '2025-10-18 20:47:51', NULL, 0, 1, '2025-10-18 20:47:51', '2025-10-18 20:47:51', 0, NULL);
INSERT INTO `user_follow` VALUES (13, 85, 82, '2025-10-23 23:21:52', NULL, 0, 1, '2025-10-23 23:21:52', '2025-10-23 23:21:52', 0, NULL);
INSERT INTO `user_follow` VALUES (14, 213, 85, '2025-10-26 14:10:29', NULL, 0, 1, '2025-10-26 14:10:29', '2025-10-26 14:10:29', 0, NULL);
INSERT INTO `user_follow` VALUES (15, 82, 216, '2025-10-30 03:22:04', NULL, 0, 1, '2025-10-30 03:21:49', '2025-10-30 03:22:04', 0, NULL);
INSERT INTO `user_follow` VALUES (16, 235, 216, '2025-11-04 21:32:39', NULL, 0, 1, '2025-11-04 21:32:39', '2025-11-04 21:32:39', 0, NULL);
INSERT INTO `user_follow` VALUES (17, 235, 82, '2025-11-04 21:36:51', NULL, 1, 1, '2025-11-04 21:36:51', '2025-11-04 21:36:51', 0, NULL);
INSERT INTO `user_follow` VALUES (18, 235, 85, '2025-11-04 21:37:52', NULL, 0, 1, '2025-11-04 21:37:52', '2025-11-04 21:37:52', 0, NULL);
INSERT INTO `user_follow` VALUES (19, 236, 235, '2025-11-05 19:56:32', NULL, 0, 1, '2025-11-05 19:56:32', '2025-11-05 19:56:32', 0, NULL);
INSERT INTO `user_follow` VALUES (20, 82, 235, '2025-11-05 22:11:13', NULL, 1, 1, '2025-11-05 22:11:13', '2025-11-05 22:11:13', 0, NULL);

-- ----------------------------
-- Table structure for user_friend
-- ----------------------------
DROP TABLE IF EXISTS `user_friend`;
CREATE TABLE `user_friend`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `friend_id` bigint NOT NULL COMMENT '好友ID',
  `friend_type` tinyint(1) NULL DEFAULT 1 COMMENT '好友类型：1-关注，2-互相关注',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_user_friend`(`user_id` ASC, `friend_id` ASC) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_friend_id`(`friend_id` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '好友关系表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of user_friend
-- ----------------------------

-- ----------------------------
-- Table structure for user_invite_stats
-- ----------------------------
DROP TABLE IF EXISTS `user_invite_stats`;
CREATE TABLE `user_invite_stats`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
  `user_id` bigint NOT NULL COMMENT '用户 ID',
  `invite_code` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '用户邀请码（业务编码）',
  `total_invites` int NULL DEFAULT 0 COMMENT '合计邀请数',
  `valid_invites` int NULL DEFAULT 0 COMMENT '有效邀请用户数',
  `level1_invites` int NULL DEFAULT 0 COMMENT '一级邀请数（一级代理邀请数）',
  `level2_invites` int NULL DEFAULT 0 COMMENT '二级邀请数（二级代理邀请数）',
  `total_commission` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '总佣金',
  `pending_commission` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '待结算佣金',
  `settled_commission` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '已结算佣金',
  `last_invite_time` datetime NULL DEFAULT NULL COMMENT '最后邀请时间',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_user_id`(`user_id` ASC) USING BTREE,
  UNIQUE INDEX `uk_invite_code`(`invite_code` ASC) USING BTREE,
  INDEX `idx_total_invites`(`total_invites` ASC) USING BTREE,
  INDEX `idx_total_commission`(`total_commission` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '用户邮件相关统计数据' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of user_invite_stats
-- ----------------------------

-- ----------------------------
-- Table structure for user_online_status
-- ----------------------------
DROP TABLE IF EXISTS `user_online_status`;
CREATE TABLE `user_online_status`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `session_key` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT 'WebSocket会话标识',
  `online_status` int NULL DEFAULT 1 COMMENT '在线状态：0-离线，1-在线，2-忙碌，3-隐身',
  `last_active_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '最后活跃时间',
  `client_info` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '客户端信息（IP、设备等）',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `client_type` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT 'unknown' COMMENT '客户端类型: miniapp/web/ios/android',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_user_session`(`user_id` ASC, `session_key` ASC) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_online_status`(`online_status` ASC) USING BTREE,
  INDEX `idx_last_active_time`(`last_active_time` ASC) USING BTREE,
  INDEX `idx_client_type_last_active`(`client_type` ASC, `last_active_time` ASC) USING BTREE,
  INDEX `idx_user_status`(`user_id` ASC, `online_status` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 7146 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '用户在线状态表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of user_online_status
-- ----------------------------
INSERT INTO `user_online_status` VALUES (7145, 247, 'ma-247-1766063376187-BE-PD1DFJvjMQNgVUfs5Zw', 1, '2025-12-18 21:33:37', 'WebSocket-miniapp', '2025-12-18 21:09:37', '2025-12-18 21:09:37', 'miniapp');

-- ----------------------------
-- Table structure for user_referral
-- ----------------------------
DROP TABLE IF EXISTS `user_referral`;
CREATE TABLE `user_referral`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `referrer_id` bigint NULL DEFAULT NULL COMMENT '推荐人ID（NULL表示无推荐人）',
  `referral_code` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '用户的推荐码（唯一）',
  `level` int NULL DEFAULT 1 COMMENT '推荐层级：1-直接推荐，2-二级推荐',
  `referral_path` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '推荐路径（如：1001,1002,1003）',
  `status` tinyint NULL DEFAULT 1 COMMENT '状态：0-失效，1-有效',
  `bind_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '绑定时间',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `referral_code`(`referral_code` ASC) USING BTREE,
  UNIQUE INDEX `uk_user_id`(`user_id` ASC) USING BTREE,
  UNIQUE INDEX `uk_referral_code`(`referral_code` ASC) USING BTREE,
  INDEX `idx_referrer_id`(`referrer_id` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 138 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '用户推荐关系表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of user_referral
-- ----------------------------
INSERT INTO `user_referral` VALUES (1, 1, NULL, 'REF000001', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (2, 2, NULL, 'REF000002', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (3, 3, NULL, 'REF000003', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (4, 8, NULL, 'REF000008', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (5, 9, NULL, 'REF000009', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (6, 45, NULL, 'REF000045', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (7, 46, NULL, 'REF000046', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (8, 47, NULL, 'REF000047', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (9, 48, NULL, 'REF000048', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (10, 49, NULL, 'REF000049', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (11, 50, NULL, 'REF000050', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (12, 51, NULL, 'REF000051', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (13, 52, NULL, 'REF000052', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (14, 53, NULL, 'REF000053', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (15, 54, NULL, 'REF000054', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (16, 55, NULL, 'REF000055', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (17, 56, NULL, 'REF000056', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (18, 57, NULL, 'REF000057', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (19, 58, NULL, 'REF000058', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (20, 59, NULL, 'REF000059', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (21, 60, NULL, 'REF000060', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (22, 61, NULL, 'REF000061', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (23, 62, NULL, 'REF000062', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (24, 63, NULL, 'REF000063', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (25, 64, NULL, 'REF000064', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (26, 65, NULL, 'REF000065', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (27, 66, NULL, 'REF000066', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (28, 67, NULL, 'REF000067', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (29, 68, NULL, 'REF000068', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (30, 69, NULL, 'REF000069', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (31, 70, NULL, 'REF000070', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (32, 71, NULL, 'REF000071', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (33, 72, NULL, 'REF000072', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (34, 73, NULL, 'REF000073', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (35, 74, NULL, 'REF000074', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (36, 75, NULL, 'REF000075', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (37, 76, NULL, 'REF000076', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (38, 77, NULL, 'REF000077', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (39, 82, NULL, 'REF000082', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (40, 83, NULL, 'REF000083', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (41, 84, NULL, 'REF000084', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (42, 85, NULL, 'REF000085', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (43, 86, NULL, 'REF000086', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (44, 87, NULL, 'REF000087', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (45, 88, NULL, 'REF000088', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (46, 89, NULL, 'REF000089', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (47, 90, NULL, 'REF000090', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (48, 91, NULL, 'REF000091', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (49, 92, NULL, 'REF000092', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (50, 93, NULL, 'REF000093', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (51, 94, NULL, 'REF000094', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (52, 95, NULL, 'REF000095', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (53, 96, NULL, 'REF000096', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (54, 97, NULL, 'REF000097', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (55, 102, NULL, 'REF000102', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (56, 174, NULL, 'REF000174', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (57, 175, NULL, 'REF000175', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (58, 176, NULL, 'REF000176', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (59, 177, NULL, 'REF000177', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (60, 178, NULL, 'REF000178', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (61, 179, NULL, 'REF000179', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (62, 180, NULL, 'REF000180', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (63, 181, NULL, 'REF000181', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (64, 182, NULL, 'REF000182', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (65, 183, NULL, 'REF000183', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (66, 184, NULL, 'REF000184', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (67, 185, NULL, 'REF000185', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (68, 186, NULL, 'REF000186', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (69, 187, NULL, 'REF000187', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (70, 188, NULL, 'REF000188', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (71, 189, NULL, 'REF000189', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (72, 190, NULL, 'REF000190', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (73, 191, NULL, 'REF000191', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (74, 192, NULL, 'REF000192', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (75, 193, NULL, 'REF000193', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (76, 212, NULL, 'REF000212', 1, NULL, 1, '2025-10-17 02:09:46', '2025-10-17 02:09:46', '2025-10-17 02:09:46');
INSERT INTO `user_referral` VALUES (128, 213, NULL, 'REF000213', 1, NULL, 1, '2025-10-21 23:28:30', '2025-10-21 23:28:30', '2025-10-21 23:28:30');
INSERT INTO `user_referral` VALUES (129, 235, NULL, 'REF000235', 1, NULL, 1, '2025-11-04 21:12:26', '2025-11-04 21:12:26', '2025-11-04 21:12:26');
INSERT INTO `user_referral` VALUES (131, 238, NULL, 'REF000238', 1, NULL, 1, '2025-11-05 19:50:21', '2025-11-05 19:50:21', '2025-11-05 19:50:21');
INSERT INTO `user_referral` VALUES (133, 236, NULL, 'REF000236', 1, NULL, 1, '2025-11-05 20:41:25', '2025-11-05 20:41:25', '2025-11-05 20:41:25');
INSERT INTO `user_referral` VALUES (134, 241, NULL, 'REF000241', 1, NULL, 1, '2025-11-05 23:32:34', '2025-11-05 23:32:35', '2025-11-05 23:32:35');
INSERT INTO `user_referral` VALUES (136, 244, NULL, 'REF000244', 1, NULL, 1, '2025-11-09 08:46:33', '2025-11-09 08:46:34', '2025-11-09 08:46:34');
INSERT INTO `user_referral` VALUES (137, 234, NULL, 'REF000234', 1, NULL, 1, '2025-11-09 11:06:29', '2025-11-09 11:06:30', '2025-11-09 11:06:30');

-- ----------------------------
-- Table structure for user_wallet
-- ----------------------------
DROP TABLE IF EXISTS `user_wallet`;
CREATE TABLE `user_wallet`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `balance` decimal(12, 2) NULL DEFAULT 0.00 COMMENT '余额',
  `frozen_amount` decimal(12, 2) NULL DEFAULT 0.00 COMMENT '冻结金额',
  `total_income` decimal(12, 2) NULL DEFAULT 0.00 COMMENT '总收入',
  `total_expense` decimal(12, 2) NULL DEFAULT 0.00 COMMENT '总支出',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '用户钱包表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of user_wallet
-- ----------------------------

-- ----------------------------
-- Table structure for verification_code
-- ----------------------------
DROP TABLE IF EXISTS `verification_code`;
CREATE TABLE `verification_code`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `phone` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '手机号',
  `code` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '验证码',
  `code_type` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '验证码类型：LOGIN-登录，REGISTER-注册，RESET_PWD-重置密码',
  `status` tinyint NULL DEFAULT 0 COMMENT '状态：0-未使用，1-已使用，2-已过期',
  `expire_time` datetime NOT NULL COMMENT '过期时间',
  `ip_address` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT 'IP地址',
  `used_time` datetime NULL DEFAULT NULL COMMENT '使用时间',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_phone_code`(`phone` ASC, `code` ASC) USING BTREE,
  INDEX `idx_expire_time`(`expire_time` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 4 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '验证码记录表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of verification_code
-- ----------------------------
INSERT INTO `verification_code` VALUES (1, '15670370320', '679921', 'LOGIN', 0, '2025-11-09 01:16:53', NULL, NULL, '2025-11-09 01:11:54');
INSERT INTO `verification_code` VALUES (2, '15670370320', '634960', 'LOGIN', 0, '2025-11-09 01:39:49', NULL, NULL, '2025-11-09 01:34:49');
INSERT INTO `verification_code` VALUES (3, '15670370320', '368935', 'LOGIN', 0, '2025-11-10 09:27:48', NULL, NULL, '2025-11-10 09:22:48');

-- ----------------------------
-- Table structure for wallet_account
-- ----------------------------
DROP TABLE IF EXISTS `wallet_account`;
CREATE TABLE `wallet_account`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID（自增）',
  `user_id` bigint NOT NULL COMMENT '用户ID（关联用户表）',
  `account_type` tinyint NOT NULL COMMENT '账户类型：1-自营账户，2-佣金账户',
  `balance_cent` bigint NULL DEFAULT 0 COMMENT '账户余额（分）',
  `pending_amount_cent` bigint NULL DEFAULT 0 COMMENT '待结算金额（分）',
  `frozen_amount_cent` bigint NULL DEFAULT 0 COMMENT '冻结金额（分）',
  `total_income_cent` bigint NULL DEFAULT 0 COMMENT '累计收入（分）',
  `total_withdraw_cent` bigint NULL DEFAULT 0 COMMENT '累计提现（分）',
  `status` tinyint NOT NULL DEFAULT 1 COMMENT '状态：1-正常，0-冻结',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_user_id_account_type`(`user_id` ASC, `account_type` ASC) USING BTREE COMMENT '用户+账户类型唯一（确保用户每种账户唯一）',
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE COMMENT '用户ID查询索引',
  INDEX `idx_account_type`(`account_type` ASC) USING BTREE COMMENT '账户类型查询索引'
) ENGINE = InnoDB AUTO_INCREMENT = 5 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '钱包账户表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of wallet_account
-- ----------------------------
INSERT INTO `wallet_account` VALUES (1, 85, 1, 999981700, 2000, 0, 0, 0, 1, '2025-10-19 21:27:43', '2025-10-23 20:47:47');
INSERT INTO `wallet_account` VALUES (2, 212, 1, 999976800, 2000, 0, 0, 0, 1, '2025-10-19 21:27:43', '2025-10-22 23:24:43');
INSERT INTO `wallet_account` VALUES (3, 234, 1, 999976800, 2000, 0, 0, 0, 1, '2025-10-19 21:27:43', '2025-11-10 22:50:31');
INSERT INTO `wallet_account` VALUES (4, 234, 2, 999976200, 2000, 300, 0, 0, 1, '2025-10-19 21:27:43', '2025-11-11 18:17:39');

-- ----------------------------
-- Table structure for withdraw_record
-- ----------------------------
DROP TABLE IF EXISTS `withdraw_record`;
CREATE TABLE `withdraw_record`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID（自增）',
  `withdraw_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '提现单号（唯一标识一次提现）',
  `user_id` bigint NOT NULL COMMENT '用户ID（关联用户表）',
  `account_type` tinyint NOT NULL COMMENT '账户类型：1-自营账户，2-佣金账户',
  `amount_cent` bigint NOT NULL COMMENT '提现金额（分）',
  `fee_cent` bigint NULL DEFAULT 0 COMMENT '手续费（分）',
  `actual_amount_cent` bigint NOT NULL COMMENT '实际到账金额（分）',
  `bank_card_id` bigint NULL DEFAULT NULL COMMENT '银行卡ID（关联银行卡表）',
  `status` tinyint NOT NULL COMMENT '提现状态：1-申请中，2-审核通过，3-审核拒绝，4-打款中，5-已完成，6-已取消',
  `auditor_id` bigint NULL DEFAULT NULL COMMENT '审核人ID（关联管理员表）',
  `audit_time` datetime NULL DEFAULT NULL COMMENT '审核时间',
  `audit_remark` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '审核备注',
  `transfer_time` datetime NULL DEFAULT NULL COMMENT '打款时间',
  `transfer_remark` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '打款备注',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '申请时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_withdraw_no`(`withdraw_no` ASC) USING BTREE COMMENT '提现单号唯一索引',
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE COMMENT '用户ID查询索引',
  INDEX `idx_status`(`status` ASC) USING BTREE COMMENT '提现状态查询索引',
  INDEX `idx_account_type`(`account_type` ASC) USING BTREE COMMENT '账户类型查询索引',
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE COMMENT '申请时间排序索引'
) ENGINE = InnoDB AUTO_INCREMENT = 4 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '提现记录表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of withdraw_record
-- ----------------------------
INSERT INTO `withdraw_record` VALUES (1, 'WDWX17628560815484105', 234, 2, 100, 200, -100, NULL, 5, NULL, NULL, NULL, '2025-11-11 18:14:42', '微信提现成功, thirdTransferNo=WXTR1762856081931', '2025-11-11 18:14:42', '2025-11-11 18:14:42');
INSERT INTO `withdraw_record` VALUES (2, 'WDWX17628562131421697', 234, 2, 100, 200, -100, NULL, 5, NULL, NULL, NULL, '2025-11-11 18:17:20', '微信提现成功, thirdTransferNo=WXTR1762856238200', '2025-11-11 18:16:57', '2025-11-11 18:17:20');
INSERT INTO `withdraw_record` VALUES (3, 'WDWX17628562606187444', 234, 2, 100, 200, -100, NULL, 5, NULL, NULL, NULL, '2025-11-11 18:17:41', '微信提现成功, thirdTransferNo=WXTR1762856260882', '2025-11-11 18:17:41', '2025-11-11 18:17:41');

-- ----------------------------
-- View structure for bank_card
-- ----------------------------
DROP VIEW IF EXISTS `bank_card`;
CREATE ALGORITHM = UNDEFINED SQL SECURITY DEFINER VIEW `bank_card` AS select `user_bank_card`.`id` AS `id`,`user_bank_card`.`user_id` AS `user_id`,`user_bank_card`.`card_number` AS `card_number`,`user_bank_card`.`card_holder` AS `card_holder`,`user_bank_card`.`bank_name` AS `bank_name`,`user_bank_card`.`card_type` AS `card_type`,`user_bank_card`.`is_default` AS `is_default`,`user_bank_card`.`status` AS `status`,`user_bank_card`.`create_time` AS `create_time`,`user_bank_card`.`update_time` AS `update_time` from `user_bank_card`;

SET FOREIGN_KEY_CHECKS = 1;

DROP TABLE IF EXISTS `admin_task_record`;
CREATE TABLE `ht_db`.`admin_task_record` (
 `user_id` BIGINT NOT NULL COMMENT '用户ID',
 `opr_date` DATE NOT NULL COMMENT '操作时间',
 `opr_type` CHAR(1) NOT NULL COMMENT '操作类型 1-自动搬家 2-一键搬家',
 `task_id` VARCHAR(64) NOT NULL COMMENT '任务ID',
 `task_url` VARCHAR(1000) NOT NULL COMMENT '任务链接',
 `task_status` CHAR(1) NULL COMMENT '任务状态 0-未开始 1-进行中 2-已完成 3-失败',
 `album_id` VARCHAR(128) NULL COMMENT '商户id',
 `task_total` INT NULL COMMENT '任务总数',
 `start_time` DATETIME(3) NULL COMMENT '开始时间',
 `end_time` DATETIME(3) NULL COMMENT '结束时间',
 `create_time` TIMESTAMP NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间戳',
 `update_time` TIMESTAMP NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间戳',
 PRIMARY KEY (`user_id`, `opr_date`, `opr_type`, `task_id`))
    ENGINE = InnoDB
DEFAULT CHARACTER SET = utf8mb4
COLLATE = utf8mb4_unicode_ci
COMMENT = '智能搬家记录表';

DROP TABLE IF EXISTS `move_config`;
CREATE TABLE `ht_db`.`move_config` (
   `user_id` BIGINT NOT NULL COMMENT '用户ID',
   `resource_url` VARCHAR(100) NOT NULL COMMENT '资源链接',
   `json_config` TEXT COMMENT 'json配置',
   `create_time` TIMESTAMP NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间戳',
   `update_time` TIMESTAMP NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间戳',
   PRIMARY KEY (`user_id`, `resource_url`))
    ENGINE = InnoDB
DEFAULT CHARACTER SET = utf8mb4
COLLATE = utf8mb4_unicode_ci
COMMENT = '搬家配置表';

ALTER TABLE `ht_db`.`sys_product`
    ADD COLUMN `product_old_id` VARCHAR(128) NULL COMMENT '商品原id' AFTER `auto_update_config`;
ALTER TABLE `ht_db`.`admin_task_record`
    ADD COLUMN `latest_pro_date` DATETIME(3) NULL COMMENT '最新产品时间' AFTER `processed_count`;
ALTER TABLE `ht_db`.`sys_product`
    ADD COLUMN `rela_create_time` DATETIME NULL DEFAULT CURRENT_TIMESTAMP COMMENT '真实创建时间戳' AFTER `product_old_id`;
