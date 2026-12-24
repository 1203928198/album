/**
 * 订单评价相关API
 */

import baseUrl from '@/utils/BaseUrl'

// 提交评价
export function submitReview(data) {
  return new Promise((resolve, reject) => {
    uni.request({
      url: baseUrl + '/order/review/submit',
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

// 追加评价
export function appendReview(data) {
  return new Promise((resolve, reject) => {
    uni.request({
      url: baseUrl + '/order/review/append',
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

// 获取评价详情
export function getReviewDetail(reviewNo) {
  return new Promise((resolve, reject) => {
    uni.request({
      url: baseUrl + `/order/review/${reviewNo}`,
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

// 获取订单的评价列表
export function getOrderReviews(orderNo) {
  return new Promise((resolve, reject) => {
    uni.request({
      url: baseUrl + `/order/review/order/${orderNo}`,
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

// 获取商品的评价列表
export function getProductReviews(productId, page = 1, size = 10) {
  return new Promise((resolve, reject) => {
    uni.request({
      url: baseUrl + `/order/review/product/${productId}`,
      method: 'GET',
      data: { page, size },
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

// 获取我的评价列表
export function getMyReviews(page = 1, size = 10) {
  return new Promise((resolve, reject) => {
    uni.request({
      url: baseUrl + '/order/review/my',
      method: 'GET',
      data: { page, size },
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

// 检查订单商品是否已评价
export function checkReviewStatus(orderNo, productId) {
  return new Promise((resolve, reject) => {
    uni.request({
      url: baseUrl + `/order/review/check/${orderNo}/${productId}`,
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

// 删除评价
export function deleteReview(reviewNo) {
  return new Promise((resolve, reject) => {
    uni.request({
      url: baseUrl + `/order/review/${reviewNo}`,
      method: 'DELETE',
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
