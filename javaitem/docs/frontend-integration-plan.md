# 前后端对接计划（联调整体方案）

## 目标
- 在不改后端真实接口的前提下，让前端“可登录、可看、可操作、可提交”，完成核心业务链路的端到端打通与验收。
- 输出明确的接口对接清单、步骤里程碑、验收标准与风险应对。

## 范围与优先级
- P0：认证鉴权（devLogin/validateToken）、用户资料（/user/profile）、商品新增与发布（/product/add、/product/{id}/publish）、店铺主页（/shop/{link}）、关注（/friend/follow/{id}）、兼容消息（/comm/msgList）
- P1：购物车/订单主链路（/cart、/order）、聊天 HTTP 辅助与 WS、商户进件（/merchant/onboard/*）
- P2：商品搜索/以图搜图、钱包/财务、管理后台、文件上传（需补依赖）

## 网关与鉴权约定
- BaseURL（本地）：http://localhost:9999/api
- 统一返回：Result<T>（success|code|message|data）
- 鉴权：除登录外，其他接口需携带 Authorization: Bearer <token>
- 本地直登：POST /auth/devLogin?openid=dev001&nickname=xxx 获取 token（仅开发环境）

## 里程碑与验收
### 里程碑 M1：认证与核心展示（D1）
- 接入 devLogin 与全局拦截器（401 自动重登，开发期启用）
- 打通：GET /user/profile、GET /shop/{link}
- 验收：页面可显示“我的资料”、“店铺主页”

### 里程碑 M2：商品可操作（D2）
- 打通：POST /product/add → 返回商品ID；POST /product/{id}/publish
- 验收：新建商品后可发布，店铺主页或卖家列表可见

### 里程碑 M3：关注与消息（D2）
- 打通：POST /friend/follow/{targetUserId}
- 接入：GET /comm/msgList?page=&size=&blurry=
- 验收：关注成功提示与消息列表分页可用

### 里程碑 M4：购物车与订单（本周内）
- 打通：/cart/add、/cart/list、/order/create、/order/{no}、/order/pay、/order/refund
- 验收：下单成功、详情可查、支付/退款请求可发（回调由后端处理）

### 里程碑 M5：聊天与进件（按需）
- 聊天 HTTP 辅助：GET /chat/message/new；WS：/ws/chat?token=xxx
- 进件：POST /merchant/onboard/apply、GET /merchant/onboard/status
- 验收：消息补偿与 WS 收发正常；进件能提交并查看状态

## 实施步骤
1) 前端 API 客户端：设置 baseURL 与请求/响应拦截器
   - 启动时（或首次 401）调用 /auth/devLogin 取 token（仅开发环境）
   - 给每个请求自动注入 Authorization 头
2) 接口对接按里程碑推进；每完成一个页面功能，提交：
   - 已接入接口路径 + 请求参数 + 简短动图/截图
   - 若展示页无数据，请附 Network 面板截图
3) 我方 backend 配合：
   - 打开对口 Service/Mapper 的 SQL/事务日志
   - 校验是否命中 ht_db、是否提交事务、是否有业务校验导致未写库

## 验收标准（对每个页面）
- 请求 URL/方法/参数与后端一致；携带 Authorization（登录后）
- Result 统一处理：success=true & code=200 → 正常；否则弹出 message
- 页面三态：加载态/成功态/失败态（带重试）
- 端到端链路：商品 add→publish→展示；订单 addCart→create→pay（可先模拟）；聊天 WS 连接与补偿

## 风险与应对
- 文件上传模块（Tika→commons-io 依赖缺失）
  - 规避：当前不接入上传；如需使用，我方补依赖并重启
- 接口与前端字段不一致
  - 以 Controller 实际定义为准；我方校对接口注释与返回体
- 401/403（token 问题）
  - 拦截器自动 devLogin 刷 token（仅开发环境）
- 数据不真实/未落库
  - 我方抓 SQL 与事务日志，定位校验失败或回滚原因

## 附：P0 接口对接清单
- 认证：POST /auth/devLogin、POST /auth/validateToken
- 用户：GET /user/profile
- 商品：POST /product/add、POST /product/{id}/publish
- 店铺：GET /shop/{link}
- 关注：POST /friend/follow/{targetUserId}
- 兼容消息：GET /comm/msgList?page=&size=&blurry=

## 需要前端提供/确认
- 店铺 link 的来源（路由参数/配置）
- P1 优先链路选择（购物车/订单 或 聊天 或 进件）

