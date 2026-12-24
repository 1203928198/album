# 钱包与商家管理API接口文档

## 概述

本文档详细说明了钱包管理和商家管理相关的API接口，包括用户端和管理后台的完整功能。

### 版本信息
- 版本: v1.0
- 更新日期: 2024-01-01
- 项目: HT主业务系统

---

## 1. 钱包管理API

### 1.1 基础钱包功能

#### 获取钱包概览
```http
GET /wallet/overview?userId={userId}
```
**功能**: 查询用户钱包概览信息  
**参数**: 
- userId: 用户ID (Long)

**响应示例**:
```json
{
  "success": true,
  "code": 200,
  "data": {
    "selfBalance": "1000.00",
    "selfPending": "50.00",
    "commissionBalance": "500.00",
    "commissionPending": "30.00",
    "totalBalance": "1550.00",
    "todayIncome": "100.00",
    "monthlyIncome": "2000.00"
  }
}
```

#### 查询交易记录
```http
GET /wallet/transactions
```
**功能**: 分页查询用户交易记录  
**参数**:
- userId: 用户ID
- accountType: 账户类型 (1-自营账户, 2-佣金账户)
- transactionType: 交易类型 (1-收入, 2-支出)
- page: 页码 (默认1)
- size: 每页大小 (默认20)
- startTime: 开始时间
- endTime: 结束时间

### 1.2 银行卡管理

#### 获取银行卡列表
```http
GET /wallet/bankcards?userId={userId}
```
**功能**: 查询用户银行卡列表

#### 添加银行卡
```http
POST /wallet/bankcards
```
**功能**: 添加新银行卡  
**请求体**:
```json
{
  "userId": 1001,
  "bankName": "招商银行",
  "cardNumber": "6225881234567890",
  "holderName": "张三",
  "idCardNumber": "440123199001011234",
  "phoneNumber": "13800138000"
}
```

#### 设置默认银行卡
```http
PUT /wallet/bankcards/{cardId}/default?userId={userId}
```
**功能**: 设置默认银行卡

#### 删除银行卡
```http
DELETE /wallet/bankcards/{cardId}?userId={userId}
```
**功能**: 删除银行卡

### 1.3 提现管理

#### 申请提现
```http
POST /wallet/withdraw
```
**功能**: 申请提现  
**请求体**:
```json
{
  "userId": 1001,
  "accountType": 1,
  "amount": "100.00",
  "bankCardId": 1,
  "remark": "提现申请"
}
```

#### 查询提现记录
```http
GET /wallet/withdraws?userId={userId}
```
**功能**: 查询提现记录列表

#### 获取提现详情
```http
GET /wallet/withdraws/{withdrawId}
```
**功能**: 查询提现记录详情

---

## 2. 商家进件管理API

### 2.1 基础进件功能

#### 提交进件申请
```http
POST /merchant/onboard/apply
```
**功能**: 提交商家进件申请  
**请求体**:
```json
{
  "merchantType": "ENTERPRISE",
  "merchantName": "南京XX商贸有限公司",
  "mcc": "5311",
  "shortName": "XX商贸",
  "province": "江苏省",
  "city": "南京市",
  "district": "鼓楼区",
  "address": "中山路100号",
  "userId": 1001,
  "payloadJson": "{\"contactPerson\":\"张三\",\"contactPhone\":\"13800138000\"}"
}
```

#### 查询进件状态
```http
GET /merchant/onboard/status?userId={userId}
```
**功能**: 查询进件申请状态

#### 查询进件详情
```http
GET /merchant/onboard/detail?applyNo={applyNo}
```
**功能**: 查询进件申请详情

#### 补件重新提交
```http
POST /merchant/onboard/resubmit
```
**功能**: 补件重新提交进件申请

### 2.2 资料上传管理

#### 上传单个进件附件
```http
POST /merchant/onboard/attachment/upload
```
**功能**: 上传单个进件附件  
**参数**:
- applyNo: 申请单号
- documentType: 文档类型 (BUSINESS_LICENSE, LEGAL_ID_CARD等)
- file: 文件 (multipart/form-data)
- description: 描述 (可选)

#### 批量上传进件附件
```http
POST /merchant/onboard/attachment/upload/batch
```
**功能**: 批量上传进件附件

#### 获取进件附件列表
```http
GET /merchant/onboard/attachment/list?applyNo={applyNo}
```
**功能**: 获取进件附件列表

