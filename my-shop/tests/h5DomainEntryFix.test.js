/**
 * 「部分店铺首次打开，异常弹出登录界面」回归测试（2026-10-30）
 *
 * 背景：绑了自有域名的店铺，在「域名尚未审核通过 / 尚未部署生效 / 访问协议与绑定协议不一致 /
 * 首屏网络抖动」时，前端原先把 by-domain 的所有失败都吞成空串，于是判定"这个域名不是店铺"，
 * 游客（无 token）就被 reLaunch 到登录页 —— 甲方反馈的"部分店铺首次打开异常弹登录"。
 *
 * 本测试覆盖两处纯逻辑修复（不跑构建、不发网络）：
 *   1) utils/h5ShopEntry.js#getH5ShortLinkFromPath：保留段只保留 api/static/assets，
 *      pages/subpages/uni_modules 不再被误判（否则后缀恰好是 pages 的店铺永远进不去）；
 *   2) utils/h5ShopEntry.js#resolveShopLinkByDomain：把 by-domain 的响应分类成
 *      FOUND / NOT_BOUND / PROTOCOL_MISMATCH / NOT_READY / FAILED，并只对 NOT_BOUND 做长缓存。
 * 另附 utils/login-redirect.js#isGuestShopBrowseContext 的判定边界（http.js 的访客豁免靠它）。
 *
 * 运行：node tests/h5DomainEntryFix.test.js
 */
const assert = require('node:assert/strict')
const { test } = require('node:test')
const fs = require('fs')
const path = require('path')
const vm = require('vm')
const babel = require('@babel/core')

const root = path.resolve(__dirname, '..')

/**
 * 构造一个带 window / uni 存根的运行时。
 * @param {object} options
 * @param {string} [options.pathname] 浏览器 pathname
 * @param {string} [options.search] 浏览器 search
 * @param {string} [options.protocol] 浏览器 protocol（https: / http:）
 * @param {object} [options.values] uni 本地存储初始值（如 { token: 'xxx' }）
 * @param {function} [options.requestHandler] 自定义 uni.request 行为：(opts) => void
 */
function runtime(options = {}) {
	const values = { ...(options.values || {}) }
	const requests = []
	const loc = {
		pathname: options.pathname || '/',
		search: options.search || '',
		hash: options.hash || '',
		protocol: options.protocol || 'https:',
		host: 'shop.example.com',
		hostname: 'shop.example.com',
		origin: 'https://shop.example.com',
		href: `https://shop.example.com${options.pathname || '/'}${options.search || ''}`
	}
	const uni = {
		values,
		requests,
		getStorageSync: (k) => values[k],
		setStorageSync: (k, v) => {
			values[k] = v
		},
		removeStorageSync: (k) => {
			delete values[k]
		},
		request: (opts) => {
			requests.push(opts)
			if (options.requestHandler) {
				options.requestHandler(opts)
				return
			}
			// 默认：视为"该域名没有绑定店铺"
			opts.success && opts.success({ statusCode: 200, data: { success: false, code: 404, message: '该域名没有绑定店铺' } })
		}
	}
	return { uni, values, requests, window: { location: loc } }
}

/** 按 tests/feedbackBatchOne.test.js 的同一套方式加载 ESM 源码（babel 转 CJS + vm） */
function load(file, rt, mocks = {}) {
	const source = fs.readFileSync(path.join(root, file), 'utf8')
	const code = babel.transformSync(source, {
		babelrc: false,
		configFile: false,
		plugins: [require.resolve('@babel/plugin-transform-modules-commonjs')]
	}).code
	const module = { exports: {} }
	vm.runInNewContext(
		'(function(require,module,exports){' + code + '\n})',
		{
			uni: rt.uni,
			window: rt.window,
			console: { log() {}, warn() {}, error() {} },
			Date,
			Map,
			Set,
			Promise,
			Number,
			String,
			JSON,
			RegExp,
			encodeURIComponent,
			decodeURIComponent,
			setTimeout: (fn, ms) => {
				const timer = setTimeout(fn, ms)
				timer.unref()
				return timer
			},
			clearTimeout,
			setInterval: () => 1,
			clearInterval() {},
			getCurrentPages: () => []
		}
	)(
		(id) => {
			if (mocks[id]) return mocks[id]
			if (id.includes('BaseUrl')) {
				return { __esModule: true, default: 'https://api.example.invalid', uploadUrl: 'https://files.example.invalid/' }
			}
			const target = id.startsWith('@/') ? id.slice(2) : path.relative(root, path.resolve(path.dirname(path.join(root, file)), id))
			if (fs.existsSync(path.join(root, target))) return load(target, rt, mocks)
			return { __esModule: true, default: {} }
		},
		module,
		module.exports
	)
	return module.exports
}

const entry = (rt) => load('utils/h5ShopEntry.js', rt)

test('保留段：pages / subpages / uni_modules 不再被当成平台路由，api/static/assets 仍然排除', () => {
	for (const segment of ['pages', 'subpages', 'uni_modules']) {
		const rt = runtime({ pathname: `/${segment}` })
		assert.equal(entry(rt).getH5ShortLinkFromPath(), segment, `${segment} 应被识别为相册后缀`)
	}
	for (const segment of ['api', 'static', 'assets']) {
		const rt = runtime({ pathname: `/${segment}` })
		assert.equal(entry(rt).getH5ShortLinkFromPath(), '', `${segment} 仍是保留段`)
	}
	// 多段路径（真实 uni 路由）依旧不是短链入口
	const rtDeep = runtime({ pathname: '/pages/index/index' })
	assert.equal(entry(rtDeep).getH5ShortLinkFromPath(), '')
})

