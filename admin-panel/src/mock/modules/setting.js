import Mock from 'mockjs'

const Random = Mock.Random

// 会员套餐
const membershipData = [
  {
    id: 1,
    name: '普通会员',
    price: 0,
    duration: 999999, // 永久
    description: '基础功能使用',
    features: ['基础功能使用', '有限客服支持', '每日签到奖励'],
    status: 1
  },
  {
    id: 2,
    name: '高级会员',
    price: 199,
    duration: 30, // 30天
    description: '更多功能和优惠',
    features: ['所有基础功能', '优先客服支持', '专属优惠券', '每日额外奖励'],
    status: 1
  },
  {
    id: 3,
    name: '黄金会员',
    price: 899,
    duration: 180, // 180天
    description: '全部功能和专属权益',
    features: ['所有高级功能', '7*24小时客服', 'VIP专属活动', '生日特权', '专属礼包'],
    status: 1
  },
  {
    id: 4,
    name: '钻石会员',
    price: 1599,
    duration: 365, // 365天
    description: '尊贵体验和全部特权',
    features: ['所有功能特权', '专属客服经理', '最高优惠折扣', '免费增值服务', '年度专属礼包'],
    status: 1
  }
]

// 分销商设置
const distributorSetting = {
  enabled: true,
  minWithdraw: 100,
  commissionRate: 0.1,
  secondLevelRate: 0.05,
  withdrawFee: 0.01,
  withdrawMethods: ['微信', '支付宝', '银行卡'],
  autoApprove: false,
  needReview: true,
  description: '成为分销商即可享受销售分佣，邀请朋友一起来赚钱吧！'
}

// 支付服务商
const paymentProviders = [
  {
    id: 1,
    name: '微信支付',
    code: 'wechat',
    logo: Random.image('80x40', '#4caf50', '#FFF', 'WeChat'),
    status: 1,
    config: {
      appId: 'wx123456789abcdef',
      mchId: '1234567890',
      apiKey: 'abcdefghijklmnopqrstuvwxyz123456',
      apiV3Key: 'ABCDEFGHIJKLMNOPQRSTUVWXYZ123456',
      certPath: '/path/to/cert/apiclient_cert.p12'
    }
  },
  {
    id: 2,
    name: '支付宝',
    code: 'alipay',
    logo: Random.image('80x40', '#1976d2', '#FFF', 'Alipay'),
    status: 1,
    config: {
      appId: '2021000000000000',
      privateKey: 'MIIEvwIBADANBgkqhkiG9w0BAQEFAASCBKkwgg...',
      publicKey: 'MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKC...',
      gateway: 'https://openapi.alipay.com/gateway.do'
    }
  },
  {
    id: 3,
    name: '银联支付',
    code: 'unionpay',
    logo: Random.image('80x40', '#f44336', '#FFF', 'UnionPay'),
    status: 0,
    config: {
      merId: '123456789012345',
      certPath: '/path/to/cert/unionpay_cert.pfx',
      certPassword: '123456',
      frontUrl: 'https://example.com/unionpay/front',
      backUrl: 'https://example.com/unionpay/back'
    }
  }
]

// 支付配置
const paymentConfig = {
  defaultProvider: 'wechat',
  enabledMethods: ['wechat', 'alipay'],
  expireTime: 30, // 订单支付过期时间（分钟）
  autoConfirm: 7, // 自动确认收货时间（天）
  autoCancel: 1, // 自动取消订单时间（天）
  allowRefund: true,
  refundPeriod: 7, // 退款期限（天）
  refundReason: ['商品质量问题', '商品与描述不符', '收到商品破损', '多拍/拍错/不想要', '其他原因']
}

// 域名配置
const domainConfig = {
  primaryDomain: 'example.com',
  domains: [
    {
      id: '7001',
      domain: 'example.com',
      type: '主域名',
      ssl: true,
      status: '正常',
      createTime: '2023-01-01 00:00:00',
      remark: '官方网站主域名'
    },
    {
      id: '7002',
      domain: 'm.example.com',
      type: '移动端',
      ssl: true,
      status: '正常',
      createTime: '2023-01-01 00:00:00',
      remark: '移动端域名'
    }
  ],
  sslConfig: {
    provider: 'Let\'s Encrypt',
    expiryDate: '2024-01-01 00:00:00',
    autoRenew: true
  }
}

// 代理商设置
const agentSetting = {
  enabled: true,
  levels: [
    { name: '普通代理', minAmount: 10000, commissionRate: 0.15 },
    { name: '高级代理', minAmount: 50000, commissionRate: 0.2 },
    { name: '钻石代理', minAmount: 200000, commissionRate: 0.25 }
  ],
  applyCondition: '需要营业执照，有一定的销售经验和客户资源',
  settleType: 'monthly', // 结算方式：monthly-月结，quarterly-季度结
  settleDay: 10, // 结算日：每月10号
  description: '成为代理商，享受批发价格和佣金，共同成长！'
}

