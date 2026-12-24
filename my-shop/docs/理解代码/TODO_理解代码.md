# TODO - 理解前后端代码

## 待办事项
1.  **环境对齐**: 确保本地开发时，前端 `config/env.js` 中的 `baseURL` 与后端运行的实际 IP 和端口一致。
2.  **第三方秘钥配置**: 后端 `application.yml` 中的 COS、百度 AI、极光认证等秘钥目前可能为空或为占位符，正式运行前需在 `.env` 或环境变量中配置。
3.  **数据库初始化**: 确保执行了 `javaitem/doc/sql/` 下的最新初始化脚本，特别是涉及钱包和商家进件的新表结构。
4.  **WebSocket 测试**: 在小程序环境下测试 `wsURL` 的连通性，确保防火墙或反向代理已放行 9999 端口。

## 操作指引
- **后端启动**: 在 `javaitem` 目录下运行 `mvn spring-boot:run` 或通过 IDE 启动 `HtBackendApplication`。
- **前端启动**: 使用 HBuilderX 或运行 `npm run dev:mp-weixin`，并在微信开发者工具中打开生成的 `unpackage/dist/dev/mp-weixin`。
