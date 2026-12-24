package com.example.ht.canal;

/**
 * Canal 事件对应的 ES 同步操作。
 */
public enum CanalEsOperation {

    /** 同步商品（回查 DB，记录不存在则从 ES 移除） */
    PRODUCT_SYNC,

    /** 从 ES 删除商品 */
    PRODUCT_DELETE,

    /** 同步分类（回查 DB，记录不存在则从 ES 移除） */
    CATEGORY_SYNC,

    /** 从 ES 删除分类 */
    CATEGORY_DELETE;
}
