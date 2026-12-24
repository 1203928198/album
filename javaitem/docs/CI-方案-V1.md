# CI 方案 V1（草案）

## 1. 目标与约束
- 目标：在不更改仓库代码的前提下，形成可落地的 CI 流程方案（平台可选：GitHub Actions / Gitee CI / Jenkins）
- 约束：不修改 pom.xml 与生产配置；不执行危险操作（部署/数据迁移）

## 2. 分支与提交策略
- 主线：main（受保护，必须通过CI与评审后合并）
- 开发：feature/*（按模块/需求命名，如 feature/payment-e2e）
- 修复：hotfix/*（紧急修复，走快速评审）
- 约定：
  - Commit Message：type(scope): subject（feat(payment): add e2e for notify）
  - PR 必带：改动说明、影响面、测试结论与覆盖率截图

## 3. 作业编排
- 触发：
  - push 到 feature/*、hotfix/*：执行构建与测试
  - PR -> main：执行全量测试与质量门槛校验
- 典型流水线：
  1) Checkout + JDK 8 + Maven 3.9.x
  2) 缓存 ~/.m2/repository
  3) mvn -B -DskipITs test （单元测试）
  4) mvn -B -DskipTests package （打包，避免 Windows 文件锁，可在 CI 容器使用 Linux 构建）
  5) JaCoCo 覆盖率收集与门槛（指令示例见第6节）
  6) 产出物与报告归档（target/*.jar、测试报告、jacoco.xml、 surefire-reports）

## 4. 质量门槛
- 单元测试覆盖率：新增或变更代码 ≥ 80%（整体覆盖率≥70% 作为初期门槛）
- 构建必须成功；禁止出现 SNAPSHOT 断裂
- 关键模块必须有测试：（支付、订单、聊天、钱包、认证、安全）

## 5. 报告与可视化
- 测试报告：Surefire / Failsafe 输出
- 覆盖率：JaCoCo 生成 jacoco.xml，上传至 SonarQube/SonarCloud（可选）
- 质量看板：集成 SonarQube（可选），规则：bug=0、vuln=0、code smell 收敛

## 6. 执行命令范式
- 单元测试：
  - mvn -B -DskipITs test
- 打包（Linux 环境优先）：
  - mvn -B -DskipTests clean package
- 覆盖率（示例）：
  - 在 pom 配置 jacoco-maven-plugin 后执行：mvn -B test jacoco:report
  - 使用 sonar-maven-plugin 上传：mvn -B -DskipTests verify sonar:sonar

## 7. 制品与归档
- 归档：target/ht-backend-*.jar、target/surefire-reports/**、target/site/jacoco/**
- 命名：ht-backend-${GIT_SHA}-${BUILD_ID}.jar
- 保留策略：最近90天 / 最近100个构建

## 8. 失败快速定位
- 将 maven -e -V 打开在失败分支
- 构建日志中标注关键步骤（Checkout/Setup JDK/Cache/Build/Test/Report）
- 对应到 docs/进度.md 记录关键失败与结论

## 9. 安全与合规
- 屏蔽敏感信息：通过 CI 平台的 Secret 管理（如支付密钥仅用于测试）
- 许可证合规检查（可选）：使用 Maven License 插件

## 10. 后续演进
- 引入 Testcontainers 做集成测试（MySQL/Redis/RabbitMQ）
- 按模块拆分并行作业（支付/聊天/订单/钱包）
- 引入依赖漏洞扫描（OWASP Dependency-Check）

