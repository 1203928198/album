/**
 * 一键换肤 - 内置节日配色模板
 *
 * 说明：
 * - 每个模板只保留一个稳定 key（选择结果仅存储该 key，见需求「选择模板的数据只保留一个 key」）。
 * - colors 为该主题的基础配色，供店铺页应用配色时消费（应用逻辑为 TODO，见 ShopDecorateView / user.vue）。
 * - festival 描述节日的公历近似日期与自动生效窗口，用于「随节日自动更换」按当前日期命中模板。
 * - preview 预览图暂用占位（大图 TODO），页面按 colors 渲染渐变占位块。
 */

/** 换肤模板列表（顺序即配置页展示顺序） */
export const SKIN_TEMPLATES = [
	{
		key: 'chunjie',
		name: '春节',
		colors: {
			primary: '#e0312e',
			secondary: '#f5a623',
			accent: '#ffd24d',
			bg: '#fff4ec',
			headerBg: '#e0312e',
			cardBg: '#ffffff',
			text: '#7a2b1f',
			buttonBg: '#e0312e',
			buttonText: '#ffffff',
		},
		// 春节以农历正月初一为准，公历日期逐年浮动，这里给近似窗口（1/22~2/20）
		festival: { month: 2, day: 10, spanDays: 15, lunar: true },
	},
	{
		key: 'yuanxiao',
		name: '元宵',
		colors: {
			primary: '#e2453c',
			secondary: '#ff8f5a',
			accent: '#ffd76e',
			bg: '#fff3ea',
			headerBg: '#e2453c',
			cardBg: '#ffffff',
			text: '#7c2f26',
			buttonBg: '#e2453c',
			buttonText: '#ffffff',
		},
		festival: { month: 2, day: 24, spanDays: 6, lunar: true },
	},
	{
		key: 'qingrenjie',
		name: '情人节',
		colors: {
			primary: '#ff4d6d',
			secondary: '#ff8fab',
			accent: '#ffd6e0',
			bg: '#fff5f8',
			headerBg: '#ff4d6d',
			cardBg: '#ffffff',
			text: '#8a2740',
			buttonBg: '#ff4d6d',
			buttonText: '#ffffff',
		},
		festival: { month: 2, day: 14, spanDays: 4 },
	},
	{
		key: 'sanba',
		name: '3.8节',
		colors: {
			primary: '#f26ba2',
			secondary: '#a06bf2',
			accent: '#ffd6ea',
			bg: '#fff6fb',
			headerBg: '#f26ba2',
			cardBg: '#ffffff',
			text: '#7a2f57',
			buttonBg: '#f26ba2',
			buttonText: '#ffffff',
		},
		festival: { month: 3, day: 8, spanDays: 4 },
	},
	{
		key: 'wuyi',
		name: '5.1节',
		colors: {
			primary: '#2f80ed',
			secondary: '#f2994a',
			accent: '#d6e6ff',
			bg: '#f3f8ff',
			headerBg: '#2f80ed',
			cardBg: '#ffffff',
			text: '#1f3a63',
			buttonBg: '#2f80ed',
			buttonText: '#ffffff',
		},
		festival: { month: 5, day: 1, spanDays: 5 },
	},
	{
		key: 'wuerling',
		name: '520',
		colors: {
			primary: '#ff5c8a',
			secondary: '#ff9fc4',
			accent: '#ffe1ec',
			bg: '#fff6f9',
			headerBg: '#ff5c8a',
			cardBg: '#ffffff',
			text: '#8a3350',
			buttonBg: '#ff5c8a',
			buttonText: '#ffffff',
		},
		festival: { month: 5, day: 20, spanDays: 3 },
	},
	{
		key: 'liuyiba',
		name: '618',
		colors: {
			primary: '#ff5a2f',
			secondary: '#ffb02e',
			accent: '#ffe6d5',
			bg: '#fff6f1',
			headerBg: '#ff5a2f',
			cardBg: '#ffffff',
			text: '#7a3212',
			buttonBg: '#ff5a2f',
			buttonText: '#ffffff',
		},
		festival: { month: 6, day: 18, spanDays: 6 },
	},
	{
		key: 'qixi',
		name: '七夕',
		colors: {
			primary: '#8a5cf6',
			secondary: '#ff7eb3',
			accent: '#e6dcff',
			bg: '#f8f5ff',
			headerBg: '#8a5cf6',
			cardBg: '#ffffff',
			text: '#4a2f7a',
			buttonBg: '#8a5cf6',
			buttonText: '#ffffff',
		},
		festival: { month: 8, day: 10, spanDays: 5, lunar: true },
	},
	{
		key: 'zhongqiu',
		name: '中秋',
		colors: {
			primary: '#f2a007',
			secondary: '#2f4b7c',
			accent: '#ffe9bf',
			bg: '#fffaf0',
			headerBg: '#2f4b7c',
			cardBg: '#ffffff',
			text: '#5a3d10',
			buttonBg: '#f2a007',
			buttonText: '#ffffff',
		},
		festival: { month: 9, day: 17, spanDays: 6, lunar: true },
	},
	{
		key: 'shuangshiyi',
		name: '双11',
		colors: {
			primary: '#e01f3d',
			secondary: '#1a1a1a',
			accent: '#ffd7dc',
			bg: '#fff4f5',
			headerBg: '#e01f3d',
			cardBg: '#ffffff',
			text: '#7a1523',
			buttonBg: '#e01f3d',
			buttonText: '#ffffff',
		},
		festival: { month: 11, day: 11, spanDays: 8 },
	},
	{
		key: 'shuangshier',
		name: '双12',
		colors: {
			primary: '#ff7a00',
			secondary: '#e01f3d',
			accent: '#ffe6d0',
			bg: '#fff7f0',
			headerBg: '#ff7a00',
			cardBg: '#ffffff',
			text: '#7a3d00',
			buttonBg: '#ff7a00',
			buttonText: '#ffffff',
		},
		festival: { month: 12, day: 12, spanDays: 6 },
	},
];

