package com.example.ht.shop.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 批量生成 Short Link 时<b>单条</b>的结果。
 *
 * <p>【2026-10-31 新增｜需求「修复小程序商品链接跳转聚合页；完善分享好友、朋友圈、微信收藏、
 * 复制链接能力」·批量分享路径】</p>
 *
 * <p>为什么批量接口不直接返回 {@code List<String>}：批量分享里"某一两个商品生成短链失败"
 * （商品已删除、微信接口偶发超时）是正常情况，此时不应该让整批失败——前端需要知道
 * <b>哪个商品失败了</b>才能跳过它继续分享其余商品，因此按商品维度返回结果对象。</p>
 *
 * <p>字段约定（前端口径）：</p>
 * <ul>
 *   <li>{@code link} 非空 = 该商品短链可用；</li>
 *   <li>{@code link} 为空 = 该条生成失败，前端按"文案不带链接"降级，不阻断分享；</li>
 *   <li>{@code error} 仅用于日志与排查，前端不展示给用户（用户看到的是统一的跳过提示）。</li>
 * </ul>
 */
@Data
@Schema(name = "ShopShortLinkItemDTO", description = "批量生成 Short Link 的单条结果")
public class ShopShortLinkItemDTO {

    @Schema(description = "商品ID", example = "6231436")
    private Long productId;

    @Schema(description = "该商品的 Short Link；为空表示这条生成失败", example = "#小程序://微微云相册/商品详情/abcdefg")
    private String link;

    /**
     * 失败原因（成功时为 null）。
     *
     * <p>故意不直接抛给前端展示：微信返回的 errmsg 是英文技术信息，
     * 按项目既有口径（utils/errorMessages.js）不把技术错误直接给用户看。</p>
     */
    @Schema(description = "失败原因；成功为 null", example = "商品不存在")
    private String error;
}
