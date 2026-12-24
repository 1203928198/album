const assert = require('node:assert/strict');
const { test } = require('node:test');
const fs = require('fs');
const path = require('path');
const vm = require('vm');
const babel = require('@babel/core');
const compiler = require('vue-template-compiler');
const preprocess = require('@dcloudio/vue-cli-plugin-uni/packages/webpack-preprocess-loader/preprocess/lib/preprocess');
const initPreprocessContext = require('@dcloudio/uni-cli-shared/lib/preprocess');

const root = path.resolve(__dirname, '..');
const filename = path.join(root, 'subpages/shop/productDetail/productDetail.vue');
const source = fs.readFileSync(filename, 'utf8');
const plain = value => JSON.parse(JSON.stringify(value));
const packageJson = require(path.join(root, 'package.json'));
// 与DCloud插件发现规则一致：未安装App平台时APP_PLUS不存在，不能人工补false掩盖条件编译错误。
const installedPlatforms = Object.keys({ ...packageJson.dependencies, ...packageJson.devDependencies })
  .filter(id => /^(uni-|@[\w-]+(\.)?[\w-]+\/uni-)/.test(id))
  .map(id => {
    try { return require(`${id}/package.json`)['uni-app']; } catch (_) { return null; }
  }).filter(config => config && config.name).map(config => config.name);

function platformSource(platform) {
  const name = { H5: 'h5', MP_WEIXIN: 'mp-weixin', APP_PLUS: 'app-plus' }[platform];
  const flags = initPreprocessContext(name, installedPlatforms).vueContext;
  return preprocess.preprocess(preprocess.preprocess(source, flags, { type: 'html' }), flags, { type: 'js' });
}

// 每个用例执行真实页面脚本；原生调用、异步队列和时钟均独立，避免跨用例误通过。
function createFixture(platform = 'MP_WEIXIN') {
  const calls = [];
  const timers = new Map();
  const ticks = [];
  let now = 1000;
  let timerId = 0;
  class Clock extends Date { static now() { return now; } }
  const contexts = new Map();
  const uni = {
    getSystemInfoSync: () => ({ windowWidth: 375, windowHeight: 734, screenWidth: 375, screenHeight: 812 }),
    getStorageSync: () => '',
    navigateBack: options => calls.push(['navigateBack', plain(options || {})]),
    getVideoInfo: options => calls.push(['getVideoInfo', options]),
    $off() {},
    createVideoContext(id) {
      if (!contexts.has(id)) contexts.set(id, {
        play() { calls.push(['play', id]); },
        pause() { calls.push(['pause', id]); },
        seek(time) { calls.push(['seek', id, time]); },
        requestFullScreen(options) { calls.push(['requestFullScreen', id, { direction: options.direction }]); },
        exitFullScreen() { calls.push(['exitFullScreen', id]); },
      });
      return contexts.get(id);
    },
  };
  const generic = new Proxy({ __esModule: true, default: {} }, {
    get(target, key) { return key in target ? target[key] : () => ({}); },
  });
  function load(text, moduleFilename) {
    const code = babel.transformSync(text, { filename: moduleFilename, babelrc: false, configFile: false,
      plugins: [require.resolve('@babel/plugin-transform-modules-commonjs')] }).code;
    const module = { exports: {} };
    const run = vm.runInNewContext(`(function(require,module,exports){${code}\n})`, {
      uni, console, URL, Date: Clock, Number,
      setTimeout(fn, delay) { const id = ++timerId; timers.set(id, { fn, at: now + delay }); return id; },
      clearTimeout(id) { timers.delete(id); },
    }, { filename: moduleFilename });
    run(request => {
      if (request.includes('videoLoadingState')) return load(fs.readFileSync(path.join(root, 'utils/videoLoadingState.js'), 'utf8'), 'videoLoadingState.js');
      if (request.includes('imageUrl')) return load(fs.readFileSync(path.join(root, 'utils/imageUrl.js'), 'utf8'), 'imageUrl.js');
      if (request.includes('productVideoActions')) return load(fs.readFileSync(path.join(root, 'utils/productVideoActions.js'), 'utf8'), 'productVideoActions.js');
      if (request.includes('imageSearch')) return load(fs.readFileSync(path.join(root, 'utils/imageSearch.js'), 'utf8'), 'imageSearch.js');
      if (request.includes('BaseUrl')) return { baseURL: 'https://api.example.test', uploadUrl: 'https://media.example.test/api/files/' };
      if (request.includes('navbar')) return { statusBarHeight: 24, capsuleWidth: 87, capsuleHeight: 32, navbarPaddingY: 4, navbarPaddingX: 7 };
      return generic;
    }, module, module.exports);
    return module.exports;
  }
  const component = load(compiler.parseComponent(platformSource(platform)).script.content, filename).default;
  const page = Object.assign({}, component.data(), {
    $set(target, key, value) { target[key] = value; },
    $nextTick(fn) { ticks.push(fn); },
    $refs: {},
  });
  Object.entries(component.methods).forEach(([name, method]) => { page[name] = method.bind(page); });
  Object.entries(component.computed || {}).forEach(([name, computed]) => {
    Object.defineProperty(page, name, { configurable: true, get: () => (typeof computed === 'function' ? computed : computed.get).call(page) });
  });
  page.productMediaList = [{ fileType: 'video', fileUrl: '/tests/portrait.mp4' }];
  return { page, calls, timers, component, uni,
    flushTicks() { ticks.splice(0).forEach(fn => fn()); },
    advance(ms) {
      now += ms;
      [...timers].filter(([, timer]) => timer.at <= now).forEach(([id, timer]) => { timers.delete(id); timer.fn(); });
    },
  };
}

