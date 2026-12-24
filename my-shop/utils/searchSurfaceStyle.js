/**
 * 搜索界面复用「动态界面」表面样式的运行时解析（需求：搜索界面未复用动态界面 + 修缝隙颜色）。
 *
 * 「动态界面」判定依据（详见报告）：
 *   - 代码里与「搜索结果卡片」直接对应的动态体系只有一个：朋友圈式图文动态卡片
 *     （components/DynamicList/DynamicList.vue，首页「动态」tab 用它在 pages/index/index.vue 渲染）；
 *   - 它的开关就是「商品详情排版偏好」productDetailStyle：style1=经典 / style2=动态
 *     （utils/productDetailStyle.js，设置页与相册网址页「切换风格」都改它）；
 *   - utils/shopViewStyle.js 的 classic|stall（档口批发）只改变店铺首页的「货号/尺码行式看货」
 *     表格视图，不影响搜索结果卡片，因此不作为搜索界面的风格来源。
 *
 * 兜底：读不到偏好（未登录 / 游客 / 存储异常 / 接口未返回）一律按经典风格，绝不白屏或样式错乱。
 * 视觉值集中在 style/search-surface.scss（SCSS 变量 + 表面类名），本文件只负责「当前用哪一套」。
 */
import { normalizeProductDetailStyle, readProductDetailStyle } from '@/utils/productDetailStyle.js';

export const SEARCH_SURFACE_STYLE_DYNAMIC = 'dynamic';
export const SEARCH_SURFACE_STYLE_CLASSIC = 'classic';
export const SEARCH_SURFACE_ROOT_CLASS = 'search-surface';
export const SEARCH_SURFACE_BAR_CLASS = 'search-surface__bar';
export const SEARCH_SURFACE_LIST_CLASS = 'search-surface__list';
export const SEARCH_SURFACE_DYNAMIC_CLASS = 'search-surface--dynamic';
export const SEARCH_SURFACE_CLASSIC_CLASS = 'search-surface--classic';

export function normalizeSearchSurfaceStyle(value) {
	return value === SEARCH_SURFACE_STYLE_DYNAMIC ? SEARCH_SURFACE_STYLE_DYNAMIC : SEARCH_SURFACE_STYLE_CLASSIC;
}

/** 当前生效风格：动态（style2）| 经典（style1 / 读不到） */
export function readSearchSurfaceStyle(storage) {
	try {
		const detailStyle = normalizeProductDetailStyle(readProductDetailStyle(storage));
		return detailStyle === 'style2' ? SEARCH_SURFACE_STYLE_DYNAMIC : SEARCH_SURFACE_STYLE_CLASSIC;
	} catch (error) {
		return SEARCH_SURFACE_STYLE_CLASSIC;
	}
}

export const SEARCH_SURFACE_TOKENS = {
	dynamic: {
		style: SEARCH_SURFACE_STYLE_DYNAMIC,
		className: SEARCH_SURFACE_DYNAMIC_CLASS,
		// 小程序端不支持 CSS 变量，JS 侧只保留需要内联表达的量（分隔线颜色等）
		divider: '#ffffff'
	},
	classic: {
		style: SEARCH_SURFACE_STYLE_CLASSIC,
		className: SEARCH_SURFACE_CLASSIC_CLASS,
		divider: '#e9ebef'
	}
};

export function getSearchSurfaceTokens(style) {
	return SEARCH_SURFACE_TOKENS[normalizeSearchSurfaceStyle(style)];
}

/** 页面根节点要加的类名（search-surface + 具体风格类） */
export function getSearchSurfaceClass(style) {
	return `${SEARCH_SURFACE_ROOT_CLASS} ${getSearchSurfaceTokens(style).className}`;
}
