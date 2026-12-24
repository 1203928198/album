# 通用约定（Common）

- Base URL: http://localhost:9999/api
- Header: Authorization: Bearer <JWT>
- Content-Type: application/json; charset=utf-8（文件上传除外）
- 时间格式: yyyy-MM-dd HH:mm:ss（数据库时间戳返回前需转换为字符串）

## 统一响应 Result<T>
| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| success | boolean | 是 | 是否成功 |
| code | int | 是 | 业务码，200成功 |
| message | string | 是 | 提示信息 |
| data | any | 否 | 负载 |

## 分页
- 常规：请求 page(>=1), size；响应 total, page, size, list
- 游标（聊天）：请求 lastId, pageSize(<=100)；响应 items, nextCursor

## 业务规则（关键）
- 商家收款前置条件：完成进件（状态=APPROVED）
- 未完成进件：禁止发起收款/入账/退款，返回 400 + 业务提示

---

## 环境与域名（部署）
- 测试后端：`http://naoxin.wwyxc.cn/api`
- 测试H5：`http://1.wwyxc.cn`
- 本地联调（缺省）：`http://127.0.0.1:9999/api`

---

## 对象存储（腾讯云 COS）
用途：图片/视频/附件直传至 COS，后端仅返回上传签名/回调校验。

1) 获取直传签名（推荐）
- POST `/storage/presign`
- Header：Authorization（登录必需）
- Body：
```
{
  "fileName": "avatar.png",
  "contentType": "image/png",   // 可选
  "scene": "avatar|product|chat" // 业务场景，便于目录/鉴权策略
}
```
- Resp：
```
{
  "code": 200,
  "message": "OK",
  "data": {
    "uploadUrl": "https://<bucket>.cos.<region>.myqcloud.com/<key>?sign=...",
    "method": "PUT",
    "headers": {"Content-Type": "image/png"},
    "resourceUrl": "https://<bucket>.cos.<region>.myqcloud.com/<key>"
  }
}
```

2) 服务器转存（兜底，可选）
- POST `/storage/upload`
- multipart/form-data：file，scene
- 用于小程序不便直传或灰度场景；返回 `resourceUrl`

3) 回调（如启用 COS 回调）
- POST `/storage/callback/cos`（仅 COS 调用，需签名校验）

安全与风控：
- 同步校验扩展名/实际 MIME；限制最大体积；按 `scene` 限制白名单；
- 敏感图审核（可扩展）未通过则标记资源不可见。

---

## 短信（极光认证/JSMS）
用于登录注册/找回密码/变更手机号等。

1) 发送验证码
- POST `/sms/send-code`
- Body：
```
{ "phone": "13800001111", "scene": "login|bind|reset" }
```
- Resp：`code=200` 表示已下发（防刷：同号/同IP 限流）。

2) 校验验证码
- POST `/sms/verify-code`
- Body：
```
{ "phone": "13800001111", "code": "123456", "scene": "login" }
```
- Resp：验证通过返回 `true`，并可下发一次性登录态/联动后续流程。

说明：对接极光 JSMS/认证服务，实际签名/模板在服务端配置；外发频控与签名校验必须开启。

---

## 角色与视图切换（买家/卖家）
同一用户可同时具备买家与卖家能力。前端个人中心展示跟随“视图偏好”。

- GET `/user/view-mode`  获取当前视图：`"buy" | "sell"`
- POST `/user/view-mode` 切换视图：Body `{"mode":"buy"|"sell"}`

权限与导航：
- `sell` 视图显示上架/订单管理/店铺看板；`buy` 视图显示购物/订单/地址。
- 后端鉴权按资源控制，不因视图切换改变授权，仅影响前端入口与默认导航。

---

## 本地免登（仅 local profile）
用于测试环境快速获取 Token。

- POST `/auth/dev-login`
- Body：`{"username":"tester","userId":1001}`（可选参数）
- Resp：`data.token` 为 JWT，可直接用于受保护接口联调。

