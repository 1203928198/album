-- 需求 50.1-4: 公告按 买家/卖家 分别展示
-- admin_article(audience): 1=买家公告 2=卖家公告 (历史数据默认按买家公告处理)
ALTER TABLE `admin_article`
    ADD COLUMN `audience` tinyint(1) NOT NULL DEFAULT 1 COMMENT '公告对象：1=买家公告，2=卖家公告' AFTER `is_top`;
