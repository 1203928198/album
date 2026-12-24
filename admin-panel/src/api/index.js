import store from '@/store'
import request from '@/utils/request'
import { getCurrentApiOrigin, getCurrentEnv, getLocalApiOrigin, getPreferredUploadBaseURL, isBrowserLocalhost } from '@/config/env'

function moveAdminRequest(config) {
  const baseURL = getCurrentEnv() === 'local' ? window.location.origin : getCurrentApiOrigin()
  return request({ ...config, baseURL })
}

export function getPythonOcrHealth({ signal, machineId } = {}) {
  return moveAdminRequest({
    url: '/api_move/move/admin/ocr-stats/python-health',
    params: { machineId },
    method: 'get',
    timeout: 10000,
    signal
  })
}

export function getPythonOcrMachines({ signal } = {}) {
  return moveAdminRequest({
    url: '/api_move/move/admin/ocr-stats/python-health/machines',
    method: 'get', timeout: 10000, signal
  })
}

export function setPythonOcrConfig(machineId, size, { signal } = {}) {
  return moveAdminRequest({
    url: '/api_move/move/admin/ocr-stats/python-health/config',
    method: 'post', params: { machineId, size }, timeout: 10000, signal
  })
}

function rewriteUploadUrlToLocal(url) {
  if (!url || typeof url !== 'string' || !isBrowserLocalhost()) return url

  const localOrigin = getLocalApiOrigin()
  if (!localOrigin) return url

  const normalized = url.trim()
  const apiPrefix = '/api/'
  const uploadsPath = '/uploads/'

  if (/^https?:\/\//i.test(normalized)) {
    try {
      const parsed = new URL(normalized)
      if (parsed.pathname.startsWith(apiPrefix)) {
        return `${localOrigin}${parsed.pathname}${parsed.search}${parsed.hash}`
      }
      if (parsed.pathname.startsWith(uploadsPath)) {
        return `${localOrigin}/api${parsed.pathname}${parsed.search}${parsed.hash}`
      }
    } catch (error) {
      return normalized
    }
  }

  if (normalized.startsWith(apiPrefix)) {
    return `${localOrigin}${normalized}`
  }

  if (normalized.startsWith(uploadsPath)) {
    return `${localOrigin}/api${normalized}`
  }

  return normalized
}

function normalizeUploadResponse(response) {
  const data = response?.data?.data
  if (!data || typeof data !== 'object') return response

  ;['fileUrl', 'url', 'filePath'].forEach((key) => {
    if (typeof data[key] === 'string') {
      data[key] = rewriteUploadUrlToLocal(data[key])
    }
  })

  return response
}


// ==================== 开发登录（已按要求停用） ====================
// 甲方要求："注释登录界面的开发登录入口"。
// 登录页的调试按钮已在提交 000372b 里移除，这里把配套的两个接口封装一并注释掉，
// 避免后续有人再从控制台 / 别的页面调用它们拿到后台 token。
// 如需本地联调，请在后端显式开启 local profile + auth.dev.enabled 后临时放回。
//
// // 本地免登（联调快速打通）
// export function devLogin(params) {
//   return request({
//     url: '/auth/devLogin',
//     method: 'post',
//     params
//   })
// }
//
// // 本地管理员免登（仅 local）
// export function devAdminLogin(params) {
//   return request({
//     url: '/auth/devAdminLogin',
//     method: 'post',
//     params
//   })
// }


// 用户登录
export function login(data) {
  return request({
    url: '/auth/login',
    method: 'post',
    data
  })
}

// 获取验证码
export function authCode(data) {
  return request({
    url: "/auth/generate",
    method: "get",
    data
  })
}

// 获取用户信息
// @update 契约修复：后端已把 /auth/info 整段注释掉（AuthController.java:79-89），线上 404 实测一致。
// 现存等价端点是兼容层 GET /commAuth/info（CommAuthCompatController.compatInfo，spec 行 343）。
// 注意：该兼容端点返回裸结构 { commUser: {...} }（无 Result 包装，且是 C 端 user 资料），
// 页面侧字段适配属 views 职责。
export function getAuthInfo(data) {
  return request({
    url: "/commAuth/info",
    method: "get",
    data
  })
}

// 上传用户头像
export function upLoadAvatar(data) {
  return request({
    url: "/local-file/upload/dto",
    method: "post",
    baseURL: getPreferredUploadBaseURL(),
    data,
    headers: {
      'Content-Type': 'multipart/form-data'
    }
  }).then(normalizeUploadResponse)
}

export function upLoadImg(data) {
  return request({
    url: "/local-file/upload/dtot",
    method: "post",
    baseURL: getPreferredUploadBaseURL(),
    data,
    headers: {
      'Content-Type': 'multipart/form-data'
    }
  }).then(normalizeUploadResponse)
}

// 用户管理相关接口
export function getUserList(params) {
  return request({
    url: '/admin/user/list',
    method: 'get',
    params
  })
}

// 用户详情（GET /admin/user/{userId}，AdminUserController#getUserDetail）
export function getUserDetail(userId) {
  return request({
    url: `/admin/user/${userId}`,
    method: 'get'
  })
}

// 管理员查看指定用户的通用统计数据（粉丝/关注/动态/获赞/商品/访客）
export function getAdminUserStat(userId) {
  return request({
    url: `/admin/user/${userId}/statistics`,
    method: 'get'
  })
}

// 管理员查看指定用户的卖家统计数据（dateRange: today/yesterday/week/month）
export function getAdminUserSellerStat(userId, dateRange) {
  return request({
    url: `/admin/user/${userId}/seller-statistics`,
    method: 'get',
    params: { dateRange }
  })
}

// 获取商家列表
export function getMerchantList(params) {
  return request({
    url: '/user/merchant/list',
    method: 'get',
    params
  })
}

// 添加用户
// @update 契约修复：后端不存在 POST /user/add。
// 本调用点新增的是 C 端 user 表用户（表单字段 username/gender/phone/email/status/password + avatarName），
// 等价端点是 POST /user/register（UserController.java:40 → userService.register(User)，spec 行 1132，
// tag=管理后台-用户管理；register 内部做用户名唯一性校验 + BCrypt 加密 + 默认头像）。
// ⚠️ 不要改成 POST /administrator：那是创建 admin_user 管理员账号（Administrator 实体，字段 userName/password/realName），
// 与“新增 C 端用户”语义不同，误用会凭空创建管理员账号。
// 字段差异：User.gender 是 Integer，而 views/user/list/index.vue:1322 的默认值是中文字符串 "男"，
// 直接提交会触发 Jackson 反序列化 400，故在函数内部做归一化（不改调用方签名）。
export function addUser(data) {
  const payload = { ...(data || {}) }
  const genderMap = { '男': 1, '女': 2, '未知': 0 }
  if (payload.gender !== undefined && payload.gender !== null) {
    if (Object.prototype.hasOwnProperty.call(genderMap, payload.gender)) {
      payload.gender = genderMap[payload.gender]
    } else {
      const gender = Number(payload.gender)
      if (Number.isNaN(gender)) {
        delete payload.gender
      } else {
        payload.gender = gender
      }
    }
  }
  if (payload.status !== undefined && payload.status !== null && !Number.isNaN(Number(payload.status))) {
    payload.status = Number(payload.status)
  }
  return request({
    url: '/user/register',
    method: 'post',
    data: payload
  })
}

// 更新用户
export function updateUser(data) {
  return request({
    url: '/admin/user/edit',
    method: 'put',
    data
  })
}

// 重置密码
export function resetUser(data) {
  return request({
    url: '/admin/user/reset',
    method: 'post',
    data
  })
}

//  设置用户的上级
export function setsuperior(data) {
  return request({
    url: '/admin/user/setsuperior',
    method: 'put',
    data
  })
}

// 删除用户
export function deleteUser(id) {
  return request({
    url: `/admin/user/delUser/${id}`,
    method: 'delete'
  })
}

// 商品管理相关接口
export function getProductList(params) {
  return request({
    url: '/admin/product/list',
    method: 'get',
    params
  })
}
// 上传商品图
export function upLoadPeojectMain(data) {
  return request({
    url: "/local-file/upload",
    method: "post",
    data,
    headers: {
      'Content-Type': 'multipart/form-data'
    }
  })
}
// 上传商品详情图
export function upLoadPeojectDetail(data) {
  return request({
    url: "/local-file/upload/batch",
    method: "post",
    data,
    headers: {
      'Content-Type': 'multipart/form-data'
    }
  })
}

export function addProduct(data) {
  return request({
    url: '/admin/product/add',
    method: 'post',
    data
  })
}

export function updateProduct(data) {
  return request({
    url: '/admin/product/update',
    method: 'put',
    data
  })
}

export function updateProductStatus(data) {
  return request({
    url: '/admin/product/status',
    method: 'put',
    data
  })
}

export function deleteProduct(id) {
  return request({
    url: `/admin/product/${id}`,
    method: 'delete'
  })
}

export function getProductDetail(id) {
  return request({
    url: `/admin/product/${id}`,
    method: 'get'
  })
}

// 上传图片（商家头像 / 店铺头像）
// 【已修】原路径 POST /api/users/updateAvatar 后端不存在（_backend_routes.txt 零命中、jar 字面量 users/updateAvatar=0）。
// 新增端点：POST /admin/merchant/avatar（AdminMerchantController.uploadMerchantAvatar），依据：
//   ① 复用既有本地落盘能力 LocalFileUploadService#uploadFile（LocalFileUploadServiceImpl.java:82-85），
//      而不是 C 端 POST /local-file/upload —— 后者用 token 反查 C 端 User，查不到即 USER_NOT_FOUND
//      （LocalFileUploadController.java:93-102），管理端 token 不保证命中；
//   ② 该端点同时接受 multipart 部件名 file 与 avatar，与两个调用点一致
//      （views/user/merchant/index.vue:354 用 avatar、:375 用 file）；
//   ③ 响应 data 内同时给出 url / avatar / fileUrl / path / name / size / type / updateTime。
// 调用方读取口径不同：商家头像读 res.data.avatar（:357，扁平字段），店铺头像读 res.data.data.url（:383）。
// 后端能给的只有 Result.data.* 这一层，「扁平 res.data.avatar」只能在前端补齐，
// 故此处做一次响应归一化，保证 views/user/merchant/index.vue 的调用与读取一行不改。
export function uploadImage(data) {
  return request({
    url: '/admin/merchant/avatar',
    method: 'post',
    baseURL: getPreferredUploadBaseURL(),
    data,
    headers: {
      'Content-Type': 'multipart/form-data'
    }
  }).then((res) => {
    const body = res && res.data ? res.data : null
    if (body && body.data && typeof body.data === 'object' && body.avatar == null) {
      body.avatar = body.data.avatar || body.data.url || body.data.fileUrl
    }
    return res
  })
}

// 订单管理相关接口
export function getOrderList(params) {
  return request({
    url: '/admin/order/list',
    method: 'get',
    params
  })
}

export function getOrderDetail(id) {
  return request({
    url: `/admin/order/${id}`,
    method: 'get'
  })
}

// 根据订单号获取订单详情
export function getOrderDetailByOrderNo(orderNo) {
  return request({
    url: `/admin/order/by-no/${orderNo}`,
    method: 'get'
  })
}

// 订单交易
export function getTransactionList(params) {
  return request({
    url: '/admin/wallet/transaction/list',
    method: 'get',
    params
  })
}

export function getAdminSelfIncomeRecords(params) {
  return request({
    url: '/admin/wallet/self-income/records',
    method: 'get',
    params
  })
}

// 订单发货
export function shipOrder(data) {
  return request({
    url: '/order/ship',
    method: 'post',
    data
  })
}

// 取消订单
export function cancelOrder(data) {
  // data: { id, reason }
  const { id, reason } = data || {}
  return request({
    url: `/admin/order/${id}/cancel`,
    method: 'put',
    params: { reason: reason || '' }
  })
}

// 删除订单
export function deleteOrder(id) {
  return request({
    url: `/order/delete/${id}`,
    method: 'delete'
  })
}

// 查询物流信息（根据订单号）
export function queryLogistics(orderNo) {
  return request({
    url: '/logistics/query',
    method: 'get',
    params: { orderNo }
  })
}

// 查询物流信息（根据快递公司和单号）
export function queryLogisticsByNo(company, trackingNo) {
  return request({
    url: '/logistics/query-by-no',
    method: 'get',
    params: { company, trackingNo }
  })
}

// 获取微信运力公司列表
export function getDeliveryList() {
  return request({
    url: '/wx/logistics/delivery-list',
    method: 'get'
  })
}

// 查询物流详情（通过微信API）
export function queryLogisticsDetail(orderNo) {
  return request({
    url: '/wx/logistics/query',
    method: 'get',
    params: { orderNo }
  })
}

// 商品分类相关接口
export function getCategoryList(params) {
  return request({
    url: '/admin/category/list',
    method: 'get',
    params
  })
}

export function addCategory(data) {
  return request({
    url: '/admin/category/add',
    method: 'post',
    data
  })
}

export function updateCategory(data) {
  return request({
    url: '/admin/category/update',
    method: 'put',
    data
  })
}

export function deleteCategory(id) {
  return request({
    url: `/admin/category/${id}`,
    method: 'delete'
  })
}

export function getCategoryTree(userId) {
  return request({
    url: `/product/category/${userId}/tree`,
    method: 'get'
  })
}

// 财务管理相关接口
export function getFinanceList(params) {
  return request({
    url: '/finance/list',
    method: 'get',
    params
  })
}

// 数据统计相关接口
export function getDashboardData(params) {
  return request({
    url: '/admin/statistics/dashboard',
    method: 'get',
    params
  })
}

// 获取系统概览统计
export function getSystemOverview() {
  return request({
    url: '/admin/statistics/overview',
    method: 'get'
  })
}

// 获取完整统计数据
export function getFullStatistics() {
  return request({
    url: '/admin/statistics/full',
    method: 'get'
  })
}

// 获取实时数据
export function getRealTimeData() {
  return request({
    url: '/admin/statistics/realtime',
    method: 'get'
  })
}

// 获取热销商品列表（真实统计，按时间窗口成交额 TopN）
export function getHotProducts(params) {
  return request({
    url: '/admin/statistics/hot-products',
    method: 'get',
    params
  })
}

// 获取成交用户列表（真实统计，分页）
export function getDealUsers(params) {
  return request({
    url: '/admin/statistics/deal-users',
    method: 'get',
    params
  })
}

// 热销商品分页列表（需求13：时间范围 + 排序 + 分页，排序口径与 TopN 榜单完全一致）
export function getHotProductsPage(params) {
  return request({
    url: '/admin/statistics/hot-products/page',
    method: 'get',
    params
  })
}

// 单个商品的交易用户（需求13：热销商品行“查看交易用户”下钻；total 为去重买家数）
export function getHotProductDealUsers(params) {
  return request({
    url: '/admin/statistics/hot-products/deal-users',
    method: 'get',
    params
  })
}

// 消息管理相关接口
export function getMessageList(params) {
  return request({
    url: '/api/message/list',
    method: 'get',
    params
  })
}

// 聊天记录查询相关接口
export function getChatRecords(params) {
  return request({
    url: '/api/message/chat/records',
    method: 'get',
    params
  })
}

export function getChatUsers() {
  return request({
    url: '/api/message/chat/users',
    method: 'get'
  })
}

// 系统设置相关接口
// 会员套餐列表
// @update BlackJack 2026-01-12 修改接口路径为 /admin/package/list
export function getMembershipList(params) {
  return request({
    url: '/admin/package/list',
    method: 'get',
    params
  })
}

export function getDistributorSetting() {
  return request({
    url: '/setting/distributor',
    method: 'get'
  })
}

export function getPaymentProviders() {
  return request({
    url: '/setting/payment-provider/list',
    method: 'get'
  })
}

/**
 * 添加支付服务商
 * @author BlackJack
 * @date 2026-01-14
 */
export function addPaymentProvider(data) {
  return request({
    url: '/setting/payment-provider',
    method: 'post',
    data
  })
}

/**
 * 更新支付服务商
 * @author BlackJack
 * @date 2026-01-14
 */
export function updatePaymentProvider(id, data) {
  return request({
    url: `/setting/payment-provider/${id}`,
    method: 'put',
    data
  })
}

/**
 * 删除支付服务商
 * @author BlackJack
 * @date 2026-01-14
 */
export function deletePaymentProvider(id) {
  return request({
    url: `/setting/payment-provider/${id}`,
    method: 'delete'
  })
}

/**
 * 设置默认支付服务商
 * @author BlackJack
 * @date 2026-01-14
 */
export function setDefaultProvider(id) {
  return request({
    url: `/setting/payment-provider/${id}/default`,
    method: 'post'
  })
}

export function updatePaymentConfig(data) {
  return request({
    url: '/setting/payment-config/update',
    method: 'put',
    data
  })
}

