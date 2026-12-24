import { normalizeImageUrl, getListThumbUrl, getMediaType, getVideoPosterUrl } from '@/utils/imageUrl.js';

export { getMediaType, getVideoPosterUrl };

/**
 * 从任意媒体值中提取可显示的 URL
 * @param {*} value 原始值（字符串或对象）
 * @param {String} uploadBase 上传基础地址
 * @returns {String}
 */
export function buildDisplayUrl(value, uploadBase) {
	if (!value) return '';
	let raw = value;
	if (typeof raw === 'object' && raw !== null && !Array.isArray(raw)) {
		raw = raw.url ?? raw.src ?? raw.path ?? raw.filePath ?? raw.image ?? raw.img ?? raw.coverUrl ?? raw.thumbUrl ?? raw.fileUrl ?? '';
	}
	if (typeof raw !== 'string') return '';
	const s = raw.trim();
	if (!s) return '';
	return normalizeImageUrl(s, uploadBase);
}

/**
 * 获取媒体文件的真实地址（视频取 filePath/fileUrl/path/url，避免误取封面字段）
 * @param {*} value 原始值
 * @param {String} uploadBase 上传基础地址
 * @returns {String}
 */
export function getMediaUrl(value, uploadBase) {
	if (value && typeof value === 'object' && !Array.isArray(value)) {
		const fileType = value.fileType || '';
		if (fileType === 'video') {
			return buildDisplayUrl(value.filePath || value.fileUrl || value.path || value.url || '', uploadBase);
		}
	}
	return buildDisplayUrl(value, uploadBase);
}

/**
 * 构建上传组件已有的项目对象
 * @param {*} value 原始值
 * @param {Number|String|null} docId 文档 ID
 * @param {String} uploadBase 上传基础地址
 * @returns {Object}
 */
export function buildUploaderExistingItem(value, docId = null, uploadBase) {
	const raw = value && typeof value === 'object' ? value : {};
	const mediaUrl = getMediaUrl(value, uploadBase);
	const fileType = raw.fileType || getMediaType(value, uploadBase);
	const coverUrl = raw.coverUrl || raw.thumbUrl || raw.videoCoverUrl || raw.poster || '';
	const videoPoster = fileType === 'video'
		? (buildDisplayUrl(coverUrl, uploadBase) || getVideoPosterUrl(mediaUrl, uploadBase))
		: '';
	const previewUrl = fileType === 'video'
		? (videoPoster || mediaUrl)
		: (getListThumbUrl(mediaUrl, uploadBase, 400) || mediaUrl);
	return {
		docId,
		url: previewUrl,
		filePath: mediaUrl,
		fileType,
		thumbUrl: previewUrl,
		coverUrl: videoPoster
	};
}

/**
 * 去除 URL 中重复的 /files/files/
 * @param {String} s 输入字符串
 * @returns {String}
 */
export function collapseDuplicateFilesInString(s) {
	if (s == null || typeof s !== 'string') return s;
	let out = s;
	while (out.includes('/files/files/')) {
		out = out.replace(/\/files\/files\//g, '/files/');
	}
	return out;
}

/**
 * 归一化媒体列表中的重复 /files/files/
 * @param {Array} list 媒体列表
 * @returns {Array}
 */
export function normalizeDuplicateFilesInMediaList(list) {
	if (!Array.isArray(list)) return [];
	return list.map((item) => {
		if (item == null) return item;
		if (typeof item === 'string') return collapseDuplicateFilesInString(item);
		if (typeof item === 'object' && !Array.isArray(item)) {
			const o = { ...item };
			['url', 'src', 'path', 'filePath', 'image', 'img'].forEach((k) => {
				if (typeof o[k] === 'string') {
					o[k] = collapseDuplicateFilesInString(o[k]);
				}
			});
			return o;
		}
		return item;
	});
}
