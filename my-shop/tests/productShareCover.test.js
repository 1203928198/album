/**
 * 分享卡片封面选择（「有图片时必须用商品图，没图片才用默认图」）回归测试
 *
 * 背景（2026-10-30）：甲方反馈「分享弹窗里点微信好友，明明有图片，卡片封面却是默认图」。
 * 根因：10-29 的分享改动把小程序转发封面换成 addProduct.resolveShareCover()，
 * 而该函数只认 `item.url / item.filePath / item.fileUrl` 形式的对象，于是
 *   ① imageList 为纯字符串数组（后端老数据 / 一键转存返回纯 URL 字符串）
 *   ② 视频项只有 mp4、没有 coverUrl/thumbUrl
 * 这两类商品会被整条跳过，直接掉到 /static/logo.jpg（默认图）。
 *
 * 本测试锁定修复后的口径：
 *   A. 小程序转发封面（addProduct.resolveShareCover）
 *      - 图片项一律可用（字符串/对象都行），且「有图片项时优先图片，不用视频」；
 *      - 视频只在「整份图库没有图片」时兜底，且没有封面字段时按抽帧规则推导 .jpeg；
 *      - 本地临时文件（wxfile:// 等）原样返回，不能被拼成上传域名；
 *      - 真的没有可用图时才是 /static/logo.jpg。
 *   B. App 面板小分享封面（ProductSharePanel.prepareShareData）
 *      - 有图就用图；素材全部取消勾选也不掉默认图；
 *      - 本地临时文件不重写地址；
 *      - 只有确实无图时才用默认分享图（share-cover.jpg）。
 *
 * 依赖全部用桩替换（imageLoader/海报服务/SFC 组件等），不依赖 uni 运行时，也不联网。
 * 运行：node tests/productShareCover.test.js
 */
const assert = require('assert');
const fs = require('fs');
const path = require('path');
const vm = require('vm');
const babel = require('@babel/core');

const ROOT = path.resolve(__dirname, '..');
const UPLOAD = 'https://upload.example.com/';
const IMG = 'https://upload.example.com/api/files/images';

/* ------------------------------------------------------------------ *
 * 1. uni 桩（只提供被测逻辑可能碰到的 API）
 * ------------------------------------------------------------------ */
const storage = {};
global.uni = {
  getStorageSync(key) { return storage[key] || ''; },
  setStorageSync(key, value) { storage[key] = value; },
  showToast() {}, showLoading() {}, hideLoading() {},
  setClipboardData(options) { options && options.success && options.success(); },
  getImageInfo(options) { options && options.success && options.success({ path: 'file:///tmp/x.jpg', width: 800, height: 600 }); },
  downloadFile(options) { options && options.success && options.success({ statusCode: 200, tempFilePath: 'wxfile://tmp_dl.jpg' }); }
};
global.wx = { env: { USER_DATA_PATH: 'wxfile://usr' } };

/* ------------------------------------------------------------------ *
 * 2. 模块加载器：真实加载被测文件，依赖按需替换为桩
 * ------------------------------------------------------------------ */
const realModules = {};
const stubs = {
  '@/utils/BaseUrl.js': { uploadUrl: UPLOAD, baseURL: 'https://api.example.com' },
  '@/utils/BaseUrl': { uploadUrl: UPLOAD, baseURL: 'https://api.example.com' },
  '@/config/env.js': { default: { wechatMiniProgram: {} }, ENV: {}, CURRENT_ENV: 'test' },
  '@/utils/http.js': {
    download: async () => ({ success: true, tempFilePath: 'wxfile://tmp_dl.jpg' }),
    get: async () => ({}),
    post: async () => ({})
  },
  '@/utils/shareConfig.js': { getShareConfig: () => ({}), getShareTitle: () => ({}) },
  '@/utils/validate.js': { parseSpec: (value) => value },
  '@/utils/downloadUtil.js': { batchDownloadMedia: async () => ({ successCount: 0 }), formatDownloadLoadingTitle: () => '' },
  '@/utils/shopAddress.js': { formatShopAddressForCopy: (url) => url },
  '@/api/share.js': { reportProductShare: async () => {} }
};
const DUMMY = new Proxy({}, { get: () => () => ({}) });

function resolveId(id) {
  if (realModules[id]) return realModules[id];
  if (stubs[id]) return stubs[id];
  if (id.startsWith('@/') || id.startsWith('./') || id.startsWith('../')) return DUMMY;
  return null;
}