export function getDomainConfig() {
  return request({
    url: '/setting/domain',
    method: 'get'
  })
}

export function getAgentSetting() {
  return request({
    url: '/setting/agent',
    method: 'get'
  })
}

export function getAdminList(params) {
  return request({
    url: '/administrator/list',
    method: 'get',
    params
  })
}

export function updatePassword(data) {
  return request({
    url: '/user/password/update',
    method: 'put',
    data
  })
}

// 添加管理员
export function addAdmin(data) {
  return request({
    url: '/api/users',
    method: 'post',
    data
  })
}

// 更新管理员
export function updateAdmin(data) {
  return request({
    url: '/admin/user/edit',
    method: 'put',
    data
  })
}

// 删除管理员
export function deleteAdmin_v(id) {
  return request({
    url: `/admin/user/delUser/${id}`,
    method: 'delete',
  })
}

// 删除管理员
export function deleteAdmin(id) {
  return request({
    url: `/setting/admin/delete/${id}`,
    method: 'delete'
  })
}

// ======================== 【整段未修 + 原因】角色管理 6 个接口 ========================
// getRoleList / addRole / updateRole / deleteRole / getRolePermissions / updateRolePermissions
// 后端没有“角色(role)”这一实体与路由：线上 spec 全表无任何 /setting/role*、/admin/role*、/api/roles* 路由
// （jar 路径字面量 setting/role=0、roles=0；后端源码中不存在 Role 实体/表）。
// 报告给出的等价物 /administrator/*、/administrator/permissions/* 是“管理员账号”体系，不是角色体系，逐条核对结论：
//   · getRoleList()            → GET /administrator/list 返回的是 admin_user 账号（Administrator: userName/password/realName...），
//                                页面角色表格读的是 name/code/adminCount，字段完全不同 → 不能映射
//   · addRole(roleForm)        → POST /administrator 需要一个账号实体（userName/password），roleForm 里没有 → 会创建出畸形管理员账号，禁止映射
//   · updateRole(roleForm)     → PUT /administrator 同理
//   · deleteRole(id)           → DELETE /administrator/{id} 会**删掉一个管理员账号**而不是角色（AdministratorController.java:110-120），危险，禁止映射
//   · getRolePermissions(roleId)      → GET /administrator/permissions/{adminId} 的 adminId 是管理员ID，不是角色ID → 语义不同
//   · updateRolePermissions({roleId, permissions:[数字ID]}) → PUT /administrator/permissions 的 AdminPermissionUpdateDTO
//                                是 { adminId, permissionCodes:[字符串编码] }（AdministratorController.java:188-194），
//                                字段名与取值类型都不一致，需要凭空造一套 数字ID↔权限编码 的映射表 → 不能映射
// 因此保留原样（runtime：调用点 views/setting/admin/index.vue:777,792,801,878 仍会 404，但改错会误删账号/误改权限，风险更大）。
// 注：getRoleList 的调用点已被注释（index.vue:559-563），实际仍活跃的是 deleteRole/updateRole/addRole/updateRolePermissions。
// ======================== 角色管理 6 个接口（未修，见上） ========================

// 获取角色列表
export function getRoleList() {
  return request({
    url: '/setting/role/list',
    method: 'get'
  })
}

// 返回所有角色
export function getAllRoles() {
  return request({
    url: "/api/roles/all"
  })
}

// 添加角色
export function addRole(data) {
  return request({
    url: '/setting/role/add',
    method: 'post',
    data
  })
}

// 更新角色
export function updateRole(data) {
  return request({
    url: '/setting/role/update',
    method: 'put',
    data
  })
}

// 删除角色
export function deleteRole(id) {
  return request({
    url: `/setting/role/delete/${id}`,
    method: 'delete'
  })
}

// 获取角色权限
export function getRolePermissions(roleId) {
  return request({
    url: `/setting/role/permissions/${roleId}`,
    method: 'get'
  })
}

// 更新角色权限
// 【未修 + 原因】见上方“角色管理 6 个接口”说明：/administrator/permissions 是“管理员账号权限”而非角色权限，
// 且字段类型不匹配（permissionCodes 字符串编码 vs 前端数字权限ID）。
export function updateRolePermissions(data) {
  return request({
    url: '/setting/role/permissions/update',
    method: 'put',
    data
  })
}

// 更新域名配置
export function updateDomainConfig(data) {
  return request({
    url: '/setting/domain/update',
    method: 'put',
    data
  })
}

// 添加域名
export function addDomain(data) {
  return request({
    url: '/setting/domain/add',
    method: 'post',
    data
  })
}

// 删除域名
export function deleteDomain(id) {
  return request({
    url: `/setting/domain/delete/${id}`,
    method: 'delete'
  })
}

// 更新代理商设置
export function updateAgentSetting(data) {
  return request({
    url: '/setting/agent/update',
    method: 'put',
    data
  })
}

// 更新分销商设置
export function updateDistributorSetting(data) {
  return request({
    url: '/setting/distributor/update',
    method: 'put',
    data
  })
}

// 更新会员套餐
// @update BlackJack 2026-01-12 修改接口路径为 /admin/package
export function updateMembership(data) {
  return request({
    url: '/admin/package',
    method: 'put',
    data
  })
}

// 添加会员套餐
// @update BlackJack 2026-01-12 修改接口路径为 /admin/package
export function addMembership(data) {
  return request({
    url: '/admin/package',
    method: 'post',
    data
  })
}

// 删除会员套餐
// @update BlackJack 2026-01-12 修改接口路径为 /admin/package/{id}
export function deleteMembership(id) {
  return request({
    url: `/admin/package/${id}`,
    method: 'delete'
  })
}

// 日志配置相关API

// 更新日志配置
// 【未修 + 原因】后端没有任何“日志配置(log-config)”端点：spec 全表与已部署 jar 路径字面量里都没有
// log-config(strings=0)，唯一相近的 system_config 是一张通用 K-V 表（SystemConfig: configKey/configValue），
// 但没有“日志配置”对应的键位约定，无法在保持签名（data 为配置对象）的前提下安全映射 → 保留原样。
// 另外该函数当前无任何调用点（views/setting/log-config/index.vue:468 仅 import，未调用），无运行时影响。
export function updateLogConfig(data) {
  return request({
    url: '/setting/log-config/update',
    method: 'put',
    data
  })
}

// 获取日志列表
// @update 契约修复：/setting/logs 后端不存在（jar 常量 setting/logs=0）。
// 等价端点是 GET /admin/logs/list，参数对象是 OperationLogQueryDTO
// （OperationLogQueryDTO.java: page/limit/logType/operationType/keyword/status/startTime/endTime/ipAddress/userType），
// 调用方 views/setting/log-config/index.vue:841-849 传的字段与之逐项一致，故仅改 URL，params 原样透传。
// ⚠️ 残留：后端返回 PageResult{items,total,...}，而该页面读 data.list，字段适配属 views 职责。
export function getLogs(params) {
  return request({
    url: '/admin/logs/list',
    method: 'get',
    params
  })
}

// 导出日志
// 【未修 + 原因】原路径 GET /setting/logs/export 后端不存在。候选等价端点 GET /admin/audit-log/export
// （AdminAuditLogController.java:117-127）当前是 TODO 桩：不生成任何文件，固定 return Result.success("export-file-url")，
// 且其查询对象 AuditLogQueryDTO 的字段（operatorType/operationResult/resourceType...）与前端传的
// {logType,startTime,endTime,operationType,keyword} 不同；前端又按 responseType:'blob' 直接当 xlsx 下载，
// 映射过去只会下载到一个 JSON 文本。属“无法对应”，保持原样，待后端实现真实导出后再改。
export function exportLogs(params) {
  return request({
    url: '/setting/logs/export',
    method: 'get',
    params,
    responseType: 'blob' // 指定响应类型为blob，用于文件下载
  })
}

// 清理日志
// @update 契约修复：/setting/logs/clear 后端不存在。等价端点是 POST /admin/logs/clear-by-type，
// 它用 @RequestParam String logType 读 query（AdminOperationLogController.java:113-116，spec 行 750），
// 而调用方传的是 body（views/setting/log-config/index.vue:965 clearLogs({ logType })），故在函数内部把 logType 移到 params。
export function clearLogs(data) {
  const payload = data || {}
  return request({
    url: '/admin/logs/clear-by-type',
    method: 'post',
    params: { logType: payload.logType }
  })
}

// 上传文件
// 【已修】原路径 GET /api/localStorage?page=&size= 后端不存在。改为本轮新增端点
// GET /admin/local-file/page（AdminLocalFileController.pageFiles），依据：
//   ① 既有 GET /local-file/list 只返回 List<String> 文件名数组、query 必填 directoryPath、无分页无元数据
//      （LocalFileUploadController.java:501-510，spec 行 408），承载不了页面表格的 id/type/name/size/updateTime；
//   ② 新端点返回 Result<PageResult<LocalFileItemDTO>>，分页字段是 items/total（PageResult.java:13,19），
//      每项含 id/name/path/url/type/size/updateTime（id = 规范化绝对路径的 SHA-256 前16位）。
// 调用方 views/file/index.vue:151-165 已在 views 侧改为读 res.data.data.items / res.data.data.total。
export function getLocalStorage(data) {
  const payload = data || {}
  const params = {
    page: payload.page,
    size: payload.size
  }
  if (payload.keyword) params.keyword = payload.keyword
  if (payload.directoryPath) params.directoryPath = payload.directoryPath
  return request({
    url: '/admin/local-file/page',
    method: 'get',
    params
  })
}

// 删除文件
// 【已修】原路径 DELETE /api/localStorage 后端不存在。复用既有 DELETE /local-file/delete?filePath=
// （LocalFileUploadController.java:414-415，spec 行 42），不新增重复端点；它一次只删一个文件，
// 故按传入路径逐个调用（页面支持多选删除）。
// 返回值刻意保留「最后一个 axios 响应」：调用方判断的是 res.status === 200（views/file/index.vue:223），
// 返回数组会让该判断恒为 false（列表不刷新），因此不做 Promise.all。
// ⚠ 入参必须用列表项的 path 字段（如 F:/AI/DP/javaitem/uploads/a.jpg）：
//    上传响应里的 filePath 经 LocalFileUploadServiceImpl#normalizeFilePath 加了前导斜杠（/F:/...），
//    而 Paths.get("/F:/...") 在 Windows 抛 InvalidPathException（Illegal char <:> at index 2，已实测），
//    传它到 /local-file/delete 必然失败。
export async function delLocalStorage(data) {
  const paths = Array.isArray(data) ? data : [data]
  let last = null
  for (const filePath of paths) {
    if (!filePath) continue
    last = await request({
      url: "/local-file/delete",
      method: "delete",
      params: { filePath }
    })
  }
  return last
}

// 导出文件
// 【未修 + 原因】后端不存在 GET /api/localStorage/download，且 local-file 家族没有任何导出端点；
// 最接近的 GET /admin/audit-log/export 是审计日志导出桩（固定返回字符串，不产文件），与"导出文件列表"语义无关。
// 保持原样，见修复报告"未对齐项"。
export function exportFile(data) {
  return request({
    url: "/api/localStorage/download",
    data,
    responseType: "arraybuffer"
  })
}

// 修改文件（重命名）
// 【未修 + 原因】后端不存在 PUT /api/localStorage；local-file 家族只有 copy/move，没有重命名端点。
// 技术上可用 POST /local-file/move?sourcePath=&targetPath=（LocalFileUploadController.java:536-552）
// 以"同目录改基名"实现改名，但该实现是 Files.move(..., REPLACE_EXISTING)：
// 目标名已存在时会静默覆盖同名文件（不可逆），且页面 editFileConfirm 没有失败分支。
// 语义等价的正解是新增专用重命名端点（含重名拒绝），属本轮未获授权的范围 → 保留原样，见修复报告待拍板项。
export function editFile(data) {
  return request({
    url: "/api/localStorage",
    method: "put",
    data
  })
}

// 【已修】原路径 GET /api/localStorage?blurry= 不存在 → 与 getLocalStorage 同一个新端点的关键字查询
export function searchFile(data) {
  const payload = data || {}
  const params = {
    page: payload.page,
    size: payload.size
  }
  if (payload.keyword) params.keyword = payload.keyword
  return request({
    url: '/admin/local-file/page',
    method: 'get',
    params
  })
}

//查询普通用户（商家管理）
export function getCommonUser(params) {
  return request({
    url: "/admin/merchant/list",
    method: "get",
    params
  })
}

// ======================== 商家管理：编辑 / 删除 / 换头像 ========================
// 【已修】原 PUT/DELETE /api/commUser 后端不存在（jar 字面量 commUser 仅出现在 CommAuthCompatController，
// 那是 /commAuth/* 路由）。本轮核对既有能力后确认后端**确实没有任何等价端点**：
// AdminMerchantController（128 行全文）只有 GET list/{merchantId}、PUT review、statistics、
// status-statistics、trend；PUT /admin/merchant/review 的 id 是**进件ID**、status 是进件状态枚举
// （AdminMerchantServiceImpl.java:147-178），与页面传的行 id + 中文状态「正常/禁用」语义不同，
// 不能映射（映射会误改进件审核状态）。
// 因此按“最小新端点”方案新增（AdminMerchantController.java 本轮新增三个方法）：
//   · PUT    /admin/merchant/{merchantId} → 编辑商家资料（权限校验同既有 admin 控制器写法：
//     adminPermissionUtil.checkAdminPermission("商家资料编辑", PermissionService.PERM_USER_MANAGE)，
//     对应 AdminMerchantController.java:44-51 的既有写法）
//   · DELETE /admin/merchant/{merchantId} → 逻辑删除（口径与 AdminUserServiceImpl#deleteUser:599-633 一致：
//     清空 openid/unionid/phone/email 后 removeById，由 User 实体 @TableLogic（User.java:93-95）置 deleted=1；
//     进件记录不物理删，标记 status=deleted 并在列表查询中排除）
//   · POST   /admin/merchant/avatar       → 见上方 uploadImage
// id 口径：页面 row.id 来自 GET /admin/merchant/list，即 merchant_onboard.id
// （AdminMerchantDTO.java:14-17「进件ID」），故新端点用该 id 作路径变量，内部再解析 sys_user。
// 两个调用点（views/user/merchant/index.vue:474 状态变更 / :513 编辑资料）都是
// updateCommonUser({id, ...})，故函数内从 body 取 id 拼路径、其余字段原样作为 body 透传，views 不改。
export function updateCommonUser(data) {
  const payload = data || {}
  const id = payload.id !== undefined && payload.id !== null ? payload.id : payload.merchantId
  return request({
    url: `/admin/merchant/${id}`,
    method: "put",
    data: payload
  })
}

// 删除商家（调用点是 deleteCommonUser([row.id])，views/user/merchant/index.vue:438 传数组）
// 为保持 views 调用不变，这里兼容数组/单值/对象三种入参形态，取第一个 id 拼路径。
export function deleteCommonUser(params) {
  let id = params
  if (Array.isArray(params)) {
    id = params[0]
  } else if (params && typeof params === 'object') {
    id = params.id !== undefined && params.id !== null ? params.id : params.merchantId
  }
  return request({
    url: `/admin/merchant/${id}`,
    method: "delete"
  })
}

// 查询部门
export function getDept(data) {
  return request({
    url: "/api/dept",
    data
  })
}

export function getDeptFromId(data) {
  return request({
    url: `/api/dept?pid=${data}`,
    data
  })
}

export function getJob(data) {
  return request({
    url: "/api/job",
    data
  })
}

// export function editUser(data) {
// 	return request({
// 		url: "/api/users",
// 		method: "put",
// 		data
// 	})
// }


export function getOrder(params) {
  return request({
    url: "/api/commUser",
    method: "get",
    params
  })
}

  //管理员接口
export function getAdministratorList(params) {
  return request({
    url: '/administrator/list',
    method: 'get',
    params
  })
}
// 管理员添加
  export function addAdministrator(data) {
    return request({
      url: '/administrator',
      method: 'post',
      data
    })
  }
// 管理员修改
  export function updateAdministrator(data) {
    return request({
      url: '/administrator',
      method: 'put',
      data
    })
}
// 删除管理员
export function deleteAdministrator(id) {
  return request({
    url: `/administrator/${id}`,
    method: 'delete'
  })
}
  // 重置管理员密码
export function resetAdministrator(data) {
  return request({
    url: `/administrator/reset`,
    method: 'put',
     data
  })
}
// 重置管理员密码
export function validatPassword(params) {
  return request({
    url: `/administrator/validate-password`,
    method: 'get',
    params
  })
}
// 需求4：重置登录密码 / 操作密码（短信验证码校验，复用现有短信服务）
// 1) 发送验证码到目标管理员绑定手机号
export function sendAdminPasswordResetCode(data) {
  return request({
    url: '/administrator/password/reset-code',
    method: 'post',
    data
  })
}
// 2) 校验验证码并重置（passwordType：LOGIN=登录密码 / OPERATION=操作密码）
export function resetAdminPasswordBySms(data) {
  return request({
    url: '/administrator/password/reset',
    method: 'post',
    data
  })
}

