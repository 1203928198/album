const assert = require('assert');
const fs = require('fs');
const path = require('path');
const vm = require('vm');
const babel = require('@babel/core');

function loadModule(relativePath, withoutUrl = false) {
  const filename = path.resolve(__dirname, '..', relativePath);
  const source = fs.readFileSync(filename, 'utf8');
  const code = babel.transformSync(source, {
    filename,
    presets: [require.resolve('@babel/preset-env')],
    sourceType: 'module'
  }).code;
  const module = { exports: {} };
  const wrapped = `(function(require,module,exports){${code}\n})`;
  const runner = withoutUrl ? vm.runInNewContext(wrapped, { URL: undefined }, { filename }) : vm.runInThisContext(wrapped, { filename });
  runner(require, module, module.exports);
  return module.exports;
}

const media = loadModule('utils/imageUrl.js');
const legacyMedia = loadModule('utils/MediaUtil.js');
const base = 'http://localhost:9999/api/files/';
const cos = 'https://test-bucket.cos.ap-shanghai.myqcloud.com';
let failures = 0;
let count = 0;

function test(name, run) {
  count += 1;
  try {
    run();
    console.log(`ok - ${name}`);
  } catch (error) {
    failures += 1;
    console.error(`not ok - ${name}: ${error.message}`);
  }
}

test('带签名图片地址保持完整 不剥掉鉴权参数', () => {
  const url = `${cos}/photo.jpg?q-sign-algorithm=sha1&q-signature=test#preview`;
  assert.strictEqual(media.getListThumbUrl(url, base), url);
});

test('已有图片处理参数保持不变 避免重复处理', () => {
  const url = `${cos}/photo.jpg?imageMogr2/thumbnail/160x`;
  assert.strictEqual(media.getListThumbUrl(url, base), url);
});

test('从真实主机判断源站 不把查询参数里的域名当作COS', () => {
  const url = 'https://example.test/photo.jpg?origin=https://test.cos.example/photo';
  assert.strictEqual(media.getListThumbUrl(url, base), url);
});

test('无参数本地图片继续使用已有缩略图接口', () => {
  assert.strictEqual(media.getListThumbUrl('/api/files/images/a.jpg', base, 360),
    'http://localhost:9999/api/files/thumb/360/images/a.jpg');
});

test('受保护的本地图片也不改签名路径', () => {
  const url = 'http://localhost:9999/api/files/images/a.jpg?signature=test';
  assert.strictEqual(media.getListThumbUrl(url, base), url);
});

test('无参数COS图片保留缩略图能力及片段位置', () => {
  assert.strictEqual(media.getListThumbUrl(`${cos}/photo.jpg#preview`, base, 360),
    `${cos}/photo.jpg?imageMogr2/thumbnail/360x/format/webp/quality/80#preview`);
});

test('微商相册图片复用已有验证的宫格缩略图规则', () => {
  const url = 'https://xcimg.szwego.com/a/photo.jpg';
  assert.strictEqual(media.getListThumbUrl(url, base), media.getSzwegoGridThumbUrl(url));
});

test('显式视频封面优先 保留它自己的访问参数', () => {
  const cover = 'https://media.example.test/cover.jpg?signature=test';
  assert.strictEqual(media.getVideoPosterUrl({ fileUrl: 'https://media.example.test/video.mp4', coverUrl: cover }, base), cover);
});

test('视频缩略图字段可作为显式封面', () => {
  const cover = 'https://media.example.test/thumb.jpg';
  assert.strictEqual(media.getVideoPosterUrl({ fileUrl: 'https://media.example.test/video.mp4', thumbUrl: cover }, base), cover);
});

test('未知视频源没有封面时不盲拼云厂商截帧参数', () => {
  assert.strictEqual(media.getVideoPosterUrl('https://media.example.test/video.mp4', base), '');
});

test('签名视频没有显式封面时不改签名或把视频当作图片', () => {
  assert.strictEqual(media.getVideoPosterUrl(`${cos}/video.mp4?q-signature=test`, base), '');
});

test('无参数COS视频仍可生成对应服务商的封面', () => {
  assert.strictEqual(media.getVideoPosterUrl(`${cos}/video.mp4#play`, base),
    `${cos}/video.mp4?ci-process=snapshot&time=1&format=jpg&width=720#play`);
});

