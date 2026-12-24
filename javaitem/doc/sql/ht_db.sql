/*
 Navicat Premium Dump SQL

 Source Server         : 43.139.170.147
 Source Server Type    : MySQL
 Source Server Version : 80408 (8.4.8)
 Source Host           : 43.139.170.147:3306
 Source Schema         : ht_db

 Target Server Type    : MySQL
 Target Server Version : 80408 (8.4.8)
 File Encoding         : 65001

 Date: 12/06/2026 16:27:44
*/

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- ----------------------------
-- Table structure for admin_article
-- ----------------------------
DROP TABLE IF EXISTS `admin_article`;
CREATE TABLE `admin_article`  (
  `id` int NOT NULL AUTO_INCREMENT COMMENT '内容唯一标识',
  `title` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '标题',
  `content` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '内容（长文本）',
  `publish_time` datetime NULL DEFAULT NULL COMMENT '发布时间（未发布时可为空）',
  `status` tinyint(1) NOT NULL DEFAULT 0 COMMENT '状态（1=启用，0=禁用）',
  `is_top` tinyint(1) NOT NULL DEFAULT 0 COMMENT '是否置顶（1=置顶，0=不置顶）',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '记录最后修改时间',
  PRIMARY KEY (`id`) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 12 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '内容表（文章/公告等）' ROW_FORMAT = DYNAMIC;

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
  `current_owner_id` bigint NULL DEFAULT NULL COMMENT '当前持有人用户ID（赠送后会变更）',
  `card_account` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '卡密账户（如卡号）',
  `card_password` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '卡密密码（明码存储，注意实际业务需评估安全性）',
  `is_activated` tinyint(1) NOT NULL DEFAULT 0 COMMENT '状态（1=已激活，0=未激活）',
  `transfer_status` tinyint NULL DEFAULT 0 COMMENT '赠送状态：0=未赠送，1=已赠送，2=待支付（锁定中）',
  `transfer_to_user_id` bigint NULL DEFAULT NULL COMMENT '赠送给的用户ID',
  `transfer_time` datetime NULL DEFAULT NULL COMMENT '赠送时间',
  `lock_order_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '锁定该卡密的订单号（微信支付待支付期间）',
  `lock_expire_time` datetime NULL DEFAULT NULL COMMENT '锁定过期时间',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '记录最后修改时间',
  `deleted` int NULL DEFAULT 0,
  `card_type` tinyint NULL DEFAULT 1 COMMENT '卡密类型：1=会员卡密，2=代理商卡密',
  `agent_package_id` bigint NULL DEFAULT NULL COMMENT '代理商套餐ID（card_type=2时指向admin_package_card.id）',
  `batch_no` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '批次号',
  `used_time` datetime NULL DEFAULT NULL COMMENT '使用时间',
  `expire_time` datetime NULL DEFAULT NULL COMMENT '卡密过期时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_card_account`(`card_account` ASC) USING BTREE COMMENT '卡密账户唯一，避免重复卡号',
  INDEX `idx_member_id`(`member_id` ASC) USING BTREE COMMENT '按会员ID查询索引',
  INDEX `idx_agent_id`(`agent_id` ASC) USING BTREE COMMENT '按代理商ID查询索引',
  INDEX `idx_package_id`(`package_id` ASC) USING BTREE COMMENT '按套餐ID查询索引',
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE COMMENT '按所属用户ID查询索引',
  INDEX `idx_is_activated`(`is_activated` ASC) USING BTREE COMMENT '按激活状态查询索引',
  INDEX `idx_current_owner_id`(`current_owner_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 5065 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '卡密信息表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for admin_complaint_order
-- ----------------------------
DROP TABLE IF EXISTS `admin_complaint_order`;
CREATE TABLE `admin_complaint_order`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '自增主键',
  `order_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '原订单号（关联交易系统订单）',
  `user_name` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '用户名称',
  `merchant_name` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '商家名称',
  `product_name` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '商品名称',
  `order_amount` decimal(10, 2) NOT NULL COMMENT '订单金额（单位：元）',
  `complaint_type` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '投诉类型（如：质量问题、虚假宣传等）',
  `complaint_content` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '投诉详细内容',
  `negotiation_countdown` int NULL DEFAULT NULL COMMENT '协商倒计时（单位：分钟，NULL表示无需协商）',
  `complaint_order_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '投诉订单号（唯一标识投诉单）',
  `payment_method` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '支付方式（如：微信支付、支付宝等）',
  `product_info_json` json NULL COMMENT '商品信息JSON（存储规格、属性等详细信息）',
  `handle_status` enum('处理中','判决买家胜利','判决商家胜利') CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT '处理中' COMMENT '处理状态',
  `judgment_amount` decimal(10, 2) NULL DEFAULT NULL COMMENT '判决金额（单位：元，处理完成后填写）',
  `judgment_reason` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '判决理由（处理完成后填写）',
  `platform_notice` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '平台通知内容（如：已通知双方处理结果）',
  `order_status` enum('原来状态','退货退款','仅退款') CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '订单状态（投诉后订单的状态变化）',
  `deleted` int NULL DEFAULT NULL COMMENT '逻辑删除',
  `create_time` datetime NULL DEFAULT NULL COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT NULL COMMENT '修改时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_complaint_order_no`(`complaint_order_no` ASC) USING BTREE COMMENT '投诉订单号唯一索引',
  INDEX `idx_order_no`(`order_no` ASC) USING BTREE COMMENT '原订单号索引，用于关联查询',
  INDEX `idx_handle_status`(`handle_status` ASC) USING BTREE COMMENT '处理状态索引，用于筛选待处理/已处理订单'
) ENGINE = InnoDB AUTO_INCREMENT = 2 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '电商平台投诉订单表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for admin_domain_info
-- ----------------------------
DROP TABLE IF EXISTS `admin_domain_info`;
CREATE TABLE `admin_domain_info`  (
  `id` int NOT NULL AUTO_INCREMENT COMMENT '自增主键',
  `domain` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '域名',
  `type` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '类型',
  `ssl_status` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT 'SSL状态',
  `status` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '状态',
  `create_time` datetime NOT NULL COMMENT '创建时间',
  `modify_time` datetime NULL DEFAULT NULL COMMENT '修改时间',
  PRIMARY KEY (`id`) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 6 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '域名信息表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for admin_level
-- ----------------------------
DROP TABLE IF EXISTS `admin_level`;
CREATE TABLE `admin_level`  (
  `id` int NOT NULL AUTO_INCREMENT COMMENT '等级唯一标识',
  `level_name` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '等级名称（如：铜牌代理、黄金会员）',
  `commission_ratio` decimal(5, 2) NOT NULL COMMENT '佣金比例（百分比，如15.00=15%）',
  `min_sales` decimal(12, 2) NOT NULL DEFAULT 0.00 COMMENT '最低销售额（达到此金额可升级/维持等级）',
  `application_requirements` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '申请要求（文本描述，如资质、审核条件等）',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '记录最后修改时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_level_name`(`level_name` ASC) USING BTREE COMMENT '等级名称唯一，避免重复定义'
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '等级规则表' ROW_FORMAT = DYNAMIC;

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
) ENGINE = InnoDB AUTO_INCREMENT = 31 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '会员-代理商卡密关联表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for admin_package
-- ----------------------------
DROP TABLE IF EXISTS `admin_package`;
CREATE TABLE `admin_package`  (
  `id` int NOT NULL AUTO_INCREMENT COMMENT '套餐唯一标识',
  `package_name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '套餐名称',
  `price` decimal(10, 2) NOT NULL COMMENT '套餐价格（精确到分）',
  `original_price` decimal(10, 2) NULL DEFAULT NULL COMMENT '原价（划线价）',
  `valid_days` int NOT NULL COMMENT '有效期（天数，如30=30天）',
  `storage_size` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT '0' COMMENT '存储空间大小（单位：字节）',
  `unit` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '单位',
  `duration_type` int NULL DEFAULT 1 COMMENT '时长类型：1-周，2-月，3-季，4-半年，5-年，6-2年，7-3年',
  `privileges` json NULL COMMENT '特权信息（JSON字符串，如{\"discount\": \"9折\", \"free_shipping\": true}）',
  `description` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '套餐描述',
  `sort_order` int NULL DEFAULT 0 COMMENT '排序',
  `level` int NULL DEFAULT 0 COMMENT '套餐等级，数字越大等级越高',
  `status` tinyint(1) NOT NULL DEFAULT 1 COMMENT '状态（1=启用，0=禁用）',
  `rebate_ratio` decimal(5, 2) NULL DEFAULT 0.00 COMMENT '返佣比例（百分比，如10.00=10%）',
  `estimated_rebate` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '预计返佣金额（根据价格和返佣比例计算）',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '记录最后修改时间',
  `deleted` tinyint NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
  `storage_bytes` bigint NULL DEFAULT 0 COMMENT '存储空间(字节)，0表示无限制',
  `icon_doc_id` bigint NULL DEFAULT NULL COMMENT '套餐图标文件ID(sys_doc)',
  `mp_product_id` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '微信虚拟支付道具id，唯一',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `mp_product_id`(`mp_product_id` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE COMMENT '按状态查询套餐索引'
) ENGINE = InnoDB AUTO_INCREMENT = 198 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '套餐信息表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for admin_package_card
-- ----------------------------
DROP TABLE IF EXISTS `admin_package_card`;
CREATE TABLE `admin_package_card`  (
  `id` int NOT NULL AUTO_INCREMENT COMMENT '记录唯一标识',
  `package_name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '套餐名称',
  `package_price` decimal(10, 2) NOT NULL COMMENT '套餐价格（精确到分）',
  `activity_price` decimal(10, 2) NULL DEFAULT NULL COMMENT '活动价（为NULL时无活动价）',
  `duration_type` tinyint NULL DEFAULT NULL COMMENT '时长类型：1=天，2=月，3=年',
  `duration_value` int NULL DEFAULT NULL COMMENT '时长数值（如：30天、6个月、1年）',
  `activity_start_time` datetime NULL DEFAULT NULL COMMENT '活动开始时间',
  `activity_end_time` datetime NULL DEFAULT NULL COMMENT '活动结束时间',
  `discount_rate` decimal(5, 2) NULL DEFAULT 1.00 COMMENT '批发折扣率（小数表示，如0.85表示8.5折，范围0.01-1.00）',
  `card_count` int NOT NULL DEFAULT 0 COMMENT '包含卡密数量（关联会员套餐表的卡密数量总和）',
  `description` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '套餐描述',
  `sort_order` int NULL DEFAULT 0 COMMENT '排序',
  `status` tinyint(1) NOT NULL DEFAULT 1 COMMENT '套餐状态（1=启用，0=禁用）',
  `agent_level` tinyint NOT NULL DEFAULT 1 COMMENT '代理商等级：1=一级代理商，2=二级代理商',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '记录最后修改时间',
  `deleted` tinyint NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
  `package_image` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '套餐图片URL',
  `rebate_ratio` decimal(5, 2) NULL DEFAULT NULL COMMENT '返佣比例（百分比，如10.00表示10%）',
  `estimated_rebate` decimal(10, 2) NULL DEFAULT NULL COMMENT '预计返佣金额（元）',
  `mp_product_id` varchar(36) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '微信小程序虚拟支付道具id，全平台唯一',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_mp_product_id`(`mp_product_id` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE COMMENT '按状态查询套餐索引',
  INDEX `idx_card_count`(`card_count` ASC) USING BTREE COMMENT '按卡密数量查询索引'
) ENGINE = InnoDB AUTO_INCREMENT = 108 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '套餐卡密关联表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for admin_reply
-- ----------------------------
DROP TABLE IF EXISTS `admin_reply`;
CREATE TABLE `admin_reply`  (
  `id` int NOT NULL AUTO_INCREMENT COMMENT '回复记录唯一标识',
  `content` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '回复内容',
  `is_top` tinyint(1) NOT NULL DEFAULT 0 COMMENT '是否置顶（1=置顶，0=不置顶）',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '回复创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '回复最后修改时间',
  `deleted` int NULL DEFAULT NULL COMMENT '逻辑删除 \n',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_is_top`(`is_top` ASC) USING BTREE COMMENT '按置顶状态查询索引',
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE COMMENT '按创建时间排序查询索引'
) ENGINE = InnoDB AUTO_INCREMENT = 7 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '自动回复信息表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for admin_task_record
-- ----------------------------
DROP TABLE IF EXISTS `admin_task_record`;
CREATE TABLE `admin_task_record`  (
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `opr_date` date NOT NULL COMMENT '操作时间',
  `opr_type` char(1) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '操作类型 1-自动搬家 2-一键搬家',
  `task_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '任务ID',
  `task_url` varchar(1000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '任务链接',
  `task_status` char(1) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '任务状态 0-未开始 1-进行中 2-已完成 3-失败',
  `album_id` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '商户id',
  `task_total` int NULL DEFAULT NULL COMMENT '任务总数',
  `start_time` datetime(3) NULL DEFAULT NULL COMMENT '开始时间',
  `end_time` datetime(3) NULL DEFAULT NULL COMMENT '结束时间',
  `create_time` timestamp NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间戳',
  `update_time` timestamp NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间戳',
  `cursor_position` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '分页游标位置',
  `processed_count` int NULL DEFAULT 0 COMMENT '已处理商品数',
  `latest_pro_date` datetime(3) NULL DEFAULT NULL COMMENT '最新产品时间',
  PRIMARY KEY (`user_id`, `opr_date`, `opr_type`, `task_id`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '智能搬家记录表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for admin_user
-- ----------------------------
DROP TABLE IF EXISTS `admin_user`;
CREATE TABLE `admin_user`  (
  `id` int NOT NULL AUTO_INCREMENT COMMENT '用户唯一标识',
  `user_name` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '登录账户（用户名）',
  `password` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '登录密码（建议存储加密后的值）',
  `real_name` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '用户真实姓名',
  `gender` tinyint(1) NULL DEFAULT NULL COMMENT '性别（1=男，2=女，0=未知）',
  `phone` char(11) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '手机号码',
  `email` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '电子邮箱',
  `status` tinyint(1) NOT NULL DEFAULT 1 COMMENT '账号状态（1=正常，0=禁用）',
  `last_login_time` datetime NULL DEFAULT NULL COMMENT '最后登录时间',
  `remark` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注信息',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '记录最后修改时间',
  `avatar` varchar(90) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '头像',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_username`(`user_name` ASC) USING BTREE COMMENT '用户名唯一'
) ENGINE = InnoDB AUTO_INCREMENT = 8 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '用户信息表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for agent_card_transfer
-- ----------------------------
DROP TABLE IF EXISTS `agent_card_transfer`;
CREATE TABLE `agent_card_transfer`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `order_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '赠送订单号',
  `agent_user_id` bigint NOT NULL COMMENT '代理商用户ID（赠送人）',
  `target_user_id` bigint NOT NULL COMMENT '目标用户ID（接收人）',
  `card_secret_id` int NOT NULL COMMENT '卡密ID（admin_card_secret.id）',
  `card_type` tinyint NOT NULL COMMENT '卡密类型：1=会员，2=代理商',
  `package_id` bigint NULL DEFAULT NULL COMMENT '套餐ID',
  `package_name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '套餐名称',
  `payment_method` tinyint NOT NULL COMMENT '支付方式：1=微信支付，2=佣金支付，3=免费赠送',
  `payment_amount` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '该张卡密的支付金额',
  `status` tinyint NULL DEFAULT 0 COMMENT '状态：0=待支付，1=已完成，2=已取消',
  `remark` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_order_card`(`order_no` ASC, `card_secret_id` ASC) USING BTREE,
  INDEX `idx_agent_user_id`(`agent_user_id` ASC) USING BTREE,
  INDEX `idx_target_user_id`(`target_user_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 55 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '代理商卡密赠送记录表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for agent_package_card_config
-- ----------------------------
DROP TABLE IF EXISTS `agent_package_card_config`;
CREATE TABLE `agent_package_card_config`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `agent_package_id` bigint NOT NULL COMMENT '代理套餐ID',
  `membership_package_id` bigint NULL DEFAULT NULL COMMENT '会员套餐ID（card_type=1时必填）',
  `card_count` int NOT NULL DEFAULT 0 COMMENT '卡片数量',
  `card_type` tinyint NOT NULL DEFAULT 1 COMMENT '卡密类型：1=会员卡密，2=代理商卡密',
  `target_agent_package_id` bigint NULL DEFAULT NULL COMMENT '目标代理商套餐ID（card_type=2时指向admin_package_card.id）',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_agent_package_id`(`agent_package_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 355 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '代理商套餐' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for audit_log
-- ----------------------------
DROP TABLE IF EXISTS `audit_log`;
CREATE TABLE `audit_log`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NULL DEFAULT NULL COMMENT '操作用户ID',
  `username` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '操作用户名',
  `operation` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '操作类型',
  `method` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '方法名',
  `params` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '请求参数',
  `result` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '返回结果',
  `ip` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT 'IP地址',
  `location` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '操作地点',
  `execution_time` bigint NULL DEFAULT NULL COMMENT '执行时长(毫秒)',
  `status` tinyint NULL DEFAULT NULL COMMENT '状态:0失败1成功',
  `error_msg` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '错误信息',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '审计日志表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for bank_branch
-- ----------------------------
DROP TABLE IF EXISTS `bank_branch`;
CREATE TABLE `bank_branch`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `branch_code` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL,
  `branch_name` varchar(150) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL,
  `bank_code` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `bank_name` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL,
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_branch_code`(`branch_code` ASC) USING BTREE,
  INDEX `idx_branch_name`(`branch_name` ASC) USING BTREE,
  INDEX `idx_bank_code`(`bank_code` ASC) USING BTREE,
  INDEX `idx_bank_name`(`bank_name` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 150334 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for batch_transfer_rule
-- ----------------------------
DROP TABLE IF EXISTS `batch_transfer_rule`;
CREATE TABLE `batch_transfer_rule`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `price_markup_type` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'fixed' COMMENT '加价类型：fixed-固定加价，ratio-按比例',
  `price_markup_value` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '加价值（固定金额或百分比）',
  `filter_contact_info` tinyint(1) NULL DEFAULT 0 COMMENT '是否过滤联系方式（手机/微信/二维码）',
  `auto_fill_price1` tinyint(1) NULL DEFAULT 0 COMMENT '转发自动填充拿货价',
  `price1_visible_type` int NULL DEFAULT 1 COMMENT '拿货价可见类型：1-私密，2-隐藏',
  `price_visible_type` int NULL DEFAULT 1 COMMENT '售价可见类型：1-公开，2-私密，3-部分可见，4-不给谁看，5-隐藏',
  `price2_visible_type` int NULL DEFAULT 1 COMMENT '批发价可见类型',
  `price3_visible_type` int NULL DEFAULT 1 COMMENT '打包价可见类型',
  `price4_visible_type` int NULL DEFAULT 1 COMMENT '代发价可见类型',
  `wholesale_unit` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT '件' COMMENT '批发销售单位：件/手/打/箱',
  `wholesale_unit_quantity` int NULL DEFAULT 1 COMMENT '批发单位数量（一手等于几件）',
  `wholesale_min_quantity` int NULL DEFAULT 1 COMMENT '批发最小起购量',
  `wholesale_purchase_type` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT '单款' COMMENT '拿款方式：单款/同颜色各规格拿全/各颜色规格拿全等',
  `category_strategy` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT '复制好友标签' COMMENT '分类策略：复制好友标签/自定义标签/复制好友标签和自定义标签',
  `spec_strategy` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT '复制好友标签' COMMENT '规格策略：复制好友标签/自定义规格',
  `viewer_strategy` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT '所有人可见' COMMENT '可见性策略',
  `text_replace_rules` json NULL COMMENT '文案替换规则（JSON数组）',
  `text_append_rules` json NULL COMMENT '文案追加规则（JSON对象）',
  `multi_price_rules` json NULL COMMENT '多价格规则配置',
  `inventory_adjustment` int NULL DEFAULT 0 COMMENT '库存调整值（可正可负）',
  `default_inventory` int NULL DEFAULT 999 COMMENT '默认库存值（当原商品无库存时使用）',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `rule_name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT '默认规则' COMMENT '规则名称',
  `is_default` tinyint(1) NULL DEFAULT 0 COMMENT '是否为默认规则',
  `remove_original_price` tinyint(1) NULL DEFAULT 0 COMMENT '是否去掉好友已填价格',
  `remove_official_price` tinyint(1) NULL DEFAULT 0 COMMENT '是否去掉好友文案原价',
  `round_to_two_decimal` tinyint(1) NULL DEFAULT 1 COMMENT '是否去掉小数点后两位',
  `uniform_price_value` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '统一价金额',
  `custom_category_list` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL,
  `custom_spec_list` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL,
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_user_id`(`user_id` ASC) USING BTREE COMMENT '每个用户只能有一条规则',
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 7 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '批量转存规则表（每个用户仅一条）' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for card_package
-- ----------------------------
DROP TABLE IF EXISTS `card_package`;
CREATE TABLE `card_package`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `package_name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '套餐名称',
  `package_desc` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '套餐描述',
  `price` decimal(10, 2) NOT NULL COMMENT '套餐价格',
  `duration_days` int NOT NULL COMMENT '有效期（天）',
  `benefits` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '套餐权益，JSON格式',
  `status` tinyint(1) NULL DEFAULT 1 COMMENT '状态：0-禁用，1-启用',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `admin_package_id` int NULL DEFAULT NULL,
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 4 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '卡密套餐表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for chat_message
-- ----------------------------
DROP TABLE IF EXISTS `chat_message`;
CREATE TABLE `chat_message`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `session_id` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '会话ID',
  `from_user_id` bigint NOT NULL COMMENT '发送用户ID',
  `to_user_id` bigint NOT NULL COMMENT '接收用户ID',
  `client_msg_id` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '客户端消息ID（用于幂等去重）',
  `server_msg_id` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '服务端消息ID',
  `message_type` int NULL DEFAULT 1 COMMENT '消息类型：1-文字，2-图片，3-视频，4-语音',
  `content` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '消息内容',
  `media_url` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '媒体文件URL',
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
) ENGINE = InnoDB AUTO_INCREMENT = 41 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '聊天消息表（存储具体聊天内容）' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for chat_session
-- ----------------------------
DROP TABLE IF EXISTS `chat_session`;
CREATE TABLE `chat_session`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `session_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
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
) ENGINE = InnoDB AUTO_INCREMENT = 5 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '会话表(单聊 管理聊天会话和未读数)' ROW_FORMAT = DYNAMIC;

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
) ENGINE = InnoDB AUTO_INCREMENT = 456 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '佣金账户表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for commission_account_logs
-- ----------------------------
DROP TABLE IF EXISTS `commission_account_logs`;
CREATE TABLE `commission_account_logs`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '用户ID 获得的人',
  `xj_user_id` bigint NOT NULL COMMENT '下级的用户id',
  `xj_package_id` bigint NULL DEFAULT 0 COMMENT '下级购买的套餐id',
  `xj_package_name` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT '0.00' COMMENT '下级购买的套餐名称',
  `amount` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '分销的金额',
  `version` int NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 3 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '佣金账户表日志表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for commission_config
-- ----------------------------
DROP TABLE IF EXISTS `commission_config`;
CREATE TABLE `commission_config`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '配置ID',
  `package_id` bigint NOT NULL COMMENT '会员套餐ID（关联admin_package.id）',
  `commission_rate` decimal(5, 2) NOT NULL DEFAULT 0.00 COMMENT '返佣比例（百分比，如10.00表示10%）',
  `status` int NOT NULL DEFAULT 1 COMMENT '状态：0-禁用，1-启用',
  `config_type` tinyint NOT NULL DEFAULT 1 COMMENT '配置类型：1=会员套餐, 2=代理商套餐',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_package_id_type`(`package_id` ASC, `config_type` ASC) USING BTREE COMMENT '每个套餐在每种配置类型下只能有一条返佣配置'
) ENGINE = InnoDB AUTO_INCREMENT = 45 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '返佣配置表' ROW_FORMAT = DYNAMIC;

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
) ENGINE = InnoDB AUTO_INCREMENT = 95 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '佣金每日统计表' ROW_FORMAT = DYNAMIC;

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
  `expected_settle_time` datetime NULL DEFAULT NULL COMMENT '预计结算时间',
  `settle_type` tinyint NULL DEFAULT 0 COMMENT '结算类型：0-默认，1-会员返现T+2，2-交易订单T+10',
  `balance_before` decimal(10, 2) NULL DEFAULT NULL COMMENT '变动前佣金余额（结算时快照）',
  `balance_after` decimal(10, 2) NULL DEFAULT NULL COMMENT '变动后佣金余额（结算时快照）',
  `remark` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `user_confirmed` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL,
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_source_user_id`(`source_user_id` ASC) USING BTREE,
  INDEX `idx_source_type`(`source_type` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE,
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE,
  INDEX `idx_expected_settle_time`(`expected_settle_time` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 14 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '存储商品退货记录' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for commission_rule
-- ----------------------------
DROP TABLE IF EXISTS `commission_rule`;
CREATE TABLE `commission_rule`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `rule_name` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '规则名称',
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
) ENGINE = InnoDB AUTO_INCREMENT = 7 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '退货规则和策略配置' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for commission_withdraw
-- ----------------------------
DROP TABLE IF EXISTS `commission_withdraw`;
CREATE TABLE `commission_withdraw`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `withdraw_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '提现单号',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `withdraw_amount` decimal(10, 2) NOT NULL COMMENT '提现金额',
  `fee_amount` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '手续费',
  `actual_amount` decimal(10, 2) NOT NULL COMMENT '实际到账金额',
  `withdraw_type` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'BANK_CARD' COMMENT '提现方式：BANK_CARD-银行卡，WECHAT-微信',
  `bank_card_id` bigint NULL DEFAULT NULL COMMENT '银行卡ID',
  `account_no` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '收款账号',
  `account_name` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '收款人姓名',
  `status` tinyint NULL DEFAULT 0 COMMENT '状态：0-待审核，1-处理中，2-已完成，3-已拒绝，4-已取消',
  `audit_time` datetime NULL DEFAULT NULL COMMENT '审核时间',
  `audit_user_id` bigint NULL DEFAULT NULL COMMENT '审核人ID',
  `complete_time` datetime NULL DEFAULT NULL COMMENT '完成时间',
  `reject_reason` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '拒绝原因',
  `third_party_order_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '第三方订单号（微信转账单号）',
  `package_info` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT 'V3商家转账packageInfo',
  `remark` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '申请时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `withdraw_no`(`withdraw_no` ASC) USING BTREE,
  UNIQUE INDEX `uk_withdraw_no`(`withdraw_no` ASC) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE,
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE,
  INDEX `idx_third_party_order_no`(`third_party_order_no` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 13 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '佣金提现表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for customer_service_config
-- ----------------------------
DROP TABLE IF EXISTS `customer_service_config`;
CREATE TABLE `customer_service_config`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `service_type` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '客服类型',
  `service_value` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '客服信息',
  `service_name` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '客服名称',
  `config_key` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '配置键',
  `config_value` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '配置值',
  `config_type` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '配置类型',
  `description` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '描述',
  `is_enabled` tinyint NULL DEFAULT 1 COMMENT '是否启用',
  `sort_order` int NULL DEFAULT 0 COMMENT '排序顺序',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` tinyint NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_config_key`(`config_key` ASC) USING BTREE,
  INDEX `idx_enabled_sort`(`is_enabled` ASC, `deleted` ASC, `sort_order` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '客服配置表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for customer_service_info
-- ----------------------------
DROP TABLE IF EXISTS `customer_service_info`;
CREATE TABLE `customer_service_info`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `type` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '客服类型: QQ/WECHAT/QQ_GROUP',
  `name` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '客服显示名称',
  `account` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '账号信息(QQ号/群号)',
  `qr_code_url` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '二维码图片地址',
  `qr_code_base64` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '二维码Base64编码(备用)',
  `quick_link` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '快速跳转链接',
  `display_order` int NULL DEFAULT 0 COMMENT '显示顺序',
  `is_enabled` tinyint NULL DEFAULT 1 COMMENT '是否启用(0-禁用, 1-启用)',
  `description` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '描述说明',
  `created_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` tinyint NULL DEFAULT 0 COMMENT '逻辑删除(0-正常, 1-删除)',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_type_enabled`(`type` ASC, `is_enabled` ASC, `deleted` ASC) USING BTREE,
  INDEX `idx_order_enabled`(`is_enabled` ASC, `deleted` ASC, `display_order` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 10 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '客服信息表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for customer_tag
-- ----------------------------
DROP TABLE IF EXISTS `customer_tag`;
CREATE TABLE `customer_tag`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '标签ID',
  `name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '标签名称',
  `user_id` bigint NOT NULL COMMENT '创建者ID（店主ID）',
  `description` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '标签描述',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` tinyint(1) NOT NULL DEFAULT 0 COMMENT '是否删除 0-未删除 1-已删除',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_name`(`name` ASC) USING BTREE,
  INDEX `idx_deleted`(`deleted` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 4 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '客户标签表' ROW_FORMAT = DYNAMIC;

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
) ENGINE = InnoDB AUTO_INCREMENT = 4 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '客户标签成员关联表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for delivery_company
-- ----------------------------
DROP TABLE IF EXISTS `delivery_company`;
CREATE TABLE `delivery_company`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `delivery_id` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL COMMENT '微信运力公司编码',
  `delivery_name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL COMMENT '运力公司名称',
  `sort_order` int NULL DEFAULT 0 COMMENT '排序',
  `status` tinyint NULL DEFAULT 1 COMMENT '状态: 1-启用 0-禁用',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_delivery_id`(`delivery_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1509 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '微信运力公司表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for delivery_template
-- ----------------------------
DROP TABLE IF EXISTS `delivery_template`;
CREATE TABLE `delivery_template`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '模板名称',
  `type` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '发货类型：fixed=固定运费,free=包邮,distance=按距离估算,express=快递模板',
  `fixed_price` decimal(10, 2) NULL DEFAULT NULL COMMENT '固定运费金额',
  `express_company` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '快递公司',
  `is_default` tinyint NULL DEFAULT 0 COMMENT '是否默认：0=否，1=是',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` tinyint NULL DEFAULT 0 COMMENT '逻辑删除：0=正常，1=已删除',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_is_default`(`is_default` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 2 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '发货模板表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for dynamic_comment
-- ----------------------------
DROP TABLE IF EXISTS `dynamic_comment`;
CREATE TABLE `dynamic_comment`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `dynamic_id` bigint NOT NULL COMMENT '动态ID',
  `user_id` bigint NOT NULL COMMENT '评论用户ID',
  `parent_id` bigint NULL DEFAULT 0 COMMENT '父评论ID，0表示一级评论',
  `content` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '评论内容',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_dynamic_id`(`dynamic_id` ASC) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_parent_id`(`parent_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '动态评论表' ROW_FORMAT = DYNAMIC;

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
) ENGINE = InnoDB AUTO_INCREMENT = 2 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '动态点赞表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for fee_rate_config
-- ----------------------------
DROP TABLE IF EXISTS `fee_rate_config`;
CREATE TABLE `fee_rate_config`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `merchant_type` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '商户类型: PERSONAL=个人, ENTERPRISE=企业/个体户',
  `fee_type` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '费率类型: SETTLE=结算, CASH=取现',
  `cycle_type` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '周期类型: T1/D1/D0/DM/TS',
  `fee_rate` decimal(10, 4) NOT NULL DEFAULT 0.0000 COMMENT '费率(百分比，如0.05表示0.05%)',
  `fixed_amt` decimal(10, 2) NOT NULL DEFAULT 0.00 COMMENT '固定金额',
  `status` tinyint(1) NOT NULL DEFAULT 1 COMMENT '状态: 1=启用, 0=禁用',
  `remark` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_type_cycle`(`merchant_type` ASC, `fee_type` ASC, `cycle_type` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 15 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '费率配置表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for image_search_service_config
-- ----------------------------
DROP TABLE IF EXISTS `image_search_service_config`;
CREATE TABLE `image_search_service_config`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `service_name` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '服务名称',
  `service_code` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '服务编码',
  `base_url` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '搜图服务基础地址',
  `search_products_path` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT '/image-proud/search/products' COMMENT '商品搜图接口路径',
  `enabled` tinyint NOT NULL DEFAULT 1 COMMENT '是否启用：0禁用，1启用',
  `is_default` tinyint NOT NULL DEFAULT 0 COMMENT '是否默认服务：0否，1是',
  `timeout_ms` int NOT NULL DEFAULT 3000 COMMENT '请求超时时间，单位毫秒',
  `remark` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_service_code`(`service_code` ASC) USING BTREE,
  INDEX `idx_enabled_default`(`enabled` ASC, `is_default` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 2 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '搜图服务配置表' ROW_FORMAT = Dynamic;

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
  `biz_type` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'system' COMMENT '业务类型：system-系统通知, order_status-订单状态, order_ship-发货通知, vip_expire-会员到期, commission-佣金, benefit-权益开通, chat-聊天, announcement-公告',
  `biz_id` bigint NULL DEFAULT NULL COMMENT '业务ID',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_sender_id`(`sender_id` ASC) USING BTREE,
  INDEX `idx_item_type`(`item_type` ASC) USING BTREE,
  INDEX `idx_is_read`(`is_read` ASC) USING BTREE,
  INDEX `idx_priority`(`priority` ASC) USING BTREE,
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 2065189670996774913 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '信箱消息表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for intervention_evidence
-- ----------------------------
DROP TABLE IF EXISTS `intervention_evidence`;
CREATE TABLE `intervention_evidence`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `intervention_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '介入编号',
  `order_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '订单号',
  `submitter_id` bigint NOT NULL COMMENT '提交人ID',
  `submitter_type` tinyint NOT NULL COMMENT '提交人类型: 1-买家, 2-卖家, 3-平台客服',
  `evidence_type` tinyint NULL DEFAULT 1 COMMENT '证据类型: 1-图片, 2-视频, 3-文档',
  `images` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL COMMENT '证据图片(JSON数组)',
  `description` varchar(1000) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '证据说明',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_intervention_no`(`intervention_no` ASC) USING BTREE,
  INDEX `idx_order_no`(`order_no` ASC) USING BTREE,
  INDEX `idx_submitter_id`(`submitter_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '介入补充证据表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for intervention_reply
-- ----------------------------
DROP TABLE IF EXISTS `intervention_reply`;
CREATE TABLE `intervention_reply`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `intervention_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '介入单号',
  `reply_type` tinyint NOT NULL DEFAULT 1 COMMENT '回复类型: 1-普通回复, 2-要求买家补充, 3-要求卖家补充',
  `content` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '回复内容',
  `images` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '附件图片(JSON数组)',
  `operator_id` bigint NOT NULL COMMENT '操作人ID',
  `operator_name` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '操作人姓名',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_intervention_no`(`intervention_no` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '介入回复记录表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for invite_relation
-- ----------------------------
DROP TABLE IF EXISTS `invite_relation`;
CREATE TABLE `invite_relation`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '涓婚敭ID',
  `inviter_id` bigint NOT NULL COMMENT '閭??浜虹敤鎴稩D',
  `invitee_id` bigint NOT NULL COMMENT '琚?個璇蜂汉鐢ㄦ埛ID',
  `invite_code` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '閭??鐮',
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
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '邮件联系人关系' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for marketing_config
-- ----------------------------
DROP TABLE IF EXISTS `marketing_config`;
CREATE TABLE `marketing_config`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `config_type` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '配置类型: CLIENT_DOWNLOAD, WECHAT_FOLLOW',
  `config_content` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT 'JSON格式内容',
  `is_enabled` tinyint(1) NOT NULL DEFAULT 1 COMMENT '0.禁用 1.启用',
  `version` int NOT NULL DEFAULT 1 COMMENT '版本号',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `idx_config_type`(`config_type` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 3 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '营销配置表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for marketing_config_history
-- ----------------------------
DROP TABLE IF EXISTS `marketing_config_history`;
CREATE TABLE `marketing_config_history`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `config_id` bigint NOT NULL,
  `config_type` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `config_content` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `version` int NOT NULL,
  `remark` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_config_id`(`config_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 38 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '配置历史表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for membership_benefit_define
-- ----------------------------
DROP TABLE IF EXISTS `membership_benefit_define`;
CREATE TABLE `membership_benefit_define`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '权益ID',
  `benefit_name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '权益名称',
  `benefit_desc` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '权益描述',
  `benefit_icon` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '权益图标URL',
  `page_paths` json NULL COMMENT '前端页面路径（JSON数组）',
  `api_paths` json NULL COMMENT '后端API路径（JSON数组）',
  `sort_order` int NULL DEFAULT 0 COMMENT '排序',
  `benefit_code` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '权益编码（用于前端传参标识）',
  `status` tinyint NULL DEFAULT 1 COMMENT '状态：0-禁用，1-启用',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` tinyint NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_status_deleted`(`status` ASC, `deleted` ASC) USING BTREE,
  INDEX `idx_sort_order`(`sort_order` ASC) USING BTREE,
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 13 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '权益定义表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for membership_package_benefit
-- ----------------------------
DROP TABLE IF EXISTS `membership_package_benefit`;
CREATE TABLE `membership_package_benefit`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '关联ID',
  `package_id` bigint NOT NULL COMMENT '套餐ID（关联admin_package.id）',
  `benefit_id` bigint NOT NULL COMMENT '权益ID（关联membership_benefit_define.id）',
  `is_enabled` tinyint NULL DEFAULT 1 COMMENT '是否启用：0-否，1-是',
  `benefit_value` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '权益值（如空间大小具体值：300G/1T/无限）',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_package_benefit`(`package_id` ASC, `benefit_id` ASC) USING BTREE COMMENT '套餐与权益组合唯一',
  INDEX `idx_package_id`(`package_id` ASC) USING BTREE,
  INDEX `idx_benefit_id`(`benefit_id` ASC) USING BTREE,
  INDEX `idx_is_enabled`(`is_enabled` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 590 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '套餐权益关联表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for merchant_account
-- ----------------------------
DROP TABLE IF EXISTS `merchant_account`;
CREATE TABLE `merchant_account`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL,
  `channel` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `merchant_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `rate_plan` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `status` tinyint NULL DEFAULT 1,
  `config_json` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL,
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_channel_mch`(`channel` ASC, `merchant_no` ASC) USING BTREE,
  INDEX `idx_user_channel`(`user_id` ASC, `channel` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 19 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '支付渠道商户配置' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for merchant_attachment
-- ----------------------------
DROP TABLE IF EXISTS `merchant_attachment`;
CREATE TABLE `merchant_attachment`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `apply_no` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `type` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `uri` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `hash` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_apply_type`(`apply_no` ASC, `type` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '进件申请的附件文件' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for merchant_onboard
-- ----------------------------
DROP TABLE IF EXISTS `merchant_onboard`;
CREATE TABLE `merchant_onboard`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `apply_no` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `user_id` bigint NOT NULL,
  `merchant_type` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `merchant_name` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `short_name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `mcc` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `province` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `city` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `district` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `address` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `status` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT 'SUBMITTED',
  `channel_mask` int NULL DEFAULT 0,
  `reject_reason` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `reject_reason_code` varchar(300) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT 'reject_reason_code',
  `merchant_no` varchar(300) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '商户号',
  `huifu_id` varchar(300) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '商户号（斗拱）',
  `reviewer_id` bigint NULL DEFAULT NULL COMMENT '审核人id',
  `reviewer_Name` varchar(300) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '审核人姓名',
  `review_Time` datetime NULL DEFAULT NULL COMMENT '审核时间',
  `review_Comment` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '审核备注',
  `status_Change_Time` datetime NULL DEFAULT NULL COMMENT '上次状态变更时间',
  `supplement_Count` int NULL DEFAULT NULL COMMENT '补件次数',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `token_no` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `wx_aipay_mcc` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '微信支付宝类目',
  `yl_mcc` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '银联类目',
  `huifu_apply_no` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '汇付进件申请单号（进件返回）',
  `busi_apply_no` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '汇付业务申请单号（业务开通返回）',
  `busi_open_status` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'PENDING' COMMENT '业务开通整体状态：PENDING-待开通,PROCESSING-处理中,SUCCESS-成功,FAILED-失败',
  `busi_open_error` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '业务开通失败原因',
  `wx_status` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '微信开通状态：Y-成功,N-失败,P-处理中',
  `ali_status` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '支付宝开通状态',
  `union_status` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '银联二维码开通状态',
  `bank_status` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '银行卡开通状态',
  `agreement_status` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '协议签署状态：Y-已签署,N-未签署,P-待签署',
  `mer_stat` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '汇付商户状态：NORMAL-正常,FREEZEWITHDRAWAL-冻结出金,CANCEL-注销,FREEZEDEPOSIT-冻结入金',
  `wx_sub_mer_id` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '微信子商户号',
  `ali_sub_mer_id` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '支付宝子商户号',
  `union_bank_mer_code` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '银联商户号',
  `bank_card_mer_code` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '银行卡商户号',
  `last_query_time` datetime NULL DEFAULT NULL COMMENT '最后查询汇付API时间',
  `wx_applyment_stat` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '微信实名认证状态码',
  `wx_realname_qrcode_url` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '微信实名认证二维码URL',
  `wx_realname_qrcode_hash` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '微信实名认证二维码内容摘要',
  `wx_authorize_stat` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '微信实名认证授权状态（0-未授权，1-已授权）',
  `wx_realname_last_sync_time` datetime NULL DEFAULT NULL COMMENT '微信实名认证最近同步时间',
  `wx_reject_reason` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '微信实名认证拒绝/冻结原因',
  `wx_config_status` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '微信商户配置状态',
  `wx_config_req_seq_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '微信商户配置请求流水',
  `wx_config_trigger_time` datetime NULL DEFAULT NULL COMMENT '微信商户配置触发时间',
  `wx_config_error` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '微信商户配置失败原因',
  `wx_config_retry_count` int NULL DEFAULT NULL COMMENT '微信商户配置自动重试次数',
  `ali_applyment_stat` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '支付宝实名认证状态码',
  `ali_realname_qrcode_url` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '支付宝实名认证二维码URL',
  `ali_authorize_stat` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '支付宝经办人授权状态',
  `ali_smid` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '支付宝商户号(SMID)',
  `ali_reject_reason` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '支付宝实名认证拒绝原因',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_apply_no`(`apply_no` ASC) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 24 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '进件申请的主要信息' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for merchant_onboard_detail
-- ----------------------------
DROP TABLE IF EXISTS `merchant_onboard_detail`;
CREATE TABLE `merchant_onboard_detail`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `apply_no` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `version` int NOT NULL DEFAULT 1,
  `payload_json` longtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL,
  `result_json` longtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '返回数据存储',
  `query_result_json` longtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '汇付查询商户详情API返回的完整JSON',
  `query_time` datetime NULL DEFAULT NULL COMMENT '查询时间',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_apply_no`(`apply_no` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 24 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '进件申请的详细信息（JSON格式存储）' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for merchant_onboard_log
-- ----------------------------
DROP TABLE IF EXISTS `merchant_onboard_log`;
CREATE TABLE `merchant_onboard_log`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `apply_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '本地进件申请编号（ONB开头）',
  `huifu_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '汇付商户号',
  `user_id` bigint NULL DEFAULT NULL COMMENT '用户ID',
  `log_type` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '日志类型: REQUEST-主动调用汇付API / CALLBACK-汇付异步回调',
  `api_name` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT 'API标识名，见下方枚举',
  `request_data` mediumtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT 'REQUEST: 发给汇付的请求参数JSON; CALLBACK: 汇付发来的回调原始报文JSON',
  `response_data` mediumtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT 'REQUEST: 汇付同步返回的响应JSON; CALLBACK: 我方处理结果',
  `success` tinyint(1) NULL DEFAULT NULL COMMENT '是否成功: 1-成功 0-失败',
  `resp_code` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '汇付响应码（如 00000000=成功, 90000000=处理中）',
  `resp_desc` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '响应描述/失败原因',
  `cost_ms` int NULL DEFAULT NULL COMMENT 'API调用耗时(毫秒)，仅 REQUEST 类型有值',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_apply_no`(`apply_no` ASC) USING BTREE,
  INDEX `idx_huifu_id`(`huifu_id` ASC) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_api_name`(`api_name` ASC) USING BTREE,
  INDEX `idx_log_type`(`log_type` ASC) USING BTREE,
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 782 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '汇付进件API交互日志表' ROW_FORMAT = DYNAMIC;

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
) ENGINE = InnoDB AUTO_INCREMENT = 250 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '消息信息表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for migration_log
-- ----------------------------
DROP TABLE IF EXISTS `migration_log`;
CREATE TABLE `migration_log`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `version` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `description` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `script_name` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `status` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `execute_time` datetime NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `idx_version`(`version` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '数据库迁移日志表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for move_config
-- ----------------------------
DROP TABLE IF EXISTS `move_config`;
CREATE TABLE `move_config`  (
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `resource_url` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '资源链接',
  `json_config` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT 'json配置',
  `create_time` timestamp NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间戳',
  `update_time` timestamp NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间戳',
  PRIMARY KEY (`user_id`, `resource_url`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '搬家配置表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for new_product_subscription
-- ----------------------------
DROP TABLE IF EXISTS `new_product_subscription`;
CREATE TABLE `new_product_subscription`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL COMMENT '订阅者用户ID',
  `shop_user_id` bigint NOT NULL COMMENT '店铺用户ID',
  `status` int NOT NULL DEFAULT 1 COMMENT '状态：1-已订阅 0-已取消',
  `remain_count` int NOT NULL DEFAULT 0 COMMENT '剩余通知次数',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_user_shop`(`user_id` ASC, `shop_user_id` ASC) USING BTREE,
  INDEX `idx_shop_user_id`(`shop_user_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '上新订阅表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for operation_log
-- ----------------------------
DROP TABLE IF EXISTS `operation_log`;
CREATE TABLE `operation_log`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `module` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '模块',
  `operation` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '操作',
  `user_id` bigint NULL DEFAULT NULL COMMENT '用户ID',
  `username` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '用户名',
  `content` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '操作内容',
  `ip` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT 'IP地址',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_module`(`module` ASC) USING BTREE,
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '操作日志表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for order_complaint
-- ----------------------------
DROP TABLE IF EXISTS `order_complaint`;
CREATE TABLE `order_complaint`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `complaint_no` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '投诉单号',
  `order_id` bigint NOT NULL COMMENT '订单ID',
  `order_no` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '订单号',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `shop_id` bigint NULL DEFAULT NULL COMMENT '店铺ID',
  `complaint_type` tinyint NOT NULL DEFAULT 5 COMMENT '投诉类型：1=商品质量，2=物流问题，3=服务态度，4=虚假宣传，5=其他',
  `complaint_reason` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '投诉原因',
  `complaint_images` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL COMMENT '投诉图片（JSON数组）',
  `refund_amount` decimal(10, 2) NULL DEFAULT NULL COMMENT '申请退款金额',
  `status` tinyint NULL DEFAULT 1 COMMENT '状态：1=待处理，2=处理中，3=已判决，4=已关闭',
  `judge_result` tinyint NULL DEFAULT NULL COMMENT '判决结果：1=买家胜诉，2=卖家胜诉，3=部分退款',
  `judge_reason` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '判决理由',
  `judge_user_id` bigint NULL DEFAULT NULL COMMENT '判决人ID',
  `judge_time` datetime NULL DEFAULT NULL COMMENT '判决时间',
  `contact_phone` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '联系电话',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_complaint_no`(`complaint_no` ASC) USING BTREE,
  INDEX `idx_order_id`(`order_id` ASC) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE,
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE,
  INDEX `idx_judge_time`(`judge_time` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '售后投诉表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for order_info
-- ----------------------------
DROP TABLE IF EXISTS `order_info`;
CREATE TABLE `order_info`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `order_type` int NULL DEFAULT NULL COMMENT '订单类型 1.商品 2.会员 3.代理商',
  `order_no` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '订单号',
  `user_id` bigint NOT NULL COMMENT '买家用户ID',
  `seller_id` bigint NOT NULL COMMENT '卖家用户ID',
  `product_id` bigint NOT NULL COMMENT '商品ID',
  `product_name` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '商品名称',
  `product_image` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '商品图片',
  `product_spec` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '商品规格',
  `quantity` int NOT NULL COMMENT '购买数量',
  `unit_price` decimal(10, 2) NOT NULL COMMENT '单价',
  `shipping_fee` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '运费',
  `total_amount` decimal(10, 2) NOT NULL COMMENT '总金额',
  `pay_order_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '鏀?粯璁㈠崟鍙',
  `transaction_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '微信支付交易单号',
  `pay_method` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '鏀?粯鏂瑰紡',
  `pay_status` tinyint NULL DEFAULT 0 COMMENT '鏀?粯鐘舵?锛?-鏈?敮浠橈紝1-宸叉敮浠橈紝2-閮ㄥ垎閫??锛?-鍏ㄩ?閫??',
  `refund_amount` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '宸查?娆鹃噾棰',
  `refund_time` datetime NULL DEFAULT NULL COMMENT '閫??瀹屾垚鏃堕棿',
  `order_status` tinyint(1) NULL DEFAULT 0 COMMENT '  // 0-待付款，1-已付款，2-付款失败，3-待发货，4-待收货，5-已完成，6-已取消，7-退款中，8-已退款，9-部分退款',
  `pay_time` datetime NULL DEFAULT NULL COMMENT '支付时间',
  `ship_time` datetime NULL DEFAULT NULL COMMENT '发货时间',
  `receive_time` datetime NULL DEFAULT NULL COMMENT '收货时间',
  `cancel_time` datetime NULL DEFAULT NULL COMMENT '取消时间',
  `cancel_reason` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '取消原因',
  `address_id` bigint NULL DEFAULT NULL COMMENT '收货地址ID',
  `receiver_info` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '收货人信息，JSON格式',
  `remark` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '订单备注（JSON格式，包含退款信息、退货物流信息等）',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` tinyint(1) NULL DEFAULT 0 COMMENT '逻辑删除标识：0-未删除，1-已删除',
  `logistics_company` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '物流公司（单包裹）',
  `tracking_no` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '运单号',
  `waybill_token` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '微信物流查询token',
  `delivery_id` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '微信运力公司编码',
  `logistics_status` tinyint NULL DEFAULT 0 COMMENT '物流状态: 0-待上报 1-已上报 2-上报失败',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_order_no`(`order_no` ASC) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_seller_id`(`seller_id` ASC) USING BTREE,
  INDEX `idx_order_status`(`order_status` ASC) USING BTREE,
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE,
  INDEX `idx_pay_order_no`(`pay_order_no` ASC) USING BTREE,
  INDEX `idx_pay_status`(`pay_status` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 791 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '订单信息表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for order_intervention
-- ----------------------------
DROP TABLE IF EXISTS `order_intervention`;
CREATE TABLE `order_intervention`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `intervention_no` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '介入编号',
  `order_id` bigint NOT NULL COMMENT '订单ID',
  `order_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '订单号',
  `applicant_id` bigint NULL DEFAULT NULL COMMENT '申请人ID',
  `applicant_type` tinyint NULL DEFAULT NULL COMMENT '申请人类型: 1-买家, 2-卖家',
  `intervention_type` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '干预类型',
  `reason` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '干预原因',
  `evidence_images` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '证据图片(JSON数组)',
  `evidence_desc` varchar(1000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '证据说明',
  `status` tinyint NULL DEFAULT 0 COMMENT '状态: 0-待受理, 1-受理中, 2-判决中, 3-已判决',
  `operator_id` bigint NULL DEFAULT NULL COMMENT '操作人ID',
  `operator_name` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '操作人姓名',
  `result` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '处理结果',
  `judgment_result` tinyint NULL DEFAULT NULL COMMENT '判决结果: 1-支持买家, 2-支持卖家, 3-各退一步',
  `judgment_time` datetime NULL DEFAULT NULL COMMENT '判决时间',
  `accept_time` datetime NULL DEFAULT NULL COMMENT '受理时间',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `compensation_amount` decimal(10, 2) NULL DEFAULT NULL COMMENT '退款金额/补偿金额（部分退款时记录）',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_intervention_no`(`intervention_no` ASC) USING BTREE,
  INDEX `idx_order_id`(`order_id` ASC) USING BTREE,
  INDEX `idx_applicant_id`(`applicant_id` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '订单人工干预表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for order_item
-- ----------------------------
DROP TABLE IF EXISTS `order_item`;
CREATE TABLE `order_item`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `order_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `product_id` bigint NOT NULL,
  `product_name` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `product_image` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL,
  `product_spec` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `product_desc` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '商品描述快照',
  `original_price` decimal(10, 2) NULL DEFAULT NULL COMMENT '商品原价快照',
  `seller_id` bigint NULL DEFAULT NULL COMMENT '卖家ID',
  `seller_nickname` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '卖家昵称快照',
  `seller_avatar` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '卖家头像快照',
  `quantity` int NOT NULL,
  `unit_price` decimal(10, 2) NOT NULL,
  `total_amount` decimal(12, 2) NOT NULL,
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_order_no`(`order_no` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 596 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '订单商品明细表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for order_package
-- ----------------------------
DROP TABLE IF EXISTS `order_package`;
CREATE TABLE `order_package`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `order_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '订单号',
  `logistics_company` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '物流公司',
  `tracking_no` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '快递单号/运单号',
  `waybill_token` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '微信物流查询token',
  `delivery_id` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '微信运力公司编码',
  `logistics_status` tinyint NULL DEFAULT 0 COMMENT '物流状态',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` tinyint(1) NOT NULL DEFAULT 0 COMMENT '逻辑删除标识(0:未删除,1:已删除)',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_order_no`(`order_no` ASC) USING BTREE,
  INDEX `idx_tracking_no`(`tracking_no` ASC) USING BTREE,
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 80 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '订单包裹表' ROW_FORMAT = DYNAMIC;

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
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '订单包裹项关联表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for order_review
-- ----------------------------
DROP TABLE IF EXISTS `order_review`;
CREATE TABLE `order_review`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `review_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '评价编号',
  `order_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '订单号',
  `order_item_id` bigint NULL DEFAULT NULL COMMENT '订单商品项ID(可选,支持单品评价)',
  `user_id` bigint NOT NULL COMMENT '评价人ID(买家)',
  `user_name` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '评价人昵称',
  `user_avatar` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '评价人头像',
  `shop_id` bigint NOT NULL COMMENT '店铺ID',
  `seller_id` bigint NOT NULL COMMENT '卖家ID',
  `product_id` bigint NOT NULL COMMENT '商品ID',
  `product_name` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '商品名称',
  `product_image` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '商品图片',
  `product_spec` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '商品规格',
  `rating` tinyint NOT NULL DEFAULT 5 COMMENT '综合评分(1-5星)',
  `rating_quality` tinyint NULL DEFAULT 5 COMMENT '商品质量评分',
  `rating_service` tinyint NULL DEFAULT 5 COMMENT '服务态度评分',
  `rating_logistics` tinyint NULL DEFAULT 5 COMMENT '物流速度评分',
  `content` varchar(1000) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '评价内容',
  `images` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL COMMENT '评价图片(JSON数组)',
  `is_anonymous` tinyint NULL DEFAULT 0 COMMENT '是否匿名: 0-否, 1-是',
  `reply_content` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '商家回复内容',
  `reply_time` datetime NULL DEFAULT NULL COMMENT '商家回复时间',
  `append_content` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '追加评价内容',
  `append_images` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL COMMENT '追加评价图片(JSON数组)',
  `append_time` datetime NULL DEFAULT NULL COMMENT '追加评价时间',
  `append_reply` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '追加评价商家回复',
  `append_reply_time` datetime NULL DEFAULT NULL COMMENT '追加评价回复时间',
  `status` tinyint NULL DEFAULT 1 COMMENT '状态: 0-隐藏/删除, 1-正常显示, 2-待审核',
  `is_top` tinyint NULL DEFAULT 0 COMMENT '是否置顶: 0-否, 1-是',
  `like_count` int NULL DEFAULT 0 COMMENT '点赞数',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_review_no`(`review_no` ASC) USING BTREE,
  UNIQUE INDEX `uk_order_product`(`order_no` ASC, `product_id` ASC) USING BTREE,
  INDEX `idx_order_no`(`order_no` ASC) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_shop_id`(`shop_id` ASC) USING BTREE,
  INDEX `idx_seller_id`(`seller_id` ASC) USING BTREE,
  INDEX `idx_product_id`(`product_id` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE,
  INDEX `idx_rating`(`rating` ASC) USING BTREE,
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '订单评价表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for order_state_log
-- ----------------------------
DROP TABLE IF EXISTS `order_state_log`;
CREATE TABLE `order_state_log`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `order_id` bigint NOT NULL COMMENT '订单ID',
  `order_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '订单号',
  `from_status` int NULL DEFAULT NULL COMMENT '原状态码',
  `to_status` int NULL DEFAULT NULL COMMENT '目标状态码',
  `from_state` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '原状态',
  `to_state` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '目标状态',
  `event` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '触发事件',
  `operator_id` bigint NULL DEFAULT NULL COMMENT '操作人ID',
  `operator_type` int NULL DEFAULT NULL COMMENT '操作人类型: 1-买家, 2-卖家, 3-系统, 4-管理员',
  `operator_name` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '操作人姓名',
  `remark` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_order_id`(`order_id` ASC) USING BTREE,
  INDEX `idx_order_no`(`order_no` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 11 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '订单状态日志表' ROW_FORMAT = DYNAMIC;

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
  `service_app_id` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '服务号应用ID（用于微信服务号支付场景）',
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
  `supported_payments` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL,
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_channel_code`(`channel_code` ASC) USING BTREE,
  INDEX `idx_is_enabled`(`is_enabled` ASC) USING BTREE,
  INDEX `idx_sort_order`(`sort_order` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 6 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '支付渠道参数配置' ROW_FORMAT = DYNAMIC;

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
  `pay_amt` decimal(14, 2) NULL DEFAULT NULL COMMENT '消费者实付金额(pay_amt)',
  `settlement_amt` decimal(14, 2) NULL DEFAULT NULL COMMENT '结算金额(settlement_amt)',
  `fee_amount` decimal(14, 2) NULL DEFAULT NULL COMMENT '手续费金额(fee_amount)',
  `debit_type` char(1) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '借贷记标识:D-借记卡,C-贷记卡,0-其他',
  `notify_type` tinyint NULL DEFAULT NULL COMMENT '通知类型:1-通道通知,2-账务通知',
  `currency` varchar(8) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT 'CNY' COMMENT '货币',
  `pay_method` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '支付方式：WECHAT_MP,ALIPAY_MP,BALANCE等',
  `pay_scene` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '支付场景：MINI_PROGRAM,APP,H5,PC等',
  `pay_status` tinyint NOT NULL DEFAULT 1 COMMENT '支付状态：1-待支付，2-支付中，3-支付成功，4-支付失败，5-已关闭，6-已退款',
  `third_pay_no` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '第三方支付流水号',
  `channel_trade_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '渠道交易号(out_trans_id,微信/支付宝原始交易号)',
  `party_order_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '用户账单商户订单号(party_order_id)',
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
  `pay_type` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '实际支付方式：WECHAT-微信支付,ALIPAY-支付宝支付,UNIONPAY-银联二维码,DCEP-数字人民币,DOUYIN-抖音支付',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_pay_order_no`(`pay_order_no` ASC) USING BTREE,
  INDEX `idx_biz_order_no`(`biz_order_no` ASC) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_merchant_id`(`merchant_id` ASC) USING BTREE,
  INDEX `idx_pay_status`(`pay_status` ASC) USING BTREE,
  INDEX `idx_pay_method`(`pay_method` ASC) USING BTREE,
  INDEX `idx_third_pay_no`(`third_pay_no` ASC) USING BTREE,
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE,
  INDEX `idx_expire_time`(`expire_time` ASC) USING BTREE,
  INDEX `idx_payment_order_channel_trade_no`(`channel_trade_no` ASC) USING BTREE,
  INDEX `idx_payment_order_party_order_id`(`party_order_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 678 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '支付交易订单' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for product_attr_tag
-- ----------------------------
DROP TABLE IF EXISTS `product_attr_tag`;
CREATE TABLE `product_attr_tag`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `tag_type` tinyint(1) NOT NULL COMMENT '标签类型：1-规格，2-颜色',
  `name` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '标签名称',
  `color_hex` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '颜色值（HEX），仅颜色类可用',
  `is_system` tinyint(1) NOT NULL DEFAULT 0 COMMENT '是否系统内置：0-否，1-是',
  `owner_user_id` bigint NOT NULL DEFAULT 0 COMMENT '所属用户ID：0-系统内置，其它-用户自定义',
  `sort_order` int NOT NULL DEFAULT 0 COMMENT '排序',
  `status` tinyint(1) NOT NULL DEFAULT 1 COMMENT '状态：0-禁用，1-启用',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` tinyint(1) NOT NULL DEFAULT 0 COMMENT '逻辑删除标识：0-未删除，1-已删除',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_type_owner_name_deleted`(`tag_type` ASC, `owner_user_id` ASC, `name` ASC, `deleted` ASC) USING BTREE,
  INDEX `idx_type_owner`(`tag_type` ASC, `owner_user_id` ASC) USING BTREE,
  INDEX `idx_system`(`tag_type` ASC, `is_system` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 16 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '商品规格/颜色标签库' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for product_category
-- ----------------------------
DROP TABLE IF EXISTS `product_category`;
CREATE TABLE `product_category`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '用户ID,关联sys_user表',
  `parent_id` bigint NULL DEFAULT 0 COMMENT '父分类ID，0表示一级分类',
  `category_name` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '分类名称',
  `category_icon` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '分类图标',
  `sort_order` int NULL DEFAULT 0 COMMENT '排序',
  `status` tinyint(1) NULL DEFAULT 1 COMMENT '状态：0-禁用，1-启用',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `level` tinyint NOT NULL DEFAULT 1 COMMENT '分类级别：1-一级分类，2-二级分类',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_parent_id`(`parent_id` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1868 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '商品分类表' ROW_FORMAT = DYNAMIC;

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
-- Table structure for product_info
-- ----------------------------
DROP TABLE IF EXISTS `product_info`;
CREATE TABLE `product_info`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '发布用户ID',
  `category_id` bigint NOT NULL COMMENT '分类ID',
  `product_name` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '商品名称',
  `product_desc` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '商品描述',
  `product_images` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '商品图片，JSON格式',
  `main_image` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '主图',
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
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '商品信息表' ROW_FORMAT = DYNAMIC;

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
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '商品点赞表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for product_parse_result
-- ----------------------------
DROP TABLE IF EXISTS `product_parse_result`;
CREATE TABLE `product_parse_result`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `task_id` bigint NULL DEFAULT NULL COMMENT '任务ID',
  `product_name` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '商品名称',
  `product_desc` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '商品描述',
  `price` decimal(10, 2) NULL DEFAULT NULL COMMENT '价格',
  `images` json NULL COMMENT '图片列表',
  `specs` json NULL COMMENT '规格信息',
  `raw_data` longtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '原始数据',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_task_id`(`task_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '商品解析结果表' ROW_FORMAT = DYNAMIC;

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
  `sub_spec_name` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '规则' COMMENT '子规格名称(如规则)',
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
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '商品规格表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for product_sync_task
-- ----------------------------
DROP TABLE IF EXISTS `product_sync_task`;
CREATE TABLE `product_sync_task`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `task_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '任务编号',
  `source_url` varchar(1000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '来源URL',
  `source_type` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '来源类型',
  `status` tinyint NULL DEFAULT 0 COMMENT '状态:0待处理1处理中2成功3失败',
  `product_id` bigint NULL DEFAULT NULL COMMENT '关联商品ID',
  `error_msg` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '错误信息',
  `retry_count` int NULL DEFAULT 0 COMMENT '重试次数',
  `create_user_id` bigint NULL DEFAULT NULL COMMENT '创建人ID',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_task_no`(`task_no` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 32 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '商品同步任务表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for recharge_record
-- ----------------------------
DROP TABLE IF EXISTS `recharge_record`;
CREATE TABLE `recharge_record`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID（自增）',
  `recharge_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '充值单号（唯一标识一次充值）',
  `user_id` bigint NOT NULL COMMENT '用户ID（关联用户表）',
  `amount` decimal(10, 2) NOT NULL COMMENT '充值金额（元，保留2位小数）',
  `pay_method` tinyint NOT NULL COMMENT '支付方式：1-微信支付，2-支付宝，3-银行卡',
  `third_party_order_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '第三方支付单号（如微信/支付宝订单号）',
  `status` tinyint NOT NULL COMMENT '充值状态：1-待支付，2-支付中，3-支付成功，4-支付失败，5-已取消',
  `pay_time` datetime NULL DEFAULT NULL COMMENT '支付时间',
  `remark` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注信息',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '申请时间（自动生成）',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（自动生成）',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_recharge_no`(`recharge_no` ASC) USING BTREE COMMENT '充值单号唯一索引',
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE COMMENT '用户ID查询索引',
  INDEX `idx_status`(`status` ASC) USING BTREE COMMENT '充值状态查询索引',
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE COMMENT '申请时间排序索引'
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '充值记录表' ROW_FORMAT = DYNAMIC;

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
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '推荐统计表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for refund_event_log
-- ----------------------------
DROP TABLE IF EXISTS `refund_event_log`;
CREATE TABLE `refund_event_log`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `refund_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '退款单号',
  `event_type` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '事件类型: APPLY/MODIFY/REJECT/APPROVE/SUPPLEMENT/SELLER_EVIDENCE/RETURN_SHIP/PLATFORM_INTERVENE/REFUND_SUCCESS/REFUND_FAIL/CLOSE/CANCEL',
  `event_role` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '操作角色: buyer/seller/platform/system',
  `event_desc` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '事件描述',
  `event_detail` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '事件详情',
  `operator_id` bigint NULL DEFAULT NULL COMMENT '操作人ID',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_refund_no`(`refund_no` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 5 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '退款事件日志' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for refund_evidence
-- ----------------------------
DROP TABLE IF EXISTS `refund_evidence`;
CREATE TABLE `refund_evidence`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `refund_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL COMMENT '退款单号',
  `submitter_type` tinyint NOT NULL COMMENT '提交人类型：1-买家 2-卖家',
  `submitter_id` bigint NOT NULL COMMENT '提交人ID',
  `images` text CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL COMMENT '凭证图片（JSON数组）',
  `description` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '凭证说明',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_refund_no`(`refund_no` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '退款补充凭证记录' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for refund_order
-- ----------------------------
DROP TABLE IF EXISTS `refund_order`;
CREATE TABLE `refund_order`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '涓婚敭ID',
  `refund_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '閫??鍗曞彿',
  `pay_order_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '鍘熸敮浠樿?鍗曞彿',
  `biz_order_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '涓氬姟璁㈠崟鍙',
  `order_id` bigint NULL DEFAULT NULL COMMENT '订单ID',
  `user_id` bigint NOT NULL COMMENT '鐢宠?閫??鐢ㄦ埛ID',
  `seller_id` bigint NULL DEFAULT NULL COMMENT '卖家ID',
  `refund_type` tinyint NULL DEFAULT 1 COMMENT '退款类型(1-仅退款,2-退货退款)',
  `refund_amount` decimal(15, 2) NOT NULL COMMENT '閫??閲戦?',
  `refund_reason` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '閫??鍘熷洜',
  `evidence_images` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL COMMENT '证据图片(JSON数组)',
  `supplement_images` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL COMMENT '补充凭证图片(JSON数组)',
  `supplement_description` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '补充凭证说明',
  `supplement_time` datetime NULL DEFAULT NULL COMMENT '补充凭证时间',
  `description` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '退款说明',
  `refund_status` tinyint NOT NULL DEFAULT 1 COMMENT '閫??鐘舵?锛?-鐢宠?涓?紝2-閫??涓?紝3-閫??鎴愬姛锛?-閫??澶辫触锛?-宸插叧闂',
  `third_refund_no` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '绗?笁鏂归?娆炬祦姘村彿',
  `refund_time` datetime NULL DEFAULT NULL COMMENT '閫??瀹屾垚鏃堕棿',
  `operator_id` bigint NULL DEFAULT NULL COMMENT '鎿嶄綔浜篒D锛堢?鐞嗗憳瀹℃牳锛',
  `audit_time` datetime NULL DEFAULT NULL COMMENT '瀹℃牳鏃堕棿',
  `audit_remark` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '瀹℃牳澶囨敞',
  `seller_response` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '卖家回复',
  `seller_response_time` datetime NULL DEFAULT NULL COMMENT '卖家回复时间',
  `seller_evidence_images` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL COMMENT '卖家凭证图片(JSON数组)',
  `return_express_company` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '退货快递公司',
  `return_express_no` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '退货快递单号',
  `return_ship_time` datetime NULL DEFAULT NULL COMMENT '退货发货时间',
  `return_remark` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '退货备注',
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
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE,
  INDEX `idx_seller_id`(`seller_id` ASC) USING BTREE,
  INDEX `idx_order_id`(`order_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 3 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '退款申请订单' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for share_log
-- ----------------------------
DROP TABLE IF EXISTS `share_log`;
CREATE TABLE `share_log`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '分享用户ID',
  `share_type` tinyint NOT NULL DEFAULT 1 COMMENT '分享类型：1=商品，2=店铺，3=动态，4=邀请码',
  `share_target` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'WECHAT' COMMENT '分享目标：WECHAT=微信好友，MOMENTS=朋友圈，QQ，QZONE，WEIBO',
  `target_id` bigint NULL DEFAULT NULL COMMENT '目标ID',
  `share_url` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '分享链接',
  `share_title` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '分享标题',
  `share_desc` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '分享描述',
  `share_image` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '分享图片',
  `is_successful` tinyint NULL DEFAULT 1 COMMENT '是否成功：1=是，0=否',
  `click_count` int NULL DEFAULT 0 COMMENT '点击次数',
  `share_date` date NOT NULL COMMENT '分享日期',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_share_date`(`share_date` ASC) USING BTREE,
  INDEX `idx_share_target`(`share_target` ASC) USING BTREE,
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '分享日志表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for shop_info
-- ----------------------------
DROP TABLE IF EXISTS `shop_info`;
CREATE TABLE `shop_info`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '店主用户ID',
  `shop_name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '店铺名称',
  `shop_logo` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '店铺logo',
  `shop_logo_doc_id` bigint NULL DEFAULT NULL COMMENT '店铺logo图片docId(sys_doc.id)',
  `shop_desc` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '店铺描述',
  `shop_link` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '店铺链接后缀',
  `custom_domain` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '自定义域名',
  `custom_domain_audit_status` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '自有域名审核状态：PENDING/APPROVED/REJECTED',
  `custom_domain_audit_reason` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '自有域名审核说明',
  `custom_domain_audit_time` datetime NULL DEFAULT NULL COMMENT '自有域名审核时间',
  `shop_qr_code` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '店铺二维码',
  `shop_qr_code_doc_id` bigint NULL DEFAULT NULL COMMENT '店铺二维码图片docId(sys_doc.id)',
  `shop_status` tinyint(1) NULL DEFAULT 1 COMMENT '店铺状态：0-关闭，1-营业中',
  `is_verified` tinyint(1) NULL DEFAULT 0 COMMENT '是否认证：0-否，1-是',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `banner_json` json NULL,
  `theme` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'default',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_user_id`(`user_id` ASC) USING BTREE,
  UNIQUE INDEX `uk_shop_link`(`shop_link` ASC) USING BTREE,
  INDEX `idx_shop_status`(`shop_status` ASC) USING BTREE,
  INDEX `idx_shop_logo_doc_id`(`shop_logo_doc_id` ASC) USING BTREE,
  INDEX `idx_shop_qr_doc_id`(`shop_qr_code_doc_id` ASC) USING BTREE,
  INDEX `idx_custom_domain_audit_status`(`custom_domain_audit_status` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 612 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '店铺信息表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for shop_link_domain_config
-- ----------------------------
DROP TABLE IF EXISTS `shop_link_domain_config`;
CREATE TABLE `shop_link_domain_config`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `domain_name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '域名名称',
  `base_url` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '店铺链接主域名，含协议',
  `dns_record` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '自有域名需要解析到的IP地址',
  `audit_mode` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT 'MANUAL' COMMENT '自有域名审核模式：AUTO/MANUAL',
  `verification_path` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT '/' COMMENT '自动审核访问路径',
  `enabled` tinyint(1) NOT NULL DEFAULT 1 COMMENT '是否启用',
  `is_default` tinyint(1) NOT NULL DEFAULT 0 COMMENT '是否默认显示',
  `sort_order` int NOT NULL DEFAULT 0 COMMENT '排序',
  `remark` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_enabled_default`(`enabled` ASC, `is_default` ASC) USING BTREE,
  INDEX `idx_sort_order`(`sort_order` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 3 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '店铺链接主域名配置' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for shop_link_history
-- ----------------------------
DROP TABLE IF EXISTS `shop_link_history`;
CREATE TABLE `shop_link_history`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `shop_id` bigint NOT NULL COMMENT '店铺ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `shop_link` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '历史店铺链接后缀',
  `link_title` varchar(60) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '相册链接浏览器标题',
  `link_icon` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '相册链接浏览器图标',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_shop_link`(`shop_link` ASC) USING BTREE,
  INDEX `idx_shop_id`(`shop_id` ASC) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 2 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '店铺链接历史' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for shop_recommend_product
-- ----------------------------
DROP TABLE IF EXISTS `shop_recommend_product`;
CREATE TABLE `shop_recommend_product`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `product_id` bigint NOT NULL COMMENT '商品ID',
  `sort` int NULL DEFAULT 0 COMMENT '排序',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_product_id`(`product_id` ASC) USING BTREE,
  CONSTRAINT `fk_recommend_product` FOREIGN KEY (`product_id`) REFERENCES `sys_product` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
  CONSTRAINT `fk_recommend_user` FOREIGN KEY (`user_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '店铺推荐商品表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for shop_sync_log
-- ----------------------------
DROP TABLE IF EXISTS `shop_sync_log`;
CREATE TABLE `shop_sync_log`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `rule_id` bigint NOT NULL COMMENT '规则ID',
  `sync_type` tinyint NOT NULL COMMENT '同步类型：1-上新同步，2-价格更新，3-下架删除',
  `source_product_id` bigint NULL DEFAULT NULL COMMENT '源商品ID',
  `new_product_id` bigint NULL DEFAULT NULL COMMENT '新商品ID',
  `product_name` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '商品名称',
  `sync_result` json NULL COMMENT '同步结果详情',
  `status` tinyint NULL DEFAULT 0 COMMENT '状态：0-待处理，1-处理中，2-成功，3-失败，4-需确认',
  `confirm_status` tinyint NULL DEFAULT 0 COMMENT '确认状态：0-未确认，1-已确认，2-已拒绝',
  `error_msg` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '错误信息',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `confirm_time` datetime NULL DEFAULT NULL COMMENT '确认时间',
  `complete_time` datetime NULL DEFAULT NULL COMMENT '完成时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_rule_id`(`rule_id` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE,
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 2666 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '店铺同步日志表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for shop_sync_rule
-- ----------------------------
DROP TABLE IF EXISTS `shop_sync_rule`;
CREATE TABLE `shop_sync_rule`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '用户ID（谁设置的规则）',
  `source_shop_id` bigint NOT NULL COMMENT '源店铺ID（被同步的店铺）',
  `source_shop_name` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '源店铺名称',
  `enable_new_product_sync` tinyint(1) NULL DEFAULT 0 COMMENT '是否开启上新自动同步',
  `enable_delete_sync` tinyint(1) NULL DEFAULT 0 COMMENT '是否开启下架自动删除',
  `sync_confirm_required` tinyint(1) NULL DEFAULT 0 COMMENT '同步是否需要确认',
  `delete_confirm_required` tinyint(1) NULL DEFAULT 0 COMMENT '删除是否需要确认',
  `price_markup_type` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'fixed' COMMENT '加价类型：fixed-固定加价，ratio-按比例',
  `price_markup_value` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '加价值（固定金额或百分比）',
  `filter_contact_info` tinyint(1) NULL DEFAULT 0 COMMENT '是否过滤联系方式（手机/微信/二维码）',
  `auto_update_price` tinyint(1) NULL DEFAULT 0 COMMENT '是否自动更新价格/属性',
  `auto_update_stock` tinyint(1) NULL DEFAULT 0 COMMENT '是否自动更新库存',
  `auto_fill_price1` tinyint(1) NULL DEFAULT 0 COMMENT '转发自动填充拿货价',
  `price1_visible_type` int NULL DEFAULT 1 COMMENT '拿货价可见类型：1-私密，2-隐藏',
  `price_visible_type` int NULL DEFAULT 1 COMMENT '售价可见类型：1-公开，2-私密，3-部分可见，4-不给谁看，5-隐藏',
  `price2_visible_type` int NULL DEFAULT 1 COMMENT '批发价可见类型',
  `price3_visible_type` int NULL DEFAULT 1 COMMENT '打包价可见类型',
  `price4_visible_type` int NULL DEFAULT 1 COMMENT '代发价可见类型',
  `wholesale_unit` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT '件' COMMENT '批发销售单位：件/手/打/箱',
  `wholesale_unit_quantity` int NULL DEFAULT 1 COMMENT '批发单位数量（一手等于几件）',
  `wholesale_min_quantity` int NULL DEFAULT 1 COMMENT '批发最小起购量',
  `wholesale_purchase_type` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT '单款' COMMENT '拿款方式：单款/同颜色各规格拿全/各颜色规格拿全等',
  `category_strategy` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT '复制好友标签' COMMENT '分类策略：复制好友标签/自定义标签/复制好友标签和自定义标签',
  `spec_strategy` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT '复制好友标签' COMMENT '规格策略：复制好友标签/自定义规格',
  `viewer_strategy` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT '所有人可见' COMMENT '可见性策略',
  `text_replace_rules` json NULL COMMENT '文案替换规则：[{\"originalText\":\"原文\",\"replaceText\":\"替换\",\"enabled\":true}]',
  `text_append_rules` json NULL COMMENT '文案追加规则：{\"position\":\"begin/end\",\"appendText\":\"文案\",\"enabled\":true}',
  `multi_price_rules` json NULL COMMENT '多价格规则：{\"priceMode\":\"change/keep/remove\",\"priceType\":\"fixed/ratio/uniform/multi\",\"priceMethod\":\"add/subtract\",\"amount\":10,\"roundToTwo\":true,\"removeOriginalPrice\":false,\"removeOfficialPrice\":false,\"multiPriceConfig\":{\"basePrice\":\"售价\",\"calculations\":[{\"priceType\":\"拿货价\",\"operation\":\"add\",\"amount\":5}]}}',
  `sync_status` tinyint(1) NULL DEFAULT 1 COMMENT '同步状态：0-停用，1-启用',
  `last_sync_time` datetime NULL DEFAULT NULL COMMENT '最后一次同步时间',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `remove_original_price` tinyint(1) NULL DEFAULT 0 COMMENT '是否去掉好友已填价格',
  `remove_official_price` tinyint(1) NULL DEFAULT 0 COMMENT '是否去掉好友文案原价',
  `round_to_two_decimal` tinyint(1) NULL DEFAULT 1 COMMENT '是否去掉小数点后两位',
  `uniform_price_value` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '统一价金额',
  `custom_category_list` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL,
  `custom_spec_list` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL,
  `hide_desc_price` tinyint(1) NULL DEFAULT NULL,
  `auto_fill_price` tinyint(1) NULL DEFAULT NULL,
  `enable_auto_update` tinyint(1) NOT NULL DEFAULT 0 COMMENT '是否启用自动更新',
  `auto_update_config` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '自动更新配置(JSON)',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_user_source`(`user_id` ASC, `source_shop_id` ASC) USING BTREE COMMENT '用户和源店铺唯一',
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_sync_status`(`sync_status` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 18 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '店铺同步规则表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for shopping_cart
-- ----------------------------
DROP TABLE IF EXISTS `shopping_cart`;
CREATE TABLE `shopping_cart`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `product_id` bigint NOT NULL COMMENT '商品ID',
  `product_spec` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '商品规格',
  `quantity` int NOT NULL COMMENT '数量',
  `selected` tinyint(1) NULL DEFAULT 1 COMMENT '是否选中：0-否，1-是',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_user_product_spec`(`user_id` ASC, `product_id` ASC, `product_spec` ASC) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '购物车表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for sms_log
-- ----------------------------
DROP TABLE IF EXISTS `sms_log`;
CREATE TABLE `sms_log`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `phone` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '手机号',
  `content` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '短信内容',
  `sms_type` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '短信类型：VERIFY_CODE, ORDER_NOTIFY, VIP_EXPIRE',
  `template_id` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '模板ID',
  `template_params` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '模板参数（JSON格式）',
  `send_status` tinyint NULL DEFAULT 2 COMMENT '发送状态：0-失败，1-成功，2-发送中',
  `message_id` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '第三方消息ID',
  `error_msg` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '错误信息',
  `user_id` bigint NULL DEFAULT NULL COMMENT '用户ID',
  `ip_address` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT 'IP地址',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_phone`(`phone` ASC) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 34 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '短信日志表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for storage_auto_cleanup_config
-- ----------------------------
DROP TABLE IF EXISTS `storage_auto_cleanup_config`;
CREATE TABLE `storage_auto_cleanup_config`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `enabled` tinyint(1) NOT NULL DEFAULT 0 COMMENT '是否启用自动清理: 0-否, 1-是',
  `cleanup_interval_days` int NOT NULL DEFAULT 3 COMMENT '清理间隔(天)',
  `retain_months` int NOT NULL DEFAULT 6 COMMENT '保留近几个月的图文',
  `exclude_product_ids` json NULL COMMENT '排除的商品ID列表(不允许清理)',
  `last_cleanup_time` datetime NULL DEFAULT NULL COMMENT '上次自动清理时间',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_user_id`(`user_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 30 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '用户自动清理配置' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for storage_package
-- ----------------------------
DROP TABLE IF EXISTS `storage_package`;
CREATE TABLE `storage_package`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL COMMENT '套餐名称',
  `storage_gb` int NOT NULL COMMENT '存储容量(GB)',
  `price` decimal(10, 2) NOT NULL COMMENT '售价(元)',
  `original_price` decimal(10, 2) NULL DEFAULT NULL COMMENT '原价(元)',
  `description` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '套餐描述',
  `sort_order` int NULL DEFAULT 0 COMMENT '排序',
  `status` tinyint NULL DEFAULT 1 COMMENT '1=启用 0=禁用',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted` tinyint NULL DEFAULT 0,
  `duration_type` int NULL DEFAULT NULL COMMENT '时长类型：1=周,2=月,3=季,4=半年,5=年,6=2年,7=3年',
  `duration_value` int NULL DEFAULT NULL COMMENT '时长天数（根据duration_type自动计算）',
  `mp_product_id` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '微信虚拟商品id',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `mp_product_id`(`mp_product_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 9 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '存储扩容套餐' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for storage_recycle_bin
-- ----------------------------
DROP TABLE IF EXISTS `storage_recycle_bin`;
CREATE TABLE `storage_recycle_bin`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `doc_id` bigint NOT NULL COMMENT '图片ID(sys_doc.id)',
  `file_name` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '文件名',
  `size_bytes` bigint NOT NULL DEFAULT 0 COMMENT '文件大小(字节)',
  `thumbnail` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '缩略图URL',
  `product_ids` json NULL COMMENT '关联的商品ID列表',
  `expire_time` datetime NOT NULL COMMENT '过期时间(30天后彻底删除)',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '删除时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_doc_id`(`doc_id` ASC) USING BTREE,
  INDEX `idx_expire_time`(`expire_time` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 57 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '图片回收站' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for sys_doc
-- ----------------------------
DROP TABLE IF EXISTS `sys_doc`;
CREATE TABLE `sys_doc`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键docId',
  `owner_user_id` bigint NOT NULL COMMENT '归属用户ID(上传者/素材所有者)',
  `source_type` tinyint NULL DEFAULT NULL COMMENT '来源大类：1用户 2商品 3店铺',
  `storage_type` tinyint NOT NULL COMMENT '当前生效存储：1本地 2COS 3OSS',
  `local_key` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '本地存储key(相对uploads，如 qrcode/xxx.png)',
  `cos_key` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT 'COS对象key(如 product/2026/02/xxx.png)',
  `oss_key` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT 'OSS对象key(预留)',
  `original_name` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '原始文件名',
  `mime_type` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT 'MIME类型',
  `ext` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '扩展名(不含.)',
  `size_bytes` bigint NULL DEFAULT NULL COMMENT '文件大小(字节)',
  `width` int NULL DEFAULT NULL COMMENT '图片宽(px)',
  `height` int NULL DEFAULT NULL COMMENT '图片高(px)',
  `sha256` char(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '内容哈希(可用于去重/校验)',
  `status` tinyint NOT NULL DEFAULT 1 COMMENT '状态：1有效 0禁用/不可用',
  `deleted` tinyint NOT NULL DEFAULT 0 COMMENT '逻辑删除：0未删 1已删',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `phash` bigint NULL DEFAULT NULL COMMENT '感知哈希(64bit pHash, 用于视觉相似度检测)',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_doc_local_key`(`local_key` ASC) USING BTREE,
  UNIQUE INDEX `uk_doc_cos_key`(`cos_key` ASC) USING BTREE,
  UNIQUE INDEX `uk_doc_oss_key`(`oss_key` ASC) USING BTREE,
  INDEX `idx_doc_owner_time`(`owner_user_id` ASC, `create_time` ASC) USING BTREE,
  INDEX `idx_doc_source_type`(`source_type` ASC) USING BTREE,
  INDEX `idx_doc_storage_type`(`storage_type` ASC) USING BTREE,
  INDEX `idx_doc_sha256`(`sha256` ASC) USING BTREE,
  INDEX `idx_doc_owner_update`(`owner_user_id` ASC, `update_time` ASC, `id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 33650 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '图片资产表(业务通过docId引用)' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for sys_doc_copy1
-- ----------------------------
DROP TABLE IF EXISTS `sys_doc_copy1`;
CREATE TABLE `sys_doc_copy1`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键docId',
  `owner_user_id` bigint NOT NULL COMMENT '归属用户ID(上传者/素材所有者)',
  `source_type` tinyint NULL DEFAULT NULL COMMENT '来源大类：1用户 2商品 3店铺',
  `storage_type` tinyint NOT NULL COMMENT '当前生效存储：1本地 2COS 3OSS',
  `local_key` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '本地存储key(相对uploads，如 qrcode/xxx.png)',
  `cos_key` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT 'COS对象key(如 product/2026/02/xxx.png)',
  `oss_key` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT 'OSS对象key(预留)',
  `original_name` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '原始文件名',
  `mime_type` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT 'MIME类型',
  `ext` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '扩展名(不含.)',
  `size_bytes` bigint NULL DEFAULT NULL COMMENT '文件大小(字节)',
  `width` int NULL DEFAULT NULL COMMENT '图片宽(px)',
  `height` int NULL DEFAULT NULL COMMENT '图片高(px)',
  `sha256` char(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '内容哈希(可用于去重/校验)',
  `status` tinyint NOT NULL DEFAULT 1 COMMENT '状态：1有效 0禁用/不可用',
  `deleted` tinyint NOT NULL DEFAULT 0 COMMENT '逻辑删除：0未删 1已删',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `phash` bigint NULL DEFAULT NULL COMMENT '感知哈希(64bit pHash, 用于视觉相似度检测)',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_doc_local_key`(`local_key` ASC) USING BTREE,
  UNIQUE INDEX `uk_doc_cos_key`(`cos_key` ASC) USING BTREE,
  UNIQUE INDEX `uk_doc_oss_key`(`oss_key` ASC) USING BTREE,
  INDEX `idx_doc_owner_time`(`owner_user_id` ASC, `create_time` ASC) USING BTREE,
  INDEX `idx_doc_source_type`(`source_type` ASC) USING BTREE,
  INDEX `idx_doc_storage_type`(`storage_type` ASC) USING BTREE,
  INDEX `idx_doc_sha256`(`sha256` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 190821 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '图片资产表(业务通过docId引用)' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for sys_product
-- ----------------------------
DROP TABLE IF EXISTS `sys_product`;
CREATE TABLE `sys_product`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `name` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '商品名称',
  `description` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '商品描述',
  `image_list` json NULL COMMENT '商品图片列表',
  `image_doc_ids` longtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '商品轮播图docId列表(JSON数组，如 [1,2,3])',
  `detail_list` json NULL COMMENT '商品详情图列表',
  `detail_doc_ids` longtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '商品详情图docId列表(JSON数组，如 [11,12])',
  `viewer` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '谁可以看\r\n\r\n 1.自己可见 0.所有人可见',
  `category_list` json NULL COMMENT '标签分类列表',
  `source_list` json NULL COMMENT '来源列表',
  `barcode` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '条形码',
  `product_code` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '货号',
  `delivery_method` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'a' COMMENT '发货方式：a-固定价值，b-包邮，c-根据买家距离估算',
  `fixed_price` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '固定运费',
  `price` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '售价（可存储范围）',
  `price_type` int NULL DEFAULT 1 COMMENT '售价可见性类型：1-公开，2-私密，3-部分可见，4-不给谁看',
  `price_users` json NULL COMMENT '售价可见用户列表',
  `price1` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '拿货价（可存储范围）',
  `price1_type` int NULL DEFAULT 2 COMMENT '拿货价可见性类型',
  `price1_users` json NULL COMMENT '拿货价可见用户列表',
  `price2` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '批发价（可存储范围）',
  `price2_type` int NULL DEFAULT 1 COMMENT '批发价可见性类型',
  `price2_users` json NULL COMMENT '批发价可见用户列表',
  `price3` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '打包价（可存储范围）',
  `price3_type` int NULL DEFAULT 1 COMMENT '打包价可见性类型',
  `price3_users` json NULL COMMENT '打包价可见用户列表',
  `price4` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '代发价（可存储范围）',
  `price4_type` int NULL DEFAULT 1 COMMENT '代发价可见性类型',
  `price4_users` json NULL COMMENT '代发价可见用户列表',
  `price_markup_type` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'fixed' COMMENT '加价类型：fixed-固定价值，ratio-按比率',
  `price_markup_fixed` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '固定加价值',
  `price_markup_ratio` decimal(5, 2) NULL DEFAULT 0.00 COMMENT '按比率加价百分比',
  `hide_desc_price` tinyint(1) NULL DEFAULT 0 COMMENT '屏蔽商品描述价格',
  `auto_fill_price` tinyint(1) NULL DEFAULT 1 COMMENT '提取商品描述价格填写',
  `hide_contact` tinyint(1) NULL DEFAULT 0 COMMENT '屏蔽联系方式/微信号',
  `inventory` int NULL DEFAULT 0 COMMENT '库存',
  `category_id` bigint NULL DEFAULT NULL COMMENT '分类ID（外键关联）',
  `main_image` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '商品主图URL',
  `main_image_doc_id` bigint NULL DEFAULT NULL COMMENT '商品主图docId(可选；也可约定取image_doc_ids[0])',
  `weight` decimal(8, 3) NULL DEFAULT 0.000 COMMENT '重量（Kg）',
  `remark` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '备注',
  `remark_type` int NULL DEFAULT 1 COMMENT '备注可见性类型',
  `remark_users` json NULL COMMENT '备注可见用户列表',
  `spec_list` json NULL COMMENT '规格列表',
  `spec_detail_list` json NULL COMMENT '规格详情列表',
  `status` int NULL DEFAULT 0 COMMENT '商品状态：0-草稿，1-已发布，2-已下架',
  `create_user_id` bigint NOT NULL COMMENT '创建者ID',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` int NULL DEFAULT 0 COMMENT '逻辑删除标识：0-未删除，1-已删除',
  `category_ids` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci GENERATED ALWAYS AS (json_unquote(json_extract(`category_list`,_gbk'$[*].id'))) VIRTUAL COMMENT '分类ID列表（用于索引）' NULL,
  `source_ids` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci GENERATED ALWAYS AS (json_unquote(json_extract(`source_list`,_gbk'$[*].id'))) VIRTUAL COMMENT '来源ID列表（用于索引）' NULL,
  `is_pinned` tinyint(1) NOT NULL DEFAULT 0 COMMENT '置顶',
  `push_view` int NULL DEFAULT NULL COMMENT '推送可见 1.自己可见 2.所有人可见\r\n\r\n----暂时没有用到',
  `push_visibility` tinyint(1) NULL DEFAULT 2 COMMENT '推送可见性：1-仅自己可见，2-所有人可见',
  `push_time` datetime NULL DEFAULT NULL COMMENT '推送时间',
  `push_expire_time` datetime NULL DEFAULT NULL COMMENT '推送过期时间',
  `push_customers` json NULL COMMENT '推送指定的客户ID列表（JSON数组）',
  `push_status` tinyint(1) NULL DEFAULT 0 COMMENT '推送状态：0-未推送，1-推送中，2-已过期',
  `price_num` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '售价数值（用于排序）',
  `price1_num` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '拿货价数值（用于排序）',
  `price2_num` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '批发价数值（用于排序）',
  `price3_num` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '打包价数值（用于排序）',
  `price4_num` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '代发价数值（用于排序）',
  `price_range_type` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'single' COMMENT '价格类型：single-单值，range-范围',
  `price_rule` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'display_lowest' COMMENT '价格显示规则：display_lowest-显示最低价，display_range-显示范围，calculate_dynamic-动态计算',
  `last_view_time` datetime NULL DEFAULT NULL COMMENT '最后浏览时间',
  `auto_update_config` json NULL COMMENT '自动更新配置',
  `product_old_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '旧产品ID',
  `rela_create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '真实创建时间戳',
  `title` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_create_user_id`(`create_user_id` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE,
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE,
  INDEX `idx_name`(`name` ASC) USING BTREE,
  INDEX `idx_barcode`(`barcode` ASC) USING BTREE,
  INDEX `idx_product_code`(`product_code` ASC) USING BTREE,
  INDEX `idx_category_id`(`category_id` ASC) USING BTREE,
  INDEX `idx_push_status_time`(`push_status` ASC, `push_expire_time` ASC) USING BTREE,
  INDEX `idx_product_main_image_doc_id`(`main_image_doc_id` ASC) USING BTREE,
  INDEX `idx_last_view_time`(`last_view_time` ASC) USING BTREE,
  INDEX `idx_product_stats_create_time`(`create_user_id` ASC, `status` ASC, `deleted` ASC, `create_time` ASC) USING BTREE,
  INDEX `idx_product_stats_update_time`(`create_user_id` ASC, `status` ASC, `deleted` ASC, `update_time` ASC) USING BTREE,
  INDEX `idx_user_del_status`(`create_user_id` ASC, `deleted` ASC, `status` ASC) USING BTREE,
  INDEX `idx_sys_product_user_status_time`(`create_user_id` ASC, `deleted` ASC, `status` ASC, `is_pinned` ASC, `create_time` DESC) USING BTREE,
  INDEX `idx_sys_product_user_status_id`(`create_user_id` ASC, `deleted` ASC, `status` ASC, `id` ASC) USING BTREE,
  INDEX `idx_product_user_del_status_ctime`(`create_user_id` ASC, `deleted` ASC, `status` ASC, `create_time` DESC) USING BTREE,
  INDEX `idx_product_user_del_status_pinned_price_ctime`(`create_user_id` ASC, `deleted` ASC, `status` ASC, `is_pinned` ASC, `price_num` ASC, `create_time` DESC) USING BTREE,
  INDEX `idx_product_user_status_deleted_pinned_ctime`(`create_user_id` ASC, `deleted` ASC, `status` ASC, `is_pinned` DESC, `create_time` DESC) USING BTREE,
  INDEX `idx_optimized_query`(`deleted` ASC, `status` ASC, `create_user_id` ASC, `create_time` DESC) USING BTREE,
  INDEX `idx_sys_product_user_status_cat_mvi`(`create_user_id` ASC, `deleted` ASC, `status` ASC, (cast(json_extract(`category_list`,_utf8mb4\'$[*].id\') as unsigned array))) USING BTREE,
  INDEX `idx_category_ids_user_del_status_pinned_ctime`(`category_ids` ASC, `create_user_id` ASC, `deleted` ASC, `status` DESC, `is_pinned` DESC, `create_time` DESC) USING BTREE,
  INDEX `idx_source_ids_user_del_status_pinned_ctime`(`source_ids` ASC, `create_user_id` ASC, `deleted` ASC, `status` DESC, `is_pinned` DESC, `create_time` DESC) USING BTREE,
  INDEX `idx_category_list_ids`((cast(json_extract(`category_list`,_utf8mb4\'$[*].id\') as unsigned array))) USING BTREE,
  INDEX `idx_user_del_mvi`(`create_user_id` ASC, `deleted` ASC, (cast(json_extract(`category_list`,_utf8mb4\'$[*].id\') as unsigned array))) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 8685 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '商品信息管理' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for sys_product_bak_20240127
-- ----------------------------
DROP TABLE IF EXISTS `sys_product_bak_20240127`;
CREATE TABLE `sys_product_bak_20240127`  (
  `id` bigint NOT NULL DEFAULT 0 COMMENT '主键ID',
  `name` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '商品名称',
  `description` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '商品描述',
  `image_list` json NULL COMMENT '商品图片列表',
  `detail_list` json NULL COMMENT '商品详情图列表',
  `viewer` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '谁可以看\r\n\r\n 1.自己可见 0.所有人可见',
  `category_list` json NULL COMMENT '标签分类列表',
  `source_list` json NULL COMMENT '来源列表',
  `barcode` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '条形码',
  `product_code` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '货号',
  `delivery_method` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'a' COMMENT '发货方式：a-固定价值，b-包邮，c-根据买家距离估算',
  `fixed_price` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '固定运费',
  `price` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '售价（可存储范围）',
  `price_type` int NULL DEFAULT 1 COMMENT '售价可见性类型：1-公开，2-私密，3-部分可见，4-不给谁看',
  `price_users` json NULL COMMENT '售价可见用户列表',
  `price1` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '拿货价（可存储范围）',
  `price1_type` int NULL DEFAULT 2 COMMENT '拿货价可见性类型',
  `price1_users` json NULL COMMENT '拿货价可见用户列表',
  `price2` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '批发价（可存储范围）',
  `price2_type` int NULL DEFAULT 1 COMMENT '批发价可见性类型',
  `price2_users` json NULL COMMENT '批发价可见用户列表',
  `price3` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '打包价（可存储范围）',
  `price3_type` int NULL DEFAULT 1 COMMENT '打包价可见性类型',
  `price3_users` json NULL COMMENT '打包价可见用户列表',
  `price4` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '代发价（可存储范围）',
  `price4_type` int NULL DEFAULT 1 COMMENT '代发价可见性类型',
  `price4_users` json NULL COMMENT '代发价可见用户列表',
  `price_markup_type` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'fixed' COMMENT '加价类型：fixed-固定价值，ratio-按比率',
  `price_markup_fixed` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '固定加价值',
  `price_markup_ratio` decimal(5, 2) NULL DEFAULT 0.00 COMMENT '按比率加价百分比',
  `hide_desc_price` tinyint(1) NULL DEFAULT 0 COMMENT '屏蔽商品描述价格',
  `auto_fill_price` tinyint(1) NULL DEFAULT 1 COMMENT '提取商品描述价格填写',
  `hide_contact` tinyint(1) NULL DEFAULT 0 COMMENT '屏蔽联系方式/微信号',
  `inventory` int NULL DEFAULT 0 COMMENT '库存',
  `category_id` bigint NULL DEFAULT NULL COMMENT '分类ID（外键关联）',
  `main_image` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '商品主图URL',
  `weight` decimal(8, 3) NULL DEFAULT 0.000 COMMENT '重量（Kg）',
  `remark` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '备注',
  `remark_type` int NULL DEFAULT 1 COMMENT '备注可见性类型',
  `remark_users` json NULL COMMENT '备注可见用户列表',
  `spec_list` json NULL COMMENT '规格列表',
  `spec_detail_list` json NULL COMMENT '规格详情列表',
  `status` int NULL DEFAULT 0 COMMENT '商品状态：0-草稿，1-已发布，2-已下架',
  `create_user_id` bigint NOT NULL COMMENT '创建者ID',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` int NULL DEFAULT 0 COMMENT '逻辑删除标识：0-未删除，1-已删除',
  `category_ids` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '分类ID列表（用于索引）',
  `source_ids` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '来源ID列表（用于索引）',
  `is_pinned` tinyint(1) NOT NULL DEFAULT 0 COMMENT '置顶',
  `push_view` int NULL DEFAULT NULL COMMENT '推送可见 1.自己可见 2.所有人可见\r\n\r\n----暂时没有用到',
  `push_visibility` tinyint(1) NULL DEFAULT 2 COMMENT '推送可见性：1-仅自己可见，2-所有人可见',
  `push_time` datetime NULL DEFAULT NULL COMMENT '推送时间',
  `push_expire_time` datetime NULL DEFAULT NULL COMMENT '推送过期时间',
  `push_customers` json NULL COMMENT '推送指定的客户ID列表（JSON数组）',
  `push_status` tinyint(1) NULL DEFAULT 0 COMMENT '推送状态：0-未推送，1-推送中，2-已过期',
  `price_num` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '售价数值（用于排序）',
  `price1_num` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '拿货价数值（用于排序）',
  `price2_num` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '批发价数值（用于排序）',
  `price3_num` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '打包价数值（用于排序）',
  `price4_num` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '代发价数值（用于排序）',
  `price_range_type` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'single' COMMENT '价格类型：single-单值，range-范围',
  `price_rule` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'display_lowest' COMMENT '价格显示规则：display_lowest-显示最低价，display_range-显示范围，calculate_dynamic-动态计算'
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for sys_product_doc_index
-- ----------------------------
DROP TABLE IF EXISTS `sys_product_doc_index`;
CREATE TABLE `sys_product_doc_index`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `product_id` bigint NOT NULL,
  `doc_id` bigint NOT NULL,
  `role` tinyint NOT NULL,
  `sort_num` int NOT NULL DEFAULT 0,
  `product_status` tinyint NOT NULL DEFAULT 0,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_product_doc_role_sort`(`product_id` ASC, `doc_id` ASC, `role` ASC, `sort_num` ASC) USING BTREE,
  INDEX `idx_doc_status`(`doc_id` ASC, `product_status` ASC) USING BTREE,
  INDEX `idx_product`(`product_id` ASC) USING BTREE,
  INDEX `idx_status_update`(`product_status` ASC, `update_time` ASC) USING BTREE,
  INDEX `idx_pdi_update_id`(`update_time` ASC, `id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 42533 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for sys_region
-- ----------------------------
DROP TABLE IF EXISTS `sys_region`;
CREATE TABLE `sys_region`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `code` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '行政区划代码',
  `name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '名称',
  `parent_code` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '父级行政区划代码',
  `level` tinyint NOT NULL COMMENT '级别：1=省，2=市，3=区县',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_code`(`code` ASC) USING BTREE,
  INDEX `idx_parent`(`parent_code` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 3458 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '中国行政区划表' ROW_FORMAT = DYNAMIC;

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
-- Table structure for sys_user
-- ----------------------------
DROP TABLE IF EXISTS `sys_user`;
CREATE TABLE `sys_user`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `username` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '用户名 账号',
  `password` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '密码',
  `nickname` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '昵称',
  `email` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '邮箱',
  `phone` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '手机号',
  `gender` tinyint(1) NULL DEFAULT 0 COMMENT '性别：0-未知，1-男，2-女',
  `country` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT '' COMMENT '国家',
  `province` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT '' COMMENT '省份',
  `city` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT '' COMMENT '城市',
  `birthday` date NULL DEFAULT NULL COMMENT '生日',
  `status` tinyint(1) NULL DEFAULT 1 COMMENT '状态：0-禁用，1-启用',
  `is_vip` tinyint(1) NULL DEFAULT 0 COMMENT '是否VIP会员：0-否，1-是',
  `package_id` bigint NULL DEFAULT NULL COMMENT '套餐id',
  `vip_expire_time` datetime NULL DEFAULT NULL COMMENT 'VIP过期时间',
  `is_online` tinyint(1) NULL DEFAULT 0 COMMENT '在线状态：0-离线，1-在线',
  `last_login_time` datetime NULL DEFAULT NULL COMMENT '最后登录时间',
  `last_login_ip` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '最后登录IP',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `openid` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT '' COMMENT '微信openid',
  `unionid` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '微信unionid',
  `avatar_name` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '原用户头像 弃用',
  `avatar_url` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '用户头像URL',
  `avatar_doc_id` bigint NULL DEFAULT NULL COMMENT '用户头像图片docId(sys_doc.id)',
  `deleted` tinyint(1) NULL DEFAULT 0 COMMENT '逻辑删除标识：0-未删除，1-已删除',
  `wx_number` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '微信号',
  `memo` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '描述',
  `shop_background_name` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '店铺背景图文件名',
  `is_agent` int NULL DEFAULT 0 COMMENT '是否为代理商：0-否，1-是',
  `agent_level` tinyint NULL DEFAULT NULL COMMENT '代理商等级：1=一级代理商，2=二级代理商',
  `agent_upgrade_time` datetime NULL DEFAULT NULL COMMENT '代理商升级时间',
  `qq_number` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT 'QQ号',
  `background_image_name` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '背景图文件名',
  `invite_code` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '邀请码',
  `album_visibility` tinyint NULL DEFAULT 0 COMMENT '相册可见性：0=所有人可见，1=密码访问',
  `album_password` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '相册访问密码（加密存储）',
  `device` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '登录设备类型',
  `device_info` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '设备详细信息',
  `ip_address` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT 'IP地址',
  `qr_code_url` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `qr_code_doc_id` bigint NULL DEFAULT NULL COMMENT '用户二维码图片docId(sys_doc.id)',
  `price_markup_type` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'fixed' COMMENT '加价类型：fixed-固定值，ratio-按比例',
  `price_markup_fixed` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '固定加价金额',
  `price_markup_ratio` decimal(5, 2) NULL DEFAULT 0.00 COMMENT '按比例加价百分比',
  `superior_user_id` int NULL DEFAULT 0 COMMENT '0 没有上级',
  `used_storage_bytes` bigint NULL DEFAULT 0 COMMENT '已用存储空间(字节)',
  `total_storage_bytes` bigint NULL DEFAULT 53687091200 COMMENT '总存储空间(字节)，默认50G',
  `extra_storage_bytes` bigint NULL DEFAULT 0 COMMENT '额外购买的存储空间(字节)',
  `chat_enabled` tinyint(1) NULL DEFAULT 0 COMMENT '在线聊天开关 0-关闭 1-开启',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_username`(`username` ASC) USING BTREE,
  UNIQUE INDEX `uk_phone`(`phone` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE,
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE,
  INDEX `idx_sys_user_openid`(`openid` ASC) USING BTREE,
  INDEX `idx_user_avatar_doc_id`(`avatar_doc_id` ASC) USING BTREE,
  INDEX `idx_user_qr_doc_id`(`qr_code_doc_id` ASC) USING BTREE,
  INDEX `idx_used_storage`(`used_storage_bytes` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1190 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '用户表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for sys_user_address
-- ----------------------------
DROP TABLE IF EXISTS `sys_user_address`;
CREATE TABLE `sys_user_address`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `name` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `phone` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `province` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `city` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `area` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `address` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `is_default` tinyint NULL DEFAULT 0,
  `address_type` tinyint NOT NULL DEFAULT 0 COMMENT '地址类型: 0=收货地址(买家), 1=发货/退货地址(卖家)',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted` tinyint NULL DEFAULT 0,
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_user_type`(`user_id` ASC, `address_type` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 81 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '用户地址表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for sys_user_auth
-- ----------------------------
DROP TABLE IF EXISTS `sys_user_auth`;
CREATE TABLE `sys_user_auth`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `auth_type` tinyint(1) NOT NULL COMMENT '认证类型：1-个人认证，2-企业认证',
  `real_name` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '真实姓名',
  `id_card` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '身份证号',
  `company_name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '企业名称',
  `business_license` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '营业执照URL',
  `auth_status` tinyint(1) NULL DEFAULT 0 COMMENT '认证状态：0-待审核，1-已通过，2-已拒绝',
  `auth_time` datetime NULL DEFAULT NULL COMMENT '认证通过时间',
  `reject_reason` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '拒绝原因',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_auth_status`(`auth_status` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '用户认证表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for sys_user_pref
-- ----------------------------
DROP TABLE IF EXISTS `sys_user_pref`;
CREATE TABLE `sys_user_pref`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL,
  `view_mode` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT 'buy' COMMENT 'buy/sell',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `pref_json` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL,
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_user_id`(`user_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '用户偏好' ROW_FORMAT = DYNAMIC;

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
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '用户角色关联表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for system_config
-- ----------------------------
DROP TABLE IF EXISTS `system_config`;
CREATE TABLE `system_config`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `group_data` int NULL DEFAULT NULL COMMENT '分组',
  `name` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '配置名称',
  `config_key` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '配置键',
  `config_value` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '配置值',
  `config_desc` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '配置描述',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_config_key`(`config_key` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 141 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '系统配置表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for transaction_record
-- ----------------------------
DROP TABLE IF EXISTS `transaction_record`;
CREATE TABLE `transaction_record`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `transaction_no` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '交易流水号',
  `transaction_type` tinyint(1) NOT NULL COMMENT '交易类型：1-充值，2-提现，3-收入，4-支出，5-退款',
  `amount` decimal(12, 2) NULL DEFAULT NULL COMMENT '交易金额',
  `balance` decimal(12, 2) NULL DEFAULT NULL COMMENT '交易后余额',
  `description` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '交易描述',
  `related_id` bigint NULL DEFAULT NULL COMMENT '关联ID（订单ID等）',
  `status` tinyint(1) NULL DEFAULT 1 COMMENT '状态：0-处理中，1-成功，2-失败',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `account_type` int NULL DEFAULT NULL COMMENT '1-自营账户，2-佣金账户',
  `business_type` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '业务类型：1-商品销售，2-佣金收入，3-充值，4-提现，5-退款，6-其他',
  `before_balance_cent` decimal(12, 2) NULL DEFAULT NULL COMMENT '交易前余额',
  `amount_cent` bigint NULL DEFAULT 0 COMMENT '交易金额（分）',
  `after_balance_cent` bigint NULL DEFAULT 0 COMMENT '交易后余额（分）',
  `remark` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_transaction_no`(`transaction_no` ASC) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_transaction_type`(`transaction_type` ASC) USING BTREE,
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 15 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '交易记录表' ROW_FORMAT = DYNAMIC;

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
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '用户地址管理表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for user_agent
-- ----------------------------
DROP TABLE IF EXISTS `user_agent`;
CREATE TABLE `user_agent`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '代理商记录ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `agent_package_id` bigint NULL DEFAULT NULL COMMENT '代理商套餐ID',
  `agent_level` tinyint NOT NULL DEFAULT 1 COMMENT '代理商等级：1=一级代理商，2=二级代理商',
  `parent_agent_user_id` bigint NULL DEFAULT NULL COMMENT '上级代理商用户ID（卡密来源人）',
  `status` int NOT NULL DEFAULT 1 COMMENT '状态：0-禁用，1-启用',
  `become_time` datetime NULL DEFAULT NULL COMMENT '成为代理商时间',
  `expire_time` datetime NULL DEFAULT NULL COMMENT '代理商资格过期时间（NULL表示永久）',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_agent_package_id`(`agent_package_id` ASC) USING BTREE,
  INDEX `idx_parent_agent`(`parent_agent_user_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 14 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '代理商信息表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for user_album
-- ----------------------------
DROP TABLE IF EXISTS `user_album`;
CREATE TABLE `user_album`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `photo_url` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '照片URL',
  `photo_type` tinyint NULL DEFAULT 1 COMMENT '照片类型：1=普通照片，2=封面照片',
  `sort_order` int NULL DEFAULT 0 COMMENT '排序顺序',
  `title` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '相册标题',
  `cover_image` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '封面图片',
  `images` json NULL COMMENT '图片列表',
  `description` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '描述',
  `is_public` tinyint NULL DEFAULT 1 COMMENT '是否公开:1是0否',
  `view_count` int NULL DEFAULT 0 COMMENT '浏览次数',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` tinyint NULL DEFAULT 0 COMMENT '逻辑删除：0=正常，1=已删除',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_sort_order`(`sort_order` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '用户相册表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for user_bank_card
-- ----------------------------
DROP TABLE IF EXISTS `user_bank_card`;
CREATE TABLE `user_bank_card`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `card_number` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '银行卡号',
  `card_holder` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '持卡人姓名',
  `bank_name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '银行名称',
  `card_type` tinyint(1) NULL DEFAULT 1 COMMENT '卡类型：1-储蓄卡，2-信用卡',
  `is_default` tinyint(1) NULL DEFAULT 0 COMMENT '是否默认：0-否，1-是',
  `status` tinyint(1) NULL DEFAULT 1 COMMENT '状态：0-禁用，1-启用',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `token_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '汇付银行卡token',
  `huifu_id` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '汇付商户号',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 12 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '用户银行卡表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for user_card
-- ----------------------------
DROP TABLE IF EXISTS `user_card`;
CREATE TABLE `user_card`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `package_id` bigint NOT NULL COMMENT '套餐ID',
  `card_no` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '卡密号',
  `card_password` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '卡密密码',
  `start_time` datetime NULL DEFAULT NULL COMMENT '开始时间',
  `end_time` datetime NULL DEFAULT NULL COMMENT '结束时间',
  `status` tinyint(1) NULL DEFAULT 0 COMMENT '状态：0-未使用，1-使用中，2-已过期',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_card_no`(`card_no` ASC) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '用户卡密表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for user_dynamic
-- ----------------------------
DROP TABLE IF EXISTS `user_dynamic`;
CREATE TABLE `user_dynamic`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '发布用户ID',
  `dynamic_type` tinyint(1) NULL DEFAULT 1 COMMENT '动态类型：1-商品上架，2-购买商品，3-普通动态',
  `content` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '动态内容',
  `images` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '动态图片，JSON格式',
  `product_id` bigint NULL DEFAULT NULL COMMENT '关联商品ID',
  `like_count` int NULL DEFAULT 0 COMMENT '点赞数',
  `comment_count` int NULL DEFAULT 0 COMMENT '评论数',
  `share_count` int NULL DEFAULT 0 COMMENT '分享数',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_dynamic_type`(`dynamic_type` ASC) USING BTREE,
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '用户动态表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for user_follow
-- ----------------------------
DROP TABLE IF EXISTS `user_follow`;
CREATE TABLE `user_follow`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `follower_id` bigint NOT NULL COMMENT '关注者ID',
  `following_id` bigint NOT NULL COMMENT '被关注者ID',
  `follow_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '关注时间',
  `remark` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注',
  `is_mutual` tinyint(1) NULL DEFAULT 0 COMMENT '是否互相关注：0-否，1-是',
  `status` tinyint(1) NULL DEFAULT 1 COMMENT '状态：0-已取消，1-关注中',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `followee_id` bigint NOT NULL COMMENT '被关注者用户ID',
  `unfollow_time` datetime NULL DEFAULT NULL COMMENT '取消关注时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_follower_following`(`follower_id` ASC, `following_id` ASC) USING BTREE INVISIBLE,
  INDEX `idx_follower_id`(`follower_id` ASC) USING BTREE,
  INDEX `idx_following_id`(`following_id` ASC) USING BTREE,
  INDEX `idx_is_mutual`(`is_mutual` ASC) USING BTREE,
  INDEX `idx_follower_status_following`(`follower_id` ASC, `status` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 102 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '用户关注关系表' ROW_FORMAT = DYNAMIC;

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
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '好友关系表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for user_invite_stats
-- ----------------------------
DROP TABLE IF EXISTS `user_invite_stats`;
CREATE TABLE `user_invite_stats`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
  `user_id` bigint NOT NULL COMMENT '用户 ID',
  `invite_code` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '用户邀请码（业务编码）',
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
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '用户邮件相关统计数据' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for user_membership
-- ----------------------------
DROP TABLE IF EXISTS `user_membership`;
CREATE TABLE `user_membership`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `package_id` bigint NOT NULL COMMENT '套餐ID',
  `source_type` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '来源类型（如: agent, system）',
  `source_id` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '来源ID（如代理商ID）',
  `start_time` datetime NOT NULL COMMENT '开始时间',
  `end_time` datetime NOT NULL COMMENT '结束时间',
  `status` tinyint NOT NULL DEFAULT 1 COMMENT '状态：1-有效，0-过期/禁用',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted` tinyint NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删，1-已删',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_package_id`(`package_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 111 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '用户会员关系表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for user_online_status
-- ----------------------------
DROP TABLE IF EXISTS `user_online_status`;
CREATE TABLE `user_online_status`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `session_key` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT 'WebSocket会话标识',
  `online_status` int NULL DEFAULT 1 COMMENT '在线状态：0-离线，1-在线，2-忙碌，3-隐身',
  `last_active_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '最后活跃时间',
  `client_info` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '客户端信息（IP、设备等）',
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
) ENGINE = InnoDB AUTO_INCREMENT = 51545 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '用户在线状态表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for user_referral
-- ----------------------------
DROP TABLE IF EXISTS `user_referral`;
CREATE TABLE `user_referral`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `referrer_id` bigint NULL DEFAULT NULL COMMENT '推荐人ID（NULL表示无推荐人）',
  `referral_code` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '用户的推荐码（唯一）',
  `level` int NULL DEFAULT 1 COMMENT '推荐层级：1-直接推荐，2-二级推荐',
  `referral_path` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '推荐路径（如：1001,1002,1003）',
  `status` tinyint NULL DEFAULT 1 COMMENT '状态：0-失效，1-有效',
  `bind_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '绑定时间',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `bind_source` tinyint NULL DEFAULT NULL COMMENT '绑定来源：1-专属二维码，2-店铺链接，3-商品链接，4-其他延伸链接',
  `url_link` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '缓存的微信URL Link（永久有\n        效）',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `referral_code`(`referral_code` ASC) USING BTREE,
  UNIQUE INDEX `uk_user_id`(`user_id` ASC) USING BTREE,
  UNIQUE INDEX `uk_referral_code`(`referral_code` ASC) USING BTREE,
  INDEX `idx_referrer_id`(`referrer_id` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 479 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '用户推荐关系表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for user_settings
-- ----------------------------
DROP TABLE IF EXISTS `user_settings`;
CREATE TABLE `user_settings`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `setting_type` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '设置类型：ai=AI设置,product=商品发布设置',
  `setting_key` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '设置键',
  `setting_value` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '设置值',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_user_setting`(`user_id` ASC, `setting_type` ASC, `setting_key` ASC) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 138 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '用户设置表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for user_spec_template
-- ----------------------------
DROP TABLE IF EXISTS `user_spec_template`;
CREATE TABLE `user_spec_template`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL COMMENT '用户ID（创建者）',
  `template_name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '模板名称',
  `description` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '模板描述',
  `spec_key` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '规格组合键(如:颜色:黑色,尺码:36)',
  `spec_name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '规格名称(如:颜色)',
  `spec_value` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '规格值(如:黑色)',
  `sub_spec_name` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '规则' COMMENT '子规格名称(如规则)',
  `sub_spec_value` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '子规格值(如:36)',
  `price` decimal(10, 2) NULL DEFAULT NULL COMMENT '售价',
  `price1` decimal(10, 2) NULL DEFAULT NULL COMMENT '拿货价',
  `price2` decimal(10, 2) NULL DEFAULT NULL COMMENT '批发价',
  `price3` decimal(10, 2) NULL DEFAULT NULL COMMENT '打包价',
  `price4` decimal(10, 2) NULL DEFAULT NULL COMMENT '代发价',
  `stock` int NULL DEFAULT 0 COMMENT '库存',
  `weight` decimal(10, 2) NULL DEFAULT NULL COMMENT '重量(kg)',
  `image` json NULL COMMENT '规格图片',
  `is_default` tinyint NULL DEFAULT 0 COMMENT '是否默认模板：0-否，1-是',
  `use_count` int NULL DEFAULT 0 COMMENT '使用次数',
  `last_used_time` datetime NULL DEFAULT NULL COMMENT '最后使用时间',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted` tinyint NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_template_name`(`template_name` ASC) USING BTREE,
  INDEX `idx_is_default`(`is_default` ASC) USING BTREE,
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 24 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '用户商品规格模板表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for user_storage_purchase
-- ----------------------------
DROP TABLE IF EXISTS `user_storage_purchase`;
CREATE TABLE `user_storage_purchase`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `package_id` bigint NOT NULL COMMENT '套餐ID',
  `package_name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '套餐名称（冗余）',
  `storage_bytes` bigint NOT NULL COMMENT '扩容字节数',
  `order_no` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '订单号',
  `purchase_time` datetime NOT NULL COMMENT '购买时间',
  `expire_time` datetime NOT NULL COMMENT '到期时间',
  `status` int NULL DEFAULT 1 COMMENT '状态：1=生效中,0=已过期',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_expire_time`(`expire_time` ASC) USING BTREE,
  INDEX `idx_user_status`(`user_id` ASC, `status` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 5 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '用户存储扩容购买记录' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for user_visit_log
-- ----------------------------
DROP TABLE IF EXISTS `user_visit_log`;
CREATE TABLE `user_visit_log`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NULL DEFAULT NULL COMMENT '用户ID（未登录为NULL）',
  `visit_type` tinyint NOT NULL DEFAULT 1 COMMENT '访问类型：1=浏览商品，2=浏览店铺，3=浏览动态',
  `target_id` bigint NULL DEFAULT NULL COMMENT '目标ID（商品ID、店铺ID、动态ID）',
  `page_url` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '访问页面URL',
  `referrer_url` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '来源URL',
  `device_type` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '设备类型',
  `ip_address` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT 'IP地址',
  `user_agent` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '用户代理',
  `visit_date` date NOT NULL COMMENT '访问日期',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_visit_date`(`visit_date` ASC) USING BTREE,
  INDEX `idx_target`(`visit_type` ASC, `target_id` ASC) USING BTREE,
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 4701 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '用户访问日志表' ROW_FORMAT = DYNAMIC;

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
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '用户钱包表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for vector_sync_failed_item
-- ----------------------------
DROP TABLE IF EXISTS `vector_sync_failed_item`;
CREATE TABLE `vector_sync_failed_item`  (
  `index_id` bigint NOT NULL,
  `job_name` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `product_id` bigint NULL DEFAULT NULL,
  `doc_id` bigint NULL DEFAULT NULL,
  `owner_user_id` bigint NULL DEFAULT NULL,
  `error_type` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `error_message` varchar(1000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `retry_count` int NOT NULL DEFAULT 0,
  `first_fail_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `last_fail_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`index_id`) USING BTREE,
  INDEX `idx_job_retry`(`job_name` ASC, `retry_count` ASC) USING BTREE,
  INDEX `idx_owner`(`owner_user_id` ASC) USING BTREE,
  INDEX `idx_failed_job_index`(`job_name` ASC, `index_id` ASC) USING BTREE,
  INDEX `idx_failed_job_error`(`job_name` ASC, `error_type` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for vector_sync_state
-- ----------------------------
DROP TABLE IF EXISTS `vector_sync_state`;
CREATE TABLE `vector_sync_state`  (
  `job_name` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `last_update_time` datetime NULL DEFAULT NULL,
  `last_id` bigint NULL DEFAULT NULL,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`job_name`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for vector_sync_stats_snapshot
-- ----------------------------
DROP TABLE IF EXISTS `vector_sync_stats_snapshot`;
CREATE TABLE `vector_sync_stats_snapshot`  (
  `job_name` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `total_images` bigint NOT NULL DEFAULT 0,
  `total_watermark` bigint NOT NULL DEFAULT 0,
  `pending_images` bigint NOT NULL DEFAULT 0,
  `failed_images` bigint NOT NULL DEFAULT 0,
  `total_products` bigint NOT NULL DEFAULT 0,
  `pending_products` bigint NOT NULL DEFAULT 0,
  `total_users` bigint NOT NULL DEFAULT 0,
  `remaining_users` bigint NOT NULL DEFAULT 0,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`job_name`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '向量同步统计快照' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for verification_code
-- ----------------------------
DROP TABLE IF EXISTS `verification_code`;
CREATE TABLE `verification_code`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `phone` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '手机号',
  `code` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '验证码',
  `code_type` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '验证码类型：LOGIN-登录，REGISTER-注册，RESET_PWD-重置密码',
  `status` tinyint NULL DEFAULT 0 COMMENT '状态：0-未使用，1-已使用，2-已过期',
  `expire_time` datetime NOT NULL COMMENT '过期时间',
  `ip_address` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT 'IP地址',
  `used_time` datetime NULL DEFAULT NULL COMMENT '使用时间',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_phone_code`(`phone` ASC, `code` ASC) USING BTREE,
  INDEX `idx_expire_time`(`expire_time` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 34 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '验证码记录表' ROW_FORMAT = DYNAMIC;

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
) ENGINE = InnoDB AUTO_INCREMENT = 7 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '钱包账户表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Table structure for withdraw_record
-- ----------------------------
DROP TABLE IF EXISTS `withdraw_record`;
CREATE TABLE `withdraw_record`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID（自增）',
  `withdraw_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '提现单号（唯一标识一次提现）',
  `user_id` bigint NOT NULL COMMENT '用户ID（关联用户表）',
  `account_type` tinyint NOT NULL COMMENT '账户类型：1-自营账户，2-佣金账户',
  `amount_cent` bigint NOT NULL COMMENT '提现金额（分）',
  `fee_cent` bigint NULL DEFAULT 0 COMMENT '手续费（分）',
  `actual_amount_cent` bigint NOT NULL COMMENT '实际到账金额（分）',
  `bank_card_id` bigint NULL DEFAULT NULL COMMENT '银行卡ID（关联银行卡表）',
  `status` tinyint NOT NULL COMMENT '提现状态：1-申请中，2-审核通过，3-审核拒绝，4-打款中，5-已完成，6-已取消',
  `auditor_id` bigint NULL DEFAULT NULL COMMENT '审核人ID（关联管理员表）',
  `audit_time` datetime NULL DEFAULT NULL COMMENT '审核时间',
  `audit_remark` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '审核备注',
  `transfer_time` datetime NULL DEFAULT NULL COMMENT '打款时间',
  `transfer_remark` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '打款备注',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '申请时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `third_party_order_no` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '第三方订单号',
  `complete_time` datetime NULL DEFAULT NULL COMMENT '完成时间',
  `fail_reason` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '故障原因',
  `remark` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_withdraw_no`(`withdraw_no` ASC) USING BTREE COMMENT '提现单号唯一索引',
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE COMMENT '用户ID查询索引',
  INDEX `idx_status`(`status` ASC) USING BTREE COMMENT '提现状态查询索引',
  INDEX `idx_account_type`(`account_type` ASC) USING BTREE COMMENT '账户类型查询索引',
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE COMMENT '申请时间排序索引'
) ENGINE = InnoDB AUTO_INCREMENT = 5 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '提现记录表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- View structure for bank_card
-- ----------------------------
DROP VIEW IF EXISTS `bank_card`;
CREATE ALGORITHM = UNDEFINED SQL SECURITY DEFINER VIEW `bank_card` AS select `user_bank_card`.`id` AS `id`,`user_bank_card`.`user_id` AS `user_id`,`user_bank_card`.`card_number` AS `card_number`,`user_bank_card`.`card_holder` AS `card_holder`,`user_bank_card`.`bank_name` AS `bank_name`,`user_bank_card`.`card_type` AS `card_type`,`user_bank_card`.`is_default` AS `is_default`,`user_bank_card`.`status` AS `status`,`user_bank_card`.`create_time` AS `create_time`,`user_bank_card`.`update_time` AS `update_time` from `user_bank_card`;

SET FOREIGN_KEY_CHECKS = 1;
