import { rememberCurrentAccount, clearAccountContext, invalidateSavedAccount } from './accountSessions.js'
import baseURL from './BaseUrl.js'
import envConfig from '@/config/env.js'
import {
	getCurrentFullPath,
	isGuestShopBrowseContext,
	isPublicEntryUrl,
	setPostLoginRedirect
} from './login-redirect.js'
import { toUserMessage, logError } from './errorMessages.js'
import { clearUserCategoryCache } from './categoryCache.js'
import { isImageSearchLoadingActive } from './imageSearch.js'
import { perfMonitor } from './perfMonitor.js'
import { invalidateMovedMarksAfterDeletion } from './movedProductMarks.js'
import { beginNetworkRequest, recordNetworkFailure, isNetworkErrorReportRequest } from './networkErrorReporter.js'
// #ifdef MP-WEIXIN
import { ensureMiniProgramSession, hasMiniProgramSession, canMiniProgramSilentLogin, rejectMiniProgramSession } from './miniProgramSession.js'
// #endif

// 请求配置
const config = {
	timeout: envConfig.timeout || 15000, // 从 env.js 读取超时配置，默认 15 秒
	defaultLoadingText: '加载中...',
	sourceClient: 'miniapp'
}

// ngrok 免费域名会返回浏览器警告页（ERR_NGROK_6024），需跳过该中间页
const isNgrokUrl = (url = '') => /ngrok(-free)?\.(dev|app|io)/i.test(String(url || ''))
const withNgrokSkipHeader = (header = {}, url = '') => {
	const next = { ...header }
	if (isNgrokUrl(url) || isNgrokUrl(baseURL)) {
		next['ngrok-skip-browser-warning'] = 'true'
	}
	return next
}

const buildRequestUrl = (url = '') => {
	if (!url || url.startsWith('http')) return url
	if (baseURL.endsWith('/') && url.startsWith('/')) {
		return baseURL + url.substring(1)
	}
	if (!baseURL.endsWith('/') && !url.startsWith('/')) {
		return `${baseURL}/${url}`
	}
	return baseURL + url
}

// ✅ 生产级修复: 使用全局变量管理登录跳转状态，防止重复跳转
let isRedirectingToLogin = false

// ✅ P1 #24修复: Token刷新状态管理
let isRefreshingToken = false // 是否正在刷新Token
let refreshTokenPromise = null // Token刷新Promise，用于请求队列等待

// 匿名可用的接口白名单（后端 SimpleSecurityConfig 里 /shop/** 本身就是 permitAll）。
// 这些接口不依赖登录态即可返回正确结果，H5 访客（链接店铺落地页）打开时没有 token，
// 若按"需要登录"处理会被 ensureAuthBeforeRequest 挂进静默登录队列、等不到登录就
// reject 401，同时在拦截器里被 redirectToLogin + return false 直接拦下不发请求，
// 表现为「无法获取用户信息」等报错（甲方反馈：链接店铺 H5 点电话/微信报错）。
// 只放行语义上确实是公开、且不看当前登录用户的接口，不能把整个 /shop/ 都放进来
// （店主侧的 /shop/update、/shop/validate/* 等必须继续带 token）。
// ⚠️ 只在 H5 生效：小程序端有 LoginPopup 一键登录兜底、原有登录引导行为要保持原样，
// 所以小程序端不加这条豁免（见下方拦截器里的 #ifdef H5 判断）。
const ANONYMOUS_SAFE_REQUEST_URLS = [
	// 按店铺链接反查店主用户 ID（仅入参 shopLink，返回店主 userId）
	'/shop/contact-user-id',
	'/user/settings/inventory-display'
]

/** 是否属于「H5 访客可匿名调用」的白名单接口（仅 H5 分支使用） */
const isAnonymousSafeRequestUrl = (url = '') => {
	if (!url) return false
	return ANONYMOUS_SAFE_REQUEST_URLS.some((path) => url.includes(path))
}

const isPublicRequestUrl = (url = '') => {
	if (!url) return false
	return url.includes('/public/') ||
		url.includes('/api/public/')
}

/**
 * 【2026-10-30 需求「部分店铺首次打开，异常弹出登录界面」】
 * 该请求是否是「只读」请求（GET）。
 *
 * 用途：H5 游客浏览店铺时，只放行读取类请求（店铺信息、商品列表、装修、相册设置等），
 * 写操作（下单、加购、关注、付款…）仍然按原逻辑要求登录 —— 这也是上一轮方案里
 * "只豁免读取类 GET"的口径，避免把真正需要登录的动作也放开。
 *
 * @param {object} options 请求参数（uni.request 的 options）
 * @returns {boolean} true=GET 请求
 */
const isReadOnlyRequest = (options = {}) => String(options.method || 'GET').toUpperCase() === 'GET'

/**
 * 【2026-10-30 需求「部分店铺首次打开，异常弹出登录界面」】
 * H5 游客浏览店铺（地址带 shopLink 且落在 /subpages/ 落地页）时，
 * 是否属于"可以不带 token 直接放行"的只读请求。
 *
 * 背景：原来无 token + 非 /public/ 的请求会被拦截器**直接拦下并 reLaunch 登录页**，
 * 于是店铺落地页首屏只要有一条非公开读取请求（例如店铺装修 /shop/decorate/{id}），
 * 游客就被弹到登录界面。放行后这些请求会真的发出去：后端 /shop/** 本身是 permitAll，
 * 能正常返回数据就渲染；确实需要登录的接口返回 401，也只是这一块降级为空，
 * 不再把人整页带走。
 *
 * 只在 H5 生效；小程序 / APP 编译后本函数恒返回 false，行为与改动前完全一致。
 */
const isGuestShopReadRequest = (options = {}) => {
	// #ifdef H5
	return isGuestShopBrowseContext() && isReadOnlyRequest(options)
	// #endif
	return false
}

let loadingTimer = null
// 记录当前 loading 弹窗是否由本模块(HTTP 请求)显示，用于精确关闭、避免误关图片搜索的 loading
let httpLoadingShown = false
const LOADING_TIMEOUT = Math.max((envConfig.timeout || 15000) + 5000, 25000)

// 默认不弹阻挡式 loading，避免请求被页面跳转中断（success/fail 均不触发）时出现
// “加载中…”卡住只能等门卫 65s 强关的问题。仅当调用方显式 showLoading:true 或
// 自定义 loadingText 时才显示。
const shouldShowHttpLoading = (options) => {
	return options.showLoading === true || !!(options && options.loadingText)
}