function swiperEvent(page, detail = {}, tags = {}) {
  const state = page.getSwiperVideoState(0);
  return { detail, currentTarget: { dataset: { index: 0, session: state.session,
    attempt: page.getSwiperVideoLoading(0).attempt, ...tags } } };
}
function productEvent(page, detail = {}, tags = {}) {
  return { detail, currentTarget: { dataset: { session: page.productVideoSession,
    attempt: page.productVideoLoading.attempt, ...tags } } };
}
function prepareInline(fixture, playing = false) {
  const { page } = fixture;
  page.updateSwiperVideoState(0, { active: true, fullscreen: false });
  page.onSwiperVideoTimeUpdate(swiperEvent(page, { currentTime: 12.5, duration: 60 }));
  if (playing) page.onSwiperVideoPlay(swiperEvent(page));
  else page.onSwiperVideoPause(swiperEvent(page));
  fixture.calls.length = 0;
}
function prepareOverlay(fixture) {
  const { page } = fixture;
  page.openProductVideoPlayer(page.productMediaList[0], 0);
  page.onProductVideoLoaded(productEvent(page, { width: 1920, height: 1080, duration: 100 }));
  fixture.flushTicks();
  page.onProductVideoTimeUpdate(productEvent(page, { currentTime: 21, duration: 100 }));
  page.onProductVideoPause(productEvent(page));
  fixture.calls.length = 0;
}
const transportCalls = fixture => fixture.calls.filter(call => ['play', 'pause', 'seek'].includes(call[0]));

const nativeFullscreenCalls = fixture => fixture.calls.filter(call => ['requestFullScreen', 'exitFullScreen'].includes(call[0]));

function templateNodes(platform = 'MP_WEIXIN') {
  const result = compiler.compile(compiler.parseComponent(platformSource(platform)).template.content);
  assert.deepEqual(result.errors, []);
  const nodes = [];
  const seen = new Set();
  function visit(node) {
    if (!node || node.type !== 1 || seen.has(node)) return;
    seen.add(node); nodes.push(node);
    (node.children || []).forEach(visit);
    (node.ifConditions || []).forEach(item => visit(item.block));
  }
  visit(result.ast);
  return nodes;
}
const hasClass = (node, name) => (' ' + (node.attrsMap.class || '') + ' ').includes(' ' + name + ' ');
function insideVideo(node) { let parent = node.parent; while (parent && parent.tag !== 'video') parent = parent.parent; return !!parent; }

test('打开预览及横向元数据均保持默认竖屏，只有用户放大才横屏', () => {
  const fixture = createFixture();
  const { page } = fixture;
  page.openProductVideoPlayer(page.productMediaList[0], 0);
  assert.equal(page.isPlayerLandscape, false);
  page.onProductVideoLoaded(productEvent(page, { width: 1920, height: 1080, duration: 60 }));
  assert.equal(page.isPlayerLandscape, false);
  assert.deepEqual(nativeFullscreenCalls(fixture), []);
});

test('放大请求当前视频原生90度全屏，界面状态等待全屏事件', () => {
  const fixture = createFixture(); prepareOverlay(fixture);
  fixture.page.onProductVideoZoom();
  assert.deepEqual(nativeFullscreenCalls(fixture), [['requestFullScreen', fixture.page.productVideoElementId, { direction: 90 }]]);
  assert.equal(fixture.page.isPlayerLandscape, false);
});

test('真实fullscreenchange进入与退出驱动横屏状态', () => {
  const fixture = createFixture(); prepareOverlay(fixture);
  fixture.page.onProductVideoFullscreenChange(productEvent(fixture.page, { fullScreen: true, direction: 'horizontal' }));
  assert.equal(fixture.page.isPlayerLandscape, true);
  fixture.page.onProductVideoFullscreenChange(productEvent(fixture.page, { fullScreen: false, direction: 'vertical' }));
  assert.equal(fixture.page.isPlayerLandscape, false);
});

test('横屏返回退出原生全屏保留预览，竖屏返回关闭预览', () => {
  const fixture = createFixture(); prepareOverlay(fixture);
  fixture.page.isPlayerLandscape = true;
  fixture.page.onProductVideoBack();
  assert.deepEqual(nativeFullscreenCalls(fixture), [['exitFullScreen', fixture.page.productVideoElementId]]);
  assert.equal(fixture.page.showProductVideoPlayer, true);
  fixture.page.isPlayerLandscape = false;
  fixture.page.onProductVideoBack();
  assert.equal(fixture.page.showProductVideoPlayer, false);
});

