import Mock from 'mockjs'

// 设置延迟时间
Mock.setup({
  timeout: '300-600'
})

// 用户相关接口
Mock.mock(/\/api\/user\/login/, 'post', require('./modules/user').login)
Mock.mock(/\/api\/user\/list/, 'get', require('./modules/user').getUserList)
Mock.mock(/\/admin\/user\/list/, 'get', require('./modules/user').getUserList)
Mock.mock(/\/api\/user\/password\/update/, 'put', require('./modules/user').updatePassword)
Mock.mock(/\/api\/user\/add/, 'post', require('./modules/user').addUser)
Mock.mock(/\/api\/user\/update/, 'put', require('./modules/user').updateUser)
Mock.mock(/\/api\/user\/delete\/\d+/, 'delete', require('./modules/user').deleteUser)
Mock.mock(/\/api\/user\/merchant\/list/, 'get', require('./modules/user').getMerchantList)

// 数据统计相关接口
Mock.mock(/\/api\/dashboard\/data/, 'get', require('./modules/dashboard').getDashboardData)

// 商品相关接口
Mock.mock(/\/api\/product\/list/, 'get', require('./modules/product').getProductList)
Mock.mock(/\/api\/product\/add/, 'post', require('./modules/product').addProduct)
Mock.mock(/\/api\/product\/update/, 'put', require('./modules/product').updateProduct)
Mock.mock(/\/api\/product\/delete\/\d+/, 'delete', require('./modules/product').deleteProduct)
Mock.mock(/\/api\/upload\/image/, 'post', require('./modules/product').uploadImage)

// 订单相关接口
Mock.mock(/\/api\/order\/list/, 'get', require('./modules/order').getOrderList)
Mock.mock(/\/api\/order\/detail\/\d+/, 'get', require('./modules/order').getOrderDetail)
Mock.mock(/\/api\/order\/ship/, 'put', require('./modules/order').shipOrder)
Mock.mock(/\/api\/order\/cancel/, 'put', require('./modules/order').cancelOrder)
Mock.mock(/\/api\/order\/delete\/\d+/, 'delete', require('./modules/order').deleteOrder)

// 财务相关接口
Mock.mock(/\/api\/finance\/list/, 'get', require('./modules/finance').getFinanceList)

// 消息相关接口
Mock.mock(/\/api\/message\/list/, 'get', require('./modules/message').getMessageList)
Mock.mock(/\/api\/message\/chat\/records/, 'get', require('./modules/message').getChatRecords)
Mock.mock(/\/api\/message\/chat\/users/, 'get', require('./modules/message').getUserList)

// 系统设置相关接口
Mock.mock(/\/api\/setting\/membership\/list/, 'get', require('./modules/setting').getMembershipList)
Mock.mock(/\/api\/setting\/membership\/add/, 'post', require('./modules/setting').addMembership)
Mock.mock(/\/api\/setting\/membership\/update/, 'put', require('./modules/setting').updateMembership)
Mock.mock(/\/api\/setting\/membership\/delete\/\d+/, 'delete', require('./modules/setting').deleteMembership)

Mock.mock(/\/api\/setting\/distributor/, 'get', require('./modules/setting').getDistributorSetting)
Mock.mock(/\/api\/setting\/distributor\/update/, 'put', require('./modules/setting').updateDistributorSetting)

Mock.mock(/\/api\/setting\/payment-provider\/list/, 'get', require('./modules/setting').getPaymentProviders)
Mock.mock(/\/api\/setting\/payment-config\/update/, 'put', require('./modules/setting').updatePaymentConfig)

Mock.mock(/\/api\/setting\/domain/, 'get', require('./modules/setting').getDomainConfig)
Mock.mock(/\/api\/setting\/domain\/update/, 'put', require('./modules/setting').updateDomainConfig)
Mock.mock(/\/api\/setting\/domain\/add/, 'post', require('./modules/setting').addDomain)
Mock.mock(/\/api\/setting\/domain\/delete\/\d+/, 'delete', require('./modules/setting').deleteDomain)

Mock.mock(/\/api\/setting\/agent/, 'get', require('./modules/setting').getAgentSetting)
Mock.mock(/\/api\/setting\/agent\/update/, 'put', require('./modules/setting').updateAgentSetting)

Mock.mock(/\/api\/setting\/admin\/list/, 'get', require('./modules/setting').getAdminList)
Mock.mock(/\/api\/setting\/admin\/add/, 'post', require('./modules/setting').addAdmin)
Mock.mock(/\/api\/setting\/admin\/update/, 'put', require('./modules/setting').updateAdmin)
Mock.mock(/\/api\/setting\/admin\/delete\/\d+/, 'delete', require('./modules/setting').deleteAdmin)

Mock.mock(/\/api\/setting\/role\/list/, 'get', require('./modules/setting').getRoleList)
Mock.mock(/\/api\/setting\/role\/add/, 'post', require('./modules/setting').addRole)
Mock.mock(/\/api\/setting\/role\/update/, 'put', require('./modules/setting').updateRole)
Mock.mock(/\/api\/setting\/role\/delete\/\d+/, 'delete', require('./modules/setting').deleteRole)
Mock.mock(/\/api\/setting\/role\/permissions\/\d+/, 'get', require('./modules/setting').getRolePermissions)
Mock.mock(/\/api\/setting\/role\/permissions\/update/, 'put', require('./modules/setting').updateRolePermissions)

// 添加日志相关的 Mock
Mock.mock(RegExp('\/api\/setting\/logs' + '.*'), 'get', require('./modules/setting').getLogList)
Mock.mock(/\/api\/setting\/logs\/export/, 'post', require('./modules/setting').exportLogList)
Mock.mock(/\/api\/setting\/logs\/clear/, 'post', require('./modules/setting').clearLogList)

// 其他 Mock 配置...
console.log('Mock enabled')

export default Mock