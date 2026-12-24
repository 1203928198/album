/**
 * 后台菜单 → 权限码 映射 & 权限缓存（前端唯一事实来源）
 *
 * <p>与后端 {@code com.example.ht.security.AdminPermissionCatalog} 一一对应：
 * 后端用同一套码做接口门禁，前端用这套码控制"侧边栏显示哪些菜单 / 能否直接输入 URL 进入"。
 * 改权限码时两边必须一起改，否则会出现"菜单看得见但接口 403"或相反。</p>
 *
 * <p>父级分组（数据统计 / 用户管理 / 订单管理 …）本身不配码，只要组内还有被授权的子菜单就显示，
 * 避免出现"有子菜单却看不到父级"的情况。</p>
 */
import { getCurrentAdminPermissions } from '@/api'

/** 路由 name → 权限码 */
export const ROUTE_PERMISSION = Object.freeze({
  // 数据统计
  DashboardOverview: 'dashboard:overview',
  DashboardHotProducts: 'dashboard:hot-products',
  DashboardDealUsers: 'dashboard:deal-users',
  // 用户管理
  UserList: 'user:list',
  Merchant: 'merchant:manage',
  Agent: 'agent:manage',
  // 会员云空间：接口（/admin/membership-user/**）在 Controller 内校验 user:list，
  // 修改套餐那一步单独校验 user:manage，故菜单入口沿用 user:list。
  MemberUser: 'user:list',
  // 关系列表：接口（/admin/commission/referral/list）由 AdminPermissionCatalog 的
  // /admin/commission 规则门禁，权限码为 finance:commission，故菜单必须同码。
  RelationList: 'finance:commission',
  Business: 'merchant:onboard',
  // 商品管理
  Product: 'product:catalog',
  // 订单管理
  OrderList: 'order:list',
  OrderComplaint: 'order:complaint',
  OrderReview: 'order:review',
  OrderRefund: 'order:refund',
  OrderIntervention: 'order:intervention',
  // 财务管理
  Transaction: 'finance:transactions',
  SelfIncomeDetail: 'finance:transactions',
  WithdrawInstructions: 'finance:withdraw-instructions',
  Withdrawal: 'finance:self-income',
  CommissionIncome: 'finance:commission',
  CommissionWithdrawal: 'finance:commission-withdrawal',
  DailyStatement: 'finance:statement',
  PaymentInfo: 'finance:payment-info',
  // 内容与消息
  Notice: 'notice:manage',
  Chat: 'message:chat',
  ChatRecords: 'message:records',
  Notification: 'message:notification',
  // 系统设置
  Setting: 'system:settings',
  LogConfig: 'system:operation-log',
  // 管理员管理
  AdminPermission: 'admin:accounts',
  AdminOnlineUsers: 'admin:online',
  AdminLoginHistory: 'admin:login-history',
  // 三方配置（每个页面一个独立码，管理员可只分配其中某几项）
  SystemConfiguration: 'config:sms',
  SMSConfiguration: 'config:sms',
  CloudStorage: 'config:cloud-storage',
  WechatIdentifyConfig: 'config:wechat-identify',
  WechatConfiguration: 'config:wechat',
  MoveNotification: 'config:move-notification',
  MiniappAuth: 'config:miniapp-auth',
  MarketingDownload: 'config:marketing-download',
  MarketingFollow: 'config:marketing-follow',
  MarketingShare: 'config:marketing-share',
  CustomerService: 'config:customer-service',
  CustomDomainAudit: 'config:domain',
  PlatformDomainManage: 'config:platform-domain',
  ShopPopularity: 'config:shop-popularity',
  ShopListPageSize: 'config:shop-list-page-size',
  ShopLinkDefault: 'config:shop-link-default',
  // 搜图与同步
  ImageSearchService: 'image-search:service',
  ImageSearchProductStats: 'image-search:stats',
  ImageSearchWorkerStats: 'image-search:workers',
  ImageSearchSyncConfig: 'image-search:config',
  SyncRule: 'sync:rules',
  oneClickMove: 'move:one-click',
  MoveFetchConfig: 'move:fetch-config',
  AutoMoveScan: 'move:auto-scan',
  apiTokenConfig: 'move:api-token',
  // 搜索运维
  EsCollect: 'es:collect',
  EsSyncStats: 'es:stats',
  EsFallbackStatus: 'es:fallback',
  OcrStats: 'ocr:stats',
  // 2026-10-22 合并 master 补充：Python OCR 服务健康检查页（/python-ocr-health）。
  // 原改动写在 layout/index.vue 的内联 ROUTE_PERMISSION 里，而该常量已整体抽到本文件，
  // 内联副本已删除，故在此补上，避免该页在菜单里被权限过滤掉。
  // 权限码沿用 master 原意与 OcrStats 共用 'ocr:stats'：能看到 OCR 识别统计的人
  // 同时能看到这份健康检查，不额外拆分权限码，避免后端 AdminPermissionCatalog 也要同步改。
  PythonOcrHealth: 'ocr:stats',
  TransferOcrStats: 'ocr:transfer-stats',
  // ---- 以下是 hidden 路由（不出现在侧边栏），但地址栏仍可直接访问，必须同样受控 ----
  // 「系统设置」页内的 Tab / 旧链接兜底
  Membership: 'system:settings',
  SyncBoost: 'system:settings',
  Commission: 'system:settings',
  PaymentProvider: 'system:settings',
  PaymentConfig: 'system:settings',
  MiniappConfig: 'system:settings',
  HuifuConfig: 'system:settings',
  AutoReply: 'system:settings',
  Domain: 'system:settings',
  WebsiteConfig: 'system:settings',
  SettingAgent: 'system:settings',
  passeagesetting: 'system:settings',
  CardSecret: 'system:settings',
  StoragePackage: 'system:settings',
  OrderConfig: 'system:settings',
  OrderIdentityApi: 'system:settings',
  AppPushSwitches: 'system:settings',
  PaymentCode: 'system:settings',
  productAutosync: 'system:settings',
  TextRegexConfig: 'system:settings',
  FeatureEntries: 'system:settings',
  ServiceHealth: 'system:settings',
  // 「管理员设置」页与「管理员权限」页是同一个页面文件，权限口径也用同一个码
  Admin: 'admin:accounts',
  // 「三方配置」里已合并/重定向的旧页面
  ShopLinkDomain: 'config:domain',
  ShopLinkDefaultLegacy: 'config:shop-link-default',
  DomainList: 'config:platform-domain',
  // 同步规则统计是「商品同步规则」页的二级页
  SyncRuleDashboard: 'sync:rules'
  // 说明：UserProfile（个人信息）与 Password（修改密码）属于任何管理员都可用的自身设置，故意不配码
})

