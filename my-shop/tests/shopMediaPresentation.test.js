/** 店铺媒体回归：执行真实组件方法和统一URL工具，不发起远程请求。 */
const assert = require('assert');
const fs = require('fs');
const path = require('path');
const vm = require('vm');
const babel = require('@babel/core');
const compiler = require('vue-template-compiler');

const root = path.resolve(__dirname, '..');
const uploadBase = 'https://shop.example.com/api/files/';
const moduleCache = new Map();

function loadSource(relativePath) {
  if (moduleCache.has(relativePath)) return moduleCache.get(relativePath);
  const filename = path.join(root, relativePath);
  const source = fs.readFileSync(filename, 'utf8');
  const script = relativePath.endsWith('.vue') ? compiler.parseComponent(source).script.content : source;
  const code = babel.transformSync(script, {
    filename,
    presets: [require.resolve('@babel/preset-env')],
    sourceType: 'module'
  }).code;
  const module = { exports: {} };
  const runner = vm.runInThisContext(`(function(require, module, exports) { ${code}\n})`, { filename });
  runner((request) => {
    if (request === '@/utils/imageUrl.js') return loadSource('utils/imageUrl.js');
    if (request === '@/utils/BaseUrl') return { uploadUrl: uploadBase };
    if (request === '@/utils/validate.js') return loadSource('utils/validate.js');
    if (request.startsWith('@/') || request.endsWith('.vue')) return {};
    return require(request);
  }, module, module.exports);
  moduleCache.set(relativePath, module.exports);
  return module.exports;
}

function componentContext(relativePath, extra = {}) {
  const component = loadSource(relativePath).default;
  const context = {
    uploadsrc: uploadBase,
    failedCoverProductIds: {},
    brokenCovers: {},
    defaultVideoCoverImage: '',
    variant: '',
    dataList: [],
    $set(target, key, value) { target[key] = value; },
    ...extra
  };
  Object.keys(component.methods).forEach((key) => { context[key] = component.methods[key].bind(context); });
  return context;
}

const productPath = 'subpages/user/components/Product.vue';
const listPath = 'subpages/user/components/ProductList/ProductList.vue';
const cardPath = 'subpages/user/components/ProductList/ImageCardComponent.vue';
const stallPath = 'subpages/user/components/StallShopView/StallShopView.vue';
const unknownVideo = 'https://media.example.net/video/item.mp4?token=keep-me';
const explicitCover = 'https://media.example.net/cover/item.jpg?token=cover-signature';
let failed = 0;

function test(name, run) {
  try { run(); console.log(`ok - ${name}`); }
  catch (error) { failed += 1; console.error(`not ok - ${name}\n${error.stack}`); }
}

test('商城视频卡优先保留明确封面，不被第二张商品图覆盖', () => {
  const context = componentContext(productPath);
  const product = { id: 1, imageList: [{ fileType: 'video', fileUrl: unknownVideo, coverUrl: explicitCover }, 'https://media.example.net/other.jpg'] };
  assert.strictEqual(context.getCoverUrl(product), explicitCover);
});

test('商城未知外链没有封面时留白，不猜OSS规则或用视频地址作图片', () => {
  const context = componentContext(productPath);
  assert.strictEqual(context.getDisplayImageUrl(unknownVideo), '');
  assert.strictEqual(context.getDisplayImageUrl({ fileType: 'video', fileUrl: 'https://media.example.net/stream/123' }), '');
});

test('商城缩略图失败先使用原图，再失败留白，不再加载远程占位图', () => {
  const context = componentContext(productPath);
  const product = { id: 2, imageList: ['/api/files/images/item.jpg'], imageListThumbnail: ['/api/files/thumb/360/images/item.jpg'] };
  context.handleCoverLoadError(product);
  assert.strictEqual(context.getCoverUrl(product), 'https://shop.example.com/api/files/images/item.jpg');
  context.handleCoverLoadError(product);
  assert.strictEqual(context.getCoverUrl(product), '');
});

