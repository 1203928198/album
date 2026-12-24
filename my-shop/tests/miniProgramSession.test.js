const { test } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('fs'), path = require('path'), vm = require('vm'), cp = require('child_process');
const babel = require('@babel/core'), compiler = require('vue-template-compiler'), Vue = require('vue');
const parser = require('@babel/parser'), generate = require('@babel/generator').default;
const preprocess = require('@dcloudio/vue-cli-plugin-uni/packages/webpack-preprocess-loader/preprocess/lib/preprocess');
const contexts = require('@dcloudio/uni-cli-shared/lib/preprocess');
Vue.config.silent = true;
const root = path.resolve(__dirname, '..');
const jwt = exp => 'x.' + Buffer.from(JSON.stringify({ exp })).toString('base64url') + '.x';
const fresh = jwt(Math.floor(Date.now() / 1000) + 3600);
const expired = jwt(1);
const tick = () => new Promise(resolve => setImmediate(resolve));
// 使用项目安装的 uni-app 调度代码，避免 mock 丢弃异步 invoke 的返回值，
// 错把原 options 送到底层而掩盖请求地址和回调丢失的问题。
const runtimeSource = fs.readFileSync(require.resolve('@dcloudio/uni-mp-weixin/dist/index.js'), 'utf8');
const runtimeHelpers = new Set(['wrapperHook', 'isPromise', 'queue', 'wrapperOptions', 'invokeApi']);
const runtimeCode = parser.parse(runtimeSource, { sourceType: 'module' }).program.body
  .filter(node => node.type === 'FunctionDeclaration' && runtimeHelpers.has(node.id.name))
  .map(node => runtimeSource.slice(node.start, node.end)).join('\n');
function platformScript(raw, platform) {
  const flags = contexts(platform, ['app-plus', 'h5', 'mp-weixin']).vueContext;
  if (raw.includes('<script>')) raw = compiler.parseComponent(preprocess.preprocess(raw, flags, { type: 'html' })).script.content;
  return preprocess.preprocess(raw, flags, { type: 'js' });
}
function fixture(initial = {}, platform = 'mp-weixin') {
  const values = { ...initial }, events = [], handlers = new Map(), requests = [], uploads = [], logins = [], routes = [], cache = new Map(), interceptors = {};
  const invokeApi = vm.runInNewContext(runtimeCode + '\ninvokeApi', {
    Promise, isFn: value => typeof value === 'function',
    getApiInterceptorHooks: name => interceptors[name] ? { invoke: [interceptors[name].invoke] } : {}
  });
  const uni = {
    getStorageSync: key => values[key], setStorageSync: (key, value) => { values[key] = value; }, removeStorageSync: key => { delete values[key]; },
    getStorageInfoSync: () => ({ keys: Object.keys(values) }),
    base64ToArrayBuffer(s) { const b = Buffer.from(s, 'base64'); return b.buffer.slice(b.byteOffset, b.byteOffset + b.byteLength); },
    $on(name, fn) { if (!handlers.has(name)) handlers.set(name, new Set()); handlers.get(name).add(fn); },
    $off(name, fn) { if (handlers.has(name)) handlers.get(name).delete(fn); },
    $emit(name, data) { events.push(name); for (const fn of [...(handlers.get(name) || [])]) fn(data); },
    addInterceptor: (name, value) => { interceptors[name] = value; },
    getSystemInfoSync: () => ({ platform: 'devtools', windowWidth: 375, windowHeight: 800 }),
    login: options => logins.push(options), reLaunch: options => routes.push(options.url),
    showToast() {}, showLoading() {}, hideLoading() {}, showTabBar() {}, stopPullDownRefresh() {},
    request(options) {
      return invokeApi('request', nativeOptions => {
        requests.push(nativeOptions);
        return { abort() { nativeOptions.fail({ errMsg: 'request:fail abort' }); } };
      }, options);
    },
    uploadFile(options) {
      return invokeApi('uploadFile', nativeOptions => {
        uploads.push(nativeOptions);
        return { abort() { nativeOptions.fail({ errMsg: 'uploadFile:fail abort' }); } };
      }, options);
    }
  };
  const generic = new Proxy({ __esModule: true, default: { timeout: 15000 }, perfMonitor: { reportApi() {} },
    isImageSearchLoadingActive: () => false, getCurrentFullPath: () => '/pages/friend/friend', isPublicEntryUrl: () => false,
    readMineNavbar: () => ({}), getWebSocketService: () => ({ subscribe() {}, unsubscribe() {} })
  }, { get: (object, key) => key in object ? object[key] : () => undefined });
  function load(file, extra = '') {
    if (cache.has(file)) return cache.get(file);
    const module = { exports: {} }; cache.set(file, module.exports);
    let source = platformScript(fs.readFileSync(path.join(root, file), 'utf8'), platform) + extra;
    const code = babel.transformSync(source, { babelrc: false, configFile: false, plugins: ['@babel/plugin-transform-modules-commonjs'] }).code;
    const requireMock = id => {
      if (/miniProgramSession|utils\/http/.test(id)) {
        const resolved = id.startsWith('@/') ? id.substring(2) : path.posix.join(path.posix.dirname(file), id);
        return load(resolved);
      }
      if (id.includes('BaseUrl')) return { __esModule: true, default: 'https://api.example.test', uploadUrl: 'https://api.example.test/files/' };
      return generic;
    };
    vm.runInNewContext(`(function(require,module,exports){${code}\n})`, {
      uni, Buffer, URL, Date, Promise, setTimeout, clearTimeout, setInterval: () => 1, clearInterval() {},
      console: { log() {}, warn() {}, error() {} }, process: { env: { UNI_PLATFORM: platform } },
      getCurrentPages: () => [{ route: 'pages/friend/friend' }]
    })(requireMock, module, module.exports);
    cache.set(file, module.exports); return module.exports;
  }
  const http = load('utils/http.js');
  const app = load('App.vue', '\nexport { enforceLoginOnAppEntry };');
  const session = load('utils/miniProgramSession.js');
  function page(file) {
    const page = new Vue(load(file).default);
    page.loads = 0;
    for (const key of ['calculateNavBarHeight', 'checkCanBack', 'restoreFollowCache', 'restoreMailboxCache', 'startListening', 'stopListening']) page[key] = () => {};
    for (const key of ['loadFollowData', 'refreshData', 'getCartList']) page[key] = () => { page.loads++; };
    return page;
  }
  function show(page, cart = false) {
    if (cart) return page.handlePageVisible();
    const hooks = page.$options.onShow;
    return (Array.isArray(hooks) ? hooks : [hooks]).filter(Boolean).map(fn => fn.call(page)).pop();
  }
  async function loginSuccess(token = fresh) {
    assert.equal(logins.length, 1);
    logins[0].success({ code: 'wx-test-code' }); await tick();
    const request = requests.find(item => item.url.endsWith('/user/auth/wxLogin'));
    assert.ok(request, 'actual App silent login calls wxLogin');
    request.success({ statusCode: 200, data: { code: 200, data: { token, user: { userId: 7, nickname: 'test' } } } });
    await tick();
  }
  return { values, events, handlers, requests, uploads, logins, routes, uni, http, app, session, page, show, loginSuccess };
}

