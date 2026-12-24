/**
 * 店铺装修配置
 * 供 addModule / decorateShop / signboardEditor 等页面共享
 */

/** 装修模块类型列表 */
export const MODULE_TYPES = [
	{
		type: 'carousel',
		name: '轮播图',
		styles: '小图/大图/中图',
		thumb: '',
	},
	{
		type: 'nav',
		name: '导航',
		styles: '每行4个/每行5个',
		thumb: '',
	},
	{
		type: 'announcement',
		name: '公告和文本',
		styles: '单行/多行/文字链接',
		thumb: '',
	},
	{
		type: 'video',
		name: '视频',
		styles: '模板',
		thumb: '',
	},
	{
		type: 'showcase',
		name: '商品橱窗',
		styles: '单列/双列/三列/滑动',
		thumb: '',
	},
	{
		type: 'poster',
		name: '海报',
		styles: '单列/双列/三列/多图滑动/三图组合1/三图组合2/三图组合3',
		thumb: '',
	},
	// {
	// 	type: 'signboard',
	// 	name: '店铺招牌',
	// 	styles: '默认/经典/极简/全屏轮播',
	// 	thumb: '',
	// 	disabled: false,
	// },
];

/**
 * 模块编辑列表配置（按 type 查找）
 * 同一类型可出现多次，通过 type 键区分
 */
export const MODULE_EDIT_CONFIG = {
	announcement: {
		name: '公告和文本',
		thumbClass: 'module-thumb-mock--lines',
		thumbInner: 'lines',
		thumbLines: 4,
		editable: true,
	},
	nav: {
		name: '导航',
		thumbInner: 'nav',
		editable: true,
	},
	carousel: {
		name: '轮播图',
		thumbClass: 'module-thumb-mock--carousel',
		thumbInner: false,
		editable: true,
	},
	showcase: {
		name: '商品橱窗',
		thumbClass: 'module-thumb-mock--showcase',
		thumbInner: 'showcase',
		editable: true,
	},
	poster: {
		name: '海报',
		thumbClass: 'module-thumb-mock--poster',
		thumbInner: 'poster',
		editable: true,
	},
	video: {
		name: '视频',
		thumbClass: 'module-thumb-mock--video',
		thumbInner: false,
		editable: true,
	},
};

/** 视频样式列表 */
export const VIDEO_STYLE_LIST = [
	{
		id: 'default',
		name: '模板',
	},
];

/** 模块编辑列表默认配置（未匹配类型回退） */
export const MODULE_EDIT_DEFAULT = {
	name: '',
	thumbClass: 'module-thumb-mock--banner',
	thumbInner: false,
	editable: false,
};

/** 店铺招牌样式列表 */
export const SIGNBOARD_STYLE_LIST = [
	{ id: 'default', name: '默认' },
	{ id: 'default2', name: '默认2' },
	{ id: 'classic', name: '经典' },
	{ id: 'minimal', name: '极简' },
	{ id: 'fullscreen', name: '全屏轮播' },
];

/** 公告模式列表 */
export const ANNOUNCEMENT_MODE_LIST = [
	{
		id: 'single',
		name: '单行',
		placeholder: '请输入公告文本',
		sample: '单行文字示例（只显示一行）',
	},
	{
		id: 'multi',
		name: '多行',
		placeholder: '请输入公告文本',
		sample: '多行文字示例多行文字示例多行文字示例（可显示多200个字）',
	},
	{
		id: 'link',
		name: '文字链接',
		placeholder: '请输入文字链接文本',
		sample: '文字链接可设置跳转（只显示一行）',
	},
];

/** 展示方式列表 */
export const DISPLAY_MODE_LIST = [
	{ id: 'default', name: '默认', category: '卡片' },
	{ id: 'large', name: '大图', category: '卡片' },
	{ id: 'small', name: '小图', category: '卡片' },
	{ id: 'waterfall', name: '瀑布流', category: '卡片' },
	{ id: 'single', name: '单图', category: '列表' },
	{ id: 'multiple', name: '多图', category: '列表' },
	{ id: 'dynamic', name: '动态', category: '列表' },
	{ id: 'excel', name: 'Excel表格', category: '其他' },
	{ id: 'gallery', name: '图集', category: '其他' },
];

/** 商品橱窗样式列表 */
export const SHOWCASE_MODE_LIST = [
	{
		id: 'single',
		name: '单列',
	},
	{
		id: 'double',
		name: '双列',
	},
	{
		id: 'triple',
		name: '三列',
	},
	{
		id: 'slide',
		name: '滑动',
	},
];

/** 排序方式列表 */
export const SORT_MODE_LIST = [
	{ id: 'by_selection', name: '按商品选择顺序排序' },
	{ id: 'by_price_asc', name: '按价格从低到高' },
	{ id: 'by_price_desc', name: '按价格从高到低' },
	{ id: 'by_update_time', name: '按更新时间排序' },
];

/** 时间筛选选项（参照"跳转到"按时间的选项），显示名称由调用方按 key 关联 */
export const TIME_OPTIONS = [
	{ key: 'all', name: '全部' },
	{ key: 'today', name: '今日' },
	{ key: 'week', name: '本周' },
	{ key: 'month', name: '本月' },
	{ key: 'last7days', name: '近7天' },
	{ key: 'last14days', name: '近14天' },
	{ key: 'last30days', name: '近30天' },
];

/** 全部商品显示风格列表 */
export const GOODS_DISPLAY_STYLE_LIST = [
	{
		id: 'waterfall',
		name: '瀑布流',
		tip: '更适合逛款式',
		category: '卡片',
	},
	{
		id: 'shoujihao',
		name: '商城',
		tip: '更适合快速选货',
		category: '卡片',
	},
	{
		id: 'moments',
		name: '朋友圈',
		tip: '更像动态分享',
		category: '列表',
	},
	{
		id: 'list',
		name: '列表式展示',
		tip: '更适合批量浏览',
		category: '列表',
	},
	{
		id: 'three-grid-a',
		name: '三宫格 A',
		tip: '更适合快速扫货',
		category: '宫格',
	},
	{
		id: 'three-grid-b',
		name: '三宫格 B',
		tip: '更适合看图选款',
		category: '宫格',
	},
	{
		id: 'two-grid',
		name: '双列商城',
		tip: '更适合带价选货',
		category: '卡片',
	},
	{
		id: 'two-fold',
		name: '双列折叠',
		tip: '更适合紧凑浏览',
		category: '宫格',
	},
];