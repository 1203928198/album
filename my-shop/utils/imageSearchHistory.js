/**
 * 搜图历史（按登录账号隔离的本地存储）
 *
 * 需求背景（2026-11-01）：
 *   甲方要求「全部新增搜图入口交互统一，参考拼多多截图多图搜图效果」。
 *   拼多多那套页面顶部有一条可左右滑动的图片带：该账号搜图用过的图片按添加顺序排列，
 *   点其中任意一张就用它重新搜同款（2026-11-02 甲方要求：不要因为重新使用某张图就把它挪位置）。
 *   本文件就是这条图片带的数据源。
 *
 * 为什么要按账号隔离：
 *   同一台手机上可能先后登录多个账号（供货商 / 买家 / 店主）。如果共用一个 storage key，
 *   换账号后会把上一个账号搜过的商品图当成"自己的搜图历史"显示出来，属于串号（数据越权展示）。
 *   因此 key 里带上账号 id，并且在读的时候再校验一次当前登录的 token，
 *   账号一旦变化就直接返回空列表（不删数据，避免 A 账号登录时把 B 账号的历史清掉）。
 *
 * 为什么要把临时文件「持久化」：
 *   相机 / 相册取到的 filePath 是运行时临时路径（如 App 的 _doc/uniapp_temp/…、
 *   小程序的 wxfile://…），App 重启或系统清理缓存后文件就没了，图片带会变成一堆裂图。
 *   所以入库前先 uni.saveFile 转成持久路径；保存失败（H5 不支持 / 存储已满 / 权限问题）
 *   则退回原临时路径，功能不中断，只是重启后可能显示不出来（点开时会提示"图片已失效"并自动移除）。
 *
 * 容量策略：
 *   最多保留 IMAGE_SEARCH_HISTORY_MAX_ITEMS 条、超过 IMAGE_SEARCH_HISTORY_TTL 的记录在读取时淘汰。
 *   之所以要限制：uni storage 单 key 有上限（微信小程序单 key 1MB、总量 10MB），
 *   而这里每条只是几个字符串字段，不存图片二进制，20 条足够覆盖"最近用过的图"。
 */

/** storage key 前缀：真实的 key = 前缀 + ':' + 账号 id */
export const IMAGE_SEARCH_HISTORY_STORAGE_PREFIX = '__image_search_history_v1__';

/** 最多保留多少条历史（拼多多同类页面也只看最近几张，过多没有意义） */
export const IMAGE_SEARCH_HISTORY_MAX_ITEMS = 20;

/** 单条历史记录的有效期：30 天（超过后读取时自动淘汰） */
export const IMAGE_SEARCH_HISTORY_TTL = 30 * 24 * 60 * 60 * 1000;

/**
 * 「相机页拍完 → 结果页读取」这一次性交接用的 storage key。
 *
 * 为什么用 storage 而不是 URL 参数：
 *   本地临时路径里带 `/`、`://`、`?` 等字符，直接拼进 url 会被转义甚至截断；
 *   而页面跳转（redirectTo）又不支持 eventChannel 传参。
 *   所以相机页先写这里，结果页 onLoad/onShow 读一次并立刻删除（consume 语义），
 *   保证不会因为返回栈复用而重复触发搜图。
 */
export const IMAGE_SEARCH_PENDING_CAPTURE_KEY = '__image_search_pending_capture__';

/** 取 uni 全局对象；在单元测试环境里可能不存在，统一兜底为 null */
function getUni() {
	if (typeof uni !== 'undefined' && uni) return uni;
	return null;
}

/** 当前登录账号 id（未登录返回空串） */
export function getImageSearchAccountId() {
	const api = getUni();
	if (!api || typeof api.getStorageSync !== 'function') return '';
	try {
		const id = api.getStorageSync('id');
		return id === undefined || id === null ? '' : String(id).trim();
	} catch (error) {
		return '';
	}
}

/** 当前登录 token（用来校验"读到的历史是不是当前账号的"，未登录返回空串） */
function getImageSearchAccountToken() {
	const api = getUni();
	if (!api || typeof api.getStorageSync !== 'function') return '';
	try {
		const token = api.getStorageSync('token');
		return token === undefined || token === null ? '' : String(token).trim();
	} catch (error) {
		return '';
	}
}

