ALTER TABLE `sys_user_pref`
ADD COLUMN `category_sheet_style` varchar(8) NOT NULL DEFAULT 'style1' COMMENT '商品分类弹窗风格：style1|style2' AFTER `view_mode`;
