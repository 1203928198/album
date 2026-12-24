const assert = require('assert');
const fs = require('fs');
const path = require('path');
const vm = require('vm');
const babel = require('@babel/core');
const vueCompiler = require('vue-template-compiler');
const preprocessor = require('@dcloudio/vue-cli-plugin-uni/packages/webpack-preprocess-loader/preprocess/lib/preprocess');

const root = path.resolve(__dirname, '..');
const filename = path.join(root, 'subpages/shop/productDetail/productDetail.vue');
const source = fs.readFileSync(filename, 'utf8');
const currentUrl = 'https://cdn.example.test/current.mp4?sig=a%2Fb&expires=12#part';
const imageUrl = 'https://cdn.example.test/photo.jpg';
const otherUrl = 'https://cdn.example.test/other.mp4';

function platformSource(platform) {
  const context = { H5: false, MP_WEIXIN: false, APP_PLUS: false, [platform]: true };
  return preprocessor.preprocess(preprocessor.preprocess(source, context, { type: 'html' }), context, { type: 'js' });
}

function createPage(platform = 'MP_WEIXIN', useRealDownloads = false) {
  const calls = { downloads: [], loading: [], hides: 0, toasts: [], copied: [], clipboard: [], timers: [], network: [], savedVideos: [], savedImages: [] };
  const uni = {
    showLoading(value) { calls.loading.push(value); },
    hideLoading() { calls.hides += 1; },
    showToast(value) { calls.toasts.push(value); },
    setClipboardData(value) { calls.clipboard.push(value.data); },
    getSetting(options) { options.success({ authSetting: { 'scope.writePhotosAlbum': true } }); },
    request(options) { calls.network.push(options.url); options.success({ statusCode: 200 }); },
    downloadFile(options) {
      calls.network.push(options.url);
      options.success({ statusCode: 200, tempFilePath: '/temp/current.mp4' });
      return { onProgressUpdate() {} };
    },
    saveVideoToPhotosAlbum(options) { calls.savedVideos.push(options.filePath); options.success({}); },
    saveImageToPhotosAlbum(options) { calls.savedImages.push(options.filePath); options.success({}); }
  };
  let downloadResult = async () => ({ successCount: 1, fallbackCount: 0, fallbackUrls: [] });
  function loadScript(text, file) {
    const transformed = babel.transformSync(text, { filename: file, configFile: false, babelrc: false,
      plugins: [require.resolve('@babel/plugin-transform-modules-commonjs')] }).code;
    const module = { exports: {} };
    const stub = new Proxy({}, { get() { return () => ({}); } });
    vm.runInNewContext(`(function(require,module,exports){${transformed}\n})`, {
      uni, Date, URL, console, setTimeout(fn) { calls.timers.push(fn); return calls.timers.length; }, clearTimeout() {}
    })((request) => {
      if (request.includes('downloadUtil')) {
        const context = { H5: false, MP_WEIXIN: false, APP_PLUS: false, [platform]: true };
        const actual = loadScript(preprocessor.preprocess(fs.readFileSync(path.join(root, 'utils/downloadUtil.js'), 'utf8'), context, { type: 'js' }), 'downloadUtil.js');
        return { ...actual, async batchDownloadMedia(urls, options) {
          calls.downloads.push({ urls: Array.from(urls), options });
          return useRealDownloads ? actual.batchDownloadMedia(urls, options) : downloadResult(urls, options);
        } };
      }
      if (request.includes('imageUrl')) return loadScript(fs.readFileSync(path.join(root, 'utils/imageUrl.js'), 'utf8'), 'imageUrl.js');
      if (request.includes('BaseUrl')) return { uploadUrl: 'https://storage.example.test/api/files/' };
      return stub;
    }, module, module.exports);
    return module.exports;
  }
  const component = loadScript(platformSource(platform).match(/<script>([\s\S]*?)<\/script>/)[1], filename).default;
  const activeVideoMedia = { fileUrl: currentUrl, fileType: 'video', coverUrl: imageUrl };
  const page = {
    showProductVideoPlayer: true, isDownloadingCurrentVideo: false, activeVideoMedia,
    productMediaList: [{ fileUrl: imageUrl, fileType: 'image' }, activeVideoMedia, { fileUrl: otherUrl, fileType: 'video' }],
    goodsData: { description: '商品说明不属于单视频下载', images: [imageUrl, otherUrl] },
    uploadsrc: 'https://storage.example.test/api/files/'
  };
  Object.keys(component.methods).forEach(key => { page[key] = component.methods[key].bind(page); });
  page.copyText = value => calls.copied.push(value);
  return { page, calls, setDownloadResult(fn) { downloadResult = fn; }, flushTimers() { calls.timers.splice(0).forEach(fn => fn()); } };
}

