## 支付模块更新（2025-08-27-续）
- 配置
  - PaymentRetryProperties：外部化配置 payment.callback.retry.maxTimes（默认5）、batchLimit（默认50）
- Mapper 层
  - PaymentCallbackMapper：新增 deleteExpiredCallbacks(days)
- Service 层
  - PaymentCallbackIdempotentServiceImpl：使用配置化的 maxTimes，自增失败重试计数；实现 cleanupExpiredCallbacks(days)
- 定时任务
  - PaymentCallbackRetryTask：支持按配置 batchLimit 扫描失败回调
- 单测
  - PaymentCallbackIdempotentServiceImplTest：覆盖成功/失败路径与清理过期回调
  - PaymentCallbackRetryTaskTest：覆盖成功与失败重试的回写逻辑
- 退避参数化（2025-08-27-补充）
  - 配置：PaymentRetryProperties 新增 minBackoffMinutes（默认1）、maxBackoffMinutes（默认10）
  - Mapper XML：新增 src/main/resources/mapper/PaymentCallbackMapper.xml 的 selectFailedCallbacksDynamic(limit,minBackoff,maxBackoff)
  - Mapper 接口：新增 selectFailedCallbacksDynamic(...) 方法签名
  - Service：listFailedCallbacks 改为调用动态退避查询，读取配置生成条件
  - 测试：PaymentCallbackIdempotentServiceImplTest 增加用例校验动态退避入参
  - 策略：支持 linear / exponential 两种退避策略（配置：payment.callback.retry.strategy）
  - 清理：增加 cleanupRetentionDays 配置与每日清理任务 PaymentCallbackCleanupTask（2:30）
  - 管理端API：/api/admin/payment/cleanup（手动清理）、/api/admin/payment/dead/list（查询死信）
  - 策略抽象：BackoffStrategy 接口（linear/exponential）与 BackoffStrategyResolver（按名称解析，默认linear）
  - 鉴权：管理端接口统一接入 AdminPermissionUtil.checkAdminPermission
  - 管理端分页与运维（2025-08-27-新增）
    - DTO：AdminCallbackQueryDTO（page/size/channel/callbackType/processResult/dead/startTime/endTime）
    - Mapper：PaymentCallbackMapper.pageAdmin/countAdmin + XML 动态SQL
    - Service：PaymentCallbackIdempotentService.pageAdmin/retryOnce/markDead/revive
    - Controller：
      - POST /api/admin/payment/dead/page（分页查询，支持筛选）
      - POST /api/admin/payment/ops/retry/{id}（手动重试一次，仅标记）
      - POST /api/admin/payment/ops/dead/{id}（标记为死信）
      - POST /api/admin/payment/ops/revive/{id}（恢复为可重试）
    - 单测：PaymentAdminControllerMvcTest 覆盖 cleanup、dead/list、dead/page、ops/retry|dead|revive 路由与鉴权






# 项目功能清单

## Service层 (src/main/java/com/example/ht/service)
- **UserService** - 用户业务服务（根据用户名查找用户、用户注册）
- **WxAuthService** - 微信登录服务（微信登录、token验证、token刷新）
- **ProductService** - 商品业务服务（添加商品、更新商品、删除商品、根据ID查询商品、根据用户ID查询商品列表、根据分类查询商品列表）
- **FileUploadService** - 文件上传服务（单个文件上传、批量文件上传）
- **LocalFileUploadService** - 本地文件上传服务（本地文件上传）
- **WalletService** - 钱包服务（获取钱包概览、获取交易记录、充值申请、提现申请、银行卡管理）
- **CartService** - 购物车服务（添加商品到购物车、获取购物车列表、更新购物车项数量、移除购物车项、清空购物车、获取购物车数量）
- **OrderService** - 订单服务（创建订单、查询订单详情、分页查询订单列表、取消订单、确认收货、发货、申请退款、统计订单数量）

