# 店铺PDF文件 API 调用文档

> 接口前缀：`/shop/pdf`
> 数据来源：`shop_pdf_file` 表；文件元数据（大小/MIME/下载地址等）由 `sys_doc` 承载，前端通过返回的 `docId` 结合文档下载接口获取实际文件。
> 通用响应结构：

```json
{
  "success": true,
  "code": 200,
  "message": "操作成功",
  "data": {}
}
```

失败时 `success=false`，`code` 为 400/401/404，`message` 为错误原因，`data=null`。

---

## 1. 获取店铺启用的PDF文件列表（公开，分页）

无需登录。仅返回 `status=1`（启用）且未删除的记录，按 `sortOrder` 升序、`id` 升序排列。

- **URL**：`GET /shop/pdf/list`
- **Query 参数**：

| 参数 | 类型 | 必填 | 说明 |
|---|---|---|---|
| shopId | Long | 是 | 店铺ID（shop_info.id） |
| page | Long | 否 | 页码，默认 1，最小 1 |
| size | Long | 否 | 每页条数，默认 10，最小 1，最大 100（超出自动截断到 100） |

- **成功响应示例**：

```json
{
  "success": true,
  "code": 200,
  "message": "操作成功",
  "data": {
    "total": 25,
    "page": 1,
    "size": 10,
    "list": [
      {
        "id": 1,
        "shopId": 100,
        "userId": 200,
        "docId": 3001,
        "fileName": "产品说明书.pdf",
        "sortOrder": 0,
        "status": 1,
        "deleted": 0,
        "createTime": "2026-09-07 12:00:00",
        "updateTime": "2026-09-07 12:00:00"
      }
    ]
  }
}
```

- **data 字段说明（PageList 分页结构）**：

| 字段 | 类型 | 说明 |
|---|---|---|
| total | Long | 总记录数 |
| page | Long | 当前页码（服务端归一化后的值） |
| size | Long | 当前每页条数（服务端归一化后的值） |
| list | Array\<ShopPdfFile\> | 当前页数据 |

- **list 内字段说明（ShopPdfFile）**：

| 字段 | 类型 | 说明 |
|---|---|---|
| id | Long | 主键ID |
| shopId | Long | 店铺ID |
| userId | Long | 上传用户ID |
| docId | Long | PDF文件docId（sys_doc.id），前端据此获取文件 |
| fileName | String | 展示文件名，可能为 null（null 时回退 sys_doc.original_name） |
| sortOrder | Integer | 排序值，越小越靠前 |
| status | Integer | 1启用 0禁用 |
| deleted | Integer | 0未删 1已删（公开列表不会出现1） |
| createTime / updateTime | String | 时间字符串 |

- **失败场景**：shopId 缺失（400 参数校验错误）。

- **调用示例（前端）**：

```javascript
const res = await fetch(`/shop/pdf/list?shopId=${shopId}&page=${page}&size=${size}`)
const { success, data, message } = await res.json()
if (success) {
  // data.total 总数；data.list 当前页 ShopPdfFile 数组
}
```

---

## 2. 按ID列表批量查询店铺PDF文件（公开）

无需登录。按 `id` 列表批量查询，自动过滤已删除记录；返回结果包含启用与禁用状态，并附带文件访问地址 `fileUrl`。

- **URL**：`GET /shop/pdf/getByIds`
- **Query 参数**：

| 参数 | 类型 | 必填 | 说明 |
|---|---|---|---|
| ids | String | 是 | 逗号分隔的记录ID，如 `1,2,3`；自动去空格、去重 |

- **成功响应示例**：

```json
{
  "success": true,
  "code": 200,
  "message": "操作成功",
  "data": [
    {
      "id": 1,
      "shopId": 100,
      "userId": 200,
      "docId": 3001,
      "fileName": "产品说明书.pdf",
      "sortOrder": 0,
      "status": 1,
      "deleted": 0,
      "createTime": "2026-09-07 12:00:00",
      "updateTime": "2026-09-07 12:00:00",
      "fileUrl": "https://cdn.example.com/files/3001.pdf"
    }
  ]
}
```

