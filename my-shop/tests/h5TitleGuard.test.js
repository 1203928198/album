/**
 * H5 标题守卫（utils/h5TitleGuard.js）回归测试。
 *
 * 对应甲方需求（2026-10）「访问外链 Web 店铺，页面标题来回闪烁」：
 * uni-h5 会在页面 created / 路由 afterEach 里用 pages.json 的页面名直接写
 * `document.title`，把店铺链接标题顶掉。守卫的作用就是在店铺页激活期间
 * 丢弃这些外部写入，只允许 forceSetTitle 生效。
 *
 * 这里用最小 DOM 桩模拟浏览器：一个 Document 构造器 + <title> 元素，
 * 复现"原生 title 描述符定义在原型上"的真实结构。
 *
 * 运行：node tests/h5TitleGuard.test.js
 */
const assert = require('assert');
const fs = require('fs');
const path = require('path');
const vm = require('vm');

// ---------- 最小 DOM 桩 ----------
function createDom(initialTitle) {
	let titleEl = { textContent: initialTitle };

	function Document() {}
	// 与真实浏览器一致：title 访问器定义在 Document.prototype 上
	Object.defineProperty(Document.prototype, 'title', {
		configurable: true,
		enumerable: true,
		get() {
			return titleEl.textContent;
		},
		set(value) {
			titleEl.textContent = String(value);
		}
	});

	const doc = new Document();
	doc.querySelector = function (selector) {
		return selector === 'title' ? titleEl : null;
	};
	// 模拟“外部脚本重新查询元素”的场景
	doc.__resetEl = function (next) {
		titleEl = { textContent: next };
	};
	doc.__Document = Document;
	return doc;
}

// 加载被测模块：源码里有 #ifdef H5 条件编译注释，剥离后按普通 ES 模块跑
function loadGuard() {
	const filename = path.resolve(__dirname, '..', 'utils', 'h5TitleGuard.js');
	let source = fs.readFileSync(filename, 'utf8');
	// 去掉条件编译标记行，保留 H5 分支代码（H5 是本模块的唯一目标平台）
	source = source
		.split('\n')
		.filter((line) => !/^\s*\/\/\s*#(ifdef|ifndef|endif)/.test(line))
		.join('\n');
	// ES module → CommonJS（只处理本文件用到的 export 语法）
	source = source.replace(/export function (\w+)/g, 'function $1')
		.replace(/export default \{[\s\S]*?\n\};?/, '')
		.concat('\nmodule.exports = { lockDocumentTitle, unlockDocumentTitle, forceSetTitle, isDocumentTitleLocked };\n');
	// __TEST_DOM__ 由测试注入
	source = 'const __DOC__ = __TEST_DOM__; const document = __DOC__;\n' + source;
	const module = { exports: {} };
	const runner = vm.runInThisContext(`(function (module, exports) { ${source}\n })`, { filename });
	runner(module, module.exports);
	return module.exports;
}

function test(name, fn) {
	fn();
	console.log(`  ✓ ${name}`);
}

console.log('h5TitleGuard 测试');

// 每个用例用全新的 DOM，避免原型上的 defineProperty 互相污染
function fresh(doc) {
	global.__TEST_DOM__ = doc;
	delete require.cache[__filename];
	return loadGuard();
}

test('锁定后：外部写入被丢弃，标题保持不变', () => {
	const doc = createDom('店铺');
	const guard = fresh(doc);
	guard.lockDocumentTitle('');
	assert.strictEqual(doc.title, '', '锁定时应先落定初始标题');

	// 模拟 uni-h5 在路由 afterEach 里写 pages.json 的页面名
	doc.title = '店铺';
	assert.strictEqual(doc.title, '', '外部写入必须被拦截');

	doc.title = '我的商铺';
	assert.strictEqual(doc.title, '', '任何来源的外部写入都必须被拦截');
});

test('锁定后：forceSetTitle 可以正常写入（店铺链接标题）', () => {
	const doc = createDom('店铺');
	const guard = fresh(doc);
	guard.lockDocumentTitle('');
	guard.forceSetTitle('平台设置12');
	assert.strictEqual(doc.title, '平台设置12');

	// 外部继续尝试覆盖 → 仍然无效
	doc.title = '店铺';
	assert.strictEqual(doc.title, '平台设置12', '真正的链接标题不能被 uni 顶掉');
});

test('锁定 → 释放后，浏览器原生行为恢复', () => {
	const doc = createDom('店铺');
	const guard = fresh(doc);
	guard.lockDocumentTitle('');
	guard.forceSetTitle('平台设置12');
	assert.strictEqual(guard.isDocumentTitleLocked(), true);

	guard.unlockDocumentTitle();
	assert.strictEqual(guard.isDocumentTitleLocked(), false);
	assert.strictEqual(doc.title, '平台设置12', '释放瞬间标题不应跳回旧值');

	// 释放后其它页面要能正常改标题
	doc.title = '购物车';
	assert.strictEqual(doc.title, '购物车', '释放后必须能正常写入');
});

test('释放可重复调用（幂等），未锁定时调用无副作用', () => {
	const doc = createDom('店铺');
	const guard = fresh(doc);
	guard.unlockDocumentTitle();
	assert.strictEqual(doc.title, '店铺');

	guard.lockDocumentTitle('A');
	guard.forceSetTitle('B');
	guard.unlockDocumentTitle();
	guard.unlockDocumentTitle();
	assert.strictEqual(doc.title, 'B');
	doc.title = 'C';
	assert.strictEqual(doc.title, 'C');
});

test('重复 lock 不重复包装，只更新标题', () => {
	const doc = createDom('店铺');
	const guard = fresh(doc);
	const first = guard.lockDocumentTitle('');
	assert.strictEqual(first, true);
	const second = guard.lockDocumentTitle('x');
	assert.strictEqual(second, true);
	assert.strictEqual(doc.title, 'x', '重复 lock 应直接落定传入的标题');

	doc.title = '店铺';
	assert.strictEqual(doc.title, 'x', '重复 lock 后仍然要拦截外部写入');
});

test('拿不到原生描述符时退化为"只写一次"，不抛异常', () => {
	// 构造一个没有 title 描述符的 Document
	const bare = { querySelector: () => ({ textContent: '' }) };
	global.__TEST_DOM__ = bare;
	delete require.cache[__filename];
	const guard = loadGuard();
	const ok = guard.lockDocumentTitle('兜底标题');
	assert.strictEqual(ok, false, '无法接管时应返回 false');
	assert.strictEqual(guard.isDocumentTitleLocked(), false);
});

console.log('全部通过');
