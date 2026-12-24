/**
 * 商品卡片消息（messageType = 5）的编解码。
 *
 * 背景（甲方 50.1-2「好友询价发送商品弹窗」）：
 * 聊天页里的商品卡片弹窗、发送逻辑、卡片渲染其实都写好了，但整条链路断在两头：
 *   1) 商品详情点「询价」进聊天页时没带商品参数，而弹窗的显示条件是
 *      productImg && productName 同时有值 → 弹窗永不出现；
 *      （2026-10-21 起该弹窗已改为「输入框上方的待发送浮窗」，显示条件仍是这两个字段，
 *        但**不再自动发送**，需用户点「发送询价」才发。见 messageDetail.vue）
 *   2) 发送时用的是 messageType=5 + 顶层 productName/productImg 字段，但后端
 *      ChatSendDTO / ChatMessageDTO / chat_message 表都没有这两个字段，且
 *      ChatHttpController 只放行 messageType 1/2/3/4，type=5 直接回「不支持的消息类型」。
 *
 * 这里采用「不改表结构」的落地方案：商品信息以 JSON 放进消息的 content 字段
 * （content 本来就是文本消息的载体，长度足够），收发两端都通过本文件编解码。
 * 好处：Java 侧不需要加列，也就不需要执行任何 DDL 迁移。
 *
 * 兼容性：content 里带固定标记 card:'product'，普通文本消息不会被误判成商品卡片；
 * 解析失败（例如未来换成别的格式）一律返回 null，由调用方回退成普通文本/占位文案。
 */

export const PRODUCT_CARD_TYPE = 'product'

/**
 * 组装商品卡片的 content（发送用）。
 *
 * @param {{productId?: (string|number), productName?: string, productImg?: string}} card
 * @returns {string} 可直接作为消息 content 的 JSON 文本
 */
export const buildProductCardContent = ({ productId = '', productName = '', productImg = '', productPrice = '' } = {}) => {
	return JSON.stringify({
		card: PRODUCT_CARD_TYPE,
		productId: productId === null || productId === undefined ? '' : String(productId),
		productName: productName || '',
		productImg: productImg || '',
		// 展示用价格文本（可能是 "88.00" 这种数字串，也可能是「价格私密」这类文案）
		productPrice: productPrice || ''
	})
}

/**
 * 解析商品卡片的 content。
 *
 * @param {string} content 消息 content
 * @returns {{productId: string, productName: string, productImg: string, productPrice: string}|null} 不是商品卡片则返回 null
 */
export const parseProductCardContent = (content) => {
	if (!content || typeof content !== 'string') return null
	const text = content.trim()
	// 快速排除：商品卡片一定是 JSON 对象（普通文本走这里直接就返回 null 了）
	if (text.charAt(0) !== '{') return null

	let parsed = null
	try {
		parsed = JSON.parse(text)
	} catch (e) {
		return null
	}
	if (!parsed || typeof parsed !== 'object' || parsed.card !== PRODUCT_CARD_TYPE) return null

	return {
		productId: parsed.productId === null || parsed.productId === undefined ? '' : String(parsed.productId),
		productName: parsed.productName || '',
		productImg: parsed.productImg || '',
		// 老消息没有这个字段 → 空串（卡片上就不显示价格行）
		productPrice: parsed.productPrice || ''
	}
}

/**
 * 卡片上的价格展示。
 *
 * 数字串补 `¥` 前缀（与商品列表 `￥{{price}}` 口径一致）；
 * 「价格私密」这类非数字文案原样展示。
 *
 * @param {string} productPrice
 * @returns {string} 空串表示不展示价格行
 */
export const formatProductCardPrice = (productPrice) => {
	const text = productPrice ? String(productPrice).trim() : ''
	if (!text) return ''
	return /^\d/.test(text) ? `¥${text}` : text
}

/**
 * 会话列表里的卡片预览文案。
 *
 * @param {{productName?: string}|null} card
 * @returns {string} 例如「[商品] CD 20FW 提花针织」
 */
export const productCardListText = (card) => {
	const name = card && card.productName ? String(card.productName).trim() : ''
	return name ? `[商品] ${name}` : '[商品]'
}