// 管理员列表
const adminList = [
  {
    id: 1,
    username: 'admin',
    realname: '超级管理员',
    avatar: Random.image('100x100', '#50B347', '#FFF', 'Admin'),
    phone: '13800138000',
    email: 'admin@example.com',
    role: '超级管理员',
    status: 1,
    lastLoginTime: Random.datetime(),
    createTime: Random.datetime()
  },
  {
    id: 2,
    username: 'operation',
    realname: '运营专员',
    avatar: Random.image('100x100', '#50B347', '#FFF', 'Op'),
    phone: '13800138001',
    email: 'operation@example.com',
    role: '运营专员',
    status: 1,
    lastLoginTime: Random.datetime(),
    createTime: Random.datetime()
  },
  {
    id: 3,
    username: 'finance',
    realname: '财务专员',
    avatar: Random.image('100x100', '#50B347', '#FFF', 'Fin'),
    phone: '13800138002',
    email: 'finance@example.com',
    role: '财务专员',
    status: 1,
    lastLoginTime: Random.datetime(),
    createTime: Random.datetime()
  },
  {
    id: 4,
    username: 'service',
    realname: '客服专员',
    avatar: Random.image('100x100', '#50B347', '#FFF', 'Ser'),
    phone: '13800138003',
    email: 'service@example.com',
    role: '客服专员',
    status: 0,
    lastLoginTime: Random.datetime(),
    createTime: Random.datetime()
  }
]

// 角色列表
const roleList = [
  {
    id: 1,
    name: '超级管理员',
    description: '系统最高权限，可以操作所有功能',
    count: 1,
    status: 1,
    createTime: Random.datetime()
  },
  {
    id: 2,
    name: '运营专员',
    description: '负责内容管理和日常运营',
    count: 2,
    status: 1,
    createTime: Random.datetime()
  },
  {
    id: 3,
    name: '财务专员',
    description: '负责财务管理和对账',
    count: 1,
    status: 1,
    createTime: Random.datetime()
  },
  {
    id: 4,
    name: '客服专员',
    description: '负责客户服务和售后处理',
    count: 1,
    status: 0,
    createTime: Random.datetime()
  }
]

// 获取会员套餐列表
export function getMembershipList() {
  return {
    code: 200,
    message: '获取成功',
    data: membershipData
  }
}

// 添加会员套餐
export function addMembership(options) {
  const data = JSON.parse(options.body)
  const newMembership = {
    id: membershipData.length + 1,
    status: 1,
    ...data
  }
  
  membershipData.push(newMembership)
  
  return {
    code: 200,
    message: '添加成功',
    data: {
      id: newMembership.id
    }
  }
}

// 更新会员套餐
export function updateMembership(options) {
  const data = JSON.parse(options.body)
  const index = membershipData.findIndex(item => item.id === data.id)
  
  if (index !== -1) {
    membershipData[index] = { ...membershipData[index], ...data }
    return {
      code: 200,
      message: '更新成功',
      data: null
    }
  } else {
    return {
      code: 404,
      message: '会员套餐不存在',
      data: null
    }
  }
}

// 删除会员套餐
export function deleteMembership(options) {
  const id = parseInt(options.url.match(/\/setting\/membership\/delete\/(\d+)/)[1])
  const index = membershipData.findIndex(item => item.id === id)
  
  if (index !== -1) {
    membershipData.splice(index, 1)
    return {
      code: 200,
      message: '删除成功',
      data: null
    }
  } else {
    return {
      code: 404,
      message: '会员套餐不存在',
      data: null
    }
  }
}

// 获取分销商设置
export function getDistributorSetting() {
  return {
    code: 200,
    message: '获取成功',
    data: distributorSetting
  }
}

// 更新分销商设置
export function updateDistributorSetting(options) {
  const data = JSON.parse(options.body)
  Object.assign(distributorSetting, data)
  
  return {
    code: 200,
    message: '更新成功',
    data: null
  }
}

// 获取支付服务商列表
export function getPaymentProviders() {
  return {
    code: 200,
    message: '获取成功',
    data: paymentProviders
  }
}

// 更新支付配置
export function updatePaymentConfig(options) {
  const data = JSON.parse(options.body)
  Object.assign(paymentConfig, data)
  
  return {
    code: 200,
    message: '更新成功',
    data: null
  }
}

// 获取域名配置
export function getDomainConfig() {
  return {
    code: 200,
    message: '获取成功',
    data: domainConfig
  }
}

