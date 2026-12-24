const assert = require('assert');
const fs = require('fs');
const path = require('path');
const vm = require('vm');
const babel = require('@babel/core');
const compiler = require('vue-template-compiler');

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
		return request.startsWith('@/') ? {} : require(request);
	}, module, module.exports);
	return module.exports.default;
}

const component = loadComponent('subpages/search/searchPage.vue');
const methods = component.methods;
const context = {
	getImageSearchProductId: methods.getImageSearchProductId,
	getImageSearchSimilarity: methods.getImageSearchSimilarity
};

const firstPage = Array.from({ length: 50 }, (_, index) => ({
	id: String(5000 + index),
	sellerId: '525',
	relevanceScore: 1 - index / 100
}));
const renderedItems = methods.optimizeImageSearchItems.call(context, firstPage);

assert.strictEqual(renderedItems.length, 50, '50 distinct products from one shop must remain visible');
assert.strictEqual(renderedItems[0].id, '5000', 'items should retain relevance order');
assert.strictEqual(renderedItems[49].id, '5049', 'the last first-page item must not be dropped');

const duplicateWithHigherScore = { id: '5000', sellerId: '525', relevanceScore: 1.5 };
const deduped = methods.optimizeImageSearchItems.call(context, firstPage.concat(duplicateWithHigherScore));
assert.strictEqual(deduped.length, 50, 'only duplicate products should be removed');
assert.strictEqual(deduped[0].relevanceScore, 1.5, 'duplicate product keeps the higher relevance result');

const backendRoundRobinOrder = [
	{ id: 'self-1', sellerId: '10', relevanceScore: 0.99 },
	{ id: 'follow-1', sellerId: '20', relevanceScore: 0.80 },
	{ id: 'self-2', sellerId: '10', relevanceScore: 0.98 },
	{ id: 'follow-2', sellerId: '20', relevanceScore: 0.79 }
];
assert.deepStrictEqual(
	methods.optimizeImageSearchItems.call(context, backendRoundRobinOrder).map((item) => item.id),
	['self-1', 'follow-1', 'self-2', 'follow-2'],
	'frontend deduplication must preserve backend owner round-robin order'
);

const homeSource = fs.readFileSync(path.resolve(__dirname, '..', 'pages/index/index.vue'), 'utf8');
const homeOptimizerStart = homeSource.indexOf('optimizeDynamicImageSearchItems(items)');
const homeOptimizerEnd = homeSource.indexOf('async uploadAndSearchImage', homeOptimizerStart);
const homeOptimizerSource = homeSource.slice(homeOptimizerStart, homeOptimizerEnd);
assert.ok(homeOptimizerStart >= 0 && homeOptimizerEnd > homeOptimizerStart,
	'home image-search optimizer must exist');
assert.ok(!homeOptimizerSource.includes('.sort('),
	'home image-search entry must not globally reorder backend round-robin results');

const dynamicListComponent = loadComponent('components/DynamicList/DynamicList.vue');
const dynamicListMethods = dynamicListComponent.methods;
const emitted = [];
const progressiveContext = {
	progressiveRenderCount: 0,
	progressiveRenderTimer: null,
	$emit(event, payload) { emitted.push({ event, payload }); },
	clearProgressiveRenderTimer: dynamicListMethods.clearProgressiveRenderTimer,
	emitProgressiveRenderComplete: dynamicListMethods.emitProgressiveRenderComplete
};

dynamicListMethods.resetProgressiveRender.call(progressiveContext, firstPage.slice(0, 3));
assert.strictEqual(progressiveContext.progressiveRenderCount, 3, 'short lists render completely in one pass');
assert.deepStrictEqual(emitted[0], {
	event: 'progressive-render-complete',
	payload: { total: 3 }
}, 'list component reports when the first image-search page is fully rendered');

const searchPageSource = fs.readFileSync(path.resolve(__dirname, '..', 'subpages/search/searchPage.vue'), 'utf8');
assert.ok(searchPageSource.includes('@progressive-render-complete="handleImageSearchListRenderComplete"'));
assert.ok(searchPageSource.includes("resultMode !== 'image' || imageSearchListRenderComplete"));
assert.ok(searchPageSource.includes('<ImageSearchCandidateTabs'));
assert.ok(searchPageSource.includes('selectImageSearchCandidate(index'));
assert.ok(searchPageSource.includes('fetchImageSearchCandidate(index, candidate)'));
assert.ok(searchPageSource.includes('candidateId'));

const candidateTabsSource = fs.readFileSync(path.resolve(__dirname, '..', 'components/ImageSearchCandidateTabs/ImageSearchCandidateTabs.vue'), 'utf8');
const candidateTabsDescriptor = compiler.parseComponent(candidateTabsSource);
const candidateTabsCompiled = compiler.compile(candidateTabsDescriptor.template.content);
assert.deepStrictEqual(candidateTabsCompiled.errors, [], 'candidate tabs template must compile cleanly');

console.log('searchPage image-search pagination tests passed');
