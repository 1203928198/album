/**
 * 一键换肤 - 店铺显示样式表（门面配色应用侧）
 *
 * 说明：
 * - 本文件由 subpages/user/ShopPage.vue 同包引用，原相册与店铺Tab共用，负责把选中的皮肤 key 映射为
 *   门面渲染所需的完整配色 token，通过根容器 CSS 变量向 brand-mall 各表面级联上色。
 * - 与 subpages/shop/decorateShop/skinTemplates.js（配置/编辑器数据源）互不依赖，
 *   两者仅以模板字符串 key（如 'chunjie'）为契约；新增/改名 key 时两处同步。
 *   分包优化下各包只内联本包文件，避免跨包 require 触发
 *   Cannot read property 'call' of undefined。
 * - 皮肤只改配色，不引入 hero/banner/分类图标等氛围素材（那些由装修功能手动选择）。
 */

/** key -> 门面配色 token。缺 key 即不生效，安全降级为默认外观。 */
export const SKIN_DISPLAY_STYLES = {
	// 春节：深蓝金 hero 之下，暖米色页面底 + 红金文字/按钮（参照设计图）
	chunjie: {
		pageBg: '#FCEFE0', // 页面底
		headerBg: '#1F3D63', // 顶部/招牌区兜底
		cardBg: '#FCEFE0', // 卡片/模块底：与页面底 pageBg 同色（卡片融入背景，仅公告条保留独立底色 announcementBg）
		text: '#7A2B1F', // 主文字
		primary: '#C42B1C', // 主红
		secondary: '#E8A33D', // 金
		accent: '#F5C86B', // 亮金
		announcementBg: '#FBE3C6', // 公告条底
		announcementText: '#E07B2A', // 公告条文字
		navLabelColor: '#C42B1C', // 分类文字
		moduleTitleColor: '#C42B1C', // 模块标题
		tabBarText: '#C42B1C', // 底部 tab 文字
		buttonBg: '#C42B1C', // 主按钮底
		buttonText: '#FFFFFF', // 主按钮文字
	},
};

/** 按 key 查找门面显示样式，未命中返回 null（未命中即不套任何皮肤变量）。 */
export function findSkinDisplayStyle(key) {
	if (!key) return null;
	return Object.prototype.hasOwnProperty.call(SKIN_DISPLAY_STYLES, key) ? SKIN_DISPLAY_STYLES[key] : null;
}
