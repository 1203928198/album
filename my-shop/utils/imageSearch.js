export const IMAGE_SEARCH_CACHE_KEY = '__image_search_result_v2__';
export const LEGACY_IMAGE_SEARCH_CACHE_KEY = '__image_search_result__';
export const IMAGE_SEARCH_CACHE_VERSION = 2;
export const IMAGE_SEARCH_CACHE_TTL = 5 * 60 * 1000;
export const IMAGE_SEARCH_DEFAULT_PAGE_SIZE = 50;
export const IMAGE_SEARCH_DEFAULT_THRESHOLD = 0.7;
export const IMAGE_SEARCH_BENEFIT_NAME = '以图搜图';
export const IMAGE_SEARCH_REQUEST_TIMEOUT = 25000;
export const IMAGE_SEARCH_UPLOAD_MAX_ATTEMPTS = 2;
export const IMAGE_SEARCH_UPLOAD_RETRY_DELAY = 250;

let imageSearchLoadingCount = 0;
// 每 startImageSearchLoading() 一次自增：入口页据此判断"遮罩是否已经被新一轮搜图接管"。
// 甲方需求9：连点两次相机时，上一轮的收口不能把新一轮刚显示的「识别中...」提前关掉。
let imageSearchLoadingSequence = 0;
// 兜底看门狗：若某条以图搜图流程因异常/中断导致计数永远未配对递减，
// 强制归零并关闭弹窗，杜绝"一直加载"（正常搜索不会超过 IMAGE_SEARCH_REQUEST_TIMEOUT）
const IMAGE_SEARCH_LOADING_WATCHDOG = 30000;
let imageSearchLoadingWatchdog = null;

/**
 * 需求9：搜图入口整轮搜索的兜底上限（毫秒）。
 * 超过这个时间还没拿到结果就强制关掉「识别中...」遮罩并提示可重试，
 * 避免"提示弹出来了、遮罩还盖着转圈"或者干脆看着像卡死。
 */
export const IMAGE_SEARCH_ENTRY_TIMEOUT = 8000;
/** 需求9：搜索结束但没有任何相似商品时的提示（留在当前页，可重试） */
export const IMAGE_SEARCH_NO_RESULT_TIP = '未找到相似商品，可换个角度或点击选择图片重试';
/** 需求9：入口页超时兜底提示 */
export const IMAGE_SEARCH_TIMEOUT_TIP = '搜索超时，请重试';

function clearImageSearchLoadingWatchdog() {
	if (imageSearchLoadingWatchdog) {
		clearTimeout(imageSearchLoadingWatchdog);
		imageSearchLoadingWatchdog = null;
	}
}

function armImageSearchLoadingWatchdog() {
	clearImageSearchLoadingWatchdog();
	imageSearchLoadingWatchdog = setTimeout(() => {
		imageSearchLoadingWatchdog = null;
		imageSearchLoadingCount = 0;
		if (typeof uni !== 'undefined' && typeof uni.hideLoading === 'function') {
			uni.hideLoading();
		}
	}, IMAGE_SEARCH_LOADING_WATCHDOG);
}

const VIDEO_EXTENSIONS = ['mp4', 'mov', 'm4v', 'avi', '3gp', 'webm'];

function asFiniteNumber(value, fallback = 0) {
	const number = Number(value);
	return Number.isFinite(number) ? number : fallback;
}

function firstValue(source, fields) {
	if (!source || typeof source !== 'object') return '';
	for (let index = 0; index < fields.length; index += 1) {
		const value = source[fields[index]];
		if (value !== undefined && value !== null && String(value).trim()) return value;
	}
	return '';
}

function getStorageApi(storage) {
	if (storage) return storage;
	if (typeof uni !== 'undefined') return uni;
	return null;
}

function getGlobalImageSearchStore() {
	try {
		if (typeof getApp !== 'function') return null;
		const app = getApp();
		if (!app) return null;
		if (!app.globalData) app.globalData = {};
		return app.globalData;
	} catch (error) {
		return null;
	}
}

function isValidImageSearchEnvelope(envelope, now) {
	return !!(envelope && Number(envelope.version) === IMAGE_SEARCH_CACHE_VERSION &&
		Number(envelope.expiresAt) >= now && envelope.payload);
}

function writeGlobalImageSearchEnvelope(envelope) {
	const globalStore = getGlobalImageSearchStore();
	if (!globalStore) return false;
	globalStore[IMAGE_SEARCH_CACHE_KEY] = envelope;
	return true;
}

function clearGlobalImageSearchEnvelope() {
	const globalStore = getGlobalImageSearchStore();
	if (!globalStore) return;
	try {
		delete globalStore[IMAGE_SEARCH_CACHE_KEY];
		delete globalStore[LEGACY_IMAGE_SEARCH_CACHE_KEY];
	} catch (error) { }
}

export function getImageSearchMediaType(file, filePath) {
	const rawType = String(file && (file.fileType || file.type) || '').toLowerCase();
	if (rawType === 'video' || rawType === 'image') return rawType;
	const extension = String(filePath || '').split('?')[0].split('.').pop().toLowerCase();
	return VIDEO_EXTENSIONS.includes(extension) ? 'video' : 'image';
}

