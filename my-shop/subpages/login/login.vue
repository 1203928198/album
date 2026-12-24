<template>
	<view class="viewport">
		<view class="navbar"></view>
		<!-- 主登录页面 -->
		<template v-if="!showQuickLoginForm">
			<view class="logo">
				<image style="border-radius: 20rpx;" src="/static/logo.jpg"></image>
				<text class="app-name" style="margin-top: 10rpx;">微微云相册</text>
				<text class="app-slogan">专注私域经营，安全高效</text>
			</view>
			<view class="login">
				<button class="button wechat" :disabled="wxLoginLoading" @tap="onWechatLogin"
					style="margin-bottom: 20rpx;">
					<u-icon name="weixin-fill" color="#fff" size="35" style="margin-right: 10rpx;"></u-icon>
					{{ wxLoginLoading ? '正在登录...' : '微信登录' }}
				</button>
				<button class="button phone" style=" color: #000;margin-top: 20rpx;" @click="showQuickLoginForm = true">
					<!-- 【2026-10-26 需求「Web 页面尺寸微调 / 手机版按钮展示调整」】
					     工作区里这行曾写成 src="./subpages/login/static/phone.png"（HEAD 是 ./static/phone.png）。
					     相对路径是按「当前页面/路由目录」解析的，于是：
					       · H5：/subpages/login/login + ./subpages/login/static/... → 404，
					         编译日志 `文件查找失败：'./subpages/login/static/phone.png'`，界面表现为
					         「手机号登录」左侧一个破图图标（甲方截图里就是这个）；
					       · 小程序：同样按页面目录解析成 subpages/login/subpages/login/static/... → 也取不到图。
					     改法：H5 用站点根绝对路径 /subpages/login/static/phone.png（该文件随构建输出到此处，
					     已实测 naturalWidth=200、加载成功）；小程序 / APP 恢复 HEAD 里的 ./static/phone.png
					     （相对页面目录 = subpages/login/static/phone.png，与 10-23 已验证通过的小程序包一致）。 -->
					<!-- #ifdef H5 -->
					<image src="/subpages/login/static/phone.png" mode="widthFix" class="icon icon-phone"></image>
					<!-- #endif -->
					<!-- #ifndef H5 -->
					<image src="./static/phone.png" mode="widthFix" class="icon icon-phone"></image>
					<!-- #endif -->
					手机号登录
				</button>
			</view>
		</template>

		<!-- 手机号快捷登录表单 -->
		<template v-else>
			<view class="header" :style="{ 'paddingTop': statusBarHeight + 'px' }">
				<u-icon @click="showQuickLoginForm = false" style="position: absolute;left:30rpx" name="arrow-left"
					color='#333' size="45"></u-icon>
			</view>
			<view class="quick-login-form">
				<view class="title">
					{{ loginType === 'phone' ? '手机快捷登录' : '账号密码登录' }}
				</view>
				<view class="form-container">
					<!-- 手机验证码登录 -->
					<template v-if="loginType === 'phone'">
						<input class="input" type="text" v-model="phone" placeholder="请输入手机号码" />
						<view class="code-input-container">
							<input class="input code-input" type="text" v-model="smsCode" placeholder="请输入验证码" />
							<button class="get-code-btn" :disabled="countdown > 0" @tap="getVerificationCode">
								{{ countdown > 0 ? `${countdown}s后获取` : '获取验证码' }}
							</button>
						</view>
					</template>

					<!-- 账号密码登录 -->
					<template v-else>
						<input class="input" type="text" v-model="account" placeholder="请输入账号/手机号" />
						<input class="input" type="password" v-model="password" placeholder="请输入密码" />
					</template>
					<view v-if="loginType !== 'phone'" style="text-align:right;color:#3576f5;font-size:26rpx;margin-bottom:20rpx" @tap="openPasswordReset">忘记密码？</view>
					<!-- #ifdef APP-PLUS -->
					<input class="input" type="text" v-model="inviteCode" placeholder="邀请码（选填）" />
					<!-- #endif -->

					<button class="login-btn" :disabled="wxLoginLoading" @tap="handleLogin">
						{{ wxLoginLoading ? '正在登录...' : (loginType === 'phone' ? '登录' : '账号登录') }}
					</button>
				</view>

				<!-- 切换登录方式 -->
				<view class="switch-login" @tap="toggleLoginType">
					<text class="switch-text">{{ loginType === 'phone' ? '账号登录' : '手机快捷登录' }}</text>
				</view>
			</view>
		</template>

		<view class="tips">
			<!-- 登录协议 -->
			<view class="agreement">
				<view class="custom-checkbox" @tap="toggleAgreement">
					<view class="checkbox-inner" :class="{ 'checked': checked }">
						<u-icon v-if="checked" name="checkmark" color="#ffffff" size="16"></u-icon>
					</view>
				</view>
				<view class="agreement-text">
					同意
					<text class="link" @tap="openUserAgreement">《用户服务协议》</text>
					和
					<text class="link" @tap="openPrivacyPolicy">《隐私政策》</text>
				</view>
			</view>
		</view>
		<!-- 协议弹窗（点击登录未同意时弹出） -->
		<view class="modal-overlay" v-if="showModal" @click="closeModal">
			<view class="modal-content" @click.stop>
				<view class="modal-title">登录需同意</view>
				<view class="modal-desc">
					<text class="link" @tap="openUserAgreement">《服务协议》</text>
					和
					<text class="link" @tap="openPrivacyPolicy">《隐私政策》</text>
				</view>
				<view class="modal-btns">
					<view class="modal-btn btn-refuse" @click="toggleAgreement2">不同意</view>
					<view class="modal-btn btn-agree" @click="toggleAgreement">同意</view>
				</view>
			</view>
		</view>
		
		<!-- #ifdef H5 -->
		<!-- 跳转微信小程序弹窗（仅 H5：手机浏览器没有原生调起微信的能力，需要先提示再跳小程序） -->
		<view class="jump-modal-overlay" v-if="showJumpModal" @click="cancelJump">
			<view class="jump-modal-content" @click.stop>
				<view class="jump-modal-text">前往微信小程序授权登录</view>
				<view class="jump-modal-btns">
					<view class="jump-modal-btn jump-modal-btn-cancel" @click="cancelJump">取消</view>
					<view class="jump-modal-btn jump-modal-btn-confirm" @click="confirmJump">前往</view>
				</view>
			</view>
		</view>

		<!-- PC 浏览器微信扫码登录：扫一扫打开小程序 H5Login 页确认，回浏览器轮询登录结果 -->
		<view class="jump-modal-overlay" v-if="qrLoginVisible" @click="cancelQrLogin">
			<view class="jump-modal-content" @click.stop>
				<view class="jump-modal-text">微信扫码登录</view>
				<view class="qr-box">
					<image v-if="qrLoginImage" class="qr-image" :src="qrLoginImage" mode="widthFix"></image>
					<view v-else class="qr-placeholder">
						<text>{{ qrLoginStatus === 'loading' ? '正在生成二维码...' : '二维码暂不可用' }}</text>
					</view>
				</view>
				<view class="qr-tip">{{ qrLoginTip }}</view>
				<view class="jump-modal-btns">
					<view class="jump-modal-btn jump-modal-btn-cancel" @click="cancelQrLogin">取消</view>
					<view class="jump-modal-btn jump-modal-btn-confirm" @click="refreshQrLogin">刷新二维码</view>
				</view>
				<view class="qr-alt" @click="usePhoneLoginInstead">改用手机号登录</view>
			</view>
		</view>
		<!-- #endif -->
	</view>
