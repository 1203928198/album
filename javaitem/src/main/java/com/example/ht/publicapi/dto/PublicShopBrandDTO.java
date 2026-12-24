package com.example.ht.publicapi.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 公开店铺品牌筛选条目（需求11.1-28「链接店铺增加风格2」）。
 *
 * <p>品牌栏数据由管理端在 system_config 表的 {@code shop_brand_list} 键里维护，
 * 与具体店铺无关，访客侧接口 {@code GET /public/shop/{shopLink}/brands} 原样下发本 DTO 列表。</p>
 *
 * <p>字段刻意只保留两个：</p>
 * <ul>
 *   <li>{@code name} —— 品牌名，同时作为商品列表 {@code brand} 参数的取值；</li>
 *   <li>{@code sort} —— 排序号，服务端已按它升序排好，前端直接按返回顺序渲染即可。</li>
 * </ul>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "PublicShopBrandDTO", description = "公开店铺品牌筛选条目")
public class PublicShopBrandDTO {

    @Schema(description = "品牌名（同时作为商品列表 brand 参数取值）")
    private String name;

    @Schema(description = "排序号，升序")
    private Integer sort;
}
