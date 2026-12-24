/**
 * 海报资源缓存与预取（需求：优化发布商品「大微信分享」（朋友圈 / 海报分享）速度，做到秒级响应）
 *
 * 【改动前的问题】
 * 点「朋友圈 / 海报分享」时，posterService 会**串行**做四件联网的事，而且每次分享都重走一遍、零缓存：
 *   1) GET /user/profile                       —— 取头像 / 昵称 / VIP 标识（约 100~400ms）
 *   2) GET /product/{id}/qrcode                —— 后端实时请求微信 getwxacodeunlimit 再回 base64（约 300~1500ms，最大头）
 *   3) uni.downloadFile + uni.getImageInfo     —— 下载商品主图并取宽高（约 200~1200ms）
 *   4) 下载头像、下载 VIP 图标（两者之间也是串行，约 100~300ms/个）
 * 累加 2~5 秒，与「秒级」差距明显。
 *
 * 【本模块做两件事，都不改变海报版式与业务口径】
 *  A. 缓存：把上面四类资源的结果放进**进程内内存缓存**（带 TTL + 容量上限），
 *     同一商品二次分享、批量分享多个商品（头像/VIP/用户信息完全相同）时直接命中，不再联网。
 *  B. 预取：分享面板一打开（用户还在选图/选渠道），就并行把上面四类资源先拉回来，
 *     等用户真正点「朋友圈 / 海报分享」时只剩「画布绘制 + 导出」这一步。
 *
 * 【为什么用内存缓存，而不是 uni.setStorageSync】
 * 缓存的内容是「本地临时文件路径」和「base64 商品码」，体积可能到几十 KB；
 * 落盘反而增加读写耗时，且小程序 / App / H5 的临时文件生命周期不同，跨进程复用不一定有效。
 * 因此这里只用进程内 Map：进程活着就有效，冷启动最坏情况等价于改动前（不会变慢）。
 *
 * 【失效策略】
 *  - 用户信息 TTL 10 分钟：店主改头像 / 昵称 / 开通 VIP 后，最多 10 分钟生效；
 *    需要立即生效的场景调用 clearPosterCache({ scope: 'user' })。
 *  - 商品码 TTL 30 分钟：商品码内容只与「分享者 + 商品 + 落地页」有关，商品改名/改价不需要换码。
 *    商品被编辑保存后如需立刻换码，调用 clearPosterCache({ scope: 'qr', productId })。
 *  - 图片 TTL 10 分钟 + LRU 上限：商品图 URL 带版本号时天然隔离，未带版本号时最多 10 分钟看到旧图。
 *
 * 【并发去重（单飞）】
 * 预取和用户点击可能同时对同一个资源发起请求，这里用 inflight 表保证「同一个 key 同一时刻只有一次真实请求」，
 * 后来者直接复用前一个 Promise，避免预取反而让接口调用量翻倍。
 */

import { getImageInfo, downloadImage } from './imageLoader.js'
import { loadUserInfo } from './userService.js'
import { generateShopQrCode } from './qrCodeService.js'
import { normalizeImageUrl } from '@/utils/imageUrl.js'

/** 各类缓存的存活时间（毫秒），集中在一处便于按真机表现调参 */
const CACHE_TTL = {
	userProfile: 10 * 60 * 1000, // 用户信息（头像 / 昵称 / VIP）
	productQr: 30 * 60 * 1000, // 商品码 / 店铺码
	image: 10 * 60 * 1000 // 图片本地路径与尺寸
}

/** 图片缓存最多保留多少条（超出按插入顺序淘汰最旧的，避免长时间使用后内存无限增长） */
const MAX_IMAGE_ENTRIES = 40
/** 商品码缓存最多保留多少条（每个「分享者 + 商品」一条，店主自己用一般几十条内） */
const MAX_QR_ENTRIES = 40

/** 用户信息缓存（单条，结构 { value, expireAt, userId }） */
let userProfileEntry = null
/** 商品码缓存：key → { value, expireAt } */
const qrCodeCache = new Map()
/** 图片缓存：url → { value: {path,width,height}, expireAt } */
const imageCache = new Map()
/** 单飞表：key → Promise（请求完成后立即移除，不长期持有） */
const inflight = new Map()

