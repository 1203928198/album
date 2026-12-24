/**
 * 需求 3.1（多图搜图）：「一次选多张 + 串行上传 + 每张独立候选」的共用实现。
 *
 * 三个入口（subpages/search/searchCenter.vue、subpages/search/searchPage.vue、
 * subpages/productList/productList.vue）以及 mixins/imageSearchMulti.js 都调用这一份，
 * 避免「多图选择 / 串行上传 / 失败隔离 / 候选聚合」在多处重复实现。
 *
 * 关键约定：
 * 1) 「一次选中」= 一个 pick（createImageSearchPick）。每张图一个 pick，
 *    pick.filePath 是本地图，pick.uploadFilePath 是压缩后实际上传的图；
 * 2) 每个 pick 在候选列表里至少占一项（候选 tab）。后端返回裁剪候选（candidates）时
 *    按裁剪候选展开，并把 __pickId/__sourceFilePath 等元信息挂到每一项上，
 *    这样「翻页 / 重试」永远只用这一项自己的图，不会串图；
 * 3) 上传串行执行：mono-sequential，单张失败只生成一个 __failed 候选，
 *    不整批失败；调用方可以按 __pickId 精确重试；
 * 4) 选 1 张时流程与改造前完全一致（1 个 pick、进度文案仍是「识别中...」）。
 */
import {
	getImageSearchError,
	getImageSearchResponseError,
	normalizeImageSearchMedia,
	normalizeImageSearchResponse
} from '@/utils/imageSearch.js';
import { compressImageForSearch } from '@/utils/imageCompress.js';
// #ifdef APP-PLUS
// App 端「从微信聊天选择」借道自家小程序（App 端没有 chooseMessageFile，
// 详见 utils/wxImportSession.js 顶部方案说明）。仅 APP 编译：
// H5 / 小程序产物里不会引入该模块，也就不会把 plus.* 相关代码打进去。
import { importImageSearchFilesFromWechat } from '@/utils/wxImportSession.js';
// #endif

export const IMAGE_SEARCH_MULTI_MAX_COUNT = 9;
export const IMAGE_SEARCH_MEDIA_SOURCE_ALBUM = 'album';
export const IMAGE_SEARCH_MEDIA_SOURCE_CAMERA = 'camera';
export const IMAGE_SEARCH_MEDIA_SOURCE_WECHAT_FILE = 'wechatFile';

let imageSearchPickSequence = 0;

function noop() {}

/** 构建期平台（webpack DefinePlugin 注入）；node 测试环境下为空，交给运行时判断兜底 */
function getBuildPlatform() {
	try {
		if (typeof process !== 'undefined' && process && process.env && process.env.UNI_PLATFORM) {
			return String(process.env.UNI_PLATFORM);
		}
	} catch (error) {
		/* ignore */
	}
	return '';
}

/** H5 端：选图必须用支持多选的 chooseImage（chooseMedia 在 H5 端能力不一致） */
export function isImageSearchH5Runtime() {
	const platform = getBuildPlatform();
	if (platform) return platform === 'h5';
	return false;
}

/** 微信小程序端：「从微信聊天选择」只在这里可用 */
export function isImageSearchWeixinRuntime() {
	const platform = getBuildPlatform();
	if (platform) return platform === 'mp-weixin';
	try {
		return typeof wx !== 'undefined' && typeof wx.chooseMessageFile === 'function';
	} catch (error) {
		return false;
	}
}

/**
 * 打开「图片来源」弹窗（**系统原生** showActionSheet）并返回选中的来源。
 *
 * 甲方要求（2026-09-18 澄清）：安卓与 iOS **统一使用系统原生弹窗**，
 * 不再使用自定义弹窗组件（components/ImageSearchSourceSheet）。
 *
 * 返回值（三种情况必须区分开，否则会出现甲方反馈的「点了没反应」）：
 *   'camera' | 'album' | 'wechatFile' —— 用户选中了某个来源
 *   ''                                —— 用户主动取消，属正常路径，不该提示
 *   null                              —— **原生弹窗根本没打开**（环境不支持 / 调用抛错），
 *                                        调用方必须给出提示，不能静默 return
 *
 * 文案与甲方图四的原生弹窗一致（拍摄 / 从手机相册选择）；「从微信聊天选择」
 * 只在微信小程序端出现（与原生弹窗能力一致）。
 *
 * 2026-09-19 加固：原先环境不支持时也返回 ''、且没有 try/catch，
 * showActionSheet 同步抛错会让 Promise reject，`await` 处直接静默中断——
 * 用户看到的就是「相机图标点了没反应」。现在两条异常路径都归到 null。
 */
