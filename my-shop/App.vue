<script>
import { get, post, resetLoginRedirectFlag } from '@/utils/http.js'
import { saveProductDetailStyle } from '@/utils/productDetailStyle.js'
import { consumePostLoginRedirect, getCurrentFullPath, isPublicEntryPath, isPublicEntryUrl, setPostLoginRedirect } from '@/utils/login-redirect.js'
import { getH5ShortLinkFromPath, getH5BareHost, isPlatformApiHost, buildShopEntryPath, resolveShopLinkByDomain, DOMAIN_LOOKUP_REASON } from '@/utils/h5ShopEntry.js'
import { captureMarketingCopyEntry } from '@/utils/marketingNavigation.js'
import { captureFxUserId } from '@/utils/shareUtil.js'
import { initNetworkMonitor } from '@/utils/networkMonitor.js'
import { initJpush, bindJpushDevice, unbindJpushDevice } from '@/utils/jpush.js'
import { initOnlineStatusBridge } from '@/utils/onlineStatus.js'
import { syncMailboxUnreadBadge } from '@/utils/tabBar.js'
import { getShareReturnRefreshDelay } from '@/utils/productTimeline.js'
import { initNetworkErrorReporter, markNetworkLifecycle } from '@/utils/networkErrorReporter.js'
// #ifdef MP-WEIXIN
import { ensureMiniProgramSession, hasMiniProgramSession, registerMiniProgramSilentLogin } from '@/utils/miniProgramSession.js'
// #endif

function buildQuery(params = {}) {
  const entries = Object.entries(params).filter(([, value]) => value !== undefined && value !== null && value !== '')
  if (entries.length === 0) return ''
  return entries
    .map(([key, value]) => `${encodeURIComponent(key)}=${encodeURIComponent(String(value))}`)
    .join('&')
}

function buildFullPathFromOptions(options = {}) {
  const rawPath = options && options.path ? `/${options.path}` : ''
  if (!rawPath) return getCurrentFullPath()
  const query = buildQuery((options && options.query) || {})
  return query ? `${rawPath}?${query}` : rawPath
}

const MINI_PROGRAM_PAY_RETURN_KEY = '__mini_program_pay_return__'
let lastMiniProgramPayReturnSignature = ''

function parseQueryString(raw = '') {
  const source = String(raw || '').replace(/^[^?]*\?/, '').replace(/^\/+/, '')
  const query = source.indexOf('?') >= 0 ? source.split('?').pop() : source
  const result = {}
  if (!query) return result
  query.split('&').forEach((segment) => {
    if (!segment) return
    const [rawKey, ...rest] = segment.split('=')
    const key = decodeURIComponent(rawKey || '').trim()
    if (!key) return
    const value = decodeURIComponent(rest.join('=') || '')
    result[key] = value
  })
  return result
}

function extractMiniProgramPayReturn(options = {}) {
  const merged = Object.assign({}, (options && options.query) || {})

  try {
    const path = options && options.path ? String(options.path) : ''
    if (path && path.indexOf('?') >= 0) {
      Object.assign(merged, parseQueryString(path))
    }
  } catch (e) {}

  // #ifdef APP-PLUS
  try {
    const runtimeArgs = plus && plus.runtime ? plus.runtime.arguments : ''
    if (runtimeArgs) {
      Object.assign(merged, parseQueryString(runtimeArgs))
    }
  } catch (e) {}
  // #endif

  if (!merged.payResult) {
    return null
  }

  return {
    payResult: String(merged.payResult || ''),
    orderNo: String(merged.orderNo || ''),
    bridgeNo: String(merged.bridgeNo || ''),
    bizType: String(merged.bizType || ''),
    handledAt: Date.now()
  }
}

function dispatchMiniProgramPayReturn(options = {}) {
  const payload = extractMiniProgramPayReturn(options)
  if (!payload || !payload.payResult) return

  const signature = [payload.payResult, payload.bizType, payload.orderNo, payload.bridgeNo].join('|')
  if (signature && signature === lastMiniProgramPayReturnSignature) {
    return
  }
  lastMiniProgramPayReturnSignature = signature

  uni.setStorageSync(MINI_PROGRAM_PAY_RETURN_KEY, payload)
  setTimeout(() => {
    uni.$emit('MINI_PROGRAM_PAY_RETURN', payload)
  }, 50)
}

function getH5DirectShopLink() {
  // 判定规则见 utils/h5ShopEntry.js（H5 history 路由下链接店铺的真实入口是路径段）
  return getH5ShortLinkFromPath()
}

function redirectH5DirectShopLink() {
  // #ifdef H5
  const shopLink = getH5DirectShopLink()
  if (!shopLink) return false
  return reLaunchH5ToShop(shopLink)
  // #endif
  return false
}

/** 统一的 H5「进入某店铺」跳转（路径=相册后缀 与 裸域名=自有域名 两条入口共用） */
function reLaunchH5ToShop(shopLink) {
  // #ifdef H5
  if (!shopLink) return false
  const target = buildShopEntryPath(shopLink)
  try {
    if (typeof window !== 'undefined' && window.location) {
      const fallbackReload = () => window.location.replace(`${window.location.origin}${target}`)
      setTimeout(() => {
        uni.reLaunch({
          url: target,
          fail: fallbackReload
        })
      }, 0)
      return true
    }
  } catch (e) {}
  uni.reLaunch({ url: target })
  return true
  // #endif
  return false
}

/**
 * 甲方需求第 1 条：**绑定 http/https 自有域名后，访问该域名应显示该域名对应的自有链接店铺**
 * （而不是默认页/别的页面）。
 *
 * <p>背景：部署器给域名生成的 nginx 配置把整站反代到 H5 上游
 * （certificate-deployer/main.go:249-287），所以裸域名打开时加载的就是这个 H5。
 * 原来 H5 只会从**路径段**推店铺（getH5DirectShopLink），裸域名（pathname 为空）
 * 推不出店铺 → 落到登录页/默认页。这里补上"Host → 店铺"这一步：调后端
 * `/public/shop/by-domain/{host}`（后端只在"审核通过 + 部署生效"时才返回店铺，见甲方第 6 条门禁），
 * 拿到相册后缀后进对应的店铺页。</p>
 *
 * <p>只处理"裸域名根路径"：任何带路径段/带 hash 路由的访问仍走原有逻辑，避免影响
 * `域名/相册后缀`（路径式短链）与各业务页面的深链。</p>
 *
 * <p>2026-09-28：入口判定与 Host 反查已抽到 utils/h5ShopEntry.js，
 * 与 H5 落地页 pages/index/start.vue 共用同一份口径。</p>
 */

