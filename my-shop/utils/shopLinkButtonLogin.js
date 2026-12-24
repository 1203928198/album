/**
 * 链接店铺（相册网址）访客按钮「登录模式」公共逻辑（需求11.1-26）。
 *
 * 配置来源：店铺级 shop_info 三列 > 管理端 system_config 平台默认 > 后端内置默认值，由
 * `com.example.ht.shop.service.ShopLinkButtonLoginConfigService` 合并后，
 * 随 `GET /public/shop/{shopLink}`（PublicShopHomeDTO）下发：
 *   - buttonLoginMode  1=需要登录（默认，弹登录引导）/ 2=跳转小程序对应界面
 *   - buttonJumpAppId  模式2 目标小程序 appId（后端已回退内置默认 wxb8285f5b15969d7b）
 *   - buttonJumpPaths  action → 小程序页面路径（后端已合并内置默认表）
 *
 * ⚠️ 三处口径必须保持一致，改一处要同步另外两处：
 *   1) javaitem   ShopLinkButtonLoginConfigService#BUILT_IN_JUMP_PATHS（+ 下方的 ACTION_* 常量）
 *   2) admin-panel src/api/index.js 里 SHOP_LINK_BUTTON_ACTIONS / SHOP_LINK_BUTTON_JUMP_PATH_DEFAULTS
 *   3) 本文件 GUEST_BUTTON_DEFAULT_JUMP_PATHS
 *
 * 使用方：subpages/user/user.vue（店铺页）与 subpages/shop/productDetail/productDetail.vue（商品详情页），
 * 两个页面的按钮都要走同一份逻辑，不能各写一套。需求 8 起每个店铺可以独立选择模式，
 * 前端只消费 /public/shop/{shopLink} 已合并好的结果，不再自行区分店铺/平台来源。
 */
import envConfig from '@/config/env.js'
import { get } from '@/utils/http.js'

/** 模式1：需要登录（默认）——访客点按钮弹登录引导。 */
export const BUTTON_LOGIN_MODE_LOGIN_REQUIRED = 1
/** 模式2：跳转小程序对应界面。 */
export const BUTTON_LOGIN_MODE_JUMP_MINI_PROGRAM = 2
/**
 * 小程序端链接店铺配置页的第一档「跟随平台默认」（需求 8）：
 * 保存时清空当前店铺覆盖，沿用平台既有配置。与后端 MODE_OFF 同值。
 */
export const BUTTON_LOGIN_MODE_OFF = 0

/** 兜底默认路径：未配置的 action 跳小程序首页（与后端 DEFAULT_JUMP_PATH 一致）。 */
export const DEFAULT_JUMP_PATH = '/pages/index/index'

/**
 * tabBar 页面清单（与 pages.json 的 tabBar.list 一致）。
 * tabBar 页只能用 switchTab 跳转，用 navigateTo 必失败，所以本小程序内跳页要先判断。
 */
export const GUEST_BUTTON_TAB_BAR_PAGES = [
  '/pages/index/index',
  '/pages/ShoppingCart/ShoppingCart',
  '/pages/friend/friend',
  '/pages/mailbox/mailbox',
  '/pages/mine/mine'
]

/**
 * 内置默认路径表（与后端 ShopLinkButtonLoginConfigService#BUILT_IN_JUMP_PATHS、
 * 管理端 SHOP_LINK_BUTTON_JUMP_PATH_DEFAULTS 三处一致）。
 * 全部路径都已在 pages.json 中确认存在，且不依赖入参即可打开。
 */
