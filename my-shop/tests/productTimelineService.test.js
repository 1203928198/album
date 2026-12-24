const assert = require('assert');
const fs = require('fs');
const path = require('path');
const vm = require('vm');
const babel = require('@babel/core');

function loadModule(relativePath, cache = Object.create(null)) {
	const filename = path.resolve(__dirname, '..', relativePath);
	if (cache[filename]) return cache[filename].exports;
	const source = fs.readFileSync(filename, 'utf8');
	const transformed = babel.transformSync(source, {
		filename,
		presets: [require.resolve('@babel/preset-env')],
		sourceType: 'module'
	}).code;
	const module = { exports: {} };
	cache[filename] = module;
	const localRequire = request => {
		if (request.startsWith('@/')) return loadModule(request.slice(2), cache);
		return require(request);
	};
	const runner = vm.runInThisContext(`(function (require, module, exports) { ${transformed}\n })`, {
		filename
	});
	runner(localRequire, module, module.exports);
	return module.exports;
}

const service = loadModule('services/productTimelineService.js');

async function test(name, fn) {
	try {
		await fn();
		console.log(`ok - ${name}`);
	} catch (error) {
		console.error(`not ok - ${name}`);
		throw error;
	}
}

(async () => {
	await test('uses the private owner endpoint and loads on-or-before the clicked date', async () => {
		service.clearProductTimelineCache();
		const requests = [];
		const result = await service.loadProductTimelinePage({
			context: {
				anchorDate: '2026-07-20',
				anchorProductId: '7',
				ownerUserId: '99',
				isOwner: true
			},
			request: async (url, params) => {
				requests.push({ url, params });
				return { data: { products: [{ id: 7, createTime: '2026-07-20T08:00:00' }], total: 1 } };
			}
		});

		assert.strictEqual(requests.length, 1);
		assert.strictEqual(requests[0].url, '/product/user/99');
		assert.strictEqual(requests[0].params.startTime, '2000-01-01');
		assert.strictEqual(requests[0].params.endTime, '2026-07-20');
		assert.strictEqual(requests[0].params.page, 1);
		assert.strictEqual(requests[0].params.size, 20);
		assert.strictEqual(result.products[0].__timelineId, '7');
		assert.strictEqual(result.finished, true);
	});

	await test('uses the public shop endpoint and reuses a short-lived page cache', async () => {
		service.clearProductTimelineCache();
		let requestCount = 0;
		const context = {
			anchorDate: '2026-07-20',
			anchorProductId: '8',
			ownerUserId: '99',
			shopLink: 'demo-shop',
			isOwner: false
		};
		const request = async url => {
			requestCount += 1;
			assert.strictEqual(url, '/public/shop/demo-shop/products');
			return { data: { records: [{ id: 8, publishedAt: '2026-07-20T10:00:00' }], totalCount: 1 } };
		};

		await service.loadProductTimelinePage({ context, request });
		const cached = await service.loadProductTimelinePage({ context, request });
		assert.strictEqual(requestCount, 1);
		assert.strictEqual(cached.fromCache, true);
	});

	console.log('productTimelineService tests passed');
})().catch(error => {
	process.exitCode = 1;
	throw error;
});
