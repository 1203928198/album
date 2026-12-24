/**
 * H5 浏览器标签页标题守卫（外链 Web 店铺专用）。
 *
 * 背景（甲方 2026-10「访问店铺链接，页面标题、关键字来回闪烁」）：
 *
 * uni-h5 运行时会在**多个时机**直接给 `document.title` 赋值，用的都是
 * `pages.json` 里的 `navigationBarTitleText`（本页原为「我的商铺」，现已改为「店铺」）：
 *   1) 页面组件 created 阶段：`document.title = navigationBar.titleText`
 *      （chunk-vendors.js @1760164）
 *   2) 路由 afterEach：`document.title = u.$parent.$parent.navigationBar.titleText`
 *      （chunk-vendors.js @1584329，每次 navigateTo / redirectTo / 切页都会跑）
 *   3) `uni.setNavigationBarTitle` 调用时（同 @1378805）
 *
 * 店铺页真正想要的标题（商家配的链接标题 / 管理端默认标题）由
 * `subpages/user/user.vue#applyH5LinkMeta` 计算，但它最早也要等 `/public/shop/{后缀}`
 * 或缓存就位后才能写。于是用户看到的就是：
 *
 *     「店铺」（uni 写的） → 「平台设置12」（店铺页写的）
 *
 * 只改 `pages.json` 的值只能把中间态变短，**消除不了中间态**——两处写入是并存的。
 * 因此这里在店铺页激活期间**接管 `document.title`**：把 `Document.prototype` 上的
 * title 描述符换成我们自己的 setter，非本模块放行的写入全部丢弃；
 * 离开店铺页（组件销毁）时恢复原始描述符，其它页面完全不受影响。
 *
 * 安全性：
 *   - 只改 `document` 的 title 访问器，不动任何 DOM 结构/其它属性；
 *   - 写入被拦截时**保留当前值**，不会让标题变空白；
 *   - 释放（release）后立即还原为浏览器原生描述符，幂等可重复调用；
 *   - 非 H5 平台（小程序 / APP）本模块全部为空操作，`#ifdef H5` 保证不参与打包逻辑。
 */

/** 是否处于"接管中" */
let active = false
/** 保存浏览器原生 title 描述符（取自 Document.prototype，并回退 instance） */
let nativeDescriptor = null
/** 释放时用于还原的宿主 */
let descriptorHost = null

/**
 * 当前被放行的真实标题（我们自己写入的值）。
 * 拦截 uni 的写入时，`document.title` 的 getter 仍返回它，避免读到被丢弃的值。
 */
let currentTitle = ''

function resolveDescriptor() {
	// title 定义在 Document.prototype 上（HTMLDocument 未覆盖）；从实例向上找更稳
	let host = null
	let desc = null
	try {
		if (typeof Document !== 'undefined' && Document.prototype) {
			desc = Object.getOwnPropertyDescriptor(Document.prototype, 'title')
			if (desc) host = Document.prototype
		}
	} catch (e) {
		desc = null
	}
	if (!desc && typeof document !== 'undefined') {
		let obj = document
		// 沿原型链找，避免把实例自有属性当成原生描述符
		while (obj && obj !== Object.prototype) {
			const d = Object.getOwnPropertyDescriptor(obj, 'title')
			if (d) {
				desc = d
				host = obj
				break
			}
			obj = Object.getPrototypeOf(obj)
		}
	}
	return { host, desc }
}

/**
 * 真正写入标题（绕过守卫）。
 * @param {String} value
 */
export function forceSetTitle(value) {
	const next = value === null || value === undefined ? '' : String(value)
	currentTitle = next
	// #ifdef H5
	try {
		if (descriptorHost && nativeDescriptor && typeof nativeDescriptor.set === 'function') {
			nativeDescriptor.set.call(document, next)
			return
		}
		if (typeof document !== 'undefined') {
			// 兜底：原生描述符拿不到时用 <title> 元素直接改
			const el = document.querySelector('title')
			if (el) el.textContent = next
		}
	} catch (e) {
		/* 标题写入失败不影响页面 */
	}
	// #endif
}

/**
 * 开始接管浏览器标题。
 *
 * @param {String} initialTitle 接管时立即落定的标题（传空串表示"先用空标题占位"，
 *                              由后续 forceSetTitle 填入真正的链接标题）
 */
export function lockDocumentTitle(initialTitle) {
	// #ifdef H5
	if (typeof document === 'undefined') return false
	if (active) {
		// 已在接管中：只更新目标标题，不重复包装
		forceSetTitle(initialTitle)
		return true
	}
	const resolved = resolveDescriptor()
	if (!resolved.host || !resolved.desc || typeof resolved.desc.set !== 'function') {
		// 拿不到原生描述符时退化为"只写一次"，至少让首帧标题正确
		forceSetTitle(initialTitle)
		return false
	}
	descriptorHost = resolved.host
	nativeDescriptor = resolved.desc
	currentTitle = initialTitle === null || initialTitle === undefined ? '' : String(initialTitle)

	// 先用原生 setter 落定初始值，再替换访问器
	try {
		nativeDescriptor.set.call(document, currentTitle)
	} catch (e) {
		/* ignore */
	}

	try {
		Object.defineProperty(descriptorHost, 'title', {
			configurable: true,
			enumerable: nativeDescriptor.enumerable !== false,
			get() {
				// 直接读 <title> 的文本，保证外部读取到的是真实值
				try {
					const el = document.querySelector('title')
					return el ? el.textContent : currentTitle
				} catch (e) {
					return currentTitle
				}
			},
			set(value) {
				// 任何来源（uni 运行时 / 第三方脚本）的写入一律丢弃，保持店铺页标题不被覆盖。
				// 需要真正改标题时走 forceSetTitle。
				if (typeof console !== 'undefined' && console.debug) {
					console.debug('[h5TitleGuard] 已拦截外部标题写入:', value)
				}
			}
		})
		active = true
		return true
	} catch (e) {
		// defineProperty 失败（极少见的宿主环境）→ 退回"只写一次"
		descriptorHost = null
		nativeDescriptor = null
		return false
	}
	// #endif
	return false
}

/**
 * 结束接管，恢复浏览器原生 title 行为。
 * 幂等：可重复调用；未接管时无副作用。
 */
export function unlockDocumentTitle() {
	// #ifdef H5
	if (!active) return
	active = false
	try {
		if (descriptorHost && nativeDescriptor) {
			// 还原前把当前标题固化一次，避免还原瞬间标题跳回旧值
			Object.defineProperty(descriptorHost, 'title', {
				configurable: true,
				enumerable: nativeDescriptor.enumerable,
				get: nativeDescriptor.get,
				set: nativeDescriptor.set
			})
			nativeDescriptor.set.call(document, currentTitle)
		}
	} catch (e) {
		/* ignore */
	}
	descriptorHost = null
	nativeDescriptor = null
	// #endif
}

/** 是否处于接管状态（供调用方/单测判断） */
export function isDocumentTitleLocked() {
	return active
}

export default {
	lockDocumentTitle,
	unlockDocumentTitle,
	forceSetTitle,
	isDocumentTitleLocked
}