/** 拼出当前账号的 storage key；未登录返回空串（调用方据此跳过读写） */
export function getImageSearchHistoryStorageKey() {
	const accountId = getImageSearchAccountId();
	if (!accountId) return '';
	return IMAGE_SEARCH_HISTORY_STORAGE_PREFIX + ':' + accountId;
}

/**
 * 把 storage 里读到的原始值整理成合法记录列表。
 *
 * 为什么要整理：storage 是历史版本残留 / 用户手动改数据 / 写入中断都可能留下脏值
 * （字符串、缺字段、时间为未来时间的对象）。这里逐条做类型兜底，
 * 任何一条脏数据都不应该让整条图片带渲染报错。
 *
 * @param {Array} raw storage 里的原始数组
 * @param {Number} now 当前时间戳（便于测试注入）
 * @returns {Array} 干净的记录列表
 */
/**
 * storage 原始值 → 记录数组。
 *
 * 【2026-11-02 修复：搜第二张图时第一张"被覆盖"】
 * 根因是不同端 `uni.getStorageSync` 的返回形态不一致：
 *   · 微信小程序：写对象、读对象；
 *   · App / H5 / 部分基础库：写入时被序列化成 **JSON 字符串**，读回来也是字符串。
 * 旧实现只认 `Array.isArray(raw)`，遇到字符串一律当成"没有历史"，
 * 于是每搜一张图都从空列表开始写，storage 里永远只有最后一张 ——
 * 图片条上就表现为"新图覆盖旧图"。
 * 这里把"数组 / JSON 字符串 / {data: [...]}"三种形态统一归一成数组。
 */
function normalizeStoredImageSearchHistory(raw) {
	/*
	 * 逐层拆包，最多 3 层：
	 *   有的端会把"我们写进去的 JSON 字符串"再序列化一次（存成 "\"[{…}]\"" 这种），
	 *   只 parse 一次拿到的是字符串、不是数组，旧写法就会当成"没有历史"，
	 *   于是每搜一张图都从空列表重写 —— 用户看到的就是"新图覆盖旧图"。
	 * 这里循环解到数组为止，兼容 数组 / 单层字符串 / 多层字符串 / {data:[…]}。
	 */
	let current = raw;
	for (let depth = 0; depth < 4; depth += 1) {
		if (Array.isArray(current)) return current;
		if (typeof current === 'string') {
			const text = current.trim();
			if (!text) return [];
			try {
				current = JSON.parse(text);
			} catch (error) {
				return [];
			}
			continue;
		}
		// 个别平台（或早期版本）会把数组包在 data 字段里
		if (current && typeof current === 'object' && Array.isArray(current.data)) return current.data;
		return [];
	}
	return Array.isArray(current) ? current : [];
}

export function sanitizeImageSearchHistory(raw, now = Date.now()) {
	const list = normalizeStoredImageSearchHistory(raw);
	const result = [];
	list.forEach((item) => {
		if (!item || typeof item !== 'object') return;
		const filePath = String(item.filePath || '').trim();
		if (!filePath) return;
		const createdAt = Number(item.createdAt);
		// 时间为空或非法的记录按"刚创建"处理，而不是直接丢弃：宁可多显示一张，
		// 也不要因为一次脏写入让用户的历史图整条消失。
		const safeCreatedAt = Number.isFinite(createdAt) && createdAt > 0 ? createdAt : now;
		// 过期淘汰：一条过期记录不应该继续占着图片带的位置
		if (now - safeCreatedAt > IMAGE_SEARCH_HISTORY_TTL) return;
		result.push({
			id: String(item.id || filePath),
			filePath,
			mediaType: item.mediaType === 'video' ? 'video' : 'image',
			keyword: item.keyword === undefined || item.keyword === null ? '' : String(item.keyword),
			entry: item.entry === undefined || item.entry === null ? '' : String(item.entry),
			createdAt: safeCreatedAt
		});
	});
	/*
	 * 2026-11-02 调整（甲方要求：选择图片后不要把已选图片移到第一位，保留原有位置）：
	 * 这里不再按时间重排，一律沿用 storage 里的数组顺序（= 用户添加图片的先后顺序）。
	 * 排序会让"重搜一张老图"把它顶到最前，视觉上就是"每次选图都在挪位置"。
	 * 顺序的维护交给 recordImageSearchHistory：新图追加到末尾，已有图原地更新。
	 */
	return result.slice(0, IMAGE_SEARCH_HISTORY_MAX_ITEMS);
}

