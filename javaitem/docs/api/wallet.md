# 钱包/财务（Wallet）

## GET /wallet/overview
- 需鉴权，使用当前登录用户
- Resp：WalletOverviewDTO

## GET /wallet/transactions
- 需鉴权，使用当前登录用户
- Query：accountType=ALL|INCOME|EXPENSE&page=1&size=20
- Resp：分页记录

## POST /wallet/withdraw（或 /wallet/withdraw/apply）
- Body `{ "amount":"100.00", "accountType":"INCOME", "bankCardId":8888 }`
- Resp：OK

## POST /wallet/recharge
- Body `{ "amount":"100.00" }`
- Resp：OK

## GET /wallet/bankcards
- 需鉴权，使用当前登录用户
- Resp：list

## POST /wallet/bankcard
- Body：BankCard 字段
- Resp：OK

规则
- 入账/退款路径前置“已进件(APPROVED)”校验