test('本地视频封面沿用服务端抽帧路径', () => {
  assert.strictEqual(media.getVideoPosterUrl('/api/files/videos/a.MOV', base),
    'http://localhost:9999/api/files/videos/a.jpeg');
});

test('平台已有视频封面保留所属服务器地址 不重写到本地开发接口', () => {
  const video = 'https://q.100xc.top/api/files/images/product/2026/10/27/5b9d21039d1a46468e5abd634d0b8147.mp4';
  assert.strictEqual(media.getVideoPosterUrl(video, base), video.replace(/\.mp4$/, '.jpeg'));
});

test('已确认的平台历史文件源沿用同目录抽帧规则', () => {
  for (const origin of ['https://qaw.wwyxc.xyz', 'https://q.wwyxc.xyz', 'http://111.228.53.158']) {
    assert.strictEqual(media.getVideoPosterUrl(`${origin}/api/files/videos/a.mov#play`, base),
      `${origin}/api/files/videos/a.jpeg#play`);
  }
});

test('显式平台封面保留原服务器和访问参数', () => {
  for (const query of ['', '?signature=test#cover']) {
    const cover = `https://q.100xc.top/api/files/images/a.jpeg${query}`;
    assert.strictEqual(media.getVideoPosterUrl({ fileUrl: 'https://q.100xc.top/api/files/images/a.mp4', coverUrl: cover }, base), cover);
  }
});

test('平台视频的签名及已有参数不被替换后缀破坏', () => {
  for (const query of ['?signature=test', '?token=test', '?download=1']) {
    assert.strictEqual(media.getVideoPosterUrl(`https://q.100xc.top/api/files/videos/a.mp4${query}`, base), '');
  }
});

test('平台抽帧规则只用于确定的域名和文件路由', () => {
  for (const video of [
    'https://q.100xc.top/files/a.mp4',
    'https://q.100xc.top/api/uploads/a.mp4',
    'https://q.100xc.top.example.test/api/files/a.mp4',
    'https://fake.q.100xc.top/api/files/a.mp4',
    'https://q.100xc.top@unknown.example.test/api/files/a.mp4',
    ' https://unknown.example.test/api/files/a.mp4 '
  ]) {
    assert.strictEqual(media.getVideoPosterUrl(video, base), '', video);
  }
});

test('小程序无URL构造器时平台封面和协议相对地址仍然可用', () => {
  const miniMedia = loadModule('utils/imageUrl.js', true);
  for (const prefix of ['https:', '']) {
    const video = `${prefix}//q.100xc.top/api/files/videos/a.mp4`;
    assert.strictEqual(miniMedia.getVideoPosterUrl(video, base), 'https://q.100xc.top/api/files/videos/a.jpeg');
  }
});

test('真实OSS源站可生成其支持的截帧地址', () => {
  const url = 'https://test.oss-cn-hangzhou.aliyuncs.com/a.mp4';
  assert.strictEqual(media.getVideoPosterUrl(url, base),
    `${url}?x-oss-process=video/snapshot,t_1000,w_720,h_0,f_jpg`);
});

test('显式封面误填为原视频时仍回到可用的本地封面', () => {
  const url = '/api/files/videos/a.mp4';
  assert.strictEqual(media.getVideoPosterUrl({ fileUrl: url, coverUrl: url }, base),
    'http://localhost:9999/api/files/videos/a.jpeg');
});

test('视频类型根据路径识别 不受图片封面参数干扰', () => {
  const url = 'https://example.test/a.MP4?poster=cover.jpg#preview';
  assert.strictEqual(media.getMediaType(url, base), 'video');
  assert.strictEqual(legacyMedia.checkUrlMediaType(url), 'video');
});

test('图片类型不受路径中类似视频的名字和查询参数干扰', () => {
  assert.strictEqual(legacyMedia.checkUrlMediaType('https://example.test/mp4-card.jpg?source=movie.mov'), 'image');
  assert.strictEqual(legacyMedia.checkUrlMediaType('https://example.test/mp4-card'), 'other');
});

test('扩展名与片段兼容现有视频格式', () => {
  for (const ext of ['mp4', 'mov', 'm4v', 'mkv', 'm3u8', 'webm']) {
    assert.strictEqual(media.getMediaType(`https://example.test/a.${ext}#play`, base), 'video');
    assert.strictEqual(legacyMedia.checkUrlMediaType(`https://example.test/a.${ext}#play`), 'video');
  }
});