export function normalizeImageSearchMedia(mediaResult) {
	const file = mediaResult && Array.isArray(mediaResult.tempFiles) ? mediaResult.tempFiles[0] : null;
	const fallbackPath = file && (file.tempFilePath || file.path);
	const sourceMediaType = getImageSearchMediaType(file, fallbackPath);
	const filePath = sourceMediaType === 'video' ? file && file.thumbTempFilePath : fallbackPath;
	if (!filePath) {
		return {
			ok: false,
			code: sourceMediaType === 'video' ? 'video_frame_unavailable' : 'file_unavailable',
			message: sourceMediaType === 'video' ? '视频封面获取失败' : '选择文件失败',
			file,
			sourceMediaType
		};
	}
	return {
		ok: true,
		file,
		filePath,
		mediaType: 'image',
		sourceMediaType,
		usesVideoFrame: sourceMediaType === 'video'
	};
}

/**
 * uni.uploadFile / uni.request 的 formData 值**必须是字符串**。
 * 直接塞 JS 布尔（或对象）会被序列化成 `[object Boolean]`，
 * 后端 @RequestParam Boolean 转换失败 → 500：
 *   "Failed to convert value of type 'java.lang.String' to required type 'java.lang.Boolean';
 *    ... Invalid boolean value [[object Boolean]]"
 * （2026-09-19 线上实际故障：图六加 priceAscending 布尔后每次搜图都 500）
 */
function toFormDataValue(value) {
	if (typeof value === 'boolean') {
		return value ? 'true' : 'false';
	}
	if (value === undefined || value === null) {
		return '';
	}
	return String(value);
}

export function buildImageSearchFormData(options = {}) {
	const page = Math.max(1, asFiniteNumber(options.page, 1));
	const size = Math.max(1, asFiniteNumber(options.size, IMAGE_SEARCH_DEFAULT_PAGE_SIZE));
	const formData = {
		page: toFormDataValue(page),
		size: toFormDataValue(size),
		searchScope: options.searchScope || 'dynamic',
		mediaType: options.mediaType || 'image',
		similarityThreshold: toFormDataValue(options.similarityThreshold !== undefined
			? asFiniteNumber(options.similarityThreshold, IMAGE_SEARCH_DEFAULT_THRESHOLD)
			: IMAGE_SEARCH_DEFAULT_THRESHOLD)
	};
	[
		'targetUserId',
		'category',
		'startTime',
		'endTime',
		'queryVariant',
		'candidateId',
		'regionId',
		'cropId',
		'queryImageId',
		// 图六：图搜结果同样支持排序与多选筛选，参数名与商品列表接口一致
		'sortType',
		'priceAscending',
		'sourceList',
		'categoryList',
		// 2026-10 新增：搜索框关键词。
		// 甲方需求：在搜索框里输入内容后点相机图标做图搜，输入的内容也要带进这次图搜请求。
		// 后端 POST /product/searchByImage 已同步新增同名 keyword 参数（ProductImageSearchDTO#keyword），
		// 匹配口径为「标题 name / 搜索码 barcode / 货号 productCode」模糊匹配，
		// 且与图片相似度结果是"且"的关系（先按图片召回，再要求命中关键词）。
		// 之所以必须加到白名单：本函数是"显式白名单透传"，未列出的字段会被静默丢弃——
		// 调用方传了 keyword 也不会出现在请求里，这正是此前"关键词没生效"的根因。
		'keyword',
		// 2026-10-29 新增：关键词未命中时是否允许回退为纯图搜（后端 ProductImageSearchDTO#keywordFallback）。
		// 传 false → 后端严格按关键词过滤，过滤后为空就返回空结果（前端显示"未找到相似商品"）；
		// 不传 → 后端保持旧行为（回退纯图搜 + keywordIgnored=true，前端提示"已展示全部相似商品"）。
		// 布尔由 toFormDataValue 统一转成 'false' 字符串再下发，避免 uni 序列化成 [object Boolean]。
		'keywordFallback'
	].forEach((field) => {
		if (options[field] !== undefined && options[field] !== null && String(options[field]) !== '') {
			// 统一转字符串：布尔会被 uni 序列化成 [object Boolean] 导致后端 500
			formData[field] = toFormDataValue(options[field]);
		}
	});
	return formData;
}

/**
 * 筛选弹窗的多选项数组 → 逗号串（后端按 JSON_OVERLAPS 多值匹配 JSON 源列）。
 * 与文本搜索 buildTextSearchParams 的口径一致：来源取 id（回退 userId），分类取 id。
 */
export function toImageSearchFilterCsv(list, field = 'id') {
	if (!Array.isArray(list) || list.length === 0) {
		return '';
	}
	return list
		.map((item) => {
			if (item === null || item === undefined) return '';
			if (typeof item !== 'object') return String(item);
			const value = item[field] !== undefined && item[field] !== null ? item[field] : item.userId;
			return value === undefined || value === null ? '' : String(value);
		})
		.filter((value) => value !== '')
		.join(',');
}