test('列表解析原始视频对象时保留明确签名封面和播放地址', () => {
  const context = componentContext(listPath);
  const original = [{ fileType: 'video', fileUrl: unknownVideo, coverUrl: explicitCover }];
  const [media] = context.praseImageListToObjList([unknownVideo], original);
  assert.strictEqual(media.fileType, 'video');
  assert.strictEqual(media.fileUrl, unknownVideo);
  assert.strictEqual(media.coverUrl, explicitCover);
});

test('列表服务端JPEG缩略图不会将原始视频误判成图片', () => {
  const context = componentContext(listPath);
  const [media] = context.buildProductMediaCards([unknownVideo], [explicitCover]);
  assert.strictEqual(media.fileType, 'video');
  assert.strictEqual(media.fileUrl, unknownVideo);
  assert.strictEqual(media.coverUrl, explicitCover);
});

test('列表识别显式视频类型，无后缀视频没有封面时留白', () => {
  const context = componentContext(listPath);
  const [media] = context.praseImageListToObjList([{ fileType: 'video', fileUrl: 'https://media.example.net/stream/123' }]);
  assert.strictEqual(media.fileType, 'video');
  assert.strictEqual(media.coverUrl, '');
});

test('列表未标记fileType的对象仍保留视频源，不把明确封面当原视频', () => {
  const context = componentContext(listPath);
  const [media] = context.praseImageListToObjList([{ fileUrl: unknownVideo, coverUrl: explicitCover }]);
  assert.strictEqual(media.fileType, 'video');
  assert.strictEqual(media.fileUrl, unknownVideo);
  assert.strictEqual(media.coverUrl, explicitCover);
});

test('列表带视频类型的JPEG缩略对象仍用作封面，播放保留原视频', () => {
  const context = componentContext(listPath);
  const [media] = context.buildProductMediaCards([unknownVideo], [{ fileType: 'video', fileUrl: explicitCover }]);
  assert.strictEqual(media.fileType, 'video');
  assert.strictEqual(media.fileUrl, unknownVideo);
  assert.strictEqual(media.coverUrl, explicitCover);
});

test('完整OSS封面URL中的逗号不会被拆成多张商品媒体', () => {
  const video = 'https://bucket.oss-cn-hangzhou.aliyuncs.com/movie.mp4';
  const poster = video + '?x-oss-process=video/snapshot,t_1000,w_720,h_0,f_jpg';
  const product = componentContext(productPath);
  const item = { id: 5, imageList: [video], imageListThumbnail: poster };
  assert.deepStrictEqual(product.getProductThumbnailMediaList(item), [poster]);
  assert.strictEqual(product.getCoverUrl(item), poster);
  const list = componentContext(listPath).buildProductMediaCards([video], poster);
  assert.strictEqual(list.length, 1);
  assert.strictEqual(list[0].fileType, 'video');
  assert.strictEqual(list[0].fileUrl, video);
  assert.strictEqual(list[0].coverUrl, poster);
  const stall = componentContext(stallPath);
  assert.deepStrictEqual(stall.mediaListOf({ mainImage: poster }), [poster]);
  assert.strictEqual(stall.coverOf({ mainImage: poster }), poster);
});

test('旧逗号分隔多URL列表仍保留多图，OSS处理参数不参与分隔', () => {
  const first = 'https://bucket.oss-cn-hangzhou.aliyuncs.com/movie.mp4?x-oss-process=video/snapshot,t_1000,w_180,h_0,f_jpg';
  const second = 'https://media.example.net/other.jpg';
  const source = first + ',' + second;
  const product = componentContext(productPath);
  assert.deepStrictEqual(product.getProductMediaList({ imageList: source }), [first, second]);
  const list = componentContext(listPath).praseImageListToObjList(source);
  assert.strictEqual(list.length, 2);
  assert.strictEqual(list[0].fileType, 'image');
  assert.strictEqual(list[0].fileUrl, first);
  assert.strictEqual(list[0].originalFileUrl, first);
  assert.strictEqual(list[1].originalFileUrl, second);
  assert.deepStrictEqual(componentContext(stallPath).mediaListOf({ imageList: source }), [first, second]);
});

