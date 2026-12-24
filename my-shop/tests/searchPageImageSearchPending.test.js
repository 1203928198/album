/**
 * 甲方需求（端侧 2-3，2026-10）：修复二次搜图异常。
 *
 * 复现问题：
 *   1) 结果页已有上一轮图搜结果；
 *   2) 用户再次选图，imageSearchAcceptPicks 会同步重置候选并清空列表；
 *   3) 此时接口还没返回，但页面已经满足「图搜态 + 已初始化 + 非 loading + 空列表」，
 *      于是先渲染「未找到相似商品」空态，同时结果卡片消失露出页面底色（背景闪烁）。
 *
 * 本测试锁定两条约束：
 *   - 本轮搜图从选图到接口返回前（imageSearchPending / imageSearchBatchRunning），
 *     即使 dynamicList 为空也不得显示空态；
 *   - 新一轮搜图开始/reset 时不得清空上一轮 dynamicList，等接口返回后再整体替换。
 *
 * 运行：node tests/searchPageImageSearchPending.test.js
 */
const assert = require('assert');
const fs = require('fs');
const path = require('path');
const vm = require('vm');
const babel = require('@babel/core');
const compiler = require('vue-template-compiler');

/** utils/imageSearch.js 的最小替身：只保留脚本加载/方法调用需要的字段 */
const imageSearchStub = {
	IMAGE_SEARCH_BENEFIT_NAME: '以图搜图',
	IMAGE_SEARCH_DEFAULT_PAGE_SIZE: 10,
	IMAGE_SEARCH_REQUEST_TIMEOUT: 25000,
	buildImageSearchFormData: (input) => ({ ...input }),
	toImageSearchFilterCsv: () => '',
	clearImageSearchResult: () => {},
	createImageSearchTrace: () => ({}),
	finishImageSearchLoading: () => {},
	getImageSearchError: () => ({ message: '' }),
	getImageSearchResponseError: () => ({ message: '' }),
	getImageSearchCandidateSelection: () => ({
		index: 0,
		items: [],
		total: 0,
		candidate: null,
		usesCandidateItems: false
	}),
	updateImageSearchCandidateResult: (list) => list,
	normalizeImageSearchResponse: (value) => value,
	readImageSearchResult: () => null,
	startImageSearchLoading: () => 1,
	uploadImageSearchWithRetry: () => null
};

/**
 * 把 .vue 的 <script> 部分转成 CommonJS 并在当前 Node 进程里执行。
 * 只替换项目内 `@/` 依赖，避免测试去加载 uni-app 运行时。
 */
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
		if (request === './searchHistory.js') return { syncSearchHistory: async () => [] };
		if (request === '@/utils/hiddenSettings2.js') return { createHiddenSettings2Mixin: () => ({}) };
		if (request === '@/utils/BaseUrl') return 'http://127.0.0.1:9999/api';
		if (request === '@/utils/imageSearch.js') return imageSearchStub;
		if (request === '@/utils/searchSurfaceStyle.js') {
			return {
				getSearchSurfaceClass: () => 'search-surface--classic',
				readSearchSurfaceStyle: () => 'classic'
			};
		}
		if (request === '@/utils/searchFilterBridge.js') return { saveBridgedFilter: () => {} };
		if (request === '@/mixins/imageSearchMulti.js') return { buildImageSearchCacheCandidates: (list) => list };
		if (request === '@/mixins/imageSearchSourceSheet.js') return {};
		// 组件（*.vue）和其余工具在 Node 里不需要真实实现
		if (request.endsWith('.vue')) return {};
		if (request.startsWith('@/')) return {};
		return require(request);
	}, module, module.exports);
	return module.exports.default;
}

/** 加载共用 mixin，单独验证 imageSearchPending 的置位/清理时机 */
function loadMixin(relativePath) {
	const filename = path.resolve(__dirname, '..', relativePath);
	const source = fs.readFileSync(filename, 'utf8');
	const transformed = babel.transformSync(source, {
		filename,
		presets: [require.resolve('@babel/preset-env')],
		sourceType: 'module'
	}).code;
	const module = { exports: {} };
	const runner = vm.runInThisContext(`(function (require, module, exports) { ${transformed}\n })`, { filename });
	runner((request) => {
		if (request === '@/utils/imageSearch.js') return imageSearchStub;
		if (request.startsWith('@/')) return {};
		return require(request);
	}, module, module.exports);
	return module.exports.default;
}

const component = loadComponent('subpages/search/searchPage.vue');
const imageSearchMulti = loadMixin('mixins/imageSearchMulti.js');
const showEmptyState = component.computed.showImageSearchEmptyState;
const methods = component.methods;