export function parseImageSearchUploadResponse(uploadResponse) {
	try {
		const raw = uploadResponse && typeof uploadResponse === 'object' && 'data' in uploadResponse
			? uploadResponse.data
			: uploadResponse;
		return typeof raw === 'string' ? JSON.parse(raw) : raw;
	} catch (error) {
		return null;
	}
}

export function normalizeImageSearchItem(item) {
	if (!item || typeof item !== 'object') return null;
	const productId = firstValue(item, ['id', 'productId', 'product_id', 'relaId', 'rela_id']);
	const ownerId = firstValue(item, ['createUserId', 'userId', 'sellerId', 'ownerId', 'shopUserId']);
	const similarity = asFiniteNumber(firstValue(item, [
		'relevanceScore', 'similarityScore', 'score', 'similarity', 'confidence'
	]), 0);
	return {
		...item,
		__imageSearch: {
			productId: productId === '' ? '' : String(productId),
			ownerId: ownerId === '' ? '' : String(ownerId),
			similarity
		}
	};
}

function normalizeImageSearchCandidate(candidate, index = 0) {
	if (!candidate || typeof candidate !== 'object') return null;
	const rawId = firstValue(candidate, [
		'id', 'candidateId', 'candidate_id', 'regionId', 'region_id', 'cropId', 'crop_id', 'queryImageId'
	]);
	const imageUrl = firstValue(candidate, [
		'imageUrl', 'image_url', 'url', 'fileUrl', 'file_url', 'thumbUrl', 'thumb_url',
		'coverUrl', 'cover_url', 'cropUrl', 'crop_url', 'path', 'filePath', 'mainImage'
	]);
	// normalizeImageSearchResponse() already normalizes candidates once. Keep the
	// explicit marker on a normalized metadata-only candidate instead of treating
	// the generated `items: []` field as proof that it owns an empty result set.
	// Otherwise a second normalization discards the aggregate search results and
	// produces the contradictory UI: "found 50" while every candidate shows 0.
	const hasOwnItems = typeof candidate.hasOwnItems === 'boolean'
		? candidate.hasOwnItems
		: ['items', 'records', 'products', 'list']
			.some((field) => Array.isArray(candidate[field]));
	const sourceItems = Array.isArray(candidate.items) ? candidate.items
		: Array.isArray(candidate.records) ? candidate.records
			: Array.isArray(candidate.products) ? candidate.products
				: Array.isArray(candidate.list) ? candidate.list
					: [];
	return {
		...candidate,
		id: rawId === '' ? `candidate-${index}` : String(rawId),
		imageUrl,
		label: candidate.label || candidate.name || candidate.title || `图${index + 1}`,
		hasOwnItems,
		total: Math.max(0, asFiniteNumber(candidate.total || candidate.totalCount || candidate.count, sourceItems.length)),
		items: sourceItems.map(normalizeImageSearchItem).filter(Boolean)
	};
}

function normalizeImageSearchCandidates(data) {
	if (!data || typeof data !== 'object') return [];
	const source = Array.isArray(data.candidates) ? data.candidates
		: Array.isArray(data.candidateImages) ? data.candidateImages
			: Array.isArray(data.imageCandidates) ? data.imageCandidates
				: Array.isArray(data.regions) ? data.regions
					: Array.isArray(data.cropImages) ? data.cropImages
						: Array.isArray(data.queryImages) ? data.queryImages
							: [];
	return source.map(normalizeImageSearchCandidate).filter(Boolean);
}

export function getImageSearchCandidateSelection(candidates, index = 0, fallback = {}) {
	const normalized = normalizeImageSearchCandidates({
		candidates: Array.isArray(candidates) ? candidates : []
	});
	const fallbackItems = Array.isArray(fallback.items) ? fallback.items : [];
	const fallbackTotal = Math.max(0, asFiniteNumber(fallback.total, fallbackItems.length));
	if (!normalized.length) {
		return {
			index: -1,
			candidate: null,
			items: fallbackItems,
			total: fallbackTotal,
			usesCandidateItems: false
		};
	}
	const safeIndex = Math.min(normalized.length - 1, Math.max(0, Math.floor(asFiniteNumber(index, 0))));
	const candidate = normalized[safeIndex];
	const candidateItems = Array.isArray(candidate.items) ? candidate.items : [];
	const usesCandidateItems = candidate.hasOwnItems === true;
	const items = usesCandidateItems ? candidateItems : fallbackItems;
	return {
		index: safeIndex,
		candidate,
		items,
		total: usesCandidateItems
			? Math.max(0, asFiniteNumber(candidate.total, items.length))
			: fallbackTotal,
		usesCandidateItems
	};
}

export function updateImageSearchCandidateResult(candidates, index, items, total) {
	const list = Array.isArray(candidates) ? candidates.slice() : [];
	const safeIndex = Math.floor(asFiniteNumber(index, -1));
	if (safeIndex < 0 || safeIndex >= list.length || !list[safeIndex]) return list;
	const normalizedItems = (Array.isArray(items) ? items : [])
		.map(normalizeImageSearchItem)
		.filter(Boolean);
	list[safeIndex] = {
		...list[safeIndex],
		hasOwnItems: true,
		disableLoadMore: false,
		total: Math.max(0, asFiniteNumber(total, normalizedItems.length)),
		items: normalizedItems
	};
	return list;
}

