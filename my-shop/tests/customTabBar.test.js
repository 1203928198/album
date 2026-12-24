const { test } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');
const babel = require('@babel/core');
const root = path.resolve(__dirname, '..');
const plain = value => JSON.parse(JSON.stringify(value));

function fixture(route = 'pages/mine/mine') {
  const calls = [], interceptors = {}, events = {}, values = { token: 'A', id: 1 };
  const uni = {
    getStorageSync: key => values[key],
    addInterceptor: (name, hooks) => { interceptors[name] = hooks; },
    $on: (name, fn) => { events[name] = fn; },
    $emit: (name, value) => { if (events[name]) events[name](value); },
    showToast: options => calls.push(['toast', options]),
    navigateTo: options => calls.push(['navigateTo', options]),
    redirectTo: options => calls.push(['redirectTo', options]),
    switchTab: options => calls.push(['switchTab', options]),
    setTabBarBadge: options => calls.push(['badge', options]),
    removeTabBarBadge: options => calls.push(['removeBadge', options])
  };
  for (const name of ['showTabBar', 'hideTabBar']) {
    uni[name] = options => {
      if (interceptors[name] && interceptors[name].invoke(options) === false) return;
      calls.push([name, options]);
    };
  }
  const module = { exports: {} };
  const source = fs.readFileSync(path.join(root, 'utils/tabBar.js'), 'utf8');
  const code = babel.transformSync(source, { babelrc: false, configFile: false, plugins: [require.resolve('@babel/plugin-transform-modules-commonjs')] }).code;
  vm.runInNewContext(`(function(module,exports){${code}\n})(module,module.exports)`, {
    module, uni, getCurrentPages: () => [{ route }], console
  });
  return { api: module.exports, uni, values, calls, events, route: value => { route = value; } };
}

test('seven navigation entries preserve Mine and keep Storefront and Workbench in subpackages', () => {
  const { api } = fixture();
  assert.deepEqual(plain(api.APP_TABS.map(item => item.text)), ['动态', '好友', '购物车', '信箱', '我的', '店铺', '工作台']);
  const config = require('json5').parse(fs.readFileSync(path.join(root, 'pages.json'), 'utf8'));
  assert.equal(config.tabBar.list.length, 5);
  assert.equal(config.tabBar.list[4].pagePath, 'pages/mine/mine');
  assert.equal(api.APP_TABS[5].path, 'subpages/user/storefront');
  assert.equal(api.APP_TABS[6].path, 'subpages/account/workbench');
  assert.ok(config.subPackages.find(item => item.root === 'subpages/user').pages.some(item => item.path === 'storefront'));
  for (const item of api.APP_TABS) {
    const source = fs.readFileSync(path.join(root, item.path + '.vue'), 'utf8');
    assert.ok(source.includes(`active-path="${item.path}"`));
    const compiler = require('vue-template-compiler');
    // uni-app 允许页面根节点前的 page-meta 配置节点；它不属于可见页面树。
    const template = compiler.parseComponent(source).template.content.replace(/<page-meta\b[^>]*\/>/g, '');
    const ast = compiler.compile(template).ast;
    const seen = new Set();
    const hasNavigation = node => {
      if (!node || seen.has(node)) return false;
      seen.add(node);
      return node.tag === 'AppTabBar' || (node.children || []).some(hasNavigation) ||
        (node.ifConditions || []).some(condition => hasNavigation(condition.block));
    };
    assert.ok(hasNavigation(ast), item.path + ': navigation must be inside the rendered root');
    for (const icon of [item.icon, item.activeIcon]) assert.ok(fs.existsSync(path.join(root, icon.slice(1))));
  }
  assert.ok(!fs.readFileSync(path.join(root, 'pages/mine/mine.vue'), 'utf8').includes('workbench-entry'));
});

test('Workbench replaces the page without push navigation; returning to Mine uses switchTab', () => {
  const f = fixture();
  f.api.navigateAppTab('subpages/account/workbench');
  f.api.navigateAppTab('subpages/account/workbench');
  assert.equal(f.calls.length, 1);
  assert.equal(f.calls[0][0], 'redirectTo');
  assert.ok(!f.calls.some(call => call[0] === 'navigateTo'));
  f.calls[0][1].complete();
  f.route('subpages/account/workbench');
  f.api.navigateAppTab('pages/mine/mine');
  assert.equal(f.calls[1][0], 'switchTab');
  assert.equal(f.calls[1][1].url, '/pages/mine/mine');
});

