import { pasteTextToMomentsInput, ensurePermissions, isAndroidPlatform } from './autoShareService.js'
import { reportProductShare } from '@/api/share.js'

/**
 * 分享服务
 * 负责：批量分享流程（朋友圈单图/拼图、链接分享）
 */

/**
 * 分享单张海报到微信朋友圈（App 端）
 *
 * <p><b>2026-10-30 修复</b>（与「微信好友分享」同一批问题：分享失败、响应慢、无加载提示）</p>
 *
 * <p>改动前的写法：在 uni.share 的 success 里才去 waitForAppResume()，靠 success 推进。
 * 微信官方禁用了分享结果回调（uni.share 文档：「从APP分享到微信时，无法判断用户是否点击取消分享」），
 * success 常常不回来或不及时，于是整条链路卡住；与此同时下一条已经调起，App 还在后台，
 * 微信 SDK 未复位 → 表现为「分享失败 / 很慢」。</p>
 *
 * <p>现在的写法：<b>先</b>用 createAppReturnWaiter 挂好「App 回到前台」监听，<b>再</b>调起微信，
 * 回调只用于统计；随后并行做文案处理（Android 无障碍自动粘贴 / iOS 复制到剪贴板），
 * 最后统一等用户返回 App 才结束本条。调起失败立即 cancel 等待，不白等超时。</p>
 *
 * @param {Object} params
 * @param {string} params.posterUrl 海报本地路径
 * @param {string} [params.shareText] 分享文案（Android 自动粘贴 / iOS 复制到剪贴板）
 * @param {string} [params.mode] semi 半自动（只粘贴文案）/ full 全自动（额外自动点发表，仅 Android）
 * @param {string|number} [params.productId] 商品 ID，用于上报分享次数
 * @param {Function} [params.onWaiting] 进入「等待用户从朋友圈返回」阶段时的回调（供界面切换提示）
 * @returns {Promise<boolean>} true=已调起并完成本条；false=调起失败（调用方跳过该条继续下一条）
 */
async function sharePosterToAppTimeline({ posterUrl, shareText = '', mode = null, productId = null, onWaiting = null }) {
	// 1) 先挂等待（必须在 uni.share 之前）：success 与 App.onShow 的先后顺序不确定，
	//    后挂会漏掉先到的 onShow，导致每条白等满超时
	const returnWaiter = createAppReturnWaiter(90000)
	let launchedFailed = false

	try {
		uni.share({
			provider: 'weixin',
			scene: 'WXSceneTimeline',
			type: 2,
			imageUrl: posterUrl,
			success: () => {
				// 微信禁用分享结果回调，success 只用来上报分享记录，不作为流程推进信号
				if (productId) {
					reportProductShare(productId, 'MOMENTS')
				}
			},
			fail: (err) => {
				// 调起失败（微信未安装 / 被系统拦截）：用户没离开 App，立刻结束等待
				launchedFailed = true
				console.log(`[shareService] 朋友圈调起失败:`, err)
				returnWaiter.cancel()
			}
		})
	} catch (e) {
		launchedFailed = true
		console.error('[shareService] 朋友圈调起异常:', e)
		returnWaiter.cancel()
	}

	// 2) 文案处理。给 200ms 让调起先落地：微信没装时上面会立刻 fail，
	//    这时不必再跑一遍无障碍自动粘贴（否则会多弹一个「文案粘贴失败」的提示）
	await new Promise((resolve) => setTimeout(resolve, 200))
	if (!launchedFailed) {
		await pasteShareTextToMoments({ shareText, mode })
	}

	// 3) 等用户从微信返回 App（iOS 后台会挂起定时器，不会误超时）
	if (typeof onWaiting === 'function') {
		try {
			onWaiting()
		} catch (e) {}
	}
	await returnWaiter.promise

	return !launchedFailed
}

/**
 * 朋友圈分享的文案落地（从原 sharePosterToAppTimeline 的 doPaste 抽出来，逻辑不变）。
 *
 * - Android：调原生无障碍插件把文案自动粘贴进朋友圈输入框；mode='full' 时额外自动点「发表」。
 * - iOS：原生插件不支持，复制到剪贴板，由用户长按粘贴（行为与改动前一致）。
 *
 * @param {Object} params
 * @param {string} params.shareText 文案
 * @param {string} [params.mode] semi / full
 * @returns {Promise<void>} 失败只提示，不抛错（不能因为粘贴失败打断批量分享）
 */