/** 构造一个“结果页已有上一轮结果、用户刚选了新图”的最小上下文 */
function baseContext(overrides = {}) {
	return {
		resultMode: 'image',
		initialized: true,
		loading: false,
		dynamicList: [],
		imageSearchPending: false,
		imageSearchBatchRunning: false,
		imageSearchItems: [{ id: 'old' }],
		imageSearchMergedItems: [{ id: 'old' }],
		imageSearchCandidates: [{ id: 'old' }],
		imageSearchCandidateFallbackItems: [],
		imageSearchPicks: [{ id: 'old' }],
		activeImageSearchCandidateIndex: 0,
		imageSearchBatchNotice: '旧提示',
		imageSearchTotal: 2,
		hasMore: true,
		loadStatus: 'loadmore',
		imageSearchFilePath: '/tmp/old.jpg',
		imageSearchListRenderComplete: true,
		imageSearchPageSize: 10,
		searchForm: { startTime: '', endTime: '', sourceList: [], categoryList: [] },
		// 页面方法依赖的两个钩子：测试里不需要真的切视图/拼表单
		resetActiveQueryImageView: () => {},
		imageSearchBuildFormData: () => ({ page: 1 }),
		...overrides
	};
}

async function test(name, fn) {
	try {
		await fn();
		console.log(`ok - ${name}`);
	} catch (error) {
		console.error(`not ok - ${name}`);
		throw error;
	}
}

async function main() {
	await test('选图后、批次启动前（pending=true）列表为空也不显示空态', () => {
		const ctx = baseContext({ imageSearchPending: true });
		assert.strictEqual(showEmptyState.call(ctx), false,
			'imageSearchPending 期间不能渲染“未找到相似商品”');
	});

	await test('批次执行中（batchRunning=true）列表为空也不显示空态', () => {
		const ctx = baseContext({ imageSearchBatchRunning: true });
		assert.strictEqual(showEmptyState.call(ctx), false,
			'批次执行期间不能渲染“未找到相似商品”');
	});

	await test('接口返回且确实无结果后，才允许显示空态', () => {
		const ctx = baseContext({
			imageSearchPending: false,
			imageSearchBatchRunning: false,
			dynamicList: []
		});
		assert.strictEqual(showEmptyState.call(ctx), true,
			'本轮已结束且列表为空时才允许显示空态');
	});

	await test('开始新一轮搜图时保留上一轮 dynamicList，避免背景闪烁', () => {
		const ctx = baseContext({
			dynamicList: [{ id: 1 }, { id: 2 }],
			imageSearchListRenderComplete: true
		});
		methods.imageSearchBeforeBatchStart.call(ctx, [{ filePath: '/tmp/new.jpg' }]);

		assert.deepStrictEqual(ctx.dynamicList, [{ id: 1 }, { id: 2 }],
			'加载期间必须保留上一轮列表作为背景');
		assert.strictEqual(ctx.imageSearchListRenderComplete, false,
			'加载期间先隐藏 loadmore，避免闪出“没有更多了”');
		assert.deepStrictEqual(ctx.imageSearchItems, [], '本批结果容器仍然要重置');
		assert.deepStrictEqual(ctx.imageSearchMergedItems, [], '合并池仍然要重置');
	});

	await test('reset 上一轮候选时不清空 dynamicList', () => {
		const ctx = baseContext({
			dynamicList: [{ id: 1 }, { id: 2 }],
			imageSearchCandidates: [{ id: 'old' }],
			imageSearchPicks: [{ id: 'old' }]
		});
		methods.imageSearchResetImageSearchState.call(ctx);

		assert.deepStrictEqual(ctx.dynamicList, [{ id: 1 }, { id: 2 }],
			'reset 候选不能把界面列表一起清掉');
		assert.deepStrictEqual(ctx.imageSearchCandidates, [], '候选本身要重置');
		assert.deepStrictEqual(ctx.imageSearchPicks, [], 'pick 列表本身要重置');
	});

	await test('imageSearchSubmitPicks 在选图后立即置 pending，批次结束后清理', async () => {
		let resolveBatch;
		const ctx = {
			imageSearchPending: false,
			imageSearchAcceptPicks: () => [{ filePath: '/tmp/a.jpg' }],
			imageSearchRunBatch: () => new Promise((resolve) => {
				resolveBatch = resolve;
			})
		};
		const promise = imageSearchMulti.methods.imageSearchSubmitPicks.call(ctx, [{ filePath: '/tmp/a.jpg' }]);

		assert.strictEqual(ctx.imageSearchPending, true,
			'acceptPicks/reset 之后、接口返回之前必须保持 pending');
		resolveBatch({ total: 1 });
		await promise;
		assert.strictEqual(ctx.imageSearchPending, false, '整批结束后必须清掉 pending');
	});

	await test('没有可上传图片时不残留 pending', async () => {
		const ctx = {
			imageSearchPending: false,
			imageSearchAcceptPicks: () => [],
			imageSearchRunBatch: () => {
				throw new Error('不应启动批次');
			}
		};
		const result = await imageSearchMulti.methods.imageSearchSubmitPicks.call(ctx, []);
		assert.strictEqual(result, null);
		assert.strictEqual(ctx.imageSearchPending, false, '没有开始批次就必须立即清理 pending');
	});

	console.log('searchPage image-search pending tests passed');
}

main().catch((error) => {
	console.error(error);
	process.exitCode = 1;
});