export function normalizeImageSearchResponse(uploadResponse) {
	const response = parseImageSearchUploadResponse(uploadResponse);
	const httpStatus = uploadResponse && typeof uploadResponse === 'object'
		? asFiniteNumber(uploadResponse.statusCode, 0)
		: 0;
	const code = response && response.code !== undefined ? Number(response.code) : 0;
	const data = response && response.data && typeof response.data === 'object' ? response.data : {};
	const sourceItems = Array.isArray(data.items) ? data.items
		: Array.isArray(data.records) ? data.records
			: Array.isArray(data.list) ? data.list
				: [];
	const items = sourceItems.map(normalizeImageSearchItem).filter(Boolean);
	const candidates = normalizeImageSearchCandidates(data);
	const totalValue = data.total !== undefined ? data.total
		: data.totalCount !== undefined ? data.totalCount
			: data.count;
	const total = Math.max(0, asFiniteNumber(totalValue, items.length));
	return {
		ok: code === 200 && (!httpStatus || httpStatus < 400),
		code,
		httpStatus,
		message: response && (response.message || response.msg) || '',
		items,
		candidates,
		total,
		// 2026-10 新增：服务端"关键词软过滤兜底"标记。
		// 语义：本次图搜带了搜索框关键词，但关键词把图片召回的商品全滤空了，
		// 服务端已自动回退为"纯图搜"结果，并置 data.keywordIgnored=true。
		// 前端据此提示用户「关键词未匹配到，已展示全部相似商品」，缺省 false。
		// 2026-10-29：搜索页/搜图中心改为传 keywordFallback=false（严格按关键词，空则空），
		// 该标记在这两个入口下恒为 false；保留解析是为兼容不带该参数的其它调用方与旧缓存。
		keywordIgnored: data.keywordIgnored === true,
		data,
		raw: response
	};
}

/**
 * 判断一条服务端文案能不能直接给用户看。
 *
 * <p>除了长度/换行约束，还要求**含中文**：Java 的业务文案都是中文（「搜索超时，请重试」等），
 * 而上游透出来的英文/技术细节（"canonical search is not enabled"、"connect timed out"）
 * 一律不允许落到用户界面上，仍走各自的兜底文案。</p>
 */
function isExposableServerMessage(message) {
	if (!message || message.length > 60) return false;
	if (/[<>\r\n]/.test(message)) return false;
	return /[\u4e00-\u9fa5]/.test(message);
}

/**
 * 传输层/网关级失败：nginx、CDN 或反向代理直接返回 5xx，或者返回的是 HTML 错误页。
 *
 * <p>这类失败**没有**服务端业务文案可用（body 是 HTML，解析不出 message），
 * 所以只能统一兜底成"服务暂时不可用"。</p>
 */
function isGatewayFailure(httpStatus, loweredMessage) {
	return httpStatus >= 502 ||
		loweredMessage.includes('bad gateway') ||
		loweredMessage.includes('<html') ||
		loweredMessage.includes('<!doctype');
}

export function getImageSearchResponseError(result, fallbackMessage = '图片搜索失败，请重试') {
	const message = String(result && result.message || '').trim();
	const lowered = message.toLowerCase();
	// httpStatus 是**真实 HTTP 状态码**（uni.uploadFile 的 statusCode）；code 是响应体里的业务码。
	// Java 的业务错误一律 HTTP 200 + body 里的 code/message（GlobalExceptionHandler → Result.error），
	// 所以下面判定"网关失败"必须以 httpStatus 为准，不能拿业务码去套 502/503/504。
	const httpStatus = Number(result && result.httpStatus) || 0;
	const code = Number(result && result.code) || 0;
	const status = httpStatus || code;
	if (status === 401 || status === 403) {
		return { code: 'unauthorized', message: '登录状态已失效，请重新登录' };
	}
	if (status === 413 || lowered.includes('too large')) {
		return { code: 'file_too_large', message: '图片过大，请压缩后重试' };
	}
	// 服务端自己的中文业务文案优先。
	//
	// 修的是什么：此前先按 `status === 502/503/504` 判"服务不可用"，而 `status` 取的是
	// `httpStatus || code`，于是 Java 返回的业务码 504（超时）+「搜索超时，请重试」会被
	// 覆盖成「图片搜索服务暂时不可用，请稍后重试」——用户看到的文案与事实不符，也就没法知道
	// "这次只是慢"。现在只有在**真的**是网关失败（HTTP 5xx / HTML 错误页）或者服务端没有可展示
	// 文案时，才用"服务不可用"兜底。
	if (isExposableServerMessage(message) && !isGatewayFailure(httpStatus, lowered)) {
		return { code: 'server_response', message };
	}
	// 业务码本身就是 5xx 语义（Java：502 上游响应异常 / 503 上游不可用 / 504 上游超时），
	// 但**没有**可展示的中文文案时，也必须落到"服务不可用"，而不是让调用方的兜底文案
	// （例如首页传的「未找到相似商品」）把"服务出错"说成"没有结果"。
	const businessUnavailable = code >= 502 && code <= 504;
	if (isGatewayFailure(httpStatus, lowered) || businessUnavailable ||
		status === 502 || status === 503 || status === 504) {
		return { code: 'service_unavailable', message: '图片搜索服务暂时不可用，请稍后重试' };
	}
	if (lowered.includes('format') || lowered.includes('unsupported') || lowered.includes('格式')) {
		return { code: 'unsupported', message: '暂不支持该文件格式' };
	}
	return {
		code: 'server_response',
		message: isExposableServerMessage(message) ? message : fallbackMessage
	};
}