async function pasteShareTextToMoments({ shareText = '', mode = null }) {
	try {
		if (isAndroidPlatform()) {
			const res = await pasteTextToMomentsInput({
				text: shareText || '',
				delay: 800,
				retryCount: 30,
				mode: mode,
				options: {
					inputRatioX: 0.13,
					inputRatioY: 0.12,
					pasteMenuX: 0.12,
					pasteMenuY: 0.07,
					postBtnRatioX: 0.88,
					postBtnRatioY: 0.06,
				}
			})
			console.log('[shareService] 自动粘贴结果:', res)
			if (res.code !== 0 && res.code !== 2) {
				uni.showToast({ title: res.message || '文案粘贴失败', icon: 'none' })
			}
		} else if (shareText) {
			// iOS：复制到剪贴板，用户到朋友圈长按粘贴
			await new Promise((resolve) => {
				uni.setClipboardData({
					data: shareText,
					showToast: false,
					success: () => resolve(),
					fail: () => resolve()
				})
			})
		}
	} catch (e) {
		console.error('[shareService] 自动粘贴异常:', e)
	}
}

/**
 * 等待 App 从后台切回前台（用户从微信返回 App）
 * 通过 App.vue 的 onShow 全局回调实现，兼容 uni-app Vue2
 *
 * 【2026-10-30 状态】朋友圈批量分享与微信好友批量分享已统一改用 createAppReturnWaiter()
 * （多一个 cancel()，调起失败时不必白等满超时）。本函数目前无调用点，保留仅作参考/兜底，
 * 新代码请走 createAppReturnWaiter。
 */
function waitForAppResume(timeout = 30000) {
	return new Promise((resolve) => {
		let resolved = false
		let timeoutId = null

		const removeCallback = () => {
			try {
				const app = getApp()
				const callbacks = app && app.globalData && app.globalData.__appShowCallbacks
				if (Array.isArray(callbacks)) {
					const idx = callbacks.indexOf(onShow)
					if (idx > -1) callbacks.splice(idx, 1)
				}
			} catch (e) {}
		}

		const onShow = () => {
			if (resolved) return
			resolved = true
			removeCallback()
			if (timeoutId) clearTimeout(timeoutId)
			// 延迟一小段时间，确保 App 完全恢复
			setTimeout(resolve, 500)
		}

		try {
			const app = getApp()
			if (!app.globalData) app.globalData = {}
			if (!Array.isArray(app.globalData.__appShowCallbacks)) {
				app.globalData.__appShowCallbacks = []
			}
			app.globalData.__appShowCallbacks.push(onShow)
		} catch (e) {
			console.warn('[shareService] 注册 App onShow 回调失败:', e)
			setTimeout(resolve, 1000)
			return
		}

		// 超时兜底
		timeoutId = setTimeout(() => {
			if (resolved) return
			resolved = true
			removeCallback()
			console.warn('[shareService] 等待 App 恢复超时，强制继续')
			resolve()
		}, timeout)
	})
}

/**
 * 批量分享开始前的提示：提醒用户防止锁屏或中断
 * @param {string} tip 提示文案
 * @returns {Promise<boolean>} 用户是否确认继续
 */
function showShareKeepAliveTip(tip) {
	return new Promise((resolve) => {
		uni.showModal({
			title: '分享提示',
			content: tip,
			confirmText: '开始分享',
			cancelText: '取消',
			success: (res) => resolve(!!res.confirm)
		})
	})
}

/**
 * 处理朋友圈单图/拼图/全自动批量分享
 *
 * <p><b>2026-10-30 修复</b>（需求「拼图分享支持单图、多拼图…」中反馈的与微信好友分享相同的问题：
 * 分享失败、响应慢、界面无加载提示）。改动点：</p>
 * <ol>
 *   <li><b>逐条推进改为「等用户从朋友圈返回 App」</b>：不再依赖微信的 success 回调
 *       （微信官方已禁用分享结果回调），改由 sharePosterToAppTimeline 内部先挂返回监听再调起。</li>
 *   <li><b>海报加缓存</b>：同一次批量内同一商品只画一次（改动前每条都重画，是“响应慢”主因之一）。</li>
 *   <li><b>去掉逐条 uni.showLoading/hideLoading</b>：进度统一通过 onProgress 交给界面遮罩呈现
 *       （系统 loading 在切到微信后看不见，且逐条开关会闪屏）。</li>
 *   <li><b>支持中途停止</b>：shouldCancel() 为 true 时，当前条结束后中止剩余条目。</li>
 * </ol>
 *
 * <p>权限/自动粘贴口径不变：Android 仍需无障碍 + 悬浮球权限（ensurePermissions 在非 Android 直接放行），
 * mode='full' 时自动点「发表」，iOS 只复制文案到剪贴板。</p>
 *
 * @param {Object} params
 * @param {string} params.type 分享类型 single-moments | puzzle | puzzle-auto
 * @param {Object} params.options 分享选项（含小程序码等）
 * @param {Array} params.selectedProducts 选中的商品列表
 * @param {Function} params.posterCreator 海报生成函数 async (product, options) => 海报本地路径
 * @param {Function} params.shareTextGetter 分享文案函数 (product, options) => string
 * @param {boolean} [params.preGenerate] 兼容旧签名保留；现统一按条生成 + 缓存，不再需要预备份
 * @param {string} [params.mode] semi 半自动粘贴文案 / full 全自动（puzzle-auto 专用）
 * @param {Function} [params.onProgress] 进度回调 ({ phase, index, total, shared })
 * @param {Function} [params.shouldCancel] 返回 true 表示用户点了「停止分享」
 * @returns {Promise<{completed: boolean, sharedCount: number, total: number, stopped: boolean}>}
 */