/**
 * 安全显示 loading（带超时保护）
 */
const showLoadingWithTimeout = (options) => {
	if (isImageSearchLoadingActive()) return

	// 清除之前的定时器
	if (loadingTimer) {
		clearTimeout(loadingTimer)
		loadingTimer = null
	}

	uni.showLoading({
		title: options.loadingText || config.defaultLoadingText,
		mask: true
	})
	// 标记当前弹窗由 HTTP 请求显示，此后 hideLoadingSafe 一定会将其关闭，
	// 不再受图片搜索计数器影响，避免出现"一直加载"无法关闭
	httpLoadingShown = true

	// 设置超时保护
		loadingTimer = setTimeout(() => {
			console.warn(`[HTTP] loading 超时，强制关闭 url=${options && options.url}`)
			try {
				hideLoadingSafe()
			} catch (e) {}
			loadingTimer = null
		}, LOADING_TIMEOUT)
}

/**
 * 安全关闭 loading
 */
const hideLoadingSafe = () => {
	const owned = httpLoadingShown
	httpLoadingShown = false
	if (loadingTimer) {
		clearTimeout(loadingTimer)
		loadingTimer = null
	}
	// 只有当前弹窗确实是本模块(HTTP)显示时才隐藏；
	// 若为图片搜索的 loading（非本模块显示）则跳过，避免误关其提示。
	// 移除原先的全局计数拦截，防止图片搜索计数异常时 HTTP loading 永远关不掉
	if (!owned && isImageSearchLoadingActive()) return
	try {
		uni.hideLoading()
	} catch (e) {}
}

/**
 * 执行登录跳转（带防重复机制）
 * @param {string} reason - 跳转原因
 */
const redirectToLogin = (reason = '需要登录') => {
	// 【2026-10-30 需求「部分店铺首次打开，异常弹出登录界面」】
	// H5 游客正在浏览店铺（地址带 shopLink、落在 /subpages/ 落地页）时，**不跳登录页**：
	// 以前这里是"任何一条需要登录的接口都会把游客整页带到登录界面"的源头。
	// 现在只让那一条请求失败/降级，游客继续看店铺内容；真正需要登录的动作
	// （关注、加购、下单…）由按钮层的「访客按钮登录模式」弹登录，行为不变。
	// 小程序 / APP 编译后这段被剔除，行为与改动前一致。
	// #ifdef H5
	if (isGuestShopBrowseContext()) {
		console.warn(`[Token] ${reason}，但当前是店铺访客浏览上下文，跳过登录页跳转`)
		return
	}
	// #endif
	// #ifdef APP-PLUS
	if (isRedirectingToLogin) return
	isRedirectingToLogin = true
	const expiredId = uni.getStorageSync('id')
	uni.$emit('APP_SESSION_EXPIRING')
	rememberCurrentAccount()
	invalidateSavedAccount(expiredId)
	clearAccountContext()
	uni.$emit('APP_SESSION_EXPIRED')
	uni.reLaunch({ url: '/subpages/login/login' })
	return
	// #endif
	// #ifdef MP-WEIXIN
	if (canMiniProgramSilentLogin()) {
		const rejectedToken = uni.getStorageSync('token') || ''
		ensureMiniProgramSession({ force: !!rejectedToken, rejectedToken }).then(authenticated => {
			if (!authenticated && !isRedirectingToLogin) {
				isRedirectingToLogin = true
				uni.$emit('SHOW_LOGIN_POPUP', { reason })
			}
		})
		return
	}
	// #endif
	const silentLoginInProgress = uni.getStorageSync('__silent_login_in_progress__')
	if (silentLoginInProgress) return

	if (isRedirectingToLogin) {
		return
	}

	isRedirectingToLogin = true

	// 读取登录方式，决定后续行为
	const loginMethod = uni.getStorageSync('loginMethod')

	// 清除登录数据
	uni.removeStorageSync('token')
	uni.removeStorageSync('userInfo')
	uni.removeStorageSync('id')
	uni.removeStorageSync('__known_user__')

	// 退出登录清掉私有店铺分类持久化缓存，避免下个账号复用上个账号的分类树
	clearUserCategoryCache()

	// 账号密码登录用户：直接跳转登录页，不触发微信静默登录
	if (loginMethod === 'account' || loginMethod === 'phone') {
		uni.removeStorageSync('loginMethod')
		console.warn(`[Token] ${reason}，${loginMethod}登录用户，跳转登录页`)
		try {
			const currentUrl = getCurrentFullPath()
			if (currentUrl) {
				const currentPath = currentUrl.split('?')[0]
				if (!currentPath.startsWith('/subpages/login/')) {
					setPostLoginRedirect(currentUrl)
				}
			}
		} catch (e) {}
		uni.reLaunch({ url: '/subpages/login/login' })
		return
	}

	// #ifdef MP-WEIXIN
	// P0：「先浏览后登录」—— 弹窗登录，不跳转页面
	console.warn(`[Token] ${reason}，小程序端弹窗登录`)
	try {
		const currentUrl = getCurrentFullPath()
		if (currentUrl) {
			const currentPath = currentUrl.split('?')[0]
			if (!currentPath.startsWith('/subpages/login/')) {
				setPostLoginRedirect(currentUrl)
			}
		}
	} catch (e) {}
	uni.$emit('SHOW_LOGIN_POPUP', { reason })
	// #endif

	// #ifndef MP-WEIXIN
	console.warn(`[Token] ${reason}，触发静默登录`)
	try {
		const currentUrl = getCurrentFullPath()
		if (currentUrl) {
			const currentPath = currentUrl.split('?')[0]
			if (!currentPath.startsWith('/subpages/login/')) {
				setPostLoginRedirect(currentUrl)
			}
			uni.$emit('REQUEST_SILENT_LOGIN', {
				targetUrl: currentUrl
			})
		} else {
			uni.$emit('REQUEST_SILENT_LOGIN', {})
		}
	} catch (e) {
		try {
			uni.$emit('REQUEST_SILENT_LOGIN', {})
		} catch (ignore) {}
	}
	// #endif
}

/**
 * 重置登录跳转标志（供登录页调用）
 */
export const resetLoginRedirectFlag = () => {
	isRedirectingToLogin = false
	console.log('[Token] 登录跳转标志已重置')
}

