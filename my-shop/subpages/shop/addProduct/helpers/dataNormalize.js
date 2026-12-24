/**
 * 安全解析 JSON
 * @param {*} value 原始值
 * @param {*} fallback 解析失败时的默认值
 * @returns {*}
 */
export function safeParseJson(value, fallback) {
	if (value === null || value === undefined || value === '') return fallback;
	if (typeof value !== 'string') return value;
	try {
		return JSON.parse(value);
	} catch (e) {
		return fallback;
	}
}

/**
 * 归一化后端返回的价格对象
 * @param {Object} data 后端返回的 product 数据
 * @param {String} key 价格字段名
 * @returns {Object}
 */
export function normalizePrice(data, key) {
	const v = data[key];
	if (v && typeof v === 'object') {
		return {
			price: v.price == 0 ? "" : v.price,
			type: v.type ?? null,
			users: Array.isArray(v.users) ? v.users : []
		};
	}
	const typeKey = `${key}Type`;
	const usersKey = `${key}Users`;
	return {
		price: data[key] == 0 ? "" : (data[key] ?? ""),
		type: data[typeKey] ?? null,
		users: safeParseJson(data[usersKey], [])
	};
}

/**
 * 解析文档 ID 列表
 * @param {*} value 原始值
 * @returns {Array<Number>}
 */
export function parseDocIdList(value) {
	if (!value) return [];
	if (Array.isArray(value)) {
		return value.map(v => Number(v)).filter(n => Number.isFinite(n) && n > 0);
	}
	if (typeof value === 'string') {
		try {
			const arr = JSON.parse(value);
			return Array.isArray(arr) ? arr.map(v => Number(v)).filter(n => Number.isFinite(n) && n > 0) : [];
		} catch (e) {
			return [];
		}
	}
	return [];
}
