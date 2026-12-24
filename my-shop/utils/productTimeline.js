const PRODUCT_ID_FIELDS = [
	'id',
	'productId',
	'product_id',
	'relaId',
	'rela_id',
	'goodsId',
	'goods_id',
	'itemId',
	'item_id',
	'productNo',
	'product_no'
];

// 部分接口（动态、关联、转存等）会把商品包在 product/goods/data 等包装对象里，
// 顶层可能拿不到商品 ID，兜底时需要继续向里查一层。
const PRODUCT_ID_NESTED_FIELDS = [
	'product',
	'goods',
	'data',
	'productInfo',
	'product_info',
	'item'
];

export const PRODUCT_PUBLISH_TIME_FIELDS = [
	'publishedAt',
	'published_at',
	'publishedTime',
	'published_time',
	'publishTime',
	'publish_time',
	'releaseTime',
	'release_time',
	'putTime',
	'put_time',
	'createTime',
	'create_time',
	'createdAt',
	'created_at',
	'relaCreateTime',
	'rela_create_time',
	'updateTime',
	'update_time'
];

const PRODUCT_OWNER_FIELDS = [
	'createUserId',
	'createUserID',
	'userId',
	'ownerId',
	'shopUserId',
	'shop_user_id',
	'sellerId',
	'seller_id'
];

function firstValue(item, fields) {
	if (!item || typeof item !== 'object') return '';
	for (let i = 0; i < fields.length; i += 1) {
		const value = item[fields[i]];
		if (value !== undefined && value !== null && String(value).trim()) return value;
	}
	return '';
}

function parseList(value) {
	if (value === undefined || value === null || value === '') return [];
	if (Array.isArray(value)) return value.filter(Boolean);
	if (typeof value === 'object') return [value];
	const text = String(value).trim();
	if (!text) return [];
	if (text[0] === '[' || text[0] === '{') {
		try {
			return parseList(JSON.parse(text));
		} catch (error) {
			return [];
		}
	}
	return text.includes(',') ? text.split(',').map(item => item.trim()).filter(Boolean) : [text];
}

function normalizeDateInput(raw) {
	if (raw === undefined || raw === null || raw === '') return null;
	if (raw instanceof Date) return new Date(raw.getTime());
	if (typeof raw === 'number' || /^\d+$/.test(String(raw).trim())) {
		const number = Number(raw);
		if (!Number.isFinite(number)) return null;
		return new Date(number < 10000000000 ? number * 1000 : number);
	}
	const text = String(raw).trim();
	const timezoneMatch = /(?:Z|[+-]\d{2}:?\d{2})$/i.test(text);
	if (timezoneMatch) {
		const zonedDate = new Date(text);
		return Number.isNaN(zonedDate.getTime()) ? null : zonedDate;
	}
	const localMatch = text.match(/^(\d{4})[-/](\d{1,2})[-/](\d{1,2})(?:[T\s]+(\d{1,2})(?::(\d{1,2}))?(?::(\d{1,2})(?:\.(\d{1,3}))?)?)?$/);
	if (localMatch) {
		const [, year, month, day, hour = '0', minute = '0', second = '0', millisecond = '0'] = localMatch;
		const date = new Date(
			Number(year),
			Number(month) - 1,
			Number(day),
			Number(hour),
			Number(minute),
			Number(second),
			Number(String(millisecond).padEnd(3, '0'))
		);
		return Number.isNaN(date.getTime()) ? null : date;
	}
	const date = new Date(text);
	return Number.isNaN(date.getTime()) ? null : date;
}

function formatDateKey(date) {
	if (!(date instanceof Date) || Number.isNaN(date.getTime())) return '';
	const month = String(date.getMonth() + 1).padStart(2, '0');
	const day = String(date.getDate()).padStart(2, '0');
	return `${date.getFullYear()}-${month}-${day}`;
}

