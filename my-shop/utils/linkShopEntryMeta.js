/**
 * 链接店铺（相册网址）H5 顶部标题 / 图标 / 关键词 / 描述 —— 「客户实际打开的那个后缀」的配置记忆。
 *
 * 背景（甲方 2026-09-23 反馈：「这个页面 h5 打开显示标题不是[我配的]链接标题」）：
 *
 * 1) 客户打开 `https://31.100xc.top/<后缀>` 时，页面调 `GET /public/shop/<后缀>`，
 *    响应里的 `linkTitle` 就是**该后缀自己的生效值**（商家自填优先、商家为空才回退管理端默认值，
 *    见 javaitem ShopServiceImpl#buildHomeDTO / PublicShopController#toPublicHome）；
 * 2) 但页面紧接着会走 `syncShareShopLinkFromShopHome()`，一旦响应体里的 `shopLink`
 *    （＝店铺**当前**后缀）与客户打开的后缀不一致，就把访客 `uni.redirectTo` 到当前后缀；
 * 3) 跳转后页面按当前后缀**重新**请求一次，`applyH5LinkMeta` 用的是这一次的响应 →
 *    标题变成「当前后缀的值 / 管理端默认值」，客户打开的那个后缀上配的链接标题被丢掉。
 *
 * 线上实测（2026-09-23，只读取证）：
 *   `/rexkghy8`（shop_link_history.link_title = 你好）→ H5 最终 document.title = 平台设置1
 *   （＝管理端「相册网址链接设置」里的默认标题），同时 nginx 日志里 rexkghy8 与当前后缀
 *   uv4f782y 两次请求都在 → 证明跳转发生了，标题被当前后缀覆盖。
 *
 * 因此：跳转**之前**把「客户打开的后缀」解析出的 SEO 值记下来，跳转后优先使用它。
 * 记录只放在 sessionStorage（只活一个标签页会话，正好覆盖"打开链接 → 跳到当前后缀"这一次访问），
 * 不写 localStorage —— 避免下次直接打开当前后缀时被上一次的记录串味。
 *
 * 取值优先级（{@link resolveLinkShopSeo}）：
 *   1) 客户打开的后缀**商家自填**的值（后端 `requestedLink*` 字段；后端未部署该字段时，
 *      退化为该后缀的生效值 `linkTitle/linkIcon/linkKeywords/linkDescription`，语义一致：
 *      后端对"客户打开的后缀"算出来的生效值本身就是商家优先）；
 *   2) 当前后缀这一次响应里的生效值（＝今天的既有行为，商家没配就是管理端默认值）；
 *   3) 店铺名 / 昵称兜底（仅当 1、2 都拿不到时使用，**绝不用兜底值覆盖 1、2 里已有的配置**）。
 */

/** sessionStorage 键名（H5 专用；非 H5 或取不到 sessionStorage 时退化为模块内内存） */
export const ENTRY_META_STORAGE_KEY = '__link_shop_entry_meta__'

/** 记录有效期（毫秒）：sessionStorage 本身随标签页消失，这里再兜一层，防止长时间挂着的页面串味 */
export const ENTRY_META_TTL = 12 * 60 * 60 * 1000

/** 非浏览器环境（小程序 / App / node 测试）的内存兜底 */
let memoryEntryMeta = null

/** 后缀归一化：与后端一致（去空白 + 转小写） */
export function normalizeLinkKey(link) {
	if (link === undefined || link === null) return ''
	return String(link).trim().toLowerCase()
}

/** 取第一个非空文本（与店铺页 pickFirstText 同口径，独立实现便于单测） */
export function pickFirstText(values) {
	const list = Array.isArray(values) ? values : []
	for (let i = 0; i < list.length; i++) {
		const raw = list[i]
		if (raw === undefined || raw === null) continue
		const text = String(raw).trim()
		if (text) return text
	}
	return ''
}

function safeSessionStorage() {
	try {
		// #ifdef H5
		if (typeof window !== 'undefined' && window.sessionStorage) {
			return window.sessionStorage
		}
		// #endif
	} catch (e) {
		// 隐私模式 / 跨域 iframe 等取不到时降级为内存
	}
	return null
}

function readRaw() {
	const storage = safeSessionStorage()
	if (storage) {
		try {
			const text = storage.getItem(ENTRY_META_STORAGE_KEY)
			return text ? JSON.parse(text) : null
		} catch (e) {
			return null
		}
	}
	return memoryEntryMeta
}

function writeRaw(record) {
	memoryEntryMeta = record
	const storage = safeSessionStorage()
	if (!storage) return
	try {
		storage.setItem(ENTRY_META_STORAGE_KEY, JSON.stringify(record))
	} catch (e) {
		// 写不进去（隐私模式/超配额）只影响体验，不影响主流程
	}
}

/** 清掉入口记录（当前后缀已有自己的配置、或需要重新判定入口时调用） */
export function clearLinkShopEntryMeta() {
	memoryEntryMeta = null
	const storage = safeSessionStorage()
	if (!storage) return
	try {
		storage.removeItem(ENTRY_META_STORAGE_KEY)
	} catch (e) { }
}

/** 读取入口记录；过期 / 结构不对一律返回 null（按"没有记录"处理） */
export function getLinkShopEntryMeta() {
	const record = readRaw()
	if (!record || typeof record !== 'object') return null
	if (!normalizeLinkKey(record.link)) return null
	const ts = Number(record.ts || 0)
	if (ts && Date.now() - ts > ENTRY_META_TTL) return null
	return record
}

