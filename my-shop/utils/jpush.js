/**
 * App 端极光推送：初始化、上报 RegistrationId、解绑
 * 依赖原生插件 JG-JPush（HBuilderX 插件市场 / 自定义 nativeplugins）
 * 非 APP 端或无插件时全部静默跳过
 */
import { post } from '@/utils/http.js'
import baseURL from '@/utils/BaseUrl.js'
import JiguangConfig from '@/utils/JiguangConfig.js'

const STORAGE_RID = '__jpush_registration_id__'
let inited = false
let binding = false

function isAppPlus() {
  // #ifdef APP-PLUS
  return true
  // #endif
  return false
}

function getPlugin() {
  if (!isAppPlus()) return null
  try {
    return uni.requireNativePlugin('JG-JPush')
  } catch (e) {
    return null
  }
}

function detectPlatform() {
  try {
    const info = uni.getSystemInfoSync() || {}
    const p = String(info.platform || '').toLowerCase()
    if (p.indexOf('ios') >= 0) return 'ios'
    return 'android'
  } catch (e) {
    return 'android'
  }
}

function getRegistrationId(jpush) {
  return new Promise((resolve) => {
    if (!jpush || typeof jpush.getRegistrationID !== 'function') {
      resolve('')
      return
    }
    try {
      jpush.getRegistrationID((result) => {
        const rid = result && (result.registerID || result.registrationID || result.registrationId)
        resolve(rid ? String(rid) : '')
      })
    } catch (e) {
      resolve('')
    }
  })
}

/**
 * 初始化极光 SDK（仅 APP）
 */
export function initJpush() {
  if (!isAppPlus() || inited) return
  if (!JiguangConfig.PUSH_ENABLED) return

  const jpush = getPlugin()
  if (!jpush) {
    console.warn('[JPush] 未找到原生插件 JG-JPush，跳过初始化')
    return
  }

  try {
    if (typeof jpush.setLoggerEnable === 'function') {
      jpush.setLoggerEnable(!!JiguangConfig.DEBUG)
    }
    if (typeof jpush.initJPushService === 'function') {
      jpush.initJPushService()
    } else if (typeof jpush.init === 'function') {
      jpush.init()
    }
    inited = true
    console.log('[JPush] SDK 已初始化 appKey=', JiguangConfig.JIGUANG_APP_KEY)

    // 通知点击 / 前台到达（有则挂）
    if (typeof jpush.addReceiveNotificationListener === 'function') {
      jpush.addReceiveNotificationListener((result) => {
        console.log('[JPush] receiveNotification', result)
        try {
          uni.$emit('JPUSH_NOTIFICATION', result)
        } catch (e) {}
      })
    }
    if (typeof jpush.addReceiveOpenNotificationListener === 'function') {
      jpush.addReceiveOpenNotificationListener((result) => {
        console.log('[JPush] openNotification', result)
        try {
          uni.$emit('JPUSH_OPEN_NOTIFICATION', result)
        } catch (e) {}
      })
    }
  } catch (e) {
    console.warn('[JPush] 初始化失败', e)
  }
}

/**
 * 登录后上报 RegistrationId 到后端
 */
export async function bindJpushDevice() {
  if (!isAppPlus() || !JiguangConfig.PUSH_ENABLED) return false
  const token = uni.getStorageSync('token')
  if (!token) return false
  if (binding === token) return false
  binding = token

  try {
    initJpush()
    const jpush = getPlugin()
    if (!jpush) return false

    let rid = ''
    for (let i = 0; i < 8 && !rid; i++) {
      rid = await getRegistrationId(jpush)
      if (!rid) {
        await new Promise((r) => setTimeout(r, 500))
      }
    }
    if (!rid) {
      console.warn('[JPush] 未拿到 registrationId')
      return false
    }

    const last = uni.getStorageSync(STORAGE_RID)
    if (last === rid) {
      // 仍上报一次，避免换账号后漏绑
    }

    if (uni.getStorageSync('token') !== token) return false
    const res = await post('/user/jpush/bind', {
      registrationId: rid,
      platform: detectPlatform()
    }, { showLoading: false, showError: false, authToken: token, skipAuthRedirect: true })

    if (res && res.code === 200 && uni.getStorageSync('token') === token) {
      uni.setStorageSync(STORAGE_RID, rid)
      console.log('[JPush] 绑定成功', rid)
      return true
    }
    console.warn('[JPush] 绑定失败', res)
    return false
  } catch (e) {
    console.warn('[JPush] 绑定异常', e)
    return false
  } finally {
    if (binding === token) binding = false
  }
}

/**
 * 退出登录时解绑当前设备。
 * 同步读出 rid/token，用原生 uni.request 直发（绕过拦截器对 storage token 的依赖），
 * 以便 clearLoginData 立刻清本地登录态也不丢解绑。
 */
export function unbindJpushDevice() {
  if (!isAppPlus()) return
  const rid = uni.getStorageSync(STORAGE_RID)
  const token = uni.getStorageSync('token')
  try {
    uni.removeStorageSync(STORAGE_RID)
  } catch (e) {}
  if (!rid || !token) return
  const auth = token.startsWith('Bearer ') ? token : `Bearer ${token}`
  let url = '/user/jpush/unbind'
  if (baseURL.endsWith('/') && url.startsWith('/')) {
    url = baseURL + url.substring(1)
  } else if (!baseURL.endsWith('/') && !url.startsWith('/')) {
    url = `${baseURL}/${url}`
  } else {
    url = baseURL + url
  }
  try {
    uni.request({
      url,
      method: 'POST',
      data: { registrationId: rid },
      header: {
        'Content-Type': 'application/json',
        Authorization: auth
      },
      success: () => {},
      fail: (err) => {
        console.warn('[JPush] 解绑失败', err)
      }
    })
  } catch (e) {
    console.warn('[JPush] 解绑异常', e)
  }
}