export function pickImageSourceFromNativeSheet() {
	return new Promise((resolve) => {
		if (typeof uni === 'undefined' || typeof uni.showActionSheet !== 'function') {
			console.warn('[image-search] showActionSheet 不可用，无法打开来源弹窗');
			resolve(null);
			return;
		}
		const keys = ['camera', 'album', 'wechatFile'];
		const itemList = ['拍摄', '从手机相册选择'];
		if (isImageSearchWeixinRuntime()) {
			itemList.push('从微信聊天选择');
		}
		try {
			uni.showActionSheet({
				itemList,
				success: (res) => {
					const index = Number(res && res.tapIndex);
					resolve(keys[index] || '');
				},
				fail: (err) => {
					const message = String((err && (err.errMsg || err.message)) || '');
					// 用户点「取消」是正常路径；其余失败都算「没打开」
					if (/cancel/i.test(message)) {
						resolve('');
						return;
					}
					console.warn('[image-search] showActionSheet 失败:', message);
					resolve(null);
				}
			});
		} catch (error) {
			console.warn('[image-search] showActionSheet 抛错:', error);
			resolve(null);
		}
	});
}

/**
 * 打开来源弹窗并处理选中结果；打不开时给一次明确提示。
 * 五个搜图入口共用，避免各自漏写 catch 导致「点了没反应」。
 *
 * @returns {'camera'|'album'|'wechatFile'|''|null}
 */
export async function openImageSourceSheetSafely() {
	let key = null;
	try {
		key = await pickImageSourceFromNativeSheet();
	} catch (error) {
		console.warn('[image-search] 来源弹窗异常:', error);
		key = null;
	}
	if (key === null) {
		uni.showToast({ title: '弹窗打开失败，请重试', icon: 'none' });
	}
	return key;
}

/** 相册多选上限（后端与 UI 都按 9 张收敛） */
export function normalizeImageSearchPickLimit(value, fallback = IMAGE_SEARCH_MULTI_MAX_COUNT) {
	const limit = Math.floor(Number(value));
	if (!Number.isFinite(limit) || limit <= 0) return fallback;
	return Math.min(IMAGE_SEARCH_MULTI_MAX_COUNT, limit);
}

/**
 * 选图结果 → 归一化媒体列表。
 * 复用单图 normalizeImageSearchMedia()，保证「视频取封面帧」等语义与单图流程一致；
 * 但它是「取 tempFiles[0]」，所以批量时逐张包一层再调用。
 */
export function normalizeImageSearchMediaBatch(mediaResult) {
	const files = [];
	if (mediaResult && Array.isArray(mediaResult.tempFiles) && mediaResult.tempFiles.length) {
		mediaResult.tempFiles.forEach((file) => {
			if (file) files.push(file);
		});
	} else if (mediaResult && Array.isArray(mediaResult.tempFilePaths)) {
		mediaResult.tempFilePaths.forEach((filePath) => {
			if (filePath) files.push({ tempFilePath: filePath, path: filePath });
		});
	} else if (Array.isArray(mediaResult)) {
		mediaResult.forEach((file) => {
			if (file) files.push(file);
		});
	}
	const medias = [];
	const failures = [];
	files.forEach((file) => {
		const media = normalizeImageSearchMedia({ tempFiles: [file] });
		if (media && media.ok) medias.push(media);
		else if (media) failures.push(media);
	});
	return {
		medias,
		failures,
		total: files.length
	};
}

