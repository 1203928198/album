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

function createStorage() {
	const values = Object.create(null);
	return {
		getStorageSync(key) { return values[key]; },
		setStorageSync(key, value) { values[key] = value; },
		removeStorageSync(key) { delete values[key]; },
		values
	};
}

const imageSearch = loadModule('utils/imageSearch.js');

function test(name, fn) {
	try {
		fn();
		console.log(`ok - ${name}`);
	} catch (error) {
		console.error(`not ok - ${name}`);
		throw error;
	}
}

test('normalizes image and video selections to the actual uploaded image frame', () => {
	const image = imageSearch.normalizeImageSearchMedia({
		tempFiles: [{ fileType: 'image', tempFilePath: '/tmp/image.jpg' }]
	});
	const video = imageSearch.normalizeImageSearchMedia({
		tempFiles: [{ fileType: 'video', tempFilePath: '/tmp/video.mp4', thumbTempFilePath: '/tmp/frame.jpg' }]
	});

	assert.strictEqual(image.filePath, '/tmp/image.jpg');
	assert.strictEqual(image.mediaType, 'image');
	assert.strictEqual(video.filePath, '/tmp/frame.jpg');
	assert.strictEqual(video.mediaType, 'image');
	assert.strictEqual(video.sourceMediaType, 'video');
	assert.strictEqual(video.usesVideoFrame, true);
});

test('builds stable request fields while preserving shop filters', () => {
	assert.deepStrictEqual(imageSearch.buildImageSearchFormData({
		page: 2,
		size: 50,
		searchScope: 'shop',
		targetUserId: 99,
		category: '7'
	}), {
		page: 2,
		size: 50,
		searchScope: 'shop',
		mediaType: 'image',
		similarityThreshold: 0.7,
		targetUserId: 99,
		category: '7'
	});
});

test('forwards an explicit full-image fast-path without changing auto mode defaults', () => {
	assert.strictEqual(imageSearch.buildImageSearchFormData({ queryVariant: 'full' }).queryVariant, 'full');
	assert.strictEqual(imageSearch.buildImageSearchFormData({}).queryVariant, undefined);
});

test('normalizes alternate list, total, owner and similarity response fields', () => {
	const result = imageSearch.normalizeImageSearchResponse({
		data: JSON.stringify({
			code: 200,
			data: {
				records: [{ productId: 8, sellerId: 5, similarityScore: '0.91' }],
				totalCount: 12
			}
		})
	});

	assert.strictEqual(result.ok, true);
	assert.strictEqual(result.total, 12);
	assert.deepStrictEqual(result.items[0].__imageSearch, {
		productId: '8',
		ownerId: '5',
		similarity: 0.91
	});
});

test('normalizes multiple image candidates and selects each result group independently', () => {
	const result = imageSearch.normalizeImageSearchResponse({
		statusCode: 200,
		data: JSON.stringify({
			code: 200,
			data: {
				items: [{ id: 'fallback' }],
				candidates: [
					{ candidateId: 'coat', imageUrl: '/tmp/coat.jpg', records: [{ productId: 11 }], totalCount: 3 },
					{ regionId: 'skirt', cropUrl: '/tmp/skirt.jpg', products: [{ productId: 22 }, { productId: 23 }] }
				]
			}
		})
	});

	assert.strictEqual(result.candidates.length, 2);
	assert.strictEqual(result.candidates[0].id, 'coat');
	assert.strictEqual(result.candidates[1].imageUrl, '/tmp/skirt.jpg');
	const selected = imageSearch.getImageSearchCandidateSelection(result.candidates, 1, {
		items: result.items,
		total: result.total
	});
	assert.strictEqual(selected.index, 1);
	assert.strictEqual(selected.total, 2);
	assert.strictEqual(selected.usesCandidateItems, true);
	assert.strictEqual(selected.items[0].__imageSearch.productId, '22');
});

test('stores independent candidate results including an explicit empty result', () => {
	const candidates = [
		{ id: 'full', imageUrl: '/tmp/full.jpg' },
		{ id: 'coat', imageUrl: '/tmp/coat.jpg' }
	];
	const withResult = imageSearch.updateImageSearchCandidateResult(
		candidates,
		1,
		[{ productId: 22, relevanceScore: 0.91 }],
		1
	);
	const selected = imageSearch.getImageSearchCandidateSelection(withResult, 1, {
		items: [{ productId: 11 }],
		total: 1
	});
	assert.strictEqual(selected.usesCandidateItems, true);
	assert.strictEqual(selected.items[0].__imageSearch.productId, '22');

	const withEmptyResult = imageSearch.updateImageSearchCandidateResult(withResult, 0, [], 0);
	const emptySelected = imageSearch.getImageSearchCandidateSelection(withEmptyResult, 0, {
		items: [{ productId: 11 }],
		total: 1
	});
	assert.strictEqual(emptySelected.usesCandidateItems, true);
	assert.deepStrictEqual(emptySelected.items, []);
});

