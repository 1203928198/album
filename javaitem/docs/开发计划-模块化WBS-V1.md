# 开发计划-模块化WBS-V1（更新-2025-08-27）

## 支付模块-回调重试增强
- 已完成
  - 增加 PaymentRetryProperties.minBackoffMinutes/maxBackoffMinutes
  - Mapper XML 新增 PaymentCallbackMapper.xml.selectFailedCallbacksDynamic
  - Service.listFailedCallbacks 调整为使用动态退避，读取配置
  - 新增 PaymentCallbackRetryTaskTest、补充 PaymentCallbackIdempotentServiceImplTest
  - mvn test 全量通过

- 补充（已完成）
  - 抽象退避策略：BackoffStrategy(+Linear/Exponential) 与 BackoffStrategyResolver（按名称解析）
  - 新增退避策略：linear/exponential，可通过配置切换（payment.callback.retry.strategy）
  - 每日清理任务：PaymentCallbackCleanupTask，凌晨2:30执行（@Scheduled 已启用）
  - 管理端接口：/api/admin/payment/cleanup（POST）、/api/admin/payment/dead/list（GET）已提供
  - 管理端接口接入管理员鉴权：AdminPermissionUtil.checkAdminPermission(...)

  - 管理端分页与运维（已完成）
    - DTO：AdminCallbackQueryDTO（page/size/channel/callbackType/processResult/dead/startTime/endTime）
    - Mapper：PaymentCallbackMapper.pageAdmin/countAdmin + XML 动态SQL
    - Service：PaymentCallbackIdempotentService.pageAdmin/retryOnce/markDead/revive
    - Controller：/api/admin/payment/dead/page、/api/admin/payment/ops/retry/{id}、/api/admin/payment/ops/dead/{id}、/api/admin/payment/ops/revive/{id}、/api/admin/payment/cleanup
    - 鉴权：AdminPermissionUtil.checkAdminPermission 已接入




# 模块化开发计划（WBS & DoD）V1

> 依据项目规则（rules）与现有文档（接口文档、需求说明、商家进件状态机、聊天WS时序）及数据库脚本，制定自上而下的模块化开发计划，用于执行与验收。
>
> 总体实施路线图与里程碑请参考：docs/总体实施计划-V1.md

## 0. 总体规范（适用于所有模块）
- 架构：Controller -> Service -> Mapper -> DB，职责单一，严禁跨层
- 异常：BusinessException / ServiceException / DataAccessException + GlobalExceptionHandler
- 校验：@Validated + JSR-303；时间戳对外统一字符串格式
- DTO：入参/出参均使用DTO，禁止直接返回实体
- Mapper：MP单表优先，复杂查询XML；避免循环查询，优先批量
- 事务：仅在Service层；跨表写操作 @Transactional(rollbackFor = Exception.class)
- 日志：INFO关键链路、ERROR异常；脱敏处理
- 测试：单元测试覆盖率≥80%，MockMvc + Mapper层；每里程碑构建通过
- 文档：接口/数据库/更新说明同步 docs/

## 1. 里程碑与模块

### M1：账号/认证、文件、商品
1) 认证登录
- Controller：WxAuthController（补Swagger与单测）
- Service：WxAuthService（补异常/缓存/过期策略）
- Mapper：UserMapper（补必要查询）
- DTO：WxLoginRequest/WxLoginResponse
- 表：sys_user
- DoD：登录、token校验、最后登录时间/IP；单测通过

2) 文件上传（本地/COS）
- Controller：FileUploadController / LocalFileUploadController
- Service：FileUploadService / LocalFileUploadService
- 配置：CosConfig/LocalFileConfig
- DoD：类型/大小校验；单测覆盖异常场景

3) 商品基础
- Controller：ProductController（分页/搜索）
- Service：ProductService
- Mapper：ProductMapper（类目/状态索引查询）
- DTO：ProductRequest + ProductDTO（新增）
- 表：product_info/product_category/product_spec
- DoD：上/下架、我的商品、类目、关键词；单测通过

### M2：购物车/订单（✅ 已完成）
4) 购物车
- Controller：CartController（✅ 已完成）
- Service：CartService（✅ 已完成）
- Mapper：ShoppingCartMapper（✅ 已完成，XML分页）
- DTO：CartAddDTO/CartUpdateDTO/CartItemDTO（✅ 已完成）
- 表：shopping_cart
- DoD：添加/更新/删除/清空/列表；合并幂等；单测并发（✅ 已完成）