/** 生成 pick（一次选中的一张图） */
export function createImageSearchPick(media = {}, options = {}) {
	const pickIndex = Math.max(0, Math.floor(Number(options.index) || 0));
	const filePath = media.filePath || media.tempFilePath || media.path || '';
	imageSearchPickSequence += 1;
	return {
		id: options.id || `pick-${Date.now()}-${imageSearchPickSequence}`,
		pickIndex,
		label: options.label || `图${pickIndex + 1}`,
		filePath,
		file: media.file || null,
		mediaType: media.mediaType || 'image',
		sourceMediaType: media.sourceMediaType || media.mediaType || 'image',
		source: options.source || IMAGE_SEARCH_MEDIA_SOURCE_ALBUM,
		uploadFilePath: ''
	};
}

/** 相机等「只有一个路径」的来源 → pick */
export function createImageSearchPickFromPath(filePath, options = {}) {
	const mediaType = options.mediaType || 'image';
	return createImageSearchPick({
		filePath,
		mediaType,
		sourceMediaType: options.sourceMediaType || mediaType,
		file: options.file || null
	}, options);
}

/** 选图结果 → pick 列表 */
export function buildImageSearchPicksFromMediaBatch(mediaResult, options = {}) {
	const normalized = normalizeImageSearchMediaBatch(mediaResult);
	const startIndex = Math.max(0, Math.floor(Number(options.index) || 0));
	const picks = normalized.medias.map((media, offset) => createImageSearchPick(media, {
		...options,
		index: startIndex + offset
	}));
	return {
		picks,
		failures: normalized.failures,
		total: normalized.total
	};
}

/**
 * 相册多选 / 微信聊天多选（共用同一份实现）。
 * - 相册：H5 用 chooseImage（支持多选），小程序/App 用 chooseMedia（支持图片+视频）；
 * - 微信聊天：chooseMessageFile({ count, type: 'image' })；
 * - 返回结构化结果，调用方只负责「追加到 pick 列表 + 跑串行上传」。
 */
