<template>
	<view class="login-guide-overlay" v-if="visible" @tap="handleClose">
		<view class="login-guide-container" @tap.stop>
			<view class="login-guide-content">
				<!-- Logo -->
				<!-- <view class="logo-section">
					<image src="/static/logo.jpg" class="logo" mode="aspectFit"></image>
					<text class="app-name">欢迎使用商城小程序</text>
				</view -->

				<!-- 提示文案 -->
				<view class="tips-section">
					<text class="tips-title">{{ title }}</text>
					<text class="tips-desc">{{ description }}</text>
				</view>

				<!-- 微信登录按钮 - 使用 open-type 触发授权弹窗 -->
				<!-- 修复「H5 下点微信一键登录毫无反应」：
				     uni-h5 的 Button 组件只把自身逻辑绑在原生 click 上（on: { click: _onClick }），
				     外部传入的 @tap 会被当作原生 tap 事件去 addEventListener，而浏览器没有原生
				     tap 事件，所以永远不会触发 —— 表现为点击无任何反应、控制台也没有输出。
				     <view>/<text> 能用 @tap，是因为它们的组件内部把 click 转成了 tap 再 $emit；
				     <button> 没有这层转换，因此这里必须改用 @click（小程序端 @click 等价 tap，
				     不影响微信小程序 / APP）。@getuserinfo 保留，小程序授权仍需要它。 -->
				<view class="button-group">
				<button v-if="checked" class="login-btn wechat-btn" :disabled="wxLoginLoading" open-type="getUserInfo" @getuserinfo="onGetUserInfo" @click="onWechatButtonTap">
						<u-icon name="weixin-fill" color="#fff" size="35" style="margin-right: 10rpx;"></u-icon>
						{{ wxLoginLoading ? '正在登录...' : '微信一键登录' }}
					</button>
				<button v-else class="login-btn wechat-btn" :disabled="wxLoginLoading" @click="showAgreementBeforeLogin">
					<u-icon name="weixin-fill" color="#fff" size="35" style="margin-right: 10rpx;"></u-icon>
					{{ wxLoginLoading ? '正在登录...' : '微信一键登录' }}
				</button>
				</view>

				<!-- 需求「链接店铺登录弹窗要和登录界面参数一样」：与正式登录页对齐的手机号验证码登录。
				     接口与参数完全一致（sendSmsCode {phone} / phoneQuickLogin {phone, smsCode}），
				     纯 HTTP 接口，H5 可用，不依赖任何小程序专属 API。 -->
				<view v-if="linkShopGuide" class="phone-login-section">
					<view v-if="!phoneFormVisible" class="phone-login-toggle" @tap="openPhoneForm">手机号登录</view>
					<view v-else class="phone-login-form">
						<input class="phone-input" type="number" maxlength="11" v-model="phone"
							placeholder="请输入手机号码" />
						<view class="sms-row">
							<input class="phone-input sms-input" type="number" maxlength="6" v-model="smsCode"
								placeholder="请输入验证码" />
							<view class="sms-btn" :class="{ 'sms-btn--disabled': countdown > 0 || sendingCode }"
								@tap="sendSmsCode">
								{{ countdown > 0 ? countdown + 's' : (sendingCode ? '发送中...' : '获取验证码') }}
							</view>
						</view>
						<!-- 同上：<button> 在 H5 下不响应 @tap，改用 @click 才能触发提交 -->
						<button class="login-btn phone-login-btn" :disabled="phoneLoginLoading" @click="submitPhoneLogin">
							{{ phoneLoginLoading ? '正在登录...' : '手机号登录' }}
						</button>
						<view class="phone-login-switch" @tap="closePhoneForm">返回微信登录</view>
					</view>
				</view>

				<!-- 登录协议 -->
				<view class="agreement-section" @tap="toggleAgreement">
					<view class="custom-checkbox">
						<view class="checkbox-inner" :class="{'checked': checked}">
							<u-icon v-if="checked" name="checkmark" color="#ffffff" size="16"></u-icon>
						</view>
					</view>
					<view class="agreement-text">
						登录即代表已阅读并同意
						<text class="link" @tap.stop="openUserAgreement">《用户服务协议》</text>
						和
						<text class="link" @tap.stop="openPrivacyPolicy">《隐私政策》</text>
					</view>
				</view>

				<!-- 关闭按钮 -->
				<view class="close-btn" @tap="handleClose" >
					<u-icon name="close" color="#999" size="30"></u-icon>
				</view>
			</view>
		</view>

		<view v-if="showAgreementModal" class="agreement-modal-overlay" @tap.stop="closeAgreementModal">
			<view class="agreement-modal-content" @tap.stop>
				<view class="agreement-modal-title">登录需同意</view>
				<view class="agreement-modal-desc">
					请先阅读并同意
					<text class="link" @tap.stop="openUserAgreement">《用户服务协议》</text>
					和
					<text class="link" @tap.stop="openPrivacyPolicy">《隐私政策》</text>
				</view>
				<view class="agreement-modal-btns">
					<view class="agreement-modal-btn btn-refuse" @tap="rejectAgreement">不同意</view>
					<view class="agreement-modal-btn btn-agree" @tap="confirmAgreement">同意</view>
				</view>
			</view>
		</view>
		<!-- #ifdef H5 -->
		<!-- 需求「H5 多一个协议弹窗和勾选」：H5 专用协议弹窗（含协议正文 + 必须主动勾选）。
		     APP / 小程序不编译本段（条件编译），两端协议行为与改动前一致。 -->
		<H5AgreementPopup :visible="h5AgreementVisible" :initial-doc="h5AgreementDoc"
			@agree="onH5AgreementAgree" @refuse="onH5AgreementRefuse" />
		<!-- #endif -->
	</view>
