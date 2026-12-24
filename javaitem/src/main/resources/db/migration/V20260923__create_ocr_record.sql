CREATE TABLE IF NOT EXISTS `ocr_record` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `product_id` bigint(20) NOT NULL COMMENT '商品ID（sys_product.id）',
  `user_id` bigint(20) NOT NULL COMMENT '商品所属用户ID（sys_product.create_user_id）',
  `product_type` varchar(32) DEFAULT NULL COMMENT '商品来源类型：single_move-单次搬家, one_click_move-一键搬家, auto_move-自动转图搬家',
  `ocr_type` varchar(32) NOT NULL COMMENT '识别类型：contact_product-识别联系商品, desc_price_mask-描述价格屏蔽, desc_price_extract-描述价格提取, desc_contact_mask-屏蔽描述联系方式, image_contact_mask-屏蔽图片联系方式',
  `ocr_status` varchar(16) NOT NULL DEFAULT 'pending' COMMENT '识别状态：pending-待识别, recognized-已识别, failed-识别失败',
  `source_image_url` varchar(1000) DEFAULT NULL COMMENT '识别源图片URL（图片OCR时）',
  `source_text` text COMMENT '识别源文本（文本正则时）',
  `ocr_result_json` text COMMENT '识别结果JSON',
  `ocr_error_msg` varchar(500) DEFAULT NULL COMMENT '失败原因',
  `hit_contact` tinyint(1) DEFAULT '0' COMMENT '是否命中联系方式',
  `hit_price` tinyint(1) DEFAULT '0' COMMENT '是否命中价格',
  `recognize_time` datetime DEFAULT NULL COMMENT '识别完成时间',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_product_id` (`product_id`),
  KEY `idx_user_id` (`user_id`),
  KEY `idx_ocr_status` (`ocr_status`),
  KEY `idx_ocr_type` (`ocr_type`),
  KEY `idx_product_type` (`product_type`),
  KEY `idx_update_time` (`update_time`),
  KEY `idx_user_status` (`user_id`, `ocr_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品OCR识别记录';

ALTER TABLE `sys_product`
  ADD COLUMN IF NOT EXISTS `product_type` varchar(32) DEFAULT NULL COMMENT '商品来源类型：single_move-单次搬家, one_click_move-一键搬家, auto_move-自动转图搬家, manual-手动创建' AFTER `source_type`;