package com.example.ht.controller;

import com.example.ht.common.Result;
import com.example.ht.util.JwtUtil;
import com.example.ht.wximport.WxImportCommitRequest;
import com.example.ht.wximport.WxImportFileItem;
import com.example.ht.wximport.WxImportSession;
import com.example.ht.wximport.WxImportSessionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 微信聊天文件导入会话（App ↔ 小程序 一次性中转）接口。
 *
 * <p><b>解决什么问题</b>：需求「APP 补齐【从微信聊天选择】图片选项」——微信没有向第三方 App
 * 开放「读取聊天文件」的能力（{@code wx.chooseMessageFile} 只在小程序里有），
 * 因此 App 端走「借道自家小程序」：</p>
 * <ol>
 *   <li>App 调 {@code POST /wx/import-session} 建一个 10 分钟有效的一次性会话；</li>
 *   <li>App 用 {@code GET /wx/urlScheme?path=&query=session=<sid>} 生成 URL Scheme 唤起微信打开
 *       我们的小程序导入页（该接口与 token 管理为既有能力，见 {@link WxAuthorizeController}）；</li>
 *   <li>小程序导入页用 {@code wx.chooseMessageFile} 选聊天文件 → 上传服务器 →
 *       调 {@link #commit} 把文件地址写进会话；</li>
 *   <li>App 回到前台后调 {@link #peekSession} 轮询，拿到 committed 即 {@link #consume} 取回文件，
 *       再走既有搜图上传链路。</li>
 * </ol>
 *
 * <p><b>鉴权说明</b>：{@code /wx/**} 在 Spring Security 与 JWT 过滤器里都是放行路径
 * （{@code SimpleSecurityConfig} / {@code JwtAuthenticationFilter}），因为其中既有扫码登录回调
 * 这类匿名接口。所以 App 侧两个接口在这里<b>自行解析 Authorization</b> 校验登录态
 * （与 {@code BatchQueryController#getCurrentUserId} 同一写法）；小程序侧 {@code commit}
 * 刻意不要求登录——会话号本身 32 位随机且 10 分钟过期，App 取回时还会校验 userId。</p>
 *
 * @author ht
 * @since 2026-10-30
 */
@Slf4j
@RestController
@RequestMapping("/wx/import-session")
@RequiredArgsConstructor
public class WxImportSessionController {

    /** 小程序导入页路径（与 my-shop/pages.json 中注册的页面一致；App 侧不硬编码，由本接口下发） */
    private static final String MINI_PROGRAM_PAGE = "subpages/importFromChat/importFromChat";

    private final WxImportSessionService wxImportSessionService;
    private final JwtUtil jwtUtil;

    /**
     * 创建导入会话（App 调用，必须登录）。
     *
     * <p>返回值里带上小程序页面路径与查询串，App 端直接拿去调 {@code /wx/urlScheme}，
     * 避免两端各写一份路径常量导致改页面时漏改一端。</p>
     *
     * @return sessionId / expireSeconds / miniProgramPath / miniProgramQuery
     */
    @PostMapping
    public Result<Map<String, Object>> createSession(HttpServletRequest request) {
        Long userId = jwtUtil.getUserIdFromRequest(request);
        if (userId == null) {
            return Result.error(401, "请先登录");
        }
        try {
            WxImportSession session = wxImportSessionService.create(userId);
            Map<String, Object> data = new HashMap<>();
            data.put("sessionId", session.getSessionId());
            data.put("expireSeconds", WxImportSessionService.SESSION_TTL_SECONDS);
            data.put("miniProgramPath", MINI_PROGRAM_PAGE);
            data.put("miniProgramQuery", "session=" + session.getSessionId());
            return Result.success(data);
        } catch (Exception e) {
            log.error("[微信文件导入] 创建会话失败 userId={}", userId, e);
            return Result.error(500, "创建导入会话失败，请重试");
        }
    }

    /**
     * 查询会话状态（App 轮询用；不会消费会话）。
     *
     * @param sessionId 会话号
     * @return status=created 表示用户还没在小程序里提交；status=committed 时 files 为文件列表
     */
    @GetMapping("/{sessionId}")
    public Result<Map<String, Object>> peekSession(@PathVariable String sessionId,
                                                   HttpServletRequest request) {
        Long userId = jwtUtil.getUserIdFromRequest(request);
        if (userId == null) {
            return Result.error(401, "请先登录");
        }
        Optional<WxImportSession> session = wxImportSessionService.peek(sessionId, userId);
        if (!session.isPresent()) {
            return Result.error(404, "导入会话不存在或已过期");
        }
        Map<String, Object> data = new HashMap<>();
        data.put("status", session.get().getStatus());
        data.put("files", toFileViews(session.get().getFiles()));
        return Result.success(data);
    }

    /**
     * 取回并消费会话（App 调用）。只有小程序已提交（committed）时才会返回文件并删除会话。
     *
     * @return files：可直接下载的服务器文件地址列表
     */
    @PostMapping("/{sessionId}/consume")
    public Result<Map<String, Object>> consumeSession(@PathVariable String sessionId,
                                                      HttpServletRequest request) {
        Long userId = jwtUtil.getUserIdFromRequest(request);
        if (userId == null) {
            return Result.error(401, "请先登录");
        }
        Optional<WxImportSession> session = wxImportSessionService.consume(sessionId, userId);
        if (!session.isPresent()) {
            return Result.error(404, "导入会话不存在、已过期或文件已被取走");
        }
        Map<String, Object> data = new HashMap<>();
        data.put("files", toFileViews(session.get().getFiles()));
        return Result.success(data);
    }

    /**
     * 小程序「确认导入」：把已上传的文件地址写入会话（小程序调用，不要求 App 登录态）。
     *
     * @param sessionId 会话号（由唤起小程序的 URL Scheme 带入）
     * @param body      文件列表（1~9 个 http/https 地址）
     * @return 提交结果；会话不存在/已过期/重复提交返回业务错误
     */
    @PostMapping("/{sessionId}/commit")
    public Result<Boolean> commit(@PathVariable String sessionId,
                                  @RequestBody(required = false) WxImportCommitRequest body) {
        List<WxImportFileItem> files = body == null ? null : body.getFiles();
        if (files == null || files.isEmpty()) {
            return Result.error(400, "没有可导入的文件");
        }
        boolean ok = wxImportSessionService.commit(sessionId, files);
        if (!ok) {
            // 三种情况：会话不存在/过期、已提交过、文件列表全不合法。统一给出可重试的话术
            return Result.error(410, "导入会话已失效，请回到 App 重新发起导入");
        }
        return Result.success(true);
    }

    /** 文件列表 → 前端视图（只暴露必要字段，避免把内部结构直接透出去） */
    private List<Map<String, Object>> toFileViews(List<WxImportFileItem> files) {
        List<Map<String, Object>> views = new ArrayList<>();
        if (files == null) return views;
        for (WxImportFileItem item : files) {
            if (item == null || item.getUrl() == null) continue;
            Map<String, Object> view = new HashMap<>();
            view.put("url", item.getUrl());
            view.put("name", item.getName());
            view.put("size", item.getSize());
            view.put("mediaType", item.getMediaType());
            views.add(view);
        }
        return views;
    }
}
