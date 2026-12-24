/**
 * 商品询价「输入框上方待发送浮窗」回归测试
 * （需求变更 2026-10-21：进聊天页不再自动发送询价消息，改为展示待发送浮窗，点「发送询价」才发）
 *
 * 被测对象：subpages/mailbox/messageDetail.vue
 *
 * 为什么要单独锁这几个点：
 *   1) 「不自动发送」是本次需求的**核心**。原来的 maybeAutoSendProductCard 会在历史消息加载完
 *      直接把商品卡片发出去，一旦以后有人"顺手"把它加回来，用户就会在不知情的情况下发消息。
 *   2) 关闭按钮原实现在带商品时直接 navigateBack 退出聊天页，属于交互 bug，
 *      现在必须只隐藏浮窗、不退出页面。
 *   3) 发送成功后原本会 navigateBack 退回商品页；改为用户主动发送后应留在聊天页。
 *   4) 浮窗位置必须是"输入框上方"——具体落在 .input-container 内部且排在 .input-wrapper 之前。
 *   5) 消息编码（messageType=5 + buildProductCardContent）不能变，否则后端与历史消息解析都会错。
 *
 * 说明：项目没有 uni-app 运行时测试环境（组件里大量 uni.xxx 与条件编译），
 * 这里采用与 tests/contactMixinChatEntry.test.js 一致的**源码静态断言**方式。
 *
 * 运行：node tests/inquiryFloatingBar.test.js
 */
const assert = require('assert');
const fs = require('fs');
const path = require('path');

const FILE = path.resolve(__dirname, '..', 'subpages/mailbox/messageDetail.vue');
const source = fs.readFileSync(FILE, 'utf8');

/** 取 <template> 内容（只关心模板结构断言） */
function getTemplate(src) {
	const start = src.indexOf('<template>');
	const end = src.indexOf('</template>');
	assert.ok(start !== -1 && end !== -1, 'messageDetail.vue 必须有 template 区块');
	return src.slice(start, end);
}

/** 取 <script> 内容（方法/数据断言只看脚本，避免被模板注释里的文字误命中） */
function getScript(src) {
	const start = src.indexOf('<script>');
	const end = src.indexOf('</script>');
	assert.ok(start !== -1 && end !== -1, 'messageDetail.vue 必须有 script 区块');
	return src.slice(start, end);
}

/** 取 <style> 内容 */
function getStyle(src) {
	const start = src.indexOf('<style');
	const end = src.indexOf('</style>');
	assert.ok(start !== -1 && end !== -1, 'messageDetail.vue 必须有 style 区块');
	return src.slice(start, end);
}

const template = getTemplate(source);
const script = getScript(source);
const style = getStyle(source);

/**
 * 去掉 JS 注释后再做"某个标识符是否还存在"的判断。
 *
 * 必要性：本次改动有意保留了说明性注释（如"已删除 maybeAutoSendProductCard()"），
 * 若直接对全文做 includes，注释里的名字会被误判成"代码里还在"。
 */
