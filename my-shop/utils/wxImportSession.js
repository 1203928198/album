/**
 * App 端「从微信聊天选择图片」——借道自家小程序的一次性导入通道（仅 APP-PLUS 编译）。
 *
 * <h3>为什么是这套方案</h3>
 * <p>微信只在小程序里提供 {@code wx.chooseMessageFile}（选择某个会话里的聊天图片），
 * 没有向第三方 App 开放任何「读聊天文件」的能力；iOS 更因沙箱隔离完全不可能。
 * 因此 App 端走「借道自家小程序」：</p>
 * <ol>
 *   <li>{@code POST /wx/import-session} 建一个 10 分钟有效、一次性消费的导入会话；</li>
 *   <li>{@code GET /wx/urlScheme?path=&query=session=<sid>} 让后端用小程序 access_token
 *       生成 {@code weixin://dl/business/?t=xxx}，{@code plus.runtime.openURL} 唤起微信；</li>
 *   <li>用户在我们的小程序导入页选聊天文件、上传、点「确认导入」；</li>
 *   <li>本模块轮询会话（并在 App 回到前台时立即补查一次），拿到 committed 就
 *       {@code POST /wx/import-session/{sid}/consume} 取回文件列表，
 *       再逐个 {@code uni.downloadFile} 成本地临时文件，交给既有搜图上传链路。</li>
 * </ol>
 *
 * <h3>关键约束</h3>
 * <ul>
 *   <li><b>不在 App 内渲染任何微信内容</b>：App 只负责唤起微信与取回结果，合规、iOS/Android 通用；</li>
 *   <li><b>会话一次性</b>：consume 后端用 GETDEL 原子取删，重复取只会拿到 404；</li>
 *   <li><b>不阻塞页面</b>：调用方 await 本 Promise；用户不回来就超时返回可读错误，不弹假成功；</li>
 *   <li><b>未装微信 / Scheme 失败 / 超时</b>三条路径都返回明确 code，调用方统一提示。</li>
 * </ul>
 *
 * 使用方：{@code utils/imageSearchMulti.js#chooseImageSearchMedia}（wechatFile 来源在 App 的落地），
 * 仅通过 {@code #ifdef APP-PLUS} 引入，H5 / 小程序产物里不含本文件。
 */
import { get, post } from '@/utils/http';

/** 轮询间隔：1.5s（用户在小程序里点完「确认导入」后，App 侧最多 1.5s 就能感知） */
const POLL_INTERVAL_MS = 1500;
/** 等待上限：5 分钟（够用户在微信里翻会话、选图、上传，又不至于让 App 无限等待） */
const WAIT_TIMEOUT_MS = 5 * 60 * 1000;
/** App 回到前台的唤醒事件名（由 App.vue onShow 发出，用于立即补查一次，避免后台定时器被系统挂起） */
export const WX_IMPORT_APP_SHOW_EVENT = 'WX_IMPORT_APP_SHOW';

function fail(code, message) {
	return { ok: false, cancelled: false, code, message, files: [] };
}

/**
 * 微信是否已安装。
 *
 * <p>只在 Android 用 {@code isApplicationExist({pname:'com.tencent.mm'})} 预判；
 * <b>iOS 直接返回 true（不预判）</b>：iOS 的 canOpenURL 受 Info.plist
 * LSApplicationQueriesSchemes 白名单约束，项目没有显式配置白名单，
 * 预判会一律返回 false → 误报"未检测到微信"。iOS 交给 openURL 的失败回调兜底。
 * 任何异常都假定已安装，避免把"能用的场景"误拦。</p>
 */
function isWeixinInstalled() {
	try {
		if (typeof plus === 'undefined' || !plus.runtime) return true;
		let platform = '';
		try {
			platform = String((uni.getSystemInfoSync && uni.getSystemInfoSync().platform) || '').toLowerCase();
		} catch (e) {
			platform = '';
		}
		if (platform === 'ios') return true;
		if (typeof plus.runtime.isApplicationExist !== 'function') return true;
		return !!plus.runtime.isApplicationExist({ pname: 'com.tencent.mm', action: 'weixin://' });
	} catch (e) {
		return true;
	}
}

