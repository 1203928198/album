<template>
	<view class="viewport">
		<!-- 主登录页面 -->
		<template v-if="!showQuickLoginForm">
			<view class="logo">
				<text class="app-slogan">让你的私域生意快人一步</text>
			</view>
			<view class="login">
				<button class="button wechat" @tap="onWechatLogin" style="margin-bottom: 20rpx;">
					<u-icon name="weixin-fill" color="#fff" size="35" style="margin-right: 10rpx;"></u-icon>
					微信登录
				</button>
			</view>
		</template>
	</view>
</template>

<script>
	import baseURL from '../../utils/BaseUrl.js'
	import JiguangConfig from '../../utils/JiguangConfig.js'
	import { resetLoginRedirectFlag } from '../../utils/http.js'
	export default {
		data() {
			return {
				
			}
		},
		created() {
			
		},
		
		methods: {}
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
		background-color: #222;
		border: none;
		border-radius: 6rpx;
		text-align: center;
		padding: 0;

		&[disabled] {
			background-color: #999;
		}
	}

	.login-btn {
		width: 100%;
		height: 90rpx;
		line-height: 90rpx;
		font-size: 32rpx;
		color: #fff;
		background-color: #06c05f;
		border-radius: 8rpx;
		margin: 60rpx 0 10rpx;
		text-align: center;
	}

	.switch-login {
		display: flex;
		justify-content: center;
		margin: 20rpx 0;
	}

	.switch-text {
		font-size: 28rpx;
		color: #06c05f;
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
		color: #45c160;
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
		padding: 40rpx 20rpx 20rpx;

		.button {
			display: flex;
			align-items: center;
			justify-content: center;
			width: 100%;
			height: 80rpx;
			font-size: 28rpx;
			border-radius: 72rpx;
			color: #fff;

			.icon {
				font-size: 40rpx;
				margin-right: 6rpx;
			}
		}

		.phone {
			background-color: #fff;
			border: 1px solid #ddd;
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
</style>
