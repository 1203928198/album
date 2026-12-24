<template>
	<!-- 弹窗遮罩层 -->
	<view class="modal-mask" v-if="showModal" @tap="closeModal">
		<!-- 弹窗内容 -->
		<view class="modal-content" @tap.stop>
			<!-- 弹窗标题 -->
			<view class="modal-title">本机号码</view>

			<!-- 手机号显示 -->
			<view class="modal-phone">
				{{phoneDisplay}}
			</view>

			<!-- 登录按钮 -->
			<button class="modal-login-btn" :loading="isLoading" @click="oneClickLogin">一键登录</button>

			<!-- 协议区域 -->
			<view class="modal-agreement">
				<view class="custom-checkbox" @tap="toggleAgreement">
					<view class="checkbox-inner" :class="{'checked': agreed}">
						<u-icon v-if="agreed" name="checkmark" color="#ffffff" size="16"></u-icon>
					</view>
				</view>
				<view class="agreement-text">
					同意 <text class="link" @tap.stop="openAgreement('auth')">《联通统一认证服务条款》</text>
				</view>
			</view>
		</view>
	</view>
</template>

<script>
	import baseURL from '../../utils/BaseUrl.js'
	import { consumePostLoginRedirect } from '../../utils/login-redirect.js'

	export default {
		props: {
			showModal: {
				type: Boolean,
				default: false
			},
			userPhone: {
				type: String,
				default: '13188888973'
			}
		},
		data() {
			return {
				phoneDisplay: '', // 显示的手机号格式
				isLoading: false, // 登录按钮加载状态
				// #ifdef MP-WEIXIN
				agreed: false, // 小程序默认不勾选，需用户手动确认
				// #endif
				// #ifndef MP-WEIXIN
				agreed: true, // 是否同意协议
				// #endif
				// 用于测试的登录参数
				loginParams: {
					"uuid": "captcha_code:cd5f68f8e5194a00af77b575466e87c6",
					"code": "81",
					"password": "uK7YViHy6a15JfA5/eDBry389rMGmuQV2eCgFajYKvoFBy0RbtlTw0DKz7UxewWe0cpjaJyZJCyUGdCzWbYPwA==",
					"username": "12312345@qq.com"
				}
			}
		},
		watch: {
			userPhone: {
				immediate: true,
				handler(newVal) {
					this.formatPhoneNumber(newVal);
				}
			}
		},
		methods: {
			// 格式化手机号显示
			formatPhoneNumber(phone) {
				if (phone && phone.length === 11) {
					this.phoneDisplay = phone.substring(0, 3) + '****' + phone.substring(7);
				} else {
					this.phoneDisplay = phone;
				}
			},

			// 一键登录
			oneClickLogin() {
				if (!this.agreed) {
					uni.showToast({
						title: '请先同意服务条款',
						icon: 'none'
					});
					return;
				}

				this.isLoading = true;

				// 调用登录接口
				this.$post('/commAuth/login', this.loginParams, {
					loadingText: '登录中...'
				}).then(data => {
					this.handleLoginSuccess(data);
				}).catch(err => {
					this.handleLoginError(err);
				}).finally(() => {
					this.isLoading = false;
				});
			},

			// 处理登录成功
			handleLoginSuccess(data) {
				console.log('登录成功', data);

				// 存储token和用户信息
				uni.setStorageSync('token', data.token);

				uni.showToast({
					title: '登录成功',
					icon: 'success'
				});

				this.closeModal();

				setTimeout(() => {
					const targetUrl = consumePostLoginRedirect() || "/pages/index/index"
					uni.reLaunch({ url: targetUrl })
				}, 1000);
			},

			// 处理登录失败
			handleLoginError(err) {
				console.error('登录失败', err);
				uni.showToast({
					title: '登录失败，请重试',
					icon: 'none'
				});
			},

			// 切换协议勾选
			toggleAgreement() {
				this.agreed = !this.agreed;
			},

			// 关闭弹窗
			closeModal() {
				this.$emit('close');
			},

			// 打开协议
			openAgreement(type) {
				let title = '';
				switch (type) {
					case 'auth':
						title = '联通统一认证服务条款';
						break;
				}

				uni.showToast({
					title: `查看${title}`,
					icon: 'none'
				});
			}
		}
	}
</script>

<style lang="scss" scoped>
	.modal-mask {
		position: fixed;
		top: 0;
		left: 0;
		right: 0;
		bottom: 0;
		background-color: rgba(0, 0, 0, 0.5);
		display: flex;
		justify-content: center;
		align-items: center;
		z-index: 999;
	}

	.modal-content {
		width: 560rpx;
		background-color: #fff;
		border-radius: 24rpx;
		padding: 40rpx;
		box-sizing: border-box;
		display: flex;
		flex-direction: column;
		align-items: center;
	}

	.modal-title {
		font-size: 36rpx;
		font-weight: bold;
		color: #333;
		margin-bottom: 30rpx;
		text-align: center;
	}

	.modal-phone {
		font-size: 40rpx;
		font-weight: bold;
		color: #333;
		margin-bottom: 50rpx;
		text-align: center;
	}

	.modal-login-btn {
		width: 100%;
		height: 80rpx;
		line-height: 80rpx;
		background-color: #45c160;
		color: #fff;
		font-size: 32rpx;
		border-radius: 40rpx;
		margin-bottom: 30rpx;
	}

	.modal-agreement {
		display: flex;
		align-items: center;
		justify-content: center;
		width: 100%;
	}

	.custom-checkbox {
		width: 36rpx;
		height: 36rpx;
		display: flex;
		align-items: center;
		justify-content: center;
		margin-right: 10rpx;
		flex-shrink: 0;
	}

	.checkbox-inner {
		width: 30rpx;
		height: 30rpx;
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
		color: #666;
		line-height: 1.4;
	}

	.link {
		color: #45c160;
		display: inline;
	}
</style>
