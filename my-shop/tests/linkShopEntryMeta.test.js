/**
 * 链接店铺 H5 标题（甲方 2026-09-23「H5 打开显示标题不是配的链接标题」）回归测试。
 *
 * 覆盖 utils/linkShopEntryMeta.js 的取值优先级：
 *   ① 客户打开的后缀上商家自填的值（后端 requestedLink*）
 *   ② 当前后缀这一次响应里的生效值（＝原行为，商家没配就是管理端默认值）
 *   ③ 店铺名兜底（只有 ① ② 都没有时才用）
 * 以及"跳转后不许用管理端默认值顶掉当前后缀商家真配的值""兜底不许覆盖已有配置"两条护栏。
 *
 * 线上取证（2026-09-23 只读）：
 *   GET /public/shop/rexkghy8 → linkTitle=你好（该后缀商家自填值）
 *   但 H5 最终 document.title = 平台设置1（管理端默认标题）→ 本用例锁死修复后的期望：你好。
 *
 * 运行：node tests/linkShopEntryMeta.test.js
 */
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

const {
	rememberLinkShopEntryMeta,
	getLinkShopEntryMeta,
	clearLinkShopEntryMeta,
	resolveLinkShopSeo
} = loadModule('utils/linkShopEntryMeta.js');

/** 线上 /public/shop/{后缀} 的真实形状（节选） */
function homeOf(link, linkTitle, extra = {}) {
	return {
		shopName: '微信用户的店铺',
		shopLink: link,
		linkTitle,
		linkIcon: 'https://q.wwyxc.xyz/api/files/images/shop-link/icon.jpg',
		linkKeywords: '平台设置2',
		linkDescription: '平台设置3',
		...extra
	};
}

/** 新后端响应：带 requestedLink* + 版本标记（null 字段会被 Jackson non_null 省略） */
function newBackendHome(link, effectiveTitle, requested) {
	return homeOf(link, effectiveTitle, {
		requestedLinkMetaProvided: true,
		...requested
	});
}

function resetEntry() {
	clearLinkShopEntryMeta();
	assert.strictEqual(getLinkShopEntryMeta(), null, '清空后应无入口记录');
}

function test(name, fn) {
	fn();
	console.log(`  ✓ ${name}`);
}

console.log('linkShopEntryMeta 测试');

test('同后缀进店（无跳转）：用响应自身的生效值，不受入口记录影响', () => {
	resetEntry();
	const home = newBackendHome('a31485i8', '你好', { requestedLinkTitle: '你好' });
	// 没有入口记录 → 用响应
	const seo1 = resolveLinkShopSeo(home, null);
	assert.strictEqual(seo1.title, '你好');
	assert.strictEqual(seo1.usedEntry, false);
	// 入口记录就是同一个后缀（记录后没有跳转，响应是同一个接口）→ 仍用响应
	rememberLinkShopEntryMeta('a31485i8', home);
	const seo2 = resolveLinkShopSeo(home, getLinkShopEntryMeta());
	assert.strictEqual(seo2.title, '你好');
	assert.strictEqual(seo2.usedEntry, false);
});

test('甲方反馈的线上场景：/rexkghy8 配了「你好」，跳转后必须仍然是「你好」（不是管理端默认值）', () => {
	resetEntry();
	// 1) 客户打开 /rexkghy8：响应里 linkTitle 已是该后缀商家自填值「你好」
	const entryHome = newBackendHome('uv4f782y', '你好', { requestedLinkTitle: '你好' });
	// 后端返回的 shopLink 是店铺当前后缀 uv4f782y → 前端即将跳转，跳转前记录入口后缀
	rememberLinkShopEntryMeta('rexkghy8', entryHome);
	assert.strictEqual(getLinkShopEntryMeta().link, 'rexkghy8');

	// 2) 跳转后页面按当前后缀 uv4f782y 重新取数：该后缀商家没自填 → 生效值＝管理端默认值「平台设置1」
	const afterRedirect = newBackendHome('uv4f782y', '平台设置1', {});
	const seo = resolveLinkShopSeo(afterRedirect, getLinkShopEntryMeta());
	assert.strictEqual(seo.title, '你好', '必须用客户打开的后缀上配的链接标题');
	assert.strictEqual(seo.keywords, '平台设置2');
	assert.strictEqual(seo.description, '平台设置3');
	assert.strictEqual(seo.source.title, 'entry-merchant');
	assert.strictEqual(seo.usedEntry, true);
});

