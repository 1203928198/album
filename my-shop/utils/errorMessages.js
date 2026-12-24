/**
 * 错误消息统一处理工具
 *
 * 核心职责：
 *   1. toUserMessage(err, context) — 将技术错误映射为用户友好中文文案
 *   2. logError(ctx, err)          — 将完整错误输出到 console，供开发者调试
 *
 * 设计原则：
 *   - 任何情况下都不向用户展示英文或技术性错误信息
 *   - 支持 errorContext 定制不同业务场景的错误文案（'payment' / 'form' / 自定义前缀）
 *   - 后端返回的中文业务消息直接透传
 *   - 无法识别时返回安全兜底文案
 *
 * @usage
 *   import { toUserMessage, logError } from '@/utils/errorMessages.js'
 *
 *   // 无上下文（通用）
 *   toUserMessage(err)
 *
 *   // 支付场景
 *   toUserMessage(err, 'payment')
 *
 *   // 表单提交场景（自定义前缀）
 *   toUserMessage(err, '提交')
 */

// ============================================================================
// 预定义场景文案模板
// ============================================================================

/**
 * 场景文案配置
 * key: errorContext 值
 * value: { network, timeout, server } 三类错误的定制文案
 */
const CONTEXT_MESSAGES = {
  // 支付场景
  payment: {
    network: '支付失败，网络出错了',
    timeout: '支付超时',
    server: '服务出错了'
  },
  // 表单场景（通用）
  form: {
    network: '提交失败，网络出错了',
    timeout: '提交超时',
    server: '服务出错了'
  }
}

/**
 * 根据 errorContext 生成场景化文案
 * @param {'network'|'timeout'|'server'} category - 错误分类
 * @param {string|undefined} context - 业务上下文
 * @param {string} fallback - 兜底文案
 * @returns {string}
 */
function contextMessage(category, context, fallback) {
  // 1. 优先匹配预定义场景
  if (context && CONTEXT_MESSAGES[context]) {
    return CONTEXT_MESSAGES[context][category] || fallback
  }

  // 2. 自定义前缀模式（如 '保存' → "保存失败，网络出错了"）
  if (context && typeof context === 'string') {
    switch (category) {
      case 'network':
        return `${context}失败，网络出错了`
      case 'timeout':
        return `${context}超时`
      case 'server':
        return '服务出错了' // 服务端错误统一，不归咎于用户操作
    }
  }

  // 3. 无上下文：通用文案
  return fallback
}

// ============================================================================
// 上游技术性报错拦截（微信/第三方英文原文不该给用户看）
// ============================================================================

/**
 * 「平台判定 + 明确提示」：微信登录不可用时按端给出口。
 *
 * 条件编译：H5 有手机号登录兜底，小程序/APP 没有网页手机号入口，
 * 因此文案分开写；本函数只在小程序/APP/H5 各自产物里保留自己那一支。
 */
function wechatLoginUnavailableHint() {
  // #ifdef H5
  return '微信登录暂时不可用，请改用手机号登录'
  // #endif
  // #ifdef MP-WEIXIN
  return '微信登录暂时不可用，请稍后重试或联系客服'
  // #endif
  // #ifdef APP-PLUS
  return '微信登录暂时不可用，请稍后重试'
  // #endif
  return '微信登录暂时不可用，请稍后重试'
}

/**
 * 上游技术性报错特征表。
 *
 * 背景（2026-09-24 小程序登录线上故障）：后端把微信返回的英文原文原样透传，
 * 前端拿到的是「微信登录失败: invalid appsecret, rid: 6ab60bbc-194ed15b-527f62ae」。
 * 这条文案里有中文（"微信登录失败"），会命中下面的「后端中文业务消息直接透传」分支，
 * 于是把英文 + rid + 微信内部细节一起展示给了用户，且没有任何可操作指引。
 *
 * 这里按「技术特征」而不是「中文有无」来判断，命中后统一切换成中文可操作文案。
 */
