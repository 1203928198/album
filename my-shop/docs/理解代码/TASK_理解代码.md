# TASK - 理解前后端代码

## 子任务拆分

### 1. 前端基础架构分析
- **输入**: `App.vue`, `main.js`, `pages.json`, `http.js`
- **输出**: 理解项目启动、路由、请求拦截逻辑
- **验收标准**: 确认 Token 管理和多环境切换方案

### 2. 后端核心架构分析
- **输入**: `pom.xml`, `application.yml`, `HtBackendApplication.java`
- **输出**: 理解 Spring Boot 整合 MyBatis Plus、Redis、Security 的配置
- **验收标准**: 确认数据库连接、JWT 秘钥及文件存储路径配置

### 3. 业务模块深度分析 - 钱包与商家
- **输入**: `javaitem/接口功能清单.md`, `WalletService.java`, `MerchantOnboardService.java`
- **输出**: 理解分存储设计、提现流程、商家进件状态机
- **验收标准**: 能够解释 `MoneyUtils` 的用途和进件审核的各个阶段

### 4. 业务模块深度分析 - 订单与社交
- **输入**: `OrderService.java`, `WebSocketEventListener.java`
- **输出**: 理解订单生命周期管理和 WebSocket 实时通信实现
- **验收标准**: 确认发货逻辑和消息推送机制

## 任务依赖图

```mermaid
graph TD
    T1[前端架构分析] --> T3[钱包与商家业务分析]
    T2[后端架构分析] --> T3
    T3 --> T4[订单与社交业务分析]
```