const tests = [];
function test(name, fn) { tests.push({ name, fn }); }

test('微信、H5、App底栏均绑定阻止冒泡的当前视频下载入口', () => {
  ['MP_WEIXIN', 'H5', 'APP_PLUS'].forEach(platform => {
    const template = vueCompiler.parseComponent(platformSource(platform)).template.content;
    const compiled = vueCompiler.compile(template);
    assert.deepStrictEqual(compiled.errors, [], platform);
    const matches = [];
    const visited = new Set();
    function visit(node) {
      if (!node || visited.has(node)) return;
      visited.add(node);
      if (node.events && node.events.tap && node.events.tap.value === 'handleCurrentVideoDownload') matches.push(node);
      (node.children || []).forEach(visit);
      (node.ifConditions || []).forEach(condition => visit(condition.block));
    }
    visit(compiled.ast);
    assert.strictEqual(matches.length, 1, `${platform}需要一个下载入口`);
    assert.strictEqual(matches[0].events.tap.modifiers.stop, true, platform);
    assert.strictEqual(matches[0].tag, platform === 'MP_WEIXIN' ? 'cover-view' : 'view');
    let parent = matches[0].parent;
    while (parent && parent.staticClass !== '"product-video-player__bottom"') parent = parent.parent;
    assert.ok(parent, `${platform}入口需要位于播放器底栏`);
    assert.ok(template.includes('下载当前视频'));
  });
});

test('混合商品只下载当前播放器原视频，保留签名且不复制商品说明', async () => {
  const { page, calls, flushTimers } = createPage();
  page.activeVideoMedia.filePath = otherUrl;
  const before = JSON.stringify(page.activeVideoMedia);
  await page.handleCurrentVideoDownload();
  flushTimers();
  assert.strictEqual(calls.downloads.length, 1);
  assert.deepStrictEqual(calls.downloads[0].urls, [currentUrl]);
  assert.strictEqual(calls.downloads[0].options.getType(currentUrl, 0), 'video');
  assert.ok(calls.downloads[0].options.getFilename(currentUrl, 0).endsWith('.mp4'));
  assert.deepStrictEqual(calls.copied, []);
  assert.strictEqual(JSON.stringify(page.activeVideoMedia), before);
  assert.strictEqual(page.isDownloadingCurrentVideo, false);
  assert.strictEqual(calls.hides, 1);
});

test('实际下载工具最终只把当前视频交给视频相册接口', async () => {
  const { page, calls } = createPage('MP_WEIXIN', true);
  await page.handleCurrentVideoDownload();
  assert.deepStrictEqual(calls.downloads[0].urls, [currentUrl]);
  assert.ok(calls.network.length > 0);
  assert.ok(calls.network.every(url => url === currentUrl));
  assert.deepStrictEqual(calls.savedVideos, ['/temp/current.mp4']);
  assert.deepStrictEqual(calls.savedImages, []);
  assert.deepStrictEqual(calls.copied, []);
  assert.strictEqual(page.isDownloadingCurrentVideo, false);
});

test('下载使用点击瞬间快照，切换关闭与重复点击不串到另一个媒体', async () => {
  const harness = createPage();
  let finish;
  harness.setDownloadResult(() => new Promise(resolve => { finish = resolve; }));
  const pending = harness.page.handleCurrentVideoDownload();
  assert.strictEqual(harness.page.isDownloadingCurrentVideo, true);
  harness.page.activeVideoMedia.fileUrl = otherUrl;
  harness.page.showProductVideoPlayer = false;
  await harness.page.handleCurrentVideoDownload();
  assert.strictEqual(harness.calls.downloads.length, 1);
  assert.deepStrictEqual(harness.calls.downloads[0].urls, [currentUrl]);
  finish({ successCount: 1, fallbackCount: 0, fallbackUrls: [] });
  await pending;
  assert.strictEqual(harness.page.isDownloadingCurrentVideo, false);
  assert.deepStrictEqual(harness.calls.copied, []);
});

