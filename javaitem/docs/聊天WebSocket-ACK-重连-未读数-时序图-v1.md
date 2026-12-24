# 聊天 WebSocket - ACK / 重连 / 未读数 时序图（V1）

> 基于《API 接口文档（V1）》的 WS /ws/chat 协议，补充消息确认(ACK)、断线重连补偿、未读数与已读回执的交互流程。

## 1. 首次连接与消息发送（ACK机制）
```mermaid
sequenceDiagram
    autonumber
    participant A as 客户端A
    participant S as 服务端
    participant B as 客户端B

    A->>S: WS 连接（token）
    S-->>A: 连接成功 + sessionId/心跳间隔

    note over A: 发送文本消息
    A->>S: send {clientMsgId, to=B, msgType=text, content}
    S->>S: 持久化消息（生成 serverMsgId）
    S-->>A: ack {clientMsgId, serverMsgId}
    S-->>B: message {serverMsgId, from=A, to=B, content}
    B-->>S: ack(optional) {serverMsgId}
```

要点
- 客户端消息必须带 clientMsgId（UUID）；服务端返回 serverMsgId。
- 服务端持久化成功后才向双方推送，保证“至多一次”重复投递的幂等处理。

## 2. 断线重连与补偿
```mermaid
sequenceDiagram
    autonumber
    participant C as 客户端C
    participant S as 服务端

    C->>S: WS 重连（token, lastAckId=最后收到的serverMsgId）
    S->>S: 校验 lastAckId，定位增量
    loop 补偿推送
        S-->>C: message {serverMsgId > lastAckId}
    end
    C-->>S: sync_ack {lastAckId_latest}
```

要点
- 客户端在握手参数带上 lastAckId（或最近一条消息的 serverMsgId）。
- 服务端根据 lastAckId 进行增量推送，直至补全；客户端再回传 sync_ack。
- 首次连接 lastAckId 为空，则从最近N条/最近时间窗口拉取。

## 3. 未读数维护与已读回执
```mermaid
sequenceDiagram
    autonumber
    participant B as 客户端B
    participant S as 服务端

    S->>S: on message delivered to B, session.unread++
    B->>S: read {sessionId, messageIds[]}
    S->>S: 标记已读；更新 session.unread = 0 或按messageIds回退
    S-->>B: read_ack {sessionId, lastReadId}
    S-->>A: read_notify {sessionId, reader=B, lastReadId}
```

要点
- 服务端在向接收方投递成功时，增加会话未读数。
- 客户端阅读后调用 read，服务端清零或按最后已读ID回退；向双方发送 read_* 通知。
- 可选：服务端按消息维度维护状态 delivered/read，支持“已读”小对勾/回执。

## 4. 心跳与保活
```mermaid
sequenceDiagram
    participant X as 客户端
    participant S as 服务端

    X-->>S: {type: heartbeat}
    S-->>X: {type: heartbeat}
    Note over S: 超时未收到则断开并标记离线
```

要点
- 心跳间隔建议 30s；服务端超时（如 90s）断开并更新在线状态。

## 5. 重发与幂等
- 客户端在未收到 ack 时可重发同一 clientMsgId 的消息；
- 服务端以 (from, clientMsgId) 去重，若已存在则仅重发 ack；
- HTTP send 与 WS send 统一走同一存储/去重逻辑。

## 6. 失败与重试策略
- 发送失败：返回错误码与原因（频控/封禁/风控）
- 投递失败：服务端重试 N 次；对离线用户转离线队列，待上线补偿；
- 回调失败：记录失败日志并进入死信队列（可观测告警）。

## 7. 数据字段对照（节选）
- 发送：type, to, msgType, content/url, clientMsgId, timestamp
- 服务端生成：serverMsgId, sessionId, deliverAt
- ack：clientMsgId, serverMsgId
- read：sessionId, messageIds[] | lastReadId
- read_notify：sessionId, reader, lastReadId

## 8. 与接口文档的对应
- WS /ws/chat?token=xxx&lastAckId=xxx（重连补偿）
- POST /chat/message/read（已读回执）
- GET /chat/session/list 与 GET /chat/message/list（会话与历史分页）

---

如需，我可以把这些序列图嵌入到设计文档/README，并在实现阶段提供服务端存储模型（chat_session/chat_message）的字段定义与索引方案。