test('真实uni-app异步拦截后，普通请求和上传保留地址、参数、token与完成回调', async () => {
  const f = fixture({ token: fresh, loginMethod: 'wechat' });
  const result = f.http.get('/product/list', { page: 1 });
  await tick();
  const request = f.requests[0];
  assert.equal(request.url, 'https://api.example.test/product/list');
  assert.equal(request.data.page, 1);
  assert.equal(request.header.Authorization, 'Bearer ' + fresh);
  assert.equal(typeof request.success, 'function');
  assert.equal(typeof request.fail, 'function');
  request.success({ statusCode: 200, data: { code: 200, data: ['product'] } });
  assert.equal((await result).data[0], 'product');

  const uploaded = f.http.upload('/files/upload', '/temporary/avatar.jpg', 'file', {}, { showLoading: false });
  await tick();
  const upload = f.uploads[0];
  assert.equal(upload.url, 'https://api.example.test/files/upload');
  assert.equal(upload.filePath, '/temporary/avatar.jpg');
  assert.equal(upload.header.Authorization, 'Bearer ' + fresh);
  assert.equal(typeof upload.success, 'function');
  assert.equal(typeof upload.fail, 'function');
  upload.success({ statusCode: 200, data: JSON.stringify({ code: 200, data: { url: '/avatar.jpg' } }) });
  assert.equal((await uploaded).data.url, '/avatar.jpg');
  assert.equal(f.logins.length, 0);
});

test('冷启动/三个tab共用一次真实微信静默登录，等待期间不弹框，成功各刷新一次', async () => {
  const f = fixture();
  const boot = f.app.enforceLoginOnAppEntry({ path: 'pages/index/start' });
  const pages = ['pages/friend/friend.vue', 'pages/mailbox/mailbox.vue', 'components/CartContent/CartContent.vue'].map(f.page);
  const waiting = pages.map((page, i) => f.show(page, i === 2));
  await tick();
  for (const page of pages) { assert.equal(page.miniProgramAuthPending, true); assert.equal(page.showLoginGuide, false); assert.equal(page.loads, 0); }
  assert.equal(f.logins.length, 1);
  await f.loginSuccess(); await Promise.all([boot, ...waiting]);
  for (const page of pages) { assert.equal(page.miniProgramAuthPending, false); assert.equal(page.showLoginGuide, false); assert.equal(page.loads, 1); page.$destroy(); }
  assert.equal(f.events.includes('SHOW_LOGIN_POPUP'), false); assert.deepEqual(f.routes, []);
});

