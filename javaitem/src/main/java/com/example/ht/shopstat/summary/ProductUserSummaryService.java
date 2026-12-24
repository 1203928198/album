package com.example.ht.shopstat.summary;

import com.example.ht.config.SlaveDataSourceConfig;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 从库预聚合小表 {@code product_user_summary} 访问与维护（每日兜底全量对账的基准）。
 *
 * <p><b>表职责</b>：一店（一店主 userId）一行，保存从 sys_product（从库副本）GROUP BY
 * 预聚合出的真实计数，作为 shop_stat 的"地基真相"，用于每日全量对账对比。聚合只发生在
 * 从库（读副本），<b>绝不在主库扫描 sys_product 大表</b>。</p>
 *
 * <p><b>可用性</b>：从库未配置（{@code spring.datasource-slave.enabled=false}）时
 * {@code slaveJdbcTemplate} 为 null，本服务整体降级跳过，主流程不受影响。</p>
 *
 * <p><b>维护</b>：{@link #ensureTable()} 建表（用户唯一允许的新表）+ {@link #rebuildSummary()}
 * 全量聚合，由 {@code ProductUserSummaryTask} 每日低峰调度。产品增删改的实时变化不在此表
 * 上增量维护（它只做低频兜底基准，实时性由 shop_stat + Redis + 增量 MQ 保证）。</p>
 */
@Slf4j
@Service
public class ProductUserSummaryService {

    private static final String TABLE = "product_user_summary";

    private final JdbcTemplate slaveJdbcTemplate;

    public ProductUserSummaryService(
            @Autowired(required = false) @Qualifier(SlaveDataSourceConfig.SLAVE_JDBC_TEMPLATE)
                    JdbcTemplate slaveJdbcTemplate) {
        this.slaveJdbcTemplate = slaveJdbcTemplate;
    }

    /** 从库是否已配置可用。未配置时所有从库依赖操作都应跳过。 */
    public boolean isAvailable() {
        return slaveJdbcTemplate != null;
    }

    /**
     * 在从库创建聚合小表（仅此一张新表，用户唯一授权）。
     *
     * <p>建表为幂等操作（IF NOT EXISTS），由每日聚合任务在重建前执行；
     * 从库账号需对该表有写权限。</p>
     */
    public void ensureTable() {
        if (!isAvailable()) {
            return;
        }
        String ddl = "CREATE TABLE IF NOT EXISTS " + TABLE + " ("
                + "user_id BIGINT NOT NULL,"
                + "product_total BIGINT NOT NULL DEFAULT 0,"
                + "on_sale_total BIGINT NOT NULL DEFAULT 0,"
                + "dynamic_total BIGINT NOT NULL DEFAULT 0,"
                + "update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,"
                + "PRIMARY KEY (user_id)"
                + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4";
        slaveJdbcTemplate.execute(ddl);
        log.info("从库聚合小表已确保存在: {}", TABLE);
    }

    /**
     * 从库全量聚合重建聚合小表（sys_product GROUP BY create_user_id，整表覆盖）。
     *
     * <p>仅在从库执行（不占用主库资源）；GROUP BY 走 create_user_id 索引，数据量等同店铺数，
     * 结果远小于商品大表。ON DUPLICATE KEY UPDATE 保持幂等。</p>
     */
    public void rebuildSummary() {
        if (!isAvailable()) {
            return;
        }
        ensureTable();
        int updated = slaveJdbcTemplate.update(
                "INSERT INTO " + TABLE + " (user_id, product_total, on_sale_total, dynamic_total, update_time) "
                + "SELECT create_user_id, "
                + "SUM(CASE WHEN deleted = 0 THEN 1 ELSE 0 END), "
                + "SUM(CASE WHEN deleted = 0 AND status = 1 THEN 1 ELSE 0 END), "
                + "SUM(CASE WHEN deleted = 0 AND status = 1 "
                + "AND (create_time >= CURRENT_DATE OR update_time >= CURRENT_DATE) THEN 1 ELSE 0 END), "
                + "NOW() "
                + "FROM sys_product GROUP BY create_user_id "
                + "ON DUPLICATE KEY UPDATE "
                + "product_total = VALUES(product_total), "
                + "on_sale_total = VALUES(on_sale_total), "
                + "dynamic_total = VALUES(dynamic_total), "
                + "update_time = VALUES(update_time)");
        log.info("从库聚合小表全量重建完成，受影响行数={}", updated);
    }

    /**
     * 读取聚合小表全部行（每日全量对账用）。
     *
     * @return userId → 汇总行
     */
    public Map<Long, SummaryRow> queryAllAsMap() {
        if (!isAvailable()) {
            return java.util.Collections.emptyMap();
        }
        Map<Long, SummaryRow> map = new HashMap<>();
        slaveJdbcTemplate.query(
                "SELECT user_id, product_total, on_sale_total, dynamic_total, update_time FROM " + TABLE,
                rs -> {
                    SummaryRow row = new SummaryRow(
                            rs.getLong("user_id"),
                            rs.getLong("product_total"),
                            rs.getLong("on_sale_total"),
                            rs.getLong("dynamic_total"),
                            toLocalDateTime(rs.getTimestamp("update_time")));
                    map.put(row.getUserId(), row);
                });
        return map;
    }

    /**
     * 从从库 sys_product 按店主聚合单个店铺的真实计数（小时级对账 + 单店重建用）。
     *
     * <p>单店范围走 create_user_id 索引，查询极小；返回从库当前副本读数，不受聚合小表
     * 刷新周期影响，避免对账基准滞后。</p>
     *
     * @return 三个计数（未删商品数 / 上架数 / 今日动态数）；店铺无商品时全为 0
     */
    public Counts queryCountsByUserId(Long userId) {
        if (!isAvailable() || userId == null) {
            return null;
        }
        List<Counts> list = slaveJdbcTemplate.query(
                "SELECT "
                + "COALESCE(SUM(CASE WHEN deleted = 0 THEN 1 ELSE 0 END), 0), "
                + "COALESCE(SUM(CASE WHEN deleted = 0 AND status = 1 THEN 1 ELSE 0 END), 0), "
                + "COALESCE(SUM(CASE WHEN deleted = 0 AND status = 1 "
                + "AND (create_time >= CURRENT_DATE OR update_time >= CURRENT_DATE) THEN 1 ELSE 0 END), 0) "
                + "FROM sys_product WHERE create_user_id = ?",
                ps -> ps.setLong(1, userId),
                (rs, rowNum) -> new Counts(rs.getLong(1), rs.getLong(2), rs.getLong(3)));
        return list.isEmpty() ? new Counts(0L, 0L, 0L) : list.get(0);
    }

    /**
     * 从从库分页读取某店今日动态商品 id 列表（单店重建回填 shop_stat_dynamic_item 用）。
     *
     * <p>分页查询避免一次拉全量动态商品撑爆内存；配合 {@code insertTodayDynamicBatch} 分批回填主库。</p>
     *
     * @param userId 店主 userId
     * @param offset 偏移量
     * @param limit  每页大小
     */
    public List<Long> pageDynamicProductIds(Long userId, long offset, int limit) {
        if (!isAvailable() || userId == null || limit <= 0) {
            return new ArrayList<>();
        }
        return slaveJdbcTemplate.query(
                "SELECT id FROM sys_product "
                + "WHERE create_user_id = ? AND deleted = 0 AND status = 1 "
                + "AND (create_time >= CURRENT_DATE OR update_time >= CURRENT_DATE) "
                + "ORDER BY id LIMIT ? OFFSET ?",
                ps -> {
                    ps.setLong(1, userId);
                    ps.setLong(2, limit);
                    ps.setLong(3, offset);
                },
                (rs, rowNum) -> rs.getLong("id"));
    }

    private LocalDateTime toLocalDateTime(Timestamp ts) {
        return ts == null ? null : ts.toLocalDateTime();
    }

    /** 从库聚合小表单行（对账比较基准）。 */
    @Data
    @AllArgsConstructor
    public static class SummaryRow {
        private Long userId;
        private long productTotal;
        private long onSaleTotal;
        private long dynamicTotal;
        private LocalDateTime updateTime;
    }

    /** 单个店铺的真实计数（product_total / new_product_num / dynamic_num 对应列）。 */
    @Data
    @AllArgsConstructor
    public static class Counts {
        private long productTotal;
        private long onSaleTotal;
        private long dynamicTotal;
    }
}
