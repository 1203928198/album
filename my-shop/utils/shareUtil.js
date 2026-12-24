/**
 * 分享工具函数
 * 为分享路径自动追加推荐人参数 fx_user_id
 */

import env from '@/config/env.js'
import { normalizeImageUrl } from '@/utils/imageUrl.js'
import { uploadUrl } from '@/utils/BaseUrl.js'
import { download } from '@/utils/http.js'
import { getShareConfig, getShareTitle } from '@/utils/shareConfig.js'

/**
 * 商品分享卡片默认封面。
 * 商品无图（imageList 为空）时用它生成微信小程序卡片，避免 uni.share 收到空 imageUrl 直接失败。
 *
 * 【2026-10-26 变更】原值 '/static/share.jpg'（112×96 的绿色 "SHARE" 图标，2.1KB）。
 * 微信小程序卡片封面按 5:4 铺满展示，用该图标会被拉伸得明显模糊——
 * 需求「APP微信小分享：商品无图片时，使用默认图生成小程序卡片」虽然"不失败"，
 * 但观感不达标。现改为同目录新增的 '/static/share-cover.jpg'（500×400，约 8.7KB，
 * 品牌蓝渐变 + 图片图标），比例与清晰度符合卡片要求。
 *
 * 影响面：仅本常量与 ProductSharePanel.prepareShareData() 的兜底同步切换；
 * 其余直接写死 '/static/share.jpg' 的小程序端分享兜底保持原样（它们不是 App 小分享链路，
 * 且那个旧图标在小程序卡片里同样能用，先不动以缩小回归面）。
 *
 * 替换设计稿时：把新图按 5:4（≥500×400）覆盖 static/share-cover.jpg 即可，无需改代码。
 */
export const DEFAULT_SHARE_IMAGE = '/static/share-cover.jpg'

/**
 * App 包内静态资源 / 本地临时文件路径特征。
 * 这类地址不能走 normalizeImageUrl（否则会被拼上上传域名变成 404），必须原样交给 uni.share。
 */
const LOCAL_IMAGE_PATH_RE = /^(file|blob|data|wxfile):|^_(doc|www|downloads)\//i

/**
 * 生成图片压缩 URL（URL 层面缩放压缩，不下载不重编码）
 * 支持：本地服务器缩略图接口、腾讯云 COS、阿里云 OSS、xcimg.szwego.com 图片 CDN（imageMogr2）
 * 无法压缩的地址返回原图
 * @param {string|Object} img 图片地址或对象
 * @param {Object} [options]
 * @param {number} [options.width=750] 目标宽度（px）
 * @param {number} [options.quality=80] 压缩质量
 * @returns {string} 压缩后的图片 URL；无法压缩时返回原地址
 */
