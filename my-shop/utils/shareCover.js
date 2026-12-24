/**
 * 分享卡片封面合成工具。
 *
 * <p>微信小程序分享卡片只能带一张封面图，而业务上希望卡片展示「时间组前 N 件商品」，
 * 所以这里用 canvas 把多张商品图合成一张 5:4 的临时图片。</p>
 *
 * <p>版式沿用店铺页海报（page-poster）的视觉：白底黑字、圆形头像 + 昵称 + 认证小标 +
 * 「向你分享好物」、总数｜人气居中分隔、右侧「去逛逛」，下方 3 列商品图。</p>
 *
 * <p>两种版式：</p>
 * <ul>
 *   <li>卡片版式（默认）：传了 nickname 或 avatar 就启用。</li>
 *   <li>纯图版式（兜底）：都没有时退化成「多张商品图并排铺满」，
 *       保证封面永远能生成，不阻断分享。</li>
 * </ul>
 *
 * <p>注意：canvas 绘制网络图片依赖 downloadFile 合法域名；任何一步失败都返回空串，
 * 由调用方回退到默认封面。</p>
 */

import { getMediaType, getVideoPosterUrl } from './imageUrl.js';

const DEFAULT_WIDTH = 500;
const DEFAULT_HEIGHT = 400;
const DEFAULT_COLUMNS = 3;
// 卡片四周留白 + 图片之间的间距：留白能把几张图分开，避免挤成一整块
const DEFAULT_PADDING = 16;
const DEFAULT_GAP = 12;

// 版式配色（白底黑字，与店铺页海报保持一致）
const CANVAS_BG = '#ffffff';
const TEXT_COLOR = '#1f2229';
const LABEL_COLOR = '#9096a0';
// 「向你分享好物」沿用店铺页海报 .poster-user-tag 的橙黄文字色
const TAG_COLOR = 'rgba(231, 138, 15, 0.85)';
const ACTION_BG = '#07c160';
const AVATAR_PLACEHOLDER = '#e6e8ec';
// - 认证标蓝色，与 ShareModal 预览卡对勾（#2b85e4）同色
const VERIFIED_BG = '#2b85e4';
const DIVIDER_COLOR = '#e5e5e5';

// - 卡片数字风格对齐信箱/好友页（DIN Alternate 窄高数字）：
//   iOS 命中系统字体 DIN Alternate；Android 无 DIN，命中 sans-serif-condensed（Roboto Condensed，
//   系统自带窄体，视觉最接近 DIN）；中文无对应字形自动回退系统默认。纯系统字体，无需加载字体文件
const CARD_FONT_FAMILY = '"DIN Alternate", "sans-serif-condensed", sans-serif';

// 卡片版式尺寸（以 500x400 为基准，其它尺寸按比例缩放）
const CONTENT_INSET = 8;
// 头部（头像 + 昵称 + 认证标 + 标签）与数据区（总数/人气 + 按钮）各自的高度
const HEADER_HEIGHT = 76;
const STATS_HEIGHT = 84;
const AVATAR_RADIUS = 30;
const VERIFIED_RADIUS = 11;
const IMAGE_RADIUS = 8;
// 数据中心每一列的宽度（含与分隔线之间的空档）
const STATS_COLUMN_WIDTH = 200;
const DEFAULT_TAG_TEXT = '向你分享好物';
const DEFAULT_ACTION_TEXT = '去逛逛';
// 统计项默认值与店铺页海报卡片（poster-card）口径一致；数值未接入时留白
const DEFAULT_STATS = [
	{ label: '总数', value: '' },
	{ label: '人气', value: '' }
];

/** 取非负数字，非法值回退默认值 */
function resolveNumber(value, fallback) {
	const num = Number(value);
	return Number.isFinite(num) && num >= 0 ? num : fallback;
}

function loadImageInfo(src) {
	return new Promise(resolve => {
		uni.getImageInfo({
			src,
			success: resolve,
			// 不吞失败原因：需要区分 404 / downloadFile 域名未配置 / 超时，
			// 否则「商品图下载失败」只能靠猜。
			fail: (err) => {
				console.warn('[分享封面] 图片加载失败', src, (err && err.errMsg) || '');
				resolve(null);
			}
		});
	});
}