</template>

<script>
import { rememberCurrentAccount } from "@/utils/accountSessions.js";
import baseURL from '../../utils/BaseUrl.js'
import JiguangConfig from '../../utils/JiguangConfig.js'
import { resetLoginRedirectFlag } from '../../utils/http.js'
import { consumePostLoginRedirect } from '../../utils/login-redirect.js'
import { toUserMessage } from '../../utils/errorMessages.js'
const APP_LOGIN_AGREEMENT_STORAGE_KEY = 'app_login_agreement_checked'
// #ifdef H5
// H5 专属登录依赖（小程序 / APP 不编译本段，避免 H5 代码进入小程序产物）：
//   - wechat-h5.js：微信网页授权，函数体内部直接使用 window / navigator
//   - qrcode：PC 扫码二维码渲染（browser 构建提供 toDataURL）
//   - 下列常量：PC 扫码轮询参数，间隔 2s，上限 3 分钟（到点作废二维码并提示刷新，不会一直转）
import { redirectToWechatOAuth, parseWechatOAuthCallback, cleanOAuthParams, h5WechatLogin } from '@/utils/wechat-h5.js'
import QRCode from 'qrcode'
const PC_QR_POLL_INTERVAL_MS = 2000
const PC_QR_POLL_TIMEOUT_MS = 3 * 60 * 1000
// #endif

