/**
 * 物流相关API
 * 前端调用后端接口
 * 已改造为使用微信物流查询插件
 */

import baseUrl from '@/utils/BaseUrl'

/**
 * 获取运力公司列表（从数据库查询）
 * 用于发货时选择快递公司
 */
export function getDeliveryList() {
  return new Promise((resolve, reject) => {
    uni.request({
      url: baseUrl + '/wx/logistics/delivery-list',
      method: 'GET',
      header: {
        'Authorization': uni.getStorageSync('token') || ''
      },
      success: (res) => {
        resolve(res.data)
      },
      fail: (err) => {
        reject(err)
      }
    })
  })
}

/**
 * 获取订单的waybill_token（用于调用微信物流插件）
 * @param {string} orderNo 订单号
 */
export function getWaybillToken(orderNo) {
  return new Promise((resolve, reject) => {
    uni.request({
      url: baseUrl + '/wx/logistics/waybill-token',
      method: 'GET',
      data: { orderNo },
      header: {
        'Authorization': uni.getStorageSync('token') || ''
      },
      success: (res) => {
        resolve(res.data)
      },
      fail: (err) => {
        reject(err)
      }
    })
  })
}

/**
 * 根据订单号查询物流信息（优先快递100轨迹，避免跳转物流助手）
 * @param {string} orderNo 订单号
 */
export function queryLogistics(orderNo) {
  return new Promise((resolve, reject) => {
    uni.request({
      url: baseUrl + '/logistics/query',
      method: 'GET',
      data: { orderNo },
      header: {
        'Authorization': uni.getStorageSync('token') || ''
      },
      success: (res) => {
        // 快递100无轨迹时再降级微信物流状态
        const body = res.data
        const hasTracks = body && body.data && (
          (Array.isArray(body.data.data) && body.data.data.length > 0)
          || (Array.isArray(body.data.traces) && body.data.traces.length > 0)
        )
        if (body && (body.code === 200 || body.success) && hasTracks) {
          resolve(body)
          return
        }
        uni.request({
          url: baseUrl + '/wx/logistics/query',
          method: 'GET',
          data: { orderNo },
          header: {
            'Authorization': uni.getStorageSync('token') || ''
          },
          success: (wxRes) => resolve(wxRes.data || body),
          fail: () => resolve(body)
        })
      },
      fail: (err) => {
        reject(err)
      }
    })
  })
}

/**
 * 根据快递公司和单号查询物流信息
 * @param {string} company 快递公司编码
 * @param {string} trackingNo 快递单号
 */
export function queryLogisticsByNo(company, trackingNo) {
  return new Promise((resolve, reject) => {
    uni.request({
      url: baseUrl + '/logistics/query-by-no',
      method: 'GET',
      data: { company, trackingNo },
      header: {
        'Authorization': uni.getStorageSync('token') || ''
      },
      success: (res) => {
        resolve(res.data)
      },
      fail: (err) => {
        reject(err)
      }
    })
  })
}

/**
 * 卖家发货（填写物流信息）
 * @param {object} data 发货信息
 * @param {string} data.orderNo 订单号
 * @param {string} data.logisticsCompany 物流公司
 * @param {string} data.trackingNo 物流单号
 */
function postLogistics(path, data) {
  return new Promise((resolve, reject) => {
    uni.request({
      url: baseUrl + path,
      method: 'POST',
      data,
      header: {
        'Authorization': uni.getStorageSync('token') || '',
        'Content-Type': 'application/json'
      },
      success: (res) => resolve(res.data),
      fail: (err) => reject(err)
    })
  })
}

/** 快递100 上门取件 */
export function createPickupOrder(data) {
  return postLogistics('/logistics/pickup', data)
}

/** 快递100 退货取件 */
export function createReturnPickup(data) {
  return postLogistics('/logistics/return-pickup', data)
}

export function shipOrder(data) {
  return new Promise((resolve, reject) => {
    uni.request({
      url: baseUrl + '/order/ship',
      method: 'POST',
      data,
      header: {
        'Authorization': uni.getStorageSync('token') || ''
      },
      success: (res) => {
        resolve(res.data)
      },
      fail: (err) => {
        reject(err)
      }
    })
  })
}
