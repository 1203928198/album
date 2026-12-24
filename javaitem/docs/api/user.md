# 用户资料（User）

## GET /user/profile（鉴权）
- 说明：获取当前登录用户资料
- Resp：
```
{
  "success": true,
  "code": 200,
  "message": "OK",
  "data": {
    "userId": 1001,
    "nickname": "张三",
    "avatarName": "2025/01/01/abc.jpg",
    "avatarUrl": "https://...",
    "gender": 1,
    "phone": "138****0001"
  }
}
```

## POST /user/profile（鉴权）
- 说明：更新当前登录用户资料
- Body（按需传入要更新的字段）：
```
{
  "nickname": "张三",
  "avatarName": "2025/01/01/abc.jpg",
  "avatarUrl": "https://...",
  "contactPhone": "13800000000"
}
```
- Resp：`{"success":true,"code":200,"data":true}`