- **data**：`ShopPdfFile` 数组（字段同接口1），不存在的ID不会出现在结果中。
- **fileUrl 字段说明**：由 `docId` 关联 `sys_doc` 解析出的资源访问地址，可直接用于下载/预览；解析失败或 docId 无效时为 `null`，此时可回退通过 sys_doc 下载接口获取。
- **失败场景**：
  - 400 `ids` 为空或格式错误（必须为逗号分隔的数字）。

- **调用示例（前端）**：

```javascript
const res = await fetch(`/shop/pdf/getByIds?ids=${idList.join(',')}`)
const { success, data, message } = await res.json()
if (success) {
  // data 为 ShopPdfFile 数组
}
```

---

## 3. 新增店铺PDF文件（仅店主）

需要登录（Cookie/Token 保持登录态）。服务端会校验当前登录用户必须是该店铺的店主，`userId` 由服务端自动填充，前端无需传。

- **URL**：`POST /shop/pdf`
- **Content-Type**：`application/json`
- **Body 参数**：

| 参数 | 类型 | 必填 | 说明 |
|---|---|---|---|
| shopId | Long | 是 | 店铺ID，必须是当前登录用户的店铺 |
| docId | Long | 是 | 已上传PDF的文档ID（sys_doc.id），需先走文件上传接口 |
| fileName | String | 否 | 展示文件名，不传或传空则回退 sys_doc.original_name |
| sortOrder | Integer | 否 | 排序值，默认 0，越小越靠前 |
| status | Integer | 否 | 1启用（默认）/ 0禁用 |

- **请求示例**：

```json
{
  "shopId": 100,
  "docId": 3001,
  "fileName": "产品说明书.pdf",
  "sortOrder": 0,
  "status": 1
}
```

- **成功响应**：`data` 为创建后的完整记录（结构同上表）。

```json
{
  "success": true,
  "code": 200,
  "message": "操作成功",
  "data": {
    "id": 5,
    "shopId": 100,
    "userId": 200,
    "docId": 3001,
    "fileName": "产品说明书.pdf",
    "sortOrder": 0,
    "status": 1,
    "deleted": 0,
    "createTime": "2026-09-07 12:00:00",
    "updateTime": "2026-09-07 12:00:00"
  }
}
```

- **失败场景**：
  - 401 未登录；
  - 400 店铺ID/docId 为空、店铺不存在、当前用户不是店主（"无权操作该店铺"）、status 取值非法。

- **调用示例（前端）**：

```javascript
const res = await fetch('/shop/pdf', {
  method: 'POST',
  headers: { 'Content-Type': 'application/json' },
  body: JSON.stringify({ shopId, docId, fileName })
})
const { success, data, message } = await res.json()
```

---

## 4. 删除店铺PDF文件（仅店主）

需要登录。逻辑删除（`deleted=1`），删除后公开列表与管理列表均不再返回。仅店铺本人可删。

- **URL**：`DELETE /shop/pdf/{id}`
- **Path 参数**：

| 参数 | 类型 | 必填 | 说明 |
|---|---|---|---|
| id | Long | 是 | 店铺PDF文件记录ID（shop_pdf_file.id，非 docId） |

- **成功响应**：

```json
{
  "success": true,
  "code": 200,
  "message": "操作成功",
  "data": null
}
```

- **失败场景**：
  - 401 未登录；
  - 404 记录不存在（或已删除）；
  - 400 当前用户不是该店铺店主。

- **调用示例（前端）**：

```javascript
const res = await fetch(`/shop/pdf/${recordId}`, { method: 'DELETE' })
const { success, message } = await res.json()
```

---

## 备注

1. `id`（shop_pdf_file.id）与 `docId`（sys_doc.id）是两个不同概念：列表/删除操作用 `id`，文件本体下载用 `docId`。
2. 归属校验规则：写操作要求当前登录用户 = `shop_info.user_id`（店铺店主）。
3. 删除为逻辑删除，数据库记录保留，前端无需处理。
4. 首页预览图：新增PDF后服务端异步渲染第1页为JPG，与PDF同路径同名、仅后缀 `.jpg`（即 `fileUrl` 的后缀替换结果），前端可直接按此规则拼地址；刚创建时可能尚未就绪（404），请降级占位图。
