/**
 * 海报资源缓存/预取（posterCache.js）单元测试
 *
 * 需求背景（2026-10-30）：「优化发布商品大微信分享速度，做到秒级响应」。
 * 优化后「朋友圈 / 海报分享」的耗时高度依赖本模块的三件事，任何一件回归都会让分享重新回到 2~5 秒：
 *   A. 缓存命中：同一份资源（用户信息 / 商品小程序码 / 图片）短时间内只联网一次；
 *   B. 并发去重（单飞）：预取与用户点击同时发生时，同一个 key 只发一次真实请求；
 *   C. 安全边界：固定文件名出来的本地路径（旧版 poster_qr.png，会被覆盖写）不能进缓存，
 *      否则换商品后海报会画上别人的小程序码。
 *
 * 依赖（imageLoader / userService / qrCodeService / imageUrl）全部用计数桩替换，
 * 因此本测试不依赖 uni 运行时，也不产生真实网络请求。
 *
 * 运行：node tests/posterCache.test.js
 */
const assert = require('assert');
const fs = require('fs');
const path = require('path');
const vm = require('vm');
const babel = require('@babel/core');

/* ------------------------------------------------------------------ *
 * 1. 计数桩：每次真实调用都记账，用来断言「有没有走到网络」
 * ------------------------------------------------------------------ */
const calls = {
  downloadImage: [],
  getImageInfo: [],
  loadUserInfo: [],
  generateShopQrCode: []
};

/** 每个用例可调的延迟：用来稳定复现「并发两次都未落地」的单飞场景 */
let downloadDelayMs = 0;

function resetCalls() {
  calls.downloadImage = [];
  calls.getImageInfo = [];
  calls.loadUserInfo = [];
  calls.generateShopQrCode = [];
  downloadDelayMs = 0;
}

const imageLoaderStub = {
  downloadImage(src) {
    calls.downloadImage.push(src);
    return new Promise((resolve) => {
      setTimeout(() => resolve(src.startsWith('/static/') ? src : `/tmp/${encodeURIComponent(src)}.png`), downloadDelayMs);
    });
  },
  getImageInfo(src) {
    calls.getImageInfo.push(src);
    return Promise.resolve({ path: src, width: 800, height: 600 });
  }
};

const userServiceStub = {
  loadUserInfo() {
    calls.loadUserInfo.push(Date.now());
    return Promise.resolve({
      nickname: '测试店主',
      userAvatar: 'https://cdn.example.com/a.png',
      isVip: 1,
      vipIconUrl: 'https://cdn.example.com/vip.png'
    });
  }
};

const qrCodeServiceStub = {
  generateShopQrCode(params) {
    calls.generateShopQrCode.push(params);
    return Promise.resolve(`/tmp/qr_${params.productId || 'shop'}.png`);
  }
};

const imageUrlStub = {
  // 只用于把相对头像地址拼成绝对地址，测试里不需要真实逻辑
  normalizeImageUrl(url, uploadUrl) {
    if (!url) return '';
    return /^https?:\/\//i.test(url) || url.startsWith('/') ? url : `${uploadUrl || ''}${url}`;
  }
};

/* ------------------------------------------------------------------ *
 * 2. 加载被测模块（babel → CJS，拦截四个依赖）
 * ------------------------------------------------------------------ */
function loadPosterCache() {
  const filename = path.resolve(__dirname, '..', 'components/PosterCanvas/services/posterCache.js');
  const source = fs.readFileSync(filename, 'utf8');
  const code = babel.transformSync(source, {
    filename,
    presets: [require.resolve('@babel/preset-env')],
    sourceType: 'module'
  }).code;

  const module = { exports: {} };
  const localRequire = (id) => {
    if (id === './imageLoader.js') return imageLoaderStub;
    if (id === './userService.js') return userServiceStub;
    if (id === './qrCodeService.js') return qrCodeServiceStub;
    if (id === '@/utils/imageUrl.js') return imageUrlStub;
    return require(id);
  };
  const runner = vm.runInThisContext(`(function (require, module, exports) { ${code}\n })`, { filename });
  runner(localRequire, module, module.exports);
  return module.exports;
}

/** 每个用例重新加载模块，保证缓存是空的（模块内缓存不跨用例泄漏） */
function freshCache() {
  resetCalls();
  return loadPosterCache();
}

/* ------------------------------------------------------------------ *
 * 3. 用例
 * ------------------------------------------------------------------ */
