const assert = require('node:assert/strict');
const { test } = require('node:test');
const fs = require('fs');
const path = require('path');
const vm = require('vm');
const babel = require('@babel/core');
const compiler = require('vue-template-compiler');
const preprocess = require('@dcloudio/vue-cli-plugin-uni/packages/webpack-preprocess-loader/preprocess/lib/preprocess');
const initContext = require('@dcloudio/uni-cli-shared/lib/preprocess');

const root = path.resolve(__dirname, '..');
const source = fs.readFileSync(path.join(root, 'subpages/shop/productDetail/productDetail.vue'), 'utf8');
const packages = require('../package.json');
const platforms = Object.keys({ ...packages.dependencies, ...packages.devDependencies }).map(id => {
  try { return require(`${id}/package.json`)['uni-app']; } catch (_) { return null; }
}).filter(config => config && config.name).map(config => config.name);
const components = new Map();

function load(platform) {
  if (components.has(platform)) return components.get(platform);
  const flags = initContext(platform, platforms).vueContext;
  const text = preprocess.preprocess(preprocess.preprocess(source, flags, { type: 'html' }), flags, { type: 'js' });
  const sfc = compiler.parseComponent(text);
  const calls = [];
  const generic = new Proxy({ __esModule: true, default: {} }, { get: (object, key) => key in object ? object[key] : () => ({}) });
  const code = babel.transformSync(sfc.script.content, { babelrc: false, configFile: false,
    plugins: [require.resolve('@babel/plugin-transform-modules-commonjs')] }).code;
  const module = { exports: {} };
  vm.runInNewContext(`(function(require,module,exports){${code}\n})`, {
    console, setTimeout, clearTimeout, URL,
    uni: { navigateBack: () => calls.push('back'), createVideoContext: () => ({ pause() {} }) },
  })(request => request.includes('navbar')
    ? { statusBarHeight: 24, capsuleHeight: 32, capsuleWidth: 87, navbarPaddingY: 4, navbarPaddingX: 7 }
    : generic, module, module.exports);
  const ast = compiler.compile(sfc.template.content).ast;
  const nodes = [];
  function visit(node) {
    if (!node || node.type !== 1) return;
    nodes.push(node);
    (node.children || []).forEach(visit);
    (node.ifConditions || []).slice(1).forEach(item => visit(item.block));
  }
  visit(ast);
  const result = { component: module.exports.default, nodes, calls };
  components.set(platform, result);
  return result;
}

function fixture(platform) {
  const loaded = load(platform);
  const page = { productDetailStyle: 'style1', productDetailScrollTop: 0, currentIndex: 0,
    productMediaList: [{ fileType: 'video', fileUrl: '/clip.mp4' }], swiperVideoStates: {},
    activeSwiperVideoIndex: -1, statusBarHeight: 24, capsuleHeight: 32, navbarPaddingY: 4,
    $set(object, key, value) { object[key] = value; }, fromShare: false };
  Object.entries(loaded.component.methods).forEach(([name, fn]) => { page[name] = fn.bind(page); });
  Object.entries(loaded.component.computed).forEach(([name, fn]) => {
    if (typeof fn === 'function') Object.defineProperty(page, name, { configurable: true, get: () => fn.call(page) });
  });
  return { ...loaded, page };
}

const hasClass = (node, name) => (` ${node.attrsMap.class || ''} `).includes(` ${name} `);
const evaluate = (expression, page) => Function('page', `with(page){return (${expression});}`)(page);
function visibleBacks(nodes, page) {
  const inline = nodes.filter(node => hasClass(node, 'swiper-video-close')).filter(node => !node.if || evaluate(node.if, page));
  const navigation = nodes.filter(node => hasClass(node, 'icon') && node.attrsMap['@click'] === 'onBackClick')
    .filter(node => { let ancestor = node.parent; while (ancestor) { if (hasClass(ancestor, 'product-detail-boot')) return false; ancestor = ancestor.parent; } return true; })
    .filter(node => !node.classBinding || !evaluate(node.classBinding, page)['icon--video-placeholder']);
  return [...inline, ...navigation];
}

test('微信视频首屏只显示一个返回，且与旁边导航同一行', () => {
  const { nodes, page } = fixture('mp-weixin');
  const backs = visibleBacks(nodes, page);
  assert.equal(backs.length, 1);
  const back = backs[0];
  assert.equal(back.tag, 'cover-view');
  const style = evaluate(back.attrsMap[':style'], page);
  assert.match(style, /top:28px;/);
  assert.match(style, /height:32px;/);
  assert.match(style, /left:30rpx;/);
});

test('微信下滑或切到图片时恢复页面返回，不丢失导航', () => {
  const { nodes, page } = fixture('mp-weixin');
  page.onProductDetailScroll({ detail: { scrollTop: 120 } });
  assert.equal(page.productDetailScrollTop, 120);
  assert.equal(visibleBacks(nodes, page).length, 1);
  assert.equal(visibleBacks(nodes, page)[0].tag, 'view');
  page.onProductDetailScroll({ detail: { scrollTop: 0 } });
  page.productMediaList = [{ fileType: 'image', fileUrl: '/photo.png' }];
  assert.equal(visibleBacks(nodes, page).length, 1);
  assert.equal(visibleBacks(nodes, page)[0].tag, 'view');
});

test('H5使用同一个页面返回，App滚动区域只放封面、不嵌入原生视频', () => {
  const h5 = fixture('h5');
  assert.equal(visibleBacks(h5.nodes, h5.page).length, 1);
  const app = fixture('app-plus');
  app.page.onProductDetailScroll({ detail: { scrollTop: 30 } });
  assert.equal(app.page.productDetailScrollTop, 30);
  assert.equal(app.nodes.filter(node => node.tag === 'video' && hasClass(node, 'swiper-native-video')).length, 0);
  const poster = app.nodes.find(node => hasClass(node, 'app-swiper-video-cover'));
  assert.equal(poster.attrsMap['@click.stop'], 'activateAppSwiperVideo');
});

test('统一返回仍调用原页面返回，顶部视频继续按现有cover铺满', () => {
  const { nodes, page, calls } = fixture('mp-weixin');
  const backs = visibleBacks(nodes, page);
  assert.equal(backs.length, 1);
  const handler = backs[0].attrsMap['@tap.stop'] || backs[0].attrsMap['@click'];
  page[handler]();
  assert.equal(calls.at(-1), 'back');
  const video = nodes.find(node => node.tag === 'video' && hasClass(node, 'swiper-native-video'));
  assert.equal(video.attrsMap['object-fit'], 'cover');
});

test('已加载页面导航独立于商品滚动容器，滚动不会将返回推入时间栏', () => {
  const { nodes } = fixture('mp-weixin');
  const navigation = nodes.filter(node => hasClass(node, 'top-icons'))
    .find(node => !node.parent || !hasClass(node.parent, 'product-detail-boot'));
  assert.ok(navigation);
  let ancestor = navigation.parent;
  while (ancestor) {
    assert.notEqual(ancestor.tag, 'scroll-view');
    ancestor = ancestor.parent;
  }
});