#### 删除进件附件
```http
DELETE /merchant/onboard/attachment/{attachmentId}
```
**功能**: 删除进件附件

#### 替换进件附件
```http
POST /merchant/onboard/attachment/{attachmentId}/replace
```
**功能**: 替换进件附件

#### 验证附件完整性
```http
GET /merchant/onboard/attachment/validate?applyNo={applyNo}&merchantType={merchantType}
```
**功能**: 验证附件完整性

### 2.3 文档验证功能

#### 获取文档类型配置
```http
GET /merchant/onboard/document/types
```
**功能**: 获取文档类型配置

#### 获取必需文档类型
```http
GET /merchant/onboard/document/required?merchantType={merchantType}
```
**功能**: 获取必需文档类型

#### 验证单个文档
```http
POST /merchant/onboard/document/validate
```
**功能**: 验证单个文档  
**参数**:
- documentType: 文档类型
- merchantType: 商家类型
- file: 文件 (multipart/form-data)

---

## 3. 管理后台钱包财务管理API

### 3.1 财务概览与统计

#### 获取钱包财务概览
```http
GET /admin/wallet/overview
```
**功能**: 获取钱包财务概览统计数据  
**权限**: 钱包财务概览查询

#### 获取钱包账户统计
```http
GET /admin/wallet/account/statistics
```
**功能**: 获取钱包账户统计数据  
**权限**: 钱包账户统计查询

### 3.2 钱包账户管理

#### 分页查询钱包账户列表
```http
GET /admin/wallet/account/list
```
**功能**: 管理员查询钱包账户列表，支持多条件筛选  
**权限**: 钱包账户列表查询  
**参数**:
- page: 页码
- size: 每页大小
- keyword: 关键词搜索
- accountType: 账户类型
- status: 账户状态
- minBalance: 最小余额
- maxBalance: 最大余额
- startTime: 开始时间
- endTime: 结束时间

#### 查询钱包账户详情
```http
GET /admin/wallet/account/{accountId}
```
**功能**: 查询钱包账户详细信息  
**权限**: 钱包账户详情查询

#### 手动调整钱包余额
```http
POST /admin/wallet/account/{accountId}/adjust
```
**功能**: 管理员手动调整钱包账户余额  
**权限**: 钱包余额调整  
**请求体**:
```json
{
  "adjustType": "INCREASE",
  "adjustAmountCent": 10000,
  "reason": "系统补偿",
  "operatorId": 1,
  "remark": "因系统故障补偿100元"
}
```

#### 冻结/解冻钱包账户
```http
POST /admin/wallet/account/{accountId}/freeze
```
**功能**: 管理员冻结或解冻钱包账户  
**权限**: 钱包账户冻结管理

### 3.3 交易记录管理

#### 分页查询交易记录列表
```http
GET /admin/wallet/transaction/list
```
**功能**: 管理员查询交易记录列表，支持多条件筛选  
**权限**: 交易记录列表查询

#### 查询交易记录详情
```http
GET /admin/wallet/transaction/{recordId}
```
**功能**: 查询交易记录详细信息  
**权限**: 交易记录详情查询

#### 获取交易统计数据
```http
GET /admin/wallet/transaction/statistics?days={days}
```
**功能**: 获取指定天数内的交易统计数据  
**权限**: 交易统计查询

### 3.4 提现管理

#### 分页查询提现记录列表
```http
GET /admin/wallet/withdraw/list
```
**功能**: 管理员查询提现记录列表，支持多条件筛选  
**权限**: 提现记录列表查询

#### 查询提现记录详情
```http
GET /admin/wallet/withdraw/{withdrawId}
```
**功能**: 查询提现记录详细信息  
**权限**: 提现记录详情查询

#### 审核提现申请
```http
POST /admin/wallet/withdraw/{withdrawId}/review
```
**功能**: 管理员审核提现申请（通过/拒绝）  
**权限**: 提现审核管理  
**请求体**:
```json
{
  "reviewResult": "APPROVED",
  "reviewRemark": "审核通过",
  "reviewerId": 1
}
```

#### 批量审核提现申请
```http
POST /admin/wallet/withdraw/batch-review
```
**功能**: 管理员批量审核提现申请  
**权限**: 提现批量审核管理

#### 获取提现统计数据
```http
GET /admin/wallet/withdraw/statistics
```
**功能**: 获取提现统计数据  
**权限**: 提现统计查询

### 3.5 银行卡管理