export function createImageSearchPayload(options = {}) {
	const formData = buildImageSearchFormData(options.formData || options);
	return {
		items: (Array.isArray(options.items) ? options.items : []).map(normalizeImageSearchItem).filter(Boolean),
		filePath: options.filePath || '',
		page: Math.max(1, asFiniteNumber(options.page, formData.page)),
		pageSize: Math.max(1, asFiniteNumber(options.pageSize, formData.size)),
		total: Math.max(0, asFiniteNumber(options.total, 0)),
			formData,
			entry: options.entry || '',
			mediaType: options.mediaType || formData.mediaType || 'image',
			sourceMediaType: options.sourceMediaType || options.mediaType || 'image',
			candidates: normalizeImageSearchCandidates({
				candidates: Array.isArray(options.candidates) ? options.candidates : []
			}),
			timings: options.timings || null,
			// 2026-10 新增：关键词软过滤兜底标记，随图搜结果一起进缓存。
			// 为什么必须进缓存：搜图中心搜完是"写缓存 → 跳结果页 → 结果页读缓存渲染"，
			// 只在内存里传这个标记的话，结果页（新页面实例、从 storage 读）拿不到，
			// 用户就永远看不到"关键词没匹配到"的提示。
			keywordIgnored: options.keywordIgnored === true
		};
	}

export function clearImageSearchResult(storage) {
	const api = getStorageApi(storage);
	if (api && typeof api.removeStorageSync === 'function') {
		api.removeStorageSync(IMAGE_SEARCH_CACHE_KEY);
		api.removeStorageSync(LEGACY_IMAGE_SEARCH_CACHE_KEY);
	}
	clearGlobalImageSearchEnvelope();
}

export function writeImageSearchResult(payload, options = {}) {
	const api = getStorageApi(options.storage);
	const now = asFiniteNumber(options.now, Date.now());
	const envelope = {
		version: IMAGE_SEARCH_CACHE_VERSION,
		createdAt: now,
		expiresAt: now + IMAGE_SEARCH_CACHE_TTL,
		payload: createImageSearchPayload(payload)
	};
	let stored = false;
	try {
		clearImageSearchResult(api);
		if (api && typeof api.setStorageSync === 'function') {
			api.setStorageSync(IMAGE_SEARCH_CACHE_KEY, envelope);
			stored = true;
		}
	} catch (error) { }
	return writeGlobalImageSearchEnvelope(envelope) || stored;
}

export function readImageSearchResult(options = {}) {
	const api = getStorageApi(options.storage);
	const now = asFiniteNumber(options.now, Date.now());
	let payload = null;
	try {
		const envelope = api && typeof api.getStorageSync === 'function'
			? api.getStorageSync(IMAGE_SEARCH_CACHE_KEY)
			: null;
		if (isValidImageSearchEnvelope(envelope, now)) {
			payload = createImageSearchPayload(envelope.payload);
		} else {
			const legacy = api && typeof api.getStorageSync === 'function'
				? api.getStorageSync(LEGACY_IMAGE_SEARCH_CACHE_KEY)
				: null;
			const legacyTime = legacy && asFiniteNumber(legacy.ts, 0);
			if (legacy && legacyTime && now - legacyTime <= IMAGE_SEARCH_CACHE_TTL) {
				payload = createImageSearchPayload(legacy);
			}
		}
		if (!payload) {
			const globalStore = getGlobalImageSearchStore();
			const globalEnvelope = globalStore ? globalStore[IMAGE_SEARCH_CACHE_KEY] : null;
			if (isValidImageSearchEnvelope(globalEnvelope, now)) {
				payload = createImageSearchPayload(globalEnvelope.payload);
			}
		}
	} catch (error) {
		payload = null;
	} finally {
		if (options.consume !== false) clearImageSearchResult(api);
	}
	return payload;
}

export function finishImageSearchLoading(delay = 0) {
	const wait = Math.max(0, asFiniteNumber(delay, 0));
	const hide = () => {
		imageSearchLoadingCount = Math.max(0, imageSearchLoadingCount - 1);
		if (imageSearchLoadingCount > 0) return;
		// 计数归零，说明所有搜索流程已结束，解除看门狗
		clearImageSearchLoadingWatchdog();
		if (typeof uni !== 'undefined' && typeof uni.hideLoading === 'function') {
			uni.hideLoading();
		}
	};
	if (wait > 0) {
		setTimeout(hide, wait);
		return;
	}
	hide();
}

