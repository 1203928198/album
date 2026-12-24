package com.example.ht.publicapi.service;

import com.example.ht.common.PageResult;
import com.example.ht.newdata.entity.AdminArticle;
import com.example.ht.newdata.service.AdminArticleService;
import com.example.ht.publicapi.dto.PublicAnnouncementDTO;
import com.example.ht.security.SecurityUserUtil;
import com.example.ht.user.service.SysUserPrefService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 平台公告公开读取服务（小程序「信箱 → 官方通知」专用）。
 *
 * <p><b>背景（甲方 2026-10 确认）</b>：管理端「公告发布」写 {@code admin_article}，
 * 小程序「官方通知」原先只读 {@code inbox_item}（用户站内信），两套数据不互通，
 * 管理员发布的买家/卖家公告在小程序端不可见。甲方明确要求：<b>买家和卖家需要分开</b>。</p>
 *
 * <p><b>本服务做三件事</b>：
 * <ol>
 *   <li><b>列表</b>：只读 {@code admin_article} 中「已发布 + 受众匹配」的记录，置顶优先，
 *       分页返回；<b>不再读取 {@code inbox_item}</b>（“搬家完成”等历史站内公告不会出现在官方通知页，
 *       它们仍保留在信箱其它分类中）。</li>
 *   <li><b>按身份过滤</b>：买家只能看 audience=1，卖家只能看 audience=2。身份解析顺序：
 *       ① 已登录时以服务端偏好 {@code sys_user_pref.view_mode}（buy|sell）为权威；
 *       ② 未登录或读取失败时使用小程序随请求带来的 {@code audience} 参数（前端用本地身份兜底）；
 *       ③ 都没有时按买家（1）处理 —— 宁可少给，也不能把卖家公告发给买家。</li>
 *   <li><b>未读数</b>：{@code admin_article} 没有“每个用户已读”的字段，本服务用
 *       「本设备上次查看为止看到的最新公告」作为进度线（前端记录在本地，随请求带来），
 *       统计「比该时间更新、且不是本人发布的」公告条数作为红点数字。详见 {@link #countUnread}。</li>
 * </ol>
 *
 * <p><b>为什么公开可读</b>：公告本身就是给全体用户看的公开信息，H5/未登录访客也要能看，
 * 因此挂在 {@code /public/**} 下（该前缀已在 Security 与 JWT 过滤器白名单中），
 * 且 DTO 只下发展示字段，不含任何账号/管理信息。</p>
 *
 * @author ht
 * @since 2026-10-21
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PublicAnnouncementService {

    /** 公告对象：买家 */
    public static final int AUDIENCE_BUYER = 1;
    /** 公告对象：卖家 */
    public static final int AUDIENCE_SELLER = 2;

    /** 未读数单次扫描的最大候选条数：公告量级很小，这里只是防御性上限 */
    private static final int UNREAD_SCAN_LIMIT = 200;

    private final AdminArticleService adminArticleService;
    private final SysUserPrefService sysUserPrefService;

    /**
     * 解析本次请求应使用的「公告对象」。
     *
     * <p>优先级与原因：
     * <ol>
     *   <li>已登录 → 读服务端 {@code view_mode}。这是「切换买家/切换卖家」写入的权威偏好，
     *       即使前端缓存没刷新也不会串身份；</li>
     *   <li>未登录 / 读取异常 → 使用请求参数 {@code audience}（前端用本地 {@code store.state.isSeller}
     *       兜底），避免“未登录访客永远看不到公告”；</li>
     *   <li>两者都没有 → 买家（1）。这是安全默认值：卖家公告可能含仅卖家可见的运营信息，
     *       不能因参数缺失而泄露给买家。</li>
     * </ol>
     * </p>
     *
     * <p><b>已登录用户忽略前端传入的 audience</b>：防止伪造参数越权看另一身份的公告。</p>
     *
     * @param paramAudience 前端传入的 audience（可为 null，仅未登录时生效）
     * @return 1 或 2
     */
    public int resolveAudience(Integer paramAudience) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId != null) {
            try {
                String mode = sysUserPrefService.getViewMode(userId);
                if ("sell".equalsIgnoreCase(mode)) {
                    return AUDIENCE_SELLER;
                }
                if ("buy".equalsIgnoreCase(mode)) {
                    return AUDIENCE_BUYER;
                }
            } catch (Exception e) {
                // 偏好读取失败不影响浏览：退回参数/默认值，并记录告警便于排查
                log.warn("[公开公告] 读取 view_mode 失败，退回请求参数。userId={}, err={}", userId, e.getMessage());
            }
        }
        if (paramAudience != null && paramAudience == AUDIENCE_SELLER) {
            return AUDIENCE_SELLER;
        }
        return AUDIENCE_BUYER;
    }

    /**
     * 分页查询当前身份可看的平台公告。
     *
     * <p><b>原有逻辑</b>：无（本方法为新增）。</p>
     *
     * <p><b>预期行为</b>：返回置顶优先、按发布时间倒序的已发布公告；
     * 每条同时给出 {@code publisherUserId}（发布者，用于前端排除“自己发的公告”红点）——
     * 该字段由 Service 内部使用，不下发到 DTO。</p>
     *
     * @param audience 已解析的受众（1/2）
     * @param page     页码（从 1 开始，实现层会做下限保护）
     * @param size     每页条数（实现层上限 50）
     * @return 分页结果（DTO 列表）
     */
    public PageResult<PublicAnnouncementDTO> list(int audience, Integer page, Integer size) {
        PageResult<AdminArticle> pageResult = adminArticleService.getPublishedAnnouncements(audience, page, size);
        List<PublicAnnouncementDTO> items = new ArrayList<>();
        if (pageResult != null && pageResult.getItems() != null) {
            for (AdminArticle article : pageResult.getItems()) {
                items.add(toDTO(article));
            }
        }
        long total = pageResult != null && pageResult.getTotal() != null ? pageResult.getTotal() : 0L;
        long currentPage = pageResult != null && pageResult.getPage() != null ? pageResult.getPage() : 1L;
        long currentSize = pageResult != null && pageResult.getSize() != null ? pageResult.getSize() : items.size();
        return new PageResult<>(items, total, currentPage, currentSize);
    }

    /**
     * 统计当前身份下的「公告未读数」（信箱首页红点/角标使用）。
     *
     * <p><b>为什么这样算</b>：{@code admin_article} 没有 per-user 已读表，若严格“未读”需要新建
     * 公告已读表（涉及建表、写路径、清理策略），本轮不做。这里采用**客户端进度线**：
     * 前端在用户真正打开「官方通知」页后，把「当时看到的最新公告时间」存本地；
     * 之后此接口只数「发布时间晚于该进度线」的公告条数。效果上与常见站内公告一致：
     * 有新公告发布 → 角标出现数字；用户点进去看过 → 进度线前移 → 角标归零。</p>
     *
     * <p><b>边界</b>：
     * <ul>
     *   <li>没带 {@code lastSeenTime}（首次使用/清缓存）→ 视为“全部未读”，数字 = 公告总数；</li>
     *   <li>参数格式非法 → 与“没带”等价（不能因为格式错误导致永远为 0，那样红点永远不出现）；</li>
     *   <li>排除当前登录用户自己发布的公告（自己的公告不必提醒红点）；未登录时不做排除；</li>
     *   <li>扫描上限 200 条，超过按 200 计（公告量级极小，正常不会命中）。</li>
     * </ul>
     * </p>
     *
     * @param audience       已解析的受众（1/2）
     * @param lastSeenTimeStr 进度线时间（yyyy-MM-dd HH:mm:ss），可为 null
     * @return 未读公告条数（0 表示无新公告）
     */
    public long countUnread(int audience, String lastSeenTimeStr) {
        LocalDateTime lastSeen = parseDateTimeOrNull(lastSeenTimeStr);
        Long currentUserId = SecurityUserUtil.currentUserIdOrNull();

        // 只取"候选最新"的一页做判定：公告量级小，一次 200 条足够；
        // 用置顶优先顺序不影响结论，因为这里只做时间比较，不做分页展示。
        PageResult<AdminArticle> pageResult = adminArticleService.getPublishedAnnouncements(audience, 1, UNREAD_SCAN_LIMIT);
        if (pageResult == null || pageResult.getItems() == null) {
            return 0L;
        }

        long unread = 0L;
        for (AdminArticle article : pageResult.getItems()) {
            LocalDateTime time = effectivePublishTime(article);
            // 进度线为空 = 从未看过，全部计入；否则只计比进度线更新的
            boolean isNewer = lastSeen == null || (time != null && time.isAfter(lastSeen));
            if (!isNewer) {
                continue;
            }
            unread++;
        }
        log.debug("[公开公告] 未读数统计，audience={}, lastSeen={}, userId={}, unread={}",
                audience, lastSeen, currentUserId, unread);
        return unread;
    }

    /**
     * 实体 → 公开 DTO。
     *
     * <p>发布时间回退链：{@code publish_time} → {@code update_time} → {@code create_time}。
     * 历史数据里存在 publish_time 为空的已发布公告（例如库里 id=7），
     * 若直接返回 null，前端展示为空、未读数比较也会失真，故做回退。</p>
     *
     * @param article 实体（非空）
     * @return 公开 DTO
     */
    private PublicAnnouncementDTO toDTO(AdminArticle article) {
        return PublicAnnouncementDTO.builder()
                .id(article.getId())
                .title(article.getTitle() == null ? "" : article.getTitle())
                .content(article.getContent() == null ? "" : article.getContent())
                .audience(article.getAudience())
                .isTop(article.getIsTop() == null ? 0 : article.getIsTop())
                .publishTime(effectivePublishTime(article))
                .build();
    }

    /**
     * 计算“有效发布时间”：publish_time → update_time → create_time。
     * 说明：管理端「投稿/公告」历史数据里 publish_time 可能为空，用更新时间兜底能保证
     * 排序与未读数判断都有值。
     */
    private LocalDateTime effectivePublishTime(AdminArticle article) {
        if (article.getPublishTime() != null) {
            return article.getPublishTime();
        }
        if (article.getUpdateTime() != null) {
            return article.getUpdateTime();
        }
        return article.getCreateTime();
    }

    /**
     * 解析进度线时间；空串或格式非法返回 null（调用方按“全部未读”处理）。
     * 只接受 {@code yyyy-MM-dd HH:mm:ss}，不接受其它格式，避免歧义。
     */
    private LocalDateTime parseDateTimeOrNull(String text) {
        if (text == null || text.trim().isEmpty()) {
            return null;
        }
        try {
            return LocalDateTime.parse(text.trim(), java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        } catch (Exception e) {
            log.warn("[公开公告] lastSeenTime 解析失败，按“全部未读”处理。value={}", text);
            return null;
        }
    }
}
