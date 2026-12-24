package com.example.ht.publicapi.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 公开平台公告条目（小程序「信箱 → 官方通知」页展示用）。
 *
 * <p><b>背景</b>：管理端「公告发布」页写的是 {@code admin_article}，而小程序「官方通知」
 * 之前只读 {@code inbox_item}（用户站内信），两套数据互不相通 —— 管理员发布的买家/卖家公告
 * 在小程序端根本看不到。甲方确认「买家看买家、卖家看卖家」后，新增公开接口
 * {@code GET /public/announcements} 直接读 {@code admin_article} 的已发布记录，本 DTO 即其响应体。</p>
 *
 * <p><b>为什么单独建 DTO 而不直接返回 AdminArticle 实体</b>：
 * <ol>
 *   <li>实体里没有敏感字段，但把实体直接暴露给公开接口一旦以后加字段（例如内部备注、
 *       管理员ID）就会无声泄漏，DTO 是白名单，只有显式声明的字段才会下发；</li>
 *   <li>公开接口的时间格式必须稳定（{@code yyyy-MM-dd HH:mm:ss}），不能依赖实体上的
 *       {@code @JsonFormat} 在以后被改动；</li>
 *   <li>小程序端只需要「标题/内容/身份/置顶/发布时间」五类信息，不需要 update_time 等运营字段。</li>
 * </ol>
 *
 * <p><b>字段口径</b>：
 * <ul>
 *   <li>{@code audience}：1=买家公告，2=卖家公告。接口只会返回调用方身份对应的那一种，
 *       但保留该字段便于前端展示/埋点核对；</li>
 *   <li>{@code isTop}：1=置顶，0=不置顶（与 {@code admin_article.is_top} 一致）；</li>
 *   <li>{@code publishTime}：管理端「发布时间」，未设置时回退为更新时间（见 Service 说明）。
 *       该字段同时用于「公告未读数」的增量判断，见 {@code PublicAnnouncementService}。</li>
 * </ul>
 *
 * @author ht
 * @since 2026-10-21
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "PublicAnnouncementDTO", description = "公开平台公告条目（小程序官方通知）")
public class PublicAnnouncementDTO {

    @Schema(description = "公告ID（admin_article.id）", example = "14")
    private Integer id;

    @Schema(description = "公告标题", example = "国庆发货安排")
    private String title;

    @Schema(description = "公告正文（纯文本，换行按原样保留）", example = "10 月 1 日起按下单顺序发货……")
    private String content;

    @Schema(description = "公告对象：1=买家公告，2=卖家公告", example = "2")
    private Integer audience;

    @Schema(description = "是否置顶：1=置顶，0=不置顶", example = "1")
    private Integer isTop;

    /**
     * 发布时间。统一格式化为字符串而不是 LocalDateTime，原因见类注释「时间格式必须稳定」。
     * 未配置发布时间的历史公告由 Service 回退为 update_time，保证不为 null（未读数增量判断依赖它）。
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "发布时间（yyyy-MM-dd HH:mm:ss；未设置时回退为更新时间）", example = "2026-10-17 15:57:03")
    private LocalDateTime publishTime;
}