## Service实现类 (src/main/java/com/example/ht/service/impl)
- **UserServiceImpl** - 用户服务实现（继承ServiceImpl<UserMapper, User>，实现用户查找和注册功能）
- **WxAuthServiceImpl** - 微信登录服务实现（调用微信接口获取openid、JWT token生成和验证）
- **ProductServiceImpl** - 商品服务实现（商品CRUD操作、商品搜索、以图搜图功能、图片特征识别）
- **WalletServiceImpl** - 钱包服务实现（钱包余额管理、交易记录查询、进件状态校验）
- **CartServiceImpl** - 购物车服务实现（商品验证、库存检查、购物车项合并、批量查询商品信息）
- **OrderServiceImpl** - 订单服务实现（订单创建流程、库存扣减、价格验证、状态流转、权限校验）

## Mapper层 (src/main/java/com/example/ht/mapper)
- **UserMapper** - 用户数据访问（继承BaseMapper<User>）
- **ProductMapper** - 商品数据访问（继承BaseMapper<Product>）
- **BankCardMapper** - 银行卡数据访问（继承BaseMapper<BankCard>）
- **TransactionRecordMapper** - 交易记录数据访问（继承BaseMapper<TransactionRecord>）
- **WalletAccountMapper** - 钱包账户数据访问（继承BaseMapper<WalletAccount>）
- **ShoppingCartMapper** - 购物车数据访问（继承BaseMapper<ShoppingCart>，包含根据用户ID查询、根据用户和商品查询、清空用户购物车）
- **OrderInfoMapper** - 订单数据访问（继承BaseMapper<OrderInfo>，包含根据订单号查询、分页查询买家/卖家订单、统计订单数量）

## 商家进件模块 (src/main/java/com/example/ht/onboard)
### Service层
- **MerchantOnboardService** - 商家进件服务（申请进件、查询状态、查询详情、重新提交）

### Service实现类
- **MerchantOnboardServiceImpl** - 商家进件服务实现（进件申请流程、状态管理、JSON明细存储）

### Mapper层
- **MerchantOnboardMapper** - 进件主表数据访问（继承BaseMapper<MerchantOnboard>）
- **MerchantOnboardDetailMapper** - 进件明细数据访问（继承BaseMapper<MerchantOnboardDetail>）
- **MerchantAttachmentMapper** - 进件附件数据访问（继承BaseMapper<MerchantAttachment>）
- **MerchantAccountMapper** - 商户账户数据访问（继承BaseMapper<MerchantAccount>）

## 聊天模块 (src/main/java/com/example/ht/chat) - 持久化增强版
### Service层
- **ChatService** - 聊天服务（发送消息、历史消息查询、会话列表、已读状态、重连补偿、未读数统计）

### Service实现类
- **ChatServiceImpl** - 聊天服务实现（消息发送、去重、分页查询、未读数维护、重连补偿、批量已读、ACK确认）

### Mapper层
- **ChatMessageMapper** - 聊天消息数据访问（继承BaseMapper<ChatMessage>，支持复杂查询）
- **ChatSessionMapper** - 聊天会话数据访问（继承BaseMapper<ChatSession>，会话管理和未读数维护）

### Controller层
- **ChatHttpController** - 聊天HTTP接口（历史查询、会话列表、已读回执、未读数查询、重连补偿、批量已读）

### WebSocket增强
- **ChatController** - 聊天WebSocket控制器（STOMP消息处理、ACK确认、心跳检测、重连补偿、在线状态）
- **UserHandshakeHandler** - 用户握手处理器
- **WebSocketConfig** - WebSocket配置类

### DTO类
- **ChatSendDTO** - 聊天发送DTO
- **ChatMessageDTO** - 聊天消息DTO
- **ChatSessionDTO** - 聊天会话DTO
- **ReadDTO** - 已读回执DTO

