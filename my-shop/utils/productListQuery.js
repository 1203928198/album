// 商品列表公共查询方法。
//
// 店铺页（subpages/user/user.vue）、时间组页（subpages/user/dateProducts.vue）、
// 大小分类页（subpages/productList/productList.vue）、搜索页（subpages/search/searchPage.vue）
// 各自维护过一份"响应解析 / 合并去重 / 置顶排序 / 是否还有下一页 / 媒体类型过滤"，
// 口径一旦改一处就会在别的入口表现不一致。这里统一收口，页面只保留自己的请求流程。

import { getProductId, normalizeProductMedia } from './productTimeline.js';

// 商品 ID 兼容字段与 utils/productTimeline.js 保持一致，避免两套口径
export { getProductId };

// 列表页顶部 tab：全部 / 上新 / 小视频 / 图集（小视频与图集为前端过滤）
export const PRODUCT_LIST_TABS = [
	{ label: '全部', value: 'all' },
	{ label: '上新', value: 'new' },
	{ label: '小视频', value: 'video' },
	{ label: '图集', value: 'album' }
];

/**
 * 解析商品列表接口响应。
 * 兼容 data 为数组 / products / records / list / items 五种结构，
 * 并同时兼容 total 放在 data 外层或分页对象内。
 *
 * @param {Object|Array} response 接口原始响应
 * @returns {{ list: Array, totalCount: number }}
 */
export function normalizeProductListResponse(response) {
	const payload = response && response.data !== undefined ? response.data : response;
	let list = [];
	let totalCount = 0;

	if (Array.isArray(payload)) {
		list = payload;
		totalCount = Number(response && response.total) || list.length;
	} else if (payload && Array.isArray(payload.products)) {
		list = payload.products;
		totalCount = Number(payload.total) || Number(response && response.total) || list.length;
	} else if (payload && Array.isArray(payload.records)) {
		list = payload.records;
		totalCount = Number(payload.total) || Number(response && response.total) || list.length;
	} else if (payload && Array.isArray(payload.list)) {
		list = payload.list;
		totalCount = Number(payload.total) || Number(response && response.total) || list.length;
	} else if (payload && Array.isArray(payload.items)) {
		list = payload.items;
		totalCount = Number(payload.total) || Number(response && response.total) || list.length;
	} else {
		totalCount = Number(response && response.total) || 0;
	}

	const normalizedTotal = Number(totalCount);
	return {
		list: Array.isArray(list) ? list : [],
		totalCount: Number.isFinite(normalizedTotal) ? normalizedTotal : 0
	};
}

/**
 * 追加分页结果并按商品 ID 去重（保留先出现的顺序）。
 *
 * @param {Array} currentList 已加载列表
 * @param {Array} nextList 本页返回列表
 * @param {Object} [options]
 * @param {boolean} [options.skipMissingId] 丢弃没有商品 ID 的项（置顶区等强依赖 ID 的场景）
 * @returns {Array}
 */
export function mergeProductListById(currentList, nextList, options = {}) {
	const merged = Array.isArray(currentList) ? currentList.slice() : [];
	const seen = new Set(merged.map(getProductId).filter(Boolean));

	(Array.isArray(nextList) ? nextList : []).forEach((item) => {
		const id = getProductId(item);
		if (!id && options.skipMissingId) return;
		if (id && seen.has(id)) return;
		if (id) seen.add(id);
		merged.push(item);
	});

	return merged;
}

/**
 * 页内"置顶优先"稳定排序。
 *
 * 只对单个响应页做一次修正：跨页顺序由服务端负责，重新排序已加载内容会打乱分页边界。
 *
 * @param {Array} list 本页列表
 * @returns {Array}
 */
export function sortProductPageByPinned(list) {
	const pinned = [];
	const regular = [];
	(Array.isArray(list) ? list : []).forEach((item) => {
		if (item && (item.isPinned === 1 || item.isPinned === '1')) {
			pinned.push(item);
		} else {
			regular.push(item);
		}
	});
	return pinned.concat(regular);
}

/**
 * 是否还有下一页。
 *
 * 各列表页数的口径差异都收敛在这里：
 * - 店铺页：`/product/user/{id}` 的 total 是估算值，可能小于已加载数，需要用"本页已满"兜底；
 * - 搜索页：接口只给 total，按页码判断（pageBased）；
 * - 时间组页：不返回 total，只看本页是否满；
 * - 分类页：total 可信时按"已加载 < 总数"判断。
 *
 * @param {Object} options
 * @param {Array} options.list 本页返回的原始列表
 * @param {number} [options.totalCount] 服务端总数（缺失或 0 视为未知）
 * @param {number} [options.loadedCount] 已加载总数，默认取 list.length
 * @param {number} [options.page] 当前页码，pageBased 时使用
 * @param {number} options.size 每页条数
 * @param {boolean} [options.pageBased] 用页码而非已加载数判断
 * @param {boolean} [options.pageFilledFallback] 总数偏小时用"本页已满"兜底
 * @returns {boolean}
 */
