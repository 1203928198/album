# DESIGN: 修复图片加载失败

## 核心逻辑修改方案

### `resolveAssetUrl` 逻辑重构

```mermaid
graph TD
    A[开始] --> B{rawUrl 是否有效?}
    B -- 否 --> C[返回空字符串]
    B -- 是 --> D[清洗路径: 去空格, 统一反斜杠]
    D --> E{是否为 data/blob?}
    E -- 是 --> F[返回原路径]
    E -- 否 --> G{是否包含 http?}
    G -- 是 --> H{是否为 localhost?}
    H -- 是 --> I[替换为 apiOrigin]
    H -- 否 --> J[返回原 URL]
    G -- 否 --> K{路径处理}
    K --> L[补全前缀 /]
    L --> M{是否为 /api/ 开头?}
    M -- 是 --> N[拼接 apiOrigin 或 currentOrigin]
    M -- 否 --> O[拼接 apiOrigin]
    N --> P[返回最终 URL]
    O --> P
```

### 关键代码变更点

在 `admin-panel/src/utils/index.js` 中：

1.  删除或注释掉以下导致路径错误的替换逻辑：
    -   `normalized = normalized.replace(/\/uploads\//g, '')`
    -   `normalized = normalized.replace(/^\/api\/file(?=\/|$)/, '/api/files')` 等

2.  优化 Origin 拼接：
    ```javascript
    if (normalized.startsWith('/api/')) {
      // 优先使用 apiOrigin (后端地址)，如果不存在则回退到 currentOrigin (依赖前端代理)
      const base = apiOrigin || currentOrigin
      return `${base}${normalized}`
    }
    ```

## 模块依赖
-   `@/config/env`: 获取 `getBaseURL`。
-   `utils/index.js`: 提供 `getApiOrigin`。