/** 图片信息是否可用于绘制 */
function isDrawableInfo(info) {
	return !!(info && info.path && info.width && info.height);
}

/**
 * 单张素材加载：视频地址 downloadFile/取图必然失败，
 * 换成服务端抽帧封面（同路径 jpeg / COS 快照 / OSS 截帧）再试一次。
 * 返回可直接绘制的图片信息，失败返回 null。
 */
async function loadThumbInfo(src) {
	const info = await loadImageInfo(src);
	if (isDrawableInfo(info)) return info;
	// 只有视频才需要换抽帧封面重试；普通图片失败就是失败
	if (getMediaType(src) !== 'video') return null;
	const poster = getVideoPosterUrl(src);
	if (!poster || poster === src) return null;
	const posterInfo = await loadImageInfo(poster);
	return isDrawableInfo(posterInfo) ? posterInfo : null;
}

/**
 * 加载封面素材：候选地址按顺序加载，跳过失败的图后仍凑满 columns 张。
 *
 * <p>候选地址可以比格子多（最多取 columns*2 张），这样个别商品图下载失败时
 * （视频地址、文件已删除、域名未加入 downloadFile 白名单等），
 * 后面的商品会前移补位，而不是在卡片上留一个空格子。</p>
 *
 * @param {String[]} urls 候选图地址，按顺序尝试
 * @param {Number} columns 需要凑满的张数
 * @returns {Promise<Object[]>} 按顺序排列的、可绘制的图片信息
 */
async function loadCoverThumbInfos(urls, columns) {
	const need = Math.max(1, columns);
	// 最多看 columns*2 张候选，避免候选过多拉长下载时间
	const limit = Math.min(urls.length, need * 2);
	const picked = [];
	let cursor = 0;
	// 凑不满就继续往后取候选：全成功时只下载 need 张，不浪费流量
	while (cursor < limit && picked.length < need) {
		const batch = urls.slice(cursor, Math.min(cursor + (need - picked.length), limit));
		cursor += batch.length;
		const infos = await Promise.all(batch.map(loadThumbInfo));
		infos.forEach(info => {
			if (info && picked.length < need) picked.push(info);
		});
	}
	return picked;
}

/** 居中裁切：保证图片填满单元格且不变形 */
function resolveSourceRect(info, cellWidth, height) {
	const scale = Math.max(cellWidth / info.width, height / info.height);
	const sourceWidth = cellWidth / scale;
	const sourceHeight = height / scale;
	return {
		sourceX: (info.width - sourceWidth) / 2,
		sourceY: (info.height - sourceHeight) / 2,
		sourceWidth,
		sourceHeight
	};
}

/**
 * 旧版 canvas（uni.createCanvasContext）没有 measureText，
 * 这里按字符估算宽度：非 ASCII（中文/全角）算一个字宽，其余算 0.55 字宽。
 */
function estimateCharWidth(char, fontSize, bold) {
	if (!char) return 0;
	const base = /[^\x00-\xff]/.test(char) ? fontSize : fontSize * 0.55;
	// - 粗体字面更宽，按 8% 估余量，避免截断位置/徽标定位依据偏窄
	return bold ? base * 1.08 : base;
}

function measureTextWidth(text, fontSize, bold) {
	return String(text || '').split('').reduce(
		(total, char) => total + estimateCharWidth(char, fontSize, bold), 0
	);
}

/** 超出宽度才截断并补省略号；整段放得下时原样返回 */
function clipText(text, fontSize, maxWidth, bold) {
	const raw = String(text === undefined || text === null ? '' : text);
	if (!raw) return '';
	if (measureTextWidth(raw, fontSize, bold) <= maxWidth) return raw;

	const chars = raw.split('');
	const ellipsisWidth = fontSize;
	let result = '';
	let used = 0;
	for (let i = 0; i < chars.length; i += 1) {
		const charWidth = estimateCharWidth(chars[i], fontSize, bold);
		if (used + charWidth + ellipsisWidth > maxWidth) break;
		result += chars[i];
		used += charWidth;
	}
	return result ? `${result}…` : '';
}

