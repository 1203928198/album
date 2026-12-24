import baseURL from './BaseUrl.js'

// 故障诊断旁路：不走业务认证/提示，不采集参数、请求体或请求头。
const REPORT_URL = `${String(baseURL || '').replace(/\/+$/, '')}/public/client-network-errors`
const CACHE_KEY = `__client_network_errors_v1__:${REPORT_URL}`
const MAX_PENDING = 20
const BATCH_SIZE = 10
const INTERVAL_MS = 30000
const sessionId = `net-${Date.now().toString(36)}-${Math.random().toString(36).slice(2, 10)}`
let sequence = 0
let pending = []
let inFlight = false
let nextAttemptAt = 0
let state = 'unknown'
let lastShowAt = 0
let lastHideAt = 0
let cacheLoaded = false
let initialized = false
let flushTimer = null

function loadCache() {
  if (cacheLoaded) return
  cacheLoaded = true
  try {
    const saved = uni.getStorageSync(CACHE_KEY)
    if (Array.isArray(saved)) {
      pending = saved.filter(event => event && typeof event.requestId === 'string' &&
        typeof event.path === 'string' && typeof event.error === 'string').slice(-MAX_PENDING)
    }
  } catch (e) { /* 缓存不可用时仍尽力上报，不影响业务 */ }
}

function persist() {
  try {
    if (pending.length) uni.setStorageSync(CACHE_KEY, pending)
    else uni.removeStorageSync(CACHE_KEY)
  } catch (e) { /* 磁盘/配额异常静默，保留内存记录 */ }
}

function scheduleFlush() {
  if (flushTimer !== null || state === 'background') return
  flushTimer = setTimeout(() => {
    flushTimer = null
    flushNetworkErrors()
  }, Math.max(0, nextAttemptAt - Date.now()))
}

export function initNetworkErrorReporter() {
  loadCache()
  if (!initialized) {
    initialized = true
    try {
      uni.onNetworkStatusChange(res => {
        if (res.isConnected) flushNetworkErrors()
      })
    } catch (e) {}
  }
  flushNetworkErrors()
}

const pathOnly = value => String(value || '').split(/[?#]/)[0].replace(/^https?:\/\/[^/]+/i, '').slice(0, 512)
const safeError = value => String(value || 'request:fail')
  .replace(/https?:\/\/[^\s'"<>]+/gi, url => url.split(/[?#]/)[0].replace(/(https?:\/\/)[^/@]+@/i, '$1'))
  .replace(/Bearer\s+\S+/gi, 'Bearer [redacted]')
  .replace(/\b(token|password|authorization|cookie|secret)\s*[:=]\s*[^\s,;]+/gi, '$1=[redacted]')
  .slice(0, 512)

export function isNetworkErrorReportRequest(url) {
  return String(url || '').split(/[?#]/)[0] === REPORT_URL
}

function context() {
  let page = ''
  let version = ''
  let envVersion = ''
  try {
    const pages = getCurrentPages()
    page = pathOnly(pages[pages.length - 1] && pages[pages.length - 1].route)
  } catch (e) {}
  try {
    const info = typeof uni.getAccountInfoSync === 'function' ? uni.getAccountInfoSync() : null
    version = String(info && info.miniProgram && info.miniProgram.version || '').slice(0, 64)
    envVersion = String(info && info.miniProgram && info.miniProgram.envVersion || '').slice(0, 32)
  } catch (e) {}
  return { page, version, envVersion }
}

export function beginNetworkRequest(options = {}) {
  return {
    url: String(options.url || ''), method: String(options.method || 'GET').toUpperCase().slice(0, 16),
    startedAt: Date.now(), startedState: state, toastEnabled: options.showError !== false, ...context()
  }
}

export function markNetworkLifecycle(nextState) {
  state = nextState
  if (nextState === 'foreground') {
    lastShowAt = Date.now()
    flushNetworkErrors()
  } else if (nextState === 'background') {
    lastHideAt = Date.now()
    if (flushTimer !== null) clearTimeout(flushTimer)
    flushTimer = null
  }
}

export function recordNetworkFailure(request, error = {}, statusCode = 0) {
  try {
    if (!request || isNetworkErrorReportRequest(request.url)) return
    loadCache()
    const failedAt = Date.now()
    const match = request.url.match(/^https?:\/\/([^/]+)/i)
    const event = {
      requestId: `${sessionId}-${++sequence}`, sessionId,
      host: match ? match[1].split('@').pop().slice(0, 128) : '', path: pathOnly(request.url),
      method: request.method, error: safeError(error.errMsg || error.message),
      statusCode: Number(statusCode) || 0, startedAt: request.startedAt, failedAt,
      durationMs: Math.max(0, failedAt - request.startedAt), startedState: request.startedState,
      toastEnabled: request.toastEnabled,
      failedState: state, lastShowAt, lastHideAt,
      page: request.page, version: request.version, envVersion: request.envVersion
    }
    pending.push(event)
    pending = pending.slice(-MAX_PENDING)
    // 先持久化，包括在途记录；进程被微信回收后下次仍可补报。
    persist()
    flushNetworkErrors()
  } catch (e) { /* 诊断不能改变原请求结果 */ }
}

export function flushNetworkErrors() {
  try {
    const now = Date.now()
    loadCache()
    if (inFlight || !pending.length) return
    if (now < nextAttemptAt) { scheduleFlush(); return }
    if (flushTimer !== null) clearTimeout(flushTimer)
    flushTimer = null
    const batch = pending.slice(0, BATCH_SIZE)
    inFlight = true
    nextAttemptAt = now + INTERVAL_MS
    let settled = false
    const finish = success => {
      if (settled) return
      settled = true
      inFlight = false
      if (success) {
        const acknowledged = new Set(batch.map(event => event.requestId))
        pending = pending.filter(event => !acknowledged.has(event.requestId))
        persist()
        if (pending.length) scheduleFlush()
      }
      // 失败不删除缓存、不立即循环：等下次启动/前台/网络恢复/新故障再补报。
    }
    try {
      uni.request({
        url: REPORT_URL, method: 'POST', timeout: 5000,
        header: { 'content-type': 'application/json' }, data: { events: batch },
        success: res => finish(res.statusCode >= 200 && res.statusCode < 300 && res.data && res.data.code === 200),
        fail: () => finish(false)
      })
    } catch (e) { finish(false) }
  } catch (e) { /* 上报异常静默；不弹窗、不跳登录、不递归 */ }
}