/** 路由 name → 实际路径（用于"无权时跳到一个有权限的首页"） */
export const ROUTE_PATH = Object.freeze({
  DashboardOverview: '/dashboard/overview',
  DashboardHotProducts: '/dashboard/hot-products',
  DashboardDealUsers: '/dashboard/deal-users',
  UserList: '/user/list',
  Merchant: '/user/merchant',
  Agent: '/user/agent',
  MemberUser: '/user/member',
  RelationList: '/user/relation',
  Business: '/user/business',
  Product: '/product',
  OrderList: '/order/list',
  OrderComplaint: '/order/complaint',
  OrderReview: '/order/review',
  OrderRefund: '/order/refund',
  OrderIntervention: '/order/intervention',
  Transaction: '/finance/transaction',
  Withdrawal: '/finance/withdrawal',
  CommissionIncome: '/finance/619',
  CommissionWithdrawal: '/finance/commission-withdrawal',
  DailyStatement: '/finance/daily-statement',
  PaymentInfo: '/finance/payment-info',
  Notice: '/notice',
  Chat: '/message/chat',
  ChatRecords: '/message/chat-records',
  Notification: '/message/notification',
  Setting: '/setting/membership',
  LogConfig: '/setting/log-config',
  AdminPermission: '/admin-management/permissions',
  AdminOnlineUsers: '/admin-management/online',
  AdminLoginHistory: '/admin-management/login-history',
  SystemConfiguration: '/systemConfiguration/SMSConfiguration',
  SMSConfiguration: '/systemConfiguration/SMSConfiguration',
  CloudStorage: '/systemConfiguration/cloudStorage',
  WechatIdentifyConfig: '/systemConfiguration/IdentifyConfiguration',
  WechatConfiguration: '/systemConfiguration/WechatConfiguration',
  MoveNotification: '/systemConfiguration/MoveNotification',
  MiniappAuth: '/systemConfiguration/MiniappAuth',
  MarketingDownload: '/systemConfiguration/MarketingDownload',
  MarketingFollow: '/systemConfiguration/MarketingFollow',
  MarketingShare: '/systemConfiguration/MarketingShare',
  CustomerService: '/systemConfiguration/CustomerService',
  CustomDomainAudit: '/systemConfiguration/custom-domain-audit',
  PlatformDomainManage: '/systemConfiguration/platform-domain',
  ShopPopularity: '/systemConfiguration/shop-popularity',
  ShopListPageSize: '/systemConfiguration/shop-list-page-size',
  ShopLinkDefault: '/shop-link-default',
  ImageSearchService: '/image-search-service',
  ImageSearchProductStats: '/image-search-product-stats',
  ImageSearchWorkerStats: '/image-search-worker-stats',
  ImageSearchSyncConfig: '/image-search-sync-config',
  SyncRule: '/sync-rule',
  oneClickMove: '/oneClickMove',
  MoveFetchConfig: '/move-fetch-config',
  AutoMoveScan: '/auto-move-scan',
  apiTokenConfig: '/apiTokenConfig',
  EsCollect: '/es-collect',
  EsSyncStats: '/es-sync-stats',
  EsFallbackStatus: '/es-fallback-status',
  OcrStats: '/ocr-stats',
  // 2026-10-22 合并 master 补充：与 router/index.js 中
  // { path: 'python-ocr-health', name: 'PythonOcrHealth' } 对应。
  // 该路由挂在根 Layout 下（与 /ocr-stats 同级），因此完整路径就是 /python-ocr-health；
  // 这里必须有值，否则无权限时的兜底跳转 ROUTE_PATH[name] 会拿到 undefined。
  PythonOcrHealth: '/python-ocr-health',
  TransferOcrStats: '/transfer-ocr-stats'
})

