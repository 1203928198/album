const { test } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');
const babel = require('@babel/core');
const compiler = require('vue-template-compiler');
const Vue = require('vue');
const root = path.resolve(__dirname, '..');
const uploadUrl = 'https://shop.example.test/api/files/';

function fixture() {
  const values = {}, events = [], errors = [], sockets = [], timers = new Map(), cache = new Map();
  let timerId = 0;
  const uni = {
    getStorageSync: key => values[key],
    $emit: (...args) => events.push(args),
    connectSocket(options) {
      const task = { onOpen() {}, onMessage() {}, onClose() {}, onError() {}, close() {} };
      sockets.push({ options, task });
      return task;
    }
  };
  function load(file) {
    if (cache.has(file)) return cache.get(file);
    const source = fs.readFileSync(path.join(root, file), 'utf8');
    const script = file.endsWith('.vue') ? compiler.parseComponent(source).script.content : source;
    const code = babel.transformSync(script, { babelrc: false, configFile: false, plugins: [require.resolve('@babel/plugin-transform-modules-commonjs')] }).code;
    const module = { exports: {} };
    vm.runInNewContext(`(function(require,module,exports){${code}\n})`, {
      uni, console: { log() {}, debug() {}, warn() {}, error: (...args) => errors.push(args) },
      setTimeout: callback => { const id = ++timerId; timers.set(id, callback); return id; },
      clearTimeout: id => timers.delete(id), setInterval() {}, clearInterval() {}
    })(request => {
      if (/BaseUrl/.test(request)) return { __esModule: true, default: 'https://shop.example.test/api', uploadUrl };
      if (request === '@/utils/imageUrl.js') return load('utils/imageUrl.js');
      return {};
    }, module, module.exports);
    cache.set(file, module.exports);
    return module.exports;
  }
  function component(file, propsData = {}) {
    const source = fs.readFileSync(path.join(root, file), 'utf8');
    const compiled = compiler.compileToFunctions(compiler.parseComponent(source).template.content);
    return new Vue({ ...load(file).default, ...compiled, propsData });
  }
  return { values, events, errors, sockets, timers, load, component };
}

function nodes(node, name) {
  if (!node) return [];
  return (node.tag === name ? [node] : []).concat((node.children || []).flatMap(child => nodes(child, name)));
}

test('shop image cards render real image and video URLs without undefined helper errors', () => {
  const f = fixture(), errors = [], previous = Vue.config.errorHandler;
  Vue.config.errorHandler = error => errors.push(error);
  try {
    for (const count of [1, 3, 4]) {
      const dataList = Array.from({ length: count }, (_, index) => index === 1
        ? { fileType: 'video', fileUrl: 'https://media.example.test/video.mp4', coverUrl: '/api/files/covers/video.jpg' }
        : { fileType: 'image', fileUrl: `/api/files/images/${index}.jpg` });
      const component = f.component('subpages/user/components/ProductList/ImageCardComponent.vue', { dataList });
      const descendants = node => [node].concat((node.children || []).flatMap(descendants));
      const rendered = descendants(component._render()).filter(node => node.componentOptions && node.componentOptions.tag === 'LoadingMediaImage');
      assert.equal(rendered.length, count);
      assert.ok(rendered.every(node => node.data.attrs.src.startsWith('https://shop.example.test/api/files/')));
    }
    assert.deepEqual(errors, []);
  } finally { Vue.config.errorHandler = previous; }
});

test('shop cards preserve local assets, temporary images and signed remote URLs', () => {
  const methods = fixture().load('subpages/user/components/ProductList/ImageCardComponent.vue').default.methods;
  for (const url of ['/static/default-product.jpg', 'wxfile://tmp/image.jpg', 'https://media.example.test/photo.jpg?token=signed']) {
    assert.equal(methods.resolveLocalSrc(url), url);
  }
});

test('video cover fallback stops after both cover images fail', () => {
  const methods = fixture().load('subpages/user/components/ProductList/ImageCardComponent.vue').default.methods;
  const component = { $set: (target, key, value) => { target[key] = value; } };
  for (const [name, method] of Object.entries(methods)) component[name] = method.bind(component);
  const item = { fileType: 'video', fileUrl: 'https://media.example.test/video.mp4', coverUrl: 'https://media.example.test/cover.jpg', coverFallbackUrl: 'https://media.example.test/fallback.jpg' };
  component.handleVideoCoverError(item);
  assert.equal(component.getVideoCoverUrl(item), 'https://media.example.test/fallback.jpg');
  component.handleVideoCoverError(item);
  assert.equal(component.getVideoCoverUrl(item), '');
});

test('closed share popup loads no preview images but keeps its offscreen share canvases', () => {
  const component = fixture().component('components/ShareModal/ShareModal.vue');
  const tree = component._render();
  assert.equal(nodes(tree, 'image').length, 0);
  assert.equal(nodes(tree, 'canvas').length, 2);
});

