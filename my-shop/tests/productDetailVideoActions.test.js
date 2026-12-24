const assert = require('node:assert/strict');
const { test } = require('node:test');
const fs = require('fs');
const path = require('path');
const vm = require('vm');
const babel = require('@babel/core');

const root = path.resolve(__dirname, '..');
const helperPath = path.join(root, 'utils/productVideoActions.js');
const videoUrl = 'https://media.example.test/shoe.mp4?signature=video';
const coverUrl = 'https://media.example.test/shoe.jpg?signature=a%2Fb&expires=123#cover';

function fixture() {
  const calls = { actions: [], downloads: [], uploads: [], toasts: [], loading: 0, hides: 0, navigation: [], storage: new Map() };
  const runtime = {
    showToast(value) { calls.toasts.push(value.title); },
    showLoading() { calls.loading += 1; }, hideLoading() { calls.hides += 1; },
    getStorageSync() { return 'unit-test-session'; },
    setStorageSync(key, value) { calls.storage.set(key, value); },
    removeStorageSync(key) { calls.storage.delete(key); },
    downloadFile(options) {
      calls.downloads.push(options);
      options.success({ statusCode: 200, tempFilePath: '/tmp/video-cover.jpg' });
      return { abort() {} };
    },
    uploadFile(options) {
      calls.uploads.push(options);
      options.success({ statusCode: 200, data: JSON.stringify({ code: 200, data: { items: [{ id: 8 }], total: 1 } }) });
      return { abort() {} };
    },
    navigateTo(options) { calls.navigation.push(options.url); options.success({}); },
    chooseMedia() { throw new Error('当前封面图搜禁止打开相册'); },
    chooseImage() { throw new Error('当前封面图搜禁止打开相册'); }
  };
  const cache = new Map();
  function load(file) {
    if (cache.has(file)) return cache.get(file);
    // 实现前保留空导出，让每项行为独立失败，而不在文件加载时提前退出。
    const text = fs.existsSync(file) ? fs.readFileSync(file, 'utf8') : '';
    const code = babel.transformSync(text, { filename: file, babelrc: false, configFile: false,
      plugins: [require.resolve('@babel/plugin-transform-modules-commonjs')] }).code;
    const module = { exports: {} };
    vm.runInNewContext(`(function(require,module,exports){${code}\n})`, {
      uni: runtime, URL, console, setTimeout, clearTimeout
    })(request => request.includes('BaseUrl') ? { baseURL: 'https://api.example.test' }
      : load(path.resolve(path.dirname(file), request)), module, module.exports);
    cache.set(file, module.exports);
    return module.exports;
  }
  const page = {
    showProductVideoPlayer: true, productVideoSession: 1, isSearchingCurrentVideo: false,
    showProductVideoActions: true, isProductVideoPlaying: true,
    activeVideoMedia: { fileType: 'video', fileUrl: videoUrl, coverUrl },
    goodsData: { id: 42 }, uploadsrc: 'https://storage.example.test/api/files/',
    closeProductVideoPlayer() { calls.actions.push(['close']); this.showProductVideoPlayer = false; this.productVideoSession += 1; },
    $nextTick(callback) { callback(); }
  };
  ['handleCurrentVideoDownload', 'handleQuickShare', 'transferProduct', 'addToCart', 'buyNow', 'viewCart', 'contactService'].forEach(name => {
    page[name] = (...args) => { calls.actions.push([name, ...args]); return `${name}-result`; };
  });
  return { helper: load(helperPath), page, calls, runtime };
}

test('画面点击只显隐操作栏，不改变播放状态', () => {
  const { helper, page, calls } = fixture();
  assert.equal(helper.toggleProductVideoActionBar(page), false);
  assert.equal(page.showProductVideoActions, false);
  assert.equal(page.isProductVideoPlaying, true);
  assert.equal(helper.toggleProductVideoActionBar(page), true);
  assert.deepEqual(calls.actions, []);
});

test('下载仍委托已验证单视频方法，保持播放器打开', async () => {
  const { helper, page, calls } = fixture();
  await helper.dispatchProductVideoAction(page, 'download');
  assert.deepEqual(calls.actions, [['handleCurrentVideoDownload']]);
  assert.equal(page.showProductVideoPlayer, true);
});

