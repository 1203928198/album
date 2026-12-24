/**
 * 甲方需求9（2026-09-30）：搜图加载中**背景不变**；有结果才换成结果界面；没结果只提示。
 *
 * 针对店铺商品列表页（subpages/productList/productList.vue，也是链接店铺/相册页）：
 * 它以前在"选完图的那一刻"就 `imageSearchMode = true` + 清空 `dynamicList` + 重置分页，
 * 于是遮罩还在转「识别中...」时，页面已经变成图搜态空列表（显示「暂无数据」）——
 * 甲方看到的就是"还没出结果背景就换了 / 就提示未找到相似"。
 *
 * 运行：node tests/productListImageSearchBackground.test.js
 */
const assert = require('assert');
const fs = require('fs');
const path = require('path');
const vm = require('vm');
const babel = require('@babel/core');
const compiler = require('vue-template-compiler');

const toasts = [];
const tips = { shown: [], cleared: 0 };
let cachedPayloads = [];

global.uni = {
	showToast(options) { toasts.push(options && options.title); },
	showLoading() {},
	hideLoading() {},
	setNavigationBarTitle() {},
	stopPullDownRefresh() {}
};

/** utils/imageSearch.js 的最小替身：够页面方法跑通，并把关键调用记录下来 */
const imageSearchStub = {
	IMAGE_SEARCH_DEFAULT_PAGE_SIZE: 50,
	IMAGE_SEARCH_BENEFIT_NAME: '以图搜图',
	IMAGE_SEARCH_REQUEST_TIMEOUT: 25000,
	IMAGE_SEARCH_TIMEOUT_TIP: '搜索超时，请重试',
	buildImageSearchFormData: () => ({ page: 1, size: 50 }),
	toImageSearchFilterCsv: () => '',
	clearImageSearchResult: () => { cachedPayloads = []; },
	createImageSearchEntryGuard: () => ({ settle: () => true }),
	createImageSearchTrace: () => ({}),
	finishImageSearchLoading: () => {},
	getImageSearchError: (error, fallback) => ({ code: 'request_failed', message: fallback, silent: false }),
	getImageSearchResponseError: (result, fallback) => ({ code: 'server_response', message: fallback }),
	getImageSearchCandidateSelection: () => ({ index: 0, items: [], total: 0, candidate: null, usesCandidateItems: false }),
	updateImageSearchCandidateResult: (candidates) => candidates,
	hasImageSearchResult: (result) => {
		const items = (result && Array.isArray(result.items)) ? result.items : [];
		const candidates = (result && Array.isArray(result.candidates)) ? result.candidates : [];
		const own = candidates.reduce((total, candidate) => (
			candidate && candidate.hasOwnItems === true && Array.isArray(candidate.items)
				? total + candidate.items.length : total
		), 0);
		return items.length + own > 0;
	},
	markImageSearchStage: () => {},
	normalizeImageSearchMedia: (value) => value,
	normalizeImageSearchResponse: (response) => response,
	readImageSearchResult: () => null,
	reportImageSearchTrace: () => {},
	startImageSearchLoading: () => 1,
	uploadImageSearchWithRetry: () => null,
	writeImageSearchResult: (payload) => { cachedPayloads.push(payload); return true; },
	// 需求9：提示条（与首页/搜图中心共用同一份实现，这里只记录调用）
	IMAGE_SEARCH_NO_RESULT_TIP: '未找到相似商品，可换个角度或点击选择图片重试',
	showImageSearchTip: (vm, text) => {
		const message = String(text || '').trim();
		if (!message) return '';
		tips.shown.push(message);
		vm.imageSearchTip = message;
		vm.imageSearchTipTimer = 1;
		return message;
	},
	clearImageSearchTip: (vm) => {
		tips.cleared += 1;
		vm.imageSearchTip = '';
		vm.imageSearchTipTimer = null;
	}
};

function loadComponent(relativePath) {
	const filename = path.resolve(__dirname, '..', relativePath);
	const source = fs.readFileSync(filename, 'utf8');
	const descriptor = compiler.parseComponent(source);
	const transformed = babel.transformSync(descriptor.script.content, {
		filename,
		presets: [require.resolve('@babel/preset-env')],
		sourceType: 'module'
	}).code;
	const module = { exports: {} };
	const runner = vm.runInThisContext(`(function (require, module, exports) { ${transformed}\n })`, { filename });
	runner((request) => {
		if (request === '@/utils/imageSearch.js') return imageSearchStub;
		if (request === '@/utils/imageSearchMulti.js') return { buildImageSearchCacheCandidates: (list) => list, isImageSearchH5Runtime: () => false };
		if (request.startsWith('@/')) return {};
		// 组件（*.vue）在 node 里无法直接 require：只要 methods，给空对象即可
		if (request.endsWith('.vue')) return {};
		return require(request);
	}, module, module.exports);
	return module.exports.default;
}

