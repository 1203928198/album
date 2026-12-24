/**
 * PosterCanvas 组件内海报服务统一入口
 * 统一导出商品分享海报生成所需的服务、工具与 canvas 绘制方法。
 */
import { createProductPoster as createProductPosterCore } from './posterService.js'
import { uploadUrl } from '@/utils/BaseUrl.js'

// 海报主服务
export { preparePosterImages } from './posterService.js'
// 【2026-10-30 新增｜大微信分享秒级响应】把「本次海报要下载哪些图」的纯计算抽出来，
// 分享面板预取时用它算出与生成时完全一致的主图 URL 列表（详见 posterService 注释）。
export { resolvePosterImageUrls } from './posterService.js'

// 海报资源缓存与预取（内存 TTL 缓存 + 并发去重 + 面板打开预取）
export {
	cachedDownloadImage,
	cachedLoadImageWithInfo,
	cachedLoadImagesWithInfo,
	cachedLoadUserInfo,
	cachedGenerateShopQrCode,
	preloadPosterAssets,
	clearPosterCache,
	getPosterCacheStats
} from './posterCache.js'

// 小程序码服务
export { generateShopQrCode } from './qrCodeService.js'

// 用户信息相关
export {
	loadUserInfo,
	getUserInfo,
	resolveNickname,
	resolveAvatarUrl,
	getShopShareLink,
	getProductShareText
} from './userService.js'

// 图片加载与 base64 处理
export {
	getImageInfo,
	convertDataUrlToFilePath,
	downloadImage,
	loadImagesWithInfo
} from './imageLoader.js'

// canvas 绘制工具
export {
	drawText,
	drawRoundRect,
	drawRoundImage,
	drawRoundImageCover,
	drawRoundImageContain,
	drawImageCover,
	drawPuzzleRoundImage,
	getPuzzleLayout
} from './canvasUtils.js'

// 图片/视频列表解析
export {
	parseSpecList,
	getImageUrl,
	getListThumbUrl,
	isVideoUrl,
	generateVideoCoverUrl,
	praseImageListToObjList
} from './shareUtils.js'

/**
 * 创建商品分享海报（高层封装）
 * 自动注入 $get/$post/$store、uploadUrl、userId，并处理画布尺寸重置。
 *
 * 【2026-10-30 性能优化｜大微信分享秒级响应】
 * 改动前这里会先把画布重置成 750×1200 并 $nextTick，随后 PosterCanvas.generate 里还会再做一次同样的重置，
 * 等于每张海报多跑了一轮「改尺寸 + 等 resize 传感器同步」（H5 上每次最多多等 400ms）。
 * 现在只保留 PosterCanvas 侧的一次尺寸同步：版式确定后 onSizeChange(W, H) 会直接把画布调到最终尺寸。
 *
 * @param {Object} params
 * @param {Object} params.product 商品对象
 * @param {Object} [params.options] { miniCode?: boolean, withLink?: boolean, puzzle?: boolean, selectedImages?: Array }
 * @param {VueComponent} params.component 调用方组件实例
 * @param {string} [params.canvasId='posterCanvas'] canvas-id
 * @param {Function} [params.onSizeChange] 画布尺寸变化回调 async (width, height) => void
 * @returns {Promise<string>} 海报临时文件路径
 */
export async function createProductPoster(params) {
	const {
		product,
		options = {},
		component,
		canvasId = 'posterCanvas',
		onSizeChange
	} = params || {}

	if (!product) {
		throw new Error('商品信息不完整')
	}

	const ctx = component || {}
	const httpGet = typeof ctx.$get === 'function' ? ctx.$get.bind(ctx) : null
	const httpPost = typeof ctx.$post === 'function' ? ctx.$post.bind(ctx) : null
	const store = ctx.$store || null
	const userId = uni.getStorageSync('id') || ''

	return createProductPosterCore({
		product,
		options,
		httpGet,
		httpPost,
		uploadUrl,
		userId,
		store,
		canvasId,
		component,
		onSizeChange: async (width, height) => {
			if (typeof onSizeChange === 'function') {
				await onSizeChange(width, height)
			}
			if (typeof ctx.$nextTick === 'function') {
				await ctx.$nextTick()
			}
		}
	})
}
