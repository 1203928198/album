/**
 * 联系弹窗 Mixin
 * 提供 ActionSheet（在线聊天 / 电话微信）+ 底部联系信息弹窗
 *
 * 使用方式：
 * 1. mixins: [contactMixin]
 * 2. 模板中放置弹窗组件（见下方 contactPopupTemplate）
 * 3. 调用 openContactOptions(targetUserId, chatTitle) 打开弹窗
 *    第 4 个参数可选传商品信息 { productId, productName, productImg }：
 *    传了进聊天页后会在**输入框上方**出现「询价待发送」浮窗，用户点「发送询价」才发出商品卡片
 *    （甲方 50.1-2 好友询价发商品；2026-10-21 需求变更：进页面不再自动发送）。
 */
import { openChatWithUser, openChatWithUserWithProductInfo, getCurrentUserId, fetchContactProfile } from '@/utils/contact.js'
import { uploadUrl } from '@/utils/BaseUrl.js'

/**
 * 商品卡片信息是否齐全：ID（「去购买」要用）+ 名称 + 真实图片，三者缺一不带。
 * 缺了就会发出一张"商品 + 灰占位图"的残缺卡片，点「去购买」还会报信息不全。
 */
function isContactProductComplete(product) {
	if (!product || typeof product !== 'object') return false
	if (!product.productId) return false
	if (!String(product.productName || '').trim()) return false
	const img = String(product.productImg || '')
	if (!/^(https?:)?\/\//i.test(img)) return false
	if (img === '/static/default-product.jpg') return false
	return true
}

export default {
	data() {
		return {
			showContactAction: false,
			showContactInfo: false,
			contactProfile: null,
			contactProfileLoading: false,
			_contactTargetUserId: null,
			_contactShopLink: "",
			_contactProduct: null,
			targetChatVisible: false
		}
	},
	computed: {
		shouldShowChatFallback() {
			return !!(this.fromShare && this.isH5Platform && this._contactTargetUserId)
		},
		/**
		 * 需求（2026-10）「外链店铺聊天按钮：仅展示电话、微信入口，隐藏在线聊天入口，
		 * 其他页面逻辑不变」。
		 *
		 * 为什么是"可覆写开关"而不是直接改成 fromShare && isH5Platform：
		 *   - 本 mixin 被 14 个页面共用（店铺页、商品详情页、首页动态、订单/退款/物流等）；
		 *   - 需求明确要求"其他页面逻辑不变"，所以默认值必须是 false（各页面保持原样）；
		 *   - 只有店铺页（subpages/user/user.vue）把 hideOnlineChatEntry 置为 true，
		 *     从而实现"只改外链店铺页"。
		 *
		 * 店铺页在非外链（店主自己看自己）场景同样不展示在线聊天入口——
		 * 店铺页的联系弹窗本身就是"联系店主"，店主联系自己没有意义。
		 * @returns {Boolean} true = 隐藏「在线聊天」，只保留「电话/微信」
		 */
		hideOnlineChatEntry() {
			return false
		},
		/**
		 * 【新增 2026-10-23｜需求三-9「聊天按钮展示异常」】本次点击是否处于
		 * 「H5 浏览器 + 未登录 + 分享进店」这一种不可用场景。
		 *
		 * 用途：contactMixin 需要据此
		 *   ① 跳过 GET /user/profile 的聊天状态查询（H5 无 token 时它压根发不出去，
		 *      会把 openContactOptions 的 await 挂死，表现为点聊天没反应）；
		 *   ② 不再弹出"全空"的联系信息弹窗，只给一次可读提示。
		 *
		 * 为什么做成 computed 且默认 false：
		 *   - 本 mixin 被 14 个页面共用，改了默认值会波及商品详情、订单、退款等页面；
		 *   - 默认 false 时两个新增分支都不生效，所有页面与改动前完全一致；
		 *   - 只有店铺页（subpages/user/user.vue）把它覆写为真实判断。
		 * 注意：这里不读 window/uni 的编译期分支，小程序端恒为 false（getStorageSync('token')
		 *   在小程序里同样存在，但小程序有 LoginPopup 一键登录兜底，链接本来通，不该走降级）。
		 * @returns {Boolean} true = H5 外链店铺访客且未登录
		 */
		isWebVisitorNoToken() {
			return false
		},
		contactActionOptions() {
			const options = []
			// 对方（店主）是VIP且开了在线聊天
			if (!this.hideOnlineChatEntry && (this.targetChatVisible || this.shouldShowChatFallback)) {
				options.push({ text: '在线聊天', type: 'chat' })
			}
			options.push({ text: '电话/微信', type: 'phone-wechat' })
			return options
		},
		contactQrCodeUrl() {
			const code = this.contactProfile && this.contactProfile.qrCodeUrl ? this.contactProfile.qrCodeUrl : ''
			if (!code) return ''
			const raw = String(code).trim()
			if (/^https?:\/\//i.test(raw)) return raw
			let path = raw
			path = path.replace(/^\/api\/files\//i, '')
			path = path.replace(/^api\/files\//i, '')
			path = path.replace(/^\/files\//i, '')
			path = path.replace(/^files\//i, '')
			path = path.replace(/^\/uploads\//i, '')
			path = path.replace(/^uploads\//i, '')
			path = path.replace(/^\/+/, '')
			return `${uploadUrl}${path}`
		}
	},
	methods: {
		async openContactOptions(targetUserId, chatTitle, shopLink = "", product = null) {
			const currentUserId = getCurrentUserId()
			if (targetUserId && String(targetUserId) === String(currentUserId)) {
				uni.showToast({ title: '不能和自己联系', icon: 'none' })
				return
			}
			this._contactTargetUserId = targetUserId
			this._contactChatTitle = chatTitle || '店主'
			this._contactShopLink = shopLink || this._contactShopLink || (typeof this.getEffectiveShareShopLink === 'function' ? this.getEffectiveShareShopLink() : '')
			// 商品详情点「询价/客服」或列表点「联系TA」时带过来的商品信息：
			// 进聊天页后在输入框上方展示为「待发送」浮窗，用户点「发送询价」才把这个商品做成卡片发出去
			// （2026-10-21 起不再进页面自动发送）。
			// 其它入口（订单/退款等）不传 product，行为与改动前完全一致。
			//
			// 完整性校验：ID + 名称 + 真实图片三者齐全才带；否则视为"本次不带商品"。
			// 否则一个空商品对象会发出"商品 + 灰占位图"的残缺卡片（点「去购买」还报信息不全）。
			this._contactProduct = isContactProductComplete(product) ? product : null
			if (product && !this._contactProduct) {
				console.warn('[商品卡片] 商品信息不完整，本次不带商品:', product)
			}

			if (!this._contactTargetUserId && this._contactShopLink) {
				try {
					const res = await this.$get('/shop/contact-user-id', { shopLink: this._contactShopLink }, {
						showLoading: false,
						showError: false
					})
					if (res && res.code === 200 && res.data) {
						this._contactTargetUserId = res.data
					}
				} catch (e) {
					console.warn('通过店铺链接解析联系人失败:', e)
				}
			}

			if (!this._contactTargetUserId) {
				this.showContactUnavailableTip()
				return
			}

			// 查询对方用户的聊天开关+VIP状态
			this.targetChatVisible = false
			// 【变更说明 2026-10-23｜需求三-9「聊天按钮展示异常」】
			// 原逻辑：无条件 await GET /user/profile/{id} 查对方是否 VIP+开聊天，用它决定
			//   要不要在弹窗里加「在线聊天」这一项。
			// 问题：H5 外链店铺的访客没有 token，而 /user/profile 不在 http.js 的匿名白名单里
			//   （ANONYMOUS_SAFE_REQUEST_URLS 只有 /shop/contact-user-id、/user/settings/inventory-display），
			//   拦截器会 redirectToLogin + return false —— uni.request 既不回 success 也不回 fail，
			//   这里的 await 永远不落地，openContactOptions 卡在这一行，弹窗迟迟不出现，
			//   客人点了聊天按钮就像"没反应"（这就是甲方说的"展示异常"之一）。
			// 改法：H5 且无 token 时直接跳过这次状态查询。风险边界：该查询只影响
			//   「在线聊天」这一项的显隐；店铺页本来就 hideOnlineChatEntry=true（需求三-5 已验收），
			//   其它页面在 H5 未登录时本来也走不到「在线聊天」（点它会先被 ensureLoginForGuest 拦下），
			//   所以跳过不会让任何页面多出或少掉可用入口。
			const skipChatStatusQuery = this.isWebVisitorNoToken === true
			if (this._contactTargetUserId && !skipChatStatusQuery) {
				try {
					const res = await this.$get(`/user/profile/${this._contactTargetUserId}`, {}, {
						showLoading: false,
						showError: false
					})
					if (res && res.code === 200 && res.data) {
						this.targetChatVisible = !!(res.data.isVip && res.data.chatEnabled)
					}
				} catch (e) {
					console.warn('查询对方聊天状态失败:', e)
					if (this.fromShare && this.isH5Platform) {
						this.targetChatVisible = true
					}
				}
			}

			this.showContactAction = true
		},
		clickContactActionSheet(index) {
			const option = this.contactActionOptions[index]
			if (!option) return

			if (option.type === 'chat') {
				if (!getCurrentUserId()) {
					if (typeof this.ensureLoginForGuest === 'function' && this.guestShopMode) {
						this.ensureLoginForGuest('chat')
					} else {
						uni.showToast({ title: '请先登录', icon: 'none' })
					}
					return
				}
				this._openChat()
				return
			}
			if (option.type === 'phone-wechat') {
				this._openContactInfo()
			}
		},
		_openChat() {
			const toUserId = this._contactTargetUserId
			if (!toUserId) {
				this.showContactUnavailableTip()
				return
			}
			// 带商品信息（询价入口）→ 走会传商品参数的版本，聊天页据此弹出商品卡片弹窗
			if (this._contactProduct) {
				openChatWithUserWithProductInfo({
					toUserId,
					title: this._contactChatTitle || '店主',
					currentUserId: getCurrentUserId(),
					productId: this._contactProduct.productId,
					productName: this._contactProduct.productName,
					productImg: this._contactProduct.productImg,
					productPrice: this._contactProduct.productPrice
				})
				return
			}
			openChatWithUser({
				toUserId,
				title: this._contactChatTitle || '店主',
				currentUserId: getCurrentUserId()
			})
		},
		async _openContactInfo() {
			let userId = this._contactTargetUserId
			if (!userId && this._contactShopLink) {
				try {
					const res = await this.$get('/shop/contact-user-id', { shopLink: this._contactShopLink }, {
						showLoading: false,
						showError: false
					})
					if (res && res.code === 200 && res.data) {
						userId = res.data
						this._contactTargetUserId = userId
					}
				} catch (e) {
					console.warn('通过店铺链接解析联系人失败:', e)
				}
			}
			if (!userId) {
				this.showContactUnavailableTip()
				return
			}
			// 修复甲方反馈「链接店铺点击电话/微信报错」（H5 落地页场景）：
			// 联系方式来自需要登录的 GET /user/profile/{userId}，而 H5 落地页访客没有 token，
			// utils/http.js 的鉴权守卫会直接拦下不发请求、排队等静默登录，而 App.vue 在
			// 没有 OAuth code 时不会启动登录，队列随即被 SILENT_LOGIN_FAILED 以
			// {code:401,'登录失败，请稍后重试'} 拒绝 → toast 报错 + 弹窗空白。
			// 小程序端有 LoginPopup 一键登录兜底、链路本身是通的，所以这里只对 H5 生效。
			// 注意：不能靠 skipAuthRedirect 绕过——ensureAuthBeforeRequest 不看该参数，请求根本发不出去。
			// #ifdef H5
			if (!uni.getStorageSync('token')) {
				// 【变更说明 2026-10-23｜需求三-9「聊天按钮展示异常」】
				// 原逻辑：这里会置 showContactInfo = true 弹出一个联系信息弹窗，再 toast 提示登录。
				// 问题：弹窗里二维码/微信号/手机号一个都没有（contactProfile 被清空），
				//   客人看到的是一个只有"暂无可展示的联系信息 + 取消"的空壳弹窗，
				//   叠加店铺页只有「电话/微信」一个选项的 ActionSheet，"聊天按钮展示异常"就是这两者叠加的观感。
				// 改法：不再弹空弹窗，只给一次明确的可读提示后返回；同时把可能残留的上一次弹窗状态复位，
				//   避免上一个店铺/上一次会话留下的 showContactInfo=true 继续挂着。
				// 副作用边界：仅 H5 无 token 分支；小程序端与 H5 已登录用户不经过这里，行为不变。
				this.showContactInfo = false
				this.contactProfile = null
				this.contactProfileLoading = false
				uni.showToast({ title: '请在小程序内登录后查看联系方式', icon: 'none' })
				return
			}
			// #endif
			this.contactProfileLoading = true
			try {
				this.contactProfile = await fetchContactProfile(userId)
			} catch (e) {
				this.contactProfile = null
				uni.showToast({ title: e.message || '获取信息失败', icon: 'none' })
			} finally {
				this.contactProfileLoading = false
			}
			this.showContactInfo = true
		},
		/**
		 * 拿不到店主 userId 时的提示（甲方反馈「链接店铺点击电话/微信报错」）。
		 *
		 * 小程序端保持原样（原「无法获取用户信息」）；H5 落地页访客原本会因为
		 * utils/http.js 的鉴权门卫把 /shop/contact-user-id 当需登录接口拦下而拿不到店主 ID，
		 * 从而弹出这条看起来像 bug 的错误。现在该接口已在 http.js 的匿名白名单里正常返回，
		 * 这里只兜底"店铺链接不存在/后端异常"等剩余情况：H5 给一句可读的降级提示，不再报错。
		 */
		showContactUnavailableTip() {
			// #ifdef H5
			uni.showToast({
				title: '暂时无法获取店铺联系方式，请在小程序内打开店铺链接查看',
				icon: 'none',
				duration: 3000
			})
			return
			// #endif
			uni.showToast({ title: '无法获取用户信息', icon: 'none' })
		},
		contactCopyText(text) {
			if (!text) return
			uni.setClipboardData({
				data: String(text),
				success: () => uni.showToast({ title: '已复制', icon: 'none' }),
				// H5（尤其微信内置浏览器）里 uni 的实现走 document.execCommand，失败只回 fail；
				// 原先没传回调 → 点了完全没反应，用户以为按钮坏了。
				fail: () => uni.showToast({ title: '复制失败，请长按号码手动复制', icon: 'none' })
			})
		},
		contactCallPhone(phone) {
			if (!phone) return
			// #ifdef H5
			// 微信内置浏览器不支持 tel:（uni-h5 的 make-phone-call 就是 window.location.href='tel:...'），
			// 所以 H5 下点"打电话"原本毫无反应；改为复制号码并提示手动拨打。
			uni.setClipboardData({
				data: String(phone),
				success: () => uni.showToast({ title: '号码已复制，请手动拨打', icon: 'none' }),
				fail: () => uni.showToast({ title: '请长按号码手动复制', icon: 'none' })
			})
			return
			// #endif
			uni.makePhoneCall({ phoneNumber: String(phone) })
		}
	}
}