//管理员权限分配：可分配权限清单
export function getAdminPermissionCatalog() {
  return request({
    url: '/administrator/permissions/catalog',
    method: 'get'
  })
}
export function getCurrentAdminPermissions() {
  return request({
    url: '/administrator/permissions/current',
    method: 'get'
  })
}

// 在线管理员会话
export function getAdminOnlineSessions() {
  return request({ url: '/admin/online-sessions', method: 'get' })
}

// 在线心跳：管理端每 60 秒调一次，让"开着页面但不操作"仍算在线。
// silent：失败不弹 toast（心跳是后台行为，不能因为一次抖动每分钟报错一次）。
export function adminOnlineHeartbeat() {
  return request({ url: '/admin/online-sessions/heartbeat', method: 'get', silent: true })
}

export function kickAdminOnlineSession(sessionId) {
  return request({ url: `/admin/online-sessions/${sessionId}/kick`, method: 'post' })
}

// 把一个账号的全部在线会话一起踢下线（聚合视图的"全部踢下线"）
export function kickAllAdminOnlineSessions(adminId) {
  return request({ url: `/admin/online-sessions/${adminId}/kick-all`, method: 'post' })
}

// 把所有在线会话一起踢下线（保留你自己当前这次操作）
export function kickAllOnlineSessions() {
  return request({ url: '/admin/online-sessions/kick-all-online', method: 'post' })
}

// 管理员登录历史
export function getAdminLoginHistory(params) {
  return request({ url: '/admin/login-history', method: 'get', params })
}
// 管理员权限分配：查询某管理员的权限配置
export function getAdminPermissionInfo(adminId) {
  return request({
    url: `/administrator/permissions/${adminId}`,
    method: 'get'
  })
}
// 管理员权限分配：保存（覆盖）子管理员的权限集合
export function assignAdminPermissions(data) {
  return request({
    url: '/administrator/permissions',
    method: 'put',
    data
  })
}
// 管理员权限分配：清除子管理员权限配置（恢复默认全部权限）
export function resetAdminPermissions(adminId) {
  return request({
    url: `/administrator/permissions/${adminId}`,
    method: 'delete'
  })
}


//自动回复消息设置
export function getAdminReplyList(params) {
  return request({
    url: '/admin/reply/list',
    method: 'get',
    params
  })
}

export function addAdminReply(data) {
  return request({
    url: '/admin/reply/add',
    method: 'post',
    data
  })
}

export function updateAdminReply(data) {
  return request({
    url: '/admin/reply/update',
    method: 'put',
    data
  })
}

export function deleteAdminReply(id) {
  return request({
    url: `/admin/reply/delete/${id}`,
    method: 'delete'
  })
}

export function setttingTopAdminReply(id,isTop) {
  return request({
    url: '/admin/reply/set-top?id='+id+'&isTop='+isTop,
    method: 'post',
  })
}

// ======================== 微信开放平台配置相关接口 ========================

/**
 * 获取微信开放平台配置
 * 返回 config（appId/appSecret/callbackUrl/signKey/allowedRedirectHosts）、source、cacheRemainingSeconds
 */
export function getWxOpenConfig() {
  return request({
    url: '/admin/wx-open-config',
    method: 'get'
  })
}

/**
 * 更新微信开放平台配置
 * @param {object} data 配置数据
 * @param {string} data.appId 微信开放平台 AppID
 * @param {string} data.appSecret 微信开放平台 AppSecret
 * @param {string} data.callbackUrl 微信回调地址
 * @param {string} data.signKey 签名密钥
 * @param {string[]} data.allowedRedirectHosts 租户域名白名单
 */
export function updateWxOpenConfig(data) {
  return request({
    url: '/admin/wx-open-config',
    method: 'put',
    data
  })
}

/**
 * 重置微信开放平台配置为 YAML 默认值
 * 清除 Redis 中的配置，系统回退到 application.yml 中的值
 */
export function resetWxOpenConfig() {
  return request({
    url: '/admin/wx-open-config',
    method: 'delete'
  })
}

//系统设置
export function getMoveBatchQueueConfig(params) {
  return moveAdminRequest({
    url: '/api_move/move/admin/queue-config',
    method: 'get',
    params
  })
}
export function getMoveBatchTaskHistory(params) {
  return moveAdminRequest({
    url: '/api_move/move/admin/task-history',
    method: 'get',
    params
  })
}

export function updateMoveBatchQueueConfig(params) {
  const data = new URLSearchParams()
  Object.entries(params || {}).forEach(([k, v]) => {
    if (v !== undefined && v !== null && v !== '') data.append(k, v)
  })
  return moveAdminRequest({
    url: '/api_move/move/admin/queue-config',
    method: 'post',
    data,
    headers: { 'Content-Type': 'application/x-www-form-urlencoded' }
  })
}

export function getMoveFetchConfig() {
  return moveAdminRequest({
    url: '/api_move/move/admin/fetch-config',
    method: 'get'
  })
}

export function updateMoveFetchConfig(params) {
  const data = new URLSearchParams()
  Object.entries(params || {}).forEach(([k, v]) => {
    if (v !== undefined && v !== null && v !== '') data.append(k, v)
  })
  return moveAdminRequest({
    url: '/api_move/move/admin/fetch-config',
    method: 'post',
    data,
    headers: { 'Content-Type': 'application/x-www-form-urlencoded' }
  })
}

export function getAutoMoveScanConfig() {
  return moveAdminRequest({
    url: '/api_move/move/admin/auto-move-scan-config',
    method: 'get'
  })
}

export function updateAutoMoveScanConfig(data) {
  return moveAdminRequest({
    url: '/api_move/move/admin/auto-move-scan-config',
    method: 'post',
    data
  })
}

export function triggerAutoMoveScan() {
  return moveAdminRequest({
    url: '/api_move/move/admin/auto-move-scan-trigger',
    method: 'post'
  })
}

export function getAutoMoveStuckTasks(params) {
  return moveAdminRequest({
    url: '/api_move/move/admin/auto-move-stuck-tasks',
    method: 'get',
    params
  })
}

export function getSystemConfig(param) {
  return request({
    url: '/admin/system-config/by-group/'+param,
    method: 'get',
  })
}

export function addSystemConfig(data) {
  return request({
    url: '/admin/system-config/batch-update',
    method: 'post',
    data
  })
}

export function getMiniProgramLaunchConfig() {
  return request({
    url: '/admin/system-config/mini-program-launch',
    method: 'get'
  })
}

/** 订单清关实名 API 配置（仅免费服务商） */
export function getOrderIdentityApiConfig() {
  return request({
    url: '/admin/order-identity-api',
    method: 'get'
  })
}

export function updateOrderIdentityApiConfig(data) {
  return request({
    url: '/admin/order-identity-api',
    method: 'put',
    data
  })
}

export function updateMiniProgramLaunchConfig(data) {
  return request({
    url: '/admin/system-config/mini-program-launch',
    method: 'put',
    data
  })
}

// 根据配置键获取配置值
export function getSystemConfigByKey(configKey) {
  return request({
    url: '/admin/system-config/by-key',
    method: 'get',
    params: { configKey }
  })
}

export function getSmsAdminConfig() {
  return request({
    url: '/admin/sms-config',
    method: 'get'
  })
}

export function updateSmsAdminConfig(data) {
  return request({
    url: '/admin/sms-config',
    method: 'put',
    data
  })
}

// 添加单个系统配置
export function addSingleSystemConfig(data) {
  return request({
    url: '/admin/system-config',
    method: 'post',
    data
  })
}

// ======================== 营销配置相关接口 ========================

/**
 * 获取营销配置
 * @param {string} type 配置类型: CLIENT_DOWNLOAD, WECHAT_FOLLOW
 */
export function getMarketingConfig(type) {
  return request({
    url: `/marketing-config/${type}`,
    method: 'get'
  })
}

/**
 * 更新营销配置
 * @param {object} data 配置数据
 */
export function updateMarketingConfig(data) {
  return request({
    url: '/marketing-config/update',
    method: 'post',
    data
  })
}

/**
 * 获取营销配置历史记录
 * @param {string} type 配置类型
 * @param {object} params 分页参数
 */
export function getMarketingHistory(type, params = {}) {
  return request({
    url: `/marketing-config/history/${type}`,
    method: 'get',
    params
  })
}

/**
 * 回滚营销配置
 * @param {number} historyId 历史记录ID
 */
export function rollbackMarketingConfig(historyId) {
  return request({
    url: `/marketing-config/rollback/${historyId}`,
    method: 'post'
  })
}

// 更新单个系统配置
export function updateSystemConfig(data) {
  return request({
    url: '/admin/system-config',
    method: 'put',
    data
  })
}

//会员套餐
export function getAdminPackageList(params) {
  return request({
    url: '/admin/package/list',
    method: 'get',
    params
  })
}

export function addAdminPackage(data) {
  return request({
    url: '/admin/package',
    method: 'post',
    data
  })
}

export function updateAdminPackage(data) {
  return request({
    url: '/admin/package',
    method: 'put',
    data
  })
}
export function deleteAdminPackage(id) {
  return request({
    url: `/admin/package/${id}`,
    method: 'delete'
  })
}
//代理商套餐
export function getAdminPackageCardList(params) {
  return request({
    url: '/admin/package-card/data-list',
    method: 'get',
    params
  })
}
export function updateAdminPackageCard(data) {
  return request({
    url: '/admin/package-card/save-packages',
    method: 'post',
    data
  })
}

export function deletePackageCard(id) {
  return request({
    url: `/admin/package-card/${id}`,
    method: 'delete',
  })
}

//发布公告
export function getAdminArticleList(params) {
  return request({
    url: '/admin/article/list',
    method: 'get',
    params
  })
}

export function addAdminArticle(data) {
  return request({
    url: '/admin/article',
    method: 'post',
    data
  })
}

export function updateAdminArticle(data) {
  return request({
    url: '/admin/article',
    method: 'put',
    data
  })
}
export function deleteAdminArticle(id) {
  return request({
    url: `/admin/article/${id}`,
    method: 'delete'
  })
}
//域名管理

export function getAdminDomainList(params) {
  return request({
    url: '/admin/domain/list',
    method: 'get',
    params
  })
}

export function addAdminDomain(data) {
  return request({
    url: '/admin/domain',
    method: 'post',
    data
  })
}

export function updateAdminDomain(data) {
  return request({
    url: '/admin/domain',
    method: 'put',
    data
  })
}
export function deleteAdminDomain(id) {
  return request({
    url: `/admin/domain/${id}`,
    method: 'delete'
  })
}
//订单投诉

export function getAdminComplaintList(params) {
  return request({
    url: '/admin/complaint-order/list',
    method: 'get',
    params
  })
}

export function addAdminComplaint(data) {
  return request({
    url: '/admin/complaint-order',
    method: 'post',
    data
  })
}

export function updateAdminComplaint(data) {
  return request({
    url: '/admin/complaint-order',
    method: 'put',
    data
  })
}

// ======================== 用户人气基数管理相关接口 ========================

/**
 * 获取用户人气基数
 * @param {number|string} userId 用户ID
 */
export function getUserBaseVisitCount(userId) {
  return request({
    url: `/admin/user/${userId}/baseVisitCount`,
    method: 'get'
  })
}

/**
 * 设置用户人气基数
 * @param {number|string} userId 用户ID
 * @param {number} baseVisitCount 人气基数
 */
export function setUserBaseVisitCount(userId, baseVisitCount) {
  return request({
    url: `/admin/user/${userId}/baseVisitCount`,
    method: 'put',
    data: { baseVisitCount }
  })
}

/**
 * 调整用户人气基数
 * @param {number|string} userId 用户ID
 * @param {number} delta 增减值，支持正负数
 */
export function adjustUserBaseVisitCount(userId, delta) {
  return request({
    url: `/admin/user/${userId}/baseVisitCount/adjust`,
    method: 'put',
    data: { delta }
  })
}

/**
 * 获取人气调整历史记录（全局）
 * @param {object} params 查询参数
 * @param {number} params.page 页码
 * @param {number} params.size 每页数量
 * @param {string} params.keyword 搜索关键词
 */
export function getPopularityAdjustHistory(params) {
  return request({
    url: '/admin/user/baseVisitCount/adjust/history',
    method: 'get',
    params
  })
}

/**
 * 店铺人气汇总统计（全量，不受分页影响）
 * @param {object} params 查询参数
 * @param {string} params.keyword 店铺名/昵称/用户名/用户ID
 */
export function getShopPopularityStatistics(params) {
  return request({
    url: '/admin/user/shop-popularity/statistics',
    method: 'get',
    params
  })
}

/**
 * 用户统计信息（总用户数、活跃用户数等，全量，不受搜索条件影响）
 */
export function getUserStatistics() {
  return request({
    url: '/admin/user/statistics',
    method: 'get'
  })
}

export function deleteAdminComplaint(id) {
  return request({
    url: `/admin/complaint-order/${id}`,
    method: 'delete'
  })
}

// ======================== 平台介入管理相关接口 ========================

/**
 * 获取平台介入列表
 * @param {object} params 查询参数
 * @param {number} params.page 页码
 * @param {number} params.size 每页数量
 * @param {number} params.status 状态：0-待受理, 1-受理中, 2-判决中, 3-已判决
 * @author ysg
 * @date 2026-02-08
 */
// @update 契约修复：后端类映射是 /admin/intervention（AdminInterventionController.java:31），
// 不存在 /admin/order/intervention（双重前缀写错）。查询参数后端声明为
// interventionNo/refundNo/status/startDate/endDate/page/pageSize(query)，全部走 params（spec 行 156）。
export function getInterventionList(params) {
  return request({
    url: '/admin/intervention/list',
    method: 'get',
    params
  })
}

/**
 * 获取介入详情
 * @param {string} interventionNo 介入编号
 * @author ysg
 * @date 2026-02-08
 */
// @update 契约修复：路径段参数不变，仅前缀改为 /admin/intervention/{interventionNo}
// （AdminInterventionController.java:78 @GetMapping("/{interventionNo}")，spec 行 159）。
export function getInterventionDetail(interventionNo) {
  return request({
    url: `/admin/intervention/${interventionNo}`,
    method: 'get'
  })
}

/**
 * 管理员受理介入
 * @param {string} interventionNo 介入编号
 * @author ysg
 * @date 2026-02-08
 */
// @update 契约修复：后端是 POST /admin/intervention/accept，且 interventionNo 读的是
// @RequestBody Map（AdminInterventionController.java:105-114），不是路径段/query，故在函数内部组装请求体。
export function acceptIntervention(interventionNo) {
  return request({
    url: '/admin/intervention/accept',
    method: 'post',
    data: { interventionNo }
  })
}

/**
 * 管理员开始判决
 * @param {string} interventionNo 介入编号
 * @author ysg
 * @date 2026-02-08
 */
// @update 契约修复：后端是 POST /admin/intervention/start-judgment，interventionNo 走 @RequestBody Map
// （AdminInterventionController.java:134-143）。实际调用方 views/order/complaint/index.vue:991,1054。
export function startJudgment(interventionNo) {
  return request({
    url: '/admin/intervention/start-judgment',
    method: 'post',
    data: { interventionNo }
  })
}

/**
 * 管理员做出判决
 * @param {string} interventionNo 介入编号
 * @param {object} data 判决数据
 * @param {number} data.judgmentResult 判决结果：1-支持买家, 2-支持卖家, 3-各退一步
 * @param {string} data.judgmentDesc 判决说明
 * @param {number} data.compensationAmount 补偿金额（可选）
 * @author ysg
 * @date 2026-02-08
 */
// @update 契约修复：后端是 POST /admin/intervention/judge，@RequestBody Map<String,Object>，
// 且 interventionNo 也是从请求体读（AdminInterventionController.java:163-180），因此把第一个入参合并进 body。
// 实际调用方 views/order/complaint/index.vue:994,1057（data 只传 judgmentResult/judgmentDesc/compensationAmount）。
export function judgeIntervention(interventionNo, data) {
  return request({
    url: '/admin/intervention/judge',
    method: 'post',
    data: { ...(data || {}), interventionNo }
  })
}

/**
 * 获取介入统计数据
 * @author ysg
 * @date 2026-02-08
 */
// @update 契约修复：后端是 GET /admin/intervention/statistics（AdminInterventionController.java:216，spec 行 158）。
export function getInterventionStatistics() {
  return request({
    url: '/admin/intervention/statistics',
    method: 'get'
  })
}