test('视频目录里的抽帧JPEG仍是图片', () => {
  assert.strictEqual(media.getMediaType('https://example.test/video/cover.jpeg', base), 'image');
  const cover = 'https://example.test/video/cover.jpeg';
  assert.strictEqual(media.getVideoPosterUrl({ fileUrl: 'https://example.test/video/movie.mp4', coverUrl: cover }, base), cover);
});

test('视频截帧处理URL即使路径为mp4也按图片识别', () => {
  for (const query of ['ci-process=snapshot&time=1000', 'x-oss-process=video/snapshot,t_1000,w_720']) {
    const url = `https://example.test/a.mp4?${query}#cover`;
    assert.strictEqual(media.getMediaType(url, base), 'image');
    assert.strictEqual(legacyMedia.checkUrlMediaType(url), 'image');
  }
});

test('媒体数组解析保留OSS处理参数中的逗号', () => {
  const url = 'https://test.oss-cn-hangzhou.aliyuncs.com/a.mp4?x-oss-process=video/snapshot,t_1000,w_720,h_0,f_jpg';
  assert.deepStrictEqual(media.parseMediaList(url), [url]);
});

test('旧逗号分隔媒体列表仍能解析 不破坏每条查询参数', () => {
  const first = 'https://example.test/a.jpg?process=resize,w_400';
  const second = 'https://example.test/b.jpg?process=resize,w_400';
  assert.deepStrictEqual(media.parseMediaList(`${first}, ${second}`), [first, second]);
});

test('媒体解析兼容数组 对象及编码过的JSON 不影响规格解析', () => {
  const rows = [{ fileUrl: 'https://example.test/a.mp4', fileType: 'video' }];
  assert.strictEqual(media.parseMediaList(rows), rows);
  assert.deepStrictEqual(media.parseMediaList(rows[0]), rows);
  assert.deepStrictEqual(media.parseMediaList(JSON.stringify(rows)), rows);
  assert.deepStrictEqual(media.parseMediaList(JSON.stringify(JSON.stringify(rows))), rows);
  assert.deepStrictEqual(media.parseMediaList(null), []);
});

test('其他源站的受保护文件不能被改写到本地API域名', () => {
  const url = 'https://external.example.test/api/files/images/a.jpg?Signature=test';
  assert.strictEqual(media.getListThumbUrl(url, base), url);
  assert.strictEqual(media.getVideoPosterUrl({ fileUrl: 'https://external.example.test/a.mp4', coverUrl: url }, base), url);
});

test('应用内置视频封面使用本地静态资源路径', () => {
  const cover = '/static/default_video_cover.jpg';
  assert.strictEqual(media.getVideoPosterUrl({ fileUrl: 'https://example.test/a.mp4', poster: cover }, base), cover);
});

test('未知源站与本站同名files路由不代表支持本地抽帧', () => {
  assert.strictEqual(media.getVideoPosterUrl('https://unknown.example.test/files/a.mp4', base), '');
  assert.strictEqual(media.getVideoPosterUrl('https://unknown.example.test/api/files/videos/a.mp4', base), '');
});

test('协议相对外链也不能按本站规则猜封面', () => {
  assert.strictEqual(media.getVideoPosterUrl('//unknown.example.test/files/a.mp4', base), '');
});

test('小程序没有URL构造器时仍能区分本站与外部源站', () => {
  const miniMedia = loadModule('utils/imageUrl.js', true);
  assert.strictEqual(miniMedia.getVideoPosterUrl('https://unknown.example.test/files/a.mp4', base), '');
  assert.strictEqual(miniMedia.getVideoPosterUrl('//unknown.example.test/files/a.mp4', base), '');
  assert.strictEqual(miniMedia.getVideoPosterUrl('/api/files/videos/a.mp4', base), 'http://localhost:9999/api/files/videos/a.jpeg');
});

test('旧相对路径媒体列表继续兼容已有上传路由', () => {
  for (const prefix of ['/uploads/images/', '/api/uploads/images/', '/files/images/', '/api/files/images/']) {
    assert.deepStrictEqual(media.parseMediaList(`${prefix}a.jpg,${prefix}b.jpg`), [`${prefix}a.jpg`, `${prefix}b.jpg`]);
  }
});

console.log(`媒体地址测试 ${count - failures}/${count} 通过`);
if (failures) process.exitCode = 1;