/**
 * 打开 scheme（带失败回调）。
 *
 * <p>{@code plus.runtime.openURL} 成功时没有回调，只有失败时才回调 errorCB，
 * 所以这里给一个短延迟：没有立即报错就认为"已发起唤起"。</p>
 *
 * <p><b>iOS 注意</b>：iOS 上 {@code isApplicationExist} 依赖 Info.plist 的
 * LSApplicationQueriesSchemes 白名单（uni-app 对应 manifest 的
 * {@code app-plus.distribute.ios.urlschemewhitelist}）。项目当前没有显式配置，
 * 若用它做预判会误报"未安装微信"，因此 iOS 不做预判，交给 openURL 的失败回调兜底。</p>
 *
 * @param {String} scheme weixin://dl/business/?t=xxx
 * @returns {Promise<{ok: Boolean, message: String}>}
 */
function openUrlSafely(scheme) {
	return new Promise((resolve) => {
		let settled = false;
		const settle = (ok, message) => {
			if (settled) return;
			settled = true;
			resolve({ ok, message: message || '' });
		};
		try {
			plus.runtime.openURL(scheme, (error) => {
				settle(false, (error && (error.message || error.description)) || '未检测到微信客户端或无法打开微信');
			});
			setTimeout(() => settle(true, ''), 600);
		} catch (e) {
			settle(false, (e && e.message) || '无法打开微信');
		}
	});
}

/**
 * 打开微信里的小程序导入页。
 *
 * @param {Object} session 创建会话接口返回的数据（含 miniProgramPath / miniProgramQuery）
 * @returns {Promise<{ok: Boolean, message: String}>}
 */
async function openMiniProgramImportPage(session) {
	const path = session && session.miniProgramPath;
	const query = session && session.miniProgramQuery;
	if (!path) return { ok: false, message: '导入页配置缺失，请升级 App 后重试' };
	try {
		const res = await get('/wx/urlScheme', { path, query }, { showLoading: false, showError: false });
		const scheme = res && res.data && res.data.urlScheme;
		if (!scheme) return { ok: false, message: '唤起微信失败，请稍后重试' };
		// 用 openURL 打开 scheme：微信会直接进入小程序该页面（不经过微信首页）
		return await openUrlSafely(scheme);
	} catch (e) {
		return { ok: false, message: (e && (e.message || e.errMsg)) || '唤起微信失败，请稍后重试' };
	}
}

/**
 * 等待小程序提交（轮询会话状态）。
 *
 * <p>同时监听 App onShow 事件立即补查一次：App 在后台时部分机型会挂起 JS 定时器，
 * 用户切回来时靠这次补查立刻拿到结果，不必再等下一个 tick。</p>
 *
 * @param {String} sessionId 会话号
 * @param {Number} timeoutMs 等待上限
 * @returns {Promise<{ok: Boolean, code: String, message: String}>}
 */
function waitForCommit(sessionId, timeoutMs) {
	return new Promise((resolve) => {
		const startedAt = Date.now();
		let finished = false;
		let timer = null;

		const cleanup = () => {
			finished = true;
			if (timer) clearTimeout(timer);
			try {
				uni.$off(WX_IMPORT_APP_SHOW_EVENT, onAppShow);
			} catch (e) {
				/* 忽略：事件总线不可用不影响主流程 */
			}
		};

		const finish = (result) => {
			if (finished) return;
			cleanup();
			resolve(result);
		};

		const check = async () => {
			if (finished) return;
			try {
				const res = await get(`/wx/import-session/${sessionId}`, {}, { showLoading: false, showError: false });
				const data = (res && res.data) || {};
				if (data.status === 'committed') {
					finish({ ok: true, code: 'committed', message: '' });
					return;
				}
			} catch (e) {
				// 404 说明会话已过期/已被消费：直接结束，别再空转
				const code = e && (e.code || (e.data && e.data.code));
				if (Number(code) === 404) {
					finish({
						ok: false,
						code: 'session_expired',
						message: '导入会话已过期，请重新发起导入'
					});
					return;
				}
				// 其它异常（网络抖动）继续等，不打断用户
			}
			if (Date.now() - startedAt >= timeoutMs) {
				finish({ ok: false, code: 'timeout', message: '没有收到从微信导入的图片，请重试' });
				return;
			}
			timer = setTimeout(check, POLL_INTERVAL_MS);
		};

		function onAppShow() {
			// 立即补查一次（不等下一个 tick）
			if (!finished) check();
		}

		try {
			uni.$on(WX_IMPORT_APP_SHOW_EVENT, onAppShow);
		} catch (e) {
			/* 忽略 */
		}
		check();
	});
}

