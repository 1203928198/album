package com.example.ht.publicapi.controller;

import com.example.ht.common.PageResult;
import com.example.ht.common.Result;
import com.example.ht.publicapi.dto.PublicAnnouncementDTO;
import com.example.ht.publicapi.service.PublicAnnouncementService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 平台公告公开读取接口（小程序「信箱 → 官方通知」）。
 *
 * <p><b>背景（甲方 2026-10 确认）</b>：管理端「公告发布」写 {@code admin_article}，
 * 小程序「官方通知」之前只读 {@code inbox_item}（用户站内信），两套数据不互通，
 * 管理员发布的买家/卖家公告在小程序端看不到。甲方要求：<b>买家看买家、卖家看卖家，按身份过滤</b>。</p>
 *
 * <p><b>为什么放在 {@code /public/**}</b>：
 * <ul>
 *   <li>公告是给所有用户看的公开信息，未登录访客（H5/小程序“先浏览后登录”）也要能看；</li>
 *   <li>{@code /admin/article/**} 需要管理员 token，C 端拿不到；</li>
 *   <li>{@code /public/**} 已在 {@code SimpleSecurityConfig}、{@code JwtAuthenticationFilter}
 *       与 C 端 {@code utils/http.js} 三处白名单中，匿名请求不会被登录拦截带走。</li>
 * </ul>
 * </p>
 *
 * <p><b>安全边界</b>：只下发公告展示字段（id/标题/内容/对象/置顶/发布时间），
 * 身份以服务端 {@code view_mode} 为准，已登录用户传入的 audience 会被忽略（防越权）。</p>
 *
 * <p><b>与旧接口的关系</b>：{@code /inbox/list?itemType=4} 保持不动（仍读 inbox_item，
 * 兼容尚未升级的旧版本小程序）；新页面只调本接口。</p>
 *
 * @author ht
 * @since 2026-10-21
 */
@Slf4j
@Tag(name = "PublicAnnouncement", description = "平台公告公开读取接口（小程序官方通知）")
@RestController
@RequestMapping("/public/announcements")
@RequiredArgsConstructor
public class PublicAnnouncementController {

    private final PublicAnnouncementService publicAnnouncementService;

    /**
     * 分页获取当前身份可看的平台公告。
     *
     * <p><b>原有逻辑</b>：无（新增接口）。</p>
     *
     * <p><b>预期行为</b>：只返回已发布（status=0）且 audience 与身份匹配的公告，
     * 置顶优先、按发布时间倒序；草稿不可见，另一身份的公告不可见。</p>
     *
     * @param audience 公告对象（1=买家，2=卖家）。已登录时仅作未登录兜底，不参与越权判断
     * @param page     页码，从 1 开始（默认 1）
     * @param size     每页条数（默认 10，最大 50）
     * @return 分页结果；异常时返回 500 与空提示，不影响小程序其它功能
     */
    @GetMapping
    @Operation(summary = "获取平台公告列表",
            description = "读取管理端「公告发布」的已发布公告，按身份（买家/卖家）过滤；无需登录")
    public Result<PageResult<PublicAnnouncementDTO>> list(
            @Parameter(description = "公告对象：1=买家公告，2=卖家公告；已登录时以服务端身份为准")
            @RequestParam(value = "audience", required = false) Integer audience,
            @Parameter(description = "页码，从1开始") @RequestParam(value = "page", required = false, defaultValue = "1") Integer page,
            @Parameter(description = "每页条数，默认10，最大50") @RequestParam(value = "size", required = false, defaultValue = "10") Integer size) {
        try {
            int resolved = publicAnnouncementService.resolveAudience(audience);
            PageResult<PublicAnnouncementDTO> result = publicAnnouncementService.list(resolved, page, size);
            return Result.success(result);
        } catch (Exception e) {
            // 公告属于增强展示项：异常时小程序应显示空列表或回退旧接口，不能拖垮信箱页
            log.error("[公开公告] 查询公告列表失败，audience={}, page={}, size={}", audience, page, size, e);
            return Result.error(500, "获取公告失败");
        }
    }

    /**
     * 获取公告未读数（信箱首页「官方通知」红点/角标）。
     *
     * <p><b>原有逻辑</b>：信箱角标取 {@code /inbox/stats} 的 announcementUnreadCount，
     * 数据源是 {@code inbox_item}，与新的公告列表（admin_article）不是同一份数据，
     * 会出现“列表里没有新公告、红点却有数字”或相反的情况。</p>
     *
     * <p><b>改成什么</b>：前端在真正打开过「官方通知」页后，把当时看到的最新公告时间
     * （进度线）随请求带来；本接口只数「比进度线更新」的公告条数。
     * 进度线缺失或格式非法时按“全部未读”处理，保证红点能出现。</p>
     *
     * <p><b>副作用</b>：只读，不写库；不记录任何服务端已读状态（见 Service 类注释）。</p>
     *
     * @param audience     公告对象（1=买家，2=卖家），已登录时以服务端身份为准
     * @param lastSeenTime 进度线：本设备上次查看官方通知时看到的最新公告时间
     *                     （yyyy-MM-dd HH:mm:ss），可为空
     * @return {@code {count: 未读数, audience: 实际使用的受众}}，便于前端核对身份是否一致
     */
    @GetMapping("/unread-count")
    @Operation(summary = "获取平台公告未读数",
            description = "按身份统计比 lastSeenTime 更新的已发布公告条数；无需登录")
    public Result<Map<String, Object>> unreadCount(
            @Parameter(description = "公告对象：1=买家公告，2=卖家公告；已登录时以服务端身份为准")
            @RequestParam(value = "audience", required = false) Integer audience,
            @Parameter(description = "上次查看时间（进度线），格式 yyyy-MM-dd HH:mm:ss")
            @RequestParam(value = "lastSeenTime", required = false) String lastSeenTime) {
        try {
            int resolved = publicAnnouncementService.resolveAudience(audience);
            long count = publicAnnouncementService.countUnread(resolved, lastSeenTime);
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("count", count);
            data.put("audience", resolved);
            return Result.success(data);
        } catch (Exception e) {
            log.error("[公开公告] 统计未读数失败，audience={}, lastSeenTime={}", audience, lastSeenTime, e);
            return Result.error(500, "获取公告未读数失败");
        }
    }
}