/** 统计项归一化：最多两项，label 为空则丢弃，数量未接入时 value 留空 */
function normalizeStats(input) {
	const list = Array.isArray(input) ? input : [];
	const result = [];
	for (let i = 0; i < list.length && result.length < 2; i += 1) {
		const item = list[i] || {};
		const label = String(item.label || '').trim();
		if (!label) continue;
		const rawValue = item.value;
		result.push({
			label,
			value: rawValue === undefined || rawValue === null ? '' : String(rawValue).trim()
		});
	}
	return result.length ? result : DEFAULT_STATS;
}

/** 圆角矩形路径（旧版 canvas 无 roundRect，手动用 arc 拼） */
function traceRoundedRect(ctx, x, y, width, height, radius) {
	const r = Math.max(0, Math.min(radius, width / 2, height / 2));
	const right = x + width;
	const bottom = y + height;
	ctx.beginPath();
	ctx.moveTo(x + r, y);
	ctx.lineTo(right - r, y);
	ctx.arc(right - r, y + r, r, -Math.PI / 2, 0);
	ctx.lineTo(right, bottom - r);
	ctx.arc(right - r, bottom - r, r, 0, Math.PI / 2);
	ctx.lineTo(x + r, bottom);
	ctx.arc(x + r, bottom - r, r, Math.PI / 2, Math.PI);
	ctx.lineTo(x, y + r);
	ctx.arc(x + r, y + r, r, Math.PI, Math.PI * 1.5);
	ctx.closePath();
}

/** 设置字号与字重：旧版 canvas 只有 setFontSize，字重走 font 属性（不支持的端仅丢失粗细） */
function applyFont(ctx, fontSize, weight) {
	ctx.setFontSize(fontSize);
	ctx.font = `${weight || 'normal'} ${fontSize}px ${CARD_FONT_FAMILY}`;
}

/** 圆形头像：先铺灰底，再按圆形裁切绘制，避免头像下载失败时位置空一块 */
function paintAvatar(ctx, info, centerX, centerY, radius) {
	ctx.save();
	ctx.beginPath();
	ctx.arc(centerX, centerY, radius, 0, Math.PI * 2);
	ctx.closePath();
	ctx.setFillStyle(AVATAR_PLACEHOLDER);
	ctx.fill();
	if (info && info.path && info.width && info.height) {
		ctx.clip();
		const rect = resolveSourceRect(info, radius * 2, radius * 2);
		ctx.drawImage(info.path, rect.sourceX, rect.sourceY, rect.sourceWidth, rect.sourceHeight,
			centerX - radius, centerY - radius, radius * 2, radius * 2);
	}
	ctx.restore();
}

/** 店铺认证小标：蓝底白对勾（对应海报里的 checkmark-circle-fill） */
function paintVerifiedBadge(ctx, centerX, centerY, radius) {
	ctx.beginPath();
	ctx.arc(centerX, centerY, radius, 0, Math.PI * 2);
	ctx.closePath();
	ctx.setFillStyle(VERIFIED_BG);
	ctx.fill();

	ctx.beginPath();
	ctx.moveTo(centerX - radius * 0.44, centerY + radius * 0.02);
	ctx.lineTo(centerX - radius * 0.1, centerY + radius * 0.36);
	ctx.lineTo(centerX + radius * 0.5, centerY - radius * 0.34);
	ctx.setStrokeStyle('#ffffff');
	ctx.setLineWidth(Math.max(1, radius * 0.28));
	ctx.setLineCap('round');
	ctx.setLineJoin('round');
	ctx.stroke();
}

/** 圆角商品图 */
function paintThumb(ctx, info, x, y, width, height, radius) {
	ctx.save();
	traceRoundedRect(ctx, x, y, width, height, radius);
	ctx.clip();
	const rect = resolveSourceRect(info, width, height);
	ctx.drawImage(info.path, rect.sourceX, rect.sourceY, rect.sourceWidth, rect.sourceHeight,
		x, y, width, height);
	ctx.restore();
}

/** 「向你分享好物」：与店铺页海报的 .poster-user-tag 一致 —— 橙黄色文字、无底色 */
function paintTag(ctx, text, x, centerY, fontSize) {
	ctx.setFillStyle(TAG_COLOR);
	applyFont(ctx, fontSize, 'normal');
	ctx.fillText(text, x, centerY);
}