/**
 * 把会话里的远程文件下载成本地临时文件。
 *
 * <p>为什么必须下载：既有搜图链路是 {@code uni.uploadFile}（multipart 上传本地文件），
 * 只认本地路径；远程 URL 无法直接作为 filePath。</p>
 *
 * @param {Array} files 后端返回的文件列表 [{url,name,size,mediaType}]
 * @returns {Promise<{files: Array, failures: Number}>}
 */
async function downloadFiles(files) {
	const result = [];
	let failures = 0;
	for (const file of files || []) {
		if (!file || !file.url) {
			failures += 1;
			continue;
		}
		try {
			const downloaded = await new Promise((resolve, reject) => {
				uni.downloadFile({
					url: file.url,
					success: (res) => (res && res.statusCode === 200 && res.tempFilePath ? resolve(res.tempFilePath) : reject(new Error('下载失败'))),
					fail: (err) => reject(err)
				});
			});
			result.push({
				tempFilePath: downloaded,
				name: file.name || '',
				size: file.size || 0,
				mediaType: file.mediaType === 'video' ? 'video' : 'image'
			});
		} catch (e) {
			failures += 1;
		}
	}
	return { files: result, failures };
}

/**
 * App 端从微信聊天导入图片（对外唯一入口）。
 *
 * @param {Object} options
 * @param {Number} [options.maxCount=9] 本次最多取几张（与搜图多选上限一致）
 * @returns {Promise<{ok: Boolean, code: String, message: String, files: Array, failures?: Number}>}
 *          files 元素：{ tempFilePath, name, size, mediaType }
 */
export async function importImageSearchFilesFromWechat(options = {}) {
	const maxCount = Math.max(1, Math.min(9, Number(options.maxCount) || 9));

	if (!isWeixinInstalled()) {
		return fail('wechat_not_installed', '未检测到微信客户端，请先安装微信');
	}

	let session;
	try {
		const res = await post('/wx/import-session', {}, { showLoading: false, showError: false });
		session = (res && res.data) || null;
	} catch (e) {
		return fail('create_failed', (e && (e.message || e.errMsg)) || '创建导入会话失败，请重试');
	}
	const sessionId = session && session.sessionId;
	if (!sessionId) return fail('create_failed', '创建导入会话失败，请重试');

	const opened = await openMiniProgramImportPage(session);
	if (!opened.ok) return fail('open_failed', opened.message);

	// 提示用户去微信里操作（App 已切到微信，这条提示用于"回来时"再看一眼，不影响跳转）
	try {
		uni.showToast({ title: '请在微信小程序中选择聊天图片', icon: 'none', duration: 2500 });
	} catch (e) {
		/* 忽略 */
	}

	const waited = await waitForCommit(sessionId, WAIT_TIMEOUT_MS);
	if (!waited.ok) return fail(waited.code || 'timeout', waited.message || '没有收到从微信导入的图片，请重试');

	let consumed;
	try {
		const res = await post(`/wx/import-session/${sessionId}/consume`, {}, { showLoading: false, showError: false });
		consumed = (res && res.data) || null;
	} catch (e) {
		return fail('consume_failed', (e && (e.message || e.errMsg)) || '取回导入文件失败，请重试');
	}
	const remoteFiles = (consumed && consumed.files) || [];
	if (!remoteFiles.length) return fail('empty', '没有收到可用的图片，请重试');

	const { files, failures } = await downloadFiles(remoteFiles.slice(0, maxCount));
	if (!files.length) return fail('download_failed', '导入的文件下载失败，请重试');
	return { ok: true, cancelled: false, code: 'ok', message: '', files, failures };
}

/**
 * 单图版本（首页 / 店铺页的「从微信聊天选择」走单图链路，与小程序端 count:1 的口径一致）。
 *
 * <p>这两个页面历史上是「选一张 → 立即上传识别」，没有多图候选列表，
 * 所以这里只取导入结果里的第一张图片，保持与它们原有流程一致。</p>
 *
 * @returns {Promise<{ok: Boolean, cancelled: Boolean, code: String, message: String, file: Object|null}>}
 *          file：{ tempFilePath, name, size, mediaType }
 */
export async function importOneImageSearchFileFromWechat() {
	const result = await importImageSearchFilesFromWechat({ maxCount: 1 });
	if (!result.ok) {
		return { ok: false, cancelled: !!result.cancelled, code: result.code, message: result.message, file: null };
	}
	const first = (result.files || [])[0] || null;
	if (!first) {
		return { ok: false, cancelled: false, code: 'empty', message: '没有收到可用的图片，请重试', file: null };
	}
	return { ok: true, cancelled: false, code: 'ok', message: '', file: first };
}
