import { resolveAssetUrl } from '@/utils'

// 聊天记录保存 /uploads 路径；视频通过后端文件接口读取，避免命中管理端首页。
export function resolveChatVideoUrl(rawUrl) {
  return resolveAssetUrl(rawUrl).replace(
    /^(https?:\/\/[^/]+)\/(?:api\/)?uploads\/chat\/media\//i,
    '$1/api/files/chat/media/'
  )
}
