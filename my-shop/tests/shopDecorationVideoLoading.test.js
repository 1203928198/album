const assert = require('assert');
const fs = require('fs');
const path = require('path');
const vm = require('vm');
const { test } = require('node:test');
const babel = require('@babel/core');
const compiler = require('vue-template-compiler');
const preprocess = require('@dcloudio/vue-cli-plugin-uni/packages/webpack-preprocess-loader/preprocess/lib/preprocess');

const root = path.resolve(__dirname, '..');

// 执行真实页面方法，使用可推进的时钟验证首帧、超时和旧播放事件隔离。
function loadComponent(relativePath) {
  let now = 100;
  let timerId = 0;
  const timers = new Map();
  const events = [];
  const videoCalls = [];
  class Clock extends Date { static now() { return now; } }
  const helperSource = fs.readFileSync(path.join(root, 'utils/videoLoadingState.js'), 'utf8')
    .replace(/export\s+(const|function)\s+/g, '$1 ');
  const helper = vm.runInNewContext(`${helperSource}\n({createVideoLoadingState, reduceVideoLoadingState, shouldCoverVideo, VIDEO_LOADING_TIMEOUT_MS})`, { Date: Clock, Number });
  const filename = path.join(root, relativePath);
  const descriptor = compiler.parseComponent(fs.readFileSync(filename, 'utf8'));
  const code = babel.transformSync(descriptor.script.content, {
    filename, babelrc: false, configFile: false,
    plugins: [require.resolve('@babel/plugin-transform-modules-commonjs')],
  }).code;
  const posterCalls = [];
  const generic = new Proxy({ __esModule: true, default: {}, TIME_OPTIONS: [] }, {
    get(target, key) { return key in target ? target[key] : () => ({}); },
  });
  const module = { exports: {} };
  const sandbox = {
    module, exports: module.exports, console, Date: Clock,
    setTimeout(fn, delay) { const id = ++timerId; timers.set(id, { fn, at: now + delay }); return id; },
    clearTimeout(id) { timers.delete(id); },
    uni: { createVideoContext: id => ({ play() { videoCalls.push(['play', id]); }, pause() { videoCalls.push(['pause', id]); }, requestFullScreen() { videoCalls.push(['fullscreen', id]); } }) },
    require(request) {
      if (request.includes('videoLoadingState')) return helper;
      if (request.includes('imageUrl')) return {
        normalizeImageUrl: value => String(value || ''),
        getListThumbUrl: value => value,
        getVideoPosterUrl(media) {
          posterCalls.push(media);
          return media && typeof media === 'object' ? media.coverUrl || media.poster || '' : '';
        },
      };
      if (request.includes('BaseUrl')) return { __esModule: true, default: '', uploadUrl: '' };
      return generic;
    },
  };
  vm.runInNewContext(code, sandbox, { filename });
  const component = module.exports.default;
  const context = {
    ...(relativePath.endsWith('ShopDecorateView.vue') ? component.data() : {
      decorateVideoPlayer: { visible: false, url: '', poster: '', loadingState: null, session: 0 },
    }),
    visibleModuleList: [],
    $set(target, key, value) { target[key] = value; },
    $delete(target, key) { delete target[key]; },
    $nextTick(fn) { fn(); },
    $emit(name, data) { events.push({ name, data }); },
    $refs: {},
  };
  Object.keys(component.methods).forEach(key => { context[key] = component.methods[key].bind(context); });
  Object.keys(component.computed || {}).forEach(key => {
    if (!(key in context)) Object.defineProperty(context, key, { get: () => component.computed[key].call(context) });
  });
  return {
    context, component, helper, events, posterCalls, timers, videoCalls,
    advance(ms) {
      now += ms;
      const due = [...timers].filter(([, timer]) => timer.at <= now);
      due.forEach(([id, timer]) => { timers.delete(id); timer.fn(); });
    },
  };
}

