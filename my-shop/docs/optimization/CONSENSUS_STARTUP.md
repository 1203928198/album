# CONSENSUS - Startup Optimization

## 技术实现方案

### 1. 调整 `pages.json`
将 `pages/index/start` 调整为第一个页面（仅针对 APP 编译）。由于 `pages.json` 不支持在 `pages` 数组内对顺序进行条件编译，我们将采取以下策略：
- 将 `pages/index/start` 放在 `pages` 数组的第一位。
- 在 `start.vue` 中判断平台，如果不是 APP，则立即重定向到 `pages/index/index`。

### 2. 优化 `manifest.json`
修改 `app-plus` 配置：
```json
"splashscreen" : {
    "alwaysShowBeforeRender" : false,
    "waiting" : false,
    "autoclose" : false,
    "delay" : 0
}
```

### 3. 优化 `App.vue`
在 `onLaunch` 中尽早调用 `plus.navigator.closeSplashscreen()`（仅 APP 端）。

### 4. 优化 `start.vue`
- 移除不必要的逻辑。
- 确保重定向逻辑高效。

### 5. 优化 `index.vue`
- 对非核心组件（如弹窗、侧边栏等）使用 `v-if` 并配合 `setTimeout` 延迟挂载。

## 任务边界
- 仅针对 APP 端（Android/iOS）的启动性能优化。
- 不涉及后端 API 响应速度的优化。

## 验收标准
- 开发者工具及真机测试下，Splash Screen 停留时间大幅缩短。
- 进入应用后的交互无卡顿。
