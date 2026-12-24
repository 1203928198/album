/**
 * 微信分享SDK配置统一入口。
 *
 * <p>配置由管理端通过 `POST /marketing-config/update` 下发（configType = SHARE），
 * 小程序端用 `GET /marketing-config/SHARE` 读取。封面图片不在此配置：
 * 商品分享取商品主图，店铺分享由 APP 端动态生成。</p>
 *
 * configContent 约定结构（字段均可缺省）：
 * ```json
 * {
 *   "openAppId": "",
 *   "openAppSecret": "",
 *   "miniProgramAppId": "",
 *   "miniProgramOriginalId": "",
 *   "defaultPath": "/pages/index/index",
 *   "title": "{shopName}的相册",
 *   "summary": "选填描述"
 * }
 * ```
 */

const CONFIG_PATH = '/marketing-config/SHARE';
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
		console.warn('[分享SDK配置] configContent 解析失败，回退默认值', error);
		return {};
	}
}

/**
 * 预取分享SDK配置（页面 onLoad / onShow 调用即可）。
 *
 * @param {Function} request 通常为 `(url, params, options) => this.$get(url, params, options)`
 * @param {Object} [options]
 * @param {Boolean} [options.force] 忽略缓存强制刷新
 * @returns {Promise<Object>} 配置对象（取不到时为空对象，调用方按原有逻辑兜底）
 */
export async function loadShareConfig(request, options = {}) {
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
				// 未启用：按没有配置处理，各入口走原有兜底
				configCache = {};
				configCacheAt = Date.now();
				return configCache;
			}
			const content = parseConfigContent(data && data.configContent);
			configCache = content && typeof content === 'object' ? content : {};
			configCacheAt = Date.now();
			return configCache;
		} catch (error) {
			console.warn('[分享SDK配置] 加载失败，使用各入口默认文案', error);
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
 * 同步读取分享SDK配置。
 *
 * @returns {{ openAppId, openAppSecret, miniProgramAppId, miniProgramOriginalId, defaultPath, title, summary }}
 *   未配置的字段一律返回空串。
 */
export function getShareConfig() {
	const empty = {
		openAppId: '',
		openAppSecret: '',
		miniProgramAppId: '',
		miniProgramOriginalId: '',
		defaultPath: '',
		title: '',
		summary: ''
	};
	if (!configCache) return empty;
	return {
		openAppId: toStringSafe(configCache.openAppId),
		openAppSecret: toStringSafe(configCache.openAppSecret),
		miniProgramAppId: toStringSafe(configCache.miniProgramAppId),
		miniProgramOriginalId: toStringSafe(configCache.miniProgramOriginalId),
		defaultPath: toStringSafe(configCache.defaultPath),
		title: toStringSafe(configCache.title),
		summary: toStringSafe(configCache.summary)
	};
}

/**
 * 按配置标题生成实际分享文案，替换 {shopName} / {productName} 占位符。
 *
 * @param {Object} [options]
 * @param {String} [options.shopName] 当前店铺名
 * @param {String} [options.productName] 当前商品名
 * @param {String} [options.fallbackTitle] 配置为空时的兜底文案
 * @returns {String}
 */
export function getShareTitle(options = {}) {
	const config = getShareConfig();
	const rawTitle = config.title;
	if (!rawTitle) return toStringSafe(options.fallbackTitle);
	return rawTitle
		.replace(/\{shopName\}/g, toStringSafe(options.shopName) || '')
		.replace(/\{productName\}/g, toStringSafe(options.productName) || '');
}

/** 清空缓存（例如管理端刚改完配置，需要立即生效时调用）。 */
export function clearShareConfigCache() {
	configCache = null;
	configCacheAt = 0;
	loadingPromise = null;
}

/**
 * 按统一口径解析「店铺分享」卡片的文案与封面。
 *
 * <p>标题优先级：用户改写标题 > 按钮传入标题 > 管理端配置标题（占位符已替换） > 弹窗默认标题 > 兜底文案。
 * 封面优先级：用户自定义封面/当前卡片图 > 按钮传入封面 > 弹窗预生成卡片图 > 调用方兜底。
 * 微信 SDK 配置只影响标题，不再覆盖封面。</p>
 *
 * @param {Object} [options]
 * @param {Object} [options.modal] ShareModal 实例（this.$refs.shareModal），没有分享弹窗的入口可不传
 * @param {String} [options.datasetTitle] 弹窗「分享到好友」按钮传来的 data-title
 * @param {String} [options.datasetImage] 弹窗「分享到好友」按钮传来的 data-img（当前分享卡片图）
 * @param {String} [options.shopName] 店铺名，用于替换 {shopName}
 * @param {String} [options.productName] 商品名，用于替换 {productName}
 * @param {String} [options.fallbackTitle] 兜底文案
 * @param {String} [options.fallbackImage] 封面（商品主图 / Canvas 卡片 / 店铺头像等）
 * @returns {{ title: String, imageUrl: String }}
 */
export function resolveShopShareCard(options = {}) {
        const modal = options.modal || null;
        const modalDefaultTitle = (modal && modal.defaultTitle) || '';
        const modalCustomTitle = (modal && modal.customTitle) || '';
        const userTitle = modalCustomTitle && modalCustomTitle !== modalDefaultTitle ? modalCustomTitle : '';
        const datasetTitle = toStringSafe(options.datasetTitle);
        const datasetImage = toStringSafe(options.datasetImage);
        const modalDisplayTitle = toStringSafe(modal && modal.displayTitle);
        const cardImage = toStringSafe(modal && modal.shareCardImage);
        const customCovers = Array.isArray(modal && modal.customCoverImages)
                ? modal.customCoverImages.filter(Boolean).map(toStringSafe).filter(Boolean)
                : [];
        const renderKey = modal && typeof modal.getShareCardRenderKey === 'function'
                ? toStringSafe(modal.getShareCardRenderKey())
                : '';
        const shareCardLastKey = toStringSafe(modal && modal.shareCardLastKey);
        const cardImageFresh = !!cardImage && (!renderKey || renderKey === shareCardLastKey);
        const userImage = customCovers.length ? (cardImageFresh ? cardImage : customCovers[0]) : '';

        return {
                title: userTitle
                        || datasetTitle
                        || getShareTitle({
                                shopName: options.shopName,
                                productName: options.productName,
                                fallbackTitle: modalDisplayTitle || options.fallbackTitle
                        }),
                imageUrl: userImage
                        || datasetImage
                        || (cardImageFresh ? cardImage : '')
                        || toStringSafe(options.fallbackImage)
        };
}

export default {
	loadShareConfig,
	getShareConfig,
	getShareTitle,
	clearShareConfigCache,
	resolveShopShareCard
};
