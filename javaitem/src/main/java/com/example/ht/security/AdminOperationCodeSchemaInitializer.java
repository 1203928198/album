package com.example.ht.security;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * 兼容未启用 Flyway 的现有部署：启动时幂等创建管理员操作码字段，并为历史空值补默认操作码。
 */
@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
@RequiredArgsConstructor
public class AdminOperationCodeSchemaInitializer implements ApplicationRunner {

    private static final String DEFAULT_OPERATION_CODE_HASH =
            "$2a$10$RZ9cWLYmlblatY1cpmpvcuYl6CrOQTcgXgO3pmdPFhd2wEjFP/c2O";

    private final JdbcTemplate jdbcTemplate;

    @Override
    public void run(ApplicationArguments args) {
        Integer columnCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.COLUMNS "
                        + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'admin_user' "
                        + "AND COLUMN_NAME = 'operation_password'",
                Integer.class);
        if (columnCount == null || columnCount == 0) {
            jdbcTemplate.execute("ALTER TABLE admin_user "
                    + "ADD COLUMN operation_password VARCHAR(100) NOT NULL DEFAULT '' "
                    + "COMMENT '管理员操作码 BCrypt 哈希' AFTER password");
            log.info("已创建 admin_user.operation_password 字段");
        }

        int updated = jdbcTemplate.update(
                "UPDATE admin_user SET operation_password = ? "
                        + "WHERE operation_password IS NULL OR TRIM(operation_password) = ''",
                DEFAULT_OPERATION_CODE_HASH);
        log.info("管理员操作码初始化完成，补齐历史管理员数量：{}，默认操作码：111111", updated);
    }
}