export function chooseImageSearchMedia(options = {}) {
	const runtime = options.runtime || (typeof uni !== 'undefined' ? uni : null);
	const source = options.source === IMAGE_SEARCH_MEDIA_SOURCE_WECHAT_FILE
		? IMAGE_SEARCH_MEDIA_SOURCE_WECHAT_FILE
		: IMAGE_SEARCH_MEDIA_SOURCE_ALBUM;
	const count = normalizeImageSearchPickLimit(options.count);
	const startIndex = Math.max(0, Math.floor(Number(options.index) || 0));
	const fallbackMessage = options.fallbackMessage || '选择图片失败';
	return new Promise((resolve) => {
		const settleEmpty = () => resolve({
			ok: false,
			code: 'file_unavailable',
			cancelled: false,
			message: fallbackMessage,
			picks: [],
			failures: []
		});
		if (!runtime) {
			resolve({
				ok: false,
				code: 'runtime_unavailable',
				cancelled: false,
				message: '当前环境不支持选择图片',
				picks: [],
				failures: []
			});
			return;
		}
		/**
		 * 选中结果 → picks。
		 *
		 * @param {Object} chooserResult chooseImage/chooseMedia/chooseMessageFile 风格的结果，
		 *                              或被 App 导入流程包装过的 { tempFiles: [...] }
		 * @param {Number} [skippedCount=0] 本次"选中了但不可用"的数量（目前只有 App 从微信聊天
		 *                              导入视频时会用到：视频没有封面帧，按不可用计）。
		 *                              计入 total 后，调用方既有的
		 *                              「已添加 N 张，其余文件不可用」提示即可自然生效。
		 */
		const onSuccess = (chooserResult, skippedCount = 0) => {
			const built = buildImageSearchPicksFromMediaBatch(chooserResult, {
				source,
				index: startIndex
			});
			if (!built.picks.length) {
				settleEmpty();
				return;
			}
			resolve({
				ok: true,
				code: 'ok',
				cancelled: false,
				message: '',
				picks: built.picks,
				failures: built.failures,
				total: built.total + Math.max(0, Number(skippedCount) || 0)
			});
		};
		const onFail = (error) => {
			const searchError = getImageSearchError(error, fallbackMessage);
			resolve({
				ok: false,
				code: searchError.code,
				cancelled: !!searchError.silent,
				message: searchError.message || fallbackMessage,
				picks: [],
				failures: []
			});
		};

		if (source === IMAGE_SEARCH_MEDIA_SOURCE_WECHAT_FILE) {
			// ① 微信小程序（基准，行为与样式都不动）：原生 chooseMessageFile
			if (typeof runtime.chooseMessageFile === 'function') {
				runtime.chooseMessageFile({
					count,
					// 修复：搜索结果页原先只传 type:'image' → 从微信聊天里选不了视频，
					// 而首页(pages/index/index.vue)与商品列表(subpages/productList)都是 type:'all' +
					// 含 mp4/mov 的 extensionType。三处入口口径统一到这里（甲方反馈"没有视频上传"）。
					type: 'all',
					extensionType: ['jpg', 'jpeg', 'png', 'gif', 'bmp', 'webp', 'mp4', 'mov', 'm4v', 'avi', '3gp', 'wmv', 'flv'],
					success: onSuccess,
					fail: onFail
				});
				return;
			}
			// #ifdef APP-PLUS
			// ② App（需求「APP 补齐从微信聊天选择」）：微信没有向 App 开放读聊天文件的接口，
			//    这里走「借道自家小程序」——建一次性导入会话 → URL Scheme 唤起微信小程序 →
			//    用户选聊天图片并确认 → 取回文件后下载成本地路径，再走与相册选图完全相同的
			//    picks 结构（onSuccess 只认 tempFiles[].path/tempFilePath）。
			//    说明：视频在小程序端可靠「封面帧」搜图，而 App 取回的视频没有封面帧
			//    （normalizeImageSearchMedia 会判 video_frame_unavailable），
			//    所以本路径只接受图片，视频按"其余文件不可用"计入 failures，由调用方统一提示。
			importImageSearchFilesFromWechat({ maxCount: count })
				.then((imported) => {
					if (!imported || !imported.ok) {
						resolve({
							ok: false,
							code: (imported && imported.code) || 'import_failed',
							cancelled: !!(imported && imported.cancelled),
							message: (imported && imported.message) || fallbackMessage,
							picks: [],
							failures: []
						});
						return;
					}
					const imageFiles = (imported.files || []).filter((file) => file && file.mediaType !== 'video');
					const skipped = (imported.files || []).length - imageFiles.length + (imported.failures || 0);
					if (!imageFiles.length) {
						resolve({
							ok: false,
							code: 'file_unavailable',
							cancelled: false,
							message: '暂只支持从微信聊天导入图片',
							picks: [],
							failures: []
						});
						return;
					}
					onSuccess({
						tempFiles: imageFiles.map((file) => ({
							path: file.tempFilePath,
							tempFilePath: file.tempFilePath,
							name: file.name,
							size: file.size,
							// fileType 供 normalizeImageSearchMedia 判断媒体类型；此处已确保是图片
							fileType: 'image'
						}))
					}, skipped);
				})
				.catch((error) => onFail(error));
			return;
			// #endif
			// #ifndef APP-PLUS
			resolve({
				ok: false,
				code: 'unsupported_platform',
				cancelled: false,
				message: '请在小程序端从微信聊天选择',
				picks: [],
				failures: []
			});
			return;
			// #endif
		}

		/**
		 * 选图器：三端能力不同，但「选完之后」的流程完全相同（见本函数注释）。
		 *
		 * 平台能力差异（**保留分支，不硬改成不一致的实现**）：
		 * - 微信小程序：`chooseMedia({ mediaType: ['image','video'] })` —— 图片+视频一起选，
		 *   视频用 `thumbTempFilePath`（封面帧）去搜图；
		 * - 苹果端 / Android（APP-PLUS）与 H5：uni-app 没有 App 端的 `chooseMedia`
		 *   （该 API 只在微信系等小程序端提供），只能降级到 `uni.chooseImage`：
		 *   ① 仍然支持多选（count 最多 9 张），多图串行上传 / 候选聚合 / 单张重试与小程序一致；
		 *   ② 少的是「一次选里混视频」——App 端只能用系统相册的图片选择器，
		 *      选不到视频，也就没有「视频封面帧」这条路径（不是样式/参数差异，是能力缺失）；
		 *   ③ `sizeType: ['compressed']` 让系统先压缩：App 端 `uni.compressImage` 不支持
		 *      `compressedWidth`（那是微信基础库 2.26.0+ 的参数，见 utils/imageCompress.js），
		 *      这里用系统压缩顶替小程序链路的「缩到 1080 宽」，上传体积量级相当。
		 */
		const useChooseImage = isImageSearchH5Runtime() || typeof runtime.chooseMedia !== 'function';
		if (useChooseImage) {
			if (typeof runtime.chooseImage !== 'function') {
				resolve({
					ok: false,
					code: 'unsupported_platform',
					cancelled: false,
					message: '当前环境不支持选择图片',
					picks: [],
					failures: []
				});
				return;
			}
			runtime.chooseImage({
				count,
				sizeType: ['compressed'],
				sourceType: ['album'],
				success: onSuccess,
				fail: onFail
			});
			return;
		}

		runtime.chooseMedia({
			count,
			mediaType: ['image', 'video'],
			sourceType: ['album'],
			success: onSuccess,
			fail: onFail
		});
	});
}

