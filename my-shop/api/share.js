/**
 * 分享相关 API
 */
import { get, post } from '@/utils/http.js'

/**
 * 上报商品分享成功
 * @param {string|number} productId 商品 ID
 * @param {string} [shareTarget] 分享渠道：WECHAT(微信好友，默认) | MOMENTS(朋友圈)
 * @returns {Promise<void>}
 */
export async function reportProductShare(productId, shareTarget) {
	if (!productId) return
	try {
		const url = shareTarget
			? `/product/${productId}/share?shareTarget=${encodeURIComponent(shareTarget)}`
			: `/product/${productId}/share`
		const res = await post(url, {}, { showLoading: false, showError: false })
		console.log('[api/share] 上报商品分享成功:', productId, shareTarget || 'WECHAT', res)
	} catch (e) {
		console.warn('[api/share] 上报商品分享失败:', productId, e)
	}
}
/**
 * 生成店铺短链（小程序 Short Link）。
 *
 * <p>【2026-10-31 新增｜需求「修复小程序商品链接跳转聚合页；完善…复制链接能力」】
 * 店铺级调用：不传 productId，后端生成指向店铺页的短链。
 * 原来前端写死 `#小程序://微云潮品批发/…/xxxx` 的地方（如编辑店铺信息页的「我的小程序」卡片）
 * 都应改走本方法——写死的链接不带任何参数、且小程序名称可能与后台不一致，点开只会落到聚合页。</p>
 *
 * @returns {Promise<string>} 短链字符串；失败返回空字符串（调用方给出可读提示）
 */
export async function generateShopShortLink() {
	try {
		const res = await post('/shop/generate-short-link', {}, { showLoading: false, showError: false })
		// 注意：post 返回的是 { success, code, message, data } 包装对象，短链在 data 里
		if (res && res.code === 200 && typeof res.data === 'string' && res.data.trim()) {
			return res.data.trim()
		}
		if (res && res.message) {
			console.warn('[api/share] 生成店铺短链失败:', res.message)
		}
	} catch (e) {
		console.warn('[api/share] 生成店铺短链异常:', e)
	}
	return ''
}

/** 批量生成短链时单次请求的商品数：与后端上限（60）留余量，便于局部失败时只重试一小批 */
const SHORT_LINK_CHUNK_SIZE = 20

/**
 * 批量生成商品短链（批量分享「链接分享」「文案带链接」用）。
 *
 * <p>【2026-10-31 新增｜需求「修复小程序商品链接跳转聚合页；完善分享好友、朋友圈、微信收藏、
 * 复制链接能力」·批量分享路径】</p>
 *
 * <p>为什么要走批量接口：批量分享一次最多勾选 60 个商品，链接必须<b>逐商品</b>生成
 * （落在该商品详情页，而不是店铺聚合页）。逐条调用单条接口会串行请求微信 60 次
 * （每次 200~800ms，且微信侧有频率限制），整批容易超时/被限流；
 * 后端 `/shop/generate-short-links` 会做去重、并发与 Redis 缓存。</p>
 *
 * <p>失败语义：<b>不抛错</b>。某个商品生成失败（已删除、微信超时）只会在返回的 Map 里没有这个 key，
 * 调用方按"该条文案不带链接"降级继续分享，不阻断整批。</p>
 *
 * @param {Array<string|number>} productIds 商品 ID 列表
 * @returns {Promise<Map<string, string>>} key 为字符串商品 ID，value 为短链；失败的条目不存在
 */
export async function generateProductShortLinks(productIds) {
	const result = new Map()
	const ids = (Array.isArray(productIds) ? productIds : [])
		.filter((id) => id !== null && id !== undefined && String(id).trim())
		.map((id) => (typeof id === 'number' ? id : String(id).trim()))
	// 去重：同一商品重复勾选只生成一次（后端也会去重，这里少发一次请求）
	const uniqueIds = Array.from(new Set(ids))
	if (!uniqueIds.length) return result

	for (let i = 0; i < uniqueIds.length; i += SHORT_LINK_CHUNK_SIZE) {
		const chunk = uniqueIds.slice(i, i + SHORT_LINK_CHUNK_SIZE)
		try {
			const res = await post('/shop/generate-short-links', { productIds: chunk }, {
				showLoading: false,
				showError: false
			})
			if (res && res.code === 200 && Array.isArray(res.data)) {
				res.data.forEach((item) => {
					// 后端按商品逐条返回；link 为空的条目（失败）直接跳过，由调用方降级
					if (item && item.productId != null && item.link) {
						result.set(String(item.productId), String(item.link).trim())
					}
				})
			} else if (res && res.message) {
				console.warn('[api/share] 批量生成商品短链失败:', res.message)
			}
		} catch (e) {
			// 某一批失败不影响其它批：继续下一批，缺失的 ID 由调用方按"无链接"处理
			console.warn('[api/share] 批量生成商品短链异常:', e)
		}
	}
	console.log('[api/share] 批量生成商品短链结果:', result.size, '/', uniqueIds.length)
	return result
}

/**
 * 生成商品小程序码
 * @param {Object} params
 * @param {string|number} params.productId 商品 ID
 * @param {string} [params.page] 指定跳转页面（可选），默认由后端决定
 * @returns {Promise<string>} base64 data URL 格式的小程序码，失败时返回空字符串
 */
export async function generateProductQrCode({ productId, page }) {
	if (!productId) return ''
	try {
		const query = {}
		if (page) query.page = page
		const res = await get(`/product/${productId}/qrcode`, query, { showLoading: false, showError: false })
		console.log('[api/share] 生成商品小程序码:', productId, page, res)
		if (res && res.code === 200 && res.data) {
			const raw = String(res.data || '').trim()
			if (raw.startsWith('data:image/')) return raw
			console.warn('[api/share] 后端未返回标准 data URL，已按原值返回:', raw.slice(0, 50))
			if (raw) return raw
		}
	} catch (e) {
		console.warn('[api/share] 生成商品小程序码失败:', productId, page, e)
	}
	return ''
}
