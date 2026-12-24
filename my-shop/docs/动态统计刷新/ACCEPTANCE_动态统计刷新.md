# Acceptance

## 已完成
- 首页 `onShow` 增加统计静默刷新。
- 首页 `handleRefreshList()` 与 `onRefresh()` 同步刷新统计卡片。
- 粉丝页新增 `reloadList()`、`resetListState()`、`onShow`、`onPullDownRefresh`。
- 已检查 `pages/index/index.vue` 与 `subpages/friend/myCustomerOrFans.vue`，无新增诊断错误。

## 待人工验证
- 发布动态后返回首页，确认 `今日动态`、`全部动态` 立即更新。
- 新增粉丝后返回首页与粉丝页，确认计数同步更新。