test('分享、转存、购买和购物车在收起播放器后调用各自原方法', async () => {
  for (const [action, method] of [['share', 'handleQuickShare'], ['transfer', 'transferProduct'], ['cart', 'addToCart'], ['buy', 'buyNow'], ['viewCart', 'viewCart']]) {
    const { helper, page, calls } = fixture();
    await helper.dispatchProductVideoAction(page, action);
    assert.equal(calls.actions[0][0], 'close');
    assert.equal(calls.actions[1][0], method);
    assert.equal(calls.actions.length, 2);
    if (action === 'share') assert.equal(calls.actions[1][1], page.goodsData);
  }
});

test('询价模式保持原有联系客服与一键转存分支', async () => {
  const cart = fixture(); cart.page.showInquiryActions = true;
  await cart.helper.dispatchProductVideoAction(cart.page, 'cart');
  assert.deepEqual(cart.calls.actions, [['close'], ['contactService', true]]);
  const buy = fixture(); buy.page.showInquiryActions = true;
  await buy.helper.dispatchProductVideoAction(buy.page, 'buy');
  assert.deepEqual(buy.calls.actions, [['close'], ['transferProduct']]);
});

test('路由不另做权限放行，原处理函数拒绝时不执行替代操作', async () => {
  const { helper, page, calls } = fixture();
  let denied = 0;
  page.addToCart = () => { denied += 1; return false; };
  assert.equal(await helper.dispatchProductVideoAction(page, 'cart'), false);
  assert.equal(denied, 1);
  assert.deepEqual(calls.actions, [['close']]);
});

test('关闭或未知操作不执行商品业务，图搜也不误调相册', async () => {
  const { helper, page, calls, runtime } = fixture();
  assert.equal(await helper.dispatchProductVideoAction(page, 'unknown'), false);
  page.showProductVideoPlayer = false;
  assert.equal(await helper.dispatchProductVideoAction(page, 'buy'), false);
  assert.equal(await helper.searchCurrentProductVideoCover(page, { runtime, ensureAccess: async () => true }), false);
  assert.deepEqual(calls.actions, []);
  assert.deepEqual(calls.downloads, []);
});

test('当前封面完整下载为图片后复用真实图搜上传、缓存和结果导航', async () => {
  const { helper, page, calls, runtime } = fixture();
  assert.equal(await helper.searchCurrentProductVideoCover(page, { runtime, ensureAccess: async () => true }), true);
  assert.equal(calls.downloads.length, 1);
  assert.equal(calls.downloads[0].url, coverUrl);
  assert.equal(calls.uploads.length, 1);
  assert.equal(calls.uploads[0].url, 'https://api.example.test/product/searchByImage');
  assert.equal(calls.uploads[0].filePath, '/tmp/video-cover.jpg');
  assert.equal(calls.uploads[0].name, 'image');
  assert.equal(calls.uploads[0].formData.mediaType, 'image');
  assert.equal(calls.uploads[0].formData.searchScope, 'dynamic');
  const envelope = calls.storage.get('__image_search_result_v2__');
  assert.equal(envelope.payload.sourceMediaType, 'video');
  assert.equal(envelope.payload.filePath, '/tmp/video-cover.jpg');
  assert.equal(envelope.payload.items[0].id, 8);
  assert.deepEqual(calls.navigation, ['/subpages/search/searchPage?imageSearch=1']);
  assert.equal(page.isSearchingCurrentVideo, false);
  assert.equal(calls.loading, calls.hides);
});

test('无封面或封面其实是视频时明确提示，不选相册、不上传原视频', async () => {
  for (const media of [{ fileUrl: videoUrl, fileType: 'video' }, { fileUrl: videoUrl, fileType: 'video', coverUrl: videoUrl }]) {
    const { helper, page, calls, runtime } = fixture(); page.activeVideoMedia = media;
    assert.equal(await helper.searchCurrentProductVideoCover(page, { runtime, ensureAccess: async () => true }), false);
    assert.ok(calls.toasts.some(value => value.includes('封面')));
    assert.deepEqual(calls.downloads, []);
    assert.deepEqual(calls.uploads, []);
  }
});

test('必须显式经过图搜授权，登录或会员拒绝都不发起搜索', async () => {
  for (const ensureAccess of [undefined, async () => false]) {
    const { helper, page, calls, runtime } = fixture();
    assert.equal(await helper.searchCurrentProductVideoCover(page, { runtime, ensureAccess }), false);
    assert.deepEqual(calls.downloads, []);
    assert.deepEqual(calls.uploads, []);
    assert.equal(page.isSearchingCurrentVideo, false);
  }
});

