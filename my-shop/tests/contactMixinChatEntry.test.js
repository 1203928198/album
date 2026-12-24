/**
 * 外链店铺联系弹窗（需求 2026-10-21「外链店铺聊天按钮：仅展示电话、微信入口，
 * 隐藏在线聊天入口，其他页面逻辑不变」）回归测试。
 *
 * 被测对象：mixins/contactMixin.js 的 contactActionOptions 计算属性。
 * 该 mixin 被 14 个页面共用，因此这里必须锁死两条口径：
 *   1) 店铺页（覆写 hideOnlineChatEntry = true）→ 只出现「电话/微信」；
 *   2) 其它页面（不覆写，默认 false）→ 保持原有行为，「在线聊天」该出现时仍出现。
 *
 * 2026-10-29 补充（需求范围「仅改动 Web」）：
 *   店铺页的覆写现在按平台分流——H5 返回 true（隐藏在线聊天），小程序 / APP 返回 false
 *   （保持改前行为）。因此最后一条用例改成"按平台去掉条件编译后再断言返回值"，
 *   不再用"源码必须紧贴 return true"这种写法（加注释就会失配，也锁不住平台范围）。
 *
 * 运行：node tests/contactMixinChatEntry.test.js
 */
const assert = require('assert');
const fs = require('fs');
const path = require('path');
const vm = require('vm');
const babel = require('@babel/core');

/** 加载 contactMixin.js，返回 mixin 对象（依赖项用空壳替身，只测 computed 逻辑） */
function loadMixin(relativePath) {
	const filename = path.resolve(__dirname, '..', relativePath);
	const source = fs.readFileSync(filename, 'utf8');
	const transformed = babel.transformSync(source, {
		filename,
		presets: [require.resolve('@babel/preset-env')],
		sourceType: 'module'
	}).code;
	const module = { exports: {} };
	const localRequire = (request) => {
		// contact.js / BaseUrl.js 只是运行期依赖，本测试不进入这些分支
		if (request.indexOf('contact') !== -1) {
			return {
				openChatWithUser() {},
				openChatWithUserWithProductInfo() {},
				getCurrentUserId: () => '',
				fetchContactProfile: async () => null
			};
		}
		if (request.indexOf('BaseUrl') !== -1) return { uploadUrl: '' };
		return require(request);
	};
	const runner = vm.runInThisContext(`(function (require, module, exports) { ${transformed}\n })`, {
		filename
	});
	runner(localRequire, module, module.exports);
	return module.exports.default || module.exports;
}

/** 构造一个"页面实例"：mixin computed 方法 + 页面覆写 */
function makeVm(mixin, overrides, state) {
	const vmObj = Object.assign({}, state);
	const computed = mixin.computed || {};
	const allKeys = Object.keys(computed).concat(Object.keys(overrides || {}));
	allKeys.forEach((key) => {
		if (Object.prototype.hasOwnProperty.call(vmObj, key) && Object.getOwnPropertyDescriptor(vmObj, key).get) return;
		// 页面覆写的同名 computed 优先（Vue 2 合并规则）；state 里直接给的值也算"固定值"
		let fn = (overrides && overrides[key]) || computed[key];
		let fixed = null;
		if (!fn && Object.prototype.hasOwnProperty.call(state, key)) {
			fixed = state[key];
			fn = null;
		}
		Object.defineProperty(vmObj, key, {
			get() {
				if (fn) return fn.call(vmObj);
				return fixed;
			},
			configurable: true
		});
	});
	return vmObj;
}

/**
 * 按平台去掉 uni-app 条件编译注释，模拟"该平台的编译产物"。
 *
 * 只处理本测试用到的三种指令：#ifdef / #ifndef / #endif（支持嵌套，用栈记录每一层的
 * "是否保留"，未命中平台的整块内容（含块内注释）一并丢弃）。
 *
 * @param {String} source 源码
 * @param {String} platform 平台标识，如 'H5' / 'MP-WEIXIN' / 'APP-PLUS'
 * @returns {String} 该平台编译后剩下的源码
 */
