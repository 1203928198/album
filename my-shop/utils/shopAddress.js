/**
 * 链接店铺（相册网址）「访问地址」协议口径 —— 甲方 2026-09-22 口径确认。
 *
 * 口径原文：**是「显示的访问地址默认 http」（不是「内部拼接默认 http」）**，
 * 即链接店铺页面上展示/可复制的访问地址，默认应为 `http://...` 形式（不要默认显示 `https://`）。
 *
 * 本文件把口径固化成两个函数，所有展示/复制点必须走同一份判断：
 *
 * 1) {@link formatShopAddressForDisplay} —— **展示用**：协议默认 `http`，
 *    **不因为"实际访问是 https"就把展示值改成 https**（甲方明确要求）。
 *
 * 2) {@link formatShopAddressForCopy} —— **复制/跳转用**：按**实际可用协议**。
 *    理由（甲方也点了这个风险）：页面是 https 却复制出 http 链接时，粘给客户的链接可能打不开
 *    （服务器只监听 443 / 开了 HSTS / 80 端口不通），"链接打不开"比"展示与复制协议不一致"严重得多，
 *    所以按甲方给的兜底方案：**展示默认 http，复制/跳转按实际可用协议**。
 *
 *    实际可用协议怎么取：
 *    - H5：当前页面协议（页面能加载出来，说明该域名该协议可用）；
 *    - 小程序/APP：函数返回空串，由调用方传入"后端下发地址自身的协议"
 *      （后端 fullUrl 的协议＝平台/自有域名实际配置的协议）；
 *    - 都拿不到时回退 `http`（＝默认 http）。
 *
 * 3) **小程序端展示行为保持不变**：{@link formatShopAddressForDisplay} 只在调用方的 H5 分支里使用
 *    （`#ifdef H5`），小程序端的展示值仍是后端原样下发的地址。
 *
 * 单测式自查（可在控制台验证）：
 *   formatShopAddressForDisplay('https://a.com/x')      → 'http://a.com/x'
 *   formatShopAddressForDisplay('http://a.com/x')       → 'http://a.com/x'
 *   formatShopAddressForDisplay('/subpages/user/user')  → '/subpages/user/user'（非绝对地址原样返回）
 */

/** 展示与兜底使用的默认协议 */
export const SHOP_ADDRESS_DEFAULT_PROTOCOL = 'http'

/** 归一化协议名：接受 'http' / 'https' / 'http:' / 'HTTPS:'，其它返回空串 */
export function normalizeAddressProtocol(protocol) {
	const text = protocol === undefined || protocol === null ? '' : String(protocol).trim().toLowerCase()
	const value = text.endsWith(':') ? text.slice(0, -1) : text
	if (value === 'http' || value === 'https') return value
	return ''
}

/** 把绝对地址的协议换成指定协议（域名/端口/路径/参数都不动）；非 http(s) 绝对地址原样返回 */
export function replaceAddressProtocol(address, protocol) {
	const raw = address === undefined || address === null ? '' : String(address).trim()
	const next = normalizeAddressProtocol(protocol)
	if (!raw || !next) return raw
	if (!/^https?:\/\//i.test(raw)) return raw
	return raw.replace(/^https?:\/\//i, `${next}://`)
}

/**
 * 展示用地址：协议默认 http（甲方口径）。
 * @param {string} address 访问地址（后端 fullUrl / 页面 origin 拼接结果等）
 * @returns {string} 展示值；非绝对地址原样返回
 */
export function formatShopAddressForDisplay(address) {
	return replaceAddressProtocol(address, SHOP_ADDRESS_DEFAULT_PROTOCOL)
}

/**
 * 当前环境「实际可用协议」：H5 取当前页面协议；其它端返回空串（由调用方给后端下发的协议）。
 * @returns {'http'|'https'|''}
 */
export function resolveAvailableProtocol() {
	// #ifdef H5
	try {
		if (typeof window !== 'undefined' && window.location) {
			const protocol = normalizeAddressProtocol(window.location.protocol)
			if (protocol) return protocol
		}
	} catch (e) {
		// H5 取不到时退回空串，由调用方兜底
	}
	// #endif
	return ''
}

/**
 * 复制/跳转用地址：按实际可用协议（拿不到就用 fallbackProtocol，再没有就 http）。
 * @param {string} address 访问地址
 * @param {string} [fallbackProtocol] 兜底协议（如后端下发地址自带的协议）
 * @returns {string} 复制/跳转值
 */
export function formatShopAddressForCopy(address, fallbackProtocol) {
	const protocol = resolveAvailableProtocol()
		|| normalizeAddressProtocol(fallbackProtocol)
		|| SHOP_ADDRESS_DEFAULT_PROTOCOL
	return replaceAddressProtocol(address, protocol)
}

/** 取地址自带的协议（后端 fullUrl 用它做"实际可用协议"的兜底） */
export function extractAddressProtocol(address) {
	const raw = address === undefined || address === null ? '' : String(address).trim()
	const match = raw.match(/^(https?):\/\//i)
	return match ? normalizeAddressProtocol(match[1]) : ''
}

export default {
	SHOP_ADDRESS_DEFAULT_PROTOCOL,
	normalizeAddressProtocol,
	replaceAddressProtocol,
	formatShopAddressForDisplay,
	formatShopAddressForCopy,
	resolveAvailableProtocol,
	extractAddressProtocol
}
