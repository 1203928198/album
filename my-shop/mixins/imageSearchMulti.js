/**
 * 需求 3.1（多图搜图）：三个入口共用的「多图选择 / 串行上传 / 候选聚合 / 单张删除与重试」mixin。
 *
 * 使用方（subpages/search/searchCenter.vue、subpages/search/searchPage.vue、
 * subpages/productList/productList.vue）只需实现下面这几个页面级契约，
 * 其余多图逻辑全部共用，避免每个页面各写一套：
 *
 *   必须实现：
 *     imageSearchEntryName()                          埋点/缓存用的入口名
 *     imageSearchUploadPick(pick, filePath, callbacks) 上传一张：callbacks.success(result) / callbacks.fail(error)
 *                                                      （result 用 normalizeImageSearchResponse() 归一化后传入）
 *     imageSearchBeforeBatchStart(picks, options)      清空/切换到图搜态
 *     imageSearchAfterBatchSettled(metrics, options)   写缓存 / 跳转 / 结果提示
 *     imageSearchOnCandidatesEmptied()                 候选被删完 → 回到空态
 *     selectImageSearchCandidate(index, fetchIfMissing)（可选；存在时自动选中新加入的候选）
 *
 *   可选覆盖：
 *     imageSearchRecognizingText()、imageSearchUploadFallbackText()、
 *     imageSearchAutoSelectPick()、imageSearchOnPickApplied()、imageSearchOnCandidateRemoved()
 */

import {
	IMAGE_SEARCH_MULTI_MAX_COUNT,
	IMAGE_SEARCH_MEDIA_SOURCE_CAMERA,
	IMAGE_SEARCH_MEDIA_SOURCE_WECHAT_FILE,
	appendImageSearchCandidates,
	buildImageSearchCandidatesForPick,
	chooseImageSearchMedia,
	createFailedImageSearchCandidate,
	createImageSearchPickFromPath,
	findImageSearchPickCandidateIndex,
	getImageSearchBatchProgressTitle,
	getImageSearchCandidateSourceFilePath,
	removeImageSearchCandidateAt,
	replaceImageSearchPickCandidates,
	runImageSearchSerialBatch
} from '@/utils/imageSearchMulti.js';
import {
	closeImageSearchLoading,
	createImageSearchTrace,
	markImageSearchStage,
	reportImageSearchTrace,
	setImageSearchLoadingTitle,
	startImageSearchLoading
} from '@/utils/imageSearch.js';

