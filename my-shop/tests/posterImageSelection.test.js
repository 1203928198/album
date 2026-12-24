/**
 * 海报素材选择规则（posterService.resolvePosterImageUrls）单元测试
 *
 * 需求背景（2026-10-30）：「优化发布商品大微信分享速度，做到秒级响应」时，
 * 把「本次海报用哪张图」的选择逻辑从下载函数里抽成了纯函数，
 * 目的是让分享面板的**预取**和真实**出图**算出完全一致的 URL 列表（否则预取了也用不上）。
 *
 * 因此这条规则必须被锁死，任何一侧口径变化都会让「秒级响应」退化成「预取无效、每次真下载」：
 *   1) 用户勾选了素材 → 用勾选里的第一张「可用图」（普通图片优先）；
 *   2) 用户没勾选 → 回落商品自身图片列表（首图）；
 *   3) 视频素材 → 取封面图（有 coverUrl 用 coverUrl，否则按 URL 推导）；
 *   4) 拼图 → 最多 9 张；
 *   5) 没有任何素材 → 空数组（由调用方走「无主图兜底版式」）。
 *
 * 运行：node tests/posterImageSelection.test.js
 */
const assert = require('assert');
const fs = require('fs');
const path = require('path');
const vm = require('vm');
const babel = require('@babel/core');

/* ------------------------------------------------------------------ *
 * 1. 依赖桩
 * ------------------------------------------------------------------ */

