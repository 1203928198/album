const { test } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('fs'), path = require('path'), vm = require('vm');
const babel = require('@babel/core'), compiler = require('vue-template-compiler');
const pre = require('@dcloudio/vue-cli-plugin-uni/packages/webpack-preprocess-loader/preprocess');
const root = path.resolve(__dirname, '..');

function load(file, uni, platform = 'MP_WEIXIN', extra = {}) {
  const context = { MP_WEIXIN: false, APP_PLUS: false, APP_VUE: platform === 'APP_PLUS', H5: false, [platform]: true };
  const descriptor = compiler.parseComponent(pre.preprocess(fs.readFileSync(path.join(root, file), 'utf8'), context, { type: 'html' }));
  const source = pre.preprocess(descriptor.script.content, context, { type: 'js' });
  const box = { exports: {} };
  const fallback = new Proxy({ __esModule: true, default: {} }, { get: (o, k) => k in o ? o[k] : () => ({}) });
  vm.runInNewContext(babel.transformSync(source, { babelrc: false, configFile: false, plugins: ['@babel/plugin-transform-modules-commonjs'] }).code, {
    module: box, exports: box.exports, uni, console: { log() {}, error() {} }, setTimeout: fn => { fn(); }, clearInterval() {},
    require(id) {
      if (id.includes('login-redirect')) return { consumePostLoginRedirect: () => '/subpages/search/searchCenter?keyword=kept' };
      if (id.includes('http.js')) return { resetLoginRedirectFlag: () => extra.reset?.() };
      return fallback;
    }
  });
  return { options: box.exports.default, template: descriptor.template.content };
}

function fixture(platform = 'MP_WEIXIN') {
  const values = {}, calls = [], toasts = [], modals = [], picks = [];
  const uni = {
    getStorageSync: key => values[key], setStorageSync: (key, val) => { values[key] = val; },
    showToast: v => toasts.push(v), showModal: v => modals.push(v),
    navigateTo: v => calls.push(['navigate', v.url]), reLaunch: v => calls.push(['relaunch', v.url]),
    chooseImage: v => picks.push(v)
  };
  const { options, template } = load('subpages/login/quickLogin.vue', uni, platform, { reset: () => calls.push(['reset']) });
  const page = { ...options.data(), $image: { upload: async () => { throw Error('unexpected upload'); } } };
  for (const [name, fn] of Object.entries(options.methods)) page[name] = fn.bind(page);
  page.$post = async (url, data) => { calls.push(['post', url, data]); return { code: 200, data: true }; };
  const login = (...args) => page.handlePhoneLoginSuccess({
    token: 'test-token', isNewUser: args.length ? args[0] : true,
    user: { userId: 91, phone: '13800000001', nickname: 'Original', avatarUrl: 'https://images.example.test/default.png', ...(args[1] ? { openid: 'wx-bound' } : {}) }
  });
  return { options, page, values, calls, toasts, modals, picks, login, template };
}

const uploadResult = { code: 200, success: true, data: { docId: 8, fileUrl: 'https://images.example.test/upload.png', storedFileName: 'upload.png', filePath: 'images/avatar/upload.png' } };

test('new WeChat users get optional profile setup after authenticated login; skip never uploads or saves', () => {
  const f = fixture(); f.login();
  assert.equal(f.page.showRegistrationProfile, true);
  assert.equal(f.values.token, 'Bearer test-token');
  assert.equal(f.modals.length, 0);
  f.page.chooseRegistrationWechatAvatar({ detail: { avatarUrl: 'wxfile://picked' } });
  assert.equal(f.page.registrationAvatarPreview, 'wxfile://picked');
  assert.equal(f.values.userInfo.avatarUrl, 'https://images.example.test/default.png');
  f.page.finishRegistrationProfile(); f.page.finishRegistrationProfile();
  assert.equal(f.calls.length, 0);
  assert.equal(f.modals.length, 1);
  f.modals[0].success({ confirm: false });
  assert.deepEqual(f.calls, [['reset'], ['relaunch', '/subpages/search/searchCenter?keyword=kept']]);
  assert.equal(f.values.userInfo.nickname, 'Original');
});