function stripJsComments(code) {
	return code
		.replace(/\/\*[\s\S]*?\*\//g, '')
		.replace(/(^|[^:])\/\/[^\n]*/g, '$1');
}

const scriptCode = stripJsComments(script);

/** 取出某个方法体（从 `名称(` 起配对括号），用于精确断言方法内部行为 */
function getMethodBody(code, name) {
	const idx = code.search(new RegExp(`\\b${name}\\s*\\(`));
	assert.ok(idx !== -1, `必须存在方法 ${name}()`);
	const openParen = code.indexOf('(', idx);
	let depth = 0;
	let i = openParen;
	for (; i < code.length; i++) {
		if (code[i] === '(') depth++;
		else if (code[i] === ')') {
			depth--;
			if (depth === 0) break;
		}
	}
	// 跳过参数列表与返回值类型，找到紧随其后的 `{`
	const bodyStart = code.indexOf('{', i);
	assert.ok(bodyStart !== -1, `${name}() 必须有函数体`);
	depth = 0;
	for (let j = bodyStart; j < code.length; j++) {
		if (code[j] === '{') depth++;
		else if (code[j] === '}') {
			depth--;
			if (depth === 0) return code.slice(bodyStart, j + 1);
		}
	}
	throw new Error(`${name}() 函数体括号不配对`);
}

function test(name, fn) {
	fn();
	console.log(`  ✓ ${name}`);
}

console.log('聊天页询价待发送浮窗 测试');

// ——————————————————————————————————————————————
// 一、不再自动发送（本次需求核心）
// ——————————————————————————————————————————————
test('脚本中不再存在自动发送方法 maybeAutoSendProductCard', () => {
	assert.ok(
		!scriptCode.includes('maybeAutoSendProductCard'),
		'不得重新引入自动发送方法（需求：进聊天页不发送，点「发送询价」才发）'
	);
});

test('脚本中不再存在自动发送相关状态字段', () => {
	[
		'productCardPending',
		'productCardAutoSending',
		'productCardAutoSent',
		'showProductCard',
		'stripProductParamsFromUrl'
	].forEach((field) => {
		assert.ok(!scriptCode.includes(field), `自动发送遗留字段不得残留：${field}`);
	});
});

test('loadMessages 之后没有任何"接着自动发送"的调用', () => {
	assert.ok(
		!/loadMessages\(\)\s*\.\s*then\s*\(/.test(scriptCode),
		'loadMessages() 不得再挂 .then 回调做自动发送'
	);
	// 全文只能有一处 `await`/调用 sendProductCard 的地方是用户点击入口
	const calls = scriptCode.match(/sendProductCard\s*\(/g) || [];
	assert.strictEqual(
		calls.length,
		2,
		'只允许两处：onSendProductCard 里的调用 + sendProductCard 自身声明'
	);
});

// ——————————————————————————————————————————————
// 二、浮窗位置与结构（对齐甲方截图）
// ——————————————————————————————————————————————
test('浮窗渲染在 .input-container 内部，且排在 .input-wrapper 之前（输入框上方）', () => {
	const containerIdx = template.indexOf('class="input-container"');
	const barIdx = template.indexOf('class="inquiry-bar"');
	const wrapperIdx = template.indexOf('class="input-wrapper"');
	assert.ok(containerIdx !== -1, '必须有 .input-container');
	assert.ok(barIdx !== -1, '必须有 .inquiry-bar 浮窗');
	assert.ok(wrapperIdx !== -1, '必须有 .input-wrapper');
	assert.ok(containerIdx < barIdx, '.inquiry-bar 必须在 .input-container 内部');
	assert.ok(barIdx < wrapperIdx, '.inquiry-bar 必须排在 .input-wrapper 之前（即输入框上方）');
});

test('浮窗结构齐全：商品图 + 标题 + 价格 + 关闭 + 「发送询价」按钮', () => {
	assert.ok(/class="inquiry-bar-img"/.test(template), '需要商品图');
	assert.ok(/class="inquiry-bar-name"/.test(template), '需要商品标题');
	assert.ok(/class="inquiry-bar-price"/.test(template), '需要价格行');
	assert.ok(/class="inquiry-bar-close"/.test(template), '需要关闭按钮');
	assert.ok(/class="inquiry-bar-send"/.test(template), '需要发送按钮');
	// 文案口径：2026-10-21 甲方确认由「发送商品」改为「发送询价」
	assert.ok(template.includes('发送询价'), '按钮文案必须是「发送询价」');
	assert.ok(!template.includes("'发送商品'"), '按钮文案不得再是「发送商品」');
});

test('浮窗由 inquiryBarVisible 控制，且 ✕ 绑 dismissInquiryBar、按钮绑 onSendProductCard', () => {
	assert.ok(/v-if="inquiryBarVisible"/.test(template), '浮窗显示条件应为 inquiryBarVisible');
	assert.ok(/@click\.stop="dismissInquiryBar"/.test(template), '✕ 必须绑定 dismissInquiryBar');
	assert.ok(/@click\.stop="onSendProductCard"/.test(template), '按钮必须绑定 onSendProductCard');
});

test('旧的居中大卡片弹窗已彻底移除', () => {
	assert.ok(!/class="product-card-popup"/.test(template), '模板不得残留 .product-card-popup');
	assert.ok(!/class="card-send-btn"/.test(template), '模板不得残留旧的 .card-send-btn');
	assert.ok(!/popup-arrow/.test(template), '模板不得残留气泡小尾巴');
	// 样式只看"真正的选择器"：本次改动在 .inquiry-bar 上方留了说明性注释提到旧类名，
	// 直接对全文做 includes 会把注释误判成残留选择器，所以先去掉 SCSS 注释。
	const styleCode = style.replace(/\/\*[\s\S]*?\*\//g, '').replace(/(^|[^:])\/\/[^\n]*/g, '$1');
	assert.ok(!/\.product-card-popup/.test(styleCode), '样式不得残留 .product-card-popup 选择器');
	assert.ok(!/\.card-send-btn/.test(styleCode), '样式不得残留 .card-send-btn 选择器');
	assert.ok(!/\.popup-arrow/.test(styleCode), '样式不得残留 .popup-arrow 选择器');
});

// ——————————————————————————————————————————————
// 三、交互：✕ 只隐藏浮窗、发送成功留在聊天页
// ——————————————————————————————————————————————
test('dismissInquiryBar 只隐藏浮窗，不退出聊天页', () => {
	const body = getMethodBody(scriptCode, 'dismissInquiryBar');
	assert.ok(/inquiryBarDismissed\s*=\s*true/.test(body), '关闭应置 inquiryBarDismissed = true');
	assert.ok(!/navigateBack/.test(body), '关闭浮窗不得退出聊天页（原 closeProductCard 的 bug）');
});

test('sendProductCard 发送成功后不调用 navigateBack（留在聊天页继续沟通）', () => {
	const body = getMethodBody(scriptCode, 'sendProductCard');
	const successIdx = body.indexOf("sendStatus = 'success'");
	assert.ok(successIdx !== -1, '发送成功后应把气泡状态置为 success');
	assert.ok(!/navigateBack/.test(body), '发送成功/失败都不得退出聊天页');
	// 成功后应收起浮窗
	const dismissIdx = body.indexOf('inquiryBarDismissed = true');
	assert.ok(dismissIdx !== -1 && dismissIdx > successIdx, '发送成功后应收起浮窗');
});

test('发送失败时保留浮窗供重试（不置 dismissed）', () => {
	const body = getMethodBody(scriptCode, 'sendProductCard');
	const catchIdx = body.indexOf('} catch');
	assert.ok(catchIdx !== -1, '必须有失败分支');
	const catchPart = body.slice(catchIdx);
	assert.ok(/sendStatus = 'error'/.test(catchPart), '失败应把气泡标红');
	assert.ok(!/inquiryBarDismissed/.test(catchPart), '失败分支不得收起浮窗，否则用户无法重试');
});

test('发送中有防连点：inquiryBarSending 进入前拦截、finally 复位', () => {
	const sendBody = getMethodBody(scriptCode, 'sendProductCard');
	const guardIdx = sendBody.indexOf('if (this.inquiryBarSending) return false');
	assert.ok(guardIdx !== -1 && guardIdx < sendBody.indexOf('inquiryBarSending = true'), '必须先拦连点再置发送中');
	assert.ok(/finally\s*\{[\s\S]*inquiryBarSending\s*=\s*false/.test(sendBody), '必须在 finally 复位发送中状态');

	const entryBody = getMethodBody(scriptCode, 'onSendProductCard');
	assert.ok(/if \(this\.inquiryBarSending\) return/.test(entryBody), '点击入口也必须挡连点');
});

// ——————————————————————————————————————————————
// 四、浮窗显示条件（计算属性）
// ——————————————————————————————————————————————
test('inquiryBarVisible 需要商品图 + 名称齐全，且未被用户关闭', () => {
	assert.ok(
		/inquiryBarVisible\(\)\s*\{[\s\S]{0,300}?if \(this\.inquiryBarDismissed\) return false/.test(scriptCode),
		'已关闭（或已发送）时应返回 false'
	);
	assert.ok(
		/inquiryBarVisible\(\)\s*\{[\s\S]{0,300}?return !!\(this\.productImg && this\.productName\)/.test(scriptCode),
		'商品信息不全时不应显示浮窗（避免空白卡片）'
	);
});

test('普通聊天入口（无商品）不会显示浮窗：商品字段默认为空串', () => {
	assert.ok(/productImg\s*:\s*''/.test(scriptCode), 'productImg 默认应为空串');
	assert.ok(/productName\s*:\s*''/.test(scriptCode), 'productName 默认应为空串');
	assert.ok(/inquiryBarDismissed\s*:\s*false/.test(scriptCode), 'inquiryBarDismissed 默认应为 false');
});

// ——————————————————————————————————————————————
// 五、消息编码不变（不与后端/历史消息脱钩）
// ——————————————————————————————————————————————
test('商品卡片仍走 messageType=5 + buildProductCardContent 编码', () => {
	const body = getMethodBody(scriptCode, 'sendProductCard');
	assert.ok(/messageType:\s*5/.test(body), 'messageType 必须仍是 5');
	assert.ok(/buildProductCardContent\(/.test(body), '必须仍用 buildProductCardContent 编码商品信息');
	assert.ok(/'\/chat\/send'/.test(body), '必须仍调用 /chat/send');
});

console.log('全部通过');
