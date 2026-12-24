/** 仅保存可展示的上传地址，不把服务器磁盘 filePath 当成 URL。 */
export function uploadedImageUrl(response) {
  const body = response?.data
  if (!body || body.code !== 200 || body.success === false) throw new Error(body?.message || '图片上传失败')
  const data = body.data || {}
  const url = String(data.fileUrl || data.url || '').trim()
  if (!/^https?:\/\/[^\s]+$/i.test(url)) throw new Error('上传未返回可访问的图片地址，请检查文件服务配置')
  return url
}
