/**
 * 图片加载器
 * 负责：网络图片下载、本地图片信息获取、base64 转本地文件
 */

/**
 * 获取图片信息（本地路径）
 * @param {string} src
 * @returns {Promise<{path: string, width: number, height: number}>}
 */
export function getImageInfo(src) {
	return new Promise((resolve, reject) => {
		uni.getImageInfo({
			src,
			success: resolve,
			fail: reject
		})
	})
}

/**
 * 解析 base64 data URL
 * @param {string} input
 * @returns {{ext: string, mime: string, base64: string} | null}
 */
function parseBase64DataUrl(input) {
	const raw = String(input || '').trim()
	if (!raw) return null

	const match = raw.match(/^data:image\/([a-zA-Z0-9+]+);base64,(.*)$/)
	if (!match) return null

	const ext = (match[1] || 'png').replace('jpeg', 'jpg')
	return {
		ext,
		mime: `image/${match[1] || 'png'}`,
		base64: match[2] || ''
	}
}

/**
 * 海报小程序码本地文件名（固定名称，每次覆盖写，避免每次分享生成新文件导致缓存膨胀）
 */
const POSTER_QR_FILENAME = 'poster_qr.png'

/**
 * 【2026-10-30 新增｜大微信分享秒级响应】内容寻址的小程序码文件名前缀。
 *
 * 为什么需要它：小程序码接口返回的是 base64，必须落成本地文件才能 drawImage。
 * 改动前所有码都写进同一个 `poster_qr.png`（固定名覆盖写），一旦把「路径」缓存下来
 * （posterCache 会缓存路径以避免重复生成），换商品后同一路径的内容已经被新码覆盖，
 * 旧商品的缓存就会指向新商品的码 —— 海报上的码画错，属于事故级问题。
 * 因此这里改为「按内容命名」：不同码 → 不同文件，路径可安全缓存；同一份码 → 同一路径，重复写也幂等。
 * 前缀刻意**不以 `poster_qr_` 开头**：cleanupStalePosterQr 的清理正则是 `^poster_qr_.+`，
 * 若沿用该前缀会把正在被缓存引用的文件一起删掉。
 */
const POSTER_QR_ASSET_PREFIX = 'posterqr2_'

/**
 * 本地最多保留多少个「内容寻址」的小程序码文件（按写入顺序淘汰最旧的）。
 * 单张约 20~60KB，12 个最多约 700KB，足以覆盖「一个店主连续分享十几个商品」的场景。
 */
const MAX_POSTER_QR_ASSET_FILES = 12

/** 本次进程已写出的内容寻址文件路径（按写入顺序，超出上限时删最旧的） */
const posterQrAssetFilePaths = []

/**
 * 计算 base64 内容的短哈希（djb2），用于生成稳定的文件名。
 * 不引入 crypto：小程序 / App / H5 均有该算法，且这里只要求「同一内容同名、不同内容基本不同名」。
 * @param {string} text 已去掉 data URL 前缀的 base64 串
 * @returns {string} 36 进制短哈希
 */
function hashBase64Content(text) {
	let hash = 5381
	const str = String(text || '')
	for (let i = 0; i < str.length; i++) {
		hash = ((hash << 5) + hash + str.charCodeAt(i)) | 0
	}
	return (hash >>> 0).toString(36)
}

/**
 * 删除一个本地文件（小程序 / App 双端兼容，失败静默）。
 * @param {string} filePath 绝对/用户目录路径
 */
function unlinkLocalFile(filePath) {
	if (!filePath) return
	// #ifdef MP-WEIXIN || MP-TOUTIAO
	try {
		const fsm = typeof uni !== 'undefined' && uni.getFileSystemManager ? uni.getFileSystemManager() : null
		if (fsm) fsm.unlink({ filePath, fail: () => {} })
	} catch (e) { /* ignore */ }
	// #endif

	// #ifdef APP-PLUS
	try {
		if (typeof plus === 'undefined' || typeof plus.io === 'undefined') return
		plus.io.resolveLocalFileSystemURL(filePath, (entry) => {
			try { entry.remove(() => {}, () => {}) } catch (e) { /* ignore */ }
		}, () => {})
	} catch (e) { /* ignore */ }
	// #endif
}

/**
 * 记录新写出的内容寻址文件，并按数量上限淘汰最旧的（保持本地目录不无限增长）。
 * @param {string} filePath 刚写入完成的文件路径
 */
