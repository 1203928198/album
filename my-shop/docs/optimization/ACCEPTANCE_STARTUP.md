# ACCEPTANCE - Startup Optimization

## 验证项检查
- [x] **入口页调整**: `pages.json` 中 `pages/index/start` 已处于首位。
- [x] **Splash Screen 配置**: `manifest.json` 中 `autoclose` 已设为 `false`。
- [x] **手动关闭 Splash**: `App.vue` 中已添加 `plus.navigator.closeSplashscreen()`。
- [x] **启动页逻辑**: `start.vue` 已包含多平台适配和高效跳转。
- [x] **首页延迟加载**: `index.vue` 已实现非核心组件的延迟挂载。

## 性能预期
- 在 APP 端，Splash Screen 将在 `App.vue` 加载时立即尝试关闭。
- 用户将看到一个空白但响应迅速的 `start.vue`（或背景色一致的页面），随后立即跳转。
- 首页渲染压力减小，首屏内容显示更快。
