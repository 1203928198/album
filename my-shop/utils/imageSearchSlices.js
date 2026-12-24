/**
 * 搜图结果页「整件商品 + 细节局部」切片条的视图模型。
 *
 * 背景（2026-11-02 需求）：
 *   搜索页（subpages/search/searchPage）上传图片后，需要把后端拆出来的
 *   「整件商品」与各个「细节局部」做成一条可横向滑动的切片缩略图，
 *   用户点哪一片，就用那一片的图去发起以图搜图。
 *
 * 数据来源与约定：
 *   1) 第 1 片固定是「整件商品」，图片优先用页面装饰阶段插入的整件候选
 *      （候选上带 __sliceKind === 'full'），没有时回退到用户上传的原图路径；
 *   2) 后续按后端 candidates（内容区域裁剪块）生成「细节1 / 细节2 / ...」，
 *      最多 IMAGE_SEARCH_MAX_DETAIL_SLICES 个，避免顶部条过长；
 *   3) candidateIndex 指向候选数组下标，页面点击切片时直接复用它走既有的
 *      selectImageSearchCandidate(index, true)；
 *   4) 整件商品在「缓存恢复」场景下可能没有对应的候选（缓存里只有局部裁剪块），
 *      此时 candidateIndex = -1，页面回退到 imageSearchCandidateFallbackItems 渲染。
 *
 * 本模块刻意保持纯函数：不依赖 uni / Vue，便于 Node 单测。
 */

/** 整件商品切片的稳定 key：页面用它判断当前选中项，不随后端候选 id 变化 */
export const IMAGE_SEARCH_FULL_SLICE_KEY = 'full';

/** 细节切片上限：甲方截图里顶部条不会无限长，3 个细节足够覆盖常见需求 */
export const IMAGE_SEARCH_MAX_DETAIL_SLICES = 3;

/** 判断一个候选是不是「整件商品」候选（页面在 imageSearchDecorateCandidates 里插入） */
function isFullSliceCandidate(candidate) {
	return !!(candidate && candidate.__sliceKind === 'full');
}

/** 取候选的展示图：后端裁剪块优先，其次用户上传的原图 */
function resolveCandidateImage(candidate, sourceFilePath) {
	if (!candidate) return sourceFilePath || '';
	return candidate.imageUrl || candidate.__sourceFilePath || sourceFilePath || '';
}

/**
 * 由候选列表生成切片列表。
 *
 * @param {Array} candidates 搜索页的 imageSearchCandidates（已归一化）
 * @param {Object} [options]
 * @param {string} [options.sourceFilePath] 本次上传的原图路径（整件商品兜底图）
 * @param {number} [options.maxDetails] 细节切片上限，默认 IMAGE_SEARCH_MAX_DETAIL_SLICES
 * @returns {Array<{
 *   key: string, kind: 'full'|'detail', label: string, imageUrl: string,
 *   candidateIndex: number, failed: boolean, retrying: boolean
 * }>}
 */
export function buildImageSearchSlices(candidates, options = {}) {
	const list = Array.isArray(candidates) ? candidates.filter(Boolean) : [];
	const sourceFilePath = String(options.sourceFilePath || '');
	const rawMax = Math.floor(Number(options.maxDetails));
	const maxDetails = Number.isFinite(rawMax) && rawMax >= 0
		? rawMax
		: IMAGE_SEARCH_MAX_DETAIL_SLICES;

	// 先定位「整件商品」候选：正常实时搜索时由页面插在数组第一位；
	// 缓存恢复场景可能没有，candidateIndex 保持 -1 走兜底结果。
	let fullCandidateIndex = -1;
	list.forEach((candidate, index) => {
		if (isFullSliceCandidate(candidate) && fullCandidateIndex < 0) {
			fullCandidateIndex = index;
		}
	});
	const fullCandidate = fullCandidateIndex >= 0 ? list[fullCandidateIndex] : null;
	const fullImage = resolveCandidateImage(fullCandidate, sourceFilePath);

	const slices = [];
	// 整件商品始终排第一：只要拿得到图（整件候选或上传原图）就展示，
	// 拿不到图时不加空切片，避免顶部出现一个点不动的占位。
	if (fullImage) {
		slices.push({
			key: IMAGE_SEARCH_FULL_SLICE_KEY,
			kind: 'full',
			label: '整件商品',
			imageUrl: fullImage,
			candidateIndex: fullCandidateIndex,
			failed: !!(fullCandidate && fullCandidate.__failed),
			retrying: !!(fullCandidate && fullCandidate.__retrying)
		});
	}

	// 再按候选顺序补细节切片。整件候选本身跳过，已用过的 key 也跳过，
	// 防止后端偶发重复 id 时渲染出两个高亮互相打架的切片。
	const usedKeys = new Set(slices.map((slice) => slice.key));
	let detailCount = 0;
	list.forEach((candidate, index) => {
		if (detailCount >= maxDetails) return;
		if (index === fullCandidateIndex) return;
		if (isFullSliceCandidate(candidate)) return;
		// 失败候选没有可用的裁剪图，混进细节条只会让用户点到一张坏图；
		// 失败重试入口仍由页面既有的失败提示条提供。
		if (candidate.__failed) return;
		const imageUrl = resolveCandidateImage(candidate, sourceFilePath);
		if (!imageUrl) return;
		const rawId = candidate.id === undefined || candidate.id === null
			? ''
			: String(candidate.id).trim();
		// key 必须稳定：优先候选 id（后端区域 id 对同一张图是确定的），
		// 没有 id 时退化成下标，保证同一次渲染内不重复。
		const key = rawId ? `detail:${rawId}` : `detail:index:${index}`;
		if (usedKeys.has(key)) return;
		usedKeys.add(key);
		detailCount += 1;
		slices.push({
			key,
			kind: 'detail',
			// 标签不直接使用后端的「候选图N」：甲方要求区分「整件商品」与「细节局部」，
			// 用「细节N」与顶部第一片形成明确对照。
			label: `细节${detailCount}`,
			imageUrl,
			candidateIndex: index,
			failed: false,
			retrying: !!(candidate && candidate.__retrying)
		});
	});

	return slices;
}

/**
 * 当前选中的切片 key。
 *
 * @param {Array} candidates 候选列表
 * @param {number} activeIndex 当前 activeImageSearchCandidateIndex（-1 表示整件商品兜底）
 * @returns {string} 与 buildImageSearchSlices 产出的 key 对应；没有匹配时回退 'full'
 */
export function resolveActiveImageSearchSliceKey(candidates, activeIndex) {
	const list = Array.isArray(candidates) ? candidates.filter(Boolean) : [];
	const index = Math.floor(Number(activeIndex));
	if (!Number.isFinite(index) || index < 0 || index >= list.length) {
		return IMAGE_SEARCH_FULL_SLICE_KEY;
	}
	const candidate = list[index];
	if (isFullSliceCandidate(candidate)) return IMAGE_SEARCH_FULL_SLICE_KEY;
	const rawId = candidate && candidate.id !== undefined && candidate.id !== null
		? String(candidate.id).trim()
		: '';
	// 与 buildImageSearchSlices 的 key 规则保持一致；没有 id 时按下标。
	return rawId ? `detail:${rawId}` : `detail:index:${index}`;
}