test('装修视频按真实横竖比例调整高度，无元数据和非法尺寸均有稳定占位', () => {
  const { context: c } = loadComponent('subpages/user/components/ShopDecorateView.vue');
  const mod = { moduleType: 'video', videoUrl: '/a.mp4' };
  c.visibleModuleList = [mod];
  assert.match(c.getDecorationVideoStyle(mod, 0), /padding-top:56.25%/);
  c.onDecorationVideoLoaded(mod, 0, { detail: { width: 1920, height: 1080 } });
  assert.match(c.getDecorationVideoStyle(mod, 0), /padding-top:56.25%/);
  c.onDecorationVideoLoaded(mod, 0, { detail: { width: 1080, height: 1920 } });
  assert.match(c.getDecorationVideoStyle(mod, 0), /padding-top:177.777/);
  const previous = c.getDecorationVideoStyle(mod, 0);
  for (const width of [0, -1, 'invalid', Infinity]) c.onDecorationVideoLoaded(mod, 0, { detail: { width, height: 100 } });
  assert.strictEqual(c.getDecorationVideoStyle(mod, 0), previous);
  c.visibleModuleList = [{ moduleType: 'video', videoUrl: '/b.mp4' }];
  c.onDecorationVideoLoaded(mod, 0, { detail: { width: 100, height: 100 } });
  assert.strictEqual(c.getDecorationVideoStyle(mod, 0), previous, '旧资源迟到的事件不能改尺寸');
  assert.match(c.getDecorationVideoStyle(c.visibleModuleList[0], 0), /padding-top:56.25%/);
});

test('装修播放、暂停和全屏绑定实际组件上下文，状态以原生事件为准', () => {
  const { context: c, videoCalls } = loadComponent('subpages/user/components/ShopDecorateView.vue');
  const mod = { moduleType: 'video', videoUrl: '/a.mp4' };
  c.visibleModuleList = [mod, { ...mod }];
  c.toggleDecorationVideo(mod, 0);
  assert.deepStrictEqual(videoCalls.pop(), ['play', 'decoration-video-0']);
  assert.strictEqual(c.isDecorationVideoPlaying(mod, 0), false);
  c.setDecorationVideoPlaying(mod, 0, true);
  assert.strictEqual(c.isDecorationVideoPlaying(mod, 1), false, '同一地址的两个模块状态也独立');
  c.toggleDecorationVideo(mod, 0);
  assert.deepStrictEqual(videoCalls.pop(), ['pause', 'decoration-video-0']);
  c.fullscreenDecorationVideo(0);
  assert.deepStrictEqual(videoCalls.pop(), ['fullscreen', 'decoration-video-0']);
  c.onDecorationVideoFullscreen(mod, 0, { detail: { fullScreen: true } });
  assert.strictEqual(c.isDecorationVideoFullscreen(mod, 0), true);
  c.onDecorationVideoFullscreen(mod, 0, { detail: { fullScreen: false } });
  assert.strictEqual(c.isDecorationVideoFullscreen(mod, 0), false);
  c.toggleVideoMute(0);
  assert.strictEqual(c.isVideoMuted(0), true);
  assert.strictEqual(c.isVideoMuted(1), false);
  c.pauseDecorationVideos();
  assert.strictEqual(c.isDecorationVideoPlaying(mod, 0), false);
  assert.deepStrictEqual(videoCalls.slice(-2), [['pause', 'decoration-video-0'], ['pause', 'decoration-video-1']]);
  c.visibleModuleList[0] = { moduleType: 'video', videoUrl: '/b.mp4' };
  c.setDecorationVideoPlaying(mod, 0, true);
  assert.strictEqual(c.isDecorationVideoPlaying(mod, 0), false);
});

test('装修和详情共享局部按钮样式，三端模板可编译，微信覆盖层位于video内', () => {
  const file = path.join(root, 'subpages/user/components/ShopDecorateView.vue');
  const source = fs.readFileSync(file, 'utf8');
  const detailFile = path.join(root, 'subpages/shop/productDetail/productDetail.vue');
  const detail = compiler.parseComponent(fs.readFileSync(detailFile, 'utf8'));
  const shared = compiler.parseComponent(source).styles.find(style => style.src);
  const detailShared = detail.styles.find(style => style.src);
  assert.ok(shared.scoped && detailShared.scoped, '控件样式不影响其他页面');
  assert.equal(path.resolve(path.dirname(file), shared.src), path.resolve(path.dirname(detailFile), detailShared.src));
  const css = fs.readFileSync(path.resolve(path.dirname(file), shared.src), 'utf8');
  assert.match(css, /height:\s*88rpx/);
  assert.match(css, /gap:\s*0/);
  for (const platform of ['H5', 'MP_WEIXIN', 'APP_PLUS']) {
    const flags = { H5: platform === 'H5', MP_WEIXIN: platform === 'MP_WEIXIN', APP_PLUS: platform === 'APP_PLUS' };
    const text = preprocess.preprocess(source, flags, { type: 'html' });
    const compiled = compiler.compile(compiler.parseComponent(text).template.content);
    assert.equal(compiled.errors.length, 0, platform);
    const controls = [];
    function visit(node) {
      if (!node || node.type !== 1) return;
      if ((node.attrsMap.class || '').split(' ').includes('decoration-video-controls')) controls.push(node);
      (node.children || []).forEach(visit);
      (node.ifConditions || []).slice(1).forEach(branch => visit(branch.block));
    }
    visit(compiled.ast);
    assert.equal(controls.length, 1, platform);
    assert.equal(controls[0].parent.tag === 'video', platform === 'MP_WEIXIN');
  }
});

