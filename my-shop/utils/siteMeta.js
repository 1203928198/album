/**
 * 平台总站（聚合平台）站点信息：浏览器标题 / 图标 / keywords / description。
 *
 * 需求背景（甲方 2026-10「Web平台总站配置（聚合平台，和独立外链店铺配置隔离，互不干扰）」）：
 *   1) 管理端「系统设置 → 官网配置」把 4 项写进 system_config（website_name / website_favicon /
 *      website_keyword / website_describe），写完即持久化；
 *   2) 平台总站（甲方已确认 = 本项目 my-shop 的 H5）读取并作用到浏览器标题、浏览器图标、SEO meta；
 *   3) **外链店铺页继续读各自店铺配置**——店铺页的标题/图标/关键词/描述由
 *      subpages/user/user.vue#applyH5LinkMeta + utils/linkShopEntryMeta.js 负责，
 *      本模块遇到店铺链接上下文一律不插手，避免"总站配置把商家自己配的标题盖掉"。
 *
 * 为什么需要本模块：此前 website_* 四个键**只有管理端在写，没有任何读取方**——H5 首页标题写死在
 * 构建产物里（实测 https://3.100xc.top/ 返回 <title>微微云相册</title>），meta 与 favicon 完全缺失。
 *
 * 生效范围：仅 H5。小程序 / APP 没有"浏览器标题/图标/meta"的概念，调用即返回。
 */

import { get } from '@/utils/http'
import baseUrl from '@/utils/BaseUrl'
// 「路径段 = 相册后缀」的短链入口判定（App.vue / start.vue 共用同一份口径）。
// 只在 isShopLinkContext 里用到：短链进店（https://31.100xc.top/<后缀>）的 URL 上没有
// shopLink 参数，但同样属于外链店铺上下文，不能当成"平台总站"去套总站配置。
import { getH5ShortLinkFromPath } from '@/utils/h5ShopEntry.js'

/** 本地缓存键（storage + 内存双份，TTL 1 分钟：管理端改了标题，最迟 1 分钟能看到） */
export const SITE_META_STORAGE_KEY = '__site_meta_cache__'
export const SITE_META_TTL = 60 * 1000

/** 后端公开接口（SimpleSecurityConfig / JwtAuthenticationFilter 均已放行 /public/**，匿名可读） */
const SITE_META_URL = '/public/site-meta'

/** 站点配置是增强项，最多等 3 秒，超时按"没配"处理，不能拖慢页面 */
const REQUEST_TIMEOUT = 3000

/** 首页/启动页直接用站点名当浏览器标题；其余页面拼成「页面标题 - 站点名」 */
const HOME_ROUTES = ['pages/index/index', 'pages/index/start']

/** 我们注入的 meta 标签标记，用于进店铺页时精确撤回（不误删商家自己写的） */
const INJECTED_FLAG = 'data-site-meta'
const INJECTED_VALUE = 'data-site-meta-value'

/** 内存缓存：同一标签页 1 分钟内不重复请求 */
let memoryMeta = null
let memoryAt = 0
/** 并发去重：多个页面同时 onShow 时只发一次请求 */
let inflight = null

function safeText(value) {
	if (value === undefined || value === null) return ''
	return String(value).trim()
}

function readStorageCache() {
	try {
		const raw = uni.getStorageSync(SITE_META_STORAGE_KEY)
		if (!raw) return null
		const parsed = typeof raw === 'string' ? JSON.parse(raw) : raw
		if (!parsed || !parsed.meta) return null
		if (Date.now() - Number(parsed.at || 0) > SITE_META_TTL) return null
		return parsed.meta
	} catch (e) {
		return null
	}
}

function writeStorageCache(meta) {
	try {
		uni.setStorageSync(SITE_META_STORAGE_KEY, {
			at: Date.now(),
			meta: meta
		})
	} catch (e) {
		/* 存储失败不影响本次展示 */
	}
}

