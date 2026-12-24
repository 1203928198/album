/* ---------- H5 端下载工具 ---------- */

/**
 * H5 端触发浏览器下载
 * @param {string} url - blob URL 或远程 URL
 * @param {string} filename - 下载文件名
 */
function h5TriggerDownload(url, filename) {
	const a = document.createElement('a');
	a.href = url;
	a.download = filename;
	a.style.display = 'none';
	document.body.appendChild(a);
	a.click();
	setTimeout(() => document.body.removeChild(a), 100);
}

/**
 * H5 端下载文件（uni.downloadFile → blob URL → <a download>）
 * @param {string} url - 远程文件 URL
 * @param {string} filename - 下载文件名
 * @returns {Promise<boolean>}
 */
async function h5Download(url, filename) {
	try {
		const res = await new Promise((resolve, reject) => {
			let settled = false;
			const finish = (err, val) => {
				if (settled) return;
				settled = true;
				clearTimeout(timer);
				if (err) reject(err);
				else resolve(val);
			};
			const timer = setTimeout(() => finish(new Error('h5 download timeout')), 25000);
			uni.downloadFile({
				url,
				timeout: 25000,
				success: r => finish(null, r),
				fail: e => finish(e || new Error('h5 download fail'))
			});
		});
		if (res.statusCode === 200 && res.tempFilePath) {
			h5TriggerDownload(res.tempFilePath, filename);
			return true;
		}
	} catch (e) {
		console.error('H5 download failed:', e);
	}
	return false;
}

/**
 * 通用媒体文件下载（适配小程序 / APP / H5）
 *
 * 小程序/APP：uni.downloadFile → saveImageToPhotosAlbum / saveVideoToPhotosAlbum
 * H5：      uni.downloadFile → <a download> 浏览器下载
 *
 * @param {string} url              - 媒体文件 URL（已归一化）
 * @param {Object} [opts]
 * @param {string} [opts.type]      - 'image' | 'video'，不传则从 URL 推断
 * @param {string} [opts.filename]  - H5 端下载文件名（默认 download_时间戳.扩展名）
 * @param {(url: string) => Promise<string>} [opts.resolveUrl]
 *        - 仅非H5端生效。直接下载失败时，将原始 URL 转为可下载的代理 URL 后重试
 *        - 典型用法：通过服务端 uploadFromUrl 中转跨域图片
 * @returns {Promise<'success' | 'fallback'>}
 */
export async function downloadSingleMedia(url, opts = {}) {
	if (!url) return 'fallback';
	const type = opts.type === 'video' ? 'video' : (opts.type === 'image' ? 'image' : resolveDownloadMediaType(url, url));

	// #ifdef H5
	if (type === 'video') {
		try {
			if (typeof window !== 'undefined' && window.open) {
				window.open(url, '_blank');
				return 'success';
			}
		} catch (e) {}
		return 'fallback';
	}
	const ext = '.jpg';
	const filename = opts.filename || `download_${Date.now()}${ext}`;
	const ok = await h5Download(url, filename);
	return ok ? 'success' : 'fallback';
	// #endif

	// #ifndef H5
	try {
		let downloadUrl = url;
		const onFileProgress = typeof opts.onFileProgress === 'function' ? opts.onFileProgress : null;

		// 本地文件不再走 uni.downloadFile（需求：修复小程序「海报分享」提示“保存失败”）。
		// 背景：canvas 导出的海报是本地临时文件（真机 wxfile://...，开发者工具 http://tmp/...），
		// 相册选择的图片、已下载缓存同理；把本地路径交给 downloadFile 必然失败，
		// 于是被计入 fallback，最终提示「保存失败，请手动保存」。
		// 处理：识别为本地路径时直接进入「保存到相册」，跳过下载步骤。
		const isLocalFilePath = isLocalMediaPath(url);
		let tempPath = isLocalFilePath
			? url
			: await downloadMediaFile(downloadUrl, type, onFileProgress);

		// 视频不走服务端中转：uploadFromUrl 拉整段视频会长时间无回调，界面一直停在「正在下载」
		if (!tempPath && !isLocalFilePath && type !== 'video' && typeof opts.resolveUrl === 'function') {
			try {
				const proxyUrl = await withTimeout(opts.resolveUrl(url), 20000, '');
				if (proxyUrl) {
					downloadUrl = proxyUrl;
					tempPath = await downloadMediaFile(downloadUrl, type, onFileProgress);
				}
			} catch (e) {
				// 代理也失败，继续走降级
			}
		}

		if (!tempPath) return 'fallback';

		// 不再前置校验相册权限（修复：小程序「海报分享」一直提示保存失败）。
		// 原实现先 uni.getSetting/uni.authorize，任一环节异常就判定“无权限”并直接中止，
		// 实测开发者工具里会得到 permission=false，流程在保存前就被掐断。
		// 现改为：直接保存 → 若确属权限问题，再弹「去设置」引导，授权成功后重试一次。
		if (onFileProgress) onFileProgress({ percent: 100, phase: 'save' });
		await saveTempMediaToAlbumWithPermission(tempPath, type);
		removeOwnedFile(tempPath);
		return 'success';
	} catch (e) {
		console.warn('[download] save failed', type, e && (e.errMsg || e.message || e));
		// APP 端权限被拒时给一次「去设置」入口；小程序端有自己的 openSetting 流程，不在此处理。
		guideToAppSettingIfNeeded(e);
		return 'fallback';
	}
	// #endif
}

