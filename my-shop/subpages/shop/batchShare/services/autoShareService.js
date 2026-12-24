/**
 * 原生插件自动分享到朋友圈服务（仅 Android App）
 *
 * Android 流程：
 * 1. JS 层通过 uni.share() 打开微信朋友圈发布页并带上图片
 * 2. 调用原生插件 AutoShareModule.pasteTextToMomentsInput
 * 3. 原生插件通过无障碍服务将文案粘贴到输入框
 * 4. 可选自动点击发表按钮
 *
 * 非 Android（iOS 等）回退：
 * 1. uni.share() 打开微信朋友圈发布页
 * 2. 文案复制到剪贴板
 * 3. 提示用户手动粘贴
 */

/**
 * 判断当前是否为 Android App 平台
 */
export function isAndroidPlatform() {
	// #ifdef APP-PLUS
	try {
		const sysInfo = uni.getSystemInfoSync()
		return sysInfo.platform === 'android'
	} catch (e) {
		return false
	}
	// #endif
	return false
}

/**
 * 获取原生插件模块
 * @returns {Object|null}
 */
export function getAutoShareModule() {
	// #ifdef APP-PLUS || APP
	try {
		return uni.requireNativePlugin('AutoShareModule')
	} catch (e) {
		console.error('[autoShareService] requireNativePlugin 失败:', e)
		return null
	}
	// #endif
	return null
}

/**
 * 打开系统无障碍设置页
 */
export function openAccessibilitySettings() {
	const module = getAutoShareModule()
	if (module && typeof module.openAccessibilitySettings === 'function') {
		module.openAccessibilitySettings()
	} else {
		uni.showToast({ title: '请手动开启无障碍服务', icon: 'none' })
	}
}

/**
 * 检查无障碍服务和悬浮球权限是否都已开启
 * @returns {Promise<{code: number, enabled: boolean, accessibilityEnabled: boolean, overlayEnabled: boolean, message: string}>}
 */
export function checkPermissions() {
	return new Promise((resolve) => {
		const module = getAutoShareModule()
		if (!module || typeof module.checkPermissions !== 'function') {
			resolve({ code: -1, enabled: false, message: '原生插件不支持权限检查' })
			return
		}
		module.checkPermissions({}, (res) => {
			console.log('[autoShareService] checkPermissions:', JSON.stringify(res))
			resolve(res || { code: -1, enabled: false, message: '无返回结果' })
		})
	})
}

/**
 * 打开系统悬浮球权限设置页
 */
export function openOverlaySettings() {
	const module = getAutoShareModule()
	if (module && typeof module.openOverlaySettings === 'function') {
		module.openOverlaySettings()
	} else {
		uni.showToast({ title: '请手动开启悬浮球权限', icon: 'none' })
	}
}

/**
 * 确认无障碍服务和悬浮球权限都已开启，未开启则弹窗引导
 * @returns {Promise<boolean>}
 */
export function ensurePermissions() {
	return new Promise((resolve) => {
		// 非 Android 平台无需检查无障碍/悬浮球权限
		if (!isAndroidPlatform()) {
			resolve(true)
			return
		}
		checkPermissions().then((result) => {
			if (result && result.enabled) {
				resolve(true)
				return
			}
			const accessibilityEnabled = !!(result && result.accessibilityEnabled)
			const overlayEnabled = !!(result && result.overlayEnabled)
			let title = '需要开启权限'
			let content = ''
			if (!accessibilityEnabled && !overlayEnabled) {
				content = '全自动分享到朋友圈需要同时开启无障碍服务和悬浮球权限。'
			} else if (!accessibilityEnabled) {
				content = '全自动分享到朋友圈需要开启无障碍服务。'
			} else {
				content = '全自动分享到朋友圈需要开启悬浮球权限，用于显示分享进度。'
			}
			uni.showModal({
				title,
				content,
				confirmText: '去开启',
				cancelText: '取消',
				success: (res) => {
					if (res.confirm) {
						if (!accessibilityEnabled) {
							openAccessibilitySettings()
						} else if (!overlayEnabled) {
							openOverlaySettings()
						}
					}
					resolve(false)
				}
			})
		})
	})
}

/**
 * 调用原生插件，在微信朋友圈发布页粘贴文案
 * @param {Object} params
 * @param {string} params.text 分享文案
 * @param {number} params.delay 延迟执行时间（毫秒），默认 1500
 * @param {number} params.retryCount 坐标尝试次数上限，默认 30
 * @param {string} params.mode 模式：'semi' 半自动（仅粘贴），'full' 全自动（粘贴+发表）
 * @param {Object} params.options 坐标与UI参数（可选），支持 inputRatioX/Y、pasteMenuX/Y、postBtnRatioX/Y、statusBarHeight、floatingButtonColor、floatingButtonSize 等
 * @returns {Promise<{code: number, message: string}>}
 */
export function pasteTextToMomentsInput({ text, delay = 1500, retryCount = 30, mode = 'semi', options = null }) {
	return new Promise((resolve) => {
		// 非 Android 平台：文案复制到剪贴板，提醒用户手动粘贴
		if (!isAndroidPlatform()) {
			if (text) {
				uni.setClipboardData({
					data: text,
					success: () => {
						resolve({ code: 0, message: '已复制到剪贴板' })
					},
					fail: () => {
						resolve({ code: 0, message: '复制失败，请手动输入文案' })
					}
				})
			} else {
				resolve({ code: 0, message: '无文案，跳过' })
			}
			return
		}

		const module = getAutoShareModule()
		if (!module || typeof module.pasteTextToMomentsInput !== 'function') {
			resolve({ code: -1, message: '原生插件 pasteTextToMomentsInput 方法不存在' })
			return
		}

		const mergedOptions = Object.assign({}, options || {})
		// 若未显式传入状态栏高度，自动从 uni-app 系统信息读取并透传给原生插件
		if (!mergedOptions.statusBarHeight) {
			try {
				const sysInfo = uni.getSystemInfoSync()
				mergedOptions.statusBarHeight = sysInfo.statusBarHeight || 0
			} catch (e) {
				console.warn('[autoShareService] 获取系统信息失败:', e)
			}
		}

		const payload = {
			text: text || '',
			delay,
			retryCount,
			mode,
			options: mergedOptions
		}

		console.log('[autoShareService] 调用 pasteTextToMomentsInput:', JSON.stringify(payload))
		module.pasteTextToMomentsInput(payload, (res) => {
			console.log('[autoShareService] pasteTextToMomentsInput:', JSON.stringify(res))
			resolve(res || { code: -1, message: '无返回结果' })
		})
	})
}

