/**
 * 文本自动换行绘制
 * @param {Object} ctx canvas 上下文
 * @param {string} text 文本
 * @param {number} x 起点 x
 * @param {number} y 起点 y
 * @param {number} maxWidth 最大宽度
 * @param {number} lineHeight 行高
 * @param {number} maxLines 最大行数
 */
export function drawText(ctx, text, x, y, maxWidth, lineHeight, maxLines) {
	const chars = String(text || '').split('')
	let line = ''
	let lineCount = 0
	for (let i = 0; i < chars.length; i++) {
		const testLine = line + chars[i]
		const metrics = ctx.measureText(testLine)
		if (metrics.width > maxWidth && i > 0) {
			if (lineCount >= maxLines - 1) {
				line = line.substring(0, line.length - 1) + '...'
				break
			}
			ctx.fillText(line, x, y + lineCount * lineHeight)
			line = chars[i]
			lineCount++
		} else {
			line = testLine
		}
	}
	ctx.fillText(line, x, y + lineCount * lineHeight)
}

/**
 * 绘制圆角矩形路径
 * @param {Object} ctx canvas 上下文
 * @param {number} x
 * @param {number} y
 * @param {number} w
 * @param {number} h
 * @param {number} r
 */
export function drawRoundRect(ctx, x, y, w, h, r) {
	const radius = Math.min(r, w / 2, h / 2)
	ctx.beginPath()
	ctx.moveTo(x + radius, y)
	ctx.arcTo(x + w, y, x + w, y + h, radius)
	ctx.arcTo(x + w, y + h, x, y + h, radius)
	ctx.arcTo(x, y + h, x, y, radius)
	ctx.arcTo(x, y, x + w, y, radius)
	ctx.closePath()
}

/**
 * 绘制圆角图片
 * @param {Object} ctx
 * @param {string} path 本地图片路径
 * @param {number} x
 * @param {number} y
 * @param {number} w
 * @param {number} h
 * @param {number} r
 */
export function drawRoundImage(ctx, path, x, y, w, h, r) {
	ctx.save()
	drawRoundRect(ctx, x, y, w, h, r)
	ctx.clip()
	if (path) {
		ctx.drawImage(path, x, y, w, h)
	} else {
		ctx.setFillStyle('#eeeeee')
		ctx.fillRect(x, y, w, h)
	}
	ctx.restore()
}

/**
 * 绘制圆角 cover 模式图片（等比裁剪填满，不变形）
 * @param {Object} ctx
 * @param {Object} image 图片对象 { path, width, height }
 * @param {number} x
 * @param {number} y
 * @param {number} w
 * @param {number} h
 * @param {number} r
 */
export function drawRoundImageCover(ctx, image, x, y, w, h, r) {
	ctx.save()
	drawRoundRect(ctx, x, y, w, h, r)
	ctx.clip()
	drawImageCover(ctx, image, x, y, w, h)
	ctx.restore()
}

/**
 * 绘制圆角 contain 模式图片（等比缩放完整显示，不裁剪、不变形）
 * 与 cover 的区别：cover 会裁掉超出目标框的部分，contain 则把整张图缩进框内，
 * 剩余区域用底色填充。海报主图必须保证商品完整可见，因此使用 contain。
 * @param {Object} ctx canvas 上下文
 * @param {Object} image 图片对象 { path, width, height }
 * @param {number} x 目标区域左上角 x
 * @param {number} y 目标区域左上角 y
 * @param {number} w 目标区域宽度
 * @param {number} h 目标区域高度
 * @param {number} r 圆角半径
 * @param {string} [bgColor] 图片未铺满时的填充底色，默认白色
 */