/**
 * ✅ P1 #24修复: Token自动刷新机制
 * @returns {Promise<string|null>} 返回新token或null(失败)
 */
const TOKEN_REFRESH_BUFFER_MS = 5 * 60 * 1000

const refreshToken = async (options = {}) => {
	const {
		clearOnFailure = true
	} = options
	// 如果已经在刷新中,返回现有的Promise
	if (isRefreshingToken && refreshTokenPromise) {
		console.log('[Token刷新] 已有刷新任务进行中，等待现有任务完成')
		return refreshTokenPromise
	}

	// 标记正在刷新
	isRefreshingToken = true

	refreshTokenPromise = new Promise(async (resolve, reject) => {
		try {
			const oldToken = uni.getStorageSync('token')
			if (!oldToken) {
				console.error('[Token刷新] 无Token可刷新')
				throw new Error('无Token')
			}

			console.log('[Token刷新] 开始刷新Token...')

			// 调用后端刷新API
			const result = await new Promise((resolveFetch, rejectFetch) => {
				uni.request({
					url: `${baseURL}/user/auth/refreshToken`,
					method: 'POST',
					header: withNgrokSkipHeader({
						'Authorization': oldToken.startsWith('Bearer ') ? oldToken :
							`Bearer ${oldToken}`,
						'Content-Type': 'application/json'
					}),
					timeout: 10000,
					success: (res) => {
						if (res.statusCode === 200 && res.data.code === 200) {
							resolveFetch(res.data)
						} else {
							rejectFetch(new Error(res.data.message ||
								'Token刷新失败'))
						}
					},
					fail: (err) => {
						rejectFetch(err)
					}
				})
			})

			// 保存新Token
			const newToken = result.data
			if (newToken) {
				const tokenWithBearer = newToken.startsWith('Bearer ') ? newToken :
					`Bearer ${newToken}`
				uni.setStorageSync('token', tokenWithBearer)
				console.log('[Token刷新] Token刷新成功')
				resolve(newToken)
			} else {
				throw new Error('返回的Token为空')
			}
		} catch (error) {
			console.error('[Token刷新] Token刷新失败:', error)
			// 后台预刷新失败时保留现有token，避免仍然有效的登录态被误删
			if (clearOnFailure) {
				uni.removeStorageSync('token')
			}
			reject(error)
		} finally {
			// 重置刷新状态
			isRefreshingToken = false
			refreshTokenPromise = null
		}
	})

	return refreshTokenPromise
}

/**
 * 检查Token是否过期或即将过期
 * @returns {string} 'valid' | 'expired' | 'invalid' | 'refresh_needed'
 */
// const checkTokenExpiry = () => {
// 	const token = uni.getStorageSync('token')
// 	if (!token) return 'invalid'

// 	try {
// 		// 移除 "Bearer " 前缀（如果存在）
// 		const tokenString = token.startsWith('Bearer ') ? token.substring(7) : token
// 		// 解析JWT payload (base64解码)
// 		const payload = JSON.parse(atob(tokenString.split('.')[1]))
// 		const expiryTime = payload.exp * 1000 // 转换为毫秒
// 		const now = Date.now()
// 		const oneHourBeforeExpiry = expiryTime - 3600000 // 过期前1小时

// 		// Token已过期
// 		if (now >= expiryTime) {
// 			console.warn('[Token] 已过期，过期时间:', new Date(expiryTime))
// 			return 'expired'
// 		}

// 		// Token即将在1小时内过期（预留刷新时间）
// 		if (now >= oneHourBeforeExpiry) {
// 			console.warn('[Token] 即将过期，过期时间:', new Date(expiryTime))
// 			return 'refresh_needed'
// 		}

// 		// Token有效
// 		return 'valid'
// 	} catch (e) {
// 		console.error('[Token] 解析失败:', e)
// 		return 'invalid'
// 	}
// }

/**
 * 检查Token是否过期或即将过期
 * @returns {string} 'valid' | 'expired' | 'invalid' | 'refresh_needed'
 */
const checkTokenExpiry = () => {
	const token = uni.getStorageSync('token')
	if (!token) return 'invalid'

	try {
		// 移除 "Bearer " 前缀（如果存在）
		const tokenString = token.startsWith('Bearer ') ? token.substring(7) : token
		const parts = tokenString.split('.')

		if (parts.length !== 3) {
			console.warn('[Token] Token非JWT格式，跳过过期校验')
			return 'valid'
		}

		// ✅ 修复：使用兼容的 Base64 解码
		const base64Payload = parts[1]

		// 处理 Base64URL 编码（JWT 使用 Base64URL）
		let base64 = base64Payload.replace(/-/g, '+').replace(/_/g, '/')

		// 添加 padding
		while (base64.length % 4 !== 0) {
			base64 += '='
		}

		// 解码
		let decodedStr
		if (typeof wx !== 'undefined' && wx.base64ToArrayBuffer) {
			// 小程序环境
			const arrayBuffer = wx.base64ToArrayBuffer(base64)
			const uint8Array = new Uint8Array(arrayBuffer)
			decodedStr = ''
			for (let i = 0; i < uint8Array.length; i++) {
				decodedStr += String.fromCharCode(uint8Array[i])
			}
		} else if (typeof window !== 'undefined' && window.atob) {
			// 浏览器环境
			decodedStr = window.atob(base64)
		} else if (typeof Buffer !== 'undefined') {
			// Node.js 环境
			decodedStr = Buffer.from(base64, 'base64').toString('binary')
		} else {
			console.error('[Token] 无法解码Token')
			return 'invalid'
		}

		// 解析 payload
		const payload = JSON.parse(decodedStr)
		const expiryTime = payload.exp * 1000 // 转换为毫秒
		const now = Date.now()
		const refreshThreshold = expiryTime - TOKEN_REFRESH_BUFFER_MS

		// Token已过期
		if (now >= expiryTime) {
			console.warn('[Token] 已过期，过期时间:', new Date(expiryTime))
			return 'expired'
		}

		// Token仅在临近过期时才尝试后台刷新，避免刚登录就触发刷新
		if (now >= refreshThreshold) {
			console.warn('[Token] 即将过期，过期时间:', new Date(expiryTime))
			return 'refresh_needed'
		}

		// Token有效
		return 'valid'
	} catch (e) {
		console.error('[Token] 解析失败:', e)
		return 'valid'
	}
}