### 新增功能特性
- 消息持久化存储和去重机制
- 未读数实时维护和统计
- 重连补偿机制（获取离线期间新消息）
- WebSocket心跳检测和在线状态管理
- ACK消息确认机制
- 批量标记已读功能
- 游标分页历史消息查询
- 会话管理和排序

## 店铺模块 (src/main/java/com/example/ht/shop)
### Service层
- **ShopService** - 店铺服务（根据链接获取店铺主页、获取我的店铺主页）

### Service实现类
- **ShopServiceImpl** - 店铺服务实现（店铺信息查询、权限判断、DTO转换）

### Mapper层
- **ShopInfoMapper** - 店铺信息数据访问（继承BaseMapper<ShopInfo>，包含根据链接查询方法）


### Service扩展（Shop）
- ShopService - 新增：
  - PageList<ShopProductDTO> products(Long shopId, int page, int size, String sort, String kw)
  - void update(Long currentUserId, String shopName, String shopLogo, String shopDesc, List<String> banner, String theme, List<Long> recommendProductIds)
  - void updateStatus(Long currentUserId, Integer status)

### Mapper层（新增）
- ShopRecommendProductMapper - 店铺推荐商品关系（继承BaseMapper<ShopRecommendProduct>）

### Entity（新增）
- ShopRecommendProduct - 店铺推荐商品关系表实体

## 枚举类 (src/main/java/com/example/ht/common)
- **ErrorCode** - 错误码枚举（业务错误码定义）

## 工具类 (src/main/java/com/example/ht/util)
- **JwtUtil** - JWT工具类（token生成、解析、验证）
- **FileUploadUtil** - 文件上传工具类
- **LocalFileUploadUtil** - 本地文件上传工具类

## 安全模块 (src/main/java/com/example/ht/security)
- **SecurityUserUtil** - 安全用户工具类（获取当前用户ID）
- **CustomUserDetailsService** - 自定义用户详情服务
- **JwtAuthenticationFilter** - JWT认证过滤器
- **JwtAuthenticationEntryPoint** - JWT认证入口点

## 配置类 (src/main/java/com/example/ht/config)
- **CosConfig** - 阿里云COS配置
- **LocalFileConfig** - 本地文件配置
- **MybatisPlusConfig** - MyBatis Plus配置
- **OpenApiConfig** - OpenAPI配置
- **RabbitMQConfig** - RabbitMQ配置
- **RedisConfig** - Redis配置
- **SimpleSecurityConfig** - 简单安全配置
- **StaticResourceConfig** - 静态资源配置
- **WxConfig** - 微信配置

## WebSocket模块 (src/main/java/com/example/ht/websocket)
- **ChatController** - 聊天WebSocket控制器（STOMP消息处理）
- **UserHandshakeHandler** - 用户握手处理器
- **WebSocketConfig** - WebSocket配置类



  ### Controller层（认证与兼容层）
  - WxAuthController（/auth）
    - POST /auth/wxLogin（微信登录，返回token与用户信息，附带 viewMode）
    - POST /auth/validateToken（校验当前Token是否有效，从 Authorization: Bearer {token} header 中获取）
    - POST /auth/refreshToken（刷新Token，使用当前有效token获取新token）
    - POST /auth/logout（退出登录，将Token加入黑名单，按开关可选启用）
  - UserViewModeController（/user）
    - GET /user/view-mode（获取当前登录用户视图偏好：buy|sell，需要鉴权）
    - POST /user/view-mode（切换视图偏好，body: {"mode":"buy|sell"}，需要鉴权）
  - CommAuthCompatController（/commAuth）
    - POST /commAuth/login（兼容登录：支持 code 或 username/password，返回 {token, user:{commUser}} 结构）
    - GET /commAuth/info（兼容获取资料：返回 {commUser}）
    - POST /commAuth/updateProfile（兼容更新资料：nickname、avatarName、avatarUrl、phone）
  - CommCompatController（/comm）
    - GET /comm/follow（兼容关注列表 → /friend/following，支持 blurry→keyword）
    - GET /comm/follow/followed（兼容粉丝列表 → /friend/followers）
    - GET /comm/msgList（兼容信箱 → /inbox/list，出参 content/totalElements 兼容）
  - 兼容层测试覆盖（新增）
    - CommAuthCompatControllerWebMvcTest：登录（code/密码）、info、updateProfile、未登录401（业务码）
    - CommCompatControllerWebMvcTest：/comm/follow、/comm/follow/followed、/comm/msgList（返回 content/totalElements）
    - InboxControllerWebMvcTest：/inbox/list、/stats、/unread/count、/mark-read、/delete、/system-notification、/announcement