export async function handleMomentsShare({ type, options, selectedProducts, posterCreator, shareTextGetter, preGenerate = false, mode = null, onProgress = null, shouldCancel = null }) {
	const total = Array.isArray(selectedProducts) ? selectedProducts.length : 0
	const result = { completed: false, sharedCount: 0, total, stopped: false }

	// #ifndef APP-PLUS || APP
	// 朋友圈逐条分享依赖 App 端 uni.share / 原生无障碍能力，小程序与 H5 无法静默完成，明确提示避免“假成功”
	uni.showToast({ title: '朋友圈批量分享请在 App 端操作', icon: 'none' })
	result.stopped = true
	return result
	// #endif

	// #ifdef APP-PLUS || APP
	const posterOptions = type === 'puzzle' ? { ...options, puzzle: true } : options

	// 进度上报：UI 出错绝不打断分享主流程
	const report = (phase, index, shared) => {
		if (typeof onProgress !== 'function') return
		try {
			onProgress({ phase, index, total, shared })
		} catch (e) {
			console.warn('[shareService] 进度回调异常（已忽略）:', e)
		}
	}
	// 用户是否点了「停止分享」；回调抛错按「不停止」处理
	const cancelled = () => {
		try {
			return typeof shouldCancel === 'function' ? !!shouldCancel() : false
		} catch (e) {
			return false
		}
	}

	// 权限检查：Android 无障碍服务 + 悬浮球（自动粘贴文案用）；iOS 由 ensurePermissions 直接放行
	const permissionsEnabled = await ensurePermissions()
	if (!permissionsEnabled) {
		// 用户拒绝授权：不改状态为“已完成”，让上层保留勾选，便于授权后重试
		result.stopped = true
		return result
	}

	// 同一次批量内同一商品只生成一次海报
	const posterCache = new Map()
	let sharedCount = 0

	for (let i = 0; i < total; i++) {
		if (cancelled()) {
			result.stopped = true
			break
		}
		const product = selectedProducts[i]
		const cacheKey = product && product.id != null ? String(product.id) : `index-${i}`

		// 1) 生成海报（复用缓存）
		report('poster', i + 1, sharedCount)
		let posterUrl = posterCache.get(cacheKey) || ''
		if (!posterUrl) {
			try {
				posterUrl = await posterCreator(product, posterOptions)
			} catch (e) {
				console.error(`[shareService] 第 ${i + 1} 条海报生成失败:`, e)
				uni.showToast({ title: `第 ${i + 1} 条海报生成失败，已跳过`, icon: 'none' })
				continue
			}
			if (!posterUrl) {
				console.error(`[shareService] 第 ${i + 1} 条海报返回空路径`)
				uni.showToast({ title: `第 ${i + 1} 条海报生成失败，已跳过`, icon: 'none' })
				continue
			}
			posterCache.set(cacheKey, posterUrl)
		}

		// 生成海报期间用户可能已经点了「停止分享」
		if (cancelled()) {
			result.stopped = true
			break
		}

		// 2) 计算本条文案（小程序码/带链接等选项已在 shareTextGetter 内部按 options 处理）
		const shareText = shareTextGetter ? shareTextGetter(product, posterOptions) : ''

		// 3) 调起朋友圈 + 自动粘贴文案 + 等用户返回（失败只跳过该条，不中断整批）
		report('sharing', i + 1, sharedCount)
		const shared = await sharePosterToAppTimeline({
			posterUrl,
			shareText,
			mode,
			productId: product && product.id,
			// 进入“等待返回”阶段时把界面提示切过去（用户返回后能看到为什么停在这一步）
			onWaiting: () => report('waiting', i + 1, sharedCount)
		})
		if (shared) {
			sharedCount += 1
		} else {
			uni.showToast({ title: `第 ${i + 1} 条未能调起微信，已跳过`, icon: 'none' })
		}
		report('shared', i + 1, sharedCount)

		// 条间留一点时间让微信 SDK 复位，避免连续调起被拒
		if (i < total - 1) {
			await new Promise((resolve) => setTimeout(resolve, 300))
		}
	}

	result.sharedCount = sharedCount
	result.stopped = result.stopped || cancelled()
	// completed 语义与旧返回值一致：只有被用户中止 / 未授权才算未完成；
	// 个别海报生成失败或调起失败只是跳过该条，仍视为走完整个流程。
	result.completed = !result.stopped
	// #endif

	return result
}

