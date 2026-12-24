# Design

## 实现方案
- 在 `pages/index/index.vue` 的 `onShow` 中增加统计静默刷新。
- 在首页的下拉刷新 `onRefresh()` 与子组件回调 `handleRefreshList()` 中补充 `loadStatistics()`。
- 在 `subpages/friend/myCustomerOrFans.vue` 中抽离 `reloadList()` 和 `resetListState()`。
- 粉丝页增加 `onShow` 与 `onPullDownRefresh`，确保再次进入时重拉数据。

## 风险控制
- 保留现有缓存与延迟启动逻辑，只补充必要刷新，不扩大请求范围。
