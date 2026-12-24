const assert = require('assert');
const fs = require('fs');
const path = require('path');
const vm = require('vm');
const { test } = require('node:test');
const babel = require('@babel/core');

function createClient() {
  const requests = [];
  const uni = {
    getStorageSync() { return ''; }, showLoading() {}, hideLoading() {}, addInterceptor() {}, $on() {}, $off() {},
    uploadFile(options) {
      requests.push(options);
      options.success({ statusCode: 200, data: JSON.stringify({ code: 200, success: true, data: [{ docId: 1, filePath: 'images/avatar/example.jpg' }] }) });
    }
  };
  const filename = path.resolve(__dirname, '../utils/http.js');
  const code = babel.transformSync(fs.readFileSync(filename, 'utf8'), { filename, configFile: false, babelrc: false,
    plugins: [require.resolve('@babel/plugin-transform-modules-commonjs')] }).code;
  const module = { exports: {} };
  vm.runInNewContext(`(function(require,module,exports){${code}\n})`, {
    uni, console: { log() {}, warn() {}, error() {} }, setTimeout, clearTimeout
  })((request) => {
    if (request.includes('BaseUrl')) return { __esModule: true, default: 'http://127.0.0.1:9999/api' };
    if (request.includes('env')) return { __esModule: true, default: { timeout: 60000 } };
    if (request.includes('imageSearch')) return { isImageSearchLoadingActive: () => false };
    return {};
  }, module, module.exports);
  return { client: module.exports, requests };
}

test('规格图片默认sourceType为空时，实际上传表单省略该字段', async () => {
  const { client, requests } = createClient();
  const form = { path: 'images/avatar', sourceType: null, createVideoCover: false };
  const result = await client.image.uploadMultiple('/local-file/upload/batch', ['/temporary/spec.png'], form, { showLoading: false, continueOnError: true });
  assert.strictEqual(result.data[0].success, true);
  assert.strictEqual(requests[0].name, 'files');
  assert.strictEqual(requests[0].url, 'http://127.0.0.1:9999/api/local-file/upload/batch');
  assert.strictEqual(Object.prototype.hasOwnProperty.call(requests[0].formData, 'sourceType'), false);
  assert.strictEqual(requests[0].formData.createVideoCover, false);
  assert.strictEqual(form.sourceType, null);
});

test('multipart仅省略null和undefined，保留0、false、空字符串和合法来源类型', async () => {
  const { client, requests } = createClient();
  const form = { sourceType: 3, zero: 0, flag: false, empty: '', absent: undefined, unset: null };
  await client.upload('/local-file/upload/batch', '/temporary/a.jpg', 'files', form, { showLoading: false });
  const sent = requests[0].formData;
  assert.deepStrictEqual(JSON.parse(JSON.stringify(sent)), { sourceType: 3, zero: 0, flag: false, empty: '' });
  assert.strictEqual(Object.prototype.hasOwnProperty.call(sent, 'absent'), false);
  assert.strictEqual(Object.prototype.hasOwnProperty.call(form, 'absent'), true);
  assert.notStrictEqual(sent, form);
});

test('多张规格图每个请求都省略空参数，继续携带正确的文件字段和路径', async () => {
  const { client, requests } = createClient();
  await client.image.uploadMultiple('/local-file/upload/batch', ['/temporary/a.png', '/temporary/b.png'],
    { path: 'images/avatar', sourceType: undefined }, { showLoading: false });
  assert.strictEqual(requests.length, 2);
  requests.forEach((request, index) => {
    assert.strictEqual(request.name, 'files');
    assert.strictEqual(request.filePath, ['/temporary/a.png', '/temporary/b.png'][index]);
    assert.strictEqual(request.formData.path, 'images/avatar');
    assert.strictEqual(Object.prototype.hasOwnProperty.call(request.formData, 'sourceType'), false);
  });
});

test('未提供表单或提供空表单时保留正常单文件上传', async () => {
  const { client, requests } = createClient();
  await client.upload('/local-file/upload', '/temporary/a.png', 'file', undefined, { showLoading: false });
  await client.upload('/local-file/upload', '/temporary/b.png', 'file', null, { showLoading: false });
  requests.forEach(request => {
    assert.strictEqual(request.name, 'file');
    assert.deepStrictEqual(JSON.parse(JSON.stringify(request.formData)), {});
  });
});