// 协议纠正防死循环标记：同一 host + 目标协议只自动纠正一次，避免 https→http→https 来回跳
const DOMAIN_PROTOCOL_GUARD_KEY = '__domain_protocol_guard__'

/**
 * 【2026-10-30 需求「部分店铺首次打开，异常弹出登录界面」】
 * 访问协议与绑定协议不一致时，把浏览器整页跳到"绑定协议"上（同一 host 只跳一次）。
 *
 * 为什么必须整页跳、不能用 uni 路由：http 与 https 是不同 origin（80 vs 443 端口），
 * uni 的 reLaunch/switchTab 无法跨协议导航，只有 window.location 能让浏览器
 * 重新走一次 nginx 里另一个 server 块（部署器是按协议分别生成 server 块的）。
 *
 * @param {'http'|'https'} boundProtocol 后端告知的绑定协议
 * @param {string} host 当前访问的 hostname
 * @returns {boolean} true=已发起处理（调用方应终止后续落地/登录逻辑）
 */
function redirectH5DomainProtocol(boundProtocol, host) {
  // #ifdef H5
  try {
    const target = String(boundProtocol || '').toLowerCase() === 'https' ? 'https' : 'http'
    const loc = window.location
    const guardValue = `${host}|${target}`
    if (uni.getStorageSync(DOMAIN_PROTOCOL_GUARD_KEY) === guardValue) {
      // 纠正过一次仍然协议不匹配（多半是部署还没生效）→ 给提示页，别再跳，避免死循环
      return reLaunchH5DomainPending()
    }
    uni.setStorageSync(DOMAIN_PROTOCOL_GUARD_KEY, guardValue)
    const path = `${loc.pathname || '/'}${loc.search || ''}${loc.hash || ''}`
    window.location.replace(`${target}://${loc.host}${path}`)
    return true
  } catch (e) {
    return false
  }
  // #endif
  return false
}

/**
 * 【2026-10-30 需求「部分店铺首次打开，异常弹出登录界面」】
 * 自有域名「已绑定但未生效」或「首屏请求失败」时的落地处理。
 *
 * 以前这两种情况都会被当成"这个域名不是店铺"，无 token 时直接把游客 reLaunch 到登录页。
 * 现在改为跳启动页并带上 domainPending 标记，由 pages/index/start.vue 显示
 * "域名配置中 / 加载失败" + 「重新进入」按钮，游客不会被误导去登录。
 *
 * @returns {boolean} 恒为 true，表示本次入口已处理（调用方应停止后续逻辑）
 */
function reLaunchH5DomainPending() {
  // #ifdef H5
  uni.reLaunch({ url: '/pages/index/start?domainPending=1' })
  return true
  // #endif
  return false
}

async function redirectH5DomainShop() {
  // #ifdef H5
  const host = getH5BareHost()
  if (!host || isPlatformApiHost(host)) return false
  // 反查与缓存都在 utils/h5ShopEntry.js 里（start.vue 也用同一份，避免口径不一致）
  const lookup = await resolveShopLinkByDomain(host)
  // ① 已绑定且已生效 → 直接进店（行为与改动前一致）；顺手清掉协议纠正标记，避免影响以后的正常纠正
  if (lookup.reason === DOMAIN_LOOKUP_REASON.FOUND && lookup.shopLink) {
    try { uni.removeStorageSync(DOMAIN_PROTOCOL_GUARD_KEY) } catch (e) {}
    return reLaunchH5ToShop(lookup.shopLink)
  }
  // ② 协议不匹配（后端告诉我们绑定的是 http/https）→ 自动按绑定协议纠正一次
  if (lookup.reason === DOMAIN_LOOKUP_REASON.PROTOCOL_MISMATCH && lookup.boundProtocol) {
    return redirectH5DomainProtocol(lookup.boundProtocol, host)
  }
  // ③ 已绑定但未生效（403）或首屏请求失败（超时/5xx）→ 显示"域名配置中"提示页，
  //    绝不把游客丢到登录页（这正是甲方「部分店铺首次打开异常弹出登录界面」的主因）
  if (lookup.reason === DOMAIN_LOOKUP_REASON.NOT_READY || lookup.reason === DOMAIN_LOOKUP_REASON.FAILED) {
    return reLaunchH5DomainPending()
  }
  // ④ NOT_BOUND（后端明确"该域名没有绑定店铺"）→ 返回 false，按平台聚合端 Web 原有逻辑处理
  return false
  // #endif
  return false
}

function getH5CurrentFullPathFromLocation() {  // #ifdef H5
  try {
    if (typeof window === 'undefined' || !window.location) return ''
    const hash = window.location.hash || ''
    if (hash.indexOf('#/') === 0) {
      return hash.substring(1)
    }
    const pathname = window.location.pathname || ''
    const search = window.location.search || ''
    return `${pathname}${search}`
  } catch (e) {
    return ''
  }
  // #endif
  return ''
}

let silentLoginPromise = null

function isKnownUser() {
  const flag = uni.getStorageSync('__known_user__')
  return flag === true || flag === 'true' || flag === 1 || flag === '1'
}