test('护栏：入口后缀商家没自填时，不能用管理端默认值顶掉当前后缀上商家真配的值', () => {
	resetEntry();
	// 入口后缀只有图标、没配标题（新后端：requestedLinkTitle 缺省 = 商家没填）
	const entryHome = newBackendHome('hkrxfy75', '平台设置1', {
		requestedLinkIcon: 'https://q.wwyxc.xyz/api/files/images/shop-link/icon.jpg'
	});
	rememberLinkShopEntryMeta('hkrxfy75', entryHome);
	// 当前后缀商家真配了「11」
	const afterRedirect = newBackendHome('o5csyo6u', '11', { requestedLinkTitle: '11' });
	const seo = resolveLinkShopSeo(afterRedirect, getLinkShopEntryMeta());
	assert.strictEqual(seo.title, '11');
	assert.strictEqual(seo.source.title, 'home');
});

test('老后端（无 requestedLink* 字段）：退化为用入口后缀的生效值，仍然是「你好」', () => {
	resetEntry();
	const entryHome = homeOf('uv4f782y', '你好'); // 不带 requestedLinkMetaProvided
	rememberLinkShopEntryMeta('rexkghy8', entryHome);
	assert.strictEqual(getLinkShopEntryMeta().merchantProvided, false);
	const afterRedirect = homeOf('uv4f782y', '平台设置1');
	const seo = resolveLinkShopSeo(afterRedirect, getLinkShopEntryMeta());
	assert.strictEqual(seo.title, '你好');
	assert.strictEqual(seo.source.title, 'entry-effective');
});

test('兜底链路：入口与当前后缀都没有任何配置时，返回空串（由调用方接店铺名/昵称兜底）', () => {
	resetEntry();
	const entryHome = newBackendHome('hkrxfy75', '', {});
	rememberLinkShopEntryMeta('hkrxfy75', entryHome);
	const afterRedirect = newBackendHome('uv4f782y', '', {});
	const seo = resolveLinkShopSeo(afterRedirect, getLinkShopEntryMeta());
	assert.strictEqual(seo.title, '');
	assert.strictEqual(seo.source.title, 'none');
});

test('一次访问多次跳转：保留最外层入口后缀的记录', () => {
	resetEntry();
	rememberLinkShopEntryMeta('rexkghy8', newBackendHome('uv4f782y', '你好', { requestedLinkTitle: '你好' }));
	// 中间后缀又发生一次跳转，不能把入口后缀的记录覆盖掉
	rememberLinkShopEntryMeta('uv4f782y', newBackendHome('o5csyo6u', '11', { requestedLinkTitle: '11' }));
	assert.strictEqual(getLinkShopEntryMeta().link, 'rexkghy8');
	assert.strictEqual(getLinkShopEntryMeta().merchant.title, '你好');
});

test('记录过期 / 结构不对 → 按"没有记录"处理（用响应自身）', () => {
	resetEntry();
	const record = rememberLinkShopEntryMeta('rexkghy8', newBackendHome('uv4f782y', '你好', { requestedLinkTitle: '你好' }));
	assert.ok(record);
	// 直接改内存里的 ts 不容易，这里只校验非法记录分支
	assert.strictEqual(resolveLinkShopSeo(newBackendHome('uv4f782y', '平台设置1', {}), { link: '' }).title, '平台设置1');
	assert.strictEqual(resolveLinkShopSeo(newBackendHome('uv4f782y', '平台设置1', {}), { link: 'rexkghy8', ts: 1 }).title, '平台设置1');
});

console.log('全部通过');