#### 分页查询银行卡列表
```http
GET /admin/wallet/bankcard/list
```
**功能**: 管理员查询银行卡列表，支持多条件筛选  
**权限**: 银行卡列表查询

#### 查询银行卡详情
```http
GET /admin/wallet/bankcard/{cardId}
```
**功能**: 查询银行卡详细信息  
**权限**: 银行卡详情查询

#### 更新银行卡状态
```http
PUT /admin/wallet/bankcard/{cardId}/status
```
**功能**: 管理员更新银行卡状态（正常/冻结）  
**权限**: 银行卡状态管理

### 3.6 报表与分析

#### 获取资金流水报表
```http
GET /admin/wallet/report/financial
```
**功能**: 获取资金流水报表  
**权限**: 财务报表查询

#### 获取钱包余额变化趋势
```http
GET /admin/wallet/trend/balance?days={days}
```
**功能**: 获取指定天数内的钱包余额变化趋势  
**权限**: 余额趋势查询

### 3.7 风险监控

#### 获取风险监控数据
```http
GET /admin/wallet/risk/monitoring
```
**功能**: 获取钱包风险监控数据  
**权限**: 风险监控查询

#### 获取异常交易列表
```http
GET /admin/wallet/risk/abnormal-transactions
```
**功能**: 分页查询异常交易列表  
**权限**: 异常交易查询

#### 处理异常交易
```http
POST /admin/wallet/risk/abnormal-transactions/{transactionId}/handle
```
**功能**: 管理员处理异常交易  
**权限**: 异常交易处理

### 3.8 数据导出

#### 导出财务数据
```http
POST /admin/wallet/export
```
**功能**: 导出财务数据到Excel或CSV文件  
**权限**: 财务数据导出  
**请求体**:
```json
{
  "exportType": "TRANSACTION",
  "startTime": "2024-01-01",
  "endTime": "2024-01-31",
  "format": "EXCEL",
  "exporterId": 1
}
```

---

## 4. 错误码说明

### 4.1 钱包相关错误码
- `5001`: 钱包账户不存在
- `5002`: 余额不足
- `5003`: 银行卡已存在
- `5004`: 银行卡不存在
- `5005`: 提现金额超出限额
- `5006`: 银行卡验证失败
- `5007`: 提现记录不存在
- `5008`: 交易记录不存在

### 4.2 商家进件相关错误码
- `6001`: 进件申请不存在
- `6002`: 商家类型无效
- `6003`: 文档类型无效
- `6004`: 文档验证失败
- `6005`: 附件不存在
- `6006`: 资料不完整
- `6007`: 文件格式不支持
- `6008`: 文件大小超出限制

---

## 5. 数据模型说明

### 5.1 钱包账户 (WalletAccount)
```json
{
  "id": "账户ID",
  "userId": "用户ID", 
  "accountType": "账户类型：1-自营账户，2-佣金账户",
  "balanceCent": "账户余额（分）",
  "pendingAmountCent": "待结算金额（分）",
  "frozenAmountCent": "冻结金额（分）",
  "totalIncomeCent": "累计收入（分）",
  "totalExpenseCent": "累计支出（分）",
  "status": "账户状态：1-正常，0-冻结"
}
```

### 5.2 交易记录 (TransactionRecord)
```json
{
  "id": "记录ID",
  "userId": "用户ID",
  "accountType": "账户类型",
  "transactionType": "交易类型：1-收入，2-支出，3-冻结，4-解冻", 
  "businessType": "业务类型：1-商品销售，2-佣金收入，3-充值，4-提现，5-退款",
  "amountCent": "交易金额（分）",
  "beforeBalanceCent": "交易前余额（分）",
  "afterBalanceCent": "交易后余额（分）",
  "orderNo": "关联订单号",
  "description": "交易描述"
}
```

### 5.3 提现记录 (WithdrawRecord)
```json
{
  "id": "提现记录ID",
  "withdrawNo": "提现单号",
  "userId": "用户ID",
  "accountType": "账户类型", 
  "amountCent": "提现金额（分）",
  "feeCent": "手续费（分）",
  "actualAmountCent": "实际到账金额（分）",
  "bankCardId": "银行卡ID",
  "status": "提现状态：PENDING,APPROVED,REJECTED,PROCESSING,COMPLETED,FAILED"
}
```

