# TASK - Startup Optimization

## 原子任务拆分

### Task 1: 修改 `pages.json`
- **内容**: 将 `pages/index/start` 移至 `pages` 数组首位。
- **目的**: 使 APP 优先加载轻量级的启动页。
- **验收**: `pages/index/start` 成为项目入口。

### Task 2: 修改 `manifest.json`
- **内容**: 关闭 Splash Screen 自动关闭功能，关闭等待环。
- **目的**: 获得 Splash Screen 的完全控制权。
- **验收**: `manifest.json` 中 `autoclose` 为 `false`。

### Task 3: 优化 `App.vue`
- **内容**: 在 `onLaunch` 中添加手动关闭 Splash Screen 的代码。
- **目的**: 尽早释放 Splash Screen。
- **验收**: 代码包含 `plus.navigator.closeSplashscreen()`。

### Task 4: 优化 `start.vue`
- **内容**: 完善重定向逻辑，兼容多平台。
- **目的**: 快速分发流量到首页或登录页。
- **验收**: H5/小程序平台下能正确跳转到首页。

### Task 5: 优化 `index.vue`
- **内容**: 延迟挂载重型组件。
- **目的**: 减少首页初次渲染压力。
- **验收**: 检查 `v-if` 和 `setTimeout` 的使用。
