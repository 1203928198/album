package com.example.ht.security;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import javax.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
@RequiredArgsConstructor
public class AdminOnlineSessionService implements ApplicationRunner {
    private static final long TOUCH_INTERVAL_MS = 30_000L;
    private static final long ONLINE_WINDOW_MINUTES = 5L;

    private final JdbcTemplate jdbcTemplate;
    private final Set<String> revokedHashes = ConcurrentHashMap.newKeySet();
    private final Map<String, Long> lastPersistedAt = new ConcurrentHashMap<>();

    @Override
    public void run(ApplicationArguments args) {
        jdbcTemplate.execute("CREATE TABLE IF NOT EXISTS admin_online_session ("
                + "id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,"
                + "token_hash CHAR(64) NOT NULL UNIQUE,"
                + "admin_id INT NOT NULL,"
                + "ip_address VARCHAR(64) NOT NULL DEFAULT '',"
                + "user_agent VARCHAR(500) NOT NULL DEFAULT '',"
                + "login_time DATETIME NOT NULL,"
                + "last_seen_time DATETIME NOT NULL,"
                + "expire_time DATETIME NOT NULL,"
                + "revoked TINYINT NOT NULL DEFAULT 0,"
                + "revoked_time DATETIME NULL,"
                + "INDEX idx_admin_online (admin_id, revoked, last_seen_time),"
                + "INDEX idx_online_expire (expire_time)"
                + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='管理端在线登录会话'");
        revokedHashes.addAll(jdbcTemplate.queryForList(
                "SELECT token_hash FROM admin_online_session WHERE revoked = 1 AND expire_time > NOW()",
                String.class));
        // 清理历史会话。
        // 历史实现只按 expire_time 清理，而管理端 token 有效期是 100 年 —— 这条规则等于永远不触发，
        // 于是同一个账号累积了几十条"未吊销"的僵尸会话（开发库 q63571037 就有 38 条）。
        // 现在改为：未吊销的会话只要 7 天没活动就删；已吊销的仍按 expire_time 清（不能按活动时间删，
        // 吊销行是"踢下线"的持久黑名单，删早了重启后旧 token 会复活）。
        int idleRemoved = jdbcTemplate.update(
                "DELETE FROM admin_online_session WHERE revoked = 0 "
                        + "AND (expire_time < DATE_SUB(NOW(), INTERVAL 7 DAY) "
                        + "     OR last_seen_time < DATE_SUB(NOW(), INTERVAL 7 DAY))");
        int expiredRevokedRemoved = jdbcTemplate.update(
                "DELETE FROM admin_online_session WHERE revoked = 1 AND expire_time < DATE_SUB(NOW(), INTERVAL 7 DAY)");
        // 账号已被删除、会话还留着的（列表里会显示成"（账号已删除）"），一并清掉
        int orphanRemoved = jdbcTemplate.update(
                "DELETE FROM admin_online_session WHERE admin_id NOT IN (SELECT id FROM admin_user)");
        if (idleRemoved > 0 || expiredRevokedRemoved > 0 || orphanRemoved > 0) {
            log.info("在线会话清理完成: 7天未活动 {} 条，已吊销且过期 {} 条，孤儿会话 {} 条",
                    idleRemoved, expiredRevokedRemoved, orphanRemoved);
        }
    }

    public boolean isRevoked(String token) {
        return revokedHashes.contains(hash(token));
    }

    public void registerOrTouch(String token, Long adminId, HttpServletRequest request,
                                Instant issuedAt, Instant expireAt) {
        String hash = hash(token);
        if (revokedHashes.contains(hash)) return;
        long now = System.currentTimeMillis();
        Long previous = lastPersistedAt.putIfAbsent(hash, now);
        if (previous != null && now - previous < TOUCH_INTERVAL_MS) return;
        lastPersistedAt.put(hash, now);

        Timestamp login = Timestamp.from(issuedAt == null ? Instant.now() : issuedAt);
        Timestamp expire = Timestamp.from(expireAt == null ? Instant.now().plusSeconds(86400) : expireAt);
        jdbcTemplate.update("INSERT INTO admin_online_session "
                        + "(token_hash, admin_id, ip_address, user_agent, login_time, last_seen_time, expire_time, revoked) "
                        + "VALUES (?, ?, ?, ?, ?, NOW(), ?, 0) "
                        + "ON DUPLICATE KEY UPDATE ip_address=VALUES(ip_address), user_agent=VALUES(user_agent), "
                        + "last_seen_time=NOW(), expire_time=VALUES(expire_time)",
                hash, adminId, resolveIp(request), limit(request.getHeader("User-Agent"), 500), login, expire);
    }

    /**
     * 在线人员列表——**按管理员账号聚合**（一人一行）。
     *
     * <p>改造前返回的是"一行一个会话"，同一账号在两台设备/两次登录就会显示两条同名记录，
     * 看起来像"重复数据"。现在聚合成一个人一行，并带上会话数、最近 IP、最近活动时间，
     * 明细放在 {@code sessions} 数组里供前端展开逐条踢人。</p>
     *
     * <p>在线口径不变：未吊销、未过期、最近 5 分钟内有活动（心跳每 60 秒刷新一次）。</p>
     */
    public List<Map<String, Object>> listOnlineSessions() {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList("SELECT s.id, s.admin_id AS adminId, "
                + "a.user_name AS userName, a.real_name AS realName, s.ip_address AS ipAddress, "
                + "s.user_agent AS userAgent, s.login_time AS loginTime, s.last_seen_time AS lastSeenTime, "
                + "s.expire_time AS expireTime "
                + "FROM admin_online_session s LEFT JOIN admin_user a ON a.id=s.admin_id "
                + "WHERE s.revoked=0 AND s.expire_time>NOW() "
                + "AND s.last_seen_time>=DATE_SUB(NOW(), INTERVAL " + ONLINE_WINDOW_MINUTES + " MINUTE) "
                + "ORDER BY s.last_seen_time DESC");

        // 按 adminId 聚合（LinkedHashMap 保序：分组顺序仍按"最近活动时间倒序"）
        Map<Object, Map<String, Object>> grouped = new java.util.LinkedHashMap<>();
        for (Map<String, Object> row : rows) {
            Object adminId = row.get("adminId");
            Map<String, Object> group = grouped.get(adminId);
            if (group == null) {
                group = new java.util.LinkedHashMap<>();
                group.put("adminId", adminId);
                group.put("userName", row.get("userName"));
                group.put("realName", row.get("realName"));
                // 第一行就是最近活跃的那条（SQL 已按 last_seen_time DESC），直接拿来当"最近 IP/设备"
                group.put("ipAddress", row.get("ipAddress"));
                group.put("userAgent", row.get("userAgent"));
                group.put("loginTime", row.get("loginTime"));
                group.put("lastSeenTime", row.get("lastSeenTime"));
                group.put("expireTime", row.get("expireTime"));
                group.put("sessionCount", 0);
                group.put("sessions", new java.util.ArrayList<Map<String, Object>>());
                grouped.put(adminId, group);
            }
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> sessions = (List<Map<String, Object>>) group.get("sessions");
            Map<String, Object> detail = new java.util.LinkedHashMap<>();
            detail.put("id", row.get("id"));
            detail.put("ipAddress", row.get("ipAddress"));
            detail.put("userAgent", row.get("userAgent"));
            detail.put("loginTime", row.get("loginTime"));
            detail.put("lastSeenTime", row.get("lastSeenTime"));
            sessions.add(detail);
            group.put("sessionCount", sessions.size());
        }
        return new java.util.ArrayList<>(grouped.values());
    }

    /**
     * 踢掉某个账号的全部在线会话（聚合视图里的"全部踢下线"）。
     *
     * <p>与改密后强制下线是同一个动作，直接复用 {@link #revokeAllForAdmin(Integer, String)}，
     * 避免两套"批量吊销"实现各自漏掉一处 revokedHashes。</p>
     */
    public int kickAllSessionsForAdmin(Integer adminId, String exceptToken) {
        return revokeAllForAdmin(adminId, exceptToken);
    }

    /**
     * 把**当前所有在线会话**一起踢下线（列表页顶部的"全部踢下线"）。
     *
     * <p>只踢"在线"的那些（与列表同口径：未吊销、未过期、5 分钟内有活动），
     * 不去动几十天前就没人用的历史会话——那些由启动清理负责删。
     * 操作者自己的当前会话始终保留，否则点完按钮自己也被踢回登录页。</p>
     *
     * @param exceptToken 当前操作者的 token
     * @return 实际吊销的会话数
     */
    public int kickAllOnlineSessions(String exceptToken) {
        String exceptHash = hash(exceptToken);
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT id, token_hash FROM admin_online_session "
                        + "WHERE revoked=0 AND expire_time>NOW() "
                        + "AND last_seen_time>=DATE_SUB(NOW(), INTERVAL " + ONLINE_WINDOW_MINUTES + " MINUTE)");
        int revoked = 0;
        for (Map<String, Object> row : rows) {
            String tokenHash = String.valueOf(row.get("token_hash"));
            if (!exceptHash.isEmpty() && exceptHash.equals(tokenHash)) continue;
            Number id = (Number) row.get("id");
            int updated = jdbcTemplate.update(
                    "UPDATE admin_online_session SET revoked=1, revoked_time=NOW() WHERE id=? AND revoked=0",
                    id.longValue());
            if (updated > 0) {
                revokedHashes.add(tokenHash);
                revoked += updated;
            }
        }
        return revoked;
    }

