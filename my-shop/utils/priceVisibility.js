import { get, post } from '@/utils/http.js'

/**
 * 价格管理（店铺级）配置：5 个价格项的默认可见性
 * 与商品发布页保持一致：5 个价格项固定展示，这里只配置发布时的默认可见性
 */
// 缓存键带版本号：旧键（价格项还分「隐藏」档时的数据）不再读取，避免把旧语义当新语义用
const STORAGE_KEY = 'price_visibility_settings_v2'
const API_PATH = '/user/settings/price-items'
// 价格项配置格式版本，与后端 PriceItemSettingsDTO.SCHEMA_VERSION 对应；
// 提交时必须带上，否则后端会把「拿货价 公开(1)」当成历史版本的「私密」
const SCHEMA_VERSION = 2
// 默认可见性：售价公开，其余价格项私密，与后端 PriceItemSettingsDTO.defaults() 保持一致
const DEFAULT_TYPE = '1'
const DEFAULT_PRIVATE_TYPE = '2'

export const PRICE_ITEM_KEYS = ['price', 'take', 'wholesale', 'myPackage', 'offer']

/** 价格项与商品价格字段的对应关系：拿货价=price1，批发价=price2，打包价=price3，代发价=price4 */
export const PRICE_ITEM_PRODUCT_FIELD = {
	price: 'price',
	take: 'price1',
	wholesale: 'price2',
	myPackage: 'price3',
	offer: 'price4'
}

function defaultItem(fieldKey) {
	// 售价：默认公开
	if (fieldKey === 'price') {
		return { enabled: true, type: DEFAULT_TYPE, users: [] }
	}
	// 拿货价：卖家自用价，默认私密
	if (fieldKey === 'take') {
		return { enabled: true, type: DEFAULT_PRIVATE_TYPE, users: [], autoFill: false }
	}
	// 批发价/打包价/代发价：默认私密
	return { enabled: true, type: DEFAULT_PRIVATE_TYPE, users: [] }
}

function normalizeItem(fieldKey, raw) {
	const base = defaultItem(fieldKey)
	const item = Object.assign(base, raw && typeof raw === 'object' ? raw : {})
	item.type = String(item.type || base.type)
	item.users = Array.isArray(item.users) ? item.users : []
	// 5 个价格项在商品编辑页固定展示，不再有「启用/未启用」，历史配置里的 enabled 一律归为 true
	item.enabled = true
	// 可见性统一走「谁能看」页面的四档：1 公开、2 私密、3 部分可见、4 不给谁看
	if (['1', '2', '3', '4'].indexOf(item.type) < 0) {
		item.type = base.type
	}
	if (fieldKey === 'take') {
		item.autoFill = item.autoFill === true
	}
	// 只有「部分可见/不给谁看」需要粉丝标签，其它可见性不保留标签，避免发布页显示错误
	if (item.type !== '3' && item.type !== '4') {
		item.users = []
	}
	return item
}

function normalizeAll(data) {
	const next = {}
	PRICE_ITEM_KEYS.forEach((key) => {
		next[key] = normalizeItem(key, data && data[key])
	})
	return next
}

function cloneDefaults() {
	return normalizeAll(null)
}

function cacheSettings(data) {
	const next = normalizeAll(data)
	try {
		uni.setStorageSync(STORAGE_KEY, JSON.stringify(next))
	} catch (e) {
		console.error('[priceVisibility] 缓存价格项配置失败', e)
	}
	return next
}

/** 读取本地缓存的价格项配置（同步，供发布页渲染使用） */
export function loadPriceVisibility() {
	try {
		const raw = uni.getStorageSync(STORAGE_KEY)
		if (!raw) return cloneDefaults()
		const parsed = typeof raw === 'string' ? JSON.parse(raw) : raw
		return normalizeAll(parsed)
	} catch (e) {
		return cloneDefaults()
	}
}

/**
 * 保存单个价格项并立即同步到后端（改完即生效）
 * 先取服务端最新配置再合并，避免把其它价格项覆盖成本机旧值
 * @returns {Promise<boolean>} 是否保存成功
 */
export async function savePriceField(fieldKey, patch = {}) {
	const data = await fetchPriceVisibility()
	const next = Object.assign({}, data[fieldKey], patch)
	data[fieldKey] = normalizeItem(fieldKey, next)
	return pushPriceVisibility(data)
}

/** 从后端拉取价格项配置并刷新本地缓存 */
export async function fetchPriceVisibility() {
	try {
		const res = await get(API_PATH, {}, { showLoading: false })
		if (res && (res.success || res.code === 200) && res.data) {
			return cacheSettings(res.data)
		}
	} catch (error) {
		console.error('[priceVisibility] 拉取价格项配置失败', error)
	}
	return loadPriceVisibility()
}

/**
 * 保存价格项配置到后端
 * 只在保存成功后刷新本地缓存：保存失败时保留旧缓存，页面回显才能回滚到真实状态
 */
export async function pushPriceVisibility(data) {
	const payload = Object.assign({ schemaVersion: SCHEMA_VERSION }, normalizeAll(data))
	try {
		const res = await post(API_PATH, payload, { showLoading: false })
		const ok = !!(res && (res.success || res.code === 200))
		if (ok) {
			// 以服务端归一化后的结果为准，避免本地与后端不一致
			cacheSettings(res.data || data)
		}
		return ok
	} catch (error) {
		console.error('[priceVisibility] 保存价格项配置失败', error)
		return false
	}
}

/**
 * 发布/编辑页是否展示某个价格项
 *
 * 规则（2026-11-01 需求「私密后发布界面不展示这个价格框」）：
 * - 售价是必填项，任何可见性下都展示；
 * - 其余 4 项（拿货价/批发价/打包价/代发价）设为「私密」时，发布页不再展示该价格的输入框
 *   —— 私密价只作为店铺配置存在，发布时无需录入。
 *   想让某个价格重新出现在发布页，去「更多应用 → 价格管理」把它设为
 *   公开 / 部分可见 / 不给谁看即可。
 *
 * 注意：这里只控制「是否展示输入框」，不影响已保存商品的该价格值，
 * 编辑老商品时隐藏项仍按原值原可见性提交。
 */
export function isPriceFieldVisible(fieldKey, settings) {
	if (fieldKey === 'price') return true
	const data = settings || loadPriceVisibility()
	const item = data[fieldKey]
	if (!item) return false
	// normalizeItem 已把非法类型收敛为默认值，历史「隐藏(5)」也会落到私密(2)
	return String(item.type) !== DEFAULT_PRIVATE_TYPE
}

/**
 * 取某个价格项复用到新商品上的默认可见性
 */
export function getPriceItemDefault(fieldKey, settings) {
	const data = settings || loadPriceVisibility()
	const item = data[fieldKey]
	if (!item) return null
	return { type: String(item.type), users: item.users.slice() }
}