</template>

<script>
	import baseURL from '../../utils/BaseUrl.js'
	import { resetLoginRedirectFlag } from '../../utils/http.js'
	// 微信登录失败文案统一映射（含「上游英文技术报错不外泄」拦截）
	import { toUserMessage } from '../../utils/errorMessages.js'
	// #ifdef H5
	import { redirectToBackendScanLogin } from '@/utils/wechat-scan-login.js'
	// 需求「H5 多一个协议弹窗和勾选」：H5 专用协议弹窗组件（APP / 小程序不编译该 import）
	import H5AgreementPopup from '@/components/H5AgreementPopup/H5AgreementPopup.vue'
	// #endif

const APP_LOGIN_AGREEMENT_STORAGE_KEY = 'app_login_agreement_checked'
// #ifdef H5
/**
 * 需求「H5 多一个协议弹窗和勾选」：
 * H5 协议弹窗勾选的**独立 key**（只记最近一次同意时间，仅 H5 读写）。
 * 刻意不使用 APP / 小程序共用的 app_login_agreement_checked，避免污染其它平台/其它页面的默认勾选态。
 */
const H5_LOGIN_AGREEMENT_STORAGE_KEY = 'h5_login_agreement_checked'
// #endif
	
	export default {
		name: 'LoginGuide',
		// #ifdef H5
		components: {
			H5AgreementPopup
		},
		// #endif
		props: {
			visible: {
				type: Boolean,
				default: false
			},
			title: {
				type: String,
				default: '请先登录'
			},
			description: {
				type: String,
				default: '登录后即可查看完整内容'
			},
			showClose: {
				type: Boolean,
				default: false
			},
			// 新增：是否需要预获取code
			needPreGetCode: {
				type: Boolean,
				default: false
			},
			/**
			 * 需求「链接店铺登录弹窗要和登录界面参数一样」：
			 * 链接店铺（H5 分享进店 / 未登录访客）场景传 true，弹窗内除微信登录外
			 * 再提供与正式登录页（subpages/login/login.vue）完全一致的手机号验证码登录
			 * （同一个 POST /user/auth/sendSmsCode、同一个 POST /user/auth/phoneQuickLogin、
			 * 同样的 token/用户信息落库与 login-success 回调），并让 H5 微信登录在
			 * 手机浏览器下走与正式登录页相同的「跳小程序 → 回浏览器查询登录结果」链路。
			 * 默认 false = 其它 6 个调用点行为完全不变（只有微信一键登录）。
			 */
			linkShopGuide: {
				type: Boolean,
				default: false
			},
			/**
			 * 需求「链接店铺单独判断协议默认勾选」：
			 * 链接店铺场景传 true，弹窗打开时用户协议默认勾选。
			 * 只作用于本弹窗实例：不读也不写全局偏好 key app_login_agreement_checked，
			 * 所以不会影响 APP / 小程序正式登录页与其它页面的默认态。
			 */
			agreementCheckedByDefault: {
				type: Boolean,
				default: false
			},
			/**
			 * 需求「移除外链店铺微信登录协议弹窗」：
			 * 外链店铺页（subpages/user/user.vue，分享进店 fromShare 场景）传 true，
			 * 点「微信一键登录 / 手机号登录」时不再弹 H5 协议正文弹窗（H5AgreementPopup），
			 * 直接放行登录动作。
			 *
			 * 为什么单独开一个 prop，而不是直接用 linkShopGuide：
			 *   linkShopGuide 目前有两个页面传 true —— 外链店铺页和商品详情页
			 *   （subpages/shop/productDetail/productDetail.vue）。需求只要求移除
			 *   「外链店铺」这一处的协议弹窗，商品详情页必须保留，所以不能用
			 *   linkShopGuide 做判断，否则会把商品详情页的弹窗一起删掉。
			 *
			 * 只跳过"登录前的协议门禁"：用户主动点《用户服务协议》《隐私政策》
			 * 查看正文仍走 openH5Agreement()，不受本开关影响。
			 * 默认 false = 其它所有调用点行为完全不变。
			 */
			hideH5AgreementPopup: {
				type: Boolean,
				default: false
			}
		},
		data() {
			return {
				// #ifdef MP-WEIXIN
				checked: false,
				// #endif
				// #ifndef MP-WEIXIN
				checked: false,
				// #endif
				code: '',
				wxLoginLoading: false,
				showAgreementModal: false,
				// 手机号登录（仅 linkShopGuide=true 时渲染/使用）
				phone: '',
				smsCode: '',
				countdown: 0,
				smsTimer: null,
				sendingCode: false,
				phoneLoginLoading: false,
				phoneFormVisible: false,
				// #ifdef H5
				// 需求「H5 多一个协议弹窗和勾选」：H5 协议弹窗状态（仅 H5 使用，APP / 小程序不编译）
				h5AgreementVisible: false,
				h5AgreementDoc: 'user',
				// 被协议门禁拦下的登录动作，同意后自动续跑（''＝不是登录动作触发，例如只是点开协议查看）
				h5PendingAction: '',
				// 本页面会话内是否已完成「弹窗 + 主动勾选」同意（刷新页面重新弹，不跨会话默认勾选）
				h5AgreementConsented: false,
				// #endif
				// #ifdef H5
				// H5 手机浏览器：跳小程序登录后用于查询登录结果的 state（仅 H5 读写）
				h5LoginPendingState: ''
				// #endif
			}
		},
		watch: {
			// 监听visible变化，当显示时获取code
			visible(newVal) {
				if (newVal && this.needPreGetCode) {
					// 当弹窗显示时，如果需要预获取code，则获取
					this.getWxLoginCode();
				}
				if (newVal) {
					// 需求「链接店铺单独判断协议默认勾选」：链接店铺场景默认勾选，
					// 且不走全局偏好（restoreAgreementPreference 读写 app_login_agreement_checked
					// 是 APP/小程序正式登录页共用的，链接店铺不能污染它）。
					if (this.agreementCheckedByDefault) {
						this.checked = true;
						this.showAgreementModal = false;
					} else {
						// #ifdef APP-PLUS || MP-WEIXIN
						this.restoreAgreementPreference();
						this.showAgreementModal = !this.checked;
						// #endif
						// #ifndef APP-PLUS
						this.showAgreementModal = false;
						// #endif
					}
				} else {
					this.showAgreementModal = false;
					// 关闭弹窗时清掉验证码倒计时，避免常驻定时器
					this.clearSmsCountdown();
				}
			}
		},
		beforeDestroy() {
			this.clearSmsCountdown();
		},
		methods: {
			// #ifdef H5
			/**
			 * 需求「H5 多一个协议弹窗和勾选」——H5 协议门禁。
			 * 在所有登录动作（微信登录 / 打开手机号表单 / 发验证码 / 提交手机号登录）前调用：
			 *   - 本次页面会话已同意 → 返回 true，动作照常执行；
			 *   - 未同意 → 弹出协议弹窗（正文 + 必须主动勾选）并返回 false，动作被拦下；
			 *     用户勾选并点「同意并继续」后由 onH5AgreementAgree 续跑该动作。
			 * 非 H5 平台该方法不参与编译，APP / 小程序行为与改动前一致。
			 */
			ensureH5Agreement(pendingAction) {
				// 需求「移除外链店铺微信登录协议弹窗」：外链店铺页显式传 hideH5AgreementPopup=true 时，
				// 登录动作不再被协议门禁拦下，直接返回 true 放行（不弹 H5AgreementPopup）。
				// 放在最前面判断，是为了让"已同意过"的判断也走不到——外链店铺页本来就不需要这层弹窗。
				// 注意：这里只跳过登录门禁；用户主动点协议链接查看正文仍走 openH5Agreement()，不受影响。
				if (this.hideH5AgreementPopup) return true
				if (this.h5AgreementConsented) return true
				this.h5PendingAction = pendingAction || ''
				this.openH5Agreement('user')
				return false
			},

			/** 打开 H5 协议弹窗；doc='user' 用户服务协议 / doc='privacy' 隐私政策 */
			openH5Agreement(doc) {
				this.h5AgreementDoc = doc === 'privacy' ? 'privacy' : 'user'
				this.h5AgreementVisible = true
			},

			/** 协议弹窗内「同意并继续」：置本次会话同意 + 独立 key 留痕 + 续跑被拦下的登录动作 */
			onH5AgreementAgree() {
				this.h5AgreementVisible = false
				this.h5AgreementConsented = true
				// 用户已在弹窗里主动勾选，同步内联勾选框（H5 内联勾选不写 app_login_agreement_checked）
				this.checked = true
				try {
					uni.setStorageSync(H5_LOGIN_AGREEMENT_STORAGE_KEY, Date.now())
				} catch (e) {
					console.warn('[LoginGuide][H5协议] 同意时间写入失败:', e)
				}
				const action = this.h5PendingAction
				this.h5PendingAction = ''
				if (action === 'wechat') {
					this.onWechatButtonTap()
					return
				}
				if (action === 'phoneForm') {
					this.openPhoneForm()
					return
				}
				if (action === 'sms') {
					this.sendSmsCode()
					return
				}
				if (action === 'phoneLogin') {
					this.submitPhoneLogin()
				}
			},

			/** 协议弹窗内「不同意」/点遮罩：不产生同意状态，被拦下的登录动作不放行 */
			onH5AgreementRefuse() {
				this.h5AgreementVisible = false
				const blocked = !!this.h5PendingAction
				this.h5PendingAction = ''
				if (blocked) {
					uni.showToast({
						title: '未同意协议，无法登录',
						icon: 'none',
						duration: 2000
					})
				}
			},
			// #endif
			restoreAgreementPreference() {
				// #ifdef APP-PLUS || MP-WEIXIN
				this.checked = uni.getStorageSync(APP_LOGIN_AGREEMENT_STORAGE_KEY) === true;
				// #endif
			},
			persistAgreementPreference(value) {
				// #ifdef APP-PLUS || MP-WEIXIN
				uni.setStorageSync(APP_LOGIN_AGREEMENT_STORAGE_KEY, !!value);
				// #endif
			},
			
			// 获取微信登录code
			async getWxLoginCode() {
				try {
					const res = await uni.login();
					this.code = res.code;
					console.log("微信登录code已获取:", this.code);
				} catch (error) {
					console.error("获取微信登录code失败:", error);
				}
			},

			// 微信按钮点击事件 - 检查协议
			onWechatButtonTap() {
				// #ifdef H5
				// 需求「H5 多一个协议弹窗和勾选」：H5 登录前必须先经协议弹窗并主动勾选同意
				if (!this.ensureH5Agreement('wechat')) {
					return false;
				}
				// #endif
				if (!this.checked) {
					this.showAgreementModal = true;
					return false;
				}

				// #ifdef H5
				this.startH5WechatLogin();
				return true;
				// #endif
				
				this.$emit('wechat-login');
				return true;
			},

			// #ifdef H5
			startH5WechatLogin() {
				if (this.wxLoginLoading) return;
				// 需求「链接店铺登录弹窗要和登录界面参数一样」：H5 手机浏览器下与正式登录页
				// （subpages/login/login.vue:603-616）走同一分支——手机浏览器跳微信小程序登录页，
				// 只有 PC 浏览器才走后端中介扫码（qrconnect + snsapi_login 在手机上不可用）。
				// 其它页面（linkShopGuide=false）保持原行为，仍只走扫码。
				if (this.linkShopGuide && this.isMobileBrowser()) {
					this.startH5MiniProgramLogin();
					return;
				}
				this.wxLoginLoading = true;
				// 修复「点微信一键登录后毫无反应」：redirectToBackendScanLogin() 是 async，
				// 当 /wx/config 未下发 authEntryUrl（例如本地 dev 后端）时它只 return false、
				// 并不抛异常。原代码既不 await 也没在失败路径复位 wxLoginLoading，导致：
				//   1) 按钮文字永久停在「正在登录...」并被 :disabled 禁用；
				//   2) 之后所有点击都被方法开头的 `if (this.wxLoginLoading) return` 静默拦截，
				//      既无跳转也无任何日志 —— 用户看到的就是「点了没反应」。
				// 现在补上复位：返回 false（未跳转）或抛异常时恢复按钮可点并给出提示；
				// 跳转成功时页面整体离开，无需复位。
				Promise.resolve(redirectToBackendScanLogin(window.location.host))
					.then((ok) => {
						// 返回 false = 没有跳转（如 /wx/config 未下发 authEntryUrl）。
						// 此时 redirectToBackendScanLogin() 内部已经弹过
						// 「微信扫码登录暂不可用，请使用手机号登录」的 toast，
						// 这里只负责把按钮恢复成可点，避免重复弹两次提示。
						if (ok === false) {
							this.wxLoginLoading = false;
						}
					})
					.catch(() => {
						this.wxLoginLoading = false;
						uni.showToast({
							title: '微信登录调起失败',
							icon: 'none'
						});
					});
			},
			// #endif

			// #ifdef H5
			/** 是否手机浏览器（与 login.vue:620-624 同一正则，保证分端口径一致） */
			isMobileBrowser() {
				const ua = window.navigator.userAgent.toLowerCase();
				return /(phone|pad|pod|iphone|ipod|ios|android|mobile|blackberry|iemobile|mqqbrowser|juc|fennec|wosbrowser|browserng|webos|symbian|windows phone)/i.test(ua);
			},
			// #endif

			// #ifdef H5
			/**
			 * 与正式登录页一致的 H5 手机端微信登录：后端下发小程序 URL Scheme → 打开小程序
			 * subpages/login/H5Login（带 state）→ 用户切回浏览器时查回跳状态接口完成登录。
			 * 参数（path / state）与回调接口与正式登录页完全一致。
			 * H5 专属（用 window / document / 微信跳转能力），小程序与 APP 不编译本方法。
			 */
			startH5MiniProgramLogin() {
				const self = this;
				if (window.__wxjs_environment === 'miniprogram') {
					// 已经在小程序 web-view 中，直接打开小程序登录页
					uni.navigateTo({ url: '/subpages/login/H5Login' });
					return;
				}
				// 修复「H5 点微信一键登录毫无反应」：
				// 原实现先弹 uni.showModal 让用户确认「将打开微信小程序」，确认后才去取
				// /wx/urlScheme 并跳转。但在本机 H5 dev 环境下实测 uni.showModal 调用后
				// success / fail 两个回调都不触发（框架层问题，与业务无关），于是流程永久
				// 卡在这里：既不弹窗、也不跳转、控制台无输出 —— 用户看到的就是「没反应」。
				//
				// 因此去掉这层确认弹窗，直接执行跳转逻辑（少一步点击，也绕开该坑）：
				//   1) 生成一次性 state 并挂上「切回浏览器后查询登录结果」的监听；
				//   2) 向后端要小程序 URL Scheme；
				//   3) 用隐藏 <a> 触发 scheme 打开微信小程序。
				// 失败（拿不到 scheme / 请求异常）时用 toast 明确提示，不再静默。
				const h5State = 'h5_' + Date.now() + '_' + Math.random().toString(36).substr(2, 10);
				self.h5LoginPendingState = h5State;
				self.setupH5LoginVisibilityCheck();
				self.$get('/wx/urlScheme', {
					path: 'subpages/login/H5Login',
					query: 'state=' + encodeURIComponent(h5State)
				}).then(function (schemeRes) {
					const scheme = (schemeRes && schemeRes.data && schemeRes.data.urlScheme) || '';
					if (!scheme) {
						uni.showToast({ title: '获取跳转链接失败，请用手机号登录', icon: 'none', duration: 3000 });
						return;
					}
					const link = document.createElement('a');
					link.href = scheme;
					link.style.display = 'none';
					document.body.appendChild(link);
					link.click();
					document.body.removeChild(link);
				}).catch(function () {
					uni.showToast({ title: '获取跳转链接失败，请用手机号登录', icon: 'none', duration: 3000 });
				});
			},
			// #endif

			// #ifdef H5
			/** 用户从小程序切回浏览器时查询登录结果（与正式登录页同一逻辑；H5 专属） */
			setupH5LoginVisibilityCheck() {
				const self = this;
				if (!this.h5LoginPendingState) return;
				const onVisible = function () {
					if (document.hidden) return;
					if (!self.h5LoginPendingState) return;
					self.$get('/wx/h5-status', { state: self.h5LoginPendingState }).then(function (res) {
						const data = (res && res.data) || res;
						if (data && data.status === 'ok' && data.token) {
							self.h5LoginPendingState = '';
							document.removeEventListener('visibilitychange', onVisible);
							self.handleLoginSuccess({ token: data.token, user: data.user });
						}
					}).catch(function () {
						// 查询失败保留监听器，用户下次切回时重试
					});
				};
				document.addEventListener('visibilitychange', onVisible);
				setTimeout(function () {
					if (self.h5LoginPendingState) {
						console.warn('[LoginGuide][H5登录] 超时，移除 visibility 监听');
						self.h5LoginPendingState = '';
						document.removeEventListener('visibilitychange', onVisible);
					}
				}, 5 * 60 * 1000);
			},
			// #endif

			// ===== 手机号验证码登录（仅 linkShopGuide=true：链接店铺弹窗，与正式登录页参数一致）=====
			openPhoneForm() {
				// #ifdef H5
				if (!this.ensureH5Agreement('phoneForm')) {
					return;
				}
				// #endif
				if (!this.checked) {
					this.showAgreementModal = true;
					return;
				}
				this.phoneFormVisible = true;
			},
			closePhoneForm() {
				this.phoneFormVisible = false;
			},
			clearSmsCountdown() {
				if (this.smsTimer) {
					clearInterval(this.smsTimer);
					this.smsTimer = null;
				}
				this.countdown = 0;
			},
			/** 发送验证码：与正式登录页 login.vue:204-248 同一接口、同一参数 */
			sendSmsCode() {
				// #ifdef H5
				if (!this.ensureH5Agreement('sms')) {
					return;
				}
				// #endif
				if (this.countdown > 0 || this.sendingCode) return;
				if (!this.phone) {
					uni.showToast({ title: '请输入手机号码', icon: 'none' });
					return;
				}
				if (!/^1[3-9]\d{9}$/.test(this.phone)) {
					uni.showToast({ title: '请输入正确的手机号码', icon: 'none' });
					return;
				}
				if (!this.checked) {
					this.showAgreementModal = true;
					return;
				}
				this.sendingCode = true;
				this.$post('/user/auth/sendSmsCode', {
					phone: this.phone
				}, {
					loadingText: '发送中...'
				}).then(() => {
					this.sendingCode = false;
					uni.showToast({ title: '验证码已发送', icon: 'success' });
					this.countdown = 60;
					if (this.smsTimer) clearInterval(this.smsTimer);
					this.smsTimer = setInterval(() => {
						if (this.countdown <= 0) {
							this.clearSmsCountdown();
							return;
						}
						this.countdown--;
					}, 1000);
				}).catch((err) => {
					this.sendingCode = false;
					console.error('[LoginGuide] 验证码发送失败:', err);
					uni.showToast({
						title: (err && err.message) || '验证码发送失败',
						icon: 'none',
						duration: 2000
					});
				});
			},
			/** 手机号登录：与正式登录页 login.vue:262-298 同一接口、同一参数、同一回调落库 */
			submitPhoneLogin() {
				// #ifdef H5
				if (!this.ensureH5Agreement('phoneLogin')) {
					return;
				}
				// #endif
				if (!this.phone || !this.smsCode) {
					uni.showToast({ title: '请输入手机号和验证码', icon: 'none' });
					return;
				}
				if (!this.checked) {
					this.showAgreementModal = true;
					return;
				}
				if (this.phoneLoginLoading) return;
				this.phoneLoginLoading = true;
				this.$post('/user/auth/phoneQuickLogin', {
					phone: this.phone,
					smsCode: this.smsCode
				}, {
					loadingText: '登录中...',
					timeout: 15000
				}).then((data) => {
					this.phoneLoginLoading = false;
					this.handleLoginSuccess(data.data, 'phone');
				}).catch((err) => {
					this.phoneLoginLoading = false;
					console.error('[LoginGuide] 手机号登录失败:', err);
					uni.showToast({
						title: (err && err.message) || '登录失败，请重试',
						icon: 'none',
						duration: 2000
					});
				});
			},

			showAgreementBeforeLogin() {
				// #ifdef H5
				// 需求「H5 多一个协议弹窗和勾选」：H5 下内联勾选框未勾选时点的「微信一键登录」，
				// 也统一走新的协议弹窗（协议正文 + 主动勾选），不再弹旧的「登录需同意」小弹窗。
				if (!this.ensureH5Agreement('wechat')) {
					return;
				}
				// #endif
				this.showAgreementModal = true;
			},

			// 获取用户信息回调（这里会弹出授权窗口）
			async onGetUserInfo(e) {
				console.log('获取用户信息回调:', e);
				
				// 检查协议（再次确认）
				if (!this.checked) {
					this.showAgreementModal = true;
					return;
				}
				
				const userInfo = e.detail.userInfo;
				const errMsg = e.detail.errMsg;
				
				// 用户拒绝授权
				if (errMsg !== 'getUserInfo:ok' || !userInfo) {
					uni.showToast({
						title: '您拒绝了授权，无法登录',
						icon: 'none'
					});
					return;
				}
				
				// 用户同意授权
				console.log('用户同意授权，用户信息:', userInfo);
				await this.doWechatLogin(userInfo);
			},

			// 执行微信登录逻辑
			async doWechatLogin(userInfo) {
				if (this.wxLoginLoading) return;
				this.wxLoginLoading = true;

				uni.showLoading({
					title: '登录中...',
					mask: true
				});

				try {
					// 获取最新的code（在需要时才获取）
					const loginRes = await uni.login();
					const currentCode = loginRes.code;
					
					// 准备请求参数
					const loginParams = {
						code: currentCode,
						userInfo: {
							nickName: userInfo.nickName,
							avatarUrl: userInfo.avatarUrl,
							gender: userInfo.gender,
							country: userInfo.country,
							province: userInfo.province,
							city: userInfo.city
						}
					};

					// 添加推荐人ID（如果有）
					const fxUserId = uni.getStorageSync('fx_user_id');
					if (fxUserId) {
						loginParams.FxUserId = parseInt(fxUserId);
					}

					console.log('微信登录参数:', loginParams);

					// 调用微信登录接口
					const data = await this.$post('/user/auth/wxLogin', loginParams, {
						loadingText: '登录中...',
						timeout: 15000
					});

					this.wxLoginLoading = false;

					// 登录成功后清除推荐人ID
					if (fxUserId) {
						uni.removeStorageSync('fx_user_id');
					}

					// 处理登录成功
					this.handleLoginSuccess(data.data);

				} catch (error) {
					this.wxLoginLoading = false;
					console.error('微信登录失败:', error);
					
					uni.hideLoading();
					
					// 平台判定：小程序 / APP 一律不把后端透传的微信英文原文
					// （如「微信登录失败: invalid appsecret, rid: xxx」）展示给用户，
					// 统一映射为中文可操作提示（H5 会提示改用手机号登录）。
					uni.showToast({
						title: toUserMessage(error),
						icon: 'none',
						duration: 2000
					});
				}
			},

			// 关闭弹窗
			handleClose() {
				this.$emit('close');
			},

			/**
			 * 切换协议勾选
			 * 需求「链接店铺单独判断协议默认勾选」：链接店铺场景（agreementCheckedByDefault=true）
			 * 只改本弹窗状态，不写全局偏好 key，避免影响 APP/小程序其它入口的默认态。
			 */
			toggleAgreement() {
				this.checked = !this.checked;
				if (!this.agreementCheckedByDefault) {
					this.persistAgreementPreference(this.checked);
				}
				if (this.checked) {
					this.showAgreementModal = false;
				}
			},

			confirmAgreement() {
				this.checked = true;
				if (!this.agreementCheckedByDefault) {
					this.persistAgreementPreference(true);
				}
				this.showAgreementModal = false;
			},

			rejectAgreement() {
				this.checked = false;
				if (!this.agreementCheckedByDefault) {
					this.persistAgreementPreference(false);
				}
				this.showAgreementModal = false;
			},

			closeAgreementModal() {
				this.showAgreementModal = false;
			},

			// 打开用户服务协议
			openUserAgreement() {
				// #ifdef H5
				// 需求「H5 多一个协议弹窗和勾选」：H5 下协议改为弹窗内展示正文（正文与协议页同源）
				this.openH5Agreement('user');
				return;
				// #endif
				uni.navigateTo({
					url: '/subpages/agreement/user-agreement'
				});
			},

			// 打开隐私政策
			openPrivacyPolicy() {
				// #ifdef H5
				this.openH5Agreement('privacy');
				return;
				// #endif
				uni.navigateTo({
					url: '/subpages/agreement/privacy-policy'
				});
			},

			// 处理登录成功
			/**
			 * @param {Object} data 后端登录返回体 { token, user }
			 * @param {string} method 登录方式（wechat / phone），落库口径与正式登录页一致
			 *   （login.vue:728-736：token/id/userInfo/__known_user__/hasPhone/hasWechat +
			 *   登录方式），H5 微信扫码回调没带 method 时按 wechat 处理。
			 */
			handleLoginSuccess(data, method = 'wechat') {
				console.log('[LoginGuide] 登录成功:', data);
				
				// 统一token格式
				const token = data.token;
				const tokenWithBearer = token.startsWith('Bearer ') ? token : `Bearer ${token}`;

				// 保存token和用户信息
				try {
					uni.setStorageSync('token', tokenWithBearer);
					uni.setStorageSync('id', data.user.userId);
					uni.setStorageSync('userInfo', data.user);
					uni.setStorageSync('__known_user__', true);
					// 与正式登录页一致的额外落库（原有代码没写，导致链接店铺登录后
					// hasPhone/hasWechat/loginMethod 与正式登录页不一致）
					uni.setStorageSync('hasPhone', !!(data.user && data.user.phone));
					uni.setStorageSync('hasWechat', !!(data.user && (data.user.openid || data.user.unionid)));
					uni.setStorageSync('loginMethod', method);
					console.log('[LoginGuide] Token已保存');
				} catch (e) {
					console.error('[LoginGuide] Token保存失败:', e);
					uni.hideLoading();
					uni.showToast({
						title: '登录失败，请重试',
						icon: 'none'
					});
					return;
				}

				// 清除401跳转标记
				resetLoginRedirectFlag();

				// 隐藏loading
				uni.hideLoading();

				// 通知父组件登录成功
				this.$emit('login-success', data);

				// 关闭登录弹窗
				this.$emit('close');

				// 显示成功提示
				setTimeout(() => {
					uni.showToast({
						title: '登录成功',
						icon: 'success',
						duration: 1500
					});
				}, 300);
			}
		}
	}
