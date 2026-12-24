# ACCEPTANCE - 理解前后端代码

## 任务完成情况

| 任务 ID | 任务描述 | 状态 | 备注 |
|---------|----------|------|------|
| 1 | 前端基础架构分析 | ✅ 已完成 | 已分析启动流程、http 拦截器、多环境配置 |
| 2 | 后端核心架构分析 | ✅ 已完成 | 已分析 pom 依赖、yml 配置、核心启动类 |
| 3 | 业务模块深度分析 - 钱包与商家 | ✅ 已完成 | 已深入分析金额分存储、商家进件流程 |
| 4 | 业务模块深度分析 - 订单与社交 | ✅ 已完成 | 已分析订单 Service 及 WebSocket 机制 |

## 关键代码参考
- **前端 HTTP 拦截器**: [http.js](file:///d:/my-shop/utils/http.js)
- **后端订单服务**: [OrderService.java](file:///d:/my-shop/javaitem/src/main/java/com/example/ht/service/OrderService.java)
- **后端金额工具**: [MoneyUtils.java](file:///d:/my-shop/javaitem/src/main/java/com/example/ht/util/MoneyUtils.java)
- **后端进件服务**: [MerchantOnboardService.java](file:///d:/my-shop/javaitem/src/main/java/com/example/ht/onboard/service/MerchantOnboardService.java)