/** 卡片版式：白底 + 头像/昵称/标签 → 总数｜人气 + 去逛逛 → 3 列商品图 */
function paintCardLayout(ctx, params) {
	const {
		width, height, padding, gap, columns,
		thumbInfos, avatarInfo, nickname, tagText, actionText, stats
	} = params;
	// 所有尺寸以 500 宽为基准等比缩放，改画布尺寸时版式不会走形
	const unit = width / DEFAULT_WIDTH;

	ctx.setFillStyle(CANVAS_BG);
	ctx.fillRect(0, 0, width, height);

	const inset = (padding + CONTENT_INSET) * unit;
	const contentLeft = inset;
	const contentRight = Math.max(inset + 1, width - inset);
	const contentTop = inset;
	const contentBottom = Math.max(inset + 1, height - inset);
	const contentWidth = contentRight - contentLeft;
	const headerHeight = HEADER_HEIGHT * unit;
	const statsHeight = STATS_HEIGHT * unit;

	ctx.setTextAlign('left');
	ctx.setTextBaseline('middle');

	// ── 头部：头像 + 昵称 + 认证标 + 「向你分享好物」 ──
	const avatarRadius = AVATAR_RADIUS * unit;
	const avatarCenterX = contentLeft + avatarRadius;
	const avatarCenterY = contentTop + avatarRadius;
	paintAvatar(ctx, avatarInfo, avatarCenterX, avatarCenterY, avatarRadius);

	const textLeft = avatarCenterX + avatarRadius + 16 * unit;
	const nameFontSize = 26 * unit;
	const verifiedRadius = VERIFIED_RADIUS * unit;
	const nameMaxWidth = Math.max(1, contentRight - textLeft - verifiedRadius * 2 - 8 * unit);
	const nameText = clipText(nickname, nameFontSize, nameMaxWidth, true);
	const nameCenterY = contentTop + 22 * unit;
	ctx.setFillStyle(TEXT_COLOR);
	// - 昵称/统计数字加粗，与 ShareModal 预览卡（.user-name/.stat-num 均 bold）一致
	applyFont(ctx, nameFontSize, 'bold');
	ctx.fillText(nameText, textLeft, nameCenterY);
	paintVerifiedBadge(ctx, textLeft + measureTextWidth(nameText, nameFontSize, true) + 6 * unit + verifiedRadius,
		nameCenterY, verifiedRadius);

	paintTag(ctx, tagText, textLeft, contentTop + 54 * unit, 18 * unit);

	// ── 数据区：总数 / 人气 + 去逛逛 ──
	const statsTop = contentTop + headerHeight;

	// 按钮右对齐，垂直居中于数据区
	const actionFontSize = 21 * unit;
	const actionTextWidth = measureTextWidth(actionText, actionFontSize);
	const actionHeight = 42 * unit;
	const actionWidth = actionTextWidth + 36 * unit;
	const actionX = contentRight - actionWidth;
	const actionY = statsTop + (statsHeight - actionHeight) / 2;
	ctx.setFillStyle(ACTION_BG);
	traceRoundedRect(ctx, actionX, actionY, actionWidth, actionHeight, actionHeight / 2);
	ctx.fill();
	ctx.setFillStyle('#ffffff');
	applyFont(ctx, actionFontSize, 'normal');
	ctx.fillText(actionText, actionX + (actionWidth - actionTextWidth) / 2, actionY + actionHeight / 2);

	// 统计项靠左分列，列间用竖线分隔；数值未接入时只留标签，上方数字区留白
	const statNumFontSize = 30 * unit;
	const statLabelFontSize = 17 * unit;
	const statNumCenterY = statsTop + 28 * unit;
	const statLabelCenterY = statsTop + 58 * unit;
	const columnWidth = STATS_COLUMN_WIDTH * unit;
	// 数据区右侧到「去逛逛」按钮之间的可用宽度：放不下才跳过，超长只截断
	const statsLimit = actionX - 14 * unit;
	// - 位置对齐店铺分享卡片（ShareModal 预览卡 .card-stats-row）：首列宽 88、分隔线两侧各 28
	const firstWidth = Math.max(88 * unit,
		measureTextWidth(String((stats[0] && stats[0].value) || ''), statNumFontSize, true));
	const dividerX = contentLeft + firstWidth + 28 * unit;
	stats.forEach((stat, index) => {
		// - 首列贴内容左边不动；人气从分隔线右侧 28 处开始，和店铺卡片一致
		const statX = index === 0 ? contentLeft : dividerX + 28 * unit;
		const maxWidth = Math.min(Math.max(1, columnWidth - 10 * unit), statsLimit - statX);
		if (maxWidth < 24 * unit) return;
		if (index > 0) {
			// 列间分隔线，与店铺卡片的 .stat-divider 对应
			ctx.setFillStyle(DIVIDER_COLOR);
			ctx.fillRect(dividerX, statsTop + 20 * unit, 1, 44 * unit);
		}
		if (stat.value) {
			ctx.setFillStyle(TEXT_COLOR);
			applyFont(ctx, statNumFontSize, 'bold');
			ctx.fillText(clipText(stat.value, statNumFontSize, maxWidth, true), statX, statNumCenterY);
		}
		ctx.setFillStyle(LABEL_COLOR);
		applyFont(ctx, statLabelFontSize, 'normal');
		ctx.fillText(clipText(stat.label, statLabelFontSize, maxWidth), statX, statLabelCenterY);
	});

	// ── 商品图：等宽平铺，图与图之间留出间距 ──
	const imageTop = statsTop + statsHeight;
	const imageHeight = Math.max(1, contentBottom - imageTop);
	const cellWidth = Math.max(1, (contentWidth - gap * (columns - 1)) / columns);
	let drawn = 0;
	thumbInfos.forEach((info, index) => {
		if (!info || !info.path || !info.width || !info.height) return;
		paintThumb(ctx, info, contentLeft + index * (cellWidth + gap), imageTop,
			cellWidth, imageHeight, IMAGE_RADIUS * unit);
		drawn += 1;
	});
	return drawn;
}