/**
 * 响应体 → 该后缀上「商家自填值」。
 *
 * 后端（javaitem PublicShopHomeDTO#requestedLink* + requestedLinkMetaProvided）会额外回传
 * 本次请求后缀上商家自己填的值（不做管理端默认值回退）；注意后端 Jackson 是
 * `default-property-inclusion: non_null`，商家没填的字段会**整条省略**，所以必须用
 * `requestedLinkMetaProvided` 这个恒为非 null 的标记来判断"后端是否已升级"，
 * 而不能用字段存在性。
 *
 * @returns {{provided:boolean, values:Object}} provided=false 表示老后端（不带该组字段）
 */
function readMerchantSeo(home) {
	const h = home && typeof home === 'object' ? home : {}
	const provided = h.requestedLinkMetaProvided === true
	const values = {
		title: pickFirstText([h.requestedLinkTitle]),
		icon: pickFirstText([h.requestedLinkIcon]),
		keywords: pickFirstText([h.requestedLinkKeywords]),
		description: pickFirstText([h.requestedLinkDescription])
	}
	return { provided, values }
}

/** 响应体 → 该后缀的生效值（商家优先、商家为空就是管理端默认值） */
function readEffectiveSeo(home) {
	const h = home && typeof home === 'object' ? home : {}
	return {
		title: pickFirstText([h.linkTitle]),
		icon: pickFirstText([h.linkIcon]),
		keywords: pickFirstText([h.linkKeywords]),
		description: pickFirstText([h.linkDescription])
	}
}

/**
 * 记录「客户打开的后缀」解析出的 SEO 值（在 syncShareShopLinkFromShopHome 跳转之前调用）。
 *
 * 只在"还没有记录 / 记录就是这个后缀 / 记录已过期"时写入：一次访问里可能发生多次跳转，
 * 必须保留**最外层**那个入口后缀，否则标题会跟着中间后缀跑。
 *
 * @param {string} entryLink 客户实际打开的后缀
 * @param {Object} home /public/shop/{entryLink} 的响应体
 * @returns {Object|null} 写入后的记录（没写则返回当前记录）
 */
export function rememberLinkShopEntryMeta(entryLink, home) {
	const link = normalizeLinkKey(entryLink)
	if (!link || !home || typeof home !== 'object') return getLinkShopEntryMeta()

	const existing = getLinkShopEntryMeta()
	if (existing && normalizeLinkKey(existing.link) !== link) {
		// 已有别的入口后缀记录（且未过期）→ 保留最外层入口，不覆盖
		return existing
	}

	const merchantSeo = readMerchantSeo(home)
	const record = {
		link,
		merchantProvided: merchantSeo.provided,
		merchant: merchantSeo.provided ? merchantSeo.values : null,
		effective: readEffectiveSeo(home),
		ts: Date.now()
	}
	writeRaw(record)
	return record
}

/**
 * 解析本次页面该用的 SEO 值（标题/图标/关键词/描述）。
 *
 * @param {Object} home 当前页面这一次响应（可能是跳转后当前后缀的响应）
 * @param {Object} entry {@link getLinkShopEntryMeta} 的结果
 * @returns {{title:string,icon:string,keywords:string,description:string,source:Object,entryLink:string,currentLink:string,usedEntry:boolean}}
 *          各项为空串表示"没有任何配置"（标题由调用方接店铺名兜底）
 */
export function resolveLinkShopSeo(home, entry) {
	const h = home && typeof home === 'object' ? home : {}
	const homeSeo = readEffectiveSeo(h)
	const currentLink = normalizeLinkKey(h.shopLink)
	const entryLink = entry ? normalizeLinkKey(entry.link) : ''
	// 只有"页面已经不在客户打开的那个后缀上"（＝发生过跳转）时才用入口记录；
	// 同后缀进店时响应本身就是该后缀的值，用响应即可，避免用旧记录盖掉新配置。
	const usedEntry = !!(entry && entryLink && currentLink && entryLink !== currentLink)
	if (!usedEntry) {
		return {
			...homeSeo,
			source: { title: 'home', icon: 'home', keywords: 'home', description: 'home' },
			entryLink,
			currentLink,
			usedEntry: false
		}
	}

	const merchantProvided = entry && entry.merchantProvided === true
	const merchant = (entry && entry.merchant) || {}
	const effective = (entry && entry.effective) || {}
	const source = {}
	const result = {}
	Object.keys(homeSeo).forEach((key) => {
		// 入口后缀的值：
		//  - 后端已升级（merchantProvided）→ 用"商家自填值"（商家没填就是空 → 落到 ② 当前后缀的生效值），
		//    这样绝不会出现"管理端默认值顶掉当前后缀上商家真配的值"；
		//  - 老后端（无该组字段）→ 退化为用入口后缀的生效值（语义一致：该后缀的生效值本身也是商家优先）。
		const fromEntry = merchantProvided
			? pickFirstText([merchant[key]])
			: pickFirstText([effective[key]])
		if (fromEntry) {
			result[key] = fromEntry
			source[key] = merchantProvided ? 'entry-merchant' : 'entry-effective'
			return
		}
		if (homeSeo[key]) {
			result[key] = homeSeo[key]
			source[key] = 'home'
			return
		}
		result[key] = ''
		source[key] = 'none'
	})
	return { ...result, source, entryLink, currentLink, usedEntry: true }
}

export default {
	ENTRY_META_STORAGE_KEY,
	ENTRY_META_TTL,
	normalizeLinkKey,
	pickFirstText,
	rememberLinkShopEntryMeta,
	getLinkShopEntryMeta,
	clearLinkShopEntryMeta,
	resolveLinkShopSeo
}