/**
 * 等待「App 从后台回到前台」一次（或超时），返回可提前取消的句柄。
 *
 * <p><b>为什么不复用上面的 waitForAppResume</b>：那支只能等、不能提前结束。
 * 微信好友批量分享里如果 uni.share 直接 fail（微信未安装 / 被系统拦截），用户根本没离开 App，
 * 不可取消的等待会让每条都白等满超时，反而更慢。</p>
 *
 * <p>实现沿用 App.vue onShow 写入的 globalData.__appShowCallbacks，
 * 与朋友圈那支（sharePosterToAppTimeline + waitForAppResume）是同一机制、同一口径。</p>
 *
 * @param {number} timeout 超时毫秒；超时按「已返回」处理，保证批量分享不会永久卡住
 * @returns {{ promise: Promise<void>, cancel: Function }} cancel() 立即结束等待（不报错）
 */
function createAppReturnWaiter(timeout = 60000) {
	let cancelFn = () => {}
	const promise = new Promise((resolve) => {
		let settled = false
		let timeoutId = null
		const onShow = () => finish()
		const cleanup = () => {
			if (timeoutId) {
				clearTimeout(timeoutId)
				timeoutId = null
			}
			try {
				const app = getApp()
				const callbacks = app && app.globalData && app.globalData.__appShowCallbacks
				if (Array.isArray(callbacks)) {
					const idx = callbacks.indexOf(onShow)
					if (idx > -1) callbacks.splice(idx, 1)
				}
			} catch (e) {}
		}
		const finish = () => {
			if (settled) return
			settled = true
			cleanup()
			resolve()
		}
		cancelFn = finish
		try {
			const app = getApp()
			if (!app.globalData) app.globalData = {}
			if (!Array.isArray(app.globalData.__appShowCallbacks)) {
				app.globalData.__appShowCallbacks = []
			}
			app.globalData.__appShowCallbacks.push(onShow)
		} catch (e) {
			// 取不到 App 实例：直接按「已返回」处理，宁可继续下一条也不要卡死
			console.warn('[shareService] 注册 App onShow 回调失败，跳过返回等待:', e)
			finish()
			return
		}
		timeoutId = setTimeout(finish, timeout)
	})
	return { promise, cancel: () => cancelFn() }
}

