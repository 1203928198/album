/**
 * 搜图历史（utils/imageSearchHistory.js）回归测试。
 *
 * 覆盖这次新增能力的关键口径：
 *   1) 未登录 / 半登录（有 id 无 token）不写、不读，避免把上一个账号的搜图历史串给当前用户；
 *   2) 按添加顺序排列（新图追加在末尾，重搜老图原地不动）、同一张图只保留一条；
 *   3) 条数上限 20、超过 30 天自动淘汰；
 *   4) 删除单条、相机页 → 结果页的"待处理图片"交接（consume 语义，只消费一次）。
 *
 * 运行：node tests/imageSearchHistory.test.js
 */
const assert = require('assert');
const fs = require('fs');
const path = require('path');
const vm = require('vm');
const babel = require('@babel/core');

/**
 * 加载业务模块（ESM → CJS），与 tests/imageSearch.test.js 使用同一套加载方式。
 *
 * @param {String} relativePath 相对仓库根目录的路径
 * @returns {Object} 模块导出
 */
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

/**
 * 造一个最小可用的 uni 存储环境。
 * `nowRef.value` 用来模拟"时间流逝"，便于验证 30 天过期淘汰。
 */
function createUniMock() {
	const values = Object.create(null);
	const savedFiles = [];
	return {
		values,
		savedFiles,
		getStorageSync(key) {
			return values[key];
		},
		setStorageSync(key, value) {
			values[key] = value;
		},
		removeStorageSync(key) {
			delete values[key];
		},
		// saveFile：模拟"临时路径 → 持久路径"，同时记下入参便于断言只压一次路径
		saveFile(options) {
			savedFiles.push(options.tempFilePath);
			options.success({ savedFilePath: 'uniapp_save/' + String(options.tempFilePath).split('/').pop() });
		}
	};
}

const history = loadModule('utils/imageSearchHistory.js');
const DAY = 24 * 60 * 60 * 1000;

let uniMock = createUniMock();
global.uni = uniMock;

function login(id = '1001', token = 'token-a') {
	uniMock.setStorageSync('id', id);
	uniMock.setStorageSync('token', token);
}

function logout() {
	uniMock.removeStorageSync('id');
	uniMock.removeStorageSync('token');
}

function test(name, fn) {
	try {
		fn();
		console.log(`ok - ${name}`);
	} catch (error) {
		console.error(`not ok - ${name}`);
		throw error;
	}
}

async function testAsync(name, fn) {
	try {
		await fn();
		console.log(`ok - ${name}`);
	} catch (error) {
		console.error(`not ok - ${name}`);
		throw error;
	}
}

