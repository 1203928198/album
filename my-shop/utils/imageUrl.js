import { uploadUrl as defaultUploadBase } from '@/utils/BaseUrl'

/**
 * 【2026-10-29 新增｜本地开发兜底：loopback 的 https 一律降级为 http】
 *
 * <p>问题现象：小程序 Network 里图片地址是 {@code https://127.0.0.1:19999/api/files/images/xxx.jpg}，
 * 状态是 {@code (failed) write EPROTO 98…}（SSL wrong version number），列表图片因此空白；
 * 而 19999 是本地图片服务（isc-imgserver，纯 HTTP），根本没有 TLS，握手必然失败。</p>
 *
 * <p>用正则而不是 {@code new URL()}：小程序运行时不保证有 URL 构造函数，
 * 一旦没有，原来的 try/catch 会静默放过 https 地址（这也是之前"改了没效果"的原因之一）。</p>
 *
 * @param {String} url 地址
 * @returns {String} loopback 主机的 https 地址降级为 http，其它原样返回
 */
function downgradeLoopbackHttps(url) {
  if (!url) return url
  return String(url).replace(
    /^https:\/\/(127\.0\.0\.1|localhost|0\.0\.0\.0|\[::1\]|::1)(?=[:/]|$)/i,
    'http://$1'
  )
}

/**
 * 【2026-10-29 新增】把「本系统上传目录」的绝对地址重定向到 API 后端域名。
 *
 * <p>为什么需要：本地图片地址可能指向图片服务（127.0.0.1:19999），而小程序端
 * 真正稳定可达的是 API 后端（127.0.0.1:9999，接口请求都走它）。后端同样映射了
 * {@code /api/files/images/}，所以统一改到后端域名可避免"图片服务不可用/协议不对"整片空白。</p>
 *
 * <p>只处理 {@code /api/files/}、{@code /api/uploads/}、{@code /uploads/} 三类本系统路径；
 * COS/OSS/微商相册等外部图床原样保留。同样用正则实现，不依赖 URL 构造函数。</p>
 */