export function getCompressedImageUrl(img, options = {}) {
	const path = typeof img === 'string'
		? img
		: (img && (img.fileUrl || img.filePath || img.url || img.src || img.path || img.image || img.img || img.thumbUrl || img.coverUrl)) || ''
	// 包内静态资源（/static/...）不能拼上传域名：normalizeImageUrl('/static/share.jpg', uploadUrl)
	// 会得到 https://<上传域名>/static/share.jpg（线上 404），默认分享图必须原样保留。
	if (typeof path === 'string' && /^\/?static\//i.test(path)) {
		return path.startsWith('/') ? path : `/${path}`
	}
	// 本地临时文件（Canvas 导出、相册选择等）同样不能拼上传域名，原样返回。
	if (typeof path === 'string' && LOCAL_IMAGE_PATH_RE.test(path)) {
		return path
	}
	const url = path ? normalizeImageUrl(path, uploadUrl) : ''
	if (!url) return ''
	const { width = 750, quality = 80 } = options

	// 本地服务器：原图地址直接用
	// 【2026-10-29 修复｜本地图片（分享/海报）取图 404】
	// 图片地址由图片服务提供（本地是 isc-imgserver 假 CDN:19999，线上是宝塔静态站点），
	// 它只映射了 /api/files/images/，没有 /api/files/thumb/ 这个 location；
	// 把地址改写成缩略图接口会让分享图/海报图全部 404（商品列表图片空白也是同一原因）。
	// 所以这里不再改写为缩略图，直接返回原图；等部署环境补齐 thumb 转发后再恢复。
	if (url.includes('/api/files/')) {
		return url
	}

	// 非 http 地址（本地临时文件）无法压缩
	if (!/^https?:\/\//i.test(url)) return url

	// 腾讯云 COS / xcimg.szwego.com 图片 CDN：imageMogr2 参数
	const cleanUrl = url.split('?')[0]
	if (
		cleanUrl.includes('.myqcloud.com/') ||
		cleanUrl.includes('.cos.') ||
		cleanUrl.includes('xcimg.szwego.com')
	) {
		return cleanUrl + `?imageMogr2/thumbnail/${width}x/format/jpg/quality/${quality}`
	}

	// 阿里云 OSS
	const base = url.split('x-oss-process=')[0]
	const connector = base.includes('?') ? '&' : '?'
	return `${base}${connector}x-oss-process=image/resize,w_${width},quality,q_${quality}`
}
/**
 * 提取分享图片的原始路径（字符串原样返回，对象按优先级取字段）
 */
function extractRawImagePath(image) {
	return typeof image === 'string'
		? image
		: (image && (image.fileUrl || image.filePath || image.url || image.src || image.path || image.image || image.img || image.thumbUrl || image.coverUrl)) || ''
}

/**
 * 统一解析分享卡片封面地址。
 *
 * 输入可能是字符串、商品 imageList 里的媒体对象，或空值：
 * - 字符串：直接使用；
 * - 对象：依次取 fileUrl/filePath/url/src/path/image/img/thumbUrl/coverUrl；
 * - /static/...：保持包内静态路径，不能拼上传域名；
 * - 本地临时文件：原样返回，避免被拼成上传域名；
 * - 其他地址：交给 getCompressedImageUrl 做 URL 层压缩；
 * - 全部为空：返回默认分享图，保证 uni.share 的 imageUrl 不为空。
 *
 * @param {string|Object} image 原始图片地址或商品媒体对象
 * @param {string} [fallback=DEFAULT_SHARE_IMAGE] 兜底图片地址
 * @returns {string} 可直接传给 uni.share 的图片地址
 */
export function resolveShareImageUrl(image, fallback = DEFAULT_SHARE_IMAGE) {
	const path = extractRawImagePath(image) ? String(extractRawImagePath(image)).trim() : ''
	if (!path) return fallback
	if (/^\/?static\//i.test(path)) {
		return path.startsWith('/') ? path : `/${path}`
	}
	if (LOCAL_IMAGE_PATH_RE.test(path)) return path
	return getCompressedImageUrl(path) || fallback
}


/**
 * 通过页面内隐藏 canvas 对图片做 cover 居中裁剪（截取中间部分）
 * 仅 App 端使用（小程序卡片分享只在 App 运行；App 不支持 uni.createOffscreenCanvas）
 * @param {string} filePath 本地图片路径
 * @param {object} options
 * @param {string} options.canvasId - 隐藏 canvas 的 canvas-id
 * @param {object} options.component - 拥有该 canvas 的组件实例（this）
 * @param {number} [options.ratio=5/4] - 目标宽高比（宽/高），默认 5:4
 * @param {number} [options.outputWidth=800] - 输出宽度（px），默认 800×640 保证高清
 * @returns {Promise<string>} 裁剪后的临时文件路径
 */
function cropCoverToRatio(filePath, options = {}) {
	const {
		canvasId,
		component,
		ratio = 5 / 4,
		outputWidth = 800
	} = options
	const outputHeight = Math.max(1, Math.round(outputWidth / ratio))
	return new Promise((resolve, reject) => {
		uni.getImageInfo({
			src: filePath,
			success: (info) => {
				const srcW = info.width || 0
				const srcH = info.height || 0
				if (!srcW || !srcH) {
					reject(new Error('无法读取图片尺寸'))
					return
				}
				// cover 模式：等比缩放使图片铺满目标比例，再从中间裁剪
				let sw, sh
				if (srcW / srcH >= ratio) {
					sh = srcH
					sw = Math.round(srcH * ratio)
				} else {
					sw = srcW
					sh = Math.round(srcW / ratio)
				}
				const sx = Math.round((srcW - sw) / 2)
				const sy = Math.round((srcH - sh) / 2)
				const ctx = uni.createCanvasContext(canvasId, component)
				ctx.clearRect(0, 0, outputWidth, outputHeight)
				ctx.drawImage(filePath, sx, sy, sw, sh, 0, 0, outputWidth, outputHeight)
				ctx.draw(false, () => {
					setTimeout(() => {
						uni.canvasToTempFilePath({
							canvasId,
							x: 0,
							y: 0,
							width: outputWidth,
							height: outputHeight,
							destWidth: outputWidth,
							destHeight: outputHeight,
							fileType: 'jpg',
							quality: 0.92,
							success: (res) => resolve(res.tempFilePath),
							fail: reject
						}, component)
					}, 80)
				})
			},
			fail: reject
		})
	})
}

/**
 * App 端分享小程序卡片给微信好友
 * 分享前会对缩略图做 URL 层压缩（本地服务器缩略图 / COS / OSS / xcimg.szwego.com），
 * 并下载缓存到本地临时文件，再交给微信分享，减小卡片体积、提升稳定性
 * @param {object} options
 * @param {string} options.title - 分享卡片标题
 * @param {string} options.summary - 分享描述
 * @param {string} options.imageUrl - 分享缩略图地址
 * @param {string} options.path - 小程序页面路径（可带前导/）
 * @param {object} [options.coverCrop] - 封面居中裁剪配置 { ratio, outputWidth, canvasId, component }
 *   App 端通过页面内隐藏 canvas 按目标比例（默认 5:4）cover 居中裁剪缩略图
 * @param {function} [options.onSuccess] - 成功回调
 * @param {function} [options.onFail] - 失败回调
 * @param {function} [options.onComplete] - 完成回调（无论成败）
 * @returns {Promise<void>}
 */
export async function shareMiniProgramToWeChatFriend({
	title,
	summary,
	imageUrl,
	path,
	coverCrop,
	onSuccess,
	onFail,
	onComplete
}) {
	// #ifdef APP-PLUS || APP
	const miniProgramConfig = env.wechatMiniProgram || {}
	// - SDK 参数以管理端配置优先（页面已预取），env 仅作兜底
	const sdkConfig = getShareConfig()
	const miniProgramOriginalId = sdkConfig.miniProgramOriginalId || miniProgramConfig.originalId || ''
	if (!miniProgramOriginalId) {
		console.error('[shareMiniProgramToWeChatFriend] 未配置微信小程序原始ID（gh_xxx），请在 config/env.js 中设置 env.wechatMiniProgram.originalId')
		uni.showToast({ title: '请先配置小程序原始ID', icon: 'none' })
		return Promise.reject(new Error('未配置小程序原始ID'))
	}
	const shareTitle = title || getShareTitle({ fallbackTitle: '' })
	const shareSummary = summary || sdkConfig.summary || ''
	const sharePath = path || sdkConfig.defaultPath || '/pages/index/index'

	// 1. 统一解析封面：支持商品媒体对象/字符串；商品无图时回落到默认分享图，
	//    避免 imageUrl 为空导致微信小程序卡片分享失败（需求：无图也要能生成卡片）。
	const rawImagePath = String(extractRawImagePath(imageUrl) || '').trim()
	let shareImageUrl = resolveShareImageUrl(imageUrl)

	// 2. 下载缓存到本地临时文件，微信读取本地文件更稳定。
	//    压缩地址下载失败（如环境未部署缩略图接口返回 400）时回退原始地址兜底，
	//    不能把打不开的压缩地址直接传给微信（卡片会裂图）。
	if (/^https?:\/\//i.test(shareImageUrl)) {
		let cached = ''
		try {
			const res = await download(shareImageUrl)
			if (res && res.success && res.tempFilePath) cached = res.tempFilePath
		} catch (e) {
			console.warn('[shareMiniProgramToWeChatFriend] 压缩缩略图下载失败，尝试原始地址兜底:', e)
		}
		if (!cached && rawImagePath && rawImagePath !== shareImageUrl && /^https?:\/\//i.test(rawImagePath)) {
			try {
				const res = await download(rawImagePath)
				if (res && res.success && res.tempFilePath) {
					cached = res.tempFilePath
					shareImageUrl = rawImagePath
				}
			} catch (e) {
				console.warn('[shareMiniProgramToWeChatFriend] 原始缩略图下载也失败，使用远程地址分享:', e)
			}
			if (!cached) shareImageUrl = rawImagePath
		}
		if (cached) shareImageUrl = cached
	}

	// 3. App 包内静态图（默认图 /static/share.jpg）先转成本地文件路径：
	//    uni.share 在部分 App 基座下不能直接读取 /static/...，转成本地路径更稳。
	if (/^\/?static\//i.test(shareImageUrl)) {
		try {
			const imageInfo = await new Promise((resolve, reject) => {
				uni.getImageInfo({
					src: shareImageUrl,
					success: resolve,
					fail: reject
				})
			})
			if (imageInfo && imageInfo.path) shareImageUrl = imageInfo.path
		} catch (e) {
			console.warn('[shareMiniProgramToWeChatFriend] 默认图转本地路径失败，继续使用静态路径:', e)
		}
	}

	// 4. 可选：按目标比例 cover 居中裁剪封面（默认 5:4），截取图片中间部分
	if (coverCrop && coverCrop.canvasId && coverCrop.component) {
		try {
			const croppedPath = await cropCoverToRatio(shareImageUrl, coverCrop)
			if (croppedPath) shareImageUrl = croppedPath
		} catch (e) {
			console.warn('[shareMiniProgramToWeChatFriend] 封面居中裁剪失败，使用原缩略图:', e)
		}
	}

	console.log('[shareMiniProgramToWeChatFriend] 分享参数:', {
		title: shareTitle,
		summary: shareSummary,
		imageUrl: shareImageUrl,
		path: sharePath,
		miniProgramOriginalId,
		miniProgramConfig
	})

	uni.showLoading({ title: '正在分享...', mask: true })
	let settled = false
	// 超时兜底：微信回调丢失时强制关闭 loading，避免动画无法停止
	let shareTimer = null
	const finishLoading = () => {
		if (settled) return
		settled = true
		if (shareTimer) clearTimeout(shareTimer)
		uni.hideLoading()
		if (typeof onComplete === 'function') onComplete()
	}
	shareTimer = setTimeout(() => {
		finishLoading()
	}, 3000)

	return new Promise((resolve, reject) => {
		uni.share({
			provider: 'weixin',
			scene: 'WXSceneSession',
			type: 5,
			title: shareTitle,
			summary: shareSummary,
			imageUrl: shareImageUrl,
			miniProgram: {
				id: miniProgramOriginalId,
				path: sharePath.replace(/^\//, ''),
				type: Number(miniProgramConfig.launchType ?? 0),
				webUrl: miniProgramConfig.webUrl
			},
			success: () => {
				finishLoading()
				setTimeout(() => {
					uni.showToast({ title: '已分享给好友', icon: 'none' })
				}, 1000)
				if (typeof onSuccess === 'function') onSuccess()
				resolve()
			},
			fail: (err) => {
				finishLoading()
				console.error('[shareMiniProgramToWeChatFriend] 分享失败:', err)
				uni.showToast({ title: '分享失败或已取消', icon: 'none' })
				if (typeof onFail === 'function') onFail(err)
				reject(err)
			},
			complete: () => {
				finishLoading()
			}
		})
	})
	// #endif

	// #ifndef APP-PLUS || APP
	uni.showToast({ title: '请在 App 端使用该分享', icon: 'none' })
	return Promise.reject(new Error('非 App 平台不支持分享小程序卡片'))
	// #endif
}

/**
 * 获取当前登录用户ID
 */
function getCurrentUserId() {
	return uni.getStorageSync('id') || ''
}

/**
 * 给分享路径追加 fx_user_id 参数
 * @param {string} path - 原始分享路径，如 '/pages/index/index' 或 '/subpages/shop/productDetail/productDetail?id=123'
 * @returns {string} 追加了 fx_user_id 的路径
 */
export function appendFxUserId(path) {
	const userId = getCurrentUserId()
	if (!userId) return path
	if (!path) return path
	// 已经包含 fx_user_id 则不重复追加
	if (path.includes('fx_user_id=')) return path
	const separator = path.includes('?') ? '&' : '?'
	return `${path}${separator}fx_user_id=${userId}`
}

/**
 * 给朋友圈分享的 query 追加 fx_user_id 参数
 * @param {string} query - 原始 query 字符串，如 'id=123'
 * @returns {string} 追加了 fx_user_id 的 query
 */
export function appendFxUserIdToQuery(query) {
	const userId = getCurrentUserId()
	if (!userId) return query || ''
	if (query && query.includes('fx_user_id=')) return query
	if (!query) return `fx_user_id=${userId}`
	return `${query}&fx_user_id=${userId}`
}

/**
 * 给分享路径追加 ref（推荐码）参数
 * 优先使用缓存的推荐码，如果没有则回退到 fx_user_id
 * @param {string} path - 原始分享路径
 * @returns {string} 追加了 ref 的路径
 */
export function appendRefCode(path) {
	const refCode = uni.getStorageSync('my_referral_code')
	if (!refCode) return appendFxUserId(path)
	if (!path) return path
	if (path.includes('ref=')) return path
	const separator = path.includes('?') ? '&' : '?'
	return `${path}${separator}ref=${refCode}`
}

/**
 * 从 App 启动/显示参数中提取并保存 fx_user_id 和 ref（推荐码）
 * @param {object} options - onLaunch/onShow 的 options 参数
 */
export function captureFxUserId(options) {
	if (!options) return
	// 直接从 query 参数获取
	const query = options.query || options
	if (query.fx_user_id) {
		console.log('收到推荐人ID:', query.fx_user_id)
		uni.setStorageSync('fx_user_id', query.fx_user_id)
	}
	// 捕获推荐码
	if (query.ref) {
		console.log('收到推荐码:', query.ref)
		uni.setStorageSync('referral_code', query.ref)
	}
	// 从 scene 参数解析（扫码进入）
	if (query.scene) {
		try {
			const scene = decodeURIComponent(query.scene)
			const params = {}
			scene.split('&').forEach(item => {
				const [key, value] = item.split('=')
				if (key && value) {
					params[key] = value
				}
			})
			if (params.fx_user_id) {
				console.log('从scene解析到推荐人ID:', params.fx_user_id)
				uni.setStorageSync('fx_user_id', params.fx_user_id)
			}
			if (params.ref) {
				console.log('从scene解析到推荐码:', params.ref)
				uni.setStorageSync('referral_code', params.ref)
			}
		} catch (e) {
			console.error('解析scene参数失败', e)
		}
	}
}