const cases = [];

cases.push({
  name: 'cachedDownloadImage：同一地址只下载一次，第二次命中缓存',
  async run() {
    const cache = freshCache();
    const first = await cache.cachedDownloadImage('https://cdn.example.com/p1.png');
    const second = await cache.cachedDownloadImage('https://cdn.example.com/p1.png');
    assert.strictEqual(calls.downloadImage.length, 1, '同一地址应只发起一次下载');
    assert.strictEqual(first, second, '两次应返回同一本地路径');
    const stats = cache.getPosterCacheStats();
    assert.ok(stats.hit >= 1, '应记录到缓存命中');
  }
});

cases.push({
  name: 'cachedDownloadImage：并发请求同一个未缓存地址时只下载一次（单飞）',
  async run() {
    const cache = freshCache();
    downloadDelayMs = 20;
    const [a, b, c] = await Promise.all([
      cache.cachedDownloadImage('https://cdn.example.com/same.png'),
      cache.cachedDownloadImage('https://cdn.example.com/same.png'),
      cache.cachedDownloadImage('https://cdn.example.com/same.png')
    ]);
    assert.strictEqual(calls.downloadImage.length, 1, '并发三次只应有一次真实下载');
    assert.ok(a === b && b === c, '三个并发结果应一致');
  }
});

cases.push({
  name: '安全边界：固定文件名 poster_qr.png 的路径不进缓存（避免换商品后串码）',
  async run() {
    const cache = freshCache();
    const fixedPath = '/tmp/poster_qr.png';
    // 用与 downloadImage 一致的行为模拟：源地址直接映射成固定文件名路径
    imageLoaderStub.downloadImage = (src) => {
      calls.downloadImage.push(src);
      return Promise.resolve(fixedPath);
    };
    try {
      await cache.cachedDownloadImage('data:image/png;base64,AAA');
      await cache.cachedDownloadImage('data:image/png;base64,BBB');
      assert.strictEqual(calls.downloadImage.length, 2, '固定名路径不应命中缓存（两次都要真实调用）');
      const stats = cache.getPosterCacheStats();
      assert.strictEqual(stats.images, 0, '固定名路径不应写入图片缓存');
    } finally {
      // 还原桩，避免影响后续用例
      imageLoaderStub.downloadImage = (src) => {
        calls.downloadImage.push(src);
        return new Promise((resolve) => {
          setTimeout(() => resolve(src.startsWith('/static/') ? src : `/tmp/${encodeURIComponent(src)}.png`), downloadDelayMs);
        });
      };
    }
  }
});

cases.push({
  name: 'cachedGenerateShopQrCode：同一「分享者+商品+页面」只生成一次，清缓存后重新生成',
  async run() {
    const cache = freshCache();
    const params = { uploadUrl: 'https://api.example.com/', userId: 7, productId: 101 };
    const first = await cache.cachedGenerateShopQrCode(params);
    const second = await cache.cachedGenerateShopQrCode(params);
    assert.strictEqual(calls.generateShopQrCode.length, 1, '同一商品码只应生成一次');
    assert.strictEqual(first, second);

    // 不同商品必须各生成一次（缓存键包含 productId）
    await cache.cachedGenerateShopQrCode({ ...params, productId: 102 });
    assert.strictEqual(calls.generateShopQrCode.length, 2, '不同商品不应共用缓存');

    // 按商品失效：只清 101，再取 101 应重新生成
    cache.clearPosterCache({ scope: 'qr', productId: 101 });
    await cache.cachedGenerateShopQrCode(params);
    assert.strictEqual(calls.generateShopQrCode.length, 3, '按商品失效后应重新生成');

    // 102 的缓存不应被 101 的失效动作连带清掉
    await cache.cachedGenerateShopQrCode({ ...params, productId: 102 });
    assert.strictEqual(calls.generateShopQrCode.length, 3, '其它商品的缓存不应被误清');
  }
});

cases.push({
  name: 'cachedLoadUserInfo：同一会话只拉一次用户信息，清缓存后重新拉取',
  async run() {
    const cache = freshCache();
    await cache.cachedLoadUserInfo(null, null, { uploadUrl: 'https://api.example.com/' });
    await cache.cachedLoadUserInfo(null, null, { uploadUrl: 'https://api.example.com/' });
    assert.strictEqual(calls.loadUserInfo.length, 1, '用户信息应命中缓存');
    cache.clearPosterCache({ scope: 'user' });
    await cache.cachedLoadUserInfo(null, null, { uploadUrl: 'https://api.example.com/' });
    assert.strictEqual(calls.loadUserInfo.length, 2, '清用户缓存后应重新拉取');
  }
});

