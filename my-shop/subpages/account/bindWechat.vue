<template>
	<view class="viewport">
		<view class="header" :style="{ 'paddingTop': statusBarHeight + 'px' }">
			<u-icon @click="goBack" style="position: absolute; left: 30rpx;" name="arrow-left" color="#333"
				size="45"></u-icon>
			<view class="header-title">绑定微信</view>
		</view>

		<view class="content">
			<view class="tips-section">
				<view class="tips-title">需要绑定微信</view>
				<view class="tips-desc">根据系统要求，手机号登录需要绑定微信账号才能继续使用</view>
			</view>

			<view class="action-section">
				<button class="bind-btn" :disabled="wxLoginLoading" @click="bindWechat">
					<u-icon name="weixin-fill" color="#fff" size="40" style="margin-right: 10rpx;"></u-icon>
					{{ wxLoginLoading ? '正在绑定...' : '立即绑定微信' }}
				</button>

				<view class="skip-section" v-if="allowSkip">
					<button class="skip-btn" @click="skipBind">暂时跳过</button>
				</view>
			</view>

			<view class="help-section">
				<view class="help-title">绑定说明</view>
				<view class="help-list">
					<view class="help-item">
						<text class="help-dot">•</text>
						<text class="help-text">绑定后可使用微信快捷登录</text>
					</view>
					<view class="help-item">
						<text class="help-dot">•</text>
						<text class="help-text">绑定信息仅用于身份验证，不会泄露隐私</text>
					</view>
					<view class="help-item">
						<text class="help-dot">•</text>
						<text class="help-text">随时可在设置中解绑或更换微信</text>
					</view>
				</view>
			</view>
		</view>
	</view>
</template>

<script>
import { consumePostLoginRedirect } from '../../utils/login-redirect.js'
import { resetLoginRedirectFlag } from '../../utils/http.js'

export default {
	data() {
		return {
			statusBarHeight: 0,
			allowSkip: false, // 是否允许跳过绑定
			wxLoginLoading: false // 登录加载状态
		}
	},
	mounted() {
		// 获取状态栏高度
		const systemInfo = uni.getSystemInfoSync()
		this.statusBarHeight = systemInfo.statusBarHeight || 0

		// 检查是否允许跳过（根据实际情况设置）
		this.allowSkip = false
	},
	methods: {
		// 返回
		goBack() {
			const pages = getCurrentPages()
			if (pages.length > 1) {
				uni.navigateBack()
			} else {
				uni.reLaunch({
					url: '/pages/index/index'
				})
			}
		},

		// 绑定微信
		bindWechat() {
			if (this.wxLoginLoading) return;

			// #ifdef MP-WEIXIN
			this.wxLoginLoading = true;
			uni.getUserProfile({
				desc: '用于完善会员资料',
				lang: 'zh_CN',
				success: (infoRes) => {
					console.log('获取用户信息成功:', infoRes)
					const userInfo = infoRes.userInfo

					// 获取微信登录 code
					uni.login({
						success: (loginRes) => {
							const code = loginRes.code
							console.log('微信登录 code:', code)

							const loginParams = {
								code: code
							}

							// 调用绑定微信接口
							// 后端 /user/auth/* 只有登录家族，没有 bindWechat；真正的绑定端点是
							// POST /user/bindWechat（UserController:73），body 是 Map<String,String>，
							// 只读取 params.get("code") → userService.bindWechatByCode(userId, code)。
							// 注意：body 的 value 必须是字符串——把 userInfo 这种嵌套对象一起发过去，
							// Jackson 无法把对象反序列化成 String，会直接 400，所以这里只发 code。
							this.$post('/user/bindWechat', loginParams, {
								loadingText: '绑定中...',
								timeout: 15000
							}).then(data => {
								this.wxLoginLoading = false;
								console.log('绑定微信成功', data)

								// 更新本地存储的绑定状态
								uni.setStorageSync('hasWechat', true)

								uni.showToast({
									title: '绑定成功',
									icon: 'success'
								})

								// 延迟跳转到首页
								setTimeout(() => {
									const targetUrl = consumePostLoginRedirect() || '/pages/index/index'
									uni.reLaunch({
										url: targetUrl
									})
								}, 1000)
							}).catch(err => {
								this.wxLoginLoading = false;
								console.error('绑定微信失败', err)
								uni.showToast({
									title: err.message || '绑定失败，请重试',
									icon: 'none',
									duration: 2000
								})
							})
						},
						fail: (err) => {
							this.wxLoginLoading = false;
							console.error('获取微信登录 code 失败', err)
							uni.showToast({
								title: '获取登录授权失败，请重试',
								icon: 'none'
							})
						}
					})
				},
				fail: (err) => {
					this.wxLoginLoading = false;
					console.error('获取用户信息失败', err)
					uni.showToast({
						title: '获取用户信息失败，请重试',
						icon: 'none'
					})
				}
			})
			// #endif

			// #ifdef APP-PLUS
			this.wxLoginLoading = true;
			// 延迟调起 loading，给 JS 线程留出喘息机会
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

					// App端参数处理逻辑
					const loginParams = {
						platform: 'APP'
					};

					if (loginRes.code || (authResult && authResult.code)) {
						// 方案A：优先传 code，强制后端换取 UnionID
						loginParams.code = loginRes.code || authResult.code;
						console.log('App微信绑定：使用 code 模式');
					} else if (authResult && authResult.openid) {
						// 兜底方案：如果没有 code，则传递 openid 和 unionid
						loginParams.openid = authResult.openid;
						loginParams.unionid = authResult.unionid;
						console.log('App微信绑定：使用 openid 兜底模式');
					}

					// 只有当 code 和 openid 都没有时才算失败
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

					// 调用绑定微信接口
					// 同上：真实端点 POST /user/bindWechat（body Map<String,String>，只读 code）。
					// App 端的 openid/unionid 兜底参数后端并不读取，缺 code 时会返回「缺少微信登录code」。
					this.$post('/user/bindWechat', loginParams, {
						loadingText: '绑定中...',
						timeout: 15000
					}).then(data => {
						this.wxLoginLoading = false;
						uni.hideLoading();
						console.log('App绑定微信成功', data);
						uni.setStorageSync('hasWechat', true);
						uni.showToast({
							title: '绑定成功',
							icon: 'success'
						});
						setTimeout(() => {
							const targetUrl = consumePostLoginRedirect() || '/pages/index/index';
							uni.reLaunch({
								url: targetUrl
							});
						}, 1000);
					}).catch(err => {
						this.wxLoginLoading = false;
						uni.hideLoading();
						console.error('App绑定微信后端验证失败', err);
						uni.showToast({
							title: err.message || '绑定失败，请重试',
							icon: 'none'
						});
					});
				},
				fail: (err) => {
					this.wxLoginLoading = false;
					uni.hideLoading();
					console.error('App微信登录授权失败', err);
					// 用户取消授权不弹提示
					if (err.code !== 30005 && (err.errMsg && err.errMsg.indexOf('cancel') === -1)) {
						uni.showToast({
							title: '微信授权失败',
							icon: 'none'
						});
					}
				}
			});
			// #endif

			// #ifdef H5
			uni.showToast({
				title: 'H5环境暂不支持微信绑定',
				icon: 'none'
			})
			// #endif
		},

		// 跳过绑定
		skipBind() {
			uni.showModal({
				title: '提示',
				content: '确定要暂时跳过微信绑定吗？部分功能可能无法使用。',
				confirmText: '确定跳过',
				cancelText: '继续绑定',
				success: (res) => {
					if (res.confirm) {
						// 跳转到首页
						const targetUrl = consumePostLoginRedirect() || '/pages/index/index'
						uni.reLaunch({
							url: targetUrl
						})
					}
				}
			})
		}
	}
}
</script>

