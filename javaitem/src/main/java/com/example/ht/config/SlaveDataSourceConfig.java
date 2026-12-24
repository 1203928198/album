package com.example.ht.config;

import com.zaxxer.hikari.HikariDataSource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.util.StringUtils;

import javax.sql.DataSource;

/**
 * 从库数据源配置（只读分析用，与主库完全独立）。
 *
 * <p>仅当 {@code spring.datasource-slave.enabled=true} 时注册：
 * <ul>
 *   <li>{@code slaveDataSource}：独立 HikariCP 连接池（默认最大 10，不占主库配额）；</li>
 *   <li>{@code slaveJdbcTemplate}：带语句超时的只读模板，供聚合小表重建与对账比较读取。</li>
 * </ul>
 * 依赖从库的服务用 {@code @Qualifier("slaveJdbcTemplate")} + {@code @Autowired(required=false)}
 * 注入，从库未启用时自动降级跳过，不影响主流程。</p>
 */
@Slf4j
@Configuration
@ConditionalOnProperty(prefix = "spring.datasource-slave", name = "enabled", havingValue = "true")
public class SlaveDataSourceConfig {

    /** 从库数据源 Bean 名（跨模块按名注入）。 */
    public static final String SLAVE_DATA_SOURCE = "slaveDataSource";

    /** 从库 JdbcTemplate Bean 名（跨模块按名注入）。 */
    public static final String SLAVE_JDBC_TEMPLATE = "slaveJdbcTemplate";

    @Bean(SLAVE_DATA_SOURCE)
    public DataSource slaveDataSource(SlaveDataSourceProperties properties) {
        if (!StringUtils.hasText(properties.getUrl())) {
            throw new IllegalStateException(
                    "spring.datasource-slave.enabled=true 但未配置 spring.datasource-slave.url，请先配置从库地址");
        }
        HikariDataSource ds = new HikariDataSource();
        ds.setPoolName("ht-slave-pool");
        ds.setDriverClassName(properties.getDriverClassName());
        ds.setJdbcUrl(properties.getUrl());
        ds.setUsername(properties.getUsername());
        ds.setPassword(properties.getPassword());
        ds.setMaximumPoolSize(properties.getMaximumPoolSize());
        ds.setMinimumIdle(properties.getMinimumIdle());
        ds.setConnectionTimeout(30000);
        ds.setIdleTimeout(600000);
        ds.setMaxLifetime(1800000);
        log.info("从库数据源初始化完成: {}", properties.getUrl());
        return ds;
    }

    @Bean(SLAVE_JDBC_TEMPLATE)
    public JdbcTemplate slaveJdbcTemplate(DataSource slaveDataSource,
                                          SlaveDataSourceProperties properties) {
        JdbcTemplate jdbcTemplate = new JdbcTemplate(slaveDataSource);
        jdbcTemplate.setQueryTimeout(properties.getQueryTimeoutSeconds());
        return jdbcTemplate;
    }
}
