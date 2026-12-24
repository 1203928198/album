const { test } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('fs');
const path = require('path');
const vm = require('vm');
const babel = require('@babel/core');
const compiler = require('vue-template-compiler');

const root = path.resolve(__dirname, '..');
function load(file, uni, service) {
  const descriptor = compiler.parseComponent(fs.readFileSync(path.join(root, file), 'utf8'));
  const code = babel.transformSync(descriptor.script.content, {
    babelrc: false, configFile: false, plugins: ['@babel/plugin-transform-modules-commonjs']
  }).code;
  const module = { exports: {} };
  vm.runInNewContext(code, {
    module, exports: module.exports, uni, console: { log() {}, error() {} },
    require(id) {
      if (id.includes('websocket')) return { getWebSocketService: () => service };
      if (id.includes('mineNavbar')) return { readMineNavbar: () => ({ statusBarHeight: 44, navBarHeight: 88 }) };
      if (id.includes('onlineStatus')) return { friendUserId: f => String(f.id), mergeFriendOnlineFlags() {} };
      return {};
    }
  });
  return module.exports.default;
}

function fixture() {
  const listeners = new Map(), chat = new Set(), calls = [], storage = new Map();
  const uni = {
    getStorageSync: key => storage.get(key),
    setStorageSync: (key, value) => storage.set(key, value),
    $on(name, fn) { if (!listeners.has(name)) listeners.set(name, new Set()); listeners.get(name).add(fn); },
    $off(name, fn) { listeners.get(name)?.delete(fn); },
    navigateTo: options => calls.push(['push', options.url]),
    navigateBack: options => calls.push(['back', options]),
    redirectTo: options => calls.push(['redirect', options.url]),
    switchTab() { throw new Error('must not switch tabs'); },
    showTabBar() { throw new Error('must not show tabbar'); }
  };
  const service = { subscribe: (_, fn) => chat.add(fn), unsubscribe: (_, fn) => chat.delete(fn) };
  function page(file = 'subpages/friend/friendList.vue') {
    const options = load(file, uni, service);
    const context = { ...options.data(), $set: (item, key, value) => { item[key] = value; } };
    for (const [key, fn] of Object.entries(options.methods)) context[key] = fn.bind(context);
    context.$get = async (url, params) => {
      calls.push([url, params]);
      if (url === '/user/follow/following') return { code: 200, data: { list: [{ id: '1', nickname: 'Friend' }] } };
      if (url === '/user/follow/count') return { code: 200, data: { followerCount: 3, followingCount: 1 } };
      return { code: 200, data: 2 };
    };
    return { options, context };
  }
  return { uni, listeners, chat, calls, storage, page };
}

test('search entries push normal pages, and friend back preserves the search page stack', () => {
  const f = fixture();
  const search = load('subpages/search/searchCenter.vue', f.uni);
  for (const kind of ['friends', 'customers', 'orders']) search.methods.openSearchEntry(kind);
  assert.deepEqual(f.calls, [
    ['push', '/subpages/friend/friendList'], ['push', '/subpages/friend/myCustomerOrFans'],
    ['push', '/subpages/order/order?index=0']
  ]);
  const p = f.page();
  p.context.goBack();
  assert.equal(f.calls[3][0], 'back');
  assert.equal(f.calls[3][1].delta, 1);
  f.calls[3][1].fail();
  assert.deepEqual(f.calls[4], ['redirect', '/subpages/search/searchCenter']);
});

test('page show, search, clear, refresh and login keep the original friend requests and cache', async () => {
  const f = fixture(), p = f.page(), c = p.context;
  p.options.onShow.call(c);
  assert.equal(c.isLoggedIn, false);
  assert.equal(f.calls.length, 0);
  f.storage.set('token', 'test-token');
  f.storage.set('userInfo', { userId: '525' });
  p.options.onShow.call(c);
  await new Promise(setImmediate);
  assert.equal(c.followingList.length, 1);
  assert.equal(c.menuItems[0].count, 3);
  assert.equal(c.menuItems[1].count, 2);
  assert.equal(c.menuItems[2].count, 1);
  assert.ok(f.storage.has('friend_page_cache_525'));
  c.searchText = ' Friend ';
  c.handleSearch();
  assert.equal(f.calls.findLast(x => x[0] === '/user/follow/following')[1].searchWords, 'Friend');
  c.clearSearch();
  assert.equal(f.calls.findLast(x => x[0] === '/user/follow/following')[1].searchWords, '');
  await c.refreshData();
  assert.equal(c.followLoading, false);
  p.options.onShow.call(c);
  assert.equal(c.followingList.length, 1);
  c.showLoginGuide = true;
  c.handleLoginSuccess();
  assert.equal(c.showLoginGuide, false);
});

test('unload and destroy clean only the pushed page subscriptions, keeping the original tab active', () => {
  const f = fixture(), tab = f.page('pages/friend/friend.vue'), normal = f.page();
  tab.options.mounted.call(tab.context);
  normal.options.mounted.call(normal.context);
  assert.equal(f.chat.size, 2);
  normal.options.onUnload.call(normal.context);
  normal.options.beforeDestroy.call(normal.context);
  assert.equal(f.chat.size, 1);
  assert.ok(f.chat.has(tab.context.handleChatMessage));
  assert.equal(f.listeners.get('websocket:connected').size, 1);
  assert.ok(f.listeners.get('user-status-change').has(tab.context.onlineStatusHandler));
  const next = f.page();
  next.options.mounted.call(next.context);
  assert.equal(f.chat.size, 2);
  next.options.onUnload.call(next.context);
  tab.options.beforeDestroy.call(tab.context);
  assert.equal(f.chat.size, 0);
});

test('responses arriving after back do not update the destroyed page or its cache', async () => {
  const f = fixture(), p = f.page(), c = p.context;
  c.isLoggedIn = true;
  let resolve;
  const pending = new Promise(done => { resolve = done; });
  c.$get = () => pending;
  const loading = c.loadFollowData();
  p.options.onUnload.call(c);
  resolve({ code: 200, data: { list: [{ id: 'late' }] } });
  await loading;
  assert.equal(c.followingList.length, 0);
  assert.equal(f.storage.size, 0);
});
