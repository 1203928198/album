# 认证（Auth）

## POST /auth/wxLogin
- Body
| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| code | string | 是 | 微信登录code |
| userInfo | object | 否 | 昵称/头像等 |
- Resp：
```
{
  "token": "jwt",
  "user": {
    "id": "1001",
    "openid": "oXxx",
    "nickName": "张三",
    "avatarUrl": "https://...",
    "viewMode": "buy"  // 新增：个人中心视图偏好 buy|sell
  }
}
```

## GET /user/view-mode
- 描述：获取当前登录用户的视图偏好
- 请求头：Authorization: Bearer {token}
- Resp：`"buy" | "sell"`
- 示例：
```
{"success":true,"code":200,"message":"OK","data":"buy"}
```

## POST /user/view-mode
- 描述：切换个人中心视图偏好（buy 买家视图 | sell 卖家视图）
- 请求头：Authorization: Bearer {token}
- Body：
```
{"mode": "buy"} // 或 "sell"
```
- 响应示例：
```
{"success":true,"code":200,"message":"OK","data":null}
```
- 失败示例：
```
{"success":false,"code":400,"message":"参数错误","data":null}
```

---

## POST /auth/dev-login（仅local生效）
- 描述：本地开发免登接口，返回测试用 JWT；仅 `spring.profiles.active=local` 时开放。
- Body：
```
{"username":"tester","userId":1001}
```
- 响应示例：
```
{"success":true,"code":200,"message":"操作成功","data":{"token":"<jwt>","userId":1001,"username":"tester","expireAt":1756972859278}}
```

---

## 极光短信登录（TBD）
- 预留：通过 `/sms/send-code` 下发验证码，`/sms/verify-code` 校验后签发 JWT；
- 生产需接入极光认证配置（AppKey/Secret、模板、签名、频控）。




## POST /auth/validateToken
- 描述：从请求头 Authorization: Bearer {token} 中读取token，验证是否有效
- 请求头：Authorization: Bearer {token}
- 响应示例：
```
{"success":true,"code":200,"message":"token有效","data":null}
```
- 失败示例：
```
{"success":false,"code":401,"message":"token无效或已过期","data":null}
```

## POST /auth/refreshToken
- 描述：使用当前有效token获取新的token
- 请求头：Authorization: Bearer {token}
- 响应示例：
```
{"success":true,"code":200,"message":"刷新成功","data":"new-jwt-token"}
```
- 失败示例：
```
{"success":false,"code":401,"message":"Token不能为空","data":null}
```

## POST /auth/logout
- 描述：将当前token加入黑名单（当 feature.auth.blacklist.enabled=true 时生效），使其后续无效；未启用时仍返回成功
- 请求头：Authorization: Bearer {token}
- 响应示例：
```
{"success":true,"code":200,"message":"成功","data":true}
```
- 失败示例：
```
{"success":false,"code":401,"message":"Token不能为空","data":null}
```


### 错误码参考（节选）
- 4011 TOKEN_MISSING：Token不能为空
- 4012 TOKEN_INVALID：Token无效或已过期
- 4013 TOKEN_EXPIRED：Token已过期
- 4014 TOKEN_BLACKLISTED：Token已被加入黑名单
- 4015 TOKEN_MALFORMED：Token格式错误
- 4022 WX_LOGIN_CODE_INVALID：微信登录code无效或已过期
- 4024 WX_API_ERROR：微信接口调用失败
- 4291 RATE_LIMITED：请求过于频繁，请稍后再试

> 完整错误码请参考枚举 com.example.ht.common.ErrorCode
