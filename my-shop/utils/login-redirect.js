import { getH5ShortLinkFromPath, getH5BareHost, isPlatformApiHost } from '@/utils/h5ShopEntry.js'

const REDIRECT_KEY = '__login_redirect_url__'

const LOGIN_WHITELIST = [
  '/subpages/login/login',
  '/subpages/login/resetPassword',
  '/subpages/login/forceLogin',
  '/subpages/login/quickLogin',
  '/subpages/login/phoneLogin',
  '/subpages/login/phoneLogincpopy',
  '/subpages/login/H5Login',
  '/subpages/login/weixinReturn'
]

const PUBLIC_PATH_PREFIXES = [
  ...LOGIN_WHITELIST,
  '/subpages/agreement/',
  '/subpages/payment/bridge'
]

// 启动/过渡页：永远不会作为登录后的跳转目标。
// 冷启动时 fullPath 即为该页，若被存为 redirect 会在登录完成后 reLaunch 回启动页，
// 再经启动页 switchTab 回到动态页，造成白屏闪一下重新进入页面。
const BOOT_PAGE = '/pages/index/start'

let redirecting = false

function buildQuery(params = {}) {
  const entries = Object.entries(params).filter(([, value]) => value !== undefined && value !== null && value !== '')
  if (entries.length === 0) return ''
  return entries
    .map(([key, value]) => `${encodeURIComponent(key)}=${encodeURIComponent(String(value))}`)
    .join('&')
}

export function getCurrentFullPath() {
  const pages = getCurrentPages()
  if (!pages || pages.length === 0) return ''
  const currentPage = pages[pages.length - 1]
  const path = currentPage?.route ? `/${currentPage.route}` : ''
  if (!path) return ''
  const query = buildQuery(currentPage?.options || {})
  return query ? `${path}?${query}` : path
}

export function isPublicEntryPath(path = '') {
  if (!path) return false
  return PUBLIC_PATH_PREFIXES.some(prefix => path.startsWith(prefix))
}

/**
 * H5 是否是「链接店铺」入口。
 *
 * - 短链：路径段就是相册后缀（如 https://31.100xc.top/a31485i8），可同步判定；
 * - 自有域名：裸域名访问（Host 由部署器反代到本 H5），是否真的绑了店铺要问后端，
 *   这里只做"看起来是自有域名"的粗判 —— 真正的目的地在 App.vue / start.vue 解析，
 *   解析不到店铺时会照常落到登录页（＝平台聚合端 web 的行为）。
 *
 * 非 H5 平台两个取值都是空串，恒返回 false，不影响小程序 / App。
 */
function isH5LinkShopEntry() {
  try {
    if (getH5ShortLinkFromPath()) return true
    const host = getH5BareHost()
    return !!host && !isPlatformApiHost(host)
  } catch (e) {
    return false
  }
}

function parseQueryString(query = '') {
  const result = {}
  const text = query.startsWith('?') ? query.substring(1) : query
  text.split('&').forEach((pair) => {
    if (!pair) return
    const index = pair.indexOf('=')
    const key = index >= 0 ? pair.substring(0, index) : pair
    const value = index >= 0 ? pair.substring(index + 1) : ''
    if (!key) return
    result[decodeURIComponent(key)] = decodeURIComponent(value)
  })
  return result
}

export function isShareShopEntryUrl(url = '') {
  if (!url) return false
  const index = url.indexOf('?')
  const path = index >= 0 ? url.substring(0, index) : url
  const query = index >= 0 ? url.substring(index + 1) : ''
  const normalizedPath = path.startsWith('/') ? path : `/${path}`
  const params = parseQueryString(query)
  let isShareEntry = params.from === 'share'
  // #ifdef H5
  isShareEntry = isShareEntry || !!params.shopLink
  // #endif
  // 【2026-10-25 新增 dateProducts】时间组（某一天的店铺商品列表）也属于分享进店的落地页。
  // 背景：dateProducts 是从店铺页/定位弹窗按日期下钻进来的页面，分享卡片（onShareAppMessage）
  //   生成的就是 /subpages/user/dateProducts?from=share&shopLink=...&date=...
  //   它本来就被当作对外分享链接，但漏在了这份白名单外。
  // 问题：H5 下 enforceLoginOnEntry() 用本函数判断"是否公开入口"，不在名单里 → 直接
  //   reLaunch 到登录页，游客点分享链接永远看不到该时间组（实测复现）。
  // 改法：把 /subpages/user/dateProducts 加入名单，与店铺页 / 商品列表页 / 商品详情页同级。
  // 注意：仍要求同时带 shopLink（见上面的 && !!params.shopLink），
  //   所以只是"带店铺的分享链接可匿名浏览"，不等于整页对匿名全开放。
  return isShareEntry
    && !!params.shopLink
    && (
      normalizedPath === '/subpages/user/user'
      || normalizedPath === '/subpages/productList/productList'
      || normalizedPath === '/subpages/shop/productDetail/productDetail'
      || normalizedPath === '/subpages/user/dateProducts'
    )
}