    public boolean kick(Long sessionId, Long operatorId, String currentToken) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT token_hash, admin_id FROM admin_online_session WHERE id=? AND revoked=0", sessionId);
        if (rows.isEmpty()) return false;
        Number targetAdminId = (Number) rows.get(0).get("admin_id");
        String currentHash = hash(currentToken);
        String targetHash = String.valueOf(rows.get(0).get("token_hash"));
        // 同一账号的其它设备可下线，仅保护当前请求使用的会话；缺少令牌时保守保护本人。
        if ((!currentHash.isEmpty() && currentHash.equals(targetHash))
                || (currentHash.isEmpty() && targetAdminId != null && targetAdminId.longValue() == operatorId.longValue())) {
            throw new com.example.ht.exception.BusinessException(400, "不能强制当前登录会话下线");
        }
        String hash = String.valueOf(rows.get(0).get("token_hash"));
        int updated = jdbcTemplate.update(
                "UPDATE admin_online_session SET revoked=1, revoked_time=NOW() WHERE id=? AND revoked=0", sessionId);
        if (updated > 0) revokedHashes.add(hash);
        return updated > 0;
    }

    /**
     * 吊销某个管理员的全部在线会话（改密后调用）。
     *
     * <p>为什么按 admin 维度而不是按 session：重置密码后"旧密码签发的 token"整体都不该再有效，
     * 逐个 session 踢容易漏掉刚好没刷新过 last_seen 的那条。</p>
     *
     * @param adminId    目标管理员ID
     * @param exceptToken 需要保留的 token（本人重置时传自己的 token，避免刚改完密码就把自己踢下线）
     * @return 被吊销的会话数
     */
    public int revokeAllForAdmin(Integer adminId, String exceptToken) {
        if (adminId == null) return 0;
        String exceptHash = hash(exceptToken);
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT id, token_hash FROM admin_online_session WHERE admin_id=? AND revoked=0", adminId);
        int revoked = 0;
        for (Map<String, Object> row : rows) {
            String tokenHash = String.valueOf(row.get("token_hash"));
            if (!exceptHash.isEmpty() && exceptHash.equals(tokenHash)) continue;
            Number id = (Number) row.get("id");
            int updated = jdbcTemplate.update(
                    "UPDATE admin_online_session SET revoked=1, revoked_time=NOW() WHERE id=? AND revoked=0",
                    id.longValue());
            if (updated > 0) {
                revokedHashes.add(tokenHash);
                revoked += updated;
            }
        }
        return revoked;
    }

    /**
     * 在线心跳：只刷新当前 token 对应的 last_seen_time。
     *
     * <p>为什么需要它：在线列表的口径是"最近 5 分钟内有活动"，而 last_seen 只在
     * 管理员发起业务请求时才会更新（且 30 秒节流一次）。管理员登录后只要不点任何菜单，
     * 会话本身没失效（管理端 token 有效期 100 年）、也没被踢，但 5 分钟后就会从列表消失
     * —— 用户看到的现象就是"我明明还登着，人没了"。</p>
     *
     * <p>因此管理端每 60 秒调一次本方法保活，让"页面开着但没操作"也算在线；
     * 关掉浏览器/标签后心跳停止，5 分钟后正常掉线。</p>
     *
     * @param token 当前请求的 Authorization token（不含 Bearer 前缀）
     * @return true=已刷新；false=该会话不存在或被吊销
     */
    public boolean heartbeat(String token) {
        if (token == null || token.trim().isEmpty()) {
            return false;
        }
        String hash = hash(token);
        // 被踢下线的 token 不再刷新，让它在 5 分钟窗口后自然消失
        if (revokedHashes.contains(hash)) {
            return false;
        }
        return jdbcTemplate.update(
                "UPDATE admin_online_session SET last_seen_time=NOW() WHERE token_hash=? AND revoked=0", hash) > 0;
    }

    private static String resolveIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.trim().isEmpty()) return limit(forwarded.split(",")[0].trim(), 64);
        String real = request.getHeader("X-Real-IP");
        return limit(real == null || real.trim().isEmpty() ? request.getRemoteAddr() : real.trim(), 64);
    }

    private static String limit(String value, int max) {
        if (value == null) return "";
        return value.length() <= max ? value : value.substring(0, max);
    }

    private static String hash(String token) {
        if (token == null) return "";
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            StringBuilder result = new StringBuilder(64);
            for (byte b : digest) result.append(String.format("%02x", b));
            return result.toString();
        } catch (Exception e) {
            throw new IllegalStateException("无法计算令牌摘要", e);
        }
    }
}