export function startImageSearchLoading(options = {}) {
	imageSearchLoadingCount += 1;
	imageSearchLoadingSequence += 1;
	// 每条流程开始都刷新看门狗计时，异常中断时兜底强制复位，避免弹窗永久残留
	armImageSearchLoadingWatchdog();
	if (typeof uni !== 'undefined' && typeof uni.showLoading === 'function') {
		uni.showLoading({
			title: options.title || '识别中...',
			mask: options.mask !== false
		});
	}
	// 返回本轮流水号：收口时回传，可判断遮罩是否已被更新的流程接管（见 closeImageSearchLoading）
	return imageSearchLoadingSequence;
}

export function isImageSearchLoadingActive() {
	return imageSearchLoadingCount > 0;
}

/**
 * 需求9（遮罩必须闭合）：无条件收口遮罩。
 *
 * <p>为什么不能只用 finishImageSearchLoading()：它是"配对递减"，计数只要因为任何
 * 一条异常分支少减一次（请求被拦截器拦下既不走 success 也不走 fail、页面切换丢定时器…），
 * 计数就永远 > 0，此后每次 finish 都会在 `imageSearchLoadingCount > 0` 处直接 return，
 * 于是 uni.hideLoading() 再也不会被调用 —— 遮罩留着转圈，而提示照弹，就是甲方截图里的
 * 「未找到相似商品 + 识别中...遮罩」同时出现。</p>
 *
 * @param {Object} [options]
 * @param {Number} [options.sequence] 本轮流程开始时的流水号。若期间已有更新的流程开始
 *        （用户连点相机、多图串行等），则只做一次配对递减、不强制收口，避免误关新一轮的遮罩。
 * @returns {Boolean} 是否执行了强制收口
 */
export function closeImageSearchLoading(options = {}) {
	const sequence = options.sequence;
	if (sequence !== undefined && sequence !== null && asFiniteNumber(sequence, -1) !== imageSearchLoadingSequence) {
		finishImageSearchLoading();
		return false;
	}
	imageSearchLoadingCount = 0;
	clearImageSearchLoadingWatchdog();
	if (typeof uni !== 'undefined' && typeof uni.hideLoading === 'function') {
		uni.hideLoading();
	}
	return true;
}

/**
 * 需求9：搜图入口的统一收口器 —— 成功 / 空结果 / 失败 / 超时 / 主动中断都只收口一次遮罩。
 *
 * <p>用法：`startImageSearchLoading()` 拿到流水号后建 guard，所有 return 分支都先
 * `guard.settle()` 再给提示（必须"先关遮罩后提示"，否则 App/H5 上会出现遮罩与提示同屏）。</p>
 */
export function createImageSearchEntryGuard(options = {}) {
	const timeout = Math.max(0, asFiniteNumber(options.timeout, IMAGE_SEARCH_ENTRY_TIMEOUT));
	const sequence = options.sequence;
	const onTimeout = typeof options.onTimeout === 'function' ? options.onTimeout : null;
	let settled = false;
	let timer = null;
	const clearTimer = () => {
		if (timer !== null) {
			clearTimeout(timer);
			timer = null;
		}
	};
	const settle = () => {
		if (settled) return false;
		settled = true;
		clearTimer();
		closeImageSearchLoading({ sequence });
		return true;
	};
	const fireTimeout = () => {
		timer = null;
		if (settled) return;
		settled = true;
		// 超时同样必须关遮罩，再交给调用方给可重试提示
		closeImageSearchLoading({ sequence });
		if (onTimeout) {
			try {
				onTimeout();
			} catch (error) {
				if (typeof console !== 'undefined' && typeof console.error === 'function') {
					console.error('[image-search] entry timeout handler failed', error);
				}
			}
		}
	};
	if (timeout > 0) timer = setTimeout(fireTimeout, timeout);
	return {
		settle,
		isSettled: () => settled
	};
}

/**
 * 需求9：一次图搜响应里"到底有没有结果"的判定口径。
 *
 * <p>证据（后端 javaitem）：
 * {@code ProductImageSearchResultDTO = { items, total, page, size, candidates }}；
 * 空结果时 {@code ProductServiceImpl#emptyImageSearchResult} 返回 items=[]、total=0。
 * candidates 只是"识别出的内容块"元信息（{@code ImageSearchQueryCandidateDTO} 仅
 * id/label/imageUrl，没有任何商品条目），没有结果时同样可能非空
 * （buildImageSearchCandidates 只依赖向量服务返回 queryVariants），
 * 所以**不能**用 candidates.length 判断有没有结果。</p>
 *
 * <p>结果页真正渲染的是 getImageSearchCandidateSelection() 的选择结果：候选自带 items
 * （hasOwnItems=true）时用候选自己的，否则用聚合 items —— 这里按同一口径统计。</p>
 */
