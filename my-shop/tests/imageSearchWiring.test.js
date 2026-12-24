/**
 * 需求「全部新增搜图入口交互统一」——首页拍照入口 + 全新搜图结果页 的接线回归测试。
 *
 * 背景（2026-11-01）：
 *   甲方要求「全部新增搜图入口交互统一，参考拼多多截图多图搜图效果」。
 *   本次落地的是首页搜索框相机图标右侧新增的「拍照搜同款」按钮：
 *   点按钮 → 系统原生相机拍照 → 全新搜图结果页（顶部可横滑的历史图片条 + 下方商品列表）。
 *
 *   同日二次调整：原「自研整页取景页（<camera> + cover-view 快门）」在 App 真机上
 *   cover-view 收不到点击事件、按钮全部点不动，已删除该页面，改为直接调 uni.chooseImage。
 *   本测试改为守住"原生相机"这条链路，并断言取景页不再被注册/引用。
 *
 * 本测试不跑构建，只做两类断言：
 *   1) 接线：路由注册、首页按钮与原生拍照调用、结果页数据源（历史条 / 列表 / 排序 / 空态）；
 *   2) 语法：相关文件的 <script> 都能被 Babel 正常编译（避免上端白屏）。
 * 同时保留"旧入口不许被改坏"的守卫断言：原来两个图标仍绑 handleImageSearch（来源弹窗链路）。
 *
 * 运行：node tests/imageSearchWiring.test.js
 */
const assert = require('assert');
const fs = require('fs');
const path = require('path');
const babel = require('@babel/core');
const compiler = require('vue-template-compiler');

const ROOT = path.resolve(__dirname, '..');

/** 读取仓库内文件（UTF-8） */
function read(relativePath) {
	return fs.readFileSync(path.join(ROOT, relativePath), 'utf8');
}

/** 取出 .vue 的 script 内容并编译一次，编译失败会直接抛错（等价于"语法自检"） */
function compileVueScript(relativePath) {
	const source = read(relativePath);
	const descriptor = compiler.parseComponent(source);
	assert.ok(descriptor && descriptor.script && descriptor.script.content, `${relativePath} 必须包含 <script>`);
	babel.transformSync(descriptor.script.content, {
		filename: path.join(ROOT, relativePath),
		presets: [require.resolve('@babel/preset-env')],
		sourceType: 'module'
	});
	return { source, descriptor };
}

function test(name, fn) {
	try {
		fn();
		console.log(`ok - ${name}`);
	} catch (error) {
		console.error(`not ok - ${name}`);
		throw error;
	}
}

test('pages.json 只注册搜图结果页，已删除的自研取景页不再注册', () => {
	const pagesJson = read('pages.json');
	assert.ok(pagesJson.includes('"path": "imageSearchPage"'), '必须注册 subpages/search/imageSearchPage');
	// 二次调整：自研取景页整页删除，pages.json 里不能再有它的注册（否则打包报页面不存在）
	assert.ok(!pagesJson.includes('"path": "imageSearchCamera"'), '自研取景页已删除，不许再注册');
	assert.ok(!fs.existsSync(path.join(ROOT, 'subpages/shop/camera/imageSearchCamera.vue')), '取景页文件必须已删除');
	// 结果页用自定义导航栏（自带"按图片找同款"标题栏）
	const imagePageBlock = pagesJson.slice(
		pagesJson.indexOf('"path": "imageSearchPage"'),
		pagesJson.indexOf('"path": "imageSearchPage"') + 240
	);
	assert.ok(imagePageBlock.includes('"navigationStyle": "custom"'), '搜图结果页必须是 custom 导航栏');
});

test('首页搜图入口：只剩相册/相机两个图标（最右侧「图」已下线）', () => {
	const home = read('pages/index/index.vue');
	// 2026-11-02 甲方要求：删除搜索框最右侧的文字「图」入口（按钮 + 样式 + 专属链路一起下线）。
	// 这里反向断言，防止以后有人"顺手"把入口加回来。
	assert.ok(!home.includes('toolbar-hit--snap'), '「图」入口必须已删除（含热区容器）');
	assert.ok(!home.includes('toolbar-snap-text'), '「图」的文字样式必须已删除');
	assert.ok(!home.includes('handleImageTextSearch'), '「图」的专属链路方法必须已删除');
	assert.ok(!home.includes('home-text'), '「图」跳新结果页的入口标记必须已删除');
	// 来源弹窗能力本身仍被两个图标使用，不能跟着删
	assert.ok(home.includes('openImageSearchSourceSheet'), '相册/相机图标仍需走统一来源弹窗');
	// 一键拍照链路保留为备用方法（当前无按钮绑定），避免误删后无法恢复
	assert.ok(home.includes('async handleImageSnapSearch()'), 'handleImageSnapSearch 作为备用入口需要保留实现');
	assert.ok(home.includes('captureImageForImageSearch'), '系统相机拍照方法需要保留（备用链路）');
	assert.ok(/sourceType:\s*\['camera'\]/.test(home), '必须用 uni.chooseImage 的 sourceType=camera');
	// 不再跳已删除的取景页
	assert.ok(!home.includes('/subpages/shop/camera/imageSearchCamera'), '首页不能再跳已删除的取景页');
	// 拍完进全新结果页，且图片交接 key 与历史模块一致（首页为避免主包超限就地写字面量）
	assert.ok(home.includes("'/subpages/search/imageSearchPage?from=home-camera'"), '拍完必须进全新搜图结果页');
	assert.ok(home.includes("'__image_search_pending_capture__'"), '首页必须用约定的待处理图片 key');
	assert.ok(
		read('utils/imageSearchHistory.js').includes("IMAGE_SEARCH_PENDING_CAPTURE_KEY = '__image_search_pending_capture__'"),
		'历史模块里的 key 必须与首页字面量一致'
	);
	// 主包体积守卫：首页不许 import 整个历史模块
	assert.ok(!home.includes("from '@/utils/imageSearchHistory"), '首页不许 import 历史模块（主包只剩几 KB）');

	// 入口守卫：相册图标 + 相机图标仍是既有链路（甲方要求「其它不变」）
	const legacyBindings = home.match(/@tap\.stop="handleImageSearch"/g) || [];
	assert.strictEqual(legacyBindings.length, 2, '搜索框里只剩相册/相机两个搜图入口');
});