/**
 * 添加介入备注
 * @param {string} interventionNo 介入编号
 * @param {object} data 备注数据
 * @param {string} data.remark 备注内容
 * @author ysg
 * @date 2026-02-08
 */
// @update 契约修复：后端没有 /admin/intervention/remark —— 该 @PostMapping("/remark") 在源码里已整体注释
// （AdminInterventionController.java:255-292，被 /reply 取代）。现存等价能力是 POST /admin/intervention/reply，
// 它用 @RequestParam 读 interventionNo/replyType/content（AdminInterventionController.java:364-370），
// 故 URL 改为 /reply，并把这三个字段放进 params（备注内容映射为 content）。
// ⚠️ 语义差异：/reply 产生的是双方可见的“回复记录”，不是仅内部可见的备注；如确需“内部备注”能力，后端需新增端点。
// 该函数当前无任何调用方（死导出），改动无运行时副作用。
export function addInterventionRemark(interventionNo, data) {
  const payload = data || {}
  return request({
    url: '/admin/intervention/reply',
    method: 'post',
    params: {
      interventionNo,
      replyType: payload.replyType === undefined || payload.replyType === null ? 1 : payload.replyType,
      content: payload.remark !== undefined && payload.remark !== null ? payload.remark : payload.content
    }
  })
}

// ======================== 消息管理相关接口 ========================

// ---------- 聊天管理 ----------
// 获取当前用户的聊天会话列表（用于管理端自己的会话）
export function getAdminChatSessionList(params) {
  return request({
    url: '/chat/session/list',
    method: 'get',
    params
  })
}

// 获取所有用户的聊天会话列表（管理端专用 - 推荐使用）
export function getAllChatSessions(params) {
  return request({
    url: '/admin/chat/sessions/all',
    method: 'get',
    params
  })
}

// 获取聊天历史消息
export function getAdminChatMessageList(params) {
  return request({
    url: '/chat/message/list',
    method: 'get',
    params
  })
}

// 发送消息（HTTP方式）
export function sendChatMessage(data) {
  return request({
    url: '/chat/send',
    method: 'post',
    data
  })
}

// 标记消息已读
export function markChatMessageRead(data) {
  return request({
    url: '/chat/message/read',
    method: 'post',
    data
  })
}

// 批量标记消息已读
export function batchMarkChatMessageRead(data) {
  return request({
    url: '/chat/message/batch-read',
    method: 'post',
    data
  })
}

// 获取会话未读数
export function getChatSessionUnreadCount(sessionId) {
  return request({
    url: `/chat/session/${sessionId}/unread`,
    method: 'get'
  })
}

// 获取总未读数
export function getChatTotalUnreadCount() {
  return request({
    url: '/chat/unread/count',
    method: 'get'
  })
}

// 获取或创建会话
export function getOrCreateChatSession(toUserId) {
  return request({
    url: '/chat/session/get-or-create',
    method: 'get',
    params: { toUserId }
  })
}

// ---------- 系统消息/通知 ----------
// 获取用户消息列表
export function getUserMessageList(params) {
  return request({
    url: '/user/messages',
    method: 'get',
    params
  })
}

// 获取未读消息数量
export function getMessageUnreadCount() {
  return request({
    url: '/user/messages/unread/count',
    method: 'get'
  })
}

// 标记消息为已读
export function markMessageAsRead(messageId) {
  return request({
    url: `/user/messages/${messageId}/read`,
    method: 'post'
  })
}

// 标记所有消息为已读
export function markAllMessagesAsRead() {
  return request({
    url: '/user/messages/read/all',
    method: 'post'
  })
}

// 删除消息
export function deleteMessage(messageId) {
  return request({
    url: `/user/messages/${messageId}`,
    method: 'delete'
  })
}

// ---------- 信箱系统 ----------
// 获取信箱消息列表
export function getInboxMessageList(params) {
  return request({
    url: '/inbox/list',
    method: 'get',
    params
  })
}

// 获取信箱统计
export function getInboxStats() {
  return request({
    url: '/inbox/stats',
    method: 'get'
  })
}

// 获取信箱未读数
export function getInboxUnreadCount() {
  return request({
    url: '/inbox/unread/count',
    method: 'get'
  })
}

// 按类型获取未读数
export function getInboxUnreadCountByType(type) {
  return request({
    url: `/inbox/unread/${type}`,
    method: 'get'
  })
}

// 标记信箱消息已读
export function markInboxMessageRead(ids) {
  return request({
    url: '/inbox/mark-read',
    method: 'post',
    data: ids
  })
}

// 删除信箱消息
export function deleteInboxMessage(ids) {
  return request({
    url: '/inbox/delete',
    method: 'post',
    data: ids
  })
}

// 创建系统通知（管理员）
export function createSystemNotification(data) {
  return request({
    url: '/inbox/system-notification',
    method: 'post',
    params: data
  })
}

// 创建官方公告（管理员）
export function createAnnouncement(data) {
  return request({
    url: '/inbox/announcement',
    method: 'post',
    params: data
  })
}

// ---------- 管理端专用接口 ----------
// 获取所有用户的会话列表（管理端）
export function getAdminAllChatSessions(params) {
  return request({
    url: '/admin/chat/sessions/all',
    method: 'get',
    params
  })
}

// 搜索聊天消息（管理端）
export function searchAdminChatMessages(params) {
  return request({
    url: '/admin/chat/messages/search',
    method: 'get',
    params
  })
}

// 获取聊天统计信息（管理端）
export function getAdminChatStatistics() {
  return request({
    url: '/admin/chat/statistics',
    method: 'get'
  })
}

// 获取会话详细信息（管理端）
export function getAdminSessionDetail(sessionId) {
  return request({
    url: `/admin/chat/session/${sessionId}/detail`,
    method: 'get'
  })
}

// 删除聊天消息（管理端）
export function deleteAdminChatMessage(messageId) {
  return request({
    url: `/admin/chat/message/${messageId}`,
    method: 'delete'
  })
}


// ======================== 会员权益管理相关接口 ========================

/**
 * 获取权益列表
 * @author BlackJack
 * @date 2026-01-12
 */
export function getBenefitList() {
  return request({
    url: '/admin/benefits',
    method: 'get'
  })
}

/**
 * 获取启用状态的权益列表
 * @author BlackJack
 * @date 2026-01-12
 */
export function getEnabledBenefitList() {
  return request({
    url: '/admin/benefits/enabled',
    method: 'get'
  })
}

/**
 * 获取权益详情
 * @param {number} id 权益ID
 * @author BlackJack
 * @date 2026-01-12
 */
export function getBenefitDetail(id) {
  return request({
    url: `/admin/benefits/${id}`,
    method: 'get'
  })
}

/**
 * 创建权益
 * @param {object} data 权益信息
 * @author BlackJack
 * @date 2026-01-12
 */
export function createBenefit(data) {
  return request({
    url: '/admin/benefits',
    method: 'post',
    data
  })
}

/**
 * 更新权益
 * @param {number} id 权益ID
 * @param {object} data 权益信息
 * @author BlackJack
 * @date 2026-01-12
 */
export function updateBenefit(id, data) {
  return request({
    url: `/admin/benefits/${id}`,
    method: 'put',
    data
  })
}

/**
 * 删除权益
 * @param {number} id 权益ID
 * @author BlackJack
 * @date 2026-01-12
 */
export function deleteBenefit(id) {
  return request({
    url: `/admin/benefits/${id}`,
    method: 'delete'
  })
}

/**
 * 检查权益是否被套餐关联
 * @param {number} id 权益ID
 * @author BlackJack
 * @date 2026-01-12
 */
export function checkBenefitLinked(id) {
  return request({
    url: `/admin/benefits/${id}/linked`,
    method: 'get'
  })
}

// ======================== 套餐权益关联相关接口 ========================

/**
 * 获取套餐详情（包含权益）
 * @param {number} id 套餐ID
 * @author BlackJack
 * @date 2026-01-12
 */
export function getPackageWithBenefits(id) {
  return request({
    url: `/admin/package/detail/${id}`,
    method: 'get'
  })
}

/**
 * 获取套餐的权益列表
 * @param {number} id 套餐ID
 * @author BlackJack
 * @date 2026-01-12
 */
export function getPackageBenefits(id) {
  return request({
    url: `/admin/package/${id}/benefits`,
    method: 'get'
  })
}

/**
 * 创建套餐（支持权益配置）
 * @param {object} data 套餐信息（包含benefits数组）
 * @author BlackJack
 * @date 2026-01-12
 */
export function createPackageWithBenefits(data) {
  return request({
    url: '/admin/package',
    method: 'post',
    data
  })
}

/**
 * 更新套餐（支持权益配置）
 * @param {object} data 套餐信息（包含benefits数组）
 * @author BlackJack
 * @date 2026-01-12
 */
export function updatePackageWithBenefits(data) {
  return request({
    url: '/admin/package',
    method: 'put',
    data
  })
}


/**
 * 更新套餐状态
 * @param {number} id 套餐ID
 * @param {number} status 状态：0-禁用，1-启用
 * @author BlackJack
 * @date 2026-01-12
 */
export function updateMembershipStatus(id, status) {
  return request({
    url: `/admin/package/${id}/status`,
    method: 'put',
    params: { status }
  })
}

// ======================== 卡密管理相关接口 ========================

/**
 * 获取卡密列表（分页）
 * @param {object} params 查询参数
 * @param {number} params.page 页码
 * @param {number} params.pageSize 每页数量
 * @param {number} params.packageId 套餐ID
 * @param {number} params.agentId 代理商ID
 * @param {number} params.isActivated 激活状态：0-未激活，1-已激活
 * @param {string} params.startTime 创建时间开始
 * @param {string} params.endTime 创建时间结束
 * @param {string} params.cardAccount 卡号（模糊搜索）
 * @author BlackJack
 * @date 2026-01-12
 */
export function getCardSecretList(params) {
  return request({
    url: '/admin/cards',
    method: 'get',
    params
  })
}

/**
 * 获取卡密详情
 * @param {number} id 卡密ID
 * @author BlackJack
 * @date 2026-01-12
 */
export function getCardSecretDetail(id) {
  return request({
    url: `/admin/cards/${id}`,
    method: 'get'
  })
}

/**
 * 导出卡密Excel
 * @param {object} params 查询参数
 * @param {number} params.packageId 套餐ID
 * @param {number} params.agentId 代理商ID
 * @param {number} params.isActivated 激活状态
 * @param {string} params.startTime 创建时间开始
 * @param {string} params.endTime 创建时间结束
 * @author BlackJack
 * @date 2026-01-12
 */
export function exportCardSecrets(params) {
  return request({
    url: '/admin/cards/export',
    method: 'get',
    params,
    responseType: 'blob'
  })
}

/**
 * 生成代理商卡密
 * @param {object} data 参数
 * @param {number} data.agentPackageId 代理商套餐ID
 * @param {number} data.quantity 生成数量
 * @author BlackJack
 * @date 2026-02-15
 */
export function generateAgentCards(data) {
  return request({
    url: '/admin/agent/cards/generate',
    method: 'post',
    params: data
  })
}


// ======================== 代理商套餐管理相关接口 ========================

/**
 * 获取代理商套餐列表（分页）
 * @param {object} params 查询参数
 * @param {number} params.page 页码
 * @param {number} params.pageSize 每页数量
 * @param {number} params.status 状态：0-禁用，1-启用
 * @param {string} params.keyword 关键词（搜索套餐名称）
 * @author BlackJack
 * @date 2026-01-12
 */
export function getAgentPackageList(params) {
  return request({
    url: '/admin/agent/packages',
    method: 'get',
    params
  })
}

/**
 * 获取启用状态的代理商套餐列表
 * @author BlackJack
 * @date 2026-01-12
 */
export function getEnabledAgentPackageList() {
  return request({
    url: '/admin/agent/packages/enabled',
    method: 'get'
  })
}

/**
 * 获取代理商套餐详情
 * @param {number} id 套餐ID
 * @author BlackJack
 * @date 2026-01-12
 */
export function getAgentPackageDetail(id) {
  return request({
    url: `/admin/agent/packages/${id}`,
    method: 'get'
  })
}

/**
 * 创建代理商套餐
 * @param {object} data 套餐信息
 * @param {string} data.packageName 套餐名称
 * @param {number} data.packagePrice 套餐价格
 * @param {number} data.discountRate 批发折扣率（如0.85表示8.5折）
 * @param {string} data.description 套餐描述
 * @param {number} data.sortOrder 排序
 * @param {number} data.status 状态：0-禁用，1-启用
 * @param {array} data.cardConfigs 卡密配置列表
 * @author BlackJack
 * @date 2026-01-12
 */
export function createAgentPackage(data) {
  return request({
    url: '/admin/agent/packages',
    method: 'post',
    data
  })
}

/**
 * 更新代理商套餐
 * @param {number} id 套餐ID
 * @param {object} data 套餐信息
 * @author BlackJack
 * @date 2026-01-12
 */
export function updateAgentPackage(id, data) {
  return request({
    url: `/admin/agent/packages/${id}`,
    method: 'put',
    data
  })
}

/**
 * 删除代理商套餐
 * @param {number} id 套餐ID
 * @author BlackJack
 * @date 2026-01-12
 */
export function deleteAgentPackage(id) {
  return request({
    url: `/admin/agent/packages/${id}`,
    method: 'delete'
  })
}

/**
 * 切换代理商套餐状态
 * @param {number} id 套餐ID
 * @param {number} status 新状态：0-禁用，1-启用
 * @author BlackJack
 * @date 2026-01-12
 */
export function toggleAgentPackageStatus(id, status) {
  return request({
    url: `/admin/agent/packages/${id}/status`,
    method: 'put',
    params: { status }
  })
}

/**
 * 获取代理商功能状态
 * @author BlackJack
 * @date 2026-01-12
 */
export function getAgentStatus() {
  return request({
    url: '/admin/agent/status',
    method: 'get'
  })
}

/**
 * 切换代理商功能开关
 * @param {boolean} enabled 是否启用
 * @author BlackJack
 * @date 2026-01-12
 */
export function toggleAgentEnabled(enabled) {
  return request({
    url: '/admin/agent/status',
    method: 'put',
    params: { enabled }
  })
}


// ======================== 返佣配置管理相关接口 ========================

/**
 * 获取返佣配置
 * 获取返佣功能开关状态和各套餐的返佣比例配置
 * @author BlackJack
 * @date 2026-01-12
 */
export function getCommissionConfig() {
  return request({
    url: '/admin/commission/config',
    method: 'get'
  })
}

/**
 * 切换返佣功能开关
 * @param {boolean} enabled 是否启用
 * @author BlackJack
 * @date 2026-01-12
 */
export function toggleCommissionEnabled(enabled) {
  return request({
    url: '/admin/commission/status',
    method: 'put',
    params: { enabled }
  })
}

/**
 * 更新返佣配置
 * 批量更新各套餐的返佣比例配置
 * @param {array} configs 返佣配置列表
 * @param {number} configs[].packageId 套餐ID
 * @param {number} configs[].commissionRate 返佣比例（百分比，如10表示10%）
 * @param {number} configs[].status 状态：0-禁用，1-启用
 * @author BlackJack
 * @date 2026-01-12
 */
export function updateCommissionConfig(configs) {
  return request({
    url: '/admin/commission/config',
    method: 'put',
    data: configs
  })
}

/**
 * 获取代理商返佣配置
 */
export function getAgentCommissionConfig() {
  return request({
    url: '/admin/commission/config/agent',
    method: 'get'
  })
}

/**
 * 更新代理商返佣配置
 */
export function updateAgentCommissionConfig(configs) {
  return request({
    url: '/admin/commission/config/agent',
    method: 'put',
    data: configs
  })
}


// ======================== 提现审核管理相关接口 ========================

export function getWithdrawInstructionsConfig() {
  return request({ url: '/admin/withdraw-instructions/config', method: 'get' })
}

export function updateWithdrawInstructionsConfig(data) {
  return request({ url: '/admin/withdraw-instructions/config', method: 'put', data })
}

/**
 * 获取提现审核配置
 * 获取提现审核开关状态和审核阈值
 * @returns {Promise} 返回提现审核配置 { reviewEnabled, reviewThreshold }
 * @author BlackJack
 * @date 2026-01-12
 */
export function getWithdrawalConfig() {
  return request({
    url: '/admin/withdrawal/config',
    method: 'get'
  })
}

/**
 * 更新提现审核配置
 * @param {object} data 提现审核配置
 * @param {boolean} data.reviewEnabled 是否启用审核
 * @param {number} data.reviewThreshold 审核阈值金额
 * @returns {Promise} 操作结果
 * @author BlackJack
 * @date 2026-01-12
 */
export function updateWithdrawalConfig(data) {
  return request({
    url: '/admin/withdrawal/config',
    method: 'put',
    data
  })
}

