package com.example.ht.newdata.dto;

import lombok.Builder;
import lombok.Data;

/**
 * 店铺商品列表（风格4 列表式）每页显示条数配置 VO。
 *
 * <p>两项配置分别控制：
 * <ul>
 *   <li>{@code pinnedPageSize}：置顶列表每页显示条数（横向滚动，向右到底续加载下一页）；</li>
 *   <li>{@code normalPageSize}：普通列表每页显示条数（竖向滚动，向下到底续加载下一页）。</li>
 * </ul>
 *
 * <p>值落在 system_config 表（config_key 全局唯一），由管理端配置，C 端经
 * {@code GET /config/shop-list-page-size} 读取。
 */
@Data
@Builder
public class ShopListPageSizeConfigVO {

    /** 置顶列表每页显示条数 */
    private Integer pinnedPageSize;

    /** 普通列表每页显示条数 */
    private Integer normalPageSize;
}
