/**
 * 小程序码服务
 * 负责：生成店铺小程序码（优先 referral-qrcode 接口）
 */
import { get, post } from '@/utils/http.js'
import { normalizeImageUrl } from '@/utils/imageUrl.js'
import { convertDataUrlToFilePath } from './imageLoader.js'
import { generateProductQrCode } from '@/api/share.js'

/**
 * 生成小程序码
 * 1. 如果传入 productId，优先调用 /product/{productId}/qrcode 生成商品小程序码
 * 2. 否则回退到店铺二维码逻辑
 * @param {Object} params
 * @param {string} params.uploadUrl 上传地址
 * @param {string|number} params.userId 当前用户 ID（用于 fxUserId）
 * @param {string|number} [params.productId] 商品 ID（可选，传入则生成商品小程序码）
 * @param {string} [params.page] 指定跳转页面（可选，仅在 productId 存在时生效）
 * @returns {Promise<string>} 小程序码 URL 或本地路径
 */
export async function generateShopQrCode({ uploadUrl, userId, productId, page }) {
	try {
		// 商品小程序码：使用专门的商品二维码接口
		if (productId) {
			const productQrBase64 = await generateProductQrCode({ productId, page })

			if (productQrBase64) {
				// 【2026-10-30 变更｜大微信分享秒级响应】
				// base64 落盘改为「按内容寻址命名」（contentAddressed）：
				// 同一商品永远同一路径，不同商品各自一个文件，因此返回的路径可以被 posterCache 缓存，
				// 不会再出现「缓存路径指向别的商品小程序码」的串码问题（详见 imageLoader 的常量说明）。
				const filePath = await convertDataUrlToFilePath(productQrBase64, { contentAddressed: true })
				if (filePath) return filePath
				return normalizeImageUrl(productQrBase64, uploadUrl) || productQrBase64
			}
			console.warn('[qrCodeService] 商品小程序码生成失败，尝试回退到通用二维码')
		}

		// 店铺二维码逻辑
		const pagePath = 'subpages/user/user'
		// 优先使用 referral-qrcode 接口获取已生成的小程序码 URL
		try {
			const referralRes = await get('/commission/referral-qrcode/page', {
				page: pagePath
			}, { showLoading: false })
			if (referralRes && referralRes.code === 200 && referralRes.data && referralRes.data.qrcodeUrl) {
				const url = normalizeImageUrl(referralRes.data.qrcodeUrl, uploadUrl)
				if (url) return url
			}
		} catch (e) {}

		const fxUserId = uni.getStorageSync('id') || userId || ''
		const params = { page: pagePath }
		if (fxUserId) params.fxUserId = fxUserId
		const resBase64 = await post('/shop/generate-qrcode/base64', params, { showLoading: false })
		if (resBase64 && resBase64.data) {
			const raw = String(resBase64.data || '').trim()
			if (raw.startsWith('data:image/')) {
				// 同样按内容寻址落盘（店铺码也是稳定内容，可被缓存）
				const filePath = await convertDataUrlToFilePath(raw, { contentAddressed: true })
				if (filePath) return filePath
			}
			const url = normalizeImageUrl(raw, uploadUrl)
			if (url) return url
			return raw
		}
		const res = await post('/shop/generate-qrcode', params, { showLoading: false })
		if (res && res.data) {
			return normalizeImageUrl(res.data, uploadUrl) || res.data
		}
	} catch (e) {
		console.error('[qrCodeService] 生成小程序码失败:', e)
	}
	return ''
}