test('已关闭或旧session全屏事件不能重新打开横屏状态', () => {
  const fixture = createFixture(); prepareOverlay(fixture);
  const stale = productEvent(fixture.page, { fullScreen: true });
  fixture.page.closeProductVideoPlayer();
  fixture.page.onProductVideoFullscreenChange(stale);
  assert.equal(fixture.page.isPlayerLandscape, false);
  assert.equal(fixture.page.showProductVideoPlayer, false);
});

test('拖动进度保留暂停状态，不因seek主动开始播放', () => {
  for (const playing of [false, true]) {
    const fixture = createFixture(); prepareOverlay(fixture);
    fixture.page.isProductVideoPlaying = playing;
    fixture.page.onProductVideoSeek({ detail: { value: 40 } });
    assert.ok(fixture.calls.some(call => call[0] === 'seek' && call[1] === fixture.page.productVideoElementId && call[2] === 40));
    assert.equal(fixture.page.isProductVideoPlaying, playing);
    if (!playing) assert.equal(fixture.calls.some(call => call[0] === 'play'), false);
  }
});

test('顶部放大捕获当前12.5秒并维持原暂停或播放，关闭将21秒回传顶部', () => {
  for (const playing of [false, true]) {
    const fixture = createFixture(); prepareInline(fixture, playing);
    const { page } = fixture;
    page.onSwiperVideoFullscreenTap(swiperEvent(page));
    assert.equal(page.videoCurrentTime, 12.5);
    assert.equal(page.isProductVideoPlaying, false, '发出播放意图不能提前显示已播放');
    assert.equal(page.productVideoWantsPlaying, playing);
    fixture.flushTicks();
    page.onProductVideoLoaded(productEvent(page, { width: 1920, height: 1080, duration: 60 }));
    fixture.flushTicks();
    if (playing) page.onProductVideoPlay(productEvent(page)); else page.onProductVideoPause(productEvent(page));
    assert.equal(page.isProductVideoPlaying, playing, '只有当前原生事件可确认播放状态');
    page.onProductVideoTimeUpdate(productEvent(page, { currentTime: 21, duration: 60 }));
    if (playing) page.onProductVideoPlay(productEvent(page)); else page.onProductVideoPause(productEvent(page));
    fixture.calls.length = 0;
    page.closeProductVideoPlayer(); fixture.flushTicks();
    assert.equal(page.getSwiperVideoState(0).playing, false, '新来源节点metadata前不假装已经恢复播放');
    assert.equal(fixture.calls.some(call => call[0] === 'seek' && call[1] === 'video-swiper-0'), false,
      '来源节点重建后也须等metadata再seek');
    page.onSwiperVideoLoaded(swiperEvent(page, { width: 1920, height: 1080, duration: 60 }));
    fixture.flushTicks();
    if (playing) page.onSwiperVideoPlay(swiperEvent(page)); else page.onSwiperVideoPause(swiperEvent(page));
    assert.equal(page.getSwiperVideoState(0).currentTime, 21);
    assert.equal(page.getSwiperVideoState(0).playing, playing);
    assert.ok(fixture.calls.some(call => call[0] === 'seek' && call[1] === 'video-swiper-0' && call[2] === 21));
  }
});

test('微信播放、返回和放大覆盖控件位于原生video内部', () => {
  const nodes = templateNodes();
  for (const name of ['swiper-video-close', 'custom-video-fullscreen-btn', 'product-video-player__close', 'product-video-player__center-play', 'product-video-player__zoom']) {
    const matches = nodes.filter(node => hasClass(node, name));
    assert.ok(matches.length, name);
    assert.ok(matches.every(insideVideo), name + '需要嵌套video原生层');
  }
  const video = nodes.find(node => node.tag === 'video' && node.attrsMap[':id'] === 'productVideoElementId');
  assert.equal(video.attrsMap['@fullscreenchange'], 'onProductVideoFullscreenChange');
});

test('微信首帧白层包含真实封面cover-image，不把已知封面永久盖白', () => {
  const nodes = templateNodes();
  const covers = nodes.filter(node => hasClass(node, 'video-first-frame-cover'));
  assert.ok(covers.length >= 2);
  for (const cover of covers) {
    assert.ok(nodes.some(node => node.tag === 'cover-image' && (() => {
      let parent = node.parent; while (parent && parent !== cover) parent = parent.parent;
      return parent === cover;
    })()), '首帧层需保留封面图片');
  }
});

test('播放器底栏覆盖全部商品操作，音量与收起入口使用独立点击', () => {
  for (const platform of ['MP_WEIXIN', 'H5']) {
    const text = compiler.parseComponent(platformSource(platform)).template.content;
    for (const label of ['图搜', '一键转发', '加入购物车', '立即购买', '查看购物车']) assert.ok(text.includes(label), platform + ':' + label);
    assert.ok(/静音|声音|音量/.test(text), platform + ':音量');
    assert.ok(text.includes('收起'), platform + ':收起');
    assert.ok(text.includes('下载'), platform + ':下载');
  }
});