function trackPosterQrAssetFile(filePath) {
	if (!filePath) return
	posterQrAssetFilePaths.push(filePath)
	while (posterQrAssetFilePaths.length > MAX_POSTER_QR_ASSET_FILES) {
		unlinkLocalFile(posterQrAssetFilePaths.shift())
	}
}

/**
 * 清理历史遗留的海报小程序码文件（poster_qr_*.png，含旧版时间戳命名），仅保留最新覆盖写的那一份。
 * 每次生成海报前调用，避免 USER_DATA_PATH / _doc 目录下累积大量废弃文件。
 *
 * 注意：只会匹配 `poster_qr_` 前缀的旧命名；新版内容寻址文件使用 `posterqr2_` 前缀，不会被这里删除
 * （它们可能正被 posterCache 的路径缓存引用）。
 */
function cleanupStalePosterQr() {
	// #ifdef MP-WEIXIN || MP-TOUTIAO
	try {
		const fsm = typeof uni !== 'undefined' && uni.getFileSystemManager ? uni.getFileSystemManager() : null
		const userPath = (typeof uni !== 'undefined' && uni.env && uni.env.USER_DATA_PATH) ||
			(typeof wx !== 'undefined' && wx.env && wx.env.USER_DATA_PATH) ||
			''
		if (!fsm || !userPath) return
		fsm.readdir({
			dirPath: userPath,
			success: (dirRes) => {
				;(dirRes.files || []).forEach((file) => {
					if (typeof file === 'string' && /^poster_qr_.+\.\w+$/.test(file)) {
						try {
							fsm.unlink({
								filePath: `${userPath}/${file}`,
								fail: () => {}
							})
						} catch (e) { /* ignore */ }
					}
				})
			},
			fail: () => {}
		})
	} catch (e) { /* ignore */ }
	// #endif

	// #ifdef APP-PLUS
	try {
		if (typeof plus === 'undefined' || typeof plus.io === 'undefined') return
		plus.io.requestFileSystem(plus.io.PUBLIC_DOCUMENTS, (fs) => {
			fs.root.createReader().readEntries((entries) => {
				;(entries || []).forEach((entry) => {
					if (entry.isFile && /^poster_qr_.+\.\w+$/.test(entry.name)) {
						try {
							entry.remove(() => {}, () => {})
						} catch (e) { /* ignore */ }
					}
				})
			}, () => {})
		}, () => {})
	} catch (e) { /* ignore */ }
	// #endif
}

/**
 * 将 base64 数据写入本地文件（兼容小程序与 App）
 * @param {string} filePath
 * @param {string} base64
 * @param {string} mime
 * @returns {Promise<string>} 成功返回 filePath，失败返回空字符串
 */
function writeBase64ToFile(filePath, base64, mime) {
	return new Promise((resolve) => {
		// #ifdef MP-WEIXIN || MP-TOUTIAO
		const fsm = typeof uni !== 'undefined' && uni.getFileSystemManager ? uni.getFileSystemManager() : null
		if (!fsm) {
			console.error('[imageLoader] 当前环境不支持文件系统管理器')
			return resolve('')
		}
		fsm.writeFile({
			filePath,
			data: base64,
			encoding: 'base64',
			success: () => resolve(filePath),
			fail: (err) => {
				console.error('[imageLoader] base64 写入本地失败:', err)
				resolve('')
			}
		})
		// #endif

		// #ifdef APP-PLUS
		const bitmap = new plus.nativeObj.Bitmap()
		bitmap.loadBase64Data(`data:${mime};base64,${base64}`, () => {
			bitmap.save(filePath, {}, () => {
				bitmap.clear()
				resolve(filePath)
			}, (err) => {
				bitmap.clear()
				console.error('[imageLoader] App 端 base64 保存图片失败:', err)
				resolve('')
			})
		}, (err) => {
			bitmap.clear()
			console.error('[imageLoader] App 端 base64 加载失败:', err)
			resolve('')
		})
		// #endif

		// #ifndef MP-WEIXIN || MP-TOUTIAO || APP-PLUS
		console.warn('[imageLoader] 当前平台不支持 base64 转本地文件')
		resolve('')
		// #endif
	})
}

