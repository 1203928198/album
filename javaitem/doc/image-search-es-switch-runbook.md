# 以图搜图 ES 可切换链路运行手册

## 1. 实施边界

本方案只用于测试环境：

- MySQL：`175.178.72.129:3306/ht_db`
- MySQL 仍是业务真相源。
- Elasticsearch 只是可重建的搜图关联投影。
- 不修改 Python 搜图 API、CLIP、Worker 和 Qdrant。
- 不改动现有业务表，只新增 `image_search_es_projection_task` 独立任务表。
- 默认继续走 MySQL，ES 开关默认关闭。

## 2. 整体链路

```mermaid
flowchart LR
    A["Qdrant 返回 embedding_id 候选"] --> B["Java 关联查询路由"]
    B -->|"mysql 模式"| C["MySQL image_search_image_fact"]
    B -->|"shadow 模式"| D["MySQL 返回 + ES 抽样对比"]
    B -->|"es 模式"| E["Elasticsearch 关联投影"]
    E -->|"ES 超时或异常"| C
    C --> F["Java 批量回查商品、权限和状态"]
    D --> F
    E --> F

    G["MySQL 商品/文档变更"] --> H["独立 ES 投影任务表"]
    H --> I["ES Projection Worker"]
    I --> E
```

ES 只承接向量候选的商品关联展开；商品最终可见性、删除状态、店铺权限和结果组装仍由 Java + MySQL 校验。

## 3. 三种可切换模式

| 模式 | 读取行为 | 用途 |
| --- | --- | --- |
| `mysql` | 只查 MySQL | 默认、回滚和 ES 未就绪阶段 |
| `shadow` | 结果仍由 MySQL 返回，按采样率同时查 ES 并记录差异 | 灰度验证 |
| `es` | ES 主查；超时或异常时自动回退 MySQL | 投影完整后的正式查询 |

持久配置通过环境变量切换：

```bash
IMAGE_SEARCH_ASSOCIATION_STORE=mysql
IMAGE_SEARCH_ES_PROJECTION_ENABLED=false
IMAGE_SEARCH_ES_WORKER_ENABLED=false
IMAGE_SEARCH_ES_FALLBACK_ENABLED=true
IMAGE_SEARCH_ES_URL=http://127.0.0.1:19200
IMAGE_SEARCH_ES_ASSOCIATION_ALIAS=booss-image-associations-test
```

管理接口可在不重启当前 Java 实例的情况下临时切换：

```text
PUT /api/admin/image-search-services/es/mode?mode=mysql
PUT /api/admin/image-search-services/es/mode?mode=shadow
PUT /api/admin/image-search-services/es/mode?mode=es
```

运行时切换只对当前实例生效；Java 重启后恢复环境变量的模式。

## 4. 非破坏性上线顺序

1. 保持 `IMAGE_SEARCH_ASSOCIATION_STORE=mysql`。
2. 在测试库执行 `doc/sql/2026-07-31_create_image_search_es_projection_task.sql`。
3. 启用 `IMAGE_SEARCH_ES_PROJECTION_ENABLED=true` 和 `IMAGE_SEARCH_ES_WORKER_ENABLED=true`，但仍保持 MySQL 读。
4. 分批调用回填接口，不在一个 HTTP 请求里全量扫描：

   ```text
   POST /api/admin/image-search-services/es/backfill?afterIndexId=0&limit=1000
   ```

   使用响应中的 `nextIndexId` 作为下一批 `afterIndexId`。
5. 将模式切为 `shadow`，采样率从 1% 逐步升到 10% 和 100%。
6. 核对 ES/MySQL 商品 ID 集合、排序、接口 P95 和错误率。
7. 只有回填完整且 shadow 对比通过后，才切到 `es`。

## 5. 回滚

立即回滚只需将关联读取改回 MySQL：

```bash
IMAGE_SEARCH_ASSOCIATION_STORE=mysql
```

或调用：

```text
PUT /api/admin/image-search-services/es/mode?mode=mysql
```

回滚不需删表、不需删 ES 索引，也不影响 Python/Qdrant 搜图。ES 主查模式下默认也保留自动 MySQL fallback。

## 6. 验收项

- ES 关闭时，原 MySQL 搜图关联结果不变。
- ES 投影表不存在或任务写入失败时，商品新增/修改/删除事务不回滚。
- `shadow` 模式不使用 ES 结果响应用户。
- `es` 模式下 ES 超时或异常会自动回退 MySQL。
- Worker 租约超时可重新领取，重复变更通过 `task_key` 合并。
- 回填使用 `index_id` 键集分页，单批最多 10000 条。

## 7. 当前非目标

本次完整实现的是“以图搜图向量候选 -> 商品关联展开”的 ES 可切换链路。通用文本商品列表、管理端任意明细条件组合查询仍使用现有 MySQL/预汇总表，不在本次改造范围内。