/**
 * 获取提现列表（分页）
 * @param {object} params 查询参数
 * @param {number} params.page 页码
 * @param {number} params.pageSize 每页数量
 * @param {number} params.status 状态筛选：1-申请中，2-审核通过，3-审核拒绝，4-打款中，5-已完成，6-已取消
 * @param {number} params.userId 用户ID筛选
 * @param {string} params.startTime 开始时间（格式：yyyy-MM-dd HH:mm:ss）
 * @param {string} params.endTime 结束时间（格式：yyyy-MM-dd HH:mm:ss）
 * @returns {Promise} 提现列表分页数据
 * @author BlackJack
 * @date 2026-01-12
 */
export function getWithdrawalList(params) {
  return request({
    url: '/admin/withdrawal/list',
    method: 'get',
    params
  })
}

/**
 * 获取提现详情
 * @param {number} id 提现记录ID
 * @returns {Promise} 提现详情
 * @author BlackJack
 * @date 2026-01-12
 */
export function getWithdrawalDetail(id) {
  return request({
    url: `/admin/withdrawal/${id}`,
    method: 'get'
  })
}

/**
 * 审核通过提现申请
 * 审核通过后系统将调用微信商家转账API完成打款
 * @param {number} id 提现记录ID
 * @param {object} data 审核请求
 * @param {string} data.remark 审核备注（可选）
 * @returns {Promise} 操作结果
 * @author BlackJack
 * @date 2026-01-12
 */
export function approveWithdrawal(id, data = {}) {
  return request({
    url: `/admin/withdrawal/${id}/approve`,
    method: 'post',
    data
  })
}

/**
 * 审核拒绝提现申请
 * 审核拒绝后提现金额将退回用户可提现余额
 * @param {number} id 提现记录ID
 * @param {object} data 拒绝请求
 * @param {string} data.reason 拒绝原因（必填）
 * @returns {Promise} 操作结果
 * @author BlackJack
 * @date 2026-01-12
 */
export function rejectWithdrawal(id, data) {
  return request({
    url: `/admin/withdrawal/${id}/reject`,
    method: 'post',
    data
  })
}

/**
 * 自营收入汇总
 * GET /admin/withdrawal/summary?startDate=&endDate=
 * → data: { totalAmount, orderCount, merchantCount }
 *
 * @param {object} params 可选：{ startDate, endDate }
 */
export function getWithdrawalSummary(params) {
  return request({
    url: '/admin/withdrawal/summary',
    method: 'get',
    params
  })
}

// ======================== 佣金提现管理 ========================

/**
 * 获取佣金提现配置
 */
export function getCommissionWithdrawConfig() {
  return request({
    url: '/admin/commission/withdraw/config',
    method: 'get'
  })
}

/**
 * 更新佣金提现配置
 */
export function updateCommissionWithdrawConfig(data) {
  return request({
    url: '/admin/commission/withdraw/config',
    method: 'put',
    data
  })
}

/**
 * 获取佣金提现列表
 */
export function getCommissionWithdrawList(params) {
  return request({
    url: '/admin/commission/withdraw/list',
    method: 'get',
    params
  })
}

/**
 * 佣金提现审核（通过/拒绝）
 */
export function auditCommissionWithdraw(withdrawId, data) {
  return request({
    url: `/admin/commission/withdraw/${withdrawId}/audit`,
    method: 'post',
    data
  })
}

/**
 * 佣金记录汇总
 * GET /admin/commission/record/summary
 * → data: { totalAvailableBalance, totalPendingAmount }
 */
export function getCommissionSummary() {
  return request({
    url: '/admin/commission/record/summary',
    method: 'get'
  })
}

/**
 * 佣金记录分页列表
 * GET /admin/commission/record/list?userId=&userNickname=&status=&settleType=&startTime=&endTime=&page=&pageSize=
 */
export function getCommissionRecordList(params) {
  return request({
    url: '/admin/commission/record/list',
    method: 'get',
    params
  })
}

/**
 * 管理端-解绑用户微信
 */
export function unbindUserWechat(userId) {
  return request({
    url: `/admin/user/${userId}/unbindWechat`,
    method: 'post'
  })
}

/**
 * 管理端-获取用户微信绑定信息
 */
export function getUserWechatInfo(userId) {
  return request({
    url: `/admin/user/${userId}/wechatInfo`,
    method: 'get'
  })
}


// ======================== 会员系统配置管理相关接口 ========================

/**
 * 获取会员系统配置
 * 获取会员系统全局配置，包含代理商、返佣、提现审核等开关和阈值
 * @returns {Promise} 会员系统配置 { agentEnabled, commissionEnabled, withdrawalReviewEnabled, withdrawalReviewThreshold }
 * @author BlackJack
 * @date 2026-01-12
 */
export function getMembershipSystemConfig() {
  return request({
    url: '/admin/config/membership',
    method: 'get'
  })
}

/**
 * 更新会员系统配置
 * 支持部分更新，只传需要更新的字段即可
 * @param {object} data 会员系统配置
 * @param {boolean} data.agentEnabled 代理商功能开关
 * @param {boolean} data.commissionEnabled 推荐返佣功能开关
 * @param {boolean} data.withdrawalReviewEnabled 提现审核开关
 * @param {number} data.withdrawalReviewThreshold 提现审核金额阈值（元）
 * @returns {Promise} 操作结果
 * @author BlackJack
 * @date 2026-01-12
 */
export function updateMembershipSystemConfig(data) {
  return request({
    url: '/admin/config/membership',
    method: 'put',
    data
  })
}


// ======================== 套餐等级管理相关接口 ========================

/**
 * 更新套餐等级
 * @param {number} id 套餐ID
 * @param {number} level 等级值（正整数，数字越大等级越高）
 * @returns {Promise} 操作结果
 * @author BlackJack
 * @date 2026-01-15
 */
export function updatePackageLevel(id, level) {
  return request({
    url: `/admin/package/${id}/level`,
    method: 'patch',
    data: { level }
  })
}


// ======================== 用户推荐关系管理相关接口 ========================

/**
 * 获取用户推荐关系详情
 * 包含用户信息、推荐人信息、直推下级数量、佣金统计等
 * @param {number} userId 用户ID
 * @returns {Promise} 用户推荐关系详情
 * @author Claude
 * @date 2026-02-12
 */
export function getUserReferralDetail(userId) {
  return request({
    url: `/admin/commission/user/${userId}/referral`,
    method: 'get'
  })
}

/**
 * 调整用户推荐人
 * 修改用户的推荐人关系，newReferrerId为null时表示取消推荐关系
 * @param {object} data 调整请求
 * @param {number} data.userId 用户ID
 * @param {number} data.newReferrerId 新推荐人ID（null表示取消推荐关系）
 * @returns {Promise} 操作结果
 * @author Claude
 * @date 2026-02-12
 */
export function adjustUserReferrer(data) {
  return request({
    url: '/admin/commission/user/referrer',
    method: 'post',
    data
  })
}

// ======================== 管理端-会员云空间/代理商用户管理（BUG-35/36/37） ========================

/**
 * 用户会员分页列表（BUG-35）
 * @param {object} params { keyword, onlyVip, page, pageSize }
 */
export function getMemberUserList(params) {
  return request({
    url: '/admin/membership-user/list',
    method: 'get',
    params
  })
}

/**
 * 用户会员信息（BUG-35）
 */
export function getMemberUser(userId) {
  return request({
    url: `/admin/membership-user/${userId}`,
    method: 'get'
  })
}

/**
 * 修改用户会员套餐（BUG-35）packageId=0 表示取消会员
 */
export function updateMemberUserPackage(userId, data) {
  return request({
    url: `/admin/membership-user/${userId}/package`,
    method: 'put',
    data
  })
}

/**
 * 代理商用户分页列表（BUG-36）
 * @param {object} params { keyword, level, status, page, pageSize }
 */
export function getAgentUserList(params) {
  return request({
    url: '/admin/agent-user/list',
    method: 'get',
    params
  })
}

/**
 * 代理商用户详情（BUG-36）
 */
export function getAgentUser(userId) {
  return request({
    url: `/admin/agent-user/${userId}`,
    method: 'get'
  })
}

/**
 * 修改代理商套餐（BUG-36）
 */
export function updateAgentUserPackage(userId, data) {
  return request({
    url: `/admin/agent-user/${userId}/package`,
    method: 'put',
    data
  })
}

/**
 * 代理商赠送/划转卡密记录（BUG-36）
 */
export function getAgentUserTransfers(userId, params) {
  return request({
    url: `/admin/agent-user/${userId}/transfers`,
    method: 'get',
    params
  })
}

/**
 * 推荐关系分页列表（BUG-37 关系列表独立页）
 * @param {object} params { keyword, page, pageSize }
 */
export function getReferralRelationList(params) {
  return request({
    url: '/admin/commission/referral/list',
    method: 'get',
    params
  })
}


/**
 * 更新用户状态
 * @param {object} data 状态更新请求
 * @param {number} data.userId 用户ID
 * @param {number} data.status 新状态：0-禁用，1-启用
 * @param {string} data.reason 原因说明
 * @returns {Promise} 操作结果
 */
export function updateUserStatus(data) {
  return request({
    url: '/admin/user/status',
    method: 'put',
    data
  })
}

// ======================== 搜图服务配置 ========================

export function getImageSearchServiceList() {
  return request({
    url: '/admin/image-search-services',
    method: 'get'
  })
}

export function createImageSearchService(data) {
  return request({
    url: '/admin/image-search-services',
    method: 'post',
    data
  })
}

export function updateImageSearchService(id, data) {
  return request({
    url: `/admin/image-search-services/${id}`,
    method: 'put',
    data
  })
}

export function deleteImageSearchService(id) {
  return request({
    url: `/admin/image-search-services/${id}`,
    method: 'delete'
  })
}

export function testImageSearchService(id) {
  return request({
    url: `/admin/image-search-services/${id}/test`,
    method: 'post'
  })
}

export function getImageSearchServiceStatus(id) {
  return request({
    url: `/admin/image-search-services/${id}/status`,
    method: 'get'
  })
}

export function refreshImageSearchSyncStats(params) {
  return request({
    url: '/admin/image-search-services/sync/refresh',
    method: 'post',
    params
  })
}

export function getImageSearchSyncOverview(params) {
  return request({
    url: '/admin/image-search-services/sync/overview',
    method: 'get',
    params
  })
}

export function getImageSearchSyncUsers(params) {
  return request({
    url: '/admin/image-search-services/sync/users',
    method: 'get',
    params
  })
}

export function getImageSearchSyncImages(params) {
  return request({
    url: '/admin/image-search-services/sync/images',
    method: 'get',
    params
  })
}

export function getImageSearchWorkerStats(params) {
  return request({
    url: '/admin/image-search-services/sync/workers',
    method: 'get',
    params
  })
}

export function getImageSearchWorkerHistory(params) {
  return request({
    url: '/admin/image-search-services/sync/workers/history',
    method: 'get',
    params
  })
}

// ======================== 同步加速套餐（需求10.1） ========================
export function getSyncBoostPackages() {
  return request({ url: '/admin/sync-boost/packages', method: 'get' })
}

export function createSyncBoostPackage(data) {
  return request({ url: '/admin/sync-boost/packages', method: 'post', data })
}

export function updateSyncBoostPackage(id, data) {
  return request({ url: `/admin/sync-boost/packages/${id}`, method: 'put', data })
}

export function deleteSyncBoostPackage(id) {
  return request({ url: `/admin/sync-boost/packages/${id}`, method: 'delete' })
}

export function grantSyncBoost(params) {
  return request({ url: '/admin/sync-boost/grants', method: 'post', params })
}

export function revokeSyncBoost(userId) {
  return request({ url: `/admin/sync-boost/grants/${userId}`, method: 'delete' })
}

export function getSyncBoostGrants(params) {
  return request({ url: '/admin/sync-boost/grants', method: 'get', params })
}

/**
 * 搜图·商品维度同步统计（列表，本地 MySQL 聚合）
 * 参数: page, size(<=100), keyword(商品名模糊/纯数字按ID), productId,
 * status(0草稿/1发布/2下架), syncState(no_image/pending/partial/failed/synced),
 * dateType(total/today/yesterday/recent7/recent30/custom), startDate/endDate(yyyy-MM-dd，含当天)
 */
export function getImageSearchSyncProducts(params) {
  return request({
    url: '/admin/image-search-services/sync/products',
    method: 'get',
    params
  })
}

/**
 * 搜图·单商品同步明细
 * 返回：商品基础信息 + images[](indexId/docId/role/roleLabel/sortNum/embeddingId/
 * embeddingStatus/syncStatus/qdrantPointId/syncTime/lastAttemptTime/errorType/
 * errorMessage/factDocDeleted/accessUrl ...) + productImageList[] +
 * recentFailures[] + vectorSyncJobs[] + candidateNote
 */
export function getImageSearchSyncProductDetail(productId) {
  return request({
    url: `/admin/image-search-services/sync/products/${productId}`,
    method: 'get'
  })
}

// ======================== 搜图同步/统计动态参数配置（需求 9-1） ========================

/**
 * 获取搜图同步/统计动态参数配置快照
 * 返回 data: { group, params: [{ key, name, description, type, min, max, storedValue, defaultValue, value, source }], rawRows: [] }
 */
export function getImageSearchSyncConfig() {
  return request({
    url: '/admin/image-search-services/sync/config',
    method: 'get'
  })
}

/**
 * 保存搜图同步/统计动态参数（逐项入库 system_config，请求体 {"key": "value", ...}，值统一转字符串）
 * 成功返回保存后最新快照；逐项保存部分失败时 message 携带失败键列表
 */
export function saveImageSearchSyncConfig(data) {
  return request({
    url: '/admin/image-search-services/sync/config',
    method: 'put',
    data
  })
}

// 搜图统计失败修复：重置永久失败同步任务为可重试（需求8）
export function retryImageSearchSync(serviceId, indexIds) {
  return request({
    url: '/admin/image-search-services/sync/retry-failed',
    method: 'post',
    params: { serviceId },
    data: { indexIds }
  })
}
// ======================== 店铺链接主域名配置 ========================

export function getShopLinkDomainList() {
  return request({
    url: '/admin/shop-link-domains',
    method: 'get'
  })
}

export function createShopLinkDomain(data) {
  return request({
    url: '/admin/shop-link-domains',
    method: 'post',
    data
  })
}

export function updateShopLinkDomain(id, data) {
  return request({
    url: `/admin/shop-link-domains/${id}`,
    method: 'put',
    data
  })
}

export function deleteShopLinkDomain(id) {
  return request({
    url: `/admin/shop-link-domains/${id}`,
    method: 'delete'
  })
}

export function getCustomDomainSubmissions() {
  return request({
    url: '/admin/shop-link-domains/submissions',
    method: 'get'
  })
}

export function autoAuditCustomDomain(shopId) {
  return request({
    url: `/admin/shop-link-domains/submissions/${shopId}/auto-audit`,
    method: 'post'
  })
}

export function reviewCustomDomain(shopId, data) {
  return request({
    url: `/admin/shop-link-domains/submissions/${shopId}/review`,
    method: 'post',
    data
  })
}

export function deployCustomDomain(shopId) {
  return request({
    url: `/admin/shop-link-domains/submissions/${shopId}/deploy`,
    method: 'post'
  })
}

// 店铺自定义域名操作历史（绑定/解绑/更换，需求11.1-10）
export function getShopDomainOperationLog(params) {
  return request({
    url: '/admin/shop-link-domains/operation-log',
    method: 'get',
    params
  })
}

// ======================== ES 采集配置（系统设置 → ES采集配置） ========================

/**
 * 查询 ES 采集配置快照
 * 返回 data: { group, params: [{ key, name, type, description, defaultValue, min, max, group, restartRequired, sort, value, source }] }
 * source：db=已入库配置，default=未入库使用内置默认值；type=password 时 value 为掩码
 */
export function getEsCollectConfig() {
  return request({
    url: '/admin/es-collect/config',
    method: 'get'
  })
}

/**
 * 保存 ES 采集配置（请求体 {"key": "value", ...}，只需提交本次修改的键）
 * 开关类保存后立即生效；连接类（地址/账号/超时）需重启 Java 生效
 * 成功返回保存后的最新快照
 * @param {object} data 键值对
 */
export function saveEsCollectConfig(data) {
  return request({
    url: '/admin/es-collect/config',
    method: 'put',
    data
  })
}

/**
 * 测试 ES 与 Canal 连通性
 * 返回 data: { es: { ok, url, status, clusterName, numberOfNodes, activeShards, unassignedShards, responseTimeMs, error },
 *              canal: { ok, server, responseTimeMs, error } }
 */
export function testEsCollectConnection() {
  return request({
    url: '/admin/es-collect/test',
    method: 'post'
  })
}