/** 登录后的兜底落地页候选顺序（取第一个有权限的） */
const LANDING_ORDER = [
  'DashboardOverview',
  'OcrStats',
  'Product',
  'OrderList',
  'UserList',
  'Setting'
]

const CACHE_KEY = 'adminPermissionCache'
const CACHE_TTL = 5 * 60 * 1000

let cache = null
let cacheAt = 0
let inflight = null

function readPersisted() {
  try {
    const raw = localStorage.getItem(CACHE_KEY)
    if (!raw) return null
    const parsed = JSON.parse(raw)
    if (!parsed || !Array.isArray(parsed.codes)) return null
    return parsed
  } catch (e) {
    return null
  }
}

function persist(state) {
  try {
    localStorage.setItem(CACHE_KEY, JSON.stringify({ ...state, at: Date.now() }))
  } catch (e) {
    /* 隐私模式/容量满：忽略，内存缓存仍然可用 */
  }
}

/** 退出登录/切换账号时必须清掉，否则新账号会沿用上一个账号的菜单 */
export function clearAdminPermissionCache() {
  cache = null
  cacheAt = 0
  inflight = null
  try {
    localStorage.removeItem(CACHE_KEY)
  } catch (e) {
    /* ignore */
  }
}

/**
 * 读取当前登录管理员的菜单权限。
 *
 * <p>失败时不会抛异常，而是回退到"上一次成功结果（localStorage）"，再不行就返回空集合：
 * 菜单宁可不显示，也不能因为一次接口抖动就把全部菜单放开——那就等于绕过权限分配。</p>
 *
 * @param {boolean} force 是否强制刷新（分配权限保存后建议传 true）
 * @returns {Promise<{codes: string[], superAdmin: boolean, authorized: boolean, failed: boolean}>}
 */
export async function loadAdminPermissions(force = false) {
  const now = Date.now()
  if (!force && cache && now - cacheAt < CACHE_TTL) return cache
  if (inflight) return inflight

  inflight = getCurrentAdminPermissions()
    .then((res) => {
      const data = (res && res.data && res.data.data) || {}
      const codes = Array.isArray(data.permissionCodes) ? data.permissionCodes : []
      const state = {
        codes,
        superAdmin: !!data.superAdmin,
        // superAdmin=true 表示该账号不受限；configured=false 表示旧账号"未配置=全通"
        authorized: true,
        failed: false
      }
      cache = state
      cacheAt = Date.now()
      persist(state)
      return state
    })
    .catch((error) => {
      console.error('[permission] 加载管理员菜单权限失败，按无权限处理', error)
      const persisted = readPersisted()
      const state = persisted
        ? { codes: persisted.codes || [], superAdmin: !!persisted.superAdmin, authorized: true, failed: true }
        : { codes: [], superAdmin: false, authorized: false, failed: true }
      cache = state
      cacheAt = Date.now()
      return state
    })
    .finally(() => {
      inflight = null
    })

  return inflight
}

/** 当前权限集合是否包含某个权限码 */
export function includesPermission(codes, code) {
  if (!code) return true
  return Array.isArray(codes) && codes.includes(code)
}

/** 某路由 name 是否可访问（未登记权限的路由视为公开，如个人信息页） */
export function canAccessRoute(codes, routeName) {
  if (routeName === 'SyncRule') return includesPermission(codes, 'sync:rules') || includesPermission(codes, 'sync:tasks')
  const required = ROUTE_PERMISSION[routeName]
  if (!required) return true
  return includesPermission(codes, required)
}

/** 找一个当前账号有权访问的落地页 */
export function firstAllowedPath(codes) {
  for (const name of LANDING_ORDER) {
    if (canAccessRoute(codes, name)) return ROUTE_PATH[name] || null
  }
  for (const name of Object.keys(ROUTE_PATH)) {
    if (canAccessRoute(codes, name)) return ROUTE_PATH[name]
  }
  return null
}
