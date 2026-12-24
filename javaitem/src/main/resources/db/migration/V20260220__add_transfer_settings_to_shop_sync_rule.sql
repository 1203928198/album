ALTER TABLE shop_sync_rule
    ADD COLUMN IF NOT EXISTS filter_contact_info  TINYINT(1) NOT NULL DEFAULT 0 COMMENT '过滤联系方式（微信/QQ/手机号）',
    ADD COLUMN IF NOT EXISTS hide_desc_price       TINYINT(1) NOT NULL DEFAULT 0 COMMENT '屏蔽商品描述价格',
    ADD COLUMN IF NOT EXISTS auto_fill_price       TINYINT(1) NOT NULL DEFAULT 0 COMMENT '自动提取描述价格填充到售价';
