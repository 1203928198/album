/**
 * 解析用户输入的价格（支持单个值或 ~ 区间）
 * @param {String|Number} priceStr 价格字符串
 * @returns {Object} { single, min, max }
 */
export function parseUserPrice(priceStr) {
	if (!priceStr) {
		return { single: null, min: null, max: null };
	}

	const str = String(priceStr);
	if (str.includes('~')) {
		const parts = str.split('~').map(p => parseFloat(p.trim()));
		return {
			single: null,
			min: parts[0] || 0,
			max: parts[1] || 0
		};
	}

	return {
		single: parseFloat(str) || 0,
		min: null,
		max: null
	};
}

/**
 * 格式化价格数字（整数不显示小数，非整数保留两位）
 * @param {Number} price 价格
 * @returns {String}
 */
export function formatPriceNumber(price) {
	if (Number.isInteger(price)) {
		return price.toString();
	}
	return price.toFixed(2);
}

/**
 * 计算正数数组的价格区间
 * @param {Array} priceArray 价格数组
 * @returns {String}
 */
export function calculateRangePositive(priceArray) {
	const list = (priceArray || []).map(v => Number(v) || 0).filter(v => v > 0);
	if (list.length === 0) return '';
	const min = Math.min(...list);
	const max = Math.max(...list);
	if (min === max) return formatPriceNumber(min);
	return `${formatPriceNumber(min)}~${formatPriceNumber(max)}`;
}