cases.push({
  name: 'cachedLoadUserInfo：切换账号后不复用上一个账号的缓存（避免把别人的头像画到海报上）',
  async run() {
    const cache = freshCache();
    try {
      global.uni = { getStorageSync: (key) => (key === 'id' ? 'u1' : '') };
      await cache.cachedLoadUserInfo(null, null, { uploadUrl: 'https://api.example.com/' });
      await cache.cachedLoadUserInfo(null, null, { uploadUrl: 'https://api.example.com/' });
      assert.strictEqual(calls.loadUserInfo.length, 1, '同一账号应命中缓存');

      global.uni = { getStorageSync: (key) => (key === 'id' ? 'u2' : '') };
      await cache.cachedLoadUserInfo(null, null, { uploadUrl: 'https://api.example.com/' });
      assert.strictEqual(calls.loadUserInfo.length, 2, '换账号后必须重新拉取用户信息');
    } finally {
      delete global.uni;
    }
  }
});

cases.push({
  name: 'preloadPosterAssets：预取后主图/头像/商品码/用户信息全部命中，点击时零联网',
  async run() {
    const cache = freshCache();
    const product = { id: 555, imageList: '' };
    await cache.preloadPosterAssets({
      httpGet: () => {},
      store: null,
      uploadUrl: 'https://api.example.com/',
      userId: 7,
      product,
      imageUrls: ['https://cdn.example.com/main.png'],
      showQr: true
    });

    const downloadCountAfterPrefetch = calls.downloadImage.length;
    const qrCountAfterPrefetch = calls.generateShopQrCode.length;
    const userCountAfterPrefetch = calls.loadUserInfo.length;
    assert.ok(qrCountAfterPrefetch === 1, '预取应生成一次商品码');
    assert.ok(userCountAfterPrefetch === 1, '预取应拉一次用户信息');
    // 主图 + 头像 + VIP 图标
    assert.strictEqual(downloadCountAfterPrefetch, 3, '预取应下载主图、头像、VIP 图标');

    // 模拟用户点击后的真实出图取数：全部应命中缓存，不再产生请求
    await cache.cachedLoadImagesWithInfo(['https://cdn.example.com/main.png']);
    await cache.cachedLoadUserInfo(null, null, { uploadUrl: 'https://api.example.com/' });
    await cache.cachedGenerateShopQrCode({ uploadUrl: 'https://api.example.com/', userId: 7, productId: 555 });
    await cache.cachedDownloadImage('https://cdn.example.com/a.png');
    await cache.cachedDownloadImage('https://cdn.example.com/vip.png');

    assert.strictEqual(calls.downloadImage.length, downloadCountAfterPrefetch, '点击阶段不应再下载图片');
    assert.strictEqual(calls.generateShopQrCode.length, qrCountAfterPrefetch, '点击阶段不应再生成商品码');
    assert.strictEqual(calls.loadUserInfo.length, userCountAfterPrefetch, '点击阶段不应再拉用户信息');
  }
});

cases.push({
  name: 'preloadPosterAssets：未勾选小程序码时不预取用户信息与商品码',
  async run() {
    const cache = freshCache();
    await cache.preloadPosterAssets({
      httpGet: () => {},
      store: null,
      uploadUrl: 'https://api.example.com/',
      userId: 7,
      product: { id: 777 },
      imageUrls: ['https://cdn.example.com/main2.png'],
      showQr: false
    });
    assert.strictEqual(calls.loadUserInfo.length, 0, '不勾选小程序码时无需用户信息');
    assert.strictEqual(calls.generateShopQrCode.length, 0, '不勾选小程序码时无需商品码');
    assert.strictEqual(calls.downloadImage.length, 1, '仍需预取主图');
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
      console.log(`  ✓ ${testCase.name}`);
    } catch (error) {
      failed += 1;
      console.log(`  ✗ ${testCase.name}`);
      console.log(`    ${error && error.message}`);
    }
  }
  console.log(`\nposterCache: ${cases.length - failed}/${cases.length} 通过`);
  if (failed > 0) process.exit(1);
})();
