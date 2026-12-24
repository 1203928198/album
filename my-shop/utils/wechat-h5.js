// H5 微信网页授权登录工具
// 参考小程序微信登录流程（uni.login → code → POST /user/auth/wxLogin），
// H5 端支持两种登录方式：
//   1. 微信浏览器内：公众号 OAuth 2.0 网页授权（snsapi_userinfo）
//   2. PC 浏览器：开放平台网站应用二维码扫码登录（snsapi_login）

// ==================== 微信登录配置 ====================
// 微信服务号 AppID（用于微信浏览器内 OAuth 授权）
const WECHAT_MP_APP_ID = 'wxcda1c8dbd8613667'
// 微信开放平台网站应用 AppID（用于 PC 端二维码扫码登录）
// 需要在微信开放平台 (open.weixin.qq.com) 创建「网站应用」后获取
const WECHAT_OPEN_APP_ID = 'wx6b793b07a009c2b7'

// 公众号 OAuth 授权 URL
const OAUTH_AUTHORIZE_URL = 'https://open.weixin.qq.com/connect/oauth2/authorize'
// 开放平台网站应用二维码扫码登录 URL
const QR_CONNECT_URL = 'https://open.weixin.qq.com/connect/qrconnect'

// ==================== Code 消费互斥锁 ====================
// 防止多个代码路径（App.vue trySilentLogin + login.vue handleH5OAuthCallback）
// 同时消费同一个微信 OAuth 回调 code，导致后端收到重复请求
var oauthCodeConsumed = false

/**
 * 重置 code 消费标记（登录失败或取消时调用，允许用户重新登录）
 */
export function resetOAuthCodeFlag() {
  oauthCodeConsumed = false
}

// ==================== 环境检测 ====================

/**
 * 检测是否在微信内置浏览器中
 */
export function isWechatBrowser() {
  var ua = navigator.userAgent.toLowerCase()
  return ua.indexOf('micromessenger') !== -1
}

// ==================== 核心方法 ====================

/**
 * 发起 H5 微信登录（自动判断环境选择合适方式）
 * - 微信浏览器：跳转公众号 OAuth 授权页
 * - PC 浏览器：跳转开放平台二维码扫码页（页面会展示微信登录二维码，用户扫码授权）
 *
 * 对应小程序中的 uni.login() 获取 code 步骤
 *
 * @param {string} redirectPath - 授权回调的页面路径，默认 '/subpages/login/login'
 */
