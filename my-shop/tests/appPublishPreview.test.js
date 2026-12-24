const { test } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('fs');
const path = require('path');
const vm = require('vm');
const cp = require('child_process');
const babel = require('@babel/core');
const Vue = require('vue');
const compiler = require('vue-template-compiler');
const preprocess = require('@dcloudio/vue-cli-plugin-uni/packages/webpack-preprocess-loader/preprocess/lib/preprocess');
const contexts = require('@dcloudio/uni-cli-shared/lib/preprocess');
const root = path.resolve(__dirname, '..');
const uploaderPath = 'subpages/shop/addProduct/components/CustomUploader/CustomUploader.vue';
const helperPath = 'utils/appPublishPreview.js';
const read = file => fs.readFileSync(path.join(root, file), 'utf8');
function platformSource(source, platform) {
  const flags = contexts(platform, ['app-plus', 'h5', 'mp-weixin']).vueContext;
  return preprocess.preprocess(preprocess.preprocess(source, flags, { type: 'html' }), flags, { type: 'js' });
}
function environment(patch = {}) {
  const timers = new Map(), deleted = [], compressed = [];
  let next = 0;
  const uni = {
    getImageInfo(o) { o.success({ width: 4000, height: 3000 }); },
    compressImage(o) { compressed.push(o); o.success({ tempFilePath: 'file:///tmp/thumb.jpg' }); },
    getVideoInfo(o) { o.success({ thumbTempFilePath: 'file:///tmp/video.jpg' }); },
    showToast() {}, ...patch
  };
  const env = { uni, console, URL, setTimeout(fn, delay) { timers.set(++next, { fn, delay }); return next; },
    clearTimeout(id) { timers.delete(id); }, plus: { io: { resolveLocalFileSystemURL(file, success) {
      success({ remove(ok) { deleted.push(file); ok(); } });
    } } } };
  function load(source, file) {
    const code = babel.transformSync(source, { filename: path.join(root, file), configFile: false, babelrc: false,
      plugins: [require.resolve('@babel/plugin-transform-modules-commonjs')] }).code;
    const module = { exports: {} };
    vm.runInNewContext(`(function(require,module,exports){${code}\n})`, env)(name => {
      if (name.includes('appPublishPreview')) return helper;
      if (name.includes('BaseUrl')) return { uploadUrl: 'https://media.example.test/api/files/' };
      if (name.includes('imageUrl')) return load(read('utils/imageUrl.js'), 'utils/imageUrl.js');
      if (name.includes('imageCompress')) return { compressImageForUpload: async value => value };
      if (name.includes('photoPermission')) return {};
      throw new Error('Unexpected dependency: ' + name);
    }, module, module.exports);
    return module.exports;
  }
  const helper = load(platformSource(read(helperPath), 'app-plus'), helperPath);
  const ready = [];
  const queue = helper.createAppPublishPreviewQueue((job, preview) => ready.push({ job, preview }));
  function uploader() {
    const descriptor = compiler.parseComponent(platformSource(read(uploaderPath), 'app-plus'));
    const options = load(descriptor.script.content, uploaderPath).default;
    return new Vue({ ...options, propsData: { existingImages: [], silentUpload: true } });
  }
  return { ...env, helper, queue, ready, deleted, compressed, timers, uploader,
    fire(delay) { const entry = [...timers].find(([, timer]) => timer.delay === delay); assert.ok(entry, 'scheduled timer');
      timers.delete(entry[0]); entry[1].fn(); } };
}
const image = (uuid = 'image') => ({ uuid, localPath: 'file:///storage/photo.jpg', fileType: 'image' });
const video = () => ({ uuid: 'video', localPath: '_doc/gallery/movie.mp4', fileType: 'video' });
async function settle() { for (let i = 0; i < 20; i++) await Promise.resolve(); await Vue.nextTick(); }

test('App 图片按长边400px等比生成预览，源文件不变，小图不放大', async () => {
  const e = environment(), file = image();
  e.queue.enqueue(file); await settle();
  assert.equal(e.compressed[0].width, '400px'); assert.equal(e.compressed[0].height, '300px');
  assert.equal(e.compressed[0].quality, 78); assert.equal(e.compressed[0].src, file.localPath);
  assert.equal(e.ready[0].preview, 'file:///tmp/thumb.jpg'); assert.equal(file.localPath, 'file:///storage/photo.jpg');
  e.queue.dispose(); assert.deepEqual(e.deleted, ['file:///tmp/thumb.jpg']);
  const small = environment({ getImageInfo: o => o.success({ width: 300, height: 200 }) });
  small.queue.enqueue(image()); await settle();
  assert.equal(small.compressed.length, 0); small.queue.dispose(); assert.deepEqual(small.deleted, []);
});

