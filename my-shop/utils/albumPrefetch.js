import { baseURL } from '@/utils/BaseUrl.js';

const BATCH_TTL = 5 * 60 * 1000;
const FIRST_PAGE_TTL = 10 * 60 * 1000;
let prefetching = false;
let prefetchLastAt = 0;

export function albumBatchCacheKey(userId) {
	return `__album_batch_cache__:${userId}`;
}

export function shopFirstPageCacheKey(userId) {
	return `__shop_first_page__:${userId}`;
}

function normalizeProductList(raw) {
	if (!raw) return { list: [], total: 0 };
	if (Array.isArray(raw)) return { list: raw, total: raw.length };
	const list = Array.isArray(raw.products)
		? raw.products
		: Array.isArray(raw.records)
			? raw.records
			: Array.isArray(raw.list)
				? raw.list
				: [];
	const total = Number(raw.total);
	return {
		list,
		total: Number.isFinite(total) && total > 0 ? total : list.length
	};
}

export function readShopFirstPageCache(userId) {
	if (!userId) return null;
	try {
		const first = uni.getStorageSync(shopFirstPageCacheKey(userId));
		if (first && Array.isArray(first.list) && first.list.length && Date.now() - Number(first.ts || 0) < FIRST_PAGE_TTL) {
			return { list: first.list, total: Number(first.total) || first.list.length };
		}
		const batch = uni.getStorageSync(albumBatchCacheKey(userId));
		if (batch && batch.data && Date.now() - Number(batch.ts || 0) < BATCH_TTL) {
			const parsed = normalizeProductList(batch.data.products);
			if (parsed.list.length) return parsed;
		}
	} catch (e) {}
	return null;
}

export function writeShopFirstPageCache(userId, list, total) {
	if (!userId || !Array.isArray(list)) return;
	try {
		if (!list.length) {
			uni.removeStorageSync(shopFirstPageCacheKey(userId));
			uni.removeStorageSync(albumBatchCacheKey(userId));
			return;
		}
		uni.setStorageSync(shopFirstPageCacheKey(userId), {
			ts: Date.now(),
			list: list.slice(0, 20),
			total: Number(total) || list.length
		});
	} catch (e) {}
}

export async function prefetchAlbumData(userId) {
	if (!userId) return;
	if (prefetching) return;
	if (Date.now() - prefetchLastAt < 30 * 1000) return;
	const token = uni.getStorageSync('token');
	if (!token) return;
	prefetching = true;
	try {
		const res = await uni.request({
			url: `${baseURL}/product/user/${userId}?page=1&size=10&sortType=comprehensive&priceAscending=false`,
			method: 'GET',
			header: {
				Authorization: `Bearer ${token}`
			}
		});
		const body = res && res.data;
		if (!body || Number(body.code) !== 200) return;
		const parsed = normalizeProductList(body.data);
		if (parsed.list.length) {
			writeShopFirstPageCache(userId, parsed.list, parsed.total);
		}
	} catch (e) {
	} finally {
		prefetching = false;
		prefetchLastAt = Date.now();
	}
}
