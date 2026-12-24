/**
 * 云空间存储相关API
 */

import baseUrl from '@/utils/BaseUrl'

// 获取存储空间概览
export function getStorageOverview() {
  return new Promise((resolve, reject) => {
    uni.request({
      url: baseUrl + '/storage/overview',
      method: 'GET',
      showLoading: false,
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

// 获取清理分类列表
export function getCleanupCategories() {
  return new Promise((resolve, reject) => {
    uni.request({
      url: baseUrl + '/storage/cleanup/categories',
      method: 'GET',
      showLoading: false,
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

// 获取某分类的可清理图片列表
export function getCleanupImages(params) {
  return new Promise((resolve, reject) => {
    uni.request({
      url: baseUrl + '/storage/cleanup/images',
      method: 'GET',
      data: params,
      showLoading: false,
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

//  商品图片按商品分页，完整清理文件与店铺展示媒体分离。
export function getCleanupProducts(params) {
  return new Promise((resolve, reject) => {
    uni.request({
      url: baseUrl + '/storage/cleanup/products',
      method: 'GET',
      data: params,
      showLoading: false,
      header: { 'Authorization': uni.getStorageSync('token') || '' },
      success: (res) => resolve(res.data),
      fail: reject
    })
  })
}

// 获取某分类的图片总数
export function getCleanupImagesCount(params) {
  return new Promise((resolve, reject) => {
    uni.request({
      url: baseUrl + '/storage/cleanup/images/count',
      method: 'GET',
      data: params,
      showLoading: false,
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

// 批量清理图片
export function cleanupImages(docIds) {
  return new Promise((resolve, reject) => {
    uni.request({
      url: baseUrl + '/storage/cleanup/execute',
      method: 'POST',
      data: docIds,
      showLoading: false,
      header: {
        'Authorization': uni.getStorageSync('token') || '',
        'Content-Type': 'application/json'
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

// 检查存储空间是否充足
export function checkStorageQuota(requiredBytes) {
  return new Promise((resolve, reject) => {
    uni.request({
      url: baseUrl + '/storage/quota/check',
      method: 'GET',
      data: { requiredBytes },
      showLoading: false,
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

// 同步用户已用存储空间
export function syncUsedStorage() {
  return new Promise((resolve, reject) => {
    uni.request({
      url: baseUrl + '/storage/sync',
      method: 'POST',
      showLoading: false,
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

// 获取自动清理配置
export function getAutoCleanupConfig() {
  return new Promise((resolve, reject) => {
    uni.request({
      url: baseUrl + '/storage/auto-cleanup/config',
      method: 'GET',
      showLoading: false,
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

// 保存自动清理配置
export function saveAutoCleanupConfig(data) {
  return new Promise((resolve, reject) => {
    uni.request({
      url: baseUrl + '/storage/auto-cleanup/config',
      method: 'POST',
      data,
      showLoading: false,
      header: {
        'Authorization': uni.getStorageSync('token') || '',
        'Content-Type': 'application/json'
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

// 按类别一键清理（孤立/重复/含视频/上游已下架/近N月无浏览，不含图文）
export function executeCategoryCleanup(data) {
  return new Promise((resolve, reject) => {
    uni.request({
      url: baseUrl + '/storage/cleanup/by-categories',
      method: 'POST',
      data,
      showLoading: false,
      header: {
        'Authorization': uni.getStorageSync('token') || '',
        'Content-Type': 'application/json'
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

// 获取回收站列表
export function getRecycleBinList(params) {
  return new Promise((resolve, reject) => {
    uni.request({
      url: baseUrl + '/storage/recycle-bin/list',
      method: 'GET',
      data: params,
      showLoading: false,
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

// 获取回收站项目数量
export function getRecycleBinCount() {
  return new Promise((resolve, reject) => {
    uni.request({
      url: baseUrl + '/storage/recycle-bin/count',
      method: 'GET',
      showLoading: false,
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

// 从回收站恢复图片
export function restoreFromRecycleBin(recycleBinIds) {
  return new Promise((resolve, reject) => {
    uni.request({
      url: baseUrl + '/storage/recycle-bin/restore',
      method: 'POST',
      data: recycleBinIds,
      showLoading: false,
      header: {
        'Authorization': uni.getStorageSync('token') || '',
        'Content-Type': 'application/json'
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

// 从回收站永久删除
export function permanentDeleteFromRecycleBin(recycleBinIds) {
  return new Promise((resolve, reject) => {
    uni.request({
      url: baseUrl + '/storage/recycle-bin/delete',
      method: 'POST',
      data: recycleBinIds,
      showLoading: false,
      header: {
        'Authorization': uni.getStorageSync('token') || '',
        'Content-Type': 'application/json'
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

// 清空回收站
export function emptyRecycleBin() {
  return new Promise((resolve, reject) => {
    uni.request({
      url: baseUrl + '/storage/recycle-bin/empty',
      method: 'POST',
      showLoading: false,
      header: {
        'Authorization': uni.getStorageSync('token') || '',
        'Content-Type': 'application/json'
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

// 获取可购买的存储套餐列表
export function getStoragePackages() {
  return new Promise((resolve, reject) => {
    uni.request({
      url: baseUrl + '/storage/package/list',
      method: 'GET',
      showLoading: false,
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

// 微信支付购买存储套餐
export function purchaseStoragePackage(packageId, code) {
  return new Promise((resolve, reject) => {
    const codeParam = code ? `&code=${code}` : ''
    uni.request({
      url: baseUrl + `/storage/package/purchase?packageId=${packageId}${codeParam}`,
      method: 'POST',
      showLoading: false,
      header: {
        'Authorization': uni.getStorageSync('token') || '',
        'Content-Type': 'application/json'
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

// 获取用户存储购买记录列表
export function getStoragePurchaseList() {
  return new Promise((resolve, reject) => {
    uni.request({
      url: baseUrl + '/storage/package/purchase/list',
      method: 'GET',
      showLoading: false,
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