async function trySilentLogin(fullPath = '') {
  const authEpoch = Number(uni.getStorageSync('__account_epoch__') || 0)
  // ========== H5 静默登录 ==========
  // 仅在检测到 OAuth 回调 code 时执行登录；不主动跳转 OAuth（需用户主动点击登录按钮）
  // #ifdef H5
  if (silentLoginPromise) return silentLoginPromise

  uni.setStorageSync('__silent_login_in_progress__', true)
  silentLoginPromise = (async () => {
    try {
      // 检查是否有 OAuth 回调 code
      const { parseWechatOAuthCallback, h5WechatLogin, cleanOAuthParams } = await import('@/utils/wechat-h5.js')
      const oauth = parseWechatOAuthCallback()
      if (!oauth || !oauth.code) {
        uni.$emit('SILENT_LOGIN_FAILED', { reason: 'no_oauth_code' })
        return false
      }

      // 构造模拟 Vue 实例用于调用 $post（静默登录场景下无组件上下文）
      const mockVm = {
        $post: (url, data, opts) => post(url, data, opts)
      }
      const result = await h5WechatLogin(oauth.code, mockVm)
      const data = result && result.data
      const token = data && data.token
      const user = data && data.user
      if (!token || !user) {
        cleanOAuthParams()
        uni.$emit('SILENT_LOGIN_FAILED', { reason: 'no_token_or_user' })
        return false
      }

      const fxUserId = uni.getStorageSync('fx_user_id')
      if (fxUserId) {
        uni.removeStorageSync('fx_user_id')
      }

      if (authEpoch !== Number(uni.getStorageSync('__account_epoch__') || 0)) return false
      const tokenWithBearer = token.startsWith('Bearer ') ? token : `Bearer ${token}`
      uni.setStorageSync('token', tokenWithBearer)
      uni.setStorageSync('id', user.userId)
      uni.setStorageSync('userInfo', user)
      uni.setStorageSync('__known_user__', true)
      uni.setStorageSync('loginMethod', 'wechat')
      resetLoginRedirectFlag()
      cleanOAuthParams()
      uni.$emit('AUTH_READY', { user })

      const referralCode = uni.getStorageSync('referral_code')
      if (referralCode) {
        try {
          await post('/commission/bind-referrer', { referralCode }, { showLoading: false, showError: false })
        } catch (e) {}
        uni.removeStorageSync('referral_code')
      }

      const target = consumePostLoginRedirect() || fullPath || '/pages/index/index'
      const current = getCurrentFullPath()

      // 如果已经在登录页登录成功，也需要跳转（避免停留在登录页）
      if (current && isPublicEntryUrl(current)) {
        uni.reLaunch({ url: '/pages/index/index' })
      }

      return true
    } catch (e) {
      uni.$emit('SILENT_LOGIN_FAILED', { reason: 'exception', error: e })
      return false
    } finally {
      resetLoginRedirectFlag()
      uni.removeStorageSync('__silent_login_in_progress__')
      silentLoginPromise = null
    }
  })()

  return silentLoginPromise
  // #endif

  // ========== 小程序静默登录 ==========
	  // #ifdef MP-WEIXIN
	  if (silentLoginPromise) return silentLoginPromise

	  uni.setStorageSync('__silent_login_in_progress__', true)
  silentLoginPromise = (async () => {
    try {
      const loginRes = await new Promise((resolve, reject) => {
        uni.login({
          success: resolve,
          fail: reject
        })
      })
      const code = loginRes && loginRes.code
      if (!code) {
        uni.$emit('SILENT_LOGIN_FAILED', { reason: 'no_code' })
        return false
      }

      const fxUserId = uni.getStorageSync('fx_user_id');
      const loginParams = { code };
      if (fxUserId) {
        loginParams.FxUserId = parseInt(fxUserId);
      }

      const result = await post('/user/auth/wxLogin', loginParams, { showLoading: false, showError: false })
      const data = result && result.data
      const token = data && data.token
      const user = data && data.user
      if (!token || !user) {
        uni.$emit('SILENT_LOGIN_FAILED', { reason: 'no_token_or_user' })
        return false
      }

      if (fxUserId) {
        uni.removeStorageSync('fx_user_id');
      }

      if (authEpoch !== Number(uni.getStorageSync('__account_epoch__') || 0)) return false
      const tokenWithBearer = token.startsWith('Bearer ') ? token : `Bearer ${token}`
      uni.setStorageSync('token', tokenWithBearer)
      uni.setStorageSync('id', user.userId)
      uni.setStorageSync('userInfo', user)
      uni.setStorageSync('__known_user__', true)
      uni.setStorageSync('loginMethod', 'wechat')
      resetLoginRedirectFlag()
      uni.$emit('AUTH_READY', { user })

      const referralCode = uni.getStorageSync('referral_code')
      if (referralCode) {
        try {
          const bindRes = await post('/commission/bind-referrer', {
            referralCode: referralCode
          }, { showLoading: false, showError: false })
          if (bindRes && bindRes.code === 200) {
            console.log('自动登录后绑定推荐人成功')
          }
        } catch (e) {
          console.error('自动登录后绑定推荐人失败:', e)
        }
        uni.removeStorageSync('referral_code')
      }

      // 静默续登留在用户当前页面，由等待中的页面/请求继续执行，避免切 tab 后又被带回旧页面。
      consumePostLoginRedirect()
      return true
    } catch (e) {
      uni.$emit('SILENT_LOGIN_FAILED', { reason: 'exception', error: e })
      return false
    } finally {
      resetLoginRedirectFlag()
      uni.removeStorageSync('__silent_login_in_progress__')
      silentLoginPromise = null
    }
  })()

  return silentLoginPromise
  // #endif
}

// #ifdef MP-WEIXIN
registerMiniProgramSilentLogin(() => trySilentLogin())
// #endif

