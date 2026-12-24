# CONSENSUS: 修复图片加载失败

## 最终需求
修复 `admin-panel` 中 `resolveAssetUrl` 工具函数的逻辑，确保其能正确解析图片 URL，解决图片加载失败的问题。

## 技术实现方案
修改 `admin-panel/src/utils/index.js` 中的 `resolveAssetUrl` 函数：
1.  **停止自动替换 `/api/file` 为 `/api/files`**：保留原始的 `/api/file` 路径。
2.  **停止自动移除 `/uploads/`**：保留路径中的 `/uploads/` 部分。
3.  **优化 Origin 拼接**：
    -   如果路径已经是完整的 URL 且包含 `localhost`，根据 `apiOrigin` 进行转换。
    -   如果路径以 `/` 开头且不是 `/api/` 开头，拼接 `apiOrigin`。
    -   如果路径以 `/api/` 开头，根据环境决定是使用 `currentOrigin`（依赖代理）还是 `apiOrigin`（直连后端）。

## 任务边界
-   仅修改 `admin-panel` 目录下的 `resolveAssetUrl`。
-   不修改后端接口。
-   不修改 uni-app 端的 `normalizeImageUrl`（除非后续验证发现也存在同样问题，当前任务聚焦于 admin-panel）。

## 验收标准
-   在 `MarketingDownload` 页面上传图片后，预览图能正常显示。
-   控制台不再报图片 404 错误。