/**
 * 查询 ES 采集健康状态（只读）
 * 返回 data: { es: {...},
 *              canal: { server: { server, ok, responseTimeMs, error },
 *                       eventsReceivedTotal, lastEventAt, lastEventAgeSeconds,
 *                       lastFlushAt, lastFlushAgeSeconds,
 *                       windowSuccessDelta, windowFailureDelta,
 *                       successTotal, failureTotal, avgLatencySeconds, p95LatencySeconds,
 *                       deadLetterSize, batchBufferSize, discardedTotal,
 *                       lastErrorOperation, lastError, lastErrorAt,
 *                       watermark: { productMysqlMaxId, productEsMaxId, productIdLag, productTimeLagMinutes,
 *                                    productState, productUpdateTimeIndexReady,
 *                                    categoryMysqlMaxId, categoryEsMaxId, categoryIdLag,
 *                                    categoryTimeLagMinutes, categoryState,
 *                                    lastInspectAt, lastRefillTarget, lastRefillCount,
 *                                    lastRefillReason, lastRefillAt, refillTotal } },
 *              switches: { esEnabled, productEnabled, categoryEnabled, mysqlFallbackEnabled,
 *                          collectEnabled, fullSyncEnabled, fullSyncRunning, fullSyncOnBoot,
 *                          fullSyncProgress: { running, synced, failed, total, lastId, batchId, percent } },
 *              updatedAt }
 *
 * 注：
 *   fullSyncEnabled     —— 任务开关「全量同步」：保存为 true 后台启动全量同步，
 *                          保存为 false 请求停止（进度保留，再次开启续跑）；本轮结束后由后端自动置回 false。
 *   fullSyncRunning     —— 当前是否正在执行。
 *   fullSyncOnBoot      —— 策略开关「重启时自动同步」：控制后端重启时是否自动跑一轮，需重启生效。
 *   fullSyncProgress    —— 运行中的进度快照，非运行中为上一轮结束时的残留值（以 running 为准）。
 */
export function getEsCollectHealth() {
  return request({
    url: '/admin/es-collect/health',
    method: 'get'
  })
}

/**
 * 查询全量同步轮次列表（只读，分页）
 * 一轮 = 一次「开启 → 关闭」；断点续跑会产生多轮，按 ID 倒序返回。
 * 返回 data: { list: [{ id, triggerSource, outcome, batchStatus, startTime, endTime, durationMs,
 *                       totalCount, synced, failed, startLastId, endLastId, resumed, errorMessage }],
 *              total, page, size }
 */
export function getEsFullSyncRounds(page = 1, size = 20) {
  return request({
    url: '/admin/es-collect/full-sync/rounds',
    method: 'get',
    params: { page, size }
  })
}

/**
 * 查询最近一轮全量同步结果（只读）
 * 返回 data: { exists, id, triggerSource, outcome, startTime, endTime, durationMs, totalCount,
 *              synced, failed, startLastId, endLastId, resumed, errorMessage,
 *              bigCategories: [...], smallCategories: [...] }
 * outcome：completed-跑完 / stopped-手动停止 / failed-连续错误中断 / skipped-前置条件未满足
 * resumed：true 表示本轮为断点续跑，只处理了部分商品，synced 不等于全库总量
 */
export function getEsFullSyncLastRound() {
  return request({
    url: '/admin/es-collect/full-sync/last-round',
    method: 'get'
  })
}

/**
 * 清空历史同步轮次（只保留最近若干条）
 * 返回 data: { kept, removedRounds, removedCategories }
 * @param {number} keep 保留条数，最小 1
 */
export function clearEsFullSyncRounds(keep = 1) {
  return request({
    url: '/admin/es-collect/full-sync/rounds',
    method: 'delete',
    params: { keep }
  })
}

/**
 * 查询指定轮次的分类明细（只读）
 * @param {number|string} batchId 轮次ID
 * @param {number} level 1-大分类，2-小分类，不传返回全部
 */
export function getEsFullSyncRoundCategories(batchId, level, page, size, sortField, sortOrder) {
  return request({
    url: `/admin/es-collect/full-sync/round/${batchId}/categories`,
    method: 'get',
    params: {
      level,
      page: page || 1,
      size: size || 20,
      sortField,
      sortOrder
    }
  })
}

// ======================== ES 同步统计（ES同步统计页面，只读） ========================

/**
 * ES 同步统计概览（只读）
 *
 * 双口径：
 *   - ES 全量（平铺字段）= 后端内存快照，带 snapshotAt 时间戳；
 *   - Canal 增量（incremental 块）= 实时读 product_sync_record。
 *
 * 返回 data: {
 *   esAvailable, mode, snapshotAt, costMillis,
 *   total, synced, syncedInScope, esExtraDocuments, pending, successRate,
 *   failed: { products, level1Categories, level2Categories, truncated, limit },
 *   typeStats: { basis, partial, markedTotal, unmarked, unmarkedSynced,
 *                items: [{ key, name, total, synced, pending, failed }] },
 *   categoryStats: { level1Count, level2Count, categorizedProducts, uncategorizedProducts,
 *                    level1: { total, synced, pending, failedCategories },
 *                    level2: { total, synced, pending, failedCategories },
 *                    unknownProducts, failedLevel1Categories, failedLevel2Categories,
 *                    estimated, syncedByCategorySum, unmarkedSynced },
 *   categorySelfSync: { available,
 *                    level1: { total, synced, pending },
 *                    level2: { total, synced, pending } },
 *   incremental: { recordTotal, success, failed, pending, byType,
 *                  lastSyncId, lastSyncTime, dataTime, ttlSeconds },
 *   consistency: { pass, checks: [{ name, expected, actual, diff, pass, level, note }] },
 *   watermark: { lastSyncId, lastSyncTime, esDocCount, snapshotUpdateTime } }
 *
 * 说明：
 *   - `incremental` 有独立 30 秒缓存（`dataTime` 为实际查询时刻），不跟全量快照的 60 秒缓存走；
 *   - `failed.truncated=true` 表示失败商品取数触到 `limit` 上限，失败数只是下界；
 *   - `esExtraDocuments` = ES 中存在但数据库已不存在的残留文档数，已从「未同步」中剔除。
 *
 * @param {object} params { mode: 'all' | 'full' | 'incremental', dateType, startDate, endDate }
 */
export function getEsSyncStatsOverview(params) {
  return request({
    url: '/admin/es-sync-stats/overview',
    method: 'get',
    params
  })
}

/**
 * 生成全量统计快照（强制重算，耗时数秒）
 */
export function refreshEsSyncStatsSnapshot(params) {
  return request({
    url: '/admin/es-sync-stats/snapshot/refresh',
    method: 'post',
    params
  })
}

/**
 * 用户维度同步情况（分页，只读）
 * 返回 data: { records|items, total, esAvailable }
 * @param {object} params { page, size, keyword, status }
 */
export function getEsSyncStatsUsers(params) {
  return request({
    url: '/admin/es-sync-stats/users',
    method: 'get',
    params
  })
}

/**
 * 用户经营总览（分页，只读）
 *
 * 在「用户列表」的基础上追加经营指标：
 *   - 今日上新 / 我的粉丝：优先取搜索引擎预聚合值，不可用时改读数据库真实值（受「查询失败降级 MySQL」开关控制，
 *     关闭且不可用时该字段为 null → 页面显示 `-`）；
 *   - 我的关注：搜索引擎无该字段，固定来自数据库；
 *   - 人气统计：复用管理端现有人气口径（真实访问次数 + 有效基数）；
 *   - 一共 / 已同步 / 未同步 / 同步失败：与「用户列表」「主卡片」完全同源。
 *
 * 返回 data: { records|items, total, esAvailable, shopStatAvailable, fallbackEnabled }
 * 每行：{ userId, username, nickname, phone,
 *        newToday, totalProducts, followingCount, fansCount, popularity,
 *        syncedProducts, pendingProducts, failedProducts, status, shopStatDegraded }
 *
 * 注：经营指标只按当前页批量补齐，**不支持按 newToday/followingCount/fansCount/popularity 排序**。
 *
 * @param {object} params { page, size, keyword, status, dateType, startDate, endDate }
 */
export function getEsSyncStatsUsersOverview(params) {
  return request({
    url: '/admin/es-sync-stats/users/overview',
    method: 'get',
    params
  })
}

/**
 * 商品维度同步情况（分页，只读）
 *
 * 「变更事件」列来自 DB 同步明细 `product_sync_record`（按本页商品 id 批量分组），
 * 类型沿用系统现有分类：新增（create）/ 更新（update）/ 下架（remove）。
 * 它是业务变更记录数，**不等于** ES 文档写入次数 `esWriteCount`（后者含全量同步/重跑/重试，
 * 且同一批内的多次变更会合并为一次写入）——因此该列已替换掉原来的「ES 写入次数」。
 *
 * 返回 data: { records|items, total, esAvailable, keywordTruncated,
 *               totalSampled, scannedProducts, syncedRowsTruncated,
 *               maxOffset, offsetExceeded }
 *   - totalSampled: true 表示 total 只是**抽样下限**（不是真实总数）——
 *     「未同步」在 DB 侧无法表达，后端只能「扫一批、拿 id 去 ES 验一批」，
 *     total 即样本命中数；「已同步」在 ES 降级时同样如此。前端据此显示「共 ≥ N 条」并给提示。
 *   - scannedProducts: 抽样路径实际验证过的商品数（totalSampled 为 true 时返回）。
 *   - syncedRowsTruncated: true 表示「已同步」本页超出 ES from+size 窗口（1 万），本页无数据。
 *   - maxOffset: 可翻页上限（条数，当前为 2 万）。深分页防护：`LIMIT offset,N` 的代价随 offset
 *     线性增长，故 offset ≥ maxOffset 时不查库，直接返回空页。前端据此封顶分页器并给提示。
 *   - offsetExceeded: true 表示本次请求的页码已超出可翻页范围（直接调接口才会出现）。
 *
 * 注意上限按**条数**而非页数卡：每页条数可切 20/50/100，按页数卡会在切到 100 时把实际
 * offset 放大 5 倍、防护失效；界面上的「前 N 页」由前端按当前页大小换算。
 *
 * 每行在原有字段外新增：
 *   changeTotal  变更事件总数（= 新增 + 更新 + 下架 + 其他）
 *   changeCreate 新增数 / changeUpdate 更新数 / changeRemove 下架数
 *   changeOther  其他类型数（历史脏数据里出现未知 sync_type 时，保证总数 = 各类之和）
 *
 * 列表只展示「总数 · 更新 · 下架」，**刻意不展示 changeCreate**：它不是真实操作类型，
 * 而是按「创建后 1 小时窗口」推断的（刚创建的商品编辑几次就会计成多条新增；搬家导入或
 * 首次回填的老商品则恒为 0），单列容易误读。
 *
 * ⚠️ 界面上「更新」的展示值是 `changeTotal − changeRemove`（= 非下架的变更，新增已并入），
 * **不是**这里的 changeUpdate 原始值。原因：changeTotal 是所有类型之和，若「更新」直接用原生值，
 * 就会出现「总数 ≠ 更新 + 下架」（差额正是被隐藏的新增），看起来像算错。
 * changeUpdate 仍原样返回，供排查/对比使用。
 *
 * @param {object} params { page, size, keyword, userId, syncStatus, sourceType }
 */
export function getEsSyncStatsProducts(params) {
  return request({
    url: '/admin/es-sync-stats/products',
    method: 'get',
    params
  })
}

/**
 * 分类「自身」同步情况（分页，只读）
 *
 * 只反映「分类本身有没有写进 product_category 索引」，不统计分类下的商品。
 * 行来自数据库分类清单（否则「未同步的分类」无法成行），同步状态由 ES 分类索引判定。
 *
 * 返回 data: { records|items, total, level, esAvailable, categoryEsAvailable }
 * 每行：{ categoryId, categoryName, level, parentId, parentName, userId, nickname, username,
 *        childCount, categorySynced, categorySyncStatus }
 *   - categorySynced: true-已同步 / false-未同步 / null-未知（categoryEsAvailable=false 时）
 * @param {object} params { page, size, level, userId, keyword }
 */
export function getEsSyncStatsCategories(params) {
  return request({
    url: '/admin/es-sync-stats/categories',
    method: 'get',
    params
  })
}

/**
 * 未归类商品双口径（ES 存量 / 数据库）
 * 返回 data: { esAvailable, esUncategorized, dbUncategorized, dataTime, costMillis }
 *
 * 注意：ES 侧是「products 索引里当前 deleted=0 且无有效 categoryId 的文档数」，
 *       含数据库已删除的残留文档，与 /overview 的 categoryStats.uncategorizedSynced
 *       （被数据库数钳过的口径）不是同一个指标，两者不相等属预期。
 */
export function getEsSyncStatsUncategorized() {
  return request({
    url: '/admin/es-sync-stats/uncategorized',
    method: 'get'
  })
}

// ======================== 商品同步规则 ========================

export function getSyncRuleList(params) {
  return request({
    url: '/admin/sync-rules',
    method: 'get',
    params
  })
}

export function getSyncRuleOverview() {
  return request({ url: '/admin/sync-rules/overview', method: 'get' })
}

export function getSyncRuleItems(params) {
  return request({ url: '/admin/sync-rules/items', method: 'get', params })
}

export function getSyncRuleDetail(id) {
  return request({
    url: `/admin/sync-rules/${id}/detail`,
    method: 'get'
  })
}

export function getSyncRuleStats(id) {
  return request({
    url: `/admin/sync-rules/${id}/stats`,
    method: 'get'
  })
}

// ======================== URL Scheme 配置相关接口 ========================

/**
 * 获取 URL Scheme 环境版本配置
 * 返回 envVersion（当前环境版本）、appId（小程序 AppId，只读）、appSecret（脱敏密钥，只读）
 */
export function getUrlSchemeConfig() {
  return request({
    url: '/admin/urlscheme-config',
    method: 'get'
  })
}

/**
 * 更新 URL Scheme 环境版本
 * @param {object} data 配置数据
 * @param {string} data.envVersion 环境版本: develop / trial / release
 */
export function updateUrlSchemeConfig(data) {
  return request({
    url: '/admin/urlscheme-config',
    method: 'put',
    data
  })
}

// ======================== 支付信息查看（需求6）相关接口 ========================

/**
 * 支付信息分页列表
 * @param {object} params 查询参数
 * @param {number} params.page 页码，从1开始
 * @param {number} params.size 每页大小（最大100）
 * @param {string} params.keyword 关键字：支付单号/业务订单号/渠道交易号/第三方流水号/用户昵称(登录账号)模糊匹配
 * @param {number|string} params.userId 付款用户ID
 * @param {number} params.payStatus 支付状态：1-待支付 2-支付中 3-支付成功 4-支付失败 5-已关闭 6-已退款
 * @param {string} params.payMethod 支付渠道：DOUGONG/PLATFORM_WECHAT/WECHAT_MP/WECHAT_VIRTUAL_PAY/BALANCE等
 * @param {string} params.dateType 时间快捷：today/yesterday/last7days/last30days/custom
 * @param {string} params.startDate 自定义开始日期（yyyy-MM-dd，含当天）
 * @param {string} params.endDate 自定义结束日期（yyyy-MM-dd，含当天）
 * @param {string} params.sort 排序字段：create_time(默认)/pay_time/payment_amount
 * @param {string} params.order 排序方向：asc/desc（默认desc）
 */
export function getPaymentInfoList(params) {
  return request({
    url: '/admin/payment-info/list',
    method: 'get',
    params
  })
}

/**
 * 支付信息汇总（与列表同一筛选条件，页头卡：总数/成功金额/失败数/退款金额）
 * @param {object} params 查询参数，同 getPaymentInfoList（不含分页）
 */
export function getPaymentInfoStats(params) {
  return request({
    url: '/admin/payment-info/stats',
    method: 'get',
    params
  })
}

/**
 * 支付信息详情（payment_order全字段 + 业务订单摘要 + 关联退款记录）
 * @param {number|string} paymentId 支付单ID（payment_order.id）
 */
export function getPaymentInfoDetail(paymentId) {
  return request({
    url: `/admin/payment-info/${paymentId}`,
    method: 'get'
  })
}
// ======================== 自营每日对账单（statement）相关接口 ========================

/**
 * 查询自营对账单生成时间点（0-23，默认 2）
 * GET /admin/daily-statement/hour → data: { hour: 2 }
 */
export function getDailyStatementHour() {
  return request({
    url: '/admin/daily-statement/hour',
    method: 'get'
  })
}

/**
 * 更新自营对账单生成时间点（0-23）
 *
 * 说明：后端 AdminDailyStatementController 只提供了 GET /admin/daily-statement/hour，
 * 并未提供 POST /admin/daily-statement/hour；该时间点实际存放在 system_config 表的
 * daily_statement_hour 键（DailyStatementService.getStatementHour 直读库、无缓存）。
 * 因此这里复用管理端已有的配置接口，按 configKey 做 upsert（存在则更新、不存在则新增）：
 * POST /admin/system-config/batch-update
 *
 * @param {number|string} hour 0-23 的小时数
 */
