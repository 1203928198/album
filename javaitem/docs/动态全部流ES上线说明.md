# 动态“全部”流 ES 上线说明

`/dynamic/timeline?timelineType=0` 的事实源仍是 MySQL `user_dynamic`，ES 只承担面向用户的排序和游标检索。
这样不会在请求中扫描或 OFFSET 跳过千万级行。

## 上线顺序

1. 由 DBA 执行 `src/main/resources/db/migration/V20260818__optimize_dynamic_timeline_for_es.sql`。
2. 部署应用，保持 `DYNAMIC_FEED_ES_READ_ENABLED=false`；`DYNAMIC_FEED_ES_SYNC_ENABLED=true`。
3. 以管理员身份调用 `POST /api/admin/dynamic/sync-es-full`。接口立即返回，任务后台按 ID 每批 1000 条使用 ES Bulk API 灌入。
4. 轮询 `GET /api/admin/dynamic/sync-es-status`，等待 `state=SUCCESS`。
5. 设置 `DYNAMIC_FEED_ES_READ_ENABLED=true` 并重启/刷新配置。此后全部动态查询走 ES；发布、删除、点赞和取消点赞会在事务提交后进入 Redis dirty set，定时任务每 5 秒批量同步。

## 前端分页

第一次请求不带 `cursor`：

```text
GET /api/dynamic/timeline?timelineType=0&pageSize=20&sortBy=time&sortOrder=desc
```

后续请求把返回体中的 `nextPageToken` 原样作为 `cursor` 传回：

```text
GET /api/dynamic/timeline?timelineType=0&pageSize=20&cursor=<nextPageToken>
```

不要使用 `pageNum` 做深分页。ES 查询不计算总数，因此响应中的 `total` 为 `null`；`nextPageToken` 为空即没有下一页。

## 容量参数

默认索引为 3 主分片、1 副本，生产环境应按 ES 数据节点数、磁盘和压测结果调整：

- `DYNAMIC_FEED_ES_INDEX_SHARDS`
- `DYNAMIC_FEED_ES_INDEX_REPLICAS`
- `DYNAMIC_FEED_ES_SYNC_BATCH_SIZE`
- `DYNAMIC_FEED_ES_BACKFILL_BATCH_SIZE`

首页“关注”和独立 `/dynamic/hot` 接口仍保留 MySQL 链路，不属于这次“全部动态流”的迁移范围。
