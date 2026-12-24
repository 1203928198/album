/**
 * 海报服务
 * 负责：准备海报主图/拼图图片、生成单品/拼图分享海报
 */
import { normalizeImageUrl } from '@/utils/imageUrl.js'
import { praseImageListToObjList, generateVideoCoverUrl } from './shareUtils.js'
import { resolveNickname } from './userService.js'
// 【2026-10-30 性能优化｜需求「优化发布商品大微信分享速度，做到秒级响应」】
// 改动前：图片、用户信息、小程序码分别直接调用 imageLoader.downloadImage / loadImagesWithInfo、
//        userService.loadUserInfo、qrCodeService.generateShopQrCode —— 每次生成海报都重新联网，
//        且三者在 createProductPoster 里是**串行**执行（用户信息 → 商品码 → 主图 → 头像 → VIP 图标），
//        其中商品码还会穿透到微信 getwxacodeunlimit（300~1500ms），整体 2~5 秒。
// 改动后：统一走 posterCache 的缓存加载器（内存 TTL 缓存 + 并发去重），
//        配合 ProductSharePanel 打开面板时的预取，用户点击时多数资源已在本地。
// 预期行为与副作用：海报版式、错误兜底（头像失败用默认图、码失败画灰块）完全不变，
//        唯一差别是同一份资源 10~30 分钟内不会重复联网（见 posterCache 的 TTL 说明）。
import {
	cachedLoadImagesWithInfo,
	cachedLoadImageWithInfo,
	cachedDownloadImage,
	cachedLoadUserInfo,
	cachedGenerateShopQrCode
} from './posterCache.js'
import {
	drawRoundRect,
	drawRoundImage,
	drawRoundImageCover,
	drawRoundImageContain,
	drawPuzzleRoundImage,
	getPuzzleLayout
} from './canvasUtils.js'

/**
 * 导出海报前的「渲染落地」等待时间（毫秒）。
 *
 * 背景：ctx.draw(false, cb) 的回调触发后，画布内容才能被 canvasToTempFilePath 正确取样。
 * 改动前这里写死 500ms（纯图海报 300ms）——即使用户什么都没改，每次分享也固定多等半秒。
 * 缩短到下面两个值后，配合其它优化即可进入「秒级」；这是**唯一需要按真机表现微调的旋钮**：
 * 若个别低端机出现导出空白 / 缺图，把这两个常量调大（例如 300 / 200）即可回退到安全值。
 */
const EXPORT_FLUSH_DELAY_MS = 120
const EXPORT_FLUSH_DELAY_IMAGE_ONLY_MS = 80

/**
 * 是否输出海报生成的分阶段耗时日志。
 * 开发 / 测试环境输出，便于验证「大微信分享」是否真的进入秒级；生产构建时被静态替换为 false。
 */
const POSTER_TIMING_LOG = typeof process !== 'undefined' && process.env && process.env.NODE_ENV !== 'production'

/**
 * 打印某个阶段的耗时（毫秒）。
 * @param {string} stage 阶段名
 * @param {number} startedAt Date.now() 起始时间
 */
function markTiming(stage, startedAt) {
	if (!POSTER_TIMING_LOG) return
	console.info(`[poster][perf] ${stage}: ${Date.now() - startedAt}ms`)
}

/**
 * 将用户在分享面板中勾选的媒体归一化为 {fileUrl, coverUrl, fileType}
 * @param {Array} selectedMediaList 勾选媒体列表（面板 normalizeMediaItem 产物或原始对象）
 * @returns {Array|null}
 */