export default {
	data() {
		return {
			showModal: false,
			// #ifdef H5
			// 跳转微信小程序确认弹窗（仅 H5 使用：H5 手机端没有原生调起微信的能力）
			showJumpModal: false,
			// #endif
			// #ifdef H5
			checked: true, // H5默认勾选
			// #endif 
			// #ifdef MP-WEIXIN
			checked: false, // 小程序默认不勾选，需用户手动确认
			// #endif
			// #ifndef H5 
			// #ifndef MP-WEIXIN
			checked: false, // 其他默认不勾选
			// #endif
			// #endif
			code: '',
			avatarUrl: '',
			baseImgUrl: baseURL,
			testOpenIds: ['oXtyl5oiGzw6e07KGZHnNlC1XSRM', 'oXtyl5oiHbw6e09LGZHnVlC1XcdT'],
			showQuickLoginForm: false,
			loginType: 'phone',
			phone: '',
			smsCode: '',
			account: '',
			password: '',
			countdown: 0,
			timer: null,
			statusBarHeight: 0,
			wxLoginLoading: false,
			// #ifdef H5
			// H5 专属登录状态：仅 PC 扫码弹窗 / 手机端跳小程序回跳轮询使用，
			// 小程序 / APP 不编译本段（两端 data 结构与改动前一致）。
			h5LoginPendingState: '',
			// #endif
			// 邀请码：APP-PLUS 登录表单与各端 persistInviteCode() 都会读取，必须全平台存在，
			// 因此不放进上面的 H5 专属块。
			inviteCode: '',
			// #ifdef H5
			// PC 浏览器扫码登录弹窗状态
			qrLoginVisible: false,
			qrLoginImage: '',
			qrLoginStatus: 'idle',
			qrLoginTip: '',
			qrLoginState: '',
			h5PollTimer: null,
			h5PollDeadline: 0,
			h5LoginDone: false
			// #endif
	}
	},
	
	onShow() {
		// #ifdef APP-PLUS || MP-WEIXIN
		this.restoreAgreementPreference()
		this.showModal = !this.checked
		// #endif
		// #ifdef H5
		this.handleH5OAuthCallback();
		// #endif
	},
	
	created() {
		// #ifdef MP-WEIXIN
		this.getWxLoginCode();
		// #endif
		// #ifdef APP-PLUS || MP-WEIXIN
		this.restoreAgreementPreference()
		// #endif

		
		// H5 微信 OAuth 回调检测：从 URL 解析 code 并完成登录
		// 注意：onShow 中也会调用，这里仅作兜底


		const userInfo = uni.getStorageSync('userInfo');
		if (userInfo) {
			this.avatarUrl = userInfo.avatarName ? `${this.baseImgUrl}/avatar/${userInfo.avatarName}` : '';
			// this.avatarUrl = userInfo.avatarName ? `https://q.wwyxc.xyz/api/files/images/avatar/${userInfo.avatarName}` : '';
		}
		const systemInfo = uni.getSystemInfoSync();
		this.statusBarHeight = systemInfo.statusBarHeight || 0;
	},
	beforeDestroy() {
		if (this.timer) {
			clearInterval(this.timer)
		}
		// #ifdef H5
		this.stopH5StatusPoll();
		// #endif
	},
	methods: {
        openPasswordReset() {
          const phone = /^1[3-9]\d{9}$/.test(this.account) ? this.account : this.phone;
          uni.navigateTo({ url:'/subpages/login/resetPassword' + (/^1[3-9]\d{9}$/.test(phone) ? '?phone=' + phone : '') });
        },
		restoreAgreementPreference() {
			// #ifdef APP-PLUS || MP-WEIXIN
			this.checked = uni.getStorageSync(APP_LOGIN_AGREEMENT_STORAGE_KEY) === true
			// #endif
		},
		persistInviteCode() {
			const code = String(this.inviteCode || '').trim()
			if (code) {
				uni.setStorageSync('fx_user_id', code)
			}
			return uni.getStorageSync('fx_user_id')
		},
		attachInviteParams(params = {}) {
			const fxUserId = this.persistInviteCode()
			if (fxUserId) {
				const parsed = parseInt(fxUserId, 10)
				params.FxUserId = Number.isNaN(parsed) ? fxUserId : parsed
			}
			return params
		},
		persistAgreementPreference(value) {
			// #ifdef APP-PLUS || MP-WEIXIN
			uni.setStorageSync(APP_LOGIN_AGREEMENT_STORAGE_KEY, !!value)
			// #endif
		},

		getVerificationCode() {
			if (!this.phone) {
				uni.showToast({
					title: '请输入手机号码',
					icon: 'none'
				})
				return
			}

			if (!/^1[3-9]\d{9}$/.test(this.phone)) {
				uni.showToast({
					title: '请输入正确的手机号码',
					icon: 'none'
				})
				return
			}

			this.$post('/user/auth/sendSmsCode', {
				phone: this.phone
			}, {
				loadingText: '发送中...'
			}).then(data => {
				console.log('验证码发送成功', data)
				uni.showToast({
					title: '验证码已发送',
					icon: 'success'
				})

				this.countdown = 60
				this.timer = setInterval(() => {
					if (this.countdown <= 0) {
						clearInterval(this.timer)
						return
					}
					this.countdown--
				}, 1000)
			}).catch(err => {
				console.error('验证码发送失败', err)
				uni.showToast({
					title: err.message || '验证码发送失败',
					icon: 'none',
					duration: 2000
				})
			})
		},

		toggleLoginType() {
			this.loginType = this.loginType === 'phone' ? 'account' : 'phone';
		},

		handleLogin() {
			if (this.loginType === 'phone') {
				this.handlePhoneLogin();
			} else {
				this.handleAccountLogin();
			}
		},

		handlePhoneLogin() {
			if (!this.phone || !this.smsCode) {
				uni.showToast({
					title: '请输入手机号和验证码',
					icon: 'none'
				})
				return
			}

			if (!this.checked) {
				this.showModal = true
				return
			}

			if (this.wxLoginLoading) return;
			this.wxLoginLoading = true;

			this.$post('/user/auth/phoneQuickLogin', this.attachInviteParams({
				phone: this.phone,
				smsCode: this.smsCode
			}), {
				loadingText: '登录中...',
				timeout: 15000
			}).then(data => {
				this.wxLoginLoading = false;
				uni.setStorageSync('loginMethod', 'phone');
				uni.removeStorageSync('fx_user_id');
				this.handleLoginSuccess(data.data);
			}).catch(err => {
				this.wxLoginLoading = false;
				console.error('手机号登录失败', err)
				uni.showToast({
					title: err.message || '登录失败，请重试',
					icon: 'none',
					duration: 2000
				})
			})
		},

		handleAccountLogin() {
			if (!this.account || !this.password) {
				uni.showToast({
					title: '请输入账号和密码',
					icon: 'none'
				})
				return
			}

			if (!this.checked) {
				this.showModal = true
				return
			}

			if (this.wxLoginLoading) return;
			this.wxLoginLoading = true;

			this.$post('/user/auth/login', this.attachInviteParams({
				account: this.account,
				password: this.password
			}), {
				loadingText: '登录中...',
				timeout: 15000
			}).then(data => {
				this.wxLoginLoading = false;
				uni.setStorageSync('loginMethod', 'account');
				this.handleLoginSuccess(data.data);
			}).catch(err => {
				this.wxLoginLoading = false;
				console.error('账号登录失败', err)
				let errMsg = '登录失败，请重试';
				if (err && err.message) {
					errMsg = err.message;
				}
				uni.showToast({
					title: errMsg,
					icon: 'none',
					duration: 2000
				});
			});
		},

		toggleAgreement() {
			this.checked = !this.checked;
			this.persistAgreementPreference(this.checked);
			this.showModal = false
		},
		toggleAgreement2() {
			this.checked = false;
			this.persistAgreementPreference(false);
			this.showModal = false
		},
		openUserAgreement() {
			uni.navigateTo({
				url: '/subpages/agreement/user-agreement'
			});
		},
		openPrivacyPolicy() {
			uni.navigateTo({
				url: '/subpages/agreement/privacy-policy'
			});
		},

		openRechargeAgreement() {
			uni.navigateTo({
				url: '/subpages/agreement/recharge-agreement'
			});
		},

		// 获取手机验证码（保留兼容旧调用）
		sendSmsCode() {
			this.getVerificationCode();
		},

		closeModal() {
			this.showModal = false;
		},

		async getWxLoginCode() {
			const res = await uni.login();
			this.code = res.code;
			console.log("微信登录code:", this.code);
		},

		// ========== H5 微信 OAuth 回调处理 ==========
		// #ifdef H5
handleH5OAuthCallback() {
    const oauth = parseWechatOAuthCallback();
    
    // 如果没有 code，直接返回
    if (!oauth || !oauth.code) {
        return;
    }
    
    // 如果正在处理登录请求，直接返回
    if (this.isLoginProcessing) {
        console.log('[登录] 正在处理登录请求，跳过重复触发');
        return;
    }
    
    // 只在确认有 code 且需要发起请求时才设置锁
    this.isLoginProcessing = true;
    this.wxLoginLoading = true;
    
    h5WechatLogin(oauth.code, this)
        .then(data => {
            uni.setStorageSync('loginMethod', 'wechat');
            this.handleLoginSuccess(data.data);
        })
        .catch(err => {
            console.error('[H5微信登录] 失败:', err);
            // H5 端不做「原文透传」：给中文提示 + 手机号登录出口
            uni.showToast({
                title: toUserMessage(err),
                icon: 'none',
                duration: 2000
            });
        })
        .finally(() => {
            // ✅ 在 finally 中确保状态被重置
            this.wxLoginLoading = false;
            this.isLoginProcessing = false;
            cleanOAuthParams();
        });
},
// #endif


		// 微信登录
		onWechatLogin() {
			if (this.wxLoginLoading) return;

			// 微信小程序环境 —— 参考：uni.login + getUserProfile → POST /user/auth/wxLogin
			// #ifdef MP-WEIXIN
			if (!this.checked) {
				this.showModal = true;
				return;
			}
			this.wxLoginLoading = true;
			uni.getUserProfile({
				desc: '用于完善会员资料',
				lang: 'zh_CN',
				success: (infoRes) => {
					console.log('获取用户信息成功:', infoRes);
					const userInfo = infoRes.userInfo;
					uni.login({
						success: (loginRes) => {
							this.code = loginRes.code;
							const loginParams = {
								code: this.code,
								userInfo: {
									nickName: userInfo.nickName,
									avatarUrl: userInfo.avatarUrl,
									gender: userInfo.gender,
									country: userInfo.country,
									province: userInfo.province,
									city: userInfo.city
								}
							};
							this.attachInviteParams(loginParams);
							this.$post('/user/auth/wxLogin', loginParams, {
								loadingText: '登录中...',
								timeout: 15000
							}).then(data => {
								this.wxLoginLoading = false;
								if (loginParams.FxUserId) {
									uni.removeStorageSync('fx_user_id');
								}
								uni.setStorageSync('loginMethod', 'wechat');
								this.handleLoginSuccess(data.data);
							}).catch(err => {
								this.wxLoginLoading = false;
								console.error('微信登录请求失败', err);
								// 平台判定：小程序端不把后端透传的微信英文原文（invalid appsecret, rid: xxx）
								// 直接抛给用户，统一走 toUserMessage 给出中文可操作提示。
								uni.showToast({
									title: toUserMessage(err),
									icon: 'none',
									duration: 2000
								});
							});
						},
						fail: (err) => {
							this.wxLoginLoading = false;
							console.error('获取微信登录code失败', err);
							uni.showToast({
								title: '登录失败，请重试',
								icon: 'none'
							});
						}
					});
				},
				fail: (err) => {
					this.wxLoginLoading = false;
					console.error('获取用户信息失败', err);
					uni.showToast({
						title: '获取用户信息失败，请重试',
						icon: 'none'
					});
				}
			});
			// #endif

			// App端环境
			// #ifdef APP-PLUS
			if (!this.checked) {
				this.showModal = true
				return;
			}
			if (!plus.runtime.isApplicationExist({ pname: 'com.tencent.mm', action: 'weixin://' })) {
				uni.showToast({
					title: '未安装微信客户端',
					icon: 'none'
				});
				return;
			}

			this.wxLoginLoading = true;

			setTimeout(() => {
				if (this.wxLoginLoading) {
					uni.showLoading({
						title: '正在调起微信...',
						mask: true
					});
				}
			}, 100);

			uni.login({
				provider: 'weixin',
				success: (loginRes) => {
					console.log('App微信登录授权成功:', loginRes);
					const authResult = loginRes.authResult;

					const loginParams = {
						platform: 'APP'
					};

					if (loginRes.code || (authResult && authResult.code)) {
						loginParams.code = loginRes.code || authResult.code;
						console.log('App微信登录：使用 code 模式');
					} else if (authResult && authResult.openid) {
						loginParams.openid = authResult.openid;
						loginParams.unionid = authResult.unionid;
						console.log('App微信登录：使用 openid 兜底模式');
					}

					if (!loginParams.code && !loginParams.openid) {
						this.wxLoginLoading = false;
						uni.hideLoading();
						console.error('App微信登录获取凭证失败，完整结果:', loginRes);
						uni.showToast({
							title: '获取微信授权失败',
							icon: 'none'
						});
						return;
					}

					this.attachInviteParams(loginParams);

					this.$post('/user/auth/appWxLogin', loginParams, {
						loadingText: '登录中...',
						timeout: 15000
					}).then(data => {
						this.wxLoginLoading = false;
						uni.hideLoading();
						if (loginParams.FxUserId) {
							uni.removeStorageSync('fx_user_id');
						}
						uni.setStorageSync('loginMethod', 'wechat');
						this.handleLoginSuccess(data.data);
					}).catch(err => {
						this.wxLoginLoading = false;
						uni.hideLoading();
						console.error('App微信登录后端验证失败', err);
						uni.showToast({
							title: toUserMessage(err),
							icon: 'none'
						});
					});
				},
				fail: (err) => {
					this.wxLoginLoading = false;
					uni.hideLoading();
					console.error('App微信登录授权失败', err);
					if (err.code !== 30005 && (err.errMsg && err.errMsg.indexOf('cancel') === -1)) {
						uni.showToast({
							title: '微信授权失败',
							icon: 'none'
						});
					}
				}
			});
			// #endif

			// H5 环境 —— 参考小程序：通过微信 OAuth 2.0 网页授权获取 code，对接同一个后端接口
			// #ifdef H5
			if (this.wxLoginLoading) {
				// 不再静默 return：交互必须有反馈
				uni.showToast({ title: '正在登录中，请稍候…', icon: 'none' });
				return;
			}

			// 检测是否是移动端浏览器（微信内打开也属于移动端）
			if (this.isMobileBrowser()) {
				// 移动端浏览器/微信内：跳微信小程序 H5Login 页确认 → 回浏览器查询登录结果（既有链路）
				this.navigateToMiniProgramH5Login();
			} else {
				// PC 浏览器：页内直接弹出二维码（扫一扫打开小程序确认登录），并轮询登录状态
				this.startPcQrLogin(false);
			}
			// #endif
		},

		// ========== H5：PC 浏览器扫码登录（二维码 + 轮询 + 超时 + 取消） ==========
		// #ifdef H5
		/**
		 * 打开 PC 扫码登录弹窗
		 * 链路（复用项目既有「跳小程序 → 回浏览器查询」这套，未另写新接口）：
		 *   GET /wx/urlScheme（后端实时生成小程序 URL Scheme，带 state）
		 *   → 前端把 scheme 渲染成二维码 → 用户用微信扫一扫 → 小程序 subpages/login/H5Login 确认
		 *   → 后端把 token 缓存到 h5_login:{state} → 前端轮询 GET /wx/h5-status 拿到 token 完成登录。
		 * 任何环节失败都给出明确可操作提示，绝不出现"点了没反应"。
		 * @param {Boolean} force 刷新时忽略"正在生成中"的重复保护
		 */
		startPcQrLogin(force) {
			var vm = this;
			if (vm.qrLoginVisible && vm.qrLoginStatus === 'loading' && !force) return;

			// 立即打开弹窗（保证点击一定有可见反馈）
			vm.qrLoginVisible = true;
			vm.qrLoginStatus = 'loading';
			vm.qrLoginImage = '';
			vm.qrLoginTip = '正在生成微信登录二维码…';

			vm.stopH5StatusPoll();
			vm.h5LoginDone = false;
			vm.qrLoginState = 'h5_' + Date.now() + '_' + Math.random().toString(36).substr(2, 10);

			vm.$get('/wx/urlScheme', {
				path: 'subpages/login/H5Login',
				query: 'state=' + encodeURIComponent(vm.qrLoginState)
			}, {
				showLoading: false
			}).then(function (res) {
				var scheme = (res && res.data && res.data.urlScheme) || '';
				if (!scheme) {
					throw new Error('后端未返回小程序跳转链接');
				}
				return vm.renderQrImage(scheme);
			}).then(function (dataUrl) {
				if (!vm.qrLoginVisible) return; // 用户已取消
				vm.qrLoginImage = dataUrl;
				vm.qrLoginStatus = 'ready';
				vm.qrLoginTip = '请用微信「扫一扫」扫描上方二维码，在小程序中点击「确认登录」；登录后本页自动跳转';
				vm.startH5StatusPoll(vm.qrLoginState, PC_QR_POLL_TIMEOUT_MS, PC_QR_POLL_INTERVAL_MS, function () {
					// 超时：作废当前二维码（停轮询 + 清图），提示用户刷新，绝不一直转
					vm.qrLoginStatus = 'expired';
					vm.qrLoginImage = '';
					vm.qrLoginTip = '二维码已过期，请点击「刷新二维码」重新获取，或改用手机号登录';
				});
			}).catch(function (err) {
				console.error('[PC微信扫码登录] 生成二维码失败:', err);
				if (!vm.qrLoginVisible) return;
				vm.qrLoginStatus = 'error';
				vm.qrLoginImage = '';
				vm.qrLoginTip = '二维码获取失败，请点击「刷新二维码」重试，或改用手机号登录';
			});
		},

		/** 把 URL Scheme 渲染为二维码 dataURL */
		renderQrImage(scheme) {
			return new Promise(function (resolve, reject) {
				try {
					QRCode.toDataURL(scheme, {
						width: 260,
						margin: 1,
						errorCorrectionLevel: 'M'
					}, function (err, url) {
						if (err || !url) {
							reject(err || new Error('二维码渲染失败'));
							return;
						}
						resolve(url);
					});
				} catch (e) {
					reject(e);
				}
			});
		},

		refreshQrLogin() {
			this.startPcQrLogin(true);
		},

		/** 取消/关闭/点遮罩：停轮询 + 复位按钮状态，避免后台空转 */
		cancelQrLogin() {
			this.stopH5StatusPoll();
			this.qrLoginVisible = false;
			this.qrLoginImage = '';
			this.qrLoginStatus = 'idle';
			this.qrLoginTip = '';
			this.qrLoginState = '';
			this.wxLoginLoading = false;
		},

		/** 二维码不可用 / 环境不支持时的兜底出口 */
		usePhoneLoginInstead() {
			this.cancelQrLogin();
			this.showQuickLoginForm = true;
			uni.showToast({ title: '请使用手机号登录', icon: 'none' });
		},

		/**
		 * 轮询 GET /wx/h5-status 获取登录结果（PC 扫码 与 手机端跳小程序 共用）
		 * @param {String} state h5 登录标识
		 * @param {Number} timeoutMs 超时时间
		 * @param {Number} intervalMs 轮询间隔
		 * @param {Function} onTimeout 超时回调
		 */
		startH5StatusPoll(state, timeoutMs, intervalMs, onTimeout) {
			var vm = this;
			if (!state) return;
			vm.stopH5StatusPoll();
			vm.h5PollDeadline = Date.now() + (timeoutMs || 2 * 60 * 1000);

			var poll = function () {
				if (vm.h5LoginDone) {
					vm.stopH5StatusPoll();
					return;
				}
				if (Date.now() > vm.h5PollDeadline) {
					vm.stopH5StatusPoll();
					if (typeof onTimeout === 'function') onTimeout();
					return;
				}
				vm.$get('/wx/h5-status', { state: state }, {
					showLoading: false
				}).then(function (res) {
					var data = (res && res.data) || res;
					if (!data || data.status !== 'ok') return; // pending：继续轮询
					if (vm.h5LoginDone) return;
					if (!data.token || !data.user) {
						vm.stopH5StatusPoll();
						if (vm.qrLoginVisible) {
							vm.qrLoginStatus = 'error';
							vm.qrLoginTip = '登录信息不完整，请刷新二维码重试，或改用手机号登录';
						} else {
							uni.showToast({ title: '登录信息不完整，请重试', icon: 'none', duration: 3000 });
						}
						return;
					}
					vm.h5LoginDone = true;
					vm.stopH5StatusPoll();
					vm.cancelQrLogin();
					uni.setStorageSync('loginMethod', 'wechat');
					console.log('[H5微信登录] 轮询到登录结果，开始登录');
					vm.handleLoginSuccess({ token: data.token, user: data.user });
				}).catch(function (err) {
					// 轮询失败不打断流程，等下一次 tick 重试
					console.warn('[H5微信登录] 轮询登录状态失败:', err);
				});
			};

			vm.h5PollTimer = setInterval(poll, intervalMs || 2000);
			poll();
		},

		stopH5StatusPoll() {
			if (this.h5PollTimer) {
				clearInterval(this.h5PollTimer);
				this.h5PollTimer = null;
			}
		},
		// #endif

		// #ifdef H5
		// ========== 以下方法全部是 H5 专属（直接使用 window / document、
		// 以及 H5 专用接口 /wx/urlScheme、/wx/h5-status）==========
		// 之前这段代码没有被 #ifdef H5 包住，会被编译进小程序/APP 产物（虽然小程序没有任何
		// 入口调用它们，属于死代码，但违反「H5 专属逻辑一律 #ifdef H5」的隔离要求，故统一收口。

		// 检测是否是移动端浏览器
		isMobileBrowser() {
			const ua = window.navigator.userAgent.toLowerCase();
			// 判断是否是移动端
			return /(phone|pad|pod|iphone|ipod|ios|android|mobile|blackberry|iemobile|mqqbrowser|juc|fennec|wosbrowser|browserng|webos|symbian|windows phone)/i.test(ua);
		},

		// 跳转到微信小程序的 H5Login 页面
		navigateToMiniProgramH5Login() {
			this.tryOpenMiniProgram();
		},
		
		// 尝试使用微信能力跳转到小程序（手机端专属，不提供备用登录方案）
		tryOpenMiniProgram() {
			// 如果已经在小程序 web-view 中，直接使用 uni.navigateTo
			if (window.__wxjs_environment === 'miniprogram') {
				uni.navigateTo({
					url: '/subpages/login/H5Login'
				});
				return;
			} 
			
			// 显示跳转提示弹窗
			this.showJumpModal = true;
		},
		
		// 确认跳转微信小程序（从后端动态获取 URL Scheme，用户返回浏览器时通过 visibilitychange 完成登录）
		confirmJump() {
			var vm = this;
			vm.showJumpModal = false;
			
			// 生成唯一 state，用于关联本次 H5 登录请求
			var h5State = 'h5_' + Date.now() + '_' + Math.random().toString(36).substr(2, 10);
			vm.h5LoginPendingState = h5State;
			vm.h5LoginDone = false;
			
			// 注册页面可见性监听：用户从小程序切回浏览器时触发
			vm.setupVisibilityCheck();
			
			// 从后端实时获取微信小程序 URL Scheme，跳转到专用登录页并传入 state
			vm.$get('/wx/urlScheme', { path: 'subpages/login/H5Login', query: 'state=' + encodeURIComponent(h5State) }, { showLoading: false }).then(function (res) {
				var scheme = (res && res.data && res.data.urlScheme) || '';
				if (!scheme) {
					uni.showToast({ title: '获取跳转链接失败，请改用手机号登录', icon: 'none', duration: 3000 });
					return;
				}
				// 创建一个隐藏的 a 标签来触发跳转
				var link = document.createElement('a');
				link.href = scheme;
				link.style.display = 'none';
				document.body.appendChild(link);
				link.click();
				document.body.removeChild(link);
				// 兜底：部分手机浏览器不触发 visibilitychange，同时轮询登录状态
				// #ifdef H5
				vm.startH5StatusPoll(h5State, 5 * 60 * 1000, 3000, function () {
					console.warn('[H5登录] 轮询超时，未获取到登录结果');
				});
				// #endif
			}).catch(function () {
				uni.showToast({ title: '获取跳转链接失败，请改用手机号登录', icon: 'none', duration: 3000 });
			});
		},
		
		// 注册页面可见性监听：用户从小程序切回浏览器时查询登录结果
		setupVisibilityCheck() {
			var vm = this;
			var state = vm.h5LoginPendingState;
			if (!state) return;
			
			var onVisible = function () {
				if (document.hidden) return;
				if (!vm.h5LoginPendingState) return;
				if (vm.h5LoginDone) return;
				
				console.log('[H5登录] 检测到页面可见，查询登录状态');
				
				vm.$get('/wx/h5-status', { state: vm.h5LoginPendingState }, { showLoading: false }).then(function (res) {
					var data = (res && res.data) || res;
					if (data && data.status === 'ok' && data.token && data.user) {
						console.log('[H5登录] 登录成功，获取到token');
						vm.h5LoginDone = true;
						vm.h5LoginPendingState = '';
						// #ifdef H5
						vm.stopH5StatusPoll();
						// #endif
						document.removeEventListener('visibilitychange', onVisible);
						uni.setStorageSync('loginMethod', 'wechat');
						vm.handleLoginSuccess({ token: data.token, user: data.user });
					}
				}).catch(function () {
					// 查询失败，保留监听器，用户下次切回时重试
				});
			};
			
			document.addEventListener('visibilitychange', onVisible);
			
			// 自动清理：5 分钟后移除监听器（防止内存泄漏）
			setTimeout(function () {
				if (vm.h5LoginPendingState) {
					console.warn('[H5登录] 超时，移除visibility监听');
					vm.h5LoginPendingState = '';
					document.removeEventListener('visibilitychange', onVisible);
				}
			}, 5 * 60 * 1000);
		},
		
		// 取消跳转
		cancelJump() {
			this.showJumpModal = false;
			this.wxLoginLoading = false;
			this.h5LoginPendingState = '';
			// #ifdef H5
			this.stopH5StatusPoll();
			// #endif
		},
		// #endif

		// 处理登录成功（所有平台共用）
		handleLoginSuccess(data) {
			console.log('[登录] 开始处理登录成功逻辑', data);

			const token = data.token;
			const tokenWithBearer = token.startsWith('Bearer ') ? token : `Bearer ${token}`;

			try {
				uni.setStorageSync('token', tokenWithBearer);
				uni.setStorageSync('id', data.user.userId);
				uni.setStorageSync('userInfo', data.user);
				uni.setStorageSync('__known_user__', true);
				uni.removeStorageSync('fx_user_id');

				const hasPhone = !!(data.user && data.user.phone);
				const hasWechat = !!(data.user && (data.user.openid || data.user.unionid));
				uni.setStorageSync('hasPhone', hasPhone);
				uni.setStorageSync('hasWechat', hasWechat);

				console.log('[登录] Token已同步保存:', tokenWithBearer.substring(0, 20) + '...');
				console.log('[登录] 用户ID已保存:', data.user.userId);

				const savedToken = uni.getStorageSync('token');
				if (!savedToken) {
					throw new Error('Token保存失败');
				}
				console.log('[登录] Token保存验证通过');
			} catch (e) {
				console.error('[登录] Token保存失败:', e);
				uni.showToast({
					title: '登录失败，请重试',
					icon: 'none'
				});
				return;
			}

			resetLoginRedirectFlag();
			rememberCurrentAccount();

			const userId = data.user.userId;

			if (!userId) {
				console.log('[登录] 手机号未注册，引导绑定微信登录流程');

				uni.reLaunch({
					url: '/subpages/account/bindWechat',
					success: () => {
						console.log('[登录] 跳转绑定微信页面成功');
						setTimeout(() => {
							uni.showToast({
								title: '请绑定微信',
								icon: 'none',
								duration: 2000
							});
						}, 300);
					}
				});
				return;
			}

			if (data.user && data.user.avatarName) {
				this.avatarUrl = `${this.baseImgUrl}/avatar/${data.user.avatarName}`;
				console.log('[登录] 设置头像URL:', this.avatarUrl);
			}

			console.log('[登录] 准备跳转首页...');

			const targetUrl = consumePostLoginRedirect() || "/pages/index/index"
			uni.reLaunch({
				url: targetUrl,
				success: () => {
					console.log('[登录] 跳转首页成功');
					setTimeout(() => {
						uni.showToast({
							title: '登录成功',
							icon: 'success',
							duration: 1500
						});
					}, 300);
				},
				fail: (err) => {
					console.error('[登录] 跳转首页失败:', err);
					uni.showToast({
						title: '跳转失败，请重试',
						icon: 'none'
					});
				}
			});
		},

		handleLoginError(err) {
			console.error('登录失败', err);
			uni.showToast({
				title: '登录失败，请重试',
				icon: 'none'
			});
		},

		onGetphonenumber(ev) {
			const encryptedData = ev.detail.encryptedData;
			const iv = ev.detail.iv;
			console.log(ev);

			uni.showToast({
				icon: "none",
				title: "手机号快捷登录成功",
				duration: 500
			});

			setTimeout(() => {
				uni.switchTab({
					url: "/pages/index/index",
				})
			}, 1000);
		}
	}
}
</script>

