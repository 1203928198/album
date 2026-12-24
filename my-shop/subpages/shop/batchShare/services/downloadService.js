/**
 * 批量分享页 - 下载服务
 *
 * 【需求背景】5、分享模块（发布商品分享 + 批量分享）→ 批量分享 → 8.包含视频的商品，修复下载失败。
 *
 * 【改动前的问题】本文件原先是一份与 utils/downloadUtil.js 平行的"简化版"下载实现，
 * 只有 uni.downloadFile + saveImageToPhotosAlbum/saveVideoToPhotosAlbum 两步，导致：
 *   1) H5 端：handleH5Download 只 window.open 第一张"图片"，视频既不打开也不下载；
 *      当所选商品只有视频（imageUrls 为空）时甚至什么都不做，却仍提示"已在新标签页
 *      打开，可右键另存为"，用户看到的就是"点了下载没反应 / 下载失败"。
 *   2) 小程序/APP 端：视频没有单独处理——没有超时、没有分段重试、没有相册授权申请。
 *      视频体积偏大或网络抖动时 uni.downloadFile 直接失败；首次保存时
 *      saveVideoToPhotosAlbum 因未授权也会失败；失败后界面还停在"正在下载"。
 *
 * 【改动方式】统一委托给 utils/downloadUtil.js —— 该实现已在商品分享面板/动态列表
 * 验证过：视频走分段 Range 下载（带进度、失败重试）、带空闲/硬超时、保存前申请相册
 * 权限，APP 端权限被拒还能引导去系统设置。本文件只保留批量分享页需要的函数签名与
 * 返回结构，避免两套下载逻辑继续各自漂移。
 *
 * 【影响范围】仅批量分享页（subpages/shop/batchShare）的"批量下载"按钮；
 * 其他页面仍直接使用 utils/downloadUtil.js，行为不变。
 */
import {
	downloadSingleMedia as downloadMediaFile,
	batchDownloadMedia,
	formatDownloadLoadingTitle
} from '@/utils/downloadUtil.js';

// #ifdef H5
/**
 * H5 端超时：视频普遍比图片大，单独放宽，避免大视频被误判为下载失败。
 * （downloadUtil 里 H5 图片下载是 25s；这里按类型区分）
 */
const H5_VIDEO_TIMEOUT_MS = 120000;
const H5_IMAGE_TIMEOUT_MS = 30000;

/**
 * 触发浏览器下载：把 blob 地址挂到 <a download> 上点一下。
 * 仅 H5 使用，非 H5 平台编译时整段会被剔除。
 * @param {string} url blob 地址
 * @param {string} filename 下载文件名
 */
function h5TriggerDownload(url, filename) {
	const a = document.createElement('a');
	a.href = url;
	a.download = filename;
	a.style.display = 'none';
	document.body.appendChild(a);
	a.click();
	setTimeout(() => {
		if (a.parentNode) a.parentNode.removeChild(a);
	}, 100);
}

/**
 * H5 端下载单个文件（uni.downloadFile 取回 blob → <a download> 落盘）
 *
 * 与 downloadUtil 的 h5Download 相比多了一个按类型放宽的超时，并且返回布尔值，
 * 方便批量下载时统计失败项、逐项决定是否回退。
 *
 * @param {string} url 远程文件地址
 * @param {string} filename 下载文件名
 * @param {number} timeoutMs 超时毫秒数
 * @returns {Promise<boolean>} true=已触发浏览器下载
 */
function h5DownloadFile(url, filename, timeoutMs) {
	return new Promise((resolve) => {
		let settled = false;
		const finish = (val) => {
			if (settled) return;
			settled = true;
			clearTimeout(timer);
			resolve(val);
		};
		// 自己再加一层超时兜底：部分浏览器内核里 uni.downloadFile 的 timeout 参数
		// 不生效，不兜底会让批量下载整体卡住。
		const timer = setTimeout(() => finish(false), timeoutMs);
		uni.downloadFile({
			url,
			timeout: timeoutMs,
			success: (res) => {
				if (res && res.statusCode === 200 && res.tempFilePath) {
					h5TriggerDownload(res.tempFilePath, filename);
					finish(true);
					return;
				}
				finish(false);
			},
			fail: () => finish(false)
		});
	});
}
// #endif

/**
 * 下载单个媒体文件
 *
 * 保留原函数签名（url + type）供模块内/历史调用方使用：
 *   - H5：走浏览器下载（图片、视频一视同仁）
 *   - 小程序/APP：交给 downloadUtil（含相册授权、超时、视频分段下载）
 *
 * @param {string} url 媒体地址
 * @param {'image'|'video'} type 媒体类型
 * @returns {Promise<void>} 失败时 reject
 */