const TECHNICAL_LEAK_RULES = [
  {
    // ===== 【2026-10-26 新增】小程序码生成失败：不能再说成「微信登录不可用」 =====
    // 背景（本次实测）：朋友圈/海报分享要在海报上画小程序码，走
    // GET /product/{id}/qrcode → WxQrCodeServiceImpl 用 wx.appid / wx.app-secret 换 access_token。
    // 凭证没配或配错时（例：local 环境 system_config 缺 wechat_pay_config_appid / miniapp_app_secret，
    // 且 application-local.yml 没有 wx 段），微信返回
    //   {"errcode":40013,"errmsg":"invalid appid rid: xxx"}
    // 后端把这个 errmsg 原样拼进业务异常（原文形如「获取微信Access Token失败: invalid appid rid: ...」），
    // 而下面「微信凭证/授权码类英文错误」规则会把它当成登录故障，统一提示
    // 「微信登录暂时不可用，请稍后重试或联系客服」—— 但此时小程序登录本身可能完全正常，
    // 用户不知道该找客服还是重试，排查方向也被带偏。
    //
    // 做法：在登录规则【之前】按"小程序码专属前缀"精确命中，给出准确文案。
    // 只认 WxQrCodeServiceImpl 独有的前缀（Access Token / 小程序码 / Short Link），
    // 真正的登录报错（如「微信登录失败: invalid appsecret」）不含这些词，仍按下面的登录文案处理。
    test: /(Access\s*Token|小程序码|Short\s*Link)/i,
    message: '小程序码生成失败，请稍后重试'
  },
  {
    // 微信凭证/授权码类英文错误（invalid appsecret / invalid appid / invalid code / invalid credential）
    test: /invalid\s+(appsecret|appid|code|credential)/i,
    message: wechatLoginUnavailableHint
  },
  {
    // 微信错误码回显（40125 等）或 rid 追踪串
    test: /\brid:\s*[0-9a-f]{6,}-/i,
    message: wechatLoginUnavailableHint
  },
  {
    test: /\berrcode\b\s*[:=]?\s*-?\d+/i,
    message: wechatLoginUnavailableHint
  },
  {
    // 中文前缀 + 英文「错误词」（如 "微信登录失败: invalid appsecret"、"上传失败: bad request"）
    // 刻意只认错误词，避免把「店铺: myshop2026」这类正常文案误伤成技术报错。
    test: /[\u4e00-\u9fa5][^，。；！？]*[:：]\s*(invalid|error|failed|failure|forbidden|unauthorized|expired|timeout|bad|missing|denied|internal|unknown)\b/i,
    message: wechatLoginUnavailableHint
  },
  {
    // Java 异常/堆栈片段漏到前端
    test: /\b(java\.|org\.springframework|Exception|Caused by|nested exception)\b/,
    message: '服务暂时不可用，请稍后重试'
  },
  {
    // 纯英文技术短语（无中文）且像代码标识符
    test: /^[A-Za-z][A-Za-z0-9_]*(\.[A-Za-z][A-Za-z0-9_]*)+$/,
    message: '服务暂时不可用，请稍后重试'
  }
]

/**
 * 判断一段文案是否属于「不该给用户看的上游技术报错」，是则返回替换文案，否则返回 null。
 *
 * @param {string} text 候选文案
 * @returns {string|null}
 */
function interceptTechnicalLeak(text) {
  if (!text || typeof text !== 'string') return null
  for (var i = 0; i < TECHNICAL_LEAK_RULES.length; i++) {
    var rule = TECHNICAL_LEAK_RULES[i]
    if (rule.test.test(text)) {
      var msg = typeof rule.message === 'function' ? rule.message() : rule.message
      return msg
    }
  }
  return null
}

// ============================================================================
// 错误类型分类
// ============================================================================

/**
 * 分类错误并返回 { category, fallbackMessage }
 */