// 更新域名配置
export function updateDomainConfig(options) {
  const data = JSON.parse(options.body)
  Object.assign(domainConfig, data)
  
  return {
    code: 200,
    message: '更新成功',
    data: null
  }
}

// 添加域名
export function addDomain(options) {
  const data = JSON.parse(options.body)
  const newId = parseInt(domainConfig.domains[domainConfig.domains.length - 1].id) + 1
  
  const newDomain = {
    id: newId.toString(),
    createTime: Random.datetime(),
    status: '正常',
    ...data
  }
  
  domainConfig.domains.push(newDomain)
  
  return {
    code: 200,
    message: '添加成功',
    data: {
      id: newDomain.id
    }
  }
}

// 删除域名
export function deleteDomain(options) {
  const id = options.url.match(/\/setting\/domain\/delete\/(\d+)/)[1]
  const index = domainConfig.domains.findIndex(item => item.id === id)
  
  if (index !== -1) {
    // 不允许删除主域名
    if (domainConfig.domains[index].type === '主域名') {
      return {
        code: 400,
        message: '不能删除主域名',
        data: null
      }
    }
    
    domainConfig.domains.splice(index, 1)
    return {
      code: 200,
      message: '删除成功',
      data: null
    }
  } else {
    return {
      code: 404,
      message: '域名不存在',
      data: null
    }
  }
}

// 获取代理商设置
export function getAgentSetting() {
  return {
    code: 200,
    message: '获取成功',
    data: agentSetting
  }
}

// 更新代理商设置
export function updateAgentSetting(options) {
  const data = JSON.parse(options.body)
  Object.assign(agentSetting, data)
  
  return {
    code: 200,
    message: '更新成功',
    data: null
  }
}

// 获取管理员列表
export function getAdminList() {
  return {
    code: 200,
    message: '获取成功',
    data: {
      total: adminList.length,
      list: adminList
    }
  }
}

// 添加管理员
export function addAdmin(options) {
  const data = JSON.parse(options.body)
  const newAdmin = {
    id: adminList.length + 1,
    avatar: Random.image('100x100', '#50B347', '#FFF', 'Admin'),
    status: 1,
    lastLoginTime: null,
    createTime: Random.datetime(),
    ...data
  }
  
  adminList.push(newAdmin)
  
  return {
    code: 200,
    message: '添加成功',
    data: {
      id: newAdmin.id
    }
  }
}

// 更新管理员
export function updateAdmin(options) {
  const data = JSON.parse(options.body)
  const index = adminList.findIndex(item => item.id === data.id)
  
  if (index !== -1) {
    adminList[index] = { ...adminList[index], ...data }
    return {
      code: 200,
      message: '更新成功',
      data: null
    }
  } else {
    return {
      code: 404,
      message: '管理员不存在',
      data: null
    }
  }
}

// 删除管理员
export function deleteAdmin(options) {
  const id = parseInt(options.url.match(/\/setting\/admin\/delete\/(\d+)/)[1])
  const index = adminList.findIndex(item => item.id === id)
  
  if (index !== -1) {
    // 不允许删除超级管理员
    if (adminList[index].role === '超级管理员') {
      return {
        code: 400,
        message: '不能删除超级管理员',
        data: null
      }
    }
    
    adminList.splice(index, 1)
    return {
      code: 200,
      message: '删除成功',
      data: null
    }
  } else {
    return {
      code: 404,
      message: '管理员不存在',
      data: null
    }
  }
}

// 获取角色列表
export function getRoleList() {
  return {
    code: 200,
    message: '获取成功',
    data: {
      total: roleList.length,
      list: roleList
    }
  }
}

// 添加角色
export function addRole(options) {
  const data = JSON.parse(options.body)
  const newRole = {
    id: roleList.length + 1,
    count: 0,
    status: 1,
    createTime: Random.datetime(),
    ...data
  }
  
  roleList.push(newRole)
  
  return {
    code: 200,
    message: '添加成功',
    data: {
      id: newRole.id
    }
  }
}

// 更新角色
export function updateRole(options) {
  const data = JSON.parse(options.body)
  const index = roleList.findIndex(item => item.id === data.id)
  
  if (index !== -1) {
    roleList[index] = { ...roleList[index], ...data }
    return {
      code: 200,
      message: '更新成功',
      data: null
    }
  } else {
    return {
      code: 404,
      message: '角色不存在',
      data: null
    }
  }
}

// 删除角色
export function deleteRole(options) {
  const id = parseInt(options.url.match(/\/setting\/role\/delete\/(\d+)/)[1])
  const index = roleList.findIndex(item => item.id === id)
  
  if (index !== -1) {
    // 检查是否有管理员在使用该角色
    if (roleList[index].count > 0) {
      return {
        code: 400,
        message: '该角色下有管理员，不能删除',
        data: null
      }
    }
    
    roleList.splice(index, 1)
    return {
      code: 200,
      message: '删除成功',
      data: null
    }
  } else {
    return {
      code: 404,
      message: '角色不存在',
      data: null
    }
  }
}