/**
 * 当前是否处于「外链店铺」上下文。
 *
 * 判据与 App.vue 的访客判定保持一致：URL 上带 shopLink 参数即店铺链接进店
 * （店铺页是 subpages/user/user，进店参数为 ?from=share&shopLink=xxx）。
 * 命中的页面完全交给 user.vue 自己的 SEO 逻辑，本模块只负责把我们注入的 meta 撤掉。
 *
 * 2026-10-29 补充（「标题/关键字来回闪烁」收尾）：只认 shopLink 参数不够——
 * 甲方实际发给客户的地址是**短链**（https://31.100xc.top/<相册后缀>），路径里没有
 * shopLink=，于是短链进店首屏会被判定成"平台总站"，先套一次总站的标题/keywords/description，
 * 等店铺数据回来再被店铺值顶掉（meta 被改写两次；标题因 user.vue 的标题守卫不可见，
 * 但 meta 层面确实发生了一次无意义的来回）。这里把「路径就是相册后缀」也算作店铺上下文，
 * 与 utils/h5ShopEntry.js#getH5ShortLinkFromPath 保持同一口径，避免两处判定再次分叉。
 */
export function isShopLinkContext() {
	// #ifdef H5
	try {
		const href = (typeof window !== 'undefined' && window.location && window.location.href) || ''
		if (href.indexOf('shopLink=') !== -1) return true
		// 短链入口：首段即相册后缀（getH5ShortLinkFromPath 内部已排除 api/static/assets 等保留段，
		// 且对非浏览器环境返回空串，小程序 / APP 走到这里也只会拿到 false）
		// 2026-10-30：保留段已收敛为 api/static/assets（pages/subpages/uni_modules 不再排除，
		// 否则后缀恰好是 pages 的店铺会被误判成非店铺入口，游客首次打开弹登录页）。
		return !!getH5ShortLinkFromPath()
	} catch (e) {
		return false
	}
	// #endif
	return false
}

/** 当前页面路由（用于判断是不是首页） */
function currentRoute() {
	try {
		const pages = getCurrentPages()
		const current = pages && pages.length ? pages[pages.length - 1] : null
		return current && current.route ? String(current.route) : ''
	} catch (e) {
		return ''
	}
}

/** 去掉标题末尾的「 - 站点名」，保证重复调用幂等（不会拼成「购物车 - 站点 - 站点」） */
function stripSiteSuffix(title, siteName) {
	const text = safeText(title)
	const name = safeText(siteName)
	if (!text || !name) return text
	const suffix = ' - ' + name
	if (text === name) return ''
	if (text.length > suffix.length && text.indexOf(suffix, text.length - suffix.length) !== -1) {
		return text.slice(0, text.length - suffix.length)
	}
	return text
}

function applyDocumentTitle(meta) {
	// #ifdef H5
	if (typeof document === 'undefined') return
	const siteName = safeText(meta && meta.siteName)
	// 没配站点名就不动 uni 按 pages.json 设的页面标题，避免写空串
	if (!siteName) return

	const base = stripSiteSuffix(document.title, siteName)
	let next = ''
	if (!base || HOME_ROUTES.indexOf(currentRoute()) !== -1) {
		next = siteName
	} else {
		next = base + ' - ' + siteName
	}
	// 需求（2026-10）「标题来回闪烁」：本函数在每次页面 onShow + 50ms 兜底里都会跑，
	// 无条件赋值会让浏览器重复重绘标签页标题。同值直接跳过，保证只有真正变化时才写。
	if (document.title === next) return
	document.title = next
	// #endif
}

/**
 * favicon 地址归一化。
 *
 * 管理端上传后一般存的是**绝对地址**（如 https://q.100xc.top/api/files/images/x.png），
 * 但历史数据/不同环境里也可能存相对路径；相对路径直接喂给 <link href> 会按 H5 当前域名解析
 * （3.100xc.top/xxx → 404），所以这里补一次前缀：/api/ 开头接 origin，其余接 baseURL（含 /api）。
 */
