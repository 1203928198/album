# ALIGNMENT - Startup Optimization

## 项目现状分析
- **框架**: uni-app (Vue 2)
- **启动流程**: 
  1. 系统启动，显示原生 Splash Screen。
  2. 加载 `App.vue` 中的 `onLaunch` 逻辑。
  3. 加载 `pages.json` 中定义的第一页（当前是 `pages/index/index.vue`）。
  4. `pages/index/index.vue` 是一个复杂的首页，包含多个组件和数据请求。
  5. 渲染完成后，Splash Screen 自动关闭（由 `manifest.json` 配置）。
- **瓶颈**:
  - 首页过于沉重，初次渲染时间长。
  - `manifest.json` 中 `autoclose: true` 导致 Splash Screen 停留直到首页渲染完成。
  - `App.vue` 中有一些静默登录逻辑，虽然是异步的，但可能影响主线程。

## 任务目标
- 将启动时间从 3-4 秒优化至 1-2 秒。

## 优化方案
1. **调整入口页**: 将轻量级的 `pages/index/start.vue` 设为 APP 端的第一页。
2. **Splash Screen 管理**:
   - 设置 `autoclose: false`。
   - 在 `App.vue` 的 `onLaunch` 或 `start.vue` 的 `onLoad` 中尽快手动关闭 Splash Screen。
3. **首页渲染优化**:
   - 首页组件延迟加载。
   - 减少首屏渲染的计算量。

## 风险评估
- 调整页面顺序可能影响其他平台的逻辑，需谨慎使用 `#ifdef`。
- 手动关闭 Splash Screen 如果过早，可能会出现短暂白屏；如果过晚，则优化效果不明显。

## 验收标准
- APP 启动后，Splash Screen 消失速度明显加快。
- 1-2 秒内能看到应用界面（启动页或首页）。