<style scoped lang="scss">
/* 快捷登录表单样式 */
.header {
	display: flex;
	align-items: center;
	padding: 30rpx;
	position: relative;
	height: 44px;
}

.quick-login-form {
	flex: 1;
	display: flex;
	flex-direction: column;
	padding: 30rpx 40rpx;
}

.title {
	font-size: 40rpx;
	font-weight: 700;
	margin-bottom: 60rpx;
	color: #333;
}

.form-container {
	margin-bottom: 30rpx;
}

.input {
	width: 100%;
	height: 90rpx;
	font-size: 30rpx;
	border-bottom: 1px solid #eee;
	padding-left: 20rpx;
	margin-bottom: 30rpx;
	box-sizing: border-box;
	color: #333;
}

.code-input-container {
	position: relative;
	display: flex;
	align-items: center;
	margin-bottom: 30rpx;
}

.code-input {
	padding-right: 200rpx;
}

.get-code-btn {
	position: absolute;
	right: 0;
	top: 10rpx;
	width: 180rpx;
	height: 60rpx;
	line-height: 60rpx;
	font-size: 26rpx;
	color: #fff;
	background-color: #06c05f;
	border: none;
	border-radius: 72rpx;
	text-align: center;
	padding: 0;

	&[disabled] {
		background-color: rgba(204, 204, 204, 0.3098);
		color: #666;
	}
}