/**
 * 处理批量分享给微信好友
 *
 * <p><b>2026-10-30 修复（需求「微信好友分享：修复分享失败、响应慢问题，增加界面加载提示」）</b></p>
 *
 * <p>改动前的三个病根：</p>
 * <ol>
 *   <li><b>响应慢 / 卡死</b>：靠 uni.share 的 success 推进循环。微信官方禁用了分享结果回调
 *       （uni.share 文档：「从APP分享到微信时，无法判断用户是否点击取消分享」），
 *       用户停在微信里时 success 迟迟不来，整条链路干等。</li>
 *   <li><b>分享失败</b>：上一条还没等用户从微信返回就调起下一条，此时 App 还在后台、
 *       微信 SDK 未复位，下一条容易被拒。</li>
 *   <li><b>误报「分享中断」</b>：fail 并不等于用户取消（微信不回调取消），旧逻辑据此弹
 *       「分享中断」，且弹窗时 showLoading(mask) 还盖着屏幕，用户根本点不到。</li>
 * </ol>
 *
 * <p><b>现在的口径</b>：uni.share 只负责「调起」；成败不再由回调判定，改为
 * 「先挂可取消的返回监听 → 调起微信 → 等用户回到 App → 再进下一条」，
 * 与朋友圈那支（sharePosterToAppTimeline + waitForAppResume）保持一致。
 * 统计口径不变：调起即计入一次 WECHAT 分享（与改动前一致，不新增虚报）。</p>
 *
 * <p><b>响应速度</b>：同一次批量内海报按商品 ID 缓存，同一条不再重复绘制；
 * 系统级 uni.showLoading/hideLoading 抖动全部去掉，进度统一由调用方的界面遮罩呈现。</p>
 *
 * @param {Object} params
 * @param {Array} params.selectedProducts 选中的商品列表
 * @param {Function} params.posterCreator 海报生成函数 async (product, options) => 海报本地路径
 * @param {Function} params.shareTextGetter 分享文案函数 (product, options) => string，有文案时复制到剪贴板
 * @param {Object} params.options 分享选项
 * @param {Function} [params.onProgress] 进度回调 ({ phase, index, total, shared })
 *        phase：poster 生成海报 / sharing 调起微信 / waiting 等待返回 / shared 本条结束
 * @param {Function} [params.shouldCancel] 返回 true 表示用户点了「停止分享」，当前条结束后中止
 * @returns {Promise<{completed: boolean, sharedCount: number, total: number, stopped: boolean}>}
 *          返回值形状由 boolean 改为对象：completed 语义与旧的 allCompleted 一致（只有被用户中止才算未完成）
 *
 * <p>【2026-10-31 重构｜需求「修复小程序商品链接跳转聚合页；完善分享好友、朋友圈、微信收藏、
 * 复制链接能力」】把"逐条分享海报到微信某个场景"抽成本函数，供「微信好友」与「微信收藏」共用。</p>
 *
 * <p>为什么抽公共实现：微信收藏与微信好友的流程完全同构（生成海报 → 调起微信场景 → 等用户返回 →
 * 下一条），差异只有 3 处：① {@code uni.share} 的 scene；② 用户提示文案；③ 是否先把文案复制到
 * 剪贴板（好友要粘贴到会话里，收藏不需要）。复制一份新函数会导致"修好一个、另一个又漂移"，
 * 因此用参数化区分，行为口径与上一轮修复（先挂返回监听再调起、海报缓存、可停止）完全一致。</p>
 *
 * @param {Object} params
 * @param {string} params.scene 微信场景：WXSceneSession（好友）/ WXSceneFavorite（收藏）
 * @param {string} params.sceneName 场景中文名，仅用于日志（如「微信好友」）
 * @param {string} params.blockedTip 非 App 端的拦截提示文案
 * @param {boolean} params.copyTextBeforeShare 调起前是否把分享文案复制到剪贴板
 * @param {Array} params.selectedProducts 选中的商品列表
 * @param {Function} params.posterCreator 海报生成函数 async (product, options) => 海报本地路径
 * @param {Function} params.shareTextGetter 分享文案函数 (product, options) => string
 * @param {Object} [params.options] 分享选项（含小程序码等）
 * @param {Function} [params.onProgress] 进度回调 ({ phase, index, total, shared })
 * @param {Function} [params.shouldCancel] 返回 true 表示用户点了「停止分享」
 * @returns {Promise<{completed: boolean, sharedCount: number, total: number, stopped: boolean}>}
 */
