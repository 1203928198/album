/**
 * 需求「三、外链 Web 店铺-11：Web端移除上拉刷新逻辑；小程序、APP不受影响」回归测试。
 *
 * 背景：首页（pages/index/index.vue）的 data 里写死了 `_refresherEnabled: true`，
 * 它的优先级高于 main.js 全局 mixin 里按平台分叉的 `_refresherEnabled` 计算属性
 * （mixin 中 #ifdef H5 已 return false），因此 H5 端一直保留着 scroll-view 刷新，
 * 拖动即重拉整页数据。2026-10-31 按需求把首页刷新收窄到「仅小程序 / APP」。
 *
 * 本测试不跑构建，而是按平台剥离 uni-app 条件编译注释（#ifdef / #ifndef / #endif），
 * 得到"该平台编译后的源码"，再断言：
 *   1) H5 产物：`_refresherEnabled` 为 false，且 onScrollViewRefresh 只做早退、无刷新请求；
 *   2) 小程序 / APP 产物：`_refresherEnabled` 仍为 true，原有刷新流程完整保留；
 *   3) 三端模板都保留 `:refresher-enabled` 绑定与 `@scrolltolower`（上拉加载更多未动）；
 *   4) 三端脚本都能被 Babel 正常编译（避免条件编译写错导致端上白屏）。
 *
 * 运行：node tests/indexH5NoRefresh.test.js
 */
const assert = require('assert');
const fs = require('fs');
const path = require('path');

const ROOT = path.resolve(__dirname, '..');
const PAGE = 'pages/index/index.vue';

/** 读取仓库内文件（UTF-8） */
function read(relativePath) {
	return fs.readFileSync(path.join(ROOT, relativePath), 'utf8');
}

/**
 * 按平台剥离 uni-app 条件编译注释，模拟"该平台的编译产物"。
 *
 * 支持 `// #ifdef H5`、`// #ifndef APP-PLUS`、`// #endif`、`A || B` 与嵌套；
 * 与 tests/platformScopeWebOnly.test.js 中的同名工具保持同一套语义，
 * 便于以后两个用例的口径一致（这里只处理 // 形式，本页模板未使用条件注释）。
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
 * 截取 onScrollViewRefresh 方法开头的源码片段（用于断言方法体首句与早退顺序）。
 *
 * @param {String} script 该平台编译后的 <script> 内容
 * @returns {String} 从方法定义起约 700 字符，足够覆盖早退分支与原有流程开头
 */
function refreshMethodHead(script) {
	const index = script.indexOf('async onScrollViewRefresh()');
	assert.ok(index >= 0, 'pages/index/index.vue 应保留 onScrollViewRefresh 方法');
	return script.slice(index, index + 700);
}

const vueSource = read(PAGE);
const compiler = require(path.join(ROOT, 'node_modules/vue-template-compiler'));
const babel = require(path.join(ROOT, 'node_modules/@babel/core'));
const commonjsPlugin = require.resolve(
	path.join(ROOT, 'node_modules/@babel/plugin-transform-modules-commonjs')
);
const parsed = compiler.parseComponent(vueSource);
assert.ok(parsed.script && parsed.template, 'pages/index/index.vue 应同时包含 script 与 template');

const PLATFORMS = ['H5', 'MP-WEIXIN', 'APP-PLUS'];

// ---- 1) H5：关闭刷新，且刷新方法只做早退 ----
const h5Script = compileFor(parsed.script.content, 'H5');
assert.ok(
	/^\s*_refresherEnabled:\s*false/m.test(h5Script),
	'H5 产物里 _refresherEnabled 必须为 false（Web 端移除上拉刷新）'
);
assert.ok(
	!/^\s*_refresherEnabled:\s*true/m.test(h5Script),
	'H5 产物里不能再出现 _refresherEnabled: true（否则会重新打开刷新）'
);
const h5Head = refreshMethodHead(h5Script);
assert.ok(
	/onScrollViewRefresh\(\)\s*\{\s*(?:\/\/[^\n]*\n\s*)*this\.refreshTriggered\s*=\s*false;\s*\n\s*return;/.test(h5Head),
	'H5 的 onScrollViewRefresh 必须复位指示器后立即 return（不进入刷新流程）'
);
assert.ok(
	h5Head.indexOf('this.isRefreshing = true') === -1 && h5Head.indexOf('Promise.all(') === -1,
	'H5 的 onScrollViewRefresh 不应再包含刷新请求逻辑'
);

// ---- 2) 小程序 / APP：原有刷新流程必须完整保留 ----
for (const platform of ['MP-WEIXIN', 'APP-PLUS']) {
	const script = compileFor(parsed.script.content, platform);
	assert.ok(
		/^\s*_refresherEnabled:\s*true/m.test(script),
		platform + ' 产物里 _refresherEnabled 必须仍为 true（端上下拉刷新不受影响）'
	);
	assert.ok(
		!/^\s*_refresherEnabled:\s*false/m.test(script),
		platform + ' 产物里不应出现 H5 专用的 _refresherEnabled: false'
	);
	const head = refreshMethodHead(script);
	assert.ok(
		/onScrollViewRefresh\(\)\s*\{\s*(?:\/\/[^\n]*\n\s*)*this\.refreshTriggered\s*=\s*true;/.test(head),
		platform + ' 的 onScrollViewRefresh 必须仍以置位 refreshTriggered 开始'
	);
	assert.ok(
		head.indexOf('Promise.all(') !== -1,
		platform + ' 的 onScrollViewRefresh 必须保留并行刷新请求'
	);
}

// ---- 3) 三端模板绑定不变：refresher-enabled 与上拉加载更多都保留 ----
for (const platform of PLATFORMS) {
	const template = compileFor(parsed.template.content, platform);
	assert.ok(
		template.indexOf(':refresher-enabled="_refresherEnabled"') !== -1,
		platform + ' 模板应保留 :refresher-enabled 绑定（由 _refresherEnabled 按平台取值）'
	);
	assert.ok(
		template.indexOf('@scrolltolower="handleScrollToLowerSilent"') !== -1,
		platform + ' 模板应保留 @scrolltolower（上拉加载更多本次不动）'
	);
	assert.ok(
		template.indexOf('@refresherrefresh="onScrollViewRefresh"') !== -1,
		platform + ' 模板应保留 @refresherrefresh（端上仍走 onScrollViewRefresh）'
	);
	const result = compiler.compile(template);
	assert.deepStrictEqual(result.errors, [], platform + ' 模板编译不应有错误');
}

// ---- 4) 三端脚本语法校验：条件编译写错会让端上整页白屏 ----
for (const platform of PLATFORMS) {
	const script = compileFor(parsed.script.content, platform);
	assert.doesNotThrow(
		() => babel.transformSync(script, { babelrc: false, configFile: false, plugins: [commonjsPlugin] }),
		platform + ' 的 <script> 必须能被 Babel 正常编译'
	);
	// 条件编译的配对检查：剥离后不应残留「指令行」（注释正文里提到 #ifdef 属于正常说明，不算）
	assert.ok(!/^\s*\/\/\s*#(ifdef|ifndef|endif)/m.test(script),
		platform + ' 剥离后不应残留条件编译指令行');
}

console.log('indexH5NoRefresh.test.js: 全部断言通过');