const methods = loadComponent('subpages/productList/productList.vue').methods;

function test(name, fn) {
	try {
		fn();
		console.log(`ok - ${name}`);
	} catch (error) {
		console.error(`not ok - ${name}`);
		throw error;
	}
}

function baseContext(overrides = {}) {
	const context = {
		// 界面状态：一开始停在"普通商品列表"这一背景上
		imageSearchMode: false,
		activeTab: 'all',
		scrollTop: 120,
		dynamicList: [{ id: 1 }, { id: 2 }],
		totalCount: 2,
		page: 3,
		hasMore: true,
		finished: false,
		loading: false,
		loadingMore: false,
		// 上一批的搜图状态
		imageSearchCandidates: [{ id: 'old', hasOwnItems: true, items: [{ id: 9 }] }],
		imageSearchCandidateFallbackItems: [{ id: 9 }],
		activeImageSearchCandidateIndex: 0,
		imageSearchBatchNotice: '旧提示',
		imageSearchPicks: [{ id: 'p0' }],
		imageSearchFilePath: '/tmp/old.jpg',
		imageSearchPageSize: 50,
		imageSearchTotal: 1,
		imageSearchCandidateBaseMeta: { page: 1, pageSize: 50, total: 1 },
		imageSearchPrimaryPickResult: null,
		imageSearchTip: '',
		imageSearchTipTimer: null,
		shareShopBrowseMode: false,
		imageSearchEntryName: () => 'product-list',
		getImageSearchFormData: () => ({ page: 1, size: 50 }),
		showImageSearchToast: (text) => toasts.push(text),
		showImageSearchTip: methods.showImageSearchTip,
		clearImageSearchTip: methods.clearImageSearchTip,
		selectImageSearchCandidate: methods.selectImageSearchCandidate,
		enterImageSearchModeWithResults: methods.enterImageSearchModeWithResults,
		imageSearchBatchItems: methods.imageSearchBatchItems,
		...overrides
	};
	context.getImageSearchSortFilterParams = context.getImageSearchSortFilterParams || (() => ({}));
	return context;
}

test('开始搜图时不换背景：不改图搜态、不清空列表、不重置分页', () => {
	toasts.length = 0;
	const ctx = baseContext();
	methods.imageSearchBeforeBatchStart.call(ctx, [{ id: 'p1', filePath: '/tmp/new.jpg' }]);

	assert.strictEqual(ctx.imageSearchMode, false, '加载中不得切到图搜态');
	assert.deepStrictEqual(ctx.dynamicList, [{ id: 1 }, { id: 2 }], '背景（当前商品列表）必须原样保留');
	assert.strictEqual(ctx.page, 3, '不得在加载中重置分页');
	assert.strictEqual(ctx.hasMore, true, '不得在加载中改 hasMore');
	assert.strictEqual(ctx.activeTab, 'all', '不得在加载中切 tab');
	// 只准备本批数据
	assert.deepStrictEqual(ctx.imageSearchCandidates, [], '候选集合按批替换');
	assert.strictEqual(ctx.imageSearchFilePath, '/tmp/new.jpg', '记录本批首图');
	assert.strictEqual(ctx.imageSearchCandidateBaseMeta.filePath, '/tmp/new.jpg');
});

test('没有相似商品：背景不变、不写空缓存，只在背景上提示条「未找到相似」', () => {
	toasts.length = 0;
	tips.shown.length = 0;
	cachedPayloads = [];
	const ctx = baseContext({
		// 全部成功，但候选/兜底里一个商品都没有
		imageSearchCandidates: [{ id: 'c1', hasOwnItems: true, items: [] }],
		imageSearchCandidateFallbackItems: [],
		dynamicList: [{ id: 1 }, { id: 2 }]
	});
	methods.imageSearchAfterBatchSettled.call(ctx, { total: 1, succeeded: 1, failed: 0 });

	assert.strictEqual(ctx.imageSearchMode, false, '没结果就不得切界面（甲方口径：背景不变）');
	assert.deepStrictEqual(ctx.dynamicList, [{ id: 1 }, { id: 2 }], '没结果时列表保持原样');
	assert.strictEqual(cachedPayloads.length, 0, '不得写入空的结果缓存');
	assert.strictEqual(ctx.imageSearchTip, '未找到相似商品，可换个角度或点击选择图片重试',
		'要在原背景上给可关闭的提示条');
	assert.strictEqual(toasts.length, 0, '提示条与 toast 不重复弹（甲方口径：不跳结果页、留在当前页提示）');
});

