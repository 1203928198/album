const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');
const { test } = require('node:test');
const Vue = require('vue');
const babel = require('@babel/core');
const compiler = require('vue-template-compiler');

const root = path.resolve(__dirname, '..');
const filename = path.join(root, 'components/SelectSpecDialog/SelectSpecDialog.vue');
const descriptor = compiler.parseComponent(fs.readFileSync(filename, 'utf8'));
const plain = value => JSON.parse(JSON.stringify(value));

function createDialog(product = {}) {
  const previews = [];
  const updates = [];
  const uni = { previewImage(options) { previews.push(plain(options)); }, showToast() {} };
  function loadScript(source, file) {
    const module = { exports: {} };
    const code = babel.transformSync(source, { filename: file, configFile: false, babelrc: false,
      plugins: [require.resolve('@babel/plugin-transform-modules-commonjs')] }).code;
    vm.runInNewContext(`(function(require,module,exports){${code}\n})`, {
      uni, URL, console: { log() {}, warn() {}, error() {} }, setTimeout, clearTimeout
    })(request => {
      if (request === 'vuex') return require('vuex');
      if (request.includes('BaseUrl')) return { uploadUrl: 'http://127.0.0.1:9999/api/files/' };
      if (request.includes('contact')) return { getCurrentUserId: () => 'tester' };
      if (request.includes('inventoryDisplayMixin')) return { default: {}, __esModule: true };
      if (request.includes('productInventoryDisplay')) return { getProductInventoryDisplayText: () => '充足' };
      if (request.endsWith('.vue')) return { default: { render(h) { return h('view'); } }, __esModule: true };
      if (request.includes('marketingShopPrices')) return { loadProductMarketing: async () => ({ offers: [], prices: {} }) };
      if (request.includes('errorMessages')) return { toUserMessage: () => '' };
      const target = request.startsWith('@/') ? path.join(root, request.slice(2)) : path.resolve(path.dirname(file), request);
      return loadScript(fs.readFileSync(target, 'utf8'), target);
    }, module, module.exports);
    return module.exports;
  }
  const component = loadScript(descriptor.script.content, filename).default;
  const dialog = new Vue({ ...component, propsData: { currentProduct: {
    id: 'test-product', price: 10, purchaseActionsVisible: true, imageList: ['https://example.test/main.jpg'],
    selectedColor: null, selectedSize: null, specDetailList: [], ...product
  } } });
  dialog.$on('update:current-product', value => updates.push(plain(value)));
  dialog.show = true;
  const compiled = compiler.compileToFunctions(descriptor.template.content);
  dialog.$options.render = compiled.render;
  dialog.$options.staticRenderFns = compiled.staticRenderFns;
  function nodes(node = dialog._render()) {
    return [node, ...(node.children || []).flatMap(child => nodes(child))];
  }
  return { dialog, previews, updates, nodes };
}
const sku = (color, size, image, extra = {}) => ({
  specName: '规格', specValue: size, subSpecName: '颜色', subSpecValue: color,
  image, price: 10, stock: 5, ...extra
});
const hasClass = (node, value) => Boolean(node.data && (
  String(node.data.staticClass || '').split(' ').includes(value) || (node.data.class || {})[value]
));
const colorTags = state => {
  const section = state.nodes().find(node => hasClass(node, 'spec-item') &&
    state.nodes(node).some(child => child.text && child.text.trim() === '颜色'));
  return section ? state.nodes(section).filter(node => hasClass(node, 'tag-item')) : [];
};
const imageNodes = node => (node.children || []).filter(child => child.tag === 'image');

test('50: image-free specifications remain selectable even when purchase price is hidden, and out-of-stock options remain disabled', () => {
  const state=createDialog({specDetailList:[sku('无图颜色','M',[]),sku('缺货颜色','M',[],{stock:0})]});
  state.dialog.isPurchasePriceVisible=()=>false;
  assert.equal(state.dialog.isColorAvailable('无图颜色'),true);
  assert.equal(state.dialog.isColorAvailable('缺货颜色'),false);
  state.dialog.selectColor('无图颜色');
  assert.equal(state.updates[0].selectedColor,'无图颜色');
  assert.equal(state.dialog.getSelectedPrice(),null);
  assert.equal(imageNodes(colorTags(state)[0]).length,0);
});