function applyConditionalCompilation(source, platform) {
	const stack = [];
	return source
		.split(/\r?\n/)
		.filter((line) => {
			const tag = line.match(/^\s*\/\/\s*#(ifdef|ifndef|endif)\s*([\w-]*)/);
			const parentKeep = stack.length ? stack[stack.length - 1].keep : true;
			if (!tag) return parentKeep;
			const kind = tag[1];
			if (kind === 'endif') {
				stack.pop();
				return false;
			}
			const target = String(tag[2] || '').toUpperCase();
			let keep = String(platform || '').toUpperCase() === target;
			if (kind === 'ifndef') keep = !keep;
			stack.push({ keep: parentKeep && keep });
			return false;
		})
		.join('\n');
}

/**
 * 取出店铺页 hideOnlineChatEntry 方法的源码片段（从方法名到同缩进的 `},` 收尾）。
 * @param {String} source user.vue 全文
 * @returns {String} 方法源码（含条件编译注释）
 */
function extractHideOnlineChatEntry(source) {
	const marker = 'hideOnlineChatEntry() {';
	const start = source.indexOf(marker);
	assert.ok(start > -1, '店铺页必须定义 hideOnlineChatEntry');
	const rest = source.slice(start);
	const end = rest.indexOf('\n    },');
	assert.ok(end > -1, '未能截取 hideOnlineChatEntry 方法体');
	return rest.slice(0, end);
}

/**
 * 某平台编译后，店铺页 hideOnlineChatEntry 的返回值。
 * @param {String} source user.vue 全文
 * @param {String} platform 平台标识
 * @returns {Boolean}
 */
function hideOnlineChatEntryFor(source, platform) {
	const compiled = applyConditionalCompilation(extractHideOnlineChatEntry(source), platform);
	const m = compiled.match(/return\s+(true|false)/);
	assert.ok(m, platform + ' 分支必须有 return true/false');
	return m[1] === 'true';
}

function test(name, fn) {
	fn();
	console.log(`  ✓ ${name}`);
}

console.log('contactMixin 联系弹窗入口 测试');

const mixin = loadMixin('mixins/contactMixin.js');

test('店铺页（hideOnlineChatEntry=true）：只保留「电话/微信」，不出现「在线聊天」', () => {
	// 即使店主是 VIP 且开了在线聊天、即使外链 H5 兜底成立，也必须只有一项
	const page = makeVm(mixin, { hideOnlineChatEntry: () => true }, {
		targetChatVisible: true,
		shouldShowChatFallback: true
	});
	const texts = page.contactActionOptions.map((o) => o.text);
	assert.deepStrictEqual(texts, ['电话/微信'], '店铺页只能有电话/微信一项');
});

test('店铺页：店主未开聊天时同样只有「电话/微信」', () => {
	const page = makeVm(mixin, { hideOnlineChatEntry: () => true }, {
		targetChatVisible: false,
		shouldShowChatFallback: false
	});
	assert.deepStrictEqual(page.contactActionOptions.map((o) => o.text), ['电话/微信']);
});

test('其它页面（不覆写）：店主开了在线聊天 → 仍显示两项（其他页面逻辑不变）', () => {
	const page = makeVm(mixin, {}, {
		targetChatVisible: true,
		shouldShowChatFallback: false
	});
	assert.deepStrictEqual(page.contactActionOptions.map((o) => o.text), ['在线聊天', '电话/微信']);
});

test('其它页面：店主未开在线聊天 → 只有「电话/微信」', () => {
	const page = makeVm(mixin, {}, {
		targetChatVisible: false,
		shouldShowChatFallback: false
	});
	assert.deepStrictEqual(page.contactActionOptions.map((o) => o.text), ['电话/微信']);
});

test('其它页面：外链 H5 兜底生效（shouldShowChatFallback=true）→ 保持显示在线聊天', () => {
	// shouldShowChatFallback 本身是 mixin 的 computed，这里用页面覆写模拟"兜底成立"
	const page = makeVm(mixin, { shouldShowChatFallback: () => true }, {
		targetChatVisible: false
	});
	assert.deepStrictEqual(page.contactActionOptions.map((o) => o.text), ['在线聊天', '电话/微信']);
});

test('mixin 默认值必须是 false（保证未覆写页面不被误伤）', () => {
	const page = makeVm(mixin, {}, { targetChatVisible: true });
	assert.strictEqual(page.hideOnlineChatEntry, false, '默认值必须为 false');
});

test('店铺页源码：只有 H5 隐藏在线聊天，小程序 / APP 保持原有入口（仅改动 Web）', () => {
	const src = fs.readFileSync(path.resolve(__dirname, '..', 'subpages/user/ShopPage.vue'), 'utf8');
	// H5 编译产物：必须隐藏「在线聊天」，只留「电话/微信」
	assert.strictEqual(hideOnlineChatEntryFor(src, 'H5'), true, 'Web 端店铺页必须隐藏在线聊天');
	// 小程序 / APP 编译产物：必须保持改前的「在线聊天」入口，不受本次改动影响
	assert.strictEqual(
		hideOnlineChatEntryFor(src, 'MP-WEIXIN'),
		false,
		'小程序店铺页必须保持原有在线聊天入口'
	);
	assert.strictEqual(
		hideOnlineChatEntryFor(src, 'APP-PLUS'),
		false,
		'APP 店铺页必须保持原有在线聊天入口'
	);
});

console.log('全部通过');
