-- 店铺PDF文件表
-- 业务通过 doc_id 关联 sys_doc，文件元数据（大小/MIME/存储key等）由 sys_doc 承载，不冗余
CREATE TABLE `shop_pdf_file` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `shop_id` bigint NOT NULL COMMENT '店铺ID(shop_info.id)',
  `user_id` bigint NOT NULL COMMENT '上传用户ID(冗余shop_info.user_id,便于归属校验)',
  `doc_id` bigint NOT NULL COMMENT 'PDF文件docId(sys_doc.id)',
  `file_name` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci DEFAULT NULL COMMENT '展示文件名(为空时回退sys_doc.original_name)',
  `sort_order` int NOT NULL DEFAULT '0' COMMENT '排序值(越小越靠前)',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态：1启用 0禁用',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除：0未删 1已删',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  KEY `idx_pdf_shop` (`shop_id`,`deleted`,`sort_order`,`id`) USING BTREE,
  KEY `idx_pdf_doc_id` (`doc_id`) USING BTREE,
  KEY `idx_pdf_user_time` (`user_id`,`create_time`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci ROW_FORMAT=DYNAMIC COMMENT='店铺PDF文件表(业务通过docId关联sys_doc)';
