# 购物车（Cart）

## POST /cart/add（鉴权）
- Body
| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| productId | long | 是 | 商品ID |
| skuId | long | 否 | SKU ID |
| quantity | int | 是 | 数量 |

## GET /cart/list（鉴权）
- Resp：list

## POST /cart/update（鉴权）
- Body `{ "cartItemId":123, "quantity":3 }`
- Resp：OK

## POST /cart/remove（鉴权）
- Body `{ "cartItemId":123 }`
- Resp：OK

## POST /cart/clear（鉴权）
- Resp：OK