## 新增功能（2024-01-XX）
- **CartService** - 购物车服务（添加商品到购物车、获取购物车列表、更新购物车项数量、移除购物车项、清空购物车、获取购物车数量）
- **OrderService** - 订单服务（创建订单、查询订单详情、分页查询订单列表、取消订单、确认收货、发货、申请退款、统计订单数量）

## Service实现类（新增）
- **CartServiceImpl** - 购物车服务实现（商品验证、库存检查、购物车项合并、批量查询商品信息）
- **OrderServiceImpl** - 订单服务实现（订单创建流程、库存扣减、价格验证、状态流转、权限校验）

## Mapper层（新增）
- **ShoppingCartMapper** - 购物车数据访问（继承BaseMapper<ShoppingCart>，包含根据用户ID查询、根据用户和商品查询、清空用户购物车）
- **OrderInfoMapper** - 订单数据访问（继承BaseMapper<OrderInfo>，包含根据订单号查询、分页查询买家/卖家订单、统计订单数量）

## Entity实体类（新增）
- **ShoppingCart** - 购物车实体（对应shopping_cart表）
- **OrderInfo** - 订单实体（对应order_info表）

## DTO类（新增）
- **CartAddDTO** - 购物车添加DTO
- **CartUpdateDTO** - 购物车更新DTO
- **CartRemoveDTO** - 购物车移除DTO
- **CartItemDTO** - 购物车项DTO（包含商品信息）
- **OrderCreateDTO** - 订单创建DTO
- **OrderDetailDTO** - 订单详情DTO
- **OrderListQueryDTO** - 订单列表查询DTO
- **OrderCreateResponseDTO** - 订单创建响应DTO
- **OrderRefundDTO** - 订单退款DTO（Controller 接收 JSON：orderNo、reason、amount）

## Controller层（新增）
- **CartController** - 购物车控制器（购物车增删改查、数量统计）
- **OrderController** - 订单控制器（订单创建、查询、状态操作、退款申请；/order/refund 接收 JSON Body: {orderNo,reason,amount}）

## Mapper XML文件（新增）
- **ShoppingCartMapper.xml** - 购物车复杂查询SQL
- **OrderInfoMapper.xml** - 订单复杂查询SQL
- **InboxMapper.xml** - 信箱统计查询和批量操作SQL

## 数据库表结构（新增）
- **chat_session** - 聊天会话表（会话管理、未读数维护）
- **chat_message** - 聊天消息表（消息持久化、ACK支持）
- **inbox_item** - 信箱消息表（多类型消息、优先级、过期机制）
- **user_online_status** - 用户在线状态表（WebSocket连接管理）

## 待实现功能
- **PaymentService** - 支付服务（预下单、回调处理、退款）

## 单元测试（新增）
- **CartServiceTest** - 购物车服务单元测试（覆盖率≥80%）

## 支付模块（新增）
### Service层
- PaymentService - 支付服务（预下单、回调处理）
- PayService - 支付服务（预下单、查询、回调、退款、关闭过期订单、验签）