test('计数在缩略条静态布局中，避免定位到放大按钮区域', () => {
  const nodes = templateNodes();
  const count = nodes.find(node => hasClass(node, 'thumb-count'));
  assert.ok(count);
  let parent = count.parent;
  while (parent && !hasClass(parent, 'swiper-thumb-bar')) parent = parent.parent;
  assert.ok(parent);
  const style = source.match(/\.thumb-count\s*\{([^}]+)\}/)[1];
  assert.doesNotMatch(style, /position:\s*(absolute|fixed)/);
});

test('三平台模板能编译，顶部视频保持cover铺满、预览保持contain比例', () => {
  for (const platform of ['MP_WEIXIN', 'H5', 'APP_PLUS']) {
    const nodes = templateNodes(platform);
    const inline = nodes.find(node => node.tag === 'video' && hasClass(node, 'swiper-native-video'));
    const overlay = nodes.find(node => node.tag === 'video' && node.attrsMap[':id'] === 'productVideoElementId');
    if (platform === 'APP_PLUS') {
      assert.equal(inline, undefined);
      let parent = overlay.parent;
      while (parent) { assert.notEqual(parent.tag, 'scroll-view'); assert.notEqual(parent.tag, 'swiper'); parent = parent.parent; }
      for (const name of ['product-video-player__close', 'product-video-player__tools', 'product-video-player__center-play']) {
        assert.equal(nodes.find(node => hasClass(node, name)).tag, 'cover-view', 'App控件能盖住原生视频');
      }
      assert.equal(overlay.attrsMap[':show-play-btn'], 'isPlayerLandscape', '原生横屏继续提供播放控件');
    } else {
      assert.equal(inline.attrsMap['object-fit'], 'cover');
      assert.equal(inline.attrsMap[':enable-progress-gesture'], 'false');
    }
    assert.equal(overlay.attrsMap['object-fit'], 'contain');
  }
});

test('App点击封面复用页级播放器，关闭不向滚动区域挂原生视频，再打开接着播放', () => {
  const f = createFixture('APP_PLUS');
  const { page } = f;
  page.activateAppSwiperVideo({ currentTarget: { dataset: { index: 0 } } });
  assert.equal(page.showProductVideoPlayer, true);
  assert.equal(page.productVideoWantsPlaying, true);
  assert.equal(transportCalls(f).some(call => call[0] === 'play'), false, '等元数据就绪再播放');
  page.onProductVideoLoaded(productEvent(page, { width: 1080, height: 1920, duration: 60 }));
  page.onProductVideoTimeUpdate(productEvent(page, { currentTime: 21, duration: 60 }));
  page.closeProductVideoPlayer();
  assert.equal(page.getSwiperVideoState(0).active, false);
  assert.equal(page.getSwiperVideoState(0).currentTime, 21);
  assert.equal(page.getSwiperVideoState(0).playing, false);
  page.activateAppSwiperVideo({ currentTarget: { dataset: { index: 0 } } });
  assert.equal(page.productVideoInitialTime, 21);
  page.onProductVideoLoaded(productEvent(page, { width: 1080, height: 1920, duration: 60 }));
  assert.ok(transportCalls(f).some(call => call[0] === 'seek' && call[2] === 21));
  page.closeProductVideoPlayer();
});

test('App没有metadata事件时，原生play后仍可以暂停、继续并保留进度', () => {
  const f = createFixture('APP_PLUS');
  const { page } = f;
  page.activateAppSwiperVideo({ currentTarget: { dataset: { index: 0 } } });
  page.onProductVideoPlay(productEvent(page));
  page.onProductVideoTimeUpdate(productEvent(page, { currentTime: 8, duration: 60 }));
  f.calls.length = 0;
  page.toggleProductVideoPlay();
  assert.ok(transportCalls(f).some(call => call[0] === 'pause'));
  page.onProductVideoPause(productEvent(page));
  page.toggleProductVideoPlay();
  assert.ok(transportCalls(f).some(call => call[0] === 'play'));
  assert.equal(page.videoCurrentTime, 8);
  page.closeProductVideoPlayer();
});

test('App播完后关闭，再打开从头播放，不停在已结束的位置', () => {
  const f = createFixture('APP_PLUS');
  const { page } = f;
  page.updateSwiperVideoState(0, { currentTime: 60, duration: 60 });
  page.activateAppSwiperVideo({ currentTarget: { dataset: { index: 0 } } });
  assert.equal(page.productVideoInitialTime, 0);
  assert.equal(page.productVideoWantsPlaying, true);
  page.closeProductVideoPlayer();
});