function resolveFaviconUrl(url) {
	const href = safeText(url)
	if (!href) return ''
	if (/^https?:\/\//i.test(href) || href.indexOf('//') === 0 || href.indexOf('data:') === 0) return href
	const apiBase = String(baseUrl || '').replace(/\/+$/, '')
	const origin = apiBase.replace(/\/api$/, '')
	if (href.indexOf('/api/') === 0) return origin + href
	if (href.charAt(0) === '/') return apiBase + href
	return href
}

function applyFavicon(url) {
	// #ifdef H5
	if (typeof document === 'undefined') return
	const href = resolveFaviconUrl(url)
	if (!href) return
	let link = document.querySelector('link[rel~="icon"]')
	if (!link) {
		link = document.createElement('link')
		link.rel = 'icon'
		document.head.appendChild(link)
	}
	link.href = href
	// #endif
}

function upsertMetaTag(name, content) {
	// #ifdef H5
	if (typeof document === 'undefined') return
	const value = safeText(content)
	if (!value) return
	let el = document.querySelector('meta[name="' + name + '"]')
	if (!el) {
		el = document.createElement('meta')
		el.setAttribute('name', name)
		el.setAttribute(INJECTED_FLAG, '1')
		document.head.appendChild(el)
	}
	el.setAttribute('content', value)
	// 记录"我们写进去的值"，供进店铺页时判断这个标签是否已被商家覆盖
	if (el.getAttribute(INJECTED_FLAG) === '1') {
		el.setAttribute(INJECTED_VALUE, value)
	}
	// #endif
}

/**
 * 离开总站进店铺页：撤掉本模块注入的 keywords / description。
 *
 * 只删「我们建的」且「内容还是我们写的」标签：如果商家/店铺页已经改写过内容，
 * 说明那条 meta 已经属于店铺，必须保留（互不干扰的边界就在这里）。
 */
function clearInjectedMeta() {
	// #ifdef H5
	if (typeof document === 'undefined') return
	;['keywords', 'description'].forEach(function (name) {
		const el = document.querySelector('meta[name="' + name + '"][' + INJECTED_FLAG + '="1"]')
		if (!el) return
		const mine = el.getAttribute(INJECTED_VALUE)
		if (mine !== null && el.getAttribute('content') === mine) {
			if (el.parentNode) el.parentNode.removeChild(el)
		}
	})
	// #endif
}

async function fetchSiteMeta() {
	const res = await Promise.race([
		get(SITE_META_URL, {}, { showLoading: false, showError: false }),
		new Promise(function (_, reject) {
			setTimeout(function () {
				reject(new Error('timeout ' + REQUEST_TIMEOUT + 'ms'))
			}, REQUEST_TIMEOUT)
		})
	])
	const data = res && res.data ? res.data : null
	if (!data) return null
	return {
		siteName: safeText(data.siteName),
		favicon: safeText(data.favicon),
		keywords: safeText(data.keywords),
		description: safeText(data.description)
	}
}

/**
 * 取站点信息（内存 → storage → 网络），失败返回 null 并静默。
 * @param {Boolean} force 跳过缓存强制拉取
 */
export async function ensureSiteMeta(force) {
	const now = Date.now()
	if (!force && memoryMeta && now - memoryAt < SITE_META_TTL) {
		return memoryMeta
	}
	if (!force) {
		const cached = readStorageCache()
		if (cached) {
			memoryMeta = cached
			memoryAt = now
			return cached
		}
	}
	if (inflight) return inflight

	inflight = fetchSiteMeta()
		.then(function (meta) {
			if (meta) {
				memoryMeta = meta
				memoryAt = Date.now()
				writeStorageCache(meta)
			}
			inflight = null
			return meta
		})
		.catch(function () {
			inflight = null
			return null
		})
	return inflight
}

/**
 * 页面显示时调用（由 main.js 全局 mixin 的 onShow 统一触发，仅 H5 生效）。
 *
 * 时序说明：uni-h5 在路由切换时会按 pages.json 的 navigationBarTitleText 重写 document.title，
 * 所以标题必须在每次页面显示时重新套一遍；applyDocumentTitle 幂等，延迟再补一次防止被覆盖。
 */
export async function applySiteMetaOnShow() {
	// #ifdef H5
	if (isShopLinkContext()) {
		// 店铺链接页：标题/图标/关键词/描述全部交给 user.vue，这里只撤回总站注入的 meta
		clearInjectedMeta()
		return
	}

	const meta = await ensureSiteMeta()
	if (!meta) return

	applyDocumentTitle(meta)
	applyFavicon(meta.favicon)
	upsertMetaTag('keywords', meta.keywords)
	upsertMetaTag('description', meta.description)

	// 兜底：极少数情况下 uni 的标题写入晚于 onShow，50ms 后再套一次（幂等，不会叠加后缀）
	setTimeout(function () {
		applyDocumentTitle(meta)
	}, 50)
	// #endif
}