/**
 * 判断地址是否为「本地文件路径」（无需也不能再走 uni.downloadFile）。
 *
 * 覆盖各端实际会出现的形态：
 * - 小程序真机：wxfile://tmp_xxx.jpg（canvas 导出、相册选择）
 * - 开发者工具：http://tmp/xxx.jpg、http://usr/xxx.jpg
 * - 浏览器/H5：blob:、data:
 * - App：file://、_doc/、_www/、_downloads/
 *
 * 说明：远程地址一律是 http(s)://域名/...，与上面这些形态不重叠，
 * 因此不会把网络图片误判成本地文件（远程图仍走原有下载逻辑）。
 *
 * @param {String} url 待判断的地址
 * @returns {Boolean} true=本地文件，可直接交给相册保存 API
 */
export function isLocalMediaPath(url) {
	const value = String(url || '').trim();
	if (!value) return false;
	if (/^(wxfile|blob|data|file):/i.test(value)) return true;
	if (/^https?:\/\/(tmp|usr)\//i.test(value)) return true;
	if (/^_(doc|www|downloads)\//i.test(value)) return true;
	return false;
}

export function resolveDownloadMediaType(media, normalizedUrl = '') {
	const source = media && typeof media === 'object' ? media : {};
	const explicitType = String(
		source.fileType || source.mediaType || source.mimeType || source.type || ''
	).toLowerCase();
	if (explicitType === 'video' || explicitType.indexOf('video/') === 0) return 'video';
	if (explicitType === 'image' || explicitType.indexOf('image/') === 0) return 'image';

	const rawUrl = normalizedUrl || (typeof media === 'string'
		? media
		: (source.fileUrl || source.url || source.path || source.filePath || source.src || ''));
	const cleanUrl = String(rawUrl || '').split('#')[0].split('?')[0].toLowerCase();
	return /\.(mp4|mov|m4v|avi|mkv|3gp|webm)$/.test(cleanUrl) ? 'video' : 'image';
}

/**
 * 批量下载媒体文件
 *
 * @param {Array<string>} urls     - 已归一化的媒体 URL 列表
 * @param {Object} [opts]
 * @param {(url: string, index: number) => string}          [opts.getType]     - 返回 'image' | 'video'
 * @param {(url: string, index: number) => string}          [opts.getFilename] - H5 端文件名（仅H5生效）
 * @param {(url: string) => Promise<string>}                [opts.resolveUrl]  - 同 downloadSingleMedia
 * @param {(current: number, total: number) => void}        [opts.onProgress]  - 进度回调
 * @returns {Promise<{ successCount: number, fallbackCount: number, fallbackUrls: string[] }>}
 */
export async function batchDownloadMedia(urls, opts = {}) {
	const { getType, getFilename, resolveUrl, onProgress } = opts;
	let successCount = 0;
	let fallbackCount = 0;
	const fallbackUrls = [];
	const total = urls.length;

	// #ifndef H5
	safeHideLoading();
	// 说明：这里不再做「前置相册权限校验」。
	// 原实现先 ensureAlbumPermission()，失败就整体中止（successCount=0），
	// 实测小程序里会误判为无权限，导致海报/图片永远保存不了。
	// 现在由 downloadSingleMedia 直接尝试保存，失败时按需引导授权并重试。
	// #endif

	for (let i = 0; i < total; i++) {
		const url = urls[i];
		if (!url) continue;

		if (onProgress) onProgress(i + 1, total);

		const type = getType ? getType(url, i) : undefined;
		const filename = getFilename ? getFilename(url, i) : undefined;
		const result = await downloadSingleMedia(url, {
			type,
			filename,
			resolveUrl,
			onFileProgress: (detail) => {
				if (onProgress) onProgress(i + 1, total, detail);
			}
		});

		if (result === 'success') {
			successCount++;
		} else {
			fallbackCount++;
			fallbackUrls.push(url);
		}
	}

	return { successCount, fallbackCount, fallbackUrls };
}

/* ---------- 内部工具 ---------- */

const VIDEO_IDLE_TIMEOUT_MS = 30000;
const VIDEO_HARD_TIMEOUT_MS = 10 * 60 * 1000;
const VIDEO_CHUNK_BYTES = 2 * 1024 * 1024;
const VIDEO_RANGE_MIN_BYTES = 256 * 1024;
const VIDEO_RANGE_MAX_BYTES = 180 * 1024 * 1024;
const SAVE_ALBUM_TIMEOUT_MS = 180000;

export function formatDownloadLoadingTitle(current, total, detail) {
	if (detail && detail.phase === 'save') return '保存到相册';
	if (detail && typeof detail.percent === 'number') return `下载${detail.percent}%`;
	return `正在下载 ${current}/${total}`;
}

function safeHideLoading() {
	try {
		uni.hideLoading();
	} catch (e) {}
}

function withTimeout(promise, ms, fallback) {
	return new Promise((resolve) => {
		let settled = false;
		const timer = setTimeout(() => {
			if (settled) return;
			settled = true;
			resolve(fallback);
		}, ms);
		Promise.resolve(promise).then((val) => {
			if (settled) return;
			settled = true;
			clearTimeout(timer);
			resolve(val);
		}).catch(() => {
			if (settled) return;
			settled = true;
			clearTimeout(timer);
			resolve(fallback);
		});
	});
}

/**
 * 保存到相册，失败且属于权限问题时引导用户开启权限并重试一次。
 *
 * 背景（本次修复）：原来的做法是先 ensureAlbumPermission() 做前置校验，
 * 只要 getSetting/authorize 任一环节异常就判定“无权限”并中止整个保存流程，
 * 结果在小程序里（含开发者工具）会出现「明明能保存却一直提示保存失败」。
 *
 * 现在改为「先保存、再补救」：
 * 1) 直接调用 saveImageToPhotosAlbum / saveVideoToPhotosAlbum；
 * 2) 只有错误确实属于权限被拒时，才弹「去设置」引导；
 * 3) 用户开启权限后重试一次，成功即返回，失败则把原始错误抛给上层走 fallback。
 *
 * @param {String} filePath 本地文件路径（临时文件或包内拷贝）
 * @param {'image'|'video'} type 媒体类型
 * @returns {Promise<void>} 保存成功 resolve；最终失败 reject
 */
async function saveTempMediaToAlbumWithPermission(filePath, type) {
	// 保存前先把「虚拟临时路径」转成用户目录下的真实文件：
	// 开发者工具里 canvas 导出的是 http://tmp/... 这类虚拟路径，直接交给
	// saveImageToPhotosAlbum 会报「系统错误，错误码:-10」，转存后即可正常保存。
	const savablePath = await toSavableLocalPath(filePath);
	try {
		await saveTempMediaToAlbum(savablePath, type);
		return;
	} catch (err) {
		if (!isAlbumPermissionError(err)) throw err;
		// 权限被拒：引导开启后重试一次
		const granted = await requestAlbumPermission();
		if (!granted) throw err;
		await saveTempMediaToAlbum(savablePath, type);
	}
}

/**
 * 把开发者工具的虚拟临时路径（http://tmp/、http://usr/）转存为用户目录下的真实文件。
 *
 * <p>背景：微信开发者工具里 canvas 导出的海报路径形如 `http://tmp/xxx.png`，
 * 这是工具内部的虚拟路径，直接传给 `saveImageToPhotosAlbum` 会返回
 * 「系统错误，错误码:-10」；先复制/写入 `wx.env.USER_DATA_PATH` 再保存即可正常落相册。</p>
 *
 * <p>真机上的 `wxfile://...` 本身已是真实文件，原样返回，不做多余拷贝。</p>
 *
 * @param {String} filePath 原始文件路径
 * @returns {Promise<String>} 可直接用于相册保存的路径（转存失败时返回原路径）
 */
async function toSavableLocalPath(filePath) {
	// #ifdef MP-WEIXIN
	const path = String(filePath || '');
	if (!/^https?:\/\/(tmp|usr)\//i.test(path)) return filePath;
	try {
		const fs = uni.getFileSystemManager();
		const userDataPath = (typeof wx !== 'undefined' && wx.env && wx.env.USER_DATA_PATH) || '';
		if (!fs || !userDataPath) return filePath;
		const extMatch = /\.(png|jpe?g|gif|webp|mp4|mov)$/i.exec(path);
		const ext = extMatch ? `.${extMatch[1].toLowerCase()}` : '.png';
		const destPath = `${userDataPath}/save_${Date.now()}_${Math.floor(Math.random() * 1000)}${ext}`;

		// 先 readFile(base64) + writeFile：开发者工具里 copyFile 从虚拟路径复制可能得到空文件，
		// 空文件再保存就会报「系统错误，错误码:-10000」。写入后校验大小，为 0 才退回 copyFile。
		try {
			const base64 = await new Promise((resolve) => {
				fs.readFile({
					filePath: path,
					encoding: 'base64',
					success: (r) => resolve(r && r.data ? r.data : ''),
					fail: () => resolve('')
				});
			});
			if (base64) {
				await new Promise((resolve, reject) => {
					fs.writeFile({ filePath: destPath, data: base64, encoding: 'base64', success: resolve, fail: reject });
				});
				const size = await getLocalFileSize(fs, destPath);
				if (size > 0) return destPath;
			} else {
				console.warn('[download] readFile 未读到内容，改用 copyFile', path);
			}
		} catch (readErr) {
			console.warn('[download] readFile 转存失败，改用 copyFile', readErr);
		}

		// 兜底：copyFile
		await new Promise((resolve, reject) => {
			fs.copyFile({ srcPath: path, destPath, success: resolve, fail: reject });
		});
		const copySize = await getLocalFileSize(fs, destPath);
		if (copySize > 0) return destPath;
		return filePath;
	} catch (e) {
		console.warn('[download] 虚拟路径转存失败，仍用原路径保存', e);
		return filePath;
	}
	// #endif
	// #ifndef MP-WEIXIN
	return filePath;
	// #endif
}

/**
 * 读取本地文件大小（用于校验转存结果是否为空文件）。
 * 各基础库对 stat 的参数名不一致，失败一律返回 0，调用方据此决定是否走兜底。
 *
 * @param {Object} fs FileSystemManager 实例
 * @param {String} filePath 文件路径
 * @returns {Promise<Number>} 字节数；读取失败返回 0
 */
function getLocalFileSize(fs, filePath) {
	return new Promise((resolve) => {
		if (!fs || typeof fs.stat !== 'function') {
			resolve(0);
			return;
		}
		fs.stat({
			path: filePath,
			success: (res) => {
				const stats = (res && res.stats) || {};
				resolve(Number(stats.size) || 0);
			},
			fail: () => resolve(0)
		});
	});
}

// 并发保护：批量保存时多个文件会同时失败，只弹一次授权引导
let albumPermissionPrompting = null;

/**
 * 弹出「去设置」引导并打开小程序设置页，返回用户最终是否授予相册权限。
 * 同一时间只会有一个引导弹窗；APP 端没有该授权模型，直接返回 false（由系统权限弹窗处理）。
 *
 * @returns {Promise<Boolean>} true=已授权，false=未授权/用户取消
 */
function requestAlbumPermission() {
	// #ifdef APP-PLUS
	// APP 端没有 openSetting 授权模型，交给 guideToAppSettingIfNeeded 引导去系统设置
	return Promise.resolve(false);
	// #endif

	// #ifndef APP-PLUS
	if (albumPermissionPrompting) return albumPermissionPrompting;
	albumPermissionPrompting = new Promise((resolve) => {
		uni.showModal({
			title: '需要相册权限',
			content: '保存图片/视频到相册需要授权，请点击「去设置」开启相册权限后重试',
			confirmText: '去设置',
			cancelText: '取消',
			success: (modalRes) => {
				if (!modalRes.confirm) {
					resolve(false);
					return;
				}
				uni.openSetting({
					success: (settingRes) => {
						resolve(!!(settingRes && settingRes.authSetting && settingRes.authSetting['scope.writePhotosAlbum']));
					},
					fail: () => resolve(false)
				});
			},
			fail: () => resolve(false)
		});
	}).then((granted) => {
		albumPermissionPrompting = null;
		return granted;
	});
	return albumPermissionPrompting;
	// #endif
}

/** 判断错误是否为「相册/存储权限被拒」。系统给的 errMsg 各端措辞不一，这里做关键词匹配。 */
function isAlbumPermissionError(error) {
	const msg = String((error && (error.errMsg || error.message || error)) || '').toLowerCase();
	if (!msg) return false;
	return (
		msg.indexOf('auth') >= 0 ||
		msg.indexOf('permission') >= 0 ||
		msg.indexOf('deny') >= 0 ||
		msg.indexOf('denied') >= 0
	);
}

/** APP 端打开本应用的系统设置页（相册权限被拒后系统不再自动弹，只能引导用户自己去开）。 */
function openAppPermissionSetting() {
	// #ifdef APP-PLUS
	try {
		const platform = (uni.getSystemInfoSync() || {}).platform || '';
		if (platform === 'ios') {
			plus.runtime.openURL('app-settings:');
			return;
		}
		if (!plus.android) return;
		const main = plus.android.runtimeMainActivity();
		if (!main) return;
		const Intent = plus.android.importClass('android.content.Intent');
		const Uri = plus.android.importClass('android.net.Uri');
		const intent = new Intent('android.settings.APPLICATION_DETAILS_SETTINGS');
		intent.setData(Uri.fromParts('package', main.getPackageName(), null));
		main.startActivity(intent);
	} catch (e) {
		console.warn('[download] 打开应用设置失败', e && (e.errMsg || e.message || e));
	}
	// #endif
}

/** 同一个时间窗内只提示一次：批量下载时多个文件会连续失败，不能连弹好几个弹窗。 */
let appSettingGuideShownAt = 0;

/**
 * APP 端保存失败且看起来是权限问题时，引导用户去系统设置开启。
 *
 * <p>小程序端拒绝权限后有 uni.openSetting 引导；APP 端没有等价能力，
 * 系统也不会再次弹窗，所以必须自己给一次入口，否则用户会一直卡在「下载不了」。</p>
 */
function guideToAppSettingIfNeeded(error) {
	// #ifdef APP-PLUS
	if (!isAlbumPermissionError(error)) return;
	const now = Date.now();
	if (now - appSettingGuideShownAt < 3000) return;
	appSettingGuideShownAt = now;
	uni.showModal({
		title: '需要相册权限',
		content: '保存到相册被系统拒绝，请到系统设置里开启相册/存储权限后重试',
		confirmText: '去设置',
		cancelText: '取消',
		success: (res) => {
			if (res.confirm) openAppPermissionSetting();
		}
	});
	// #endif
}

function downloadMediaFile(url, type, onFileProgress) {
	if (type === 'video') return downloadVideoFile(url, onFileProgress);
	return downloadToTempPath(url, 'image');
}

function videoLocalPath() {
	const name = `v_${Date.now()}_${Math.floor(Math.random() * 1000)}.mp4`;
	// #ifdef MP-WEIXIN
	try {
		if (typeof wx !== 'undefined' && wx.env && wx.env.USER_DATA_PATH) {
			return `${wx.env.USER_DATA_PATH}/${name}`;
		}
	} catch (e) {}
	// #endif
	// #ifdef APP-PLUS
	return `_doc/${name}`;
	// #endif
	return '';
}

function removeOwnedFile(filePath) {
	if (!filePath || !/\/v_\d+_\d+\.mp4$/.test(String(filePath)) && !/^_doc\/v_\d+_\d+\.mp4$/.test(String(filePath))) return;
	try {
		const fs = uni.getFileSystemManager && uni.getFileSystemManager();
		if (!fs || typeof fs.unlink !== 'function') return;
		fs.unlink({ filePath, fail() {} });
	} catch (e) {}
}

function headerValue(res, name) {
	const headers = (res && (res.header || res.headers)) || {};
	const key = Object.keys(headers).find((item) => String(item).toLowerCase() === name);
	return key ? String(headers[key] || '') : '';
}

function requestBuffer(url, header, timeout) {
	return new Promise((resolve, reject) => {
		uni.request({
			url,
			method: 'GET',
			header,
			responseType: 'arraybuffer',
			timeout,
			success: (res) => resolve(res),
			fail: (err) => reject(err || new Error('request fail'))
		});
	});
}

function writeChunk(filePath, data, append) {
	const fs = uni.getFileSystemManager();
	return new Promise((resolve, reject) => {
		const api = append ? fs.appendFile : fs.writeFile;
		api.call(fs, {
			filePath,
			data,
			success: () => resolve(),
			fail: (err) => reject(err || new Error('write fail'))
		});
	});
}

async function probeVideoSize(url) {
	const res = await requestBuffer(url, { Range: 'bytes=0-0' }, 20000);
	if (!res || res.statusCode !== 206) return 0;
	const match = /\/(\d+)\s*$/.exec(headerValue(res, 'content-range'));
	const total = match ? Number(match[1]) : 0;
	return total > 0 ? total : 0;
}

async function downloadVideoByRange(url, total, onFileProgress) {
	const filePath = videoLocalPath();
	if (!filePath || typeof uni.getFileSystemManager !== 'function') {
		throw new Error('no local file path');
	}
	let lastPercent = -1;
	const emit = (loaded) => {
		const percent = Math.max(0, Math.min(99, Math.floor((loaded / total) * 100)));
		if (!onFileProgress || percent === lastPercent) return;
		lastPercent = percent;
		onFileProgress({ percent, phase: 'download' });
	};
	try {
		for (let start = 0; start < total; start += VIDEO_CHUNK_BYTES) {
			const end = Math.min(start + VIDEO_CHUNK_BYTES, total) - 1;
			let res = null;
			let lastErr = null;
			for (let attempt = 0; attempt < 2; attempt++) {
				try {
					res = await requestBuffer(url, { Range: `bytes=${start}-${end}` }, 60000);
					lastErr = null;
					break;
				} catch (err) {
					lastErr = err;
				}
			}
			const size = res && res.data && res.data.byteLength;
			if (lastErr || !res || res.statusCode !== 206 || size !== end - start + 1) {
				throw lastErr || new Error('range chunk failed');
			}
			await writeChunk(filePath, res.data, start > 0);
			emit(end + 1);
		}
		return filePath;
	} catch (err) {
		removeOwnedFile(filePath);
		throw err;
	}
}

async function downloadVideoFile(url, onFileProgress) {
	try {
		const total = await probeVideoSize(url);
		if (total >= VIDEO_RANGE_MIN_BYTES && total <= VIDEO_RANGE_MAX_BYTES) {
			return await downloadVideoByRange(url, total, onFileProgress);
		}
	} catch (e) {
		console.warn('[download] video range failed', e && (e.errMsg || e.message || e));
	}
	return downloadToTempPath(url, 'video', onFileProgress);
}

function downloadToTempPath(url, type, onFileProgress) {
	const isVideo = type === 'video';
	const idleMs = isVideo ? VIDEO_IDLE_TIMEOUT_MS : 12000;
	const hardMs = isVideo ? VIDEO_HARD_TIMEOUT_MS : 20000;
	const filePath = isVideo ? videoLocalPath() : '';
	return new Promise((resolve) => {
		let settled = false;
		let timer = null;
		let task = null;
		let lastWritten = 0;
		let lastPercent = -1;
		const finish = (val) => {
			if (settled) return;
			settled = true;
			if (timer) clearTimeout(timer);
			if (hardTimer) clearTimeout(hardTimer);
			if (!val && filePath) removeOwnedFile(filePath);
			resolve(val);
		};
		const abortTask = () => {
			if (task && typeof task.abort === 'function') {
				try { task.abort(); } catch (e) {}
			}
		};
		const armIdleTimer = () => {
			if (timer) clearTimeout(timer);
			timer = setTimeout(() => {
				abortTask();
				finish(null);
			}, idleMs);
		};
		const hardTimer = setTimeout(() => {
			abortTask();
			finish(null);
		}, hardMs);
		armIdleTimer();
		const payload = {
			url,
			timeout: hardMs,
			success: (res) => {
				const path = (res && (res.filePath || res.tempFilePath)) || '';
				finish(res && res.statusCode === 200 && path ? path : null);
			},
			fail: () => finish(null)
		};
		if (filePath) payload.filePath = filePath;
		task = uni.downloadFile(payload);
		if (task && typeof task.onProgressUpdate === 'function') {
			task.onProgressUpdate((res) => {
				const written = Number(res && res.totalBytesWritten) || 0;
				const percent = Math.max(0, Math.min(99, Math.round(Number(res && res.progress) || 0)));
				if (!isVideo || written > lastWritten || percent > lastPercent) {
					lastWritten = Math.max(lastWritten, written);
					armIdleTimer();
				}
				if (!isVideo || !onFileProgress || percent === lastPercent) return;
				lastPercent = percent;
				onFileProgress({ percent, phase: 'download' });
			});
		}
	});
}

function saveTempMediaToAlbum(filePath, type) {
	return new Promise((resolve, reject) => {
		const save = type === 'video' ? uni.saveVideoToPhotosAlbum : uni.saveImageToPhotosAlbum;
		if (typeof save !== 'function') {
			reject(new Error(`${type} album API unavailable`));
			return;
		}
		let settled = false;
		const timer = setTimeout(() => {
			if (settled) return;
			settled = true;
			reject(new Error('save album timeout'));
		}, SAVE_ALBUM_TIMEOUT_MS);
		save.call(uni, {
			filePath,
			success: (res) => {
				if (settled) return;
				settled = true;
				clearTimeout(timer);
				resolve(res);
			},
			fail: (err) => {
				if (settled) return;
				settled = true;
				clearTimeout(timer);
				reject(err);
			}
		});
	});
}