/**
 * 读取当前账号的搜图历史。
 *
 * @param {Object} options
 * @param {Number} options.now 当前时间戳（测试注入；默认 Date.now()）
 * @returns {Array} 记录列表（按添加顺序）；未登录 / 无数据 / 读失败一律返回空数组
 */
export function readImageSearchHistory(options = {}) {
	const api = getUni();
	const key = getImageSearchHistoryStorageKey();
	if (!api || typeof api.getStorageSync !== 'function' || !key) return [];
	// 未登录（有 id 没 token 的中间态）同样不展示历史，避免出现"半登录"下的越权展示
	if (!getImageSearchAccountToken()) return [];
	const now = Number.isFinite(Number(options.now)) ? Number(options.now) : Date.now();
	try {
		const raw = api.getStorageSync(key);
		return sanitizeImageSearchHistory(raw, now);
	} catch (error) {
		return [];
	}
}

/**
 * 覆盖写入当前账号的搜图历史（内部使用；外部请走 record / remove / clear）。
 *
 * @param {Array} list 记录列表
 * @returns {Boolean} 是否写入成功（写失败不抛错：历史功能属于增强项，不能影响搜图主流程）
 */
export function writeImageSearchHistory(list) {
	const api = getUni();
	const key = getImageSearchHistoryStorageKey();
	if (!api || typeof api.setStorageSync !== 'function' || !key) return false;
	try {
		const safeList = Array.isArray(list) ? list.slice(0, IMAGE_SEARCH_HISTORY_MAX_ITEMS) : [];
		// 统一存 JSON 字符串：不同端对"对象存储"的序列化行为不一致（有的端会二次序列化、
		// 有的端直接存对象），存字符串可以保证读写形态稳定；读取侧 normalize 会还原。
		api.setStorageSync(key, JSON.stringify(safeList));
		return true;
	} catch (error) {
		// 存储已满 / 平台限制时会抛错：这里只记录日志，搜图本身继续
		if (typeof console !== 'undefined' && console.warn) {
			console.warn('[image-search-history] write failed', error);
		}
		return false;
	}
}

/**
 * 最近一次写历史的内存快照。
 *
 * 为什么需要：storage 在个别端会因为"容量已满 / 隐私模式 / 读写被拦截"写入后读不回来，
 * 一旦读回空列表，record 就会从零开始写，表现为"新图覆盖旧图"。
 *
 * 为什么带 unreliable 开关（而不是无脑兜底）：
 *   只有"刚写完立刻读回是空"才说明该端 storage 不可靠，这时才在本次运行内用内存快照续写；
 *   如果无脑兜底，用户在别处清空历史（或存储被系统清理）后，内存里的旧图会"复活"，
 *   跨账号/跨测试还会串数据。
 */
let lastHistorySnapshot = { key: '', items: [], unreliable: false };

/**
 * 把临时图片路径转成持久路径（App / 小程序可用；H5 无此能力时原样返回）。
 *
 * @param {String} filePath 拍照 / 选图拿到的临时路径
 * @returns {Promise<String>} 持久化后的路径；失败时回退为入参
 */
export function persistImageSearchFile(filePath) {
	const path = String(filePath || '').trim();
	return new Promise((resolve) => {
		const api = getUni();
		if (!path) {
			resolve('');
			return;
		}
		// 已经是持久路径（历史图再次搜图时会传进来）就不再重复保存，
		// 否则每搜一次都会多一份文件副本，把用户手机空间慢慢吃满。
		if (/[\\/]uniapp_save[\\/]/.test(path) || /[\\/]save[\\/]/.test(path) || path.startsWith('_doc/')) {
			resolve(path);
			return;
		}
		if (!api || typeof api.saveFile !== 'function') {
			resolve(path);
			return;
		}
		try {
			api.saveFile({
				tempFilePath: path,
				success: (res) => {
					const saved = res && res.savedFilePath ? String(res.savedFilePath) : '';
					resolve(saved || path);
				},
				// 保存失败（空间不足 / 平台不支持）属于可降级场景：用临时路径继续，
				// 只是重启后该图可能失效，点开时由页面提示"图片已失效"并移除。
				fail: () => resolve(path)
			});
		} catch (error) {
			resolve(path);
		}
	});
}

