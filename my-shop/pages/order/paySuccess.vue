<template>
	<view class="pay-success-container">
		<!-- 状态栏占位 -->
		<view :style="{paddingTop: statusBarHeight + 'px'}"></view>

		<!-- 自定义导航栏 -->
		<view class="custom-navbar" :style="{height: navBarHeight + 'px'}">
			<view class="navbar-content">
				<u-icon name="arrow-left" size="40" color="#333" @click="goBack"></u-icon>
				<text class="navbar-title">支付结果</text>
				<view style="width: 40px;"></view>
			</view>
		</view>

		<!-- 成功图标和提示 -->
		<view class="success-section">
			<view class="success-icon-wrapper">
				<u-icon name="checkmark-circle-fill" size="200" color="#07c160"></u-icon>
			</view>
			<text class="success-title">支付成功</text>
			<text class="success-subtitle">{{ paymentTime }}</text>
		</view>

		<!-- 订单信息卡片 -->
		<view class="order-info-card">
			<view class="card-title">订单信息</view>

			<view class="info-row">
				<text class="info-label">订单号</text>
				<view class="info-value-wrapper">
					<text class="info-value">{{ orderNo }}</text>
					<u-icon name="file-text" size="32" color="#999" @click="copyOrderNo"></u-icon>
				</view>
			</view>

			<view class="info-row">
				<text class="info-label">支付金额</text>
				<text class="info-value amount">¥{{ totalAmount }}</text>
			</view>

			<view class="info-row">
				<text class="info-label">支付方式</text>
				<text class="info-value">斗洪支付</text>
			</view>

			<view class="info-row">
				<text class="info-label">支付时间</text>
				<text class="info-value">{{ paymentTime }}</text>
			</view>
		</view>

		<!-- 温馨提示 -->
		<view class="tips-card">
			<view class="tips-title">
				<u-icon name="info-circle" size="32" color="#ff9800"></u-icon>
				<text class="tips-title-text">温馨提示</text>
			</view>
			<text class="tips-content">订单正在处理中，请耐心等待商家发货。您可以在"订单管理"中查看订单详情。</text>
		</view>

		<!-- 操作按钮 -->
		<view class="action-buttons">
			<view class="btn-secondary" @click="goToOrderList">
				<u-icon name="list" size="36" color="#666"></u-icon>
				<text>查看订单</text>
			</view>
			<view class="btn-primary" @click="goToHome">
				<u-icon name="home" size="36" color="#fff"></u-icon>
				<text>返回首页</text>
			</view>
		</view>

		<!-- 底部安全区域 -->
		<view class="safe-area"></view>
	</view>
</template>