test('keeps aggregate products visible when candidates only contain crop metadata', () => {
	const selected = imageSearch.getImageSearchCandidateSelection([
		{ id: 'upper', label: '候选图1', imageUrl: 'data:image/jpeg;base64,abc' },
		{ id: 'lower', label: '候选图2', imageUrl: 'data:image/jpeg;base64,def' }
	], 1, {
		items: [{ id: 91 }, { id: 92 }],
		total: 20
	});
	assert.strictEqual(selected.index, 1);
	assert.strictEqual(selected.usesCandidateItems, false);
	assert.strictEqual(selected.total, 20);
	assert.deepStrictEqual(selected.items, [{ id: 91 }, { id: 92 }]);
});

test('keeps aggregate products after metadata candidates are normalized twice', () => {
	const result = imageSearch.normalizeImageSearchResponse({
		statusCode: 200,
		data: JSON.stringify({
			code: 200,
			data: {
				items: [{ id: 91 }, { id: 92 }],
				total: 50,
				candidates: [
					{ id: 'upper', label: '候选图1', imageUrl: 'data:image/jpeg;base64,abc' },
					{ id: 'lower', label: '候选图2', imageUrl: 'data:image/jpeg;base64,def' }
				]
			}
		})
	});
	assert.strictEqual(result.candidates[0].hasOwnItems, false);

	const selected = imageSearch.getImageSearchCandidateSelection(
		result.candidates,
		0,
		{ items: result.items, total: result.total }
	);
	assert.strictEqual(selected.usesCandidateItems, false);
	assert.strictEqual(selected.total, 50);
	assert.deepStrictEqual(selected.items.map((item) => item.id), [91, 92]);
});

test('falls back to the ordinary result list when the server has no candidates', () => {
	const selected = imageSearch.getImageSearchCandidateSelection([], 0, {
		items: [{ id: 7 }],
		total: 9
	});
	assert.strictEqual(selected.index, -1);
	assert.strictEqual(selected.usesCandidateItems, false);
	assert.strictEqual(selected.total, 9);
	assert.deepStrictEqual(selected.items, [{ id: 7 }]);
});

test('uses a versioned one-shot cache and rejects expired payloads', () => {
	const storage = createStorage();
	const now = 100000;
	assert.strictEqual(imageSearch.writeImageSearchResult({
		items: [{ id: 1 }],
		total: 1,
		formData: { searchScope: 'dynamic' }
	}, { storage, now }), true);

	const payload = imageSearch.readImageSearchResult({ storage, now: now + 1 });
	assert.strictEqual(payload.items[0].id, 1);
	assert.strictEqual(imageSearch.readImageSearchResult({ storage, now: now + 2 }), null);

	imageSearch.writeImageSearchResult({ items: [{ id: 2 }] }, { storage, now });
	assert.strictEqual(imageSearch.readImageSearchResult({
		storage,
		now: now + imageSearch.IMAGE_SEARCH_CACHE_TTL + 1
	}), null);
});

test('treats chooser cancellation as silent and reports timeout distinctly', () => {
	assert.strictEqual(imageSearch.getImageSearchError({ errMsg: 'chooseMedia:fail cancel' }).silent, true);
	assert.deepStrictEqual(imageSearch.getImageSearchError({ errMsg: 'uploadFile:fail timeout' }), {
		code: 'timeout',
		message: '搜索超时，请重试',
		silent: false
	});
});

test('hides gateway html from users while preserving a stable service error', () => {
	const result = imageSearch.normalizeImageSearchResponse({
		statusCode: 502,
		data: '<html><head><title>502 Bad Gateway</title></head></html>'
	});
	assert.strictEqual(result.ok, false);
	assert.deepStrictEqual(imageSearch.getImageSearchResponseError(result), {
		code: 'service_unavailable',
		message: '图片搜索服务暂时不可用，请稍后重试'
	});

	assert.strictEqual(imageSearch.getImageSearchResponseError({
		code: 500,
		message: '图片搜索服务调用失败: 502 Bad Gateway: "<html>server error</html>"'
	}).code, 'service_unavailable');
});

test('retries transient uploads once without retrying successful responses', () => {
	let attempts = 0;
	let successStatus = 0;
	let completeCount = 0;
	const runtime = {
		uploadFile(options) {
			attempts += 1;
			options.success({ statusCode: attempts === 1 ? 503 : 200, data: '{}' });
			return { abort() {} };
		}
	};
	imageSearch.uploadImageSearchWithRetry({
		filePath: '/tmp/query.jpg',
		maxAttempts: 2,
		retryDelay: 0,
		success(response) { successStatus = response.statusCode; },
		complete() { completeCount += 1; }
	}, runtime);

	assert.strictEqual(attempts, 2);
	assert.strictEqual(successStatus, 200);
	assert.strictEqual(completeCount, 1);
});

console.log('imageSearch tests passed');
