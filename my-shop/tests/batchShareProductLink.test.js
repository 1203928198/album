/**
 * 批量分享「逐商品链接 / 微信收藏」回归测试。
 *
 * 对应甲方需求（2026-10，一、端侧-5 分享模块-批量分享-11）：
 * 「修复小程序商品链接跳转聚合页；完善分享好友、朋友圈、微信收藏、复制链接能力」。
 *
 * 断言的都是"口径"，而不是实现细节：
 * 1) 分享文案只在拿到后端生成的短链时才拼接链接（不再拼任何写死内容）；
 * 2) 批量分享页按商品批量取短链，不再调用旧的店铺级 handleLinkShare；
 * 3) 弹窗里有「微信收藏」入口，服务层有对应实现（App 端 WXSceneFavorite）；
 * 4) 编辑店铺信息页不再写死 `#小程序://…` 聚合链接；
 * 5) 后端提供批量短链接口与短链缓存（缺一不可：没有批量接口前端就要串行 60 次）。
 *
 * 运行：node tests/batchShareProductLink.test.js
 */
const assert = require('assert');
const fs = require('fs');
const path = require('path');
const vm = require('vm');
const babel = require('@babel/core');

const root = path.resolve(__dirname, '..');

/** 用 babel 把 ESM 源码转成 CJS 后在当前上下文执行（与其它用例同一套加载方式） */
function loadModule(relativePath) {
	const filename = path.resolve(root, relativePath);
	const source = fs.readFileSync(filename, 'utf8');
	const transformed = babel.transformSync(source, {
		filename,
		presets: [require.resolve('@babel/preset-env')],
		sourceType: 'module'
	}).code;
	const module = { exports: {} };
	const runner = vm.runInThisContext(`(function (require, module, exports) { ${transformed}\n })`, { filename });
	runner(require, module, module.exports);
	return module.exports;
}

function read(relativePath) {
	return fs.readFileSync(path.resolve(root, relativePath), 'utf8');
}

// ---------- 1) getProductShareText：只在传入 link 时拼接 ----------
const userService = loadModule('components/PosterCanvas/services/userService.js');
const product = { name: '潮牌老爹鞋', price: 199 };

assert.strictEqual(
	userService.getProductShareText(product, {}),
	'潮牌老爹鞋\n￥199.00',
	'未传 link 时文案只有商品名与价格（不应出现任何写死链接）'
);
assert.strictEqual(
	userService.getProductShareText(product, { withLink: true }),
	'潮牌老爹鞋\n￥199.00',
	'仅当 withLink=true 而没传 link 时，也不得凭空拼链接（withLink 只是历史兼容参数）'
);
assert.strictEqual(
	userService.getProductShareText(product, { link: '#小程序://微微云相册/商品详情/abc' }),
	'潮牌老爹鞋\n￥199.00\n#小程序://微微云相册/商品详情/abc',
	'传入后端短链时应拼到文案末尾'
);
assert.strictEqual(
	userService.getProductShareText(product, { link: '   ' }),
	'潮牌老爹鞋\n￥199.00',
	'空白短链按"没有链接"处理，不能产出只有空行的文案'
);
// 写死的聚合链接必须彻底消失（老 bug 的成因）
assert.ok(
	!read('components/PosterCanvas/services/userService.js').includes("text += `\\n\\n#小程序://"),
	'getProductShareText 不得再手拼 #小程序:// 短链'
);

// ---------- 2) 批量分享页：按商品取短链，不再走店铺级链接 ----------
const batchShare = read('subpages/shop/batchShare/batchShare.vue');
assert.ok(
	batchShare.includes("import { generateProductShortLinks } from \"@/api/share.js\""),
	'批量分享页应引入批量短链接口'
);
assert.ok(
	batchShare.includes('async resolveProductShortLinks(selectedProducts)'),
	'批量分享页应有"按商品批量取短链"的方法'
);
assert.ok(
	batchShare.includes('await this.resolveProductShortLinks(selectedProducts)'),
	'链接分享/文案带链接应调用批量取短链'
);
assert.ok(
	!batchShare.includes('handleLinkShare'),
	'不得再调用旧的店铺级 handleLinkShare（它复制的是店铺个性后缀，打不开）'
);
assert.ok(
	batchShare.includes('type === "wechat-favorite"'),
	'批量分享页应处理「微信收藏」渠道'
);
assert.ok(
	batchShare.includes('handleProductLinkShare'),
	'链接分享应走逐商品短链的分享实现'
);
// 进度遮罩的提示文案要覆盖新渠道（否则用户看不到"在等什么"）
assert.ok(batchShare.includes('channel === "favorite"'), '遮罩文案应区分微信收藏');
assert.ok(batchShare.includes('channel === "link"'), '遮罩文案应区分链接分享');

// ---------- 3) 弹窗入口 + 服务层实现 ----------
const popup = read('subpages/shop/batchShare/BatchSharePopup.vue');
assert.ok(popup.includes("type: 'wechat-favorite'"), '批量分享弹窗应有「微信收藏」入口');

