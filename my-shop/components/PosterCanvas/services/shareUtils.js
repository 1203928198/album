import { uploadUrl } from '@/utils/BaseUrl.js';
import { normalizeImageUrl } from '@/utils/imageUrl.js';
import { parseSpec } from '@/utils/validate.js';

/**
 * 解析规格/图片列表字符串
 * @param {string|Array} specList
 * @returns {Array<string>}
 */
export function parseSpecList(specList) {
	if (!specList) return [];
	if (Array.isArray(specList)) return specList.filter(item => !!item);
	if (typeof specList === 'string') {
		try {
			const parsed = parseSpec(specList);
			return Array.isArray(parsed) ? parsed.filter(item => !!item) : [];
		} catch (e) {
			console.error('parseSpecList error:', e);
			return [];
		}
	}
	return [];
}

/**
 * 兼容字符串或对象，生成可显示的图片/视频地址
 * @param {string|Object} img
 * @returns {string}
 */
export function getImageUrl(img) {
	if (!img) return '';
	const path = typeof img === 'string'
		? img
		: (img.fileUrl || img.filePath || img.url || img.src || img.path || img.image || img.img || '');
	return path ? normalizeImageUrl(path, uploadUrl) : '';
}

/**
 * 获取列表缩略图 URL
 * @param {string|Object} img
 * @returns {string}
 */
export function getListThumbUrl(img) {
	const url = getImageUrl(img);
	if (!url) return '';
	const cleanUrl = url.split('?')[0];
	if (cleanUrl.includes('.myqcloud.com/') || cleanUrl.includes('.cos.')) {
		return cleanUrl + '?imageMogr2/thumbnail/400x/format/webp/quality/80';
	}
	return url;
}

/**
 * 判断 URL 是否为视频
 * @param {string} url
 * @returns {boolean}
 */
export function isVideoUrl(url) {
	if (!url) return false;
	const u = String(url).toLowerCase();
	return /\.(mp4|mov|m4v|avi|mkv|webm|flv|3gp|mpeg)([?#].*)?$/i.test(u) || u.includes('/video/');
}

/**
 * 根据视频 URL 生成封面图 URL
 * 生成的封面会做压缩处理，减小传输与绘制体积
 * @param {string} videoUrl
 * @returns {string} 封面 URL，生成失败返回空字符串
 */
export function generateVideoCoverUrl(videoUrl) {
	if (!videoUrl || !isVideoUrl(videoUrl)) return '';
	const originalUrl = getImageUrl(videoUrl);
	if (!originalUrl) return '';

	// 本地服务器：把视频后缀替换为 .jpeg 即为封面（后端上传/转存时会生成同名 jpeg）
	// 【2026-10-29 修复｜海报视频封面 404】原来替换后还会改写成
	// /api/files/thumb/750/images/... 走缩略图接口，但图片服务（本地假 CDN:19999、
	// 线上宝塔静态站点）只映射了 /api/files/images/，该路径必然 404 → 海报里视频封面空白。
	// 这里直接使用同目录的 jpeg 原图。
	if (originalUrl.includes('/api/files/')) {
		const replaced = originalUrl.replace(/\.(mp4|mov|m4v|avi|mkv|webm|flv|3gp|mpeg)([?#].*)?$/i, '.jpeg$2');
		// 只有真正发生替换时才返回，否则说明 URL 可能没有扩展名，无法推断封面
		if (replaced !== originalUrl) {
			return replaced;
		}
		return '';
	}

	// 腾讯云不认识该参数导致分享面板/海报的视频封面必然空白，表现为"有些视频看不到封面"）
	const cosBase = originalUrl.split('?')[0];
	if (cosBase.includes('.myqcloud.com/') || cosBase.includes('.cos.')) {
		return `${cosBase}?ci-process=snapshot&time=1&format=jpg&width=750`;
	}

	// 第三方 OSS：视频截图后追加图片压缩管道（限制宽度 750、质量 80）
	const base = originalUrl.split('x-oss-process=')[0];
	const connector = base.includes('?') ? '&' : '?';
	return `${base}${connector}x-oss-process=video/snapshot,t_1000,w_0,h_0,f_jpg|image/resize,w_750,quality,q_80`;
}

/**
 * 将图片/视频列表字符串解析为对象数组
 * @param {string} listStr
 * @param {boolean} useThumb 是否使用缩略图（列表展示用 true，canvas 绘制海报建议 false 使用原图避免 WebP 渲染空白）
 * @returns {Array<{fileUrl: string, coverUrl: string, fileType: 'image'|'video'}>}
 */
export function praseImageListToObjList(listStr, useThumb = true) {
	const list = parseSpecList(listStr);
	const result = [];
	for (let i = 0; i < list.length; i++) {
		const originalUrl = getImageUrl(list[i]);
		let tempUrl = useThumb ? getListThumbUrl(list[i]) : originalUrl;
		// 根据原链接判断是否是视频（避免缩略图参数影响后缀识别）
		const isVideo = isVideoUrl(originalUrl);
		if (isVideo) {
			const coverUrl = generateVideoCoverUrl(originalUrl);
			result.push({
				fileUrl: originalUrl, // 文件地址
				coverUrl: coverUrl, // 封面地址
				fileType: "video"
			});
		} else {
			result.push({
				fileUrl: tempUrl, // 文件地址
				coverUrl: "", // 封面地址
				fileType: "image"
			});
		}
	}
	return result;
}
