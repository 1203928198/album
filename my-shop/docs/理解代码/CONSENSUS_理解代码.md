# CONSENSUS - 理解前后端代码

## 明确的需求描述
- 深入分析 HT 商城项目的前后端实现。
- 重点关注：
    - 前端：项目启动流程、通用请求封装、页面路由与子包结构。
    - 后端：Spring Boot 架构模式、MyBatis 映射逻辑、核心业务服务（订单、钱包、商家）。
    - 交互：API 协议、Token 认证、WebSocket 实时通信。

## 技术实现方案
1.  **前端分析**:
    -   分析 `App.vue` 和 `main.js` 了解全局初始化逻辑。
    -   分析 `utils/http.js` 了解请求拦截、Token 刷新和登录跳转。
    -   分析 `pages.json` 了解页面分布和业务模块划分。
2.  **后端分析**:
    -   分析 `pom.xml` 和 `application.yml` 确定环境配置和依赖库。
    -   分析 `com.example.ht.service` 包下的核心业务接口。
    -   分析 `com.example.ht.chat` 和 `com.example.ht.websocket` 了解实时通信实现。
3.  **集成方案**:
    -   理解前后端如何通过 `BaseUrl.js` 动态切换环境。
    -   理解 Token 在请求头中的传递和校验流程。

## 验收标准
- 能够清晰描述一个订单从创建到支付再到发货的完整前后端调用链路。
- 能够清晰描述钱包系统中“分存储”的设计理念及其在代码中的体现。
- 能够清晰描述商家进件流程中的资料上传和状态转换逻辑。

## 确认的所有不确定性
- **IP配置**: 确认前端 `config/env.js` 中需配置本机 IP 以适配小程序开发。
- **环境切换**: 确认后端 `application.yml` 的 `profiles.active` 需与前端环境对齐。
- **开发模式**: 确认后端开启了 `auth.dev.enabled` 以便于联调。