(async () => {
	await testAsync('未登录时不写历史（没有"账号历史"的概念）', async () => {
		uniMock = createUniMock();
		global.uni = uniMock;
		const result = await history.recordImageSearchHistory({ filePath: '/tmp/a.jpg' });
		assert.strictEqual(result.ok, false);
		assert.strictEqual(result.reason, 'no-account');
	});

	await testAsync('半登录（有 id 无 token）同样不写、不读', async () => {
		uniMock = createUniMock();
		global.uni = uniMock;
		uniMock.setStorageSync('id', '1001');
		const result = await history.recordImageSearchHistory({ filePath: '/tmp/a.jpg' });
		assert.strictEqual(result.ok, false);
		assert.deepStrictEqual(history.readImageSearchHistory(), []);
	});

	await testAsync('写入后按添加顺序排列（新图追加在末尾），且图片已被 saveFile 持久化', async () => {
		uniMock = createUniMock();
		global.uni = uniMock;
		login();
		const first = await history.recordImageSearchHistory({ filePath: '/tmp/first.jpg' });
		const second = await history.recordImageSearchHistory({ filePath: '/tmp/second.jpg' });
		assert.strictEqual(first.ok, true);
		assert.strictEqual(second.ok, true);
		const list = history.readImageSearchHistory();
		assert.strictEqual(list.length, 2, '两条记录都应该在');
		// 2026-11-02：改为"按添加顺序"，新图追加在末尾，不再把已选图片顶到第一位
		assert.ok(list[0].filePath.endsWith('first.jpg'), '先选的图保持原位置');
		assert.ok(list[1].filePath.endsWith('second.jpg'), '后选的图追加在末尾');
		// 持久路径必须落在 uniapp_save 下（说明确实做了 saveFile，而不是直接存临时路径）
		assert.ok(list[1].filePath.indexOf('uniapp_save/') === 0);
	});

	await testAsync('同一张图重复搜只保留一条（去重）', async () => {
		uniMock = createUniMock();
		global.uni = uniMock;
		login();
		await history.recordImageSearchHistory({ filePath: '/tmp/same.jpg' });
		await history.recordImageSearchHistory({ filePath: '/tmp/other.jpg' });
		await history.recordImageSearchHistory({ filePath: '/tmp/same.jpg' });
		const list = history.readImageSearchHistory();
		assert.strictEqual(list.length, 2, '同一个文件不应出现两条记录');
		// 2026-11-02：重搜老图不再挪到最前，位置保持第一次添加时的位置
		assert.ok(list[0].filePath.endsWith('same.jpg'), '重新搜过的图原地保留（不被打乱位置）');
	});

	await testAsync('条数上限 20：超出后淘汰最旧的', async () => {
		uniMock = createUniMock();
		global.uni = uniMock;
		login();
		for (let index = 0; index < 25; index += 1) {
			const createdAt = Date.now() - (25 - index) * 1000;
			// 直接构造记录，避免 25 次 saveFile 都被记成同一个文件名
			const list = history.readImageSearchHistory({ now: createdAt });
			list.unshift({
				id: 'id-' + index,
				filePath: 'uniapp_save/file-' + index + '.jpg',
				mediaType: 'image',
				keyword: '',
				entry: 'test',
				createdAt
			});
			history.writeImageSearchHistory(list);
		}
		const list = history.readImageSearchHistory();
		assert.strictEqual(list.length, history.IMAGE_SEARCH_HISTORY_MAX_ITEMS);
		assert.ok(list[0].filePath.endsWith('file-24.jpg'), '最新一条保留');
		assert.ok(list.every((item) => !item.filePath.endsWith('file-0.jpg')), '最早的记录被淘汰');
	});

	test('超过 30 天的记录读取时被淘汰', () => {
		uniMock = createUniMock();
		global.uni = uniMock;
		login();
		const now = Date.now();
		uniMock.setStorageSync(history.getImageSearchHistoryStorageKey(), [
			{ id: 'fresh', filePath: 'uniapp_save/fresh.jpg', createdAt: now - 1 * DAY },
			{ id: 'stale', filePath: 'uniapp_save/stale.jpg', createdAt: now - 31 * DAY }
		]);
		const list = history.readImageSearchHistory({ now });
		assert.strictEqual(list.length, 1);
		assert.strictEqual(list[0].id, 'fresh');
	});

	test('账号隔离：换账号读不到别人的历史，换回来仍能看到自己的', () => {
		uniMock = createUniMock();
		global.uni = uniMock;
		login('1001', 'token-a');
		history.writeImageSearchHistory([{ id: 'a', filePath: 'uniapp_save/a.jpg', createdAt: Date.now() }]);
		login('2002', 'token-b');
		assert.deepStrictEqual(history.readImageSearchHistory(), [], '不能把 A 账号的历史显示给 B 账号');
		login('1001', 'token-a');
		assert.strictEqual(history.readImageSearchHistory().length, 1, 'A 账号自己的历史不能被 B 账号的登录行为清掉');
	});

	test('删除单条历史只影响目标记录', () => {
		uniMock = createUniMock();
		global.uni = uniMock;
		login();
		history.writeImageSearchHistory([
			{ id: 'keep', filePath: 'uniapp_save/keep.jpg', createdAt: Date.now() },
			{ id: 'drop', filePath: 'uniapp_save/drop.jpg', createdAt: Date.now() - 1000 }
		]);
		const rest = history.removeImageSearchHistory('drop');
		assert.strictEqual(rest.length, 1);
		assert.strictEqual(rest[0].id, 'keep');
	});

	test('相机页 → 结果页的待处理图片：只能被消费一次', () => {
		uniMock = createUniMock();
		global.uni = uniMock;
		assert.strictEqual(history.setPendingImageSearchCapture({ filePath: '/tmp/shot.jpg', entry: 'camera-page' }), true);
		const first = history.consumePendingImageSearchCapture();
		assert.ok(first && first.filePath === '/tmp/shot.jpg', '首次消费应拿到图片');
		assert.strictEqual(history.consumePendingImageSearchCapture(), null, '再次消费必须为空，避免返回页面时重复搜图');
	});

	test('过期的待处理图片不会被消费（防止异常退出的残留数据触发搜图）', () => {
		uniMock = createUniMock();
		global.uni = uniMock;
		uniMock.setStorageSync(history.IMAGE_SEARCH_PENDING_CAPTURE_KEY, {
			filePath: '/tmp/old.jpg',
			entry: 'camera-page',
			createdAt: Date.now() - 10 * 60 * 1000
		});
		assert.strictEqual(history.consumePendingImageSearchCapture(), null);
	});

	logout();
	global.uni = undefined;
	console.log('imageSearchHistory: all assertions passed');
})().catch((error) => {
	console.error(error);
	process.exit(1);
});
