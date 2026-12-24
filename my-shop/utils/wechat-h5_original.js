// H5 微信网页授权登录工具
// 参考小程序微信登录流程（uni.login → code → POST /user/auth/wxLogin），
// H5 端通过微信 OAuth 2.0 网页授权获取 code，对接同一个后端接口。

// ==================== H5 微信 OAuth 配置 ====================
// 需要替换为实际的微信服务号 AppID
const WECHAT_H5_APP_ID = 'wx12486a773c64f878'
// OAuth 授权 scope：
//   snsapi_base  —— 静默授权，不弹授权页，只能拿到 openId
//   snsapi_userinfo —— 弹授权页，可拿到用户昵称、头像等信息
const WECHAT_H5_SCOPE = 'snsapi_userinfo'

const OAUTH_AUTHORIZE_URL = 'https://open.weixin.qq.com/connect/oauth2/authorize'

// ==================== 核心方法 ====================

/**
 * 构造微信网页授权 URL 并跳转
 * 对应小程序中的 uni.login() 获取 code 步骤
 *
 * @param {string} redirectPath - 授权回调的页面路径，默认 '/subpages/login/login'
 */
export function redirectToWechatOAuth(redirectPath = '/subpages/login/login') {
  const appId = WECHAT_H5_APP_ID
  const baseUrl = window.location.origin
  // 微信回调地址：域名 + uni-app hash 路由路径
  // const redirectUri = encodeURIComponent(baseUrl + '/#/' + redirectPath.replace(/^\//, ''))
  var redirectUri = encodeURIComponent(baseUrl + '/' + redirectPath.replace(/^\//, ''))

  // 生成 state 防 CSRF 攻击
  const state = 'h5_' + Date.now() + '_' + Math.random().toString(36).substr(2, 8)

  uni.setStorageSync('__wechat_oauth_state__', state)

  const oauthUrl =
    OAUTH_AUTHORIZE_URL +
    '?appid=' + appId +
    '&redirect_uri=' + redirectUri +
    '&response_type=code' +
    '&scope=' + WECHAT_H5_SCOPE +
    '&state=' + state +
    '#wechat_redirect'

  window.location.href = oauthUrl
}

/**
 * 解析微信 OAuth 回调参数
 * 微信回调后 URL 格式：
 *   https://域名/#/subpages/login/login?code=CODE&state=STATE
 *
 * @returns {{ code: string, state: string } | null}
 */
export function parseWechatOAuthCallback() {
    var code = null
    var state = null
  
    // history 模式：从 search 中解析
    if (window.location.search) {
      var searchParams = new URLSearchParams(window.location.search)
      code = searchParams.get('code')
      state = searchParams.get('state')
    }
  
    // 如果 search 中没有，从 hash 中解析（兼容 hash 模式）
    if (!code && window.location.hash) {
      var hash = window.location.hash
      var queryIndex = hash.indexOf('?')
      if (queryIndex !== -1) {
        var queryStr = hash.substring(queryIndex + 1)
        var hashParams = new URLSearchParams(queryStr)
        code = hashParams.get('code')
        state = hashParams.get('state')
      }
    }

  if (!code) return null

  // 校验 state 防 CSRF
  var savedState = uni.getStorageSync('__wechat_oauth_state__')
  uni.removeStorageSync('__wechat_oauth_state__')

  if (savedState && savedState !== state) {
    console.warn('[H5微信登录] OAuth state 校验失败，可能遭受 CSRF 攻击')
    return null
  }

  return { code: code, state: state }
}

/**
 * 清除 URL 中的 OAuth 回调参数，避免刷新页面时重复触发登录
 */
export function cleanOAuthParams() {
	  // 清除 search 中的参数（history 模式）
	  if (window.location.search && window.location.search.indexOf('code=') !== -1) {
	    var url = window.location.origin + window.location.pathname + window.location.hash
	    window.history.replaceState({}, document.title, url)
	  }
	// 清除 hash 中的参数
  var hash = window.location.hash
  if (hash && hash.indexOf('code=') !== -1) {
    var cleanHash = hash.split('?')[0]
    window.location.hash = cleanHash
  }
}

/**
 * H5 微信登录：发送 code 到后端完成登录
 * 对应小程序中的 POST /user/auth/wxLogin { code, userInfo }
 * H5 端仅传 code（OAuth 已获取用户授权），后端用 code 换取 openId/unionId
 *
 * @param {string} code - 微信 OAuth 回调返回的临时 code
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
