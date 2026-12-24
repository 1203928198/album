# 手机号搜索结果迁移与账号隐私开关（2026-11-02）

## 功能及部署

前端手机号匹配结果从搜索输入页迁至二级搜索结果页；“我的设置”新增“隐私设置”分组，包含“允许他人通过手机号搜索关注我”。默认保持现有允许搜索行为，关闭后手机号精确查询不返回该账号。已建立的关注关系不变。

需要部署本轮后端代码及前端构建。**无需数据库迁移或新增字段**：复用现有 `user_settings`，设置类型为 `privacy`，设置键为 `allowPhoneSearch`，值为 `true` 或 `false`，归属登录用户的 user_id。没有设置记录时默认允许；未知设置值按不允许处理。

新增源文件：

- `user/controller/PhoneSearchPrivacyController.java`
- `user/service/PhoneSearchPrivacyService.java`

修改 `user/service/PhoneFriendSearchService.java`，对匹配用户读取上述设置后再返回公开资料。默认开启、关闭、重新开启均实时回表，不缓存手机号结果或隐私值。

## 接口

以下为控制器路径，前端 HTTP 封装仍按原环境配置添加 API 基础路径。

| 方法 | 路径 | 含义 |
|---|---|---|
| GET | `/user/settings/phone-search` | 读取当前登录账号的开关，data 为 `{"enabled":true}` 或 false |
| POST | `/user/settings/phone-search` | 保存当前登录账号的开关，请求体必须带布尔字段 enabled，返回已保存值 |
| GET | `/user/follow/search-by-phone?phone=完整手机号` | 既有接口；现在过滤关闭搜索的用户 |

设置接口从安全上下文获取账号，不能指定其他用户。设置值缺失或 null 被拒绝。保存失败返回错误，前端回退原状态；读取失败禁用开关并允许重试。前端保存请求绑定操作时的账号 token，并忽略账号切换或页面销毁后到达的结果。

手机号搜索继续要求登录、完整 11 位手机号、正常状态用户，并排除本人。关闭隐私开关和号码不存在均返回空列表，不提示对方关闭了设置。结果仍只包含公开资料和关注状态，保留进店交互，不自动关注。

## 验证

- 全部 1731 个生产源文件已通过 Maven 编译。
- `PhoneSearchPrivacyTest` 的 11 项测试与原有两项手机号回归全部通过，合计 13 项。覆盖默认值、关闭及重新开启、目标账号过滤、隐私字段裁剪、原关注关系、登录校验、保存失败及 HTTP 参数校验。
- 前端 45 项相关回归、小程序/H5 构建、生成代码语法与包体积检查通过。
- H5 本地模拟浏览器完成两个账号的实际输入、点击搜索及开关点击验证，含空结果、匹配结果、再次读取已保存设置；未访问或修改线上业务数据。
- 两个仓库 `git diff --check` 通过。

测试环境先执行了 `mvn -DskipTests=false -Dtest=PhoneSearchPrivacyTest,FeedbackNoSchemaChangesTest test`；生产编译成功，但全量测试源码编译被既有 `ShopStatsSummaryTest.java:51` 的 ShopController 构造参数不匹配阻断。Javac 已生成本次相关测试类，随后用 surefire 单独执行。扩大执行 FeedbackNoSchemaChangesTest 时，另外四项旧测试存在 Java 21/Mockito 对 Elasticsearch 等依赖的 mock 错误。本轮未改动这些无关测试，不能据此宣称全仓测试通过。

本次相关测试命令（须先编译相关测试类）：

```powershell
mvn -DskipTests=false "-Dtest=PhoneSearchPrivacyTest,FeedbackNoSchemaChangesTest#exactPhoneSearchRejectsFragmentsSelfAndMissingUsers+exactPhoneSearchReturnsOnlyPublicProfileAndRelation" surefire:test
```

详细日志及界面截图位于前端项目 `docs/he/feedback-review/validation/phone-search-privacy-20261102/`。尚未部署服务、执行真机联调或提交推送。
