/**
 * 甲方需求9：搜图"未找到相似商品"体验 + 遮罩（"识别中..."）必须闭合。
 *
 * 覆盖：
 * 1) "有没有结果"的判定口径（items / 候选自带 items；candidates 只有元信息，不算结果）
 * 2) 计数被漏减（异常分支）时，入口收口器仍能把遮罩强制关掉
 * 3) 用户连点两次相机：上一轮的收口不会误关新一轮刚显示的遮罩
 * 4) 超时兜底：到点关遮罩 + 回调提示可重试
 * 5) 跳转能力缺失/跳转失败时也必须关遮罩
 *
 * 运行：node tests/imageSearchEmptyResult.test.js
 */
const assert = require('assert');
const fs = require('fs');
const path = require('path');
const vm = require('vm');
const babel = require('@babel/core');

function loadModule(relativePath) {
	const filename = path.resolve(__dirname, '..', relativePath);
	const source = fs.readFileSync(filename, 'utf8');
	const transformed = babel.transformSync(source, {
		filename,
		presets: [require.resolve('@babel/preset-env')],
		sourceType: 'module'
	}).code;
	const module = { exports: {} };
	const runner = vm.runInThisContext(`(function (require, module, exports) { ${transformed}\n })`, { filename });
	runner(require, module, module.exports);
	return module.exports;
}

const loading = { shown: 0, hidden: 0 };
global.uni = {
	showLoading() { loading.shown += 1; },
	hideLoading() { loading.hidden += 1; },
	showToast() {}
};

const imageSearch = loadModule('utils/imageSearch.js');

function test(name, fn) {
	try {
		const result = fn();
		console.log(`ok - ${name}`);
		return result;
	} catch (error) {
		console.error(`not ok - ${name}`);
		throw error;
	}
}

test('空结果口径：items 为空且 candidates 只有元信息 → 判定无结果', () => {
	// 后端 ProductImageSearchResultDTO：空结果时 items=[]、total=0；
	// candidates 是"识别出的内容块"（id/label/imageUrl），没有结果时也可能非空
	const result = imageSearch.normalizeImageSearchResponse({
		statusCode: 200,
		data: {
			code: 200,
			data: {
				items: [],
				total: 0,
				candidates: [{ id: 'c1', label: '候选图1', imageUrl: 'data:image/png;base64,xx' }]
			}
		}
	});
	assert.strictEqual(result.ok, true);
	assert.strictEqual(imageSearch.countImageSearchResultItems(result), 0);
	assert.strictEqual(imageSearch.hasImageSearchResult(result), false);
	// 旧口径（把 candidates 当成结果）会误判成"有结果" → 跳空结果页，正是要修的行为
	assert.strictEqual(result.candidates.length > 0, true);
});

test('有结果口径：聚合 items 或候选自带 items 都算有结果', () => {
	const aggregate = imageSearch.normalizeImageSearchResponse({
		statusCode: 200,
		data: { code: 200, data: { items: [{ id: 11 }, { id: 12 }], total: 2 } }
	});
	assert.strictEqual(imageSearch.hasImageSearchResult(aggregate), true);
	assert.strictEqual(imageSearch.countImageSearchResultItems(aggregate), 2);

	const candidateOnly = imageSearch.normalizeImageSearchResponse({
		statusCode: 200,
		data: {
			code: 200,
			data: { items: [], total: 0, candidates: [{ id: 'c1', items: [{ id: 21 }] }] }
		}
	});
	assert.strictEqual(imageSearch.hasImageSearchResult(candidateOnly), true);
	assert.strictEqual(imageSearch.countImageSearchResultItems(candidateOnly), 1);

	assert.strictEqual(imageSearch.hasImageSearchResult({ ok: false, items: [{ id: 1 }] }), false);
});

test('遮罩闭合：计数被漏减（异常分支）时收口器仍强制关闭遮罩', () => {
	loading.shown = 0;
	loading.hidden = 0;
	// 模拟"某条分支漏了一次 finish"：start 两次只 finish 一次 → 计数残留 1
	imageSearch.startImageSearchLoading({ title: '识别中...', mask: true });
	const sequence = imageSearch.startImageSearchLoading({ title: '识别中...', mask: true });
	imageSearch.finishImageSearchLoading();
	assert.strictEqual(imageSearch.isImageSearchLoadingActive(), true, '此时遮罩按旧逻辑关不掉');

	const guard = imageSearch.createImageSearchEntryGuard({ sequence, timeout: 0 });
	assert.strictEqual(guard.settle(), true);
	assert.strictEqual(imageSearch.isImageSearchLoadingActive(), false, '收口后不能再有残留计数');
	assert.strictEqual(loading.hidden > 0, true, 'hidLoading 必须真的被调用');
	// 幂等：重复收口不会重复关
	guard.settle();
});