async function enforceLoginOnAppEntry(options = {}) {
  // #ifdef APP-PLUS
  // App.onLaunch / 首次 App.onShow 触发时，页面路由栈可能尚未建立。
  // 启动页会在自身生命周期中完成首次登录分流；此处提前 reLaunch
  // 会与启动页并发导航，失败后只剩空白启动页。
  const currentAppPath = getCurrentFullPath()
  const currentAppRoute = currentAppPath ? currentAppPath.split('?')[0] : ''
  if (!currentAppRoute || currentAppRoute === '/pages/index/start') return

  const token = uni.getStorageSync('token')
  if (token) return

  // 账号/手机号登录用户无 token 时跳转登录页，不触发微信静默登录
  const loginMethod = uni.getStorageSync('loginMethod')
  if (loginMethod === 'account' || loginMethod === 'phone') {
    uni.removeStorageSync('loginMethod')
    uni.reLaunch({ url: '/subpages/login/login' })
    return
  }

  const fullPath = buildFullPathFromOptions(options)
  if (fullPath && isPublicEntryUrl(fullPath)) return

  if (fullPath) {
    setPostLoginRedirect(fullPath)
  }

  uni.reLaunch({
    url: '/subpages/login/login'
  })
  return
  // #endif

  // #ifdef MP-WEIXIN
	  if (hasMiniProgramSession()) return

  const fullPath = buildFullPathFromOptions(options)
  // 仅对真正的公开页面（登录/协议/支付桥接页）提前返回，跳过静默登录。
  // 分享商品/店铺入口（isPublicEntryUrl 为真，但非 login/agreement/payment 路径）必须继续往下走静默登录，
  // 否则他人点开分享卡片时微信 uni.login → /user/auth/wxLogin 自动登录链路被一起跳过，
  // 导致分享访问既无法自动登录，也丢失 fx_user_id 推客归因。静默登录失败仍走“先浏览后登录”，不弹 toast。
  if (fullPath && isPublicEntryPath(fullPath)) return

  if (fullPath) {
    setPostLoginRedirect(fullPath)
  }
  const silentOk = await ensureMiniProgramSession()
  if (silentOk) return
  // P0：「先浏览后登录」—— 静默登录失败不弹 toast，用户可正常浏览
  // #endif

  // #ifdef H5
  // 甲方第 1 条：裸自有域名访问 → 先按 Host 反查"这个域名绑的是哪家店"，
  // 与下面的"路径=相册后缀"是两条并列入口（顺序：域名优先，其次路径短链）。
  if (await redirectH5DomainShop()) return

  if (redirectH5DirectShopLink()) return

  const token = uni.getStorageSync('token')
  if (token) return

  // 账号/手机号登录用户无 token 时跳转登录页，不触发微信静默登录
  const loginMethodH5 = uni.getStorageSync('loginMethod')
  if (loginMethodH5 === 'account' || loginMethodH5 === 'phone') {
    uni.removeStorageSync('loginMethod')
    uni.reLaunch({ url: '/subpages/login/login' })
    return
  }

  // 从 hash 中提取真实路由路径（兼容微信 OAuth 回调 URL 格式）
  // OAuth 回调 URL: https://域名/?code=CODE&state=STATE#/subpages/login/login
  // onLaunch 时 uni-app 尚未解析 hash 路由，需要手动提取
  var hashRoute = ''
  try {
    if (typeof window !== 'undefined' && window.location && window.location.hash) {
      var hash = window.location.hash           // "#/subpages/login/login"
      var qidx = hash.indexOf('?')
      hashRoute = qidx >= 0 ? hash.substring(1, qidx) : hash.substring(1)
      // hashRoute = "subpages/login/login"
    }
  } catch (e) {}

  // 只要 options 路径或 hash 路径任一指向登录页，就跳过静默登录
  if (hashRoute && isPublicEntryPath('/' + hashRoute)) return

  // 如果正在处理扫码登录回调，跳过强制登录跳转（兜底防护）
  var scanLoginInProgress = uni.getStorageSync('__wechat_scan_login_in_progress__')
  if (scanLoginInProgress) return

  const fullPath = buildFullPathFromOptions(options)
  const browserFullPath = getH5CurrentFullPathFromLocation()
  if (browserFullPath && isPublicEntryUrl(browserFullPath)) return

  const pathOnly = fullPath ? fullPath.split('?')[0] : ''
  if (fullPath && isPublicEntryUrl(fullPath)) return


  // H5 不做强制静默 OAuth 跳转（页面重定向体验太差）
  // 仅在有 OAuth 回调 code 时自动登录
  const silentOk = await trySilentLogin(fullPath)
  if (silentOk) return

  // H5端未登录时强制跳转到登录页面
  if (fullPath) {
    setPostLoginRedirect(fullPath)
  }
  uni.reLaunch({
    url: '/subpages/login/login'
  })
  // #endif
}

