/**
 * 运费模板相关API
 */

import baseUrl from '@/utils/BaseUrl'

const token = () => uni.getStorageSync('token') || ''

// 运费规则会在模板页预取、规则页读取；合并同一时刻的请求，避免重复等待同一接口。
let shippingRuleRequestPromise = null

/**
 * 获取运费模板列表
 * @returns {Promise<Object>} 返回包含模板列表的Promise对象
 */
export function getDeliveryTemplates() {
  return new Promise((resolve, reject) => {
    uni.request({
      showLoading: false,
      url: baseUrl + '/user/delivery-templates',
      method: 'GET',
      header: {
        'Authorization': token()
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
 * 获取单个运费模板详情
 * @param {number} id - 模板ID
 * @returns {Promise<Object>} 返回模板详情的Promise对象
 */
export function getDeliveryTemplate(id) {
  return new Promise((resolve, reject) => {
    uni.request({
      showLoading: false,
      url: baseUrl + `/user/delivery-templates/${id}`,
      method: 'GET',
      header: {
        'Authorization': token()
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
 * 获取运费模板详情及关联的运费区域
 * @param {number} id - 模板ID
 * @returns {Promise<Object>} 返回包含模板详情和运费区域列表的Promise对象
 */
export function getTemplateWithAreas(id) {
  return new Promise((resolve, reject) => {
    uni.request({
      showLoading: false,
      url: baseUrl + `/user/delivery-templates/${id}/detail`,
      method: 'GET',
      header: {
        'Authorization': token()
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
 * 创建运费模板
 * @param {Object} data - 模板数据
 * @param {string} data.name - 模板名称
 * @param {boolean} data.requireIdCard - 是否需要身份证
 * @param {string} data.notDeliveryAreas - 不配送区域(JSON字符串)
 * @param {Array} data.shippingAreas - 运费区域列表
 * @returns {Promise<Object>} 返回创建结果的Promise对象
 */
export function createDeliveryTemplate(data) {
  return new Promise((resolve, reject) => {
    uni.request({
      showLoading: false,
      url: baseUrl + '/user/delivery-templates',
      method: 'POST',
      data,
      header: {
        'Authorization': token(),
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

/**
 * 更新运费模板
 * @param {number} id - 模板ID
 * @param {Object} data - 模板数据
 * @param {string} data.name - 模板名称
 * @param {boolean} data.requireIdCard - 是否需要身份证
 * @param {string} data.notDeliveryAreas - 不配送区域(JSON字符串)
 * @param {Array} data.shippingAreas - 运费区域列表
 * @returns {Promise<Object>} 返回更新结果的Promise对象
 */
export function updateDeliveryTemplate(id, data) {
  return new Promise((resolve, reject) => {
    uni.request({
      showLoading: false,
      url: baseUrl + `/user/delivery-templates/${id}`,
      method: 'PUT',
      data,
      header: {
        'Authorization': token(),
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

/**
 * 删除运费模板
 * @param {number} id - 模板ID
 * @returns {Promise<Object>} 返回删除结果的Promise对象
 */
export function deleteDeliveryTemplate(id) {
  return new Promise((resolve, reject) => {
    uni.request({
      showLoading: false,
      url: baseUrl + `/user/delivery-templates/${id}`,
      method: 'DELETE',
      header: {
        'Authorization': token()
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
 * 设为默认运费模板
 * @param {number} id - 模板ID
 */
export function setDefaultDeliveryTemplate(id) {
  return new Promise((resolve, reject) => {
    uni.request({
      showLoading: false,
      url: baseUrl + `/user/delivery-templates/${id}/default`,
      method: 'POST',
      header: {
        'Authorization': token()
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
 * 获取运费叠加规则
 * @returns {Promise<Object>} 返回运费规则的Promise对象，包含stackRule字段
 */
export function getShippingRule() {
  if (shippingRuleRequestPromise) return shippingRuleRequestPromise

  shippingRuleRequestPromise = new Promise((resolve, reject) => {
    uni.request({
      showLoading: false,
      url: baseUrl + '/user/delivery-templates/shipping-rule',
      method: 'GET',
      timeout: 5000,
      header: {
        'Authorization': token()
      },
      success: (res) => {
        resolve(res.data)
      },
      fail: (err) => {
        reject(err)
      }
    })
  }).finally(() => {
    shippingRuleRequestPromise = null
  })

  return shippingRuleRequestPromise
}

/**
 * 保存运费叠加规则
 * @param {Object} data - 规则数据
 * @param {string} data.stackRule - 叠加规则，可选值: 'stack'(叠加运费), 'single'(取最高运费)
 * @returns {Promise<Object>} 返回保存结果的Promise对象
 */
export function saveShippingRule(data) {
  return new Promise((resolve, reject) => {
    uni.request({
      showLoading: false,
      url: baseUrl + '/user/delivery-templates/shipping-rule',
      method: 'POST',
      data,
      header: {
        'Authorization': token(),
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

/**
 * 获取模板的运费区域列表
 * @param {number} templateId - 模板ID
 * @returns {Promise<Object>} 返回运费区域列表的Promise对象
 */
export function getTemplateAreas(templateId) {
  return new Promise((resolve, reject) => {
    uni.request({
      showLoading: false,
      url: baseUrl + `/user/delivery-templates/${templateId}/areas`,
      method: 'GET',
      header: {
        'Authorization': token()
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
 * 添加运费区域
 * @param {number} templateId - 模板ID
 * @param {Object} data - 运费区域数据
 * @param {string} data.name - 区域名称
 * @param {string} data.provinces - 省份列表(JSON字符串)
 * @param {string} data.type - 运费类型(free/fixed/byQuantity/byWeight)
 * @param {number} data.fixedPrice - 固定运费
 * @param {number} data.freeThreshold - 包邮门槛
 * @param {boolean} data.conditionFree - 是否条件包邮
 * @param {number} data.maxQuantity - 按件数-最大件数
 * @param {number} data.baseFee - 基础运费
 * @param {number} data.addQuantity - 每增加件数
 * @param {number} data.addFee - 增加运费
 * @param {number} data.maxWeight - 按重量-最大重量(kg)
 * @param {number} data.addWeight - 每增加重量(kg)
 * @returns {Promise<Object>} 返回添加结果的Promise对象
 */
export function addShippingArea(templateId, data) {
  return new Promise((resolve, reject) => {
    uni.request({
      showLoading: false,
      url: baseUrl + `/user/delivery-templates/${templateId}/areas`,
      method: 'POST',
      data,
      header: {
        'Authorization': token(),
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

/**
 * 更新运费区域
 * @param {number} areaId - 运费区域ID
 * @param {Object} data - 运费区域数据
 * @param {string} data.name - 区域名称
 * @param {string} data.provinces - 省份列表(JSON字符串)
 * @param {string} data.type - 运费类型(free/fixed/byQuantity/byWeight)
 * @param {number} data.fixedPrice - 固定运费
 * @param {number} data.freeThreshold - 包邮门槛
 * @param {boolean} data.conditionFree - 是否条件包邮
 * @param {number} data.maxQuantity - 按件数-最大件数
 * @param {number} data.baseFee - 基础运费
 * @param {number} data.addQuantity - 每增加件数
 * @param {number} data.addFee - 增加运费
 * @param {number} data.maxWeight - 按重量-最大重量(kg)
 * @param {number} data.addWeight - 每增加重量(kg)
 * @returns {Promise<Object>} 返回更新结果的Promise对象
 */
export function updateShippingArea(areaId, data) {
  return new Promise((resolve, reject) => {
    uni.request({
      showLoading: false,
      url: baseUrl + `/user/delivery-templates/areas/${areaId}`,
      method: 'PUT',
      data,
      header: {
        'Authorization': token(),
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

/**
 * 删除运费区域
 * @param {number} areaId - 运费区域ID
 * @returns {Promise<Object>} 返回删除结果的Promise对象
 */
export function deleteShippingArea(areaId) {
  return new Promise((resolve, reject) => {
    uni.request({
      showLoading: false,
      url: baseUrl + `/user/delivery-templates/areas/${areaId}`,
      method: 'DELETE',
      header: {
        'Authorization': token()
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
 * 获取我的提货点列表
 * @returns {Promise<Object>} 返回提货点列表的Promise对象
 */
export function getPickupPoints() {
  return new Promise((resolve, reject) => {
    uni.request({
      showLoading: false,
      url: baseUrl + '/pickup-points',
      method: 'GET',
      header: {
        'Authorization': token()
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
 * 获取单个提货点详情
 * @param {number|string} id - 提货点ID
 * @returns {Promise<Object>} 返回提货点详情的Promise对象
 */
export function getPickupPoint(id) {
  return new Promise((resolve, reject) => {
    uni.request({
      showLoading: false,
      url: baseUrl + `/pickup-points/${id}`,
      method: 'GET',
      header: {
        'Authorization': token()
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
 * 创建提货点
 * @param {Object} data - 提货点数据
 * @returns {Promise<Object>} 返回创建结果的Promise对象
 */
export function createPickupPoint(data) {
  return new Promise((resolve, reject) => {
    uni.request({
      showLoading: false,
      url: baseUrl + '/pickup-points',
      method: 'POST',
      data,
      header: {
        'Authorization': token(),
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

/**
 * 更新提货点
 * @param {number} id - 提货点ID
 * @param {Object} data - 提货点数据
 * @returns {Promise<Object>} 返回更新结果的Promise对象
 */
export function updatePickupPoint(id, data) {
  return new Promise((resolve, reject) => {
    uni.request({
      showLoading: false,
      url: baseUrl + `/pickup-points/${id}`,
      method: 'PUT',
      data,
      header: {
        'Authorization': token(),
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

/**
 * 删除提货点
 * @param {number} id - 提货点ID
 * @returns {Promise<Object>} 返回删除结果的Promise对象
 */
export function deletePickupPoint(id) {
  return new Promise((resolve, reject) => {
    uni.request({
      showLoading: false,
      url: baseUrl + `/pickup-points/${id}`,
      method: 'DELETE',
      header: {
        'Authorization': token()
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
 * 设为默认提货点
 * @param {number} id - 提货点ID
 * @returns {Promise<Object>} 返回结果的Promise对象
 */
export function setDefaultPickupPoint(id) {
  return new Promise((resolve, reject) => {
    uni.request({
      showLoading: false,
      url: baseUrl + `/pickup-points/${id}/default`,
      method: 'POST',
      header: {
        'Authorization': token()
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
 * 买家查询店铺提货点列表（公开，无需登录）
 * @param {number|string} sellerId - 店铺用户ID
 * @returns {Promise<Object>} 返回提货点列表的Promise对象
 */
export function getSellerPickupPoints(sellerId) {
  return new Promise((resolve, reject) => {
    uni.request({
      showLoading: false,
      url: baseUrl + `/public/pickup-points/seller/${sellerId}`,
      method: 'GET',
      success: (res) => {
        resolve(res.data)
      },
      fail: (err) => {
        reject(err)
      }
    })
  })
}
