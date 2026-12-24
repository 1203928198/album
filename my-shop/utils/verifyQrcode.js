/**
 * 将任意字符串绘制为二维码临时图片（复用 weapp-qrcode）
 * @param {Object} options
 * @param {Vue} options.vm 页面/组件实例（canvas 需 _this）
 * @param {string} options.text 二维码内容
 * @param {string} [options.canvasId='verifyQrCanvas']
 * @param {number} [options.size=200]
 * @returns {Promise<string>} tempFilePath
 */
import drawQrcode from 'weapp-qrcode'

export function drawVerifyQrcode({ vm, text, canvasId = 'verifyQrCanvas', size = 200 }) {
	return new Promise((resolve, reject) => {
		if (!vm || !text) {
			reject(new Error('缺少页面实例或二维码内容'))
			return
		}
		drawQrcode({
			width: size,
			height: size,
			canvasId,
			text: String(text),
			_this: vm,
			callback: (ok) => {
				if (!ok) {
					reject(new Error('二维码绘制失败'))
					return
				}
				setTimeout(() => {
					uni.canvasToTempFilePath({
						canvasId,
						x: 0,
						y: 0,
						width: size,
						height: size,
						destWidth: size * 2,
						destHeight: size * 2,
						fileType: 'png',
						quality: 1,
						success: (res) => resolve(res.tempFilePath),
						fail: reject
					}, vm)
				}, 120)
			}
		})
	})
}

export function saveImageToAlbum(filePath) {
	return new Promise((resolve, reject) => {
		uni.saveImageToPhotosAlbum({
			filePath,
			success: resolve,
			fail: (err) => {
				// 权限被拒时引导打开设置
				if (err && (err.errMsg || '').indexOf('auth') >= 0) {
					uni.showModal({
						title: '需要相册权限',
						content: '请允许保存图片到相册',
						success: (r) => {
							if (r.confirm) uni.openSetting({})
						}
					})
				}
				reject(err)
			}
		})
	})
}