.login-btn {
	width: 100%;
	height: 90rpx;
	line-height: 90rpx;
	font-size: 32rpx;
	color: #fff;
	background-color: #06c05f;
	border-radius: 72rpx;
	margin: 60rpx 0 10rpx;
	text-align: center;
	box-shadow: 0 2px 4px 2px #f5f5f5;
}

.switch-login {
	width: 100%;
	height: 90rpx;
	line-height: 90rpx;
	font-size: 32rpx;
	display: flex;
	justify-content: center;
	border: 1px solid rgba(0, 0, 0, .1);
	border-radius: 72rpx;
	color: #000;
	box-shadow: 0 2px 4px 2px #f5f5f5;
}

.agreement {
	display: flex;
	align-items: center;
	justify-content: center;
	margin: 40rpx 0 20rpx;
}

.custom-checkbox {
	width: 36rpx;
	height: 36rpx;
	display: flex;
	align-items: center;
	justify-content: center;
	margin-right: 10rpx;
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
	font-size: 24rpx;
	color: #999;
}

.link {
	color: #6391bd;
}

.app-name {
	font-size: 40rpx;
	font-weight: bold;
	color: #333;
	margin-bottom: 10rpx;
}

.app-slogan {
	font-size: 28rpx;
	color: #999;
}

