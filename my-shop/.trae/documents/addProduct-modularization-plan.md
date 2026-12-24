# addProduct.vue 模块化优化实施计划

## 摘要

将 `subpages/shop/addProduct/addProduct.vue` 从单一 2000+ 行的巨石组件拆分为 6 个职责单一的 mixin 与 6 个纯函数 helper，主文件已精简至约 867 行。本次剩余工作为：**编译验证、潜在问题修复、清理与回归检查**，确保重构不引入运行时或编译期回归。

## 当前状态分析

### 已完成的拆分

| 文件                             | 职责                                       | 行数    |
| ------------------------------ | ---------------------------------------- | ----- |
| `addProduct.vue`               | 模板、核心 data、onLoad/onUnload、组件注册、mixin 组合 | \~867 |
| `mixins/productCoreMixin.js`   | 数据初始化、选择器、标签、UI 交互、编辑回显                  | 262   |
| `mixins/productMediaMixin.js`  | 主图/详情图上传、同步、云空间配额                        | 399   |
| `mixins/productPriceMixin.js`  | 加价规则、价格解析/格式化、手动价格变化                     | 125   |
| `mixins/productSpecMixin.js`   | 规格编辑、价格区间计算、模板转换                         | 246   |
| `mixins/productAiMixin.js`     | 条形码/货号识别（文案 + 图片）                        | 162   |
| `mixins/productSubmitMixin.js` | 发布校验、参数组装、提交                             | 245   |
| `helpers/mediaHelpers.js`      | 媒体 URL 处理、归一化                            | 129   |
| `helpers/priceHelpers.js`      | 价格解析与区间计算                                | 52    |
| `helpers/specHelpers.js`       | 规格数据转换                                   | 153   |
| `helpers/submitHelpers.js`     | 发布校验与参数归一化                               | 88    |
| `helpers/dataNormalize.js`     | JSON/价格/文档 ID 归一化                        | 57    |
| `helpers/aiHelpers.js`         | 识别正则配置                                   | 17    |

### Git 状态

- `subpages/shop/addProduct/addProduct.vue`：已修改（重构后的主文件）
- `subpages/shop/addProduct/mixins/`：未跟踪（新增）
- `subpages/shop/addProduct/helpers/`：未跟踪（新增）
- `subpages/shop/addProduct/` 下无 `*patch*`、`*methods*`、`.bak`、`.old` 等遗留文件

### 已知的 mixin 依赖关系

- `productCoreMixin` → `helpers/dataNormalize.js`, `helpers/mediaHelpers.js`, `helpers/specHelpers.js`
- `productMediaMixin` → `helpers/mediaHelpers.js`
- `productPriceMixin` → `helpers/priceHelpers.js`
- `productSpecMixin` → `helpers/priceHelpers.js`, `helpers/specHelpers.js`，依赖 `productPriceMixin.applyPriceMarkup`
- `productAiMixin` → `helpers/aiHelpers.js`，依赖 `productMediaMixin.getMediaUrl`
- `productSubmitMixin` → `helpers/submitHelpers.js`，依赖 `productMediaMixin.checkStorageQuota`

mixin 在 `addProduct.vue` 中的注册顺序已保证依赖可用：
`productCoreMixin → productMediaMixin → productPriceMixin → productSpecMixin → productAiMixin → productSubmitMixin`

## 拟议变更

### 步骤 1：编译验证

运行微信小程序开发构建：

```bash
npm run dev:mp-weixin
```

观察控制台输出，确认无编译错误、无循环依赖、无未解析模块。

### 步骤 2：修复编译/构建问题（按需）

若步骤 1 报错，按错误定位修复：

- 路径错误：检查 mixin/helper 的相对路径 `./mixins/xxx.js`、`../helpers/xxx.js`。
- 未定义变量：检查 mixin 中是否仍引用原 `addProduct.vue` 的局部 data（如 `this.uploadUrl`、`this.product`）。
- 方法缺失：检查 mixin 间依赖的方法是否在正确的 mixin 中定义。

### 步骤 3：静态代码清理

1. 删除 `subpages/shop/addProduct/addProduct_methods_patch.js`（如果存在；当前目录已不存在该文件，跳过）。
2. 检查 `addProduct.vue` 中是否仍有未使用的方法/变量残留。
3. 检查各 mixin 与 helper 中是否有遗留的 `console.log`/`console.warn` 调试语句，评估是否清理。

### 步骤 4：回归检查清单

在编译通过后，按以下清单进行功能性回归（在开发者工具或浏览器中手动验证）：

- [ ] 页面正常加载（新增/编辑/一键转存三种入口）。
- [ ] 商品描述输入正常。
- [ ] 主图上传、删除、视频上传正常。
- [ ] 主图删除后，详情图中同步的商品图同步移除；手动添加的详情图保留。
- [ ] 标签选择、谁可以看、来源选择正常回显。
- [ ] 商品属性展开/折叠正常。
- [ ] 条形码/货号从文案识别正常。
- [ ] 规格选择、多规格价格/库存/重量计算正常。
- [ ] 一键转存时加价规则正确应用。
- [ ] 发布按钮：无内容时禁用，有内容时可提交。
- [ ] 编辑商品时数据回显完整。
- [ ] 云空间不足时正确弹窗拦截。

## 假设与决策

1. **保持模板不变**：本次优化不改动 `template` 结构与样式，避免引入 UI 回归。
2. **保持 Options API**：项目基于 Vue 2 / uni-app 2.x，继续使用 `mixins` 而非 Composition API。
3. **helper 为纯函数**：helper 中不访问 `this`，便于测试和复用。
4. **mixin 按职责而非按页面拆分**：一个 mixin 内聚一类业务行为，如媒体、价格、规格、AI、提交。
5. **不超出** **`addProduct`** **目录**：所有新增/修改文件均位于 `subpages/shop/addProduct/` 内，不污染项目其他模块。

## 验证步骤

1. 用户手动确认编译成功。
2. 执行回归检查清单。
3. 检查 Git diff，确认无意外修改。
4. 向用户汇报：文件行数变化、拆分结构、验证结果。
5. 如果用户确认，提交本次重构变更。

