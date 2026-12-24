# 商品检索改用 ES：部署与验收

## 改动范围

普通关键词搜索不再由 `FeedbackCatalogSearch` 接管：不带媒体筛选的 `/product/list`、店铺列表等请求继续走原有 ES 查询流程，使用 `name`、`description`、`productCode`、`barcode` 等旧字段，不要求 `catalogVersion=1` 或 `catalog*` 新字段。此次兼容修复仅调整该适配器的分流条件。

显式传入 `hasVideo`、`minImages`、`maxImages`、`hasPriceText`、`textOnly` 等筛选条件时，继续走新 ES 筛选链路；生成格式的精确搜索码和高级 `/product/search` 也仍依赖新投影。媒体筛选的商品检索、COUNT、分页不再调用 MySQL 的 `feedback_media_count`。

保留必要的 ES 搜索字段、同步时的统计计算、查询权限和筛选条件。商品发布、编辑、单条及批量同步沿用现有流程。恢复原有共用 MySQL 降级配置、结果资料补充、同步异常处理和控制器错误处理；本次检索分支自身不会降级到 MySQL。

不新增 Canal 处理器、Redis 队列、定时任务或请求前索引完整性扫描。不修改 MySQL 表结构，不改前端。

## 必须知道的边界

- 此处消除的是新筛选分支请求期间的商品候选检索、COUNT、媒体 JSON 解析及逐媒体查表。普通搜索恢复原流程，权限处理、关注关系、当前页资料补充及已有 MySQL 降级配置均未改动，仍可能读取数据库；本次修复不等于整条搜索链路已完全不查 MySQL。
- 新索引字段包括图库/详情图片和视频数、价格文案/非空文案、搜索码、可见权限、分类/来源 ID，以及关键词子串搜索字段。图库数量不等同于原有空间统计的 `imageCount/videoCount`，后者含义不变。
- `catalogSortName` 仅供高级搜索保留原有名称排序。`catalogVersion=1` 表示新搜索字段已计算；尚未补齐的旧文档不会参与媒体筛选、精确搜索码及高级搜索的新投影检索，但不应因此从普通关键词搜索中排除。开放依赖新投影的功能前需要补齐相应历史数据，否则可能少查或返回空列表。运行时不额外扫描和阻断整个店铺。
- 发布和编辑已在事务提交后同步商品（包含搜索码及权限设置）。直接在数据库修改关联表或文件 MIME 等外部操作，需要通过现有同步流程重新同步受影响商品；本次不扩展此类通知机制。

## 发布步骤

### 仅发布普通关键词搜索兼容修复

1. 更新并部署后端 Java 服务，保留现有 ES 查询开关和旧权限处理。
2. 无需先执行历史全量同步、修改 ES mapping、迁移 MySQL 或部署前端；本次代码不会自动发起同步任务。
3. 验证 `/api/product/list?page=1&size=10&keyword=鞋&sortType=comprehensive&priceAscending=true&includeSelf=true`，结合当前账号的关注与权限范围检查结果；再验证清空关键词、分页、排序及店铺内搜索。
4. 普通关键词可用不代表媒体筛选已经具备历史数据，后者仍按下面步骤单独部署与验收。

### 开放依赖新投影的筛选功能

1. 先在测试环境验证。ES 要求 7.10 及以上（使用 wildcard 字段和 case_insensitive 参数），本地实际验证使用 7.17.24。开启既有商品 ES 查询开关。
2. 所有后端运行节点更新至同一版本，避免旧节点覆盖新索引字段。首次同步增量 PUT mapping，只增加字段，不删除或重建索引；应用需要更新映射权限。映射参考 `doc/es/products_catalog_v1_mapping.json`。
3. 在安排好的补齐窗口，通过现有管理员全量同步流程从头补齐历史商品：`POST /api/product/es-sync/sync-all?reset=true`，沿用现有管理员鉴权。`reset=true` 仅重置任务进度，不删除商品或 ES 索引。不要沿用旧任务的已完成断点。
4. 检查现有同步进度和失败记录；HTTP 超时不代表后台任务停止，不重复启动。全量补齐完成并验收后，再开放媒体筛选、精确搜索码及高级搜索的新投影检索功能；普通关键词搜索不以此任务为前提。
5. 不需要 MySQL 迁移或前端部署。旧的 `feedback_media_count` 函数可以保留，生产检索不再依赖；本次不删除线上函数。

## 只读验收

历史同步完成后，在 ES Dev Tools 执行：

```http
GET products/_count
{
  "query": {
    "bool": {
      "filter": [{"term":{"deleted":0}}, {"term":{"status":1}}],
      "must_not": [{"term":{"catalogVersion":1}}]
    }
  }
}
```

期望 `count=0`。这是部署验收步骤，不会在每次商品请求中执行。

随后核验中文关键词、货号/条码/搜索码、图库视频及图片数量、纯文案/价格文案、权限/关注范围、置顶、日期和排序，以及分页精确总数。模拟 ES 异常，确认新投影检索分支不会回退商品 SQL 或调用媒体函数。恢复后的普通关键词搜索和其他既有列表的降级行为仍由原配置控制。

深分页沿用现有 ES `max_result_window` 限制，本次不调整。代码没有自动执行线上补齐、部署或修改线上数据。

## 本地验证

2026-11-01 普通搜索兼容修复：`OrdinarySearchCompatibilityTest`、`ProductCatalogEsSearchTest`、`SearchKeywordCollationTest` 共 18 项通过，覆盖实际列表控制器分流、旧 ES 字段查询、缺少新投影的历史文档、筛选值 false/0、精确搜索码，以及原分页排序参数。测试使用 mock 隔离存储，未对线上数据写入，也未启动全量同步。

当前常规 `mvn test` 会在测试编译阶段遇到已有 `ShopStatsSummaryTest` 的 `ShopController` 构造参数不匹配；本次未修改该测试。上述 18 项通过 Maven 生成依赖 classpath、单独编译相关测试后执行 `surefire:test` 验证，不代表全量测试通过。

本次生产打包 `mvn -Dmaven.test.skip=true package` 成功；仅验证构建，尚未部署到线上。

使用隔离的 `127.0.0.1:19217` ES 7.17.24，通过受 loopback 开关保护的集成测试验证查询、分页、权限及媒体条件；单元测试覆盖索引统计和原有同步错误契约。测试中的 `LegacySqlCatalogSearch` 仅保留旧 SQL 的口径回归，不是生产 bean，不随生产 jar 发布。

收敛后复跑 62 项相关测试全部通过（0 失败、0 错误、0 跳过），包含本地真实 ES 7.17.24 集成测试；后端 Maven 打包成功。

已有基线：修改前 HEAD 的 `ProductPriceServiceVisibilityTest` 三项价格展示断言同样失败，已单独复现；本次未修改价格服务实现。