async function runPosterSceneBatchShare({
	scene,
	sceneName,
	blockedTip,
	copyTextBeforeShare,
	selectedProducts,
	posterCreator,
	shareTextGetter,
	options = {},
	onProgress = null,
	shouldCancel = null
}) {
	const total = Array.isArray(selectedProducts) ? selectedProducts.length : 0
	const result = { completed: false, sharedCount: 0, total, stopped: false }
	// 场景名只用于日志：出问题时能从日志里一眼区分是「好友」还是「收藏」发起的一批
	console.log(`[shareService] 批量${sceneName}开始, 条数: ${total}`)

	// #ifndef APP-PLUS || APP
	// 逐条分享依赖 App 端 uni.share，小程序/H5 无法静默完成，明确提示避免“假成功”
	uni.showToast({ title: blockedTip, icon: 'none' })
	result.stopped = true
	return result
	// #endif

	// #ifdef APP-PLUS || APP
	// 进度上报统一在这里兜 try/catch：进度 UI 出错绝不能打断分享主流程
	const report = (phase, index, shared) => {
		if (typeof onProgress !== 'function') return
		try {
			onProgress({ phase, index, total, shared })
		} catch (e) {
			console.warn('[shareService] 进度回调异常（已忽略）:', e)
		}
	}
	// 用户是否点了「停止分享」；回调本身抛错时按「不停止」处理
	const cancelled = () => {
		try {
			return typeof shouldCancel === 'function' ? !!shouldCancel() : false
		} catch (e) {
			return false
		}
	}

	// 同一次批量内同一商品只生成一次海报（改动前每条都重画，是“响应慢”的主要来源之一）
	const posterCache = new Map()
	let sharedCount = 0

	for (let i = 0; i < total; i++) {
		if (cancelled()) {
			result.stopped = true
			break
		}
		const product = selectedProducts[i]
		const cacheKey = product && product.id != null ? String(product.id) : `index-${i}`

		// 1) 生成海报（同一次批量内复用缓存，避免同一条被重复绘制）
		report('poster', i + 1, sharedCount)
		let posterUrl = posterCache.get(cacheKey) || ''
		if (!posterUrl) {
			try {
				posterUrl = await posterCreator(product, { ...options })
			} catch (e) {
				console.error(`[shareService] 第 ${i + 1} 条海报生成失败:`, e)
				uni.showToast({ title: `第 ${i + 1} 条海报生成失败，已跳过`, icon: 'none' })
				continue
			}
			// 空路径同样视为失败：uni.share 拿不到 imageUrl 只会静默不弹微信，用户看不到任何提示
			if (!posterUrl) {
				console.error(`[shareService] 第 ${i + 1} 条海报返回空路径`)
				uni.showToast({ title: `第 ${i + 1} 条海报生成失败，已跳过`, icon: 'none' })
				continue
			}
			posterCache.set(cacheKey, posterUrl)
		}

		// 生成海报期间用户可能已经点了「停止分享」，这里再判一次
		if (cancelled()) {
			result.stopped = true
			break
		}

		// 2) 有文案时复制到剪贴板，方便用户在微信会话里手动粘贴。
		//    微信收藏不需要粘贴动作（收藏的是图片本身），由 copyTextBeforeShare 关掉，
		//    避免收藏时平白弹一次「内容已复制」的系统提示。
		const shareText = shareTextGetter ? shareTextGetter(product, options) : ''
		if (copyTextBeforeShare && shareText) {
			await new Promise((resolve) => {
				uni.setClipboardData({
					data: shareText,
					showToast: false,
					success: () => {
						console.log(`[shareService] 已复制第 ${i + 1} 条文案到剪贴板`)
						resolve()
					},
					fail: () => resolve()
				})
			})
		}

		// 3) 调起微信。
		//    必须「先挂等待返回、再调起分享」：微信回调（success）与 App.onShow 的先后顺序不确定，
		//    后挂监听会漏掉先到的 onShow，导致每条都白等满超时（这就是旧的“响应慢/卡住”）。
		const returnWaiter = createAppReturnWaiter(60000)
		let launchedFailed = false
		report('sharing', i + 1, sharedCount)
		try {
			uni.share({
				provider: 'weixin',
				// 2026-10-31：由入参决定场景（好友 WXSceneSession / 收藏 WXSceneFavorite），
				// 其余参数与上一轮修复保持一致，两种场景共用同一套「调起 → 等返回」流程。
				scene: scene,
				type: 2,
				imageUrl: posterUrl,
				success: () => {
					// 微信关闭了分享结果回调，success 只用来上报分享记录，不作为流程推进信号
					if (product && product.id) {
						reportProductShare(product.id, 'WECHAT')
					}
				},
				fail: (err) => {
					// 调起失败（微信未安装 / 被系统拦截等）：用户根本没离开 App，
					// 立刻结束返回等待，避免白等 60 秒把批量分享拖慢
					launchedFailed = true
					console.log(`[shareService] 第 ${i + 1} 条调起微信失败:`, err)
					returnWaiter.cancel()
				}
			})
		} catch (e) {
			launchedFailed = true
			console.error(`[shareService] 第 ${i + 1} 条调起微信异常:`, e)
			returnWaiter.cancel()
		}

		// 4) 等用户从微信回到 App 再处理下一条（修“分享失败/响应慢”的核心）
		report('waiting', i + 1, sharedCount)
		await returnWaiter.promise

		// 5) 记录本条结果：调起成功即计入（与改动前口径一致——微信无法确认用户是否真的发送）
		if (launchedFailed) {
			uni.showToast({ title: `第 ${i + 1} 条未能调起微信，已跳过`, icon: 'none' })
		} else {
			sharedCount += 1
		}
		report('shared', i + 1, sharedCount)

		// 条间留一点时间让微信 SDK 复位，避免连续调起被拒
		if (i < total - 1) {
			await new Promise((resolve) => setTimeout(resolve, 300))
		}
	}

	result.sharedCount = sharedCount
	result.stopped = result.stopped || cancelled()
	// completed 语义与旧的 allCompleted 一致：只有被用户中止才算未完成；
	// 个别海报生成失败 / 调起失败只是跳过该条，仍视为走完了整个流程。
	result.completed = !result.stopped
	// #endif

	return result
}

/**
 * 处理批量分享给微信好友（对外入口，行为与 2026-10-30 修复后完全一致）。
 *
 * @param {Object} params 见 {@link runPosterSceneBatchShare}
 * @returns {Promise<{completed: boolean, sharedCount: number, total: number, stopped: boolean}>}
 */
