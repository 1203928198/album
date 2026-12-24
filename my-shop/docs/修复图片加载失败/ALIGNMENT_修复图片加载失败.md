# ALIGNMENT: 修复图片加载失败

## 项目背景
该项目是一个基于 Vue 3 + Element Plus 的管理后台（`admin-panel`），以及一个基于 uni-app 的移动端。用户反馈在管理后台中图片加载失败。

## 需求理解
用户在 `admin-panel` 中上传图片或查看包含图片的页面时，图片无法正常显示，报错“图片加载失败”。

## 故障分析
通过对 `admin-panel/src/utils/index.js` 中的 `resolveAssetUrl` 函数进行代码分析，发现以下潜在问题：
1.  **过度正则替换**：函数将路径中的 `/api/file` 强制替换为 `/api/files`。如果后端接口路径确实是 `/api/file`，则会导致 404 错误。
2.  **移除 `/uploads/`**：函数将路径中的 `/uploads/` 强制移除。如果后端资源路径依赖于该前缀，会导致路径错误。
3.  **Origin 处理逻辑**：在处理以 `/api/` 开头的路径时，使用了 `currentOrigin` 而非 `apiOrigin`。在某些开发环境下，如果 devServer 代理配置不当或资源不在 devServer 上，可能会导致加载失败。

## 验收标准
1.  `resolveAssetUrl` 能够正确处理后端返回的各种格式的图片路径。
2.  管理后台中的图片预览（如 `MarketingDownload` 页面）能够正常显示。
3.  不破坏现有的对本地 `localhost` 地址的兼容逻辑。

## 疑问澄清
-   **后端真实路径**：根据代码中 `upLoadImg` 使用的是 `/local-file/upload/dtot` 以及项目中大量引用 `api/file`，推测后端的主力路径应该是 `/api/file` 而非 `/api/files`。
-   **`/uploads/` 的必要性**：通常文件存储在 `uploads` 目录下，保留该路径段通常比移除它更安全。

## 解决方案预估
-   修正 `resolveAssetUrl` 中的正则替换逻辑，优先保留原始路径结构，仅进行必要的补全。
-   确保 `/api/file` 不会被错误地修改为 `/api/files`。
