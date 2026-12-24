import Mock from 'mockjs'

const Random = Mock.Random

// 生成订单状态
const orderStatus = ['待付款', '待发货', '已发货', '已完成', '已取消', '已退款']

// 支付方式
const paymentMethods = ['微信支付', '支付宝', '银联支付', '货到付款']

// 生成订单数据列表
const orderList = []
for (let i = 0; i < 100; i++) {
  const totalAmount = Random.float(100, 10000, 2, 2)
  const discountAmount = Random.float(0, totalAmount * 0.2, 2, 2)
  
  orderList.push(Mock.mock({
    id: Random.id(),
    orderNo: 'ORD' + Random.date('yyyyMMdd') + Random.string('number', 8),
    userId: Random.id(),
    username: '@cname',
    'status|1': orderStatus,
    'paymentMethod|1': paymentMethods,
    totalAmount: totalAmount,
    discountAmount: discountAmount,
    actualAmount: totalAmount - discountAmount,
    address: '@county(true)',
    phone: /^1[3-9]\d{9}$/,
    remark: '@cparagraph(1)',
    'goodsList|1-5': [{
      id: '@id',
      name: '@ctitle(5, 10)',
      price: '@float(10, 1000, 2, 2)',
      quantity: '@integer(1, 5)',
      imageUrl: Random.image('100x100', Random.color(), '#FFF', 'Product')
    }],
    createTime: '@datetime',
    payTime: '@datetime',
    deliveryTime: '@datetime',
    completeTime: '@datetime'
  }))
}

// 获取订单列表
export function getOrderList(options) {
  const { page = 1, limit = 10, keyword = '', status = '' } = options.url.split('?')[1].split('&').reduce((obj, item) => {
    const [key, value] = item.split('=')
    obj[key] = value
    return obj
  }, {})

  let filteredOrders = orderList
  if (keyword) {
    filteredOrders = orderList.filter(order => {
      return order.orderNo.includes(keyword) || 
        order.username.includes(keyword) || 
        order.phone.includes(keyword)
    })
  }
  
  if (status) {
    filteredOrders = filteredOrders.filter(order => order.status === decodeURIComponent(status))
  }
  
  const pageList = filteredOrders.filter((item, index) => index >= (page - 1) * limit && index < page * limit)
  
  return {
    code: 200,
    message: '获取成功',
    data: {
      total: filteredOrders.length,
      statusOptions: orderStatus,
      list: pageList
    }
  }
}

// 获取订单详情
export function getOrderDetail(options) {
  const id = options.url.match(/\/order\/detail\/(\d+)/)[1]
  const order = orderList.find(order => order.id === id)
  
  if (order) {
    return {
      code: 200,
      message: '获取成功',
      data: order
    }
  } else {
    return {
      code: 404,
      message: '订单不存在',
      data: null
    }
  }
}

// 发货
export function shipOrder(options) {
  const { id, logisticsCompany, trackingNumber } = JSON.parse(options.body)
  const order = orderList.find(order => order.id === id)
  
  if (order) {
    if (order.status === '待发货') {
      order.status = '已发货'
      order.logisticsCompany = logisticsCompany
      order.trackingNumber = trackingNumber
      order.deliveryTime = Random.datetime()
      
      return {
        code: 200,
        message: '发货成功',
        data: null
      }
    } else {
      return {
        code: 400,
        message: '订单状态不允许发货',
        data: null
      }
    }
  } else {
    return {
      code: 404,
      message: '订单不存在',
      data: null
    }
  }
}

// 取消订单
export function cancelOrder(options) {
  const { id, reason } = JSON.parse(options.body)
  const order = orderList.find(order => order.id === id)
  
  if (order) {
    if (['待付款', '待发货'].includes(order.status)) {
      order.status = '已取消'
      order.cancelReason = reason
      order.cancelTime = Random.datetime()
      
      return {
        code: 200,
        message: '取消成功',
        data: null
      }
    } else {
      return {
        code: 400,
        message: '订单状态不允许取消',
        data: null
      }
    }
  } else {
    return {
      code: 404,
      message: '订单不存在',
      data: null
    }
  }
}

// 删除订单
export function deleteOrder(options) {
  const id = options.url.match(/\/order\/delete\/(\d+)/)[1]
  const index = orderList.findIndex(order => order.id === id)
  
  if (index !== -1) {
    const order = orderList[index]
    if (['已完成', '已取消', '已退款'].includes(order.status)) {
      orderList.splice(index, 1)
      return {
        code: 200,
        message: '删除成功',
        data: null
      }
    } else {
      return {
        code: 400,
        message: '订单状态不允许删除',
        data: null
      }
    }
  } else {
    return {
      code: 404,
      message: '订单不存在',
      data: null
    }
  }
} 