// 添加拦截器
const httpInterceptor = {
	invoke(options) {
		// 诊断上传精确匹配当前主API，不进入业务认证、loading或Token刷新。
		if (isNetworkErrorReportRequest(options.url)) return
		// 1. 处理URL - ✅ 修复双斜杠问题
		if (!options.url.startsWith('http')) {
			// 智能拼接URL，避免出现双斜杠
			if (baseURL.endsWith('/') && options.url.startsWith('/')) {
				// baseURL有尾斜杠，url有前斜杠 → 移除url的前斜杠
				options.url = baseURL + options.url.substring(1)
			} else if (!baseURL.endsWith('/') && !options.url.startsWith('/')) {
				// baseURL无尾斜杠，url无前斜杠 → 添加斜杠
				options.url = baseURL + '/' + options.url
			} else {
				// 其他情况直接拼接
				options.url = baseURL + options.url
			}
		}

		// ✅ 判断是否为外部URL（非项目API）
		const isExternalUrl = options.url.startsWith('http') && !options.url.includes(baseURL.replace(
			/^https?:\/\//, '').split('/')[0])

		// 2. 设置超时
		options.timeout = options.timeout || config.timeout

		// // 3. 添加请求头
		// options.header = {
		// 	'source-client': config.sourceClient,
		// 	'Content-Type': 'application/json', // ✅ 修复：确保POST请求使用JSON格式
		// 	...options.header
		// }

		// 3. 添加请求头（兼容文件上传）
		options.header = withNgrokSkipHeader({
			'source-client': config.sourceClient,
			...options.header
		}, options.url)
		// 只对普通请求设置 Content-Type，uploadFile 不设置（让浏览器自动处理 multipart/form-data）
		if (!options.filePath) {
			options.header['Content-Type'] = options.header['Content-Type'] || 'application/json'
		}

		// ✅ 外部URL跳过token验证和loading
		if (isExternalUrl) {
			// 外部URL不显示loading，不验证token
			options.showLoading = false
			console.log(`[HTTP] 外部请求 ${options.method} ${options.url}`)
			return
		}
		//判断是否是搬家相关api,如果是不需要loading
		if (options.url.includes('/move') || options.url.includes('/product/category/')) {
			options.showLoading = false
		}

		// 4. 检查Token状态并添加到请求头
		// 判断是否为登录相关接口，登录接口不需要token验证
		const isLoginUrl = options.url.includes('/auth/') ||
			options.url.includes('/commAuth/') ||
			options.url.includes('/comm/') ||
			options.url.includes('/wx/')
		const isPublicUrl = isPublicRequestUrl(options.url)
		// 需求「修复链接店铺 H5 点电话/微信报错」：H5 访客（无 token）调用匿名可用接口
		// （见 ANONYMOUS_SAFE_REQUEST_URLS）时不能被下面的 redirectToLogin + return false 拦下
		// —— 拦下会导致 uni.request 既不回 success 也不回 fail，await 永远不落地。
		// 这段豁免只在 H5 编译产物中生效，小程序端判断条件与改动前完全一致。
		let isAnonymousSafeUrl = false
		// #ifdef H5
		isAnonymousSafeUrl = isAnonymousSafeRequestUrl(options.url)
		// #endif
		// 【2026-10-30 需求「部分店铺首次打开，异常弹出登录界面」】
		// H5 游客浏览店铺 + 只读请求 → 放行（不带 token 直接发）。
		// 不放行时下面会 redirectToLogin + return false，请求根本不发出去、游客被整页带去登录页。
		let isGuestShopRead = false
		// #ifdef H5
		isGuestShopRead = isGuestShopReadRequest(options)
		// #endif


		if (options.authToken) {
			const explicit = String(options.authToken)
			options.header.Authorization = explicit.startsWith('Bearer ') ? explicit : 'Bearer ' + explicit
			return
		}
		// #ifdef MP-WEIXIN
		if (!isLoginUrl && !isPublicUrl) {
			if (options.skipAuthRedirect && !hasMiniProgramSession() && !uni.getStorageSync('__silent_login_in_progress__')) return false
			return ensureMiniProgramSession().then(authenticated => {
				if (!authenticated) {
					if (!options.skipAuthRedirect) redirectToLogin('登录已过期，请重新登录')
					return false
				}
				const token = String(uni.getStorageSync('token') || '')
				options.header.Authorization = /^Bearer /i.test(token) ? token : `Bearer ${token}`
				// 异步 invoke 的结果会作为原生请求参数，必须保留地址及 success/fail 回调。
				return options
			})
		}
		// #endif
		const token = uni.getStorageSync('token')

		// ✅ 修复: 如果没有token且不是登录URL，统一使用redirectToLogin
		if (!token && !isLoginUrl && !isPublicUrl && !isAnonymousSafeUrl && !isGuestShopRead) {
			try {
				hideLoadingSafe()
			} catch (e) {}

			const silentLoginInProgress = uni.getStorageSync('__silent_login_in_progress__')
			if (silentLoginInProgress) {
				return false
			}

			// ⭐ 核心：页面自己控制登录弹框
			if (options.skipAuthRedirect) {
				console.log('[Token] skipAuthRedirect=true，交由页面处理登录')
				return false
			}

			// #ifdef MP-WEIXIN
			// P0：「先浏览后登录」—— 弹窗登录，等待登录完成后重试请求
			redirectToLogin('请先登录')
			return enqueueAuthRequest().then(() => {
				const newToken = uni.getStorageSync('token')
				if (newToken) {
					options.header = options.header || {}
					options.header.Authorization = newToken.startsWith('Bearer ') ? newToken : `Bearer ${newToken}`
				}
			}).catch(() => {
				return false
			})
			// #endif
			// #ifndef MP-WEIXIN
			redirectToLogin('请先登录')
			return false
			// #endif
		}


		if (token && !isLoginUrl && !isPublicUrl) {
			const tokenStatus = checkTokenExpiry()

			// Token已过期或无效：先尝试自动刷新，失败再跳转登录
			if (tokenStatus === 'expired' || tokenStatus === 'invalid') {
				// #ifdef APP-PLUS
				redirectToLogin('登录已过期，请重新登录')
				return false
				// #endif
				try {
					hideLoadingSafe()
				} catch (e) {}

				console.warn('[Token] Token已过期/无效，尝试自动刷新')

				// 返回 Promise：uni-app 拦截器会等待刷新完成后再决定是否发送请求
				return refreshToken({
					clearOnFailure: true
				}).then(() => {
					console.log('[Token] 自动刷新成功，继续请求')
					const newToken = uni.getStorageSync('token')
					if (newToken) {
						options.header = options.header || {}
						options.header.Authorization = newToken.startsWith('Bearer ') ? newToken : `Bearer ${newToken}`
					}
				}).catch(err => {
					console.error('[Token] 自动刷新失败:', err)
					redirectToLogin('登录已过期，请重新登录')
					return false
				})
			}

			// ✅ P1 #24修复: Token即将过期 - 自动后台刷新
			if (tokenStatus === 'refresh_needed') {
				console.warn('[Token] Token即将过期，触发后台自动刷新')
				// ✅ P1 #24修复: 异步刷新token（不阻塞当前请求，因为token还有效）
			refreshToken({
				clearOnFailure: false
			}).catch(err => {
					console.error('[Token] 后台刷新失败:', err)
					// 刷新失败不影响当前请求，下次过期时会跳转登录
				})
			}

			// 添加Authorization头
			const authToken = token.startsWith('Bearer ') ? token : `Bearer ${token}`
			options.header.Authorization = authToken
		} else if (token && isLoginUrl) {
			// 登录接口如果有token也带上（可能是刷新token的场景）
			const authToken = token.startsWith('Bearer ') ? token : `Bearer ${token}`
			options.header.Authorization = authToken
		}

		// 5. 显示加载状态（带超时保护；默认不弹，仅显示式/自定义文案时才弹）
		if (shouldShowHttpLoading(options)) {
			showLoadingWithTimeout(options)
		}

		console.log(`[HTTP] ${options.method} ${options.url}`)
	}
}

// 注册拦截器
uni.addInterceptor('request', httpInterceptor)
uni.addInterceptor('uploadFile', httpInterceptor)

// ========== 静默登录请求队列（事件驱动，替代轮询）==========
let pendingAuthRequests = []

function enqueueAuthRequest(timeoutMs = 15000) {
	return new Promise((resolve, reject) => {
		const item = { resolve, reject }
		pendingAuthRequests.push(item)
		setTimeout(() => {
			const idx = pendingAuthRequests.indexOf(item)
			if (idx >= 0) {
				pendingAuthRequests.splice(idx, 1)
				reject({ code: 401, message: '登录超时，请稍后重试' })
			}
		}, timeoutMs)
	})
}

function drainAuthQueue(success) {
	const queue = pendingAuthRequests.slice()
	pendingAuthRequests = []
	queue.forEach(({ resolve, reject }) => {
		if (success) {
			resolve()
		} else {
			reject({ code: 401, message: '登录失败，请稍后重试' })
		}
	})
}

// 模块加载时注册全局事件：静默登录完成后自动排空队列
uni.$on('AUTH_READY', () => drainAuthQueue(true))
uni.$on('ACCOUNT_CONTEXT_CHANGED', () => drainAuthQueue(false))
uni.$on('SILENT_LOGIN_FAILED', () => drainAuthQueue(false))

async function ensureAuthBeforeRequest(options = {}) {
	if (options.authToken) return
	const isExternalUrl = typeof options.url === 'string' && /^https?:\/\//i.test(options.url) && !options.url
		.startsWith(baseURL)
	if (isExternalUrl) return

	const isLoginUrl = typeof options.url === 'string' && (
		options.url.includes('/auth/') ||
		options.url.includes('/commAuth/') ||
		options.url.includes('/comm/') ||
		options.url.includes('/wx/')
	)
	if (isLoginUrl) return

	const token = uni.getStorageSync('token')
	// #ifdef H5
	// 公开接口 / 匿名可用接口 / 店铺访客只读请求（链接店铺 H5 落地页访客无 token 时不要排队等静默登录）
	// 【2026-10-30】新增 isGuestShopReadRequest：游客逛店时的只读请求直接放行，
	// 不再因为没有 token 就被挂进登录队列、最后抛 401 把人带去登录页。
	if (!token && (isPublicRequestUrl(options.url) || isAnonymousSafeRequestUrl(options.url)
		|| isGuestShopReadRequest(options))) return

	// 【2026-10-31 修复「游客点需登录的按钮后一直转圈、没有任何提示」】
	// 走到这里说明：H5 + 无 token + 既不是公开/匿名接口，也不是访客只读请求 —— 即游客发起的写操作。
	// 原实现会一路走到本函数末尾的 await enqueueAuthRequest()：它要等"静默登录完成"，
	// 而 H5 访客永远不会自动登录，于是这个 await 永远不返回 —— 请求既不发出也不失败，
	// 调用方的 Promise 永不落地，表现为按钮一直转圈、页面无任何反馈（既有 bug）。
	// 现在直接抛 401 让调用方 catch 收尾（页面给出自己的提示/降级）；
	// 是否弹登录引导仍由按钮层的「访客按钮登录模式」负责，这里不会自动跳登录页。
	if (!token && isGuestShopBrowseContext()) {
		if (options.showError !== false) {
			try {
				uni.showToast({ title: '请先登录', icon: 'none', duration: 2000 })
			} catch (e) {}
		}
		throw { code: 401, message: '请先登录', silent: true }
	}
	// #endif

	// #ifdef MP-WEIXIN
	if (isPublicRequestUrl(options.url)) return
	if (options.skipAuthRedirect && !hasMiniProgramSession() && !uni.getStorageSync('__silent_login_in_progress__')) {
		throw { code: 401, message: '请先登录', silent: true }
	}
	if (!await ensureMiniProgramSession()) {
		if (!options.skipAuthRedirect) redirectToLogin('登录已过期，请重新登录')
		throw { code: 401, message: '请先登录', silent: true }
	}
	return
	// #endif

	// #ifdef APP-PLUS
	if (!isPublicRequestUrl(options.url) && (!token || ['expired', 'invalid'].includes(checkTokenExpiry()))) {
		if (!options.skipAuthRedirect) redirectToLogin('登录已过期，请重新登录')
		throw { code: 401, message: '登录已过期，请重新登录' }
	}
	if (!token) return
	// #endif
	if (token) return

	const silentLoginInProgress = uni.getStorageSync('__silent_login_in_progress__')

	// #ifdef MP-WEIXIN
	// P0：「先浏览后登录」—— 不在此处强制触发静默登录
	// 仅等待已在进行的静默登录，否则直接放行交给拦截器弹窗处理
	if (silentLoginInProgress) {
		await enqueueAuthRequest()
	}
	return
	// #endif

	if (silentLoginInProgress) {
		await enqueueAuthRequest()
		return
	}

	try {
		const currentUrl = getCurrentFullPath()
		if (currentUrl) setPostLoginRedirect(currentUrl)
	} catch (e) {}
	try {
		uni.$emit('REQUEST_SILENT_LOGIN', {})
	} catch (e) {}

	await enqueueAuthRequest()
}

/**
 * 处理响应数据
 */
const handleResponse = (res, options) => {
	// 隐藏加载状态
	if (shouldShowHttpLoading(options)) {
		// ✅ 安全关闭loading
		try {
			hideLoadingSafe()
		} catch (e) {
			// 忽略hideLoading错误
		}
	}

	// 成功状态码
	// ✅ 生产级修复: 使用严格相等(===)确保类型安全
	if (res.statusCode >= 200 && res.statusCode < 300 && res.data.code === 200) {
		return {
			success: res.data.success,
			code: res.data.code,
			message: res.data.message || '请求成功',
			data: res.data.data
		}
	}

	// ✅ 修复: HTTP 200 但业务码 401（后端返回"未登录"）→ 等同于 HTTP 401，触发登录流程
	if (res.statusCode >= 200 && res.statusCode < 300 && res.data && res.data.code === 401) {
		console.error('[HTTP] 业务码401，触发登录流程')
		const requestUrl = (options && options.url) || ''
		const currentUrl = getCurrentFullPath()
		const publicRequest = isPublicRequestUrl(requestUrl)
		const publicEntry = currentUrl && isPublicEntryUrl(currentUrl)
		if (!publicRequest && !publicEntry && !options.skipAuthRedirect) {
			redirectToLogin('登录已过期，请重新登录')
		}
		throw {
			code: 401,
			message: res.data.message || '未登录',
			data: res.data
		}
	}

	// 当调用方要求自行处理业务错误时（resolveOnBusinessError: true），
	// HTTP正常但业务码非200的情况，直接resolve返回，不走handleError/throw
	if (options.resolveOnBusinessError && res.statusCode >= 200 && res.statusCode < 300) {
		return {
			success: false,
			code: res.data.code,
			message: res.data.message || res.data.msg || '请求失败',
			data: res.data.data
		}
	}

	// 错误处理
	return handleError(res, options)
}

/**
 * 统一错误处理
 * @param {Object} res - 响应对象
 * @param {Object} options - 请求选项
 * @param {Boolean} options.showError - 是否显示错误提示，默认true
 */
const handleError = (res, options = {}) => {
	let errorMessage = '请求错误'
	let errorCode = res.statusCode
	// 根据状态码处理错误
	const errorMap = {
		401: '未授权，请重新登录',
		403: '拒绝访问',
		404: '请求资源不存在',
		405: '请求方法不允许',
		408: '请求超时',
		500: '服务器内部错误',
		502: '网关错误',
		503: '服务不可用',
		504: '网关超时'
	}

	errorMessage = errorMap[res.statusCode] ||
		res.data?.message ||
		res.data?.msg ||
		'请求错误'

	// 最终过滤：确保不展示英文技术消息，支持 errorContext 场景化文案
	errorMessage = toUserMessage(
		{ errMsg: errorMessage, message: errorMessage, statusCode: res.statusCode, data: res.data },
		options.errorContext
	)

	// 控制台输出完整错误（供开发者调试）
	logError('HandleError', {
		errMsg: errorMessage,
		statusCode: res.statusCode,
		data: res.data,
		message: res.data?.message || res.data?.msg
	})

	// 显示错误提示（可通过 options.showError: false 禁用）
	if (res.statusCode !== 401 && options.showError !== false) {
		uni.showToast({
			icon: 'none',
			title: errorMessage,
			duration: 3000
		})
	}

	// ✅ 修复：401处理 - 统一跳转登录页
	if (res.statusCode === 401) {
		console.error('[HTTP] 401未授权错误，token可能已失效')
		const requestUrl = (options && options.url) || ''
		const currentUrl = getCurrentFullPath()
		const publicRequest = isPublicRequestUrl(requestUrl)
		const publicEntry = currentUrl && isPublicEntryUrl(currentUrl)
		if (!publicRequest && !publicEntry && !options.skipAuthRedirect) {
			redirectToLogin('登录已过期，请重新登录')
		}
	}

	throw {
		code: errorCode,
		message: errorMessage,
		data: res.data,
		response: res
	}
}

/**
 * 统一的HTTP请求方法
 */
export const http = (options) => {
	// 可选的页面请求作用域；取消仅影响显式加入此作用域的读取请求。
	const requestScope = options && options.requestScope
	const cancelled = () => requestScope && requestScope.cancelled
	const cancellation = () => ({ cancelled: true, message: '页面请求已取消' })
	let requestTask = null
	let requestDone = false
	const releaseTask = () => {
		requestDone = true
		if (requestScope) requestScope.tasks.delete(requestTask)
	}
	const requestAccountEpoch = Number(uni.getStorageSync('__account_epoch__') || 0)
	// 性能埋点：旁路统计接口耗时（排除埋点上报接口自身，避免循环）
	const requestUrl = (options && options.url) || '';
	const isPerfReport = typeof requestUrl === 'string' && requestUrl.indexOf('/api/log/perf') !== -1;
	const requestStartAt = Date.now();
	let networkRequest = null;
	const reportRequestDuration = (success) => {
		if (isPerfReport) return;
		try {
			// 脱敏：只上报路径，去掉查询参数（避免 userId/推荐码等敏感数据入库）
			const safeUrl = String(requestUrl || '').split('?')[0].split('#')[0];
			perfMonitor.reportApi(safeUrl, Date.now() - requestStartAt, success);
		} catch (e) { /* 埋点异常静默 */ }
	};
	return new Promise((resolve, reject) => {
		Promise.resolve()
			.then(() => {
				if (cancelled()) throw cancellation()
				return ensureAuthBeforeRequest(options || {})
			})
			.then(() => {
				if (cancelled()) throw cancellation()
				options = {
					...options,
					url: buildRequestUrl(options.url)
				}
				networkRequest = beginNetworkRequest(options)
				const nativeOptions = { ...options }
				delete nativeOptions.requestScope
				// #ifdef MP-WEIXIN
				const sentToken = uni.getStorageSync('token') || ''
				// #endif
				requestTask = uni.request({
					...nativeOptions,
					success: (res) => {
						releaseTask()
						if (cancelled()) { reject(cancellation()); return }
						try {
							if (!options.authToken && requestAccountEpoch !== Number(uni.getStorageSync('__account_epoch__') || 0)) {
								throw {code:409, message:'账号已切换，请刷新页面'}
							}
							// #ifdef MP-WEIXIN
							const unauthorized = res.statusCode === 401 || (res.data && Number(res.data.code) === 401)
							const canRecover = !options.authToken && !options.skipAuthRedirect && !options._miniAuthRetried &&
								!isPublicRequestUrl(options.url) && !/\/(?:auth|commAuth|comm|wx)\//.test(options.url) && canMiniProgramSilentLogin()
							if (unauthorized && canRecover) {
								reportRequestDuration(false)
								ensureMiniProgramSession({ force: true, rejectedToken: sentToken }).then(authenticated => {
									if (cancelled()) throw cancellation()
									if (requestAccountEpoch !== Number(uni.getStorageSync('__account_epoch__') || 0)) throw { code:409, message:'账号已切换，请刷新页面' }
									if (!authenticated) {
										redirectToLogin('登录已过期，请重新登录')
										throw { code:401, message:'请先登录', silent:true }
									}
									return http({ ...options, _miniAuthRetried: true })
								}).then(resolve, reject)
								return
							}
							// 重试仍被拒绝时直接引导登录，不再发起第二轮静默登录。
							if (unauthorized && options._miniAuthRetried && canMiniProgramSilentLogin()) {
								rejectMiniProgramSession(sentToken)
								if (!isRedirectingToLogin) {
									isRedirectingToLogin = true
									uni.$emit('SHOW_LOGIN_POPUP', { reason: '登录状态无效，请重新登录' })
								}
								throw { code:401, message:'请先登录', silent:true }
							}
							// #endif
							const result = handleResponse(res, options)
							try {
								invalidateMovedMarksAfterDeletion(options, result)
							} catch (error) {
								console.warn('[搬家标记] 删除后清理缓存失败', error)
							}
							reportRequestDuration(true)
							resolve(result)
						} catch (error) {
							if (res.statusCode >= 500 || /网络/.test(error && error.message || '')) {
								recordNetworkFailure(networkRequest, error, res.statusCode)
							}
							reportRequestDuration(false)
							reject(error)
						}
					},
					fail: (err) => {
						releaseTask()
						if (cancelled()) { reject(cancellation()); return }
						recordNetworkFailure(networkRequest, err)
						reportRequestDuration(false)
						// 隐藏加载状态
						if (shouldShowHttpLoading(options)) {
							// ✅ 安全关闭loading
							try {
								hideLoadingSafe()
							} catch (e) {
								// 忽略hideLoading错误
							}
						}

						// 控制台输出原始错误（供开发者调试）
						logError('RequestFail', err)

						// 翻译为中文用户消息，支持 errorContext 场景化文案
						const errorMessage = toUserMessage(err, options.errorContext)

						// 交互类请求（showError !== false）才弹 toast
						if (options.showError !== false) {
							uni.showToast({
								title: errorMessage,
								icon: 'none',
								duration: 3000
							})
						}

						reject({
							code: -1,
							message: errorMessage,
							error: err
						})
					}
				})
				if (requestScope && !requestDone && requestTask) {
					requestScope.tasks.add(requestTask)
					if (cancelled() && typeof requestTask.abort === 'function') requestTask.abort()
				}
			})
			.catch(reject)
	})
}

/**
 * GET请求
 */
export const get = (url, data = {}, options = {}) => {
	return http({
		url,
		data,
		method: 'GET',
		...options
	})
}

/**
 * POST请求
 */
export const post = (url, data = {}, options = {}) => {
	return http({
		url,
		data,
		method: 'POST',
		...options
	})
}

/**
 * PUT请求
 */
export const put = (url, data = {}, options = {}) => {
	return http({
		url,
		data,
		method: 'PUT',
		...options
	})
}

/**
 * DELETE请求
 */
export const del = (url, data = {}, options = {}) => {
	return http({
		url,
		data,
		method: 'DELETE',
		...options
	})
}

/**
 * 上传文件
 */
export const upload = (url, filePath, name = 'file', formData = {}, options = {}) => {
	return new Promise((resolve, reject) => {
		// 处理URL
		let finalUrl = url
		if (!url.startsWith('http')) {
			finalUrl = baseURL + (baseURL.endsWith('/') && url.startsWith('/') ?
				url.substring(1) :
				(!baseURL.endsWith('/') && !url.startsWith('/') ? `/${url}` : url))
		}

		finalUrl = finalUrl.trim().replace(/\s+/g, '')

		// 获取token
		const token = uni.getStorageSync('token')
		let authHeader = {}
		if (token) {
			const authToken = token.startsWith('Bearer ') ? token : `Bearer ${token}`
			authHeader.Authorization = authToken
		}

		// 显示加载
		if (options.showLoading !== false) {
			uni.showLoading({
				title: options.loadingText || '上传中...',
				mask: true
			})
		}

		const uploadHeader = withNgrokSkipHeader({
			'source-client': config.sourceClient,
			...authHeader,
			...options.header
		}, finalUrl)

		// 原生 multipart 会把空值序列化为字面量，导致可选整数参数绑定失败。
		// 仅省略 null/undefined，保留 0、false 和空字符串，也不修改调用方表单。
		const uploadFormData = {}
		Object.keys(formData || {}).forEach((key) => {
			const value = formData[key]
			if (value !== null && value !== undefined) uploadFormData[key] = value
		})

		uni.uploadFile({
			url: finalUrl,
			filePath,
			name,
			formData: uploadFormData,
			timeout: options.timeout || config.timeout, // ✅ 生产级修复: 应用timeout配置到上传请求
			header: uploadHeader,
			success: (res) => {
				try {
					// 尝试解析JSON响应
					let responseData = res.data
					if (typeof res.data === 'string') {
						try {
							responseData = JSON.parse(res.data)
						} catch (e) {
							responseData = {
								data: res.data
							}
						}
					}
					if (res.statusCode >= 200 && res.statusCode < 300) {
						resolve({
							...responseData,
							success: responseData && responseData.success !== false &&
								(responseData.code == null || Number(responseData.code) === 200),
							code: responseData.code,
							message: responseData.message || '上传成功',
							data: responseData.data !== undefined ? responseData.data : responseData
						})
					} else {
						reject(handleError(res))
					}
				} catch (error) {
					reject(error)
				}
			},
			fail: (err) => {
				// ✅ 安全关闭loading
				try {
					hideLoadingSafe()
				} catch (e) {
					// 忽略hideLoading错误
				}
				reject({
					code: -1,
					message: err.errMsg || '上传失败',
					error: err
				})
			}
		})
	})
}
/**
 * 批量上传文件
 */
export const uploadMultiple = (url, filePaths, name = 'files', formData = {}, options = {}) => {
	return new Promise((resolve, reject) => {
		// 显示加载
		if (options.showLoading !== false) {
			uni.showLoading({
				title: options.loadingText || `上传中(0/${filePaths.length})...`,
				mask: true
			})
		}

		const results = []
		let completedCount = 0
		let hasError = false

		// 逐个上传文件
		filePaths.forEach((filePath, index) => {
			upload(url, filePath, name, formData, {
					...options,
					showLoading: false // 禁用单个上传的loading，使用统一的loading
				})
				.then(result => {
					if (hasError) return // 如果已经有错误，不再处理后续结果

					completedCount++
					results[index] = {
						success: true,
						data: result,
						filePath
					}

					// 更新loading提示
					if (options.showLoading !== false) {
						uni.showLoading({
							title: options.loadingText ||
								`上传中(${completedCount}/${filePaths.length})...`,
							mask: true
						})
					}

					// 所有文件上传完成
					if (completedCount === filePaths.length) {
						// ✅ 安全关闭loading
						try {
							hideLoadingSafe()
						} catch (e) {
							// 忽略hideLoading错误
						}
						resolve({
							success: true,
							data: results,
							message: `成功上传 ${completedCount} 个文件`
						})
					}
				})
				.catch(error => {
					if (hasError) return // 如果已经有错误，不再处理后续错误

					hasError = true
					// ✅ 安全关闭loading
					try {
						hideLoadingSafe()
					} catch (e) {
						// 忽略hideLoading错误
					}

					// 记录当前文件的上传结果
					results[index] = {
						success: false,
						error,
						filePath
					}

					// 可以选择是否继续上传其他文件
					if (options.continueOnError) {
						// 继续上传其他文件
						hasError = false
						completedCount++

						if (completedCount === filePaths.length) {
							// ✅ 安全关闭loading
							try {
								hideLoadingSafe()
							} catch (e) {
								// 忽略hideLoading错误
							}
							resolve({
								success: true,
								data: results,
								message: `上传完成，${results.filter(r => r.success).length} 个成功，${results.filter(r => !r.success).length} 个失败`
							})
						}
					} else {
						// 立即失败
						reject({
							code: -1,
							message: `第 ${index + 1} 个文件上传失败: ${error.message}`,
							error,
							completedResults: results.filter(Boolean)
						})
					}
				})
		})
	})
}
/**
 * 下载文件
 */
export const download = (url, options = {}) => {
	return new Promise((resolve, reject) => {
		uni.downloadFile({
			url: url.startsWith('http') ? url : baseURL + url,
			success: (res) => {
				if (res.statusCode === 200) {
					resolve({
						success: true,
						tempFilePath: res.tempFilePath,
						data: res.data
					})
				} else {
					reject(handleError(res))
				}
			},
			fail: reject
		})
	})
}

/**
 * 图片相关方法
 */
export const image = {
	/**
	 * 上传图片
	 */
	upload: (url, filePath, formData = {}, options = {}) => {
		return upload(url, filePath, 'file', formData, {
			loadingText: '图片上传中...',
			...options
		})
	},
	/**
	 * 批量上传图片
	 */
	uploadMultiple: (url, filePaths, formData = {}, options = {}) => {
		return uploadMultiple(url, filePaths, 'files', formData, {
			loadingText: '图片上传中...',
			...options
		})
	},

	uploadFromUrl: (url, path = 'images/product', sourceType = 3, createVideoCover = false, options) => {
		return new Promise((resolve, reject) => {
			uni.request({
				url: baseURL + '/local-file/upload/from-url',
				method: 'POST',
				data: {
					url,
					path,
					sourceType,
					createVideoCover
				},
				header: withNgrokSkipHeader({
					'Authorization': uni.getStorageSync('token') || '',
					'Content-Type': 'application/json'
				}),
				success: (res) => {
					if (res.statusCode === 200 && res.data && res.data.code === 200) {
						resolve(res.data)
					} else {
						reject(res.data || { message: '上传失败' })
					}
				},
				fail: (err) => {
					reject(err)
				},
				...options
			})
		})
	},

	/**
	 * 预览图片
	 */
	preview: (urls, current = 0) => {
		uni.previewImage({
			urls: Array.isArray(urls) ? urls : [urls],
			current,
			indicator: 'default',
			loop: false
		})
	},

	/**
	 * 获取图片信息
	 */
	getInfo: (src) => {
		return new Promise((resolve, reject) => {
			uni.getImageInfo({
				src,
				success: resolve,
				fail: reject
			})
		})
	},

	/**
	 * 选择图片
	 */
	choose: (options = {}) => {
		return new Promise((resolve, reject) => {
			uni.chooseImage({
				count: 9,
				sizeType: ['original', 'compressed'],
				sourceType: ['album', 'camera'],
				...options,
				success: resolve,
				fail: reject
			})
		})
	},

	/**
	 * 压缩图片
	 */
	compress: (src, quality = 80) => {
		return new Promise((resolve, reject) => {
			uni.compressImage({
				src,
				quality,
				success: resolve,
				fail: reject
			})
		})
	}
}

/**
 * 工具方法
 */
export const httpUtils = {
	// 设置baseURL
	setBaseURL: (newBaseURL) => {
		baseURL = newBaseURL
	},

	// 获取baseURL
	getBaseURL: () => baseURL,

	// 设置默认超时时间
	setTimeout: (timeout) => {
		config.timeout = timeout
	},

	// 设置默认加载文本
	setLoadingText: (text) => {
		config.defaultLoadingText = text
	},
}
export default {
	http,
	get,
	post,
	put,
	del,
	upload,
	download,
	image,
	httpUtils,
}