function load(rel, scriptOnly, aliasKeys) {
  const file = path.join(ROOT, rel);
  let source = fs.readFileSync(file, 'utf8');
  if (scriptOnly) {
    const matched = source.match(/<script>([\s\S]*?)<\/script>/);
    source = matched ? matched[1] : '';
  }
  const code = babel.transformSync(source, {
    filename: file,
    presets: [require.resolve('@babel/preset-env')],
    sourceType: 'module',
    configFile: false,
    babelrc: false
  }).code;
  const module = { exports: {} };
  const localRequire = (id) => resolveId(id) || require(id);
  vm.runInThisContext(`(function (require, module, exports) { ${code}\n })`, { filename: file })(localRequire, module, module.exports);
  (aliasKeys || []).forEach((key) => { realModules[key] = module.exports; });
  return module.exports;
}

// 真实加载工具模块（封面判定的核心口径就在这些文件里）
load('utils/imageUrl.js', false, ['@/utils/imageUrl.js', '@/utils/imageUrl']);
load('utils/shareUtil.js', false, ['@/utils/shareUtil.js', '@/utils/shareUtil']);
load('components/PosterCanvas/services/shareUtils.js', false, ['@/components/PosterCanvas/services/shareUtils.js']);
const servicesStub = {
  praseImageListToObjList: realModules['@/components/PosterCanvas/services/shareUtils.js'].praseImageListToObjList,
  isVideoUrl: realModules['@/components/PosterCanvas/services/shareUtils.js'].isVideoUrl,
  generateVideoCoverUrl: realModules['@/components/PosterCanvas/services/shareUtils.js'].generateVideoCoverUrl,
  getListThumbUrl: realModules['@/components/PosterCanvas/services/shareUtils.js'].getListThumbUrl,
  getProductShareText: () => '',
  resolvePosterImageUrls: () => [],
  preloadPosterAssets: async () => undefined
};
realModules['@/components/PosterCanvas/services'] = servicesStub;
realModules['@/components/PosterCanvas/services/index.js'] = servicesStub;

const addOptions = load('subpages/shop/addProduct/addProduct.vue', true).default ||
  load('subpages/shop/addProduct/addProduct.vue', true);
const panelOptions = load('components/ProductSharePanel/ProductSharePanel.vue', true).default ||
  load('components/ProductSharePanel/ProductSharePanel.vue', true);

/* ------------------------------------------------------------------ *
 * 3. 组件实例工厂（只跑纯计算逻辑）
 * ------------------------------------------------------------------ */
function makeInstance(options, data, extra) {
  const instance = Object.assign({}, extra);
  const initial = typeof options.data === 'function' ? options.data.call(instance) : {};
  Object.assign(instance, initial, data);
  Object.keys(options.methods || {}).forEach((key) => { instance[key] = options.methods[key].bind(instance); });
  Object.keys(options.computed || {}).forEach((key) => {
    Object.defineProperty(instance, key, { get: options.computed[key].bind(instance), configurable: true });
  });
  instance.$emit = () => {};
  instance.$nextTick = (fn) => fn && fn();
  instance.$store = null;
  instance.$get = async () => ({ code: 200, data: {} });
  instance.$post = async () => ({ code: 200, data: '' });
  instance.$refs = {};
  return instance;
}

function resolveCover(imageList, productExtra = {}) {
  const instance = makeInstance(addOptions, {
    product: { id: 1, name: '测试商品', imageList, ...productExtra }
  }, { uploadUrl: UPLOAD });
  return instance.resolveShareCover();
}

function prepareImageUrl(imageList, selectedIndexes) {
  const product = { id: 1, name: '测试商品', imageList };
  const instance = makeInstance(panelOptions, { product, images: imageList });
  instance.selectedIndexes = selectedIndexes !== undefined
    ? selectedIndexes
    : instance.mediaList.map((_, index) => index);
  return instance.prepareShareData().imageUrl;
}

/* ------------------------------------------------------------------ *
 * 4. 用例
 * ------------------------------------------------------------------ */
const DEFAULT_CARD = '/static/share-cover.jpg';
const DEFAULT_LOGO = '/static/logo.jpg';