export const GUEST_BUTTON_DEFAULT_JUMP_PATHS = {
  // —— 原 10 条（需求11.1-26 首版）——
  // 购物车用 ShoppingCartFull：pages/ShoppingCart/ShoppingCart 是 tabBar 页，
  // navigateTo 跳不过去（只能 switchTab）；ShoppingCartFull 是普通子页，
  // navigateTo 可直达，且与 App 自身"购物车"按钮的跳转目标一致。
  cart: '/pages/ShoppingCart/ShoppingCartFull',
  orders: '/subpages/order/order',
  subscribe: '/subpages/mailbox/subscriberList',
  publish: '/subpages/shop/addProduct/addProduct',
  batch_manage: '/subpages/shop/batchProduct/batchProduct',
  batch_share: '/subpages/shop/batchShare/batchShare',
  batch_transfer: '/subpages/shop/batchTransfer/batchTransfer',
  category_manage: '/subpages/shop/myProductList/myProductList',
  follow: DEFAULT_JUMP_PATH,
  unfollow: DEFAULT_JUMP_PATH,
  // —— 补充 5 条（甲方条目 11.1-26 追查：这些按钮原先不在任何路径表里，
  //    会兜底到 /pages/index/index，客户点「立即购买/收货地址/在线聊天/收藏/转存」被扔到首页）——
  // 立即购买：与 SelectSpecDialog 的 buy 分支最终落点一致（确认订单页）
  buy: '/subpages/order/confirm',
  // 收货地址：与商品详情页 handleCurrentAddressEdit 一致（地址列表-选择模式页面的无参形态）
  address: '/subpages/mine/address/address-list',
  // 在线聊天：具体会话页 messageDetail 需要 toUserId 才能打开，静态路径带不了，
  // 因此落到聊天/消息列表页（pages.json 中确实存在，可独立打开）
  chat: '/subpages/mailbox/chatList',
  // 收藏：App 内没有"我的收藏"列表页（收藏动作只需登录，列表页不存在，不编造路径），
  // 所以落到 tabBar「我的」，客户可在目标小程序里登录后继续操作
  collect: '/pages/mine/mine',
  // 一键转存：单个商品转存页 transferProduct 需要 transferId（无参进入会 toast「参数错误」并返回），
  // 因此落到可独立打开的「自动转存」设置页；具体商品点击时用 pathOverride 带 transferId。
  transfer: '/subpages/shop/autoTransfer/autoTransfer',
  // —— 需求 8 新增 3 个独立 action ——
  // 自动转存：与「批量转存」区分，落到自动转存设置页
  auto_transfer: '/subpages/shop/autoTransfer/autoTransfer',
  // 商品详情：静态默认不带 id；实际点击商品时用 pathOverride 带商品 id / 店铺参数
  product_detail: '/subpages/shop/productDetail/productDetail',
  // 时间组：日期商品列表；实际点击时用 pathOverride 带 date/title/userId/shopLink
  time_group: '/subpages/user/dateProducts'
}

/** 空白值转空串（避免 null/undefined 参与路径判断）。 */
function toTrimmedString(value) {
  if (value === null || value === undefined) return ''
  return String(value).trim()
}

/**
 * 归一化后端下发的按钮登录配置。
 * 任何异常 / 字段缺失都保守回退到「模式1（需要登录）+ 内置路径表」，绝不抛错。
 * @param {Object} home /public/shop/{shopLink} 的响应体（缺失时按未配置处理）
 * @returns {{ buttonLoginMode: number, buttonJumpAppId: string, buttonJumpPaths: Object }}
 */
export function normalizeButtonLoginConfig(home) {
  try {
    const source = home && typeof home === 'object' ? home : {}
    const mode = source.buttonLoginMode === 2 || source.buttonLoginMode === '2'
      ? BUTTON_LOGIN_MODE_JUMP_MINI_PROGRAM
      : BUTTON_LOGIN_MODE_LOGIN_REQUIRED
    const appId = source.buttonJumpAppId === null || source.buttonJumpAppId === undefined
      ? ''
      : toTrimmedString(source.buttonJumpAppId)
    const rawPaths = source.buttonJumpPaths
    const paths = rawPaths && typeof rawPaths === 'object' && !Array.isArray(rawPaths)
      ? { ...rawPaths }
      : {}
    return {
      buttonLoginMode: mode,
      buttonJumpAppId: appId,
      buttonJumpPaths: paths
    }
  } catch (e) {
    console.warn('[访客按钮] 解析按钮登录模式配置失败，已按需要登录处理:', e)
    return {
      buttonLoginMode: BUTTON_LOGIN_MODE_LOGIN_REQUIRED,
      buttonJumpAppId: '',
      buttonJumpPaths: {}
    }
  }
}

/**
 * 读取 /public/shop/{shopLink} 并解析出按钮登录配置（商品详情页用；店铺页已有 shopHome 无需再请求）。
 * @param {string} shopLink 店铺短链后缀
 * @returns {Promise<{buttonLoginMode:number,buttonJumpAppId:string,buttonJumpPaths:Object}>}
 */