page {
	height: 100%;
}

.viewport {
	display: flex;
	flex-direction: column;
	height: 100%;
	padding: 0 40rpx;
	padding-bottom: calc(40rpx + env(safe-area-inset-bottom));
	box-sizing: border-box;
}

.logo {
	text-align: center;
	display: flex;
	flex-direction: column;
	align-items: center;
	justify-content: center;

	image {
		width: 120rpx;
		height: 120rpx;
		margin-top: 15vh;
	}
}

.login {
	display: flex;
	flex-direction: column;
	padding: 40rpx 40rpx 20rpx;
	margin-top: 100rpx;

	.button {
		display: flex;
		align-items: center;
		justify-content: center;
		width: 100%;
		height: 90rpx;
		font-size: 32rpx;
		border-radius: 72rpx;
		color: #fff;
		box-shadow: 0 4rpx 8rpx 4rpx #f5f5f5;

		.icon {
			font-size: 40rpx;
			margin-right: 6rpx;

		}
	}

	.phone {
		background-color: #fff;
	}

	.wechat {
		background-color: #06c05f;
	}
}

.extra {
	.caption {
		flex: 1;
		display: flex;
		font-size: 26rpx;
		color: #999;
		align-items: center;

		text {
			text-align: center;

			&:nth-child(1) {
				width: 220rpx;
				line-height: 1;
				border-top: 1rpx solid #ddd;
			}

			&:last-child {
				width: 220rpx;
				line-height: 1;
				border-top: 1rpx solid #ddd;
			}
		}
	}
}

