package com.example.ht.security;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import javax.servlet.http.HttpServletRequest;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AdminLoginHistoryService implements ApplicationRunner {
    private final JdbcTemplate jdbcTemplate;

    @Override
    public void run(ApplicationArguments args) {
        jdbcTemplate.execute("CREATE TABLE IF NOT EXISTS admin_login_history ("
                + "id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,"
                + "admin_id INT NOT NULL,"
                + "ip_address VARCHAR(64) NOT NULL DEFAULT '',"
                + "user_agent VARCHAR(500) NOT NULL DEFAULT '',"
                + "login_time DATETIME NOT NULL,"
                + "INDEX idx_admin_login_time (admin_id, login_time),"
                + "INDEX idx_login_time (login_time),"
                + "INDEX idx_login_ip (ip_address)"
                + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='管理端登录历史'");
    }

    public void record(Integer adminId, HttpServletRequest request) {
        if (adminId == null) return;
        jdbcTemplate.update("INSERT INTO admin_login_history "
                        + "(admin_id, ip_address, user_agent, login_time) VALUES (?, ?, ?, NOW())",
                adminId, resolveIp(request), limit(request.getHeader("User-Agent"), 500));
    }

    public Map<String, Object> page(String keyword, String ipAddress,
                                    LocalDateTime startTime, LocalDateTime endTime,
                                    int page, int pageSize) {
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(pageSize, 1), 100);
        StringBuilder where = new StringBuilder(" WHERE 1=1");
        List<Object> args = new ArrayList<>();
        if (keyword != null && !keyword.trim().isEmpty()) {
            where.append(" AND (a.user_name LIKE ? OR a.real_name LIKE ?)");
            String like = "%" + keyword.trim() + "%";
            args.add(like);
            args.add(like);
        }
        if (ipAddress != null && !ipAddress.trim().isEmpty()) {
            where.append(" AND h.ip_address LIKE ?");
            args.add("%" + ipAddress.trim() + "%");
        }
        if (startTime != null) {
            where.append(" AND h.login_time >= ?");
            args.add(Timestamp.valueOf(startTime));
        }
        if (endTime != null) {
            where.append(" AND h.login_time <= ?");
            args.add(Timestamp.valueOf(endTime));
        }

        String from = " FROM admin_login_history h LEFT JOIN admin_user a ON a.id=h.admin_id";
        Long total = jdbcTemplate.queryForObject("SELECT COUNT(*)" + from + where, Long.class, args.toArray());
        List<Object> pageArgs = new ArrayList<>(args);
        pageArgs.add(safeSize);
        pageArgs.add((safePage - 1) * safeSize);
        List<Map<String, Object>> records = jdbcTemplate.queryForList(
                "SELECT h.id, h.admin_id AS adminId, a.user_name AS userName, "
                        + "a.real_name AS realName, h.ip_address AS ipAddress, "
                        + "h.user_agent AS userAgent, h.login_time AS loginTime"
                        + from + where + " ORDER BY h.login_time DESC, h.id DESC LIMIT ? OFFSET ?",
                pageArgs.toArray());
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("records", records);
        result.put("total", total == null ? 0L : total);
        result.put("page", safePage);
        result.put("pageSize", safeSize);
        return result;
    }

    private static String resolveIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.trim().isEmpty()) {
            return limit(forwarded.split(",")[0].trim(), 64);
        }
        String real = request.getHeader("X-Real-IP");
        return limit(real == null || real.trim().isEmpty() ? request.getRemoteAddr() : real.trim(), 64);
    }

    private static String limit(String value, int max) {
        if (value == null) return "";
        return value.length() <= max ? value : value.substring(0, max);
    }
}
