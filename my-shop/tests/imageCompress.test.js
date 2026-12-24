const assert = require('assert');
const fs = require('fs');
const path = require('path');
const vm = require('vm');
const babel = require('@babel/core');

const projectRoot = path.resolve(__dirname, '..');
const moduleCache = new Map();

function loadModule(modulePath, parentDirectory = projectRoot) {
	const filename = path.resolve(parentDirectory, modulePath);
	if (moduleCache.has(filename)) return moduleCache.get(filename).exports;
	const source = fs.readFileSync(filename, 'utf8');
	const transformed = babel.transformSync(source, {
		filename,
		presets: [require.resolve('@babel/preset-env')],
		sourceType: 'module'
	}).code;
	const module = { exports: {} };
	moduleCache.set(filename, module);
	const localRequire = (request) => {
		if (request.startsWith('.')) {
			const resolvedPath = path.extname(request) ? request : `${request}.js`;
			return loadModule(resolvedPath, path.dirname(filename));
		}
		return require(request);
	};
	const runner = vm.runInThisContext(`(function (require, module, exports) { ${transformed}\n })`, { filename });
	runner(localRequire, module, module.exports);
	return module.exports;
}

async function run() {
	const imageCompress = loadModule('utils/imageCompress.js');
	const compressionConfig = loadModule('config/imageCompression.js');
	const originalWarn = console.warn;
	const warnings = [];
	console.warn = (...args) => warnings.push(args);

	try {
		let uploadCompressOptions = null;
		global.uni = {
			getFileSystemManager() {
				return {
					getFileInfo({ success }) { success({ size: 3 * 1024 * 1024 }); }
				};
			},
			compressImage(options) {
				uploadCompressOptions = options;
				options.success({ tempFilePath: '/tmp/compressed.jpg' });
			}
		};
		assert.strictEqual(
			await imageCompress.compressImageForUpload('/tmp/source.jpg'),
			'/tmp/compressed.jpg'
		);
		assert.strictEqual(
			uploadCompressOptions.quality,
			compressionConfig.IMAGE_UPLOAD_COMPRESSION_CONFIG.qualityLarge,
			'large images must use the configured large-image quality'
		);

		global.uni = {
			getFileSystemManager() {
				return { getFileInfo() {} };
			},
			compressImage() {}
		};
		const startedAt = Date.now();
		const timeoutEvents = [];
		assert.strictEqual(
			await imageCompress.compressImageForUpload('/tmp/source.jpg', {
				fileInfoTimeout: 10,
				compressTimeout: 10,
				onFallback: (event) => timeoutEvents.push(event),
			}),
			'/tmp/source.jpg'
		);
		assert.ok(Date.now() - startedAt < 200, 'native callback timeout must fall back promptly');
		assert.deepStrictEqual(
			timeoutEvents.map((event) => event.stage),
			['file_info', 'compress'],
			'timeout fallback must emit observable events for both stages'
		);
		assert.ok(timeoutEvents.every((event) => event.errorCode === 'timeout'));

		let fileInfoCalls = 0;
		let searchCompressOptions = null;
		global.uni = {
			getFileSystemManager() {
				return {
					getFileInfo() { fileInfoCalls += 1; }
				};
			},
			compressImage(options) {
				searchCompressOptions = options;
				options.success({ tempFilePath: '/tmp/search-compressed.jpg' });
			}
		};
		assert.strictEqual(
			await imageCompress.compressImageForSearch('/tmp/search-source.jpg'),
			'/tmp/search-compressed.jpg'
		);
		assert.strictEqual(fileInfoCalls, 0, 'image search compression must not wait for file info');
		assert.strictEqual(searchCompressOptions.quality, compressionConfig.IMAGE_SEARCH_COMPRESSION_CONFIG.qualitySmall);
		assert.strictEqual(searchCompressOptions.compressedWidth, compressionConfig.IMAGE_SEARCH_COMPRESSION_CONFIG.compressedWidth);

		let unsupportedCompressCalls = 0;
		global.uni = {
			compressImage() { unsupportedCompressCalls += 1; }
		};
		assert.strictEqual(
			await imageCompress.compressImageForSearch('/tmp/source.webp'),
			'/tmp/source.webp'
		);
		assert.strictEqual(unsupportedCompressCalls, 0, 'unsupported formats must bypass compression');

		const failureEvents = [];
		global.uni = {
			compressImage({ fail }) { fail({ errCode: 1001, errMsg: 'compress failed /private/source.png' }); }
		};
		assert.strictEqual(
			await imageCompress.compressImageForSearch('/private/source.png', {
				onFallback: (event) => failureEvents.push(event),
			}),
			'/private/source.png'
		);
		assert.strictEqual(failureEvents.length, 1);
		assert.deepStrictEqual(
			{
				stage: failureEvents[0].stage,
				errorCode: failureEvents[0].errorCode,
				fileType: failureEvents[0].fileType,
			},
			{ stage: 'compress', errorCode: '1001', fileType: 'png' }
		);
		assert.ok(!JSON.stringify(failureEvents[0]).includes('/private/source.png'), 'fallback event must not expose the local file path');

		global.uni = {
			compressImage() { throw new TypeError('native bridge unavailable'); }
		};
		assert.strictEqual(
			await imageCompress.compressImageForSearch('/tmp/source.jpg'),
			'/tmp/source.jpg'
		);
		assert.strictEqual(warnings.length, 1, 'unexpected native errors must be logged when no reporter is provided');
		assert.strictEqual(warnings[0][0], '[image-compress]');
		assert.strictEqual(warnings[0][1].errorCode, 'unavailable');

		let customCompressOptions = null;
		global.uni = {
			compressImage(options) {
				customCompressOptions = options;
				options.success({ tempFilePath: '/tmp/custom.jpg' });
			}
		};
		assert.strictEqual(
			await imageCompress.compressImageForSearch('/tmp/source.jpg?version=1', {
				qualitySmall: 80,
				compressedWidth: 720,
			}),
			'/tmp/custom.jpg'
		);
		assert.strictEqual(customCompressOptions.quality, 80);
		assert.strictEqual(customCompressOptions.compressedWidth, 720);

		assert.strictEqual(await imageCompress.compressImageForSearch(''), '');
	} finally {
		console.warn = originalWarn;
		delete global.uni;
	}

	console.log('imageCompress tests passed');
}

run().catch((error) => {
	delete global.uni;
	console.error(error);
	process.exitCode = 1;
});
