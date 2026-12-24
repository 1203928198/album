<template>
	<view v-if="show" class="payment-loading-overlay" :class="{'fade-in': fadeIn}" @touchmove.stop.prevent>
		<view class="loading-container">
			<!-- 加载动画 -->
			<view class="loading-spinner">
				<view class="spinner-ring"></view>
				<view class="spinner-ring"></view>
				<view class="spinner-ring"></view>
			</view>

			<!-- 加载文本 -->
			<text class="loading-text">{{ loadingText }}</text>

			<!-- 提示信息 -->
			<text v-if="tips" class="loading-tips">{{ tips }}</text>

			<!-- 进度条（可选） -->
			<view v-if="showProgress" class="progress-bar">
				<view class="progress-fill" :style="{width: progress + '%'}"></view>
			</view>
		</view>
	</view>
</template>

<script>
	/**
	 * 支付加载组件
	 *
	 * 功能特性：
	 * 1. 全屏遮罩，防止用户操作
	 * 2. 优雅的加载动画
	 * 3. 自定义加载文本和提示
	 * 4. 可选的进度条显示
	 * 5. 淡入淡出动画效果
	 *
	 * 使用示例：
	 * <payment-loading
	 *   :show="isLoading"
	 *   :loading-text="'正在处理支付...'"
	 *   :tips="'请勿关闭页面'"
	 *   :show-progress="true"
	 *   :progress="50">
	 * </payment-loading>
	 *
	 * @author Claude - 资深架构师
	 * @since 2025-11-26
	 */
	export default {
		name: 'PaymentLoading',

		props: {
			/**
			 * 是否显示加载框
			 */
			show: {
				type: Boolean,
				default: false
			},

			/**
			 * 加载文本
			 */
			loadingText: {
				type: String,
				default: '处理中...'
			},

			/**
			 * 提示信息
			 */
			tips: {
				type: String,
				default: ''
			},

			/**
			 * 是否显示进度条
			 */
			showProgress: {
				type: Boolean,
				default: false
			},

			/**
			 * 进度值（0-100）
			 */
			progress: {
				type: Number,
				default: 0,
				validator: (value) => {
					return value >= 0 && value <= 100;
				}
			},

			/**
			 * 是否启用淡入效果
			 */
			fadeIn: {
				type: Boolean,
				default: true
			}
		},

		watch: {
			show(newVal) {
				if (newVal) {
					// 显示时禁止页面滚动
					this.disableScroll();
				} else {
					// 隐藏时恢复页面滚动
					this.enableScroll();
				}
			}
		},

		beforeDestroy() {
			// 组件销毁时恢复页面滚动
			this.enableScroll();
		},

		methods: {
			/**
			 * 禁止页面滚动
			 */
			disableScroll() {
				// #ifdef H5
				document.body.style.overflow = 'hidden';
				// #endif
			},

			/**
			 * 恢复页面滚动
			 */
			enableScroll() {
				// #ifdef H5
				document.body.style.overflow = '';
				// #endif
			}
		}
	};
</script>

<style lang="scss" scoped>
	.payment-loading-overlay {
		position: fixed;
		top: 0;
		left: 0;
		right: 0;
		bottom: 0;
		z-index: 9999;
		background-color: rgba(0, 0, 0, 0.7);
		display: flex;
		align-items: center;
		justify-content: center;
		transition: opacity 0.3s ease;
	}

	.payment-loading-overlay.fade-in {
		animation: fadeIn 0.3s ease;
	}

	@keyframes fadeIn {
		from {
			opacity: 0;
		}

		to {
			opacity: 1;
		}
	}

	.loading-container {
		background-color: rgba(255, 255, 255, 0.95);
		border-radius: 24rpx;
		padding: 60rpx 80rpx;
		display: flex;
		flex-direction: column;
		align-items: center;
		box-shadow: 0 8rpx 32rpx rgba(0, 0, 0, 0.15);
		animation: scaleIn 0.3s cubic-bezier(0.175, 0.885, 0.32, 1.275);
	}

	@keyframes scaleIn {
		from {
			transform: scale(0.8);
			opacity: 0;
		}

		to {
			transform: scale(1);
			opacity: 1;
		}
	}

	/* 加载动画 */
	.loading-spinner {
		position: relative;
		width: 120rpx;
		height: 120rpx;
		margin-bottom: 40rpx;
	}

	.spinner-ring {
		position: absolute;
		width: 100%;
		height: 100%;
		border: 6rpx solid transparent;
		border-top-color: #ff6700;
		border-radius: 50%;
		animation: spin 1.2s cubic-bezier(0.5, 0, 0.5, 1) infinite;
	}

	.spinner-ring:nth-child(1) {
		animation-delay: -0.45s;
		border-top-color: #ff6700;
	}

	.spinner-ring:nth-child(2) {
		animation-delay: -0.3s;
		border-top-color: #ff8533;
		width: 80%;
		height: 80%;
		top: 10%;
		left: 10%;
	}

	.spinner-ring:nth-child(3) {
		animation-delay: -0.15s;
		border-top-color: #ffaa66;
		width: 60%;
		height: 60%;
		top: 20%;
		left: 20%;
	}

	@keyframes spin {
		0% {
			transform: rotate(0deg);
		}

		100% {
			transform: rotate(360deg);
		}
	}

	/* 加载文本 */
	.loading-text {
		font-size: 32rpx;
		font-weight: 600;
		color: #333;
		margin-bottom: 16rpx;
		text-align: center;
	}

	/* 提示信息 */
	.loading-tips {
		font-size: 26rpx;
		color: #999;
		text-align: center;
		line-height: 1.5;
		max-width: 400rpx;
	}

	/* 进度条 */
	.progress-bar {
		width: 400rpx;
		height: 8rpx;
		background-color: #f0f0f0;
		border-radius: 4rpx;
		margin-top: 30rpx;
		overflow: hidden;
	}

	.progress-fill {
		height: 100%;
		background: linear-gradient(90deg, #ff6700 0%, #ff8533 100%);
		border-radius: 4rpx;
		transition: width 0.3s ease;
	}
</style>