function rewriteLocalFileUrl(url, origin, apiBase) {
  if (!url) return url
  const matched = String(url).match(/^https?:\/\/([^/]+)(\/(?:api\/files|api\/uploads|uploads)\/.*)$/i)
  if (!matched) return url
  const urlHost = String(matched[1] || '').toLowerCase()
  const pathAndQuery = matched[2]
  // 只有当"源地址是本机（loopback）"或"源地址与目标 origin 同域"时才改写，
  // 避免把 COS/OSS 等外部图床的 /uploads/ 路径误改到 API 域名上。
  const originHost = String(origin || '').replace(/^https?:\/\//i, '').toLowerCase()
  const isLoopback = /^(127\.0\.0\.1|localhost|0\.0\.0\.0|\[::1\]|::1)(:\d+)?$/.test(urlHost)
  const sameHost = !!originHost && urlHost === originHost
  if (!isLoopback && !sameHost) return url
  if (pathAndQuery.startsWith('/api/files/') || pathAndQuery.startsWith('/api/uploads/')) {
    // 没有可用域名时必须保留原绝对地址：绝不能下发相对路径（小程序 <image> 无法解析）
    return origin ? `${origin}${pathAndQuery}` : url
  }
  const prefix = apiBase || origin || ''
  return prefix ? `${prefix}${pathAndQuery}` : url
}

export function normalizeImageUrl(input, uploadBase) {
  // 【2026-10-29】调用方没传 uploadBase 时，用环境里配置的上传域名兜底：
  // 否则「本系统上传目录」的地址会被重写成相对路径（小程序 <image> 不认），
  // 表现为图片彻底打不开（实测踩到过：地址变成 /api/files/images/... 无域名）。
  const base = uploadBase && String(uploadBase).trim() ? uploadBase : defaultUploadBase
  return downgradeLoopbackHttps(normalizeImageUrlInner(input, base))
}

function normalizeImageUrlInner(input, uploadBase) {
  if (input === null || input === undefined) return ''
  let url = String(input).trim()
  if (!url) return ''

  // 【2026-10-30 修复｜本地临时文件被拼上传域名 → 图片/分享封面裂图】
  // 问题：本地临时文件（小程序相册选择得到的 wxfile://、App 的 file://、H5 的 blob:、
  // canvas/上传中间态的 data:、App 私有目录 _doc/ 等）走到下面第 93~94 行会被当成
  // 「相对路径」拼上上传域名，变成 `https://<上传域名>/wxfile://tmp_xxx.jpg` 这种地址，
  // 请求必然 404：表现为商品列表图片空白、微信分享卡片封面裂图/被微信丢弃。
  // 这类地址只能原样交给调用方（<image> 组件、uni.share、canvas drawImage 都支持本地路径）。
  // 注意必须放在「提取内嵌 http 地址」之前：blob:https://... 也会命中那段正则，
  // 先截断会把 blob URL 破坏成普通 http 地址。
  if (/^(wxfile|file|blob|data):/i.test(url) || /^_(doc|www|downloads)\//i.test(url)) {
    return url
  }

  // 兜底兼容：后端偶发返回 "files/https://..." 或 "/api/files/https://..." 这类错误前缀
  // 统一提取真实的 http(s) 地址，避免请求变成 "/api/files/https://..."
  const embeddedHttpIndex = url.search(/https?:\/\//i)
  if (embeddedHttpIndex > 0) {
    url = url.slice(embeddedHttpIndex)
  }

  if (/^(api|file|files)\//i.test(url)) {
    url = `/${url}`
  }

  const origin = getOriginFromUploadBase(uploadBase)
  const apiBase = getApiBaseFromUploadBase(uploadBase)
  if (/^https?:\/\//i.test(url)) {
    // 受保护的外链不能仅因路径与本站相同，就把签名地址改到另一个域名。
    if (/[?&](?:q-sign[^=]*|signature|sign|token|access_token|auth_key|x-amz-[^=]*|x-oss-[^=]*|x-cos-security-token|ossaccesskeyid)=/i.test(url)) return url
    // 【2026-10-29 变更】原来这里用 new URL() 解析 pathname 再重写域名；
    // 小程序端可能没有 URL 构造函数（抛错后被 catch 静默返回原地址），
    // 于是 19999 / https 这类"能拼出来但取不到图"的地址被原样下发。改为纯正则重写。
    if (!origin && !apiBase) return url
    return rewriteLocalFileUrl(url, origin, apiBase)
  }
  if (url.startsWith('//')) return `https:${url}`

  if (url.startsWith('/')) {
    return buildAbsoluteImageUrl(url, origin, apiBase) || url
  }

  if (!uploadBase) return url
  return uploadBase.endsWith('/') ? `${uploadBase}${url}` : `${uploadBase}/${url}`
}

/** 媒体URL中的处理参数可以含逗号，不能按规格的普通逗号分割规则解析。 */
export function parseMediaList(input) {
  if (Array.isArray(input)) return input
  if (input && typeof input === 'object') return [input]
  if (typeof input !== 'string') return []
  let value = input.trim()
  if (!value) return []
  // 历史接口可能把JSON数组再编码成字符串，最多解开两层。
  for (let index = 0; index < 2; index++) {
    if (/^(https?:\/\/|\/\/|\/)/i.test(value)) break
    try {
      const parsed = JSON.parse(value)
      if (Array.isArray(parsed)) return parsed
      if (parsed && typeof parsed === 'object') return [parsed]
      if (typeof parsed !== 'string') return []
      value = parsed.trim()
    } catch (error) {
      break
    }
  }
  if (/^(https?:\/\/|\/\/|\/)/i.test(value)) {
    return value.split(/,\s*(?=(?:https?:\/\/|\/\/|\/(?:api\/)?(?:files|uploads)\/|\/static\/))/i).map(item => item.trim()).filter(Boolean)
  }
  // 保留旧接口的单引号数组；非法JSON不作为多张假图片继续请求。
  if (value.startsWith('[')) {
    try {
      const parsed = JSON.parse(value.replace(/＂/g, '"').replace(/'/g, '"').replace(/\\"/g, '"'))
      return Array.isArray(parsed) ? parsed : []
    } catch (error) {
      return []
    }
  }
  return value.split(',').map(item => item.trim().replace(/^["']|["']$/g, '')).filter(Boolean)
}

// 微商相册小宫格使用源站已验证的处理规则；带参数的地址保持原样，保留签名等信息。
export function getSzwegoGridThumbUrl(url) {
  const parts = splitMediaUrl(url)
  if (parts.query || !/^https?:\/\/xcimg\.szwego\.com\/[^?#]+\.(jpe?g|png|webp)$/i.test(parts.path)) return url
  return parts.path + '?imageMogr2/auto-orient/thumbnail/!320x320r/quality/100/format/jpg' + parts.hash
}

export function getListThumbUrl(input, uploadBase, width = 400) {
  if (input && typeof input === 'object') {
    const thumbnail = input.thumbUrl || input.thumbnail || input.thumbnailUrl
    if (thumbnail) return normalizeImageUrl(thumbnail, uploadBase)
  }
  const url = normalizeImageUrl(getMediaSource(input), uploadBase)
  if (!url) return ''
  const parts = splitMediaUrl(url)
  // 签名可能同时绑定路径和查询串。已有参数的地址不重写，优先使用服务端提供的缩略图。
  if (parts.query || getMediaType(url, uploadBase) === 'video') return url
  if (isCosMediaUrl(parts.path)) {
    return parts.path + '?imageMogr2/thumbnail/' + width + 'x/format/webp/quality/80' + parts.hash
  }
  const gridThumb = getSzwegoGridThumbUrl(url)
  if (gridThumb !== url) return gridThumb
  // 【2026-10-29 修复｜本地图片在列表里全部空白】
  // 原来这里把本地图片改写成 `/api/files/thumb/{width}/images/...`，由后端
  // FileThumbnailController 按需生成缩略图。但图片地址走的是**图片服务**
  // （本地是 isc-imgserver 假 CDN，端口 19999；线上是宝塔静态站点），
  // 它只映射了 `/api/files/images/`，没有 `/api/files/thumb/` 这个 location，
  // 于是所有图片缩略图请求都是 nginx 404 → 列表里图片全空白
  // （视频之所以还能显示，是因为视频封面用的是真实存在的 `.jpeg` 原图路径）。
  // 因此：本地存储的图片直接返回原图地址，不再走缩略图接口；
  // 云存储（COS/OSS）的缩略参数逻辑保持不变。
  // 若后续部署环境补齐了 `/api/files/thumb/` 的转发（或改用 uploads/images 下的静态缩略图），
  // 可在此恢复该改写。
  return url
}

/**
 * 判断媒体类型：image 或 video（按 URL 后缀判定，大小写不敏感）
 * @param input 原始值（字符串或含 url 字段的对象）
 * @param uploadBase 上传基础地址
 * @returns {String} 'video' | 'image'
 */
export function getMediaType(input, uploadBase) {
	if (input === null || input === undefined) return 'image';
	if (typeof input === 'object' && input.fileType === 'video') return 'video';
	const raw = getMediaSource(input);
	const url = typeof raw === 'string' ? normalizeImageUrl(raw.trim(), uploadBase) : '';
	if (!url) return 'image';
	if (isVideoSnapshotUrl(url)) return 'image';
	const cleanUrl = url.split('?')[0].split('#')[0].toLowerCase();
	// 抽帧图片也可能放在 video 目录，明确的图片后缀优先于目录名。
	if (/\.(jpe?g|png|webp|gif|bmp|svg|ico|tiff|psd)$/i.test(cleanUrl)) return 'image';
	// 口径与「我的」页 isVideoUrl 一致：视频扩展名，或路径含 /video/（兼容无扩展名的视频地址）
	return /\.(mp4|mov|m4v|avi|mkv|webm|m3u8|flv|wmv|3gp|rmvb|rm)$/i.test(cleanUrl) || /\/videos?\//i.test(cleanUrl)
		? 'video'
		: 'image';
}

/**
 * 视频封面缺失时的默认图，与「我的」页商品列表（defaultVideoCoverImage）保持一致
 */
export const DEFAULT_VIDEO_COVER = '/static/default_video_cover.jpg';

/**
 * 获取视频封面地址（与 subpages/user 商品列表 getVideoCoverUrl 同一套口径）：
 * - 本地及已确认的平台文件（/api/files/）：后缀替换为 .jpeg（服务端抽帧同路径 jpeg）
 * - 腾讯云 COS：数据万象快照参数
 * - 已知 OSS：OSS 视频截帧参数
 * - 未知源站或签名视频：必须使用明确的封面，不尝试猜测截帧接口
 * @param videoUrl 视频地址（字符串或对象）
 * @param uploadBase 上传基础地址
 * @returns {String}
 */
export function getVideoPosterUrl(videoUrl, uploadBase) {
	if (videoUrl === null || videoUrl === undefined) return '';
	if (typeof videoUrl === 'object' && !Array.isArray(videoUrl)) {
		const candidates = [videoUrl.coverUrl, videoUrl.thumbUrl, videoUrl.poster, videoUrl.thumbnailUrl, videoUrl.cover];
		for (let index = 0; index < candidates.length; index++) {
			const candidate = candidates[index];
			const cover = typeof candidate === 'string'
				? (candidate.startsWith('/static/') ? candidate : normalizeVideoPosterSourceUrl(candidate, uploadBase)) : '';
			// 某些旧记录把视频本身写入封面字段，不能让 image 再下载一次原视频。
			if (cover && (getMediaType(cover, uploadBase) !== 'video' || isVideoSnapshotUrl(cover))) return cover;
		}
	}
	const source = getMediaSource(videoUrl);
	if (typeof source !== 'string' || !source.trim()) return '';
	const raw = source.trim();
	const url = normalizeVideoPosterSourceUrl(raw, uploadBase);
	if (!url) return '';
	if (isVideoSnapshotUrl(url)) return url;
	const parts = splitMediaUrl(url);
	if (parts.query || getMediaType(videoUrl, uploadBase) !== 'video') return '';
	if (isCosMediaUrl(parts.path)) {
		return parts.path + '?ci-process=snapshot&time=1&format=jpg&width=720' + parts.hash;
	}
	const sourceIsAbsolute = /^(https?:)?\/\//i.test(raw);
	const sourceOrigin = getMediaOrigin(raw);
	const uploadOrigin = getMediaOrigin(uploadBase);
	const sourceIsLocal = !sourceIsAbsolute || (sourceOrigin && uploadOrigin && sourceOrigin === uploadOrigin);
	if (isPlatformFileUrl(raw) || (sourceIsLocal && (parts.path.includes('/api/files/') || parts.path.includes('/files/')))) {
		return /\.(mp4|mov|m4v|avi|mkv|webm|m3u8)$/i.test(parts.path)
			? parts.path.replace(/\.(mp4|mov|m4v|avi|mkv|webm|m3u8)$/i, '.jpeg') + parts.hash
			: '';
	}
	if (/(^|\.)oss-[a-z0-9-]+\.aliyuncs\.com$/i.test(getMediaHost(parts.path))) {
		return parts.path + '?x-oss-process=video/snapshot,t_1000,w_720,h_0,f_jpg' + parts.hash;
	}
	// 微商相册 szwego（xcimg.szwego.com，底层走阿里云 OSS/CDN）：尝试用 OSS 视频截帧参数取首帧封面
	if (/(^|\.)szwego\.com$/i.test(getMediaHost(parts.path))) {
		return parts.path + '?x-oss-process=video/snapshot,t_1000,w_720,h_0,f_jpg' + parts.hash;
	}
	return '';
}

// 当前及历史上传环境的文件源；只认可同一套 /api/files/ 抽帧路由，不能对第三方外链猜测封面。
const PLATFORM_FILE_HOSTS = ['q.100xc.top', 'qaw.wwyxc.xyz', 'q.wwyxc.xyz', '111.228.53.158'];

function isPlatformFileUrl(input) {
  const match = /^(?:https?:)?\/\/([^/?#]+)(\/[^?#]*)/i.exec(typeof input === 'string' ? input : '');
  return !!match && PLATFORM_FILE_HOSTS.includes(match[1].toLowerCase()) && match[2].startsWith('/api/files/');
}

function normalizeVideoPosterSourceUrl(input, uploadBase) {
  const source = typeof input === 'string' ? input.trim() : '';
  // 平台历史资源仍由原服务器提供，切到本地接口会丢失已有的封面；保持签名与查询参数完整。
  if (isPlatformFileUrl(source)) return source.startsWith('//') ? `https:${source}` : source;
  return normalizeImageUrl(source, uploadBase);
}

function getMediaSource(input) {
  if (input && typeof input === 'object' && !Array.isArray(input)) {
    return input.fileUrl || input.filePath || input.url || input.path || input.src || ''
  }
  return input
}

function splitMediaUrl(input) {
  const value = typeof input === 'string' ? input : ''
  const hashIndex = value.indexOf('#')
  const beforeHash = hashIndex < 0 ? value : value.slice(0, hashIndex)
  const queryIndex = beforeHash.indexOf('?')
  return {
    path: queryIndex < 0 ? beforeHash : beforeHash.slice(0, queryIndex),
    query: queryIndex < 0 ? '' : beforeHash.slice(queryIndex),
    hash: hashIndex < 0 ? '' : value.slice(hashIndex)
  }
}

function getMediaHost(url) {
  const match = /^https?:\/\/([^/?#]+)/i.exec(url)
  return match ? match[1].split(':')[0].toLowerCase() : ''
}

// 微信运行环境不一定提供浏览器URL构造器，同源判定不能依赖它或比较两个空值。
function getMediaOrigin(input) {
  const match = /^(https?:)?\/\/([^/?#]+)/i.exec(typeof input === 'string' ? input : '')
  return match ? (match[1] || 'https:').toLowerCase() + '//' + match[2].toLowerCase() : ''
}

function isCosMediaUrl(url) {
  return /(^|\.)myqcloud\.com$/i.test(getMediaHost(url))
}

function isVideoSnapshotUrl(url) {
  return /[?&](ci-process=snapshot|x-oss-process=video(?:\/|%2f)snapshot)(?:[,&/]|$)/i.test(splitMediaUrl(url).query)
}

function buildAbsoluteImageUrl(pathname, origin, apiBase) {
  if (!pathname) return ''
  if (pathname.startsWith('/api/files/') || pathname.startsWith('/api/uploads/')) {
    return origin ? `${origin}${pathname}` : pathname
  }
  if (pathname.startsWith('/uploads/')) {
    return apiBase ? `${apiBase}${pathname}` : (origin ? `${origin}${pathname}` : pathname)
  }
  return origin ? `${origin}${pathname}` : pathname
}

function getOriginFromUploadBase(uploadBase) {
  if (!uploadBase) return ''
  const base = String(uploadBase).trim()
  if (!base) return ''
  if (/^https?:\/\//i.test(base)) {
    try {
      return new URL(base).origin
    } catch (error) {
      return getMediaOrigin(base)
    }
  }
  return ''
}

function getApiBaseFromUploadBase(uploadBase) {
  if (!uploadBase) return ''
  const base = String(uploadBase).trim()
  if (!base) return ''
  return base
    .replace(/\/api\/files\/?$/i, '/api')
    .replace(/\/files\/?$/i, '')
    .replace(/\/$/, '')
}