function classifyError(err) {
  // 安全取值（不使用 ?. 确保旧版构建兼容）
  var errMsg = (err && err.errMsg) || ''
  var message = (err && err.message) || ''
  var statusCode = (err && err.statusCode) || ''
  var data = (err && err.data) || {}

  const searchText = [
    errMsg,
    message,
    String(statusCode),
    typeof err === 'string' ? err : ''
  ].join(' ')

  // 超时类
  if (/timeout|timed\s?out/i.test(searchText)) {
    return { category: 'timeout', fallback: '请求超时' }
  }

  // 网络中断类
  if (/request:fail.*interrupted/i.test(searchText)) {
    return { category: 'network', fallback: '网络连接已中断' }
  }

  // 网络取消
  if (/request:fail.*abort/i.test(searchText)) {
    return { category: 'network', fallback: '请求已取消' }
  }

  // SSL / 网络连接异常
  if (/request:fail.*ssl|dns\s?error|resolve\s?fail/i.test(searchText)) {
    return { category: 'network', fallback: '网络连接异常' }
  }

  // request:fail 通用
  if (/request:fail/i.test(searchText)) {
    return { category: 'network', fallback: '网络异常' }
  }

  // uploadFile / downloadFile 失败
  if (/uploadFile:fail|downloadFile:fail/i.test(searchText)) {
    return { category: 'network', fallback: '网络异常，操作失败' }
  }

  // 网络离线
  if (/network|offline|disconnect|unreachable/i.test(searchText)) {
    return { category: 'network', fallback: '网络连接失败' }
  }

  // 服务器错误 500/502/503/504
  const code = statusCode
  if (code === 502 || code === 503) {
    return { category: 'server', fallback: '服务暂时不可用' }
  }
  if (code === 504) {
    return { category: 'timeout', fallback: '网关超时' }
  }
  if (code && code >= 500) {
    return { category: 'server', fallback: '服务器繁忙' }
  }

  // 上游技术报错拦截：中文前缀里混着微信英文原文（"微信登录失败: invalid appsecret, rid: xxx"），
  // 或整条就是英文错误——都不给用户看（2026-09-24 小程序登录线上故障的表现之一）。
  const rawBizMsg = message || (data && data.message) || (data && data.msg) || ''
  const intercepted = interceptTechnicalLeak(rawBizMsg)
  if (intercepted) {
    return { category: 'business', fallback: intercepted }
  }

  // 后端中文业务消息
  const bizMsg = rawBizMsg
  if (bizMsg && /[\u4e00-\u9fa5]/.test(bizMsg)) {
    return { category: 'business', fallback: bizMsg }
  }

  return { category: 'unknown', fallback: '网络异常，请稍后重试' }
}

// ============================================================================
// 公开 API
// ============================================================================

/**
 * 将技术错误转换为用户可读的中文消息
 *
 * @param {Error|Object} err - 错误对象（errMsg / message / statusCode / data）
 * @param {string} [context] - 业务上下文标识：
 *   'payment' — 支付场景
 *   'form'    — 表单场景
 *   自定义字符串（如 '保存'、'删除'）— 作为动作前缀
 *   不传 — 通用文案
 * @returns {string} 用户友好的中文错误消息
 *
 * @example
 *   // 网络中断
 *   toUserMessage({ errMsg: 'request:fail interrupted' })
 *   // → "网络连接已中断"
 *
 *   // 支付超时
 *   toUserMessage({ errMsg: 'request:fail timeout' }, 'payment')
 *   // → "支付超时"
 *
 *   // 表单网络错误
 *   toUserMessage({ errMsg: 'request:fail interrupted' }, '提交')
 *   // → "提交失败，网络出错了"
 *
 *   // 服务端错误
 *   toUserMessage({ statusCode: 500 }, '提交')
 *   // → "服务出错了"
 *
 *   // 透传后端中文
 *   toUserMessage({ message: '库存不足' })
 *   // → "库存不足"
 */
export function toUserMessage(err, context) {
  if (!err) return '网络异常，请稍后重试'

  const { category, fallback } = classifyError(err)

  // 后端中文业务消息直接透传（不套场景文案）
  if (category === 'business') return fallback

  // 场景化文案
  return contextMessage(category, context, fallback)
}

/**
 * 将完整错误输出到控制台（供开发者调试，不展示给用户）
 *
 * @param {string} ctx - 调用上下文标识（如 'RequestFail'、'HandleError'）
 * @param {Error|Object} err - 原始错误对象
 */
export function logError(ctx, err) {
  var errMsg = (err && err.errMsg) || '(none)'
  var message = (err && err.message) || '(none)'
  var statusCode = (err && err.statusCode) || '(none)'
  var data = (err && err.data) || (err && err.response && err.response.data) || {}

  console.error(
    '[' + ctx + ']',
    '\n  errMsg:    ', errMsg,
    '\n  message:   ', message,
    '\n  statusCode:', statusCode,
    '\n  data:      ', JSON.stringify(data),
    '\n  raw:       ', err
  )
}
