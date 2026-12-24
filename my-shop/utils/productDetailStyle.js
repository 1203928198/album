export const PRODUCT_DETAIL_STYLE_STORAGE_KEY = 'product_detail_style';
export const PRODUCT_DETAIL_STYLE_CLASSIC = 'style1';
export const PRODUCT_DETAIL_STYLE_FEED = 'style2';

export function normalizeProductDetailStyle(value) {
	return value === PRODUCT_DETAIL_STYLE_FEED
		? PRODUCT_DETAIL_STYLE_FEED
		: PRODUCT_DETAIL_STYLE_CLASSIC;
}

function getStorage(storage) {
	if (storage) return storage;
	if (typeof uni !== 'undefined') return uni;
	return null;
}

export function readProductDetailStyle(storage) {
	const target = getStorage(storage);
	if (!target || typeof target.getStorageSync !== 'function') {
		return PRODUCT_DETAIL_STYLE_CLASSIC;
	}
	try {
		return normalizeProductDetailStyle(target.getStorageSync(PRODUCT_DETAIL_STYLE_STORAGE_KEY));
	} catch (error) {
		return PRODUCT_DETAIL_STYLE_CLASSIC;
	}
}

export function saveProductDetailStyle(value, storage) {
	const style = normalizeProductDetailStyle(value);
	const target = getStorage(storage);
	if (target && typeof target.setStorageSync === 'function') {
		target.setStorageSync(PRODUCT_DETAIL_STYLE_STORAGE_KEY, style);
	}
	return style;
}