export function getImageSearchCandidatePickId(candidate) {
	if (!candidate || typeof candidate !== 'object') return '';
	const pickId = candidate.__pickId;
	return pickId === undefined || pickId === null ? '' : String(pickId);
}

/** 某一个 pick 在候选列表中的位置（-1 表示已被删除） */
export function findImageSearchPickCandidateIndex(candidates, pickId) {
	if (!pickId) return -1;
	return (Array.isArray(candidates) ? candidates : [])
		.findIndex((candidate) => getImageSearchCandidatePickId(candidate) === String(pickId));
}

/** 某张图搜索结果 → 候选列表项（后端裁剪候优先展开，否则整图一个候选） */
export function buildImageSearchCandidatesForPick(pick, response, uploadFilePath) {
	const sourceFilePath = uploadFilePath || (pick && (pick.uploadFilePath || pick.filePath)) || '';
	const pickId = pick && pick.id ? String(pick.id) : '';
	const pickIndex = Math.max(0, Math.floor(Number(pick && pick.pickIndex) || 0));
	const label = (pick && pick.label) || `图${pickIndex + 1}`;
	const sourceCandidates = response && Array.isArray(response.candidates)
		? response.candidates.filter(Boolean)
		: [];
	const meta = {
		__pickId: pickId,
		__pickIndex: pickIndex,
		__pickLabel: label,
		__sourceFilePath: sourceFilePath,
		__sourceMediaType: (pick && pick.sourceMediaType) || 'image',
		__source: (pick && pick.source) || ''
	};
	if (sourceCandidates.length) {
		return sourceCandidates.map((candidate, subIndex) => ({
			...candidate,
			...meta,
			__subIndex: subIndex
		}));
	}
	const items = response && Array.isArray(response.items) ? response.items : [];
	return [{
		id: `pick-${pickId || pickIndex}`,
		label,
		imageUrl: sourceFilePath,
		hasOwnItems: true,
		// 整图候选仍可继续翻页，用同一张图 + page 参数取更多结果
		disableLoadMore: false,
		total: Math.max(0, Number(response && response.total) || 0),
		items,
		...meta,
		__synthetic: true
	}];
}

/**
 * 写缓存用的候选「元信息」：只保留「是哪一张图 / 是哪一条候选」以及失败状态。
 *
 * 为什么必须去掉 items：多图一次最多 9 张，若每张都带上「每页 50 条商品」的结果，
 * 单 key 很容易撞上小程序 storage 1MB 上限；结果页选中某条候选时，会用它自己携带的
 * 本地图（__sourceFilePath）重新搜索（fetchImageSearchCandidate），因此不需要预存结果。
 * 失败候选保留 __failed/__error，用户点它即可单独重试。
 */
export function buildImageSearchCacheCandidates(candidates) {
	return (Array.isArray(candidates) ? candidates : [])
		.filter(Boolean)
		.map((candidate) => {
			if (candidate.__failed) {
				return {
					...candidate,
					hasOwnItems: true,
					items: [],
					total: 0,
					disableLoadMore: true,
					__retrying: false
				};
			}
			return {
				...candidate,
				hasOwnItems: false,
				items: [],
				total: 0,
				disableLoadMore: false
			};
		});
}