export function updateDailyStatementHour(hour) {
  return request({
    url: '/admin/system-config/batch-update',
    method: 'post',
    data: [
      {
        configKey: 'daily_statement_hour',
        configValue: String(hour),
        name: '自营对账单生成时间点',
        configDesc: '自营每日对账单生成小时（0-23），默认 2 点'
      }
    ]
  })
}

/**
 * 手工生成 / 重算某日自营对账单
 * POST /admin/daily-statement/generate?date=yyyy-MM-dd
 * （date 不传时后端按“昨天”生成）→ data: { date: '2026-09-11', count: 3 }
 *
 * @param {string} date yyyy-MM-dd
 */
export function generateDailyStatement(date) {
  return request({
    url: '/admin/daily-statement/generate',
    method: 'post',
    params: date ? { date } : {}
  })
}

/**
 * 自营对账单分页列表
 * GET /admin/daily-statement/list?userId=&startDate=&endDate=&page=&size=
 * → data: { total, page, size, list: [...] }
 * list 字段：statDate/userId/nickname/phone/orderAmount/orderCount/refundAmount/
 *           costAmount/profitAmount/rechargeAmount/withdrawAmount/commissionAmount/
 *           fundInAmount/fundOutAmount/fundAdjustAmount/pendingSettlementAmount/
 *           settledAmount/settlementStatus
 *
 * @param {object} params { userId, startDate, endDate, page, size }
 */
export function getDailyStatementList(params) {
  return request({
    url: '/admin/daily-statement/list',
    method: 'get',
    params
  })
}

// ======================== 相册网址链接默认值（system_config）相关接口 ========================

/**
 * 相册网址链接默认值配置项定义（存入 system_config 表）
 *
 * 商家在 App/小程序「相册网址」页可自行填写链接的标题 / 关键词 / 描述 / 图标；
 * 商家未填写时，客户打开相册网址链接看到的浏览器标题 / 关键词 / 描述 / 标签页图标
 * 使用这里配置的默认值。
 */
export const SHOP_LINK_DEFAULT_CONFIG_ITEMS = [
  {
    configKey: 'shop_link_default_title',
    label: '默认标题',
    name: '相册网址链接默认标题',
    configDesc: '商家未设置相册网址链接标题时，客户打开链接看到的浏览器标签页标题（不超过 60 字符）'
  },
  {
    configKey: 'shop_link_default_keywords',
    label: '默认关键词',
    name: '相册网址链接默认关键词',
    configDesc: '商家未设置相册网址链接关键词时，客户打开链接看到的浏览器 keywords 元信息（不超过 100 字符）'
  },
  {
    configKey: 'shop_link_default_description',
    label: '默认描述',
    name: '相册网址链接默认描述',
    configDesc: '商家未设置相册网址链接描述时，客户打开链接看到的浏览器 description 元信息（不超过 200 字符）'
  },
  {
    configKey: 'shop_link_default_icon',
    label: '默认图标',
    name: '相册网址链接默认图标',
    configDesc: '商家未设置相册网址链接图标时，客户打开链接看到的浏览器标签页图标 favicon（图片 URL，不超过 500 字符）'
  }
]

/**
 * 从 Result<String> 响应中提取字符串配置值
 * null / undefined / 业务失败 一律按空串处理
 */
function extractSystemConfigValue(response) {
  const body = response && response.data
  if (!body) return ''
  if (body.code !== undefined && body.code !== 200) return ''
  const value = body.data
  return value === null || value === undefined ? '' : String(value)
}

/**
 * 并发读取相册网址链接默认值（4 个配置键）
 *
 * 读单个：GET /admin/system-config/by-key?configKey=shop_link_default_title → Result<String>
 * 4 个键使用 Promise.all 并发读取；任一键读取失败按空值兜底（仅控制台告警），不阻断页面。
 *
 * @returns {Promise<Record<string, string>>} { [configKey]: 配置值，缺失为 '' }
 */
export function getShopLinkDefaultConfig() {
  const requests = SHOP_LINK_DEFAULT_CONFIG_ITEMS.map(item =>
    getSystemConfigByKey(item.configKey)
      .then(response => extractSystemConfigValue(response))
      .catch(error => {
        console.warn(`[相册网址链接设置] 读取配置 ${item.configKey} 失败，已按空值处理：`, error)
        return ''
      })
  )

  return Promise.all(requests).then(values => {
    const result = {}
    SHOP_LINK_DEFAULT_CONFIG_ITEMS.forEach((item, index) => {
      result[item.configKey] = values[index]
    })
    return result
  })
}

/**
 * 批量保存相册网址链接默认值
 *
 * 批量写：POST /admin/system-config/batch-update
 * body 为数组 [{ configKey, configValue, name, configDesc }, ...]，upsert 语义
 * （不存在则新增、存在则更新值），首次保存不会失败。
 *
 * 只提交 values 中出现的配置键：一次传入 4 项即整页保存；
 * 只传入某一项并置为空串即“该项恢复默认（清空）”。
 *
 * @param {Record<string, string>} values { [configKey]: 配置值 }
 * @returns {Promise<object|null>} axios 响应
 */
export function updateShopLinkDefaultConfig(values = {}) {
  const data = SHOP_LINK_DEFAULT_CONFIG_ITEMS
    .filter(item => Object.prototype.hasOwnProperty.call(values, item.configKey))
    .map(item => {
      const value = values[item.configKey]
      return {
        configKey: item.configKey,
        configValue: value === null || value === undefined ? '' : String(value),
        name: item.name,
        configDesc: item.configDesc
      }
    })

  if (!data.length) {
    console.warn('[相册网址链接设置] 没有需要保存的配置项，已忽略本次提交')
    return Promise.resolve(null)
  }

  return addSystemConfig(data)
}

// ============ 链接店铺（相册网址）访客按钮登录模式（system_config）相关接口 ============
// 需求11.1-26：访客打开相册网址链接时，一批按钮（购物车/我的订单/订阅通知/发布商品/
// 批量管理/批量分享/批量转存/分类管理/关注）需要登录。
// 模式1 = 需要登录（访客点按钮弹登录引导，默认）；模式2 = 跳转我们自己的小程序对应界面。
// 需求 8 起这 3 个键是“平台默认值”，店主可在小程序端按店铺单独覆盖；未覆盖的店铺继续用这里。

/** 模式1：需要登录（默认）。 */
export const SHOP_LINK_BUTTON_LOGIN_MODE_REQUIRED = '1'
/** 模式2：跳转小程序对应界面。 */
export const SHOP_LINK_BUTTON_LOGIN_MODE_JUMP_APP = '2'

/**
 * 跳转小程序 AppID 的内置默认值（后端配置为空时同样使用该值）。
 * 前端仅用于 placeholder 展示，留空即表示使用这个默认值。
 */
export const SHOP_LINK_BUTTON_DEFAULT_APPID = 'wxb8285f5b15969d7b'

/**
 * 各按钮的小程序路径内置默认值（与后端
 * ShopLinkButtonLoginConfigService#BUILT_IN_JUMP_PATHS 保持一致）。
 * 留空即表示使用这里的默认路径。
 */
export const SHOP_LINK_BUTTON_JUMP_PATH_DEFAULTS = {
  // 购物车用 ShoppingCartFull（普通子页，navigateTo 可直达，与 App 内"购物车"按钮一致）；
  // pages/ShoppingCart/ShoppingCart 是 tabBar 页，只能 switchTab，故不作默认值。
  cart: '/pages/ShoppingCart/ShoppingCartFull',
  orders: '/subpages/order/order',
  subscribe: '/subpages/mailbox/subscriberList',
  publish: '/subpages/shop/addProduct/addProduct',
  batch_manage: '/subpages/shop/batchProduct/batchProduct',
  batch_share: '/subpages/shop/batchShare/batchShare',
  batch_transfer: '/subpages/shop/batchTransfer/batchTransfer',
  category_manage: '/subpages/shop/myProductList/myProductList',
  follow: '/pages/index/index',
  unfollow: '/pages/index/index',
  // 需求11.1-26 补充：商品详情页/店铺页原本还有这 5 个按钮不在路径表里（会兜底到首页），
  // 默认值与 javaitem ShopLinkButtonLoginConfigService#BUILT_IN_JUMP_PATHS 完全一致。
  buy: '/subpages/order/confirm',
  address: '/subpages/mine/address/address-list',
  chat: '/subpages/mailbox/chatList',
  collect: '/pages/mine/mine',
  transfer: '/subpages/shop/autoTransfer/autoTransfer',
  // 需求 8 新增：自动转存 / 商品详情 / 时间组各自独立，默认值与后端内置表一致。
  auto_transfer: '/subpages/shop/autoTransfer/autoTransfer',
  product_detail: '/subpages/shop/productDetail/productDetail',
  time_group: '/subpages/user/dateProducts'
}

/**
 * 需要登录校验的按钮清单（action 与小程序端 ensureLoginForGuest(actionName) 的实参一一对应）
 */
export const SHOP_LINK_BUTTON_ACTIONS = [
  { action: 'cart', label: '购物车' },
  { action: 'orders', label: '我的订单' },
  { action: 'subscribe', label: '订阅通知' },
  { action: 'publish', label: '发布商品' },
  { action: 'batch_manage', label: '批量管理' },
  { action: 'batch_share', label: '批量分享' },
  { action: 'batch_transfer', label: '批量转存' },
  { action: 'category_manage', label: '分类管理' },
  { action: 'follow', label: '关注' },
  { action: 'unfollow', label: '取消关注' },
  { action: 'buy', label: '立即购买' },
  { action: 'address', label: '收货地址' },
  { action: 'chat', label: '在线聊天' },
  { action: 'collect', label: '收藏' },
  { action: 'transfer', label: '一键转存' },
  { action: 'auto_transfer', label: '自动转存' },
  { action: 'product_detail', label: '商品详情' },
  { action: 'time_group', label: '时间组' }
]

/**
 * 访客按钮登录模式配置项定义（存入 system_config 表）
 */
export const SHOP_LINK_BUTTON_LOGIN_CONFIG_ITEMS = [
  {
    configKey: 'shop_link_button_login_mode',
    label: '访客按钮登录模式',
    name: '链接店铺访客按钮登录模式',
    configDesc: '1=需要登录（访客点按钮弹登录引导），2=跳转小程序对应界面'
  },
  {
    configKey: 'shop_link_button_jump_appid',
    label: '跳转小程序 AppID',
    name: '链接店铺访客按钮跳转小程序AppID',
    configDesc: '模式2 跳转的目标小程序 AppID，留空使用默认值 wxb8285f5b15969d7b'
  },
  {
    configKey: 'shop_link_button_jump_paths',
    label: '跳转小程序路径',
    name: '链接店铺访客按钮跳转小程序路径',
    configDesc: '模式2 各按钮对应的小程序页面路径（JSON 对象：action → 路径），留空使用内置默认路径'
  }
]

/**
 * 并发读取访客按钮登录模式配置（3 个配置键）
 *
 * 读单个：GET /admin/system-config/by-key?configKey=shop_link_button_login_mode → Result<String>
 * 3 个键使用 Promise.all 并发读取；任一键读取失败按空值兜底（仅控制台告警），不阻断页面。
 *
 * @returns {Promise<Record<string, string>>} { [configKey]: 配置值，缺失为 '' }
 */
export function getShopLinkButtonLoginConfig() {
  const requests = SHOP_LINK_BUTTON_LOGIN_CONFIG_ITEMS.map(item =>
    getSystemConfigByKey(item.configKey)
      .then(response => extractSystemConfigValue(response))
      .catch(error => {
        console.warn(`[访客按钮登录设置] 读取配置 ${item.configKey} 失败，已按空值处理：`, error)
        return ''
      })
  )

  return Promise.all(requests).then(values => {
    const result = {}
    SHOP_LINK_BUTTON_LOGIN_CONFIG_ITEMS.forEach((item, index) => {
      result[item.configKey] = values[index]
    })
    return result
  })
}

/**
 * 批量保存访客按钮登录模式配置
 *
 * 批量写：POST /admin/system-config/batch-update
 * body 为数组 [{ configKey, configValue, name, configDesc }, ...]，upsert 语义。
 * 只提交 values 中出现的配置键：一次传入 3 项即整块保存；
 * 只传入某一项并置为空串即“该项恢复默认（清空）”。
 *
 * @param {Record<string, string>} values { [configKey]: 配置值 }
 * @returns {Promise<object|null>} axios 响应
 */
export function updateShopLinkButtonLoginConfig(values = {}) {
  const data = SHOP_LINK_BUTTON_LOGIN_CONFIG_ITEMS
    .filter(item => Object.prototype.hasOwnProperty.call(values, item.configKey))
    .map(item => {
      const value = values[item.configKey]
      return {
        configKey: item.configKey,
        configValue: value === null || value === undefined ? '' : String(value),
        name: item.name,
        configDesc: item.configDesc
      }
    })

  if (!data.length) {
    console.warn('[访客按钮登录设置] 没有需要保存的配置项，已忽略本次提交')
    return Promise.resolve(null)
  }

  return addSystemConfig(data)
}

// ======================== 需求11.1-28：链接店铺品牌筛选列表（system_config） ========================

/**
 * 品牌筛选列表配置键。
 *
 * 后端 /public/shop/{shopLink}/brands 读它下发品牌栏；值是 JSON 数组，
 * 两种写法都兼容：["PUMA/彪马"] 或 [{"name":"PUMA/彪马","sort":0}]。
 */
export const SHOP_BRAND_LIST_CONFIG_KEY = 'shop_brand_list'

/**
 * 品牌筛选列表配置项元信息（与后端 ShopBrandListConfigService.KEY_SHOP_BRAND_LIST 对应）
 */
export const SHOP_BRAND_LIST_CONFIG_ITEM = {
  configKey: SHOP_BRAND_LIST_CONFIG_KEY,
  label: '品牌筛选列表',
  name: '链接店铺品牌筛选列表',
  configDesc: '链接店铺（风格2）左侧品牌栏的品牌名列表（JSON 数组），留空表示前端不显示品牌栏'
}

/**
 * 读取品牌筛选列表配置
 *
 * 读单个：GET /admin/system-config/by-key?configKey=shop_brand_list → Result<String>
 * 读取失败按空值兜底（仅控制台告警），不阻断页面。
 *
 * @returns {Promise<string>} 配置原始 JSON 文本（缺失为 ''）
 */
export function getShopBrandListConfig() {
  return getSystemConfigByKey(SHOP_BRAND_LIST_CONFIG_KEY)
    .then(response => extractSystemConfigValue(response))
    .catch(error => {
      console.warn('[品牌筛选列表] 读取配置 shop_brand_list 失败，已按空值处理：', error)
      return ''
    })
}

/**
 * 保存品牌筛选列表配置
 *
 * 批量写：POST /admin/system-config/batch-update
 * body 为数组 [{ configKey, configValue, name, configDesc }, ...]，upsert 语义。
 * 传入空串即“清空品牌列表”（前端拿到空数组就不渲染品牌栏）。
 *
 * @param {string} value 品牌名的 JSON 数组文本，留空表示清空
 * @returns {Promise<object>} axios 响应
 */
export function updateShopBrandListConfig(value) {
  return addSystemConfig([
    {
      configKey: SHOP_BRAND_LIST_CONFIG_ITEM.configKey,
      configValue: value === null || value === undefined ? '' : String(value),
      name: SHOP_BRAND_LIST_CONFIG_ITEM.name,
      configDesc: SHOP_BRAND_LIST_CONFIG_ITEM.configDesc
    }
  ])
}

// ==================== 店铺商品列表每页条数配置（system_config） ====================
// 风格4（列表式展示）下，置顶列表与普通列表各自控制"每页显示 X 条"。
// 管理端只负责写 DB；C 端经公开接口 GET /config/shop-list-page-size 读取。

/** 置顶列表每页条数配置键（横向滚动，向右到底续加载下一页） */
export const SHOP_LIST_PINNED_PAGE_SIZE_KEY = 'shop_list_pinned_page_size'
/** 普通列表每页条数配置键（竖向滚动，向下到底续加载下一页） */
export const SHOP_LIST_NORMAL_PAGE_SIZE_KEY = 'shop_list_normal_page_size'
/** 默认每页条数（与后端 SystemConfigServiceImpl 默认值保持一致） */
export const SHOP_LIST_PAGE_SIZE_DEFAULT = 10
/** 允许范围（与后端 MIN/MAX_SHOP_LIST_PAGE_SIZE 保持一致） */
export const SHOP_LIST_PAGE_SIZE_MIN = 1
export const SHOP_LIST_PAGE_SIZE_MAX = 100