.tips {
	position: absolute;
	bottom: 80rpx;
	left: 20rpx;
	right: 20rpx;
	font-size: 22rpx;
	color: #999;
	display: flex;
	flex-direction: column;
	justify-content: center;
	align-items: center;
}

/* 弹窗遮罩 */
.modal-overlay {
	position: fixed;
	top: 0;
	left: 0;
	width: 100%;
	height: 100%;
	background-color: rgba(0, 0, 0, 0.5);
	display: flex;
	align-items: center;
	justify-content: center;
	z-index: 9999;
}

/* 弹窗内容 */
.modal-content {
	width: 70%;
	background-color: #ffffff;
	border-radius: 20rpx;
	padding: 40rpx 30rpx;
	display: flex;
	flex-direction: column;
	align-items: center;
}

.modal-title {
	font-size: 36rpx;
	font-weight: 500;
	color: #000000;
	margin-bottom: 30rpx;
}

.modal-desc {
	font-size: 28rpx;
	color: #333333;
	margin-bottom: 40rpx;
}

.modal-btns {
	width: 100%;
	display: flex;
	border-top: 1rpx solid #eeeeee;
}

.modal-btn {
	flex: 1;
	height: 80rpx;
	line-height: 80rpx;
	text-align: center;
	font-size: 32rpx;
}

.btn-refuse {
	color: #999999;
	border-right: 1rpx solid #eeeeee;
}

.btn-agree {
	color: #39b54a;
	font-weight: 500;
}

/* 跳转微信小程序弹窗 */
.jump-modal-overlay {
	position: fixed;
	top: 0;
	left: 0;
	width: 100%;
	height: 100%;
	background-color: rgba(0, 0, 0, 0.5);
	display: flex;
	align-items: center;
	justify-content: center;
	z-index: 9999;
}

.jump-modal-content {
	width: 480rpx;
	background-color: #ffffff;
	border-radius: 24rpx;
	padding: 48rpx 36rpx 36rpx;
	display: flex;
	flex-direction: column;
	align-items: center;
}

.jump-modal-text {
	font-size: 30rpx;
	font-weight: 500;
	color: #333333;
	margin-bottom: 40rpx;
	text-align: center;
	line-height: 1.5;
	width: 100%;
}

.jump-modal-btns {
	width: 100%;
	display: flex;
	gap: 20rpx;
}

.jump-modal-btn {
	flex: 1;
	padding: 16rpx 0;
	text-align: center;
	font-size: 28rpx;
	font-weight: 500;
	border-radius: 36rpx;
	border: 2rpx solid transparent;
}

.jump-modal-btn-cancel {
	color: #333333;
	background-color: #f5f5f5;
	border-color: #d9d9d9;
}

.jump-modal-btn-confirm {
	color: #ffffff;
	background-color: #07c160;
}

.jump-modal-btn:active {
	opacity: 0.8;
}