### Service实现
- PaymentServiceImpl - 校验订单与商家进件（APPROVED），生成预付单参数，处理回调并更新订单状态/payTime
- PayServiceImpl - 与接口文档对齐：入参字段 scene（替代 payScene）、返回字段 package（小程序预付单参数）；集成商户号查询（MerchantAccountMapper），未进件时回退平台商户号；幂等处理与状态更新

### Controller层
- OrderController - 新增 /order/pay 接口
- PaymentNotifyController - 新增 /payment/notify/{channel} 回调入口（不鉴权）
- PayController - /payment/create|/payment/query 等支付辅助接口

### 配置
- PayConfig - 支付配置（mchNo、apiKey）

### DTO 对齐
- PaymentRequestDTO：字段 scene 对齐接口文档（原 payScene）
- PaymentResponseDTO：字段 package 对齐接口文档（使用 @JsonProperty("package")）

### 验签与回调
- PaymentSignatureServiceImpl：实现 SHA256withRSA 签名/验签（微信V3/支付宝RSA2），加载 PEM 公私钥
- PaymentCallbackIdempotentService：记录回调、幂等校验、更新处理结果、失败重试、过期清理
- PaymentCallbackRetryTask：@Scheduled(cron = "0 0/1 * * * ?") 每分钟重试失败回调
- HtBackendApplication：启用 @EnableScheduling

- **OrderServiceTest** - 订单服务单元测试（覆盖率≥80%）

## 信箱模块 (src/main/java/com/example/ht/inbox) - 新增
### Service层
- **InboxService** - 信箱服务（消息查询、已读管理、消息创建、统计分析、过期清理）

### Service实现类
- **InboxServiceImpl** - 信箱服务实现（分页查询、批量操作、多类型消息创建、统计聚合）

### Mapper层
- **InboxMapper** - 信箱数据访问（继承BaseMapper<InboxItem>，包含统计查询、批量操作、过期清理）

### Controller层
- **InboxController** - 信箱控制器（消息列表、统计信息、已读管理、消息删除、系统通知创建）

### Entity实体类
- **InboxItem** - 信箱消息实体（对应inbox_item表）

### DTO类
- **InboxItemDTO** - 信箱消息DTO（包含类型文本、优先级文本、时间格式化）
- **InboxQueryDTO** - 信箱查询DTO（支持多条件筛选、分页排序）
- **InboxStatsDTO** - 信箱统计DTO（总数、未读数、分类统计）
- **MarkReadDTO** - 标记已读DTO
- **DeleteItemDTO** - 删除消息DTO

### 转换工具
- **InboxConvert** - 信箱数据转换工具（实体与DTO转换、时间格式化、文本映射）

### 功能特性
- 多类型消息支持（系统通知、订单消息、聊天消息、官方公告）
- 优先级管理（普通、重要、紧急）
- 已读状态管理和批量操作
- 分页查询和多条件筛选
- 统计分析（总数、未读数、分类统计）
- 消息过期机制和自动清理
- 关联数据支持（订单ID、会话ID等）
- 扩展数据字段（JSON格式存储）

## 新增管理后台功能（2024-01-XX）
### Service层（新增）
- **AdminUserService** - 管理后台用户管理服务（用户列表查询、状态管理、用户统计、注册趋势分析）
- **AdminProductService** - 管理后台商品管理服务（商品列表查询、状态管理、商品统计、分类统计）
- **AdminOrderService** - 管理后台订单管理服务（订单列表查询、状态处理、订单统计、趋势分析）
- **AdminMerchantService** - 管理后台商家管理服务（商家列表查询、审核管理、商家统计、进件趋势）
- **AdminStatisticsService** - 管理后台系统统计服务（系统概览、完整统计、运营数据、实时数据、增长趋势）