export default {
  globalData: {
    selectedAreas: null,
    selectedAreaIndex: -1,
    notDeliveryAreas: null,
    existingNotDeliveryAreas: null,
    shippingRuleData: null,
    existingRuleData: null,
    existingProvinces: null
  },
  onLaunch: async function (options) {
    initNetworkErrorReporter()
    console.log("App Launch");
    captureFxUserId(options)
    dispatchMiniProgramPayReturn(options || {})

    // 初始化全局网络监听
    initNetworkMonitor(this.$store)
    initOnlineStatusBridge()
    const resetAccountRuntime = () => {
      if (this.$websocket) this.$websocket.disconnect()
      if (this.$store) {
        this.$store.commit('resetAccountState')
        this.$store.commit('address/SET_ADDRESS_LIST', [])
      }
      this.globalData.onlineUsers = new Set()
      this.globalData.wsOnlineFlags = Object.create(null)
      this.globalData.orderData = null
    }
    uni.$on('ACCOUNT_CONTEXT_CHANGED', resetAccountRuntime)
    uni.$on('APP_SESSION_EXPIRED', resetAccountRuntime)
    uni.$on('APP_SESSION_EXPIRING', () => unbindJpushDevice())


    // #ifdef APP-PLUS
    try {
      initJpush()
      if (uni.getStorageSync('token')) {
        setTimeout(() => { bindJpushDevice() }, 800)
      }
    } catch (e) {}
    // #endif

    enforceLoginOnAppEntry(options || {}).catch(e => {})

    // #ifdef H5
    // ===== H5 页面宽高口径：与参考站 www.szwego.com 完全一致 =====
    //
    // 参考站实测（2026-11-02 用无头 Edge + CDP 逐宽度量其主容器 .content#container）：
    //   · <1024px：主容器宽度 = 视口宽度（375 / 390 / 430 / 600 / 768 全部撑满，没有任何上限）
    //   · ≥1024px：主容器 670px 居中（其 CSS：@media (min-width:1024px){ .content{width:670px;margin:0 auto} }）
    //
    // 本项目据此统一成同样的两档：
    //   · 手机 / 平板（<1024px）：容器 width:100% + max-width:none，铺满视口（基础样式见本文件 <style>）。
    //     这一条专门修正甲方反馈「电脑浏览器切到手机仿真模式后宽度还是那么窄」：
    //     旧实现把 <1024px 死写成 max-width:414px，仿真宽度一旦大于 414
    //     （iPhone 14 Pro Max 430、iPad 768、DevTools 自定义宽度等）页面就被钉成 414px 窄柱。
    //   · 电脑端（≥1024px）：670px 白列居中 + 浅灰页面底（#f2f3f5）+ 卡片阴影，列高撑满视口
    //     （min-height:100vh）；通栏 fixed 元素（底部操作栏、tabbar 等）同步收进这 670px 列。
    //
    // 历史：
    //   2026-10-01 修正「700px 桌面规则只对访客生效、登录用户仍是 414px 窄列」；
    //   2026-10-26 需求「Web 页面尺寸微调」补齐内层 uni-page / uni-page-body 的白底与最小高度；
    //   2026-11-02 按甲方要求与参考站逐像素对齐：电脑版列宽 700 → 670，手机端取消 414 上限。
    //
    // 注意：列宽常量必须与 subpages/login/login.vue 里 ≥1024px 的按钮宽度、.tips/.login 的 px 间距
    //       保持同一套桌面口径（那边按 670px 列 + 430px 按钮设计，430px 在 670px 列内仍有余量）。
    const DESKTOP_MIN_WIDTH = 1024;
    const DESKTOP_COLUMN_WIDTH = 670;

    // 动态注入电脑端白列样式。
    // 手机端这里不再注入任何宽度限制：旧实现是因为基础样式写死了 414px 才需要额外覆盖，
    // 现在基础样式已按媒体查询分档（见本文件 <style>），这里只负责 ≥1024px 的 670px 白列。
    const style = document.createElement('style');
    style.textContent = [
      '@media screen and (min-width:1024px){',
      'html,body{background:#f2f3f5!important}',
      '#app{width:' + DESKTOP_COLUMN_WIDTH + 'px!important;max-width:' + DESKTOP_COLUMN_WIDTH + 'px!important;'
        + 'min-height:100vh!important;margin:0 auto!important;background:#fff;box-shadow:0 0 12px rgba(0,0,0,.08)}',
      // 2026-10-26：补齐内层容器的白底与最小高度（见上方需求注释），并在列内禁用横向滚动，
      // 避免个别页面 rpx 取整产生的 1~2px 溢出把整页顶出横向滚动条。
      'uni-page,uni-page-body{max-width:' + DESKTOP_COLUMN_WIDTH + 'px!important;margin:0 auto!important;'
        + 'background:#fff!important;min-height:100vh!important}',
      '#app{overflow-x:hidden}',
      '}'
    ].join('');
    document.head.appendChild(style);

    // 把"通栏 fixed 元素"收进电脑端的 670px 白列：
    //   · 电脑端（≥1024px）：整宽 fixed 元素（底部操作栏、tabbar、筛选栏等）收成 670px 并居中，
    //     否则它们会横跨整个浏览器窗口、跑到白列外面；
    //   · 手机 / 平板（<1024px）：不处理——页面本身整宽，fixed 元素保持 100% 视口宽，
    //     与参考站一致（旧实现会把它们收成 414px，在 ≥415px 的仿真视口里同样变成窄条）。
    //
    // 宽度判定统一用 document.documentElement.clientWidth，而不是 window.innerWidth：
    //   clientWidth 与 CSS 媒体查询（min-width:1024px）取的是同一个视口宽度口径，
    //   能保证「JS 认为该收窄」与「CSS 认为该走桌面样式」永远同时成立；
    //   另外在部分浏览器的设备仿真模式下 innerWidth 会被报成远大于视口的值，用它判定会误判成电脑端。
    const clampFixedElements = () => {
      const vw = document.documentElement.clientWidth || window.innerWidth;
      if (vw < DESKTOP_MIN_WIDTH) return; // 手机 / 平板：保持整宽，无需收窄
      const target = DESKTOP_COLUMN_WIDTH;
      const all = document.querySelectorAll('*');
      for (let i = 0; i < all.length; i++) {
        const el = all[i];
        if (el.id === '__tabbar_debug' || el.dataset.h5colfixed === '1') continue;
        // 隐藏的绘制画布（如海报画布）是屏外容器，它的固定宽度就是导出尺寸的依据：
        // 一旦被收窄到列宽，canvasToTempFilePath 只会取样画布左侧一部分再拉伸，导致导出内容右侧被裁。
        // 因此带 h5-clamp-ignore 标记的元素一律跳过收窄。
        if (el.classList && el.classList.contains('h5-clamp-ignore')) continue;
        const computed = window.getComputedStyle(el);
        if (computed.position !== 'fixed') continue;
        // 兜底：完全落在可视区左侧之外的 fixed 元素（隐藏画布常用 left:-9999px）不参与页面布局，
        // 收窄它只会破坏 canvas 的导出取样范围，因此直接跳过。
        if (parseFloat(computed.left) < 0) continue;
        const ew = el.offsetWidth;
        if (ew >= target + 8) {
          el.style.setProperty('width', target + 'px', 'important');
          el.style.setProperty('max-width', target + 'px', 'important');
          el.style.setProperty('left', 'calc(50% - ' + (target / 2) + 'px)', 'important');
          el.style.setProperty('right', 'auto', 'important');
          el.dataset.h5colfixed = '1';
        }
      }
    };
    const rerunClamp = () => {
      // 每次重扫前先清掉本机制打上的标记：页面内容变化后元素尺寸会变，旧的内联宽高必须重算
      document.querySelectorAll('[data-h5colfixed="1"]').forEach(el => {
        el.dataset.h5colfixed = '0';
      });
      clampFixedElements();
    };
    // 用 setInterval 持续监控（每 800ms 检查一次，5 分钟后停止）
    let clampCount = 0;
    const clampInterval = setInterval(() => {
      rerunClamp();
      clampCount++;
      if (clampCount > 375) clearInterval(clampInterval); // 5 分钟后停止
    }, 800);
    // 也监听 DOM 变化（立即响应）
    const clampObserver = new MutationObserver(() => { rerunClamp(); });
    setTimeout(() => {
      const app = document.getElementById('app');
      if (app) clampObserver.observe(app, { childList: true, subtree: true });
    }, 500);
    rerunClamp();
    // #endif

    // #ifdef MP-WEIXIN
    this.checkMiniProgramUpdate();
    this.warmSubscribeTemplates();
    // #endif

    // 注册静默登录事件监听（小程序 + H5 均需要，http.js 在 401 时会触发）
    try {
      uni.$on('REQUEST_SILENT_LOGIN', async (payload = {}) => {
        // #ifdef MP-WEIXIN
        await ensureMiniProgramSession()
        return
        // #endif
        const token = uni.getStorageSync('token')
        if (token) return
        const targetUrl = payload && payload.targetUrl ? String(payload.targetUrl) : ''
        if (targetUrl) {
          setPostLoginRedirect(targetUrl)
        }
        await trySilentLogin(targetUrl)
      })
    } catch (e) {}

    // App 打开进入首页时预拉取商品详情页风格偏好（详情页只读本地缓存，不在页面内发请求）
    this.prefetchProductDetailStyle()
    try {
      uni.$on('AUTH_READY', () => {
        this.prefetchProductDetailStyle()
        // #ifdef APP-PLUS
        try { bindJpushDevice() } catch (e) {}
        // #endif
      })
    } catch (e) {}
  },
  onShow: async function (options) {
    markNetworkLifecycle('foreground')
    captureMarketingCopyEntry(options || {})
    captureFxUserId(options)
    dispatchMiniProgramPayReturn(options || {})

    enforceLoginOnAppEntry(options || {}).catch(e => {})

    // #ifdef APP-PLUS
    // 【2026-10-30 需求「APP 补齐【从微信聊天选择】图片选项」】
    // 用户从微信（小程序导入页）切回 App 时，立刻唤醒「微信聊天文件导入」的等待逻辑补查一次。
    // 为什么需要：App 在后台时部分机型会挂起 JS 定时器，只靠 1.5s 轮询可能要等定时器恢复才响应；
    // 这里在 onShow 里发一次事件，utils/wxImportSession.js 收到后立即查会话状态。
    // 事件名必须与 utils/wxImportSession.js 的 WX_IMPORT_APP_SHOW_EVENT 保持一致。
    try { uni.$emit('WX_IMPORT_APP_SHOW') } catch (e) {}
    // #endif

    // 触发 App 返回前台的全局事件，供分享服务等模块使用
    try {
      const callbacks = getApp().globalData && getApp().globalData.__appShowCallbacks
      if (Array.isArray(callbacks)) {
        callbacks.forEach(cb => {
          try { cb && cb(options) } catch (e) {}
        })
      }
    } catch (e) {}

    // 信箱未读角标：冷启动 / 回前台时补同步一次。
    // 之前只有进过信箱页才会亮角标（setMailboxUnreadBadge 只在 mailbox.vue onShow 里调），
    // 用户停在首页时完全感知不到新消息。这里统一拉 /inbox/stats 更新 Tab 角标，失败静默。
    // 避免角标同步与动画叠加引起弹窗抖动
    const shareReturnDelay = getShareReturnRefreshDelay()
    if (shareReturnDelay > 0) {
      setTimeout(() => { syncMailboxUnreadBadge({ get }).catch(() => {}) }, shareReturnDelay)
    } else {
      syncMailboxUnreadBadge({ get }).catch(() => {})
    }

    try {
      // 同上：VIP/聊天开关同步（membership/status）在分享返回窗口内一并延迟
      setTimeout(() => {
        try {
          this.$store && this.$store.dispatch('syncChatWithVip');
        } catch (e) {}
      }, 200 + shareReturnDelay);
    } catch (e) {}
  },
  onHide() {
    markNetworkLifecycle('background')
  },
  onPageNotFound(res) {
  },
  onError(err) {
  },
  methods: {
    prefetchProductDetailStyle() {
      // 预拉取商品详情页风格偏好并写入本地缓存。
      // 详情页进入时只读本地缓存，不在页面内发请求，避免页面风格跳变闪烁。
      // 未登录时跳过（静默登录成功后 AUTH_READY 会再次触发）。
      const token = uni.getStorageSync('token')
      if (!token) return
      get('/user/good-detail-style', {}, {
        showLoading: false,
        showError: false
      }).then(res => {
        if (res && res.code === 200 && res.data) {
          saveProductDetailStyle(res.data)
        }
      }).catch(e => {
        console.warn('预拉取商品详情风格失败:', e)
      })
    },
    warmSubscribeTemplates() {
      setTimeout(async () => {
        try {
          const tmplRes = await get('/config/subscribe-templates', {}, {
            showLoading: false,
            showError: false
          });
          if (tmplRes && tmplRes.code === 200 && tmplRes.data) {
            if (!getApp().globalData) getApp().globalData = {};
            getApp().globalData.subscribeTemplates = tmplRes.data;
          }
        } catch (e) {
          console.warn('获取订阅消息模板ID失败', e);
        }
      }, 0);
    },
    checkMiniProgramUpdate() {
      if (uni.canIUse("getUpdateManager")) {
        const updateManager = uni.getUpdateManager();
        updateManager.onCheckForUpdate(function (res) {
          console.log("是否有新版本：", res.hasUpdate);
        });

        updateManager.onUpdateReady(function () {
          uni.showModal({
            title: "更新提示",
            content: "新版本已经准备好，是否重启应用？",
            success: function (res) {
              if (res.confirm) {
                updateManager.applyUpdate();
              }
            },
          });
        });

        updateManager.onUpdateFailed(function () {
          uni.showModal({
            title: "提示",
            content: "新版本下载失败，请检查网络",
            showCancel: false
          });
        });
      }
    }
  }
}
</script>