/**
 * 记录一次搜图（拍照 / 相册 / 历史图重搜都会走这里）。
 *
 * 处理顺序：校验账号 → 持久化图片 → 去重（同一张图只留一条）→ 已有则**原地更新**
 * （保持它原来的位置）/ 没有则**追加到末尾** → 截断上限 → 落盘。
 *
 * 2026-11-02 调整（甲方要求「选择图片后不要把已选图片移到第一位，保留原有位置」）：
 * 旧实现每次都 unshift 到最前，用户每选一次图整条带子都在重排；现在位置只与"添加顺序"有关，
 * 重新使用一张老图不会改变它在图片条上的位置。
 *
 * @param {Object} entry
 * @param {String} entry.filePath 本次用于搜图的图片路径
 * @param {String} [entry.mediaType] 'image' | 'video'（视频搜图传的是封面帧，仍按 image 走）
 * @param {String} [entry.keyword] 本次搜图带的关键词（便于以后回溯"当时搜的是什么"）
 * @param {String} [entry.entry] 入口名（home-camera / page-album …，仅用于调试排查）
 * @returns {Promise<Object>} { ok, record, items }
 */
export async function recordImageSearchHistory(entry = {}) {
	const accountId = getImageSearchAccountId();
	if (!accountId || !getImageSearchAccountToken()) {
		// 未登录没有"账号历史"的概念，直接跳过（不写、也不报错）
		return { ok: false, reason: 'no-account', items: [] };
	}
	const tempPath = String(entry.filePath || '').trim();
	if (!tempPath) {
		return { ok: false, reason: 'no-file', items: [] };
	}
	const filePath = await persistImageSearchFile(tempPath);
	const createdAt = Date.now();
	const record = {
		// id 只用时间戳 + 随机串：不需要后端下发 id，也不会跟其它账号的 id 冲突
		id: createdAt + '-' + Math.random().toString(36).slice(2, 8),
		filePath,
		mediaType: entry.mediaType === 'video' ? 'video' : 'image',
		keyword: entry.keyword === undefined || entry.keyword === null ? '' : String(entry.keyword),
		entry: entry.entry === undefined || entry.entry === null ? '' : String(entry.entry),
		createdAt
	};
	// 去重口径用 filePath：同一张图连续搜（比如点了历史图再点一次）只保留最新一条，
	// 否则图片带里会出现两个一模一样的缩略图。
	const storedList = readImageSearchHistory();
	const storageKey = getImageSearchHistoryStorageKey();
	// 兜底：只有在"上次写完立刻读回是空"（该端 storage 不可靠）且同一账号时，
	// 才用内存快照继续累加，避免"新图把旧图覆盖了"；正常端一律以 storage 为准。
	const useSnapshotFallback = lastHistorySnapshot.unreliable && lastHistorySnapshot.key === storageKey;
	const baseList = (storedList.length || !useSnapshotFallback)
		? storedList
		: lastHistorySnapshot.items.slice();
	// 已有同一张图 → 原地替换（沿用原来的位置与 createdAt，避免"重搜老图就跳到最前"）；
	// 没有 → 追加到末尾（新图不抢占已有图片的位置）。
	const existingIndex = baseList.findIndex((item) => String(item.filePath || '') === filePath);
	const duplicatedPath = existingIndex >= 0;
	let orderedList;
	if (existingIndex >= 0) {
		const existing = baseList[existingIndex];
		record.createdAt = existing && Number(existing.createdAt) > 0 ? Number(existing.createdAt) : createdAt;
		record.id = (existing && existing.id) || record.id;
		orderedList = baseList.slice();
		orderedList.splice(existingIndex, 1, record);
	} else {
		orderedList = baseList.concat([record]);
	}
	const items = orderedList.slice(0, IMAGE_SEARCH_HISTORY_MAX_ITEMS);
	writeImageSearchHistory(items);
	// 读回校验：写得进去但读不回来 → 标记该端 storage 不可靠，本次运行内改用内存快照兜底
	const readBack = readImageSearchHistory();
	lastHistorySnapshot = readBack.length
		? { key: storageKey, items: readBack, unreliable: false }
		: { key: storageKey, items: items.slice(), unreliable: true };
	// 排查用：如果发现"每次只有 1 条"，看这行日志里的 duplicates 是否为 true
	//（true = 两张图的 filePath 完全相同，说明压缩/保存环节复用了同一个文件名）
	if (typeof console !== 'undefined' && typeof console.info === 'function') {
		console.info('[image-search-history] record', {
			filePath,
			storedCount: storedList.length,
			totalCount: items.length,
			duplicatedPath
		});
	}
	return { ok: true, record, items };
}

