# Testcontainers 集成测试方案（草案）

## 1. 目标
- 将支付/订单/钱包等需要真实数据源的集成测试迁移至 Testcontainers，避免本地驱动/内存库不匹配
- 在 CI（Linux）环境稳定运行，消除 Windows 文件锁与数据库差异带来的问题

## 2. 容器依赖
- MySQL 8.x：数据库初始化通过 Flyway/Liquibase 或现有 db/init.sql
- Redis（可选）：如测试依赖缓存
- RabbitMQ（可选）：如测试需回调异步

## 3. 组织方式
- 测试切片：使用 @DataJpaTest / @SpringBootTest + @Testcontainers
- 基类：AbstractIntegrationTest 持有静态 MySQLContainer，并在 @DynamicPropertySource 注入 spring.datasource.*

## 4. 基类示例（伪代码）
```java
@Testcontainers
@SpringBootTest
public abstract class AbstractIntegrationTest {
  static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.0")
      .withDatabaseName("ht_db")
      .withUsername("root").withPassword("123456");
  @Container
  static final MySQLContainer<?> DB = mysql;

  @DynamicPropertySource
  static void props(DynamicPropertyRegistry r) {
    r.add("spring.datasource.url", DB::getJdbcUrl);
    r.add("spring.datasource.username", DB::getUsername);
    r.add("spring.datasource.password", DB::getPassword);
    r.add("spring.datasource.driver-class-name", () -> "com.mysql.cj.jdbc.Driver");
  }
}
```

## 5. 执行命令
- 本地：mvn -DskipTests=false -Dgroups=it verify（分组执行）
- CI：分阶段执行，先单元测试再集成测试，容器使用 GitHub Actions 服务或自托管 Runner

## 6. 数据准备
- 通过 Flyway（若启用）或执行 src/main/resources/db/** 脚本
- 提供测试数据集（订单、支付单、退款单、商户进件）

## 7. 验收
- 支付回调/退款回调/幂等流水在容器数据库中真实落表，断言状态与数据
- 覆盖率≥80%，关键路径日志可见

## 8. 迁移计划
- 第一阶段：仅支付集成测试迁移（PaymentIntegrationTest）
- 第二阶段：钱包、订单、聊天等逐步迁移
- 第三阶段：CI 并行化与报告归档