export async function handleWechatFriendShare({ selectedProducts, posterCreator, shareTextGetter, options = {}, onProgress = null, shouldCancel = null }) {
	return runPosterSceneBatchShare({
		scene: 'WXSceneSession',
		sceneName: '微信好友',
		blockedTip: '批量分享请在 App 端操作',
		// 好友会话里需要粘贴文案，所以调起前先把文案写进剪贴板
		copyTextBeforeShare: true,
		selectedProducts,
		posterCreator,
		shareTextGetter,
		options,
		onProgress,
		shouldCancel
	})
}

/**
 * 处理批量「微信收藏」。
 *
 * <p>【2026-10-31 新增｜需求「…完善分享好友、朋友圈、微信收藏、复制链接能力」·批量分享路径】</p>
 *
 * <p>背景：批量分享弹窗此前只有「微信好友 / 朋友圈 / 拼图 / 链接分享」，
 * 甲方要求的「微信收藏」完全没有入口；全仓唯一的收藏按钮是个假实现（只弹提示）。
 * 现在补上真实能力：逐条把海报通过 {@code uni.share} 以 {@code WXSceneFavorite} 场景调起微信，
 * 由用户在微信的"添加到收藏"页面确认。</p>
 *
 * <p>平台限制：微信收藏只能由 App 端（uni.share）调起，小程序/H5 没有对应接口，
 * 所以非 App 端统一提示，不做"假成功"。这与「仅 App 可批量分享」的既有口径一致。</p>
 *
 * <p>与微信好友的差异：<b>不写剪贴板</b>——收藏的是图片本身，没有粘贴文案这一步。</p>
 *
 * @param {Object} params 见 {@link runPosterSceneBatchShare}
 * @returns {Promise<{completed: boolean, sharedCount: number, total: number, stopped: boolean}>}
 */
export async function handleWechatFavoriteShare({ selectedProducts, posterCreator, shareTextGetter, options = {}, onProgress = null, shouldCancel = null }) {
	return runPosterSceneBatchShare({
		scene: 'WXSceneFavorite',
		sceneName: '微信收藏',
		blockedTip: '批量收藏请在 App 端操作',
		copyTextBeforeShare: false,
		selectedProducts,
		posterCreator,
		shareTextGetter,
		options,
		onProgress,
		shouldCancel
	})
}

/**
 * 批量「链接分享」：逐商品短链（需求「修复小程序商品链接跳转聚合页；完善…复制链接能力」）。
 *
 * <p><b>改动前的问题</b>：真正发出去/复制出去的是 {@code getShopShareLink()} 的返回值——
 * 要么是店铺个性后缀（如 {@code uv4f782y}），要么是相对路由
 * {@code /subpages/user/user?userId=xx}。两者都不是可点击的链接：
 * App 端好友收到一串后缀、小程序/H5 端粘贴出来打不开任何页面，
 * 更没有"落到这个商品"的效果（甲方称之为"跳聚合页"的那类问题）。</p>
 *
 * <p><b>改动后</b>：链接由后端按<b>每个商品</b>生成（{@code POST /shop/generate-short-links}，
 * 微信 genwxashortlink，落点是该商品详情页），本函数只负责"怎么发出去"：</p>
 * <ul>
 *   <li><b>App</b>：逐条 {@code uni.share}（type=1 纯文本，scene=好友会话），
 *       进度走 onProgress、可中途停止、等用户返回 App 再发下一条——与微信好友/朋友圈批量分享同一套节奏，
 *       避免连续调起把微信 SDK 打乱；</li>
 *   <li><b>小程序 / H5</b>：无法调起微信，改为把「商品文案 + 短链」按行拼接后<b>一次性复制到剪贴板</b>，
 *       用户自行粘贴到微信/任意聊天窗口（这正是"复制链接"能力的落点）。</li>
 * </ul>
 *
 * <p>失败语义：某个商品没拿到短链（后端生成失败/商品已删除）时，该条按"只有商品名与价格"跳过链接、
 * 不阻断其余商品；一条链接都没有时给出明确失败提示，不把空内容写进剪贴板。</p>
 *
 * @param {Object} params
 * @param {Array} params.selectedProducts 选中的商品列表
 * @param {Map<string,string>} [params.linkMap] 商品ID(字符串) → 短链
 * @param {Function} [params.textGetter] 单条文案生成 (product, { link }) => string
 * @param {Function} [params.onProgress] 进度回调 ({ phase, index, total, shared })
 * @param {Function} [params.shouldCancel] 返回 true 表示用户点了「停止分享」
 * @returns {Promise<{completed: boolean, sharedCount: number, total: number, stopped: boolean}>}
 */
