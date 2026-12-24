-- sys_product 新增字段：来源用户ID（来源产品的创建用户ID，用于追溯转存/搬家的来源店铺）
-- 与已有的 source_type（来源类型）、source_product_id（来源商品ID）配套。
-- 新增/编辑商品接口（addProduct/updateProduct）会将 ProductRequest.sourceUserId 保存到该列。
ALTER TABLE `sys_product`
    ADD COLUMN `source_user_id` int DEFAULT NULL COMMENT '来源用户ID（来源产品的创建用户ID，用于追溯转存/搬家的来源店铺）';