test('装修视频项点击传递明确封面，不对未知外链自行拼截帧参数', () => {
  const { context: c, events, posterCalls } = loadComponent('subpages/user/components/ShopDecorateView.vue');
  const item = { itemType: 'product', product: {
    mainImage: 'https://media.example.test/a.mp4', coverUrl: 'https://media.example.test/poster.jpg',
  } };
  assert.strictEqual(c.tryPlayVideo(item), true);
  assert.strictEqual(events[0].data.poster, item.product.coverUrl);
  assert.strictEqual(posterCalls.length, 1);
});

test('装修内容缩略图同样优先显式视频封面，不把截帧再当图片缩放', () => {
  const { context: c } = loadComponent('subpages/user/components/ShopDecorateView.vue');
  const cover = 'https://media.example.test/poster.jpg';
  const item = { itemType: 'product', product: { mainImage: 'https://media.example.test/a.mp4', coverUrl: cover } };
  assert.strictEqual(c.getItemImage(item), cover);
  assert.strictEqual(c.thumbify('https://media.example.test/a.mp4?ci-process=snapshot&time=1'),
    'https://media.example.test/a.mp4?ci-process=snapshot&time=1');
});

test('页级视频播放失败保留弹层并允许重试，首帧后缓冲保持已有画面', () => {
  const { context: c, helper, timers } = loadComponent('subpages/user/ShopPage.vue');
  c.onDecorateVideoPlay({ url: 'https://media.example.test/a.mp4' });
  c.onDecorateVideoEvent('metadata', { detail: { duration: 8 } });
  c.onDecorateVideoEvent('play');
  assert.strictEqual(helper.shouldCoverVideo(c.decorateVideoPlayer.loadingState), true);
  c.onDecorateVideoEvent('error');
  assert.strictEqual(c.decorateVideoPlayer.visible, true);
  assert.strictEqual(c.decorateVideoPlayer.loadingState.status, 'error');
  c.retryDecorateVideoPlayer();
  assert.strictEqual(c.decorateVideoPlayer.loadingState.attempt, 1);
  c.onDecorateVideoEvent('timeupdate', { detail: { currentTime: 0.3 } });
  c.onDecorateVideoEvent('waiting');
  assert.strictEqual(helper.shouldCoverVideo(c.decorateVideoPlayer.loadingState), false);
  c.closeDecorateVideoPlayer();
  assert.strictEqual(timers.size, 0);
});

test('页级视频超时及重开会话隔离，旧事件不能解除新视频遮罩', () => {
  const f = loadComponent('subpages/user/ShopPage.vue');
  const c = f.context;
  c.onDecorateVideoPlay({ url: 'https://media.example.test/a.mp4' });
  const oldSession = c.decorateVideoPlayer.session;
  f.advance(f.helper.VIDEO_LOADING_TIMEOUT_MS);
  assert.strictEqual(c.decorateVideoPlayer.loadingState.status, 'error');
  c.onDecorateVideoPlay({ url: 'https://media.example.test/b.mp4' });
  c.onDecorateVideoEvent('timeupdate', {
    currentTarget: { dataset: { session: oldSession, attempt: 0 } }, detail: { currentTime: 4 },
  });
  assert.strictEqual(c.decorateVideoPlayer.loadingState.hasFrame, false);
  c.closeDecorateVideoPlayer();
  assert.strictEqual(f.timers.size, 0);
});

test('页级视频首帧前暂停后可点击继续，避免自动播放受限时停留在遮罩', () => {
  const { context: c, timers } = loadComponent('subpages/user/ShopPage.vue');
  c.onDecorateVideoPlay({ url: 'https://media.example.test/a.mp4' });
  c.onDecorateVideoEvent('pause');
  assert.strictEqual(c.decorateVideoPlayer.loadingState.status, 'paused');
  assert.strictEqual(timers.size, 0);
  c.onDecorateVideoLoadingTap();
  assert.strictEqual(c.decorateVideoPlayer.loadingState.status, 'loading');
  assert.strictEqual(timers.size, 1);
  c.closeDecorateVideoPlayer();
});
