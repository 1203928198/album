package com.example.ht.wximport.impl;

import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.example.ht.wximport.WxImportFileItem;
import com.example.ht.wximport.WxImportSession;
import com.example.ht.wximport.WxImportSessionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * 微信聊天文件导入会话的 Redis 实现。
 *
 * <p><b>存储结构</b>：key = {@code wx:import:session:<sessionId>}，value = 会话 JSON，
 * TTL = {@link WxImportSessionService#SESSION_TTL_SECONDS}（10 分钟）。
 * 选用 Redis 而非新表的原因见 {@link WxImportSession} 类注释（短生命周期、一次性、过期即弃、多实例共享）。</p>
 *
 * <p><b>一次性消费</b>：App 取回时用 {@code GETDEL}（Spring Data Redis 2.6+ 的
 * {@code getAndDelete}）原子取出并删除，保证同一批文件不会被重复取走；
 * 过期由 Redis 自动回收，不需要额外清理任务。</p>
 *
 * <p><b>串号防护</b>：会话里记录了发起导入的 App userId，App 侧读/取都要校验一致；
 * 不一致一律按"不存在"处理（不泄漏会话是否存在）。</p>
 *
 * @author ht
 * @since 2026-10-30
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WxImportSessionServiceImpl implements WxImportSessionService {

    /** Redis key 前缀（沿用项目 wx: 前缀风格，见 UrlSchemeConfigServiceImpl 的 wx:urlscheme:config） */
    private static final String KEY_PREFIX = "wx:import:session:";

    private final StringRedisTemplate stringRedisTemplate;

    @Override
    public WxImportSession create(Long userId) {
        if (userId == null) {
            // 正常不会走到（控制器已校验登录态），兜底防御，避免创建出无主会话
            throw new IllegalArgumentException("创建导入会话缺少 userId");
        }
        WxImportSession session = new WxImportSession();
        // UUID v4 去掉横线 = 32 位十六进制，不可猜；同时作为唤起小程序时带的 session 参数
        session.setSessionId(IdUtil.simpleUUID());
        session.setUserId(userId);
        session.setStatus(WxImportSession.STATUS_CREATED);
        session.setFiles(new ArrayList<>());
        session.setCreatedAt(System.currentTimeMillis());
        stringRedisTemplate.opsForValue()
                .set(key(session.getSessionId()), JSONUtil.toJsonStr(session),
                        Duration.ofSeconds(SESSION_TTL_SECONDS));
        log.info("[微信文件导入] 创建会话 sessionId={} userId={} ttl={}s",
                session.getSessionId(), userId, SESSION_TTL_SECONDS);
        return session;
    }

    @Override
    public Optional<WxImportSession> peek(String sessionId, Long userId) {
        WxImportSession session = read(sessionId);
        if (session == null) return Optional.empty();
        if (userId == null || !Objects.equals(session.getUserId(), userId)) {
            // 会话不属于当前用户：按不存在处理，避免"猜 sessionId 就能看到别人选的文件"
            log.warn("[微信文件导入] 会话归属不匹配，已忽略 sessionId={} owner={} requestUser={}",
                    sessionId, session.getUserId(), userId);
            return Optional.empty();
        }
        return Optional.of(session);
    }

    @Override
    public boolean commit(String sessionId, List<WxImportFileItem> files) {
        if (StrUtil.isBlank(sessionId)) return false;
        List<WxImportFileItem> safeFiles = sanitizeFiles(files);
        if (safeFiles.isEmpty()) return false;

        WxImportSession session = read(sessionId);
        if (session == null) {
            log.warn("[微信文件导入] 提交时会话不存在或已过期 sessionId={}", sessionId);
            return false;
        }
        if (!WxImportSession.STATUS_CREATED.equals(session.getStatus())) {
            // 已提交过：拒绝重复提交（防止同一会话被反复塞入不同文件）
            log.warn("[微信文件导入] 重复提交被拒绝 sessionId={} status={}", sessionId, session.getStatus());
            return false;
        }
        session.setFiles(safeFiles);
        session.setStatus(WxImportSession.STATUS_COMMITTED);

        // 关键：沿用创建时算出的剩余有效期（不清零 TTL），避免小程序 "提交" 把会话又续一次 10 分钟
        long expireAt = (session.getCreatedAt() == null ? System.currentTimeMillis() : session.getCreatedAt())
                + SESSION_TTL_SECONDS * 1000L;
        long remainMs = Math.max(1000L, expireAt - System.currentTimeMillis());
        stringRedisTemplate.opsForValue()
                .set(key(sessionId), JSONUtil.toJsonStr(session), Duration.ofMillis(remainMs));
        log.info("[微信文件导入] 小程序已提交 sessionId={} files={} remainMs={}",
                sessionId, safeFiles.size(), remainMs);
        return true;
    }

    @Override
    public Optional<WxImportSession> consume(String sessionId, Long userId) {
        Optional<WxImportSession> peeked = peek(sessionId, userId);
        if (!peeked.isPresent()) return Optional.empty();
        if (!WxImportSession.STATUS_COMMITTED.equals(peeked.get().getStatus())) {
            // 还没提交：不消费，让 App 继续轮询
            return Optional.empty();
        }
        // 先校验归属再原子取删：GETDEL 保证两个并发请求里只有一个真正拿到文件
        String json = stringRedisTemplate.opsForValue().getAndDelete(key(sessionId));
        if (json == null) {
            // 抢输了 / 刚好过期：按不可用处理，调用方继续等或走失败提示
            log.info("[微信文件导入] 消费时已被取走或过期 sessionId={}", sessionId);
            return Optional.empty();
        }
        WxImportSession session = parse(json);
        if (session == null || !Objects.equals(session.getUserId(), userId)) return Optional.empty();
        log.info("[微信文件导入] App 已取回 sessionId={} files={}", sessionId, session.getFiles() == null
                ? 0 : session.getFiles().size());
        return Optional.of(session);
    }

    /**
     * 发号后的规范化：只接受 http/https 地址、最多 9 个、去掉空项。
     *
     * <p>小程序端本应已保证，这里是服务端侧的最后一道校验：
     * 防止第三方脚本直接调 commit 塞入 file:// 或超量数据。</p>
     */
    private List<WxImportFileItem> sanitizeFiles(List<WxImportFileItem> files) {
        List<WxImportFileItem> result = new ArrayList<>();
        if (files == null) return result;
        for (WxImportFileItem item : files) {
            if (item == null || StrUtil.isBlank(item.getUrl())) continue;
            String url = item.getUrl().trim();
            if (!(url.startsWith("http://") || url.startsWith("https://"))) continue;
            WxImportFileItem copy = new WxImportFileItem();
            copy.setUrl(url);
            copy.setName(StrUtil.maxLength(StrUtil.blankToDefault(item.getName(), ""), 120));
            copy.setSize(item.getSize());
            copy.setMediaType(StrUtil.blankToDefault(item.getMediaType(), "image"));
            result.add(copy);
            if (result.size() >= MAX_FILES_PER_SESSION) break;
        }
        return result;
    }

    /** 读 Redis 并反序列化；不存在/解析失败都返回 null（解析失败同时删掉脏数据） */
    private WxImportSession read(String sessionId) {
        if (StrUtil.isBlank(sessionId)) return null;
        String json = stringRedisTemplate.opsForValue().get(key(sessionId));
        if (json == null) return null;
        WxImportSession session = parse(json);
        if (session == null) {
            stringRedisTemplate.delete(key(sessionId));
        }
        return session;
    }

    private WxImportSession parse(String json) {
        try {
            return JSONUtil.toBean(json, WxImportSession.class);
        } catch (Exception e) {
            log.warn("[微信文件导入] 会话 JSON 解析失败，已丢弃: {}", e.getMessage());
            return null;
        }
    }

    private String key(String sessionId) {
        return KEY_PREFIX + sessionId;
    }
}
