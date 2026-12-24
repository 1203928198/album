# 商家进件（Onboard）

## POST /merchant/onboard/apply（鉴权）
- Body（示例字段，最终以接入方为准）
| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| merchantType | string | 是 | ENTERPRISE/INDIVIDUAL |
| merchantName | string | 是 | 商户名称 |
| mcc | string | 是 | 5311 等 |
| legalPerson | object | 是 | 法人信息 |
| contact | object | 是 | 联系人信息 |
| settlement | object | 是 | 结算账户 |
| attachments | object | 否 | 影像资料 |
| remark | string | 否 | 备注 |
- Resp：`{"applyNo":"ONB...","status":"PENDING"}`

## GET /merchant/onboard/status
- Query：userId(long)
- Resp：`{"applyNo":"ONB...","status":"PENDING|APPROVED|REJECTED","merchantNo":"MCH...","rejectReason":"...","updateTime":"..."}`
- 说明：当前以 "APPROVED" 作为完成进件的终态

## GET /merchant/onboard/detail
- Query：applyNo(string)
- Resp：申请资料与审核轨迹

## POST /merchant/onboard/resubmit（鉴权）
- Body：仅需提交被驳回项 + 必要基础字段
- Resp：同 apply

