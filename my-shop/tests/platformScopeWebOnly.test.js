/**
 * 「只改 Web，小程序 & APP 不受影响」回归测试（需求三-9 那批 5 个 Bug）。
 *
 * 背景：需求文档把「链接店铺时间组跳转错误 / 聊天按钮展示异常 / 置顶商品 web 展示异常 /
 * 页面打开闪现两套界面 / 列表头部复用店铺装修头部样式」归在外链 Web 店铺（浏览器访问）名下，
 * 甲方明确要求"仅改动 Web，小程序 & APP 不受影响"。而这批修复原本改在多端共用的页面/组件上，
 * 因此 2026-10-29 做了平台收窄：H5 保留修复口径，小程序 / APP 回到修复前的原实现。
 *
 * 本测试不跑构建，而是按平台剥离 uni-app 的条件编译注释（#ifdef / #ifndef / #endif，支持
 * A || B 与嵌套），得到"该平台编译后的源码"，再断言：
 *   1) H5 产物里必须有这批修复（公开置顶接口 / 同店校验口径）；
 *   2) 小程序与 APP 产物里必须没有它们（＝回到改动前）；
 *   3) pages.json 剥离后必须仍是合法 JSON（条件编译写错会让三端起不来）。
 *
 * 【2026-10-30 变更】子项「列表头部复用店铺装修头部样式」已按甲方要求整体撤回
 * （先还原、先不做）：宝贝列表页不再自绘导航栏、不再复用店铺装修门头，
 * 主包组件副本 components/ShopDecorateHeader/ 已删除。
 * 对应断言因此由"H5 有、端上没有"改为"三端都没有"，避免后续有人把这段代码加回来。
 *
 * 运行：node tests/platformScopeWebOnly.test.js
 */
const assert = require('assert');
const fs = require('fs');
const path = require('path');

const ROOT = path.resolve(__dirname, '..');

/** 读取仓库内文件 */
function read(relativePath) {
	return fs.readFileSync(path.join(ROOT, relativePath), 'utf8');
}

/**
 * 按平台剥离 uni-app 条件编译注释，模拟"该平台的编译产物"。
 *
 * 支持的指令写法：`// #ifdef H5`、`// #ifndef APP-PLUS`、`// #endif`，
 * 以及 HTML 注释形式 `<!-- #ifdef H5 -->`（模板里用）；支持 `A || B` 与嵌套。
 * 未命中平台的整块内容（含块内注释）一并丢弃。
 *
 * @param {String} source 源码
 * @param {String} platform 平台标识，如 'H5' / 'MP-WEIXIN' / 'APP-PLUS'
 * @returns {String} 该平台编译后剩下的源码
 */
