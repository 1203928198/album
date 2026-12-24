export function isSuccessfulApiResponse(response) {
	if (!response || typeof response !== 'object') return false;
	if (response.success === true) return true;
	if (response.success === false) return false;

	const rawCode = response.code !== undefined ? response.code :
		(response.statusCode !== undefined ? response.statusCode : response.status);
	const code = Number(rawCode);
	return Number.isFinite(code) && (code === 0 || code === 200);
}

/**
 * 解析置顶接口返回的真实状态。
 * 后端 /product/{id}/pin 是 toggle 语义，响应体 data 为切换后的 isPinned（0/1）；
 * 兼容旧版本只回 true 的情况，此时退回到客户端按快照推断的值。
 */
export function resolvePinnedState(response, fallback) {
	const data = response && response.data;
	const value = Number(data);
	if (value === 0 || value === 1) return value;
	return Number(fallback) === 1 ? 1 : 0;
}

/**
 * 同一 key 的任务串行去抖：上一个还没结束就忽略后续触发。
 * 用于置顶这类 toggle 接口，避免连点把状态来回切。
 */
export function createSingleFlight() {
	const pending = Object.create(null);
	return async function run(key, task) {
		const lockKey = String(key);
		if (pending[lockKey]) return null;
		pending[lockKey] = true;
		try {
			return await task();
		} finally {
			pending[lockKey] = false;
		}
	};
}

export function hasUsableStock(stock) {
	const value = parseStockValue(stock);
	// null/空 = 未设置库存，按不限处理，视为可售
	if (value === null) return true;
	return value > 0;
}

/**
 * 解析单个库存字段。
 * null/空 = 未设置（不限）；明确数字按原值返回（含 0）。
 */
export function parseStockValue(stock) {
	if (stock === null || stock === undefined || String(stock).trim() === '') return null;
	const value = Number(stock);
	return Number.isFinite(value) ? value : null;
}

/**
 * 从规格明细汇总可售数量。
 * - 全部未设置库存 → null（调用方按不限处理）
 * - 否则返回已设置库存之和（可能为 0）
 */
export function sumDefinedSpecStocks(specItems) {
	if (!Array.isArray(specItems) || specItems.length === 0) return null;
	let anyDefined = false;
	let total = 0;
	for (const item of specItems) {
		if (!item) continue;
		const parsed = parseStockValue(item.stock);
		if (parsed === null) continue;
		anyDefined = true;
		total += Math.max(0, parsed);
	}
	return anyDefined ? total : null;
}
