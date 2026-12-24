const { test } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('fs');
const cp = require('child_process');
const vm = require('vm');
const compiler = require('vue-template-compiler');
const parser = require('@babel/parser');
const generate = require('@babel/generator').default;
const preprocess = require('@dcloudio/vue-cli-plugin-uni/packages/webpack-preprocess-loader/preprocess/lib/preprocess');
const contexts = require('@dcloudio/uni-cli-shared/lib/preprocess');
const file = 'subpages/user/ShopPage.vue';
const raw = fs.readFileSync(file, 'utf8');
function script(source, platform = 'app-plus') {
  const flags = contexts(platform, ['app-plus', 'h5', 'mp-weixin']).vueContext;
  source = preprocess.preprocess(source, flags, { type: 'html' });
  return preprocess.preprocess(compiler.parseComponent(source).script.content, flags, { type: 'js' });
}
function options(source) {
  return parser.parse(source, { sourceType: 'module' }).program.body.find(n => n.type === 'ExportDefaultDeclaration').declaration;
}
const opts = options(script(raw));
const methods = opts.properties.find(n => n.key.name === 'methods').value.properties;
function environment({ visibility = 0x2500, flags = 0x100, contrast = false, oldAndroid = false, failOn, delayedPlus = false } = {}) {
  const original = { visibility, flags, color: 0x123456, contrast };
  const state = { ...original }, calls = [], timers = new Map(), listeners = new Map();
  let next = 0, fail = failOn;
  const activity = {}, win = {}, decor = {};
  const bridge = { android: {
    runtimeMainActivity: () => activity,
    getAttribute: () => state.flags,
    invoke(target, method, ...args) {
      calls.push([method, ...args]);
      if (method === fail) { fail = null; throw Error('native failure'); }
      if (method === 'getWindow') return win;
      if (method === 'getDecorView') return decor;
      if (method === 'getAttributes') return {};
      if (method === 'getSystemUiVisibility') return state.visibility;
      if (method === 'getNavigationBarColor') return state.color;
      if (method === 'isNavigationBarContrastEnforced') {
        if (oldAndroid) throw Error('no API');
        return state.contrast;
      }
      if (method === 'setSystemUiVisibility') state.visibility = args[0];
      if (method === 'setNavigationBarColor') state.color = args[0];
      if (method === 'addFlags') state.flags |= args[0];
      if (method === 'clearFlags') state.flags &= ~args[0];
      if (method === 'setNavigationBarContrastEnforced') state.contrast = args[0];
    }
  } };
  const context = { plus: delayedPlus ? undefined : bridge, console: { warn() {} },
    document: { addEventListener: (name, fn) => listeners.set(name, fn), removeEventListener: name => listeners.delete(name) },
    setTimeout(fn, delay) { timers.set(++next, { fn, delay }); return next; }, clearTimeout: id => timers.delete(id),
    uni: { getSystemInfoSync: () => ({ windowHeight: 800 }) }
  };
  const page = { _shopPageVisible: true, scrollHeight: 600, measureCount: 0, measureFullscreenHeaderHeight() { this.measureCount++; } };
  for (const name of ['enterAndroidTransparentNavigationBar', 'exitAndroidTransparentNavigationBar', 'onViewportChange']) {
    const method = methods.find(n => n.key.name === name);
    page[name] = vm.runInNewContext('(' + generate({ ...method, type: 'FunctionExpression', id: null }).code + ')', context).bind(page);
  }
  return { page, state, original, calls, timers, listeners, context, bridge };
}

test('进入只追加底部布局标志，离开恢复原值，包括原先关闭的对比度', () => {
  for (const contrast of [false, true]) for (const flags of [0x100, -2147483392]) {
    const e = environment({ contrast, flags });
    e.page.enterAndroidTransparentNavigationBar();
    assert.equal(e.state.visibility, e.original.visibility | 0x200);
    assert.equal(e.state.color, 0);
    e.page.exitAndroidTransparentNavigationBar();
    assert.deepEqual(e.state, e.original);
    assert.equal(e.timers.size, 0);
  }
});

test('重复进入不覆盖快照，连续离开不覆盖下一个页面的系统栏设置', () => {
  const e = environment();
  e.page.enterAndroidTransparentNavigationBar();
  const snapshot = e.page._androidNavSnapshot;
  e.page.enterAndroidTransparentNavigationBar();
  assert.equal(e.page._androidNavSnapshot, snapshot);
  e.page.exitAndroidTransparentNavigationBar();
  e.state.visibility = 0x2400;
  const count = e.calls.length;
  e.page.exitAndroidTransparentNavigationBar();
  assert.equal(e.calls.length, count);
  assert.equal(e.state.visibility, 0x2400);
  e.page.enterAndroidTransparentNavigationBar();
  e.page.exitAndroidTransparentNavigationBar();
  assert.equal(e.state.visibility, 0x2400);
});