/** 命中/未命中计数，仅用于开发期的耗时日志排查（不影响业务） */
const stats = { hit: 0, miss: 0 }

/**
 * 累加命中/未命中计数。
 * @param {boolean} hit 是否命中缓存
 */
function countHit(hit) {
	if (hit) stats.hit += 1
	else stats.miss += 1
}

/**
 * 读取 Map 型缓存中的未过期条目，并把该 key 提升为「最近使用」。
 * 说明：Map 保持插入顺序，delete + set 即可把命中项挪到队尾，配合写入时的容量淘汰实现简易 LRU。
 * @param {Map} map 缓存表
 * @param {string} key 缓存键
 * @returns {*} 命中返回缓存值，未命中/已过期返回 undefined
 */
function readMapCache(map, key) {
	const entry = map.get(key)
	if (!entry) return undefined
	if (entry.expireAt <= Date.now()) {
		map.delete(key)
		return undefined
	}
	map.delete(key)
	map.set(key, entry)
	return entry.value
}

/**
 * 写入 Map 型缓存，并在超出容量时淘汰最久未使用的条目。
 * @param {Map} map 缓存表
 * @param {string} key 缓存键
 * @param {*} value 缓存值
 * @param {number} ttl 存活时间（毫秒）
 * @param {number} maxEntries 容量上限
 */
function writeMapCache(map, key, value, ttl, maxEntries) {
	map.delete(key)
	map.set(key, { value, expireAt: Date.now() + ttl })
	while (map.size > maxEntries) {
		const oldestKey = map.keys().next().value
		map.delete(oldestKey)
	}
}

/**
 * 并发去重：同一个 key 在请求未落地前，后来者复用同一个 Promise。
 * @param {string} key 去重键
 * @param {Function} factory 返回 Promise 的工厂函数（仅在真正需要请求时执行）
 * @returns {Promise<*>}
 */
function singleFlight(key, factory) {
	const existing = inflight.get(key)
	if (existing) return existing
	const task = Promise.resolve()
		.then(factory)
		.then(
			(value) => {
				inflight.delete(key)
				return value
			},
			(error) => {
				inflight.delete(key)
				throw error
			}
		)
	inflight.set(key, task)
	return task
}

/**
 * 带缓存的图片下载：返回可直接交给 canvas 绘制的本地路径。
 *
 * 与 imageLoader.downloadImage 的关系：纯读写缓存包装，失败行为完全一致（抛错），
 * 调用方原有的 try/catch 降级逻辑（头像失败用默认图、二维码失败画灰块）继续有效。
 *
 * @param {string} src 图片地址（网络图 / 本地包内资源 / data URL / 已是本地临时路径）
 * @returns {Promise<string>} 本地路径
 */
export function cachedDownloadImage(src) {
	const url = String(src || '').trim()
	if (!url) return Promise.reject(new Error('图片地址为空'))

	const cached = readMapCache(imageCache, url)
	if (cached && cached.path) {
		countHit(true)
		return Promise.resolve(cached.path)
	}
	countHit(false)

	return singleFlight(`img:${url}`, () => downloadImage(url)).then((path) => {
		// 安全检查：旧版 base64 落盘用的是**固定文件名** poster_qr.png（每次覆盖写），
		// 这种路径一旦被缓存，换商品后内容就被覆盖，缓存会指向别人的小程序码。
		// 因此这类路径只返回、不缓存（正常链路已改用内容寻址命名，见 imageLoader.convertDataUrlToFilePath）。
		if (/poster_qr\.png$/i.test(String(path || ''))) {
			return path
		}
		// 这里只缓存「路径」，尺寸留空：只关心路径的调用方（头像 / VIP 图标 / 小程序码）
		// 不需要再额外 getImageInfo，命中后零开销。
		const previous = imageCache.get(url)
		const width = previous && previous.value ? previous.value.width : 0
		const height = previous && previous.value ? previous.value.height : 0
		writeMapCache(imageCache, url, { path, width, height }, CACHE_TTL.image, MAX_IMAGE_ENTRIES)
		return path
	})
}