export default {
	data() {
		return {
			imageSearchCandidates: [],
			activeImageSearchCandidateIndex: -1,
			imageSearchCandidateFallbackItems: [],
			imageSearchPicks: [],
			// 新一轮搜图从「用户选完图」到「接口返回」之间的待返回标记。
			// imageSearchAcceptPicks 会同步重置上一轮候选/列表，此时 imageSearchRunBatch
			// 还没来得及把 imageSearchBatchRunning 置 true；页面若只看 batchRunning，
			// 会在这段空窗期误判为「搜图已结束且没有结果」，从而闪出「未找到相似商品」。
			imageSearchPending: false,
			imageSearchBatchRunning: false,
			imageSearchBatchTotal: 0,
			imageSearchBatchCompleted: 0,
			imageSearchBatchFailed: 0,
			imageSearchBatchNotice: '',
			// 第一张成功结果的 items（结果页/缓存首屏兜底），由页面在 imageSearchOnPickApplied 里写入
			imageSearchPrimaryPickResult: null
		};
	},
	computed: {
		imageSearchMultiMaxCount() {
			return IMAGE_SEARCH_MULTI_MAX_COUNT;
		},
		imageSearchPickCount() {
			return Array.isArray(this.imageSearchPicks) ? this.imageSearchPicks.length : 0;
		},
		imageSearchHasFailedCandidate() {
			return (Array.isArray(this.imageSearchCandidates) ? this.imageSearchCandidates : [])
				.some((candidate) => candidate && candidate.__failed);
		},
		imageSearchRetryableCandidateIndex() {
			return (Array.isArray(this.imageSearchCandidates) ? this.imageSearchCandidates : [])
				.findIndex((candidate) => candidate && candidate.__failed);
		}
	},
	methods: {
		/* ======================= 页面级契约（默认实现，页面按需覆盖） ======================= */
		imageSearchEntryName() {
			return 'image-search';
		},
		imageSearchRecognizingText() {
			return '识别中...';
		},
		imageSearchUploadFallbackText() {
			return '图片搜索失败，请重试';
		},
		imageSearchAutoSelectPick() {
			return true;
		},
		imageSearchUploadPick(pick, uploadFilePath, callbacks) {
			if (callbacks && typeof callbacks.fail === 'function') {
				callbacks.fail({ errMsg: 'uploadFile:fail unavailable' });
			}
			return null;
		},
		/**
		 * 追加 pick 之前调用：页面可在这里决定「本轮是替换还是累加」。
		 * - 搜图中心：每轮选择都是一次新搜索（直接清空）；
		 * - 结果页：从缓存恢复的上一轮结果被新选择替换，之后的选择累加（多张/多次拍照）。
		 */
		imageSearchPreparePickSlots() {},
		imageSearchBeforeBatchStart() {},
		imageSearchAfterBatchSettled() {},
		imageSearchOnCandidatesEmptied() {},
		imageSearchOnPickApplied() {},
		imageSearchOnCandidateRemoved() {},
		/**
		 * 候选装饰钩子：页面可以在“候选写入并自动选中”之前调整候选列表。
		 *
		 * 搜索页（subpages/search/searchPage.vue）用它给单图拆片场景插入一个
		 * 「整件商品」候选，让“整件商品”也走既有的候选选中/翻页链路；
		 * 默认原样返回，搜索中心、商品列表等其它入口的行为完全不变。
		 *
		 * @param {Object} pick 本次上传的 pick
		 * @param {Array} candidates 由 buildImageSearchCandidatesForPick 生成的候选
		 * @param {Object} payload { result, uploadFilePath }
		 * @returns {Array} 实际写入 imageSearchCandidates 的候选列表
		 */
		imageSearchDecorateCandidates(pick, candidates) {
			return candidates;
		},

		/* ================================ 共用实现 ================================ */
		showImageSearchToast(title) {
			const text = String(title || '').trim();
			if (!text || typeof uni === 'undefined' || typeof uni.showToast !== 'function') return;
			uni.showToast({ title: text, icon: 'none' });
		},
		imageSearchRemainingSlots() {
			return Math.max(0, IMAGE_SEARCH_MULTI_MAX_COUNT - this.imageSearchPickCount);
		},
		/** 多张选择（相册 / 微信聊天）→ pick 列表；去掉超限部分并提示 */
		imageSearchAcceptPicks(incoming) {
			const list = (Array.isArray(incoming) ? incoming : []).filter((pick) => pick && pick.filePath);
			if (!list.length) return [];
			this.imageSearchPreparePickSlots();
			const remaining = this.imageSearchRemainingSlots();
			if (remaining <= 0) {
				this.showImageSearchToast(`最多只能选择${IMAGE_SEARCH_MULTI_MAX_COUNT}张图片`);
				return [];
			}
			const accepted = list.slice(0, remaining);
			if (accepted.length < list.length) {
				this.showImageSearchToast(`最多只能选择${IMAGE_SEARCH_MULTI_MAX_COUNT}张，已保留前${accepted.length}张`);
			}
			const startIndex = this.imageSearchPickCount;
			const normalized = accepted.map((pick, offset) => ({
				...pick,
				pickIndex: startIndex + offset,
				label: pick.label || `图${startIndex + offset + 1}`
			}));
			this.imageSearchPicks = (Array.isArray(this.imageSearchPicks) ? this.imageSearchPicks : []).concat(normalized);
			return normalized;
		},
		/** 相册 / 微信聊天：一次选多张 */
		async imageSearchPickFromSource(source) {
			const remaining = this.imageSearchRemainingSlots();
			if (remaining <= 0) {
				this.showImageSearchToast(`最多只能选择${IMAGE_SEARCH_MULTI_MAX_COUNT}张图片`);
				return [];
			}
			const result = await chooseImageSearchMedia({
				source,
				count: remaining,
				index: this.imageSearchPickCount,
				fallbackMessage: this.imageSearchSelectFallbackText(source)
			});
			if (!result.ok) {
				if (!result.cancelled && result.message) this.showImageSearchToast(result.message);
				return [];
			}
			if (result.total > result.picks.length) {
				this.showImageSearchToast(`已添加${result.picks.length}张，其余文件不可用`);
			}
			return result.picks;
		},
		imageSearchSelectFallbackText(source) {
			return source === IMAGE_SEARCH_MEDIA_SOURCE_WECHAT_FILE ? '选择文件失败' : '选择图片失败';
		},
		/** 相册 / 微信聊天入口（三个页面共用） */
		async handleImageSearchMultiSource(source) {
			const picks = await this.imageSearchPickFromSource(source);
			if (!picks.length) return null;
			return this.imageSearchSubmitPicks(picks, { source });
		},
		/** 拍照等单张来源：追加进候选列表（多张 = 多次拍照逐张加入） */
		imageSearchSubmitSingleFile(filePath, options = {}) {
			if (!filePath) return null;
			const pick = createImageSearchPickFromPath(filePath, {
				source: options.source || IMAGE_SEARCH_MEDIA_SOURCE_CAMERA,
				index: this.imageSearchPickCount,
				mediaType: options.mediaType || 'image',
				sourceMediaType: options.sourceMediaType || options.mediaType || 'image',
				file: options.file || null
			});
			return this.imageSearchSubmitPicks([pick], options);
		},
		/** 追加 pick 并串行上传 */
		async imageSearchSubmitPicks(picks, options = {}) {
			// 在 acceptPicks 之前就标记 pending：acceptPicks 内部会重置候选并清空结果，
			// 必须让页面在同一次渲染前看到「本轮搜图还没结束」，否则会先渲染空态。
			this.imageSearchPending = true;
			try {
				const accepted = this.imageSearchAcceptPicks(picks);
				if (!accepted.length) {
					// 没有可上传的图片（例如已达上限）时本轮根本没有开始，立即撤销标记。
					this.imageSearchPending = false;
					return null;
				}
				// 必须 await：否则 finally 会在批次 Promise 返回的瞬间执行，
				// 导致整批上传/搜索还没结束就把 pending 清掉，空态仍会闪现。
				return await this.imageSearchRunBatch(accepted, options);
			} finally {
				this.imageSearchPending = false;
			}
		},
		/** 串行上传一批 pick（带「上传中 2/5」进度；单张失败不影响其它张） */
		async imageSearchRunBatch(picks, options = {}) {
			const list = Array.isArray(picks) ? picks.filter((pick) => pick && pick.filePath) : [];
			if (!list.length) return null;
			if (this.imageSearchBatchRunning) {
				this.showImageSearchToast('正在识别中，请稍候');
				return null;
			}
			if (!this.imageSearchTrace) this.imageSearchTrace = createImageSearchTrace(this.imageSearchEntryName());
			this.imageSearchBatchRunning = true;
			this.imageSearchBatchTotal = list.length;
			this.imageSearchBatchCompleted = 0;
			this.imageSearchBatchFailed = 0;
			this.imageSearchBatchNotice = '';
			const loadingSequence = startImageSearchLoading({
				title: getImageSearchBatchProgressTitle(1, list.length, this.imageSearchRecognizingText()),
				mask: true
			});
			// 需求9（遮罩必须闭合）：本批只收口一次；且必须在页面钩子（提示/跳转）之前收口，
			// 否则页面里 uni.showToast 出来的「未找到相似商品」会和还在显示的「识别中...」
			// 遮罩同屏（甲方截图的 bug）。
			let loadingSettled = false;
			const settleLoading = () => {
				if (loadingSettled) return;
				loadingSettled = true;
				closeImageSearchLoading({ sequence: loadingSequence });
			};
			let metrics = null;
			try {
				// 每批独立：首屏兜底结果按本批重新记录，避免上一批的 items 被带到本批缓存
				this.imageSearchPrimaryPickResult = null;
				this.imageSearchBeforeBatchStart(list, options);
				metrics = await runImageSearchSerialBatch({
					picks: list,
					fallbackMessage: this.imageSearchUploadFallbackText(),
					uploadPick: (pick, uploadFilePath, callbacks) => this.imageSearchUploadPick(pick, uploadFilePath, callbacks),
					progress: ({ index, total }) => {
						this.imageSearchBatchCompleted = index;
						setImageSearchLoadingTitle(
							getImageSearchBatchProgressTitle(index + 1, total, this.imageSearchRecognizingText())
						);
					},
					onPickSuccess: (pick, payload) => {
						markImageSearchStage(this.imageSearchTrace, 'request');
						this.imageSearchApplyPickSuccess(pick, payload);
					},
					onPickFailure: (pick, payload) => {
						this.imageSearchApplyPickFailure(pick, payload);
					},
					onPickSkip: (pick) => {
						this.imageSearchApplyPickSkip(pick);
					}
				});
				this.imageSearchBatchCompleted = list.length;
				this.imageSearchBatchFailed = metrics.failed;
				this.imageSearchBatchNotice = this.imageSearchBatchResultText(metrics);
				// 需求8（上传→返回耗时优化）：多图链路原来不打埋点，导致"优化了多少"无法度量。
				// 这里与单图链路对齐，把本批的 stage 时间线输出出来（失败不能影响搜索本身）。
				try {
					markImageSearchStage(this.imageSearchTrace, 'batch_done');
					reportImageSearchTrace(this.imageSearchTrace, {
						ok: !metrics.failed,
						count: list.length,
						failed: metrics.failed,
						mode: 'multi'
					});
				} catch (error) {
					/* 埋点异常忽略 */
				}
				this.imageSearchTrace = null;
				// 先关遮罩：让页面钩子里的提示/跳转不会盖着「识别中...」出现
				settleLoading();
				await this.imageSearchAfterBatchSettled(metrics, { picks: list, options });
				return metrics;
			} finally {
				this.imageSearchBatchRunning = false;
				settleLoading();
			}
		},
		/** 整批结果文案：全部成功不提示，存在失败时给出「点缩略图重试」的入口提示 */
		imageSearchBatchResultText(metrics) {
			if (!metrics || !metrics.total) return '';
			if (!metrics.failed) return '';
			if (metrics.succeeded) {
				return `${metrics.succeeded}张已出结果，${metrics.failed}张失败，点击失败缩略图可重试`;
			}
			return `${metrics.failed}张图片搜索失败，点击缩略图可重试`;
		},
		imageSearchApplyPickSuccess(pick, payload) {
			const pickId = pick && pick.id ? String(pick.id) : '';
			const builtCandidates = buildImageSearchCandidatesForPick(pick, payload.result, payload.uploadFilePath);
			// 页面可在此插入/调整候选（搜索页用它补「整件商品」切片）。钩子必须发生在
			// imageSearchApplyPickFallback 与自动选中之前，否则整件候选拿不到首屏结果，
			// 自动选中仍会落在第一个后端裁剪块上。
			const candidates = typeof this.imageSearchDecorateCandidates === 'function'
				? (this.imageSearchDecorateCandidates(pick, builtCandidates, payload) || builtCandidates)
				: builtCandidates;
			this.imageSearchCandidates = replaceImageSearchPickCandidates(this.imageSearchCandidates, pickId, candidates);
			// 修复「二次搜图出不来内容」（甲方反馈第9条 / 2026-09-16）：
			// 截图或多主体图时后端返回的是「裁剪候选」，这些候选只带元信息、hasOwnItems=false，
			// 而 selectImageSearchCandidate 会先清空列表、再拿 imageSearchCandidateFallbackItems 渲染。
			// 该兜底原先只有"从首页/搜图中心带缓存进来"这条路径会写，页面内实时搜索这条路径从不写，
			// 于是服务端明明返回了 N 条商品，页面却渲染 0 条 → 命中「暂未找到相似商品」空态。
			// 又因为自动选中走 fetchIfMissing=false、不会补发请求，所以必须在选中之前把兜底写好。
			this.imageSearchApplyPickFallback(pick, candidates, payload);
			if (this.imageSearchAutoSelectPick() && typeof this.selectImageSearchCandidate === 'function') {
				const index = findImageSearchPickCandidateIndex(this.imageSearchCandidates, pickId);
				if (index >= 0) this.selectImageSearchCandidate(index, false);
			}
			this.imageSearchOnPickApplied(pick, candidates, payload);
		},
		/**
		 * 当本张图的所有候选都只带裁剪元信息（都不自带 items）时，用整图聚合结果作为渲染兜底。
		 *
		 * <p>页面必须已在 data 中声明 imageSearchCandidateFallbackItems / imageSearchCandidateBaseMeta，
		 * 否则 Vue2 对未声明属性赋值不具响应性（这里直接跳过，避免写进去一个界面上看不见的值）。</p>
		 */
		imageSearchApplyPickFallback(pick, candidates, payload) {
			const data = this.$data || {};
			if (!Object.prototype.hasOwnProperty.call(data, 'imageSearchCandidateFallbackItems')
				|| !Object.prototype.hasOwnProperty.call(data, 'imageSearchCandidateBaseMeta')) {
				return;
			}
			const ownsItems = (Array.isArray(candidates) ? candidates : [])
				.some((candidate) => candidate && candidate.hasOwnItems === true);
			if (ownsItems) return;
			const result = payload && payload.result ? payload.result : null;
			const items = result && Array.isArray(result.items) ? result.items : null;
			if (!items) return;
			const baseMeta = this.imageSearchCandidateBaseMeta || {};
			this.imageSearchCandidateFallbackItems = items;
			this.imageSearchCandidateBaseMeta = {
				...baseMeta,
				page: 1,
				pageSize: this.imageSearchPageSize || baseMeta.pageSize || items.length,
				total: Math.max(0, Number(result.total) || items.length),
				filePath: payload.uploadFilePath || (pick && pick.filePath) || baseMeta.filePath || '',
				formData: baseMeta.formData
					|| (typeof this.imageSearchBuildFormData === 'function' ? this.imageSearchBuildFormData(pick) : undefined)
			};
		},
		imageSearchApplyPickFailure(pick, payload) {
			const pickId = pick && pick.id ? String(pick.id) : '';
			const candidate = createFailedImageSearchCandidate(pick, payload);
			const index = findImageSearchPickCandidateIndex(this.imageSearchCandidates, pickId);
			if (index >= 0) {
				const list = this.imageSearchCandidates.slice();
				list[index] = candidate;
				this.imageSearchCandidates = list;
				if (typeof this.selectImageSearchCandidate === 'function') this.selectImageSearchCandidate(index, false);
			} else {
				this.imageSearchCandidates = appendImageSearchCandidates(this.imageSearchCandidates, [candidate]);
				const nextIndex = this.imageSearchCandidates.length - 1;
				if (typeof this.selectImageSearchCandidate === 'function') this.selectImageSearchCandidate(nextIndex, false);
			}
			if (!payload || payload.silent !== true) {
				this.showImageSearchToast((payload && payload.message) || this.imageSearchUploadFallbackText());
			}
		},
		/** 用户取消（静默）：新拍的图直接释放名额；重试中的图恢复为失败态等待重试 */
		imageSearchApplyPickSkip(pick) {
			const pickId = pick && pick.id ? String(pick.id) : '';
			const index = findImageSearchPickCandidateIndex(this.imageSearchCandidates, pickId);
			if (index >= 0) {
				const list = this.imageSearchCandidates.slice();
				list[index] = { ...list[index], __retrying: false };
				this.imageSearchCandidates = list;
				return;
			}
			this.imageSearchPicks = (Array.isArray(this.imageSearchPicks) ? this.imageSearchPicks : [])
				.filter((item) => !(item && String(item.id) === pickId));
		},
		/** 候选 tab 点击：失败项 → 单独重试该张；正常项 → 切换结果 */
		handleImageSearchCandidateSelect(index) {
			const candidate = (Array.isArray(this.imageSearchCandidates) ? this.imageSearchCandidates : [])[index];
			if (candidate && candidate.__failed) {
				this.imageSearchRetryCandidate(index);
				return;
			}
			if (typeof this.selectImageSearchCandidate === 'function') this.selectImageSearchCandidate(index);
		},
		/** 删除单个候选（用户选错可去掉）；删完自动回到空态 */
		handleImageSearchCandidateRemove(index) {
			const result = removeImageSearchCandidateAt(this.imageSearchCandidates, index);
			if (!result.removed) return;
			this.imageSearchCandidates = result.list;
			const remainingPickIds = this.imageSearchCandidates
				.map((candidate) => (candidate && candidate.__pickId ? String(candidate.__pickId) : ''))
				.filter(Boolean);
			this.imageSearchPicks = (Array.isArray(this.imageSearchPicks) ? this.imageSearchPicks : [])
				.filter((pick) => pick && remainingPickIds.indexOf(String(pick.id)) >= 0);
			this.imageSearchOnCandidateRemoved(result.removed, this.imageSearchCandidates);
			if (!this.imageSearchCandidates.length) {
				this.activeImageSearchCandidateIndex = -1;
				this.imageSearchBatchNotice = '';
				this.imageSearchOnCandidatesEmptied();
				return;
			}
			const nextIndex = Math.min(index, this.imageSearchCandidates.length - 1);
			const nextCandidate = this.imageSearchCandidates[nextIndex];
			const shouldFetch = !!(nextCandidate && nextCandidate.__failed !== true && nextCandidate.hasOwnItems !== true);
			if (typeof this.selectImageSearchCandidate === 'function') {
				this.selectImageSearchCandidate(nextIndex, shouldFetch);
			}
		},
		/** 单独重试某一张失败的图（只用这一张自己的图重传，不影响其它候选） */
		async imageSearchRetryCandidate(index) {
			const candidate = (Array.isArray(this.imageSearchCandidates) ? this.imageSearchCandidates : [])[index];
			if (!candidate) return null;
			if (this.imageSearchBatchRunning) {
				this.showImageSearchToast('正在识别中，请稍候');
				return null;
			}
			const filePath = getImageSearchCandidateSourceFilePath(candidate, this.imageSearchFilePath || '');
			if (!filePath) {
				this.showImageSearchToast('图片已失效，请重新选择');
				return null;
			}
			const pick = createImageSearchPickFromPath(filePath, {
				id: candidate.__pickId || `retry-${index}`,
				index: candidate.__pickIndex || 0,
				label: candidate.__pickLabel || candidate.label || `图${index + 1}`,
				source: candidate.__source || 'retry',
				mediaType: 'image',
				sourceMediaType: candidate.__sourceMediaType || 'image'
			});
			this.imageSearchCandidates = this.imageSearchCandidates.map((item, itemIndex) => (
				itemIndex === index ? { ...item, __retrying: true, __error: '' } : item
			));
			const metrics = await this.imageSearchRunBatch([pick], { retryingCandidate: true, retryIndex: index });
			if (!metrics) {
				this.imageSearchCandidates = this.imageSearchCandidates.map((item, itemIndex) => (
					itemIndex >= 0 && item && item.__pickId === pick.id ? { ...item, __retrying: false } : item
				));
				return null;
			}
			if (metrics.succeeded) {
				this.showImageSearchToast('重试成功');
			}
			return metrics;
		},
		/** 重试第一个失败项（页面「重试」按钮用） */
		imageSearchRetryFailedCandidate() {
			const index = this.imageSearchRetryableCandidateIndex;
			if (index < 0) return null;
			return this.imageSearchRetryCandidate(index);
		}
	}
};
