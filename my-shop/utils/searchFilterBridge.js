import { contentFilterParams } from './productListQuery.js';
/**
 * 跨页面筛选条件桥（甲方需求：一-1-4 第③点）。
 *
 * 背景：
 *   需求要求「搜图操作修改筛选条件，同样会作用到后续文字搜索」。有些页面的搜图是在
 *   本页内完成的（user.vue / productList.vue），筛选本来就是同一个 searchForm，
 *   天然满足；但 dateProducts 这类页面是跳到搜图中心 → 结果页搜图的，两边各有一份
 *   searchForm，用户在结果页改了筛选，回到来源页做文字搜索时条件不会跟着变。
 *
 * 方案：
 *   来源页打开图搜时生成并带上 filterKey，结果页（searchPage）确认筛选后把条件按
 *   filterKey 存进 storage；来源页 onShow 时按同一个 key 读回，发现变化就合并进自己
 *   的 searchForm 并重载。
 *
 * 设计要点：
 *   1. 按 filterKey 隔离存储，多个来源页同时挂着筛选不会互相覆盖。
 *   2. 只存「筛选条件」，不存商品数据；value 是 { form, updatedAt }，便于来源页判断
 *      是不是新写入的（避免每次 onShow 都重载列表）。
 *   3. 读写都做 try/catch：storage 不可用（隐私模式/容量满）时静默降级，
 *      绝不能让筛选桥把页面搞崩，最多退回"条件不同步"的旧体验。
 */

// storage key 统一前缀，避免与业务 key 混在一起被误清理
const STORAGE_PREFIX = '__search_filter_bridge__';

// 单个 bridge 的存活时长：图搜通常几分钟内完成，超时后来源页就不再认它，
// 防止用户隔天回来被一个陈旧的筛选条件覆盖掉自己刚设的条件。
const BRIDGE_TTL_MS = 30 * 60 * 1000;

/**
 * 规范化 filterKey：
 * 只允许 [a-zA-Z0-9_-]，长度 ≤ 64，非法时退化成 'default'。
 * 这一步是为了防止把整段 URL/JSON 当 key 写进 storage。
 * @param {string} key 来源页生成的 key（建议 `${page}_${userId}_${时间戳}`）
 * @returns {string} 可直接用于拼接 storage key 的字符串
 */
export function normalizeFilterKey(key) {
	const raw = String(key == null ? '' : key).trim();
	if (!raw) return 'default';
	const safe = raw.replace(/[^a-zA-Z0-9_-]/g, '');
	if (!safe) return 'default';
	return safe.length > 64 ? safe.slice(0, 64) : safe;
}

function storageKey(filterKey) {
	return `${STORAGE_PREFIX}${normalizeFilterKey(filterKey)}`;
}

/**
 * 生成一个 filterKey。
 * @param {string} source 来源页标识，如 'dateProducts'
 * @param {string|number} [scope] 作用域（通常是 userId / shopLink），用于把不同店铺的桥隔开
 * @returns {string} 形如 dateProducts_1054_1729500000000
 */
export function createFilterKey(source, scope) {
	const prefix = String(source == null ? '' : source).replace(/[^a-zA-Z0-9_-]/g, '') || 'page';
	const scopePart = String(scope == null ? '' : scope).replace(/[^a-zA-Z0-9_-]/g, '');
	return normalizeFilterKey(
		(scopePart ? `${prefix}_${scopePart}_` : `${prefix}_`) + String(Date.now())
	);
}

/**
 * 把筛选条件写进桥。
 * @param {string} filterKey 桥 key
 * @param {Object} form 筛选条件 { startTime, endTime, sourceList, sourceUserId, categoryList }
 * @returns {boolean} 是否写入成功
 */