<style lang="scss">
/* App 的全局样式面向 vue/WebView 页面；原生 nvue 页面使用自身局部样式。
 * 避免 Weex 编译器解析浏览器 CSS（伪元素、CSS 变量、env() 等）并报错。 */
/* #ifndef APP-NVUE */
@import "./static/css/iconfont.css";
@import "uview-ui/index.scss";
@import './style/index.scss';
page {
  --app-accent: #3576f5;
  --app-accent-strong: #2158d8;
  --app-bg-start: #f8fbff;
  --app-bg-end: #eef4fb;
  --app-surface: rgba(255, 255, 255, 0.94);
  --app-border: rgba(53, 118, 245, 0.08);
  --app-shadow: 0 18rpx 48rpx rgba(34, 85, 170, 0.08);
  --app-shadow-soft: 0 10rpx 28rpx rgba(34, 85, 170, 0.06);
  --app-text: #22304a;
  --app-text-muted: #7a879b;
}

.app-shell {
  position: relative;
  min-height: 100vh;
  background: #ffffff;
  //   radial-gradient(circle at top right, rgba(53, 118, 245, 0.16), transparent 28%),
  //   radial-gradient(circle at top left, rgba(41, 196, 255, 0.1), transparent 24%),
  //   linear-gradient(180deg, var(--app-bg-start) 0%, var(--app-bg-end) 100%);
}

