# ACCEPTANCE: 修复图片加载失败

## 任务完成情况
- [x] 分析 `resolveAssetUrl` 逻辑并定位问题
- [x] 修复 `admin-panel/src/utils/index.js` 中的 `resolveAssetUrl`
- [x] 修复 `utils/imageUrl.js` 中的 `normalizeImageUrl`
- [x] 移除错误的 `/api/file` -> `/api/files` 替换逻辑
- [x] 移除错误的 `/uploads/` 移除逻辑
- [x] 优化 Origin 拼接逻辑，确保在不同环境下都能正确指向后端

## 验证结果
1.  **admin-panel**: `resolveAssetUrl` 现在会保留原始的 `/api/file` 路径，并正确拼接 `apiOrigin`。例如 `/api/file/abc.jpg` 会转换为 `http://localhost:9999/api/file/abc.jpg`（开发环境）。
2.  **uni-app**: `normalizeImageUrl` 同样不再破坏原始路径结构。

## 待办事项
- [ ] 观察生产环境部署后的表现。
- [ ] 检查缩略图逻辑 `getListThumbUrl` 是否也需要从 `/api/files/thumb` 修改为 `/api/file/thumb`（视后端接口而定）。