const shareService = read('subpages/shop/batchShare/services/shareService.js');
assert.ok(shareService.includes('export async function handleWechatFavoriteShare'), '应有微信收藏实现');
assert.ok(shareService.includes("scene: 'WXSceneFavorite'"), '微信收藏应使用 WXSceneFavorite 场景');
assert.ok(shareService.includes('export async function handleProductLinkShare'), '应有逐商品链接分享实现');
assert.ok(!shareService.includes('export function handleLinkShare'), '旧的店铺级链接分享应已移除');
assert.ok(shareService.includes('已复制 ${blocks.length} 条商品链接'), '小程序/H5 端应合并复制逐商品链接');
// 收藏不写剪贴板，好友要写：靠 copyTextBeforeShare 参数区分
assert.ok(shareService.includes('copyTextBeforeShare: false'), '微信收藏不应复制文案到剪贴板');
assert.ok(shareService.includes('copyTextBeforeShare: true'), '微信好友仍应复制文案到剪贴板');

// ---------- 4) 编辑店铺信息页不再写死聚合链接 ----------
const editShopInfo = read('subpages/shop/decorateShop/editShopInfo.vue');
assert.ok(!editShopInfo.includes("miniProgramLink: '#小程序://"), '不得再写死 #小程序:// 聚合链接');
assert.ok(editShopInfo.includes('loadMiniProgramLink()'), '应改为按需调接口生成短链');
assert.ok(editShopInfo.includes('generateShopShortLink'), '应使用后端生成的店铺短链');

// ---------- 4.1) 单条分享（发布商品分享）：『文案带链接』不再是空开关 ----------
const panel = read('components/ProductSharePanel/ProductSharePanel.vue');
assert.ok(panel.includes('async resolveShareLink('), '单条分享面板应有"取商品短链"的方法');
assert.ok(
	panel.includes("const link = this.options && this.options.withLink ? await this.resolveShareLink() : ''"),
	'勾选「文案带链接」时应取短链并拼进文案；未勾选时不得发请求'
);
assert.ok(
	panel.includes("const res = await this.$post('/shop/generate-short-link', { productId }"),
	'应通过后端接口按商品生成短链'
);
assert.ok(
	panel.includes("this._shareLinkCache = { key: '', link: '' }"),
	'短链应按商品缓存，避免同一次打开面板重复请求'
);

// ---------- 4.2) 「朋友圈·全自动分享」不再是占位 ----------
assert.ok(
	!batchShare.includes('title: "全自动分享功能待开发"'),
	'auto-moments 不应再弹"待开发"提示（甲方按 bug 判定）'
);
assert.ok(
	batchShare.includes('type === "auto-moments"'),
	'auto-moments 应进入朋友圈分享分支'
);
assert.ok(
	batchShare.includes('type === "puzzle-auto" || type === "auto-moments" ? "full" : "semi"'),
	'auto-moments 应使用全自动模式（mode=full：自动粘贴 + 自动发表）'
);
assert.ok(batchShare.includes('朋友圈全自动批量分享'), '遮罩标题应能区分全自动分享');
assert.ok(
	popup.includes("type: 'auto-moments', tagColor: '#267aff'"),
	'弹窗里全自动分享的标记色应改为可用色（原 #ccc 暗示不可用）'
);

// ---------- 4.3) 「链接分享」不再要求有图片（需求 12 修复） ----------
assert.ok(
	batchShare.includes('const ensureShareableImage = () => {'),
	'图片校验应下沉为可复用的小函数（在原方法入口统一拦截会导致无图商品无法分享链接）'
);
const imageGateCalls = (batchShare.match(/if \(!ensureShareableImage\(\)\) return;/g) || []).length;
assert.strictEqual(
	imageGateCalls,
	3,
	'图片校验只应出现在 朋友圈各模式 / 微信好友 / 微信收藏 三处，不能出现在方法入口'
);
const linkBranchSource = batchShare.slice(batchShare.indexOf('if (type === "link") {'));
assert.ok(
	!linkBranchSource.includes('ensureShareableImage'),
	'链接分享分支内不得再做图片校验（分享的是短链文本，与图片无关）'
);
assert.ok(
	!batchShare.includes('if (!imageUrls || imageUrls.length === 0) {'),
	'方法入口原有的"必须有图"统一拦截应已删除'
);

// ---------- 5) 后端：批量接口 + 短链缓存 ----------
const backendRoot = path.resolve(root, '..', 'javaitem', 'src', 'main', 'java', 'com', 'example', 'ht');
if (fs.existsSync(backendRoot)) {
	const readJava = (p) => fs.readFileSync(path.join(backendRoot, p), 'utf8');
	const controller = readJava('shop/controller/ShopController.java');
	assert.ok(controller.includes('@PostMapping("/generate-short-links")'), '后端应提供批量短链接口');
	const serviceImpl = readJava('shop/service/impl/ShopServiceImpl.java');
	assert.ok(serviceImpl.includes('SHORT_LINK_BATCH_MAX = 60'), '批量上限应与批量分享勾选上限一致（60）');
	assert.ok(serviceImpl.includes('public List<ShopShortLinkItemDTO> generateShortLinks'), '应有批量生成实现');
	const wx = readJava('shop/service/impl/WxQrCodeServiceImpl.java');
	assert.ok(wx.includes('SHORT_LINK_CACHE_PREFIX'), '短链应加 Redis 缓存前缀（避免 60 条逐个实时请求微信）');
	assert.ok(wx.includes('shortLinkCacheTtlSeconds'), '短链缓存应有 TTL 配置');
} else {
	console.log('[skip] 未找到 javaitem 后端源码，跳过后端断言');
}

console.log('batch share product link tests passed');
