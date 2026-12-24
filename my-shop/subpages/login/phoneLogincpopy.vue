<template>
	<view class="viewport" :style="{'paddingTop':statusBarHeight+10+'px'}">
		<view class="header">
			<u-icon name="arrow-left" color='#333' size="40" @click="back"></u-icon>
			<text class="help-text" @click="showHelp">登录遇到问题?</text>
		</view>
		
		<!-- 头部Logo -->
		<view class="logo">
			<image src="/static/phoneLogin.png" mode="aspectFit"></image>
		</view>
		
		<!-- 登录标题 -->
		<view class="title">手机号登录</view>
		
		<!-- 手机号显示 -->
		<view class="phone-container">
			<text class="phone-text">{{phoneDisplay}}</text>
		</view>
		
		<!-- 登录按钮 -->
		<view class="button-container">
			<button class="login-btn" :loading="isLoading" @click="oneClickLogin">本机号码一键登录</button>
		</view>
		
		<!-- 换手机号 -->
		<view class="switch-container">
			<text class="switch-text" @click="switchPhone">换个手机号登录</text>
		</view>
		
		<!-- 页面底部区域 -->
		<view class="bottom-area">
			<!-- 其他登录方式 - 移到底部 -->
			<view class="other-login">
				<view class="login-option" @click="toPasswordLogin">
					<view class="login-icon">
						<u-icon name="lock" size="50" color="#333"></u-icon>
					</view>
					<text class="login-label">密码登录</text>
				</view>
				<view class="login-option" @click="toSmsLogin">
					<view class="login-icon">
						<u-icon name="chat" size="50" color="#333"></u-icon>
					</view>
					<text class="login-label">验证码登录</text>
				</view>
			</view>
			
			<!-- 协议区域 -->
			<view class="agreement">
				<view class="custom-checkbox" @tap="toggleAgreement">
					<view class="checkbox-inner" :class="{'checked': agreed}">
						<u-icon v-if="agreed" name="checkmark" color="#ffffff" size="16"></u-icon>
					</view>
				</view>
				<view class="agreement-text">
					同意 <text class="link" @tap="openAgreement('service')">《微网科技服务协议》</text> <text class="link" @tap="openAgreement('privacy')">《隐私协议》</text> <text class="link" @tap="openAgreement('auth')">《联通统一认证服务条款》</text>
				</view>
			</view>
		</view>
	</view>
</template>

