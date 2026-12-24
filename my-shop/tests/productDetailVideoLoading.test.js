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
const timers = new Map();
let timerId = 0;
const videoCalls = [];
const uni = { createVideoContext(id) { return { play() { videoCalls.push(['play', id]); }, pause() {}, seek() {} }; } };
function loadScript(text, file) {
  const transformed = babel.transformSync(text, { filename: file, configFile: false, babelrc: false,
    plugins: [require.resolve('@babel/plugin-transform-modules-commonjs')] }).code;
  const module = { exports: {} };
  const stub = new Proxy({}, { get() { return () => ({}); } });
  vm.runInNewContext(`(function(require,module,exports){${transformed}\n})`, {
    uni, Date, URL, console, setTimeout(fn) { const id = ++timerId; timers.set(id, fn); return id; },
    clearTimeout(id) { timers.delete(id); }
  })((request) => request.includes('videoLoadingState')
    ? loadScript(fs.readFileSync(path.join(root, 'utils/videoLoadingState.js'), 'utf8'), 'videoLoadingState.js')
    : request.includes('imageUrl')
      ? loadScript(fs.readFileSync(path.join(root, 'utils/imageUrl.js'), 'utf8'), 'imageUrl.js')
    : request.includes('BaseUrl') ? { uploadUrl: 'http://localhost:9999/api/files/' }
    : stub, module, module.exports);
  return module.exports;
}
function platformSource(platform) {
  const context = { H5: false, MP_WEIXIN: false, APP_PLUS: false };
  context[platform] = true;
  return preprocessor.preprocess(preprocessor.preprocess(source, context, { type: 'html' }), context, { type: 'js' });
}
function createPage(platform = 'H5') {
  const component = loadScript(platformSource(platform).match(/<script>([\s\S]*?)<\/script>/)[1], filename).default;
  const page = { ...component.data(), currentIndex: 0, swiperVideoStates: {}, videoLoadingTimers: {}, activeSwiperVideoIndex: -1,
    productMediaList: [{ fileUrl: '/test.mp4', fileType: 'video' }],
    $set(object, key, value) { object[key] = value; }, $nextTick(fn) { fn(); },
    clearVideoControlTimer() {}, showBottomBar() {}, updateScrollPosition() {},
    $refs: {}, getImageUrl(value) { return value; } };
  Object.keys(component.methods).forEach(key => { page[key] = component.methods[key].bind(page); });
  Object.entries(component.computed || {}).forEach(([key, getter]) => {
    Object.defineProperty(page, key, { get: () => getter.call(page) });
  });
  return page;
}
function productEvent(page, detail = {}, tags = {}) {
  return { detail, currentTarget: { dataset: { session: page.productVideoSession, attempt: page.productVideoLoading.attempt, ...tags } } };
}
let passed = 0;
function test(name, fn) { fn(); passed += 1; console.log(`ok - ${name}`); }
test('只挂载当前轮播或用户已激活的视频', () => {
  const page = createPage();
  assert.strictEqual(page.shouldMountSwiperVideo(0), true);
  assert.strictEqual(page.shouldMountSwiperVideo(1), false);
  page.updateSwiperVideoState(1, { active: true });
  assert.strictEqual(page.shouldMountSwiperVideo(1), true);
});
test('详情播放元数据不清首帧遮罩，实际进度才清除', () => {
  const page = createPage();
  page.openProductVideoPlayer(page.productMediaList[0], 0);
  page.onProductVideoLoaded({ detail: { duration: 8, width: 100, height: 200 } });
  assert.strictEqual(page.productVideoLoading.hasFrame, false);
  page.onProductVideoTimeUpdate({ detail: { currentTime: 0.1, duration: 8 } });
  assert.strictEqual(page.productVideoLoading.hasFrame, true);
  page.onProductVideoWaiting();
  assert.strictEqual(page.productVideoLoading.status, 'buffering');
  assert.strictEqual(page.productVideoLoading.hasFrame, true);
});
test('失败后重试重建播放器，关闭时清除超时任务', () => {
  const page = createPage();
  page.openProductVideoPlayer(page.productMediaList[0], 0);
  page.onProductVideoError();
  assert.strictEqual(page.productVideoLoading.status, 'error');
  page.retryProductVideo();
  assert.strictEqual(page.productVideoLoading.status, 'loading');
  assert.strictEqual(page.productVideoLoading.attempt, 1);
  page.onProductVideoLoaded(productEvent(page, { duration: 8, width: 100, height: 200 }));
  assert.ok(videoCalls.some(call => call[0] === 'play' && call[1] === page.productVideoElementId));
  page.closeProductVideoPlayer();
  assert.strictEqual(page.videoLoadingTimers.product, undefined);
});
test('首帧前零进度通知不取消超时保护', () => {
  const page = createPage();
  page.openProductVideoPlayer(page.productMediaList[0], 0);
  page.onProductVideoPlay();
  const timer = page.videoLoadingTimers.product;
  assert.ok(timer);
  page.onProductVideoTimeUpdate({ detail: { currentTime: 0 } });
  assert.strictEqual(page.videoLoadingTimers.product, timer);
  page.closeProductVideoPlayer();
});
test('离屏卸载后再次回到视频重新等待首帧并取消旧超时', () => {
  const page = createPage();
  page.onSwiperVideoPlay({ currentTarget: { dataset: { index: 0 } } });
  page.onSwiperVideoTimeUpdate({ currentTarget: { dataset: { index: 0 } }, detail: { currentTime: 1 } });
  assert.strictEqual(page.getSwiperVideoLoading(0).hasFrame, true);
  page.onThumbClick(1);
  assert.strictEqual(page.shouldMountSwiperVideo(0), false);
  assert.strictEqual(page.getSwiperVideoLoading(0).hasFrame, false);
  assert.strictEqual(page.videoLoadingTimers['swiper-0'], undefined);
});
test('App点击封面打开页级播放器并等首帧，非App仍在轮播内等首帧', () => {
  const app = createPage('APP_PLUS');
  assert.strictEqual(app.shouldShowSwiperVideoCover(0), false);
  app.activateAppSwiperVideo({ currentTarget: { dataset: { index: 0 } } });
  assert.strictEqual(app.showProductVideoPlayer, true);
  assert.strictEqual(app.shouldCoverProductVideo, true);
  app.onProductVideoTimeUpdate(productEvent(app, { currentTime: 0.2 }));
  assert.strictEqual(app.shouldCoverProductVideo, false);
  app.clearAllVideoLoadingTimers();
  assert.strictEqual(createPage('H5').shouldShowSwiperVideoCover(0), true);
});
test('三个目标平台模板编译通过，App和微信使用cover-view遮罩', () => {
  ['H5', 'MP_WEIXIN', 'APP_PLUS'].forEach(platform => {
    const template = vueCompiler.parseComponent(platformSource(platform)).template.content;
    assert.strictEqual(vueCompiler.compile(template).errors.length, 0, platform);
    assert.strictEqual(template.includes('<cover-view v-if="shouldShowSwiperVideoCover(idx)"'), platform === 'MP_WEIXIN');
    assert.strictEqual(template.includes('<view v-if="shouldShowSwiperVideoCover(idx)"'), platform === 'H5');
  });
});
test('重试和重新打开后的旧error、旧进度都不能污染新的播放状态', () => {
  const page = createPage();
  page.openProductVideoPlayer(page.productMediaList[0], 0);
  const oldEvent = productEvent(page, { currentTime: 2 });
  page.onProductVideoError();
  page.retryProductVideo();
  page.onProductVideoError(oldEvent);
  page.onProductVideoTimeUpdate(oldEvent);
  assert.strictEqual(page.productVideoLoading.status, 'loading');
  assert.strictEqual(page.productVideoLoading.hasFrame, false);
  page.closeProductVideoPlayer();
  page.onProductVideoError(productEvent(page));
  assert.strictEqual(page.productVideoLoading.status, 'loading');
  page.openProductVideoPlayer(page.productMediaList[0], 0);
  page.onProductVideoError(oldEvent);
  assert.strictEqual(page.productVideoLoading.status, 'loading');
  page.onProductVideoTimeUpdate(productEvent(page, { currentTime: 0.2 }));
  assert.strictEqual(page.productVideoLoading.hasFrame, true);
  page.closeProductVideoPlayer();
});
test('轮播离屏卸载或重试后拒绝旧节点错误通知', () => {
  const page = createPage();
  const firstState = page.getSwiperVideoState(0);
  const stale = { currentTarget: { dataset: { index: 0, session: firstState.session, attempt: 0 } } };
  page.onThumbClick(1);
  page.onThumbClick(0);
  page.onSwiperVideoError(stale);
  assert.notStrictEqual(page.getSwiperVideoLoading(0).status, 'error');
  page.retrySwiperVideo(0);
  page.onSwiperVideoError(stale);
  assert.strictEqual(page.getSwiperVideoLoading(0).status, 'loading');
  page.clearAllVideoLoadingTimers();
});
test('关闭或滑离后，排队中的重试回调不会重新播放视频', () => {
  const page = createPage();
  const queued = [];
  page.$nextTick = fn => queued.push(fn);
  page.openProductVideoPlayer(page.productMediaList[0], 0);
  page.retryProductVideo();
  page.closeProductVideoPlayer();
  const beforeCloseCallbacks = videoCalls.length;
  queued.splice(0).forEach(fn => fn());
  assert.strictEqual(videoCalls.length, beforeCloseCallbacks);
  page.retrySwiperVideo(0);
  page.onThumbClick(1);
  const beforeSwiperCallbacks = videoCalls.length;
  queued.splice(0).forEach(fn => fn());
  assert.strictEqual(videoCalls.length, beforeSwiperCallbacks);
});
test('详情实际缩略方法完整保留COS签名、已处理参数和片段', () => {
  const page = createPage();
  const signed = 'https://demo.cos.ap-shanghai.myqcloud.com/photo.jpg?q-signature=example&token=example#preview';
  const processed = 'https://demo.cos.ap-shanghai.myqcloud.com/photo.jpg?imageMogr2/thumbnail/500x#preview';
  for (const method of ['getSmallThumbUrl', 'getDetailThumbUrl']) {
    assert.strictEqual(page[method](signed), signed);
    assert.strictEqual(page[method](processed), processed);
  }
});
test('详情实际缩略方法继续生成无参数图片缩略图，且服务器明确缩略图优先', () => {
  const page = createPage();
  const image = 'https://demo.cos.ap-shanghai.myqcloud.com/photo.jpg#preview';
  assert.strictEqual(page.getSmallThumbUrl(image), 'https://demo.cos.ap-shanghai.myqcloud.com/photo.jpg?imageMogr2/thumbnail/200x/format/webp/quality/80#preview');
  assert.strictEqual(page.getDetailThumbUrl(image), 'https://demo.cos.ap-shanghai.myqcloud.com/photo.jpg?imageMogr2/thumbnail/800x/format/webp/quality/80#preview');
  const thumb = 'https://media.example.test/thumb.jpg?token=example#preview';
  assert.strictEqual(page.getSmallThumbUrl({ fileUrl: image, thumbUrl: thumb }), thumb);
});
test('详情图片缩略入口拒绝原视频，明确封面保留其完整访问参数', () => {
  const page = createPage();
  const video = 'https://media.example.test/video.mp4?token=example#preview';
  const poster = 'https://media.example.test/poster.jpg?token=example#preview';
  for (const method of ['getSmallThumbUrl', 'getDetailThumbUrl']) {
    assert.strictEqual(page[method](video), '');
    assert.strictEqual(page[method]({ fileType: 'video', fileUrl: video, coverUrl: poster }), poster);
  }
});
test('转存后的显式截帧封面按图片渲染，不再挂载成第二个视频', () => {
  const page = createPage();
  const snapshot = 'https://example.test/a.mp4?ci-process=snapshot&time=1000#cover';
  assert.strictEqual(page.isVideoUrl(snapshot), false);
  assert.strictEqual(page.praseImageListToObjList([snapshot])[0].fileType, 'image');
});
console.log(`${passed} 项详情视频行为测试通过`);
