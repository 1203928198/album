const assert = require('assert');
const fs = require('fs');
const path = require('path');
const vm = require('vm');
const babel = require('@babel/core');
const preprocessor = require('@dcloudio/vue-cli-plugin-uni/packages/webpack-preprocess-loader/preprocess/lib/preprocess');
const root = path.resolve(__dirname, '..');
const filename = path.join(root, 'subpages/shop/transferProduct/transferProduct.vue');
const source = fs.readFileSync(filename, 'utf8');
const silentConsole = { log() {}, warn() {}, error() {} };
let networkCopies = 0;
const uni = {
  showLoading() {}, hideLoading() {}, showToast() {}, showModal() {},
  getStorageSync() { return ''; }, setStorageSync() {}, removeStorageSync() {},
  downloadFile() { networkCopies++; throw new Error('已有媒体不应重新下载'); }
};
function loadScript(script, file) {
  const code = babel.transformSync(script, { filename: file, configFile: false, babelrc: false,
    plugins: [require.resolve('@babel/plugin-transform-modules-commonjs')] }).code;
  const module = { exports: {} };
  const requireModule = request => {
    if (request.includes('BaseUrl')) return { uploadUrl: 'http://localhost:9999/api/files/' };
    if (/(?:\/|^)(imageUrl|transferMedia)\.js$/.test(request)) {
      const modulePath = request.startsWith('@/') ? path.join(root, request.slice(2)) : path.resolve(path.dirname(file), request);
      return loadScript(fs.readFileSync(modulePath, 'utf8'), modulePath);
    }
    if (request.includes('MediaUtil')) return { checkUrlMediaType: value => /\.mp4(?:[?#]|$)/i.test(String(value)) ? 'video' : 'image' };
    if (request.includes('price')) return { getActivePriceKey: () => 'price', parseFirstNumber: value => parseFloat(value) || 0,
      getDisplayPriceText: value => value.price && typeof value.price === 'object' ? value.price.price : value.price };
    if (request.includes('validate')) return { parseSpec: value => Array.isArray(value) ? value : JSON.parse(value || '[]') };
    return {};
  };
  vm.runInNewContext(`(function(require,module,exports){${code}\n})`, {
    uni, Date, URL, console: silentConsole, setTimeout, clearTimeout
  })(requireModule, module, module.exports);
  return module.exports;
}
function createPage(platform = 'MP_WEIXIN') {
  const context = { H5: false, MP_WEIXIN: false, APP_PLUS: false, [platform]: true };
  const processed = preprocessor.preprocess(preprocessor.preprocess(source, context, { type: 'html' }), context, { type: 'js' });
  const component = loadScript(processed.match(/<script>([\s\S]*?)<\/script>/)[1], filename).default;
  const page = { ...component.data(), $refs: {}, transferId: '123', followingList: [] };
  Object.keys(component.methods).forEach(key => { page[key] = component.methods[key].bind(page); });
  page.applyTransferSettings = async () => {};
  page.$image = {
    uploadFromUrl() { networkCopies++; throw new Error('已有媒体不应重新抓取'); },
    uploadMultiple() { networkCopies++; throw new Error('已有媒体不应重新上传'); }
  };
  return page;
}
const plain = value => JSON.parse(JSON.stringify(value));
const image = 'https://store.example.test/api/files/images/a.jpg?token=demo#photo';
const video = 'https://video.example.test/a.mp4?sign=demo#video';
const cover = 'https://store.example.test/api/files/images/cover.jpg';
const detail = 'https://external.example.test/detail.jpg?x-oss-process=image/resize,w_500,h_500';
const cases = [];
function test(name, fn) { cases.push([name, fn]); }
test('加载源商品保留平台文件ID、外链空位、视频封面和顺序', async () => {
  const page = createPage();
  page.$get = async () => ({ success: true, data: { id: 123, description: '鞋子', price: 10,
    imageList: [image, video, cover], imageDocIds: [11, null, 12], detailList: [detail], detailDocIds: [null] } });
  await page.loadProductData();
  assert.deepStrictEqual(plain(page.product.imageList), [image, video, cover]);
  assert.deepStrictEqual(plain(page.product.imageDocIds), [11, null, 12]);
  assert.strictEqual(page.product.mainImageDocId, 11);
  assert.deepStrictEqual(plain(page.product.detailList), [detail]);
  assert.strictEqual(page.existingImgs1.length, 3);
  assert.deepStrictEqual(plain(page.existingImgs1.map(item => item.filePath)), [image, video, cover]);
});
test('单个带逗号的外链处理参数不拆成多张图，绝对URL不换域名', () => {
  const page = createPage();
  assert.deepStrictEqual(plain(page.normalizeMediaListInputForTransfer(detail)), [detail]);
  const original = 'https://other.example.test/api/files/images/a.jpg';
  assert.strictEqual(page.getImageUrl(original), original);
});
test('图片与视频混排回显不折叠封面，也不把封面ID赋给后一张图', () => {
  const page = createPage();
  const files = page.buildTransferUploaderImages([video, cover, image], [21, 22, 23]);
  assert.strictEqual(files.length, 3);
  assert.deepStrictEqual(plain(files.map(item => item.docId)), [21, 22, 23]);
  assert.strictEqual(files[0].filePath, video);
});
test('主图删除、排序和新增上传后保持URL与文件ID一一对齐', () => {
  const page = createPage();
  page.syncMainMediaList([
    { filePath: video, fileType: 'video', docId: null },
    { filePath: image, fileType: 'image', docId: 11 },
    { filePath: '/images/new.jpg', fileType: 'image', docId: 99 }
  ]);
  assert.deepStrictEqual(plain(page.product.imageDocIds), [null, 11, 99]);
  assert.strictEqual(page.product.mainImageDocId, 11);
  assert.strictEqual(page.product.imageList[0], video);
  page.syncMainMediaList([{ filePath: video, fileType: 'video', docId: 21 }]);
  assert.strictEqual(page.product.mainImageDocId, null);
  page.syncMainMediaList([]);
  assert.deepStrictEqual(plain(page.product.imageList), []);
});
test('详情图混合原外链与新增上传记录时不压缩空ID，清空可保存', () => {
  const page = createPage();
  page.handleSuccess([{ filePath: detail, docId: null }, { filePath: image, docId: 11 }]);
  assert.deepStrictEqual(plain(page.product.detailList), [detail, image]);
  assert.deepStrictEqual(plain(page.product.detailDocIds), [null, 11]);
  page.handleSuccess([]);
  assert.deepStrictEqual(plain(page.product.detailList), []);
  assert.deepStrictEqual(plain(page.product.detailDocIds), []);
});
for (const platform of ['MP_WEIXIN', 'H5', 'APP_PLUS']) test(`${platform}保存和重复保存只提交原媒体引用，无下载或上传`, async () => {
  const page = createPage(platform);
  page.product = { ...page.product, description: '鞋子', imageList: [image, video], imageDocIds: [11, null],
    imageMediaTypes: ['image', 'video'], mainImageDocId: 11, detailList: [detail], detailDocIds: [null] };
  const posts = [];
  page.$post = async (url, data) => { posts.push({ url, data: plain(data) }); return { success: true, data: 456 }; };
  networkCopies = 0;
  const result = await page.performTransfer(false);
  assert.strictEqual(result.success, true);
  assert.strictEqual(networkCopies, 0);
  assert.deepStrictEqual(posts[0].data.imageList, [image, video]);
  assert.deepStrictEqual(posts[0].data.imageDocIds, [11, null]);
  assert.deepStrictEqual(posts[0].data.detailList, [detail]);
  assert.strictEqual(posts[0].data.sourceProductId, '123');
  await page.performTransfer(false);
  assert.strictEqual(posts[1].url, '/product/update/456');
  assert.deepStrictEqual(posts[1].data.imageList, [image, video]);
  assert.strictEqual(networkCopies, 0);
});
test('上传中或失败的新增文件不能被静默漏掉后保存成功', async () => {
  for (const marker of [{ pendingUpload: true }, { failed: true }]) {
    const page = createPage();
    page.product.description = '鞋子';
    let posted = false;
    page.$refs.mainMediaUploader = { getFiles: () => [{ filePath: image }, { ...marker, filePath: '/tmp/new.mp4' }] };
    page.$post = async () => { posted = true; return { success: true, data: 456 }; };
    const result = await page.performTransfer(false);
    assert.strictEqual(posted, false);
    assert.strictEqual(result.success, false);
    assert.strictEqual(page.isSubmitting, false);
  }
});
test('源文件ID缺失时保存为原URL与空ID，不重新抓取，也不补造详情图', async () => {
  const page = createPage();
  page.product = { ...page.product, description: '鞋子', imageList: [image, video], imageDocIds: [], detailList: [], detailDocIds: [] };
  let submitted;
  page.$post = async (url, data) => { submitted = plain(data); return { success: true, data: 456 }; };
  networkCopies = 0;
  await page.performTransfer(false);
  assert.deepStrictEqual(submitted.imageList, [image, video]);
  assert.deepStrictEqual(submitted.imageDocIds, [null, null]);
  assert.deepStrictEqual(submitted.detailList, []);
  assert.strictEqual(networkCopies, 0);
});
test('历史JSON格式、重复媒体和大整数ID保序保留，不猜不等长ID的对应关系', () => {
  const page = createPage();
  const largeId = '9007199254740993';
  const files = page.buildTransferUploaderImages(JSON.stringify([video, image, image]), JSON.stringify([null, largeId, 13]));
  assert.deepStrictEqual(plain(files.map(item => item.docId)), [null, largeId, 13]);
  assert.deepStrictEqual(plain(files.map(item => item.filePath)), [video, image, image]);
  const unaligned = page.buildTransferUploaderImages([video, image], [13]);
  assert.deepStrictEqual(plain(unaligned.map(item => item.docId)), [null, null]);
});
test('规格多图的JSON与对象按原URL提交，不拆处理参数或覆盖其他规格', async () => {
  const page = createPage();
  page.product.description = '鞋子';
  page.product.specDetailList = [{ name: '红色', image: JSON.stringify([detail, image]), price: 10 },
    { name: '蓝色', image: [{ fileUrl: cover }], price: 20 }];
  let submitted;
  page.$post = async (url, data) => { submitted = plain(data); return { success: true, data: 456 }; };
  await page.performTransfer(false);
  assert.deepStrictEqual(submitted.specDetailList.map(spec => spec.image), [[detail, image], [cover]]);
});
test('首张图片无文件ID时不改选后面的图片作主图', () => {
  const page = createPage();
  page.syncMainMediaList([{ filePath: detail, docId: null }, { filePath: image, docId: 11 }]);
  assert.strictEqual(page.product.mainImageDocId, null);
  assert.deepStrictEqual(plain(page.product.imageList), [detail, image]);
});
test('源视频明确封面与新上传视频封面保留为相邻资源，原封面不重复', async () => {
  const page = createPage();
  page.product.description = '鞋子';
  const files = page.buildTransferUploaderImages([{ fileUrl: video, fileType: 'video', coverUrl: cover, docId: 21 }]);
  assert.deepStrictEqual(plain(files.map(file => file.filePath)), [video, cover]);
  page.syncMainMediaList([{ filePath: video, fileType: 'video', coverUrl: cover, docId: 21 },
    { filePath: cover, fileType: 'image', docId: 22 }]);
  assert.deepStrictEqual(plain(page.product.imageList), [video, cover]);
  page.syncMainMediaList([{ filePath: video, fileType: 'video', coverUrl: cover, docId: 21 }]);
  let submitted;
  page.$post = async (url, data) => { submitted = plain(data); return { success: true, data: 456 }; };
  await page.performTransfer(false);
  assert.deepStrictEqual(submitted.imageList, [video, cover]);
  assert.deepStrictEqual(submitted.imageDocIds, [21, null]);
});
test('仅用于展示的推导封面和默认图不混入保存的原资源', () => {
  const page = createPage();
  const files = page.buildTransferUploaderImages([video]);
  files[0].thumbUrl = '/static/default_video_cover.jpg';
  files[0].coverUrl = '/static/default_video_cover.jpg';
  page.syncMainMediaList(files);
  assert.deepStrictEqual(plain(page.product.imageList), [video]);
});
test('明确的云视频截帧URL保留原参数和片段作为封面资源', () => {
  const page = createPage();
  const snapshot = 'https://video.example.test/a.mp4?ci-process=snapshot&time=1000#cover';
  const files = page.buildTransferUploaderImages([{ fileUrl: video, coverUrl: snapshot, fileType: 'video' }]);
  assert.deepStrictEqual(plain(files.map(file => file.filePath)), [video, snapshot]);
  assert.strictEqual(files[1].fileType, 'image');
});
test('已载入的明确封面删除或重排后不被自动恢复或重复添加', () => {
  const page = createPage();
  const files = page.buildTransferUploaderImages([{ fileUrl: video, coverUrl: cover, fileType: 'video' }]);
  page.syncMainMediaList([files[0]]);
  assert.deepStrictEqual(plain(page.product.imageList), [video]);
  page.syncMainMediaList([files[1], files[0]]);
  assert.deepStrictEqual(plain(page.product.imageList), [cover, video]);
});
test('新增视频的本地临时缩略图不能作为服务器封面保存', () => {
  const page = createPage();
  for (const thumbnail of ['wxfile://tmp/thumb.jpg', 'blob:https://example.test/id', 'file:///tmp/thumb.jpg', '_doc/thumb.jpg']) {
    page.syncMainMediaList([{ filePath: video, fileType: 'video', docId: 21, thumbUrl: thumbnail, coverUrl: '' }]);
    assert.deepStrictEqual(plain(page.product.imageList), [video], thumbnail);
  }
});
test('源相对路径按原引用提交，展示地址单独补全，避免混入本地API域名', async () => {
  const page = createPage();
  page.product.description = '鞋子';
  const files = page.buildTransferUploaderImages(['/api/files/images/source.jpg'], [11]);
  assert.strictEqual(files[0].filePath, '/api/files/images/source.jpg');
  assert.strictEqual(files[0].url, 'http://localhost:9999/api/files/images/source.jpg');
  page.syncMainMediaList(files);
  let submitted;
  page.$post = async (url, data) => { submitted = plain(data); return { success: true, data: 456 }; };
  await page.performTransfer(false);
  assert.deepStrictEqual(submitted.imageList, ['/api/files/images/source.jpg']);
});
test('详情接口把媒体对象序列化成单项JSON字符串时仍保留原视频和明确封面', async () => {
  const page = createPage();
  page.$get = async () => ({ success: true, data: { id: 123, description: '鞋子', price: 10,
    imageList: [JSON.stringify({ filePath: video, url: cover, coverUrl: cover, fileType: 'video' })],
    imageDocIds: [21], detailList: [], detailDocIds: [] } });
  await page.loadProductData();
  assert.deepStrictEqual(plain(page.product.imageList), [video, cover]);
  assert.deepStrictEqual(plain(page.product.imageDocIds), [21, null]);
});
(async () => {
  let failed = 0;
  for (const [name, fn] of cases) {
    try { await fn(); console.log(`ok - ${name}`); }
    catch (error) { failed++; console.error(`FAIL - ${name}\n${error.stack}`); }
  }
  console.log(`${cases.length - failed}/${cases.length} 项转存资源引用测试通过`);
  if (failed) process.exitCode = 1;
})();