test('多张大图逐张处理；视频直接取本地封面，不进入图片压缩', async () => {
  const pending = [];
  const e = environment({ compressImage: o => pending.push(o) });
  e.queue.enqueue(image('one')); e.queue.enqueue(image('two')); await settle();
  assert.equal(pending.length, 1);
  pending[0].success({ tempFilePath: 'file:///tmp/one.jpg' }); await settle(); assert.equal(pending.length, 2);
  pending[1].success({ tempFilePath: 'file:///tmp/two.jpg' }); await settle(); e.queue.dispose();
  const v = environment(); v.queue.enqueue(video()); await settle();
  assert.equal(v.ready[0].preview, 'file:///tmp/video.jpg'); assert.equal(v.compressed.length, 0); v.queue.dispose();
});

test('旧App没有视频封面能力或压缩失败时正常降级，不阻塞后续任务', async () => {
  const e = environment({ getVideoInfo: o => o.success({ width: 100 }), compressImage: o => o.fail({}) });
  e.queue.enqueue(video()); e.queue.enqueue(image()); await settle();
  assert.deepEqual(e.ready.map(x => x.preview), ['', '']); e.queue.dispose();
});

test('原生回调超时继续下一项，迟到结果不回写并清理临时图', async () => {
  let callback;
  const e = environment({ getVideoInfo: o => callback = o });
  e.queue.enqueue(video()); e.queue.enqueue(image());
  e.fire(5000); await settle();
  assert.equal(e.ready.length, 2); assert.equal(e.ready[0].preview, '');
  callback.success({ thumbTempFilePath: 'file:///tmp/late.jpg' });
  assert.ok(e.deleted.includes('file:///tmp/late.jpg')); e.queue.dispose();
});

test('隐藏暂停，返回可恢复；销毁后迟到回调不能修改界面或删除原文件', async () => {
  const pending = [];
  const e = environment({ getVideoInfo: o => pending.push(o) });
  e.queue.enqueue(video()); e.queue.pause(); await settle();
  pending[0].success({ thumbTempFilePath: 'file:///tmp/hidden.jpg' });
  assert.equal(e.ready.length, 0); assert.ok(e.deleted.includes('file:///tmp/hidden.jpg'));
  e.queue.resume(); e.queue.enqueue(video()); await settle(); assert.equal(pending.length, 2);
  e.queue.dispose(); pending[1].success({ thumbTempFilePath: '_doc/gallery/movie.mp4' }); await settle();
  assert.equal(e.ready.length, 0); assert.ok(!e.deleted.includes('_doc/gallery/movie.mp4')); assert.equal(e.timers.size, 0);
});

test('删除文件会取消其预览，GIF保持原文件', async () => {
  let callback;
  const e = environment({ getVideoInfo: o => callback = o }); e.queue.enqueue(video()); e.queue.remove('video');
  callback.success({ thumbTempFilePath: 'file:///tmp/deleted.jpg' }); await settle();
  assert.equal(e.ready.length, 0); assert.ok(e.deleted.includes('file:///tmp/deleted.jpg'));
  e.queue.enqueue({ uuid: 'gif', fileType: 'image', localPath: 'file:///storage/a.gif' }); await settle();
  assert.equal(e.ready[0].preview, 'file:///storage/a.gif'); e.queue.dispose();
  assert.ok(!e.deleted.includes('file:///storage/a.gif'));
});

test('App缩略图用于格子，点击大图及实际上传仍用原文件，服务端回写不覆盖本地预览', async () => {
  const e = environment(), u = e.uploader(); let sent;
  u.$image = { uploadMultiple: async (url, files) => { sent = files; return { data: files.map(() => ({
    success: true, data: { code: 200, data: [{ docId: 1, filePath: 'images/full.jpg' }] }
  })) }; } };
  await u.uploadFiles(['file:///storage/photo.jpg'], [{ fileType: 'image' }]); await settle();
  const file = u.selectedFiles[0];
  assert.equal(u.getThumbnailUrl(file), 'file:///tmp/thumb.jpg');
  assert.equal(u.getPreviewUrl(file), 'file:///storage/photo.jpg');
  assert.equal(sent[0], 'file:///storage/photo.jpg'); assert.equal(file.filePath, 'images/full.jpg');
  u.$destroy();
});

