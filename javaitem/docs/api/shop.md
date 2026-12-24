# 店铺（Shop）

## GET /shop/{link}
- 描述：根据个性后缀或自定义域名获取店铺主页数据

> 访问场景：
> - 我的店铺（本人）：GET /shop/{link} 或 GET /shop?shopId=mine（返回管理/装修入口、营业状态开关等管理字段）
> - 他人店铺（访客）：GET /shop/{link}（仅展示公开信息与商品列表，不返回管理字段）

- Path 参数
| 字段 | 类型 | 必填 | 说明 | 示例 |
|---|---|---|---|---|
| link | string | 是 | 个性后缀或自定义域名 | myshop |
- Query 参数（可选）
| 字段 | 类型 | 必填 | 取值范围/默认 | 说明 | 示例 |
|---|---|---|---|---|---|
| shopId | string | 否 | 'mine' | mine 表示“我的店铺”，用于无需显式 link 时 | mine |

- 响应 data 字段（公共）
| 字段 | 类型 | 必填 | 说明 | 示例 |
|---|---|---|---|---|
| shopName | string | 是 | 店铺名称 | 我的店铺 |
| shopLogo | string | 否 | 店铺Logo URL | https://... |
| shopDesc | string | 否 | 店铺简介 | 欢迎光临 |
| status | int | 是 | 1营业/0关闭 | 1 |
| banner | string[] | 否 | 顶部Banner图 | ["https://..."] |
| theme | string | 否 | 主题标识 | default |
| productsTopN | ProductDTO[] | 否 | 主页推荐商品TopN | [...] |

- 响应 data 字段（仅“我的店铺”返回）
| 字段 | 类型 | 必填 | 说明 | 示例 |
|---|---|---|---|---|
| canManage | boolean | 是 | 是否展示管理入口 | true |
| allowUpdate | boolean | 是 | 是否允许修改基础信息/装修 | true |
| allowToggleStatus | boolean | 是 | 是否允许营业/关闭 | true |

## GET /shop/products
- 描述：获取店铺商品分页
- Query 参数
| 字段 | 类型 | 必填 | 取值范围/默认 | 说明 | 示例 |
|---|---|---|---|---|---|
| shopId | long | 是 |  | 店铺ID；可与 mine 组合由上层解析为具体ID | 1001 |
| page | int | 否 | >=1, 默认1 | 页码 | 1 |
| size | int | 否 | <=50, 默认10 | 每页条数 | 10 |
| sort | enum | 否 | new/sales/price, 默认new | 排序 | new |
| kw | string | 否 |  | 关键词 | T恤 |
- 响应：Result<{ total, page, size, list: ShopProductDTO[] }>

## POST /shop/update（鉴权）
- 描述：店主修改店铺基础信息/装修
- Body
| 字段 | 类型 | 必填 | 取值范围/默认 | 说明 | 示例 |
|---|---|---|---|---|---|
| shopName | string | 否 | 1~100字符 | 店铺名 | 我的店铺 |
| shopLogo | string | 否 | URL | Logo | https://... |
| shopDesc | string | 否 | 0~500 | 简介 | 欢迎光临 |
| banner | string[] | 否 | URL数组 | 顶部Banner | ["https://..."] |
| theme | string | 否 | default 等 | 主题 | default |
| recommendProductIds | long[] | 否 |  | 推荐商品ID列表 | [1,2,3] |
- 响应：OK

## POST /shop/status（鉴权）
- 描述：营业/关闭
- Body
| 字段 | 类型 | 必填 | 取值范围/默认 | 说明 | 示例 |
|---|---|---|---|---|---|
| status | int | 是 | 0/1 | 0关闭/1营业 | 1 |
- 响应：OK

