# DESIGN - 理解前后端代码

## 整体架构图

```mermaid
graph TD
    subgraph Frontend [前端 (uni-app)]
        UI[uView-UI 页面]
        Vuex[状态管理 Vuex]
        HTTP[http.js 封装]
        WS_Client[WebSocket Client]
    end

    subgraph Backend [后端 (Spring Boot)]
        Controller[REST Controllers]
        Security[Spring Security + JWT]
        Service[Business Services]
        MyBatis[MyBatis Plus Mapper]
        Async[Async Task / RabbitMQ]
    end

    subgraph Infrastructure [基础设施]
        MySQL[(MySQL 8.0)]
        Redis[(Redis Cache)]
        COS[腾讯云 COS]
        BaiduAI[百度 OCR API]
    end

    UI --> HTTP
    UI --> WS_Client
    HTTP --> Security
    Security --> Controller
    Controller --> Service
    Service --> MyBatis
    MyBatis --> MySQL
    Service --> Redis
    Service --> COS
    Service --> BaiduAI
    WS_Client <--> Backend
```

## 分层设计和核心组件

### 前端分层
- **页面层 (`pages/`, `subpages/`)**: 处理业务展示和用户交互。
- **组件层 (`components/`)**: 可复用的 UI 单元。
- **接口层 (`api/`)**: 集中管理 API 调用（按业务模块拆分）。
- **工具层 (`utils/`)**: 提供 HTTP 请求、时间格式化、权限校验等通用功能。

### 后端分层
- **控制层 (`controller`)**: 处理 HTTP 请求，进行参数验证和响应封装。
- **业务层 (`service`)**: 核心业务逻辑处理，事务控制。
- **持久层 (`mapper`)**: 数据库交互，使用 MyBatis Plus 简化操作。
- **模型层 (`entity`, `dto`, `vo`)**: 数据模型定义，支持不同场景下的数据传递。

## 数据流向图 (以订单创建为例)

```mermaid
sequenceDiagram
    participant User as 用户 (小程序)
    participant HTTP as http.js
    participant Controller as OrderController
    participant Service as OrderService
    participant DB as MySQL

    User->>HTTP: 点击“提交订单”
    HTTP->>HTTP: 检查 Token 并添加 Header
    HTTP->>Controller: POST /api/order/create
    Controller->>Service: createOrder(dto)
    Service->>Service: 验证库存与价格
    Service->>DB: 插入 order_info 和 order_item
    DB-->>Service: 返回成功
    Service-->>Controller: 返回 OrderNo
    Controller-->>HTTP: 返回 200 OK (data: orderNo)
    HTTP-->>User: 跳转支付页面
```

## 异常处理策略
- **前端**:
    - 全局 `handleError` 拦截 HTTP 非 200 响应。
    - 针对 401 自动触发静默登录或跳转登录页。
    - 使用 `uni.showToast` 进行用户友好提示。
- **后端**:
    - 使用 `Result<T>` 统一响应格式。
    - 核心业务逻辑异常抛出自定义异常，由全局异常处理器捕获。
    - 日志记录详细错误堆栈（`logback-spring.xml`）。
