const { test } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');
const babel = require('@babel/core');
const compiler = require('vue-template-compiler');
const Vue = require('vue');
const Vuex = require('vuex');
Vue.use(Vuex);
Vue.config.silent = true;
const root = path.resolve(__dirname, '..');

function fixture(isSeller = false) {
  const calls = [];
  const uni = { getStorageSync: () => '', navigateTo: options => calls.push(options.url) };
  const fallback = new Proxy({ __esModule: true, default: {} }, { get: (object, key) => key in object ? object[key] : value => value });
  function load(file, imports = {}) {
    const source = fs.readFileSync(path.join(root, file), 'utf8');
    const script = file.endsWith('.vue') ? compiler.parseComponent(source).script.content : source;
    const code = babel.transformSync(script, { babelrc: false, configFile: false, plugins: [require.resolve('@babel/plugin-transform-modules-commonjs')] }).code;
    const module = { exports: {} };
    vm.runInNewContext(`(function(require,module,exports){${code}\n})`, { uni, console, Date, setTimeout, clearTimeout })(id => {
      if (id === 'vuex') return Vuex;
      return imports[id] || fallback;
    }, module, module.exports);
    return module.exports.default;
  }
  const mine = load('utils/minePageOptions.js');
  const component = load('subpages/account/workbench.vue', { '@/utils/minePageOptions.js': { __esModule: true, default: mine } });
  const parsed = compiler.parseComponent(fs.readFileSync(path.join(root, 'subpages/account/workbench.vue'), 'utf8'));
  const render = compiler.compileToFunctions(parsed.template.content);
  const state = Vue.observable({ isSeller });
  const store = { state, getters: {}, dispatch(name, value) { assert.equal(name, 'toggleSellerStatus'); state.isSeller = value; } };
  const page = new Vue({
    store,
    data() { return { ...mine.data(), downloadConfig: { isEnabled: 1 }, followConfig: { isEnabled: 1 } }; },
    computed: component.computed,
    methods: { ...component.methods, featureEntryEnabled: () => true, checkLoginWithDesc: () => true },
    render: render.render,
    staticRenderFns: render.staticRenderFns
  });
  function text() {
    const read = node => !node ? '' : (node.text || '') + (node.children || node.componentOptions && node.componentOptions.children || []).map(read).join('');
    return read(page._render());
  }
  return { page, mine, component, state, calls, text };
}

test('buyer sees shared tools, orders and one receipt address, with no seller modules', () => {
  const f = fixture(false);
  const text = f.text();
  for (const name of ['我的钱包', '推荐返佣', '我的订单', '收货地址', '联系客服']) assert.ok(text.includes(name), name);
  for (const name of ['发布商品', '我的相册', '更多应用', '同步加速套餐', '回收站', '素材同步', '开通VIP尊享40+会员权益', '销售额']) assert.ok(!text.includes(name), name);
  assert.equal((text.match(/收货地址/g) || []).length, 1);
  f.page.userInfo = { isVip: 1, vipExpireTime: '2028-06-24', nickname: '会员买家' };
  assert.ok(!f.text().includes('会员权益'));
});

test('seller uses inherited Mine tools and configured entry switches', () => {
  const f = fixture(true);
  for (const name of ['发布商品', '我的相册', '我的钱包', '推荐返佣', '更多应用', '同步加速套餐', '回收站', '素材同步', '开通VIP尊享40+会员权益', '销售额']) assert.ok(f.text().includes(name), name);
  assert.equal((f.text().match(/同步加速套餐/g) || []).length, 1);
  assert.equal(f.page.workbenchApps, f.page.visibleOtherItems);
  const names = () => f.page.workbenchApps.map(item => item.text);
  assert.ok(names().includes('网页版'));
  assert.ok(names().includes('关注公众号'));
  f.page.downloadConfig.isEnabled = 0;
  f.page.followConfig.isEnabled = 0;
  assert.ok(!names().includes('网页版'));
  assert.ok(!names().includes('关注公众号'));
});

test('switching the shared role immediately updates shortcuts and rendered modules in both directions', () => {
  const f = fixture(false);
  assert.ok(!f.text().includes('发布商品'));
  f.page.toggleSellerStatus(true);
  assert.ok(f.text().includes('发布商品'));
  assert.ok(f.text().includes('同步加速套餐'));
  f.page.toggleSellerStatus(false);
  assert.ok(!f.text().includes('发布商品'));
  assert.ok(!f.text().includes('同步加速套餐'));
  assert.ok(f.text().includes('收货地址'));
});

test('buyer address, wallet, referrals and order handlers retain Mine navigation contracts', () => {
  const f = fixture(false);
  f.page.openWorkbenchApp(f.page.workbenchApps[0]);
  assert.equal(f.calls.pop(), '/subpages/mine/address/address-list?addressType=0');
  for (const title of ['我的钱包', '推荐返佣']) {
    const shortcut = f.page.shortcuts.find(item => item.title === title);
    f.page.openShortcut(shortcut);
    assert.equal(f.calls.pop(), shortcut.url);
  }
  assert.equal(f.component.methods.goorder, f.mine.methods.goorder);
  f.page.goorder(2);
  assert.equal(f.calls.pop(), '/subpages/order/order?index=2');
});