test('existing users and old backend responses bypass setup; bound users do not see a binding prompt', () => {
  for (const flag of [false, undefined]) {
    const f = fixture(); f.login(flag, true);
    assert.equal(f.page.showRegistrationProfile, false);
    assert.equal(f.modals.length, 0);
    assert.equal(f.calls[1][0], 'relaunch');
    assert.equal(f.values.userInfo.nickname, 'Original');
  }
});

test('App and H5 retain the previous login flow without the WeChat profile interface', () => {
  for (const platform of ['APP_PLUS', 'H5']) {
    const f = fixture(platform); f.login(true, true);
    assert.equal(f.page.showRegistrationProfile, undefined);
    assert.ok(!f.template.includes('registration-panel'));
    assert.equal(f.page.saveRegistrationProfile, undefined);
    assert.equal(f.calls[1][0], 'relaunch');
  }
});

test('album and camera selection are previews only; cancellation leaves the previous choice intact', () => {
  const f = fixture(); f.login();
  for (const source of ['album', 'camera']) {
    f.page.chooseRegistrationPhoto(source);
    assert.equal(f.picks.at(-1).sourceType[0], source);
    f.picks.at(-1).success({ tempFilePaths: ['local://' + source] });
    assert.equal(f.page.registrationAvatarPath, 'local://' + source);
    f.picks.at(-1).fail({ errMsg: 'chooseImage:fail cancel' });
    assert.equal(f.page.registrationAvatarPath, 'local://' + source);
  }
  assert.equal(f.calls.length, 0);
  assert.equal(f.toasts.length, 0);
});

test('saving takes the native nickname form value and uploads only once, then resumes binding', async () => {
  const f = fixture(); f.login(); let uploads = 0;
  f.page.setRegistrationAvatar('wxfile://picked');
  f.page.$image.upload = async (url, file, form, options) => {
    uploads++; assert.equal(url, '/local-file/upload/dto'); assert.equal(file, 'wxfile://picked');
    assert.equal(form.path, 'images/avatar'); assert.equal(options.header.Authorization, 'Bearer test-token');
    return uploadResult;
  };
  await f.page.saveRegistrationProfile({ detail: { value: { nickname: '  Native nickname  ' } } });
  assert.equal(uploads, 1);
  assert.equal(f.calls[0][1], '/user/profile');
  assert.equal(f.calls[0][2].nickname, 'Native nickname');
  assert.deepEqual(Object.keys(f.calls[0][2]), ['nickname']);
  assert.equal(f.values.userInfo.avatarUrl, uploadResult.data.fileUrl);
  assert.equal(f.values.userInfo.nickname, 'Native nickname');
  assert.equal(f.modals.length, 1);
  f.modals[0].success({ confirm: true });
  assert.equal(f.calls.at(-1)[1], '/subpages/account/bindWechat');
});

test('upload failure retains the draft; successful upload plus nickname failure retries without reupload', async () => {
  const f = fixture(); f.login(); f.page.setRegistrationAvatar('wxfile://picked');
  f.page.registrationNickname = 'New'; let uploads = 0;
  f.page.$image.upload = async () => { uploads++; return { code: 400, success: false, message: 'upload failed' }; };
  await f.page.saveRegistrationProfile();
  assert.equal(f.modals.length, 0);
  assert.equal(f.calls.length, 0);
  assert.equal(f.page.registrationAvatarPath, 'wxfile://picked');
  f.page.$image.upload = async () => { uploads++; return uploadResult; };
  f.page.$post = async () => ({ code: 400, success: false, message: 'nickname rejected' });
  await f.page.saveRegistrationProfile();
  assert.match(f.page.registrationError, /头像已保存/);
  assert.equal(f.values.userInfo.avatarUrl, uploadResult.data.fileUrl);
  assert.equal(f.values.userInfo.nickname, 'Original');
  f.page.$post = async () => ({ code: 200, data: true });
  await f.page.saveRegistrationProfile();
  assert.equal(uploads, 2);
  assert.equal(f.values.userInfo.nickname, 'New');
  assert.equal(f.modals.length, 1);
});

