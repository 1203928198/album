import { get } from './http.js'

export const getCurrentUserId = () => {
	let currentUserId = uni.getStorageSync('id')
	if (!currentUserId || currentUserId === 'null' || currentUserId === 'undefined') {
		currentUserId = uni.getStorageSync('userId')
	}
	if (!currentUserId || currentUserId === 'null' || currentUserId === 'undefined') {
		const userInfo = uni.getStorageSync('userInfo')
		currentUserId = userInfo && (userInfo.userId || userInfo.id)
	}
	if (!currentUserId || currentUserId === 'null' || currentUserId === 'undefined') return ''
	return currentUserId
}

export const generateSessionId = (userId1, userId2) => {
	const id1 = parseInt(userId1)
	const id2 = parseInt(userId2)
	if (isNaN(id1) || isNaN(id2)) return `S0_0`
	const minId = Math.min(id1, id2)
	const maxId = Math.max(id1, id2)
	return `S${minId}_${maxId}`
}

export const openChatWithUser = ({ toUserId, title = '店主', currentUserId } = {}) => {
	const fromUserId = currentUserId || getCurrentUserId()
	if (!fromUserId) {
		uni.showToast({
			title: '请先登录',
			icon: 'none'
		})
		return false
	}
	if (!toUserId) {
		uni.showToast({
			title: '无法获取用户信息',
			icon: 'none'
		})
		return false
	}
	if (String(fromUserId) === String(toUserId)) {
		uni.showToast({
			title: '不能和自己聊天',
			icon: 'none'
		})
		return false
	}

	const sessionId = generateSessionId(fromUserId, toUserId)
	uni.navigateTo({
		url: `/subpages/mailbox/messageDetail?sessionId=${sessionId}&title=${encodeURIComponent(title)}&toUserId=${toUserId}`,
		fail: () => {
			uni.showToast({
				title: '跳转失败，请重试',
				icon: 'none'
			})
		}
	})
	return true
}



export const openChatWithUserWithProductInfo = ({ toUserId, title = '店主', currentUserId, productId, productImg, productName, productPrice } = {}) => {
	const fromUserId = currentUserId || getCurrentUserId()
	if (!fromUserId) {
		uni.showToast({
			title: '请先登录',
			icon: 'none'
		})
		return false
	}
	if (!toUserId) {
		uni.showToast({
			title: '无法获取用户信息',
			icon: 'none'
		})
		return false
	}
	if (String(fromUserId) === String(toUserId)) {
		uni.showToast({
			title: '不能和自己聊天',
			icon: 'none'
		})
		return false
	}

	const sessionId = generateSessionId(fromUserId, toUserId)
	// 商品信息**不再走 URL 参数**：小程序对页面路径长度有限制，商品名（列表页取的是
	// description，可能是很长的一段文案）经 encodeURIComponent 后会把 URL 撑爆，
	// 结果参数被丢掉/截断 —— 表现就是聊天页收到"名称为空 + 图片空白"的残缺卡片。
	// 改为进页面之前把商品存到 storage，聊天页读取后立即清除（见 messageDetail.initPage）。
	stashPendingProductCard({
		toUserId,
		product: { productId, productImg, productName, productPrice }
	})
	// 只保留短参数；同时兼容"调用方自己想拼参数"的场景
	const url = `/subpages/mailbox/messageDetail?sessionId=${sessionId}&title=${encodeURIComponent(title)}&toUserId=${toUserId}`

	uni.navigateTo({
		url: url,
		fail: () => {
			uni.showToast({
				title: '跳转失败，请重试',
				icon: 'none'
			})
		}
	})
	return true
}

/** 待发送商品卡片的 storage 键（一次性交接：写入后由聊天页读取并清除） */
export const PENDING_PRODUCT_CARD_KEY = '__pending_product_card__'

/** 交接有效期（毫秒）：超时视为过期，避免用户从别处进聊天页时误发一张旧卡片 */
const PENDING_PRODUCT_CARD_TTL = 2 * 60 * 1000

/**
 * 把「要点联系人的那个商品」暂存起来，供聊天页取出。
 * @returns {boolean} 是否写入成功
 */
export const stashPendingProductCard = ({ toUserId, product } = {}) => {
	if (!product) return false
	const hasContent = !!(product.productName || product.productImg || product.productId)
	if (!hasContent) return false
	try {
		uni.setStorageSync(PENDING_PRODUCT_CARD_KEY, {
			toUserId: toUserId === undefined || toUserId === null ? '' : String(toUserId),
			product: {
				productId: product.productId || '',
				productImg: product.productImg || '',
				productName: product.productName || '',
				productPrice: product.productPrice || ''
			},
			at: Date.now()
		})
		return true
	} catch (e) {
		console.warn('暂存待发送商品卡片失败:', e)
		return false
	}
}

/**
 * 取出待发送的商品卡片（一次性）。
 * @param {string|number} toUserId 当前会话对方用户ID：对不上则不取，避免串会话
 * @returns {{productId:string, productImg:string, productName:string, productPrice:string}|null}
 */
export const consumePendingProductCard = (toUserId) => {
	let record = null
	try {
		record = uni.getStorageSync(PENDING_PRODUCT_CARD_KEY)
	} catch (e) {
		return null
	}
	try {
		uni.removeStorageSync(PENDING_PRODUCT_CARD_KEY)
	} catch (e) {}
	if (!record || typeof record !== 'object' || !record.product) return null
	const ts = Number(record.at || 0)
	if (ts && Date.now() - ts > PENDING_PRODUCT_CARD_TTL) return null
	const expect = toUserId === undefined || toUserId === null ? '' : String(toUserId)
	if (record.toUserId && expect && record.toUserId !== expect) return null
	return record.product
}





export const fetchContactProfile = async (userId) => {
	if (!userId) return null
	const result = await get(`/user/profile/${userId}`, {}, { showLoading: false })
	if (!result || !result.success) {
		throw new Error(result?.message || '获取用户信息失败')
	}
	const data = result.data || {}
	// 统一 QQ 号字段：后端可能返回 qqNumber 或 qq
	if (data.qqNumber === undefined && data.qq !== undefined) {
		data.qqNumber = data.qq
	}
	return data
}
