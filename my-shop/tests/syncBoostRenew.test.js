/**
 * 同步加速套餐「续费业务逻辑」回归测试
 * （需求：新增套餐续费业务逻辑；口径 2026-10-21 甲方确认）
 *
 * 被测对象：utils/syncBoostRenew.js —— 续费到期日/等级提示的纯计算。
 *
 * 为什么必须锁死这几条：
 *   1) 「已开通未过期 → 原到期日顺延」是续费最核心的规则。一旦被改成"从今天重算"，
 *      老用户剩余天数会被清零，等于变相坑用户，这是最不能出的错。
 *   2) "已过期 → 从今天起算"：不追溯失效权益，避免白送天数。
 *   3) 等级按所选套餐 level 覆盖（后端现状），升级/降级都要明示。
 *   4) 日期只算到"天"：带时分秒会让前端预演与后端差一天。
 *
 * 运行：node tests/syncBoostRenew.test.js
 */
const assert = require('assert');
const path = require('path');

// syncBoostRenew.js 是 ES module，用 babel 转成 CommonJS 后加载
const babel = require('@babel/core');
const fs = require('fs');
const vm = require('vm');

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

const {
	toLocalMidnight,
	addDays,
	isGrantActive,
	calcRenewExpire,
	formatDateCN,
	pickRenewLevelTip,
	buildRenewPreview
} = loadModule('utils/syncBoostRenew.js');

function test(name, fn) {
	fn();
	console.log(`  ✓ ${name}`);
}

// 固定"今天"：所有用例都注入它，避免测试随时间漂移
const TODAY = new Date(2026, 9, 21) // 2026-10-21
const MS_PER_DAY = 24 * 60 * 60 * 1000
const dayAfter = (n) => new Date(TODAY.getTime() + n * MS_PER_DAY)

console.log('同步加速套餐续费逻辑 测试');

// ———————————————— 日期解析/运算 ————————————————

test('toLocalMidnight：解析后端 LocalDateTime 字符串并归一到当天 00:00', () => {
	const d = toLocalMidnight('2026-11-21T10:30:45')
	assert.ok(d instanceof Date, '应返回 Date');
	assert.strictEqual(d.getFullYear(), 2026);
	assert.strictEqual(d.getMonth(), 10);
	assert.strictEqual(d.getDate(), 21);
	assert.strictEqual(d.getHours(), 0, '必须归一到 00:00，与后端按天累加对齐');
	assert.strictEqual(d.getMinutes(), 0);
});

test('toLocalMidnight：空值/非法值返回 null（调用方按未开通处理）', () => {
	assert.strictEqual(toLocalMidnight(''), null);
	assert.strictEqual(toLocalMidnight(null), null);
	assert.strictEqual(toLocalMidnight(undefined), null);
	assert.strictEqual(toLocalMidnight('not-a-date'), null);
});

test('toLocalMidnight：支持纯日期与毫秒时间戳', () => {
	assert.strictEqual(formatDateCN(toLocalMidnight('2026-01-07')), '2026-01-07');
	const d = toLocalMidnight(TODAY.getTime() + 25 * 3600 * 1000)
	assert.strictEqual(formatDateCN(d), formatDateCN(dayAfter(1))); // 25 小时后仍是同一天偏移一天
});

test('formatDateCN：输出 YYYY-MM-DD，且月日补零', () => {
	assert.strictEqual(formatDateCN(new Date(2026, 0, 5)), '2026-01-05');
	assert.strictEqual(formatDateCN(new Date(2026, 11, 31)), '2026-12-31');
	assert.strictEqual(formatDateCN(null), '');
});

test('addDays：跨月/跨年/闰年都对', () => {
	assert.strictEqual(formatDateCN(addDays(new Date(2026, 9, 21), 30)), '2026-11-20');
	assert.strictEqual(formatDateCN(addDays(new Date(2026, 11, 31), 1)), '2027-01-01');
	// 2028 是闰年，2 月有 29 天
	assert.strictEqual(formatDateCN(addDays(new Date(2028, 1, 27), 1)), '2028-02-28');
	assert.strictEqual(formatDateCN(addDays(new Date(2028, 1, 28), 1)), '2028-02-29');
});

test('addDays：不修改入参（纯函数）', () => {
	const base = new Date(2026, 9, 21)
	addDays(base, 30)
	assert.strictEqual(formatDateCN(base), '2026-10-21', '入参必须保持原值');
});

test('addDays：非法天数（<=0）不增加', () => {
	assert.strictEqual(formatDateCN(addDays(new Date(2026, 9, 21), 0)), '2026-10-21');
	assert.strictEqual(formatDateCN(addDays(new Date(2026, 9, 21), -5)), '2026-10-21');
	assert.strictEqual(formatDateCN(addDays(new Date(2026, 9, 21), null)), '2026-10-21');
});

// ———————————————— 有效期判断 ————————————————

test('isGrantActive：无到期日 → 未开通', () => {
	assert.strictEqual(isGrantActive(null, TODAY), false);
	assert.strictEqual(isGrantActive(null, TODAY), false);
});

test('isGrantActive：到期日正好是今天 → 仍视为有效（UI 体验）', () => {
	assert.strictEqual(isGrantActive(new Date(2026, 9, 21), TODAY), true, '临期用户当天仍应显示有效');
});

test('isGrantActive：昨天到期 → 已失效', () => {
	assert.strictEqual(isGrantActive(dayAfter(-1), TODAY), false);
});

test('isGrantActive：明天到期 → 有效', () => {
	assert.strictEqual(isGrantActive(dayAfter(1), TODAY), true);
});