test('微信上拉不重建播放节点，完全离屏后暂停且回滚不会自动播放', () => {
  const f = createFixture(); prepareInline(f, true);
  const { page } = f;
  const session = page.getSwiperVideoState(0).session;
  let sizeReads = 0;
  f.uni.getSystemInfoSync = () => { sizeReads++; return { windowWidth: 375 }; };
  page.onProductDetailScroll({ detail: { scrollTop: 30 } });
  page.onProductDetailScroll({ detail: { scrollTop: 31 } });
  assert.equal(sizeReads, 1, '滚动只取一次容器宽度');
  assert.equal(page.getSwiperVideoState(0).playing, true);
  assert.equal(page.getSwiperVideoState(0).session, session);
  f.calls.length = 0;
  page.onProductDetailScroll({ detail: { scrollTop: 320 } });
  assert.ok(transportCalls(f).some(call => call[0] === 'pause'));
  assert.equal(page.getSwiperVideoState(0).currentTime, 12.5);
  assert.equal(page.getSwiperVideoState(0).session, session);
  f.calls.length = 0;
  page.onProductDetailScroll({ detail: { scrollTop: 0 } });
  assert.equal(transportCalls(f).some(call => call[0] === 'play'), false);
});

test('正文不同视频即使索引相同，也不能借用顶部视频进度和播放状态', () => {
  const fixture = createFixture(); prepareInline(fixture, true);
  fixture.page.openProductVideoPlayer({ fileType: 'video', fileUrl: '/tests/detail-other.mp4' }, 0);
  assert.equal(fixture.page.videoCurrentTime, 0);
  assert.equal(fixture.page.isProductVideoPlaying, false);
  assert.equal(fixture.page.productVideoOriginState, null);
});

test('隐藏页主动暂停同步播放状态，返回后中心按钮一次即可重新播放', () => {
  const fixture = createFixture(); prepareOverlay(fixture);
  fixture.page.onProductVideoPlay(productEvent(fixture.page));
  assert.equal(fixture.page.isProductVideoPlaying, true);
  fixture.component.onHide.call(fixture.page);
  assert.equal(fixture.page.isProductVideoPlaying, false);
  fixture.page.productVideoPageHidden = false;
  fixture.calls.length = 0;
  fixture.page.toggleProductVideoPlay();
  assert.ok(fixture.calls.some(call => call[0] === 'play' && call[1] === fixture.page.productVideoElementId));
});

