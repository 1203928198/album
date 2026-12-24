# DESIGN_商城风格商品图片显示

```mermaid
flowchart LR
A[发布商品 addProduct.vue] --> B[后端保存 imageDocIds/mainImageDocId]
B --> C[店铺首页 user.vue 拉取商品列表/单商品详情]
C --> D[Product.vue 商城风格卡片]
C --> E[ProductList.vue 普通商品列表]
D --> F[封面图显示]
E --> F
```

## 设计说明
- 在 `Product.vue` 的媒体列表提取中增加单个媒体对象识别能力。
- 在 `ProductList.vue` 中同步同样的兼容逻辑，避免商城风格与普通列表分叉。
- 在 `user.vue` 的分享商品图提取里补充对象转 URL 的兜底，避免后续分享图也读不到媒体对象。

## 风险控制
- 仅在检测到对象且包含媒体关键字段时才作为媒体处理，避免把普通业务对象误判成图片。
