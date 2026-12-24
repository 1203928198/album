# Align

## 原始需求
- PC 管理端的人气配置页和用户列表页，需要展示当前人气。
- 人气加减记录列表也需要展示出来。

## 项目上下文
- 管理端工程位于 `admin-panel/`，技术栈为 Vue 3 + Element Plus。
- 高相关页面为 `admin-panel/src/views/systemConfiguration/shop-popularity/index.vue` 和 `admin-panel/src/views/user/list/index.vue`。
- 现有前端已接入“人气基数”查询和调整接口，但未展示当前人气与加减记录。

## 任务边界
- 仅补充前端展示与交互，不修改后端接口协议。
- 保持现有人气基数编辑能力不变。
