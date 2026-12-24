const assert = require('assert');
const fs = require('fs');
const path = require('path');
const vm = require('vm');
const babel = require('@babel/core');
const compiler = require('vue-template-compiler');
const root = path.resolve(__dirname, '..');

function runModule(source, filename, resolve) {
  const code = babel.transformSync(source, {
    filename, configFile: false, babelrc: false,
    presets: [require.resolve('@babel/preset-env')], sourceType: 'module'
  }).code;
  const module = { exports: {} };
  vm.runInThisContext(`(function(require,module,exports){${code}\n})`, { filename })(resolve, module, module.exports);
  return module.exports;
}

const imageUrl = runModule(fs.readFileSync(path.join(root, 'utils/imageUrl.js'), 'utf8'), path.join(root, 'utils/imageUrl.js'), require);
const filename = path.join(root, 'components/DynamicList/DynamicList.vue');
const descriptor = compiler.parseComponent(fs.readFileSync(filename, 'utf8'));
const component = runModule(descriptor.script.content, filename, request => {
  if (request === '@/utils/imageUrl.js') return imageUrl;
  if (request === '@/utils/BaseUrl') return { uploadUrl: 'http://localhost:9999/api/files/' };
  if (request === '@/utils/validate.js') return { parseSpec: value => Array.isArray(value) ? value : (value ? JSON.parse(value) : []) };
  return {};
}).default;

function context() {
  return Object.assign({}, component.methods, {
    uploadsrc: 'http://localhost:9999/api/files/',
    failedDynamicImageKeys: {}, fallbackDynamicMediaKeys: {}, loadedDynamicMediaKeys: {},
    getDynamicItemKey: item => String(item.id),
    getSafeMediaStateKey: value => value,
    $set: (target, key, value) => { target[key] = value; },
    $delete: (target, key) => { delete target[key]; }
  });
}

let failures = 0;
let count = 0;
function test(name, run) {
  count += 1;
  try { run(); console.log(`ok - ${name}`); }
  catch (error) { failures += 1; console.error(`not ok - ${name}: ${error.message}`); }
}

test('动态视频优先使用接口明确封面', () => {
  const ctx = context();
  const cover = 'https://example.test/cover.jpg?token=test';
  const list = ctx.praseImageListToObjList([{ fileUrl: 'https://example.test/movie.mp4', fileType: 'video', coverUrl: cover }]);
  assert.strictEqual(ctx.getDynamicMediaSource(list[0]), cover);
});

test('动态未知视频无封面时不向image传入视频地址', () => {
  const ctx = context();
  const list = ctx.praseImageListToObjList(['https://example.test/movie.mp4']);
  assert.strictEqual(ctx.getDynamicMediaSource(list[0]), '');
  assert.strictEqual(ctx.shouldLoadDynamicMedia({ id: 1 }, list[0], 0), false);
});

test('动态视频与图片类型不受片段和封面参数影响', () => {
  const ctx = context();
  const list = ctx.praseImageListToObjList(['https://example.test/a.jpg#preview', 'https://example.test/a.m3u8?poster=a.jpg']);
  assert.strictEqual(list[0].fileType, 'image');
  assert.strictEqual(list[1].fileType, 'video');
  assert.strictEqual(ctx.isImage(list[0].fileUrl), true);
});

test('动态使用服务端已经返回的缩略图 不重复拼接或忽略', () => {
  const ctx = context();
  const thumb = 'https://example.test/thumb.jpg?token=test';
  const item = { id: 1, imageList: ['https://example.test/original.jpg'], imageListThumbnail: [thumb] };
  const media = ctx.getDynamicMediaItems(item)[0];
  assert.strictEqual(ctx.getDynamicMediaUrlPair(media).thumbUrl, thumb);
});

test('动态缩略图失败只回原图一次 再失败显示占位', () => {
  const ctx = context();
  const item = { id: 1 };
  const media = { fileType: 'image', fileUrl: 'https://example.test/original.jpg', thumbUrl: 'https://example.test/thumb.jpg' };
  assert.strictEqual(ctx.getDynamicMediaRemoteUrl(item, media, 0), media.thumbUrl);
  ctx.handleDynamicMediaLoadError(item, media, 0);
  assert.strictEqual(ctx.getDynamicMediaRemoteUrl(item, media, 0), media.fileUrl);
  ctx.handleDynamicMediaLoadError(item, media, 0);
  assert.strictEqual(ctx.shouldLoadDynamicMedia(item, media, 0), false);
});

test('用户重试清理失败和已加载状态 重新请求缩略图', () => {
  const ctx = context();
  const item = { id: 1 };
  const media = { fileType: 'image', fileUrl: 'https://example.test/a.jpg' };
  const key = ctx.getDynamicMediaKey(item, media, 0);
  ctx.failedDynamicImageKeys[key] = true;
  ctx.fallbackDynamicMediaKeys[key] = true;
  ctx.loadedDynamicMediaKeys[key] = true;
  ctx.retryDynamicMedia(item, media, 0);
  assert.strictEqual(ctx.shouldLoadDynamicMedia(item, media, 0), true);
  assert.strictEqual(!!ctx.loadedDynamicMediaKeys[key], false);
  assert.strictEqual(!!ctx.fallbackDynamicMediaKeys[key], false);
});

test('视频截图路径仍为mp4时保留服务端处理好的封面', () => {
  const ctx = context();
  const thumb = 'https://example.test/movie.mp4?x-oss-process=video/snapshot,t_1000,w_180,h_0,f_jpg&token=test';
  const item = { id: 1, imageList: ['https://example.test/movie.mp4?token=original'], imageListThumbnail: [thumb] };
  const media = ctx.getDynamicMediaItems(item)[0];
  assert.strictEqual(ctx.getDynamicMediaSource(media), thumb);
});

test('服务端明确返回的截图优先于根据源站推导的封面', () => {
  const ctx = context();
  const source = 'https://test.cos.ap-shanghai.myqcloud.com/movie.mp4';
  const thumb = 'https://example.test/cover.jpg';
  const item = { id: 1, imageList: [source], imageListThumbnail: [thumb] };
  assert.strictEqual(ctx.getDynamicMediaSource(ctx.getDynamicMediaItems(item)[0]), thumb);
});

console.log(`动态媒体测试 ${count - failures}/${count} 通过`);
if (failures) process.exitCode = 1;
