import { get, post } from '@/utils/http.js'
import env from '@/config/env.js'

const MINI_PROGRAM_LAUNCH_CONFIG_CACHE_TTL = 5 * 60 * 1000
let miniProgramLaunchConfigCache = null
let miniProgramLaunchConfigCacheAt = 0

function buildEnvMiniProgramLaunchConfig() {
  return {
    appId: (env.wechatMiniProgram && env.wechatMiniProgram.appId) || '',
    originalId: (env.wechatMiniProgram && env.wechatMiniProgram.originalId) || '',
    paymentMerchantName: (env.wechatMiniProgram && env.wechatMiniProgram.paymentMerchantName) || '',
    launchType: Number((env.wechatMiniProgram && env.wechatMiniProgram.launchType) ?? 0)
  }
}

async function getMiniProgramLaunchConfig(options = {}) {
  const envConfig = buildEnvMiniProgramLaunchConfig()

  if (!options.forceRefresh) {
    const now = Date.now()
    if (miniProgramLaunchConfigCache && now - miniProgramLaunchConfigCacheAt < MINI_PROGRAM_LAUNCH_CONFIG_CACHE_TTL) {
      return {
        ...envConfig,
        ...miniProgramLaunchConfigCache,
        ...options
      }
    }
  }

  try {
    const res = await get('/system-config/mini-program-launch', {}, {
      showLoading: false,
      showError: false,
      skipAuthRedirect: true
    })
    if (res && res.code === 200 && res.data) {
      miniProgramLaunchConfigCache = {
        appId: res.data.appId || '',
        originalId: res.data.originalId || '',
        paymentMerchantName: res.data.paymentMerchantName || '',
        launchType: Number(res.data.launchType ?? envConfig.launchType ?? 0)
      }
      miniProgramLaunchConfigCacheAt = Date.now()
    }
  } catch (e) {}

  return {
    ...envConfig,
    ...(miniProgramLaunchConfigCache || {}),
    ...options
  }
}

function getMiniProgramLaunchId(launchConfig = {}, options = {}) {
  const originalId = options.miniProgramOriginalId || launchConfig.originalId
  if (!originalId) {
    throw new Error('请先在 config/env.js 配置微信小程序原始ID（gh_xxx）')
  }
  return originalId
}

function getPaymentMerchantName(launchConfig = {}, options = {}, launchData = {}) {
  return options.merchantName
    || launchData.merchantName
    || launchConfig.paymentMerchantName
    || ''
}

function getMiniProgramLaunchType(launchConfig = {}, options = {}) {
  const rawType = options.miniProgramType !== undefined
    ? options.miniProgramType
    : launchConfig.launchType
  const launchType = Number(rawType)
  return [0, 1, 2].includes(launchType) ? launchType : 0
}

function buildLaunchPath(basePath, params = {}) {
  const query = Object.keys(params)
    .filter((key) => params[key] !== undefined && params[key] !== null && params[key] !== '')
    .map((key) => `${encodeURIComponent(key)}=${encodeURIComponent(String(params[key]))}`)
    .join('&')
  if (!query) {
    return basePath
  }
  return basePath.includes('?') ? `${basePath}&${query}` : `${basePath}?${query}`
}

function getWeixinShareService() {
  return new Promise((resolve, reject) => {
    // #ifdef APP-PLUS
    plus.share.getServices((services) => {
      const weixin = (services || []).find(item => item.id === 'weixin')
      if (!weixin) {
        reject(new Error('未找到微信服务，请确认已安装微信'))
        return
      }
      resolve(weixin)
    }, (err) => {
      reject(new Error((err && err.message) || '获取微信服务失败'))
    })
    // #endif

    // #ifndef APP-PLUS
    reject(new Error('当前平台不支持拉起微信小程序'))
    // #endif
  })
}

/**
 * 拉起微信小程序页面
 * @param {String} path - 小程序页面路径
 * @param {Object} options - 配置选项
 * @returns {Promise<Object>} 拉起结果
 */
export async function launchAppMiniProgramPage(path, options = {}) {
  if (!path) {
    throw new Error('小程序页面路径不能为空')
  }

  // #ifdef APP-PLUS
  if (!plus.runtime.isApplicationExist({ pname: 'com.tencent.mm', action: 'weixin://' })) {
    throw new Error('未安装微信客户端')
  }

  const weixin = await getWeixinShareService()
  if (typeof weixin.launchMiniProgram !== 'function') {
    throw new Error('当前微信能力不支持拉起小程序，请升级基础环境配置')
  }

  const launchConfig = await getMiniProgramLaunchConfig(options)
  const miniProgramLaunchId = getMiniProgramLaunchId(launchConfig, options)
  const miniProgramLaunchType = getMiniProgramLaunchType(launchConfig, options)

  // 拉起小程序
  await new Promise((resolve, reject) => {
    weixin.launchMiniProgram({
      id: miniProgramLaunchId,
      path,
      type: miniProgramLaunchType
    }, resolve, (err) => {
      reject(new Error((err && err.message) || '拉起微信小程序失败'))
    })
  })

  return { path, success: true }
  // #endif

  // #ifndef APP-PLUS
  throw new Error('当前平台不支持拉起微信小程序')
  // #endif
}