/**
 * 带缓存的「下载图片 + 取宽高」。
 *
 * 海报主图必须知道原始宽高（按宽高比算主图区域高度），因此尺寸信息也要一起缓存；
 * 只缓存了路径的条目（例如先被 cachedDownloadImage 写入）需要补一次 getImageInfo。
 *
 * @param {string} src 图片地址
 * @returns {Promise<{path: string, width: number, height: number}>}
 */
export function cachedLoadImageWithInfo(src) {
	const url = String(src || '').trim()
	if (!url) return Promise.reject(new Error('图片地址为空'))

	const cached = readMapCache(imageCache, url)
	if (cached && cached.path && cached.width > 0 && cached.height > 0) {
		countHit(true)
		return Promise.resolve(cached)
	}
	countHit(false)

	return singleFlight(`info:${url}`, () => {
		return cachedDownloadImage(url)
			.then((path) => getImageInfo(path).then((info) => ({
				path,
				width: (info && info.width) || 1,
				height: (info && info.height) || 1
			})).catch(() => ({ path, width: 1, height: 1 })))
			.then((result) => {
				writeMapCache(imageCache, url, result, CACHE_TTL.image, MAX_IMAGE_ENTRIES)
				return result
			})
	})
}

/**
 * 带缓存的批量图片加载（替代 imageLoader.loadImagesWithInfo 在海报链路中的使用）。
 *
 * 与 loadImagesWithInfo 的差异：单张图片按 URL 缓存与去重，任一张失败只丢该张（与原有实现一致），
 * 且批量分享多个商品时，重复出现的图片只下载一次。
 *
 * @param {Array<string>} urls 图片地址列表
 * @returns {Promise<Array<{path: string, width: number, height: number}>>}
 */
export async function cachedLoadImagesWithInfo(urls) {
	if (!urls || urls.length === 0) return []
	const loaded = await Promise.all(urls.map((url, idx) => {
		return cachedLoadImageWithInfo(url).catch((e) => {
			console.error(`[posterCache] 第 ${idx + 1} 张图片加载失败:`, url, e)
			return null
		})
	}))
	return loaded.filter(img => img && img.path)
}

/**
 * 读取当前登录用户 ID（用于给用户信息缓存做「账号隔离」）。
 * 取不到时返回空字符串：此时缓存照常工作，只是不区分账号（与改动前行为一致）。
 * @returns {string}
 */
function currentUserId() {
	try {
		return String(uni.getStorageSync('id') || '')
	} catch (e) {
		return ''
	}
}

/**
 * 带缓存的用户信息加载（头像 / 昵称 / VIP 标识）。
 *
 * 说明：userService.loadUserInfo 每次都会请求 /user/profile 并整体覆盖本地 userInfo 缓存；
 * 海报只需要「头像、昵称、是否 VIP、VIP 图标」，这些字段分钟级变化完全可以接受缓存。
 * 因此这里包一层 TTL 缓存，其它业务（如店铺页刷新用户信息）仍走原函数，不受影响。
 *
 * 【账号隔离】缓存条目记录写入时的 userId，读取时若与当前登录用户不一致则视为未命中：
 * 同一台设备切换账号（A 退出、B 登录）后，绝不能把 A 的头像昵称画到 B 的海报上。
 *
 * @param {Function} httpGet 请求方法，如 this.$get
 * @param {Object|null} store Vuex store 实例
 * @param {Object} [options] 透传给 loadUserInfo，如 { uploadUrl }
 * @returns {Promise<Object>} 用户信息对象
 */