### Service实现类（新增）
- **AdminUserServiceImpl** - 管理后台用户管理实现（用户分页查询、状态更新、权限校验、统计分析）
- **AdminProductServiceImpl** - 管理后台商品管理实现（商品分页查询、状态更新、删除管理、统计分析）
- **AdminOrderServiceImpl** - 管理后台订单管理实现（订单分页查询、强制状态变更、趋势分析）
- **AdminMerchantServiceImpl** - 管理后台商家管理实现（商家分页查询、审核管理、状态统计、进件趋势）
- **AdminStatisticsServiceImpl** - 管理后台系统统计实现（数据聚合、趋势分析、实时统计、增长计算）

### Controller层（新增）
- **AdminUserController** - 管理后台用户管理控制器（用户CRUD、状态管理、统计查询）
- **AdminProductController** - 管理后台商品管理控制器（商品CRUD、状态管理、统计查询）
- **AdminOrderController** - 管理后台订单管理控制器（订单查询、状态处理、统计分析）
- **AdminMerchantController** - 管理后台商家管理控制器（商家查询、审核管理、统计分析）
- **AdminStatisticsController** - 管理后台系统统计控制器（系统概览、完整统计、运营数据、实时数据）

### DTO类（新增）
- **AdminUserDTO** - 管理后台用户信息DTO（包含用户基础信息、状态文本、统计数据）
- **AdminUserQueryDTO** - 管理后台用户查询DTO（支持关键词搜索、多条件筛选、分页排序）
- **AdminUserUpdateDTO** - 管理后台用户更新DTO（状态更新、操作原因记录）
- **AdminProductDTO** - 管理后台商品信息DTO（包含商品详情、创建者信息、状态文本）
- **AdminProductQueryDTO** - 管理后台商品查询DTO（支持多维度筛选、价格范围、库存状态）
- **AdminProductUpdateDTO** - 管理后台商品更新DTO（状态更新、操作记录）
- **AdminOrderDTO** - 管理后台订单信息DTO（包含订单详情、买卖家信息、状态文本）
- **AdminOrderQueryDTO** - 管理后台订单查询DTO（支持订单号搜索、状态筛选、金额范围）
- **AdminMerchantDTO** - 管理后台商家信息DTO（包含商家进件信息、用户信息、状态文本）
- **AdminMerchantQueryDTO** - 管理后台商家查询DTO（支持申请单号搜索、状态筛选、地区筛选）
- **AdminMerchantUpdateDTO** - 管理后台商家更新DTO（审核状态、拒绝原因）
- **AdminStatisticsDTO** - 管理后台系统统计DTO（包含用户、商品、订单、商家全部统计数据）
- **ProductSearchQueryDTO** - 商品搜索请求DTO（支持关键词、分类、价格筛选、排序等）
- **ProductSearchResultDTO** - 商品搜索结果DTO（包含商品信息、卖家信息、相关性评分）
- **ProductImageSearchDTO** - 以图搜图请求DTO（支持图片上传、筛选条件、相似度阈值）

### 单元测试（新增）
- **AdminUserServiceTest** - 管理后台用户服务单元测试（覆盖率≥80%）
- **ProductControllerSearchTest** - 商品搜索控制器单元测试（覆盖关键词搜索、以图搜图功能）
- **ProductServiceSearchTest** - 商品搜索服务单元测试（覆盖搜索逻辑、筛选功能）
- **ImageSearchServiceTest** - 图片搜索服务单元测试（覆盖图片验证、特征提取）

## 商品搜索功能模块（新增 2024-01-XX）
### Service层
- **ImageSearchService** - 图片搜索服务（图片特征提取、相似度计算、图片验证）

### Service实现类
- **ImageSearchServiceImpl** - 图片搜索服务实现（AI图像识别基础架构、特征向量处理、余弦相似度计算）

### Controller层
- **ProductController** - 商品控制器（新增搜索接口）
  - GET /product/search - 关键词搜索商品（支持多维度筛选、排序）
  - POST /product/searchByImage - 以图搜图（支持图片上传、相似度匹配）