test('快速离开取消300ms同步和已排队的150ms视口同步', () => {
  const e = environment();
  e.page.enterAndroidTransparentNavigationBar();
  const late = [...e.timers.values()][0].fn;
  late(); // 300ms已触发，150ms视口更新已排队。
  const viewport = [...e.timers.values()].find(t => t.delay === 150).fn;
  e.page._shopPageVisible = false;
  e.page.exitAndroidTransparentNavigationBar();
  // 即使平台已经取出的回调继续执行，也不能再更新隐藏页面。
  late(); viewport();
  assert.equal(e.page.scrollHeight, 600);
  assert.equal(e.page.measureCount, 0);
  assert.deepEqual(e.state, e.original);
});

test('隐藏或销毁后才结束的onLoad不能重新污染全局窗口', () => {
  for (const field of ['_shopPageDisposed', '_shopPageVisible']) {
    const e = environment();
    e.page[field] = field === '_shopPageDisposed';
    e.page.enterAndroidTransparentNavigationBar();
    assert.equal(e.calls.length, 0);
  }
});

test('plusready等待可取消，晚到的回调不会修改已离开的页面', () => {
  const e = environment({ delayedPlus: true });
  e.page.enterAndroidTransparentNavigationBar();
  const late = e.listeners.get('plusready');
  assert.equal(typeof late, 'function');
  e.page._shopPageVisible = false;
  e.page.exitAndroidTransparentNavigationBar();
  assert.equal(e.listeners.size, 0);
  e.context.plus = e.bridge;
  late();
  assert.equal(e.calls.length, 0);
});

test('Android旧版本不支持对比度API时仍正确恢复；iOS不访问Android窗口', () => {
  const e = environment({ oldAndroid: true });
  e.page.enterAndroidTransparentNavigationBar();
  e.page.exitAndroidTransparentNavigationBar();
  assert.deepEqual(e.state, e.original);
  assert.equal(e.calls.some(c => c[0] === 'setNavigationBarContrastEnforced'), false);
  const ios = environment(); ios.context.plus = { os: { name: 'iOS' } };
  ios.page.enterAndroidTransparentNavigationBar(); ios.page.exitAndroidTransparentNavigationBar();
  assert.equal(ios.calls.length, 0);
});

test('读取原值失败不修改窗口，中途设置失败回滚已经修改的标志', () => {
  for (const failOn of ['getSystemUiVisibility', 'getNavigationBarColor', 'getAttributes', 'setNavigationBarColor']) {
    const e = environment({ failOn });
    e.page.enterAndroidTransparentNavigationBar();
    assert.deepEqual(e.state, e.original);
    assert.equal(e.page._androidNavSnapshot || null, null);
  }
});

test('一个恢复操作失败不阻断其它恢复操作', () => {
  const e = environment({ failOn: 'clearFlags' });
  e.page.enterAndroidTransparentNavigationBar();
  e.page.exitAndroidTransparentNavigationBar();
  assert.equal(e.state.visibility, e.original.visibility);
  assert.equal(e.state.color, e.original.color);
  assert.equal(e.state.contrast, e.original.contrast);
});

test('实际页面的显示/隐藏/卸载/销毁钩子都接入系统栏管理', () => {
  for (const [hook, method] of [['onShow', 'enterAndroidTransparentNavigationBar'], ['onHide', 'exitAndroidTransparentNavigationBar'], ['onUnload', 'exitAndroidTransparentNavigationBar'], ['beforeDestroy', 'exitAndroidTransparentNavigationBar']]) {
    assert.ok(generate(opts.properties.find(n => n.key.name === hook)).code.includes(`this.${method}()`));
  }
});

test('修改经条件编译后不改变微信小程序和H5的脚本行为', () => {
  const before = cp.execFileSync('git', ['show', 'HEAD:' + file], { encoding: 'utf8' });
  const normalized = code => generate(parser.parse(code, { sourceType: 'module' }), { comments: false, compact: true }).code;
  for (const platform of ['mp-weixin', 'h5']) assert.equal(normalized(script(raw, platform)), normalized(script(before, platform)));
});
