const assert = require('assert');
const fs = require('fs');
const path = require('path');
const vm = require('vm');
const { test } = require('node:test');
const Vue = require('vue');
const babel = require('@babel/core');
const compiler = require('vue-template-compiler');

const root = path.resolve(__dirname, '..');
const file = path.join(root, 'subpages/shop/transferProduct/components/CustomUploader/CustomUploader.vue');
const source = fs.readFileSync(file, 'utf8');
const descriptor = compiler.parseComponent(source);
const plain = value => JSON.parse(JSON.stringify(value));
function loadScript(text, filename, uni) {
  const code = babel.transformSync(text, { filename, configFile: false, babelrc: false,
    plugins: [require.resolve('@babel/plugin-transform-modules-commonjs')] }).code;
  const module = { exports: {} };
  vm.runInNewContext(`(function(require,module,exports){${code}\n})`, {
    uni, URL, Date, console: { log() {}, error() {}, warn() {} },
    setTimeout() { return 1; }, clearTimeout() {}
  })((name) => {
    if (name.includes('imageUrl')) return loadScript(fs.readFileSync(path.join(root, 'utils/imageUrl.js'), 'utf8'), 'imageUrl.js', uni);
    if (name.includes('BaseUrl')) return { uploadUrl: 'https://upload.example.test/api/files/' };
    if (name.includes('imageCompress')) return { compressImageForUpload: async value => value };
    if (name.includes('photoPermission')) return { guardLimitedPhotoAccess() {} };
    throw new Error(`测试未定义依赖: ${name}`);
  }, module, module.exports);
  return module.exports;
}
function createUploader(props = {}, uniPatch = {}) {
  const events = [];
  const uni = { showToast() {}, ...uniPatch };
  const component = loadScript(descriptor.script.content, file, uni).default;
  const instance = new Vue({ ...component, propsData: { existingImages: [], ...props } });
  for (const name of ['success', 'remove', 'delete', 'error']) instance.$on(name, (...args) => events.push({ name, args: plain(args) }));
  return { instance, events };
}
const originalVideo = () => ({ docId: '9007199254741001', filePath: '/video/source.mp4',
  url: 'https://media.example.test/source.mp4?token=example', fileType: 'video',
  coverUrl: 'https://media.example.test/cover.jpg?token=example', thumbUrl: 'https://media.example.test/thumb.jpg?token=example' });
const uploadResult = (id, name) => ({ success: true, data: { code: 200, data: {
  docId: id, filePath: `/video/${name}.mp4`, coverUrl: `/images/${name}.jpg`
} } });
function renderNodes(instance) {
  const compiled = compiler.compileToFunctions(descriptor.template.content);
  instance.$options.render = compiled.render;
  instance.$options.staticRenderFns = compiled.staticRenderFns;
  const nodes = [];
  function visit(node) { nodes.push(node); (node.children || []).forEach(visit); }
  visit(instance._render());
  return nodes;
}
function imageError(instance, file, kind, extra = {}) {
  return { currentTarget: { dataset: { uuid: file.uuid, index: instance.getFiles().indexOf(file),
    source: instance.getImagePreviewUrl(file, kind), attempt: instance.getImagePreviewState(file, kind).attempt, ...extra } } };
}
function savedReference(file) {
  return plain({ filePath: file.filePath, url: file.url, docId: file.docId,
    referenceCoverUrl: file.referenceCoverUrl, coverUrl: file.coverUrl });
}