test('重新选图会清掉上一条提示条', () => {
	tips.shown.length = 0;
	const ctx = baseContext();
	ctx.imageSearchTip = '未找到相似商品，可换个角度或点击选择图片重试';
	methods.imageSearchBeforeBatchStart.call(ctx, [{ id: 'p2', filePath: '/tmp/x.jpg' }]);
	assert.strictEqual(ctx.imageSearchTip, '', '新一轮搜索不得残留上一次的提示');
});

test('有相似商品：才切到结果界面、写缓存、提示找到 N 个，并清掉没结果提示条', () => {
	toasts.length = 0;
	tips.cleared = 0;
	cachedPayloads = [];
	const ctx = baseContext({
		imageSearchTip: '未找到相似商品，可换个角度或点击选择图片重试',
		imageSearchCandidates: [{ id: 'c1', hasOwnItems: true, items: [{ id: 11 }, { id: 12 }] }],
		imageSearchCandidateBaseMeta: { page: 1, pageSize: 50, total: 2 }
	});
	methods.imageSearchAfterBatchSettled.call(ctx, { total: 1, succeeded: 1, failed: 0 });

	assert.strictEqual(ctx.imageSearchMode, true, '有结果必须切到图搜结果界面');
	assert.strictEqual(cachedPayloads.length, 1, '有结果才写缓存');
	assert.strictEqual(cachedPayloads[0].items.length, 2);
	assert.strictEqual(toasts[0], '找到2个相似商品');
	assert.strictEqual(ctx.imageSearchTip, '', '有结果后不能再挂着「未找到相似」提示');
});

test('结果只存在于整图兜底 items 时，同样算有结果（不能显示成空态）', () => {
	toasts.length = 0;
	cachedPayloads = [];
	const ctx = baseContext({
		imageSearchCandidates: [{ id: 'c1', hasOwnItems: false }],
		imageSearchCandidateFallbackItems: [{ id: 21 }, { id: 22 }, { id: 23 }]
	});
	methods.imageSearchAfterBatchSettled.call(ctx, { total: 1, succeeded: 1, failed: 0 });

	assert.strictEqual(ctx.imageSearchBatchItems().length, 3, '兜底 items 必须被算作本批结果');
	assert.strictEqual(ctx.imageSearchMode, true);
	assert.strictEqual(toasts[0], '找到3个相似商品');
});

test('有图片搜索失败：仍进入图搜态以便点击缩略图重试', () => {
	toasts.length = 0;
	cachedPayloads = [];
	const ctx = baseContext({
		imageSearchCandidates: [{ id: 'c1', hasOwnItems: true, items: [], __failed: true }],
		imageSearchCandidateFallbackItems: []
	});
	methods.imageSearchAfterBatchSettled.call(ctx, { total: 2, succeeded: 1, failed: 1 });

	assert.strictEqual(ctx.imageSearchMode, true, '有失败时必须保留缩略图入口（可重试）');
	assert.strictEqual(cachedPayloads.length, 0, '没有商品就不写缓存');
	assert.ok(String(toasts[0]).includes('失败'), `失败提示应说明可重试，实际：${toasts[0]}`);
});

test('界面切换幂等：切一次即生效，重复调用不再切；是否有结果由调用方判定', () => {
	const ctx = baseContext();
	assert.strictEqual(methods.enterImageSearchModeWithResults.call(ctx), true, '第一次切成功');
	assert.strictEqual(ctx.imageSearchMode, true);
	assert.strictEqual(ctx.activeTab, 'product', '切到图搜结果界面时选中「商品」tab');
	assert.strictEqual(methods.enterImageSearchModeWithResults.call(ctx), false, '重复调用不再切');

	// "有结果才切"这条约束由 settle 钩子保证：没结果时调用方不会走到切换
	const noResult = baseContext({
		imageSearchCandidates: [{ id: 'c1', hasOwnItems: true, items: [] }],
		imageSearchCandidateFallbackItems: []
	});
	methods.imageSearchAfterBatchSettled.call(noResult, { total: 1, succeeded: 1, failed: 0 });
	assert.strictEqual(noResult.imageSearchMode, false, '没结果时切换方法根本不会被调用');
});

console.log('productList image-search background tests passed');
