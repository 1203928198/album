# AGENTS.md

这个文件为在此仓库中工作的 Codex (Codex.ai/code) 提供指导。

## 项目概述

这是一个基于 uni-app 框架开发的商城小程序项目，支持多端发布（微信小程序、H5、App等）。主要功能包括商品管理、购物车、订单管理、用户管理等电商核心功能。

## 技术栈

- **框架**: uni-app (基于 Vue 2)
- **状态管理**: Vuex
- **UI组件**: uview-ui v2.0.38 + uni-ui
- **工具库**: dayjs (日期处理)、qrcode (二维码生成)
- **开发工具**: HBuilder X

## 项目结构

### 核心目录结构
- `pages/` - 主要页面 (首页、好友、购物车、信箱、我的)
- `subpages/` - 分包页面 (登录、商店管理、订单、钱包等)
- `components/` - 公共组件
- `utils/` - 工具类 (HTTP请求、验证、导航等)
- `store/` - Vuex状态管理
- `static/` - 静态资源
- `uview-ui/` - UI组件库
- `uni_modules/` - uni插件模块

### HTTP 请求架构
项目使用统一的 HTTP 请求封装：
- `utils/http.js` - 主要请求封装，包含拦截器和错误处理
- `utils/BaseUrl.js` - API 基础地址配置
- 全局注入 `$http`、`$get`、`$post` 方法到 Vue 原型

### 状态管理
- `store/index.js` - 主要状态存储（订单数据、商家状态等）
- `store/modules/address.js` - 地址管理模块

## 分包配置

项目使用 uni-app 分包机制：
- `subpages/mailbox` - 消息相关页面
- `subpages/shop` - 商店管理相关页面  
- `subpages/order` - 订单管理相关页面
- `subpages/mine` - 个人中心相关页面
- `subpages/mywallet` - 钱包相关页面
- 其他功能分包

## Git 推送职责（由 Reasonix 负责）

- 用户已授权 Reasonix 负责把本地提交推送到远端分支，规则见 `docs/GIT提交流程.md`。
- 核心规则：前端主分支为 `master`；提交统一走功能分支 + MR；合并顺序为"先拉主分支 → 合自己分支 → 再合并主分支"；**禁止**在 `master` 上 `git reset --hard` / `git push --force` / 大批量 `git revert`。
- 远程仓库：`https://gitee.com/wwyxc/my-shop.git`（origin）。
- 认证凭据：仓库本地 `credential.helper=store --file=D:/Project/my-shop/.git/.xczx-gitee-credentials`，推送时无需手动传令牌，git 会自动使用该凭据文件（令牌明文不得写入任何文档/配置）。
- 仓库级 git 身份已配置：`user.name=19396209127`（email 为占位，注意 docs/GIT提交流程.md 的安全警告：不得把账号密码当邮箱配进 git 身份）。

## 开发注意事项

### 页面导航
- 主要页面通过 tabBar 导航
- 所有页面均使用 `navigationStyle: "custom"` 自定义导航栏

### API 调用
- 项目集成了请求拦截器，自动添加 token 和公共请求头
- 使用 `this.$get()` 和 `this.$post()` 进行 API 调用
- 基础 API 地址: `https://shop-api.voltmonkey.com.cn`

### 组件使用
- uview-ui 组件通过 `u-` 前缀使用
- uni-ui 组件通过 `uni-` 前缀使用
- 支持 easycom 自动引入

### 多端兼容
项目支持编译到多个平台，使用条件编译：
- `#ifdef MP-WEIXIN` - 微信小程序
- `#ifdef APP-PLUS` - App端
- `#ifdef H5` - H5端

## 常用开发路径

### 添加新页面
1. 在相应的 `pages/` 或 `subpages/` 目录下创建 `.vue` 文件
2. 在 `pages.json` 中注册页面路由
3. 如需要，在对应分包的 `pages` 数组中添加配置

### 添加新组件
1. 在 `components/` 目录下创建组件文件夹
2. 创建 `.vue` 组件文件
3. 在需要使用的页面中引入或通过 easycom 自动引入

### API 接口调用示例
```javascript
// GET 请求
this.$get('/api/products').then(res => {
  // 处理响应
})

// POST 请求
this.$post('/api/order', { data }).then(res => {
  // 处理响应
})
```