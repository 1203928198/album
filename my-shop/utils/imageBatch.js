/**
 * 商品图片批量获取工具
 *
 * 背景：店铺首页推荐商品等场景，列表接口可能只返回部分图片信息，前端若逐个
 * 调详情接口补图会产生 N 个请求。本工具通过批量接口一次取回多个商品的
 * 缩略图/原图 URL，并对同一批 productIds 做请求合并 + 结果缓存。
 *
 * 批量接口契约见 docs/接口契约-图片批量.md；后端未实现时工具返回 {}，
 * 调用方应回退现有单图逻辑，保证无副作用。
 */
import { post } from '@/utils/http.js';
import { uploadUrl } from '@/utils/BaseUrl';
import { normalizeImageUrl, getListThumbUrl } from '@/utils/imageUrl.js';

const BATCH_URL = '/product/images/batch';
const MAX_BATCH = 50;

// productId -> { thumbnail, original }
const _cache = Object.create(null);
// batchKey -> Promise<map>（同批 ids 并发合并为一次请求）
const _pending = Object.create(null);

function batchKeyOf(ids) {
  return ids.slice().sort((a, b) => String(a).localeCompare(String(b))).join(',');
}

function normalizeEntry(id, entry) {
  const raw = entry && typeof entry === 'object' ? entry : { url: entry };
  const originalUrl = normalizeImageUrl(raw.original || raw.url || raw.fileUrl || '', uploadUrl);
  const thumbnail = originalUrl
    ? getListThumbUrl(originalUrl, uploadUrl, 400)
    : (raw.thumbnail ? normalizeImageUrl(raw.thumbnail, uploadUrl) : '');
  return { thumbnail, original: originalUrl };
}

async function doRequest(ids) {
  const res = await post(BATCH_URL, { productIds: ids }, {
    showLoading: false,
    showError: false,
  });
  const data = (res && (res.data || res.result)) || {};
  const map = Object.create(null);
  ids.forEach((id) => {
    const entry = data[id];
    if (entry === undefined || entry === null) return;
    map[id] = normalizeEntry(id, entry);
  });
  return map;
}

/**
 * 批量获取商品图片 URL
 * @param {Array<string|number>} ids 商品 ID 列表
 * @returns {Promise<Object>} { [productId]: { thumbnail, original } | null }
 *   - 缓存命中的直接返回；未命中的合并为一次批量请求
 *   - 接口失败时返回 {}（调用方回退单图逻辑）
 */
export function fetchProductImages(ids) {
  const list = (Array.isArray(ids) ? ids : [])
    .map((id) => String(id))
    .filter((id) => !!id);
  if (!list.length) return Promise.resolve({});

  const missing = list.filter((id) => !_cache[id]);
  if (!missing.length) {
    const result = Object.create(null);
    list.forEach((id) => { result[id] = _cache[id]; });
    return Promise.resolve(result);
  }

  // 分片：循环处理所有分片（每片 MAX_BATCH），并行合并，避免超过上限的 ID 被丢弃
  const chunks = [];
  for (let i = 0; i < missing.length; i += MAX_BATCH) {
    chunks.push(missing.slice(i, i + MAX_BATCH));
  }
  const tasks = chunks.map((chunk) => {
    const key = batchKeyOf(chunk);
    if (!_pending[key]) {
      _pending[key] = doRequest(chunk)
        .then((map) => {
          Object.assign(_cache, map);
          return map;
        })
        .catch((err) => {
          console.warn('[imageBatch] 批量获取商品图片失败，回退单图逻辑', err);
          return {};
        })
        .finally(() => {
          delete _pending[key];
        });
    }
    return _pending[key];
  });
  return Promise.all(tasks).then(() => {
    // 各分片成功的条目已写入 _cache，按请求 ID 聚合返回
    const result = Object.create(null);
    list.forEach((id) => { result[id] = _cache[id] || null; });
    return result;
  });
}

/** 读取已缓存的单商品图片（同步，供渲染函数直接取用） */
export function getCachedProductImage(productId) {
  if (productId === undefined || productId === null) return null;
  return _cache[String(productId)] || null;
}

/** 清空缓存（商品变更/店铺切换时调用） */
export function clearProductImageBatchCache() {
  Object.keys(_cache).forEach((key) => { delete _cache[key]; });
}

export const imageBatch = {
  fetchProductImages,
  getCachedProductImage,
  clearProductImageBatchCache,
  BATCH_URL,
};

export default imageBatch;
