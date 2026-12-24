/**
 * H5 微信扫码登录工具（后端中介模式）
 *
 * 与 utils/wechat-h5.js 独立，实现新的登录流程：
 *   1. 前端跳转后端 /api/wx/authorize?redirect={租户域名}
 *   2. 后端生成 state、构造微信 QR Connect URL、302 到微信扫码页
 *   3. 用户扫码后微信回调 /api/wx/authorize?code=xxx&state=xxx
 *   4. 后端处理 code 换 token、签名，302 到租户 /subpages/login/weixinReturn?...
 *   5. 前端验签、存储 token、跳转首页
 *
 * 所有配置（signKey / authEntryUrl / authCallbackUrl）完全由后端 GET /wx/config 动态下发，
 * 无任何本地硬编码兜底。
 */

import MD5 from 'crypto-js/md5'
import { uploadUrl } from '@/utils/BaseUrl.js'

// ==================== 动态配置（从后端 /wx/config 获取） ====================
var CONFIG_STORAGE_KEY = '__wechat_scan_config__'
var _config = null
var _configPromise = null

export function fetchScanConfig() {
  if (_config) return Promise.resolve(_config)
  if (_configPromise) return _configPromise

  _configPromise = new Promise(function (resolve) {
    uni.request({
      url: '/wx/config',
      method: 'GET',
      timeout: 5000,
      success: function (res) {
        var data = res.data
        // 兼容两种返回格式：
        //   格式1: { code: 200, data: { signKey, ... } }
        //   格式2: { signKey, authEntryUrl, authCallbackUrl }  直接返回
        var config = (data && data.signKey) ? data : (data && data.data ? data.data : null)
        if (res.statusCode === 200 && config && config.signKey && config.authEntryUrl) {
          _config = config
          try { uni.setStorageSync(CONFIG_STORAGE_KEY, config) } catch (e) {}
          console.log('[微信扫码登录] 动态配置获取成功:', _config)
          resolve(_config)
        } else {
          console.error('[微信扫码登录] /wx/config 响应异常:', res.statusCode, res.data)
          resolve(null)
        }
      },
      fail: function (err) {
        console.error('[微信扫码登录] /wx/config 请求失败:', err)
        resolve(null)
      }
    })
  })

  return _configPromise
}

function getSignKey() {
  // 优先内存，其次 storage（跨页面跳转后内存丢失，从持久化恢复）
  if (_config && _config.signKey) return _config.signKey
  try {
    var stored = uni.getStorageSync(CONFIG_STORAGE_KEY)
    if (stored && stored.signKey) {
      _config = stored  // 恢复到内存
      return stored.signKey
    }
  } catch (e) {}
  return ''
}

// ==================== 签名工具 ====================

/**
 * 生成签名
 * 与后端 SignUtil.generateSign 逻辑一致：
 * 1. 按 key 字典序排序
 * 2. 过滤空值
 * 3. 拼接 key=value 对
 * 4. 追加 &key=signKey 后 MD5（大写）
 */
export function generateSign(params, signKey) {
  var filtered = {}
  var keys = Object.keys(params).sort()
  for (var i = 0; i < keys.length; i++) {
    var k = keys[i]
    if (k !== 'sign' && params[k] != null && params[k] !== '') {
      filtered[k] = params[k]
    }
  }
  var query = Object.keys(filtered)
    .map(function (k) { return k + '=' + filtered[k] })
    .join('&')
  var signString = query + '&key=' + signKey
  return MD5(signString).toString()
}

/**
 * 验证签名
 */
export function verifySign(params, signKey) {
  if (!params.sign) return false
  var receivedSign = String(params.sign)
  var computedSign = generateSign(params, signKey)
  return receivedSign === computedSign
}

/**
 * 验证时间戳是否在有效期内（防重放攻击）
 */
var TIMESTAMP_MAX_AGE = 5 * 60 * 1000 // 5 分钟
export function isTimestampValid(timestamp, maxAgeMs) {
  if (maxAgeMs === undefined) maxAgeMs = TIMESTAMP_MAX_AGE
  var ts = parseInt(timestamp, 10) * 1000
  if (isNaN(ts)) return false
  var now = Date.now()
  return Math.abs(now - ts) <= maxAgeMs
}

// ==================== 登录跳转 ====================

/**
 * 跳转到后端授权入口，后端完成微信 OAuth 全流程
 * authEntryUrl 从 GET /wx/config 动态获取
 */
