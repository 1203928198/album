package com.example.ht.shopstat.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

/**
 * 店铺统计增量消息（RabbitMQ 消息体）。
 *
 * <p>商品增删改/迁移等主路径在事务提交后（AFTER_COMMIT）投递本消息，消费端更新
 * shop_stat 小表、刷新 Redis，并尽力同步从库聚合小表。消费端以
 * {@code messageId} 幂等去重，避免 MQ 重投导致增量重复应用。</p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ShopStatIncrementMessage implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 幂等键：投递时生成 UUID，消费端 SETNX 去重，防止重投重复累加。 */
    private String messageId;

    /** 店主 userId。 */
    private Long userId;

    /** 是否批量（true 时用 productIds）。 */
    private boolean batch;

    /** 单个商品 id（batch=false 时使用）。 */
    private Long productId;

    /** 批量商品 id 列表（batch=true 时使用）。 */
    private List<Long> productIds;

    /** product_total 增减量（未删除商品数）。 */
    private long productDelta;

    /** new_product_num 增减量（上架商品数）。 */
    private long onSaleDelta;

    /** 今日动态：true=商品成为今日动态，false=不再今日动态。 */
    private boolean dynamicActive;
}
