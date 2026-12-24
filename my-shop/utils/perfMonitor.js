/**
 * 线上前端性能埋点监控
 *
 * - 仅生产环境（CURRENT_ENV === ENV.PROD）上报；开发/测试环境控制台输出便于验证
 * - 概率采样（默认 10%）控制线上上报量
 * - 批量合并 + 节流上报：攒批（BATCH_SIZE 条）或定时（FLUSH_INTERVAL_MS）触发
 * - 上报路径 REPORT_URL 为占位常量，后端实现后填入真实路径；失败静默不影响业务
 *
 * 用法：
 *   perfMonitor.reportPage('home_first_frame', durationMs)
 *   perfMonitor.reportApi('/product/list', durationMs, true)
 *   perfMonitor.reportRender('dynamic_list', durationMs, { count })
 */
import { ENV, CURRENT_ENV } from '@/config/env.js';
import { baseURL } from '@/utils/BaseUrl.js';

const IS_PROD = CURRENT_ENV === ENV.PROD;
const SAMPLE_RATE = 0.1; // 10% 采样
const BATCH_SIZE = 10; // 攒批条数
const FLUSH_INTERVAL_MS = 15000; // 定时冲刷间隔
// 占位：后端埋点接收接口（与 errorHandler 预留的 /api/log/error 同模式），可配置
const REPORT_URL = '/api/log/perf';

let _enabled = null; // null = 未初始化（首次调用时按环境+采样决定）
let _queue = [];
let _timer = null;

function isEnabled() {
  if (_enabled === null) {
    _enabled = IS_PROD && Math.random() < SAMPLE_RATE;
  }
  return _enabled;
}

function getCommonContext() {
  let page = '';
  try {
    const pages = getCurrentPages();
    const current = pages && pages[pages.length - 1];
    page = (current && current.route) || '';
  } catch (e) { /* ignore */ }
  return { page, ts: Date.now() };
}

function enqueue(metric) {
  if (!isEnabled()) return;
  _queue.push(Object.assign(getCommonContext(), metric));
  if (_queue.length >= BATCH_SIZE) {
    flush();
    return;
  }
  if (!_timer) {
    _timer = setTimeout(flush, FLUSH_INTERVAL_MS);
  }
}

function flush() {
  if (_timer) {
    clearTimeout(_timer);
    _timer = null;
  }
  if (!_queue.length) return;
  const batch = _queue;
  _queue = [];
  if (!IS_PROD) {
    // 开发/测试环境：控制台输出，便于本地验证埋点数据
    console.info('[perfMonitor]', batch);
    return;
  }
  // 裸请求上报，绕开业务拦截器：避免与 http.js 循环依赖、不受 token/loading 逻辑干扰
  try {
    uni.request({
      url: `${String(baseURL || '').replace(/\/+$/, '')}${REPORT_URL}`,
      method: 'POST',
      data: { metrics: batch },
      header: { 'content-type': 'application/json' },
      success: () => { /* 上报成功静默 */ },
      fail: () => { /* 上报失败静默，不影响业务 */ },
    });
  } catch (e) { /* ignore */ }
}

export const perfMonitor = {
  /** 页面级指标：如 first_frame / load 等 */
  reportPage(name, value, extra) {
    enqueue(Object.assign({ type: 'page', name, value: Math.round(Number(value) || 0) }, extra || {}));
  },
  /** 接口耗时：url 相对路径、耗时 ms、是否成功 */
  reportApi(url, durationMs, success) {
    enqueue({
      type: 'api',
      name: url,
      value: Math.round(Number(durationMs) || 0),
      success: success === false ? 0 : 1,
    });
  },
  /** 渲染指标：如列表渐进渲染耗时/条数 */
  reportRender(name, value, extra) {
    enqueue(Object.assign({ type: 'render', name, value: Math.round(Number(value) || 0) }, extra || {}));
  },
  flush,
  isEnabled,
};

export default perfMonitor;