export async function redirectToBackendScanLogin(tenantDomain) {
  var config = await fetchScanConfig()
  if (!config || !config.authEntryUrl) {
    // 不再静默 return：此前这里只打 console.error，页面表现为「点微信登录毫无反应」。
    // 后端 GET /wx/config 未下发 authEntryUrl 时必须给用户可操作提示。
    console.error('[微信扫码登录] 未获取到后端配置（/wx/config 未下发 authEntryUrl），无法跳转')
    try {
      uni.showToast({
        title: '微信扫码登录暂不可用，请使用手机号登录',
        icon: 'none',
        duration: 3000
      })
    } catch (e) {}
    return false
  }
  // 提前设标记，防止扫码回来时 App.vue onShow 抢在 weixinReturn onLoad 之前弹登录页
  uni.setStorageSync('__wechat_scan_login_in_progress__', true)
  var redirectUrl = config.authEntryUrl + '?redirect=' + encodeURIComponent(tenantDomain)
  console.log('[微信扫码登录] 跳转后端授权入口:', redirectUrl)
  window.location.href = redirectUrl
  return true
}

// ==================== 回调解析 ====================

export function parseScanCallback() {
  if (typeof window === 'undefined' || !window.location) return null

  var search = window.location.search
  if (!search) return null

  var params = new URLSearchParams(search)
  var openId = params.get('openId')
  var token = params.get('token')
  var timestamp = params.get('timestamp')
  var sign = params.get('sign')

  if (!openId || !token) {
    console.warn('[微信扫码登录] 回调参数缺失')
    return null
  }

  return { openId: openId, token: token, timestamp: timestamp, sign: sign }
}

export function cleanScanCallbackParams() {
  if (typeof window === 'undefined' || !window.history) return
  var url = window.location.origin + window.location.pathname + window.location.hash
  try {
    window.history.replaceState({}, document.title, url)
  } catch (e) {}
}

// ==================== 登录处理 ====================

/**
 * 处理扫码登录回调：调后端 /user/auth/scanLogin 用临时凭证换取正式 token 和用户信息
 *
 * @param {Object} params - { openId, token, timestamp, sign }
 * @param {Object} vm - Vue 组件实例（用于调用 $post）
 * @returns {Promise<Object>} 后端返回的完整数据
 */
/**
 * 从 JWT token 中解码 payload（不验证签名，仅提取数据）
 */
function parseJwtPayload(token) {
  try {
    var parts = token.split('.')
    if (parts.length !== 3) return null
    var payload = parts[1]
    // 补全 base64 padding
    while (payload.length % 4 !== 0) payload += '='
    // 兼容浏览器和 Node 的 base64 解码
    var decoded = decodeURIComponent(atob(payload).split('').map(function (c) {
      return '%' + ('00' + c.charCodeAt(0).toString(16)).slice(-2)
    }).join(''))
    return JSON.parse(decoded)
  } catch (e) {
    return null
  }
}

export function handleScanLogin(params, vm) {
  var jwtPayload = parseJwtPayload(params.token)
  return vm.$post('/user/auth/scanLogin', {
    openid: params.openId,       // 后端要求全小写
    userId: (jwtPayload && jwtPayload.userId) || '',
    token: params.token,
    timestamp: params.timestamp,
    sign: params.sign
  }, {
    loadingText: '登录中...',
    timeout: 15000
  }).then(function (res) {
    var data = res.data || res
    var token = data && data.token
    var user = data && data.user
    if (!token || !user) {
      throw new Error('接口未返回 token 或用户信息')
    }
    var tokenWithBearer = token.startsWith('Bearer ') ? token : 'Bearer ' + token
    // 如果后端返回 avatarName 但没有 userAvatar，转为页面期望的完整 URL
    if (!user.userAvatar && user.avatarName) {
      var avatar = String(user.avatarName).replace(/^\/uploads\//, '')
      user.userAvatar = /^https?:\/\//i.test(avatar) ? avatar : (uploadUrl + avatar)
    }
    uni.setStorageSync('token', tokenWithBearer)
    uni.setStorageSync('id', user.userId || user.id || '')
    uni.setStorageSync('userInfo', user)
    uni.setStorageSync('__known_user__', true)
    uni.setStorageSync('loginMethod', 'wechat')
    return data
  })
}

/**
 * 获取签名密钥（供 weixinReturn 回调页使用）
 * 调用前需确保 fetchScanConfig() 已完成
 */
export function getScanSignKey() {
  return getSignKey()
}

/**
 * 预加载配置（在应用启动时调用，加速首次登录）
 */
export function prefetchScanConfig() {
  return fetchScanConfig()
}