export function cachedLoadUserInfo(httpGet, store, options = {}) {
	const userId = currentUserId()
	if (userProfileEntry && userProfileEntry.expireAt > Date.now() && userProfileEntry.userId === userId) {
		countHit(true)
		return Promise.resolve(userProfileEntry.value)
	}
	countHit(false)
	return singleFlight('userProfile', () => loadUserInfo(httpGet, store, options)).then((info) => {
		// 只缓存有效结果：loadUserInfo 失败时会回落到本地缓存的用户信息，那种结果也缓存（比空对象可用）
		if (info && typeof info === 'object') {
			userProfileEntry = { value: info, expireAt: Date.now() + CACHE_TTL.userProfile, userId }
		}
		return info
	})
}

/**
 * 构造商品码 / 店铺码的缓存键。
 * 键里带 userId：小程序码的 scene 里写了分享者 ID（userId=xx&id=yy），不同店主分享同一商品必须拿到各自的码。
 * @param {Object} params
 * @returns {string}
 */
function buildQrCacheKey({ userId, productId, page }) {
	return `qr:${userId || ''}:${productId || ''}:${page || ''}`
}

/**
 * 带缓存的小程序码生成（商品码优先，无商品 ID 时回落店铺码，与 qrCodeService 口径一致）。
 *
 * 为什么要缓存：后端 /product/{id}/qrcode 每次都会实时请求微信 getwxacodeunlimit（300~1500ms），
 * 是「大微信分享」耗时最大的一环；而同一个「分享者 + 商品 + 落地页」的小程序码内容恒定不变。
 *
 * 安全性前提：qrCodeService 现在用**内容寻址**文件名（posterqr2_<hash>.png）落盘，
 * 同一份码永远同一路径、不同码各自一个文件，因此缓存「路径」不会串码；
 * 若将来有人改回固定文件名，路径缓存就会变成事故源（见 imageLoader 中该常量的说明）。
 *
 * @param {Object} params 透传给 qrCodeService.generateShopQrCode
 * @param {string} [params.uploadUrl]
 * @param {string|number} [params.userId]
 * @param {string|number} [params.productId]
 * @param {string} [params.page]
 * @returns {Promise<string>} 本地文件路径或图片 URL；失败返回空字符串（与原有行为一致）
 */
export function cachedGenerateShopQrCode(params = {}) {
	const key = buildQrCacheKey(params)
	const cached = readMapCache(qrCodeCache, key)
	if (cached) {
		countHit(true)
		return Promise.resolve(cached)
	}
	countHit(false)

	return singleFlight(key, () => generateShopQrCode(params)).then((result) => {
		// 只缓存非空结果：生成失败时不能把「空」缓存住，否则用户重试也拿不到码
		if (result) {
			writeMapCache(qrCodeCache, key, result, CACHE_TTL.productQr, MAX_QR_ENTRIES)
		}
		return result || ''
	})
}

/**
 * 判断用户信息里是否标记为 VIP（isVip 在不同接口可能是 1/0 或 true/false，统一归一化）。
 * 与 posterService 里的判定口径保持一致：0 / false 一律不算会员。
 * @param {Object} userInfo 用户信息
 * @returns {boolean}
 */
function isVipMember(userInfo) {
	return !!(userInfo && (userInfo.isVip === true || Number(userInfo.isVip) === 1))
}

/**
 * 预取「生成海报所需的全部远端资源」，让用户点击「朋友圈 / 海报分享」时只剩绘制与导出。
 *
 * 调用时机：分享面板打开后延迟百毫秒触发（避开弹窗动画），以及用户增删勾选后补一次。
 * 全部任务并行发起，任一失败都静默（预取只是加速，不能影响业务；真正的错误仍由生成流程自己兜底提示）。
 *
 * @param {Object} params
 * @param {Function} [params.httpGet] 请求方法，如 this.$get（取用户信息用）
 * @param {Object} [params.store] Vuex store 实例
 * @param {string} [params.uploadUrl] 上传地址前缀，用于拼接相对头像地址
 * @param {string|number} [params.userId] 当前登录用户 ID（无商品 ID 时生成店铺码要用）
 * @param {Object} [params.product] 商品对象（需要 id / 决定小程序码 scene）
 * @param {Array<string>} [params.imageUrls] 本次要画进海报的图片地址（主图 / 拼图九宫格）
 * @param {boolean} [params.showQr=true] 是否勾选了「小程序码」（未勾选时海报没有码与头像区）
 * @returns {Promise<void>} 全部任务结束（成功或失败）后 resolve，永不带 error
 */