export function getProductId(item) {
	if (!item || typeof item !== 'object') return '';
	// 动态/动态feed 场景：顶层 id 是“动态ID”，真正的商品ID 在 productInfo.productId
	// （对应后端 UserDynamicDTO）。此时优先取 productInfo，避免跳转到错误商品。
	const dynamicInfo = item.productInfo;
	if (dynamicInfo && typeof dynamicInfo === 'object' && !Array.isArray(dynamicInfo)) {
		const dynamicProductId = firstValue(dynamicInfo, PRODUCT_ID_FIELDS);
		if (dynamicProductId !== '') return String(dynamicProductId).trim();
	}
	const value = firstValue(item, PRODUCT_ID_FIELDS);
	if (value !== '') return String(value).trim();
	// 顶层没有商品 ID 时，尝试从包装对象内解析（仅限非数组对象，避免把列表当商品）
	for (let i = 0; i < PRODUCT_ID_NESTED_FIELDS.length; i += 1) {
		const nested = item[PRODUCT_ID_NESTED_FIELDS[i]];
		if (!nested || typeof nested !== 'object' || Array.isArray(nested)) continue;
		const nestedValue = firstValue(nested, PRODUCT_ID_FIELDS);
		if (nestedValue !== '') return String(nestedValue).trim();
	}
	return '';
}

export function getProductOwnerId(item) {
	const value = firstValue(item, PRODUCT_OWNER_FIELDS);
	if (value !== '') return String(value);
	const nested = item && item.productInfo;
	if (nested && typeof nested === 'object' && !Array.isArray(nested)) {
		const nestedValue = firstValue(nested, PRODUCT_OWNER_FIELDS);
		if (nestedValue !== '') return String(nestedValue);
	}
	return '';
}

function resolveTimestampFrom(source) {
	if (!source || typeof source !== 'object') return { raw: '', date: null, field: '' };
	for (let i = 0; i < PRODUCT_PUBLISH_TIME_FIELDS.length; i += 1) {
		const field = PRODUCT_PUBLISH_TIME_FIELDS[i];
		const raw = source[field];
		const date = normalizeDateInput(raw);
		if (date) return { raw, date, field };
	}
	return { raw: '', date: null, field: '' };
}

export function resolveProductPublishTimestamp(item) {
	const own = resolveTimestampFrom(item);
	if (own.date) return own;
	const nested = item && item.productInfo;
	if (nested && typeof nested === 'object' && !Array.isArray(nested)) {
		return resolveTimestampFrom(nested);
	}
	return own;
}

// "更新时间"解析：列表/详情默认按更新时间排序，展示时间必须与排序键同源
// （编辑/刷新后 updateTime 变化，展示时间跟着变）；缺 updateTime 的老数据回落发布时间。
export function resolveProductUpdateTimestamp(item) {
	if (!item || typeof item !== 'object') return { raw: '', date: null, field: '' };
	for (const field of ['updateTime', 'update_time']) {
		const raw = item[field];
		const date = normalizeDateInput(raw);
		if (date) return { raw, date, field };
	}
	return resolveProductPublishTimestamp(item);
}

export function formatBusinessDate(value) {
	if (/^\d{4}-\d{2}-\d{2}$/.test(String(value || ''))) return String(value);
	return formatDateKey(normalizeDateInput(value));
}

export function formatDateLabel(dateKey, now = new Date()) {
	const currentKey = formatDateKey(now);
	const yesterday = new Date(now.getFullYear(), now.getMonth(), now.getDate() - 1);
	const yesterdayKey = formatDateKey(yesterday);
	if (dateKey === currentKey) return '今天';
	if (dateKey === yesterdayKey) return '昨天';
	const match = String(dateKey || '').match(/^(\d{4})-(\d{2})-(\d{2})$/);
	return match ? `${match[2]}/${match[3]}` : dateKey || '日期未知';
}

