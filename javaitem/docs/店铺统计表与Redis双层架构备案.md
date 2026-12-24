# 店铺统计表与 Redis 双层架构备案

## 变更目的

店铺页“上新、动态、人气”原来会实时扫描商品表和访问日志表。数据量增大后，单次统计可耗时数秒。本次改为 `shop_stat` 持久化基准表 + Redis Hash 高速读取，接口不再执行高频 `COUNT(*)`。

## 数据库变更

上线前必须先执行：

```text
src/main/resources/db/migration/V20260726__create_shop_stat.sql
```

脚本新增：

- `shop_stat`：按 `shop_id` 保存商品总数、上架数、人气、基数和当日动态数。
- `shop_stat_dynamic_item`：按“店铺 + 日期 + 商品”去重，防止同一商品多次编辑导致动态重复累计。

脚本可重复执行，并会根据现有商品、访问日志和人气基数初始化统计数据。当前项目未集成 Flyway，因此该 SQL 不会随 JAR 自动执行。

## 后端实现

- `com.example.ht.shopstat`：新增实体、Mapper、服务、接口、商品事务监听器和定时任务。
- Redis 统计 Key：`shop:stat:{shopId}`，有效期 48 小时；读取失败时降级为 `shop_stat` 单行查询。
- Redis 店铺映射 Key：`shop:map:user:{userId}`、`shop:map:link:{shopLink}`。正常命中时无需先查询 `shop_info`，可直接定位对应店铺统计 Key。
- 应用启动完成后异步预热全部统计和店铺映射，不阻塞 HTTP 服务启动，也不再等待每小时任务或首个用户访问。
- 商品新增、删除、编辑、刷新、置顶、上下架及批量操作在事务提交后增量更新。
- 商品转存、URL 同步、店铺自动同步、批量搬家、分类调整、审核和管理端商品操作也会在事务提交后更新统计；搬家等混合批量写入按店主精确重建单店统计。
- 店铺访问成功落库后，人气实时 `+1`。
- 管理端人气列表改查 `shop_stat`，不再聚合扫描 `user_visit_log`。
- 店铺页访客仅在进店记录成功后刷新一次人气；店主页面的人气轮询由 15 秒调整为 60 秒，并在页面隐藏或卸载时停止。

## 接口与兼容

新增接口：

- `GET /shop-stat/shop/{shopId}`
- `GET /shop-stat/user/{userId}`
- `GET /shop-stat/link/{shopLink}`
- `POST /admin/shop-stat/rebuild-all`：仅管理员手动执行全量重建，用于代码上线或数据修复；不接入业务流程和定时任务。

原 `/shop/stats/summary`、`/public/shop/{shopLink}/stats/summary`、动态统计和人气接口均保留路径与旧字段。

## 校验任务

- 每小时第 7 分钟：统计表覆盖同步 Redis。
- 每日 00:02：重置当日动态。
- 不自动执行全量重算。上线或发现历史统计偏差时，由管理员手动调用 `POST /admin/shop-stat/rebuild-all`。

部署顺序：备份数据库 → 执行 SQL → 上传新 JAR → 重启服务 → 管理员手动调用一次全量重建接口 → 验证统计接口与 Redis。