<script>
	import baseURL from '../../utils/BaseUrl.js'
	import { consumePostLoginRedirect } from '../../utils/login-redirect.js'
	
	export default {
		data() {
			return {
				statusBarHeight: 0, // 状态栏高度
				userPhone: '13188888973', // 模拟获取的手机号
				phoneDisplay: '', // 显示的手机号格式
				isLoading: false, // 登录按钮加载状态
				// #ifdef MP-WEIXIN
				agreed: false, // 小程序默认不勾选，需用户手动确认
				// #endif
				// #ifndef MP-WEIXIN
				agreed: true, // 是否同意协议
				// #endif
				baseImgUrl: baseURL, // 图片基础路径
				// 用于测试的登录参数
				loginParams: {
					"uuid": "captcha_code:cd5f68f8e5194a00af77b575466e87c6",
					"code": "81",
					"password": "uK7YViHy6a15JfA5/eDBry389rMGmuQV2eCgFajYKvoFBy0RbtlTw0DKz7UxewWe0cpjaJyZJCyUGdCzWbYPwA==",
					"username": "12312345@qq.com"
				}
			}
		},
		mounted() {
			this.calculateNavBarHeight();
			this.formatPhoneNumber();
		},
		methods: {
			// 获取状态栏高度
			calculateNavBarHeight() {
				const systemInfo = uni.getSystemInfoSync();
				this.statusBarHeight = systemInfo.statusBarHeight;
			},
			
			// 格式化手机号显示
			formatPhoneNumber() {
				if (this.userPhone && this.userPhone.length === 11) {
					this.phoneDisplay = this.userPhone.substring(0, 3) + '****' + this.userPhone.substring(7);
				} else {
					this.phoneDisplay = this.userPhone;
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
			
			// 切换到其他手机号
			switchPhone() {
				uni.navigateTo({
					url: '/subpages/login/quickLogin'
				});
			},
			
			// 密码登录
			toPasswordLogin() {
				uni.navigateTo({
					url: '/subpages/login/quickLogin?type=account'
				});
			},
			
			// 验证码登录
			toSmsLogin() {
				uni.navigateTo({
					url: '/subpages/login/quickLogin'
				});
			},
			
			// 返回
			back() {
				uni.navigateBack();
			},
			
			// 显示帮助
			showHelp() {
				uni.showToast({
					title: '正在开发中',
					icon: 'none'
				});
			},
			
			// 打开协议
			openAgreement(type) {
				let title = '';
				switch(type) {
					case 'service':
						title = '微网科技服务协议';
						break;
					case 'privacy':
						title = '隐私协议';
						break;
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
	.viewport {
		display: flex;
		flex-direction: column;
		min-height: 100vh;
		padding: 0 40rpx;
		box-sizing: border-box;
		background-color: #fff;
		position: relative;
	}
	
	.header {
		display: flex;
		justify-content: space-between;
		align-items: center;
		padding: 20rpx 0;
	}
	
	.help-text {
		font-size: 28rpx;
		color: #666;
	}
	
	.logo {
		display: flex;
		justify-content: center;
		margin: 40rpx 0;
		
		image {
			width: 160rpx;
			height: 160rpx;
			box-shadow: 0 10rpx 20rpx rgba(0, 0, 0, 0.1);
			border-radius: 20rpx;
		}
	}
	
	.title {
		font-size: 44rpx;
		font-weight: bold;
		text-align: center;
		margin-bottom: 60rpx;
	}
	
	.phone-container {
		display: flex;
		justify-content: center;
		margin-bottom: 60rpx;
	}
	
	.phone-text {
		font-size: 48rpx;
		font-weight: bold;
		color: #333;
	}
	
	.button-container {
		margin-bottom: 30rpx;
	}
	
	.login-btn {
		height: 88rpx;
		line-height: 88rpx;
		background-color: #45c160;
		color: #fff;
		font-size: 32rpx;
		border-radius: 44rpx;
	}
	
	.switch-container {
		text-align: center;
		margin-bottom: 80rpx;
	}
	
	.switch-text {
		color: #1989fa;
		font-size: 28rpx;
	}
	
	.bottom-area {
		margin-top: auto; /* 将底部区域推到最底部 */
		width: 100%;
		padding-bottom: 30rpx;
	}
	
	.other-login {
		display: flex;
		justify-content: center;
		margin-bottom: 40rpx;
		width: 100%;
	}
	
	.login-option {
		display: flex;
		flex-direction: column;
		align-items: center;
		margin: 0 60rpx;
	}
	
	.login-icon {
		width: 110rpx;
		height: 110rpx;
		background-color: #f5f5f5;
		border-radius: 55rpx;
		display: flex;
		justify-content: center;
		align-items: center;
		margin-bottom: 16rpx;
		box-shadow: 0 4rpx 8rpx rgba(0,0,0,0.05);
	}
	
	.login-label {
		font-size: 26rpx;
		color: #666;
		margin-top: 4rpx;
	}
	
	.agreement {
		display: flex;
		align-items: flex-start;
		justify-content: center;
		padding: 10rpx 20rpx;
		width: 100%;
		box-sizing: border-box;
	}
	
	.custom-checkbox {
		width: 40rpx;
		height: 40rpx;
		display: flex;
		align-items: center;
		justify-content: center;
		margin-right: 10rpx;
		margin-top: 2rpx;
		flex-shrink: 0;
	}
	
	.checkbox-inner {
		width: 32rpx;
		height: 32rpx;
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
		line-height: 1.6;
		text-align: left;
		padding-top: 2rpx;
	}
	
	.link {
		color: #45c160;
		display: inline;
	}
</style> 