/** 与 shareUtils.isVideoUrl 一致的判定（测试只覆盖常见扩展名） */
function isVideoUrl(url) {
  return /\.(mp4|mov|webm|m4v)(\?|#|$)/i.test(String(url || ''));
}

/**
 * 与 shareUtils.praseImageListToObjList 的口径一致：
 * 只关心「字符串 / 对象 / 视频」三类输入，够覆盖选择规则即可。
 */
function praseImageListToObjList(list) {
  let raw = list;
  if (typeof raw === 'string') {
    if (!raw) return [];
    try {
      raw = JSON.parse(raw);
    } catch (e) {
      return [];
    }
  }
  if (!Array.isArray(raw)) return [];
  return raw
    .map((item) => {
      if (!item) return null;
      if (typeof item === 'string') {
        const video = isVideoUrl(item);
        return { fileUrl: item, fileType: video ? 'video' : 'image', coverUrl: '' };
      }
      const fileUrl = item.fileUrl || item.url || item.src || '';
      if (!fileUrl) return null;
      const video = item.fileType === 'video' || isVideoUrl(fileUrl);
      return { fileUrl, fileType: video ? 'video' : 'image', coverUrl: item.coverUrl || '' };
    })
    .filter(Boolean);
}

/** 与 shareUtils.generateVideoCoverUrl 在 /api/files/ 场景下的口径一致 */
function generateVideoCoverUrl(videoUrl) {
  if (!isVideoUrl(videoUrl)) return '';
  return String(videoUrl).replace(/\.(mp4|mov|m4v|webm)([?#].*)?$/i, '.jpeg$2');
}

const shareUtilsStub = { praseImageListToObjList, isVideoUrl, generateVideoCoverUrl };

/** 选择规则只用 normalizeSelectedMedia（模块内部函数）+ 上面的 shareUtils，不触碰真实网络层 */
const posterCacheStub = {
  cachedLoadImagesWithInfo: async () => [],
  cachedDownloadImage: async () => '',
  cachedLoadUserInfo: async () => null,
  cachedGenerateShopQrCode: async () => ''
};

const canvasUtilsStub = {
  drawRoundRect() {},
  drawRoundImage() {},
  drawRoundImageCover() {},
  drawRoundImageContain() {},
  drawPuzzleRoundImage() {},
  getPuzzleLayout: (count) => ({ cols: Math.min(count, 3), rows: Math.ceil(count / 3), spans: [] })
};

const imageUrlStub = { normalizeImageUrl: (url) => url || '' };

/* ------------------------------------------------------------------ *
 * 2. 加载被测模块
 * ------------------------------------------------------------------ */
function loadPosterService() {
  const filename = path.resolve(__dirname, '..', 'components/PosterCanvas/services/posterService.js');
  const source = fs.readFileSync(filename, 'utf8');
  const code = babel.transformSync(source, {
    filename,
    presets: [require.resolve('@babel/preset-env')],
    sourceType: 'module'
  }).code;

  const module = { exports: {} };
  const localRequire = (id) => {
    if (id === './posterCache.js') return posterCacheStub;
    if (id === './canvasUtils.js') return canvasUtilsStub;
    if (id === './shareUtils.js') return shareUtilsStub;
    if (id === './userService.js') return { resolveNickname: () => '店主', loadUserInfo: async () => null };
    if (id === '@/utils/imageUrl.js') return imageUrlStub;
    return require(id);
  };
  const runner = vm.runInThisContext(`(function (require, module, exports) { ${code}\n })`, { filename });
  runner(localRequire, module, module.exports);
  return module.exports;
}

/* ------------------------------------------------------------------ *
 * 3. 用例
 * ------------------------------------------------------------------ */
const cases = [];
const { resolvePosterImageUrls } = loadPosterService();

cases.push({
  name: '勾选素材优先：勾选了第 2 张图时，海报用勾选的那张而不是商品首图',
  run() {
    const product = { imageList: [{ fileUrl: 'https://cdn/a.jpg', fileType: 'image' }] };
    const selected = [{ fileUrl: 'https://cdn/b.jpg', fileType: 'image' }];
    assert.deepStrictEqual(resolvePosterImageUrls(product, false, selected), ['https://cdn/b.jpg']);
  }
});

cases.push({
  name: '未勾选素材：回落商品自身首张普通图片',
  run() {
    const product = {
      imageList: [
        { fileUrl: 'https://cdn/cover-of-video.jpeg', fileType: 'video', coverUrl: 'https://cdn/cover-of-video.jpeg' },
        { fileUrl: 'https://cdn/first-image.jpg', fileType: 'image' }
      ]
    };
    // 普通图片优先于视频封面
    assert.deepStrictEqual(resolvePosterImageUrls(product, false, []), ['https://cdn/first-image.jpg']);
  }
});

cases.push({
  name: '视频素材：优先使用素材自带的 coverUrl',
  run() {
    const product = { imageList: [{ fileUrl: 'https://cdn/v.mp4', fileType: 'video', coverUrl: 'https://cdn/v-cover.jpg' }] };
    assert.deepStrictEqual(resolvePosterImageUrls(product, false, null), ['https://cdn/v-cover.jpg']);
  }
});

cases.push({
  name: '视频素材：没有 coverUrl 时按 URL 推导封面（a.mp4 → a.jpeg）',
  run() {
    const product = { imageList: ['https://x/api/files/images/a.mp4'] };
    assert.deepStrictEqual(resolvePosterImageUrls(product, false, null), ['https://x/api/files/images/a.jpeg']);
  }
});

cases.push({
  name: '拼图：最多取 9 张，视频取封面',
  run() {
    const list = [];
    for (let i = 1; i <= 12; i++) list.push({ fileUrl: `https://cdn/p${i}.jpg`, fileType: 'image' });
    list.push({ fileUrl: 'https://cdn/p13.mp4', fileType: 'video', coverUrl: 'https://cdn/p13-cover.jpg' });
    const urls = resolvePosterImageUrls({ imageList: list }, true, null);
    assert.strictEqual(urls.length, 9, '拼图最多 9 张');
    assert.strictEqual(urls[0], 'https://cdn/p1.jpg');

    const videoPuzzle = resolvePosterImageUrls(
      { imageList: [{ fileUrl: 'https://cdn/v1.mp4', fileType: 'video', coverUrl: 'https://cdn/v1-cover.jpg' }] },
      true,
      null
    );
    assert.deepStrictEqual(videoPuzzle, ['https://cdn/v1-cover.jpg']);
  }
});

cases.push({
  name: '没有任何素材：返回空数组（交给无主图兜底版式）',
  run() {
    assert.deepStrictEqual(resolvePosterImageUrls({ imageList: '' }, false, null), []);
    assert.deepStrictEqual(resolvePosterImageUrls({}, false, []), []);
  }
});

/* ------------------------------------------------------------------ *
 * 4. 执行
 * ------------------------------------------------------------------ */
(async () => {
  let failed = 0;
  for (const testCase of cases) {
    try {
      await testCase.run();
      console.log(`  \u2713 ${testCase.name}`);
    } catch (error) {
      failed += 1;
      console.log(`  \u2717 ${testCase.name}`);
      console.log(`    ${error && error.message}`);
    }
  }
  console.log(`\nposterImageSelection: ${cases.length - failed}/${cases.length} 通过`);
  if (failed > 0) process.exit(1);
})();