<script>
	/**
	 * 支付成功页面
	 *
	 * 功能特性：
	 * 1. 展示支付成功状态和订单信息
	 * 2. 支持一键复制订单号
	 * 3. 提供快捷导航（查看订单、返回首页）
	 * 4. 优雅的动画效果
	 * 5. 完整的边界处理
	 *
	 * @author Claude - 资深架构师
	 * @since 2025-11-26
	 */
	export default {
		data() {
			return {
				statusBarHeight: 0,
				navBarHeight: 44,

				// 订单信息
				orderNo: '',
				totalAmount: '0.00',
				paymentTime: '',

				// 动画控制
				showAnimation: false
			};
		},

		onLoad(options) {
			// 计算导航栏高度
			this.calculateNavBarHeight();

			// 获取订单信息
			this.orderNo = options.orderNo || '';
			this.totalAmount = options.totalAmount || '0.00';

			// 格式化支付时间
			this.paymentTime = this.formatDateTime(new Date());

			// 启动成功动画
			this.$nextTick(() => {
				this.showAnimation = true;
			});

			// 禁用返回按钮（防止用户返回到支付页面）
			// 注意：微信小程序中无法完全禁用返回，但可以通过监听返回事件处理

			console.log('[支付成功] 订单号:', this.orderNo, '金额:', this.totalAmount);
		},

		/**
		 * 页面返回拦截
		 *
		 * 注意：在微信小程序中，用户仍然可以通过手势返回
		 * 这里只是给出一个拦截示例，实际效果有限
		 */
		onBackPress() {
			// 返回到首页而不是上一页
			this.goToHome();
			return true; // 阻止默认返回行为
		},

		methods: {
			/**
			 * 计算导航栏高度
			 */
			calculateNavBarHeight() {
				const systemInfo = uni.getSystemInfoSync();
				this.statusBarHeight = systemInfo.statusBarHeight || 20;

				// #ifdef MP-WEIXIN
				if (uni.getMenuButtonBoundingClientRect) {
					const menuButtonInfo = uni.getMenuButtonBoundingClientRect();
					this.navBarHeight = menuButtonInfo.height + (menuButtonInfo.top - this.statusBarHeight) * 2;
				}
				// #endif

				// #ifdef H5
				this.navBarHeight = 44;
				// #endif
			},

			/**
			 * 格式化日期时间
			 *
			 * @param {Date} date - 日期对象
			 * @returns {String} 格式化后的日期时间字符串
			 */
			formatDateTime(date) {
				if (!date) return '';

				const year = date.getFullYear();
				const month = String(date.getMonth() + 1).padStart(2, '0');
				const day = String(date.getDate()).padStart(2, '0');
				const hour = String(date.getHours()).padStart(2, '0');
				const minute = String(date.getMinutes()).padStart(2, '0');
				const second = String(date.getSeconds()).padStart(2, '0');

				return `${year}-${month}-${day} ${hour}:${minute}:${second}`;
			},

			/**
			 * 复制订单号
			 */
			copyOrderNo() {
				if (!this.orderNo) {
					uni.showToast({
						title: '订单号不存在',
						icon: 'none'
					});
					return;
				}

				// #ifdef MP-WEIXIN || MP-ALIPAY || APP-PLUS
				uni.setClipboardData({
					data: this.orderNo,
					success: () => {
						uni.showToast({
							title: '订单号已复制',
							icon: 'success'
						});
					},
					fail: () => {
						uni.showToast({
							title: '复制失败',
							icon: 'none'
						});
					}
				});
				// #endif

				// #ifdef H5
				// H5环境使用Clipboard API
				if (navigator.clipboard) {
					navigator.clipboard.writeText(this.orderNo).then(() => {
						uni.showToast({
							title: '订单号已复制',
							icon: 'success'
						});
					}).catch(() => {
						uni.showToast({
							title: '复制失败',
							icon: 'none'
						});
					});
				} else {
					// 降级方案：使用传统方法
					const input = document.createElement('input');
					input.value = this.orderNo;
					document.body.appendChild(input);
					input.select();
					document.execCommand('copy');
					document.body.removeChild(input);

					uni.showToast({
						title: '订单号已复制',
						icon: 'success'
					});
				}
				// #endif

				console.log('[支付成功] 已复制订单号:', this.orderNo);
			},

			/**
			 * 返回上一页（实际导航到首页）
			 */
			goBack() {
				this.goToHome();
			},

			/**
			 * 查看订单列表
			 */
			goToOrderList() {
				uni.redirectTo({
					url: '/subpages/order/all',
					fail: () => {
						// 如果路径不存在，尝试其他可能的路径
						uni.redirectTo({
							url: '/subpages/order/orderList',
							fail: () => {
								uni.showToast({
									title: '订单页面暂未开放',
									icon: 'none'
								});
							}
						});
					}
				});
			},

			/**
			 * 返回首页
			 */
			goToHome() {
				uni.reLaunch({
					url: '/pages/index/index'
				});
			}
		}
	};
</script>

