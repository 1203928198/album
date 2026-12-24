/**
 * 平台公告「已查看进度线」（公告未读数专用）
 *
 * <p><b>背景</b>：管理端「公告发布」写的是 admin_article，新接口 {@code GET /public/announcements}
 * 直接读它；但 admin_article <b>没有“每个用户是否已读”的字段</b>，也不能为了一个红点新建已读表
 * （涉及建表、写路径、历史数据与清理策略，已与甲方确认本轮不做）。</p>
 *
 * <p><b>方案</b>：在小程序本地存一条「上次打开官方通知页时，看到的最新公告时间」，
 * 作为识别新公告的进度线；统计未读数时把这条时间随请求带给后端
 * （{@code GET /public/announcements/unread-count?lastSeenTime=...}），
 * 后端只数“比它更新”的公告。效果与常见站内公告一致：有新公告 → 红点出现；
 * 用户点进官方通知页看过 → 进度线前移 → 红点归零。</p>
 *
 * <p><b>为什么按身份分别存储</b>：买家只关心买家公告、卖家只关心卖家公告。
 * 若共用一条线，同一个账号在买家和卖家之间切换时，红点会被另一身份的进度错误地“吃掉”。
 * 因此存储键带上 audience（1=买家，2=卖家）。</p>
 *
 * <p><b>边界</b>：
 * <ul>
 *   <li>本地没有记录（首次使用/清缓存）→ 不传 lastSeenTime，后端按“全部公告未读”处理；</li>
 *   <li>时间格式固定 {@code yyyy-MM-dd HH:mm:ss}，与后端 LocalDateTime 解析格式一致；</li>
 *   <li>进度线只会前进不会后退：新时间早于已存时间时忽略，避免旧列表迟到的响应把红点重新点亮；</li>
 *   <li>本地存储失败（隐私模式/存储满）静默忽略，仅影响红点精度，不影响列表展示。</li>
 * </ul>
 * </p>
 *
 * <p>本模块是纯函数工具，不依赖页面实例，可被信箱首页与官方通知页同时引用。</p>
 */

/** 本地存储键前缀；完整键 = 前缀 + audience */
const STORAGE_KEY_PREFIX = '__public_announcement_seen__';

/** 合法的公告对象：1=买家公告，2=卖家公告 */
const VALID_AUDIENCES = [1, 2];

/**
 * 拼出某个身份的存储键。
 * @param {Number} audience 1=买家，2=卖家
 * @returns {String} 存储键
 */
function storageKey(audience) {
	return STORAGE_KEY_PREFIX + String(audience);
}

/**
 * 读取指定身份的进度线。
 * @param {Number} audience 1=买家，2=卖家；非法值直接返回空串
 * @returns {String} 形如 "2026-10-21 07:30:00"；没有记录时返回空串
 */
export function getAnnouncementSeenTime(audience) {
	if (VALID_AUDIENCES.indexOf(Number(audience)) === -1) return '';
	try {
		const value = uni.getStorageSync(storageKey(audience));
		return typeof value === 'string' ? value : '';
	} catch (e) {
		return '';
	}
}

/**
 * 把时间字符串规整为后端可解析的 "yyyy-MM-dd HH:mm:ss"。
 * 兼容后端返回的带 T 的 ISO 字符串（如 2026-10-17T15:57:03），
 * 后端约定只认空格分隔格式，带 T 会被判为非法从而“全部未读”，红点会一直不消失。
 * @param {String} value 任意时间字符串
 * @returns {String} 规范化后的时间；无法识别时返回空串
 */
export function normalizeSeenTime(value) {
	if (!value) return '';
	const text = String(value).trim().replace('T', ' ').replace(/\.\d+$/, '');
	// 只接受 yyyy-MM-dd HH:mm(:ss)? 格式，避免把垃圾数据写进存储
	const match = /^(\d{4}-\d{2}-\d{2}) (\d{2}:\d{2})(:\d{2})?$/.exec(text);
	if (!match) return '';
	return match[1] + ' ' + match[2] + (match[3] || ':00');
}

/**
 * 前进进度线（只会前进，不会后退）。
 *
 * <p>调用时机：官方通知页成功拿到第一页数据后，取“本次看到的公告里最新的一条发布时间”传入；
 * 不要用客户端当前时间 —— 客户端时钟可能落后于服务器，会导致新公告永远算不出来。</p>
 *
 * @param {Number} audience 1=买家，2=卖家
 * @param {String} time     公告发布时间（后端返回值，可为带 T 的格式）
 * @returns {String} 写入后的进度线；未写入时返回当前值
 */
export function advanceAnnouncementSeenTime(audience, time) {
	if (VALID_AUDIENCES.indexOf(Number(audience)) === -1) return '';
	const next = normalizeSeenTime(time);
	if (!next) return getAnnouncementSeenTime(audience);
	const current = getAnnouncementSeenTime(audience);
	// 字符串可直接比较大小（格式固定、定长），next 不晚于 current 时保持原值
	if (current && next <= current) return current;
	try {
		uni.setStorageSync(storageKey(audience), next);
	} catch (e) {
		console.warn('[公告进度线] 写入本地存储失败:', e);
	}
	return next;
}
