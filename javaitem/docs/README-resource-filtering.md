# 资源过滤策略调整说明（2025-08-29）

## 变更背景
- 在 Windows 环境下使用 maven-resources-plugin 对 YAML/YML 文件进行过滤时，容易触发 `newPosition < 0` 异常。
- 本项目的 `application.yml`、`application-*.yml` 不包含需要替换的占位符，无需过滤。

## 变更内容
- 在 pom.xml 的 `<build><resources>` 中：
  - 仅对 `**/*.properties` 启用过滤（`<filtering>true</filtering>`）
  - 对 YAML/YML 明确禁用过滤（`<filtering>false</filtering>`），避免异常

片段示例：

```xml
<build>
  <resources>
    <!-- Only filter .properties; do NOT filter YAML/YML to avoid filtering errors -->
    <resource>
      <directory>src/main/resources</directory>
      <filtering>true</filtering>
      <includes>
        <include>**/*.properties</include>
      </includes>
    </resource>
    <resource>
      <directory>src/main/resources</directory>
      <filtering>false</filtering>
      <excludes>
        <exclude>**/*.properties</exclude>
      </excludes>
    </resource>
  </resources>
</build>
```

## 回滚指引
- 如确需对 YAML 过滤（不推荐），可临时新增仅匹配特定 YAML 的资源条目，并使用与 YAML 兼容的占位符规范；或将需要替换的键迁移到 `.properties`。

## 验证
- 变更后执行：

```bash
mvn -q -DfailIfNoTests=false test
```

- Admin 审核相关用例通过；全量测试有历史用例失败，非本变更引起。