test('open share popup uses an existing absolute package path for the default avatar', () => {
  const component = fixture().component('components/ShareModal/ShareModal.vue');
  component.show = true;
  const avatars = nodes(component._render(), 'image').filter(node => node.data.staticClass === 'user-avatar');
  assert.equal(avatars.length, 1);
  assert.equal(avatars[0].data.attrs.src, '/static/default-avatar.png');
  assert.ok(fs.existsSync(path.join(root, avatars[0].data.attrs.src)));
  component.$destroy();
});

test('missing token waits once without connecting or logging an error; login retries with authorization', () => {
  const f = fixture(), service = f.load('utils/websocket.js').getWebSocketService();
  const url = 'wss://shop.example.test/api/ws/chat-miniapp';
  service.connect(url); service.connect(url);
  assert.equal(f.sockets.length, 0);
  assert.equal(f.errors.length, 0);
  assert.equal(f.timers.size, 1);
  f.values.token = 'account-token';
  const [id, retry] = [...f.timers][0]; f.timers.delete(id); retry();
  assert.equal(f.sockets.length, 1);
  assert.equal(f.sockets[0].options.header.Authorization, 'Bearer account-token');
  assert.equal(service.authRetryTimer, null);
});

test('logout cancels a pending authentication retry; move sockets still allow session-based connections', () => {
  const f = fixture(), service = f.load('utils/websocket.js').getWebSocketService();
  service.connect('wss://shop.example.test/api/ws/chat-miniapp');
  service.disconnect(); f.values.token = 'another-account';
  assert.equal(f.timers.size, 0);
  assert.equal(f.sockets.length, 0);
  delete f.values.token;
  service.connect('wss://shop.example.test/api/ws/move?sessionId=session');
  assert.equal(f.sockets.length, 1);
  assert.equal(f.sockets[0].options.header, undefined);
});

const loadingImagePath = 'subpages/user/components/ProductList/LoadingMediaImage.vue';
const imageEvent = requestId => ({ currentTarget: { dataset: { requestId } } });

test('CSS placeholder occupies a real image slot until load; repeated renders preserve the loaded state', () => {
  const component = fixture().component(loadingImagePath, { src: 'https://media.example.test/a.jpg' });
  assert.equal(component.loaded, false);
  assert.equal(nodes(component._render(), 'image').length, 1);
  const requestId = component.requestId;
  component.handleLoad(imageEvent(requestId));
  assert.equal(component.loaded, true);
  const image = nodes(component._render(), 'image')[0];
  assert.equal(image.data.class['media-image-content--loaded'], true);
  component._render();
  assert.equal(component.requestId, requestId);
  assert.equal(component.loaded, true);
  component.$destroy();
});

test('an empty source renders CSS only and starts no placeholder image request', () => {
  const component = fixture().component(loadingImagePath);
  assert.equal(nodes(component._render(), 'image').length, 0);
  assert.equal(component.hasError, false);
  component.$destroy();
});

test('late image events cannot reveal or fail a replacement source and separate slots load independently', async () => {
  const f = fixture();
  const first = f.component(loadingImagePath, { src: 'https://media.example.test/a.jpg' });
  const second = f.component(loadingImagePath, { src: 'https://media.example.test/b.jpg' });
  const previous = first.requestId;
  first.src = 'https://media.example.test/replacement.jpg';
  await Vue.nextTick();
  assert.notEqual(first.requestId, previous);
  first.handleLoad(imageEvent(previous)); first.handleError(imageEvent(previous));
  assert.equal(first.loaded, false); assert.equal(first.loadFailed, false);
  second.handleLoad(imageEvent(second.requestId));
  assert.equal(second.loaded, true); assert.equal(first.loaded, false);
  first.handleLoad(imageEvent(first.requestId));
  assert.equal(first.loaded, true);
  first.$destroy(); second.$destroy();
});

test('thumbnail failure still falls back to the original, final failure shows retry, and retry starts a fresh request', async () => {
  const f = fixture(), methods = f.load('subpages/user/components/ProductList/ProductList.vue').default.methods;
  const parent = { $set: (target, key, value) => { target[key] = value; } };
  for (const name of ['getMediaImageUrl','handleMediaImageError','retryMediaImage']) parent[name] = methods[name].bind(parent);
  const media = {fileUrl:'https://media.example.test/thumb.jpg',originalFileUrl:'https://media.example.test/original.jpg'};
  const component = f.component(loadingImagePath, {src:parent.getMediaImageUrl(media)});
  const sync = () => {component.src=parent.getMediaImageUrl(media);component.failed=!!media.imageLoadFailed;};
  component.$on('error', () => {parent.handleMediaImageError(media);sync();});
  component.$on('retry', () => {parent.retryMediaImage(media);sync();});
  component.handleError(imageEvent(component.requestId));await Vue.nextTick();
  assert.equal(component.src,media.originalFileUrl);assert.equal(component.hasError,false);
  component.handleError(imageEvent(component.requestId));await Vue.nextTick();
  assert.equal(component.hasError,true);assert.equal(nodes(component._render(),'image').length,0);
  const requestId=component.requestId;component.retry();await Vue.nextTick();
  assert.equal(component.hasError,false);assert.ok(component.requestId>requestId);assert.equal(nodes(component._render(),'image').length,1);
  component.handleLoad(imageEvent(component.requestId));assert.equal(component.loaded,true);
  component.$destroy();
});