export function countImageSearchResultItems(result) {
	if (!result) return 0;
	const aggregate = Array.isArray(result.items) ? result.items.length : 0;
	const candidates = Array.isArray(result.candidates) ? result.candidates : [];
	return candidates.reduce((total, candidate) => {
		if (!candidate || candidate.hasOwnItems !== true || !Array.isArray(candidate.items)) return total;
		return total + candidate.items.length;
	}, aggregate);
}

export function hasImageSearchResult(result) {
	return !!(result && result.ok) && countImageSearchResultItems(result) > 0;
}

/** 需求9（口径纠正）：入口页提示条自动消失时间。用户重新选图/点「关闭」也会立即清除。 */
export const IMAGE_SEARCH_TIP_AUTO_HIDE = 10000;

/**
 * 需求9（口径纠正）：把「没结果 / 失败」的提示显示在**当前入口页**（首页 / 店铺页 / 搜图中心）上。
 *
 * <p>甲方原话口径：没结果不跳结果页，就在首页显示「未找到相似商品」。
 * 因此这里不弹 toast，而是写入页面 data 由模板渲染成一个可关闭、会自动消失的提示条
 * （toast 会一闪而过、且与遮罩同屏时就是甲方截图里的那个 bug）。</p>
 *
 * <p><b>页面必须已在 data 中声明 `imageSearchTip` 与 `imageSearchTipTimer`</b>，
 * 否则 Vue2 对未声明属性赋值不具响应性（与 mixins/imageSearchMulti.js 里
 * imageSearchApplyPickFallback 的要求一致）。</p>
 */
export function showImageSearchTip(vm, text) {
	if (!vm) return '';
	const message = String(text || '').trim();
	if (!message) return '';
	if (vm.imageSearchTipTimer) {
		clearTimeout(vm.imageSearchTipTimer);
		vm.imageSearchTipTimer = null;
	}
	vm.imageSearchTip = message;
	vm.imageSearchTipTimer = setTimeout(() => {
		vm.imageSearchTipTimer = null;
		vm.imageSearchTip = '';
	}, IMAGE_SEARCH_TIP_AUTO_HIDE);
	return message;
}

/** 需求9：清除入口页提示（新一轮选图/重试开始、成功跳转、用户点「关闭」时调用，避免残留） */
export function clearImageSearchTip(vm) {
	if (!vm) return;
	if (vm.imageSearchTipTimer) {
		clearTimeout(vm.imageSearchTipTimer);
		vm.imageSearchTipTimer = null;
	}
	if (vm.imageSearchTip) vm.imageSearchTip = '';
}

/**
 * 仅更新正在显示的 loading 文案（需求3.1 多图：「上传中 2/5」）。
 * 不改变计数：start/finish 仍然成对调用，避免多图串行把 loading 提前关掉。
 */
export function setImageSearchLoadingTitle(title) {
	const text = String(title || '').trim();
	if (!text || imageSearchLoadingCount <= 0) return;
	if (typeof uni !== 'undefined' && typeof uni.showLoading === 'function') {
		uni.showLoading({
			title: text,
			mask: true
		});
	}
}

export function navigateToImageSearchResult(options = {}) {
	const url = options.url || '/subpages/search/searchPage?imageSearch=1';
	const delay = Math.max(0, asFiniteNumber(options.delay, 80));
	const loadingFinishDelay = Math.max(0, asFiniteNumber(options.loadingFinishDelay, 350));
	const toastTitle = String(options.toastTitle || '').trim();
	const toastIcon = options.toastIcon || 'none';
	const failTitle = options.failTitle || '跳转失败，请重试';
	// 需求9：入口页已经用收口器（createImageSearchEntryGuard）关过遮罩时传 finishLoading: null，
	// 由调用方独占遮罩生命周期，这里不再重复关（重复关会误关结果页自己刚显示的 loading）。
	const finishLoading = options.finishLoading === null
		? null
		: (typeof options.finishLoading === 'function' ? options.finishLoading : finishImageSearchLoading);
	const closeLoading = (wait = 0) => {
		if (!finishLoading) return;
		finishLoading(wait);
	};
	const runToast = () => {
		if (!toastTitle || typeof uni === 'undefined' || typeof uni.showToast !== 'function') return;
		setTimeout(() => {
			uni.showToast({
				title: toastTitle,
				icon: toastIcon
			});
		}, loadingFinishDelay + 20);
	};
	const doNavigate = (resolve) => {
		if (typeof uni === 'undefined' || typeof uni.navigateTo !== 'function') {
			// 兜底：没有跳转能力时也必须闭合遮罩，否则「识别中...」会一直转
			closeLoading();
			resolve(false);
			return;
		}
		uni.navigateTo({
			url,
			success: () => {
				closeLoading(loadingFinishDelay);
				runToast();
				resolve(true);
			},
			fail: (error) => {
				if (typeof console !== 'undefined' && typeof console.error === 'function') {
					console.error('[image-search] navigate result failed', error);
				}
				closeLoading();
				if (typeof uni.showToast === 'function') {
					uni.showToast({
						title: failTitle,
						icon: 'none'
					});
				}
				resolve(false);
			}
		});
	};
	return new Promise((resolve) => {
		if (delay > 0) {
			setTimeout(() => doNavigate(resolve), delay);
			return;
		}
		doNavigate(resolve);
	});
}