5) 订单
- Controller：OrderController（✅ 已完成）
- Service：OrderService（✅ 已完成）
- Mapper：OrderMapper（✅ 已完成，必要XML）
- DTO：OrderCreateDTO/OrderDetailDTO/OrderListQuery（✅ 已完成）
- 表：order_info
- DoD：库存/价格校验、订单号、状态流转基础；单测（✅ 已完成）

### M3：支付闭环与商家进件
6) 商家进件（完善）
- Controller：MerchantOnboardController
  - POST /merchant/onboard/apply（已）
  - GET /merchant/onboard/status（新增）
  - GET /merchant/onboard/detail（新增）
  - POST /merchant/onboard/resubmit（新增）
- Service：MerchantOnboardService（已扩展）
- Mapper：MerchantOnboardMapper + MerchantOnboardDetailMapper + MerchantAttachmentMapper + MerchantAccountMapper
- DTO：OnboardApplyDTO / OnboardStatusDTO / OnboardDetailDTO / OnboardResubmitDTO
- 表：merchant_onboard / merchant_onboard_detail / merchant_attachment / merchant_account
- DoD：状态机符合文档；出参时间字符串化；单测状态迁移/补件

7) 支付（进行中）
- Controller：OrderController(/order/pay) / PaymentNotifyController(/payment/notify/{channel})（已新增）
- Service：PaymentService（已新增）
- Mapper：TransactionRecordMapper（补）
- DTO：PayRequestDTO/PayResponseDTO/RefundDTO（已新增：PayRequestDTO/PayResponseDTO）
- 表：transaction_record（+ user_wallet 如需）
- DoD：预下单参数、回调验签、幂等；单测

### M4：聊天/信箱（✅ 已完成）
8) 聊天（持久化+未读+ACK/重连）
- WebSocket：WebSocketConfig（已）/ ChatController（STOMP入口 + 心跳 + 重连 + ACK）
- Controller：ChatHttpController（历史/会话/已读 + 未读数 + 重连补偿）
- Service：ChatService（发送、去重、未读、历史分页 + 重连补偿 + 批量已读 + ACK确认）
- Mapper：ChatSessionMapper/ChatMessageMapper（含XML）
- DTO：ChatSendDTO/ChatMessageDTO/ReadDTO
- 表：chat_session/chat_message/inbox_item/user_online_status
- DoD：符合《ACK/重连/未读数时序图》；单测：去重/补偿/统计（✅ 完成）

9) 信箱（✅ 新增完成）
- Controller：InboxController
- Service：InboxService
- Mapper：InboxMapper（XML统计查询）
- DTO：InboxItemDTO/InboxStatsDTO/InboxQueryDTO
- DoD：未读/列表/类型筛选，联动订单/聊天；单测（✅ 完成）

### M5：管理后台（✅ 已完成）
11) 管理后台
- Controller：Admin*（用户/商品/订单）（✅ 已完成）
- Service/Mapper：对应子模块（✅ 已完成）
- DoD：查询/管理/统计；权限校验（✅ 已完成）

### M6：钱包/商家管理
10) 钱包
- Controller：WalletController（完善）
- Service：WalletService（完善）
- Mapper：WalletAccountMapper/BankCardMapper/TransactionRecordMapper
- DTO：WithdrawRequestDTO/WalletOverviewDTO（完善）
- 表：wallet_account/bank_card/transaction_record
- DoD：金额分（整数）存储；提现状态机；单测

11) 管理后台
- Controller：Admin*（用户/商家/商品/订单/财务/配置）
- Service/Mapper：对应子模块
- DoD：查询/审核/统计；权限校验；导出（后置）

### M6：搜索/可观测性
12) 搜索与图片识别（占位）
- Controller：SearchController
- Service：SearchService（对接三方占位）
- DoD：关键词+以图搜图契约

13) 可观测性与告警
- 接入 springdoc-openapi（Swagger）
- 错误监控占位；链路日志完善