/** 默认（无换肤）主题 key，恢复默认时使用 */
export const SKIN_DEFAULT_KEY = '';

/** 按 key 查找模板，未命中返回 null */
export function findSkinTemplate(key) {
	if (!key) return null;
	return SKIN_TEMPLATES.find((t) => t.key === key) || null;
}

/**
 * 「随节日自动更换」：按给定日期命中当前生效的节日模板 key。
 * 规则：日期落在 [festival 近似当日 - spanDays, +spanDays] 区间内即生效；
 * 多个命中时取窗口中点最接近今天的。农历节日仅做公历近似，不追求精确。
 * @param {Date} date 默认取当前时间
 * @returns {string} 命中的模板 key，未命中返回 ''
 */
export function resolveFestivalSkinKey(date) {
	const d = date instanceof Date && !isNaN(date) ? date : new Date();
	const m = d.getMonth() + 1;
	const day = d.getDate();
	const todayOrdinal = ordinalInYear(m, day);

	let bestKey = '';
	let bestDist = Infinity;
	for (let i = 0; i < SKIN_TEMPLATES.length; i++) {
		const t = SKIN_TEMPLATES[i];
		const f = t.festival || {};
		const center = ordinalInYear(f.month || 1, f.day || 1);
		const span = typeof f.spanDays === 'number' ? f.spanDays : 0;
		// 处理跨年（如春节窗口可能横跨年末/年初）取绝对日差
		let dist = Math.abs(todayOrdinal - center);
		const yearDays = 365;
		dist = Math.min(dist, yearDays - dist);
		if (dist <= span && dist < bestDist) {
			bestDist = dist;
			bestKey = t.key;
		}
	}
	return bestKey;
}

/** 由月、日估算该年在年内的序数（非闰年近似，仅用于比较日差） */
function ordinalInYear(month, day) {
	const cum = [0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334];
	const idx = Math.min(Math.max(month - 1, 0), 11);
	return cum[idx] + (day || 1);
}