### 5.4 银行卡 (BankCard)
```json
{
  "id": "银行卡ID",
  "userId": "用户ID",
  "bankName": "银行名称",
  "cardNumber": "银行卡号",
  "holderName": "持卡人姓名", 
  "idCardNumber": "身份证号",
  "phoneNumber": "预留手机号",
  "isDefault": "是否默认：1-默认，0-非默认",
  "status": "状态：1-正常，0-冻结"
}
```

### 5.5 商家进件 (MerchantOnboard)
```json
{
  "id": "进件ID", 
  "applyNo": "申请单号",
  "userId": "用户ID",
  "merchantType": "商家类型：ENTERPRISE-企业，INDIVIDUAL-个体",
  "merchantName": "商家名称",
  "shortName": "商家简称",
  "mcc": "行业类别码",
  "status": "申请状态：SUBMITTED,APPROVED,REJECTED",
  "rejectReason": "拒绝原因"
}
```

### 5.6 商家附件 (MerchantAttachment)
```json
{
  "id": "附件ID",
  "applyNo": "申请单号", 
  "type": "文档类型",
  "uri": "文件访问URI",
  "hash": "文件哈希值",
  "originalFileName": "原始文件名",
  "fileSize": "文件大小",
  "mimeType": "文件MIME类型",
  "description": "文档描述",
  "status": "文档状态：1-正常，0-已删除",
  "reviewStatus": "审核状态：PENDING,APPROVED,REJECTED"
}
```

---

## 6. 业务流程说明

### 6.1 钱包提现流程
1. 用户发起提现申请 → `POST /wallet/withdraw`
2. 系统验证用户余额、银行卡信息、每日限额
3. 创建提现记录，状态为`PENDING`
4. 冻结相应金额
5. 管理员审核 → `POST /admin/wallet/withdraw/{withdrawId}/review`
6. 审核通过后状态变为`PROCESSING`，调用支付渠道
7. 支付成功后状态变为`COMPLETED`

### 6.2 商家进件流程
1. 商家提交进件申请 → `POST /merchant/onboard/apply`
2. 上传必需资料 → `POST /merchant/onboard/attachment/upload`
3. 系统验证资料完整性 → `GET /merchant/onboard/attachment/validate`
4. 管理员审核进件材料
5. 审核通过后商家获得收款权限

### 6.3 银行卡管理流程
1. 添加银行卡 → `POST /wallet/bankcards`
2. 系统使用Luhn算法验证卡号
3. 验证身份证号格式
4. 检查是否重复绑定
5. 第一张卡自动设为默认卡

---

## 7. 安全性说明

### 7.1 数据安全
- 银行卡号采用脱敏显示：`6225 88** **** 7890`
- 身份证号采用脱敏显示：`4401**********1234`
- 敏感操作需要管理员权限验证

### 7.2 文件安全
- 支持的文档格式：jpg, jpeg, png, pdf, doc, docx等
- 文件大小限制：营业执照5MB，身份证3MB
- 文件内容安全检查，防止恶意文件上传
- 文件哈希值防重复上传

### 7.3 金额精度
- 所有金额以分为单位存储，避免浮点数精度问题
- 提供元分转换工具类 `MoneyUtils`
- API响应中金额以元为单位显示，保留2位小数

---

## 8. 性能优化建议

### 8.1 数据库索引
- 钱包账户表：`(user_id, account_type)`
- 交易记录表：`(user_id, create_time)`
- 提现记录表：`(user_id, status, create_time)`
- 银行卡表：`(user_id, status)`

### 8.2 缓存策略
- 钱包概览数据可缓存5分钟
- 银行卡列表可缓存10分钟
- 交易统计数据可缓存1小时

### 8.3 分页查询
- 默认每页20条记录
- 最大支持每页100条记录
- 大数据量查询建议使用游标分页

---

## 9. 监控指标

### 9.1 业务指标
- 钱包余额总量
- 每日提现金额和笔数
- 交易成功率
- 商家进件通过率

### 9.2 技术指标  
- API响应时间
- 数据库查询耗时
- 文件上传成功率
- 错误率统计

---

## 10. 版本历史

### v1.0 (2024-01-01)
- 新增钱包管理完整功能
- 新增银行卡管理与验证
- 新增提现状态机与审核流程
- 新增商家进件资料上传与验证
- 新增管理后台钱包财务管理功能
- 实现金额分存储机制
- 完善单元测试覆盖

---

**文档维护者**: HT开发团队  
**最后更新**: 2024-01-01