const cases = [
  {
    name: 'A1 图片项为服务端对象：用该图',
    run() {
      assert.strictEqual(resolveCover([{ filePath: `${IMG}/a.jpg`, url: `${IMG}/a.jpg`, fileType: 'image' }]), `${IMG}/a.jpg`);
    }
  },
  {
    name: 'A2 图片项为纯字符串 URL：必须用该图（回归点，原实现会掉默认图）',
    run() {
      assert.strictEqual(resolveCover([`${IMG}/a.jpg`]), `${IMG}/a.jpg`);
    }
  },
  {
    name: 'A3 图片项只有 url / 只有 filePath：都能用',
    run() {
      assert.strictEqual(resolveCover([{ url: `${IMG}/a.jpg` }]), `${IMG}/a.jpg`);
      assert.strictEqual(resolveCover([{ filePath: `${IMG}/b.jpg` }]), `${IMG}/b.jpg`);
    }
  },
  {
    name: 'A4 只有视频且有封面字段：用封面',
    run() {
      assert.strictEqual(
        resolveCover([{ url: `${IMG}/v.mp4`, fileType: 'video', coverUrl: `${IMG}/v-cover.jpg` }]),
        `${IMG}/v-cover.jpg`
      );
    }
  },
  {
    name: 'A5 只有视频且没有封面字段：按抽帧规则推导 .jpeg（回归点，原实现会掉默认图）',
    run() {
      assert.strictEqual(resolveCover([{ url: `${IMG}/v.mp4`, fileType: 'video' }]), `${IMG}/v.jpeg`);
    }
  },
  {
    name: 'A6 视频排在第一位、后面还有图片：优先用图片（与后端「主图优先图片」口径一致）',
    run() {
      assert.strictEqual(
        resolveCover([
          { url: `${IMG}/v.mp4`, fileType: 'video' },
          { url: `${IMG}/a.jpg`, fileType: 'image' }
        ]),
        `${IMG}/a.jpg`
      );
    }
  },
  {
    name: 'A7 本地临时文件：原样返回，不拼上传域名（回归点）',
    run() {
      assert.strictEqual(resolveCover([{ url: 'wxfile://tmp_a.jpg', filePath: 'wxfile://tmp_a.jpg' }]), 'wxfile://tmp_a.jpg');
    }
  },
  {
    name: 'A8 只有 docId（图还没落 URL）：回落默认图',
    run() {
      assert.strictEqual(resolveCover([{ url: '', filePath: '', docId: 9, fileType: 'image' }]), DEFAULT_LOGO);
    }
  },
  {
    name: 'A8b 本地视频（还没上传）且无封面字段：不拼假地址，回落默认图',
    run() {
      assert.strictEqual(resolveCover([{ url: 'wxfile://tmp_v.mp4', fileType: 'video' }]), DEFAULT_LOGO);
    }
  },
  {
    name: 'A9 完全无图：回落默认图',
    run() {
      assert.strictEqual(resolveCover([]), DEFAULT_LOGO);
    }
  },
  {
    name: 'A10 图库无可用地址但商品有 image 字段：用 image',
    run() {
      assert.strictEqual(resolveCover([], { image: `${IMG}/legacy.jpg` }), `${IMG}/legacy.jpg`);
    }
  },
  {
    name: 'B1 面板：勾选了素材时用该素材图',
    run() {
      assert.strictEqual(prepareImageUrl([{ url: `${IMG}/a.jpg`, fileType: 'image' }]), `${IMG}/a.jpg`);
    }
  },
  {
    name: 'B2 面板：素材全部取消勾选仍用商品首图（回归点，原实现掉默认图）',
    run() {
      assert.strictEqual(prepareImageUrl([{ url: `${IMG}/a.jpg`, fileType: 'image' }], []), `${IMG}/a.jpg`);
    }
  },
  {
    name: 'B3 面板：本地临时文件不重写地址（回归点）',
    run() {
      assert.strictEqual(prepareImageUrl([{ url: 'wxfile://tmp_a.jpg', filePath: 'wxfile://tmp_a.jpg' }]), 'wxfile://tmp_a.jpg');
    }
  },
  {
    name: 'B4 面板：确实无图时用默认分享图',
    run() {
      assert.strictEqual(prepareImageUrl([]), DEFAULT_CARD);
    }
  }
];

let failed = 0;
for (const testCase of cases) {
  try {
    testCase.run();
    console.log(`  \u2713 ${testCase.name}`);
  } catch (error) {
    failed += 1;
    console.log(`  \u2717 ${testCase.name}`);
    console.log(`    ${error && error.message}`);
  }
}
console.log(`\nproductShareCover: ${cases.length - failed}/${cases.length} 通过`);
if (failed > 0) process.exit(1);