/**
 * 拉起微信小程序进行支付
 * @param {String} orderNo - 订单号
 * @param {Object} options - 配置选项
 * @returns {Promise<Object>} 拉起结果
 */
export async function launchAppMiniProgramPay(orderNo, options = {}) {
  if (!orderNo) {
    throw new Error('订单号不能为空')
  }

  // #ifdef APP-PLUS
  if (!plus.runtime.isApplicationExist({ pname: 'com.tencent.mm', action: 'weixin://' })) {
    throw new Error('未安装微信客户端')
  }

  const launchResult = await post('/payment/bridge/launch', {
    orderNo,
    returnPath: options.returnPath || ''
  }, {
    showLoading: false,
    showError: false
  })

  if (!launchResult || launchResult.code !== 200 || !launchResult.data || !launchResult.data.bridgeNo) {
    throw new Error((launchResult && launchResult.message) || '创建支付桥接失败')
  }

  const weixin = await getWeixinShareService()
  if (typeof weixin.launchMiniProgram !== 'function') {
    throw new Error('当前微信能力不支持拉起小程序，请升级基础环境配置')
  }

  const launchConfig = await getMiniProgramLaunchConfig(options)
  const miniProgramLaunchId = getMiniProgramLaunchId(launchConfig, options)
  const miniProgramLaunchType = getMiniProgramLaunchType(launchConfig, options)
  const baseLaunchPath = options.miniProgramPath
    || (launchResult.data && launchResult.data.path)
    || 'subpages/payment/bridge'
  const launchPath = buildLaunchPath(baseLaunchPath, {
    orderNo,
    payAmount: launchResult.data.payAmount || '',
    merchantName: getPaymentMerchantName(launchConfig, options, launchResult.data || {}),
    productName: (launchResult.data && launchResult.data.productName) || options.productName || ''
  })

  // 拉起小程序
  await new Promise((resolve, reject) => {
    weixin.launchMiniProgram({
      id: miniProgramLaunchId,
      path: launchPath,
      type: miniProgramLaunchType
    }, resolve, (err) => {
      reject(new Error((err && err.message) || '拉起微信小程序失败'))
    })
  })

  return {
    orderNo,
    bridgeNo: launchResult.data.bridgeNo,
    path: launchPath,
    success: true
  }
  // #endif

  // #ifndef APP-PLUS
  throw new Error('当前平台不支持拉起微信小程序支付')
  // #endif
}

/**
 * H5 端跳转微信小程序完成支付（商品订单）
 * 复用小程序桥接支付链路：先创建支付桥接会话，再跳转小程序桥接页；
 * 微信内 H5（web-view 环境）直接 navigateTo，普通浏览器弹窗引导，
 * 不新增其他支付渠道
 * @param {String} orderNo - 订单号
 * @param {Object} options - 配置选项
 * @returns {Promise<Object>} { success, mode: 'miniprogram' | 'guide' }
 */
export async function launchH5MiniProgramPay(orderNo, options = {}) {
  if (!orderNo) {
    throw new Error('订单号不能为空')
  }

  const launchResult = await post('/payment/bridge/launch', {
    orderNo,
    returnPath: options.returnPath || ''
  }, {
    showLoading: false,
    showError: false
  })

  if (!launchResult || launchResult.code !== 200 || !launchResult.data || !launchResult.data.bridgeNo) {
    throw new Error((launchResult && launchResult.message) || '创建支付桥接失败')
  }

  const launchPath = buildLaunchPath('subpages/payment/bridge', {
    bridgeNo: launchResult.data.bridgeNo,
    orderNo,
    payAmount: launchResult.data.payAmount || '',
    merchantName: getPaymentMerchantName({}, options, launchResult.data || {}),
    productName: (launchResult.data && launchResult.data.productName) || options.productName || ''
  })

  // #ifdef H5
  try {
    if (typeof wx !== 'undefined' && wx.miniProgram && typeof wx.miniProgram.navigateTo === 'function') {
      wx.miniProgram.navigateTo({ url: '/' + launchPath })
      return { success: true, mode: 'miniprogram' }
    }
  } catch (e) {}
  // #endif

  uni.showModal({
    title: '请到微信小程序支付',
    content: options.guideMessage || '请在微信小程序中完成本订单支付',
    showCancel: false
  })
  return { success: false, mode: 'guide' }
}