/* #ifdef H5 */
/* PC 扫码登录二维码（仅 H5 使用，沿用跳转弹窗的配色与圆角，不改动原有布局） */
.qr-box {
	width: 260rpx;
	height: 260rpx;
	margin-bottom: 24rpx;
	display: flex;
	align-items: center;
	justify-content: center;
	background-color: #ffffff;
	border: 2rpx solid #eeeeee;
	border-radius: 12rpx;
	overflow: hidden;
}

.qr-image {
	width: 240rpx;
	height: 240rpx;
}

.qr-placeholder {
	font-size: 24rpx;
	color: #999999;
	text-align: center;
	line-height: 1.5;
	padding: 0 20rpx;
}

.qr-tip {
	font-size: 24rpx;
	color: #999999;
	line-height: 1.5;
	text-align: center;
	margin-bottom: 32rpx;
	width: 100%;
}

.qr-alt {
	margin-top: 24rpx;
	font-size: 26rpx;
	color: #07c160;
	text-align: center;
	width: 100%;
}

.qr-alt:active {
	opacity: 0.7;
}
/* #endif */

/* ===================== 需求「Web 页面尺寸微调」=========================
   需求原文：电脑版全局宽高、登录布局；手机版按钮展示调整；只改动 web，
   不影响小程序/APP；参考链接 www.szwego.com。

   现状（2026-10-26 本机 HBuilderX + Edge 1440×900 实测截图）：
     1) 电脑版：App.vue 的 onLaunch 已把 #app 收成 670px 白列居中（与参考站一致），
        但本页仍按手机 375 设计 —— .login 里的按钮写死 width:100%，于是在 670px 列里
        被横向拉成约 620px 宽、仅 45px 高的「扁条」；
     2) 电脑版：协议行 .tips 是 position:absolute;bottom:80rpx，不参与文档流，
        实测直接压在「手机号登录」按钮上（甲方截图里的重叠即为此）；
     3) 手机版：两个按钮都在 .login 的 40rpx 横向 padding 里再叠 .viewport 的 40rpx，
        左右边距偏大、按钮偏窄；白底按钮没有描边，与绿色主按钮视觉重量不统一；
        页面较短时协议行同样会与按钮重叠。

   改法（只动 H5 的尺寸/间距，不动任何业务逻辑、接口、事件绑定）：
     · 电脑版（≥1024px）按参考站口径：按钮固定 430px 宽居中、48px 高、16px 字号，
       logo/名称/slogan 用 px 定位，协议行回到文档流紧跟按钮，不再重叠；
     · 手机版（<1024px）：按钮统一 96rpx 高、48rpx 圆角、去掉过重的投影，
       白底按钮补 1rpx 描边；横向 padding 收到 .viewport 一处（左右各 40rpx）；
     · 两端都把 .tips 从 absolute 改成文档流 + margin-top:auto：
       外层 .viewport 是 height:100% 的纵向 flex，贴底效果不变，
       但空间不足时会自然下移，不会叠在按钮上。

   兼容性：整段包在 #ifdef H5 内（编译期裁剪），小程序 / APP 端 CSS 与改动前逐字节一致。 */
/* #ifdef H5 */
/* 电脑版：与参考站 www.szwego.com 的登录页对齐（670px 白列内的居中卡片式布局） */
@media screen and (min-width: 1024px) {
	.viewport {
		padding: 0;
	}

	.logo image {
		width: 76px;
		height: 76px;
		margin-top: 14vh;
		border-radius: 16px;
	}

	.app-name {
		font-size: 28px;
		margin-bottom: 8px;
	}

	.app-slogan {
		font-size: 15px;
	}

	.login {
		/* 参考站实测按钮宽约 430px：固定宽度并水平居中，避免被 670px 列拉长 */
		width: 430px;
		max-width: calc(100% - 48px);
		margin: 72px auto 0;
		padding: 0;
	}

	.login .button {
		height: 48px;
		font-size: 16px;
		border-radius: 24px;
		box-shadow: none;
	}

	.login .button::after {
		border: none;
	}

	.login .phone {
		border: 1px solid rgba(0, 0, 0, 0.12);
	}

	.icon-phone {
		width: 18px;
	}

	/* 协议行：absolute → 文档流，紧跟按钮下方 32px（原实现会压在按钮上） */
	.tips {
		position: static;
		left: auto;
		right: auto;
		bottom: auto;
		margin: 32px auto 0;
		padding: 0;
	}

	.agreement-text {
		font-size: 13px;
	}

	/* 手机号/账号密码快捷登录表单同样收进 430px 居中列：
	   原实现 .quick-login-form 是 flex:1 的整宽容器，电脑版下输入框会被拉成 670px 宽、
	   而字号仍是 0.5px/rpx 的手机尺寸（15px），比例失真。这里只改尺寸，不动任何逻辑。 */
	.quick-login-form {
		width: 430px;
		max-width: calc(100% - 48px);
		margin: 40px auto 0;
		padding: 0;
	}

	.title {
		font-size: 22px;
		margin-bottom: 32px;
	}

	.input {
		height: 48px;
		font-size: 15px;
		margin-bottom: 20px;
	}

	.code-input-container {
		margin-bottom: 20px;
	}

	.login-btn,
	.switch-login {
		height: 48px;
		line-height: 48px;
		font-size: 16px;
		border-radius: 24px;
	}

	.get-code-btn {
		width: 110px;
		height: 34px;
		line-height: 34px;
		font-size: 13px;
		top: 7px;
	}
}

/* 手机版：按钮展示调整（尺寸/描边/间距统一，协议行不再压住按钮） */
@media screen and (max-width: 1023px) {
	.login {
		/* 横向 padding 统一由 .viewport 提供（左右各 40rpx），这里不再叠加 */
		padding: 40rpx 0 20rpx;
	}

	.login .button {
		height: 96rpx;
		font-size: 32rpx;
		border-radius: 48rpx;
		box-shadow: none;
	}

	.login .button::after {
		border: none;
	}

	.login .phone {
		border: 1rpx solid rgba(0, 0, 0, 0.12);
	}

	.icon-phone {
		width: 36rpx;
	}

	.tips {
		position: static;
		left: auto;
		right: auto;
		bottom: auto;
		margin-top: auto;
		padding: 24rpx 0 8rpx;
	}
}
/* #endif */

/* 按钮点击反馈 */
.btn-wechat:active:not(.btn-disabled),
.btn-phone:active:not(.btn-disabled) {
	transform: scale(0.98);
	opacity: 0.9;
}

.modal-btn:active {
	opacity: 0.8;
}

.icon-phone {
	width: 35rpx;
}

.navbar {
	width: 100%;
	height: 90rpx;
}
</style>
