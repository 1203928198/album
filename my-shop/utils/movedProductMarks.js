const MOVED_MARKS_PREFIX = 'move_moved_products_'
const MOVED_MARKS_REVISION = 'move_moved_marks_revision'

export function getMovedMarksRevision() {
  return Number(uni.getStorageSync(MOVED_MARKS_REVISION)) || 0
}

// 本地标记只是缓存。删除成功后统一失效，仍存在商品的标记由后端查询补充。
export function invalidateMovedMarksAfterDeletion(options, response) {
  if (String(options.method || '').toUpperCase() !== 'POST') return false
  const url = String(options.url || '').split(/[?#]/)[0]
  if (!/\/product\/(?:delete\/[^/]+|batch\/delete)$/.test(url)) return false
  if (!response || Number(response.code) !== 200 || response.success === false || response.data === false) return false
  const data = response.data || {}
  if (data.successCount != null && Number(data.successCount) <= 0) return false
  const keys = (uni.getStorageInfoSync() || {}).keys || []
  keys.filter(key => key.startsWith(MOVED_MARKS_PREFIX)).forEach(key => uni.removeStorageSync(key))
  uni.setStorageSync(MOVED_MARKS_REVISION, Math.max(Date.now(), getMovedMarksRevision() + 1))
  return true
}
