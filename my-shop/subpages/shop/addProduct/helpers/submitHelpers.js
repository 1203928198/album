export const IMAGE_ONLY_DESCRIPTION_PLACEHOLDER = '\u200B';

/**
 * 判断单个媒体项是否可发布
 * @param {*} item 媒体项
 * @returns {Boolean}
 */
export function hasPublishableMediaItem(item) {
	if (item === null || item === undefined) return false;
	if (typeof item === 'string') return item.trim() !== '';
	if (typeof item === 'number') return Number.isFinite(item) && item > 0;
	if (typeof item === 'object') {
		return !!(item.docId || item.url || item.filePath || item.path || item.src || item.image || item.img || item.coverUrl || item.thumbUrl || item.fileUrl);
	}
	return true;
}

/**
 * 判断是否有商品描述
 * @param {Object} product 商品对象
 * @returns {Boolean}
 */
export function hasProductDescription(product) {
	return !!(product.description && String(product.description).trim());
}

/**
 * 判断是否有商品主媒体
 * @param {Object} product 商品对象
 * @returns {Boolean}
 */
export function hasProductMainMedia(product) {
	return [
		product.image,
		product.mainImageDocId,
		...(Array.isArray(product.imageDocIds) ? product.imageDocIds : []),
		...(Array.isArray(product.imageList) ? product.imageList : [])
	].some(hasPublishableMediaItem);
}

/**
 * 判断商品是否满足发布条件（描述或主媒体至少一项）
 * @param {Object} product 商品对象
 * @returns {Boolean}
 */
export function hasProductPublishContent(product) {
	return hasProductDescription(product) || hasProductMainMedia(product);
}

/**
 * 获取用于提交的商品描述
 * @param {Object} product 商品对象
 * @param {Object|null} initialDescriptions 编辑回填时的文案快照
 * @returns {String}
 */
export function getProductDescriptionForSubmit(product, initialDescriptions = null) {
	let description = product.description == null ? '' : String(product.description);
	const separateDescription = product.separateDetailDescription == null
		? '' : String(product.separateDetailDescription);
	const hasSeparateMedia = (product.separateDetailList || []).length > 0 ||
		(product.separateDetailDocIds || []).length > 0;
	// 下方改动优先；下方未改则使用上方，包括清空文案。
	if (initialDescriptions && separateDescription !== initialDescriptions.separateDetailDescription) {
		description = separateDescription;
	}
	if (description.trim()) return description;
	return hasProductMainMedia(product) || hasSeparateMedia ? IMAGE_ONLY_DESCRIPTION_PLACEHOLDER : '';
}

/**
 * 去除图片-only发布时使用的不可见占位符
 * @param {String} description 描述
 * @returns {String}
 */
export function stripImageOnlyDescriptionPlaceholder(description) {
	return description === IMAGE_ONLY_DESCRIPTION_PLACEHOLDER ? '' : description;
}

/**
 * 将库存归一化为默认值（无效时返回 999999 表示无限）
 * @param {*} value 库存值
 * @returns {Number}
 */
export function normalizeStockToDefault(value) {
	const n = parseInt(value, 10);
	if (!Number.isFinite(n) || n < 0) return 999999;
	return n;
}

/**
 * 将文档 ID 列表归一化为正整数数组
 * @param {*} list ID 列表
 * @returns {Array<Number>}
 */
export function normalizeDocIdsForSubmit(list) {
	return (Array.isArray(list) ? list : [])
		.map(id => Number(id))
		.filter(id => Number.isFinite(id) && id > 0);
}
