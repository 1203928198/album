const STORAGE_KEY = '__share_shop_session__'

/**
 * 【2026-10-26 新增】分享进店会话的有效期（毫秒）：2 小时。
 *
 * 背景：会话原本只写了 ts 却从不校验，等于**永不过期**。
 *   后果：用户昨天从 A 店分享链接进来过，今天直接打开 B 店的普通链接，
 *   会话里的 A 店 shopLink 仍会被当成当前店铺（buildShareShopUrl 会补上它，
 *   ProductList 跳日期页时也会带上它）→ 请求按 A 店查 → 报「店铺不存在」。
 *   实测：Clean 掉 localStorage 后只要再打开一次旧分享链接，旧 shopLink 就会被重新写回，继续串。
 *
 * 为什么是 2 小时：分享进店是"一次浏览会话"的语义，正常浏览不会超过 2 小时；
 *   超时后会话自动作废、退回 userId 口径，宁可多一次降级也不要长期串店。
 *
 * 兼容：ts 缺失（老数据）按"已过期"处理，直接清掉，避免历史脏数据继续生效。
 */
export const SHARE_SHOP_SESSION_TTL = 2 * 60 * 60 * 1000

function normalizeValue(value) {
  if (value === undefined || value === null) return ''
  return String(value).trim()
}

function encodeParams(params) {
  return Object.keys(params || {})
    .filter((key) => params[key] !== undefined && params[key] !== null && params[key] !== '')
    .map((key) => `${encodeURIComponent(key)}=${encodeURIComponent(String(params[key]))}`)
    .join('&')
}

export function initShareShopSession(options = {}) {
  const fromShare = normalizeValue(options.from) === 'share'
  if (!fromShare) return null

  const current = getShareShopSession() || {}
  const shopLink = normalizeValue(options.shopLink) || normalizeValue(current.shopLink)
  const userId = normalizeValue(options.userId || options.shopUserId) || normalizeValue(current.userId)
  const session = {
    from: 'share',
    shopLink,
    userId,
    ts: Date.now()
  }
  uni.setStorageSync(STORAGE_KEY, session)
  return session
}

/**
 * 读取当前分享进店会话；不存在 / 结构不对 / 已过期一律返回 null。
 *
 * 【2026-10-26 变更】新增 TTL 校验（见 {@link SHARE_SHOP_SESSION_TTL}）。
 * 过期时顺手把存储清掉，避免下一次读取还要再算一遍，也让"过期即失效"在
 * 所有调用方（buildShareShopUrl / getShareShopLink / isShareShopSession …）上口径一致。
 */
export function getShareShopSession() {
  const session = uni.getStorageSync(STORAGE_KEY)
  if (!session || session.from !== 'share') return null
  const ts = Number(session.ts || 0)
  // ts 缺失或已超过有效期 → 视为无效会话，清掉后返回 null
  if (!ts || Date.now() - ts > SHARE_SHOP_SESSION_TTL) {
    uni.removeStorageSync(STORAGE_KEY)
    return null
  }
  return session
}

export function updateShareShopSession(patch = {}) {
  const current = getShareShopSession() || { from: 'share' }
  const normalizedPatch = { ...(patch || {}) }
  if ('shopLink' in normalizedPatch && !normalizeValue(normalizedPatch.shopLink)) {
    delete normalizedPatch.shopLink
  }
  if ('userId' in normalizedPatch && !normalizeValue(normalizedPatch.userId)) {
    delete normalizedPatch.userId
  }
  const next = {
    ...current,
    ...normalizedPatch,
    from: 'share',
    ts: Date.now()
  }
  uni.setStorageSync(STORAGE_KEY, next)
  return next
}

export function isShareShopSession() {
  return !!getShareShopSession()
}

export function isGuestShopMode() {
  return isShareShopSession() && !uni.getStorageSync('token')
}

export function getShareShopLink() {
  const session = getShareShopSession()
  return session ? normalizeValue(session.shopLink) : ''
}

export function getShareShopUserId() {
  const session = getShareShopSession()
  return session ? normalizeValue(session.userId) : ''
}

export function buildShareShopUrl(path, params = {}) {
  const session = getShareShopSession()
  const merged = {
    ...(params || {})
  }
  if (session) {
    const paramUserId = normalizeValue(merged.userId || merged.shopUserId)
    const sessionUserId = normalizeValue(session.userId)
    const sameOwner = !paramUserId || !sessionUserId || paramUserId === sessionUserId
    if (sameOwner) {
      if (!merged.from) merged.from = 'share'
      if (!normalizeValue(merged.shopLink) && session.shopLink) merged.shopLink = session.shopLink
      if (!paramUserId && session.userId) merged.userId = session.userId
    }
  }
  const query = encodeParams(merged)
  return query ? `${path}?${query}` : path
}

export function getShareShopRootUrl() {
  const session = getShareShopSession()
  if (!session) return '/pages/index/index'
  return buildShareShopUrl('/subpages/user/user', {
    userId: session.userId,
    shopLink: session.shopLink
  })
}

export function backToShareShopRoot(options = {}) {
  const url = getShareShopRootUrl()
  const method = options.redirect ? 'redirectTo' : 'navigateTo'
  uni[method]({
    url,
    fail: () => {
      uni.reLaunch({ url })
    }
  })
}

export function clearShareShopSession() {
  uni.removeStorageSync(STORAGE_KEY)
}