/** 单张失败的占位候选：用户点这一项即可单独重试该张 */
export function createFailedImageSearchCandidate(pick, error) {
	const pickId = pick && pick.id ? String(pick.id) : '';
	const pickIndex = Math.max(0, Math.floor(Number(pick && pick.pickIndex) || 0));
	const filePath = (pick && (pick.uploadFilePath || pick.filePath)) || '';
	const message = String((error && (error.message || error.errMsg)) || '').trim() || '图片搜索失败，请重试';
	return {
		id: `pick-${pickId || pickIndex}-failed`,
		label: (pick && pick.label) || `图${pickIndex + 1}`,
		imageUrl: filePath,
		hasOwnItems: true,
		disableLoadMore: true,
		total: 0,
		items: [],
		__failed: true,
		__error: message,
		__retrying: false,
		__pickId: pickId,
		__pickIndex: pickIndex,
		__pickLabel: (pick && pick.label) || `图${pickIndex + 1}`,
		__sourceFilePath: filePath,
		__sourceMediaType: (pick && pick.sourceMediaType) || 'image',
		__source: (pick && pick.source) || ''
	};
}

/** 追加候选（保留顺序） */
export function appendImageSearchCandidates(candidates, incoming) {
	const base = Array.isArray(candidates) ? candidates.filter(Boolean) : [];
	const extra = Array.isArray(incoming) ? incoming.filter(Boolean) : [];
	if (!extra.length) return base.slice();
	return base.concat(extra);
}

/** 用一个 pick 的新结果替换它原来的候选（保持原位置，重试不跳位） */
export function replaceImageSearchPickCandidates(candidates, pickId, incoming) {
	const list = Array.isArray(candidates) ? candidates.filter(Boolean) : [];
	const extra = Array.isArray(incoming) ? incoming.filter(Boolean) : [];
	const key = pickId === undefined || pickId === null ? '' : String(pickId);
	const index = key ? findImageSearchPickCandidateIndex(list, key) : -1;
	if (index < 0) return appendImageSearchCandidates(list, extra);
	const head = list.slice(0, index);
	const tail = list.slice(index).filter((candidate) => getImageSearchCandidatePickId(candidate) !== key);
	return head.concat(extra, tail);
}

/** 删除某个候选 tab（按位置） */
export function removeImageSearchCandidateAt(candidates, index) {
	const list = Array.isArray(candidates) ? candidates.filter(Boolean) : [];
	const safeIndex = Math.floor(Number(index));
	if (!Number.isFinite(safeIndex) || safeIndex < 0 || safeIndex >= list.length) {
		return { list: list.slice(), removed: null };
	}
	const next = list.slice();
	const removed = next.splice(safeIndex, 1)[0];
	return { list: next, removed };
}

/** 候选自己携带的图片路径优先（重试/翻页都必须用它自己的图） */
export function getImageSearchCandidateSourceFilePath(candidate, fallback) {
	const own = candidate && candidate.__sourceFilePath ? String(candidate.__sourceFilePath) : '';
	if (own) return own;
	return fallback ? String(fallback) : '';
}

/** 进度文案：多张显示「上传中 2/5」，单张沿用原来的「识别中...」（保持单图体验） */
export function getImageSearchBatchProgressTitle(current, total, singleTitle = '识别中...') {
	const limit = Math.max(1, Math.floor(Number(total) || 1));
	const index = Math.min(limit, Math.max(1, Math.floor(Number(current) || 1)));
	if (limit <= 1) return singleTitle;
	return `上传中 ${index}/${limit}`;
}

/**
 * 串行上传 + 搜索。
 *
 * options:
 *   picks               pick 列表（串行按顺序处理）
 *   uploadPick(pick, uploadFilePath, callbacks)  页面实现的一次上传；
 *                      callbacks.success(responseLike) / callbacks.fail(error)
 *                      其中 responseLike 由页面用 normalizeImageSearchResponse() 归一化后传入；
 *                      也允许直接传原始响应（内部会再归一化一次，幂等）
 *   progress({index,total,pick})      开始处理某一张
 *   onPickSuccess(pick, {result, uploadFilePath})
 *   onPickFailure(pick, {code,message,silent,error,result})
 *   onPickSkip(pick, {...})           用户取消（静默）时
 *   isCancelled()                     返回 true 立刻停止后续
 *   compress                          默认 true（视频不压缩）
 *
 * 返回 metrics：{ total, completed, succeeded, failed, skipped, results, failures }
 * 任何单张失败都不会中断整批。
 */