export function saveBridgedFilter(filterKey, form) {
	if (!filterKey || !form || typeof form !== 'object') return false;
	const payload = {
		form: {
            ...contentFilterParams(form),
			startTime: form.startTime || '',
			endTime: form.endTime || '',
			// 用户选择的来源/标签对象数组，来源页拿到后可以直接并进自己的 searchForm
			sourceList: Array.isArray(form.sourceList) ? form.sourceList : [],
			sourceUserId: Array.isArray(form.sourceUserId) ? form.sourceUserId : [],
			categoryList: Array.isArray(form.categoryList) ? form.categoryList : []
		},
		updatedAt: Date.now()
	};
	try {
		uni.setStorageSync(storageKey(filterKey), payload);
		return true;
	} catch (error) {
		console.warn('[searchFilterBridge] 写入筛选条件失败:', error);
		return false;
	}
}

/**
 * 读取桥里的筛选条件。
 * 过期（超过 BRIDGE_TTL_MS）或读到脏数据时返回 null，调用方按"没有回传"处理。
 * @param {string} filterKey 桥 key
 * @returns {{form: Object, updatedAt: number}|null}
 */
export function readBridgedFilter(filterKey) {
	if (!filterKey) return null;
	try {
		const raw = uni.getStorageSync(storageKey(filterKey));
		if (!raw || typeof raw !== 'object') return null;
		const { form, updatedAt } = raw;
		if (!form || typeof form !== 'object') return null;
		if (!Number.isFinite(Number(updatedAt)) || Date.now() - Number(updatedAt) > BRIDGE_TTL_MS) {
			// 过期即清，避免 storage 里越积越多
			clearBridgedFilter(filterKey);
			return null;
		}
		return raw;
	} catch (error) {
		console.warn('[searchFilterBridge] 读取筛选条件失败:', error);
		return null;
	}
}

/**
 * 比较两份筛选条件是否等价（用于来源页判断"要不要重载列表"）。
 * 只比较业务上有意义的字段：日期、来源 id 列表、标签 id 列表。
 * @param {Object} a
 * @param {Object} b
 * @returns {boolean} 相同返回 true
 */
export function isSameFilter(a, b) {
	const left = a || {};
	const right = b || {};
	return [
        JSON.stringify(contentFilterParams(left)) === JSON.stringify(contentFilterParams(right)),		String(left.startTime || '') === String(right.startTime || ''),
		String(left.endTime || '') === String(right.endTime || ''),
		idListOf(left.sourceList).join(',') === idListOf(right.sourceList).join(','),
		idListOf(left.sourceUserId).join(',') === idListOf(right.sourceUserId).join(','),
		idListOf(left.categoryList).join(',') === idListOf(right.categoryList).join(',')
	].every(Boolean);
}

/** 取筛选数组的 id 串（兼容 categoryId/id 两种字段），用于比较 */
function idListOf(list) {
	if (!Array.isArray(list)) return [];
	return list
		.map((item) => (item && typeof item === 'object' ? (item.categoryId != null ? item.categoryId : item.id) : item))
		.map((value) => String(value == null ? '' : value))
		.filter(Boolean);
}

/**
 * 把桥里的 form 合并成一份新的 searchForm（不修改传入对象）。
 * @param {Object} bridged 桥里读出的 form
 * @param {Object} current 来源页当前的 searchForm
 * @returns {Object} 合并后的 searchForm
 */
export function mergeBridgedFilter(bridged, current) {
	const base = current && typeof current === 'object' ? current : {};
	const fromBridge = bridged && typeof bridged === 'object' ? bridged : {};
	return {
		...base,
        hasVideo:'', minImages:'', maxImages:'', hasPriceText:'', textOnly:'',
        ...contentFilterParams(fromBridge),
		startTime: fromBridge.startTime || '',
		endTime: fromBridge.endTime || '',
		sourceList: Array.isArray(fromBridge.sourceList) ? fromBridge.sourceList : [],
		sourceUserId: Array.isArray(fromBridge.sourceUserId) ? fromBridge.sourceUserId : [],
		categoryList: Array.isArray(fromBridge.categoryList) ? fromBridge.categoryList : []
	};
}

/**
 * 清掉桥（用完即清，避免 storage 堆积与脏数据被下次误读）。
 * @param {string} filterKey 桥 key
 */
export function clearBridgedFilter(filterKey) {
	if (!filterKey) return;
	try {
		uni.removeStorageSync(storageKey(filterKey));
	} catch (error) {
		console.warn('[searchFilterBridge] 清理筛选条件失败:', error);
	}
}
