# 订单与支付（Order/Payment）

## POST /order/create（鉴权）
- Body（示例）
| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| items | array | 是 | 明细数组 |
| buyerRemark | string | 否 | 买家备注 |
| addressId | long | 是 | 收货地址ID |
| couponId | long | 否 | 优惠券ID |
| channel | string | 是 | MINＩ_PROGRAM 等 |

items 子项
| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| productId | long | 是 | 商品ID |
| skuId | long | 否 | SKU ID |
| quantity | int | 是 | 数量 |
| price | string | 是 | 单价 |

- Resp：`{"orderNo":"O2025...","payAmount":"198.00","status":"CREATED"}`

## POST /order/pay（鉴权）
- Body
| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| orderNo | string | 是 | 订单号 |
| payMethod | string | 是 | WECHAT_MP 等 |
| scene | string | 否 | MINＩ_PROGRAM 等 |
- Resp（预付单参数）
| 字段 | 类型 | 说明 |
|---|---|---|
| appId | string | 小程序appid |
| timeStamp | string | 时间戳 |
| nonceStr | string | 随机串 |
| package | string | prepay_id=... |
| signType | string | RSA/MD5 |
| paySign | string | 签名 |
| merchantNo | string | 商户号 |
- 规则：发起支付前需校验商家是否已进件（APPROVED），未进件返回400

## POST /payment/notify/{channel}
- 外部回调（不鉴权），需验签
- 成功时返回纯文本 success（或按渠道要求）
- Header：X-Pay-Sign（MD5(payload + apiKey)）
- Body：示例 `orderNo=O2025...;status=SUCCESS;paidAt=...`

## GET /order/{orderNo}
- Resp：状态/支付/金额/收货/明细/时间（字符串）

## POST /order/refund（鉴权）
- Body `{ "orderNo":"O2025...","reason":"不想要了","amount":"198.00" }`
- 规则：未进件禁止退款（返回400）