/** 把配置值收敛成合法条数：非法/越界回退默认值 */
export function normalizeShopListPageSize(value) {
  const parsed = parseInt(String(value).trim(), 10)
  if (Number.isNaN(parsed)) return SHOP_LIST_PAGE_SIZE_DEFAULT
  return Math.min(SHOP_LIST_PAGE_SIZE_MAX, Math.max(SHOP_LIST_PAGE_SIZE_MIN, parsed))
}

/**
 * 读取店铺列表每页条数配置
 *
 * 读单个：GET /admin/system-config/by-key?configKey=shop_list_pinned_page_size → Result<String>
 * 两个键并发读取；任一键读取失败按默认值兜底（仅控制台告警），不阻断页面。
 *
 * @returns {Promise<{pinnedPageSize: number, normalPageSize: number}>} 已收敛为合法正整数
 */
export function getShopListPageSizeConfig() {
  const keys = [SHOP_LIST_PINNED_PAGE_SIZE_KEY, SHOP_LIST_NORMAL_PAGE_SIZE_KEY]
  return Promise.all(
    keys.map(key =>
      getSystemConfigByKey(key)
        .then(response => extractSystemConfigValue(response))
        .catch(error => {
          console.warn(`[店铺列表每页条数] 读取配置 ${key} 失败，已按默认值处理：`, error)
          return ''
        })
    )
  ).then(([pinned, normal]) => ({
    pinnedPageSize: normalizeShopListPageSize(pinned),
    normalPageSize: normalizeShopListPageSize(normal)
  }))
}

/**
 * 保存店铺列表每页条数配置
 *
 * 批量写：POST /admin/system-config/batch-update
 * body 为数组 [{ configKey, configValue }, ...]，upsert 语义。
 *
 * @param {{pinnedPageSize?: number, normalPageSize?: number}} config 为 null/undefined 的项不提交
 * @returns {Promise<object>} axios 响应
 */
export function updateShopListPageSizeConfig(config) {
  const payload = config || {}
  const data = []

  if (payload.pinnedPageSize !== null && payload.pinnedPageSize !== undefined) {
    data.push({
      configKey: SHOP_LIST_PINNED_PAGE_SIZE_KEY,
      configValue: String(normalizeShopListPageSize(payload.pinnedPageSize))
    })
  }
  if (payload.normalPageSize !== null && payload.normalPageSize !== undefined) {
    data.push({
      configKey: SHOP_LIST_NORMAL_PAGE_SIZE_KEY,
      configValue: String(normalizeShopListPageSize(payload.normalPageSize))
    })
  }

  if (!data.length) {
    console.warn('[店铺列表每页条数] 没有需要保存的配置项，已忽略本次提交')
    return Promise.resolve(null)
  }

  return addSystemConfig(data)
}

export function getEsFallbackStatus() {
  return request({
    url: '/admin/es-fallback/status',
    method: 'get'
  })
}

// ==================== 管理端登录时长（可编辑，需求48） ====================
// 口径与后端严格一致（后端唯一解析入口 JwtUtil.resolveAdminLoginExpireMs()）：
//   1) system_config 里 admin_login_expire_ms（毫秒）—— **后端唯一读取的键**；
//   2) 该键不存在 → 回落 jar 内置 application.yml 的 jwt.admin-expiration（线上 3153600000000ms = 100 年）；
//   3) 都不可用 → 代码默认值（同为 100 年）。
// 取值：正整数毫秒；**0 或 -1 = 永久**（后端归一化成 100 年写进 token exp）；
//       非数字或 < 60000ms（1 分钟）→ 后端视为误配置，忽略并回落 yml。
// 生效时机：时长在**签发 token 那一刻**写进 JWT 的 exp →
//   · 保存后**立即生效**（写接口会清掉 system_config 的读缓存，见后端 SystemConfigServiceCacheAspect）；
//   · 但只对**之后新登录**签发的 token 生效，已在用的 token 不会被改也不会被踢下线 → 页面提示"重新登录后生效"。
// 存储与接口全部复用既有机制：GET /admin/system-config/by-key + POST /admin/system-config/batch-update（upsert），
// **未新增表、未新增后端接口**。

/** 管理端登录时长配置键（单位：毫秒；0 或 -1 = 永久） */
export const ADMIN_LOGIN_DURATION_CONFIG_KEY = 'admin_login_expire_ms'

/** 「永久」的落库写法：0（-1 后端同样认，页面统一写 0，语义单一） */
export const ADMIN_LOGIN_DURATION_PERMANENT_VALUE = '0'

/** 与后端 JwtUtil.DEFAULT_ADMIN_LOGIN_EXPIRE_MS 一致：100 年 = 永久 */
export const ADMIN_LOGIN_DURATION_PERMANENT_MS = 3153600000000

/** 与后端 JwtUtil.MIN_ADMIN_LOGIN_EXPIRE_MS 一致：小于该值后端视为误配置并回落 yml */
export const ADMIN_LOGIN_DURATION_MIN_MS = 60000

/** 后端签发管理端 token 时读取的 yml 兜底值（jar 内置 application.yml 的 jwt.admin-expiration） */
export const ADMIN_LOGIN_DURATION_YML_FALLBACK_MS = 3153600000000

/** 配置来源（页面「当前生效值 + 来源」用） */
export const ADMIN_LOGIN_DURATION_SOURCE_DB = 'db'
export const ADMIN_LOGIN_DURATION_SOURCE_YML = 'yml'

/**
 * 读取管理端登录时长配置**原始行**（含"DB 里是否存在该键"）
 *
 * 读单个：GET /admin/system-config/by-key?configKey=admin_login_expire_ms → Result<String>
 * - 命中（DB 有该行）：{ exists: true, raw: '<毫秒>' } → 页面标注「来源：数据库 system_config」；
 * - 未命中：后端返回 Result.error(404,'配置不存在')，被响应拦截器 reject → { exists: false }，
 *   页面标注「来源：jar 内置 yml（jwt.admin-expiration）」。
 *
 * @returns {Promise<{exists: boolean, raw: string, error?: string}>} 不 reject
 */
export function fetchAdminLoginDurationConfigRaw() {
  return getSystemConfigByKey(ADMIN_LOGIN_DURATION_CONFIG_KEY)
    .then(response => ({ exists: true, raw: extractSystemConfigValue(response) }))
    .catch(error => {
      // 404「配置不存在」是**正常状态**（还没配过 = 后端走 yml 永久），不打告警噪音
      const message = (error && error.message) || ''
      if (message.includes('配置不存在')) {
        return { exists: false, raw: '' }
      }
      console.warn(`[管理端登录时长] 读取配置 ${ADMIN_LOGIN_DURATION_CONFIG_KEY} 失败：`, error)
      return { exists: false, raw: '', error: message }
    })
}

/**
 * 读取管理端登录时长配置（保留旧调用口径：只返回原始字符串）
 *
 * @returns {Promise<string>} 配置原始字符串（缺失为 ''）
 */
export function getAdminLoginDurationConfig() {
  return fetchAdminLoginDurationConfigRaw().then(result => result.raw)
}

/**
 * 保存管理端登录时长（复用既有 system_config 批量写接口，upsert → 首次保存也能成功）
 *
 * 批量写：POST /admin/system-config/batch-update
 * body = [{ configKey:'admin_login_expire_ms', configValue, name, configDesc }]
 * 后端 updateSystemConfigBatch 是 upsert，且 SystemConfigServiceCacheAspect 写后清缓存
 * → **保存即时生效**（对之后新登录签发的 token），无需重启。
 *
 * @param {number|string} expireMs 生效时长（毫秒）；传 0 表示永久
 * @returns {Promise<object>} axios 响应
 */
export function updateAdminLoginDurationConfig(expireMs) {
  return addSystemConfig([
    {
      configKey: ADMIN_LOGIN_DURATION_CONFIG_KEY,
      configValue: String(expireMs),
      name: '管理端登录时长',
      configDesc: '管理端登录时长（毫秒；正整数，0 或 -1 = 永久 = 100 年；小于 60000 视为误配置由后端忽略并回落 yml jwt.admin-expiration；仅对保存后新登录签发的 token 生效）'
    }
  ])
}

// ======================== 契约修复：补齐被 views 调用但此前未导出的 9 个符号 ========================
// 这些符号被 src/views/** import 后直接调用，但本文件此前没有导出 → 运行期 TypeError。
// 路由与参数均按线上 springdoc 与后端源码核对（下方逐条注明证据）。

/**
 * 操作日志列表（views/setting/log-list/index.vue:267 getOperationLogList(params)）
 * 后端：GET /admin/logs/list，参数对象 OperationLogQueryDTO（page/limit/logType/operationType/keyword/status/startTime/endTime/ipAddress/userType）
 * 证据：AdminOperationLogController.java:35-47、OperationLogQueryDTO.java、spec 行 165
 * 调用方传 {page, limit, ...searchForm(logType/operationType/keyword/startTime/endTime)}，字段名逐项一致；
 * 返回 PageResult.items/total，与调用方 res.data.data.items / .total 读取一致。
 */
export function getOperationLogList(params) {
  return request({
    url: '/admin/logs/list',
    method: 'get',
    params
  })
}

/**
 * 操作日志详情（views/setting/log-list/index.vue:306 getOperationLogDetail(row.id)）
 * 后端：GET /admin/logs/{id}（AdminOperationLogController.java:52-55 @PathVariable Long id，spec 行 166）
 */
export function getOperationLogDetail(id) {
  return request({
    url: `/admin/logs/${id}`,
    method: 'get'
  })
}

/**
 * 删除操作日志（views/setting/log-list/index.vue:327 deleteOperationLog(row.id)）
 * 后端：DELETE /admin/logs/{id}（AdminOperationLogController.java:74-77 @PathVariable Long id，spec 行 13）
 */
export function deleteOperationLog(id) {
  return request({
    url: `/admin/logs/${id}`,
    method: 'delete'
  })
}

/**
 * 商家进件列表（views/user/merchant-onboard/index.vue:345 getMerchantOnboardList(params)）
 * 后端：GET /admin/merchant-onboard/list，query 参数 current/size/applyNo/merchantNo/userId/merchantName/merchantType/status/startTime/endTime
 * 证据：AdminMerchantOnboardController.java:41-55、spec 行 172
 * 调用方传 {current, size, applyNo, merchantNo, merchantName, merchantType, status}（index.vue:339-343）全部命中，故 params 原样透传，无需改名。
 * ⚠️ 返回容器是 MyBatis-Plus 的 **IPage**（schema ResultIPageMerchantOnboardListVO）→ 字段 **records/total/current/size**，
 *    **不是** PageResult 的 items/total（管理端其它 65 个分页路由才是 items）；调用方读 res.data.data.records/.total（index.vue:347-348）与之一致。
 * ⚠️ 分页参数名是 current/size，不是 page/pageSize。
 * ⚠️ 也不是 /merchant/onboard/*（C 端进件接口，spec 行 437-452，返回体系完全不同）。
 */
export function getMerchantOnboardList(params) {
  return request({
    url: '/admin/merchant-onboard/list',
    method: 'get',
    params
  })
}

/**
 * 商家进件统计（views/user/merchant-onboard/index.vue:361 getMerchantOnboardStatistics()）
 * 后端：GET /admin/merchant-onboard/statistics（无参数，spec 行 173）
 * Map 的真实 key 已逐行核对源码，不是猜的 —— AdminMerchantOnboardController.java:262-296：
 *   statusStatistics: { SUBMITTED, PENDING, APPROVED, REJECTED, SUPPLEMENTING, FROZEN }（Long 计数）
 *   typeStatistics:   { ENTERPRISE, INDIVIDUAL }
 *   todayCount:       当日新增（Long）
 * 调用方 index.vue:363-366 取的就是 res.data.data.statusStatistics + res.data.data.todayCount，
 * 模板再渲染 SUBMITTED/APPROVED/REJECTED/SUPPLEMENTING（index.vue:59-91）→ key 名与大小写完全对齐。
 */
export function getMerchantOnboardStatistics() {
  return request({
    url: '/admin/merchant-onboard/statistics',
    method: 'get'
  })
}

/**
 * 商家进件详情（views/user/merchant-onboard/index.vue:399 getMerchantOnboardDetail(row.applyNo)）
 * 后端：GET /admin/merchant-onboard/detail/{applyNo}（AdminMerchantOnboardController.java:79-82，spec 行 171）
 * 为何不选 GET /merchant/onboard/detail?applyNo=（spec 行 442）：该 C 端接口返回 ResultOnboardDetailDTO，
 * 其字段只有 {applyNo, payloadJson, version, status, updateTime}（OnboardDetailDTO.java），
 * 而本页详情对话框要渲染 merchantNo/userId/merchantName/shortName/merchantType/mcc/province/city/district/
 * address/statusDesc/enabledChannels/rejectReason/reviewerName/reviewTime/reviewComment/supplementCount/
 * createTime/updateTime（index.vue:159-204）—— 差 20 个字段，用 C 端接口会整页空白。
 * 而管理端 MerchantOnboardDetailVO（AdminMerchantOnboardController.java:328-366）与对话框字段**逐项对应**（含 enabledChannels）。
 */
export function getMerchantOnboardDetail(applyNo) {
  return request({
    url: `/admin/merchant-onboard/detail/${applyNo}`,
    method: 'get'
  })
}

/**
 * 修改商家进件资料（views/user/merchant-onboard/index.vue:440 updateMerchantOnboardInfo({...})）
 * 后端**确实有管理端修改能力**（已复核源码 + 线上 spec，不是猜测）：
 *   POST /admin/merchant-onboard/update-info —— AdminMerchantOnboardController.java:209-257
 *   `@PostMapping("/update-info")` + `@RequestBody @Valid UpdateInfoRequest`（内部类见 :640-682），
 *   字段 {applyNo(@NotBlank), merchantName, shortName, mcc, province, city, district, address, editReason(@NotBlank)}；
 *   实现是直接更新 MerchantOnboard 并把「管理员修改资料：<editReason>」追加进 reviewComment（:246-254）。
 *   线上 spec 行 756 亦列出该 operation（operationId=updateInfo，body=UpdateInfoRequest，返回 ResultString）。
 * 调用方（index.vue:440-450）传的字段与 DTO 逐项一致 → 直接透传，无需字段映射。
 * （审计报告 1b 表标注「需产品确认」，实测后端已有该端点，故为真实调用而非桩函数。）
 */
export function updateMerchantOnboardInfo(data) {
  return request({
    url: '/admin/merchant-onboard/update-info',
    method: 'post',
    data
  })
}

// ======================== OCR 识别统计 ========================

export function getOcrStatsQuery(params) {
  return moveAdminRequest({
    url: '/api_move/move/admin/ocr-stats/query',
    method: 'get',
    params
  })
}

export function getOcrStatsTrend(params) {
  return moveAdminRequest({
    url: '/api_move/move/admin/ocr-stats/trend',
    method: 'get',
    params
  })
}

export function getOcrStatsOverview(params) {
  return moveAdminRequest({
    url: '/api_move/move/admin/ocr-stats/overview',
    method: 'get',
    params
  })
}

export function getOcrStatsProducts(params) {
  return moveAdminRequest({
    url: '/api_move/move/admin/ocr-stats/products',
    method: 'get',
    params
  })
}

export function getTransferOcrStatsOverview(params) {
  return request({
    url: '/ocr/transfer-stats/overview',
    method: 'get',
    params
  })
}

export function getTransferOcrStatsQuery(params) {
  return request({
    url: '/ocr/transfer-stats/query',
    method: 'get',
    params
  })
}

export function getTransferOcrStatsProducts(params) {
  return request({
    url: '/ocr/transfer-stats/products',
    method: 'get',
    params
  })
}

export function getTransferOcrStatsTrend(params) {
  return request({
    url: '/ocr/transfer-stats/trend',
    method: 'get',
    params
  })
}

export function updateWebsiteConfig(data) {
  return request({
    url: '/setting/website-config/update',
    method: 'post',
    data
  })
}

export function getSSLConfig(domainId) {
  return request({
    url: `/admin/domain/${domainId}/ssl`,
    method: 'get'
  })
}

// 小程序搬家完成通知配置
export const getMoveNotificationConfig = () => request({ url: '/admin/move-notification-config', method: 'get' })
export const saveMoveNotificationConfig = data => request({ url: '/admin/move-notification-config', method: 'put', data })

export const getJiguangPushConfig = () => request({ url: '/admin/jiguang-push-config', method: 'get' })
export const saveJiguangPushConfig = data => request({ url: '/admin/jiguang-push-config', method: 'put', data })

export function getOcrStatsResults(taskId) {
  return moveAdminRequest({url:'/api_move/move/admin/ocr-stats/results',method:'get',params:{taskId}})
}
export function getTransferOcrStatsResults(taskId) {
  return request({url:'/ocr/transfer-stats/results',method:'get',params:{taskId}})
}