test('本地JWT已过期时先静默登录，再发送业务请求，不调用refreshToken', async () => {
  const f = fixture({ token: expired, userInfo: { userId: 7 }, loginMethod: 'wechat' });
  const result = f.http.get('/address/list'); await tick();
  assert.equal(f.logins.length, 1); assert.equal(f.requests.length, 0);
  await f.loginSuccess();
  const request = f.requests.find(item => item.url.endsWith('/address/list'));
  assert.equal(request.header.Authorization, 'Bearer ' + fresh);
  request.success({ statusCode: 200, data: { code: 200, data: [] } }); await result;
  assert.equal(f.requests.some(item => /refreshToken/.test(item.url)), false);
  assert.equal(f.events.includes('SHOW_LOGIN_POPUP'), false);
});

test('登录成功后的推荐人绑定能继续请求，不会等待自身登录Promise导致死锁', async () => {
  const f = fixture({ referral_code: 'test-referrer' });
  const result = f.session.ensureMiniProgramSession(); await tick(); await f.loginSuccess();
  const bind = f.requests.find(item => item.url.endsWith('/commission/bind-referrer'));
  assert.ok(bind);
  bind.success({ statusCode: 200, data: { code: 200, data: true } });
  assert.equal(await result, true); assert.equal(f.values.referral_code, undefined);
});

test('公开请求不强制登录，页面取消后晚到的401不清理当前会话', async () => {
  const f = fixture(); const publicResult = f.http.get('/public/announcements'); await tick();
  assert.equal(f.logins.length, 0);
  f.requests[0].success({ statusCode: 200, data: { code: 200, data: [] } }); await publicResult;
  f.values.token = fresh;
  const scope = { cancelled: false, tasks: new Set() };
  const result = f.http.get('/address/list', {}, { requestScope: scope });
  const rejected = assert.rejects(result, error => error.cancelled === true);
  await tick(); scope.cancelled = true;
  f.requests[1].success({ statusCode: 401, data: {} }); await rejected;
  assert.equal(f.values.token, fresh); assert.equal(f.logins.length, 0);
});

test('并发HTTP401/业务401共用一次续登，并携带新token各重试一次', async () => {
  const f = fixture({ token: 'old-token', loginMethod: 'wechat' });
  const a = f.http.get('/address/list'), b = f.http.get('/chat/sessions'); await tick();
  const initial = f.requests.slice();
  initial[0].success({ statusCode: 401, data: {} });
  initial[1].success({ statusCode: 200, data: { code: 401 } }); await tick();
  await f.loginSuccess();
  const retried = f.requests.filter(item => item._miniAuthRetried);
  assert.equal(retried.length, 2);
  for (const request of retried) {
    assert.equal(request.header.Authorization, 'Bearer ' + fresh);
    request.success({ statusCode: 200, data: { code: 200, data: [] } });
  }
  await Promise.all([a, b]); assert.equal(f.logins.length, 1);
  assert.equal(f.events.includes('SHOW_LOGIN_POPUP'), false);
});

test('晚到的旧token401不会清理新token或再次静默登录', async () => {
  const f = fixture({ token: 'old-token', loginMethod: 'wechat' });
  const a = f.http.get('/address/list'), b = f.http.get('/chat/sessions'); await tick();
  const late = f.requests[1];
  f.requests[0].success({ statusCode: 401, data: {} }); await tick(); await f.loginSuccess();
  late.success({ statusCode: 401, data: {} }); await tick();
  assert.equal(f.logins.length, 1); assert.equal(f.values.token, 'Bearer ' + fresh);
  for (const request of f.requests.filter(item => item._miniAuthRetried)) request.success({ statusCode: 200, data: { code: 200, data: [] } });
  await Promise.all([a, b]);
});

test('重试仍401时停止续登、清理被拒绝token并提供一次登录引导', async () => {
  const f = fixture({ token: 'old-token', loginMethod: 'wechat' });
  const result = f.http.get('/address/list'); const rejected = assert.rejects(result, error => error.code === 401);
  await tick(); f.requests[0].success({ statusCode: 401, data: {} }); await tick(); await f.loginSuccess();
  f.requests.find(item => item._miniAuthRetried).success({ statusCode: 401, data: {} }); await rejected;
  assert.equal(f.logins.length, 1); assert.equal(f.values.token, undefined);
  assert.equal(f.events.filter(name => name === 'SHOW_LOGIN_POPUP').length, 1);
  await assert.rejects(f.http.get('/chat/sessions'), error => error.code === 401);
  assert.equal(f.logins.length, 1);
});

