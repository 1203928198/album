package com.example.ht.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 从库（读副本/独立从实例）数据源配置。
 *
 * <p>绑定前缀 {@code spring.datasource-slave}。默认 {@code enabled=false}：未配置真实从库时
 * 不创建从库数据源，聚合小表/对账等从库依赖能力整体跳过，避免误把主库当从库扫描
 * sys_product 大表。生产环境指向真实从库后置为 true 即可生效。</p>
 *
 * <p>注意：聚合小表 product_user_summary 建在从库上，需要从库连接账号对该表有写权限
 * （如从库为 MySQL 只读副本需放开 read_only 或改在独立分析实例上执行聚合）。</p>
 */
@Data
@Component
@ConfigurationProperties(prefix = "spring.datasource-slave")
public class SlaveDataSourceProperties {

    /** 是否启用从库数据源（默认 false，未配置从库时整体跳过聚合/对账）。 */
    private boolean enabled = false;

    private String driverClassName = "com.mysql.cj.jdbc.Driver";

    /** 从库 JDBC URL，例如 jdbc:mysql://10.0.0.2:3306/ht_db?... */
    private String url;

    private String username;

    private String password;

    /** 连接池最大连接数（只读分析用途，无需很大）。 */
    private int maximumPoolSize = 10;

    /** 连接池最小空闲连接。 */
    private int minimumIdle = 2;

    /** 原生 JDBC 语句超时（秒），防从库大表聚合/扫描拖住连接。 */
    private int queryTimeoutSeconds = 30;
}