/**
 * base64 data URL 转换为本地文件路径
 * APP/小程序端：写入本地临时文件供 canvas 绘制；H5 端：canvas 原生支持 data URL，直接返回原地址
 *
 * 【2026-10-30 变更｜大微信分享秒级响应】新增 `options.contentAddressed`：
 * - false（默认，保持旧行为）：写入固定文件名 poster_qr.png，每次覆盖写，路径不可跨商品缓存；
 * - true：按 base64 内容哈希命名（posterqr2_<hash>.png），不同内容 → 不同文件，
 *   因此「路径」可以被 posterCache 安全缓存（同一商品重复分享直接命中，且不会串码）。
 * 小程序码走 true（见 qrCodeService），其它历史调用方不传则行为不变。
 *
 * @param {string} dataUrl base64 data URL
 * @param {Object} [options]
 * @param {boolean} [options.contentAddressed=false] 是否按内容哈希命名文件
 * @returns {Promise<string>} 本地文件路径（H5 直接返回 dataUrl；失败返回空字符串）
 */
export function convertDataUrlToFilePath(dataUrl, options = {}) {
	return new Promise((resolve) => {
		const info = parseBase64DataUrl(dataUrl)
		if (!info || !info.base64) return resolve('')

		// #ifdef H5
		// H5 端 canvas 原生支持绘制 base64 data URL，无需转换，直接返回原地址
		resolve(dataUrl)
		return
		// #endif

		const contentAddressed = options && options.contentAddressed === true
		// 内容寻址：文件名由内容决定 → 同一份码永远同一路径，不同码不会互相覆盖
		const fileName = contentAddressed
			? `${POSTER_QR_ASSET_PREFIX}${hashBase64Content(info.base64)}.png`
			: `${POSTER_QR_FILENAME}`
		let filePath = ''

		// #ifdef APP-PLUS
		filePath = `_doc/${fileName}`
		// #endif

		// #ifdef MP-WEIXIN
		const userPath = (typeof uni !== 'undefined' && uni.env && uni.env.USER_DATA_PATH) ||
			(typeof wx !== 'undefined' && wx.env && wx.env.USER_DATA_PATH) ||
			''
		if (!userPath) {
			console.error('[imageLoader] 无法获取用户数据目录')
			return resolve('')
		}
		filePath = `${userPath}/${fileName}`
		// #endif

		// 写前清理历史遗留的 poster_qr_* 文件（只匹配旧命名，不会删到内容寻址文件）
		cleanupStalePosterQr()
		writeBase64ToFile(filePath, info.base64, info.mime).then((written) => {
			if (written && contentAddressed) {
				// 记录并限量淘汰，避免内容寻址文件在用户目录里无限累积
				trackPosterQrAssetFile(written)
			}
			resolve(written)
		})
	})
}

/**
 * 下载/加载图片为本地路径（兼容网络图、base64、本地资源）
 * @param {string} src
 * @returns {Promise<string>}
 */
export function downloadImage(src) {
	return new Promise((resolve, reject) => {
		if (!src) {
			reject(new Error('图片地址为空'))
			return
		}
		const url = String(src).trim()

		// 本地资源直接返回
		if (url.startsWith('/static/') || url.startsWith('./') || url.startsWith('../')) {
			resolve(url)
			return
		}

		// base64 data URL 转换为本地文件
		if (url.startsWith('data:image/')) {
			convertDataUrlToFilePath(url).then(path => {
				if (path) resolve(path)
				else reject(new Error('base64 转本地文件失败'))
			})
			return
		}
		
		// 网络图片先下载到本地
		if (/^https?:\/\//i.test(url)) {
			uni.downloadFile({
				url,
				success: (res) => {
					if (res.statusCode === 200 && res.tempFilePath) {
						resolve(res.tempFilePath)
					} else {
						reject(new Error(`下载失败，statusCode: ${res.statusCode}`))
					}
				},
				fail: (err) => {
					reject(new Error(`downloadFile 失败: ${JSON.stringify(err)}`))
				}
			})
			return
		}

		// 其他情况直接尝试
		resolve(url)
	})
}

/**
 * 批量下载图片并返回图片信息对象
 * @param {Array<string>} urls
 * @returns {Promise<Array<{path: string, width: number, height: number}>>}
 */
export async function loadImagesWithInfo(urls) {
	if (!urls || urls.length === 0) return []
	const loadedImages = await Promise.all(urls.map((url, idx) => {
		return downloadImage(url).then(path => {
			return getImageInfo(path).then(info => ({
				path,
				width: info.width || 1,
				height: info.height || 1
			})).catch(() => ({ path, width: 1, height: 1 }))
		}).catch((e) => {
			console.error(`[imageLoader] 第 ${idx + 1} 张图片下载失败:`, url, e)
			return null
		})
	}))
	return loadedImages.filter(img => img && img.path)
}