test('静默登录失败后才显示未登录引导，后续请求不造成重复登录/多层弹框', async () => {
  const f = fixture(); const page = f.page('components/CartContent/CartContent.vue');
  const waiting = f.show(page, true);
  const request = f.http.get('/address/list'); const rejected = assert.rejects(request, error => error.code === 401);
  await tick(); assert.equal(page.showLoginGuide, false);
  f.logins[0].fail({ errMsg: 'login:fail' }); await waiting; await rejected; await tick();
  assert.equal(page.miniProgramAuthPending, false);
  assert.equal(f.events.filter(name => name === 'SHOW_LOGIN_POPUP').length, 1);
  assert.equal(page.showLoginGuide, false, 'global popup replaces the local guide');
  await assert.rejects(f.http.get('/chat/sessions'), error => error.code === 401);
  assert.equal(f.logins.length, 1); page.$destroy();
});

test('页面在登录期间离开/销毁后不刷新，返回时可恢复；监听随组件销毁移除', async () => {
  const f = fixture(); const page = f.page('pages/mailbox/mailbox.vue');
  const waiting = f.show(page); await tick(); page.suspendMiniProgramSession();
  await f.loginSuccess(); await waiting; assert.equal(page.loads, 0);
  await f.show(page); assert.equal(page.loads, 1); page.$destroy();
  f.uni.$emit('AUTH_READY'); assert.equal(page.loads, 1);
});

test('手动登录的AUTH_READY和login-success不会让同一页面加载两次', async () => {
  const f = fixture(); const page = f.page('components/CartContent/CartContent.vue');
  const waiting = f.show(page, true); await tick(); f.logins[0].fail({}); await waiting;
  assert.equal(page.showLoginGuide, true);
  f.values.token = fresh; f.uni.$emit('AUTH_READY'); page.handleLoginSuccess();
  assert.equal(page.loads, 1); assert.equal(page.showLoginGuide, false); page.$destroy();
});

test('手机号/账号登录失效不自动替换为微信账号，显式其他账号token不触发续登', async () => {
  for (const loginMethod of ['account', 'phone']) {
    const f = fixture({ token: expired, loginMethod });
    await assert.rejects(f.http.get('/address/list'), error => error.code === 401);
    assert.equal(f.logins.length, 0); assert.deepEqual(f.routes, ['/subpages/login/login']);
  }
  const f = fixture({ token: 'active-token' });
  const result = f.http.get('/user/profile', {}, { authToken: 'selected-token', skipAuthRedirect: true });
  const rejected = assert.rejects(result, error => error.code === 401); await tick();
  f.requests[0].success({ statusCode: 401, data: {} }); await rejected;
  assert.equal(f.logins.length, 0); assert.equal(f.values.token, 'active-token');
});

test('App/H5条件编译后原有脚本逻辑保持不变，仅页面增加默认false的展示状态', () => {
  const files = ['App.vue', 'utils/http.js', 'utils/cartPageOptions.js', 'pages/friend/friend.vue', 'pages/mailbox/mailbox.vue', 'components/CartContent/CartContent.vue'];
  const normalize = raw => {
    const ast = parser.parse(raw, { sourceType: 'module' });
    const walk = node => {
      if (!node || typeof node !== 'object') return;
      if (node.type === 'ObjectExpression') node.properties = node.properties.filter(property => property.key?.name !== 'miniProgramAuthPending');
      for (const key of Object.keys(node)) if (key !== 'loc') {
        if (Array.isArray(node[key])) node[key].forEach(walk); else if (node[key] && typeof node[key] === 'object') walk(node[key]);
      }
    };
    walk(ast); return generate(ast, { comments: false, compact: true }).code;
  };
  for (const platform of ['app-plus', 'h5']) for (const file of files) {
    const before = cp.execFileSync('git', ['show', '345e06f3^:' + file], { encoding: 'utf8' });
    const after = fs.readFileSync(file, 'utf8');
    assert.equal(normalize(platformScript(after, platform)), normalize(platformScript(before, platform)), platform + ' ' + file);
    if (file.endsWith('.vue') && file !== 'App.vue') {
      // 非小程序平台新增状态恒为false，代入后模板与原模板相同。
      const template = source => compiler.parseComponent(source).template.content.trim();
      const simplified = template(after).replace(/ && !miniProgramAuthPending/g, '').replace(/v-else-if="!miniProgramAuthPending"/g, 'v-else');
      assert.equal(simplified, template(before), platform + ' template ' + file);
    }
  }
});