/** 纯图版式（兜底）：白底 + 多图并排铺满 */
function paintGridLayout(ctx, params) {
	const { width, height, padding, gap, columns, thumbInfos } = params;
	ctx.setFillStyle(CANVAS_BG);
	ctx.fillRect(0, 0, width, height);

	const innerWidth = Math.max(1, width - padding * 2);
	const innerHeight = Math.max(1, height - padding * 2);
	const cellWidth = Math.max(1, (innerWidth - gap * (columns - 1)) / columns);

	let drawn = 0;
	thumbInfos.forEach((info, index) => {
		if (!info || !info.path || !info.width || !info.height) return;
		const rect = resolveSourceRect(info, cellWidth, innerHeight);
		ctx.drawImage(info.path, rect.sourceX, rect.sourceY, rect.sourceWidth, rect.sourceHeight,
			padding + index * (cellWidth + gap), padding, cellWidth, innerHeight);
		drawn += 1;
	});
	return drawn;
}

/**
 * 合成分享卡片封面。
 *
 * @param {Object} options
 * @param {String} options.canvasId canvas 组件 id
 * @param {Object} [options.scope] 组件实例（在组件内使用 canvas 时必须传）
 * @param {String[]} options.urls 商品图地址，按顺序取前 columns 张；可多传几张，某张加载失败时用后面的补位
 * @param {Number} [options.width] 画布宽，默认 500
 * @param {Number} [options.height] 画布高，默认 400
 * @param {Number} [options.columns] 分栏数，默认 3
 * @param {Number} [options.padding] 内容相对画布的留白，默认 16
 * @param {Number} [options.gap] 商品图之间的间距，默认 12
 * @param {String} [options.avatar] 分享者头像（与 nickname 任一存在即启用卡片版式）
 * @param {String} [options.nickname] 分享者昵称
 * @param {String} [options.tagText] 标签文案，默认「向你分享好物」
 * @param {String} [options.actionText] 按钮文案，默认「去逛逛」
 * @param {Object[]} [options.stats] 统计项 [{ label, value }]，默认「总数 / 人气」；
 *   value 为空时只画标签，数字位置留白
 * @returns {Promise<String>} 临时文件路径；无法绘制时为空串
 */
