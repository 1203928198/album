# 前端店铺首页性能优化方案

## 当前分析

### 后端现状
- **优化前**: 1.2s（多个查询串行执行）
- **优化后**: 0.6s（添加数据库索引）

### 前端现状（`subpages/user/user.vue`）
1. **onLoad 阶段多个接口并行加载**：
   - `loadShopHeaderAsync()` — 获取店铺头部（轻量级）
   - `loadUserInfoAsync()` — 用户信息
   - `shopcategoryAsync()` — 分类树
   - `checkPushStatusAsync()` — 推送统计
   - `loadShopHomeAsync()` — 完整店铺数据 ⚠️ 关键路径
   - `getAlbumSettingsAsync()` — 相册设置

2. **关键接口串行问题**：
   - `loadShopHome()` 内部调用多个接口
   - 先查轻量头部 `/shop/header/link/{link}`
   - 再查完整首页 `/shop?shopId=mine`
   - 这两个接口之间没有依赖，但代码中看起来是串行的

3. **缓存策略**：
   - ✅ shopHome 有 5 分钟本地缓存
   - ⚠️ shopHeader 有 30 分钟缓存但逻辑冗余

4. **数据量问题**：
   - shopHome 返回推荐商品（8个）+ 完整元数据
   - 分类树可能 1.5MB（历史记录提到过）
   - Banner 图片列表

## 🎯 前端优化方案

### 短期（1周内快速见效）

#### 1. **shopHeader 和 shopHome 去重**（节省 50-100ms）
**问题**：前端分别调 `/shop/header/link/` 和 `/shop?shopId=mine`
- header 接口返回：shopId / ownerUserId / shopName / logo / background 等
- home 接口返回：同样的字段 + 推荐商品 + 统计

**优化**：
- 如果已有 shopHeader，复用其中的字段，不必等完整 shopHome
- 或者后端合并两个接口，一次返回

**代码改动**（`user.vue`）：
```javascript
// 优化前：
await Promise.race([initialShopHeaderPromise, userInfoPromise]);
this.loadShopHomeAsync(true);  // 需要等 header 返回再拉 home

// 优化后：使用 shopHeader 的缓存字段立即渲染头部
// shopHome 作为补充异步更新（推荐商品、统计等非关键信息）
```

#### 2. **分类树裁剪对象序列化**（节省 50-150ms）
**问题**：分类树从后端 1.5MB → 前端须遍历裁剪

**现状**（行 859-874）：
```javascript
function compactShopCategoryTree(list) {
  // 已有优化！只保留 SHOP_CATEGORY_VIEW_FIELDS
}
```

**改进**：后端直接返回裁剪后的树（只包含 id / name / icon / sortOrder / children）

**后端改动**（`ShopServiceImpl.java`）：
```java
// 在 buildHomeDTO 或新增 REST 端点时，直接返回轻量分类树
// 不返回 userId、status、time、createTime 等管理字段
```

#### 3. **推荐商品图片延迟加载**（首屏 -100ms）
**问题**：buildHomeDTO 会预加载 8 个商品的图片 URL

**优化**：
- 首屏只返回商品 ID + 名字 + 价格
- 图片 URL 在前端需要时（用户滚动到推荐区域）异步获取
- 或者在 setTimeout 200ms 后再异步加载

**代码**（`user.vue`）：
```javascript
async loadRecommendProductImages() {
  // 在 onMounted 或 scroll-to-lower 时触发
  if (!this.shopHome || !this.shopHome.productsTopN) return;
  const productIds = this.shopHome.productsTopN.map(p => p.productId);
  // 调用新接口 /shop/{shopId}/recommend-products/images
  // 批量获取图片 URL
}
```

#### 4. **首屏关键数据优先级重排**（-50ms）
**现状**（onLoad 第 2340 行）：
```javascript
await Promise.race([initialShopHeaderPromise, userInfoPromise]);
this.loadShopHomeAsync(true);  // 3s 超时
```

**改进**：
```javascript
// 并行度更高：
await Promise.all([
  this.loadShopHeaderAsync(),      // 轻量，50-100ms
  this.loadShopHomeAsync(),        // 需优化到 < 300ms
  this.loadCurrentUserProfileAsync(),  // 并行，不阻塞
]);
// 推迟加载（不在首屏关键路径）：
this.shopcategoryAsync();          // 分类树：用户点击时才真正需要
this.checkPushStatusAsync();       // 推送统计：非首屏可见
```

---

### 中期（2-3周内系统优化）

#### 5. **API 网关 + CDN 加速图片**
- 图片 Banner 走 CDN，不经后端
- 后端只返回图片 URL，前端浏览器并行下载

#### 6. **店铺首页分离：首屏 / 次屏**
```
首屏：店铺头部 + 推荐商品列表框架
次屏：分类树、动态统计、详细信息
```

前端新增接口：
- `GET /shop/header/link/{link}` — 已有 ✅
- `GET /shop/{shopId}/recommend-products` — 新增（只返回 ID + 名字）
- `GET /shop/{shopId}/recommend-products/images` — 新增（图片 URL 延迟获取）
- `GET /shop/{shopId}/categories` — 现有改进（裁剪对象）

#### 7. **前端状态管理优化**
- 使用 Pinia 或 Vuex 共享 shopHome 状态，避免重复请求
- 实现 `stale-while-revalidate`：缓存即时显示，后台无感刷新

---

### 长期（1个月+）

#### 8. **实时推送系统**（WebSocket）
- 店铺统计变化不轮询，改推送
- 推荐商品更新实时通知

#### 9. **Service Worker 缓存策略**
- 离线优先：shopHome 和分类树走 SW Cache
- 网络优先后备缓存：图片、静态资源

#### 10. **渲染优化**
- 虚拟滚动：商品列表只渲染可见区域（100 条商品时明显）
- 图片懒加载 + 低质占位图

---

## 📊 预期效果

| 优化项 | 耗时减少 | 优先级 |
|--------|--------|--------|
| 1. header/home 去重 | -50ms | 🔴 高 |
| 2. 分类树后端裁剪 | -50ms | 🟡 中 |
| 3. 推荐商品图片延迟 | -100ms | 🟡 中 |
| 4. 首屏优先级重排 | -50ms | 🟡 中 |
| 5. CDN 加速 | -100ms | 🟢 低 |
| **合计** | **-350ms** | |

### 总体时间线
- **当前后端优化后**: 0.6s（后端） + 800ms（前端） = **1.4s 总耗时**
- **前端短期优化**: -200ms → **1.2s**
- **前端中期优化**: -150ms → **1.05s**
- **目标**: < **1.0s**（业界标准）

---

## 实施步骤

### 第1周：高优先级快速修复
1. 优化 header/home API 调用顺序
2. 后端返回裁剪分类树
3. 推荐商品图片延迟加载

### 第2-3周：中等优化
1. 新增图片 URL 异步接口
2. 分离首屏/次屏数据
3. 优化缓存策略

### 第4周+：长期优化
1. Service Worker 集成
2. 虚拟滚动列表
3. 实时推送系统