test('颜色项按左图右字渲染，无图颜色保留文字且不借用商品主图', () => {
  const state = createDialog({ specDetailList: [sku('白色', 'M', ['/images/white.png']), sku('黑色', 'M', [])] });
  const tags = colorTags(state);
  assert.equal(tags.length, 2);
  assert.equal(imageNodes(tags[0])[0].data.attrs.src, 'http://127.0.0.1:9999/api/files/images/white.png');
  assert.equal(imageNodes(tags[1]).length, 0);
  const label = tags[0].children.findIndex(node => node.tag === 'text');
  assert.ok(tags[0].children.indexOf(imageNodes(tags[0])[0]) < label);
  assert.equal(tags[0].children[label].children[0].text.trim(), '白色');
});

test('颜色图按组合名称匹配，优先当前规格并随规格变化，不按原始数组位置配图', async () => {
  const { dialog } = createDialog({ selectedSize: 'L', specDetailList: [
    sku('黑色', 'L', ['/black-l.jpg']), sku('白色', 'M', ['/white-m.jpg']), sku('白色', 'L', ['/white-l.jpg'])
  ] });
  assert.equal(dialog.colorImageOptions.find(color => color.name === '白色').imageUrl.endsWith('/white-l.jpg'), true);
  dialog.currentProduct = { ...dialog.currentProduct, selectedSize: 'M' };
  await Vue.nextTick();
  assert.equal(dialog.colorImageOptions.find(color => color.name === '白色').imageUrl.endsWith('/white-m.jpg'), true);
});

test('同色第一条为空时回退同色有图组合，兼容主规格是颜色及只有颜色', () => {
  const { dialog } = createDialog({ specDetailList: JSON.stringify([
    sku('白色', 'M', []), sku('白色', 'L', JSON.stringify(['/white-l.jpg'])),
    { specName: '颜色', specValue: '红色', subSpecName: '规格', subSpecValue: 'M', image: ['/red.jpg'], price: 10 },
    { specName: '颜色', specValue: '蓝色', image: '/blue.jpg', price: 10 }
  ]) });
  assert.deepEqual(plain(dialog.colorImageOptions.map(color => [color.name, color.imageUrl.split('/').pop()])),
    [['白色', 'white-l.jpg'], ['红色', 'red.jpg'], ['蓝色', 'blue.jpg']]);
});

test('规格多图保留外链逗号和签名，兼容数组、JSON、单地址及历史逗号串', () => {
  const signed = 'https://cdn.example.test/white.png?imageMogr2/thumbnail/100,200&token=example';
  const { dialog } = createDialog({ specDetailList: [sku('白色', 'M', signed)] });
  assert.deepEqual(plain(dialog.colorImageOptions[0].imageUrls), [signed]);
  const formats = [['images/a.jpg', 'images/b.jpg'], '["images/a.jpg","images/b.jpg"]', 'images/a.jpg,images/b.jpg'];
  formats.forEach(image => {
    const state = createDialog({ specDetailList: [sku('白色', 'M', image)] });
    assert.equal(state.dialog.colorImageOptions[0].imageUrls.length, 2);
  });
});

test('反馈49：点击缩略图选择或取消颜色并阻止冒泡，不再打开系统预览', () => {
  const state = createDialog({ selectedColor: '白色', selectedSize: 'M',
    specDetailList: [sku('白色', 'M', ['/images/white-1.jpg', '/images/white-2.jpg'])] });
  state.dialog.quantity = 3;
  const before = plain(state.dialog.currentProduct);
  let stopped = false;
  imageNodes(colorTags(state)[0])[0].data.on.tap({ stopPropagation() { stopped = true; } });
  assert.equal(stopped, true);
  assert.deepEqual(state.previews, []);
  assert.equal(state.updates[0].selectedColor, null);
  assert.equal(state.updates[0].selectedSize, null);
  assert.equal(state.dialog.quantity, 3);
  assert.equal(state.dialog.show, true);
  assert.equal(state.updates.length, 1);
});

test('反馈49：缺货颜色点图与点击颜色沿用相同库存限制，不打开预览', () => {
  const state = createDialog({ specDetailList: [sku('白色', 'M', ['/white.jpg'], { stock: 0 })] });
  const tag = colorTags(state)[0];
  assert.equal(tag.data.class.disabled, true);
  imageNodes(tag)[0].data.on.tap({ stopPropagation() {} });
  tag.data.on.tap({ stopPropagation() {} });
  assert.equal(state.previews.length, 0);
  assert.equal(state.updates.length, 0);
});

