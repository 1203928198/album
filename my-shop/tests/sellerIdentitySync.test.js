/**
 * 甲方需求（二、管理后台-5-7「修复公告管理：区分正确展示卖家公告、买家公告」）— 2026-10-26 补测。
 *
 * 复现问题（甲方实测）：
 *   账号 wx_HxJPL-kY 在「我的」页切换买家/卖家后，进「信箱 → 官方通知」，两种身份看到的都是买家公告。
 *
 * 根因：
 *   1) 服务端 sys_user_pref.view_mode 才是 /public/announcements 的过滤依据
 *      （PublicAnnouncementService#resolveAudience 对已登录用户忽略前端传入的 audience）；
 *   2) 前端 switch 动作是“先改本地、再 fire-and-forget POST”，失败只 console.error，
 *      于是界面变成卖家、服务端仍是 buy → 永远拿到买家公告；
 *   3) store.state.isSeller 默认 true（卖家）且此前从未从服务端恢复，
 *      冷启动后「我的」页按卖家渲染，与服务端身份可能直接矛盾。
 *
 * 本测试锁定修复后的四条约束：
 *   A. toggleSellerStatus 等 POST 结果：成功才保留新身份，失败必须回滚并提示；
 *   B. 未与服务端对齐过（sellerStatusSynced=false）时，ensure 以服务端为准，**绝不**把本地默认值写回服务端；
 *   C. 已对齐后两端不一致时自愈：按本地意图补推一次；补推失败则跟随服务端，保证「界面身份 = 数据口径」；
 *   D. 页面侧接线：官方通知/信箱走 ensureSellerStatusConsistent，「我的」页 onShow 做一次服务端对齐。
 *
 * 运行：node tests/sellerIdentitySync.test.js
 */
const assert = require('assert');
const fs = require('fs');
const path = require('path');
const vm = require('vm');
const babel = require('@babel/core');

/* ------------------------------------------------------------------ *
 * 1. 桩：uni / Vue / Vuex / HTTP
 * ------------------------------------------------------------------ */
let tokenValue = 'test-token';
const sideEffects = [];

global.uni = {
  getStorageSync(key) {
    if (key === 'token') return tokenValue;
    return '';
  },
  setStorageSync() {},
  removeStorageSync() {},
  showToast(options) {
    sideEffects.push({ type: 'toast', title: options && options.title });
  }
};

/** 每个用例可替换的 HTTP 实现：默认“服务端是买家 + 写接口成功” */
let httpStub = {
  get: async () => ({ code: 200, data: 'buy' }),
  post: async () => ({ code: 200 })
};

const VueStub = {
  use() {},
  prototype: {
    $get: (...args) => httpStub.get(...args),
    $post: (...args) => httpStub.post(...args)
  }
};

class StoreStub {
  constructor(config) {
    StoreStub.captured = config;
  }
}
const VuexStub = { Store: StoreStub };

/* ------------------------------------------------------------------ *
 * 2. 加载被测模块 store/index.js（babel → CJS，并拦截三个依赖）
 * ------------------------------------------------------------------ */
function loadStoreConfig() {
  const filename = path.resolve(__dirname, '..', 'store/index.js');
  const source = fs.readFileSync(filename, 'utf8');
  const code = babel.transformSync(source, {
    filename,
    presets: [require.resolve('@babel/preset-env')],
    sourceType: 'module'
  }).code;
  const module = { exports: {} };
  const localRequire = (id) => {
    if (id === 'vue') return VueStub;
    if (id === 'vuex') return VuexStub;
    if (id === './modules/address' || id === './modules/appState') return { __esModule: true, default: {} };
    return require(id);
  };
  const runner = vm.runInThisContext(`(function (require, module, exports) { ${code}\n })`, { filename });
  runner(localRequire, module, module.exports);
  assert.ok(StoreStub.captured, 'store/index.js 未通过 new Vuex.Store() 暴露配置');
  return StoreStub.captured;
}

