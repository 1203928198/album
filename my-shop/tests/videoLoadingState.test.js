const assert = require('assert');
const fs = require('fs');
const path = require('path');
const vm = require('vm');

// 纯函数无需运行 uni-app；与项目现有测试一样，在 Node 中加载源码验证行为。
const filename = path.resolve(__dirname, '../utils/videoLoadingState.js');
const source = fs.readFileSync(filename, 'utf8').replace(/export\s+(const|function)\s+/g, '$1 ');
const api = vm.runInNewContext(`${source}\n({createVideoLoadingState, reduceVideoLoadingState, shouldCoverVideo, VIDEO_LOADING_TIMEOUT_MS})`, { Date, Number });
const { createVideoLoadingState, reduceVideoLoadingState, shouldCoverVideo, VIDEO_LOADING_TIMEOUT_MS } = api;
let passed = 0;
function test(name, fn) { fn(); passed += 1; console.log(`ok - ${name}`); }

test('元数据和播放通知都不能提前移除首帧白色遮罩', () => {
  const initial = createVideoLoadingState(100);
  const metadata = reduceVideoLoadingState(initial, 'metadata', { duration: 5 }, 200);
  const playing = reduceVideoLoadingState(metadata, 'play', {}, 300);
  assert.strictEqual(playing.status, 'loading');
  assert.strictEqual(shouldCoverVideo(playing), true);
  assert.strictEqual(initial.startedAt, 100);
});
test('只有进度大于零或可靠首帧事件才能显示视频', () => {
  const initial = createVideoLoadingState(0);
  assert.strictEqual(shouldCoverVideo(reduceVideoLoadingState(initial, 'timeupdate', { currentTime: 0 }, 1)), true);
  const ready = reduceVideoLoadingState(initial, 'timeupdate', { currentTime: 0.1 }, 2);
  assert.strictEqual(ready.status, 'playing');
  assert.strictEqual(shouldCoverVideo(ready), false);
  assert.strictEqual(shouldCoverVideo(reduceVideoLoadingState(initial, 'frame', {}, 3)), false);
});
test('播放后缓冲和失败保留已经显示的画面', () => {
  const ready = reduceVideoLoadingState(createVideoLoadingState(0), 'frame', {}, 2);
  const waiting = reduceVideoLoadingState(ready, 'waiting', {}, 20);
  assert.strictEqual(waiting.status, 'buffering');
  assert.strictEqual(waiting.startedAt, 20);
  assert.strictEqual(shouldCoverVideo(waiting), false);
  const failed = reduceVideoLoadingState(waiting, 'error', {}, 30);
  assert.strictEqual(failed.status, 'error');
  assert.strictEqual(shouldCoverVideo(failed), false);
});
test('加载和缓冲超过期限后可重试，暂停不报加载超时', () => {
  const initial = createVideoLoadingState(100);
  assert.strictEqual(reduceVideoLoadingState(initial, 'timeout', {}, 101).status, 'loading');
  assert.strictEqual(reduceVideoLoadingState(initial, 'timeout', {}, 100 + VIDEO_LOADING_TIMEOUT_MS).status, 'error');
  const paused = reduceVideoLoadingState(initial, 'pause', {}, 200);
  assert.strictEqual(reduceVideoLoadingState(paused, 'timeout', {}, 999999).status, 'paused');
});
test('重试开始新一轮加载并更新用于重建播放器的尝试号', () => {
  const failed = reduceVideoLoadingState(createVideoLoadingState(1), 'error', {}, 2);
  const retry = reduceVideoLoadingState(failed, 'retry', {}, 100);
  assert.strictEqual(retry.status, 'loading');
  assert.strictEqual(retry.hasFrame, false);
  assert.strictEqual(retry.attempt, 1);
  assert.strictEqual(retry.startedAt, 100);
  assert.strictEqual(retry.error, '');
  assert.strictEqual(failed.status, 'error');
});
test('错误状态不会被迟到的元数据或play事件覆盖', () => {
  const failed = reduceVideoLoadingState(createVideoLoadingState(1), 'error', {}, 2);
  assert.strictEqual(reduceVideoLoadingState(failed, 'metadata', {}, 3).status, 'error');
  assert.strictEqual(reduceVideoLoadingState(failed, 'play', {}, 3).status, 'error');
});
test('重复缓冲事件不能无限延长错误超时', () => {
  const waiting = reduceVideoLoadingState(createVideoLoadingState(1), 'waiting', {}, 10);
  const repeated = reduceVideoLoadingState(waiting, 'waiting', {}, 5000);
  assert.strictEqual(repeated.startedAt, 10);
});
console.log(`${passed} 项视频加载状态测试通过`);