export function preloadPosterAssets({
	httpGet,
	store,
	uploadUrl,
	userId,
	product,
	imageUrls = [],
	showQr = true
} = {}) {
	const tasks = []

	// 1) 主图（拼图为多张）：下载 + 取宽高，结果进图片缓存
	if (Array.isArray(imageUrls) && imageUrls.length > 0) {
		tasks.push(cachedLoadImagesWithInfo(imageUrls).catch(() => []))
	}

	// 2) 用户信息 → 3) 头像 / VIP 图标：后两者依赖用户信息，因此串在这条 Promise 链上，
	//    但与主图、商品码仍然并行，整体耗时取最长的一条分支。
	let userInfoPromise = Promise.resolve(null)
	if (showQr) {
		userInfoPromise = cachedLoadUserInfo(httpGet, store, { uploadUrl }).catch(() => null)
		tasks.push(userInfoPromise)
		tasks.push(userInfoPromise.then((userInfo) => {
			if (!userInfo) return null
			const avatarUrl = normalizeImageUrl(userInfo.userAvatar || '/static/default-avatar.png', uploadUrl)
			const jobs = [cachedDownloadImage(avatarUrl).catch(() => '')]
			if (isVipMember(userInfo)) {
				// 与 posterService 使用同一个「原始取值」，保证缓存键一致（同一次生成才能命中预取结果）
				const vipIconUrl = userInfo.vipIconUrl || '/static/viptag.png'
				jobs.push(cachedDownloadImage(vipIconUrl).catch(() => ''))
			}
			return Promise.all(jobs)
		}).catch(() => null))
	}

	// 4) 小程序码（商品码优先）：与上面两条并行
	if (showQr) {
		const productId = product && product.id ? product.id : ''
		tasks.push(cachedGenerateShopQrCode({ uploadUrl, userId, productId }).catch(() => ''))
	}

	if (tasks.length === 0) return Promise.resolve()
	return Promise.all(tasks).then(() => undefined, () => undefined)
}

/**
 * 清理海报缓存。
 *
 * @param {Object} [options]
 * @param {'all'|'user'|'qr'|'image'} [options.scope='all'] 清理范围
 * @param {string|number} [options.productId] scope='qr' 时只失效该商品的码（不传则清全部码）
 * @returns {void}
 */
export function clearPosterCache(options = {}) {
	const scope = options.scope || 'all'
	if (scope === 'all' || scope === 'user') {
		userProfileEntry = null
	}
	if (scope === 'all' || scope === 'image') {
		imageCache.clear()
	}
	if (scope === 'all') {
		qrCodeCache.clear()
	} else if (scope === 'qr') {
		const productId = options.productId == null ? '' : String(options.productId)
		if (!productId) {
			qrCodeCache.clear()
			return
		}
		// 键格式 qr:<userId>:<productId>:<page>，按第二段匹配商品即可（各店主的码互不影响）
		Array.from(qrCodeCache.keys()).forEach((key) => {
			const parts = String(key).split(':')
			if (parts[2] === productId) qrCodeCache.delete(key)
		})
	}
}

/**
 * 读取当前缓存统计（仅用于开发期排查「预取有没有命中」，业务代码不要依赖）。
 * @returns {{hit: number, miss: number, images: number, qrs: number, hasUser: boolean}}
 */
export function getPosterCacheStats() {
	return {
		hit: stats.hit,
		miss: stats.miss,
		images: imageCache.size,
		qrs: qrCodeCache.size,
		hasUser: !!(userProfileEntry && userProfileEntry.expireAt > Date.now())
	}
}

export default {
	cachedDownloadImage,
	cachedLoadImageWithInfo,
	cachedLoadImagesWithInfo,
	cachedLoadUserInfo,
	cachedGenerateShopQrCode,
	preloadPosterAssets,
	clearPosterCache,
	getPosterCacheStats
}