/** 构造一个可独立驱动 action 的假 store（每次重新加载，state 天然隔离） */
function createStore(initialState = {}) {
  const config = loadStoreConfig();
  const state = config.state;
  Object.assign(state, initialState);
  const mutations = config.mutations;
  const actions = config.actions;
  const commit = (type, payload) => {
    assert.ok(mutations[type], `未定义 mutation: ${type}`);
    mutations[type](state, payload);
  };
  const dispatch = (type, payload) => {
    assert.ok(actions[type], `未定义 action: ${type}`);
    return actions[type]({ state, commit, dispatch, getters: {} }, payload);
  };
  return { state, commit, dispatch, config };
}

/* ------------------------------------------------------------------ *
 * 3. 行为用例
 * ------------------------------------------------------------------ */
async function main() {
  // --- A1 切换成功：等待服务端确认，落成卖家 ---
  {
    const posts = [];
    httpStub = {
      get: async () => ({ code: 200, data: 'buy' }),
      post: async (url, body) => {
        posts.push({ url, body });
        return { code: 200 };
      }
    };
    const store = createStore({ isSeller: false, sellerStatusSynced: true });
    const ok = await store.dispatch('toggleSellerStatus', true);
    assert.strictEqual(ok, true, '切换成功应返回 true');
    assert.strictEqual(store.state.isSeller, true, '切换成功后本地身份应为卖家');
    assert.deepStrictEqual(posts[0], { url: '/user/view-mode', body: { mode: 'sell' } }, '应把 sell 推送到 /user/view-mode');
    assert.strictEqual(store.state.sellerStatusSynced, true);
  }

  // --- A2 切换失败：必须回滚 + 提示，不能留下“界面卖家、服务端买家” ---
  {
    sideEffects.length = 0;
    httpStub = {
      get: async () => ({ code: 200, data: 'buy' }),
      post: async () => {
        throw new Error('network down');
      }
    };
    const store = createStore({ isSeller: false, sellerStatusSynced: true });
    const ok = await store.dispatch('toggleSellerStatus', true);
    assert.strictEqual(ok, false, '推送失败应返回 false');
    assert.strictEqual(store.state.isSeller, false, '推送失败必须回滚为原来的买家身份');
    assert.ok(
      sideEffects.some((item) => item.type === 'toast'),
      '推送失败应给用户可见提示（静默失败正是本条 bug 的成因）'
    );
  }

  // --- B 首次对齐：服务端 buy + 本地默认 true → 以服务端为准，且不得写回服务端 ---
  {
    const posts = [];
    httpStub = {
      get: async () => ({ code: 200, data: 'buy' }),
      post: async (url, body) => {
        posts.push({ url, body });
        return { code: 200 };
      }
    };
    const store = createStore({ isSeller: true, sellerStatusSynced: false });
    const isSeller = await store.dispatch('ensureSellerStatusConsistent');
    assert.strictEqual(isSeller, false, '首次对齐应以服务端 buy 为准');
    assert.strictEqual(store.state.isSeller, false, '本地身份应被服务端值覆盖');
    assert.strictEqual(posts.length, 0, '首次对齐绝不能用本地默认值回写服务端（会把买家偏好改成卖家）');
  }

  // --- C1 已对齐 + 两端不一致：按本地意图自愈 ---
  {
    const posts = [];
    httpStub = {
      get: async () => ({ code: 200, data: 'buy' }),
      post: async (url, body) => {
        posts.push({ url, body });
        return { code: 200 };
      }
    };
    const store = createStore({ isSeller: true, sellerStatusSynced: true });
    const isSeller = await store.dispatch('ensureSellerStatusConsistent');
    assert.strictEqual(isSeller, true, '自愈成功应保留本地（用户刚点的）卖家身份');
    assert.deepStrictEqual(posts[0], { url: '/user/view-mode', body: { mode: 'sell' } }, '自愈应补推本地意图');
  }

  // --- C2 自愈失败：跟随服务端，避免界面与数据再次错位 ---
  {
    httpStub = {
      get: async () => ({ code: 200, data: 'buy' }),
      post: async () => {
        throw new Error('network down');
      }
    };
    const store = createStore({ isSeller: true, sellerStatusSynced: true });
    const isSeller = await store.dispatch('ensureSellerStatusConsistent');
    assert.strictEqual(isSeller, false, '自愈失败应返回服务端身份');
    assert.strictEqual(store.state.isSeller, false, '自愈失败应把本地回滚成服务端身份');
  }

  // --- C3 未登录：不发请求，按本地身份（后端对未登录请求用前端传入的 audience） ---
  {
    tokenValue = '';
    let called = false;
    httpStub = {
      get: async () => {
        called = true;
        return { code: 200, data: 'buy' };
      },
      post: async () => ({ code: 200 })
    };
    const store = createStore({ isSeller: true, sellerStatusSynced: false });
    const isSeller = await store.dispatch('ensureSellerStatusConsistent');
    assert.strictEqual(isSeller, true, '未登录应直接用本地身份');
    assert.strictEqual(called, false, '未登录不应请求 /user/view-mode');
    tokenValue = 'test-token';
  }

  /* ---------------------------------------------------------------- *
   * 4. 页面接线断言（静态源码检查，防止以后被改回旧写法）
   * ---------------------------------------------------------------- */
  const read = (relativePath) => fs.readFileSync(path.resolve(__dirname, '..', relativePath), 'utf8');
  /**
   * 去掉注释后再做“禁止写法”断言：本次修复的注释里会引用旧代码原文（便于后人理解为什么改），
   * 若直接在带注释的源码上断言，注释里的旧写法会造成误报。
   */
  const stripComments = (src) =>
    src.replace(/\/\*[\s\S]*?\*\//g, '').replace(/^[ \t]*\/\/.*$/gm, '');

  const officialNotice = stripComments(read('subpages/mailbox/officialNotice.vue'));
  assert.ok(
    officialNotice.includes("dispatch('ensureSellerStatusConsistent')"),
    '官方通知页必须通过 ensureSellerStatusConsistent 解析身份'
  );
  assert.ok(
    !officialNotice.includes("$get('/user/view-mode'"),
    '官方通知页不应再自己读 /user/view-mode（会绕过自愈与回滚）'
  );
  assert.ok(officialNotice.includes('/public/announcements'), '官方通知页应仍读 /public/announcements');
  assert.ok(officialNotice.includes('return 1'), '官方通知页必须保留“默认买家”兜底');

  const mailbox = stripComments(read('pages/mailbox/mailbox.vue'));
  assert.ok(
    mailbox.includes("dispatch('ensureSellerStatusConsistent')"),
    '信箱页（官方通知未读角标）必须同样走 ensureSellerStatusConsistent'
  );
  assert.ok(!mailbox.includes("$get('/user/view-mode'"), '信箱页不应再自己读 /user/view-mode');

  const mine = stripComments(read('pages/mine/mine.vue'));
  assert.ok(
    mine.includes("dispatch('syncSellerStatusFromServer')"),
    '「我的」页 onShow 应做一次服务端身份对齐，避免冷启动按默认卖家渲染'
  );
  assert.ok(
    !mine.includes('this.isSeller = !this.isSeller'),
    'changeRool 不能再用无效赋值（isSeller 是 mapState 只读计算属性，赋值既不生效也不同步服务端）'
  );
  assert.ok(
    /changeRool\s*\(\s*\)\s*{[\s\S]{0,400}?this\.toggleSellerStatus\(/.test(mine),
    'changeRool 应改为调用 toggleSellerStatus'
  );

  const storeSource = read('store/index.js');
  ['sellerStatusSynced', 'pushSellerStatus', 'syncSellerStatusFromServer', 'ensureSellerStatusConsistent'].forEach((token) => {
    assert.ok(storeSource.includes(token), `store/index.js 缺少 ${token}`);
  });

  console.log('sellerIdentitySync.test.js: 全部断言通过（行为 6 组 + 静态接线 4 处）');
}

main().catch((error) => {
  console.error('sellerIdentitySync.test.js 失败:', error && error.message);
  process.exit(1);
});
