# 管理后台（Admin 示例）

## GET /admin/dashboard/metrics
- Query：from=yyyy-MM-dd, to=yyyy-MM-dd
- Resp：指标

## GET /admin/users
- Query：page, size, role=USER|MERCHANT
- Resp：分页

## POST /admin/merchant/review
- Body `{ "merchantId":1001, "approve":true, "remark":"通过" }`
- Resp：OK

## GET /admin/products
- Query：page, size, status=ON|OFF
- Resp：分页

## GET /admin/orders
- Query：page, size, status=CREATED|PAID|SHIPPED|DONE
- Resp：分页