export async function fetchGuestButtonLoginConfig(shopLink) {
  const link = toTrimmedString(shopLink)
  if (!link) return normalizeButtonLoginConfig(null)
  try {
    const res = await get(`/public/shop/${encodeURIComponent(link)}`, {}, {
      showLoading: false,
      showError: false
    })
    const data = res && res.data ? res.data : null
    return normalizeButtonLoginConfig(data)
  } catch (e) {
    console.warn('[访客按钮] 读取链接店铺按钮配置失败，按需要登录处理:', e)
    return normalizeButtonLoginConfig(null)
  }
}

/**
 * 模式2 的目标路径：管理端/后端配置优先，未配置时用本文件的内置默认表，都没有才回退首页。
 * @param {Object} buttonJumpPaths 后端下发的路径表
 * @param {string} actionName 按钮标识（与 ensureLoginForGuest 的实参一致）
 * @param {string} [pathOverride] 调用方给定的动态路径（可带 query），优先使用
 * @returns {string} 以 / 开头的页面路径
 */
export function getGuestButtonJumpPath(buttonJumpPaths, actionName, pathOverride) {
  const override = toTrimmedString(pathOverride)
  if (override) return override
  const paths = buttonJumpPaths && typeof buttonJumpPaths === 'object' ? buttonJumpPaths : {}
  const configured = actionName ? toTrimmedString(paths[actionName]) : ''
  if (configured) return configured
  const builtIn = actionName ? toTrimmedString(GUEST_BUTTON_DEFAULT_JUMP_PATHS[actionName]) : ''
  return builtIn || DEFAULT_JUMP_PATH
}

/**
 * 需求11.1-26 后补（甲方：先做「关注 / 取消关注」两个按钮看效果）：
 * 模式2 下「关注 / 取消关注」的"对应小程序界面"＝本小程序里同一家店铺的店铺页
 * （带 from=share&shopLink=xxx&userId=yyy，进店后即可登录并继续关注操作），
 * 而不是内置默认表里的 /pages/index/index 首页。
 * 参数缺失（既没有 shopLink 也没有 userId）时回退默认首页。
 */
export function getGuestButtonFollowTargetPath({ shopLink, userId } = {}) {
  const link = toTrimmedString(shopLink)
  const owner = toTrimmedString(userId)
  if (!link && !owner) return DEFAULT_JUMP_PATH
  const params = ['from=share']
  if (owner) params.push(`userId=${encodeURIComponent(owner)}`)
  if (link) params.push(`shopLink=${encodeURIComponent(link)}`)
  return `/subpages/user/user?${params.join('&')}`
}

/** 是否 tabBar 页面（tabBar 页只能 switchTab）。 */
export function isGuestButtonTabBarPath(path) {
  const normalized = toTrimmedString(path).split('?')[0]
  return GUEST_BUTTON_TAB_BAR_PAGES.indexOf(normalized) >= 0
}

/**
 * 当前小程序自己的 appId：
 * 微信端优先用运行时 wx.getAccountInfoSync()（最准），取不到时回退 config/env.js 里构建期配置的 appId。
 * 拿不到时返回空串，调用方按「无法比较」处理。
 */
export function getCurrentMiniProgramAppId() {
  let appId = ''
  try {
    // #ifdef MP-WEIXIN
    if (typeof uni.getAccountInfoSync === 'function') {
      const info = uni.getAccountInfoSync() || {}
      appId = (info.miniProgram && info.miniProgram.appId) || ''
    }
    // #endif
  } catch (e) {
    appId = ''
  }
  if (!appId) {
    const configured = envConfig && envConfig.wechatMiniProgram ? envConfig.wechatMiniProgram.appId : ''
    appId = toTrimmedString(configured)
  }
  return appId
}

/**
 * 模式2 的跳转计划：是否跨小程序跳、跳哪个路径。
 *
 * - 明确配置了 buttonJumpAppId 且与当前小程序 appId 不同 → 跨小程序跳（navigateToMiniProgram）；
 * - appId 未配置 / 与当前小程序相同（后端默认值 wxb8285f5b15969d7b 就是本小程序）→ 本小程序内跳页；
 * - 当前 appId 拿不到（空串）时不冒险：只在「明确配置了 appId」的情况下跨小程序跳，
 *   否则仍走本小程序内跳页（避免把客户跳到不存在的小程序或自身导致失败）。
 *
 * @param {Object} [options] 同 jumpGuestButtonTarget：可传 pathOverride 覆盖目标路径（可带 query）
 * @returns {{ path: string, crossProgram: boolean, appId: string }}
 */