export function drawRoundImageContain(ctx, image, x, y, w, h, r, bgColor = '#ffffff') {
	if (!image || !image.path) {
		return
	}
	ctx.save()
	drawRoundRect(ctx, x, y, w, h, r)
	ctx.clip()
	try {
		const srcW = image.width || 1
		const srcH = image.height || 1
		// 取较小缩放比：保证整张图都能放进目标区域，不会被裁掉
		const scale = Math.min(w / srcW, h / srcH)
		const drawW = srcW * scale
		const drawH = srcH * scale
		// 居中绘制：剩余空间平均分到左右/上下两侧
		const drawX = x + (w - drawW) / 2
		const drawY = y + (h - drawH) / 2
		// 先铺底色：透明 PNG 或极端比例时不会露出画布背景
		ctx.setFillStyle(bgColor)
		ctx.fillRect(x, y, w, h)
		ctx.drawImage(image.path, drawX, drawY, drawW, drawH)
	} catch (e) {
		// 绘制失败时保留底色，避免海报出现黑色空洞
		console.error('[canvasUtils] contain 绘制图片失败:', e)
	}
	ctx.restore()
}

/**
 * cover 模式绘制图片：等比缩放并裁剪，填满目标区域
 * @param {Object} ctx
 * @param {Object} image 图片对象 { path, width, height }
 * @param {number} x
 * @param {number} y
 * @param {number} w
 * @param {number} h
 */
export function drawImageCover(ctx, image, x, y, w, h) {
	if (!image || !image.path) {
		return
	}
	try {
		const srcW = image.width || 1
		const srcH = image.height || 1
		// 取较大缩放比，确保图片填满目标区域
		const scale = Math.max(w / srcW, h / srcH)
		const drawW = srcW * scale
		const drawH = srcH * scale
		const drawX = x + (w - drawW) / 2
		const drawY = y + (h - drawH) / 2
		// 先裁剪到目标宫格区域，避免 cover 缩放后的图片溢出到相邻格子
		ctx.save()
		ctx.beginPath()
		ctx.rect(x, y, w, h)
		ctx.clip()
		ctx.drawImage(image.path, drawX, drawY, drawW, drawH)
		ctx.restore()
	} catch (e) {
		// 失败时不填充灰色
	}
}

/**
 * 根据图片数量获取拼图行列布局
 * 参考微信朋友圈发图规则：最多 3 列，每格等大正方形，末行左对齐
 * @param {number} count
 * @returns {{cols: number, rows: number, spans: Array}}
 */
export function getPuzzleLayout(count) {
	if (count <= 0) return { cols: 1, rows: 1, spans: [] }
	const cols = Math.min(count, 3)
	const rows = Math.ceil(count / 3)
	return { cols, rows, spans: [] }
}

/**
 * 绘制拼图图片（微信朋友圈风格：最多 3 列，每格等大，末行左对齐）
 *
 * 【2026-10-26 需求「拼图分享，未勾选小程序码：去除宫格白边」】
 * 原来格间距 gap 写死 4px，配合上层 10px 白底 padding 与 16px 圆角，
 * 导出图里每格之间/四周会出现明显白边。现在把 gap 提成可选参数：
 * - 带小程序码的海报仍用默认 4px（版面里需要细白线分隔，观感不变）；
 * - 「未勾选小程序码」的纯图拼图由调用方传 0，配合 r=0、padding=0 实现无缝铺满。
 *
 * @param {Object} ctx
 * @param {Array<{path, width, height}>} images 图片对象数组
 * @param {number} x
 * @param {number} y
 * @param {number} w
 * @param {number} h
 * @param {number} r 整体圆角（0 = 直角，贴边时不会露出底色）
 * @param {number} [gap=4] 每格之间的间距（0 = 无白边）
 */
export function drawPuzzleRoundImage(ctx, images, x, y, w, h, r, gap = 4) {
	ctx.save()
	drawRoundRect(ctx, x, y, w, h, r)
	ctx.clip()

	const validImages = (images || []).filter(img => img && img.path)
	const count = validImages.length
	const layout = getPuzzleLayout(count)
	const cols = layout.cols
	const rows = layout.rows
	const safeGap = Number(gap) > 0 ? Number(gap) : 0
	const contentW = w - (cols - 1) * safeGap
	const contentH = h - (rows - 1) * safeGap
	const cellW = contentW / cols
	const cellH = contentH / rows

	for (let i = 0; i < count; i++) {
		const row = Math.floor(i / cols)
		const col = i % cols
		const cx = x + col * (cellW + safeGap)
		const cy = y + row * (cellH + safeGap)
		drawImageCover(ctx, validImages[i], cx, cy, cellW, cellH)
	}

	ctx.restore()
}
