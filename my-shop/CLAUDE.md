# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

这个文件为在此仓库中工作的 Claude Code (claude.ai/code) 提供指导。

## 项目概述

这是一个基于 uni-app 框架开发的商城小程序项目（"微微云相册"，见 `manifest.json`），支持多端发布（微信小程序、H5、App等）。主要功能包括商品管理、购物车、订单管理、用户管理、钱包/提现、好友动态与实时聊天等电商 + 社交核心功能。仓库只包含前端，后端为独立的 Spring Boot 项目（不在此仓库中）。

## 技术栈

- **框架**: uni-app (基于 Vue 2，`vue-cli-service` 构建，非 HBuilder X CLI)
- **状态管理**: Vuex 3
- **UI组件**: uview-ui v2.0.38 (`@/uview-ui`，非 npm 包) + `@dcloudio/uni-ui`
- **工具库**: dayjs、qrcode / weapp-qrcode、crypto-js、sockjs-client + stompjs (WebSocket 聊天)

## 常用命令

项目没有配置 lint 脚本；`package.json` 提供微信小程序和 H5 的开发/构建脚本：

```bash
# 微信小程序开发（watch 模式）
npm run dev:mp-weixin

# 微信小程序生产构建
npm run build:mp-weixin

# 微信小程序测试环境构建
npm run build:mp-weixin:test

# H5 生产/测试环境构建
npm run build:h5
npm run build:h5:test
```

其他平台需要通过 HBuilder X 或手动设置 `UNI_PLATFORM` 环境变量运行 `vue-cli-service uni-build`。H5 本地开发时 `vue.config.js` 将 `/api` 代理到 `http://127.0.0.1:9999`。

没有单元测试框架；修改后需要在小程序开发者工具或浏览器中手动验证。

## 环境切换（重要）

构建脚本通过 `VUE_APP_SHOP_ENV` 选择 `config/env.js` 中的环境，不需要手动修改源码：

```bash
# 可选值：development / test / production
VUE_APP_SHOP_ENV=production npm run build:h5

# 临时覆盖某次构建的服务地址
npx cross-env VUE_APP_API_BASE_URL=https://q.100xc.top/api \
  VUE_APP_WEB_URL=https://3.100xc.top npm run build:h5
```

生产构建默认选择 `production`，开发构建默认选择 `development`。还可用 `VUE_APP_UPLOAD_URL`、`VUE_APP_WS_URL` 分别覆盖上传和 WebSocket 地址；未显式提供时会从 `VUE_APP_API_BASE_URL` 推导。

`utils/BaseUrl.js` 从 `config/env.js` 读取当前环境的 `baseURL`、`uploadURL`、`wsURL` 并导出，其他模块统一从 `BaseUrl.js` 引入，而不是直接读 `config/env.js`。

## 核心架构

### HTTP 请求层 (`utils/http.js`)
所有网络请求通过 `uni.addInterceptor` 挂载的全局拦截器（对 `request` 和 `uploadFile` 均生效），而不是逐个请求包装：
- 自动拼接 `baseURL` + 相对路径，处理斜杠去重
- 自动附加 `Authorization: Bearer <token>`；`/auth/`、`/commAuth/`、`/comm/`、`/wx/`、`/public/` 路径视为免登录
- **Token 生命周期**：请求前调用 `checkTokenExpiry()` 解析 JWT `exp`：
  - `expired`/`invalid` → 阻塞当前请求，先调用 `refreshToken()` 刷新，失败则跳登录
  - `refresh_needed`（临近过期）→ 不阻塞当前请求，后台异步刷新
- **登录跳转策略按平台分裂**：微信小程序端不跳转页面，而是 `uni.$emit('SHOW_LOGIN_POPUP')` 弹窗登录（"先浏览后登录"）；非小程序端触发 `REQUEST_SILENT_LOGIN` 静默登录或 `reLaunch` 到登录页。跳转前会用 `login-redirect.js` 记录 `postLoginRedirect`，登录完成后 `navigateAfterLogin()` 跳回原页面
- 业务码 401（HTTP 200 但 `res.data.code === 401`）等同于 HTTP 401，同样触发登录态失效流程
- 所有错误消息经 `utils/errorMessages.js` 的 `toUserMessage()` 转换为中文提示，禁止把 `xxx:fail` 之类的英文技术错误直接展示给用户（`main.js` 里还有一层 `showToast` 拦截器作为兜底）
- 全局方法通过 `main.js` 挂载到 `Vue.prototype`：`$http`/`$get`/`$post`/`$put`/`$delete`/`$image`/`$formatPrice` 等，页面里直接 `this.$get(...)` 调用，不需要 import