/**
 * 删除一条搜图历史。
 *
 * @param {String} id 记录 id
 * @returns {Array} 删除后的列表（调用方直接拿去渲染图片带）
 */
export function removeImageSearchHistory(id) {
	const targetId = String(id || '');
	if (!targetId) return readImageSearchHistory();
	const items = readImageSearchHistory().filter((item) => item.id !== targetId);
	writeImageSearchHistory(items);
	return items;
}

/** 清空当前账号的搜图历史（暂无入口调用，预留给"清空历史"按钮） */
export function clearImageSearchHistory() {
	writeImageSearchHistory([]);
	return [];
}

/**
 * 相机页拍完照后写"待处理图片"，由结果页消费。
 *
 * @param {Object} payload { filePath, entry }
 * @returns {Boolean} 是否写入成功
 */
export function setPendingImageSearchCapture(payload = {}) {
	const api = getUni();
	if (!api || typeof api.setStorageSync !== 'function') return false;
	const filePath = String(payload.filePath || '').trim();
	if (!filePath) return false;
	try {
		api.setStorageSync(IMAGE_SEARCH_PENDING_CAPTURE_KEY, {
			filePath,
			entry: payload.entry === undefined || payload.entry === null ? '' : String(payload.entry),
			createdAt: Date.now()
		});
		return true;
	} catch (error) {
		return false;
	}
}

/**
 * 读取并清除"待处理图片"（consume 语义：读一次就删，避免返回页面时重复触发搜图）。
 *
 * @param {Object} options
 * @param {Number} options.maxAge 超过该毫秒数的待处理图片视为过期（默认 2 分钟，
 *        防止上次异常退出留下的图片在下次进页面时莫名触发一次搜图）
 * @returns {Object|null} { filePath, entry, createdAt } 或 null
 */
export function consumePendingImageSearchCapture(options = {}) {
	const api = getUni();
	if (!api || typeof api.getStorageSync !== 'function') return null;
	const maxAge = Number.isFinite(Number(options.maxAge)) ? Number(options.maxAge) : 2 * 60 * 1000;
	let payload = null;
	try {
		payload = api.getStorageSync(IMAGE_SEARCH_PENDING_CAPTURE_KEY);
	} catch (error) {
		payload = null;
	}
	// 无论内容是否有效都先清掉：过期数据留在 storage 里只会让下次判断更复杂
	try {
		if (typeof api.removeStorageSync === 'function') {
			api.removeStorageSync(IMAGE_SEARCH_PENDING_CAPTURE_KEY);
		}
	} catch (error) { }
	if (!payload || typeof payload !== 'object') return null;
	const filePath = String(payload.filePath || '').trim();
	if (!filePath) return null;
	const createdAt = Number(payload.createdAt);
	if (Number.isFinite(createdAt) && createdAt > 0 && Date.now() - createdAt > maxAge) return null;
	return {
		filePath,
		entry: payload.entry === undefined || payload.entry === null ? '' : String(payload.entry),
		createdAt: Number.isFinite(createdAt) ? createdAt : Date.now()
	};
}
