/*
 Navicat Premium Dump SQL

 Source Server         : ht_db
 Source Server Type    : MySQL
 Source Server Version : 80037 (8.0.37)
 Source Host           : localhost:3306
 Source Schema         : ht_db

 Target Server Type    : MySQL
 Target Server Version : 80037 (8.0.37)
 File Encoding         : 65001

 Date: 02/09/2025 16:06:57
*/

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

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
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 4 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '卡密套餐表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of card_package
-- ----------------------------
INSERT INTO `card_package` VALUES (1, '基础会员', '基础会员权益', 99.00, 30, '[\"商品上架\", \"基础客服\"]', 1, '2025-08-26 19:26:40', '2025-08-26 19:26:40');
INSERT INTO `card_package` VALUES (2, '高级会员', '高级会员权益', 199.00, 90, '[\"商品上架\", \"高级客服\", \"数据分析\"]', 1, '2025-08-26 19:26:40', '2025-08-26 19:26:40');
INSERT INTO `card_package` VALUES (3, 'VIP会员', 'VIP会员权益', 399.00, 180, '[\"商品上架\", \"VIP客服\", \"数据分析\", \"优先推荐\"]', 1, '2025-08-26 19:26:40', '2025-08-26 19:26:40');

-- ----------------------------
-- Table structure for chat_message
-- ----------------------------
DROP TABLE IF EXISTS `chat_message`;
CREATE TABLE `chat_message`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '涓婚敭ID',
  `session_id` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '浼氳瘽ID',
  `from_user_id` bigint NOT NULL COMMENT '鍙戦?鐢ㄦ埛ID',
  `to_user_id` bigint NOT NULL COMMENT '鎺ユ敹鐢ㄦ埛ID',
  `client_msg_id` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '瀹㈡埛绔?秷鎭疘D锛堢敤浜庡箓绛夊幓閲嶏級',
  `server_msg_id` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '鏈嶅姟绔?秷鎭疘D',
  `message_type` int NULL DEFAULT 1 COMMENT '娑堟伅绫诲瀷锛?-鏂囧瓧锛?-鍥剧墖锛?-瑙嗛?锛?-璇?煶',
  `content` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '娑堟伅鍐呭?',
  `media_url` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '濯掍綋鏂囦欢URL',
  `duration` int NULL DEFAULT NULL COMMENT '璇?煶/瑙嗛?鏃堕暱锛堢?锛',
  `is_read` int NULL DEFAULT 0 COMMENT '鏄?惁宸茶?锛?-鏈??锛?-宸茶?',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '鍒涘缓鏃堕棿',
  `read_time` datetime NULL DEFAULT NULL COMMENT '闃呰?鏃堕棿',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_server_msg_id`(`server_msg_id` ASC) USING BTREE,
  INDEX `idx_session_id`(`session_id` ASC) USING BTREE,
  INDEX `idx_from_user_id`(`from_user_id` ASC) USING BTREE,
  INDEX `idx_to_user_id`(`to_user_id` ASC) USING BTREE,
  INDEX `idx_client_msg_id`(`client_msg_id` ASC) USING BTREE,
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE,
  INDEX `idx_is_read`(`is_read` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '鑱婂ぉ娑堟伅琛' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of chat_message
-- ----------------------------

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
) ENGINE = InnoDB AUTO_INCREMENT = 2 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '浼氳瘽琛?鍗曡亰)' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of chat_session
-- ----------------------------
INSERT INTO `chat_session` VALUES (1, 'S1_2', 1, 2, NULL, NULL, 0, 0, '2025-09-02 12:06:55', '2025-09-02 12:06:55');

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
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '动态评论表' ROW_FORMAT = Dynamic;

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
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '动态点赞表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of dynamic_like
-- ----------------------------

-- ----------------------------
-- Table structure for inbox_item
-- ----------------------------
DROP TABLE IF EXISTS `inbox_item`;
CREATE TABLE `inbox_item`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL,
  `biz_type` tinyint NOT NULL COMMENT '1绯荤粺2璁㈠崟3鍔ㄦ?4绉佷俊',
  `biz_id` bigint NULL DEFAULT NULL,
  `title` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `content` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL,
  `is_read` tinyint NULL DEFAULT 0,
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_user`(`user_id` ASC) USING BTREE,
  INDEX `idx_biz`(`biz_type` ASC, `biz_id` ASC) USING BTREE,
  INDEX `idx_read`(`is_read` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 4 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '淇＄?鑱氬悎' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of inbox_item
-- ----------------------------
INSERT INTO `inbox_item` VALUES (1, 2, 1, NULL, '欢迎使用HT商城', '这里有使用指南和常见问题', 0, '2025-09-02 12:14:38');
INSERT INTO `inbox_item` VALUES (2, 2, 2, NULL, '订单已发货', '您的订单SO202509020001已发货', 0, '2025-09-02 12:14:38');
INSERT INTO `inbox_item` VALUES (3, 3, 4, NULL, '平台公告', '9月新活动上线，快来看看', 0, '2025-09-02 12:14:38');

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
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '娓犻亾鍟嗘埛閰嶇疆' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of merchant_account
-- ----------------------------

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
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '杩涗欢闄勪欢' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of merchant_attachment
-- ----------------------------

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
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_apply_no`(`apply_no` ASC) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '杩涗欢涓昏〃' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of merchant_onboard
-- ----------------------------

-- ----------------------------
-- Table structure for merchant_onboard_detail
-- ----------------------------
DROP TABLE IF EXISTS `merchant_onboard_detail`;
CREATE TABLE `merchant_onboard_detail`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `apply_no` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `version` int NOT NULL DEFAULT 1,
  `payload_json` longtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL,
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_apply_no`(`apply_no` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '杩涗欢鏄庣粏(JSON瀛樻。)' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of merchant_onboard_detail
-- ----------------------------

-- ----------------------------
-- Table structure for message_info
-- ----------------------------
DROP TABLE IF EXISTS `message_info`;
CREATE TABLE `message_info`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '接收用户ID',
  `sender_id` bigint NULL DEFAULT 0 COMMENT '发送用户ID，0表示系统消息',
  `message_type` tinyint(1) NOT NULL COMMENT '消息类型：1-系统通知，2-订单消息，3-聊天消息，4-官方公告',
  `title` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '消息标题',
  `content` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '消息内容',
  `is_read` tinyint(1) NULL DEFAULT 0 COMMENT '是否已读：0-未读，1-已读',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `read_time` datetime NULL DEFAULT NULL COMMENT '阅读时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_message_type`(`message_type` ASC) USING BTREE,
  INDEX `idx_is_read`(`is_read` ASC) USING BTREE,
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '消息信息表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of message_info
-- ----------------------------

-- ----------------------------
-- Table structure for order_info
-- ----------------------------
DROP TABLE IF EXISTS `order_info`;
CREATE TABLE `order_info`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `order_no` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '订单号',
  `user_id` bigint NOT NULL COMMENT '买家用户ID',
  `seller_id` bigint NOT NULL COMMENT '卖家用户ID',
  `product_id` bigint NOT NULL COMMENT '商品ID',
  `product_name` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '商品名称',
  `product_image` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '商品图片',
  `product_spec` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '商品规格',
  `quantity` int NOT NULL COMMENT '购买数量',
  `unit_price` decimal(10, 2) NOT NULL COMMENT '单价',
  `total_amount` decimal(10, 2) NOT NULL COMMENT '总金额',
  `pay_order_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '鏀?粯璁㈠崟鍙',
  `pay_method` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '鏀?粯鏂瑰紡',
  `pay_status` tinyint NULL DEFAULT 0 COMMENT '鏀?粯鐘舵?锛?-鏈?敮浠橈紝1-宸叉敮浠橈紝2-閮ㄥ垎閫??锛?-鍏ㄩ?閫??',
  `refund_amount` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '宸查?娆鹃噾棰',
  `refund_time` datetime NULL DEFAULT NULL COMMENT '閫??瀹屾垚鏃堕棿',
  `order_status` tinyint(1) NULL DEFAULT 0 COMMENT '订单状态：0-待付款，1-待发货，2-待收货，3-已完成，4-已取消，5-退款中，6-已退款',
  `pay_time` datetime NULL DEFAULT NULL COMMENT '支付时间',
  `ship_time` datetime NULL DEFAULT NULL COMMENT '发货时间',
  `receive_time` datetime NULL DEFAULT NULL COMMENT '收货时间',
  `cancel_time` datetime NULL DEFAULT NULL COMMENT '取消时间',
  `cancel_reason` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '取消原因',
  `address_id` bigint NULL DEFAULT NULL COMMENT '收货地址ID',
  `receiver_info` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '收货人信息，JSON格式',
  `remark` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '订单备注',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_order_no`(`order_no` ASC) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_seller_id`(`seller_id` ASC) USING BTREE,
  INDEX `idx_order_status`(`order_status` ASC) USING BTREE,
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE,
  INDEX `idx_pay_order_no`(`pay_order_no` ASC) USING BTREE,
  INDEX `idx_pay_status`(`pay_status` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 4 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '订单信息表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of order_info
-- ----------------------------
INSERT INTO `order_info` VALUES (1, 'O17567355093829', 8, 9, 1, '演示商品A', '/static/default-goods.png', '颜色:白|尺码:L', 1, 59.90, 259.90, NULL, NULL, 0, 0.00, NULL, 3, '2025-08-31 22:05:09', NULL, NULL, NULL, NULL, 1, '{\"name\":\"张三\",\"phone\":\"13800000001\",\"province\":\"江苏省\",\"city\":\"南京市\",\"area\":\"鼓楼区\",\"address\":\"中央路100号\"}', '历史订单示例', '2025-09-01 22:05:09', '2025-09-01 22:05:09');
INSERT INTO `order_info` VALUES (2, 'SO202509020001', 2, 31, 1, '纯棉T恤 男款', NULL, NULL, 2, 79.90, 159.80, NULL, NULL, 0, 0.00, NULL, 3, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, '2025-08-23 12:13:50', '2025-09-02 12:13:50');
INSERT INTO `order_info` VALUES (3, 'SO202509020002', 3, 32, 2, '运动跑鞋', NULL, NULL, 1, 399.00, 399.00, NULL, NULL, 0, 0.00, NULL, 1, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, '2025-08-28 12:13:50', '2025-09-02 12:13:50');

-- ----------------------------
-- Table structure for order_item
-- ----------------------------
DROP TABLE IF EXISTS `order_item`;
CREATE TABLE `order_item`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `order_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `product_id` bigint NOT NULL,
  `product_name` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL,
  `product_image` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `product_spec` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `quantity` int NOT NULL,
  `unit_price` decimal(10, 2) NOT NULL,
  `total_amount` decimal(12, 2) NOT NULL,
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_order_no`(`order_no` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 3 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of order_item
-- ----------------------------
INSERT INTO `order_item` VALUES (1, 'O17567355093829', 1, '演示商品A', '/static/default-goods.png', '颜色:白|尺码:L', 1, 59.90, 59.90, '2025-09-01 22:05:09');
INSERT INTO `order_item` VALUES (2, 'O17567355093829', 2, '演示商品B', '/static/default-goods.png', '颜色:黑|版本:标准', 1, 199.00, 199.00, '2025-09-01 22:05:09');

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
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '鏀?粯鍥炶皟璁板綍琛' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of payment_callback
-- ----------------------------

-- ----------------------------
-- Table structure for payment_channel_config
-- ----------------------------
DROP TABLE IF EXISTS `payment_channel_config`;
CREATE TABLE `payment_channel_config`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '涓婚敭ID',
  `channel_code` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '娓犻亾缂栫爜锛歐ECHAT_MP,ALIPAY_MP绛',
  `channel_name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '娓犻亾鍚嶇О',
  `merchant_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '鍟嗘埛鍙',
  `app_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '搴旂敤ID',
  `app_secret` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '搴旂敤瀵嗛挜',
  `private_key` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL COMMENT '绉侀挜',
  `public_key` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL COMMENT '鍏?挜',
  `sign_type` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT 'RSA2' COMMENT '绛惧悕鏂瑰紡',
  `gateway_url` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '缃戝叧鍦板潃',
  `notify_url` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '榛樿?閫氱煡鍦板潃',
  `is_enabled` tinyint NOT NULL DEFAULT 1 COMMENT '鏄?惁鍚?敤锛?-绂佺敤锛?-鍚?敤',
  `sort_order` int NULL DEFAULT 0 COMMENT '鎺掑簭',
  `remark` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '澶囨敞',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '鍒涘缓鏃堕棿',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '鏇存柊鏃堕棿',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_channel_code`(`channel_code` ASC) USING BTREE,
  INDEX `idx_is_enabled`(`is_enabled` ASC) USING BTREE,
  INDEX `idx_sort_order`(`sort_order` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 4 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '鏀?粯娓犻亾閰嶇疆琛' ROW_FORMAT = Dynamic;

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
  `pay_order_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '鏀?粯璁㈠崟鍙凤紙绯荤粺鐢熸垚锛',
  `biz_order_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '涓氬姟璁㈠崟鍙凤紙鍏宠仈order_info.order_no锛',
  `user_id` bigint NOT NULL COMMENT '浠樻?鐢ㄦ埛ID',
  `merchant_id` bigint NULL DEFAULT NULL COMMENT '鏀舵?鍟嗘埛ID锛堝晢瀹惰繘浠跺悗鐨勭敤鎴稩D锛',
  `merchant_no` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '鍟嗘埛鍙凤紙杩涗欢鍚庣殑鍟嗘埛鍙凤級',
  `payment_amount` decimal(15, 2) NOT NULL COMMENT '鏀?粯閲戦?',
  `actual_amount` decimal(15, 2) NULL DEFAULT NULL COMMENT '瀹為檯鏀?粯閲戦?锛堝彲鑳芥湁浼樻儬锛',
  `currency` varchar(8) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT 'CNY' COMMENT '甯佺?',
  `pay_method` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '鏀?粯鏂瑰紡锛歐ECHAT_MP,ALIPAY_MP,BALANCE绛',
  `pay_scene` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '鏀?粯鍦烘櫙锛歁INI_PROGRAM,APP,H5,PC绛',
  `pay_status` tinyint NOT NULL DEFAULT 1 COMMENT '鏀?粯鐘舵?锛?-寰呮敮浠橈紝2-鏀?粯涓?紝3-鏀?粯鎴愬姛锛?-鏀?粯澶辫触锛?-宸插叧闂?紝6-宸查?娆',
  `third_pay_no` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '绗?笁鏂规敮浠樻祦姘村彿',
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
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '鏀?粯璁㈠崟琛' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of payment_order
-- ----------------------------

-- ----------------------------
-- Table structure for product_category
-- ----------------------------
DROP TABLE IF EXISTS `product_category`;
CREATE TABLE `product_category`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `parent_id` bigint NULL DEFAULT 0 COMMENT '父分类ID，0表示一级分类',
  `category_name` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '分类名称',
  `category_icon` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '分类图标',
  `sort_order` int NULL DEFAULT 0 COMMENT '排序',
  `status` tinyint(1) NULL DEFAULT 1 COMMENT '状态：0-禁用，1-启用',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_parent_id`(`parent_id` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 11 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '商品分类表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of product_category
-- ----------------------------
INSERT INTO `product_category` VALUES (1, 0, '数码电子', NULL, 1, 1, '2025-08-26 19:26:40', '2025-08-26 19:26:40');
INSERT INTO `product_category` VALUES (2, 0, '服装鞋帽', NULL, 2, 1, '2025-08-26 19:26:40', '2025-08-26 19:26:40');
INSERT INTO `product_category` VALUES (3, 0, '家居用品', NULL, 3, 1, '2025-08-26 19:26:40', '2025-08-26 19:26:40');
INSERT INTO `product_category` VALUES (4, 0, '美妆护肤', NULL, 4, 1, '2025-08-26 19:26:40', '2025-08-26 19:26:40');
INSERT INTO `product_category` VALUES (5, 0, '食品饮料', NULL, 5, 1, '2025-08-26 19:26:40', '2025-08-26 19:26:40');
INSERT INTO `product_category` VALUES (6, 1, '手机数码', NULL, 1, 1, '2025-08-26 19:26:40', '2025-08-26 19:26:40');
INSERT INTO `product_category` VALUES (7, 1, '电脑办公', NULL, 2, 1, '2025-08-26 19:26:40', '2025-08-26 19:26:40');
INSERT INTO `product_category` VALUES (8, 2, '男装', NULL, 1, 1, '2025-08-26 19:26:40', '2025-08-26 19:26:40');
INSERT INTO `product_category` VALUES (9, 2, '女装', NULL, 2, 1, '2025-08-26 19:26:40', '2025-08-26 19:26:40');
INSERT INTO `product_category` VALUES (10, 2, '鞋靴', NULL, 3, 1, '2025-08-26 19:26:40', '2025-08-26 19:26:40');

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
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '商品信息表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of product_info
-- ----------------------------

-- ----------------------------
-- Table structure for product_spec
-- ----------------------------
DROP TABLE IF EXISTS `product_spec`;
CREATE TABLE `product_spec`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `product_id` bigint NOT NULL COMMENT '商品ID',
  `spec_name` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '规格名称',
  `spec_value` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '规格值',
  `price_adjustment` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '价格调整',
  `stock` int NULL DEFAULT 0 COMMENT '规格库存',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_product_id`(`product_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '商品规格表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of product_spec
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
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '閫??璁㈠崟琛' ROW_FORMAT = Dynamic;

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
  `shop_name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '店铺名称',
  `shop_logo` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '店铺logo',
  `shop_desc` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '店铺描述',
  `shop_link` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '店铺链接后缀',
  `custom_domain` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '自定义域名',
  `shop_qr_code` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '店铺二维码',
  `shop_status` tinyint(1) NULL DEFAULT 1 COMMENT '店铺状态：0-关闭，1-营业中',
  `is_verified` tinyint(1) NULL DEFAULT 0 COMMENT '是否认证：0-否，1-是',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `banner_json` json NULL,
  `theme` varchar(40) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'default',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_user_id`(`user_id` ASC) USING BTREE,
  UNIQUE INDEX `uk_shop_link`(`shop_link` ASC) USING BTREE,
  INDEX `idx_shop_status`(`shop_status` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '店铺信息表' ROW_FORMAT = Dynamic;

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
  `product_spec` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '商品规格',
  `quantity` int NOT NULL COMMENT '数量',
  `selected` tinyint(1) NULL DEFAULT 1 COMMENT '是否选中：0-否，1-是',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_user_product_spec`(`user_id` ASC, `product_id` ASC, `product_spec` ASC) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 6 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '购物车表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of shopping_cart
-- ----------------------------
INSERT INTO `shopping_cart` VALUES (1, 8, 1, '颜色:白|尺码:L', 2, 1, '2025-09-01 22:05:09', '2025-09-01 22:05:09');
INSERT INTO `shopping_cart` VALUES (2, 8, 2, '颜色:黑|版本:标准', 1, 1, '2025-09-01 22:05:09', '2025-09-01 22:05:09');
INSERT INTO `shopping_cart` VALUES (3, 2, 1, '颜色:黑色|尺码:M', 1, 1, '2025-09-02 12:13:50', '2025-09-02 12:13:50');
INSERT INTO `shopping_cart` VALUES (4, 2, 2, '颜色:灰色|尺码:41', 2, 1, '2025-09-02 12:13:50', '2025-09-02 12:13:50');
INSERT INTO `shopping_cart` VALUES (5, 3, 1, '颜色:白色|尺码:M', 1, 1, '2025-09-02 12:13:50', '2025-09-02 12:13:50');

-- ----------------------------
-- Table structure for sys_product
-- ----------------------------
DROP TABLE IF EXISTS `sys_product`;
CREATE TABLE `sys_product`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '涓婚敭ID',
  `name` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '鍟嗗搧鍚嶇О',
  `description` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '鍟嗗搧鎻忚堪',
  `image_list` json NULL COMMENT '鍟嗗搧鍥剧墖鍒楄〃',
  `detail_list` json NULL COMMENT '鍟嗗搧璇︽儏鍥惧垪琛',
  `viewer` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '璋佸彲浠ョ湅',
  `category_list` json NULL COMMENT '鏍囩?鍒嗙被鍒楄〃',
  `source_list` json NULL COMMENT '鏉ユ簮鍒楄〃',
  `barcode` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '鏉″舰鐮',
  `product_code` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '璐у彿',
  `delivery_method` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'a' COMMENT '鍙戣揣鏂瑰紡锛歛-鍥哄畾鍊硷紝b-鍖呴偖锛宑-鏍规嵁涔板?璺濈?浼扮畻',
  `fixed_price` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '鍥哄畾杩愯垂',
  `price` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '鍞?环',
  `price_type` int NULL DEFAULT 1 COMMENT '鍞?环鍙??鎬х被鍨嬶細1-鍏?紑锛?-绉佸瘑锛?-閮ㄥ垎鍙??锛?-涓嶇粰璋佺湅',
  `price_users` json NULL COMMENT '鍞?环鍙??鐢ㄦ埛鍒楄〃',
  `price1` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '鎷胯揣浠',
  `price1_type` int NULL DEFAULT 2 COMMENT '鎷胯揣浠峰彲瑙佹?绫诲瀷',
  `price1_users` json NULL COMMENT '鎷胯揣浠峰彲瑙佺敤鎴峰垪琛',
  `price2` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '鎵瑰彂浠',
  `price2_type` int NULL DEFAULT 1 COMMENT '鎵瑰彂浠峰彲瑙佹?绫诲瀷',
  `price2_users` json NULL COMMENT '鎵瑰彂浠峰彲瑙佺敤鎴峰垪琛',
  `price3` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '鎵撳寘浠',
  `price3_type` int NULL DEFAULT 1 COMMENT '鎵撳寘浠峰彲瑙佹?绫诲瀷',
  `price3_users` json NULL COMMENT '鎵撳寘浠峰彲瑙佺敤鎴峰垪琛',
  `price4` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '浠ｅ彂浠',
  `price4_type` int NULL DEFAULT 1 COMMENT '浠ｅ彂浠峰彲瑙佹?绫诲瀷',
  `price4_users` json NULL COMMENT '浠ｅ彂浠峰彲瑙佺敤鎴峰垪琛',
  `price_markup_type` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'fixed' COMMENT '鍔犱环绫诲瀷锛歠ixed-鍥哄畾鍊硷紝ratio-鎸夋瘮渚',
  `price_markup_fixed` decimal(10, 2) NULL DEFAULT 0.00 COMMENT '鍥哄畾鍔犱环鍊',
  `price_markup_ratio` decimal(5, 2) NULL DEFAULT 0.00 COMMENT '鎸夋瘮渚嬪姞浠风櫨鍒嗘瘮',
  `hide_desc_price` tinyint(1) NULL DEFAULT 0 COMMENT '灞忚斀鍟嗗搧鎻忚堪浠锋牸',
  `auto_fill_price` tinyint(1) NULL DEFAULT 1 COMMENT '鎻愬彇鍟嗗搧鎻忚堪浠锋牸濉?啓',
  `hide_contact` tinyint(1) NULL DEFAULT 0 COMMENT '灞忚斀鑱旂郴鏂瑰紡/寰?俊鍙',
  `inventory` int NULL DEFAULT 0 COMMENT '搴撳瓨',
  `weight` decimal(8, 3) NULL DEFAULT 0.000 COMMENT '閲嶉噺锛坘g锛',
  `remark` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '澶囨敞',
  `remark_type` int NULL DEFAULT 1 COMMENT '澶囨敞鍙??鎬х被鍨',
  `remark_users` json NULL COMMENT '澶囨敞鍙??鐢ㄦ埛鍒楄〃',
  `spec_list` json NULL COMMENT '瑙勬牸鍒楄〃',
  `spec_detail_list` json NULL COMMENT '瑙勬牸璇︽儏鍒楄〃',
  `status` int NULL DEFAULT 0 COMMENT '鍟嗗搧鐘舵?锛?-鑽夌?锛?-宸插彂甯冿紝2-宸蹭笅鏋',
  `create_user_id` bigint NOT NULL COMMENT '鍒涘缓鑰匢D',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '鍒涘缓鏃堕棿',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '鏇存柊鏃堕棿',
  `deleted` int NULL DEFAULT 0 COMMENT '閫昏緫鍒犻櫎鏍囪瘑锛?-鏈?垹闄わ紝1-宸插垹闄',
  `category_ids` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci GENERATED ALWAYS AS (json_unquote(json_extract(`category_list`,_gbk'$[*].id'))) VIRTUAL COMMENT '鍒嗙被ID鍒楄〃锛堢敤浜庣储寮曪級' NULL,
  `source_ids` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci GENERATED ALWAYS AS (json_unquote(json_extract(`source_list`,_gbk'$[*].id'))) VIRTUAL COMMENT '鏉ユ簮ID鍒楄〃锛堢敤浜庣储寮曪級' NULL,
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_create_user_id`(`create_user_id` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE,
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE,
  INDEX `idx_name`(`name` ASC) USING BTREE,
  INDEX `idx_barcode`(`barcode` ASC) USING BTREE,
  INDEX `idx_product_code`(`product_code` ASC) USING BTREE,
  INDEX `idx_category_ids`(`category_ids` ASC) USING BTREE,
  INDEX `idx_source_ids`(`source_ids` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 6 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '鍟嗗搧琛' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of sys_product
-- ----------------------------
INSERT INTO `sys_product` VALUES (1, '演示商品A', '纯棉T恤，舒适透气', '[\"/static/default-goods.png\"]', '[\"/static/default-goods.png\"]', 'PUBLIC', '[\"夏季\", \"上衣\"]', NULL, NULL, NULL, 'a', 0.00, 59.90, 1, NULL, 0.00, 2, NULL, 0.00, 1, NULL, 0.00, 1, NULL, 0.00, 1, NULL, 'fixed', 0.00, 0.00, 0, 1, 0, 999, 0.000, NULL, 1, NULL, NULL, NULL, 1, 9, '2025-09-01 22:05:09', '2025-09-01 22:05:09', 0, DEFAULT, DEFAULT);
INSERT INTO `sys_product` VALUES (2, '演示商品B', '蓝牙耳机，降噪好音质', '[\"/static/default-goods.png\"]', '[\"/static/default-goods.png\"]', 'PUBLIC', '[\"数码\", \"耳机\"]', NULL, NULL, NULL, 'a', 0.00, 199.00, 1, NULL, 0.00, 2, NULL, 0.00, 1, NULL, 0.00, 1, NULL, 0.00, 1, NULL, 'fixed', 0.00, 0.00, 0, 1, 0, 500, 0.000, NULL, 1, NULL, NULL, NULL, 1, 9, '2025-09-01 22:05:09', '2025-09-01 22:05:09', 0, DEFAULT, DEFAULT);
INSERT INTO `sys_product` VALUES (3, '演示商品C', '运动水杯，安全材质', '[\"/static/default-goods.png\"]', '[\"/static/default-goods.png\"]', 'PUBLIC', '[\"运动\", \"户外\"]', NULL, NULL, NULL, 'a', 0.00, 39.90, 1, NULL, 0.00, 2, NULL, 0.00, 1, NULL, 0.00, 1, NULL, 0.00, 1, NULL, 'fixed', 0.00, 0.00, 0, 1, 0, 800, 0.000, NULL, 1, NULL, NULL, NULL, 1, 9, '2025-09-01 22:05:09', '2025-09-01 22:05:09', 0, DEFAULT, DEFAULT);
INSERT INTO `sys_product` VALUES (4, '纯棉T恤 男款', '舒适透气，夏季必备', '[\"/files/p/tee1-1.jpg\", \"/files/p/tee1-2.jpg\", \"/files/p/tee1-3.jpg\"]', '[\"/files/pd/tee1-d1.jpg\", \"/files/pd/tee1-d2.jpg\"]', NULL, '[{\"id\": 101, \"name\": \"男装\"}, {\"id\": 201, \"name\": \"夏季\"}]', '[{\"id\": 1, \"name\": \"自营\"}]', NULL, NULL, 'a', 0.00, 79.90, 1, NULL, 0.00, 2, NULL, 0.00, 1, NULL, 0.00, 1, NULL, 0.00, 1, NULL, 'fixed', 0.00, 0.00, 0, 1, 0, 500, 0.000, NULL, 1, NULL, '[{\"name\": \"颜色\", \"values\": [\"黑色\", \"白色\", \"藏青\"]}, {\"name\": \"尺码\", \"values\": [\"M\", \"L\", \"XL\"]}]', '[{\"skuId\": 90001, \"specName\": \"颜色\", \"specValue\": \"黑色\"}, {\"skuId\": 90001, \"specName\": \"尺码\", \"specValue\": \"M\"}, {\"skuId\": 90002, \"specName\": \"颜色\", \"specValue\": \"黑色\"}, {\"skuId\": 90002, \"specName\": \"尺码\", \"specValue\": \"L\"}, {\"skuId\": 90003, \"specName\": \"颜色\", \"specValue\": \"白色\"}, {\"skuId\": 90003, \"specName\": \"尺码\", \"specValue\": \"M\"}]', 1, 31, '2025-09-02 12:13:50', '2025-09-02 12:13:50', 0, DEFAULT, DEFAULT);
INSERT INTO `sys_product` VALUES (5, '运动跑鞋', '缓震透气，跑步健身必备', '[\"/files/p/shoes1-1.jpg\", \"/files/p/shoes1-2.jpg\", \"/files/p/shoes1-3.jpg\"]', '[\"/files/pd/shoes1-d1.jpg\", \"/files/pd/shoes1-d2.jpg\"]', NULL, '[{\"id\": 102, \"name\": \"鞋靴\"}, {\"id\": 202, \"name\": \"运动\"}]', '[{\"id\": 2, \"name\": \"供应商A\"}]', NULL, NULL, 'a', 0.00, 399.00, 1, NULL, 0.00, 2, NULL, 0.00, 1, NULL, 0.00, 1, NULL, 0.00, 1, NULL, 'fixed', 0.00, 0.00, 0, 1, 0, 300, 0.000, NULL, 1, NULL, '[{\"name\": \"颜色\", \"values\": [\"黑色\", \"灰色\"]}, {\"name\": \"尺码\", \"values\": [\"39\", \"40\", \"41\", \"42\"]}]', '[{\"skuId\": 90101, \"specName\": \"颜色\", \"specValue\": \"黑色\"}, {\"skuId\": 90101, \"specName\": \"尺码\", \"specValue\": \"40\"}, {\"skuId\": 90102, \"specName\": \"颜色\", \"specValue\": \"灰色\"}, {\"skuId\": 90102, \"specName\": \"尺码\", \"specValue\": \"41\"}]', 1, 32, '2025-09-02 12:13:50', '2025-09-02 12:13:50', 0, DEFAULT, DEFAULT);

-- ----------------------------
-- Table structure for sys_user
-- ----------------------------
DROP TABLE IF EXISTS `sys_user`;
CREATE TABLE `sys_user`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `username` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '用户名',
  `password` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '密码',
  `nickname` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '昵称',
  `avatar` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '头像URL',
  `email` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '邮箱',
  `phone` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '手机号',
  `gender` tinyint(1) NULL DEFAULT 0 COMMENT '性别：0-未知，1-男，2-女',
  `country` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT '' COMMENT '国家',
  `province` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT '' COMMENT '省份',
  `city` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT '' COMMENT '城市',
  `birthday` date NULL DEFAULT NULL COMMENT '生日',
  `status` tinyint(1) NULL DEFAULT 1 COMMENT '状态：0-禁用，1-启用',
  `is_vip` tinyint(1) NULL DEFAULT 0 COMMENT '是否VIP会员：0-否，1-是',
  `vip_expire_time` datetime NULL DEFAULT NULL COMMENT 'VIP过期时间',
  `is_online` tinyint(1) NULL DEFAULT 0 COMMENT '在线状态：0-离线，1-在线',
  `last_login_time` datetime NULL DEFAULT NULL COMMENT '最后登录时间',
  `last_login_ip` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '最后登录IP',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `openid` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT '' COMMENT '微信openid',
  `unionid` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '微信unionid',
  `avatar_name` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '头像文件名',
  `avatar_url` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '头像URL',
  `deleted` tinyint(1) NULL DEFAULT 0 COMMENT '逻辑删除标识：0-未删除，1-已删除',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_username`(`username` ASC) USING BTREE,
  UNIQUE INDEX `uk_phone`(`phone` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE,
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE,
  INDEX `idx_sys_user_openid`(`openid` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 115 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '用户表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of sys_user
-- ----------------------------
INSERT INTO `sys_user` VALUES (1, 'admin', '$2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iAt6Z5EHsM8lE9lBOsl7iKTVEFDi', '系统管理员', NULL, 'admin@example.com', NULL, 0, '', '', '', NULL, 1, 1, NULL, 0, NULL, NULL, '2025-08-26 19:26:40', '2025-08-26 19:26:40', '', NULL, NULL, NULL, 0);
INSERT INTO `sys_user` VALUES (2, 'test', '$2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iAt6Z5EHsM8lE9lBOsl7iKTVEFDi', '测试用户', NULL, 'test@example.com', NULL, 0, '', '', '', NULL, 1, 0, NULL, 0, NULL, NULL, '2025-08-26 19:26:40', '2025-08-26 19:26:40', '', NULL, NULL, NULL, 0);
INSERT INTO `sys_user` VALUES (3, 'dev_dev001', 'dev-login-placeholder', 'DevInMp', NULL, NULL, NULL, 0, '', '', '', NULL, 1, 0, NULL, 0, NULL, NULL, '2025-09-01 15:48:41', '2025-09-02 02:33:47', 'dev001', NULL, NULL, '', 0);
INSERT INTO `sys_user` VALUES (8, 'buyer1', '$2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iAt6Z5EHsM8lE9lBOsl7iKTVEFDi', 'Buyer', NULL, 'buyer1@example.com', '13800000001', 0, '中国', '江苏', '南京', NULL, 1, 0, NULL, 0, NULL, NULL, '2025-09-01 22:05:09', '2025-09-02 01:41:58', 'demo_buyer', NULL, NULL, '', 0);
INSERT INTO `sys_user` VALUES (9, 'seller1', '$2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iAt6Z5EHsM8lE9lBOsl7iKTVEFDi', '演示商家', NULL, 'seller1@example.com', '13800000002', 0, '中国', '江苏', '南京', NULL, 1, 0, NULL, 0, NULL, NULL, '2025-09-01 22:05:09', '2025-09-01 22:05:09', 'demo_seller', NULL, NULL, '', 0);
INSERT INTO `sys_user` VALUES (45, 'buyer003', '$2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iAt6Z5EHsM8lE9lBOsl7iKTVEFDi', '买家003', '/files/avatar/u3.jpg', 'buyer003@example.com', '13800000003', 0, '中国', '上海', '上海', NULL, 1, 0, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0);
INSERT INTO `sys_user` VALUES (46, 'buyer004', '$2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iAt6Z5EHsM8lE9lBOsl7iKTVEFDi', '买家004', '/files/avatar/u4.jpg', 'buyer004@example.com', '13800000004', 1, '中国', '浙江', '杭州', NULL, 1, 0, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0);
INSERT INTO `sys_user` VALUES (47, 'buyer005', '', '买家005', '/files/avatar/u5.jpg', 'buyer005@example.com', '13800000005', 2, '中国', '北京', '北京', NULL, 1, 0, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0);
INSERT INTO `sys_user` VALUES (48, 'buyer006', '', '买家006', '/files/avatar/u6.jpg', 'buyer006@example.com', '13800000006', 1, '中国', '广东', '广州', NULL, 1, 0, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0);
INSERT INTO `sys_user` VALUES (49, 'buyer007', '', '买家007', '/files/avatar/u7.jpg', 'buyer007@example.com', '13800000007', 2, '中国', '广东', '深圳', NULL, 1, 0, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0);
INSERT INTO `sys_user` VALUES (50, 'buyer008', '', '买家008', '/files/avatar/u8.jpg', 'buyer008@example.com', '13800000008', 0, '中国', '四川', '成都', NULL, 1, 0, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0);
INSERT INTO `sys_user` VALUES (51, 'buyer009', '', '买家009', '/files/avatar/u9.jpg', 'buyer009@example.com', '13800000009', 1, '中国', '湖北', '武汉', NULL, 1, 0, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0);
INSERT INTO `sys_user` VALUES (52, 'buyer010', '', '买家010', '/files/avatar/u10.jpg', 'buyer010@example.com', '13800000010', 2, '中国', '河南', '郑州', NULL, 1, 0, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0);
INSERT INTO `sys_user` VALUES (53, 'buyer011', '', '买家011', '/files/avatar/u11.jpg', 'buyer011@example.com', '13800000011', 1, '中国', '河北', '石家庄', NULL, 1, 0, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0);
INSERT INTO `sys_user` VALUES (54, 'buyer012', '', '买家012', '/files/avatar/u12.jpg', 'buyer012@example.com', '13800000012', 2, '中国', '辽宁', '沈阳', NULL, 1, 0, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0);
INSERT INTO `sys_user` VALUES (55, 'buyer013', '', '买家013', '/files/avatar/u13.jpg', 'buyer013@example.com', '13800000013', 0, '中国', '吉林', '长春', NULL, 1, 0, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0);
INSERT INTO `sys_user` VALUES (56, 'buyer014', '', '买家014', '/files/avatar/u14.jpg', 'buyer014@example.com', '13800000014', 1, '中国', '黑龙江', '哈尔滨', NULL, 1, 0, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0);
INSERT INTO `sys_user` VALUES (57, 'buyer015', '', '买家015', '/files/avatar/u15.jpg', 'buyer015@example.com', '13800000015', 2, '中国', '山东', '青岛', NULL, 1, 0, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0);
INSERT INTO `sys_user` VALUES (58, 'buyer016', '', '买家016', '/files/avatar/u16.jpg', 'buyer016@example.com', '13800000016', 1, '中国', '山西', '太原', NULL, 1, 0, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0);
INSERT INTO `sys_user` VALUES (59, 'buyer017', '', '买家017', '/files/avatar/u17.jpg', 'buyer017@example.com', '13800000017', 2, '中国', '陕西', '西安', NULL, 1, 0, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0);
INSERT INTO `sys_user` VALUES (60, 'buyer018', '', '买家018', '/files/avatar/u18.jpg', 'buyer018@example.com', '13800000018', 0, '中国', '云南', '昆明', NULL, 1, 0, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0);
INSERT INTO `sys_user` VALUES (61, 'buyer019', '', '买家019', '/files/avatar/u19.jpg', 'buyer019@example.com', '13800000019', 1, '中国', '贵州', '贵阳', NULL, 1, 0, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0);
INSERT INTO `sys_user` VALUES (62, 'buyer020', '', '买家020', '/files/avatar/u20.jpg', 'buyer020@example.com', '13800000020', 2, '中国', '广西', '南宁', NULL, 1, 0, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0);
INSERT INTO `sys_user` VALUES (63, 'buyer021', '', '买家021', '/files/avatar/u21.jpg', 'buyer021@example.com', '13800000021', 1, '中国', '江西', '南昌', NULL, 1, 0, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0);
INSERT INTO `sys_user` VALUES (64, 'buyer022', '', '买家022', '/files/avatar/u22.jpg', 'buyer022@example.com', '13800000022', 2, '中国', '福建', '厦门', NULL, 1, 0, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0);
INSERT INTO `sys_user` VALUES (65, 'buyer023', '', '买家023', '/files/avatar/u23.jpg', 'buyer023@example.com', '13800000023', 0, '中国', '海南', '海口', NULL, 1, 0, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0);
INSERT INTO `sys_user` VALUES (66, 'buyer024', '', '买家024', '/files/avatar/u24.jpg', 'buyer024@example.com', '13800000024', 1, '中国', '湖南', '长沙', NULL, 1, 0, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0);
INSERT INTO `sys_user` VALUES (67, 'buyer025', '', '买家025', '/files/avatar/u25.jpg', 'buyer025@example.com', '13800000025', 2, '中国', '安徽', '合肥', NULL, 1, 0, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0);
INSERT INTO `sys_user` VALUES (68, 'buyer026', '', '买家026', '/files/avatar/u26.jpg', 'buyer026@example.com', '13800000026', 1, '中国', '重庆', '重庆', NULL, 1, 0, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0);
INSERT INTO `sys_user` VALUES (69, 'buyer027', '', '买家027', '/files/avatar/u27.jpg', 'buyer027@example.com', '13800000027', 2, '中国', '天津', '天津', NULL, 1, 0, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0);
INSERT INTO `sys_user` VALUES (70, 'buyer028', '', '买家028', '/files/avatar/u28.jpg', 'buyer028@example.com', '13800000028', 0, '中国', '甘肃', '兰州', NULL, 1, 0, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0);
INSERT INTO `sys_user` VALUES (71, 'buyer029', '', '买家029', '/files/avatar/u29.jpg', 'buyer029@example.com', '13800000029', 1, '中国', '内蒙古', '呼和浩特', NULL, 1, 0, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0);
INSERT INTO `sys_user` VALUES (72, 'buyer030', '', '买家030', '/files/avatar/u30.jpg', 'buyer030@example.com', '13800000030', 2, '中国', '宁夏', '银川', NULL, 1, 0, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0);
INSERT INTO `sys_user` VALUES (73, 'seller001', '', '卖家001', '/files/avatar/s1.jpg', 'seller001@example.com', '13900000001', 1, '中国', '江苏', '南京', NULL, 1, 0, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0);
INSERT INTO `sys_user` VALUES (74, 'seller002', '', '卖家002', '/files/avatar/s2.jpg', 'seller002@example.com', '13900000002', 2, '中国', '上海', '上海', NULL, 1, 0, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0);
INSERT INTO `sys_user` VALUES (75, 'seller003', '', '卖家003', '/files/avatar/s3.jpg', 'seller003@example.com', '13900000003', 0, '中国', '浙江', '杭州', NULL, 1, 0, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0);
INSERT INTO `sys_user` VALUES (76, 'seller004', '', '卖家004', '/files/avatar/s4.jpg', 'seller004@example.com', '13900000004', 1, '中国', '广东', '深圳', NULL, 1, 0, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0);
INSERT INTO `sys_user` VALUES (77, 'seller005', '', '卖家005', '/files/avatar/s5.jpg', 'seller005@example.com', '13900000005', 2, '中国', '北京', '北京', NULL, 1, 0, NULL, 0, NULL, NULL, '2025-09-02 12:12:49', '2025-09-02 12:12:49', '', NULL, NULL, NULL, 0);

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
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted` tinyint NULL DEFAULT 0,
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 8 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '用户地址表' ROW_FORMAT = Dynamic;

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
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '用户认证表' ROW_FORMAT = Dynamic;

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
  `view_mode` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT 'buy' COMMENT 'buy/sell',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `pref_json` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL,
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_user_id`(`user_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '鐢ㄦ埛鍋忓ソ' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of sys_user_pref
-- ----------------------------

-- ----------------------------
-- Table structure for system_config
-- ----------------------------
DROP TABLE IF EXISTS `system_config`;
CREATE TABLE `system_config`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `config_key` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '配置键',
  `config_value` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '配置值',
  `config_desc` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '配置描述',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_config_key`(`config_key` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 6 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '系统配置表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of system_config
-- ----------------------------
INSERT INTO `system_config` VALUES (1, 'site_name', 'My-Shop', '网站名称', '2025-08-26 19:26:40', '2025-08-26 19:26:40');
INSERT INTO `system_config` VALUES (2, 'site_description', '综合性电商社交平台', '网站描述', '2025-08-26 19:26:40', '2025-08-26 19:26:40');
INSERT INTO `system_config` VALUES (3, 'default_avatar', '/static/images/default-avatar.png', '默认头像', '2025-08-26 19:26:40', '2025-08-26 19:26:40');
INSERT INTO `system_config` VALUES (4, 'max_product_images', '9', '商品最大图片数量', '2025-08-26 19:26:40', '2025-08-26 19:26:40');
INSERT INTO `system_config` VALUES (5, 'max_dynamic_images', '6', '动态最大图片数量', '2025-08-26 19:26:40', '2025-08-26 19:26:40');

-- ----------------------------
-- Table structure for transaction_record
-- ----------------------------
DROP TABLE IF EXISTS `transaction_record`;
CREATE TABLE `transaction_record`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `transaction_no` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '交易流水号',
  `transaction_type` tinyint(1) NOT NULL COMMENT '交易类型：1-充值，2-提现，3-收入，4-支出，5-退款',
  `amount` decimal(12, 2) NOT NULL COMMENT '交易金额',
  `balance` decimal(12, 2) NOT NULL COMMENT '交易后余额',
  `description` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '交易描述',
  `related_id` bigint NULL DEFAULT NULL COMMENT '关联ID（订单ID等）',
  `status` tinyint(1) NULL DEFAULT 1 COMMENT '状态：0-处理中，1-成功，2-失败',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_transaction_no`(`transaction_no` ASC) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_transaction_type`(`transaction_type` ASC) USING BTREE,
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '交易记录表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of transaction_record
-- ----------------------------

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
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '用户银行卡表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of user_bank_card
-- ----------------------------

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
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '用户卡密表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of user_card
-- ----------------------------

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
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '用户动态表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of user_dynamic
-- ----------------------------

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
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '好友关系表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of user_friend
-- ----------------------------

-- ----------------------------
-- Table structure for user_online_status
-- ----------------------------
DROP TABLE IF EXISTS `user_online_status`;
CREATE TABLE `user_online_status`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '涓婚敭ID',
  `user_id` bigint NOT NULL COMMENT '鐢ㄦ埛ID',
  `session_key` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT 'WebSocket浼氳瘽鏍囪瘑',
  `online_status` int NULL DEFAULT 1 COMMENT '鍦ㄧ嚎鐘舵?锛?-绂荤嚎锛?-鍦ㄧ嚎锛?-蹇欑?锛?-闅愯韩',
  `last_active_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '鏈?悗娲昏穬鏃堕棿',
  `client_info` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '瀹㈡埛绔?俊鎭?紙IP銆佽?澶囩瓑锛',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '鍒涘缓鏃堕棿',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '鏇存柊鏃堕棿',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_user_session`(`user_id` ASC, `session_key` ASC) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_online_status`(`online_status` ASC) USING BTREE,
  INDEX `idx_last_active_time`(`last_active_time` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '鐢ㄦ埛鍦ㄧ嚎鐘舵?琛' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of user_online_status
-- ----------------------------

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
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '用户钱包表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of user_wallet
-- ----------------------------

SET FOREIGN_KEY_CHECKS = 1;
