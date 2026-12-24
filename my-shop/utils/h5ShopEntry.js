/**
 * H5「链接店铺」入口判定与目标地址组装。
 *
 * 背景（甲方 2026-09-28 反馈「游客打开链接店铺被要求登录」）：
 * 本项目 H5 用的是 **history 路由**（manifest.json → h5.router.mode = 'history'），
 * 所以链接店铺的真实入口是**路径段**（如 https://31.100xc.top/a31485i8）。
 * 而 H5 落地页 pages/index/start.vue 当时只识别 `#/subpages/user/user?…shopLink=`
 * 这种 **hash 形式**，短链进来 hash 为空 → 落到「无 token → reLaunch 登录页」，
 * 游客还没看到店铺就被拦到登录页（实测线上 /a31485i8 最终停在登录页）。
 *
 * 这里把「是不是链接店铺入口」「该跳到哪个地址」的判断收成一处，App.vue 与 start.vue 共用，
 * 避免两处口径再次不一致。所有函数都做了非浏览器环境保护，小程序 / App 端调用返回空值即可。
 */

import baseURL from '@/utils/BaseUrl.js'

/**
 * 这些首段是静态资源 / 已注册路由，不能当成相册后缀。
 *
 * 【2026-10-30 需求「部分店铺首次打开，异常弹出登录界面」】
 * 原来这里还把 pages / subpages / uni_modules 当保留段，但后端店铺后缀保留词表
 * （ShopLinkValidationServiceImpl.RESERVED_KEYWORDS）里并没有这三个词，
 * 商家完全可以合法地把后缀取成 pages/subpages/uni_modules —— 那种店铺的相册网址
 * （https://域名/pages）会被前端判成"不是店铺入口"，游客于是被丢去登录页。
 * 现在前端去掉这三个误判（真实路由都是多段路径，已在下面的"/"判断里被排除），
 * 同时后端把这三个词补进保留词表，避免再产生新的这类后缀。
 */
const RESERVED_FIRST_SEGMENTS = /^(api|static|assets)$/i

/** 相册后缀允许的字符（与后端一致：字母数字与下划线、连字符） */
const SHOP_LINK_PATTERN = /^[A-Za-z0-9_-]{3,64}$/

/**
 * 取「路径段 = 相册后缀」的短链入口。
 *
 * @returns {string} 相册后缀；不是短链入口时返回 ''
 */
export function getH5ShortLinkFromPath() {
	try {
		if (typeof window === 'undefined' || !window.location) return ''
		const pathname = window.location.pathname || ''
		const normalized = pathname.replace(/^\/+|\/+$/g, '')
		if (!normalized || normalized.indexOf('/') >= 0 || normalized.indexOf('.') >= 0) return ''
		if (RESERVED_FIRST_SEGMENTS.test(normalized)) return ''
		if (!SHOP_LINK_PATTERN.test(normalized)) return ''
		return normalized
	} catch (e) {
		return ''
	}
}

/**
 * 取「裸自有域名」入口：无路径段、无 hash 路由的根路径访问。
 *
 * @returns {string} hostname；不是裸域名（或本机/ IP 直连）时返回 ''
 */
export function getH5BareHost() {
	try {
		if (typeof window === 'undefined' || !window.location) return ''
		const pathname = String(window.location.pathname || '').replace(/^\/+|\/+$/g, '')
		// 有路径段时交给「路径 = 相册后缀」那条入口
		if (pathname) return ''
		const hash = String(window.location.hash || '')
		if (hash && hash !== '#' && hash !== '#/') return ''
		const host = String(window.location.hostname || '').trim().toLowerCase()
		if (!host) return ''
		if (host === 'localhost' || host.endsWith('.localhost')) return ''
		// IP 直连（没有绑定自有域名）不做域名解析
		if (/^\d{1,3}(\.\d{1,3}){3}$/.test(host) || host.indexOf(':') >= 0) return ''
		if (host.indexOf('.') < 0) return ''
		return host
	} catch (e) {
		return ''
	}
}

/**
 * 该 host 是否就是后端 API 域名（平台自己的域名，不是商户绑定的自有域名）。
 * 平台的聚合端（web 端）不应该被当成某家店铺去解析。
 */