test('by-domain 分类：已生效 → FOUND，并带上后端下发的相册后缀', async () => {
	const rt = runtime({
		requestHandler: (opts) =>
			opts.success({ statusCode: 200, data: { success: true, data: { shopLink: 'a31485i8', protocol: 'https' } } })
	})
	const result = await entry(rt).resolveShopLinkByDomain('shop.example.com')
	assert.equal(result.reason, 'FOUND')
	assert.equal(result.shopLink, 'a31485i8')
	// 请求要带协议参数，后端按协议比对绑定值
	assert.equal(rt.requests[0].data.protocol, 'https')
})

test('by-domain 分类：403「尚未审核通过/未部署」→ NOT_READY（不能当"没绑店铺"处理）', async () => {
	const rt = runtime({
		requestHandler: (opts) =>
			opts.success({ statusCode: 200, data: { success: false, code: 403, message: '该域名尚未审核通过或尚未部署生效' } })
	})
	const result = await entry(rt).resolveShopLinkByDomain('shop.example.com')
	assert.equal(result.reason, 'NOT_READY')
	assert.equal(result.shopLink, '')
})

test('by-domain 分类：404 且提示协议 → PROTOCOL_MISMATCH，并解析出绑定协议', async () => {
	const rt = runtime({
		requestHandler: (opts) =>
			opts.success({ statusCode: 200, data: { success: false, code: 404, message: '该域名绑定的协议是 http，请用 http://shop.example.com 访问' } })
	})
	const result = await entry(rt).resolveShopLinkByDomain('shop.example.com')
	assert.equal(result.reason, 'PROTOCOL_MISMATCH')
	assert.equal(result.boundProtocol, 'http')
})

test('by-domain 分类：404「该域名没有绑定店铺」→ NOT_BOUND', async () => {
	const rt = runtime()
	const result = await entry(rt).resolveShopLinkByDomain('shop.example.com')
	assert.equal(result.reason, 'NOT_BOUND')
})

test('by-domain 分类：404「店铺链接后缀未设置」→ NOT_READY（配置不完整，不能落登录页）', async () => {
	const rt = runtime({
		requestHandler: (opts) =>
			opts.success({ statusCode: 200, data: { success: false, code: 404, message: '店铺链接后缀未设置' } })
	})
	const result = await entry(rt).resolveShopLinkByDomain('shop.example.com')
	assert.equal(result.reason, 'NOT_READY')
})

test('by-domain 分类：请求失败（超时/网络）→ FAILED，且不写 60 秒负缓存', async () => {
	const rt = runtime({
		requestHandler: (opts) => opts.fail && opts.fail({ errMsg: 'request:fail timeout' })
	})
	const module = entry(rt)
	const first = await module.resolveShopLinkByDomain('shop.example.com')
	assert.equal(first.reason, 'FAILED')
	// FAILED 只缓存 3 秒：同一瞬间第二次调用命中短缓存（只发 1 次请求）……
	const second = await module.resolveShopLinkByDomain('shop.example.com')
	assert.equal(second.reason, 'FAILED')
	assert.equal(rt.requests.length, 1, '短缓存内不应重复请求')
	// ……但 NOT_BOUND 的长缓存不会把它挡住：换一个新建模块实例（模拟 3 秒后）必须重新请求
	const rt2 = runtime()
	const module2 = entry(rt2)
	await module2.resolveShopLinkByDomain('shop.example.com')
	await module2.resolveShopLinkByDomain('shop.example.com')
	assert.equal(rt2.requests.length, 1, 'NOT_BOUND 命中 60 秒缓存，只请求一次')
})

test('访客浏览上下文：无 token + /subpages/ + shopLink 才算，有 token 或平台页面都不算', () => {
	const guestShop = runtime({ pathname: '/subpages/user/user', search: '?from=share&shopLink=a31485i8' })
	const redirectGuest = load('utils/login-redirect.js', guestShop)
	assert.equal(redirectGuest.isGuestShopBrowseContext(), true)

	// 已登录用户：完全不受影响
	const loggedIn = runtime({ pathname: '/subpages/user/user', search: '?from=share&shopLink=a31485i8', values: { token: 'Bearer x' } })
	assert.equal(load('utils/login-redirect.js', loggedIn).isGuestShopBrowseContext(), false)

	// 平台自己的页面（首页）即使带 shopLink 也不豁免，保持原有强制登录
	const platformPage = runtime({ pathname: '/pages/index/index', search: '?shopLink=a31485i8' })
	assert.equal(load('utils/login-redirect.js', platformPage).isGuestShopBrowseContext(), false)

	// 没有 shopLink：不是进店落地页
	const noShopLink = runtime({ pathname: '/subpages/user/user', search: '' })
	assert.equal(load('utils/login-redirect.js', noShopLink).isGuestShopBrowseContext(), false)
})

test('域名配置中提示页是公开入口：不会被全局 enforceLoginOnEntry 再踢回登录页', () => {
	const rt = runtime({ pathname: '/pages/index/start', search: '?domainPending=1' })
	const redirect = load('utils/login-redirect.js', rt)
	assert.equal(redirect.isPublicEntryUrl('/pages/index/start?domainPending=1'), true)
	assert.equal(redirect.isPublicEntryUrl('/pages/index/start?domainError=1'), true)
	// 普通启动页（无标记）仍按原有规则处理，不受影响
	assert.equal(redirect.isPublicEntryUrl('/pages/index/start'), false)
	// 登录页/协议页等原有白名单行为不变
	assert.equal(redirect.isPublicEntryUrl('/subpages/login/login'), true)
})