<style lang="scss" scoped>
	.pay-success-container {
		min-height: 100vh;
		background: linear-gradient(180deg, #f7f8fa 0%, #ffffff 50%);
		display: flex;
		flex-direction: column;
	}

	/* 自定义导航栏 */
	.custom-navbar {
		position: relative;
		background-color: #fff;
		border-bottom: 1rpx solid #e5e5e5;
	}

	.navbar-content {
		height: 100%;
		display: flex;
		align-items: center;
		justify-content: space-between;
		padding: 0 30rpx;
	}

	.navbar-title {
		font-size: 32rpx;
		font-weight: 600;
		color: #333;
	}

	/* 成功状态区域 */
	.success-section {
		display: flex;
		flex-direction: column;
		align-items: center;
		padding: 80rpx 40rpx 60rpx;
		animation: fadeInDown 0.6s ease-out;
	}

	@keyframes fadeInDown {
		from {
			opacity: 0;
			transform: translateY(-30px);
		}
		to {
			opacity: 1;
			transform: translateY(0);
		}
	}

	.success-icon-wrapper {
		margin-bottom: 30rpx;
		animation: scaleIn 0.5s cubic-bezier(0.175, 0.885, 0.32, 1.275);
	}

	@keyframes scaleIn {
		from {
			transform: scale(0);
		}
		to {
			transform: scale(1);
		}
	}

	.success-title {
		font-size: 48rpx;
		font-weight: bold;
		color: #07c160;
		margin-bottom: 16rpx;
	}

	.success-subtitle {
		font-size: 26rpx;
		color: #999;
	}

	/* 订单信息卡片 */
	.order-info-card {
		margin: 0 30rpx 30rpx;
		background-color: #fff;
		border-radius: 24rpx;
		padding: 40rpx 30rpx;
		box-shadow: 0 4rpx 20rpx rgba(0, 0, 0, 0.06);
		animation: fadeInUp 0.6s ease-out 0.2s both;
	}

	@keyframes fadeInUp {
		from {
			opacity: 0;
			transform: translateY(30px);
		}
		to {
			opacity: 1;
			transform: translateY(0);
		}
	}

	.card-title {
		font-size: 32rpx;
		font-weight: 600;
		color: #333;
		margin-bottom: 30rpx;
		padding-bottom: 20rpx;
		border-bottom: 1rpx solid #f0f0f0;
	}

	.info-row {
		display: flex;
		justify-content: space-between;
		align-items: center;
		margin-bottom: 30rpx;
	}

	.info-row:last-child {
		margin-bottom: 0;
	}

	.info-label {
		font-size: 28rpx;
		color: #666;
	}

	.info-value-wrapper {
		display: flex;
		align-items: center;
		gap: 16rpx;
	}

	.info-value {
		font-size: 28rpx;
		color: #333;
		max-width: 400rpx;
		word-break: break-all;
	}

	.info-value.amount {
		font-size: 36rpx;
		font-weight: bold;
		color: #ff6700;
	}

	/* 温馨提示 */
	.tips-card {
		margin: 0 30rpx 40rpx;
		background-color: #fff8f0;
		border-radius: 16rpx;
		padding: 24rpx 30rpx;
		border-left: 6rpx solid #ff9800;
		animation: fadeInUp 0.6s ease-out 0.3s both;
	}

	.tips-title {
		display: flex;
		align-items: center;
		gap: 12rpx;
		margin-bottom: 16rpx;
	}

	.tips-title-text {
		font-size: 28rpx;
		font-weight: 600;
		color: #ff9800;
	}

	.tips-content {
		font-size: 26rpx;
		color: #666;
		line-height: 1.6;
	}

	/* 操作按钮 */
	.action-buttons {
		display: flex;
		gap: 24rpx;
		padding: 0 30rpx;
		margin-top: auto;
		animation: fadeInUp 0.6s ease-out 0.4s both;
	}

	.btn-secondary,
	.btn-primary {
		flex: 1;
		height: 88rpx;
		border-radius: 44rpx;
		display: flex;
		align-items: center;
		justify-content: center;
		gap: 12rpx;
		font-size: 30rpx;
		font-weight: 500;
		transition: all 0.3s ease;
	}

	.btn-secondary {
		background-color: #fff;
		color: #666;
		border: 2rpx solid #e5e5e5;
	}

	.btn-secondary:active {
		background-color: #f5f5f5;
	}

	.btn-primary {
		background: linear-gradient(135deg, #ff6700 0%, #ff8533 100%);
		color: #fff;
		box-shadow: 0 8rpx 20rpx rgba(255, 103, 0, 0.3);
	}

	.btn-primary:active {
		opacity: 0.8;
		box-shadow: 0 4rpx 12rpx rgba(255, 103, 0, 0.3);
	}

	/* 底部安全区域 */
	.safe-area {
		height: calc(env(safe-area-inset-bottom) + 40rpx);
		height: calc(constant(safe-area-inset-bottom) + 40rpx);
	}
</style>