export function resolveGuestButtonJumpPlan(actionName, buttonJumpPaths, buttonJumpAppId, pathOverride) {
  const path = getGuestButtonJumpPath(buttonJumpPaths, actionName, pathOverride)
  const targetAppId = toTrimmedString(buttonJumpAppId)
  const currentAppId = getCurrentMiniProgramAppId()
  const crossProgram = !!targetAppId && currentAppId !== targetAppId
  return {
    path,
    crossProgram,
    appId: targetAppId
  }
}

/**
 * 模式2 的实际跳转（仅供微信小程序端调用，H5 / App 端由调用方保持原有登录引导）。
 *
 * - 跨小程序：uni.navigateToMiniProgram({ appId, path })。该 API H5 不可用，
 *   平台不支持或跳转失败时都回调 onFail（调用方回退到原有登录引导，不静默失败）；
 * - 本小程序内：tabBar 页用 switchTab，普通页用 navigateTo，失败同样回调 onFail。
 *
 * @param {Object} params
 * @param {string} params.actionName 按钮标识
 * @param {Object} params.buttonJumpPaths 后端下发的路径表
 * @param {string} params.buttonJumpAppId 后端下发的目标 appId
 * @param {string} [params.pathOverride] 动态目标路径（可带 query），优先于路径表
 * @param {Function} [params.onFail] 跳转无法进行 / 失败时的回退回调
 * @returns {boolean} 是否已经发起跳转（true 表示本次点击已由跳转接管）
 */
