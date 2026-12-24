package com.example.ht.product.service;

import com.example.ht.entity.ShareLog;
import com.example.ht.mapper.ShareLogMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 分享埋点落库服务（补齐统计所需的数据源）。
 *
 * <p>背景：统计口径要求“分享人数 / 分享次数 / 朋友圈分享次数 / 微信分享次数”为真实值，
 * 但工程内 {@code share_log}（设计好的多目标分享记录表）此前没有任何写入方，导致统计恒为 0。
 * 本服务在分享动作发生时补写 {@code share_log}，使统计具备真实数据源：</p>
 * <ul>
 *   <li>原有 {@code product_share_record}（同一用户同一商品只保留最近一次分享时间）继续保留，
 *       用于商品“是否已分享”判断；</li>
 *   <li>{@code share_log} 为逐次追加记录，承载分享目标（WECHAT 微信好友 / MOMENTS 朋友圈），
 *       统计脚本对两表取并集去重，不会因双写而重复计数（见 SellerStatisticsMapper.xml /
 *       AdminStatisticsMapper.xml 的分享统计 SQL）；</li>
 *   <li>写入失败只记日志，绝不影响分享主流程。</li>
 * </ul>
 *
 * @author ht
 * @since 2026-09-12
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProductShareLogService {

    /** 分享类型：1=商品（share_log.share_type） */
    private static final int SHARE_TYPE_PRODUCT = 1;

    /** 默认分享目标：WECHAT=微信好友（小程序端分享默认即微信会话/群聊） */
    private static final String SHARE_TARGET_WECHAT = "WECHAT";

    /** 允许的分享目标（share_log.share_target） */
    private static final String[] ALLOWED_TARGETS = {"WECHAT", "MOMENTS", "QQ", "QZONE", "WEIBO"};

    private final ShareLogMapper shareLogMapper;

    /**
     * 记录一次商品分享（追加 share_log，供统计口径使用）
     *
     * @param userId     分享用户ID
     * @param productId  商品ID
     * @param shareTarget 分享目标：WECHAT/MOMENTS/QQ/QZONE/WEIBO，为空或非法时按 WECHAT 记录
     */
    public void recordProductShare(Long userId, Long productId, String shareTarget) {
        if (userId == null || productId == null) {
            return;
        }
        try {
            ShareLog logRow = new ShareLog();
            logRow.setUserId(userId);
            logRow.setShareType(SHARE_TYPE_PRODUCT);
            logRow.setShareTarget(normalizeTarget(shareTarget));
            logRow.setTargetId(productId);
            logRow.setIsSuccessful(1);
            logRow.setClickCount(0);
            logRow.setShareDate(LocalDate.now());
            logRow.setCreateTime(LocalDateTime.now());
            shareLogMapper.insert(logRow);
        } catch (Exception e) {
            // 埋点失败不影响分享主流程（统计数据会少这一条，由后续分享补齐）
            log.warn("[分享埋点] 写入 share_log 失败, userId={}, productId={}, err={}", userId, productId, e.getMessage());
        }
    }

    private String normalizeTarget(String shareTarget) {
        if (shareTarget == null || shareTarget.trim().isEmpty()) {
            return SHARE_TARGET_WECHAT;
        }
        String target = shareTarget.trim().toUpperCase();
        for (String allowed : ALLOWED_TARGETS) {
            if (allowed.equals(target)) {
                return target;
            }
        }
        return SHARE_TARGET_WECHAT;
    }
}