export function runImageSearchSerialBatch(options = {}) {
	const picks = (Array.isArray(options.picks) ? options.picks : []).filter((pick) => pick && pick.filePath);
	const total = picks.length;
	const uploadPick = typeof options.uploadPick === 'function' ? options.uploadPick : null;
	const progress = typeof options.progress === 'function' ? options.progress : noop;
	const onPickSuccess = typeof options.onPickSuccess === 'function' ? options.onPickSuccess : noop;
	const onPickFailure = typeof options.onPickFailure === 'function' ? options.onPickFailure : noop;
	const onPickSkip = typeof options.onPickSkip === 'function' ? options.onPickSkip : noop;
	const isCancelled = typeof options.isCancelled === 'function' ? options.isCancelled : () => false;
	const compress = options.compress !== false;
	const fallbackMessage = options.fallbackMessage || '图片搜索失败，请重试';
	const metrics = {
		total,
		completed: 0,
		succeeded: 0,
		failed: 0,
		skipped: 0,
		results: [],
		failures: []
	};
	return new Promise((resolve) => {
		if (!total || !uploadPick) {
			resolve(metrics);
			return;
		}
		let cursor = 0;
		const advance = () => {
			// 让出一帧，保证「上传中 2/5」这类进度提示能被渲染出来
			setTimeout(step, 0);
		};
		const failPick = (pick, payload) => {
			metrics.failed += 1;
			metrics.failures.push({ pick, error: payload });
			onPickFailure(pick, payload);
		};
		const handleResult = (pick, uploadFilePath, result) => {
			const settledPick = { ...pick, uploadFilePath };
			if (result && result.ok) {
				metrics.succeeded += 1;
				metrics.results.push(settledPick);
				onPickSuccess(settledPick, { result, uploadFilePath });
				return;
			}
			const responseError = getImageSearchResponseError(result, fallbackMessage);
			failPick(settledPick, { ...responseError, result, uploadFilePath });
		};
		const handleError = (pick, uploadFilePath, error) => {
			const searchError = getImageSearchError(error, fallbackMessage);
			const settledPick = { ...pick, uploadFilePath };
			if (searchError.silent) {
				metrics.skipped += 1;
				onPickSkip(settledPick, { ...searchError, error, uploadFilePath });
				return;
			}
			failPick(settledPick, { ...searchError, error, uploadFilePath });
		};
		const step = async () => {
			if (isCancelled() || cursor >= total) {
				resolve(metrics);
				return;
			}
			const pick = picks[cursor];
			cursor += 1;
			progress({ index: cursor - 1, total, pick, completed: metrics.completed });

			let uploadFilePath = pick.filePath;
			if (compress && pick.mediaType !== 'video') {
				try {
					uploadFilePath = await compressImageForSearch(pick.filePath);
				} catch (error) {
					metrics.completed += 1;
					failPick({ ...pick, uploadFilePath: pick.filePath }, {
						code: 'prepare_failed',
						message: fallbackMessage,
						silent: false,
						error
					});
					advance();
					return;
				}
				if (isCancelled()) {
					resolve(metrics);
					return;
				}
			}

			let settled = false;
			const finish = (handler, payload) => {
				if (settled) return;
				settled = true;
				metrics.completed += 1;
				handler(pick, uploadFilePath, payload);
				advance();
			};
			let task = null;
			try {
				task = uploadPick(pick, uploadFilePath, {
					success: (response) => {
						const result = response && typeof response.ok === 'boolean'
							? response
							: normalizeImageSearchResponse(response);
						finish(handleResult, result);
					},
					fail: (error) => {
						finish(handleError, error);
					}
				});
			} catch (error) {
				finish(handleError, error);
				return;
			}
			if (task && typeof task.then === 'function') {
				// 允许页面实现返回 Promise（例如先做服务端尺寸校验）
				task.then((response) => {
					if (settled || response === undefined) return;
					finish(handleResult, response);
				}).catch((error) => {
					finish(handleError, error);
				});
			}
		};
		step();
	});
}