export function jumpGuestButtonTarget({ actionName, buttonJumpPaths, buttonJumpAppId, pathOverride, onFail } = {}) {
  const fail = () => {
    if (typeof onFail === 'function') {
      try {
        onFail()
      } catch (e) {
        console.warn('[访客按钮] 跳转失败回退处理异常:', e)
      }
    }
  }
  const plan = resolveGuestButtonJumpPlan(actionName, buttonJumpPaths, buttonJumpAppId, pathOverride)

  if (plan.crossProgram) {
    if (typeof uni.navigateToMiniProgram !== 'function') {
      // H5 / App 等平台没有该 API：不跳转，交给调用方走原有登录引导
      return false
    }
    try {
      uni.navigateToMiniProgram({
        appId: plan.appId,
        // navigateToMiniProgram 的 path 不要前导斜杠（本小程序内跳页则必须带）
        path: plan.path.replace(/^\//, ''),
        fail: fail
      })
    } catch (e) {
      fail()
    }
    return true
  }

  // 本小程序内跳页
  try {
    if (isGuestButtonTabBarPath(plan.path)) {
      uni.switchTab({ url: plan.path, fail: fail })
    } else {
      uni.navigateTo({ url: plan.path, fail: fail })
    }
  } catch (e) {
    fail()
  }
  return true
}

/**
 * H5 手机浏览器是否值得尝试唤起微信小程序。
 *
 * <p>微信 URL Scheme 在手机浏览器里可以唤起微信；桌面浏览器通常没有可用的微信协议处理器，
 * 强行跳转会表现为“点了没反应”。因此桌面 H5 直接返回 false，由调用方继续弹登录引导/二维码。</p>
 */
function isH5MobileBrowser() {
  // #ifdef H5
  try {
    const ua = String((typeof navigator !== 'undefined' && navigator.userAgent) || '')
    return /Android|iPhone|iPad|iPod|HarmonyOS|Mobile/i.test(ua)
  } catch (e) {
    return false
  }
  // #endif
  return false
}

/**
 * 模式2 的 H5 跳转：手机浏览器通过后端 GET /wx/urlScheme 生成 URL Scheme 唤起小程序。
 *
 * <p>约束：后端 /wx/urlScheme 只会为平台配置的小程序生成 scheme，无法按任意 appId 生成。
 * 所以当店铺级 buttonJumpAppId 与平台 appId 不一致时，本函数不冒险跳错小程序，直接返回 false
 * 让调用方回退登录引导。请求或唤起失败也会回调 onFail，绝不静默失败。</p>
 *
 * <p>返回值 true 只表示“已发起异步跳转请求”，不表示微信已经成功打开；失败通过 onFail 通知。
 * 因此调用方拿到 true 后应立即阻断原按钮动作，避免既跳转又弹登录框。</p>
 *
 * @param {Object} params 同 jumpGuestButtonTarget
 * @returns {boolean} 是否已发起 H5 跳小程序请求
 */
export function jumpGuestButtonTargetInH5({ actionName, buttonJumpPaths, buttonJumpAppId, pathOverride, onFail } = {}) {
  const fail = () => {
    if (typeof onFail === 'function') {
      try {
        onFail()
      } catch (e) {
        console.warn('[访客按钮] H5 跳转失败回退处理异常:', e)
      }
    }
  }
  if (!isH5MobileBrowser()) return false

  const plan = resolveGuestButtonJumpPlan(actionName, buttonJumpPaths, buttonJumpAppId, pathOverride)
  const platformAppId = getCurrentMiniProgramAppId()
  // 目标 appId 与平台 appId 不一致时，/wx/urlScheme 没有能力生成对应小程序的 scheme，直接回退。
  if (plan.appId && platformAppId && plan.appId !== platformAppId) {
    console.warn('[访客按钮] H5 目标小程序与平台 appId 不一致，无法生成 URL Scheme:', plan.appId, platformAppId)
    return false
  }

  // #ifdef H5
  try {
    const normalizedPath = plan.path.startsWith('/') ? plan.path : `/${plan.path}`
    const queryIndex = normalizedPath.indexOf('?')
    const pagePath = (queryIndex >= 0 ? normalizedPath.slice(0, queryIndex) : normalizedPath).replace(/^\//, '')
    const pageQuery = queryIndex >= 0 ? normalizedPath.slice(queryIndex + 1) : ''
    get('/wx/urlScheme', { path: pagePath, query: pageQuery }, {
      showLoading: false,
      showError: false
    }).then((res) => {
      const scheme = res && res.data && res.data.urlScheme
      if (!scheme) throw new Error('后端未返回小程序跳转链接')

      let settled = false
      let fallbackTimer = null
      const cleanup = () => {
        if (fallbackTimer) clearTimeout(fallbackTimer)
        fallbackTimer = null
        if (typeof document !== 'undefined' && document.removeEventListener) {
          document.removeEventListener('visibilitychange', handleVisibilityChange)
        }
      }
      const handleVisibilityChange = () => {
        // 页面被切到后台说明微信已被唤起，不再误报失败。
        if (typeof document !== 'undefined' && document.hidden) {
          settled = true
          cleanup()
        }
      }
      const handleOpenFail = () => {
        if (settled) return
        settled = true
        cleanup()
        fail()
      }
      if (typeof document !== 'undefined' && document.addEventListener) {
        document.addEventListener('visibilitychange', handleVisibilityChange)
      }
      // 浏览器拦截自定义协议时页面不会隐藏；给 1.8 秒判断窗口后回退登录引导。
      fallbackTimer = setTimeout(() => {
        if (typeof document === 'undefined' || !document.hidden) handleOpenFail()
      }, 1800)
      window.location.href = scheme
    }).catch((error) => {
      console.warn('[访客按钮] H5 获取小程序 URL Scheme 失败:', error)
      fail()
    })
    return true
  } catch (e) {
    console.warn('[访客按钮] H5 发起小程序跳转异常:', e)
    fail()
    return false
  }
  // #endif

  return false
}

export default {
  BUTTON_LOGIN_MODE_OFF,
  BUTTON_LOGIN_MODE_LOGIN_REQUIRED,
  BUTTON_LOGIN_MODE_JUMP_MINI_PROGRAM,
  DEFAULT_JUMP_PATH,
  GUEST_BUTTON_TAB_BAR_PAGES,
  GUEST_BUTTON_DEFAULT_JUMP_PATHS,
  normalizeButtonLoginConfig,
  fetchGuestButtonLoginConfig,
  getGuestButtonJumpPath,
  getGuestButtonFollowTargetPath,
  isGuestButtonTabBarPath,
  getCurrentMiniProgramAppId,
  resolveGuestButtonJumpPlan,
  jumpGuestButtonTarget,
  jumpGuestButtonTargetInH5
}
