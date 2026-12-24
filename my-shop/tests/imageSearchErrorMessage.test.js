// 「搜图报错文案」专项用例（2026-10-02 需求：超时/上游不可用的文案要能看懂）
//
// 为什么单独一个文件：`imageSearch.test.js` 里有一条既有失败用例
// （`similarityThreshold` 期望数字 0.7、代码返回字符串 '0.7'，属 2026-07-24 他人提交，
//  与本轮改动无关，按约定不去改它），而该文件的 runner 在第一条失败断言处就 throw，
//  会把后面的用例一并跳过。放到独立文件里，这里的用例才能真实跑起来。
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

test('keeps the accurate server message for business errors instead of masking it as service-unavailable', () => {
	// Java 的业务错误是 HTTP 200 + body 里的 code/message（GlobalExceptionHandler → Result.error）。
	// 超时必须显示「搜索超时，请重试」——这是用户唯一能据此判断"只是慢、可以重试"的线索。
	const timeout = imageSearch.normalizeImageSearchResponse({
		statusCode: 200,
		data: JSON.stringify({ success: false, code: 504, message: '搜索超时，请重试' })
	});
	assert.strictEqual(timeout.ok, false);
	assert.deepStrictEqual(imageSearch.getImageSearchResponseError(timeout), {
		code: 'server_response',
		message: '搜索超时，请重试'
	});

	// Java 自己给的"上游不可用"文案同样原样保留（服务端比前端更清楚发生了什么）
	assert.deepStrictEqual(imageSearch.getImageSearchResponseError({
		httpStatus: 200,
		code: 503,
		message: '图片搜索服务暂时不可用，请稍后重试'
	}), { code: 'server_response', message: '图片搜索服务暂时不可用，请稍后重试' });

	// 上游英文/技术文案不许透给用户 → 落到"服务不可用"兜底
	assert.deepStrictEqual(imageSearch.getImageSearchResponseError({
		httpStatus: 200,
		code: 502,
		message: 'canonical search is not enabled'
	}), { code: 'service_unavailable', message: '图片搜索服务暂时不可用，请稍后重试' });

	// 没有真实 HTTP 状态码时（部分运行时不回 statusCode），业务码 5xx 同样兜底
	assert.deepStrictEqual(imageSearch.getImageSearchResponseError({
		code: 502,
		message: 'canonical search is not enabled'
	}), { code: 'service_unavailable', message: '图片搜索服务暂时不可用，请稍后重试' });

	// 业务码是 5xx 但没有任何可展示文案时，兜底不变
	assert.deepStrictEqual(imageSearch.getImageSearchResponseError({
		httpStatus: 200,
		code: 504,
		message: ''
	}), { code: 'service_unavailable', message: '图片搜索服务暂时不可用，请稍后重试' });
});

test('still hides a real gateway failure (HTTP 5xx) even if a Chinese message is present', () => {
	// 真正的网关错误（nginx/CDN 返回 5xx）：文案一律兜底，避免把上游细节暴露给用户
	assert.deepStrictEqual(imageSearch.getImageSearchResponseError({
		httpStatus: 504,
		code: 504,
		message: '图片搜索服务暂时不可用，请稍后重试'
	}), { code: 'service_unavailable', message: '图片搜索服务暂时不可用，请稍后重试' });
});

console.log('imageSearchErrorMessage tests passed');
