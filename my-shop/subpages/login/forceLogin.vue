<template>
	<view class="viewport">
		<view class="logo">
			<image class="logo-img" src="/static/logo.jpg"></image>
			<text class="title">需要登录</text>
			<text class="desc">当前功能需要登录后才能使用</text>
			<text v-if="redirectUrl" class="hint">登录后将自动返回刚才页面</text>
		</view>
		<view class="actions">
			<button class="button primary" :disabled="wxLoginLoading" @tap="goLogin">
				<u-icon name="weixin-fill" color="#fff" size="35" style="margin-right: 10rpx;"></u-icon>
				{{ wxLoginLoading ? '正在登录...' : '微信登录' }}
			</button>
		</view>
	</view>
</template>

<script>
	import { resetLoginRedirectFlag } from '../../utils/http.js'
	import { consumePostLoginRedirect } from '../../utils/login-redirect.js'
	import { toUserMessage } from '../../utils/errorMessages.js'
	// #ifdef H5
	// H5 微信 OAuth 登录工具（仅 H5 编译，函数体内部使用 window 等 Web API）
	import { redirectToWechatOAuth, parseWechatOAuthCallback, cleanOAuthParams, h5WechatLogin } from '@/utils/wechat-h5.js'
	// #endif

	export default {
		data() {
			return {
				redirectUrl: '',
				wxLoginLoading: false
			}
		},
		onShow() {
			const token = uni.getStorageSync('token')
			const redirectUrl = uni.getStorageSync('__login_redirect_url__') || ''
			this.redirectUrl = redirectUrl
			if (token) {
				uni.reLaunch({ url: redirectUrl || '/pages/index/index' })
			}

			// #ifdef H5
			// H5 微信 OAuth 回调检测
			this.handleH5OAuthCallback();
			// #endif
		},
		methods: {
			// ========== H5 微信 OAuth 回调处理 ==========
			// #ifdef H5
			handleH5OAuthCallback() {
				const oauth = parseWechatOAuthCallback();
				if (oauth && oauth.code) {
					this.wxLoginLoading = true;
					h5WechatLogin(oauth.code, this).then(data => {
						this.wxLoginLoading = false;
						cleanOAuthParams();
						this.handleLoginSuccess(data.data);
					}).catch(err => {
						this.wxLoginLoading = false;
						cleanOAuthParams();
						console.error('[H5微信登录] forceLogin回调失败:', err);
						// H5 端有手机号登录兜底，文案直接给出口
						uni.showToast({
							title: toUserMessage(err),
							icon: 'none',
							duration: 2000
						});
					});
				}
			},
			// #endif

			goLogin() {
				this.onWechatLogin()
			},
			onWechatLogin() {
				if (this.wxLoginLoading) return
				this.wxLoginLoading = true

				// 微信小程序环境
				// #ifdef MP-WEIXIN
				uni.getUserProfile({
					desc: '用于完善会员资料',
					lang: 'zh_CN',
					success: (profileRes) => {
						const userInfo = profileRes.userInfo || {}
						uni.login({
							success: (loginRes) => {
								const loginParams = {
									code: loginRes.code,
									userInfo: {
										nickName: userInfo.nickName,
										avatarUrl: userInfo.avatarUrl,
										gender: userInfo.gender,
										country: userInfo.country,
										province: userInfo.province,
										city: userInfo.city
									}
								}
								this.$post('/user/auth/wxLogin', loginParams, {
									loadingText: '登录中...',
									timeout: 15000
								}).then(res => {
									this.wxLoginLoading = false
									this.handleLoginSuccess(res.data)
								}).catch(err => {
									this.wxLoginLoading = false
									console.error('微信登录请求失败', err)
									// 平台判定：小程序端不展示后端透传的微信英文原文，统一中文可操作提示
									uni.showToast({
										title: toUserMessage(err),
										icon: 'none',
										duration: 2000
									})
								})
							},
							fail: () => {
								this.wxLoginLoading = false
								uni.showToast({
									title: '登录失败，请重试',
									icon: 'none'
								})
							}
						})
					},
					fail: () => {
						this.wxLoginLoading = false
						uni.showToast({
							title: '获取用户信息失败，请重试',
							icon: 'none'
						})
					}
				})
				// #endif

				// H5 环境 —— 参考小程序：通过微信 OAuth 2.0 网页授权获取 code，对接 /user/auth/wxLogin
				// #ifdef H5
				this.wxLoginLoading = false;
				redirectToWechatOAuth('/subpages/login/forceLogin');
				// #endif

				// APP-PLUS 环境 —— 跳转到主登录页
				// #ifdef APP-PLUS
				this.wxLoginLoading = false
				uni.redirectTo({ url: '/subpages/login/login' })
				// #endif
			},
			handleLoginSuccess(data) {
				const token = data && data.token
				const user = data && data.user
				if (!token || !user || !user.userId) {
					uni.showToast({
						title: '登录失败，请重试',
						icon: 'none'
					})
					return
				}

				const tokenWithBearer = token.startsWith('Bearer ') ? token : `Bearer ${token}`

				try {
					uni.setStorageSync('token', tokenWithBearer)
					uni.setStorageSync('id', user.userId)
					uni.setStorageSync('userInfo', user)
					uni.setStorageSync('__known_user__', true)
				} catch (e) {
					uni.showToast({
						title: '登录失败，请重试',
						icon: 'none'
					})
					return
				}

				resetLoginRedirectFlag()

				const targetUrl = consumePostLoginRedirect() || '/pages/index/index'
				uni.reLaunch({
					url: targetUrl,
					success: () => {
						setTimeout(() => {
							uni.showToast({
								title: '登录成功',
								icon: 'success',
								duration: 1500
							})
						}, 300)
					},
					fail: () => {
						uni.showToast({
							title: '跳转失败，请重试',
							icon: 'none'
						})
					}
				})
			}
		}
	}
</script>

<style scoped lang="scss">
	page {
		height: 100%;
	}

	.viewport {
		display: flex;
		flex-direction: column;
		height: 100%;
		padding: 0 40rpx;
		box-sizing: border-box;
		background: #fff;
	}

	.logo {
		text-align: center;
		display: flex;
		flex-direction: column;
		align-items: center;
		justify-content: center;
		margin-top: 22vh;
	}

	.logo-img {
		width: 120rpx;
		height: 120rpx;
		border-radius: 20rpx;
	}

	.title {
		margin-top: 18rpx;
		font-size: 40rpx;
		font-weight: 700;
		color: #333;
	}

	.desc {
		margin-top: 10rpx;
		font-size: 28rpx;
		color: #666;
	}

	.hint {
		margin-top: 14rpx;
		font-size: 24rpx;
		color: #999;
	}

	.actions {
		margin-top: 80rpx;
		padding: 0 20rpx;
	}

	.button {
		display: flex;
		align-items: center;
		justify-content: center;
		width: 100%;
		height: 80rpx;
		font-size: 30rpx;
		border-radius: 72rpx;
	}

	.primary {
		background-color: #06c05f;
		color: #fff;
	}
</style>