export function isPlatformApiHost(host) {
	try {
		const apiHost = String(baseURL || '')
			.replace(/^https?:\/\//i, '')
			.split('/')[0]
			.split(':')[0]
			.trim()
			.toLowerCase()
		return !!apiHost && apiHost === host
	} catch (e) {
		return false
	}
}

/**
 * 组装「进入某店铺」的 H5 路由地址。
 *
 * `from=share` 是店铺页判定"访客进店"的标记（subpages/user/user.vue:2428），
 * 少了它店铺页会按"店主视角"处理。
 *
 * @param {string} shopLink 相册后缀
 * @returns {string} 形如 /subpages/user/user?from=share&shopLink=xxxx
 */
export function buildShopEntryPath(shopLink) {
	return `/subpages/user/user?from=share&shopLink=${encodeURIComponent(shopLink || '')}`
}

/**
 * 自有域名反查的「结论原因」。
 *
 * 【2026-10-30 需求「部分店铺首次打开，异常弹出登录界面」】
 * 背景：原实现把所有失败（404 未绑定 / 403 未生效 / 超时 / 5xx）都吞成空串，
 * 调用方只能得出"这个域名不是店铺"→ 无 token 时直接 reLaunch 登录页。
 * 于是**已绑定自有域名**的店铺，在「域名未审核通过 / 未部署生效 / 协议不匹配 / 首屏网络抖动」
 * 时，游客一打开就看到登录界面（＝甲方说的"部分店铺首次打开异常弹出登录"）。
 * 现在把后端结论分类，调用方才能分别处理：提示页、自动纠正协议，或按平台 Web 处理。
 */
export const DOMAIN_LOOKUP_REASON = {
	/** 已绑定且已生效（审核通过 + 部署 ACTIVE + 协议一致），可以进店铺 */
	FOUND: 'FOUND',
	/** 后端明确 404「该域名没有绑定店铺」：真的是平台域名/没绑店，按平台 Web 处理 */
	NOT_BOUND: 'NOT_BOUND',
	/** 后端 404 且提示「该域名绑定的协议是 http/https」：访问协议与绑定协议不一致 */
	PROTOCOL_MISMATCH: 'PROTOCOL_MISMATCH',
	/** 后端 403「该域名尚未审核通过或尚未部署生效」：域名在配置中，不该把游客丢去登录页 */
	NOT_READY: 'NOT_READY',
	/** 超时 / 网络错误 / 5xx / 响应无法解析：属于临时故障，也不该直接落登录页 */
	FAILED: 'FAILED'
}

/** 域名反查结果缓存：{ host, at, ttl, result }（ttl 按结论不同，见 resolveShopLinkByDomain） */
let domainLookupCache = { host: '', at: 0, ttl: 0, result: null }

/**
 * 把 by-domain 接口的响应归类成 DOMAIN_LOOKUP_REASON + 可读信息。
 *
 * 后端两种错误风格都要兼容：
 *   · 业务错误走 HTTP 200 + {success:false, code:404, message:'该域名没有绑定店铺'}；
 *   · 也可能直接是 HTTP 4xx/5xx。
 *
 * @param {object} res uni.request 的 success 回调对象（含 statusCode / data）
 * @param {string} protocol 本次访问使用的协议 http|https
 * @returns {{reason:string, shopLink:string, boundProtocol:string, message:string, status:number}}
 */
function classifyDomainLookupResponse(res, protocol) {
	const status = Number(res && res.statusCode) || 0
	let body = res && res.data
	if (typeof body === 'string') {
		try {
			body = JSON.parse(body)
		} catch (e) {
			body = null
		}
	}
	const message = String((body && (body.message || body.msg)) || '').trim()
	const code = Number(body && body.code) || 0
	const shopLink = body && body.success && body.data ? String(body.data.shopLink || '') : ''
	if (shopLink) {
		return { reason: DOMAIN_LOOKUP_REASON.FOUND, shopLink, boundProtocol: protocol, message, status }
	}
	// 协议不匹配：后端文案固定为「该域名绑定的协议是 http，请用 http://xxx 访问」
	const protocolMatch = message.match(/绑定的协议是\s*(https?)/i)
	if (protocolMatch) {
		return {
			reason: DOMAIN_LOOKUP_REASON.PROTOCOL_MISMATCH,
			shopLink: '',
			boundProtocol: String(protocolMatch[1]).toLowerCase(),
			message,
			status
		}
	}
	if (message.indexOf('尚未审核通过') >= 0 || message.indexOf('尚未部署') >= 0 || code === 403 || status === 403) {
		return { reason: DOMAIN_LOOKUP_REASON.NOT_READY, shopLink: '', boundProtocol: '', message, status }
	}
	// 「域名已绑定生效，但店铺的相册后缀没设置」也属于"配置不完整"，不能让游客看到登录页：
	// 后端这类错误同样是 404，但文案是「店铺链接后缀未设置」，必须优先于下面的 NOT_BOUND 判定。
	if (message.indexOf('店铺链接后缀') >= 0) {
		return { reason: DOMAIN_LOOKUP_REASON.NOT_READY, shopLink: '', boundProtocol: '', message, status }
	}
	if (message.indexOf('没有绑定店铺') >= 0 || code === 404 || status === 404) {
		return { reason: DOMAIN_LOOKUP_REASON.NOT_BOUND, shopLink: '', boundProtocol: '', message, status }
	}
	return { reason: DOMAIN_LOOKUP_REASON.FAILED, shopLink: '', boundProtocol: '', message, status }
}

/**
 * 问后端：这个域名绑的是哪家店（返回分类后的结论）。
 *
 * 刻意**不用** utils/http.js：http.js → utils/login-redirect.js → 本文件，
 * 从本文件再 import http.js 会形成三模块循环依赖（打包器解析顺序一变就拿到 undefined）。
 * 该接口是公开接口（无需 token），所以直接用 uni.request 打一次即可。
 */
function requestShopLinkByDomain(host, protocol) {
	const protocolValue = protocol === 'https' ? 'https' : 'http'
	const failed = { reason: DOMAIN_LOOKUP_REASON.FAILED, shopLink: '', boundProtocol: '', message: '', status: 0 }
	try {
		if (typeof uni === 'undefined' || !uni.request) return Promise.resolve(failed)
		return new Promise((resolve) => {
			uni.request({
				url: `${baseURL}/public/shop/by-domain/${encodeURIComponent(host)}`,
				method: 'GET',
				data: { protocol: protocolValue },
				timeout: 10000,
				success: (res) => {
					try {
						resolve(classifyDomainLookupResponse(res, protocolValue))
					} catch (e) {
						resolve(failed)
					}
				},
				fail: () => resolve(failed)
			})
		})
	} catch (e) {
		return Promise.resolve(failed)
	}
}

/**
 * 裸域名 → 该域名绑定的店铺后缀。
 *
 * 后端 `/public/shop/by-domain/{host}` 只在「审核通过 + 部署生效」时才返回店铺
 * （甲方第 6 条门禁）。
 *
 * 【2026-10-30 需求「部分店铺首次打开，异常弹出登录界面」】
 * 返回值从"相册后缀字符串"升级为**带原因的对象**，调用方（App.vue / start.vue）
 * 才能区分「未绑定（按平台 Web 处理）」和「已绑定但未生效 / 协议不匹配 / 请求失败」——
 * 后三种情况以前都被当成"没绑店"，游客就被丢去登录页。
 *
 * 缓存策略也一并修正（原来只要有一次失败就负缓存 60 秒，网络抖一下整分钟都进不去）：
 *   · NOT_BOUND（后端明确没绑）：缓存 60 秒，避免重复打接口；
 *   · NOT_READY / PROTOCOL_MISMATCH：缓存 10 秒，让商家改完配置后很快生效；
 *   · FAILED（超时/网络/5xx）：只缓存 3 秒，仅用于抑制同一瞬间的重复请求。
 *
 * @param {string} host hostname
 * @returns {Promise<{reason:string, shopLink:string, boundProtocol:string, message:string, status:number}>}
 *          reason 取值见 DOMAIN_LOOKUP_REASON；只有 reason=FOUND 时 shopLink 非空
 */
export async function resolveShopLinkByDomain(host) {
	const failed = { reason: DOMAIN_LOOKUP_REASON.FAILED, shopLink: '', boundProtocol: '', message: '', status: 0 }
	if (!host) return failed
	const cached = domainLookupCache
	if (cached.result && cached.host === host && Date.now() - cached.at < cached.ttl) {
		return cached.result
	}

	let protocol = 'http'
	try {
		protocol = String((window.location && window.location.protocol) || '').replace(':', '')
	} catch (e) {}

	const result = await requestShopLinkByDomain(host, protocol)
	let ttl = 10000
	if (result.reason === DOMAIN_LOOKUP_REASON.NOT_BOUND) ttl = 60000
	else if (result.reason === DOMAIN_LOOKUP_REASON.FAILED) ttl = 3000
	domainLookupCache = { host, at: Date.now(), ttl, result }
	return result
}

/**
 * 兼容旧调用方的薄封装：只要相册后缀。
 * 新代码请直接用 resolveShopLinkByDomain（需要区分失败原因）。
 *
 * @param {string} host hostname
 * @returns {Promise<string>} 相册后缀；没有绑定 / 未生效 / 请求失败时返回 ''
 */
export async function resolveShopLinkByBareHost(host) {
	const result = await resolveShopLinkByDomain(host)
	return result && result.reason === DOMAIN_LOOKUP_REASON.FOUND ? result.shopLink : ''
}

export default {
	getH5ShortLinkFromPath,
	getH5BareHost,
	isPlatformApiHost,
	buildShopEntryPath,
	resolveShopLinkByDomain,
	resolveShopLinkByBareHost
}
