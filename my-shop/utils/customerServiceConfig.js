/**
 * 客服配置统一入口（联系方式 + 客服跳转链接）。
 *
 * <p>配置由管理端通过 `POST /marketing-config/update` 下发（configType = CUSTOMER_SERVICE），
 * 小程序端用 `GET /marketing-config/CUSTOMER_SERVICE` 读取。
 * 模式与 utils/shareConfig.js（configType = SHARE）保持一致。</p>
 *
 * configContent 约定结构（字段均可缺省）：
 * ```json
 * {
 *   "items": [
 *     {
 *       "type": "QQ | QQ_GROUP | WECHAT | CUSTOM",
 *       "name": "官方QQ / 交流群 / 微信客服 / 自定义名称",
 *       "value": "展示内容（QQ号 / 群号 / 电话 / 任意文本）",
 *       "jumpUrl": "点一下跳转的地址（可空）",
 *       "qrCodeUrl": "仅 WECHAT 使用，二维码图片地址（可空）",
 *       "enabled": true,
 *       "sort": 0
 *     }
 *   ]
 * }
 * ```
 *
 * items 为客服页新的主导配置：非空时客服页按 items 渲染（管理端可自由增删条目）；
 * 为空时回退旧逻辑（contact / serviceUrl 卡片 + 内置默认三条）。
 *
 * serviceUrl 分流规则（openCustomerService）：
 * - 以 `/` 开头 → 视为小程序内页面路径，uni.navigateTo 跳转
 * - H5 端 → window.open 新窗口打开
 * - APP 端 → plus.runtime.openURL 调系统浏览器打开
 * - 微信小程序端 → 小程序无法直接打开外部链接，复制链接并提示到浏览器打开
 */

const CONFIG_PATH = '/marketing-config/CUSTOMER_SERVICE';
const CACHE_TTL = 5 * 60 * 1000;

let configCache = null;
let configCacheAt = 0;
let loadingPromise = null;

function toStringSafe(value) {
	if (value === undefined || value === null) return '';
	return String(value).trim();
}

function parseConfigContent(raw) {
	if (!raw) return {};
	if (typeof raw === 'object') return raw;
	try {
		const parsed = JSON.parse(raw);
		return parsed && typeof parsed === 'object' ? parsed : {};
	} catch (error) {
		console.warn('[客服配置] configContent 解析失败，回退默认值', error);
		return {};
	}
}

/**
 * 预取客服配置（页面 onLoad / onShow 调用即可）。
 *
 * @param {Function} request 通常为 `(url, params, options) => this.$get(url, params, options)`
 * @param {Object} [options]
 * @param {Boolean} [options.force] 忽略缓存强制刷新
 * @returns {Promise<Object>} 配置对象（取不到时为空对象，调用方按原有逻辑兜底）
 */
export async function loadCustomerServiceConfig(request, options = {}) {
	const force = options.force === true;
	if (!force && configCache && Date.now() - configCacheAt < CACHE_TTL) return configCache;
	if (loadingPromise) return loadingPromise;
	if (typeof request !== 'function') return configCache || {};

	loadingPromise = (async () => {
		try {
			const res = await request(CONFIG_PATH, { _t: Date.now() }, { showLoading: false, showError: false });
			const data = (res && res.data) || null;
			const enabled = data ? Number(data.isEnabled) === 1 : false;
			if (!enabled) {
				// 未启用：按没有配置处理，各入口走原有兜底（站内客服页/默认联系方式）
				configCache = {};
				configCacheAt = Date.now();
				return configCache;
			}
			const content = parseConfigContent(data && data.configContent);
			configCache = content && typeof content === 'object' ? content : {};
			configCacheAt = Date.now();
			return configCache;
		} catch (error) {
			console.warn('[客服配置] 加载失败，使用各入口默认兜底', error);
			configCache = configCache || {};
			configCacheAt = Date.now();
			return configCache;
		} finally {
			loadingPromise = null;
		}
	})();

	return loadingPromise;
}

/**
 * 规范化 items 配置：过滤禁用/空条目，按 sort 排序，字段统一为字符串。
 *
 * @param {Array} list 管理端下发的 items
 * @returns {Array<{type: String, name: String, value: String, jumpUrl: String, qrCodeUrl: String, sort: Number}>}
 */
function normalizeItems(list) {
	if (!Array.isArray(list)) return [];
	const normalized = list
		.filter((item) => item && typeof item === 'object' && item.enabled !== false)
		.map((item, index) => {
			const sort = Number(item.sort);
			return {
				type: toStringSafe(item.type).toUpperCase() || 'CUSTOM',
				name: toStringSafe(item.name),
				value: toStringSafe(item.value),
				jumpUrl: toStringSafe(item.jumpUrl),
				qrCodeUrl: toStringSafe(item.qrCodeUrl),
				sort: Number.isFinite(sort) ? sort : index
			};
		})
		.filter((item) => item.name || item.value || item.qrCodeUrl);
	return normalized.sort((a, b) => a.sort - b.sort);
}

/**
 * 同步读取客服配置。
 *
 * @returns {{ contact: String, serviceUrl: String, items: Array }} 未配置的字段一律返回空串 / 空数组。
 */
export function getCustomerServiceConfig() {
	const empty = { contact: '', serviceUrl: '', items: [] };
	if (!configCache) return empty;
	return {
		contact: toStringSafe(configCache.contact),
		serviceUrl: toStringSafe(configCache.serviceUrl),
		items: normalizeItems(configCache.items)
	};
}

/**
 * 打开客服跳转链接（按平台/链接类型分流，见文件头注释）。
 *
 * @param {String} [serviceUrl] 不传则读取已缓存的配置
 * @returns {Boolean} 是否执行了跳转（false = 未配置或无法打开，调用方走站内兜底）
 */
export function openCustomerService(serviceUrl) {
	const url = toStringSafe(serviceUrl) || getCustomerServiceConfig().serviceUrl;
	if (!url) return false;

	// 小程序内页面路径：直接路由跳转
	if (url.startsWith('/')) {
		uni.navigateTo({
			url,
			fail: () => {
				uni.showToast({ title: '无法打开客服链接', icon: 'none' });
			}
		});
		return true;
	}

	// #ifdef H5
	try {
		window.open(url, '_blank');
		return true;
	} catch (error) {
		console.warn('[客服配置] H5 打开链接失败', error);
	}
	// #endif

	// #ifdef APP-PLUS
	if (typeof plus !== 'undefined' && plus.runtime && typeof plus.runtime.openURL === 'function') {
		plus.runtime.openURL(url);
		return true;
	}
	// #endif

	// 微信小程序：无法直接打开外部链接，复制到剪贴板让用户去浏览器打开
	uni.setClipboardData({
		data: url,
		success: () => {
			uni.showModal({
				title: '打开客服链接',
				content: '链接已复制，请粘贴到浏览器中打开',
				showCancel: false
			});
		}
	});
	return true;
}

/** 清空缓存（例如管理端刚改完配置，需要立即生效时调用）。 */
export function clearCustomerServiceConfigCache() {
	configCache = null;
	configCacheAt = 0;
	loadingPromise = null;
}

export default {
	loadCustomerServiceConfig,
	getCustomerServiceConfig,
	openCustomerService,
	clearCustomerServiceConfigCache
};