.app-shell::before {
  content: "";
  position: absolute;
  inset: 0;
  pointer-events: none;
  // background:
  //   linear-gradient(180deg, rgba(255, 255, 255, 0.5), transparent 220rpx);
}

.app-shell--tab {
  box-sizing: border-box;
  padding-bottom: env(safe-area-inset-bottom);
  padding-bottom: constant(safe-area-inset-bottom);
}

.app-tab-scroll {
  height: calc(100vh - var(--window-bottom, 0px));
  box-sizing: border-box;
}

/* 六入口自定义底栏：仅主导航页预留空间，不影响其他分包滚动页。 */
.app-primary-page,
.app-shell.app-shell--tab.app-primary-page {
  display: flex;
  flex-direction: column;
  height: 100vh;
  min-height: 0;
  box-sizing: border-box;
  padding-bottom: calc(50px + env(safe-area-inset-bottom)) !important;
  overflow: hidden;
}
.app-primary-page.app-shell > .app-tab-scroll {
  height: 100%;
  min-height: 0;
  flex: 1;
}

/* #ifdef APP-PLUS */
.app-shell--tab {
  padding-bottom: 0;
  height: 100%;
}

.app-bottom-bar {
  padding-bottom: env(safe-area-inset-bottom);
  padding-bottom: constant(safe-area-inset-bottom);
  box-sizing: border-box;
}
/* #endif */

/* 钱包/明细类页面外层 scroll-view 高度 */
.wallet-outer-scroll,
.mine-outer-scroll,
.mailbox-scroll {
  height: 100vh;
  background-color: #ffffff;
}

/* #ifdef APP-PLUS */
.app-shell--tab .mailbox-scroll {
  height: calc(100vh - var(--window-bottom));
}
/* #endif */



.app-page-content {
  position: relative;
  z-index: 1;
}

.app-card {
  position: relative;
  z-index: 1;
  background: var(--app-surface);
  // border: 1rpx solid black;
  // border-radius: 28rpx;
  // box-shadow: var(--app-shadow);
  overflow: hidden;
}

.app-card--hero {
  box-shadow: 0 24rpx 0 rgba(163, 163, 163, 0.1);
}

.app-topbar-surface {
  position: relative;
  z-index: 2;
  background: rgba(255, 255, 255, 0.9);
  // box-shadow: var(--app-shadow-soft);
}

.app-bottom-bar {
  background: rgba(255, 255, 255, 0.94);
  box-shadow: 0 -12rpx 34rpx rgba(34, 85, 170, 0.08);
  border-top: 1rpx solid var(--app-border);
}

button.app-primary-action {
  width: 320rpx;
  height: 88rpx;
  border-radius: 44rpx;
  background: linear-gradient(135deg, var(--app-accent) 0%, #4ea0ff 100%);
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 12rpx;
  color: #ffffff;
  font-size: 30rpx;
  font-weight: 600;
  box-shadow: 0 12rpx 28rpx rgba(53, 118, 245, 0.26);
  border: none;
}

button.app-primary-action::after {
  border: none;
}

.float-btn {
  position: fixed;
  bottom: 0;
  left: 0;
  right: 0;
  width: 100%;
  height: 50px;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.2);
}

/* ========================================
   APP 端下拉刷新自定义三圆点指示器
   由 scroll-view 内 v-if="refreshTriggered" 驱动显隐
   模拟小程序原生下拉刷新风格：简洁三点脉冲
   ======================================== */
.app-refresh-indicator {
  display: flex;
  justify-content: center;
  align-items: center;
  gap: 14rpx;
  padding: 24rpx 0 4rpx 0;
  background-color: #ffffff;
}

.app-refresh-dot {
  width: 16rpx;
  height: 16rpx;
  border-radius: 50%;
  background-color: #999999;
  opacity: 0.4;
  animation: dot-pulse 1.4s ease-in-out infinite;
}

.app-refresh-dot:nth-child(2) { animation-delay: 0.28s; }
.app-refresh-dot:nth-child(3) { animation-delay: 0.56s; }

@keyframes dot-pulse {
  0%, 100% { opacity: 0.3; }
  50%      { opacity: 1; }
}

/* #ifdef H5 */
/* H5 端页面宽度口径：与参考站 www.szwego.com 完全一致（2026-11-02 用无头 Edge 实测）。
   参考站：<1024px 主容器宽度 = 视口宽度（不留白、无任何上限）；≥1024px 主容器 670px 居中。
   这里按同一口径分成两档：
     · <1024px：铺满视口 —— 修掉「电脑浏览器切到手机仿真模式后页面仍是 414px 窄柱」的问题；
     · ≥1024px：670px 白列居中（与 onLaunch 注入的桌面样式同值，后者带 !important 做兜底）。
   历史：这里原来写死 `max-width:414px`，正是仿真宽度 >414 时页面变窄的根因。
   另外：`index.html` 模板里写的 `#app{width:414px;max-width:100vw;margin:0 auto}`
   不会进入构建产物（uni-cli 生成的 index.html 只有 434 字节、不含任何 <style>），
   所以宽度约束必须写在这里（会随 App.vue 打进 chunk）。 */
@media screen and (max-width: 1023px) {
  #app,
  uni-page,
  uni-page-body {
    width: 100%;
    max-width: none;
    margin: 0;
  }
}

