/**
 * 搜图切片条（整件商品 + 细节局部）视图模型的单元测试。
 *
 * 背景（2026-11-02 需求）：
 *   搜索页上传图片后，顶部横向展示「整件商品 + 细节1/2/3」切片，
 *   用户点哪一片就用哪一片发起以图搜图。切片 key 与候选下标的映射
 *   一旦错位，就会出现「点整件商品却高亮细节1」「点细节切到空列表」。
 *
 * 本测试只覆盖纯函数 utils/imageSearchSlices.js，不启动 uni-app。
 * 运行：node tests/imageSearchSlices.test.js
 */
const assert = require('assert');
const fs = require('fs');
const path = require('path');
const vm = require('vm');
const babel = require('@babel/core');

/** 用 Babel 把 ES Module 转成 CommonJS 后在当前上下文执行（与其它 utils 测试口径一致） */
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

const slicesModule = loadModule('utils/imageSearchSlices.js');

function test(name, fn) {
	try {
		fn();
		console.log(`ok - ${name}`);
	} catch (error) {
		console.error(`not ok - ${name}`);
		throw error;
	}
}

test('整件商品固定排第一，细节最多 3 个且使用稳定 key', () => {
	const candidates = [
		{ id: 'full-pick-1', imageUrl: '/tmp/source.jpg', __sliceKind: 'full', __synthetic: true },
		{ id: 'region_10_10_100_100', imageUrl: 'data:image/jpeg;base64,AAA' },
		{ id: 'region_100_100_200_200', imageUrl: 'data:image/jpeg;base64,BBB' },
		{ id: 'region_200_200_300_300', imageUrl: 'data:image/jpeg;base64,CCC' },
		{ id: 'region_300_300_400_400', imageUrl: 'data:image/jpeg;base64,DDD' }
	];
	const slices = slicesModule.buildImageSearchSlices(candidates, { sourceFilePath: '/tmp/source.jpg' });

	assert.strictEqual(slices.length, 4, '整件商品 + 3 个细节');
	assert.deepStrictEqual(slices.map((slice) => slice.label), ['整件商品', '细节1', '细节2', '细节3']);
	assert.strictEqual(slices[0].key, 'full');
	assert.strictEqual(slices[0].candidateIndex, 0);
	assert.strictEqual(slices[1].key, 'detail:region_10_10_100_100');
	assert.strictEqual(slices[3].candidateIndex, 3);
});

test('缓存恢复没有整件候选时，整件片回退原图并标记 candidateIndex=-1', () => {
	const candidates = [
		{ id: 'upper', imageUrl: 'data:image/jpeg;base64,AAA' },
		{ id: 'lower', imageUrl: 'data:image/jpeg;base64,BBB' }
	];
	const slices = slicesModule.buildImageSearchSlices(candidates, { sourceFilePath: '/tmp/cached.jpg' });

	assert.strictEqual(slices[0].key, 'full');
	assert.strictEqual(slices[0].imageUrl, '/tmp/cached.jpg');
	assert.strictEqual(slices[0].candidateIndex, -1);
	assert.strictEqual(slices[1].candidateIndex, 0);
	assert.strictEqual(slices[2].candidateIndex, 1);
});

test('跳过失败候选与重复 id，避免坏切片和无意义重复', () => {
	const candidates = [
		{ id: 'upper', imageUrl: '/tmp/upper.jpg' },
		{ id: 'upper', imageUrl: '/tmp/upper-dup.jpg' },
		{ id: 'lower', imageUrl: '/tmp/lower.jpg', __failed: true },
		{ id: 'sole', imageUrl: '/tmp/sole.jpg' }
	];
	const slices = slicesModule.buildImageSearchSlices(candidates, { sourceFilePath: '/tmp/source.jpg' });

	assert.deepStrictEqual(slices.map((slice) => slice.label), ['整件商品', '细节1', '细节2']);
	assert.strictEqual(slices[1].imageUrl, '/tmp/upper.jpg');
	assert.strictEqual(slices[2].imageUrl, '/tmp/sole.jpg');
});

test('没有原图也没有整件候选时不生成空切片', () => {
	assert.deepStrictEqual(slicesModule.buildImageSearchSlices([], { sourceFilePath: '' }), []);
});

test('当前选中下标能映射到切片 key，边界与脏值回退整件商品', () => {
	const candidates = [
		{ id: 'full-pick-1', __sliceKind: 'full' },
		{ id: 'region_a', imageUrl: 'data:image/jpeg;base64,AAA' }
	];
	assert.strictEqual(slicesModule.resolveActiveImageSearchSliceKey(candidates, 1), 'detail:region_a');
	assert.strictEqual(slicesModule.resolveActiveImageSearchSliceKey(candidates, 0), 'full');
	assert.strictEqual(slicesModule.resolveActiveImageSearchSliceKey(candidates, -1), 'full');
	assert.strictEqual(slicesModule.resolveActiveImageSearchSliceKey(candidates, 99), 'full');
	assert.strictEqual(slicesModule.resolveActiveImageSearchSliceKey(candidates, 'bad'), 'full');
});

console.log('imageSearchSlices tests passed');