test('搜图结果页：顶部历史图片条 + 排序栏 + 商品列表 + 空态', () => {
	const page = read('subpages/search/imageSearchPage.vue');
	assert.ok(page.includes('<ImageSearchHistoryStrip'), '顶部必须复用历史图片条组件');
	// 2026-11-02：图片条挪到标题下方独立一行后，高亮项改由 stripActiveId 计算
	//（历史为空但正在搜某张图时也要高亮那条"当前图"），不再直接透传 activeHistoryId。
	assert.ok(page.includes(':active-id="stripActiveId"'), '图片条必须高亮当前正在使用的那张图');
	assert.ok(page.includes(':items="stripItems"'), '图片条数据必须支持"历史为空时兜底当前图"');
	assert.ok(page.includes('@select="handleHistorySelect"'), '点历史图必须能用它重新搜');
	assert.ok(page.includes('@remove="handleHistoryRemove"'), '长按删除必须接线');
	assert.ok(page.includes('@add="handleAddImage"'), '「+」必须能再拍/再选');
	// 2026-11-02 改版：按甲方截图改成两列商品网格，不再复用单列的 DynamicList
	assert.ok(page.includes('class="isp__grid"'), '商品列表必须是两列网格布局');
	assert.ok(page.includes('v-for="card in cardList"'), '网格卡片必须走 cardList 视图模型');
	assert.ok(page.includes('openProductDetail'), '点卡片必须进商品详情');
	// 分类角标必须解析 JSON 字符串里的 name，不能把原始 JSON 甩到界面上
	assert.ok(page.includes('parseCategoryName'), '分类角标必须解析出分类名（防止红色 JSON 文本回归）');
	assert.ok(page.includes("setSortType('comprehensive')") && page.includes("setSortType('price')"), '必须有综合/上新/价格排序');
	assert.ok(page.includes('识别中...'), '识别期间必须显示识别中，而不是先闪空态');
	assert.ok(page.includes('搜图片同款'), '顶部标题与参考截图一致');
	assert.ok(page.includes('handleScrollToLower'), '必须支持上拉加载更多');
	// 「+」→ 拍摄：同样走系统原生相机（App 端 cover-view 点不动，故不再进取景页）
	assert.ok(page.includes('captureFromSystemCamera'), '「+」里的拍摄必须走系统相机');
	assert.ok(/sourceType:\s*\['camera'\]/.test(page), '结果页拍照同样用 sourceType=camera');
	assert.ok(!page.includes('/subpages/shop/camera/imageSearchCamera'), '结果页不能再跳已删除的取景页');
	// 数据链路
	assert.ok(page.includes('openImageSearchSourceSheet'), '「+」的来源弹窗必须走统一 mixin（与其它入口一套交互）');
	assert.ok(page.includes('consumePendingImageSearchCapture'), '进入页面/从相机返回时必须消费待处理图片');
	assert.ok(page.includes('recordImageSearchHistory'), '搜过的图必须写进账号历史');
	assert.ok(page.includes("'/product/searchByImage'"), '必须调用既有以图搜图接口');
});

test('相关文件的 script 都能被 Babel 编译（语法自检）', () => {
	compileVueScript('subpages/search/imageSearchPage.vue');
	compileVueScript('subpages/search/components/ImageSearchHistoryStrip/ImageSearchHistoryStrip.vue');
	compileVueScript('pages/index/index.vue');
	babel.transformSync(read('utils/imageSearchHistory.js'), {
		filename: path.join(ROOT, 'utils/imageSearchHistory.js'),
		presets: [require.resolve('@babel/preset-env')],
		sourceType: 'module'
	});
});

console.log('imageSearchWiring: all assertions passed');