// 获取角色权限
export function getRolePermissions(options) {
  const url = options.url
  const id = url.match(/\/api\/setting\/role\/permissions\/(\d+)/)?.[1]
  if (id) {
    const permissions = [
      'dashboard.view',
      'product.list', 'product.add', 'product.edit',
      'order.list', 'order.detail',
      'user.list',
      'setting.system'
    ]
    const assignedPermissions = Mock.mock({
      'array|1-10': permissions
    }).array
    return {
      code: 200,
      message: '获取成功',
      data: assignedPermissions
    }
  } else {
    return {
      code: 400,
      message: '缺少角色ID'
    }
  }
}

// 更新角色权限
export function updateRolePermissions(options) {
  const body = JSON.parse(options.body)
  console.log('Updating role permissions:', body)
  return {
    code: 200,
    message: '权限更新成功'
  }
}

// 新增：获取日志列表的 Mock 函数
export function getLogList(options) {
  const url = options.url
  const query = url.split('?')[1]
  const params = new URLSearchParams(query)
  const page = parseInt(params.get('page') || '1')
  const pageSize = parseInt(params.get('pageSize') || '10')
  const logType = params.get('logType')
  const typeFilter = params.get('type')
  const keyword = params.get('keyword')
  const startTime = params.get('startTime')
  const endTime = params.get('endTime')

  console.log('Mock getLogList called with:', { page, pageSize, logType, typeFilter, keyword, startTime, endTime })

  // 根据 logType 生成不同的模拟数据类型
  let possibleTypes = []
  if (logType === 'userOperation') {
    possibleTypes = ['login', 'profile', 'password', 'order', 'payment', 'account']
  } else if (logType === 'adminOperation') {
    possibleTypes = ['login', 'user', 'order', 'payment', 'withdrawal', 'config', 'product']
  } else if (logType === 'userException') {
    possibleTypes = ['payment', 'order', 'api', 'auth', 'other']
  } else if (logType === 'adminException') {
    possibleTypes = ['login', 'permission', 'operation', 'system']
  }

  const total = Mock.mock({'number|50-200': 1}).number // 模拟总条数

  const list = Mock.mock({
    [`list|${pageSize}`]: [{
      'id|+1': (page - 1) * pageSize + 1,
      timestamp: () => Random.datetime('yyyy-MM-dd HH:mm:ss'),
      type: () => Random.pick(possibleTypes),
      user: () => Random.cname(),
      action: () => Random.csentence(5, 15),
      ip: () => Random.ip(),
      device: () => Random.pick(['PC', '手机', '平板', '未知']),
      status: () => (logType.includes('Exception') ? 'failed' : Random.pick(['success', 'failed']))
    }]
  }).list

  // 简单的模拟筛选逻辑 (实际应更完善)
  let filteredList = [...list]
  if (typeFilter) {
    filteredList = filteredList.filter(item => item.type === typeFilter)
  }
  if (keyword) {
    const lowerKeyword = keyword.toLowerCase()
    filteredList = filteredList.filter(item =>
      item.user.toLowerCase().includes(lowerKeyword) ||
      item.action.toLowerCase().includes(lowerKeyword) ||
      item.ip.includes(lowerKeyword)
    )
  }
  // 注意：日期筛选未在mock中实现，这里仅返回分页后的部分数据

  return {
    code: 200,
    message: 'success',
    data: {
      list: filteredList.slice(0, pageSize), // 返回当前页的数据
      total: total // 返回模拟的总数
    }
  }
}

// 新增：导出日志的 Mock 函数
export function exportLogList(options) {
  const body = JSON.parse(options.body)
  const logType = body.logType
  console.log(`Mock exportLogList called for logType: ${logType}`, body)

  // 实际 Mock 环境无法直接触发文件下载
  // 返回一个成功的响应，前端可能会显示警告信息，这是可接受的
  return {
    code: 200,
    message: `Mock export successful for ${logType}`,
    // 如果前端需要Blob数据，可以尝试模拟，但通常简单响应即可
    // data: new Blob([`Mock data for ${logType}\nLine1\nLine2`], { type: 'text/csv' })
    data: null
  }
}

// 新增：清理日志的 Mock 函数
export function clearLogList(options) {
  const body = JSON.parse(options.body)
  const logType = body.logType
  console.log(`Mock clearLogList called for logType: ${logType}`)

  // 模拟清理操作成功
  return {
    code: 200,
    message: `Mock logs cleared successfully for ${logType}`,
    data: null
  }
} 