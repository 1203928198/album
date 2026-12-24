# 商品（Product）

## POST /product/add（鉴权）
- Body（示例）
| 字段 | 类型 | 必填 | 说明 | 示例 |
|---|---|---|---|---|
| name | string | 是 | 名称 | T恤 |
| description | string | 否 | 描述 | 纯棉 |
| imageList | string[] | 否 | 图列表 | ["..."] |
| detailList | string[] | 否 | 详情图 | ["..."] |
| viewer | string | 否 | PUBLIC/FOLLOWERS/PRIVATE | PUBLIC |
| categoryList | string[] | 否 | 标签/类目 | ["夏季"] |
| fixedPrice | string | 否 |  | 10.00 |
| price | string | 是 | 售价 | 99.00 |
| priceType | int | 否 |  | 1 |
- Resp：`{"id":1001}`

## PUT /product/{id}（鉴权）
- Path: id(long)
- Body：同新增
- Resp：OK

## GET /product/{id}
- Resp：ProductDTO

## GET /product/search
- 描述：搜索商品，支持关键词、分类、价格等多维度筛选
- 请求参数（Query）：
  | 参数 | 类型 | 必填 | 说明 | 示例 |
  |------|------|------|------|------|
  | keyword | string | 否 | 搜索关键词 | iPhone |
  | category | string | 否 | 分类筛选 | 电子产品 |
  | minPrice | string | 否 | 最低价格 | 100.00 |
  | maxPrice | string | 否 | 最高价格 | 1000.00 |
  | sortField | string | 否 | 排序字段 | price/name/create_time |
  | sortDirection | string | 否 | 排序方向 | asc/desc |
  | page | int | 否 | 页码 | 1 |
  | size | int | 否 | 每页大小 | 20 |
  | onlyInStock | boolean | 否 | 只显示有库存商品 | true |
- 响应示例：
```json
{
  "success": true,
  "code": 200,
  "message": "搜索成功",
  "data": {
    "items": [
      {
        "id": 1,
        "name": "iPhone 15 Pro",
        "price": 8999.00,
        "mainImage": "http://example.com/image1.jpg",
        "sellerNickname": "商家小李",
        "relevanceScore": 0.95
      }
    ],
    "total": 1,
    "page": 1,
    "size": 20
  }
}
```

## POST /product/searchByImage
- 描述：以图搜图，上传图片寻找相似商品
- 请求格式：multipart/form-data
- 请求参数：
  | 参数 | 类型 | 必填 | 说明 | 示例 |
  |------|------|------|------|------|
  | image | file | 是 | 上传的图片文件 | 支持jpg/png/gif等 |
  | category | string | 否 | 分类筛选 | 电子产品 |
  | minPrice | string | 否 | 最低价格 | 100.00 |
  | maxPrice | string | 否 | 最高价格 | 1000.00 |
  | page | int | 否 | 页码 | 1 |
  | size | int | 否 | 每页大小 | 20 |
  | onlyInStock | boolean | 否 | 只显示有库存商品 | true |
- 文件限制：
  - 最大文件大小：10MB
  - 支持格式：JPEG, PNG, GIF, BMP, WebP
- 响应示例：
```json
{
  "success": true,
  "code": 200,
  "message": "以图搜图成功",
  "data": {
    "items": [
      {
        "id": 1,
        "name": "相似商品",
        "price": 999.00,
        "mainImage": "http://example.com/image1.jpg",
        "relevanceScore": 0.85
      }
    ],
    "total": 1,
    "page": 1,
    "size": 20
  }
}
```
- 失败示例：
```json
{
  "success": false,
  "code": 400,
  "message": "不支持的图片格式或文件过大",
  "data": null
}
```