export async function buildShareCover(options = {}) {
	const canvasId = String(options.canvasId || '');
	const scope = options.scope || null;
	const urls = (Array.isArray(options.urls) ? options.urls : []).filter(Boolean);
	if (!canvasId || !urls.length) return '';

	const width = Number(options.width) || DEFAULT_WIDTH;
	const height = Number(options.height) || DEFAULT_HEIGHT;
	const columns = Math.max(1, Number(options.columns) || DEFAULT_COLUMNS);
	const padding = resolveNumber(options.padding, DEFAULT_PADDING);
	const gap = resolveNumber(options.gap, DEFAULT_GAP);

	const nickname = String(options.nickname === undefined || options.nickname === null ? '' : options.nickname).trim();
	const avatar = String(options.avatar === undefined || options.avatar === null ? '' : options.avatar).trim();
	const tagText = String(options.tagText || DEFAULT_TAG_TEXT).trim() || DEFAULT_TAG_TEXT;
	const actionText = String(options.actionText || DEFAULT_ACTION_TEXT).trim() || DEFAULT_ACTION_TEXT;
	const stats = normalizeStats(options.stats);
	// 有昵称或头像才走卡片版式，否则退回纯图版式，保证封面一定能出
	const cardMode = !!(nickname || avatar);

	const thumbInfos = await loadCoverThumbInfos(urls, columns);
	if (!thumbInfos.length) {
		console.warn('[shareCover] thumb download failed', { urlCount: urls.length, urls: urls.slice(0, 6) });
		return '';
	}
	const avatarInfo = cardMode && avatar ? await loadImageInfo(avatar) : null;

	const ctx = uni.createCanvasContext(canvasId, scope);
	const layoutParams = {
		width, height, padding, gap, columns,
		thumbInfos, avatarInfo, nickname, tagText, actionText, stats
	};
	const drawn = cardMode ? paintCardLayout(ctx, layoutParams) : paintGridLayout(ctx, layoutParams);
	if (!drawn) return '';

	await new Promise(resolve => ctx.draw(false, resolve));

	try {
		const result = await new Promise((resolve, reject) => {
			uni.canvasToTempFilePath({
				canvasId,
				width,
				height,
				destWidth: width * 2,
				destHeight: height * 2,
				success: resolve,
				fail: reject
			}, scope);
		});
		return result && result.tempFilePath ? result.tempFilePath : '';
	} catch (error) {
		console.warn('[分享封面] 生成失败，回退默认封面', error);
		return '';
	}
}

/**
 * 给分享参数挂上异步封面。
 *
 * <p>微信 onShareAppMessage 返回对象支持 promise 字段（基础库 2.12.0+）：
 * resolve 后会用其中的 title / path / imageUrl 覆盖默认值，3 秒内未 resolve 则沿用默认值。
 * 所以这里同步给出一份「首图封面」兜底，同时异步合成多图封面。</p>
 *
 * @param {Object} options
 * @param {Object} options.base 同步可用的分享参数（title / path / imageUrl）
 * @param {Object} options.locator ProductTimelineLocator 组件实例
 * @param {String[]} options.coverUrls 封面素材（时间组前 N 件商品图）
 * @returns {Object} 可直接 return 给 onShareAppMessage 的对象
 */
export function withAsyncShareCover(options = {}) {
	const base = options.base;
	const locator = options.locator;
	const urls = (Array.isArray(options.coverUrls) ? options.coverUrls : []).filter(Boolean);
	if (!base || !locator || typeof locator.generateGroupShareCover !== 'function' || !urls.length) {
		return base;
	}
	return {
		...base,
		promise: locator.generateGroupShareCover(urls).then(imageUrl => ({
			title: base.title,
			path: base.path,
			imageUrl: imageUrl || base.imageUrl
		}))
	};
}

export { DEFAULT_COLUMNS, DEFAULT_HEIGHT, DEFAULT_WIDTH, DEFAULT_STATS, DEFAULT_TAG_TEXT, DEFAULT_ACTION_TEXT };
