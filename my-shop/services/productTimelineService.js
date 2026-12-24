import {
	normalizeTimelineProducts
} from '@/utils/productTimeline.js';

const DEFAULT_PAGE_SIZE = 20;
const CACHE_TTL = 30 * 1000;
const timelineCache = new Map();

function extractData(response) {
	if (!response) return {};
	const root = response.data === undefined ? response : response.data;
	if (Array.isArray(root)) return { list: root };
	if (!root || typeof root !== 'object') return {};
	return root.data && typeof root.data === 'object' && !Array.isArray(root.data)
		? { ...root.data, ...root }
		: root;
}

function extractProducts(response) {
	const data = extractData(response);
	const list = Array.isArray(data.products) ? data.products
		: Array.isArray(data.records) ? data.records
			: Array.isArray(data.list) ? data.list
				: Array.isArray(data.items) ? data.items
					: Array.isArray(data) ? data : [];
	return normalizeTimelineProducts(list);
}

function extractTotal(response) {
	const data = extractData(response);
	const raw = data.total ?? data.totalCount ?? data.totalElements ?? data.count;
	const total = Number(raw);
	return Number.isFinite(total) && total >= 0 ? total : null;
}

function buildRequest(context, page, size) {
	const ownerUserId = String(context.ownerUserId || '').trim();
	const shopLink = String(context.shopLink || '').trim();
	const usePublicApi = !context.isOwner && !!shopLink;
	if (!usePublicApi && !ownerUserId) {
		throw new Error('时间轴缺少店铺身份');
	}
	if (!context.anchorDate) {
		throw new Error('时间轴缺少锚点日期');
	}
	const url = usePublicApi
		? `/public/shop/${encodeURIComponent(shopLink)}/products`
		: `/product/user/${encodeURIComponent(ownerUserId)}`;
	const day = context.queryEndDate || context.anchorDate;
	const loadMode = context.loadMode === 'day' ? 'day' : 'below';
	return {
		url,
		params: {
			page,
			size,
			startTime: loadMode === 'day' ? day : '2000-01-01',
			endTime: day,
			keyword: '',
			sortType: 'time',
			priceAscending: true
		}
	};
}

function getCacheKey(context, page, size) {
	return [
		context.isOwner ? 'owner' : 'public',
		context.ownerUserId || '',
		context.shopLink || '',
		context.anchorDate || '',
		context.loadMode || 'below',
		page,
		size
	].join('|');
}

export function mergeTimelineProducts(current, incoming) {
	return normalizeTimelineProducts([...(current || []), ...(incoming || [])]);
}

export async function loadProductTimelinePage({ request, context, page = 1, size = DEFAULT_PAGE_SIZE }) {
	if (typeof request !== 'function') throw new Error('时间轴请求函数不可用');
	const requestInfo = buildRequest(context || {}, page, size);
	const cacheKey = getCacheKey(context || {}, page, size);
	const cached = timelineCache.get(cacheKey);
	if (cached && Date.now() - cached.createdAt < CACHE_TTL) return { ...cached.value, fromCache: true };

	const response = await request(requestInfo.url, requestInfo.params, {
		showLoading: false,
		showError: false
	});
	const products = extractProducts(response);
	const total = extractTotal(response);
	const finished = total === null ? products.length < size : page * size >= total;
	const value = { products, total, finished, page, size };
	timelineCache.set(cacheKey, { createdAt: Date.now(), value });
	return value;
}

export function clearProductTimelineCache() {
	timelineCache.clear();
}

export function getProductTimelineCacheKey(context, page = 1, size = DEFAULT_PAGE_SIZE) {
	return getCacheKey(context || {}, page, size);
}

export { DEFAULT_PAGE_SIZE };
