import {
	IMAGE_SEARCH_COMPRESSION_CONFIG,
	IMAGE_UPLOAD_COMPRESSION_CONFIG,
} from '../config/imageCompression.js';

const runNativeFileTask = (invoke, timeout, operation) =>
	new Promise((resolve, reject) => {
		let settled = false;
		const finish = (callback, value) => {
			if (settled) return;
			settled = true;
			clearTimeout(timer);
			callback(value);
		};
		const timer = setTimeout(() => {
			finish(reject, new Error(`${operation}:fail timeout`));
		}, Math.max(1, Number(timeout) || 1));

		try {
			invoke({
				success: (result) => finish(resolve, result),
				fail: (error) => finish(reject, error),
			});
		} catch (error) {
			finish(reject, error);
		}
	});

const getFileInfo = (filePath, timeout) =>
	runNativeFileTask((callbacks) => {
		try {
			if (typeof uni !== 'undefined' && typeof uni.getFileSystemManager === 'function') {
				const fileSystemManager = uni.getFileSystemManager();
				if (fileSystemManager && typeof fileSystemManager.getFileInfo === 'function') {
					fileSystemManager.getFileInfo({ filePath, ...callbacks });
					return;
				}
			}
		} catch (error) { }
		if (typeof uni === 'undefined' || typeof uni.getFileInfo !== 'function') {
			throw new Error('getFileInfo is unavailable');
		}
		uni.getFileInfo({ filePath, ...callbacks });
	}, timeout, 'getFileInfo');

const compressImage = (src, quality, timeout, resizeOptions = {}) =>
	runNativeFileTask((callbacks) => {
		if (typeof uni === 'undefined' || typeof uni.compressImage !== 'function') {
			throw new Error('compressImage is unavailable');
		}
		uni.compressImage({ src, quality, ...resizeOptions, ...callbacks });
	}, timeout, 'compressImage');

const getExtLower = (filePath) => {
	const cleanPath = String(filePath || '').split('?')[0].split('#')[0];
	const idx = cleanPath.lastIndexOf('.');
	if (idx < 0) return '';
	return cleanPath.slice(idx + 1).toLowerCase();
};

const getErrorCode = (error) => {
	const explicitCode = error && (error.errCode || error.code);
	if (explicitCode) return String(explicitCode).slice(0, 80);
	const message = String(error && (error.errMsg || error.message) || '').toLowerCase();
	if (message.includes('timeout')) return 'timeout';
	if (message.includes('unavailable')) return 'unavailable';
	if (error && error.name) return String(error.name).slice(0, 80);
	return 'failed';
};

const reportCompressionFallback = (stage, error, context, reporter) => {
	const event = {
		event: 'image_compression_fallback',
		stage,
		errorCode: getErrorCode(error),
		fileType: context.fileType || 'unknown',
		durationMs: Math.max(0, Date.now() - context.startedAt),
	};
	if (typeof reporter === 'function') {
		try {
			reporter(event);
			return;
		} catch (reportError) { /* 日志回调不能影响图片上传 */ }
	}
	if (typeof console !== 'undefined' && typeof console.warn === 'function') {
		console.warn('[image-compress]', event);
	}
};

export const compressImageForUpload = async (filePath, opts = {}) => {
	if (!filePath) return filePath;

	const {
		largeImageSize = IMAGE_UPLOAD_COMPRESSION_CONFIG.largeImageSize,
		qualitySmall = IMAGE_UPLOAD_COMPRESSION_CONFIG.qualitySmall,
		qualityLarge = IMAGE_UPLOAD_COMPRESSION_CONFIG.qualityLarge,
		fileInfoTimeout = IMAGE_UPLOAD_COMPRESSION_CONFIG.fileInfoTimeout,
		compressTimeout = IMAGE_UPLOAD_COMPRESSION_CONFIG.compressTimeout,
		skipFileInfo = IMAGE_UPLOAD_COMPRESSION_CONFIG.skipFileInfo,
		compressedWidth = IMAGE_UPLOAD_COMPRESSION_CONFIG.compressedWidth,
		compressedHeight = IMAGE_UPLOAD_COMPRESSION_CONFIG.compressedHeight,
		onFallback,
		mediaType = '',
	} = opts;

	// 视频原文件及其封面预览都不应该进入图片压缩链路。
	// 调用方明确传入类型时优先相信该类型；没有扩展名的未知文件则保守跳过。
	const normalizedMediaType = String(mediaType || '').trim().toLowerCase();
	if (normalizedMediaType === 'video') return filePath;
	const ext = getExtLower(filePath);
	const canCompress = normalizedMediaType === 'image' || ext === 'jpg' || ext === 'jpeg' || ext === 'png';
	if (!canCompress) return filePath;
	const context = { fileType: normalizedMediaType || ext || 'unknown', startedAt: Date.now() };

	let info = null;
	if (!skipFileInfo) {
		try {
			info = await getFileInfo(filePath, fileInfoTimeout);
		} catch (e) {
			info = null;
			reportCompressionFallback('file_info', e, context, onFallback);
		}
	}

	const size = info && typeof info.size === 'number' ? info.size : null;
	const quality = size != null && size >= largeImageSize ? qualityLarge : qualitySmall;
	const resizeOptions = {};
	// compressedWidth/compressedHeight 只有微信基础库 2.26.0+ 认（App/H5 会忽略这两个参数，
	// 不会报错、也不会缩放）。App 端因此拿不到「缩到 1080 宽」的效果，只能靠选图器的
	// sizeType:['compressed'] 先压一轮（见 utils/imageSearchMulti.js 的选图分支注释），
	// 这是平台能力差异，不是参数写错；若日后要在 App 端补真实缩放，
	// 需要走 plus.zip.compressImage(width) 或 canvas 路径，并单独做真机验证。
	if (Number(compressedWidth) > 0) resizeOptions.compressedWidth = Number(compressedWidth);
	if (Number(compressedHeight) > 0) resizeOptions.compressedHeight = Number(compressedHeight);

	try {
		const res = await compressImage(filePath, quality, compressTimeout, resizeOptions);
		return (res && res.tempFilePath) || filePath;
	} catch (e) {
		reportCompressionFallback('compress', e, context, onFallback);
		return filePath;
	}
};

// CLIP 最终会把查询图缩放到模型输入尺寸；搜图上传无需保留手机原图分辨率。
// 微信基础库低于 2.26.0 时会忽略 compressedWidth，质量压缩仍然有效。
export const compressImageForSearch = (filePath, opts = {}) =>
	compressImageForUpload(filePath, {
		...IMAGE_SEARCH_COMPRESSION_CONFIG,
		...opts,
	});