test('连点两次相机：上一轮的收口不会误关新一轮的遮罩', () => {
	const first = imageSearch.startImageSearchLoading({ title: '识别中...', mask: true });
	const second = imageSearch.startImageSearchLoading({ title: '识别中...', mask: true });
	const firstGuard = imageSearch.createImageSearchEntryGuard({ sequence: first, timeout: 0 });
	firstGuard.settle();
	assert.strictEqual(imageSearch.isImageSearchLoadingActive(), true, '新一轮仍在识别中，遮罩不能被上一轮关掉');
	const secondGuard = imageSearch.createImageSearchEntryGuard({ sequence: second, timeout: 0 });
	secondGuard.settle();
	assert.strictEqual(imageSearch.isImageSearchLoadingActive(), false);
});

(async () => {
	let failure = null;
	try {
		await new Promise((resolve) => {
			let timedOut = false;
			const sequence = imageSearch.startImageSearchLoading({ title: '识别中...', mask: true });
			const guard = imageSearch.createImageSearchEntryGuard({
				sequence,
				timeout: 30,
				onTimeout: () => { timedOut = true; }
			});
			setTimeout(() => {
				try {
					assert.strictEqual(timedOut, true, '超时回调必须触发（用于提示可重试）');
					assert.strictEqual(imageSearch.isImageSearchLoadingActive(), false, '超时也必须关遮罩');
					assert.strictEqual(guard.settle(), false, '已收口过，不再重复收口');
					console.log('ok - 超时兜底：关遮罩并提示可重试');
				} catch (error) {
					failure = error;
				}
				resolve();
			}, 80);
		});

		// 跳转能力缺失（uni.navigateTo 不可用）分支：也必须把遮罩关掉
		const sequence = imageSearch.startImageSearchLoading({ title: '识别中...', mask: true });
		const navigated = await imageSearch.navigateToImageSearchResult({ delay: 0, toastTitle: '找到2个相似商品' });
		assert.strictEqual(navigated, false);
		assert.strictEqual(imageSearch.isImageSearchLoadingActive(), false, '没有跳转能力时遮罩同样要关');
		console.log('ok - 跳转兜底：无 navigateTo 也能关闭遮罩');

		// 入口页接管遮罩时（finishLoading: null），跳转链路不得再动计数
		const handoff = imageSearch.startImageSearchLoading({ title: '识别中...', mask: true });
		const guard = imageSearch.createImageSearchEntryGuard({ sequence: handoff, timeout: 0 });
		guard.settle();
		await imageSearch.navigateToImageSearchResult({ delay: 0, toastTitle: '找到2个相似商品', finishLoading: null });
		assert.strictEqual(imageSearch.isImageSearchLoadingActive(), false);
		console.log('ok - 入口页独占遮罩：跳转链路不重复关遮罩');

		// 口径纠正：没结果要在**入口页**显示提示（页面 data 字段），且能清除、无残留
		const vm = { imageSearchTip: '', imageSearchTipTimer: null };
		assert.strictEqual(imageSearch.showImageSearchTip(vm, imageSearch.IMAGE_SEARCH_NO_RESULT_TIP),
			imageSearch.IMAGE_SEARCH_NO_RESULT_TIP);
		assert.strictEqual(vm.imageSearchTip, '未找到相似商品，可换个角度或点击选择图片重试');
		assert.strictEqual(!!vm.imageSearchTipTimer, true, '必须挂自动消失定时器，避免残留');
		imageSearch.clearImageSearchTip(vm);
		assert.strictEqual(vm.imageSearchTip, '', '点「关闭」/重新选图后提示必须清空');
		assert.strictEqual(vm.imageSearchTipTimer, null, '清除提示要一并清掉定时器');
		assert.strictEqual(imageSearch.showImageSearchTip(vm, '   '), '', '空文案不显示');
		console.log('ok - 入口页提示：写入 data、可清除、空文案不显示');
	} catch (error) {
		failure = error;
	}

	if (failure) {
		console.error(failure);
		process.exit(1);
	}
	console.log('imageSearch empty-result / loading-close tests passed');
	process.exit(0);
})();