export function downloadSingleMedia(url, type = 'image') {
	// #ifdef H5
	return h5DownloadFile(
		url,
		`share_${Date.now()}${type === 'video' ? '.mp4' : '.jpg'}`,
		type === 'video' ? H5_VIDEO_TIMEOUT_MS : H5_IMAGE_TIMEOUT_MS
	).then((ok) => {
		if (!ok) throw new Error('下载失败');
	});
	// #endif

	// #ifndef H5
	return downloadMediaFile(url, { type }).then((result) => {
		if (result !== 'success') throw new Error('下载失败');
	});
	// #endif
}

// #ifdef H5
/**
 * H5 端批量下载
 *
 * 改动点：原实现只处理图片（window.open 第一张图），视频被完全忽略；现在逐个文件
 * 真正触发浏览器下载（图片 + 视频），失败的项再统一回退——打开第一个失败文件并把
 * 全部失败链接复制到剪贴板，保证用户无论如何都能拿到素材。
 *
 * @param {Array<{url: string, type: 'image'|'video'}>} mediaList 待下载媒体列表
 * @returns {Promise<void>}
 */
export async function handleH5Download(mediaList) {
	const list = (Array.isArray(mediaList) ? mediaList : []).filter((item) => item && item.url);
	if (list.length === 0) {
		uni.showToast({ title: '没有可下载的图片或视频', icon: 'none' });
		return;
	}

	let successCount = 0;
	const failedUrls = [];

	for (let i = 0; i < list.length; i++) {
		const item = list[i];
		const isVideo = item.type === 'video';
		uni.showLoading({ title: `正在下载 ${i + 1}/${list.length}`, mask: true });
		const ok = await h5DownloadFile(
			item.url,
			`share_${i + 1}_${Date.now()}${isVideo ? '.mp4' : '.jpg'}`,
			isVideo ? H5_VIDEO_TIMEOUT_MS : H5_IMAGE_TIMEOUT_MS
		);
		if (ok) {
			successCount++;
		} else {
			failedUrls.push(item.url);
		}
	}
	uni.hideLoading();

	if (failedUrls.length === 0) {
		uni.showToast({ title: `已触发 ${successCount} 个文件下载`, icon: 'success', duration: 2000 });
		return;
	}

	// 浏览器内下载失败（跨域未放开、视频过大超时等）：打开第一个失败文件，
	// 并把全部失败链接复制到剪贴板，用户可在新标签页右键"另存为"。
	try {
		if (typeof window !== 'undefined' && window.open) {
			window.open(failedUrls[0], '_blank');
		}
	} catch (e) {}
	try {
		uni.setClipboardData({ data: failedUrls.join('\n') });
	} catch (e) {}
	uni.showToast({
		title: successCount > 0
			? `成功 ${successCount} 个，${failedUrls.length} 个已打开/复制链接`
			: '下载失败，文件链接已复制，可在浏览器打开保存',
		icon: 'none',
		duration: 3500
	});
}
// #endif

// #ifndef H5
/**
 * 小程序/APP 端批量下载到相册
 *
 * 改动点：不再逐个调用简版 downloadSingleMedia，而是交给 downloadUtil 的
 * batchDownloadMedia —— 它会先统一申请相册权限，视频走分段 Range 下载（带进度、
 * 失败重试、空闲/硬超时），避免"视频稍大就失败、界面一直停在正在下载"。
 *
 * @param {Array<{url: string, type: 'image'|'video'}>} mediaList 待下载媒体列表
 * @returns {Promise<{successCount: number, failCount: number, failUrls: string[]}>}
 */
export async function handleBatchDownloadToAlbum(mediaList) {
	const list = (Array.isArray(mediaList) ? mediaList : []).filter((item) => item && item.url);
	if (list.length === 0) {
		return { successCount: 0, failCount: 0, failUrls: [] };
	}

	const urls = list.map((item) => item.url);
	const isVideoAt = (index) => list[index] && list[index].type === 'video';

	const { successCount, fallbackCount, fallbackUrls } = await batchDownloadMedia(urls, {
		// 类型按列表下标回传：batchDownloadMedia 只把 url 传回来，视频/图片的判定
		// 必须依赖调用方原始列表，不能靠扩展名猜（部分 CDN 地址不带 .mp4 后缀）。
		getType: (url, index) => (isVideoAt(index) ? 'video' : 'image'),
		getFilename: (url, index) => `share_${index + 1}_${Date.now()}${isVideoAt(index) ? '.mp4' : '.jpg'}`,
		onProgress: (current, total, detail) => {
			uni.showLoading({ title: formatDownloadLoadingTitle(current, total, detail), mask: false });
		}
	});
	uni.hideLoading();

	if (successCount > 0 && fallbackCount === 0) {
		uni.showToast({ title: `已保存 ${successCount} 个文件`, icon: 'success' });
	} else if (successCount > 0) {
		uni.showToast({ title: `成功 ${successCount} 个，失败 ${fallbackCount} 个`, icon: 'none', duration: 2500 });
	} else {
		uni.showToast({ title: '下载失败，请检查网络或相册权限', icon: 'none', duration: 2500 });
	}

	return { successCount, failCount: fallbackCount, failUrls: fallbackUrls };
}
// #endif