export function isImageSearchCancel(error) {
	const message = String(error && (error.errMsg || error.message) || '').toLowerCase();
	return message.includes('cancel');
}

export function getImageSearchError(error, fallbackMessage = '图片搜索失败，请重试') {
	if (isImageSearchCancel(error)) return { code: 'cancelled', message: '', silent: true };
	const message = String(error && (error.errMsg || error.message) || '').toLowerCase();
	if (message.includes('timeout') || message.includes('timed out')) {
		return { code: 'timeout', message: '搜索超时，请重试', silent: false };
	}
	if (message.includes('format') || message.includes('unsupported')) {
		return { code: 'unsupported', message: '暂不支持该文件格式', silent: false };
	}
	return { code: 'request_failed', message: fallbackMessage, silent: false };
}

export function shouldRetryImageSearchUpload(response, error) {
	const status = Number(response && response.statusCode) || 0;
	if ([408, 429, 500, 502, 503, 504].includes(status)) return true;
	if (!error || isImageSearchCancel(error)) return false;
	const message = String(error.errMsg || error.message || '').toLowerCase();
	return message.includes('timeout') || message.includes('network') ||
		message.includes('socket') || message.includes('connection') ||
		message.includes('uploadfile:fail') || message.includes('upload file fail');
}

export function uploadImageSearchWithRetry(options = {}, runtime) {
	const api = runtime || (typeof uni !== 'undefined' ? uni : null);
	const {
		success,
		fail,
		complete,
		maxAttempts = IMAGE_SEARCH_UPLOAD_MAX_ATTEMPTS,
		retryDelay = IMAGE_SEARCH_UPLOAD_RETRY_DELAY,
		...uploadOptions
	} = options;
	const attemptsLimit = Math.max(1, Math.floor(asFiniteNumber(maxAttempts, IMAGE_SEARCH_UPLOAD_MAX_ATTEMPTS)));
	const baseDelay = Math.max(0, asFiniteNumber(retryDelay, IMAGE_SEARCH_UPLOAD_RETRY_DELAY));
	let attempt = 0;
	let activeTask = null;
	let retryTimer = null;
	let aborted = false;

	const report = (level, event, response, error) => {
		if (typeof console === 'undefined' || typeof console[level] !== 'function') return;
		console[level]('[image-search]', {
			event,
			attempt,
			maxAttempts: attemptsLimit,
			statusCode: Number(response && response.statusCode) || 0,
			errorCode: getImageSearchError(error || response, '上传失败').code
		});
	};
	const finish = (callback, value) => {
		if (typeof callback === 'function') callback(value);
		if (typeof complete === 'function') complete(value);
	};
	const scheduleRetry = (response, error, run) => {
		report('warn', 'upload_retry', response, error);
		const delay = baseDelay * (2 ** Math.max(0, attempt - 1));
		if (delay <= 0) {
			run();
			return;
		}
		retryTimer = setTimeout(run, delay);
	};
	const run = () => {
		if (aborted) return;
		attempt += 1;
		if (!api || typeof api.uploadFile !== 'function') {
			const error = { errMsg: 'uploadFile:fail unavailable' };
			report('error', 'upload_failed', null, error);
			finish(fail, error);
			return;
		}
		activeTask = api.uploadFile({
			...uploadOptions,
			success: (response) => {
				if (shouldRetryImageSearchUpload(response, null) && attempt < attemptsLimit) {
					scheduleRetry(response, null, run);
					return;
				}
				if (shouldRetryImageSearchUpload(response, null)) {
					report('error', 'upload_failed', response, null);
				}
				finish(success, response);
			},
			fail: (error) => {
				if (shouldRetryImageSearchUpload(null, error) && attempt < attemptsLimit) {
					scheduleRetry(null, error, run);
					return;
				}
				if (!isImageSearchCancel(error)) report('error', 'upload_failed', null, error);
				finish(fail, error);
			}
		});
	};

	run();
	return {
		abort() {
			aborted = true;
			if (retryTimer) clearTimeout(retryTimer);
			if (activeTask && typeof activeTask.abort === 'function') activeTask.abort();
		}
	};
}

export function createImageSearchTrace(entry, now = Date.now()) {
	return {
		entry: entry || 'unknown',
		startedAt: now,
		lastAt: now,
		stages: {}
	};
}

export function markImageSearchStage(trace, stage, now = Date.now()) {
	if (!trace || !stage) return trace;
	trace.stages[stage] = Math.max(0, now - trace.lastAt);
	trace.lastAt = now;
	trace.total = Math.max(0, now - trace.startedAt);
	return trace;
}

export function reportImageSearchTrace(trace, extra = {}) {
	if (!trace) return null;
	const report = {
		entry: trace.entry,
		total: trace.total || Math.max(0, Date.now() - trace.startedAt),
		stages: { ...trace.stages },
		...extra
	};
	if (typeof console !== 'undefined' && typeof console.info === 'function') {
		console.info('[image-search]', report);
	}
	return report;
}