</script>

<style scoped lang="scss">
	.login-guide-overlay {
		position: fixed;
		top: 0;
		left: 0;
		right: 0;
		bottom: 0;
		background-color: rgba(0, 0, 0, 0.6);
		z-index: 9999;
		display: flex;
		align-items: flex-end; /* 底部对齐 */
		justify-content: center;
	}

	.login-guide-container {
		width: 100%; /* 宽度100% */
		max-width: 750rpx; /* 可设置最大宽度 */
		background-color: #fff;
		border-radius: 30rpx 30rpx 0 0; /* 只设置顶部圆角 */
		overflow: hidden;
		animation: slideUpFromBottom 0.3s ease-out; /* 使用从底部滑入的动画 */
	}

	@keyframes slideUpFromBottom {
		from {
			transform: translateY(100%); /* 从屏幕底部开始 */
			opacity: 0;
		}

		to {
			transform: translateY(0);
			opacity: 1;
		}
	}

	.login-guide-content {
		padding: 60rpx 40rpx 80rpx; /* 增加底部padding，考虑安全区域 */
		position: relative;
		padding-bottom: calc(80rpx + env(safe-area-inset-bottom)); /* 适配iPhone X等有安全区域的设备 */
	}

	.logo-section {
		display: flex;
		flex-direction: column;
		align-items: center;
		margin-bottom: 40rpx;

		.logo {
			width: 120rpx;
			height: 120rpx;
			border-radius: 20rpx;
			margin-bottom: 20rpx;
		}

		.app-name {
			font-size: 32rpx;
			font-weight: bold;
			color: #333;
		}
	}

	.tips-section {
		display: flex;
		flex-direction: column;
		align-items: center;
		margin-bottom: 40rpx;

		.tips-title {
			font-size: 36rpx;
			font-weight: 600;
			color: #333;
			margin-bottom: 15rpx;
			text-align: center;
		}

		.tips-desc {
			font-size: 26rpx;
			color: #999;
			text-align: center;
			line-height: 1.5;
		}
	}

	.button-group {
		display: flex;
		flex-direction: column;
		gap: 20rpx;
		margin-bottom: 30rpx;

		.login-btn {
			width: 100%;
			height: 90rpx;
			border-radius: 45rpx;
			display: flex;
			align-items: center;
			justify-content: center;
			font-size: 30rpx;
			border: none;
			font-weight: 500;
			transition: all 0.3s;
			
			// 确保按钮可点击
			position: relative;
			z-index: 1;

			&::after {
				border: none;
			}
		}

		.wechat-btn {
			background: #06c05f;
			color: #fff;

			&:active {
				opacity: 0.8;
				transform: scale(0.98);
			}
		}
	}

	.agreement-section {
		display: flex;
		align-items: center;
		justify-content: center;
		margin-top: 20rpx;
		padding: 0 20rpx;

		.custom-checkbox {
			width: 36rpx;
			height: 36rpx;
			display: flex;
			align-items: center;
			justify-content: center;
			margin-right: 10rpx;
			flex-shrink: 0; /* 防止压缩 */
		}

		.checkbox-inner {
			width: 28rpx;
			height: 28rpx;
			border-radius: 50%;
			border: 1rpx solid #ddd;
			display: flex;
			align-items: center;
			justify-content: center;
			transition: all 0.2s;

			&.checked {
				background-color: #45c160;
				border-color: #45c160;
			}
		}

		.agreement-text {
			font-size: 22rpx;
			color: #999;
			line-height: 1.4;
			flex: 1;
			text-align: left;
		}

		.link {
			color: #45c160;
		}
	}

	.close-btn {
		position: absolute;
		top: 20rpx;
		right: 20rpx;
		width: 60rpx;
		height: 60rpx;
		display: flex;
		align-items: center;
		justify-content: center;
		background-color: #f5f5f5;
		border-radius: 50%;
		z-index: 10000;

		&:active {
			background-color: #ebebeb;
		}
	}

	/* 需求「链接店铺登录弹窗要和登录界面参数一样」新增的手机号登录区（仅 linkShopGuide=true 渲染） */
	.phone-login-section {
		margin-top: 12rpx;
		margin-bottom: 20rpx;
	}

	.phone-login-toggle {
		height: 90rpx;
		border: 1rpx solid #06c05f;
		border-radius: 45rpx;
		display: flex;
		align-items: center;
		justify-content: center;
		font-size: 30rpx;
		font-weight: 500;
		color: #06c05f;
	}

	.phone-login-form {
		display: flex;
		flex-direction: column;
		gap: 20rpx;
	}

	.phone-input {
		width: 100%;
		height: 84rpx;
		padding: 0 28rpx;
		box-sizing: border-box;
		border: 1rpx solid #e5e5e5;
		border-radius: 42rpx;
		background-color: #fafafa;
		font-size: 28rpx;
		color: #333;
	}

	.sms-row {
		display: flex;
		align-items: center;
		gap: 16rpx;
	}

	.sms-input {
		flex: 1;
		min-width: 0;
	}

	.sms-btn {
		flex: none;
		height: 84rpx;
		padding: 0 26rpx;
		border-radius: 42rpx;
		background-color: #eaf9f0;
		color: #06c05f;
		font-size: 26rpx;
		display: flex;
		align-items: center;
		justify-content: center;
	}

	.sms-btn--disabled {
		background-color: #f2f3f5;
		color: #999;
	}

	.phone-login-btn {
		width: 100%;
		height: 90rpx;
		border-radius: 45rpx;
		border: none;
		display: flex;
		align-items: center;
		justify-content: center;
		background-color: #06c05f;
		color: #ffffff;
		font-size: 30rpx;
		font-weight: 500;
		line-height: 90rpx;

		&::after {
			border: none;
		}
	}

	.phone-login-switch {
		text-align: center;
		font-size: 26rpx;
		color: #06c05f;
	}

	.agreement-modal-overlay {
		position: absolute;
		inset: 0;
		background: rgba(0, 0, 0, 0.45);
		display: flex;
		align-items: center;
		justify-content: center;
		padding: 40rpx;
		z-index: 10001;
	}

	.agreement-modal-content {
		width: 100%;
		max-width: 620rpx;
		background: #fff;
		border-radius: 24rpx;
		padding: 40rpx 32rpx 32rpx;
	}

	.agreement-modal-title {
		font-size: 32rpx;
		font-weight: 600;
		color: #333;
		text-align: center;
		margin-bottom: 24rpx;
	}

	.agreement-modal-desc {
		font-size: 26rpx;
		color: #666;
		line-height: 1.6;
		text-align: center;
	}

	.agreement-modal-btns {
		display: flex;
		gap: 20rpx;
		margin-top: 32rpx;
	}

	.agreement-modal-btn {
		flex: 1;
		height: 80rpx;
		border-radius: 40rpx;
		display: flex;
		align-items: center;
		justify-content: center;
		font-size: 28rpx;
	}

	.btn-refuse {
		background: #f2f3f5;
		color: #666;
	}

	.btn-agree {
		background: #45c160;
		color: #fff;
	}
</style>