test('saving with no selected avatar or nickname retains defaults and issues no profile requests', async () => {
  const f = fixture(); f.login();
  await f.page.saveRegistrationProfile({ detail: { value: { nickname: ' ' } } });
  assert.equal(f.calls.length, 0); assert.equal(f.modals.length, 1);
  assert.equal(f.values.userInfo.nickname, 'Original');
});

test('repeated save, skip and image selection cannot interrupt an in-flight upload', async () => {
  const f = fixture(); f.login(); f.page.setRegistrationAvatar('wxfile://first');
  let resolve, uploads = 0;
  f.page.$image.upload = () => { uploads++; return new Promise(done => { resolve = done; }); };
  const pending = f.page.saveRegistrationProfile();
  await f.page.saveRegistrationProfile();
  f.page.finishRegistrationProfile(); f.page.setRegistrationAvatar('wxfile://second');
  assert.equal(uploads, 1); assert.equal(f.modals.length, 0);
  assert.equal(f.page.registrationAvatarPath, 'wxfile://first');
  resolve(uploadResult); await pending;
  assert.equal(f.modals.length, 1);
});

test('late responses after unload or account switch never overwrite another account or navigate', async () => {
  for (const mode of ['unload', 'account']) {
    const f = fixture(); f.login(); f.page.setRegistrationAvatar('wxfile://picked');
    let resolve; f.page.$image.upload = () => new Promise(done => { resolve = done; });
    const pending = f.page.saveRegistrationProfile();
    if (mode === 'unload') f.options.onUnload.call(f.page);
    else { f.values.id = 99; f.values.token = 'other-token'; f.values.userInfo = { nickname: 'Other' }; }
    resolve(uploadResult); await pending;
    assert.equal(f.modals.length, 0); assert.equal(f.calls.length, 0);
    assert.equal(f.values.userInfo.nickname, mode === 'unload' ? 'Original' : 'Other');
  }
});

test('phone login submits once and ignores a late login response after leaving the page', async () => {
  const f = fixture();
  Object.assign(f.page, { phone: '13800000001', code: '123456', agreed: true });
  let resolve, requests = 0;
  f.page.$post = () => { requests++; return new Promise(done => { resolve = done; }); };
  f.page.phoneLogin(); f.page.phoneLogin();
  assert.equal(requests, 1); assert.equal(f.page.phoneLoginPending, true);
  f.options.onUnload.call(f.page);
  resolve({ code: 200, data: { token: 'late', isNewUser: true, user: { userId: 91 } } });
  await new Promise(setImmediate);
  assert.equal(f.values.token, undefined);
  assert.equal(f.page.showRegistrationProfile, false);
  assert.equal(f.page.phoneLoginPending, false);
});

test('the screenshot nickname popup uses nickname type only for WeChat nickname, and saves native form values', async () => {
  for (const platform of ['MP_WEIXIN', 'APP_PLUS', 'H5']) {
    const { options, template } = load('subpages/shop/decorateShop/editShopInfo.vue', { showToast() {} }, platform);
    for (const key of ['nickname', 'phone', 'qq', 'overseas']) {
      assert.equal(options.computed.editInputType.call({ editKey: key }), platform === 'MP_WEIXIN' && key === 'nickname' ? 'nickname' : 'text');
    }
    assert.ok(template.includes('name="editValue"'));
    const page = { editKey: 'nickname', editProp: 'nickname', editValue: 'Stale model', showEditPopup: true, saveProfileContact: async () => {} };
    await options.methods.confirmEdit.call(page, { detail: { value: { editValue: ' Native value ' } } });
    assert.equal(page.nickname, 'Native value');
    page.showEditPopup = true;
    await options.methods.confirmEdit.call(page, { detail: { value: { editValue: ' ' } } });
    assert.equal(page.nickname, 'Native value');
    assert.equal(page.showEditPopup, true);
    Object.assign(page, { editKey: 'qq', editProp: 'qq' });
    await options.methods.confirmEdit.call(page, { detail: { value: { editValue: '12345' } } });
    assert.equal(page.qq, '12345');
    assert.equal(page.nickname, 'Native value');
  }
});