@media screen and (min-width: 1024px) {
  #app,
  uni-page,
  uni-page-body {
    max-width: 670px;
    margin: 0 auto;
  }
}

/* ===== uni-h5 内置组件基础样式补全 =====
   编译链问题导致 uni-h5 内置组件（image / actionsheet / scroll-view）
   的组件级样式未随构建打包，页面仅剩运行时基础标签样式，表现如下：
   - image 内部 <img> 无尺寸约束 → 按原图尺寸渲染，溢出容器（图片爆屏）
   - actionsheet 空壳无 fixed 定位 → 在文档流中占位撑起页面高度
   - scroll-view 内部高度约束缺失 → 默认高度不可用
   此处按 uni-h5 标准补齐（仅 H5 生效，不影响小程序端）。 */
body {
  margin: 0;
}

/* image：约束内部背景层 / 图片填满容器，防止原图尺寸溢出 */
uni-image {
  display: block;
  position: relative;
  overflow: hidden;
}
uni-image > div {
  position: absolute;
  top: 0;
  left: 0;
  width: 100%;
  height: 100%;
}
uni-image > img {
  display: block;
  position: absolute;
  top: 0;
  left: 0;
  width: 100%;
  height: 100%;
  object-fit: cover;
}
uni-image[mode="aspectFit"] > img {
  object-fit: contain;
}

/* scroll-view：恢复默认高度约束（高度继承父级） */
uni-scroll-view {
  display: block;
  width: 100%;
}
uni-scroll-view .uni-scroll-view {
  height: 100%;
  max-height: inherit;
}
uni-scroll-view .uni-scroll-view-content {
  height: 100%;
}

/* ===== 原生 picker（H5）层级修复 =====
   问题：筛选弹窗（components/SearchProductDialog，u-popup 传 z-index=10050）
        点「更新时间」时，日期选择器确实弹出来了，但被弹窗本身盖住，用户完全看不到。
   根因：uni-h5 给原生 picker 的容器写死了层级——
        node_modules/@dcloudio/uni-h5/dist/index.css
        .uni-picker-container{position:fixed;...;z-index:999}
        999 < 10050，所以选择器被压在弹窗下面。
   改法：仅把层级抬到弹窗之上，**不动** display / 定位 / 位移等其它属性，
        显隐仍由 uni-h5 的 `.uni-picker-toggle` 类控制（该规则特异性更高，不会被影响）。
   取值：10100 —— 高于业务弹窗（10050 / 10000），仍低于 u-popup 内部的 99999，
        不会盖住全局 loading / toast。
   为什么用 `body .uni-picker-container` 而不是单类选择器：
        生产构建由 scripts/inject-uni-css.js 把 uni-h5 的 index.css 以 <link>
        插在 </head> 之前（即排在 App.vue 样式之后），同特异性下后者会覆盖前者。
        这里提高一级特异性，保证无论样式加载顺序如何都以本项目规则为准。
   影响面：全局生效。除筛选弹窗外，营销活动时间弹窗（MarketingEditor）、
        移动商品搜索面板（SearchPanelModal）、批量定时（BatchScheduleDialog）
        等弹窗内的原生 picker 同样存在被遮挡问题，本次一并修复。
   仅 H5：写在 #ifdef H5 块内，小程序 / APP 端不受任何影响。 */
body .uni-picker-container {
  z-index: 10100;
}

/* actionsheet（H5）：uni.showActionSheet 渲染出的底部操作菜单
   （首页相机 / 拍照搜图、搜索页、商品列表、订单、营销活动等入口共用）。
   布局与显隐一律以 uni-h5 自带全局样式为准：
   node_modules/@dcloudio/uni-h5/dist/index.css（dev 服务由 <link> 引入，
   生产构建由 scripts/inject-uni-css.js 注入 static/index.css）。
   这里只保留一条兜底规则，**不要**再给 .uni-actionsheet 写定位 / 背景 / 位移。

   真实 DOM 结构（见 @dcloudio/uni-h5 的 action-sheet 渲染函数，改这段前必须核对）：
     <uni-actionsheet>
       <div class="uni-mask uni-actionsheet__mask"></div>
       <div class="uni-actionsheet uni-actionsheet_toggle">
         <div class="uni-actionsheet__menu">…选项…</div>
         <div class="uni-actionsheet__action">取消</div>
       </div>
     </uni-actionsheet>

   两条关键事实：
   1) 显隐开关类名是 `.uni-actionsheet_toggle`（单下划线），
      **不是** `.uni-actionsheet--show`。
   2) 遮罩是独立的 `.uni-actionsheet__mask` 元素；
      `.uni-actionsheet` 是**面板本体**，不是遮罩壳。

   2026-10-21 故障记录（甲方反馈：首页点搜索框相机，只弹一层黑层、看不到选项）：
   旧代码把面板本体当成遮罩壳，给它写了 position:fixed; inset:0; background:rgba(0,0,0,.6)，
   又把菜单 / 取消的复位条件挂在永不命中的 `.uni-actionsheet--show` 上，
   414×837 视口实测：面板 rect 0,0,414×831（整屏黑板）、
   菜单 translateY(88px)、取消 translateY(44px)，两者都被推出屏幕外，
   于是整页被压暗、选项全部看不见。上述规则已删除。 */
.uni-actionsheet:not(.uni-actionsheet_toggle) {
  /* 兜底：全局 index.css 万一没被加载，关闭态也不能把底部「取消」裸露在页面上。
     刻意不写死 visibility:hidden，避免和 uni-h5 自带的
     `.uni-actionsheet.uni-actionsheet_toggle{visibility:visible}` 打架
     （那条特异性 (0,3,1) 更高，显隐本该由它说了算）。 */
  visibility: hidden;
}
.uni-actionsheet__cell {
  /* 注意：行高 / 字号最终以 uni-h5 的 `uni-actionsheet .uni-actionsheet__cell`
     （特异性 (0,1,1)，高于本条 (0,1,0)）为准，这里保留的是项目既有的
     白色底色与居中意图，不参与布局。 */
  height: 44px;
  line-height: 44px;
  text-align: center;
  font-size: 16px;
  color: #333333;
  background: #ffffff;
}
/* #endif */
/* #endif */
</style>