const VIDEO_FILE_EXT = /\.(mp4|mov|m4v|avi|mkv|webm|3gp)(?:\?|#|$)/i;
const PRODUCT_MEDIA_FIELDS = [
	'imageList', 'imageListThumbnail', 'images', 'image', 'imageUrls', 'picUrls', 'detailList',
	'mainImage', 'mainImageThumbnail', 'mainImageUrl', 'productImage', 'cover', 'coverUrl', 'videoUrl'
];
const EXTRA_VIDEO_FIELDS = ['videoList', 'videos', 'videoUrl', 'video'];

function isEmptyMediaSource(value) {
	if (value === undefined || value === null || value === '') return true;
	if (Array.isArray(value)) return value.length === 0;
	if (typeof value === 'string') {
		const text = value.trim();
		return !text || text === '[]' || text === '{}' || text === 'null';
	}
	return false;
}

function extractMediaFileUrl(media) {
	if (media === undefined || media === null || media === '') return '';
	if (typeof media === 'string' || typeof media === 'number') {
		const text = String(media).trim();
		return !text || text === '[object Object]' ? '' : text;
	}
	if (typeof media !== 'object' || Array.isArray(media)) return '';
	const value = media.fileUrl || media.filePath || media.url || media.src || media.path ||
		media.image || media.img || media.ossUrl || '';
	const text = String(value || '').trim();
	return !text || text === '[object Object]' ? '' : text;
}

function isVideoMedia(fileUrl, object) {
	const explicitType = String((object && (object.fileType || object.type)) || '').toLowerCase();
	return explicitType === 'video' || VIDEO_FILE_EXT.test(fileUrl);
}

function buildVideoSnapshotUrl(videoUrl) {
	const url = String(videoUrl || '').trim();
	if (!url) return '';
	const cleanUrl = url.split('?')[0];
	if (cleanUrl.includes('.myqcloud.com/') || cleanUrl.includes('.cos.')) {
		return `${cleanUrl}?ci-process=snapshot&time=1&format=jpg&width=400`;
	}
	if (cleanUrl.includes('/api/files/')) {
		return cleanUrl.replace(/\.(mp4|mov|m4v|avi|mkv|webm)$/i, '.jpeg');
	}
	return `${cleanUrl}?x-oss-process=video/snapshot,t_1000,w_400,h_0,f_jpg`;
}

export function getTimelineMediaPreviewUrl(media) {
	if (!media) return '';
	if (media.fileType === 'video') {
		return media.coverUrl || buildVideoSnapshotUrl(media.fileUrl);
	}
	return media.fileUrl || '';
}

function appendNormalizedMedia(result, seen, source) {
	const rows = Array.isArray(source) ? source : parseList(source);
	for (let i = 0; i < rows.length; i += 1) {
		const media = rows[i];
		const object = media && typeof media === 'object' && !Array.isArray(media) ? media : {};
		const fileUrl = extractMediaFileUrl(media);
		if (!fileUrl) continue;
		const key = fileUrl.split('?')[0];
		if (seen[key]) continue;
		const video = isVideoMedia(fileUrl, object);
		let coverUrl = String(object.coverUrl || object.thumbUrl || object.poster || '').trim();
		if (video && !coverUrl) {
			const nextUrl = extractMediaFileUrl(rows[i + 1]);
			const nextObject = rows[i + 1] && typeof rows[i + 1] === 'object' && !Array.isArray(rows[i + 1])
				? rows[i + 1] : {};
			if (nextUrl && !isVideoMedia(nextUrl, nextObject)) {
				coverUrl = nextUrl;
				i += 1;
			}
		}
		seen[key] = true;
		result.push({
			fileUrl,
			coverUrl,
			fileType: video ? 'video' : 'image'
		});
	}
}

export function normalizeProductMedia(item) {
	const result = [];
	const seen = Object.create(null);
	for (let i = 0; i < PRODUCT_MEDIA_FIELDS.length; i += 1) {
		const raw = item && item[PRODUCT_MEDIA_FIELDS[i]];
		if (isEmptyMediaSource(raw)) continue;
		appendNormalizedMedia(result, seen, raw);
		if (result.length) break;
	}
	for (let i = 0; i < EXTRA_VIDEO_FIELDS.length; i += 1) {
		const raw = item && item[EXTRA_VIDEO_FIELDS[i]];
		if (isEmptyMediaSource(raw)) continue;
		appendNormalizedMedia(result, seen, raw);
	}
	return result;
}

export function normalizeTimelineProduct(item) {
	if (!item || typeof item !== 'object') return null;
	const timestamp = resolveProductPublishTimestamp(item);
	if (!timestamp.date) return null;
	const productId = getProductId(item);
	return {
		...item,
		__timelineId: productId,
		__timelineTimestamp: timestamp.date.getTime(),
		__timelineDate: formatDateKey(timestamp.date),
		__timelineMedia: normalizeProductMedia(item)
	};
}

export function normalizeTimelineProducts(list) {
	const seen = Object.create(null);
	return (Array.isArray(list) ? list : []).reduce((result, item) => {
		const normalized = normalizeTimelineProduct(item);
		if (!normalized) return result;
		if (normalized.__timelineId && seen[normalized.__timelineId]) return result;
		if (normalized.__timelineId) seen[normalized.__timelineId] = true;
		result.push(normalized);
		return result;
	}, []);
}

export function shiftBusinessDate(dateKey, days) {
	const match = String(dateKey || '').match(/^(\d{4})-(\d{2})-(\d{2})$/);
	if (!match) return '';
	const date = new Date(Number(match[1]), Number(match[2]) - 1, Number(match[3]) + Number(days || 0));
	return formatDateKey(date);
}

export function groupProductsByDate(list, now = new Date(), options = {}) {
	const groups = Object.create(null);
	(normalizeTimelineProducts(list)).forEach(item => {
		const date = item.__timelineDate;
		if (!groups[date]) groups[date] = { date, label: formatDateLabel(date, now), products: [] };
		groups[date].products.push(item);
	});
	const anchorDate = options && options.anchorDate ? String(options.anchorDate) : '';
	return Object.keys(groups).sort((left, right) => {
		if (anchorDate && left === anchorDate && right !== anchorDate) return -1;
		if (anchorDate && right === anchorDate && left !== anchorDate) return 1;
		return right.localeCompare(left);
	}).map(key => {
		const group = groups[key];
		group.products.sort((left, right) => right.__timelineTimestamp - left.__timelineTimestamp);
		return group;
	});
}


export function getProductDisplayTitle(item) {
	if (!item) return '';
	const value = item.name || item.description || item.title;
	return value === undefined || value === null || !String(value).trim() ? '' : String(value).trim();
}

function hasPositivePriceValue(value) {
	if (value === undefined || value === null || value === '') return false;
	if (typeof value === 'object') return hasPositivePriceValue(value.price);
	// 带上符号匹配，避免 "-5" 被截成 "5" 从而判定为有价
	const matches = String(value).match(/-?[0-9]+(\.[0-9]+)?/g);
	if (!matches) return false;
	return matches.some(item => Number(item) > 0);
}

export function hasTimelineVisiblePrice(item) {
	if (!item) return false;
	const fields = ['displayPrice', 'displayPriceNum', 'price', 'price2', 'price3', 'price4', 'priceNum'];
	if (fields.some(field => hasPositivePriceValue(item[field]))) return true;
	let specs = item.specDetailList;
	if (typeof specs === 'string') {
		try { specs = JSON.parse(specs); } catch (e) { specs = []; }
	}
	if (!Array.isArray(specs)) return false;
	return specs.some(spec => fields.some(field => hasPositivePriceValue(spec && spec[field])));
}

const TIMELINE_PRICE_FIELDS = ['price', 'price2', 'price3', 'price4'];

function extractPriceText(input) {
	if (input === undefined || input === null) return '';
	if (typeof input === 'object') {
		const value = input.price !== undefined ? input.price : input.value;
		return extractPriceText(value);
	}
	const text = String(input).trim();
	if (!text) return '';
	// 带上符号一起匹配：否则 "-5" 会被截成 "5"，负价被当成正价显示出来
	const matched = text.match(/-?[0-9]+(\.[0-9]+)?/);
	return matched ? matched[0] : '';
}

function isPositivePriceText(text) {
	if (!text) return false;
	// 支持区间文案（如 "12~30"）：所有数字都要大于 0
	const matches = String(text).match(/-?[0-9]+(\.[0-9]+)?/g);
	if (!matches) return false;
	const values = matches.map(Number).filter(value => Number.isFinite(value));
	if (!values.length) return false;
	return values.every(value => value > 0);
}

/** 价格位的可见性配置：支持 price={price,type} 与 priceType / price_type 两种下发形式 */
function getTimelinePriceVisibilityType(item, field) {
	if (!item) return '';
	const fieldValue = item[field];
	const directType = fieldValue && typeof fieldValue === 'object' ? fieldValue.type : undefined;
	const flatType = item[`${field}Type`] !== undefined ? item[`${field}Type`] : item[`${field}_type`];
	const type = directType !== undefined && directType !== null ? directType : flatType;
	if (type === undefined || type === null || type === '') return '';
	return String(type);
}

/**
 * 多规格商品的价格区间（与店铺列表同格式）：只有一个价返回该价，多个价返回 "12~30"。
 * 主价格位全为 0、价格只挂在规格明细上的商品，靠这里兜底。
 */
function getTimelineSpecPriceRange(specDetailList, fields) {
	let list = specDetailList;
	if (!list) return '';
	if (typeof list === 'string') {
		try { list = JSON.parse(list); } catch (e) { return ''; }
	}
	if (!Array.isArray(list) || !list.length) return '';
	for (let i = 0; i < fields.length; i += 1) {
		const field = fields[i];
		const values = list
			.map(detail => Number(detail && detail[field]))
			.filter(value => Number.isFinite(value) && value > 0);
		if (!values.length) continue;
		const min = Math.min(...values);
		const max = Math.max(...values);
		if (min === max) return String(min);
		return `${min}~${max}`;
	}
	return '';
}

/**
 * 定位弹窗商品卡片上的价格文案。
 *
 * <p>口径与店铺列表（ProductList.getDisplayPriceText）保持一致：访客优先用后端下发的
 * displayPrice，其次按可见性返回价格字段；店主按 price → price2 → price3 → price4 取第一个正值。
 * <b>任何取到的值 ≤ 0 都返回空串</b>，调用方据此不渲染价格。</p>
 *
 * @param {Object} item 商品
 * @param {Boolean} isOwner 是否为店主视角
 * @returns {String} 价格文案；无有效价格时为空串
 */
export function getTimelineDisplayPrice(item, isOwner = false) {
	if (!item) return '';
	if (!isOwner) {
		const direct = extractPriceText(item.displayPrice);
		if (isPositivePriceText(direct)) return direct;
		// 访客只能看到店主开放的价格位：type 为 '1' 表示可见；price 位没有配置时按可见处理
		const publicFields = TIMELINE_PRICE_FIELDS.filter(field => {
			const visibilityType = getTimelinePriceVisibilityType(item, field);
			return visibilityType === '1' || (field === 'price' && !visibilityType);
		});
		for (let i = 0; i < publicFields.length; i += 1) {
			const text = extractPriceText(item[publicFields[i]]);
			if (isPositivePriceText(text)) return text;
		}
		const publicRange = getTimelineSpecPriceRange(item.specDetailList, publicFields);
		return isPositivePriceText(publicRange) ? publicRange : '';
	}
	for (let i = 0; i < TIMELINE_PRICE_FIELDS.length; i += 1) {
		const text = extractPriceText(item[TIMELINE_PRICE_FIELDS[i]]);
		if (isPositivePriceText(text)) return text;
	}
	// 主价格位全 0 时，从规格明细里取区间（多规格商品）
	const rangeText = getTimelineSpecPriceRange(item.specDetailList, TIMELINE_PRICE_FIELDS);
	if (isPositivePriceText(rangeText)) return rangeText;
	const direct = extractPriceText(item.displayPrice);
	return isPositivePriceText(direct) ? direct : '';
}

function isTimelineAnchorOnlyHidden(context, item) {
	return !!(context && context.actionsAnchorOnly === true &&
		String(getProductId(item)) !== String(context.anchorProductId || ''));
}

export function getTimelineActionItems(context, item) {
	if (isTimelineAnchorOnlyHidden(context, item)) return [];
	if (!context || context.isOwner !== true) {
		return [
			{ key: 'download', label: '下载', icon: 'arrow-downward' },
			{ key: 'transfer', label: '一键转存', icon: 'share' }
		];
	}
	const isPinned = item && item.isPinned == 1;
	const isUnpublished = item && item.status == 2;
	// 与店铺列表的店主操作保持一致（顺序也一致）：删除 / 下载 / 下架(上架) / 置顶(取顶) / 刷新 / 编辑，
	// 各项最终都复用店铺列表的 handleDelete、handleUpdate 等同名逻辑，行为不会分叉。
	return [
		{ key: 'delete', label: '删除', icon: 'trash' },
		{ key: 'download', label: '下载', icon: 'arrow-downward' },
		{ key: isUnpublished ? 'takeon' : 'takeoff', label: isUnpublished ? '上架' : '下架', icon: 'download' },
		{ key: 'pin', label: isPinned ? '取顶' : '置顶', icon: 'arrow-upward' },
		{ key: 'refresh', label: '刷新', icon: 'reload' },
		{ key: 'edit', label: '编辑', icon: 'edit-pen' },
		{ key: 'share', label: '一键分享', icon: 'share' }
	];
}

export function resolveTimelineProductSelection(selectedProductId, item) {
	const productId = getProductId(item);
	if (!productId) return { selectedProductId: String(selectedProductId || ''), shouldOpen: false };
	return {
		selectedProductId: productId,
		shouldOpen: productId === String(selectedProductId || '')
	};
}

export function selectTimelineInitialProducts(list, anchorItem, limit = 20) {
	const maxItems = Math.max(1, Math.floor(Number(limit) || 20));
	const seenIds = Object.create(null);
	const uniqueItems = [];
	const append = item => {
		if (!item || typeof item !== 'object') return;
		const productId = getProductId(item);
		if (productId && seenIds[productId]) return;
		if (productId) seenIds[productId] = true;
		uniqueItems.push(item);
	};

	(Array.isArray(list) ? list : []).forEach(append);
	const anchorId = getProductId(anchorItem);
	let anchorIndex = uniqueItems.findIndex(item => getProductId(item) === anchorId);
	if (anchorIndex < 0 && anchorItem && typeof anchorItem === 'object') {
		uniqueItems.unshift(anchorItem);
		anchorIndex = 0;
	}
	if (uniqueItems.length <= maxItems) return uniqueItems;

	if (anchorIndex <= 0) return uniqueItems.slice(0, maxItems);

	let start = Math.max(0, anchorIndex - Math.floor(maxItems / 2));
	if (start + maxItems > uniqueItems.length) start = uniqueItems.length - maxItems;
	return uniqueItems.slice(start, start + maxItems);
}

export function groupTimelineProductsByOwner(list) {
	return (Array.isArray(list) ? list : []).reduce((groups, item) => {
		const ownerUserId = getProductOwnerId(item);
		if (!ownerUserId) return groups;
		if (!groups[ownerUserId]) groups[ownerUserId] = [];
		groups[ownerUserId].push(item);
		return groups;
	}, Object.create(null));
}

// ===== 时间线日期组 → 批量转存页的预勾选数据 =====
export const TIMELINE_TRANSFER_PRESELECT_KEY = '__timeline_transfer_preselect__';
export const TIMELINE_TRANSFER_PRESELECT_TTL_MS = 5 * 60 * 1000;

function normalizeTimelineProductIds(productIds) {
	const result = [];
	const seen = new Set();
	(Array.isArray(productIds) ? productIds : []).forEach(productId => {
		if (productId === null || productId === undefined) return;
		const normalized = String(productId).trim();
		if (!normalized || seen.has(normalized)) return;
		seen.add(normalized);
		result.push(normalized);
	});
	return result;
}

export function saveTimelineTransferPreselect({ userId, productIds }, storage = uni, now = Date.now()) {
	const normalizedUserId = userId === null || userId === undefined ? '' : String(userId).trim();
	const normalizedProductIds = normalizeTimelineProductIds(productIds);
	if (!normalizedUserId || normalizedProductIds.length === 0) return false;
	storage.setStorageSync(TIMELINE_TRANSFER_PRESELECT_KEY, {
		userId: normalizedUserId,
		productIds: normalizedProductIds,
		createdAt: now
	});
	return true;
}

export function consumeTimelineTransferPreselect(userId, storage = uni, now = Date.now()) {
	const cached = storage.getStorageSync(TIMELINE_TRANSFER_PRESELECT_KEY);
	storage.removeStorageSync(TIMELINE_TRANSFER_PRESELECT_KEY);
	if (!cached || typeof cached !== 'object') return null;
	if (String(cached.userId || '') !== String(userId || '')) return null;
	if (!Number.isFinite(Number(cached.createdAt))) return null;
	if (now - Number(cached.createdAt) > TIMELINE_TRANSFER_PRESELECT_TTL_MS) return null;
	const productIds = normalizeTimelineProductIds(cached.productIds);
	if (productIds.length === 0) return null;
	return { userId: String(cached.userId), productIds };
}

export function getTimelineGroupProductIds(group) {
	const products = group && Array.isArray(group.products) ? group.products : [];
	return normalizeTimelineProductIds(products.map(item => getProductId(item)));
}

export const TIMELINE_SHARE_COVER_COUNT = 3;

/**
 * 时间组分享卡片标题：与落地页（dateProducts）共用同一套文案。
 *
 * @param {String} dateKey yyyy-MM-dd
 * @returns {String}
 */
export function buildTimelineShareTitle(dateKey) {
	const raw = String(dateKey || '').trim();
	const matched = raw.match(/^(\d{4})-(\d{2})-(\d{2})$/);
	const label = matched ? `${matched[2]}/${matched[3]}` : (raw || '相册');
	return `【${label}上新】快来逛逛相册上新，可能有你喜欢的~`;
}

/**
 * 时间组分享封面素材：前 N 件商品的主图（视频取封面图），按顺序去重。
 * 兼容两种输入：已归一化的时间轴商品（带 __timelineMedia）与接口原始商品。
 *
 * @param {Object[]} products
 * @returns {String[]}
 */
export function collectTimelineShareCoverUrls(products) {
	const urls = [];
	const list = Array.isArray(products) ? products : [];
	for (let i = 0; i < list.length && urls.length < TIMELINE_SHARE_COVER_COUNT; i += 1) {
		const item = list[i];
		const mediaList = item && Array.isArray(item.__timelineMedia)
			? item.__timelineMedia
			: normalizeProductMedia(item);
		for (let j = 0; j < mediaList.length; j += 1) {
			const media = mediaList[j];
			const value = media && (media.fileType === 'video' ? media.coverUrl : media.fileUrl);
			if (!value || urls.indexOf(value) >= 0) continue;
			urls.push(value);
			break;
		}
	}
	return urls;
}

export function buildTimelineDateGroupShareItem(group, context = {}) {
	const date = group && group.date ? String(group.date).trim() : '';
	if (!/^\d{4}-\d{2}-\d{2}$/.test(date)) return null;
	const products = group && Array.isArray(group.products) ? group.products : [];
	const title = `${date.slice(5, 7)}/${date.slice(8, 10)}`;
	const firstWithMedia = products.find(item => item && Array.isArray(item.__timelineMedia) && item.__timelineMedia.length) || products[0];
	const media = firstWithMedia && Array.isArray(firstWithMedia.__timelineMedia) ? firstWithMedia.__timelineMedia[0] : null;
	return {
		__timelineDateShare: '1',
		date,
		title,
		shareTitle: buildTimelineShareTitle(date),
		userId: String((context && context.ownerUserId) || ''),
		shopLink: String((context && context.shopLink) || ''),
		newCount: context && context.newCount !== undefined && context.newCount !== null
			? String(context.newCount)
			: '',
		hotCount: context && context.hotCount !== undefined && context.hotCount !== null
			? String(context.hotCount)
			: '',
		imageUrl: getTimelineMediaPreviewUrl(media) || '',
		coverUrls: collectTimelineShareCoverUrls(products)
	};
}

export function parseTimelineDateGroupShareItem(item) {
	if (!item || typeof item !== 'object') return null;
	const flag = item.__timelineDateShare;
	if (!(flag === '1' || flag === 1 || flag === true || flag === 'true')) return null;
	const date = String(item.date || '').trim();
	if (!/^\d{4}-\d{2}-\d{2}$/.test(date)) return null;
	const title = String(item.title || `${date.slice(5, 7)}/${date.slice(8, 10)}`).trim();
	const shareTitle = String(item.shareTitle || `${title}商品`).trim();
	return {
		date,
		title,
		shareTitle,
		userId: String(item.userId || ''),
		shopLink: String(item.shopLink || ''),
		newCount: item.newCount !== undefined && item.newCount !== null ? String(item.newCount) : '',
		hotCount: item.hotCount !== undefined && item.hotCount !== null ? String(item.hotCount) : '',
		imageUrl: String(item.imageUrl || '')
	};
}

export function canBuildLocatorContext(item, options = {}) {
	const productId = getProductId(item);
	const timestamp = resolveProductPublishTimestamp(item);
	const ownerUserId = String(options.ownerUserId || getProductOwnerId(item) || '').trim();
	const shopLink = String(options.shopLink || '').trim();
	return !!(productId && timestamp.date && (ownerUserId || shopLink));
}

export function buildLocatorContext(item, options = {}) {
	const productId = getProductId(item);
	const timestamp = resolveProductPublishTimestamp(item);
	const ownerUserId = String(options.ownerUserId || getProductOwnerId(item) || '').trim();
	const shopLink = String(options.shopLink || '').trim();
	if (!canBuildLocatorContext(item, { ownerUserId, shopLink })) return null;
	const displayDate = formatBusinessDate(options.anchorDate) || formatDateKey(timestamp.date);
	return {
		anchorProductId: productId,
		anchorPublishAt: timestamp.raw || timestamp.date.toISOString(),
		anchorDate: displayDate,
		anchorItem: item,
		ownerUserId,
		shopLink,
		shopAvatar: String(options.shopAvatar || '').trim(),
		shopName: String(options.shopName || '').trim(),
		actionsAnchorOnly: options.actionsAnchorOnly === true,
		source: options.source || 'shop-style-3',
		isOwner: options.isOwner === true,
		initialProducts: Array.isArray(options.initialProducts) ? options.initialProducts : []
	};
}

// 分享返回刷新延迟窗口：微信分享面板「发送」后关闭会触发 App/页面 onShow，
// 其中的统计刷新、VIP 同步、分享卡片 canvas 预生成等动作与面板关闭动画
// （webview 重合成）叠加，会造成定位弹窗抖动。tap 分享按钮时记录时间戳，
// onShow 里据此把刷新推迟到动画稳定之后执行。
const LOCATOR_SHARE_RETURN_WINDOW_MS = 15 * 1000;
const LOCATOR_SHARE_RETURN_DELAY_MS = 1200;

/** 定位弹窗内 tap 分享按钮时调用：标记分享窗口起点 */
export function markLocatorShareTap() {
	try {
		const app = typeof getApp === 'function' ? getApp() : null;
		if (app && !app.globalData) app.globalData = {};
		if (app && app.globalData) app.globalData.__locatorShareTapAt = Date.now();
	} catch (e) {
		// 标记失败仅意味着本次不延迟刷新，不影响功能
	}
}

/**
 * 当前是否处于「分享返回」窗口内（tap 分享后 15s 内到来的 onShow 视为分享返回）。
 *
 * @returns {Number} 刷新需要推迟的毫秒数；0 表示无需推迟
 */
export function getShareReturnRefreshDelay() {
	try {
		const app = typeof getApp === 'function' ? getApp() : null;
		const at = app && app.globalData ? Number(app.globalData.__locatorShareTapAt) : 0;
		return at && Date.now() - at < LOCATOR_SHARE_RETURN_WINDOW_MS
			? LOCATOR_SHARE_RETURN_DELAY_MS
			: 0;
	} catch (e) {
		return 0;
	}
}
