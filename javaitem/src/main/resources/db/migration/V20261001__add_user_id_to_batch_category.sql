-- ES 全量同步「轮次 × 分类」明细：补充归属用户ID
-- 背景：es-collect 大/小分类列表需展示「用户ID / 头像 / 昵称」，头像与昵称取自 sys_user，
--       经本表新增的 user_id 关联；user_id 在每轮结束写快照时从 product_category.user_id 取值，
--       与 category_name 同为「冗余快照」语义（分类改名/删除不影响历史轮次展示）。
-- 注意：此前的「单轮 3000 行截断」已移除，不再有静默丢数据；本列仅用于展示关联。

ALTER TABLE product_sync_batch_category
    ADD COLUMN user_id BIGINT NULL
        COMMENT '分类归属用户ID（写时从 product_category.user_id 快照）；未归类/未知分类为 NULL' AFTER delete_count;

-- 回填历史轮次：仅当分类记录仍存在时回填；已删除的分类 user_id 保持 NULL（前端对应行显示「-」）
UPDATE product_sync_batch_category c
    JOIN product_category pc ON pc.id = c.category_id
    SET c.user_id = pc.user_id
    WHERE c.user_id IS NULL;