/**
 * 【2026-10-30 需求「部分店铺首次打开，异常弹出登录界面」】
 * 是否是「自有域名配置中 / 加载失败」的落地提示页
 * （pages/index/start?domainPending=1 或 ?domainError=1）。
 *
 * 为什么需要单独判定：main.js 的全局 mixin 在每个页面 onShow 都会调 enforceLoginOnEntry()，
 * 无 token 时会把非公开页面统一 reLaunch 到登录页 —— 提示页本身不能被这样带走，
 * 否则"域名未生效"最终还是会显示成登录界面（等于没修）。
 */
export function isDomainPendingUrl(url = '') {
  if (!url) return false
  const [path, query = ''] = String(url).split('?')
  if (path !== BOOT_PAGE) return false
  return /(^|&)(domainPending|domainError)=/.test(query)
}

export function isPublicEntryUrl(url = '') {
  if (!url) return false
  const path = url.split('?')[0]
  return isPublicEntryPath(path) || isShareShopEntryUrl(url) || isDomainPendingUrl(url)
}

/**
 * 【2026-10-30 需求「部分店铺首次打开，异常弹出登录界面」】
 * 当前是否处于「店铺访客浏览」上下文：
 *   H5 + 本地没有 token + 地址里带 shopLink + 落在 /subpages/ 下的店铺相关页面。
 *
 * 用途：给 utils/http.js 判断"游客正在逛店"。原来 http.js 只要遇到一个
 * 非 /public/、不在白名单里的请求，就直接 redirectToLogin → reLaunch 登录页，
 * 于是带 shopLink 的店铺落地页（尤其绑了自有域名、首屏还有其它读取请求时）
 * 会把游客弹到登录界面。
 *
 * 约束（保守，避免把"该登录的地方"也豁免掉）：
 *   · 有 token 一律返回 false —— 登录用户完全不受影响；
 *   · 地址里必须出现 shopLink= —— 只有进店落地页才算访客浏览；
 *   · 只认 /subpages/ 下的页面 —— 平台自己的首页/我的等页面仍走原有强制登录。
 */
export function isGuestShopBrowseContext() {
  // #ifdef H5
  try {
    if (uni.getStorageSync('token')) return false
    if (typeof window === 'undefined' || !window.location) return false
    const loc = window.location
    const text = `${loc.pathname || ''}${loc.search || ''}${loc.hash || ''}`
    if (text.indexOf('shopLink=') < 0) return false
    return /\/subpages\//.test(text)
  } catch (e) {
    return false
  }
  // #endif
  // 非 H5 平台（小程序 / APP）不启用访客豁免，行为与改动前一致
  return false
}

export function setPostLoginRedirect(url) {
  if (!url) return
  const path = url.split('?')[0]
  if (path === BOOT_PAGE) return
  if (isPublicEntryUrl(url)) return
  uni.setStorageSync(REDIRECT_KEY, url)
}

export function consumePostLoginRedirect() {
  const url = uni.getStorageSync(REDIRECT_KEY)
  if (url) {
    uni.removeStorageSync(REDIRECT_KEY)
  }
  return url
}

export function navigateAfterLogin(fallbackUrl = '/pages/index/index') {
  const target = consumePostLoginRedirect() || fallbackUrl
  uni.reLaunch({ url: target })
}

export function enforceLoginOnEntry() {
  const token = uni.getStorageSync('token')
  if (token) {
    redirecting = false
    return
  }

  const silentLoginInProgress = uni.getStorageSync('__silent_login_in_progress__')
  if (silentLoginInProgress) return

  // #ifdef H5
  // 链接店铺入口（短链 https://域名/<后缀>，或商户绑定的自有域名）：
  // **游客不需要登录即可浏览该店铺**（甲方 2026-09-28）。
  //
  // 这里必须看**浏览器地址**：链接店铺落地时页面栈里的当前页是落地页
  // pages/index/start，用页面栈判断会把它当普通页面 → 同步 reLaunch 登录页 →
  // 落地页被卸载（它的跳转定时器一并被清掉）→ 游客永远进不去店铺。
  // 目的地在 App.vue / pages/index/start.vue 里按同一套口径（utils/h5ShopEntry.js）解析。
  if (isH5LinkShopEntry()) {
    redirecting = false
    return
  }
  // #endif

  let currentUrl = getCurrentFullPath()

  // #ifdef H5
  // H5 history 模式下页面栈可能尚未就绪，getCurrentFullPath() 会返回空字符串。
  // 此时从 window.location 获取当前路径作为回退，确保分享入口 URL 能被正确识别。
  if (!currentUrl) {
    try {
      if (typeof window !== 'undefined' && window.location) {
        const pathname = window.location.pathname || ''
        const search = window.location.search || ''
        currentUrl = `${pathname}${search}`
      }
    } catch (e) {}
  }
  // #endif

  if (isPublicEntryUrl(currentUrl)) {
    redirecting = false
    return
  }

  if (redirecting) return
  redirecting = true

  if (currentUrl) {
    setPostLoginRedirect(currentUrl)
  }

  // #ifdef H5
  uni.reLaunch({ url: '/subpages/login/login' })
  return
  // #endif

  uni.$emit('REQUEST_SILENT_LOGIN', { targetUrl: currentUrl })
  setTimeout(() => {
    redirecting = false
  }, 1500)
}
