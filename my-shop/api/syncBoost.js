/**
 * 同步加速套餐相关 API（需求10.1 加速套餐）
 */

import baseUrl from '@/utils/BaseUrl'

function authHeader() {
  return { 'Authorization': uni.getStorageSync('token') || '' }
}

// 获取可购买的加速套餐列表（启用）
export function getSyncBoostPackages() {
  return new Promise((resolve, reject) => {
    uni.request({
      url: baseUrl + '/sync-boost/packages',
      method: 'GET',
      showLoading: false,
      header: authHeader(),
      success: (res) => resolve(res.data),
      fail: (err) => reject(err)
    })
  })
}

// 获取当前用户加速状态（我的开通记录/到期时间）
export function getMySyncBoost() {
  return new Promise((resolve, reject) => {
    uni.request({
      url: baseUrl + '/sync-boost/my',
      method: 'GET',
      showLoading: false,
      header: authHeader(),
      success: (res) => resolve(res.data),
      fail: (err) => reject(err)
    })
  })
}
