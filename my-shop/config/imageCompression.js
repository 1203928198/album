/**
 * 图片压缩参数。
 *
 * 搜图参数会影响上传耗时和向量召回率，调整前需使用同一批图片对比
 * 原图与压缩图的 Top-K 结果，避免只根据文件大小继续降低画质。
 */
export const IMAGE_UPLOAD_COMPRESSION_CONFIG = Object.freeze({
	largeImageSize: 2 * 1024 * 1024,
	qualitySmall: 80,
	qualityLarge: 60,
	fileInfoTimeout: 1500,
	compressTimeout: 4500,
	skipFileInfo: false,
	compressedWidth: null,
	compressedHeight: null,
});

export const IMAGE_SEARCH_COMPRESSION_CONFIG = Object.freeze({
	// 需求7「截图上传识别多图 识别的一塌糊涂」：原来是 640 —— 1080 宽的截图被压到 640 后，
	// 每个商品小图只剩约 200px，再被后端按固定比例切成 4 个变体，必然切碎、搜不准。
	// 甲方已确认走「提高压缩宽度」这条路线（而不是改成手动框选），故抬到 1080：
	// 常见的 1080 宽截图不再被缩放，iPhone 的 1242/1290 宽截图也只降到 1080。
	// 代价：上传像素数约为原来的 2.85 倍，上传耗时会上升（与需求8 的取舍已由甲方拍板）。
	qualitySmall: 72,
	qualityLarge: 60,
	compressTimeout: 2500,
	skipFileInfo: true,
	compressedWidth: 1080,
});
