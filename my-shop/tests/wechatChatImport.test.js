/**
 * 需求「APP 补齐【从微信聊天选择】图片选项」回归测试。
 *
 * 背景：微信只在小程序里提供 `wx.chooseMessageFile`（选某个会话里的聊天图片），
 * App 端没有任何等价 API。因此 App 采用「借道自家小程序」：
 *   建一次性导入会话（Redis，10 分钟）→ URL Scheme 唤起微信打开小程序导入页
 *   → 用户选聊天图片并上传 → 「确认导入」写回会话 → App 回前台取回文件 → 走既有搜图链路。
 *
 * 本测试不跑构建，按平台剥离 uni-app 条件编译注释（{@code // #ifdef} / {@code // #ifndef}），
 * 断言「App 有、H5 与小程序行为不变」，以及后端契约文件的关键实现点。
 *
 * 运行：node tests/wechatChatImport.test.js
 */
const assert = require('assert');
const fs = require('fs');
const path = require('path');

const ROOT = path.resolve(__dirname, '..');
const BACKEND = path.resolve(ROOT, '..', 'javaitem');

function read(relativePath) {
	return fs.readFileSync(path.join(ROOT, relativePath), 'utf8');
}

function readBackend(relativePath) {
	return fs.readFileSync(path.join(BACKEND, relativePath), 'utf8');
}