### 页面状态管理 mixin (`mixins/pageState.js`)
大部分列表/详情页应该混入这个 mixin 而不是自己手写 loading/error 状态机。提供：三态状态机（idle/loading/success/error/empty）、自动重试（指数退避）、网络恢复自动刷新、`onPullDownRefresh` 桥接、`onShow` 缓存过期刷新。用法：
```javascript
import pageState from '@/mixins/pageState.js'
export default {
  mixins: [pageState],
  methods: {
    // fetchData 会被 mixin 调用来驱动状态机
  }
}
```

### 登录与鉴权 (`utils/login-redirect.js`, `utils/auth.js`)
- `PUBLIC_PATH_PREFIXES` / `isPublicEntryUrl()` 定义了免登录白名单路径（登录页、协议页、支付桥接页、分享入口如 `?from=share&shopLink=...`）
- `main.js` 的全局 mixin 在 `onShow` 中调用 `enforceLoginOnEntry()` 强制登录检查，但仅对非小程序端生效（`#ifndef MP-WEIXIN`）；微信小程序端允许先浏览后登录
- `store/index.js` 中的 `isVip` / `chatEnabled` 会互相同步：VIP 过期时自动关闭聊天开关（`syncChatWithVip` action）

### 状态管理 (`store/`)
- `store/index.js` - 根 store：商家身份 (`isSeller`)、订单状态映射、聊天开关、VIP 状态
- `store/modules/address.js` - 地址管理
- `store/modules/appState.js` - 网络状态 + 按页面路径缓存的 `pageCache`（配合 `pageState` mixin 使用）

### WebSocket (`utils/websocket.js`)
基于 STOMP over SockJS 的单例服务（`installWebSocket` Vue 插件），带自动重连（最多 10 次，3 秒间隔）和 20 秒心跳。用于好友动态推送和实时聊天，连接地址来自 `config/env.js` 的 `wsURL`。

## 项目结构

- `pages/` - tabBar 主页面（首页、好友、购物车、信箱、我的）
- `subpages/` - 分包页面：`login`、`shop`（商店管理）、`order`、`mine`、`mywallet`、`mailbox`（消息/动态）、`payment`、`productList`、`productBatch`、`storage`、`kami`（卡密）、`user`、`agreement`、`decorateShop`、`search`、`dynamicDetails`、`friend`
- `components/` - 公共组件
- `utils/` - HTTP、鉴权、格式化、图片处理、微信相关工具
- `mixins/` - `pageState`（页面状态机）、`shareMixin`（微信分享）、`contactMixin`
- `directives/` - `throttle-click`（防重复点击）、`img-fallback`（图片加载失败兜底）
- `config/` - `env.js`（多环境 API 地址）、`payment.js`（支付配置）
- `store/` - Vuex

## 开发注意事项

### 页面导航
- 所有页面均使用 `navigationStyle: "custom"` 自定义导航栏（没有原生导航栏，需要页面自己实现顶部栏）
- 页面路由必须在 `pages.json` 中注册；分包页面加入对应 `subPackages[].pages` 数组
- 使用 `utils/navigation.js` 的 `safeNavigateTo` / `canSafelyNavigate` 而非直接 `uni.navigateTo`，可避免页面栈过深或重复跳转问题

### 组件使用
- uview-ui 组件通过 `u-` 前缀 easycom 自动引入，源码在本地 `uview-ui/` 目录（非 npm 包，可直接修改）
- uni-ui 组件通过 `uni-` 前缀 easycom 自动引入（来自 `@dcloudio/uni-ui`）
- 全局注入的方法/属性见上文 HTTP 请求层小节，无需在组件内 import

### 多端兼容
使用条件编译区分平台差异，全项目大量使用：
- `#ifdef MP-WEIXIN` - 微信小程序（如：弹窗式登录、下拉刷新）
- `#ifdef APP-PLUS` - App 端
- `#ifdef H5` - H5 端（如：history 路由下的 URL 解析、代理配置）
- `#ifndef` 系列用于排除特定平台

新增涉及登录跳转、分享、支付、WebSocket 的逻辑时，检查是否需要按平台分裂行为——这是本项目中最常见的 bug 来源。

### 添加新页面
1. 在 `pages/` 或 `subpages/<模块>/` 目录下创建 `.vue` 文件
2. 在 `pages.json` 注册路由（顶层 `pages` 或对应 `subPackages[].pages`）
3. 页面需要网络数据时优先使用 `mixins/pageState.js`

### API 接口调用示例
```javascript
// GET 请求
this.$get('/product/list', { page: 1 }).then(res => {
  // res.data 为业务数据
})

// POST 请求，跳过全局 loading 和默认错误提示
this.$post('/order/create', payload, { showLoading: false, showError: false })
```
