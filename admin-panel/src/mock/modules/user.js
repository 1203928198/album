import Mock from 'mockjs'

const Random = Mock.Random

// 生成用户数据列表
const userList = []
for (let i = 0; i < 100; i++) {
  // 随机决定是否为商家，30%的概率为商家
  const isMerchant = Math.random() < 0.3 ? 1 : 0;
  
  userList.push(Mock.mock({
    id: '@id',
    username: '@name',
    'gender|1': [0, 1, 2], // 0-未知，1-男，2-女
    phone: /^1[3-9]\d{9}$/,
    email: '@email',
    address: '@county(true)',
    'status|1': ['正常', '禁用'],
    'userType|1': ['普通用户', 'VIP用户', '企业用户'],
    createTime: '@datetime',
    lastLoginTime: '@datetime',
    isMerchant: isMerchant, // 是否为商家：0-普通用户，1-商家
    // 只有商家才有以下属性
    balance: isMerchant ? Random.float(0, 10000, 2, 2) : 0, // 商家余额，保留两位小数
    'membershipLevel|1': isMerchant ? ['普通会员', '高级会员', 'VIP会员'] : [''],
    productCount: isMerchant ? Random.integer(0, 50) : 0, // 商品数量
    // 商家头像和店铺信息
    avatar: isMerchant ? Random.image('100x100', Random.color(), '#FFF', 'Avatar') : '',
    shopName: isMerchant ? Random.ctitle(2, 10) + (Math.random() > 0.5 ? '店' : '铺') : '', // 随机生成店铺名称
    shopAvatar: isMerchant ? Random.image('100x100', Random.color(), '#FFF', 'Shop') : '' // 店铺头像
  }))
}

// 登录
export function login(options) {
  const { username, password } = JSON.parse(options.body)
  if (username === 'admin' && password === '123456') {
    return {
      code: 200,
      message: '登录成功',
      data: {
        token: Random.string(64),
        userInfo: {
          username: 'admin',
          avatar: Random.image('100x100', '#50B347', '#FFF', 'Admin'),
          roles: ['admin']
        }
      }
    }
  } else {
    return {
      code: 400,
      message: '用户名或密码错误'
    }
  }
}

// 获取用户列表
export function getUserList(options) {
  const params = options.url.split('?')[1]
    ? options.url.split('?')[1].split('&').reduce((obj, item) => {
        const [key, value] = item.split('=')
        obj[key] = decodeURIComponent(value)
        return obj
      }, {})
    : {}
  
  // 同时支持limit和size参数
  const page = parseInt(params.page) || 1
  const pageSize = parseInt(params.size || params.limit) || 10
  const keyword = params.keyword || ''
  const status = params.status || ''
  const isMerchant = params.isMerchant

  let filteredUsers = userList
  
  // 根据isMerchant筛选用户
  if (isMerchant !== undefined && isMerchant !== '') {
    filteredUsers = filteredUsers.filter(user => String(user.isMerchant) === String(isMerchant))
  }
  
  if (keyword) {
    filteredUsers = filteredUsers.filter(user => {
      return user.username.includes(keyword) || 
        user.phone.includes(keyword) || 
        user.email.includes(keyword)
    })
  }
  
  if (status) {
    filteredUsers = filteredUsers.filter(user => user.status === status)
  }
  
  // 计算分页数据
  const startIndex = (page - 1) * pageSize
  const endIndex = startIndex + pageSize
  const pageList = filteredUsers.slice(startIndex, endIndex)
  
  // 返回与前端期望匹配的数据结构
  return {
    code: 200,
    message: '获取成功',
    data: {
      code: 200,
      message: 'success',
      data: {
        total: filteredUsers.length,
        items: pageList
      }
    }
  }
}

// 获取商家列表
export function getMerchantList(options) {
  // 使用与getUserList相同的逻辑，但强制加上isMerchant=1参数
  const url = options.url.includes('?') 
    ? options.url + '&isMerchant=1' 
    : options.url + '?isMerchant=1'
  
  // 复用getUserList的逻辑
  return getUserList({...options, url})
}

// 添加用户
export function addUser(options) {
  const userData = JSON.parse(options.body)
  const newUser = {
    id: Random.id(),
    createTime: Random.datetime(),
    lastLoginTime: null,
    ...userData
  }
  
  userList.unshift(newUser)
  
  return {
    code: 200,
    message: '添加成功',
    data: {
      id: newUser.id,
      username: newUser.username,
      createTime: newUser.createTime
    }
  }
}

// 更新用户
export function updateUser(options) {
  const userData = JSON.parse(options.body)
  const index = userList.findIndex(user => user.id === userData.id)
  
  if (index !== -1) {
    // 保存状态变更原因，如果存在的话
    if (userData.status && userData.statusReason && userData.status !== userList[index].status) {
      console.log(`用户 ${userList[index].username} 状态从 ${userList[index].status} 变更为 ${userData.status}，原因: ${userData.statusReason}`)
      // 在实际应用中，可能需要将这个原因保存到状态变更历史记录中
    }
    
    userList[index] = {
      ...userList[index],
      ...userData
    }
    
    return {
      code: 200,
      message: '更新成功',
      data: null
    }
  } else {
    return {
      code: 404,
      message: '用户不存在',
      data: null
    }
  }
}

// 删除用户
export function deleteUser(options) {
  const id = options.url.match(/\/user\/delete\/(\d+)/)[1]
  const index = userList.findIndex(user => user.id === id)
  
  if (index !== -1) {
    userList.splice(index, 1)
    return {
      code: 200,
      message: '删除成功',
      data: null
    }
  } else {
    return {
      code: 404,
      message: '用户不存在',
      data: null
    }
  }
}

// 修改密码
export function updatePassword(options) {
  const { id, password } = JSON.parse(options.body)
  const index = userList.findIndex(user => user.id === id)
  
  if (index !== -1) {
    // 实际应用中这里应该有密码加密等操作
    return {
      code: 200,
      message: '密码修改成功',
      data: null
    }
  } else {
    return {
      code: 404,
      message: '用户不存在',
      data: null
    }
  }
}