test('点击颜色继续选择或取消，价格及库存仍匹配原组合', () => {
  const state = createDialog({ specDetailList: [sku('白色', 'M', ['/white.jpg'], { price: 25, stock: 2 })] });
  const tag = colorTags(state)[0];
  tag.data.on.tap({ stopPropagation() {} });
  assert.equal(state.updates[0].selectedColor, '白色');
  assert.equal(state.updates[0].selectedSize, null);
  state.dialog.currentProduct = { ...state.updates[0], selectedSize: 'M' };
  assert.equal(state.dialog.getSelectedPrice(), 25);
  assert.equal(state.dialog.getMaxQuantity(), 2);
  state.dialog.selectColor('白色');
  assert.equal(state.updates[1].selectedColor, null);
});

test('空值、非法图片数组和视频不会变成颜色缩略图或打开空预览', () => {
  const state = createDialog({ specDetailList: [sku('白色', 'M', '[invalid'),
    sku('黑色', 'M', [null, '', '/video/a.mp4'])] });
  colorTags(state).forEach(tag => assert.equal(imageNodes(tag).length, 0));
  state.dialog.previewColorImages(state.dialog.colorImageOptions[0]);
  assert.equal(state.previews.length, 0);
});

test('价格兜底仅补同组合价格，保留详情新图片、库存和顺序', () => {
  const state = createDialog();
  const snapshot = { price: 10, specDetailList: [sku('q', '1', [], { price: 11, stock: 10 }),
    sku('w', '2', ['images/old.jpg'], { price: 22 })] };
  const detail = { price: null, displayPrice: '价格私密', specDetailList: JSON.stringify([
    sku('w', '2', [], { price: undefined, stock: 0 }),
    sku('q', '1', ['images/new.jpg'], { price: undefined, stock: 3 })
  ]) };
  const before = plain({ snapshot, detail });
  const merged = state.dialog.mergeProductDetail(snapshot, detail);
  const rows = JSON.parse(merged.specDetailList);
  assert.deepEqual(rows.map(row => row.subSpecValue), ['w', 'q']);
  assert.deepEqual(rows.map(row => row.image), [[], ['images/new.jpg']]);
  assert.deepEqual(rows.map(row => row.stock), [0, 3]);
  assert.deepEqual(rows.map(row => row.price), [22, 11]);
  assert.deepEqual(plain({ snapshot, detail }), before);
});

test('详情新增或删除规格时，价格兜底不会恢复旧组合或挪用其他组合图片', () => {
  const { dialog } = createDialog();
  const merged = dialog.mergeProductDetail({ price: 10, specDetailList: [
    sku('q', '1', ['images/deleted.jpg']), sku('w', '1', ['images/old.jpg'])
  ] }, { price: null, specDetailList: [sku('w', '1', [], { price: undefined }),
    sku('e', '2', ['images/new.jpg'], { price: undefined })] });
  assert.deepEqual(plain(merged.specDetailList.map(row => [row.subSpecValue, row.image])),
    [['w', []], ['e', ['images/new.jpg']]]);
});

test('打开购买弹窗经历实际详情合并后，颜色项仍渲染已保存的规格图片', async () => {
  const state = createDialog({ specDetailList: [sku('q', '1', [])] });
  state.dialog.show = false;
  state.dialog.$on('update:current-product', product => { state.dialog.currentProduct = product; });
  state.dialog.$get = async () => ({ code: 200, data: { id: 'test-product', price: null,
    specDetailList: JSON.stringify([sku('q', '1', ['images/saved.png'], { price: undefined })]) } });
  await state.dialog.open('buy');
  assert.equal(imageNodes(colorTags(state)[0])[0].data.attrs.src,
    'http://127.0.0.1:9999/api/files/images/saved.png');
});

test('真实商品的根相对 uploads 图片及数字字符串规格能正确用于颜色缩略图', () => {
  const image = '/uploads/images/avatar/2026/10/27/391545fa34e74110899dc9780b0c5501.jpg';
  const state = createDialog({ price: '1', specDetailList: JSON.stringify([
    sku('q', '1', [image], { price: 1, price1: 0, price2: 2, price3: 3, price4: 0, stock: 10 }),
    sku('q', '2', [], { price: 0, stock: 0 })
  ]) });
  assert.equal(imageNodes(colorTags(state)[0])[0].data.attrs.src,
    'http://127.0.0.1:9999/api/uploads/images/avatar/2026/10/27/391545fa34e74110899dc9780b0c5501.jpg');
});
