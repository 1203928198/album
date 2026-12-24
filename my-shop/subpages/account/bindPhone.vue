<template>
	<view class="viewport">
		<view class="header" :style="{'paddingTop': statusBarHeight + 'px'}">
			<u-icon @click="goBack" style="position: absolute; left: 30rpx;" name="arrow-left" color="#333" size="45"></u-icon>
			<view class="header-title">绑定手机号</view>
		</view>

		<view class="content">
			<view class="form-section">
				<view class="input-item">
					<view class="input-label">手机号码</view>
					<input
						class="input"
						type="number"
						v-model="phone"
						placeholder="请输入手机号码"
						maxlength="11"
					/>
				</view>

				<view class="input-item">
					<view class="input-label">验证码</view>
					<view class="code-input-wrapper">
						<input
							class="input code-input"
							type="number"
							v-model="smsCode"
							placeholder="请输入验证码"
							maxlength="6"
						/>
						<button
							class="get-code-btn"
							:disabled="countdown > 0"
							@click="getSmsCode"
						>
							{{ countdown > 0 ? countdown + 's' : '获取验证码' }}
						</button>
					</view>
				</view>

				<button class="submit-btn" @click="submitBind">确认绑定</button>
			</view>

			<view class="tips-section">
				<view class="tips-list">
					<view class="tips-item">
						<text class="tips-dot">•</text>
						<text class="tips-text">绑定后可使用手机号快捷登录</text>
					</view>
					<view class="tips-item">
						<text class="tips-dot">•</text>
						<text class="tips-text">验证码将发送至当前输入的手机号</text>
					</view>
					<view class="tips-item">
						<text class="tips-dot">•</text>
						<text class="tips-text">每个手机号仅能绑定一个账号</text>
					</view>
				</view>
			</view>
		</view>
	</view>
</template>

<script>
	import { consumePostLoginRedirect } from '../../utils/login-redirect.js'

	export default {
		data() {
			return {
				statusBarHeight: 0,
				phone: '',
				smsCode: '',
				countdown: 0,
				timer: null
			}
		},
		mounted() {
			// 获取状态栏高度
			const systemInfo = uni.getSystemInfoSync()
			this.statusBarHeight = systemInfo.statusBarHeight || 0
		},
		beforeDestroy() {
			if (this.timer) {
				clearInterval(this.timer)
			}
		},
		onUnload() {
			if (this.timer) {
				clearInterval(this.timer)
			}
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

			// 获取短信验证码
			getSmsCode() {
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

				// 调用发送验证码接口
				// 绑定场景必须用「绑定手机号验证码」端点：后端 UserServiceImpl.bindPhone 用
				// codeType="BIND_PHONE" 校验（UserServiceImpl:540），而验证码按 phone+codeType 存
				// （SmsServiceImpl:102 REDIS_CODE_PREFIX+phone+":"+codeType）⇒ 用 /user/auth/sendSmsCode
				// 发出来的登录验证码永远校验不过。
				// 端点：POST /user/settings/phone/bind/code，body SendCodeRequest{phone}
				this.$post('/user/settings/phone/bind/code', {
					phone: this.phone
				}, {
					loadingText: '发送中...'
				}).then(data => {
					console.log('验证码发送成功', data)
					uni.showToast({
						title: '验证码已发送',
						icon: 'success'
					})

					// 开始倒计时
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

			// 提交绑定
			submitBind() {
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

				if (!this.smsCode) {
					uni.showToast({
						title: '请输入验证码',
						icon: 'none'
					})
					return
				}

				// 调用绑定手机号接口
				// 后端 /user/auth/* 只有登录家族，没有 bindPhone；真正的首次绑定手机号端点是
				// POST /user/settings/phone/bind（UserSettingsController:285 → UserServiceImpl.bindPhone），
				// body = ChangePhoneDTO{phone, code, codeType(默认 CHANGE_PHONE)}
				// —— 字段名是 code（不是 smsCode），且 codeType 有 Java 默认值、无需前端传。
				this.$post('/user/settings/phone/bind', {
					phone: this.phone,
					code: this.smsCode
				}, {
					loadingText: '绑定中...'
				}).then(data => {
					console.log('绑定手机号成功', data)

					// 更新本地存储的绑定状态
					uni.setStorageSync('hasPhone', true)
					// 该端点返回 Result<Void>（business data 为空），不能无条件拿 data.user 覆盖本地 userInfo
					if (data && data.user) {
						uni.setStorageSync('userInfo', data.user)
					} else {
						const cachedUserInfo = uni.getStorageSync('userInfo')
						if (cachedUserInfo && typeof cachedUserInfo === 'object') {
							cachedUserInfo.phone = this.phone
							uni.setStorageSync('userInfo', cachedUserInfo)
						}
					}

					uni.showToast({
						title: '绑定成功',
						icon: 'success'
					})

					// 延迟跳转到首页或上一页
					setTimeout(() => {
						const pages = getCurrentPages()
						if (pages.length > 1) {
							uni.navigateBack()
						} else {
							const targetUrl = consumePostLoginRedirect() || '/pages/index/index'
							uni.reLaunch({
								url: targetUrl
							})
						}
					}, 1000)
				}).catch(err => {
					console.error('绑定手机号失败', err)
					uni.showToast({
						title: err.message || '绑定失败，请重试',
						icon: 'none',
						duration: 2000
					})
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

	.form-section {
		margin-bottom: 40rpx;

		.input-item {
			margin-bottom: 30rpx;

			.input-label {
				font-size: 28rpx;
				color: #666;
				margin-bottom: 10rpx;
			}

			.input {
				width: 100%;
				height: 90rpx;
				background-color: #fff;
				border-radius: 12rpx;
				padding: 0 30rpx;
				font-size: 30rpx;
				color: #333;
				box-sizing: border-box;
			}

			.code-input-wrapper {
				position: relative;
				display: flex;
				align-items: center;

				.code-input {
					padding-right: 220rpx;
				}

				.get-code-btn {
					position: absolute;
					right: 0;
					top: 50%;
					transform: translateY(-50%);
					height: 60rpx;
					line-height: 60rpx;
					font-size: 24rpx;
					color: #fff;
					background-color: #07c160;
					border-radius: 8rpx;
					padding: 0 20rpx;
					min-width: 180rpx;
					text-align: center;

					&[disabled] {
						background-color: #ccc;
					}
				}
			}
		}

		.submit-btn {
			width: 100%;
			height: 90rpx;
			line-height: 90rpx;
			font-size: 32rpx;
			color: #fff;
			background-color: #07c160;
			border-radius: 12rpx;
			margin-top: 20rpx;
			box-shadow: 0 4rpx 12rpx rgba(7, 193, 96, 0.3);
		}
	}

	.tips-section {
		background-color: #fff;
		border-radius: 16rpx;
		padding: 30rpx;

		.tips-list {
			.tips-item {
				display: flex;
				align-items: flex-start;
				margin-bottom: 16rpx;

				.tips-dot {
					color: #07c160;
					font-size: 28rpx;
					margin-right: 10rpx;
					flex-shrink: 0;
				}

				.tips-text {
					font-size: 26rpx;
					color: #666;
					line-height: 1.6;
					flex: 1;
				}
			}
		}
	}
</style>