test('关闭、空媒体、缺播放地址和非视频不回落商品整组', async () => {
  const cases = [
    { showProductVideoPlayer: false },
    { activeVideoMedia: {} },
    { activeVideoMedia: null },
    { activeVideoMedia: { filePath: otherUrl, fileType: 'video' } },
    { activeVideoMedia: { fileUrl: imageUrl, fileType: 'image' } },
    { activeVideoMedia: { fileUrl: currentUrl, fileType: 'image' } }
  ];
  for (const patch of cases) {
    const { page, calls } = createPage();
    Object.assign(page, patch);
    await page.handleCurrentVideoDownload();
    assert.deepStrictEqual(calls.downloads, []);
    assert.deepStrictEqual(calls.copied, []);
    assert.strictEqual(page.isDownloadingCurrentVideo, false);
  }
});

test('下载管线异常清理加载及忙碌状态，允许用户再次重试', async () => {
  const harness = createPage();
  harness.setDownloadResult(async (urls, options) => {
    options.onProgress(0, urls.length, { percent: 25, phase: 'download' });
    throw new Error('模拟下载失败');
  });
  await harness.page.handleCurrentVideoDownload();
  assert.strictEqual(harness.page.isDownloadingCurrentVideo, false);
  assert.strictEqual(harness.calls.hides, 1);
  assert.ok(harness.calls.toasts.some(value => value.title === '下载失败'));
  assert.deepStrictEqual(harness.calls.copied, []);
  harness.setDownloadResult(async () => ({ successCount: 1, fallbackCount: 0, fallbackUrls: [] }));
  await harness.page.handleCurrentVideoDownload();
  assert.strictEqual(harness.calls.downloads.length, 2);
  assert.strictEqual(harness.page.isDownloadingCurrentVideo, false);
});

test('未保存任何文件时显示失败并结束当前视频下载状态', async () => {
  const harness = createPage();
  harness.setDownloadResult(async () => ({ successCount: 0, fallbackCount: 0, fallbackUrls: [] }));
  await harness.page.handleCurrentVideoDownload();
  assert.ok(harness.calls.toasts.some(value => value.title === '下载失败'));
  assert.strictEqual(harness.page.isDownloadingCurrentVideo, false);
  assert.strictEqual(harness.calls.hides, 1);
});

test('下载工具降级只处理当前视频链接，不复制商品说明或其他媒体', async () => {
  const harness = createPage();
  harness.setDownloadResult(async urls => ({ successCount: 0, fallbackCount: 1, fallbackUrls: Array.from(urls) }));
  await harness.page.handleCurrentVideoDownload();
  harness.flushTimers();
  assert.deepStrictEqual(harness.calls.clipboard, [currentUrl]);
  assert.deepStrictEqual(harness.calls.copied, []);
  assert.strictEqual(harness.page.isDownloadingCurrentVideo, false);
});

test('商品原下载全部仍包含全部图片视频，并保留成功后复制说明', async () => {
  const { page, calls, flushTimers } = createPage();
  await page.handleDownload();
  flushTimers();
  assert.deepStrictEqual(calls.downloads[0].urls, [imageUrl, currentUrl, otherUrl]);
  assert.strictEqual(calls.downloads[0].options.getType(imageUrl, 0), 'image');
  assert.strictEqual(calls.downloads[0].options.getType(currentUrl, 1), 'video');
  assert.deepStrictEqual(calls.copied, [page.goodsData.description]);
});

test('商品下载全部的原图片字段回退保持不变', async () => {
  const { page, calls, flushTimers } = createPage();
  page.productMediaList = [];
  page.praseImageListToObjList = input => input.map(fileUrl => ({ fileUrl, fileType: fileUrl.endsWith('.mp4') ? 'video' : 'image' }));
  await page.handleDownload();
  flushTimers();
  assert.deepStrictEqual(calls.downloads[0].urls, [imageUrl, otherUrl]);
  assert.deepStrictEqual(calls.copied, [page.goodsData.description]);
});

(async () => {
  let failed = 0;
  for (const { name, fn } of tests) {
    try { await fn(); console.log(`ok - ${name}`); }
    catch (error) { failed += 1; console.error(`not ok - ${name}\n${error.stack}`); }
  }
  console.log(`${tests.length - failed}/${tests.length} passed`);
  if (failed) process.exitCode = 1;
})();
