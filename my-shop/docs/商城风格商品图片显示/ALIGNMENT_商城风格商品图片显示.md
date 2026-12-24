# ALIGNMENT_商城风格商品图片显示

## 原始需求
- h5、App、小程序端，店铺切换成商城风格后，发布商品后商品图片没有显示出来。

## 需求理解
- 问题链路集中在 `subpages/shop/addProduct/addProduct.vue` 发布商品、`subpages/user/user.vue` 店铺首页列表刷新、`subpages/user/components/Product.vue` 商城风格商品卡片取图。
- 发布页当前已改为优先提交 `imageDocIds`、`detailDocIds`、`mainImageDocId`，列表/详情接口在不同场景下可能返回字符串数组，也可能返回媒体对象。
- 商城风格卡片取图逻辑对字符串/数组兼容较多，但对直接返回的媒体对象兼容不足，存在把有效媒体当空值处理的风险。

## 任务边界
- 仅修复店铺首页商城风格和相关商品列表的媒体字段兼容问题。
- 不修改后端接口契约，不改发布流程 UI。
- 不扩展到无关页面的大范围重构。

## 关键判断
- 更可能是前端取图兼容问题，不是图片未上传。
- 新发布商品或某些接口返回里，`mainImage` / `cover` / `imageList` 元素可能是对象，旧逻辑只按字符串处理，导致商城风格封面丢失。