test('商城和档口与统一工具一致识别FLV视频，不将视频作为图片请求', () => {
  const video = 'https://media.example.net/movie.flv';
  assert.strictEqual(componentContext(productPath).getDisplayImageUrl(video), '');
  assert.strictEqual(componentContext(stallPath).coverOf({ imageList: [video] }), '');
});

test('同一视频更新明确封面后不命中旧封面缓存', () => {
  const context = componentContext(listPath);
  assert.strictEqual(context.getVideoCoverUrl({ fileUrl: unknownVideo, coverUrl: explicitCover }), explicitCover);
  const replacement = 'https://media.example.net/cover/new.jpg?token=new-signature';
  assert.strictEqual(context.getVideoCoverUrl({ fileUrl: unknownVideo, coverUrl: replacement }), replacement);
});

test('列表媒体卡重复读取仍复用缓存，缺少缩略图张数时保留全部媒体', () => {
  const context = componentContext(listPath, { _mediaCardsByItem: new WeakMap() });
  const product = { id: 3, imageList: ['https://media.example.net/a.jpg', 'https://media.example.net/b.jpg'], imageListThumbnail: ['https://media.example.net/a-small.jpg'] };
  const first = context.getProductMediaCards(product);
  assert.strictEqual(first.length, 2);
  assert.strictEqual(context.getProductMediaCards(product), first);
});

test('图片卡保留原图回退，失败后停止图片请求并展示白色占位', () => {
  const context = componentContext(cardPath);
  const item = { fileType: 'image', fileUrl: 'https://media.example.net/thumb.jpg', originalFileUrl: explicitCover };
  context.handleImageError(item);
  assert.strictEqual(context.getImageUrl(item), explicitCover);
  context.handleImageError(item);
  assert.strictEqual(context.getImageUrl(item), '');
});

test('朋友圈已在显示原图时失败不再重复请求同一原图', () => {
  const item = { fileType: 'image', fileUrl: 'https://media.example.net/thumb.jpg', originalFileUrl: explicitCover };
  const context = componentContext(cardPath, { variant: 'moments', dataList: [item] });
  assert.strictEqual(context.getImageUrl(item), explicitCover);
  context.handleImageError(item);
  assert.strictEqual(context.getImageUrl(item), '');
});

test('图片卡视频封面耗尽回退后留白，不重新推导失败封面', () => {
  const item = { fileType: 'video', fileUrl: unknownVideo, coverUrl: explicitCover, coverFallbackUrl: 'https://media.example.net/cover/fallback.jpg' };
  const context = componentContext(cardPath);
  context.handleVideoCoverError(item);
  assert.strictEqual(context.getVideoCoverUrl(item), 'https://media.example.net/cover/fallback.jpg');
  context.handleVideoCoverError(item);
  assert.strictEqual(context.getVideoCoverUrl(item), '');
});

test('档口视频优先显示明确封面，第二个视频不能直接成为图片', () => {
  const context = componentContext(stallPath);
  assert.strictEqual(context.coverOf({ imageList: [{ fileType: 'video', fileUrl: unknownVideo, coverUrl: explicitCover }] }), explicitCover);
  assert.strictEqual(context.coverOf({ imageList: [unknownVideo, 'https://media.example.net/another.mp4'] }), '');
});

test('档口缩略图失败时保留原图重试，失败耗尽后不发请求', () => {
  const context = componentContext(stallPath);
  const item = { id: 4, name: '商品', imageList: ['/api/files/images/item.jpg'] };
  context.onCoverError(item);
  assert.strictEqual(context.coverSrcOf(item), 'https://shop.example.com/api/files/images/item.jpg');
  context.onCoverError(item);
  assert.strictEqual(context.coverSrcOf(item), '');
});

if (failed) { process.exitCode = 1; console.error(`${failed} shop media test(s) failed`); }
else console.log('shop media presentation tests passed');