test('Storefront and Workbench switch between subpackages without push animation', () => {
  const f = fixture();
  for (const route of ['subpages/user/storefront', 'subpages/account/workbench', 'subpages/user/storefront']) {
    f.api.navigateAppTab(route);
    const call = f.calls[f.calls.length - 1];
    assert.equal(call[0], 'redirectTo');
    assert.equal(call[1].url, '/' + route);
    call[1].complete();
    f.route(route);
    f.api.syncAppTabBarOnShow();
    assert.equal(f.api.customTabBarState.visible, true);
  }
  f.api.navigateAppTab('pages/mine/mine');
  assert.equal(f.calls[f.calls.length - 1][0], 'switchTab');
});

test('current or invalid tabs do nothing and failed navigation can be retried', () => {
  const f = fixture();
  f.api.navigateAppTab('pages/mine/mine');
  f.api.navigateAppTab('unknown');
  assert.equal(f.calls.length, 0);
  f.api.navigateAppTab('subpages/account/workbench');
  f.calls[0][1].fail();
  f.calls[0][1].complete();
  f.api.navigateAppTab('subpages/account/workbench');
  assert.equal(f.calls.filter(call => call[0] === 'redirectTo').length, 2);
});

test('page entry hides native tabs while fullscreen hide/show controls the custom bar', () => {
  const f = fixture();
  f.api.installAppTabBar();
  f.api.installAppTabBar();
  f.api.syncAppTabBarOnShow();
  assert.equal(f.api.customTabBarState.visible, true);
  assert.equal(f.calls[0][0], 'hideTabBar');
  f.uni.hideTabBar({});
  assert.equal(f.api.customTabBarState.visible, false);
  f.uni.showTabBar({});
  assert.equal(f.api.customTabBarState.visible, true);
  assert.ok(!f.calls.some(call => call[0] === 'showTabBar'));
  f.route('subpages/account/workbench');
  const before = f.calls.length;
  f.api.syncAppTabBarOnShow();
  assert.equal(f.calls.length, before);
  f.uni.hideTabBar({});
  assert.equal(f.api.customTabBarState.visible, false);
  f.api.syncAppTabBarOnShow();
  assert.equal(f.api.customTabBarState.visible, true);
});

test('mailbox badge updates on Workbench and clears when switching accounts', () => {
  const f = fixture('subpages/account/workbench');
  f.api.installAppTabBar();
  f.api.setMailboxUnreadBadge(120);
  assert.equal(f.api.customTabBarState.mailboxUnread, 120);
  assert.equal(f.calls.length, 0);
  f.events.ACCOUNT_CONTEXT_CHANGED();
  assert.equal(f.api.customTabBarState.mailboxUnread, 0);
  f.api.setMailboxUnreadBadge(2);
  delete f.values.token;
  f.api.syncAppTabBarOnShow();
  assert.equal(f.api.customTabBarState.mailboxUnread, 0);
});

test('late badge response from the previous account is discarded', async () => {
  const f = fixture();
  let resolve;
  const pending = f.api.syncMailboxUnreadBadge({ get: () => new Promise(done => { resolve = done; }) });
  f.values.id = 2;
  f.values.token = 'B';
  resolve({ code: 200, data: { unreadCount: 10 } });
  await pending;
  assert.equal(f.api.customTabBarState.mailboxUnread, 0);
});


test('the active shop is notified before native navigation and receives a failure recovery event', () => {
  const f=fixture('subpages/user/storefront'),order=[];
  f.events.APP_TAB_LEAVING=payload=>{order.push('pause');assert.equal(payload.from,'subpages/user/storefront');};
  f.events.APP_TAB_NAVIGATION_FAILED=payload=>{order.push('resume');assert.equal(payload.to,'pages/mine/mine');};
  f.uni.switchTab=options=>{order.push('navigate');options.fail();options.complete();};
  f.api.navigateAppTab('pages/mine/mine');
  assert.deepEqual(order,['pause','navigate','resume']);
  order.length=0;
  f.api.navigateAppTab('subpages/user/storefront');f.api.navigateAppTab('invalid');
  assert.deepEqual(order,[]);
});