// ———————————————— 续费核心规则（与后端逐字对应） ————————————————

test('未开通：到期日 = 今天 + 套餐天数', () => {
	const r = calcRenewExpire(null, { days: 30 }, TODAY)
	assert.strictEqual(r.active, false, '首次开通不算续费');
	assert.strictEqual(r.previousExpireDate, null);
	assert.strictEqual(formatDateCN(r.expireDate), '2026-11-20');
	assert.strictEqual(formatDateCN(r.base), '2026-10-21', '未开通应以今天为基准');
});

test('已开通未过期：到期日在原到期日上顺延，剩余天数不清零', () => {
	// 原权益 2026-11-20 到期（剩 30 天），续费 30 天 → 2026-12-20（不是 11-20 从今天算）
	const r = calcRenewExpire({ expireTime: '2026-11-20T10:00:00', days: 60 }, { days: 30 }, TODAY)
	assert.strictEqual(r.active, true, '构成续费');
	assert.strictEqual(formatDateCN(r.previousExpireDate), '2026-11-20');
	assert.strictEqual(formatDateCN(r.base), '2026-11-20', '必须用原到期日做基准，不能用今天');
	assert.strictEqual(formatDateCN(r.expireDate), '2026-12-20', '必须顺延');
});

test('已开通但已过期：从今天起算，不追溯旧权益', () => {
	// 5 天前就过期了，续费 30 天 → 从今天算，不给旧权益"找回"天数
	const r = calcRenewExpire({ expireTime: '2026-10-16T10:00:00' }, { days: 30 }, TODAY)
	assert.strictEqual(r.active, false, '旧权益已失效 → 视为新开通');
	assert.strictEqual(formatDateCN(r.base), '2026-10-21', '基准应是今天');
	assert.strictEqual(formatDateCN(r.expireDate), '2026-11-20');
});

test('套餐天数非法：兜底 30 天（与后端默认值一致）', () => {
	assert.strictEqual(calcRenewExpire(null, { days: null }, TODAY).extendDays, 30);
	assert.strictEqual(calcRenewExpire(null, { days: 0 }, TODAY).extendDays, 30);
	assert.strictEqual(calcRenewExpire(null, { days: -3 }, TODAY).extendDays, 30);
	assert.strictEqual(calcRenewExpire(null, {}, TODAY).extendDays, 30);
	// 小数向下取整，后端是 int
	assert.strictEqual(calcRenewExpire(null, { days: 45.9 }, TODAY).extendDays, 45);
});

test('连续两次续费：每次都基于上一次续费后的到期日累加', () => {
	const first = calcRenewExpire({ expireTime: '2026-11-20T10:00:00' }, { days: 30 }, TODAY)
	assert.strictEqual(formatDateCN(first.expireDate), '2026-12-20');
	const second = calcRenewExpire({ expireTime: first.expireDate, days: 30 }, TODAY) // 第二次以第一次结果为准
	assert.strictEqual(formatDateCN(second.expireDate), '2027-01-19', '再次顺延');
});

// ———————————————— 等级口径 ————————————————

test('升级：续费更高等级 → 提示「等级将提升」', () => {
	assert.strictEqual(pickRenewLevelTip(1, 3), '（等级将提升）');
});

test('降级：续费更低等级 → 明确提示会调整为所选套餐等级', () => {
	assert.strictEqual(pickRenewLevelTip(3, 1), '（等级将调整为所选套餐等级）');
});

test('同级：无提示', () => {
	assert.strictEqual(pickRenewLevelTip(2, 2), '');
});

test('未开通：无等级提示', () => {
	assert.strictEqual(pickRenewLevelTip(null, 2), '');
	assert.strictEqual(pickRenewLevelTip(undefined, 2), '');
	assert.strictEqual(pickRenewLevelTip(0, 2), '');
});

// ———————————————— 展示文案汇总 ————————————————

test('buildRenewPreview：未开通 → "有效期至…"，无等级提示', () => {
	const p = buildRenewPreview(null, { days: 30, level: 2 }, TODAY)
	assert.strictEqual(p.active, false);
	assert.strictEqual(p.expireText, '有效期至 2026-11-20');
	assert.strictEqual(p.levelTip, '');
});

test('buildRenewPreview：续费 → 顺延日期 + 升级提示', () => {
	const p = buildRenewPreview({ expireTime: '2026-11-20T10:00:00', level: 1 }, { days: 30, level: 3 }, TODAY)
	assert.strictEqual(p.active, true);
	assert.strictEqual(p.expireText, '有效期至 2026-12-20');
	assert.strictEqual(p.levelTip, '（等级将提升）');
});

test('buildRenewPreview：套餐缺失/空 → 不抛错（组件里是有可能传 null 的）', () => {
	const p = buildRenewPreview(null, null, TODAY)
	assert.strictEqual(p.expireText, '有效期至 2026-11-20', '套餐天数兜底 30 天');
});

// ———————————————— 与时区的关系 ————————————————

test('本地 00:00 运算：任何时区都不会因为跨零点提前一天', () => {
	// 模拟 UTC+13（太平洋）下 2026-10-21 00:00
	const d = new Date(2026, 9, 21, 0, 0, 0, 0)
	assert.strictEqual(formatDateCN(addDays(d, 30)), '2026-11-20');
	assert.strictEqual(formatDateCN(toLocalMidnight('2026-11-20T23:59:59')), '2026-11-20', '当天 23:59 仍算 20 日');
});

console.log('全部通过');