export function resolveProductListHasMore(options = {}) {
	const list = Array.isArray(options.list) ? options.list : [];
	const size = Number(options.size) || 0;
	const pageFilled = size > 0 && list.length >= size;
	const total = Number(options.totalCount);

	if (Number.isFinite(total) && total > 0) {
		if (options.pageBased) {
			const page = Number(options.page) || 1;
			return size > 0 ? page * size < total : pageFilled;
		}
		const loaded = Number.isFinite(Number(options.loadedCount))
			? Number(options.loadedCount)
			: list.length;
		if (loaded < total) return true;
		return options.pageFilledFallback === true ? pageFilled : false;
	}

	return pageFilled;
}

/**
 * 把筛选对象数组转成接口需要的逗号分隔 id 串。
 *
 * 与各页面原实现一致：第一项取不到 id 时视为"不是筛选对象"，整体返回空串。
 *
 * @param {Array} list 筛选对象数组
 * @param {string[]} [idFields] 依次尝试的 id 字段
 * @returns {string}
 */
export function toFilterCsv(list, idFields = ['id']) {
	const rows = Array.isArray(list) ? list : [];
	if (!rows.length || !rows[0]) return '';

	const pickId = (item) => {
		if (!item || typeof item !== 'object') return '';
		for (let i = 0; i < idFields.length; i += 1) {
			const value = item[idFields[i]];
			if (value !== undefined && value !== null && value !== '') return value;
		}
		return '';
	};

	if (pickId(rows[0]) === '') return '';

	return rows
		.map(pickId)
		.filter((id) => !!id)
		.map(String)
		.sort()
		.join(',');
}

/**
 * 商品图片/视频素材列表，兼容接口的各种字段命名。
 *
 * @param {Object} item 商品
 * @returns {Array}
 */
export function getProductMediaList(item) {
	const normalized = normalizeProductMedia(item);
	if (normalized.length) return normalized;
	if (!item) return [];
	const candidates = [
		item.imageList, item.imageListThumbnail, item.images, item.image,
		item.imageUrls, item.picUrls, item.detailList, item.mainImage,
		item.mainImageThumbnail, item.mainImageUrl, item.productImage,
		item.cover, item.coverUrl, item.videoList, item.videos, item.videoUrl, item.video
	];
	for (let i = 0; i < candidates.length; i += 1) {
		const value = candidates[i];
		if (value === undefined || value === null) continue;
		if (Array.isArray(value)) {
			if (!value.length) continue;
			return value.filter(Boolean);
		}
		if (typeof value !== 'string') continue;
		const trimmed = value.trim();
		if (!trimmed || trimmed === '[]') continue;
		if (!trimmed.startsWith('[') && !trimmed.startsWith('{')) return [trimmed];
		try {
			const parsed = JSON.parse(trimmed);
			if (Array.isArray(parsed) && parsed.length) return parsed.filter(Boolean);
			if (parsed) return [parsed];
		} catch (e) {
			return [trimmed];
		}
	}
	return [];
}

/**
 * 单个素材是否为视频。
 *
 * @param {Object|string} media 素材
 * @returns {boolean}
 */
export function isVideoMedia(media) {
	if (!media) return false;
	const source = typeof media === 'object' && !Array.isArray(media) ? media : {};
	if (String(source.fileType || source.type || '').toLowerCase() === 'video') return true;
	const rawUrl = typeof media === 'string' ? media : (source.fileUrl || source.url || source.path || source.filePath || '');
	return /\.(mp4|mov|m4v|avi|mkv|3gp|webm)(\?|#|$)/i.test(String(rawUrl));
}

/**
 * 商品是否带视频素材。
 *
 * @param {Object} item 商品
 * @returns {boolean}
 */
export function hasVideoProduct(item) {
	return getProductMediaList(item).some((media) => isVideoMedia(media));
}

/**
 * 按顶部 tab 过滤当前列表（分页仍按全量列表走）。
 *
 * @param {Array} list 商品列表
 * @param {string} tab all / new / video / album
 * @returns {Array}
 */
export function filterProductListByTab(list, tab) {
	const rows = Array.isArray(list) ? list : [];
	if (tab === 'new') {
		// 上新 tab 不展示置顶商品（置顶属于运营位，不算上新动态）
		return rows.filter((item) => !(item && (item.isPinned === 1 || item.isPinned === '1')));
	}
	if (tab === 'video') return rows.filter((item) => hasVideoProduct(item));
	if (tab === 'album') {
		return rows.filter((item) => getProductMediaList(item).filter((media) => !isVideoMedia(media)).length > 1);
	}
	return rows;
}

// Values stay explicit: false/0 are meaningful filters, empty strings mean unrestricted.
export function contentFilterParams(form = {}) {
    const result = {};
    ['hasVideo','minImages','maxImages','hasPriceText','textOnly'].forEach(key => {
        if (form[key] !== undefined && form[key] !== null && String(form[key]) !== '') result[key] = String(form[key]);
    });
    return result;
}