test('视频本地预览字段不写入提交封面字段，也不创建或播放视频', async () => {
  const e = environment(), u = e.uploader();
  u.selectedFiles = [{ ...video(), filePath: 'videos/movie.mp4', thumbUrl: 'https://media.example.test/movie.jpeg' }];
  u.startAppPreviewTasks(); await settle();
  assert.equal(u.getThumbnailUrl(u.selectedFiles[0]), 'file:///tmp/video.jpg');
  assert.equal(u.selectedFiles[0].thumbUrl, 'https://media.example.test/movie.jpeg');
  assert.equal(u.isPreviewing, false); assert.equal(u.getVideoPlaybackUrl(u.selectedFiles[0]), '_doc/gallery/movie.mp4');
  u.$destroy();
});

test('缩略图失败切回原图或服务端图；远程编辑回显优先使用现成缩略图', () => {
  const e = environment(), u = e.uploader();
  const file = { ...image(), _appPreviewUrl: 'file:///tmp/broken.jpg', serverUrl: 'https://media.example.test/full.jpg' };
  u.selectedFiles = [file];
  u.handleAppThumbnailError(file); assert.equal(u.getThumbnailUrl(file), file.localPath);
  u.handleAppThumbnailError(file); assert.equal(u.getThumbnailUrl(file), file.serverUrl);
  const edit = { uuid: 'edit', fileType: 'image', filePath: 'images/full.jpg', thumbUrl: 'https://media.example.test/small.jpg' };
  assert.equal(u.getThumbnailUrl(edit), edit.thumbUrl); u.$destroy();
});

test('封面404仅重试三次，隐藏清理定时器，返回可继续兜底', async () => {
  const e = environment(), u = e.uploader();
  const file = { uuid: 'remote', fileType: 'video', filePath: 'videos/movie.mp4', thumbUrl: 'https://media.example.test/movie.jpeg' };
  u.selectedFiles = [file];
  for (let i = 0; i < 8; i++) { u.handleAppThumbnailError(file); await settle(); }
  assert.equal(file._appPosterTries, 1); e.fire(1500); await settle();
  u.handleAppThumbnailError(file); e.fire(3000); await settle();
  u.handleAppThumbnailError(file); e.fire(6000); await settle();
  u.handleAppThumbnailError(file); assert.equal(file._appPosterTries, 3); assert.equal(e.timers.size, 0);
  const second = { ...file, uuid: 'remote2', _appPosterTries: 0, _appPosterUrl: '' };
  u.selectedFiles.push(second); u.handleAppThumbnailError(second); assert.ok(e.timers.size > 0);
  u.stopAppPreviewTasks(); assert.equal(e.timers.size, 0); u.resumeAppPreviewTasks();
  assert.ok(e.timers.size > 0); u.$destroy(); assert.equal(e.timers.size, 0);
});

test('小程序和H5的编译后逻辑/模板保持原样，播放器在App各端保持不变', () => {
  const ast = source => babel.transformSync(source, { configFile: false, babelrc: false, ast: false,
    generatorOpts: { comments: false, compact: true } }).code;
  for (const file of [uploaderPath, 'subpages/shop/addProduct/addProduct.vue']) {
    const before = cp.execFileSync('git', ['show', 'HEAD:' + file], { cwd: root, encoding: 'utf8' });
    for (const platform of ['mp-weixin', 'h5']) {
      const previous = compiler.parseComponent(platformSource(before, platform));
      const next = compiler.parseComponent(platformSource(read(file), platform));
      assert.equal(ast(next.script.content), ast(previous.script.content), platform + ' script');
      assert.equal(next.template.content.replace(/\s+/g, ' ').trim(), previous.template.content.replace(/\s+/g, ' ').trim(), platform + ' template');
    }
    const videoTags = source => platformSource(source, 'app-plus').match(/<video\b[^>]*>/g);
    assert.deepEqual(videoTags(read(file)), videoTags(before));
  }
});