test('导航空白层穿透点击，只有可见图标接收事件，隐藏返回占位不拦原生返回', () => {
  // 展开真实SCSS嵌套后核对生效选择器，避免只匹配源码块漏掉导航内层规则。
  const styles = require('sass').renderSync({ data: source.match(/<style[^>]*>([\s\S]*?)<\/style>/)[1],
    logger: { warn() {}, debug() {} } }).css.toString().replace(/\/\*[\s\S]*?\*\//g, '');
  const rules = selector => [...styles.matchAll(/([^{}]+)\{([^{}]*)\}/g)]
    .filter(match => match[1].trim() === selector).map(match => match[2]).join('\n');
  assert.match(rules('.top-icons'), /pointer-events\s*:\s*none/);
  assert.match(rules('.top-icons .icon'), /pointer-events\s*:\s*auto/);
  assert.match(rules('.top-icons .icon--video-placeholder'), /pointer-events\s*:\s*none/);
  const nodes = templateNodes();
  const navigation = nodes.find(node => hasClass(node, 'top-icons') && node.attrsMap['v-if'] === 'productDetailReady');
  assert.ok(navigation);
  assert.ok(!navigation.events || !navigation.events.tap, '空导航容器不承担整行点击事件');
});

test('封面按实际1920x1080尺寸显式缩放：顶部cover铺满，预览contain保持比例', () => {
  const { page } = createFixture();
  const media = { fileType: 'video', fileUrl: '/tests/wide.mp4', coverUrl: 'https://media.example.test/wide.jpg' };
  const poster = page.getVideoPosterUrl(media);
  page.videoPosterSizes = { [page.getVideoPosterKey(poster)]: { width: 1920, height: 1080 } };
  const getDimensions = enlarged => {
    const style = page.getVideoPosterStyle(media, enlarged);
    if (typeof style === 'object') return [style.width, style.height];
    return ['width', 'height'].map(property => {
      const match = new RegExp('(?:^|;)\\s*' + property + '\\s*:\\s*([^;]+)').exec(style);
      return match && match[1].trim();
    });
  };
  assert.deepEqual(getDimensions(false), ['569px', '320px']);
  assert.deepEqual(getDimensions(true), ['375px', '211px']);
  const posters = templateNodes().filter(node => node.tag === 'cover-image' && hasClass(node, 'video-first-frame-poster'));
  assert.ok(posters.length >= 2);
  assert.ok(posters.every(node => (node.attrsMap[':style'] || '').includes('getVideoPosterStyle')),
    'cover-image不能只依赖object-fit，每处都要应用真实像素尺寸');
});

test('封面真实加载和complete只写安全缓存键，不能调用项目HTTP别名$delete', () => {
  const fixture = createFixture();
  const { page, uni } = fixture;
  const media = { fileType: 'video', fileUrl: '/tests/signed.mp4',
    coverUrl: 'https://media.example.test/100xc.cover.jpg?signature=a%2Fb&expires=123#poster' };
  const poster = page.getVideoPosterUrl(media);
  const writes = [];
  const loads = [];
  page.videoPosterSizes = {};
  page.videoPosterRequests = {};
  page.$set = (target, key, value) => {
    assert.match(key, /^p_[a-f0-9]+$/, 'uni数据路径不能把完整URL当对象key');
    writes.push({ target, key, value });
    target[key] = value;
  };
  page.$delete = () => { throw new Error('$delete是HTTP DELETE别名，不能用于Vue缓存清理'); };
  uni.getImageInfo = options => {
    loads.push(options.src);
    options.success({ width: 1920, height: 1080 });
    options.complete();
  };
  page.prepareVideoPoster(media);
  const key = page.getVideoPosterKey(poster);
  assert.match(key, /^p_[a-f0-9]+$/);
  assert.deepEqual(loads, [poster]);
  assert.deepEqual(plain(page.videoPosterSizes[key]), { width: 1920, height: 1080 });
  assert.equal(page.videoPosterRequests[key], false);
  assert.equal(writes[0].value, true);
  assert.equal(writes.at(-1).value, false);
  page.prepareVideoPoster(media);
  assert.equal(loads.length, 1, '成功的尺寸缓存不重复发起getImageInfo');
});


// 回归：Vue nextTick只保证视图提交，不能当作原生视频metadata就绪。
test('放大新节点metadata前不提前seek或play，等待原生节点就绪再恢复', () => {
  const fixture = createFixture(); prepareInline(fixture, true);
  const { page } = fixture;
  page.openProductVideoPlayer(page.productMediaList[0], 0);
  fixture.flushTicks();
  assert.deepEqual(transportCalls(fixture).filter(call => call[1] !== 'video-swiper-0' && call[0] !== 'pause'), [],
    'metadata前的seek/play会在第二次挂载时丢失或落到旧节点');
});

test('当前节点metadata到达后按顺序恢复12.5秒和播放，重复metadata不重启', () => {
  for (const playing of [false, true]) {
    const fixture = createFixture(); prepareInline(fixture, playing);
    const { page } = fixture;
    page.openProductVideoPlayer(page.productMediaList[0], 0);
    fixture.flushTicks();
    fixture.calls.length = 0;
    page.onProductVideoLoaded(productEvent(page, { width: 1920, height: 1080, duration: 60 }));
    fixture.flushTicks();
    const restored = transportCalls(fixture).filter(call => call[1] !== 'video-swiper-0');
    assert.ok(restored.some(call => call[0] === 'seek' && call[2] === 12.5), '就绪后必须恢复当前位置');
    assert.equal(restored.some(call => call[0] === 'play'), playing, '原来暂停仍暂停，原来播放才续播');
    if (playing) assert.ok(restored.findIndex(call => call[0] === 'seek') < restored.findIndex(call => call[0] === 'play'));
    fixture.calls.length = 0;
    page.onProductVideoLoaded(productEvent(page, { width: 1920, height: 1080, duration: 60 }));
    fixture.flushTicks();
    assert.equal(transportCalls(fixture).filter(call => call[1] !== 'video-swiper-0' && ['seek', 'play'].includes(call[0])).length, 0,
      '重复metadata不能反复回到旧位置');
  }
});

test('第一轮原生pause和timeupdate迟到至收起后，不能破坏第二次放大的来源状态', () => {
  const fixture = createFixture(); prepareInline(fixture, true);
  const { page } = fixture;
  const stalePause = swiperEvent(page);
  const staleProgress = swiperEvent(page, { currentTime: 0, duration: 60 });
  page.onSwiperVideoFullscreenTap(swiperEvent(page));
  page.onProductVideoLoaded(productEvent(page, { width: 1920, height: 1080, duration: 60 }));
  fixture.flushTicks();
  page.onProductVideoPlay(productEvent(page));
  page.onProductVideoTimeUpdate(productEvent(page, { currentTime: 21, duration: 60 }));
  page.closeProductVideoPlayer(); fixture.flushTicks();
  page.onSwiperVideoLoaded(swiperEvent(page, { width: 1920, height: 1080, duration: 60 }));
  fixture.flushTicks();
  page.onSwiperVideoPlay(swiperEvent(page));
  page.onSwiperVideoPause(stalePause);
  page.onSwiperVideoTimeUpdate(staleProgress);
  assert.equal(page.getSwiperVideoState(0).playing, true, '暂停旧节点的迟到事件不能暂停已恢复节点');
  assert.equal(page.getSwiperVideoState(0).currentTime, 21, '旧0秒不能覆盖恢复位置');
  page.onSwiperVideoFullscreenTap(swiperEvent(page));
  fixture.flushTicks(); fixture.calls.length = 0;
  page.onProductVideoLoaded(productEvent(page, { width: 1920, height: 1080, duration: 60 }));
  fixture.flushTicks();
  assert.ok(transportCalls(fixture).some(call => call[1] !== 'video-swiper-0' && call[0] === 'play'),
    '第二次放大仍需按真实来源播放状态续播');
});

test('原生seek暂未到旧进度但从0正常前进时，真实正进度也能移除封面', () => {
  const fixture = createFixture(); prepareInline(fixture, true);
  const { page } = fixture;
  page.openProductVideoPlayer(page.productMediaList[0], 0);
  page.onProductVideoLoaded(productEvent(page, { width: 1920, height: 1080, duration: 60 }));
  fixture.flushTicks();
  page.onProductVideoPlay(productEvent(page));
  page.onProductVideoTimeUpdate(productEvent(page, { currentTime: 0.25, duration: 60 }));
  assert.equal(page.shouldCoverProductVideo, false, '不能因为没追上12.5秒就永久挡住实际播放画面');
  assert.equal(page.videoCurrentTime, 0.25, '应显示实际原生播放位置，不能一直显示旧来源位置');
});


test('metadata前可取消来源续播意图，原生play回调前不能显示虚假暂停状态', () => {
  const fixture = createFixture(); prepareInline(fixture, true);
  const { page } = fixture;
  page.openProductVideoPlayer(page.productMediaList[0], 0);
  assert.equal(page.productVideoWantsPlaying, true);
  assert.equal(page.isProductVideoPlaying, false);
  page.toggleProductVideoPlay();
  assert.equal(page.productVideoWantsPlaying, false, '加载中点击中心按钮可取消续播');
  fixture.flushTicks(); fixture.calls.length = 0;
  page.onProductVideoLoaded(productEvent(page, { width: 1920, height: 1080, duration: 60 }));
  fixture.flushTicks();
  assert.equal(transportCalls(fixture).some(call => call[0] === 'play'), false);
  assert.equal(page.isProductVideoPlaying, false);
  page.toggleProductVideoPlay();
  assert.ok(transportCalls(fixture).some(call => call[0] === 'play' && call[1] === page.productVideoElementId));
  assert.equal(page.isProductVideoPlaying, false, '发出play命令尚不代表原生开始播放');
  page.onProductVideoPlay(productEvent(page));
  assert.equal(page.isProductVideoPlaying, true);
});

test('每次重开及重试使用不同原生id，旧节点metadata/play/进度不能操纵新节点', () => {
  const fixture = createFixture(); prepareInline(fixture, true);
  const { page } = fixture;
  page.openProductVideoPlayer(page.productMediaList[0], 0);
  const firstId = page.productVideoElementId;
  assert.match(firstId, /^product-fullscreen-video-\d+-\d+$/);
  const stale = productEvent(page, { width: 1920, height: 1080, duration: 60, currentTime: 32 });
  page.closeProductVideoPlayer(); fixture.flushTicks();
  page.openProductVideoPlayer(page.productMediaList[0], 0);
  const secondId = page.productVideoElementId;
  assert.notEqual(secondId, firstId, '重开时同一原生id会让异步pause/seek命令串节点');
  fixture.flushTicks(); fixture.calls.length = 0;
  page.onProductVideoLoaded(stale);
  page.onProductVideoPlay(stale);
  page.onProductVideoTimeUpdate(stale);
  fixture.flushTicks();
  assert.equal(page.isProductVideoPlaying, false);
  assert.notEqual(page.videoCurrentTime, 32);
  assert.deepEqual(transportCalls(fixture).filter(call => call[1] !== 'video-swiper-0'), []);
  page.onProductVideoLoaded(productEvent(page, { width: 1920, height: 1080, duration: 60 }));
  fixture.flushTicks();
  assert.ok(transportCalls(fixture).filter(call => call[1] !== 'video-swiper-0').every(call => call[1] === secondId));
  const secondEvent = productEvent(page, { width: 1920, height: 1080, duration: 60, currentTime: 45 });
  page.onProductVideoError(productEvent(page));
  page.retryProductVideo();
  const retryId = page.productVideoElementId;
  assert.notEqual(retryId, secondId, '重试attempt也须隔离原生id');
  fixture.flushTicks(); fixture.calls.length = 0;
  page.onProductVideoLoaded(secondEvent);
  page.onProductVideoPlay(secondEvent);
  page.onProductVideoTimeUpdate(secondEvent);
  fixture.flushTicks();
  assert.equal(page.isProductVideoPlaying, false);
  assert.notEqual(page.videoCurrentTime, 45);
  assert.deepEqual(transportCalls(fixture).filter(call => call[1] !== 'video-swiper-0'), []);
  const node = templateNodes().find(node => node.tag === 'video' && hasClass(node, 'product-video-player__video'));
  assert.equal(node.attrsMap[':id'], 'productVideoElementId');
  assert.equal(node.attrsMap.id, undefined, '原生video不能保留旧固定id');
});


test('新原生节点初始化pause不能清除来源续播意图，metadata后仍可播放', () => {
  const fixture = createFixture(); prepareInline(fixture, true);
  const { page } = fixture;
  page.openProductVideoPlayer(page.productMediaList[0], 0);
  page.onProductVideoPause(productEvent(page));
  assert.equal(page.isProductVideoPlaying, false);
  assert.equal(page.productVideoWantsPlaying, true, '初始化pause不是用户取消续播');
  fixture.flushTicks(); fixture.calls.length = 0;
  page.onProductVideoLoaded(productEvent(page, { width: 1920, height: 1080, duration: 60 }));
  fixture.flushTicks();
  assert.ok(transportCalls(fixture).some(call => call[0] === 'play' && call[1] === page.productVideoElementId));
});


test('放大入口使用标准四角图标且不显示放大文字，保留按钮语义与点击入口', () => {
  for (const platform of ['MP_WEIXIN', 'H5']) {
    const nodes = templateNodes(platform);
    const buttons = nodes.filter(node => hasClass(node, 'custom-video-fullscreen-btn'));
    assert.ok(buttons.length > 0, platform);
    for (const button of buttons) {
      assert.equal(button.attrsMap['aria-label'], '放大视频');
      assert.equal(button.attrsMap['@tap.stop'], 'onSwiperVideoFullscreenTap');
      const descendants = [];
      function visit(node) { descendants.push(node); (node.children || []).forEach(visit); }
      visit(button);
      assert.ok(!descendants.some(node => node.type === 3 && /放大/.test(node.text)), '图标按钮不再显示放大文字');
      for (const corner of ['tl', 'tr', 'bl', 'br']) {
        assert.equal(descendants.filter(node => node.type === 1 && hasClass(node, 'custom-video-fullscreen-corner--' + corner)).length, 1,
          platform + ':四个方向应各有一个拐角');
      }
    }
  }
});

test('来源已播到末尾再次放大，从0开始而不是seek到末尾立即结束', () => {
  const fixture = createFixture(); prepareInline(fixture, true);
  const { page } = fixture;
  page.onSwiperVideoTimeUpdate(swiperEvent(page, { currentTime: 60, duration: 60 }));
  fixture.calls.length = 0;
  page.openProductVideoPlayer(page.productMediaList[0], 0);
  page.onProductVideoLoaded(productEvent(page, { width: 1920, height: 1080, duration: 60 }));
  fixture.flushTicks();
  assert.equal(page.videoCurrentTime, 0);
  assert.equal(transportCalls(fixture).some(call => call[0] === 'seek' && call[2] >= 59.9), false);
  assert.ok(transportCalls(fixture).some(call => call[0] === 'play' && call[1] === page.productVideoElementId));
});

test('收起后来源metadata已到但play回调未到，立即再次放大也保留续播意图', () => {
  const fixture = createFixture(); prepareInline(fixture, true);
  const { page } = fixture;
  page.openProductVideoPlayer(page.productMediaList[0], 0);
  page.onProductVideoLoaded(productEvent(page, { width: 1920, height: 1080, duration: 60 }));
  page.onProductVideoPlay(productEvent(page));
  page.onProductVideoTimeUpdate(productEvent(page, { currentTime: 21, duration: 60 }));
  page.closeProductVideoPlayer();
  page.onSwiperVideoLoaded(swiperEvent(page, { width: 1920, height: 1080, duration: 60 }));
  fixture.flushTicks();
  assert.equal(page.getSwiperVideoState(0).playing, false, 'play命令发出后还未收到原生确认');
  page.openProductVideoPlayer(page.productMediaList[0], 0);
  assert.equal(page.productVideoWantsPlaying, true, '不能在metadata与play回调之间丢失来源续播意图');
  fixture.calls.length = 0;
  page.onProductVideoLoaded(productEvent(page, { width: 1920, height: 1080, duration: 60 }));
  fixture.flushTicks();
  assert.ok(transportCalls(fixture).some(call => call[0] === 'play' && call[1] === page.productVideoElementId));
});


test('来源已恢复实际播放后由用户暂停，再放大不能被旧恢复意图强制续播', () => {
  const fixture = createFixture(); prepareInline(fixture, true);
  const { page } = fixture;
  page.openProductVideoPlayer(page.productMediaList[0], 0);
  page.onProductVideoLoaded(productEvent(page, { width: 1920, height: 1080, duration: 60 }));
  page.onProductVideoPlay(productEvent(page));
  page.onProductVideoTimeUpdate(productEvent(page, { currentTime: 21, duration: 60 }));
  page.closeProductVideoPlayer();
  page.onSwiperVideoLoaded(swiperEvent(page, { width: 1920, height: 1080, duration: 60 }));
  page.onSwiperVideoPlay(swiperEvent(page));
  page.onSwiperVideoPause(swiperEvent(page));
  page.openProductVideoPlayer(page.productMediaList[0], 0);
  assert.equal(page.productVideoWantsPlaying, false, '已开始实际播放后，原生暂停应成为最新来源状态');
  fixture.calls.length = 0;
  page.onProductVideoLoaded(productEvent(page, { width: 1920, height: 1080, duration: 60 }));
  fixture.flushTicks();
  assert.equal(transportCalls(fixture).some(call => call[0] === 'play' && call[1] === page.productVideoElementId), false);
});
