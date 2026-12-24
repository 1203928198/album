package com.example.ht.newdata.dto;

import lombok.Builder;
import lombok.Data;

/**
 * 平台总站（聚合平台）站点信息 VO。
 *
 * <p>数据来源：管理端「系统设置 → 官网配置」写入的 {@code system_config}（group_data = 3）
 * 四个键：{@code website_name} / {@code website_favicon} / {@code website_keyword} /
 * {@code website_describe}。</p>
 *
 * <p>消费方：平台总站 = my-shop（H5），经公开接口 {@code GET /public/site-meta} 匿名读取，
 * 用于注入浏览器标题、图标、keywords、description。**外链店铺不读这份配置** —— 店铺页继续用
 * 各自店铺的链接标题/图标/关键词/描述，保证"总站与店铺互不干扰"。</p>
 *
 * <p>字段为空串表示"管理端没配"，前端据此跳过对应项的注入，不要用默认值覆盖已有内容。</p>
 */
@Data
@Builder
public class SiteMetaConfigVO {

    /** 网站名称（浏览器标题） */
    private String siteName;

    /** 浏览器图标（favicon 图片地址） */
    private String favicon;

    /** SEO 关键词（多个用英文逗号分隔） */
    private String keywords;

    /** SEO 描述 */
    private String description;
}