test('授权或下载等待期间切换视频不串用新封面，也不弹旧结果', async () => {
  const { helper, page, calls, runtime } = fixture();
  let allow;
  const pending = helper.searchCurrentProductVideoCover(page, { runtime, ensureAccess: () => new Promise(resolve => { allow = resolve; }) });
  await helper.searchCurrentProductVideoCover(page, { runtime, ensureAccess: async () => true });
  page.activeVideoMedia = { fileType: 'video', fileUrl: 'https://media.example.test/new.mp4', coverUrl: 'https://media.example.test/new.jpg' };
  allow(true); await pending;
  assert.deepEqual(calls.downloads, []);
  assert.deepEqual(calls.navigation, []);
  assert.equal(page.isSearchingCurrentVideo, false);
});

test('图搜失败或空结果收口loading，不写旧缓存、不导航', async () => {
  for (const kind of ['download', 'upload', 'empty', 'cache']) {
    const { helper, page, calls, runtime } = fixture();
    if (kind === 'download') runtime.downloadFile = options => options.fail({ errMsg: 'downloadFile:fail' });
    if (kind === 'upload') runtime.uploadFile = options => options.success({ statusCode: 200, data: JSON.stringify({ code: 400, message: '图片搜索失败' }) });
    if (kind === 'empty') runtime.uploadFile = options => options.success({ statusCode: 200, data: JSON.stringify({ code: 200, data: { items: [], total: 0 } }) });
    if (kind === 'cache') runtime.setStorageSync = () => { throw new Error('storage unavailable'); };
    assert.equal(await helper.searchCurrentProductVideoCover(page, { runtime, ensureAccess: async () => true }), false, kind);
    assert.equal(calls.loading, calls.hides, kind);
    assert.equal(page.isSearchingCurrentVideo, false, kind);
    assert.deepEqual(calls.navigation, [], kind);
    assert.ok(calls.toasts.length > 0, kind);
  }
});

test('封面下载失败给出封面提示，服务端已验证中文业务提示保持准确', async () => {
  const download = fixture();
  download.runtime.downloadFile = options => options.fail({ errMsg: 'downloadFile:fail' });
  await download.helper.searchCurrentProductVideoCover(download.page, { runtime: download.runtime, ensureAccess: async () => true });
  assert.ok(download.calls.toasts.includes('视频封面加载失败，请重试'));
  const denied = fixture();
  denied.runtime.uploadFile = options => options.success({ statusCode: 200, data: JSON.stringify({ code: 403, message: '无权执行此操作' }) });
  await denied.helper.searchCurrentProductVideoCover(denied.page, { runtime: denied.runtime, ensureAccess: async () => true });
  assert.ok(denied.calls.toasts.includes('无权执行此操作'));
});

test('缺少当前视频原地址不能仅拿一个封面发起搜索', async () => {
  const { helper, page, calls, runtime } = fixture();
  page.activeVideoMedia = { fileType: 'video', coverUrl };
  assert.equal(await helper.searchCurrentProductVideoCover(page, { runtime, ensureAccess: async () => true }), false);
  assert.deepEqual(calls.downloads, []);
});

test('封面下载或图搜上传结束前关闭播放器，旧结果不能写缓存或导航', async () => {
  for (const stage of ['download', 'upload']) {
    const { helper, page, calls, runtime } = fixture();
    let finish;
    if (stage === 'download') runtime.downloadFile = options => { finish = () => options.success({ statusCode: 200, tempFilePath: '/tmp/old.jpg' }); };
    if (stage === 'upload') runtime.uploadFile = options => { finish = () => options.success({ statusCode: 200, data: JSON.stringify({ code: 200, data: { items: [{ id: 8 }] } }) }); };
    const pending = helper.searchCurrentProductVideoCover(page, { runtime, ensureAccess: async () => true });
    for (let index = 0; index < 5 && !finish; index += 1) await Promise.resolve();
    assert.equal(typeof finish, 'function', stage);
    page.closeProductVideoPlayer(); finish(); await pending;
    assert.equal(calls.storage.size, 0, stage);
    assert.deepEqual(calls.navigation, [], stage);
    assert.equal(calls.loading, calls.hides, stage);
    assert.equal(page.isSearchingCurrentVideo, false, stage);
  }
});