function normalizeSelectedMedia(selectedMediaList) {
	if (!Array.isArray(selectedMediaList) || selectedMediaList.length === 0) return null
	const list = selectedMediaList
		.map(item => {
			if (!item) return null
			const url = item.fileUrl || item.url || item.src || item.path || ''
			if (!url) return null
			const isVideo = item.fileType === 'video' || item.isVideo === true
				|| /\.(mp4|mov|webm|m4v)(\?|#|$)/i.test(url)
			const coverUrl = isVideo ? (item.coverUrl || generateVideoCoverUrl(url)) : ''
			return { fileUrl: url, coverUrl, fileType: isVideo ? 'video' : 'image' }
		})
		.filter(Boolean)
	return list.length > 0 ? list : null
}

/**
 * 根据主图真实宽高计算海报主图区域高度（自适应，避免被裁剪）
 * 规则：先按原图宽高比铺满可用宽度；再用 minH / maxH 收敛，
 * 防止超长图把海报拉到不可用长度、超宽图把主图压得过扁。
 * 取不到有效尺寸时回退 640，保持与历史固定高度一致。
 * @param {number} mainImgW 主图区域可用宽度
 * @param {Object} image 图片对象 { path, width, height }
 * @param {number} [minH] 主图最小高度
 * @param {number} [maxH] 主图最大高度
 * @returns {number} 主图区域高度（取整）
 */
function resolveMainImageHeight(mainImgW, image, minH = 360, maxH = 1120) {
	const srcW = image && image.width > 0 ? image.width : 0
	const srcH = image && image.height > 0 ? image.height : 0
	if (!srcW || !srcH) return 640
	const natural = Math.round((mainImgW * srcH) / srcW)
	return Math.min(maxH, Math.max(minH, natural))
}

/**
 * 估算单个字符在画布上的宽度（不依赖 canvas 上下文的度量）。
 *
 * 为什么不用 ctx.measureText：海报版式需要**先**确定文案占多高、再据此把主图/二维码整体下移，
 * 而画布要等 onSizeChange 把尺寸同步好之后才能创建上下文（先测后建会拿到旧尺寸）。
 * 因此这里用经验系数估算：
 *   · 中日韩文字/全角符号：约 1 个字宽（fontSize）；
 *   · ASCII / 半角字符：约 0.55 个字宽；
 *   · emoji 与其它符号：按 1 个字宽算（偏保守，宁可提前换行也不溢出画布）。
 * 估算只用于折行，不用于精确排版，误差表现为某行右侧多/少几个像素，不会溢出卡片。
 *
 * @param {string} char 单个字符
 * @param {number} fontSize 字号（px）
 * @returns {number} 估算宽度（px）
 */
function estimateCharWidth(char, fontSize) {
	const code = char.codePointAt(0) || 0
	// 数学粗体/花体等样式化拉丁字母（U+1D400~U+1D7FF）：商家文案里常见（如 𝗙𝗮𝗯𝗿𝗶𝗰），
	// 实际渲染比普通 ASCII 宽一档，按 0.75 字宽估算，避免把一行估得太窄导致文字逼近卡片边缘。
	if (code >= 0x1d400 && code <= 0x1d7ff) return fontSize * 0.75
	// CJK 统一表意文字、日文假名、全角标点、中文标点区段 → 按整字宽
	const isWide = (code >= 0x2e80 && code <= 0x9fff) ||
		(code >= 0xac00 && code <= 0xd7af) ||
		(code >= 0xf900 && code <= 0xfaff) ||
		(code >= 0xfe30 && code <= 0xfe4f) ||
		(code >= 0xff00 && code <= 0xff60) ||
		(code >= 0x1f300 && code <= 0x1faff)
	return isWide ? fontSize : fontSize * 0.55
}

/**
 * 把商品文案（description）整理成海报上方的折行文本。
 *
 * 需求一-5-5：有文案商品要把文案展示在图片上方。商家文案常见形态：
 *   · 多行（换行分隔的卖点，如「面料/设计/细节/信息」分段）；
 *   · 夹杂大量 emoji、全角符号、制表/连续空格。
 * 这里统一做：换行与连续空白压成单个空格 → 按宽度折行 → 超过 maxLines 截断加省略号。
 *
 * @param {string} raw 商品 description 原文
 * @param {Object} opts
 * @param {number} opts.maxWidth 可用宽度（px，等于主图宽度）
 * @param {number} opts.fontSize 字号（px）
 * @param {number} opts.maxLines 最多显示行数
 * @returns {string[]} 每行文本；无文案返回空数组（调用方据此不预留任何高度）
 */
function buildPosterCopyLines(raw, { maxWidth = 670, fontSize = 26, maxLines = 4 } = {}) {
	const text = String(raw == null ? '' : raw)
		// 零宽字符（U+200B~200D、U+FEFF）：发布商品时「只传图不写文案」会写入一个 \u200B 占位
		// （见 helpers/submitHelpers.js 的 IMAGE_ONLY_DESCRIPTION_PLACEHOLDER），它不是空白字符、
		// trim 去不掉，必须先显式清掉，否则会被当成「有文案」渲染出一行看不见的空行。
		.replace(/[\u200B-\u200D\uFEFF]/g, '')
		// 换行、制表、全角空格、连续空白统一压成单个半角空格
		.replace(/[\r\n\t\u3000]+/g, ' ')
		.replace(/\s{2,}/g, ' ')
		.trim()
	if (!text) return []

	const lines = []
	let line = ''
	let lineWidth = 0
	for (const char of text) {
		const charWidth = estimateCharWidth(char, fontSize)
		// 加 1px 容差：避免刚好填满时把最后一个字挤到下一行
		if (lineWidth + charWidth > maxWidth + 1 && line) {
			lines.push(line)
			line = char
			lineWidth = charWidth
			if (lines.length >= maxLines) break
		} else {
			line += char
			lineWidth += charWidth
		}
	}
	if (lines.length < maxLines && line) {
		lines.push(line)
		line = ''
	}
	// 仍有未排完的文字（line 非空）说明超过 maxLines 了：
	// 把最后一行按宽度截短后补省略号，既提示「还有内容」，也保证不会画到卡片外。
	if (line && lines.length > 0) {
		const chars = [...lines[lines.length - 1]]
		const ellipsis = '…'
		let width = chars.reduce((sum, c) => sum + estimateCharWidth(c, fontSize), 0)
		const ellipsisWidth = estimateCharWidth(ellipsis, fontSize)
		while (chars.length > 0 && width + ellipsisWidth > maxWidth) {
			const removed = chars.pop()
			width -= estimateCharWidth(removed, fontSize)
		}
		lines[lines.length - 1] = chars.join('') + ellipsis
	}
	return lines.slice(0, maxLines)
}

/**
 * 计算「本次海报要用的图片地址列表」（纯计算，不联网）。
 *
 * 【2026-10-30 抽取原因｜大微信分享提速】
 * 原来选择逻辑与下载逻辑都写在 preparePosterImages 里，分享面板想做「打开面板就预取主图」时
 * 无法只拿到「要下载哪些 URL」而不触发下载。抽成纯函数后：
 *   - preparePosterImages 用它决定下载哪些图；
 *   - ProductSharePanel 的预取也用它算出同一批 URL，保证「预取的」就是「绘制时要的」。
 *
 * 选择规则（与原实现完全一致，未改动业务口径）：
 *   - 拼图：最多取 9 张（视频取封面图）；
 *   - 单图海报：优先普通图片 → 退而取「带封面的视频」→ 再退第一项。
 *
 * @param {Object} product 商品对象
 * @param {boolean} isPuzzle 是否为拼图
 * @param {Array} [selectedMediaList] 分享面板中勾选的媒体
 * @returns {Array<string>} 图片地址列表；没有可用素材时返回空数组（由调用方走无主图兜底版式）
 */
export function resolvePosterImageUrls(product, isPuzzle, selectedMediaList) {
	const images = normalizeSelectedMedia(selectedMediaList) ||
		praseImageListToObjList((product && product.imageList) || '', false)
	if (!images || images.length === 0) return []

	if (isPuzzle) {
		return images
			.map(img => img.fileType === 'video' ? (img.coverUrl || generateVideoCoverUrl(img.fileUrl)) : img.fileUrl)
			.filter(url => url)
			.slice(0, 9)
	}

	const mainImgObj = images.find(img => img.fileType === 'image') ||
		images.find(img => img.fileType === 'video' && (img.coverUrl || generateVideoCoverUrl(img.fileUrl))) ||
		images[0]
	if (!mainImgObj) return []
	const mainImgUrl = mainImgObj.fileType === 'video'
		? (mainImgObj.coverUrl || generateVideoCoverUrl(mainImgObj.fileUrl) || '')
		: (mainImgObj.coverUrl || mainImgObj.fileUrl)
	return mainImgUrl ? [mainImgUrl] : []
}

/**
 * 海报「无图 / 图片加载失败」时使用的默认主图（2026-10-30 需求：「如无图或失败等，用默认图来代替」）。
 *
 * <p><b>为什么选 /static/share-cover.jpg</b>：项目里已有的兜底素材有两张——
 * `default-product.jpg` 只有 100×100（放进 345px 宽的主图区会被明显拉伸模糊），
 * 而 share-cover.jpg 是 500×400 的品牌色（#3576f5→#4ea0ff 渐变 + 白色图片图标、无文字），
 * 本来就是"无图时的分享封面"，用在海报主图/拼图格子里观感正常，也不再新增设计资源。</p>
 *
 * <p>尺寸常量与图片实际像素保持一致：某些平台 uni.getImageInfo 读不到包内静态图，
 * 这时用这组兜底尺寸参与版式计算，避免主图区域高度算成 0。</p>
 */
const DEFAULT_POSTER_IMAGE = '/static/share-cover.jpg'
const DEFAULT_POSTER_IMAGE_SIZE = { width: 500, height: 400 }

/**
 * 加载默认主图（带缓存与尺寸）。
 *
 * @param {string} reason 触发兜底的原因，仅用于日志定位（例如"商品没有可用图片"）
 * @returns {Promise<Array<{path: string, width: number, height: number}>>} 恒为「一张图」的数组
 */
async function loadDefaultPosterImage(reason) {
	console.warn(`[posterService] ${reason}，改用默认图: ${DEFAULT_POSTER_IMAGE}`)
	try {
		const info = await cachedLoadImageWithInfo(DEFAULT_POSTER_IMAGE)
		if (info && info.path) return [info]
	} catch (e) {
		console.warn('[posterService] 默认图读取失败，改用兜底尺寸参与版式计算:', e)
	}
	return [{
		path: DEFAULT_POSTER_IMAGE,
		width: DEFAULT_POSTER_IMAGE_SIZE.width,
		height: DEFAULT_POSTER_IMAGE_SIZE.height
	}]
}

/**
 * 准备海报主图/拼图图片（下载并获取尺寸）
 *
 * 行为说明：
 * - 正常路径：优先使用用户在分享面板中勾选的媒体；未勾选时回落到商品自身图片列表。
 * - 变更背景（2026-10-22，需求「新增海报分享，不校验图片数量直接分享朋友圈」）：
 *   原来商品无图、或用户一张都没勾选时直接 throw '商品没有可分享的图片'，
 *   改为「能拿到主图就返回主图，拿不到就返回空数组」，由调用方决定是否走无主图兜底版式。
 * - 【2026-10-30 需求「如无图或失败等，用默认图来代替」】
 *   在上面基础上再收一层：**拿不到任何可用图片时不再返回空数组，而是返回一张默认图**
 *   （见 loadDefaultPosterImage）。这样：
 *     ① 拼图分享不会再因为个别商品无图而抛 '拼图分享至少需要一张图片'、导致批量里少发一条；
 *     ② 单图海报也不会再出现"没有主图"的空版式，主图区统一有内容（默认图或真实图）。
 *   两种情况都走默认图，但日志会区分原因（真无图 / 图片全部加载失败），便于排查数据问题。
 * - 注意：只要有一张图加载成功就使用真实图片，不会因为个别图片失败而整批替换成默认图。
 *
 * @param {Object} product 商品对象
 * @param {boolean} isPuzzle 是否为拼图
 * @param {Array} [selectedMediaList] 用户在分享面板中勾选的媒体（用于分享选中的商品而非第一张）
 * @returns {Promise<Array<{path, width, height}>>} 已下载并带尺寸的图片列表；无可用素材时返回「一张默认图」
 */
export async function preparePosterImages(product, isPuzzle, selectedMediaList) {
	const imageUrls = resolvePosterImageUrls(product, isPuzzle, selectedMediaList)
	if (imageUrls.length === 0) {
		const rawImages = normalizeSelectedMedia(selectedMediaList) ||
			praseImageListToObjList((product && product.imageList) || '', false)
		// 素材存在但都没解析出可用 URL，说明是数据异常（例如只有视频且抽帧封面推导不出来），
		// 与"用户确实没传图"区分开，日志便于定位具体商品。
		const reason = rawImages && rawImages.length > 0
			? '商品有媒体记录但没有可用的图片地址'
			: '商品没有可用图片'
		return loadDefaultPosterImage(reason)
	}

	const loaded = await cachedLoadImagesWithInfo(imageUrls)
	// 有地址但一张都没下载成功（网络异常 / 图片 404）：同样用默认图兜底，避免整条分享被跳过
	if (loaded.length === 0) {
		return loadDefaultPosterImage(`商品 ${product && product.id ? product.id : ''} 的图片全部加载失败`)
	}
	return loaded
}

/**
 * 生成单品/拼图分享海报（带头像、昵称、价格、小程序码）
 * @param {Object} params
 * @param {Object} params.product 商品对象
 * @param {Object} params.options 分享选项 { puzzle?: boolean, miniCode?: boolean, withLink?: boolean }
 * @param {Function} params.httpGet 如 this.$get
 * @param {Function} params.httpPost 如 this.$post
 * @param {string} params.uploadUrl 上传地址
 * @param {string|number} params.userId 当前用户 ID
 * @param {Object} params.store Vuex store 实例
 * @param {string} params.canvasId canvas-id
 * @param {Object} params.component 组件实例 this（用于 createCanvasContext 和 canvasToTempFilePath）
 * @param {Function} params.onSizeChange 画布尺寸变化回调 (width, height) => void
 * @returns {Promise<string>} 海报临时文件路径
 */
export async function createProductPoster({
	product,
	options = {},
	httpGet,
	httpPost,
	uploadUrl,
	userId,
	store,
	canvasId,
	component,
	onSizeChange
}) {
	if (!product) {
		throw new Error('商品信息不完整')
	}

	if (!product.id) {
		console.warn('[poster] 商品缺少 id，将生成店铺二维码海报')
	}

	const isPuzzle = options.puzzle === true
	const showQr = options.miniCode !== false
	const startedAt = Date.now()

	// ===== 【2026-10-30 性能优化｜需求「大微信分享做到秒级响应」：串行改并行 + 走缓存】 =====
	// 改动前（严格串行，耗时是各段之和，2~5 秒）：
	//   主图下载 → GET /user/profile → GET /product/{id}/qrcode（穿透微信接口）→ 头像下载 → VIP 图标下载
	// 改动后：
	//   ① 主图、用户信息、小程序码三条只读链路 Promise.all 同时发起，总耗时取最长的一条；
	//   ② 小程序码的「生成 + 下载成可绘制文件」写成一条链，尽早开始；
	//   ③ 所有联网都走 posterCache（命中缓存时直接返回，配合面板预取可做到零等待）。
	// 副作用：并发请求数由 1 变为 3（均为只读 GET），不改变版式与统计口径；
	//        任一条失败时的降级行为与改动前一致（用户信息失败→"店主"兜底、码失败→灰块占位）。
	const imagesPromise = preparePosterImages(product, isPuzzle, options.selectedImages)

	// 不需要小程序码时，只生成主图海报（无头像昵称、无文案、无二维码）
	if (!showQr) {
		const posterImagesOnly = await imagesPromise
		// 【2026-10-30】preparePosterImages 已保证「至少返回一张默认图」，正常不会走到这里；
		// 保留该防御性校验，避免将来默认图被移除时生成一张没有分格的空拼图。
		if (posterImagesOnly.length === 0 && isPuzzle) {
			throw new Error('拼图分享至少需要一张图片')
		}
		markTiming('主图就绪（纯图海报）', startedAt)
		return createImageOnlyPoster({ posterImages: posterImagesOnly, isPuzzle, canvasId, component, onSizeChange })
	}

	const qrAssetPromise = cachedGenerateShopQrCode({ uploadUrl, userId, productId: product.id })
		.then((qrCodeUrl) => {
			if (!qrCodeUrl) return { url: '', path: '' }
			return cachedDownloadImage(qrCodeUrl)
				.then(path => ({ url: qrCodeUrl, path }))
				.catch(() => ({ url: qrCodeUrl, path: '' }))
		})
		.catch(() => ({ url: '', path: '' }))

	const [posterImages, userInfo, qrAsset] = await Promise.all([
		imagesPromise,
		cachedLoadUserInfo(httpGet, store, { uploadUrl }).catch((e) => {
			// 用户信息拿不到也不能阻断出图：沿用原有兜底（昵称"店主"、默认头像、不画 VIP）
			console.error('[posterService] 加载用户信息失败，使用兜底信息:', e)
			return null
		}),
		qrAssetPromise
	])
	markTiming('主图+用户信息+小程序码就绪', startedAt)

	// 变更背景（2026-10-22）：海报分享不再校验图片数量后，商品可能一张图都没有。
	// hasMainImage=false 时后续版式不绘制主图、不预留主图高度，
	// 由头像/昵称/VIP/推荐语 + 商品名价格 + 二维码组成「店铺码兜底海报」。
	// 【2026-10-30】preparePosterImages 现在无图/加载失败时返回一张默认图，
	// 因此 hasMainImage 正常恒为 true，下面这段无主图版式与新加的拼图校验都只是防御性兜底。
	const hasMainImage = posterImages.length > 0
	if (!hasMainImage && isPuzzle) {
		throw new Error('拼图分享至少需要一张图片')
	}

	const productName = product.name || product.description || '精选商品'
	const productPrice = product.price || 0

	const avatarUrl = normalizeImageUrl((userInfo && userInfo.userAvatar) || '/static/default-avatar.png', uploadUrl)
	const nickname = resolveNickname(userInfo) || '店主'
	console.log('[posterService] 用户信息:', { avatarUrl, nickname, userInfo })

	// 需求7「增加 VIP 图标」：仅会员绘制，图标紧跟昵称文字右侧。
	// isVip 在不同接口可能是 1/0 或 true/false，统一归一化；0 / false 一律不算会员。
	const isVipUser = !!(userInfo && (userInfo.isVip === true || Number(userInfo.isVip) === 1))
	// 优先使用后端套餐图标；未配置或为空时回退本地打包的 /static/viptag.png
	const vipIconUrl = (userInfo && userInfo.vipIconUrl) || '/static/viptag.png'

	// ===== 【2026-10-30 性能优化｜头像与 VIP 图标并行下载】 =====
	// 改动前：先 await 头像下载，成功/失败后再 await VIP 图标下载（两段串行，各 100~300ms）。
	// 改动后：两者 Promise.all 同时下载；失败按原口径降级（头像→默认图、VIP→金色兜底块）。
	const [avatarPath, vipIconPath] = await Promise.all([
		cachedDownloadImage(avatarUrl).catch((e) => {
			console.error('[posterService] 头像加载失败:', e, 'URL:', avatarUrl)
			return ''
		}),
		isVipUser
			? cachedDownloadImage(vipIconUrl).catch((e) => {
				console.error('[posterService] VIP 图标加载失败:', e, 'URL:', vipIconUrl)
				return ''
			})
			: Promise.resolve('')
	])
	markTiming('头像+VIP图标就绪', startedAt)

	const qrCodeUrl = qrAsset ? qrAsset.url : ''
	const qrCodePath = qrAsset ? qrAsset.path : ''

	const W = 750
	const padding = 40
	// 需求7「头像放大」：750 宽画布上由 80 提升到 120（约占画布宽度 16%）。
	// 放大后 mainImgY 会自动下移 40px，海报总高由下方 H 动态计算，不会裁掉主图或二维码。
	const avatarSize = 120
	const headerY = 70
	const mainImgW = W - padding * 2
	// 昵称/推荐语统一左起点：头像右侧留 24px 间距（与放大前保持同一视觉间距）
	const headerTextX = padding + avatarSize + 24
	// 两条文字的基线：相对放大后的头像（纵向 70~190）做垂直居中。
	// 原来固定 +38/+74 会让文字挤在头像上半部分，这里随头像尺寸下移。
	const nicknameY = headerY + 50
	const subtitleY = headerY + 94
	const gap = 4
	let mainImgHeight = 640

	// ===== 【2026-10-26 需求 一-5-5「朋友圈分享（勾选小程序码）：有文案商品，图片上方展示文案；无文案商品调整海报间距」】=====
	// 背景：带小程序码的海报原来只画「头像 + 昵称 + 推荐语 + 主图 + 商品名 + 价格 + 二维码」，
	// 商品 description（商家写的卖点文案）完全没有出现在海报上；同时无文案商品也没有专门的版式，
	// 有文案时如果硬留一块空白，就会出现「上方一大段空白」的观感。
	// 改法：
	//   1) 在头部（头像/昵称/推荐语）与主图之间插入「文案区」，按画布宽度自动折行；
	//   2) 文案区高度参与整体布局计算：文案多则主图与二维码整体下移、海报变高（H 由 mainImgY 推导，
	//      不会裁切）；无文案时该区高度为 0，主图紧接头部、不预留空白（即需求里的「调整海报间距」）。
	//   3) 文案过长时按行数截断加省略号，避免把二维码挤出画布或生成一张超长图。
	const copyLines = buildPosterCopyLines(product.description, {
		maxWidth: mainImgW,
		fontSize: 26,
		maxLines: 4
	})
	const hasCopy = copyLines.length > 0
	// 头部（头像底边）→ 文案 → 主图 的纵向间距：有文案时三明治结构，无文案时保持原有 30px 间距
	const copyGapTop = hasCopy ? 26 : 0
	const copyLineHeight = 40
	const copyBlockHeight = hasCopy ? copyLines.length * copyLineHeight : 0
	const copyGapBottom = hasCopy ? 22 : 0
	const mainImgY = headerY + avatarSize + (hasCopy ? copyGapTop + copyBlockHeight + copyGapBottom : 30)
	const copyStartY = headerY + avatarSize + copyGapTop + copyLineHeight - 8

	if (isPuzzle) {
		const layout = getPuzzleLayout(posterImages.length)
		// 根据拼图行列数自适应高度，让图片铺满画布无多余空白
		const cellW = (mainImgW - (layout.cols - 1) * gap) / layout.cols
		mainImgHeight = layout.rows * cellW + (layout.rows - 1) * gap
	} else if (hasMainImage) {
		// 单图海报：主图区域高度跟随原图宽高比，配合 contain 绘制保证商品完整可见
		mainImgHeight = resolveMainImageHeight(mainImgW, posterImages[0])
	} else {
		// 无主图兜底：不预留主图高度，让「商品名 + 价格」直接接在头像区下方，
		// 海报仍是完整可发的一张图，不会留下大块空白。
		mainImgHeight = 0
	}

	const nameY = mainImgY + mainImgHeight + 44
	const priceY = mainImgY + mainImgHeight

	// 【2026-10-26 需求一-5-5 复核：商品名下方空白过多】
	// 原实现把「商品名 → 分隔线」的间距写死为 100px，而商品名按 34px 字号最多两行：
	// 短名字（如「Zzqwe1026 文案海报测试」只有一行）时，名字实际只占 34px 高，
	// 剩下 60+px 全成了空白，甲方截图里「商品名下面一大块白」就是这个固定值造成的。
	// 现在改为按**实际绘制行数**计算：先用与文案区同一套折行器算出名字行数，
	// 分隔线紧跟在最后一行文字的基线下方（基线 + 12px 字降部 + 26px 间距），
	// 海报总高随之收紧，不再留死空白；两行名字时也只会比原来更紧凑一点点。
	const nameLineHeight = 52
	const nameLines = buildPosterCopyLines(productName, {
		maxWidth: W - padding * 2,
		fontSize: 34,
		maxLines: 2
	})
	// 最后一行文字的视觉底边：基线 + 12px（34px 字号的字降部约 10~12px）
	const nameTextBottom = nameY + Math.max(nameLines.length - 1, 0) * nameLineHeight + 12
	const nameGapBelow = 26
	const qrY = nameTextBottom + nameGapBelow
	const qrSize = showQr ? 200 : 0
	// 底部留白 60px：二维码下沿（qrY + 20 + qrSize）+ 60 = 画布底边
	const footerHeight = 60
	const H = qrY + 20 + qrSize + footerHeight

	if (typeof onSizeChange === 'function') {
		await onSizeChange(W, H)
	}

	const ctx = uni.createCanvasContext(canvasId, component)

	// 浅灰背景
	ctx.setFillStyle('#F2F3F5')
	ctx.fillRect(0, 0, W, H)

	// 白色内容卡片
	ctx.setFillStyle('#ffffff')
	drawRoundRect(ctx, 20, 20, W - 40, H - 40, 24)
	ctx.fill()

	// 1. 头像
	// 【2026-10-30 性能变更】头像已在上面与 VIP 图标并行下载完成（avatarPath，命中缓存时是内存直读），
	// 这里只负责绘制，不再在绘制阶段 await 联网。
	// 失败兜底与改动前完全一致：拿不到头像就画包内默认头像。
	if (avatarPath) {
		console.log('[posterService] 头像加载成功:', avatarPath, '原URL:', avatarUrl)
		drawRoundImage(ctx, avatarPath, padding, headerY, avatarSize, avatarSize, avatarSize / 2)
		ctx.save()
		ctx.beginPath()
		ctx.arc(padding + avatarSize / 2, headerY + avatarSize / 2, avatarSize / 2 + 4, 0, Math.PI * 2)
		ctx.setStrokeStyle('#ffffff')
		ctx.setLineWidth(6)
		ctx.stroke()
		ctx.restore()
	} else {
		drawRoundImage(ctx, '/static/default-avatar.png', padding, headerY, avatarSize, avatarSize, avatarSize / 2)
	}

	// 2. 昵称 + VIP 图标 + 推荐语
	ctx.setFillStyle('#333333')
	ctx.setFontSize(32)
	ctx.setTextAlign('left')
	ctx.fillText(nickname, headerTextX, nicknameY)

	// 需求7「增加 VIP 图标」：仅会员绘制，图标紧跟昵称文字右侧。
	// isVip 判定与 VIP 图标地址已在上方（isVipUser / vipIconUrl）算好并完成下载，
	// 这里仅按 ctx.measureText 计算横向位置后绘制（measureText 依赖已创建的 ctx）。
	if (isVipUser) {
		const vipSize = 40
		const vipGap = 12
		// canvasUtils.drawText 已依赖 measureText，H5/小程序均可用；
		// 极端环境拿不到该方法时按每字 32px 估算，保证图标不会压住昵称。
		const nicknameWidth = typeof ctx.measureText === 'function'
			? ctx.measureText(nickname).width
			: String(nickname || '').length * 32
		// 右边界保护：昵称过长时把图标贴到卡片右内边距，避免画到画布外
		const vipX = Math.min(headerTextX + nicknameWidth + vipGap, W - padding - vipSize)
		// 垂直对齐：以昵称基线为基准，图标底边略低于基线 4px，视觉上与文字居中对齐
		const vipY = nicknameY - vipSize + 4
		if (vipIconPath) {
			drawRoundImage(ctx, vipIconPath, vipX, vipY, vipSize, vipSize, 8)
		} else {
			// 图标加载失败不能影响出图：用金色圆角块 + 白色 VIP 文字兜底（与改动前同一套兜底）
			ctx.save()
			ctx.setFillStyle('#E7A33E')
			drawRoundRect(ctx, vipX, vipY, vipSize, vipSize, 8)
			ctx.fill()
			ctx.setFillStyle('#ffffff')
			ctx.setFontSize(18)
			ctx.setTextAlign('center')
			ctx.fillText('VIP', vipX + vipSize / 2, vipY + vipSize / 2 + 6)
			// restore 会同时还原 fillStyle / fontSize / textAlign，避免影响后续主图与二维码绘制
			ctx.restore()
		}
	}

	// 需求7「推荐好物字体增加颜色」：由灰色 #999999 改为品牌暖橙 #FF6B00，
	// 与价格红 #ff4d4f 区分，在白色卡片上更醒目。
	ctx.setFillStyle('#FF6B00')
	ctx.setFontSize(24)
	ctx.setTextAlign('left')
	ctx.fillText('向你推荐好物', headerTextX, subtitleY)

	// 3. 商品文案（需求一-5-5：有文案商品把文案展示在图片上方）
	// 文案行数已在布局阶段用 buildPosterCopyLines 算好（copyLines/copyBlockHeight），
	// 这里只按行绘制，行高与布局一致（copyLineHeight），保证主图起点与文字块底边严格贴合。
	if (hasCopy) {
		ctx.setFillStyle('#666666')
		ctx.setFontSize(26)
		ctx.setTextAlign('left')
		for (let i = 0; i < copyLines.length; i++) {
			ctx.fillText(copyLines[i], padding, copyStartY + i * copyLineHeight)
		}
	}

	// 4. 主商品大图
	// 无主图（商品无图或用户一张未选）时跳过整段绘制：此时 mainImgHeight=0，
	// 若继续走 try/catch 会画出一块高度为 0 的灰色占位块，视觉上毫无意义。
	if (hasMainImage) {
		try {
			if (isPuzzle) {
				console.log('[posterService] 绘制拼图主图，图片数:', posterImages.length)
				drawPuzzleRoundImage(ctx, posterImages, padding, mainImgY, mainImgW, mainImgHeight, 16)
			} else {
				console.log('[posterService] 主图加载成功:', posterImages[0].path)
				// contain 模式：等比缩放到框内完整显示，商品不会被裁掉
				drawRoundImageContain(ctx, posterImages[0], padding, mainImgY, mainImgW, mainImgHeight, 16)
			}
		} catch (e) {
			console.error('[posterService] 主图绘制失败:', e)
			ctx.setFillStyle('#eeeeee')
			drawRoundRect(ctx, padding, mainImgY, mainImgW, mainImgHeight, 16)
			ctx.fill()
		}
	}

	// 主图标签
	// ctx.setFillStyle('rgba(255, 77, 79, 0.95)')
	// drawRoundRect(ctx, padding + 20, mainImgY + 20, 116, 44, 22)
	// ctx.fill()
	// ctx.setFillStyle('#ffffff')
	// ctx.setFontSize(22)
	// ctx.setTextAlign('center')
	// ctx.fillText('精选好物', padding + 78, mainImgY + 50)

	// 4. 商品名称
	// 【2026-10-26 复核改动】改为按 nameLines 逐行绘制（行高 52，最多 2 行，超出加省略号），
	// 与上面的版式计算完全同源：布局预留的行数 = 实际绘制的行数，不会再出现「预留两行、
	// 实际只画一行」导致名字下方多出一块空白的情况（原实现用 drawText + 写死 100px 间距）。
	if (productName && nameLines.length) {
		ctx.setFillStyle('#333333')
		ctx.setFontSize(34)
		ctx.setTextAlign('left')
		for (let i = 0; i < nameLines.length; i++) {
			ctx.fillText(nameLines[i], padding, nameY + i * nameLineHeight)
		}
	}

	// 5. 价格
	if (productPrice > 0) {
		const priceNum = typeof productPrice === 'number' ? productPrice.toFixed(1) : parseFloat(productPrice).toFixed(1)
		ctx.setFillStyle('#ffffff')
		drawRoundRect(ctx, padding + 20, priceY - 84, 160, 64, 32)
		ctx.fill()
		ctx.setFillStyle('#ff4d4f')
		ctx.setFontSize(24)
		ctx.fillText('¥', padding + 30, priceY - 42)
		ctx.setFontSize(36)
		ctx.fillText(priceNum, padding + 54, priceY - 42)
	}

	// 6. 分隔线 + 小程序码区域
	// qrY 已在版式计算阶段按商品名实际行数算好（nameY + 名字块高 + 18），这里不再写死偏移量。
	if (showQr) {
		ctx.setStrokeStyle('#eeeeee')
		ctx.setLineWidth(2)
		ctx.beginPath()
		ctx.moveTo(padding, qrY)
		ctx.lineTo(W - padding, qrY)
		ctx.stroke()

		ctx.setFillStyle('#d8d8d8')
		ctx.setFontSize(70)
		ctx.setTextAlign('left')
		ctx.fillText('“', padding, qrY + 80)
		ctx.setFillStyle('#333333')
		ctx.setFontSize(28)
		ctx.setTextAlign('left')
		ctx.fillText('来自好友的分享！', padding + 10, qrY + 110)
		ctx.setFillStyle('#999999')
		ctx.setFontSize(24)
		ctx.fillText('长按识别小程序查看👉🏻', padding + 10, qrY + 160)

		const qrX = W - padding - qrSize
		// 【2026-10-30 性能变更】小程序码已经在上面（与主图、用户信息并行）生成并下载成本地文件，
		// 这里直接绘制，不再在绘制阶段 await 联网；失败兜底仍是灰色圆角块占位。
		if (qrCodePath) {
			console.log('[posterService] 小程序码加载成功:', qrCodePath, '原URL:', qrCodeUrl)
			drawRoundImage(ctx, qrCodePath, qrX, qrY + 20, qrSize, qrSize, 8)
		} else {
			if (!qrCodeUrl) console.warn('[posterService] 小程序码 URL 为空')
			else console.error('[posterService] 小程序码加载失败，URL:', qrCodeUrl)
			ctx.setFillStyle('#f5f5f5')
			drawRoundRect(ctx, qrX, qrY + 20, qrSize, qrSize, 8)
			ctx.fill()
		}
	}

	// 7. 底部来源提示
	// ctx.setFillStyle('#cccccc')
	// ctx.setFontSize(22)
	// ctx.setTextAlign('center')
	// ctx.fillText('来自 ' + nickname + ' 的相册', W / 2, H - 54)

	markTiming('画布绘制指令已提交', startedAt)

	return new Promise((resolve, reject) => {
		ctx.draw(false, () => {
			// 导出前等待 EXPORT_FLUSH_DELAY_MS（原 500ms）：给渲染管线留出落地时间，
			// 但不再固定多等半秒。取值见文件顶部的常量说明（真机异常时只调这一个数即可回退）。
			setTimeout(() => {
				const exportStartedAt = Date.now()
				uni.canvasToTempFilePath({
					canvasId,
					x: 0,
					y: 0,
					width: W,
					height: H,
					destWidth: W * 2,
					destHeight: H * 2,
					success: (res) => {
						markTiming('导出图片', exportStartedAt)
						markTiming('海报生成总耗时', startedAt)
						resolve(res.tempFilePath)
					},
					fail: (err) => {
						console.error('[posterService] 海报导出失败:', err)
						reject(err)
					}
				}, component)
			}, EXPORT_FLUSH_DELAY_MS)
		})
	})
}

/**
 * 生成纯主图海报（无小程序码、无头像昵称、无文案），用于仅图片分享
 *
 * 【2026-10-26 需求「拼图分享，未勾选小程序码：去除宫格白边」】
 * 该函数只服务「未勾选小程序码」的场景（见上方 showQr 分支）。
 * 拼图分支原来沿用带码海报的版式：padding=10 + 格间距 gap=4 + 圆角 16，
 * 导出后每格之间与四周都有一圈白边，贴到朋友圈九宫格里很扎眼。
 * 现在拼图改为「贴边无缝」：padding=0、gap=0、圆角 0，整张画布由宫格铺满；
 * 单图海报（非拼图）保持原有 10px 留白 + 16px 圆角外观，不受影响。
 * 带小程序码的拼图走 generatePoster 的完整版式，仍是 gap=4/圆角 16（观感不变）。
 *
 * @param {Object} params
 * @param {Array} params.posterImages 已下载的主图/拼图图片 [{path, width, height}]
 * @param {boolean} params.isPuzzle 是否为拼图
 * @param {string} params.canvasId canvas-id
 * @param {Object} params.component 组件实例 this
 * @param {Function} params.onSizeChange 画布尺寸变化回调 (width, height) => void
 * @returns {Promise<string>} 海报临时文件路径
 */
async function createImageOnlyPoster({ posterImages, isPuzzle, canvasId, component, onSizeChange }) {
	const W = 750
	// 拼图：贴边无白边（0/0/0）；单图：保留原留白与圆角
	const padding = isPuzzle ? 0 : 10
	const gap = isPuzzle ? 0 : 4
	const radius = isPuzzle ? 0 : 16
	const mainImgW = W - padding * 2
	let mainImgHeight = 640
	if (isPuzzle) {
		const layout = getPuzzleLayout(posterImages.length)
		// 根据拼图行列数自适应高度，让图片铺满画布无多余空白（gap=0 → 行高完全由列宽决定）
		const cellW = (mainImgW - (layout.cols - 1) * gap) / layout.cols
		mainImgHeight = layout.rows * cellW + (layout.rows - 1) * gap
	} else if (posterImages.length > 0) {
		// 单图海报：主图区域高度跟随原图宽高比，配合 contain 绘制保证商品完整可见
		mainImgHeight = resolveMainImageHeight(mainImgW, posterImages[0])
	}
	const H = padding + mainImgHeight + padding

	if (typeof onSizeChange === 'function') {
		await onSizeChange(W, H)
	}

	const ctx = uni.createCanvasContext(canvasId, component)

	// 白色背景（拼图贴边时会被宫格完全覆盖，等同于透明无白边）
	ctx.setFillStyle('#ffffff')
	ctx.fillRect(0, 0, W, H)

	// 只绘制主图（单图 contain 模式保证完整显示 / 拼图）
	try {
		if (isPuzzle) {
			drawPuzzleRoundImage(ctx, posterImages, padding, padding, mainImgW, mainImgHeight, radius, gap)
		} else if (posterImages.length > 0) {
			// contain 模式：等比缩放到框内完整显示，商品不会被裁掉
			drawRoundImageContain(ctx, posterImages[0], padding, padding, mainImgW, mainImgHeight, radius)
		} else {
			throw new Error('主图下载失败')
		}
	} catch (e) {
		console.error('[posterService] 主图绘制失败:', e)
		ctx.setFillStyle('#eeeeee')
		drawRoundRect(ctx, padding, padding, mainImgW, mainImgHeight, radius)
		ctx.fill()
	}

	// 导出前等待：原 300ms，改为 EXPORT_FLUSH_DELAY_IMAGE_ONLY_MS（见文件顶部常量说明）。
	// 纯图海报没有文字与多图层，渲染落地更快，因此等待时间比带码海报更短。
	return new Promise((resolve, reject) => {
		ctx.draw(false, () => {
			setTimeout(() => {
				uni.canvasToTempFilePath({
					canvasId,
					x: 0,
					y: 0,
					width: W,
					height: H,
					destWidth: W * 2,
					destHeight: H * 2,
					success: (res) => resolve(res.tempFilePath),
					fail: reject
				}, component)
			}, EXPORT_FLUSH_DELAY_IMAGE_ONLY_MS)
		})
	})
}