### 功能特性
- 关键词搜索（商品名称、描述、条码、商品编码）
- 多维度筛选（分类、价格范围、库存状态、地区）
- 灵活排序（价格、名称、创建时间、相关性）
- 以图搜图（图片特征提取、相似度评分、文件格式验证）
- 分页查询（支持传统分页和游标分页）
- 结果优化（相关性评分、卖家信息、首图显示）

### 技术实现
- MyBatis-Plus 动态查询构建
- 图片特征向量处理（128维特征）
- 余弦相似度计算算法
- 文件格式验证和大小限制
- 单元测试覆盖（Controller、Service、图片处理）

### 扩展性设计
- 支持接入第三方AI图像识别服务
- 特征向量缓存和持久化存储
- 向量数据库集成（如Milvus、Pinecone）
- 搜索结果缓存和优化
- 相似度阈值动态调整
- 搜索日志和统计分析
- **AdminPermissionUtilTest** - 管理员权限验证工具单元测试（覆盖率≥80%）
- **AdminStatisticsServiceTest** - 管理后台系统统计服务单元测试（覆盖率≥80%）

### 工具类（新增）
- **AdminPermissionUtil** - 管理员权限验证工具（权限校验、角色验证、状态检查）

### 注解（新增）
- **@AdminRequired** - 管理员权限验证注解（方法级权限控制）



## 公共组件（新增，2025-08-27）
### 注解
- **Idempotent**（com.example.ht.common.idempotency.Idempotent）- 接口幂等控制（windowSeconds、key），默认通过 feature.idempotent.enabled 开关控制启用
- **RateLimit**（com.example.ht.common.ratelimit.RateLimit）- 简单令牌桶限流（permitsPerSecond、burst、key），默认通过 feature.ratelimit.enabled 开关控制启用

### 拦截器
- **IdempotentInterceptor**（com.example.ht.common.idempotency.IdempotentInterceptor）- 方法级注解的幂等窗口校验（内存Map，测试用途）
- **RateLimitInterceptor**（com.example.ht.common.ratelimit.RateLimitInterceptor）- 方法级注解的限流校验（内存令牌桶，测试用途）

### WebMvc 注册
- **WebMvcConfig** - 通过 ObjectProvider 可选注入拦截器，并在 /payment/** 路由上按需注册

### 配置
- application.yml
  - feature.idempotent.enabled=false（默认关闭）
  - feature.ratelimit.enabled=false（默认关闭）

### 测试
- PayControllerSpringMvcToggleIT：在 @SpringBootTest 环境启用 feature.* 开关，验证 /payment/create 幂等409 与 /payment/refund 限流429
- PayControllerMvcToggleTest：standalone MockMvc 下的错误码结构校验（不依赖拦截器注册）

## 支付模块更新（2025-08-27）
- Service层
  - PaymentSignatureServiceImpl：支持 SHA256withRSA 签名/验签（微信V3/支付宝RSA2），密钥来源优先级：DB->application配置->环境变量
  - PaymentCallbackIdempotentService：新增 listFailedCallbacks(int limit) 方法，用于失败回调重试任务
- 任务与调度
  - PaymentCallbackRetryTask：每分钟扫描失败回调，调用 PayService 分类型重试并回写结果
- 单元测试
  - PaymentSignatureServiceImplTest：运行时生成RSA密钥对，覆盖支付宝/微信签名与验签、时间戳过期场景；mvn test 通过

- 数据表与实体
  - payment_callback 表新增字段：retry_count、last_retry_time、dead；实体 PaymentCallback 同步
- Mapper 层
  - PaymentCallbackMapper：selectFailedCallbacks 增加退避与 dead 条件；新增 deleteExpiredCallbacks(days)、incrementRetryOnFailure(...)
- Service 层
  - PaymentCallbackIdempotentServiceImpl：失败时自增重试计数并按阈值标记 dead；实现 cleanupExpiredCallbacks(days)
- 测试
  - PaymentCallbackIdempotentServiceImplTest：覆盖成功/失败路径与清理过期回调