/** 按平台剥离条件编译（支持 // 与 <!-- --> 两种写法、A || B、嵌套） */
function compileFor(source, platform) {
	const stack = [];
	return source
		.split(/\r?\n/)
		.filter((line) => {
			const match = line.match(/^\s*(?:\/\/|<!--)\s*#(ifdef|ifndef|endif)(.*)$/);
			const parentKeep = stack.length ? stack[stack.length - 1].keep : true;
			if (!match) return parentKeep;
			const kind = match[1];
			if (kind === 'endif') {
				stack.pop();
				return false;
			}
			const targets = String(match[2] || '')
				.replace(/-->\s*$/, '')
				.replace(/\/\/.*$/, '')
				.trim()
				.toUpperCase()
				.split('||')
				.map((item) => item.trim())
				.filter(Boolean);
			let keep = targets.indexOf(String(platform || '').toUpperCase()) !== -1;
			if (kind === 'ifndef') keep = !keep;
			stack.push({ keep: parentKeep && keep });
			return false;
		})
		.join('\n');
}

/** 去掉 JSON(C) 注释（区分字符串内的 //） */
function stripJsonComments(text) {
	let out = '';
	let inString = false;
	let quote = '';
	for (let i = 0; i < text.length; i++) {
		const ch = text[i];
		if (inString) {
			out += ch;
			if (ch === '\\') {
				out += text[i + 1] || '';
				i++;
				continue;
			}
			if (ch === quote) inString = false;
			continue;
		}
		if (ch === '"' || ch === "'") {
			inString = true;
			quote = ch;
			out += ch;
			continue;
		}
		if (ch === '/' && text[i + 1] === '/') {
			while (i < text.length && text[i] !== '\n') i++;
			out += '\n';
			continue;
		}
		if (ch === '/' && text[i + 1] === '*') {
			i += 2;
			while (i < text.length && !(text[i] === '*' && text[i + 1] === '/')) i++;
			i++;
			continue;
		}
		out += ch;
	}
	return out;
}

function test(name, fn) {
	fn();
	console.log(`  ✓ ${name}`);
}

console.log('需求「APP 补齐从微信聊天选择」回归测试');

const PAGES_JSON = read('pages.json');
const SHEET = read('components/ImageSearchSourceSheet/ImageSearchSourceSheet.vue');
const MULTI = read('utils/imageSearchMulti.js');
const IMPORT_SESSION = read('utils/wxImportSession.js');
const IMPORT_PAGE = read('subpages/importFromChat/importFromChat.vue');
const INDEX_PAGE = read('pages/index/index.vue');
const USER_PAGE = read('subpages/user/ShopPage.vue');
const APP_VUE = read('App.vue');

test('pages.json：导入中转页只在小程序端注册，且三端都是合法 JSON', () => {
	['H5', 'MP-WEIXIN', 'APP-PLUS'].forEach((platform) => {
		const parsed = JSON.parse(stripJsonComments(compileFor(PAGES_JSON, platform)));
		const pack = (parsed.subPackages || []).find((item) => item.root === 'subpages/importFromChat');
		if (platform === 'MP-WEIXIN') {
			assert.ok(pack, '小程序端必须注册 subpages/importFromChat 分包');
			const page = pack.pages.find((item) => item.path === 'importFromChat');
			assert.ok(page, '小程序端必须有 importFromChat 页面');
		} else {
			assert.strictEqual(pack, undefined, platform + ' 产物里不应出现该分包（App 只唤起微信，不打开该页）');
		}
	});
});

test('App 弹窗：三项且第三项文案与小程序逐字一致', () => {
	assert.ok(SHEET.indexOf("text: '拍摄'") !== -1, '必须有「拍摄」');
	assert.ok(SHEET.indexOf("text: '从手机相册选择'") !== -1, '必须有「从手机相册选择」');
	assert.ok(SHEET.indexOf("text: '从微信聊天选择'") !== -1, '必须有「从微信聊天选择」');
	assert.ok(SHEET.indexOf('platformIsApp') !== -1, 'App 端要参与第三项的显示判断');
	// App 编译产物里 platformIsApp 必须为 true
	const appBuild = compileFor(SHEET, 'APP-PLUS');
	assert.ok(/platformIsApp\(\)[\s\S]*isApp = true/.test(appBuild), 'App 产物里 platformIsApp 必须为 true');
	const h5Build = compileFor(SHEET, 'H5');
	assert.ok(!/platformIsApp\(\)[\s\S]*isApp = true/.test(h5Build), 'H5 产物里 platformIsApp 必须为 false');
});

test('选图分流：小程序走 chooseMessageFile，App 走借道小程序的导入器', () => {
	const mp = compileFor(MULTI, 'MP-WEIXIN');
	const app = compileFor(MULTI, 'APP-PLUS');
	const h5 = compileFor(MULTI, 'H5');

	assert.ok(mp.indexOf('runtime.chooseMessageFile') !== -1, '小程序必须仍走原生 chooseMessageFile');
	assert.strictEqual(mp.indexOf('importImageSearchFilesFromWechat'), -1, '小程序不引入 App 导入器');

	assert.ok(app.indexOf('importImageSearchFilesFromWechat') !== -1, 'App 必须引入导入器');
	assert.strictEqual(
		app.indexOf('请在小程序端从微信聊天选择'),
		-1,
		'App 产物里不应再出现"请在小程序端从微信聊天选择"这句旧提示'
	);
	assert.ok(h5.indexOf('请在小程序端从微信聊天选择') !== -1, 'H5 保持原有提示');
	assert.strictEqual(h5.indexOf('importImageSearchFilesFromWechat'), -1, 'H5 不引入 App 导入器');
});

test('App 导入器：会话三接口 + URL Scheme + onShow 唤醒 + 下载成本地文件', () => {
	['/wx/import-session', '/wx/urlScheme', '/consume', 'WX_IMPORT_APP_SHOW', 'plus.runtime.openURL', 'downloadFile']
		.forEach((needle) => {
			assert.ok(IMPORT_SESSION.indexOf(needle) !== -1, 'wxImportSession.js 必须包含: ' + needle);
		});
	// 轮询 + 超时兜底，避免"点了没反应"
	assert.ok(IMPORT_SESSION.indexOf('POLL_INTERVAL_MS') !== -1 && IMPORT_SESSION.indexOf('WAIT_TIMEOUT_MS') !== -1,
		'必须有轮询间隔与等待上限');
});

test('App.vue：仅 App 编译产物里在 onShow 发唤醒事件', () => {
	assert.ok(compileFor(APP_VUE, 'APP-PLUS').indexOf('WX_IMPORT_APP_SHOW') !== -1, 'App 必须发唤醒事件');
	assert.strictEqual(compileFor(APP_VUE, 'MP-WEIXIN').indexOf('WX_IMPORT_APP_SHOW'), -1, '小程序不应包含该事件');
	assert.strictEqual(compileFor(APP_VUE, 'H5').indexOf('WX_IMPORT_APP_SHOW'), -1, 'H5 不应包含该事件');
});

test('首页 / 店铺页：App 分支新增，小程序基准逻辑保持不变', () => {
	[['pages/index/index.vue', INDEX_PAGE], ['subpages/user/ShopPage.vue', USER_PAGE]].forEach(([file, source]) => {
		const app = compileFor(source, 'APP-PLUS');
		const mp = compileFor(source, 'MP-WEIXIN');
		// 用"方法定义"做标识，避免匹配到注释里提到的名字
		assert.ok(app.indexOf('async handleWechatChatImportOnApp(') !== -1, file + ' 的 App 产物必须有借道小程序的方法');
		assert.ok(app.indexOf('importOneImageSearchFileFromWechat') !== -1, file + ' 的 App 产物必须引入单图导入器');
		assert.strictEqual(
			mp.indexOf('async handleWechatChatImportOnApp('),
			-1,
			file + ' 的小程序产物不应含 App 方法'
		);
		assert.ok(mp.indexOf('chooseMessageFile') !== -1, file + ' 的小程序基准逻辑必须保留 chooseMessageFile');
		assert.strictEqual(
			app.indexOf('uni.showToast({ title: \'请在小程序端从微信聊天选择\''),
			-1,
			file + ' 的 App 产物不应再走旧提示'
		);
	});
});

test('小程序导入页：选聊天文件 → 上传 → 确认导入（commit）', () => {
	['chooseMessageFile', '/file/upload', '/wx/import-session/', '/commit', 'session'].forEach((needle) => {
		assert.ok(IMPORT_PAGE.indexOf(needle) !== -1, 'importFromChat.vue 必须包含: ' + needle);
	});
});

test('后端契约：会话三接口 + Redis TTL 一次性消费（无新表）', () => {
	const controller = readBackend('src/main/java/com/example/ht/controller/WxImportSessionController.java');
	['@RequestMapping("/wx/import-session")', 'createSession', 'peekSession', 'consumeSession', 'commit']
		.forEach((needle) => {
			assert.ok(controller.indexOf(needle) !== -1, 'Controller 必须包含: ' + needle);
		});
	const service = readBackend('src/main/java/com/example/ht/wximport/WxImportSessionService.java');
	assert.ok(service.indexOf('SESSION_TTL_SECONDS = 600L') !== -1, '会话有效期必须是 10 分钟');
	const impl = readBackend('src/main/java/com/example/ht/wximport/impl/WxImportSessionServiceImpl.java');
	assert.ok(impl.indexOf('wx:import:session:') !== -1, 'Redis key 前缀必须带 wx: 命名空间');
	assert.ok(impl.indexOf('getAndDelete') !== -1, '取回必须用 GETDEL 原子删除（一次性消费）');
	assert.ok(impl.indexOf('StringRedisTemplate') !== -1, '必须走 Redis，而不是新建表');
});

console.log('全部通过');