export function redirectToWechatOAuth(redirectPath = '/subpages/login/login') {
  var baseUrl = window.location.origin
  // 微信回调地址：域名 + uni-app hash 路由路径
  // var redirectUri = encodeURIComponent(baseUrl + '/#/' + redirectPath.replace(/^\//, ''))
  var redirectUri = encodeURIComponent(baseUrl + '/' + redirectPath.replace(/^\//, ''))

  // 生成 state 防 CSRF 攻击
  var state = 'h5_' + Date.now() + '_' + Math.random().toString(36).substr(2, 8)

  uni.setStorageSync('__wechat_oauth_state__', state)

  // var oauthUrl
  // if (isWechatBrowser()) {
  // 微信浏览器：公众号 OAuth 授权
  // oauthUrl =
  //   OAUTH_AUTHORIZE_URL +
  //   '?appid=' + WECHAT_MP_APP_ID +
  //   '&redirect_uri=' + redirectUri +
  //   '&response_type=code' +
  //   '&scope=snsapi_userinfo' +
  //   '&state=' + state +
  //   '#wechat_redirect'
  // } else {
  // 暂时，只用网站平台扫二维码登录
  // PC 浏览器：开放平台网站应用二维码扫码登录
  // 微信会自动展示一个二维码，用户用手机微信扫码后确认登录
  var oauthUrl =
    QR_CONNECT_URL +
    '?appid=' + WECHAT_OPEN_APP_ID +
    '&redirect_uri=' + redirectUri +
    '&response_type=code' +
    '&scope=snsapi_login' +
    '&state=' + state +
    '#wechat_redirect'
  // }

  window.location.href = oauthUrl
}

/**
 * 解析微信回调参数（兼容两种回调 URL 格式）
 *
 * 格式1 — OAuth 回调（微信浏览器）：
 *   https://域名/#/subpages/login/login?code=CODE&state=STATE
 *   参数在 window.location.hash 中
 *
 * 格式2 — QR Connect 回调（PC 浏览器）：
 *   https://域名/?code=CODE&state=STATE#/subpages/login/login
 *   参数在 window.location.search 中
 *
 * @returns {{ code: string, state: string } | null}
 */
export function parseWechatOAuthCallback() {
  // 互斥锁：如果 code 已被其他路径消费，直接返回 null，防止重复请求
  if (oauthCodeConsumed) {
    console.log('[H5微信登录] OAuth code 已被消费，跳过重复解析')
    return null
  }

  var code = null
  var state = null

  // 优先从 hash 中解析（格式1）
  var hash = window.location.hash
  if (hash) {
    var queryIndex = hash.indexOf('?')
    if (queryIndex !== -1) {
      var queryStr = hash.substring(queryIndex + 1)
      var hashParams = new URLSearchParams(queryStr)
      code = hashParams.get('code')
      state = hashParams.get('state')
    }
  }

  // 如果 hash 中没有，从 search 中解析（格式2：qrconnect 回调）
  if (!code && window.location.search) {
    var searchParams = new URLSearchParams(window.location.search)
    code = searchParams.get('code')
    state = searchParams.get('state')
  }

  if (!code) return null

  // 同步设置消费标记，防止其他代码路径使用同一个 code（JS 单线程，无竞态风险）
  oauthCodeConsumed = true

  // 校验 state 防 CSRF
  var savedState = uni.getStorageSync('__wechat_oauth_state__')
  uni.removeStorageSync('__wechat_oauth_state__')

  if (savedState && savedState !== state) {
    console.warn('[H5微信登录] OAuth state 校验失败，可能遭受 CSRF 攻击')
    oauthCodeConsumed = false
    return null
  }

  return { code: code, state: state }
}

/**
 * 清除 URL 中的 OAuth 回调参数，避免刷新页面时重复触发登录
 * 同时清除 hash 和 search 中的授权参数
 */
export function cleanOAuthParams() {
  // 重置 code 消费标记，允许用户重新登录
  oauthCodeConsumed = false

  // 清除 hash 中的参数
  var hash = window.location.hash
  if (hash && hash.indexOf('code=') !== -1) {
    var cleanHash = hash.split('?')[0]
    window.location.hash = cleanHash
  }

  // 清除 search 中的参数（qrconnect 回调格式）
  if (window.location.search && window.location.search.indexOf('code=') !== -1) {
    var url = window.location.origin + window.location.pathname + window.location.hash
    window.history.replaceState({}, document.title, url)
  }
}

/**
 * H5 微信登录：发送 code 到后端完成登录
 * 对应小程序中的 POST /user/auth/wxLogin { code, userInfo }
 * H5 端仅传 code（OAuth 已获取用户授权），后端用 code 换取 openId/unionId
 *
 * @param {string} code - 微信 OAuth / QR Connect 回调返回的临时 code
 * @param {object} vm - Vue 组件实例（用于调用 this.$post）
 * @returns {Promise}
 */
export function h5WechatLogin(code, vm) {
  var loginParams = { code: code }

  // 与小程序逻辑一致：附加推荐人ID（如果有）
  var fxUserId = uni.getStorageSync('fx_user_id')
  if (fxUserId) {
    loginParams.FxUserId = parseInt(fxUserId)
  }

  return vm.$post('/user/auth/webWxLogin', loginParams, {
    loadingText: '登录中...',
    timeout: 15000
  }).then(function (res) {
    if (fxUserId) {
      uni.removeStorageSync('fx_user_id')
    }
    return res
  })
}