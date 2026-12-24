import { getBaseURL, getLocalApiOrigin } from '@/config/env'

export function getFileNameFromHeaders(headers) {
  const disposition = headers['content-disposition'];
  if (disposition) {
    const utf8FilenameRegex = /filename\*=UTF-8''([\w%\-\.]+)(?:; ?|$)/i;
    const asciiFilenameRegex = /filename=(["']?)(.*?[^\\])\1(?:; ?|$)/i;
    
    let fileName = disposition.match(utf8FilenameRegex);
    if (fileName && fileName[1]) {
      return decodeURIComponent(fileName[1]);
    }
    
    fileName = disposition.match(asciiFilenameRegex);
    if (fileName && fileName[2]) {
      return fileName[2];
    }
  }
  return null;
}

export function parseTime(time, cFormat) {
  if (arguments.length === 0) {
    return null
  }
  const format = cFormat || '{y}-{m}-{d} {h}:{i}:{s}'
  let date
  if (typeof time === 'undefined' || time === null || time === 'null') {
    return ''
  } else if (typeof time === 'object') {
    date = time
  } else {
    if ((typeof time === 'string') && (/^[0-9]+$/.test(time))) {
      time = parseInt(time)
    }
    if ((typeof time === 'number') && (time.toString().length === 10)) {
      time = time * 1000
    }
    date = new Date(time)
  }
  const formatObj = {
    y: date.getFullYear(),
    m: date.getMonth() + 1,
    d: date.getDate(),
    h: date.getHours(),
    i: date.getMinutes(),
    s: date.getSeconds(),
    a: date.getDay()
  }
  const time_str = format.replace(/{(y|m|d|h|i|s|a)+}/g, (result, key) => {
    let value = formatObj[key]
    // Note: getDay() returns 0 on Sunday
    if (key === 'a') { return ['日', '一', '二', '三', '四', '五', '六'][value ] }
    if (result.length > 0 && value < 10) {
      value = '0' + value
    }
    return value || 0
  })
  return time_str
}

// Base64 转换为 Blob
export function base64ToBlob(base64Data, mimeType) {
  // 解码 Base64 字符串
  const byteCharacters = atob(base64Data); // 解码 Base64
  const byteArrays = [];
  
  // 将解码后的字节数据转换为 Blob
  for (let offset = 0; offset < byteCharacters.length; offset += 1024) {
    const slice = byteCharacters.slice(offset, offset + 1024);
    const byteNumbers = new Array(slice.length);
    for (let i = 0; i < slice.length; i++) {
      byteNumbers[i] = slice.charCodeAt(i);
    }
    const byteArray = new Uint8Array(byteNumbers);
    byteArrays.push(byteArray);
  }
  
  // 返回 Blob 对象
  return new Blob(byteArrays, { type: mimeType });
}

// 下载 Blob 文件
export function downloadBlob(blob, filename) {
  // 创建一个临时的下载链接
  const link = document.createElement('a');
  link.href = URL.createObjectURL(blob);
  link.download = filename;
  link.click(); // 自动点击链接进行下载
  URL.revokeObjectURL(link.href); // 清理 URL 对象
}

export function deepClone(source) {
  if (!source && typeof source !== 'object') {
    throw new Error('error arguments', 'deepClone')
  }
  const targetObj = source.constructor === Array ? [] : {}
  Object.keys(source).forEach(keys => {
    if (source[keys] && typeof source[keys] === 'object') {
      targetObj[keys] = deepClone(source[keys])
    } else {
      targetObj[keys] = source[keys]
    }
  })
  return targetObj
}

function isLocalHost(hostname) {
  return hostname === 'localhost' || hostname === '127.0.0.1'
}

function rewriteAssetPathForLocal(pathname) {
  if (typeof pathname !== 'string') return pathname
  if (pathname.startsWith('/uploads/')) {
    return `/api${pathname}`
  }
  return pathname
}

export function getApiOrigin() {
  const fallbackOrigin = typeof window !== 'undefined' ? window.location.origin : ''
  const baseURL = getBaseURL() || ''

  if (!baseURL) return fallbackOrigin

  if (/^https?:\/\//i.test(baseURL)) {
    try {
      const url = new URL(baseURL)
      return `${url.protocol}//${url.host}`
    } catch (e) {
      return fallbackOrigin
    }
  }

  return fallbackOrigin
}

export function resolveAssetUrl(rawUrl, assetOrigin) {
  if (!rawUrl || typeof rawUrl !== 'string') return ''

  const value = rawUrl.trim()
  if (!value) return ''

  let normalized = value

  if (/^data:/i.test(normalized) || /^blob:/i.test(normalized)) {
    return normalized
  }

  normalized = normalized.replace(/\\/g, '/')

  const embeddedHttpIndex = normalized.search(/https?:\/\//i)
  if (embeddedHttpIndex > 0) {
    normalized = normalized.slice(embeddedHttpIndex)
  }

  const uploadsIndex = normalized.toLowerCase().indexOf('/uploads/')
  if (uploadsIndex > 0) {
    normalized = normalized.slice(uploadsIndex)
  }

  if (normalized.startsWith('./uploads/')) {
    normalized = normalized.slice(1)
  }

  if (/^(api|file|files)\//i.test(normalized)) {
    normalized = `/${normalized}`
  }

  const currentOrigin = typeof window !== 'undefined' ? window.location.origin : ''
  const currentHostname = typeof window !== 'undefined' ? window.location.hostname : ''
  const apiOrigin = getApiOrigin()
  const localApiOrigin = getLocalApiOrigin()
  const preferredOrigin = assetOrigin || (isLocalHost(currentHostname)
    ? (localApiOrigin || apiOrigin || currentOrigin)
    : (apiOrigin || currentOrigin))

  if (/^https?:\/\//i.test(normalized)) {
    try {
      const url = new URL(normalized)
      if (isLocalHost(currentHostname) && !isLocalHost(url.hostname)) {
        const rewrittenPathname = rewriteAssetPathForLocal(url.pathname)
        if (preferredOrigin && (rewrittenPathname !== url.pathname || url.pathname.startsWith('/api/'))) {
          return `${preferredOrigin}${rewrittenPathname}${url.search}${url.hash}`
        }
      }
      if (isLocalHost(url.hostname)) {
        if (preferredOrigin) {
          return `${preferredOrigin}${url.pathname}${url.search}${url.hash}`
        }
      }
      return url.toString()
    } catch (e) {
      return normalized
    }
  }

  if (normalized.startsWith('/api/')) {
    return `${preferredOrigin}${normalized}`
  }

  if (normalized.startsWith('/')) {
    if (isLocalHost(currentHostname)) {
      normalized = rewriteAssetPathForLocal(normalized)
    }
    return `${preferredOrigin}${normalized}`
  }

  return `${preferredOrigin}/${normalized.replace(/^\/+/, '')}`
}