## 2. 执行节奏（迭代拆分）
- 迭代1（已完成）：M3.6 商家进件完善 + 单测；接入 Swagger
- 迭代2（已完成）：M2 购物车+订单落地；单元测试覆盖（✅ 完全完成）
- 迭代3（已完成）：M5 管理后台基础功能（用户/商品/订单管理）（✅ 完全完成）
- 迭代4（已完成）：M4.8 聊天持久化（消息/会话/未读/ACK/重连）+ 信箱模块 + 单测（✅ 完全完成）
- 迭代5（进行中）：M3.7 支付闭环（预下单/回调/幂等/失败重试/治理接口）
- 迭代6（计划中）：M6 钱包与商家管理完善
- 迭代7（计划中）：搜索与以图搜图（关键词/图片特征/余弦相似度），OpenAPI 错误示例与错误码对齐

### 2.1 周级里程碑（V1）
- W1（本周）：
  - 目标：构建稳定化（Windows）+ 支付闭环最小可用集
  - 工作：
    - 构建：清理占用/跳过 repackage 指引；一次稳定构建验证（仍受 Windows 文件锁影响，保留问题）
    - 支付：预下单成功/失败/越权/无进件回退用例；回调验签（已补坏签名/状态忽略）；幂等并发（已补并发单测与E2E并发用例）；失败重试任务；管理端治理接口鉴权（已有MVC测试）
  - 交付：docs/现状与缺口清单-V1.md 勾选W1项，docs/进度.md 记录构建/测试结果，Swagger 错误示例补充（待办）
  - 验收：端到端联调通过；新增代码测试覆盖≥80%
  - 负责人：待指派
- W2（下周）：
  - 目标：搜索模块（关键词/以图搜图）+ OpenAPI 错误示例完善
  - 工作：明确 DTO 契约；ImageSearchService（本地特征+余弦相似度）实现；Controller/Service 单测
  - 交付：docs/api/product.md 示例与限制；Swagger 错误示例
  - 验收：联调通过；新增测试覆盖≥80%
  - 负责人：待指派
- W3：
  - 目标：幂等/限流联测 + 性能与索引回归
  - 工作：测试环境开启特性，断言409/429；执行聊天/订单/支付关键SQL索引与分页回归
  - 交付：观测与压测最小脚本、索引校验说明（docs/sql/）
  - 验收：断言通过；性能指标达标
  - 负责人：待指派
- W4：
  - 目标：安全与审计完善 + 运维交付
  - 工作：敏感操作审计、管理端权限巡检；打包/部署/密钥管理与 CI 方案文档
  - 交付：docs/CI-方案-V1.md、运维交付清单
  - 验收：构建与部署流程跑通（文档级验证）
  - 负责人：待指派

## 3. DoD（Definition of Done）
- 代码：Controller/Service/Mapper/DTO/异常/日志齐备
- 文档：接口/数据库/更新说明同步至 docs（含：总体实施计划、现状与缺口、WBS、进度、CI方案）
- 测试：覆盖率≥80%，关键路径必测
- 安全：入参校验、幂等、限流（如需）
- 构建：mvn -q -DskipTests package 通过

## 4. 风险与应对
- 支付/服务商联调：字段/签名/验签不确定 -> 先做模拟器&Mock测试，待文档确定后切换
- WS 规模与性能：连接数/补偿重试 -> 引入限流与监控指标，关键查询加索引
- 数据一致性：订单与钱包事务 -> 分阶段采用本地事务 + 幂等键；后续引入可靠消息

## 5. 变更记录
- V1：首版WBS与DoD，纳入已存在模块与已落地改动（进件接口、WS基线）

- V1.1：测试基线修复：引入 mockito-inline（test），修复 Inbox/Chat/Wallet/AdminUser/Permission 全量测试，mvn test 通过（2025-08-26）

- V1.2：支付模块对齐接口文档与支付流程梳理（2025-08-26）
  - PaymentRequestDTO：scene 字段替换 payScene（与文档一致）
  - PaymentResponseDTO：返回字段 package 通过 @JsonProperty("package") 输出
  - PayServiceImpl：
    - 集成 MerchantAccountMapper 获取商户号；未进件回退平台商户号
    - 修正 OrderInfo 字段更新（去除不存在字段）
    - 预下单、回调幂等、签名验证保持占位实现
  - InboxController：移除 var 关键字以兼容 JDK 版本
  - 构建：mvn -DskipTests package 通过