test('混合媒体按钮明确提示图片/视频，图片组件保留原文案和图片分支', async () => {
  const mixed = createUploader({ enableVideo: true }).instance;
  const image = createUploader().instance;
  assert.strictEqual(mixed.chooseButtonText, '选择图片/视频');
  assert.strictEqual(image.chooseButtonText, '选择图片');
  const calls = [];
  mixed.triggerChooseMedia = async () => calls.push('media');
  image.triggerChooseImage = async () => calls.push('image');
  await mixed.handleChoose(); await image.handleChoose();
  assert.deepStrictEqual(calls, ['media', 'image']);
  const compiled = compiler.compileToFunctions(descriptor.template.content);
  function labels(component) {
    component.$options.render = compiled.render;
    component.$options.staticRenderFns = compiled.staticRenderFns;
    const text = [];
    function visit(node) { if (node.text) text.push(node.text.trim()); (node.children || []).forEach(visit); }
    visit(component._render());
    return text;
  }
  assert.ok(labels(mixed).includes('选择图片/视频'));
  assert.ok(labels(image).includes('选择图片'));
});
test('启用视频后真实选择方法携带混选参数并保留视频类型进入上传', async () => {
  let options;
  const { instance } = createUploader({ enableVideo: true }, { chooseMedia(value) {
    options = value;
    value.success({ tempFiles: [{ tempFilePath: '/temporary/new.mp4', fileType: 'video', thumbTempFilePath: '/temporary/cover.jpg' }] });
  } });
  let chosen;
  instance.uploadFiles = async (files, meta) => { chosen = { files, meta }; };
  await instance.handleChoose();
  assert.deepStrictEqual(plain(options.mediaType), ['image', 'video']);
  assert.strictEqual(chosen.files[0], '/temporary/new.mp4');
  assert.strictEqual(chosen.meta[0].fileType, 'video');
});
test('初始媒体回填不向父回传更改，保留封面、原路径、文档ID和类型；外部空数组清空', async () => {
  const { instance, events } = createUploader({ existingImages: [originalVideo()] });
  await Vue.nextTick();
  const row = instance.getFiles()[0];
  assert.strictEqual(row.coverUrl, originalVideo().coverUrl);
  assert.strictEqual(row.docId, originalVideo().docId);
  assert.strictEqual(row.filePath, originalVideo().filePath);
  assert.strictEqual(row.fileType, 'video');
  assert.strictEqual(events.filter(event => event.name === 'success').length, 0);
  instance.existingImages = [];
  await Vue.nextTick();
  assert.strictEqual(instance.getFiles().length, 0);
  assert.strictEqual(events.filter(event => event.name === 'success').length, 0);
});
test('视频封面失败只回退缩略图，不修改原视频及其文档引用', () => {
  const { instance } = createUploader({ existingImages: [originalVideo()] });
  const before = plain(instance.getFiles()[0]);
  instance.handleThumbnailLoadError({ currentTarget: { dataset: { index: 0 } } });
  const after = instance.getFiles()[0];
  assert.strictEqual(after.thumbUrl, '/static/default_video_cover.jpg');
  assert.strictEqual(after.url, before.url);
  assert.strictEqual(after.filePath, before.filePath);
  assert.strictEqual(after.docId, before.docId);
});
test('排序及删除向父回传已完成媒体的完整顺序，删空必须发送空数组', async () => {
  const { instance, events } = createUploader({ existingImages: [originalVideo(), { docId: '2', filePath: '/images/two.jpg', fileType: 'image' }] });
  await Vue.nextTick(); events.length = 0;
  instance.moveElementToIndex(0, 1);
  await Vue.nextTick();
  const ordered = events.filter(event => event.name === 'success').at(-1);
  assert.deepStrictEqual(ordered.args[0].map(item => item.docId), ['2', originalVideo().docId]);
  assert.strictEqual(ordered.args[0][1].filePath, originalVideo().filePath);
  instance.removeFile(1); instance.removeFile(0);
  await Vue.nextTick();
  assert.deepStrictEqual(events.filter(event => event.name === 'success').at(-1).args[0], []);
});
test('上传中重排或删除既有项，结果仍按原媒体身份对应；success包含保留的旧项', async () => {
  const { instance, events } = createUploader({ existingImages: [originalVideo()] });
  await Vue.nextTick(); events.length = 0;
  let finish;
  instance.$image = { uploadMultiple() { return new Promise(resolve => { finish = resolve; }); } };
  const uploading = instance.uploadFiles(['/temporary/a.mp4', '/temporary/b.mp4'], [{ fileType: 'video' }, { fileType: 'video' }]);
  for (let i = 0; i < 10 && !finish; i++) await Promise.resolve();
  const originalRow = instance.getFiles()[0];
  instance.moveElementToIndex(2, 1);
  finish({ data: [uploadResult('101', 'a'), uploadResult('102', 'b')] });
  await uploading; await Vue.nextTick();
  assert.deepStrictEqual(instance.getFiles().map(item => item.docId), [originalVideo().docId, '102', '101']);
  assert.strictEqual(originalRow.filePath, originalVideo().filePath);
  const completed = events.filter(event => event.name === 'success').at(-1).args[0];
  assert.deepStrictEqual(completed.map(item => item.docId), [originalVideo().docId, '102', '101']);
  assert.ok(completed.every(item => !item.pendingUpload && !item.failed));
});
test('失败媒体保留失败标志供保存门禁检查，成功回填不能清掉它或把原视频变封面', async () => {
  const { instance, events } = createUploader({ existingImages: [originalVideo()] });
  await Vue.nextTick(); events.length = 0;
  instance.$on('success', files => { instance.existingImages = plain(files); });
  instance.$image = { async uploadMultiple() { return { data: [{ success: false, error: { message: 'fixture failure' } }, uploadResult('102', 'b')] }; } };
  await instance.uploadFiles(['/temporary/a.mp4', '/temporary/b.mp4'], [{ fileType: 'video' }, { fileType: 'video' }]);
  await Vue.nextTick();
  assert.strictEqual(instance.getFiles().length, 3);
  const failed = instance.getFiles().find(item => item.failed);
  assert.ok(failed && failed.pendingUpload === false);
  assert.strictEqual(instance.getFiles()[0].filePath, originalVideo().filePath);
  const completed = events.filter(event => event.name === 'success').at(-1).args[0];
  assert.deepStrictEqual(completed.map(item => item.docId), [originalVideo().docId, '102']);
  assert.strictEqual(completed[1].filePath, '/video/b.mp4');
  assert.notStrictEqual(completed[1].url, completed[1].coverUrl);
});
test('上传期间删除旧项不会把新文档ID写到其他位置，已删除原项保持原引用', async () => {
  const { instance, events } = createUploader({ existingImages: [originalVideo()] });
  await Vue.nextTick();
  const old = instance.getFiles()[0];
  let finish;
  instance.$image = { uploadMultiple() { return new Promise(resolve => { finish = resolve; }); } };
  const uploading = instance.uploadFiles(['/temporary/new.mp4'], [{ fileType: 'video' }]);
  for (let i = 0; i < 10 && !finish; i++) await Promise.resolve();
  instance.removeFile(0);
  finish({ data: [uploadResult('103', 'new')] });
  await uploading; await Vue.nextTick();
  assert.strictEqual(instance.getFiles()[0].docId, '103');
  assert.strictEqual(instance.getFiles()[0].filePath, '/video/new.mp4');
  assert.strictEqual(old.docId, originalVideo().docId);
  assert.strictEqual(old.filePath, originalVideo().filePath);
  assert.deepStrictEqual(events.filter(event => event.name === 'success').at(-1).args[0].map(item => item.docId), ['103']);
});
test('整批上传异常保留失败卡片和原资源，pending项从不作为success发给父组件', async () => {
  const { instance, events } = createUploader({ existingImages: [originalVideo()] });
  await Vue.nextTick(); events.length = 0;
  instance.$on('success', files => { instance.existingImages = plain(files); });
  instance.$image = { async uploadMultiple() { throw new Error('fixture network failure'); } };
  await instance.uploadFiles(['/temporary/new.mp4'], [{ fileType: 'video', thumbTempFilePath: '/temporary/new-cover.jpg' }]);
  await Vue.nextTick();
  assert.strictEqual(instance.getFiles().length, 2);
  assert.strictEqual(instance.getFiles()[1].failed, true);
  assert.strictEqual(instance.getFiles()[1].pendingUpload, false);
  assert.strictEqual(instance.getFiles()[1].url, '/temporary/new.mp4');
  for (const event of events.filter(event => event.name === 'success')) {
    assert.deepStrictEqual(event.args[0].map(item => item.docId), [originalVideo().docId]);
  }
});
test('排序后的迟到封面错误按媒体UUID回退，不会误伤新位置的其他视频', () => {
  const second = { ...originalVideo(), docId: '2', filePath: '/video/two.mp4', url: 'https://media.example.test/two.mp4' };
  const { instance } = createUploader({ existingImages: [originalVideo(), second] });
  const first = instance.getFiles()[0];
  instance.moveElementToIndex(0, 1);
  instance.handleThumbnailLoadError({ currentTarget: { dataset: { index: 0, uuid: first.uuid } } });
  assert.strictEqual(instance.getFiles()[0].thumbUrl, second.thumbUrl);
  assert.strictEqual(instance.getFiles()[1].thumbUrl, '/static/default_video_cover.jpg');
  assert.strictEqual(instance.getFiles()[1].filePath, originalVideo().filePath);
});
test('视频上传成功但服务端无封面时，本地临时缩略图只预览而不成为持久化引用', async () => {
  const { instance, events } = createUploader();
  instance.$image = { async uploadMultiple() { return { data: [{ success: true, data: { code: 200, data: {
    docId: '104', filePath: '/video/no-cover.mp4'
  } } }] }; } };
  const temporaryThumb = 'wxfile://temporary-thumb.jpg';
  await instance.uploadFiles(['/temporary/no-cover.mp4'], [{ fileType: 'video', thumbTempFilePath: temporaryThumb }]);
  await Vue.nextTick();
  const row = instance.getFiles()[0];
  assert.strictEqual(row.thumbUrl, temporaryThumb);
  assert.strictEqual(row.referenceCoverUrl, '');
  assert.strictEqual(row.coverUrl, '');
  assert.strictEqual(events.filter(event => event.name === 'success').at(-1).args[0][0].referenceCoverUrl, '');
  instance.handleThumbnailLoadError({ currentTarget: { dataset: { index: 0, uuid: row.uuid } } });
  assert.strictEqual(row.referenceCoverUrl, '');
  assert.strictEqual(row.filePath, '/video/no-cover.mp4');
  const normalized = instance.normalizeExistingMedia({ ...row, referenceCoverUrl: '', referenceCoverExpanded: true });
  assert.strictEqual(normalized.referenceCoverUrl, '');
  assert.strictEqual(normalized.referenceCoverExpanded, true);
});
test('新上传同时返回相对路径和存储绝对地址时保存绝对引用，原媒体引用保持不变', async () => {
  const { instance, events } = createUploader({ existingImages: [originalVideo()] });
  await Vue.nextTick();
  const existing = plain(instance.getFiles()[0]);
  const storageUrl = 'https://storage.example.test/api/files/images/new.jpg';
  instance.$image = { async uploadMultiple() { return { data: [{ success: true, data: { code: 200, data: {
    docId: '105', filePath: 'images/new.jpg', fileUrl: storageUrl
  } } }] }; } };
  await instance.uploadFiles(['/temporary/new.jpg'], [{ fileType: 'image' }]);
  await Vue.nextTick();
  assert.strictEqual(instance.getFiles()[1].filePath, storageUrl);
  assert.strictEqual(instance.getFiles()[1].url, storageUrl);
  assert.strictEqual(instance.getFiles()[0].filePath, existing.filePath);
  assert.strictEqual(instance.getFiles()[0].url, existing.url);
  assert.strictEqual(instance.getFiles()[0].docId, existing.docId);
  assert.strictEqual(events.filter(event => event.name === 'success').at(-1).args[0][1].filePath, storageUrl);
});
test('开启混选后选择电脑PNG，真实选择和上传链路仍保留image类型', async () => {
  const { instance } = createUploader({ enableVideo: true }, { chooseMedia(options) {
    options.success({ tempFiles: [{ tempFilePath: '/temporary/computer.png', fileType: 'image' }] });
  } });
  let uploadPaths;
  instance.$image = { async uploadMultiple(endpoint, paths) {
    uploadPaths = paths;
    return { data: [{ success: true, data: { code: 200, data: {
      docId: '106', filePath: 'images/computer.png', fileUrl: 'https://storage.example.test/api/files/images/computer.png'
    } } }] };
  } };
  await instance.handleChoose();
  assert.strictEqual(uploadPaths[0], '/temporary/computer.png');
  assert.strictEqual(instance.getFiles()[0].fileType, 'image');
});
test('新增PNG使用本地编辑期预览，缩略图和大预览都不改写保存引用', async () => {
  const { instance } = createUploader();
  const remote = 'https://storage.example.test/api/files/images/new.png';
  instance.$image = { async uploadMultiple() { return { data: [{ success: true, data: { code: 200, data: {
    docId: '107', filePath: 'images/new.png', fileUrl: remote
  } } }] }; } };
  await instance.uploadFiles(['/temporary/new.png'], [{ fileType: 'image' }]);
  const file = instance.getFiles()[0];
  const before = savedReference(file);
  assert.strictEqual(instance.getImagePreviewUrl(file, 'thumbnail'), '/temporary/new.png');
  assert.strictEqual(instance.getImagePreviewUrl(file, 'preview'), '/temporary/new.png');
  instance.onImageClick(0);
  assert.ok(renderNodes(instance).some(node => node.data && node.data.attrs && node.data.attrs.src === '/temporary/new.png'));
  assert.strictEqual(file.fileType, 'image');
  assert.deepStrictEqual(savedReference(file), before);
  assert.strictEqual(file.filePath, remote);
});
test('普通图片缩略图失败先回原图，全部失败后可见错误且不自动无限重试', () => {
  const { instance } = createUploader({ existingImages: [{ docId: '108', fileType: 'image',
    filePath: '/images/existing.png', url: 'https://media.example.test/existing.png', thumbUrl: 'https://media.example.test/small.png' }] });
  const file = instance.getFiles()[0];
  const before = savedReference(file);
  instance.handleImageThumbnailError(imageError(instance, file, 'thumbnail'));
  assert.strictEqual(instance.getImagePreviewUrl(file, 'thumbnail'), file.url);
  instance.handleImageThumbnailError(imageError(instance, file, 'thumbnail'));
  assert.strictEqual(instance.getImagePreviewUrl(file, 'thumbnail'), '');
  assert.ok(renderNodes(instance).some(node => node.text && node.text.includes('图片加载失败·重试')));
  const stopped = plain(instance.getImagePreviewState(file, 'thumbnail'));
  instance.handleImageThumbnailError(imageError(instance, file, 'thumbnail'));
  assert.deepStrictEqual(plain(instance.getImagePreviewState(file, 'thumbnail')), stopped);
  assert.deepStrictEqual(savedReference(file), before);
});
test('大预览加载失败提供可见重试，并且预览失败不污染原始图片', () => {
  const { instance } = createUploader({ existingImages: [{ docId: '109', fileType: 'image',
    filePath: '/images/existing.png', url: 'https://media.example.test/existing.png' }] });
  const file = instance.getFiles()[0];
  const before = savedReference(file);
  instance.onImageClick(0);
  instance.handleImagePreviewError(imageError(instance, file, 'preview'));
  assert.strictEqual(instance.getImagePreviewUrl(file, 'preview'), '');
  const nodes = renderNodes(instance);
  assert.ok(nodes.some(node => node.text && node.text.includes('图片加载失败·重试')));
  instance.retryImagePreview(file.uuid, 'preview');
  assert.strictEqual(instance.getImagePreviewUrl(file, 'preview'), file.url);
  assert.strictEqual(instance.getImagePreviewState(file, 'preview').attempt, 1);
  assert.deepStrictEqual(savedReference(file), before);
});
test('图片重排和删除后迟到错误按UUID隔离，不会影响相邻图片', () => {
  const { instance } = createUploader({ existingImages: [
    { docId: '110', fileType: 'image', url: 'https://media.example.test/a.png' },
    { docId: '111', fileType: 'image', url: 'https://media.example.test/b.png' }
  ] });
  const first = instance.getFiles()[0];
  const second = instance.getFiles()[1];
  const stale = imageError(instance, first, 'thumbnail');
  instance.moveElementToIndex(0, 1);
  instance.handleImageThumbnailError(stale);
  assert.strictEqual(instance.getImagePreviewUrl(second, 'thumbnail'), second.url);
  assert.strictEqual(instance.getImagePreviewUrl(first, 'thumbnail'), '');
  instance.removeFile(1);
  instance.handleImageThumbnailError(stale);
  assert.strictEqual(instance.getImagePreviewUrl(second, 'thumbnail'), second.url);
});
test('手动重试后旧attempt的错误无效，编辑期本地预览失败只回退一次到原引用', () => {
  const { instance } = createUploader({ existingImages: [{ docId: '112', fileType: 'image',
    localPath: '/temporary/edit.png', url: 'https://media.example.test/edit.png', filePath: '/images/edit.png' }] });
  const file = instance.getFiles()[0];
  const before = savedReference(file);
  const old = imageError(instance, file, 'preview');
  instance.handleImagePreviewError(old);
  assert.strictEqual(instance.getImagePreviewUrl(file, 'preview'), file.url);
  instance.handleImagePreviewError(imageError(instance, file, 'preview'));
  assert.strictEqual(instance.getImagePreviewUrl(file, 'preview'), '');
  instance.retryImagePreview(file.uuid, 'preview');
  instance.handleImagePreviewError(old);
  assert.strictEqual(instance.getImagePreviewUrl(file, 'preview'), '/temporary/edit.png');
  assert.deepStrictEqual(savedReference(file), before);
});
