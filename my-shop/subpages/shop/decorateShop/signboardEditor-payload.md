# 店铺招牌编辑器 - 回传参数说明

> 来源：`signboardEditor.vue` → `finish()` 方法

## 回传方式

| 通道 | 方式 | 说明 |
|------|------|------|
| EventChannel | `channel.emit('signboardEditorDone', payload)` | 主通道，父页通过 `res.eventChannel.on` 接收 |
| Storage 兜底 | `uni.setStorageSync('__shop_signboard_editor_result__', JSON.stringify(payload))` | 兼容微信端 emit 与 navigateBack 竞态导致父页未收到数据的情况 |

## payload 字段

| 字段 | 类型 | 说明 |
|------|------|------|
| `style` | `string` | 招牌样式 id，取值见下方枚举 |
| `bgPreview` | `string` | 背景图预览地址（本地临时路径或远程 URL），非 fullscreen 样式时可选 |
| `localBgPath` | `string` | 背景图本地临时路径，供父页执行上传；用户未重新选择图片时为空串 |
| `productItems` | `Array<ProductItem>` | 全屏轮播样式下的商品列表 |

### style 枚举值

| id | 名称 |
|------|------|
| `default` | 默认 |
| `classic` | 经典 |
| `minimal` | 极简 |
| `fullscreen` | 全屏轮播 |

### ProductItem 结构

| 字段 | 类型 | 说明 |
|------|------|------|
| `name` | `string` | 用户填写的导航名称（最长 10 字） |
| `product` | `object \| null` | 选中的商品对象（含 `id` / `name` / `image` 等），未选择时为 `null` |

## 父页消费逻辑（decorateShop.vue）

```
eventChannel.on('signboardEditorDone', payload) →
  ├─ payload.style        → 更新 signboardStyle
  ├─ payload.localBgPath  → 调用 uploadImage() 上传背景图
  └─ payload              → 整体存入 signboardEditorData，持久化到本地存储
```

## JSON 样例数据

### 默认/经典/极简样式（无商品列表）

```json
{
  "style": "classic",
  "bgPreview": "http://tmp/wx1234567890.jpg",
  "localBgPath": "http://tmp/wx1234567890.jpg",
  "productItems": []
}
```

### 全屏轮播样式（含商品列表）

```json
{
  "style": "fullscreen",
  "bgPreview": "",
  "localBgPath": "",
  "productItems": [
    {
      "name": "热销推荐",
      "product": {
        "id": 100234,
        "name": "夏季清凉T恤",
        "image": "https://cdn.example.com/images/tshirt.jpg"
      }
    },
    {
      "name": "新品上架",
      "product": {
        "id": 100567,
        "name": "运动休闲裤",
        "image": "https://cdn.example.com/images/pants.jpg"
      }
    },
    {
      "name": "未选商品",
      "product": null
    }
  ]
}
```

### 未选择背景图

```json
{
  "style": "default",
  "bgPreview": "",
  "localBgPath": "",
  "productItems": []
}
```
