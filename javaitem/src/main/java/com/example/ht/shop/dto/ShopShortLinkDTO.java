package com.example.ht.shop.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 生成 Short Link 的请求参数。
 *
 * <p>需求背景：「修复小程序商品链接跳转聚合页」。原先前端自己拼
 * `#小程序://小程序名称/标题/路径`，名称硬编码、且所有商品共用同一条链接，
 * 点开只落到固定聚合页。改为由后端调微信官方 genwxashortlink 生成后，
 * 前端只需把要分享的商品 ID 传上来。</p>
 *
 * <p>兼容性说明：字段全部可选。不传 productId 时后端生成店铺链接，
 * 与改动前 ShareModal「复制链接」的行为完全一致，老调用方无需改动。</p>
 *
 * <p>为什么用请求体而不是 @RequestParam：前端统一走 `uni.request` 的 data
 * 字段提交，默认 Content-Type 为 application/json，参数在请求体里，
 * 用 @RequestParam 会接收不到。</p>
 */
@Data
@Schema(name = "ShopShortLinkDTO", description = "生成店铺/商品 Short Link 的请求参数")
public class ShopShortLinkDTO {

    @Schema(description = "商品ID；不传则生成店铺链接", example = "6231436")
    private Long productId;

    /**
     * 批量生成用的商品 ID 列表（仅 {@code POST /shop/generate-short-links} 使用）。
     *
     * <p>【2026-10-31 新增｜需求「修复小程序商品链接跳转聚合页；完善分享好友、朋友圈、微信收藏、
     * 复制链接能力」·批量分享路径】</p>
     *
     * <p>为什么要加这个字段：批量分享页一次最多勾选 60 个商品，"复制链接"必须按<b>逐商品</b>短链
     * 输出（否则又回到"所有商品同一条链接、点开只进聚合页"的老问题）。若前端循环调用单条接口，
     * 每条都要走一次微信 {@code genwxashortlink}（无缓存时 200~800ms），60 条串行要几十秒，
     * 而且微信侧对短链接口有频率限制，容易整批失败。因此提供一个批量入口：
     * 前端一次提交全部商品 ID，由后端并发 + 缓存生成，逐条返回成功/失败。</p>
     *
     * <p>与 {@link #productId} 的关系：两者互不影响。单条接口继续只读 {@code productId}
     * （老调用方 ShareModal / ProductSharePanel / qrcodeShare 全部不用改）。</p>
     */
    @Schema(description = "批量生成时的商品ID列表（最多 60 个）；仅 /shop/generate-short-links 使用",
            example = "[6231436,6231437]")
    private List<Long> productIds;
}