<style scoped lang="scss">
page {
	height: 100%;
	background-color: #f5f5f5;
}

.viewport {
	display: flex;
	flex-direction: column;
	height: 100%;
	background-color: #f5f5f5;
}

.header {
	display: flex;
	align-items: center;
	padding: 30rpx;
	position: relative;
	height: 44px;
	background-color: #fff;

	.header-title {
		flex: 1;
		text-align: center;
		font-size: 32rpx;
		font-weight: bold;
		color: #333;
	}
}

.content {
	flex: 1;
	display: flex;
	flex-direction: column;
	padding: 40rpx;
}

.tips-section {
	margin-bottom: 60rpx;

	.tips-title {
		font-size: 40rpx;
		font-weight: bold;
		color: #333;
		margin-bottom: 20rpx;
		text-align: center;
	}

	.tips-desc {
		font-size: 28rpx;
		color: #666;
		text-align: center;
		line-height: 1.6;
	}
}

.action-section {
	margin-bottom: 60rpx;

	.bind-btn {
		width: 100%;
		height: 90rpx;
		line-height: 90rpx;
		font-size: 32rpx;
		color: #fff;
		background-color: #07c160;
		border-radius: 12rpx;
		display: flex;
		align-items: center;
		justify-content: center;
		box-shadow: 0 4rpx 12rpx rgba(7, 193, 96, 0.3);
	}

	.skip-section {
		margin-top: 30rpx;
		display: flex;
		justify-content: center;

		.skip-btn {
			background: none;
			border: none;
			font-size: 28rpx;
			color: #999;
			padding: 20rpx 40rpx;
		}
	}
}

.help-section {
	background-color: #fff;
	border-radius: 16rpx;
	padding: 30rpx;

	.help-title {
		font-size: 30rpx;
		font-weight: bold;
		color: #333;
		margin-bottom: 20rpx;
	}

	.help-list {
		.help-item {
			display: flex;
			align-items: flex-start;
			margin-bottom: 16rpx;

			.help-dot {
				color: #07c160;
				font-size: 28rpx;
				margin-right: 10rpx;
				flex-shrink: 0;
			}

			.help-text {
				font-size: 26rpx;
				color: #666;
				line-height: 1.6;
				flex: 1;
			}
		}
	}
}
</style>
