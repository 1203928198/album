import baseUrl from '@/utils/BaseUrl'
import {moveURL} from "../utils/BaseUrl";

// 确保 baseUrl 始终是原始 string，避免主项目拦截器 startsWith 报错
const _base = String(baseUrl || '')
const _moveUrl = String(moveURL || '')

/** WebSocket 基础地址，http(s) → ws(s) */
export function getWsBaseUrl() {
	return _moveUrl.replace(/^http/, 'ws')
}

function baseHttp(options) {
	return new Promise((resolve, reject) => {
		uni.request({
			url: _base + String(options.url),
			method: options.method || 'GET',
			data: options.data,
			header: {
				'Content-Type': 'application/json',
				'Authorization': uni.getStorageSync('token') || '',
				...options.header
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
function http(options) {
	return new Promise((resolve, reject) => {
		uni.request({
			url: _moveUrl + String(options.url),
			method: options.method || 'GET',
			data: options.data,
			timeout: options.timeout,
			header: {
				'Content-Type': 'application/json',
				'Authorization': uni.getStorageSync('token') || '',
				...options.header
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
 * 解析商家链接，获取 albumId
 * @param {string} url 商家店铺链接
 * @returns {Promise<{success, code, message, data: string}>}
 */
export function resolveStore(url) {
	return http({
		url: `/move/resolve-store?url=${encodeURIComponent(url)}`,
		method: 'GET'
	})
}

/**
 * 解析店铺信息，获取 albumId、店铺名称、店铺头像
 * @param {string} url 商家店铺链接
 * @returns {Promise<{success, code, message, data: {albumId: string, storeName: string, storeAvatar: string}}>}
 */
export function resolveStoreInfo(url) {
	return http({
		url: `/move/resolve-store-info?url=${encodeURIComponent(url)}`,
		method: 'GET'
	})
}

/**
 * 获取商品列表1
 * @param {string} albumId
 * @param {object} query
 * @param {'all'|'new'} query.listType 商品列表类型
 * @param {number|null} query.cursor 翻页游标
 * @param {number|null} query.tagId 分类标签ID（可选，有则只返回该分类下商品）
 * @param {string} query.title 商品标题模糊搜索
 * @param {string} query.startDate 开始时间
 * @param {string} query.endDate 结束时间
 * @returns {Promise<{success, code, message, data: {
 *   items?: Array,
 *   data?: Array,
 *   total?: number,
 *   listType?: string,
 *   listTypeLabel?: string,
 *   displayedCount?: number,
 *   currentPageCount?: number,
 *   newTotal?: number,
 *   allTotal?: number,
 *   nextCursor?: number|null,
 *   isLoadMore?: boolean
 * }}>}
 */
export function getProducts(albumId, query = {}) {
	let params = `albumId=${albumId}`
	const {
		listType,
		cursor,
		tagId,
		title,
		startDate,
		endDate,
		migratedOnly,
		page
	} = query || {}
	if (listType) params += `&listType=${encodeURIComponent(listType)}`
	if (cursor) params += `&cursor=${cursor}`
	if (tagId) params += `&tagId=${tagId}`
	if (title) params += `&title=${encodeURIComponent(title)}`
	if (startDate) params += `&startDate=${encodeURIComponent(startDate)}`
	if (endDate) params += `&endDate=${encodeURIComponent(endDate)}`
	if (migratedOnly === 'migrated') {
		params += `&migratedOnly=true`
	} else if (migratedOnly === 'notMigrated') {
		params += `&migratedOnly=false`
	}
	if (page) params += `&page=${page}`
	return http({
		url: `/move/products?${params}`,
		method: 'GET'
	})
}

/**
 * 获取分类标签
 * @param {string} albumId
 * @returns {Promise<{success, code, message, data: {tags, groups}}>}
 */
export function getTags(albumId) {
	return http({
		url: `/move/tags?albumId=${albumId}`,
		method: 'GET'
	})
}

/**
 * 获取用户自定义分类树
 * @param {number|string} userId
 * @returns {Promise<{success, code, message, data: Array}>}
 */
export function getCategoryTree(userId) {
	return baseHttp({
		url: `/product/category/${userId}/tree`,
		method: 'GET'
	})
}

/** 读取单次搬家大批次提交提示配置。 */
export function getSingleMovePromptConfig() {
	return http({
		url: '/move/single-move-prompt-config',
		method: 'GET',
		timeout: 5000
	})
}

/**
 * 启动搬家任务
 * @param {object} payload MoveRequest: { sessionId, userId, albumId, products, categories, priceConfig }
 * @returns {Promise<{success, code, message, data: string}>}
 */
export function startMove(payload) {
	return http({
		url: '/move/move',
		method: 'POST',
		data: payload
	})
}
/**
 * 一键搬家登记
 * @param {object} payload moveRequest: { sessionId, userId, albumId, products, categories, priceConfig }
 * @returns {Promise<{success, code, message, data: string}>}
 */
export function oneKeyMove(payload) {
	return http({
		url: '/move-batch/one-key-move',
		method: 'POST',
		data: payload
	})
}
/**
 * 自动搬家登记
 * @param {object} payload moveRequest: { sessionId, userId, albumId, products, categories, priceConfig }
 * @returns {Promise<{success, code, message, data: string}>}
 */
export function autoMove(payload) {
	return http({
		url: '/move-batch/auto-move',
		method: 'POST',
		data: payload
	})
}
/**
 * 获取用户任务信息
 * @param {number|string} userId {string} resourceUrl
 * @returns {Promise<{success, code, message, data: Object}>}
 */
export function queryTask(userId, resourceUrl) {
	return http({
		url: `/move-batch/query-task/${userId}?resourceUrl=${encodeURIComponent(resourceUrl || '')}`,
		method: 'GET',
		
	})
}
/**
 * 终止用户一键搬家任务
 * @param {number|string} userId {string} resourceUrl
 * @returns {Promise<{success, code, message, data: Object}>}
 */
export function stopTask(userId, resourceUrl,oprType) {
	const taskType = oprType || '2'
	return http({
		url: `/move-batch/stop-task/${userId}?resourceUrl=${encodeURIComponent(resourceUrl || '')}&oprType=${taskType}`,
		method: 'GET',
		
	})
}

/**
 * 一键搬家配置保存
 * @param {object} payload moveRequest: { sessionId, userId, albumId, products, categories, priceConfig }
 * @returns {Promise<{success, code, message, data: string}>}
 */
export function saveConfigApi(payload) {
	return http({
		url: '/move-batch/save-config',
		method: 'POST',
		data: payload
	})
}
/**
 * 查询搬家配置
 * @param {number|string} userId {string} resourceUrl
 * @returns {Promise<{success, code, message, data: Object}>}
 */
export function queryConfigApi(userId, resourceUrl) {
	return http({
		url: `/move-batch/query-config/${userId}?resourceUrl=${encodeURIComponent(resourceUrl || '')}`,
		method: 'GET',
		
	})
}
/**
 * 删除搬家配置
 * @param {number|string} userId {string} resourceUrl
 * @returns {Promise<{success, code, message, data: Object}>}
 */
export function deleteConfigApi(userId, resourceUrl) {
	return http({
		url: `/move-batch/delete-config/${userId}?resourceUrl=${encodeURIComponent(resourceUrl || '')}`,
		method: 'GET',
		
	})
}

/**
 * 查询搬家配置
 * @param {number|string} userId {string} resourceUrl
 * @returns {Promise<{success, code, message, data: Object}>}
 */
export function queryUrlList(userId, resourceUrl) {
	return http({
		url: `/move-batch/queryUrlList/${userId}`,
		method: 'GET',
		
	})
}

export function queueConfigApi() {
	return http({
		url: '/move-batch/queue-config',
		method: 'GET'
	})
}
/**
 * 查询最近完成的一键搬家记录
 * @param {number|string} userId
 * @param {string} resourceUrl
 * @returns {Promise<{success, code, message, data: Object}>}
 */
export function queryLatestCompletedTask(userId, resourceUrl) {
	return http({
		url: `/move-batch/latest-completed-task/${userId}?resourceUrl=${encodeURIComponent(resourceUrl || '')}`,
		method: 'GET'
	})
}

/**
 * 查询单次搬家进度（兜底轮询，WebSocket 断线恢复用）
 * @param {number|string} userId
 * @param {string} resourceUrl
 * @returns {Promise<{success, code, message, data: {current: number, total: number}}>}
 */
export function querySingleMoveProgress(userId, resourceUrl) {
	return http({
		url: `/move/progress?userId=${userId}&resourceUrl=${encodeURIComponent(resourceUrl || '')}`,
		method: 'GET'
	})
}

/**
 * 查询上次单次搬家完成时间
 * @param {string} resourceUrl 当前来源店铺地址
 * @returns {Promise<{success, code, message, data: {hasLastDone: boolean, lastDoneTime: string, lastDoneCount: number, resourceUrl: string}}>}
 */
export function querySingleMoveLastDone(resourceUrl = '') {
	return http({
		url: `/move/last-done?resourceUrl=${encodeURIComponent(resourceUrl || '')}`,
		method: 'GET'
	})
}

export function getMoveNotificationTemplate() {
  return baseHttp({ url: '/move-notification/template' })
}
