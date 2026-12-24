# 聊天（Chat）

## HTTP
### POST /chat/send（鉴权）
- Body
| 字段 | 类型 | 必填 | 取值范围/默认 | 说明 | 示例 |
|---|---|---|---|---|---|
| toUserId | long | 是 |  | 接收方用户ID | 1002 |
| clientMsgId | string | 是 | UUID | 去重键 | 6f... |
| messageType | int | 是 | 1文字/2图片/3视频/4语音 | 消息类型 | 1 |
| content | string | 否 |  | 文本内容 | hi |
| mediaUrl | string | 否 | URL | 媒体URL | https://... |
| duration | int | 否 | 秒 | 语音/视频时长 | 3 |
| sessionId | string | 否 | S{min}_{max} | 会话ID | S1001_1002 |
- Resp：data=serverMsgId

### GET /chat/message/list
- Query
| 字段 | 类型 | 必填 | 取值范围/默认 | 说明 |
|---|---|---|---|---|
| sessionId | string | 是 |  | 会话ID |
| lastId | long | 否 |  | 游标（上一页最后一条ID） |
| pageSize | int | 否 | <=100, 默认20 | 每页条数 |
- Resp：PageResult<ChatMessageDTO>（items + nextCursor）

### GET /chat/session/list（鉴权）
- Query：无（取当前登录用户）
- Resp：ChatSessionDTO[]

### POST /chat/message/read（鉴权）
- Body
| 字段 | 类型 | 必填 | 取值范围/默认 | 说明 |
|---|---|---|---|---|
| sessionId | string | 是 |  | 会话ID |
- Resp：OK

## WebSocket（STOMP）
- 端点：/ws/chat-stomp（握手需 Authorization: Bearer <jwt>）
- 发送：/app/chat/send（payload 同 HTTP /chat/send 的 body；fromUserId 由服务端 Principal 注入）
- 订阅：
  - /user/{userId}/queue/acks（成功含 serverMsgId；失败：{ack:"ERROR", code, message, clientMsgId}）
  - /user/{userId}/queue/messages（接收消息）

