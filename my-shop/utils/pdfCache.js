/**
 * PDF 文件本地缓存工具（按 docId）
 * - 微信小程序：FileSystemManager 复制到 USER_DATA_PATH/pdf_cache/
 * - APP：uni.saveFile 持久化
 * - H5：无本地文件系统，直接跳过（在线打开）
 * 所有操作失败均静默降级，不影响上传/预览主流程。
 */

const INDEX_KEY = 'pdf_cache_index';
// 缓存总量上限（字节），超限按 savedAt 淘汰最旧（小程序用户文件系统约 200MB）
const MAX_TOTAL_SIZE = 180 * 1024 * 1024;

/** 当前平台是否支持本地缓存 */
function isEnabled() {
	let enabled = false;
	// #ifdef MP-WEIXIN
	enabled = true;
	// #endif
	// #ifdef APP-PLUS
	enabled = true;
	// #endif
	return enabled;
}

function readIndex() {
	try {
		const index = uni.getStorageSync(INDEX_KEY);
		return index && typeof index === 'object' ? index : {};
	} catch (e) {
		return {};
	}
}

function writeIndex(index) {
	try {
		uni.setStorageSync(INDEX_KEY, index);
	} catch (e) {}
}

function deleteLocalFile(path) {
	if (!path) return;
	// #ifdef MP-WEIXIN
	try {
		wx.getFileSystemManager().unlinkSync(path);
	} catch (e) {}
	// #endif
	// #ifdef APP-PLUS
	uni.removeSavedFile({
		filePath: path,
		fail: () => {}
	});
	// #endif
}

/** 总量超限时按 savedAt 从旧到新淘汰，返回淘汰后的索引 */
function evictIfNeeded(index, incomingSize) {
	let total = 0;
	Object.keys(index).forEach((k) => {
		total += index[k].size || 0;
	});
	const need = incomingSize || 0;
	if (total + need <= MAX_TOTAL_SIZE) return index;
	const keys = Object.keys(index).sort((a, b) => (index[a].savedAt || 0) - (index[b].savedAt || 0));
	for (let i = 0; i < keys.length; i++) {
		if (total + need <= MAX_TOTAL_SIZE) break;
		total -= index[keys[i]].size || 0;
		deleteLocalFile(index[keys[i]].path);
		delete index[keys[i]];
	}
	return index;
}

/**
 * 缓存 PDF：把本地临时文件按 docId 落盘持久保存
 * @param {string} docId 文档 ID（缓存 key）
 * @param {string} tempFilePath 本地临时文件路径
 * @param {number} [size] 文件大小（字节，可选，用于容量淘汰）
 * @returns {Promise<string>} 成功返回本地持久路径，失败/不支持返回 ''
 */
function save(docId, tempFilePath, size) {
	if (!docId || !tempFilePath || !isEnabled()) return Promise.resolve('');
	const key = String(docId);
	const index = readIndex();
	if (index[key] && index[key].path) {
		return Promise.resolve(index[key].path);
	}
	return new Promise((resolve) => {
		// #ifdef MP-WEIXIN
		try {
			const fs = wx.getFileSystemManager();
			const dir = `${wx.env.USER_DATA_PATH}/pdf_cache`;
			const target = `${dir}/${key}.pdf`;
			fs.mkdir({
				dirPath: dir,
				recursive: true,
				complete: () => {
					fs.copyFile({
						srcPath: tempFilePath,
						destPath: target,
						success: () => {
							index[key] = { path: target, size: size || 0, savedAt: Date.now() };
							writeIndex(evictIfNeeded(index, size));
							resolve(target);
						},
						fail: () => resolve('')
					});
				}
			});
		} catch (e) {
			resolve('');
		}
		// #endif
		// #ifdef APP-PLUS
		uni.saveFile({
			tempFilePath,
			success: (res) => {
				if (res && res.savedFilePath) {
					index[key] = { path: res.savedFilePath, size: size || 0, savedAt: Date.now() };
					writeIndex(evictIfNeeded(index, size));
					resolve(res.savedFilePath);
				} else {
					resolve('');
				}
			},
			fail: () => resolve('')
		});
		// #endif
		// #ifdef H5
		resolve('');
		// #endif
	});
}

/** 读取缓存：命中返回本地文件路径，未命中/不支持返回 '' */
function get(docId) {
	if (!docId || !isEnabled()) return '';
	const key = String(docId);
	const index = readIndex();
	const entry = index[key];
	if (!entry || !entry.path) return '';
	// #ifdef MP-WEIXIN
	try {
		wx.getFileSystemManager().accessSync(entry.path);
		return entry.path;
	} catch (e) {
		// 文件已被系统清理，移除失效索引
		delete index[key];
		writeIndex(index);
		return '';
	}
	// #endif
	return entry.path;
}

/** 删除指定 docId 的缓存文件及索引 */
function remove(docId) {
	if (!docId) return;
	const key = String(docId);
	const index = readIndex();
	const entry = index[key];
	if (!entry) return;
	delete index[key];
	writeIndex(index);
	deleteLocalFile(entry.path);
}

/** 清空全部 PDF 缓存 */
function clear() {
	const index = readIndex();
	Object.keys(index).forEach((k) => deleteLocalFile(index[k].path));
	writeIndex({});
}

export default { save, get, remove, clear };