function compileFor(source, platform) {
	const stack = [];
	return source
		.split(/\r?\n/)
		.filter((line) => {
			// 先认指令行，再把「HTML 注释的收尾 -->」剥掉：
			// 直接用一个字符类会把 `]]>`/`-->` 里的连字符当成平台名的一部分（如 `H5 --`），
			// 导致 H5 分支被误判为不匹配。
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

/**
 * 去掉 JSON(C) 里的注释（pages.json 允许 // 与 /* *\/，且字符串里可能含 https:// 这样的 //，
 * 因此必须按字符扫描、区分是否在字符串内，不能简单正则替换）。
 *
 * @param {String} text 源码
 * @returns {String} 去注释后的文本
 */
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

/**
 * 取某个方法/函数的完整源码片段。
 *
 * 用"从方法名后第一个 `{` 开始数花括号、配平即结束"的方式截取（不能用"找第一个 `}`"，
 * 因为方法体里还有 if/对象字面量的花括号，会提前截断）。
 *
 * @param {String} source 源码
 * @param {String} marker 例如 'clickLevel2Item(item) {'
 * @returns {String} 方法源码（含首尾花括号）
 */
function extractBlock(source, marker) {
	const start = source.indexOf(marker);
	assert.ok(start > -1, '源码里找不到: ' + marker);
	const openIndex = source.indexOf('{', start);
	let depth = 0;
	for (let i = openIndex; i < source.length; i++) {
		const ch = source[i];
		if (ch === '{') depth++;
		else if (ch === '}') {
			depth--;
			if (depth === 0) return source.slice(start, i + 1);
		}
	}
	return source.slice(start);
}

function test(name, fn) {
	fn();
	console.log(`  ✓ ${name}`);
}

console.log('平台范围（仅 Web）回归测试');

const PAGES_JSON = read('pages.json');
const PRODUCT_LIST = read('subpages/productList/productList.vue');
const SHOP_PRODUCT_LIST = read('subpages/user/components/ProductList/ProductList.vue');
const CATEGORY = read('subpages/user/components/Category.vue');
const USER = read('subpages/user/ShopPage.vue');
const DATE_PRODUCTS = read('subpages/user/dateProducts.vue');

test('pages.json：剥离条件编译后各端都必须是合法 JSON', () => {
	['H5', 'MP-WEIXIN', 'APP-PLUS'].forEach((platform) => {
		const compiled = stripJsonComments(compileFor(PAGES_JSON, platform));
		assert.doesNotThrow(
			() => JSON.parse(compiled),
			platform + ' 的 pages.json 解析失败（条件编译/逗号写错）'
		);
	});
});

test('pages.json：宝贝列表页三端都用原生导航栏（自绘导航栏方案已撤回）', () => {
	// 【2026-10-30 还原】子项「列表头部复用店铺装修头部样式」按甲方要求撤回，
	// 宝贝列表页不再自绘导航栏，因此三端都不应出现 navigationStyle: custom；
	// 同时守住标题，避免还原过程中把「宝贝」丢掉。
	function productListStyle(platform) {
		const parsed = JSON.parse(stripJsonComments(compileFor(PAGES_JSON, platform)));
		const pack = (parsed.subPackages || []).find((item) => item.root === 'subpages/productList');
		assert.ok(pack, platform + ' 缺少 subpages/productList 分包');
		const page = pack.pages.find((item) => item.path === 'productList');
		assert.ok(page, platform + ' 缺少 productList 页面');
		return page.style || {};
	}
	['H5', 'MP-WEIXIN', 'APP-PLUS'].forEach((platform) => {
		assert.notStrictEqual(
			productListStyle(platform).navigationStyle,
			'custom',
			platform + ' 不应用自绘导航栏（该子项已还原）'
		);
		assert.strictEqual(
			productListStyle(platform).navigationBarTitleText,
			'宝贝',
			platform + ' 标题必须保持「宝贝」'
		);
	});
});

test('宝贝列表页：三端都不再有自绘导航栏 / 装修门头 / 门头请求', () => {
	// 【2026-10-30 还原】该子项撤回后，原先"H5 有、端上没有"的这几处标记应三端彻底消失。
	// 标记一律取模板/脚本/样式里的真实片段，不匹配还原说明注释里出现的同名文字
	//（注释里仍会提到 .page-navbar / ShopDecorateView / loadShopDecorate 以便日后重启）。
	const rawNeedles = [
		'<view class="page-navbar" :style="navbarStyle">',
		'<view v-else class="page-navbar-placeholder"',
		'<ShopDecorateView',
		'this.loadShopDecorate()',
		'import ShopDecorateView',
		// 样式块里的选择器也要删干净，避免留下永不命中的死样式
		'.page-navbar {',
		'.shop-decorate-header {'
	];
	['H5', 'MP-WEIXIN', 'APP-PLUS'].forEach((platform) => {
		const compiled = compileFor(PRODUCT_LIST, platform);
		rawNeedles.forEach((needle) => {
			assert.strictEqual(
				compiled.indexOf(needle),
				-1,
				platform + ' 产物不应包含: ' + needle
			);
		});
	});
	// 当初为绕开"微信禁止跨分包引用组件"而复制到主包的副本也应删除
	assert.strictEqual(
		fs.existsSync(path.join(ROOT, 'components/ShopDecorateHeader/ShopDecorateHeader.vue')),
		false,
		'components/ShopDecorateHeader/ShopDecorateHeader.vue 应已删除'
	);
});

test('时间组跳转 shopLink 口径：H5 用同店校验，端上回到改动前口径', () => {
	const methodBody = (platform) =>
		extractBlock(compileFor(SHOP_PRODUCT_LIST, platform), 'resolveDateJumpShopLink() {');
	const h5Body = methodBody('H5');
	assert.ok(h5Body.indexOf('getOwnerShareShopLink()') !== -1, 'H5 必须用同店校验口径');
	assert.strictEqual(
		h5Body.indexOf("isShareShopSession() ? getShareShopLink() : ''"),
		-1,
		'H5 不应回退到旧口径'
	);
	['MP-WEIXIN', 'APP-PLUS'].forEach((platform) => {
		const body = methodBody(platform);
		assert.ok(
			body.indexOf("isShareShopSession() ? getShareShopLink() : ''") !== -1,
			platform + ' 必须回到改动前的口径'
		);
		assert.strictEqual(
			body.indexOf('getOwnerShareShopLink()'),
			-1,
			platform + ' 不应使用同店校验新口径'
		);
	});
	// 定位上下文那一处（buildLocatorContext）也必须走平台分流
	const h5 = compileFor(SHOP_PRODUCT_LIST, 'H5');
	assert.ok(h5.indexOf('shopLink: this.resolveDateJumpShopLink(),') !== -1, 'H5 定位上下文必须走分流方法');
	const mp = compileFor(SHOP_PRODUCT_LIST, 'MP-WEIXIN');
	assert.ok(mp.indexOf('shopLink: this.resolveDateJumpShopLink(),') !== -1, '端上同一处也必须走分流方法');
});

test('分类页跳转：H5 用自建 URL 构造，端上回到 buildShareShopUrl 原实现', () => {
	const h5Level2 = extractBlock(compileFor(CATEGORY, 'H5'), 'clickLevel2Item(item) {');
	assert.ok(h5Level2.indexOf('buildProductListUrl') !== -1, 'H5 必须用自建 URL 构造');
	assert.strictEqual(h5Level2.indexOf('buildShareShopUrl'), -1, 'H5 不应再使用 buildShareShopUrl');

	['MP-WEIXIN', 'APP-PLUS'].forEach((platform) => {
		const other = compileFor(CATEGORY, platform);
		const level2 = extractBlock(other, 'clickLevel2Item(item) {');
		const level1 = extractBlock(other, 'clickLevel1Item(item) {');
		assert.ok(level2.indexOf('buildShareShopUrl') !== -1, platform + ' 二级分类必须回到原实现');
		assert.ok(level1.indexOf('buildShareShopUrl') !== -1, platform + ' 一级分类必须回到原实现');
		assert.ok(
			other.indexOf("import { buildShareShopUrl } from '@/utils/shareShopSession.js';") !== -1,
			platform + ' 必须把 buildShareShopUrl 导入回来'
		);
	});
});

test('置顶商品：公开接口分流只在 H5，端上继续走 /product/user/{id}/pinned', () => {
	// 公开置顶分流的口径（2026-10-29 修正串店：从 isShareShopSession() 改为 shouldUsePublicShopApi()）
	const PUBLIC_PINNED_ASSIGN = 'publicShopLink = this.shouldUsePublicShopApi() ? this.getEffectiveShareShopLink() : "";';
	const h5User = compileFor(USER, 'H5');
	assert.ok(h5User.indexOf(PUBLIC_PINNED_ASSIGN) !== -1, 'H5 必须保留公开置顶接口分流');
	['MP-WEIXIN', 'APP-PLUS'].forEach((platform) => {
		const other = compileFor(USER, platform);
		assert.strictEqual(
			other.indexOf(PUBLIC_PINNED_ASSIGN),
			-1,
			platform + ' 不应出现公开置顶接口分流'
		);
	});

	const h5Date = compileFor(DATE_PRODUCTS, 'H5');
	assert.ok(h5Date.indexOf('usePublicPinned = true;') !== -1, 'H5 置顶模式必须允许公开接口');
	['MP-WEIXIN', 'APP-PLUS'].forEach((platform) => {
		const other = compileFor(DATE_PRODUCTS, platform);
		assert.strictEqual(other.indexOf('usePublicPinned = true;'), -1, platform + ' 不应启用公开置顶接口');
		assert.ok(other.indexOf('usePublicPinned = false;') !== -1, platform + ' 必须显式关闭公开置顶接口');
	});
});

test('置顶取数：外链访客（无 userId 有公开链接）也能拉，且该放宽只在 H5', () => {
	const helperBody = (platform) =>
		extractBlock(compileFor(USER, platform), 'shouldFetchPinnedProducts() {');
	const h5Helper = helperBody('H5');
	assert.ok(h5Helper.indexOf('if (this.userId) return true;') !== -1, 'H5 必须保留 userId 分支');
	assert.ok(
		h5Helper.indexOf('return !!this.getEffectiveShareShopLink();') !== -1,
		'H5 必须放宽到"有公开店铺链接也拉"'
	);
	['MP-WEIXIN', 'APP-PLUS'].forEach((platform) => {
		const body = helperBody(platform);
		assert.strictEqual(
			body.indexOf('getEffectiveShareShopLink'),
			-1,
			platform + ' 不应放宽（端上仍只在有 userId 时拉置顶）'
		);
		assert.ok(body.indexOf('return false;') !== -1, platform + ' 必须有兜底 return false');
	});

	// 取数守卫本身也要放开：原来是 `if (!this.userId || this.pinnedLoading) return;`
	const h5Fetch = extractBlock(compileFor(USER, 'H5'), 'async fetchPinnedProducts(page = 1) {');
	assert.ok(
		h5Fetch.indexOf('if ((!this.userId && !publicShopLink) || this.pinnedLoading) return;') !== -1,
		'H5 取数守卫需允许"仅有公开链接"时请求'
	);
});

console.log('全部通过');