- V1.3：支付验签与回调重试完善（2025-08-26）
  - PaymentSignatureServiceImpl：实现 SHA256withRSA 签名/验签（微信V3/支付宝RSA2），PEM 公私钥加载
  - PaymentCallbackRetryTask：新增，@Scheduled 每分钟重试失败回调；主应用启用 @EnableScheduling
  - PaymentServiceImpl：在 pay() 增加订单归属校验，单测修复通过
  - 测试：mvn test 全量通过


- V1.4：支付签名单测完善与失败回调重试落地（2025-08-27）
  - PaymentSignatureServiceImplTest：运行时生成RSA密钥对，覆盖微信/支付宝签名与验签、时间戳过期用例
  - PaymentCallbackIdempotentService：新增 listFailedCallbacks(limit) 提供给定时任务
  - PaymentCallbackRetryTask：按回调类型分派至 PayService，并回写处理结果（避免循环依赖）
  - 构建：mvn -q -DskipITs test 全量通过

- V1.5：管理端支付运维接口MVC单测与构建通过（2025-08-27）
  - 新增 PaymentAdminControllerMvcTest（standaloneSetup，避免容器加载冲突）
  - 修复 PaymentCallbackIdempotentServiceImplTest Mockito 匹配器误用
  - 构建：mvn -q -DskipITs test 全量通过

- V1.6：支付模块-预下单与退款集成测试完善与 Swagger 字段说明（2025-08-27）
  - 集成测试：
    - 增加退款失败/金额非法/越权等异常路径用例（已完成部分）
    - 增加预下单失败（签名异常、参数缺失）等用例（已完成部分）
    - 增加幂等冲突(409)与限流(429)的负路径用例（已完成）
  - OpenAPI 细化：
    - 为控制器方法增加 @Operation 的详细说明与 @ApiResponse 示例（进行中）
    - 为错误码与业务异常补充统一响应示例（进行中）
  - 接口幂等与限流：
    - 对 /payment/create、/payment/refund 增加幂等键与频控策略的单测（进行中）
  - 定时任务与回调链路的集成测试：
    - 构造失败回调列表->重试->成功的端到端验证（计划）
  - 文档与进度同步：
    - 在 docs/进度.md、docs/开发计划-模块化WBS-V1.md 中补充本次改动记录（持续更新）
  - 联调准备：
    - 整理“支付闭环联调检查清单”（已完成首版）

- V1.6：支付模块-预下单与退款集成测试完善与 Swagger 字段说明（2025-08-27）
  - 集成测试：
    - 增加退款失败/金额非法/越权等异常路径用例（计划）
    - 增加预下单失败（签名异常、参数缺失）等用例（计划）
  - OpenAPI 细化：
    - 为控制器方法增加 @Operation 的详细说明与 @ApiResponse 示例（计划）
    - 为错误码与业务异常补充统一响应示例（计划）
  - 接口幂等与限流：
    - 对 /payment/create、/payment/refund 增加幂等键与频控策略的单测（计划）
  - 定时任务与回调链路的集成测试：
    - 构造失败回调列表->重试->成功的端到端验证（计划）
  - 文档与进度同步：
    - 在 docs/进度.md、docs/开发计划-模块化WBS-V1.md 中补充本次改动记录（持续更新）
  - 联调准备：
    - 整理“支付闭环联调检查清单”（计划）


- V1.7：认证登录模块文档完善与对齐（2025-08-28）
  - docs/api/auth.md：补充 /auth/validateToken、/auth/refreshToken、/auth/logout
  - docs/api/接口清单-v1.md：认证章节新增 Token 校验/刷新/退出与 /user/view-mode
  - func.md：新增“Controller层（认证）”小节，列出 WxAuthController 与 UserViewModeController
  - 说明：仅文档对齐，未修改业务代码；便于前端联调与测试覆盖

### M5：用户偏好（视图切换）
- 表结构：sys_user_pref（✅ 已创建）
- 接口：
  - POST /user/view-mode（✅ 已实现）
  - GET /user/view-mode（✅ 已实现）
  - /auth/wxLogin 登录响应携带 viewMode（✅ 已对接）
- 文档：docs/api/auth.md（✅ 已更新返回示例）
- DoD：前端默认视图以 viewMode 控制；切换后可实时生效（✅ 已完成后端）