export async function handleProductLinkShare({ selectedProducts, linkMap = null, textGetter = null, onProgress = null, shouldCancel = null }) {
	const products = Array.isArray(selectedProducts) ? selectedProducts : []
	const total = products.length
	const result = { completed: false, sharedCount: 0, total, stopped: false }
	if (!total) return result

	// 进度上报：UI 异常绝不打断主流程（与其它两条渠道同一口径）
	const report = (phase, index, shared) => {
		if (typeof onProgress !== 'function') return
		try {
			onProgress({ phase, index, total, shared })
		} catch (e) {
			console.warn('[shareService] 进度回调异常（已忽略）:', e)
		}
	}
	const cancelled = () => {
		try {
			return typeof shouldCancel === 'function' ? !!shouldCancel() : false
		} catch (e) {
			return false
		}
	}

	// 先把每条的「文案 + 短链」算出来：短链已在调用方一次性批量生成，这里只做本地组装，
	// 不再发请求，保证逐条发送时不会因为网络等待而卡顿。
	const items = products.map((product) => {
		const id = product && product.id != null ? String(product.id) : ''
		const link = id && linkMap && typeof linkMap.get === 'function'
			? String(linkMap.get(id) || '').trim()
			: ''
		const text = textGetter ? String(textGetter(product, { link }) || '') : ''
		return { product, link, text }
	})
	const linkedCount = items.filter((item) => !!item.link).length
	if (!linkedCount) {
		// 一条链接都没有：明确失败，不复制空内容（否则用户会以为复制成功了）
		uni.showToast({ title: '生成商品链接失败，请稍后重试', icon: 'none' })
		result.stopped = true
		return result
	}

	// #ifdef APP-PLUS || APP
	let sharedCount = 0
	for (let i = 0; i < items.length; i++) {
		if (cancelled()) {
			result.stopped = true
			break
		}
		const item = items[i]
		// 没有链接的条目直接跳过：发一条只有商品名的文本到会话里，对用户没有价值
		if (!item.link) continue

		// 报告阶段：链接分享没有海报生成，直接进入"调起微信"
		report('sharing', i + 1, sharedCount)
		const returnWaiter = createAppReturnWaiter(60000)
		let launchedFailed = false
		try {
			uni.share({
				provider: 'weixin',
				scene: 'WXSceneSession',
				type: 1,
				summary: item.text,
				success: () => {
					// 微信关闭了分享结果回调，success 只用来上报分享记录（与海报分享同一口径）
					if (item.product && item.product.id) {
						reportProductShare(item.product.id, 'WECHAT')
					}
				},
				fail: (err) => {
					// 调起失败（微信未安装 / 被系统拦截）：用户没离开 App，立刻结束等待
					launchedFailed = true
					console.log(`[shareService] 第 ${i + 1} 条链接调起微信失败:`, err)
					returnWaiter.cancel()
				}
			})
		} catch (e) {
			launchedFailed = true
			console.error(`[shareService] 第 ${i + 1} 条链接调起微信异常:`, e)
			returnWaiter.cancel()
		}

		report('waiting', i + 1, sharedCount)
		await returnWaiter.promise

		if (launchedFailed) {
			uni.showToast({ title: `第 ${i + 1} 条未能调起微信，已跳过`, icon: 'none' })
		} else {
			sharedCount += 1
		}
		report('shared', i + 1, sharedCount)

		// 条间留一点时间让微信 SDK 复位，避免连续调起被拒
		if (i < items.length - 1) {
			await new Promise((resolve) => setTimeout(resolve, 300))
		}
	}
	result.sharedCount = sharedCount
	result.stopped = result.stopped || cancelled()
	result.completed = !result.stopped
	// #endif

	// #ifndef APP-PLUS || APP
	// 小程序 / H5：不能调起微信，把「文案 + 短链」按行合并后一次性复制（"复制链接"能力）
	const blocks = items.filter((item) => !!item.link).map((item) => item.text)
	const payload = blocks.join('\n\n')
	const copied = await new Promise((resolve) => {
		uni.setClipboardData({
			data: payload,
			showToast: false,
			success: () => resolve(true),
			fail: () => resolve(false)
		})
	})
	result.sharedCount = copied ? blocks.length : 0
	result.completed = copied
	result.stopped = !copied
	uni.showToast({
		title: copied ? `已复制 ${blocks.length} 条商品链接` : '复制失败，请手动复制',
		icon: 'none'
	})
	// #endif

	return result
}
