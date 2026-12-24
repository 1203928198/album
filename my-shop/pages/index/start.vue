<template>
	<view class="start-page">
		<view class="start-content">
			<view v-if="!startupError" class="start-spinner"></view>
			<text class="start-message">{{ startupError || '正在启动…' }}</text>
			<button v-if="startupError" class="retry-button" @click="retryRedirect">重新进入</button>
		</view>
	</view>
</template>

<script>
	// 链接店铺入口判定（与 App.vue 共用同一套口径）
	import {
		getH5ShortLinkFromPath,
		getH5BareHost,
		isPlatformApiHost,
		buildShopEntryPath,
		resolveShopLinkByDomain,
		DOMAIN_LOOKUP_REASON
	} from '@/utils/h5ShopEntry.js'

	// 协议纠正防死循环标记（与 App.vue 用同一个 storage key，两处共用同一次纠正机会）
	const DOMAIN_PROTOCOL_GUARD_KEY = '__domain_protocol_guard__'

	export default {
		data() {
			return {
				redirecting: false,
				redirectAttempts: 0,
				redirectTimer: null,
				startupError: ''
			}
		},
		onLoad(options = {}) {
			// 【2026-10-30 需求「部分店铺首次打开，异常弹出登录界面」】
			// App.vue 判定"自有域名已绑定但未生效 / 首屏请求失败"时，会带 domainPending=1 跳到这里。
			// 这种情况下**不再自动跳转**（自动跳失败只会又回到登录页），直接显示可重试的提示，
			// 由商家/游客点「重新进入」再试一次（届时会重新做一次域名反查）。
			const pending = options && (options.domainPending || options.domainError)
			if (pending) {
				this.redirecting = true
				this.startupError = '该域名正在配置中（尚未审核通过或尚未部署生效），请稍后点「重新进入」重试'
				return
			}
			// onLoad 属于逻辑层生命周期，不依赖首屏渲染完成，可避免空白页
			// 因 onReady 未触发而永久停留。稍作延迟等待原生路由初始化。
			this.scheduleRedirect(80)
		},
		onReady() {
			// 页面已渲染时立即执行；redirecting 会阻止与 onLoad 定时器重复跳转。
			this.scheduleRedirect(0)
		},
		onUnload() {
			this.clearRedirectTimer()
		},
		methods: {
			clearRedirectTimer() {
				if (this.redirectTimer) {
					clearTimeout(this.redirectTimer)
					this.redirectTimer = null
				}
			},
			scheduleRedirect(delay = 0) {
				if (this.redirecting) return
				this.clearRedirectTimer()
				this.redirectTimer = setTimeout(() => {
					this.redirectTimer = null
					this.doRedirect()
				}, delay)
			},
			/**
			 * H5 落地页该跳去哪。
			 *
			 * 甲方 2026-09-28：**游客访问链接店铺不需要登录即展示数据**，只有访问 web 端
			 * （平台聚合端）才弹登录。此前这里只识别 `#/subpages/user/user?…shopLink=`
			 * 这种 hash 形式，而本项目 H5 是 history 路由，短链（/a31485i8）hash 为空，
			 * 于是游客被直接丢到登录页。
			 *
			 * 判定顺序（与 App.vue#enforceLoginOnAppEntry 保持一致）：
			 *   ① 裸自有域名 → 按 Host 反查绑定的店铺（域名优先）
			 *   ② 路径段 = 相册后缀（短链）→ 进该店铺
			 *   ③ 兼容历史 hash 形式
			 *   ④ 都不是 → 有 token 进首页，没有则登录页（＝web 端行为）
			 */
			async getLaunchTarget() {
				// #ifdef H5
				// ① 裸域名 = 商户自有域名 → 看它绑的是哪家店（2026-10-30 起按"结论原因"分流）
				const bareHost = getH5BareHost()
				if (bareHost && !isPlatformApiHost(bareHost)) {
					const lookup = await resolveShopLinkByDomain(bareHost)
					if (lookup.reason === DOMAIN_LOOKUP_REASON.FOUND && lookup.shopLink) {
						return { method: 'reLaunch', url: buildShopEntryPath(lookup.shopLink) }
					}
					// 协议不匹配：整页跳到后端告知的绑定协议（只跳一次，防死循环）。
					// 返回 null 表示"本次不做 uni 路由跳转"，由 doRedirect 直接收尾。
					if (lookup.reason === DOMAIN_LOOKUP_REASON.PROTOCOL_MISMATCH && lookup.boundProtocol) {
						this.redirectToBoundProtocol(lookup.boundProtocol, bareHost)
						return null
					}
					// 已绑定但未生效 / 首屏请求失败：显示可重试提示，**不再跳登录页**
					if (lookup.reason === DOMAIN_LOOKUP_REASON.NOT_READY || lookup.reason === DOMAIN_LOOKUP_REASON.FAILED) {
						this.startupError = '该域名正在配置中（尚未审核通过或尚未部署生效），请稍后点「重新进入」重试'
						return null
					}
					// NOT_BOUND（后端明确没绑店铺）→ 继续按平台 Web 处理（走下面的登录判断）
				}

				// ② 路径段 = 相册后缀（链接店铺短链，history 路由下的真实入口）
				const shortLink = getH5ShortLinkFromPath()
				if (shortLink) {
					return { method: 'reLaunch', url: buildShopEntryPath(shortLink) }
				}

				// ③ 兼容历史 hash 形式（外部可能仍有用 hash 拼接的链接）
				try {
					const hash = typeof window !== 'undefined' && window.location ? window.location.hash || '' : ''
					if (hash.indexOf('#/subpages/user/user?') === 0 && hash.indexOf('shopLink=') > -1) {
						return { method: 'reLaunch', url: hash.substring(1) }
					}
				} catch (e) {}

				return uni.getStorageSync('token')
					? { method: 'switchTab', url: '/pages/index/index' }
					: { method: 'reLaunch', url: '/subpages/login/login' }
				// #endif

				// #ifdef MP-WEIXIN
				// 小程序端允许先浏览后登录。
				return { method: 'switchTab', url: '/pages/index/index' }
				// #endif

				// #ifdef APP-PLUS
				return uni.getStorageSync('token')
					? { method: 'switchTab', url: '/pages/index/index' }
					: { method: 'reLaunch', url: '/subpages/login/login' }
				// #endif
			},
			closeNativeSplash() {
				// #ifdef APP-PLUS
				try {
					plus.navigator.closeSplashscreen()
				} catch (e) {}
				// #endif
			},
			/**
			 * 【2026-10-30 需求「部分店铺首次打开，异常弹出登录界面」】
			 * 访问协议与自有域名绑定协议不一致时，整页跳到"绑定协议"上
			 * （同一 host + 目标协议只自动纠正一次，避免来回跳）。
			 *
			 * 为什么必须整页跳：http / https 是不同 origin（80 与 443 是两个 nginx server 块），
			 * uni 的 reLaunch/switchTab 无法跨协议导航，只有 window.location 能让浏览器
			 * 重新走对端口、命中部署器为这个域名生成的正确 server 块。
			 *
			 * @param {'http'|'https'} boundProtocol 后端告知的绑定协议
			 * @param {string} host 当前 hostname
			 * @returns {boolean} 是否已发起跳转
			 */
			redirectToBoundProtocol(boundProtocol, host) {
				// #ifdef H5
				try {
					const target = String(boundProtocol || '').toLowerCase() === 'https' ? 'https' : 'http'
					const guardValue = `${host}|${target}`
					if (uni.getStorageSync(DOMAIN_PROTOCOL_GUARD_KEY) === guardValue) {
						// 已经纠正过一次仍不匹配（多半是部署还没生效）→ 显示提示，别再跳，避免死循环
						this.startupError = '该域名的访问协议与绑定协议不一致，且尚未部署生效，请稍后点「重新进入」重试'
						return false
					}
					uni.setStorageSync(DOMAIN_PROTOCOL_GUARD_KEY, guardValue)
					const loc = window.location
					const path = `${loc.pathname || '/'}${loc.search || ''}${loc.hash || ''}`
					window.location.replace(`${target}://${loc.host}${path}`)
					return true
				} catch (e) {
					return false
				}
				// #endif
				return false
			},
			async doRedirect() {
				if (this.redirecting) return
				this.redirecting = true
				this.startupError = ''

				// getLaunchTarget 在 H5 下可能要按 Host 反查店铺，是异步的
				let target
				try {
					target = await this.getLaunchTarget()
				} catch (e) {
					console.error('[start] 解析启动目标失败:', e)
					// #ifdef MP-WEIXIN
					// 小程序端「先浏览后登录」，解析失败也进首页，不要把人丢去登录页
					target = { method: 'switchTab', url: '/pages/index/index' }
					// #endif
					// #ifndef MP-WEIXIN
					target = uni.getStorageSync('token')
						? { method: 'switchTab', url: '/pages/index/index' }
						: { method: 'reLaunch', url: '/subpages/login/login' }
					// #endif
				}
				// switchTab 首次失败时使用 reLaunch 兜底，避免路由尚未就绪时卡住。
				// 【2026-10-30】target 为 null 表示"本次不需要 uni 路由跳转"：
				//   · 已整页跳到绑定协议（协议不匹配自动纠正）；
				//   · 或已显示"域名配置中"的错误提示，等用户点「重新进入」。
				// 这里必须解除 redirecting，否则重试按钮点了也不会再跑。
				if (!target) {
					this.redirecting = false
					this.closeNativeSplash()
					return
				}
				const method = target.method === 'switchTab' && this.redirectAttempts > 0
					? 'reLaunch'
					: target.method

				uni[method]({
					url: target.url,
					success: () => {
						this.clearRedirectTimer()
						this.closeNativeSplash()
					},
					fail: (error) => {
						console.error('[start] 启动路由失败:', method, target.url, error)
						this.redirecting = false
						this.redirectAttempts += 1

						if (this.redirectAttempts < 3) {
							this.scheduleRedirect(250 * this.redirectAttempts)
							return
						}

						this.startupError = '启动失败，请重新进入'
						this.closeNativeSplash()
					}
				})
			},
			retryRedirect() {
				this.redirectAttempts = 0
				this.redirecting = false
				this.startupError = ''
				this.scheduleRedirect(0)
			}
		}
	}
</script>

<style>
.start-page {
	background-color: #ffffff;
	width: 100vw;
	height: 100vh;
	display: flex;
	align-items: center;
	justify-content: center;
	box-sizing: border-box;
	padding: 48rpx;
}

.start-content {
	display: flex;
	flex-direction: column;
	align-items: center;
}

.start-spinner {
	width: 44rpx;
	height: 44rpx;
	border: 5rpx solid #dceeff;
	border-top-color: #45a3fd;
	border-radius: 50%;
	animation: start-spin 0.8s linear infinite;
}

.start-message {
	margin-top: 24rpx;
	color: #666666;
	font-size: 28rpx;
	line-height: 40rpx;
}

.retry-button {
	margin-top: 32rpx;
	min-width: 220rpx;
	border: 0;
	border-radius: 40rpx;
	background-color: #45a3fd;
	color: #ffffff;
	font-size: 28rpx;
}

.retry-button::after {
	border: 0;
}

@keyframes start-spin {
	from {
		transform: rotate(0deg);
	}
	to {
		transform: rotate(360deg);
	}
}
</style>
