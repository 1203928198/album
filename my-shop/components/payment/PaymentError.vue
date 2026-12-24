<template>
	<view v-if="show" class="payment-error-overlay" @click="handleOverlayClick">
		<view class="error-container" @click.stop>
			<!-- 错误图标 -->
			<view class="error-icon-wrapper">
				<u-icon :name="iconName" :size="iconSize" :color="iconColor"></u-icon>
			</view>

			<!-- 错误标题 -->
			<text class="error-title">{{ title }}</text>

			<!-- 错误描述 -->
			<text class="error-message">{{ message }}</text>

			<!-- 错误详情（可折叠） -->
			<view v-if="detail && showDetail" class="error-detail">
				<text class="detail-text">{{ detail }}</text>
			</view>

			<!-- 操作按钮 -->
			<view class="action-buttons">
				<!-- 重试按钮 -->
				<view v-if="showRetry" class="btn btn-primary" @click="handleRetry">
					<u-icon name="reload" size="32" color="#fff"></u-icon>
					<text>{{ retryText }}</text>
				</view>

				<!-- 取消按钮 -->
				<view v-if="showCancel" class="btn btn-secondary" @click="handleCancel">
					<text>{{ cancelText }}</text>
				</view>

				<!-- 查看详情按钮 -->
				<view v-if="detail && !showDetail" class="btn-text" @click="toggleDetail">
					<text>查看详情</text>
					<u-icon name="arrow-down" size="24" color="#999"></u-icon>
				</view>
			</view>
		</view>
	</view>
</template>

<script>
	/**
	 * 支付错误组件
	 *
	 * 功能特性：
	 * 1. 标准化的错误展示界面
	 * 2. 可自定义图标、标题、消息
	 * 3. 支持重试和取消操作
	 * 4. 可选的错误详情展示
	 * 5. 优雅的动画效果
	 *
	 * 使用示例：
	 * <payment-error
	 *   :show="showError"
	 *   :title="'支付失败'"
	 *   :message="'网络连接失败，请检查网络后重试'"
	 *   :detail="errorDetail"
	 *   :show-retry="true"
	 *   :show-cancel="true"
	 *   @retry="handleRetry"
	 *   @cancel="handleCancel">
	 * </payment-error>
	 *
	 * @author Claude - 资深架构师
	 * @since 2025-11-26
	 */
	export default {
		name: 'PaymentError',

		props: {
			/**
			 * 是否显示错误提示
			 */
			show: {
				type: Boolean,
				default: false
			},

			/**
			 * 错误标题
			 */
			title: {
				type: String,
				default: '操作失败'
			},

			/**
			 * 错误消息
			 */
			message: {
				type: String,
				default: '请稍后重试'
			},

			/**
			 * 错误详情
			 */
			detail: {
				type: String,
				default: ''
			},

			/**
			 * 图标名称
			 */
			iconName: {
				type: String,
				default: 'close-circle-fill'
			},

			/**
			 * 图标大小
			 */
			iconSize: {
				type: [String, Number],
				default: '160'
			},

			/**
			 * 图标颜色
			 */
			iconColor: {
				type: String,
				default: '#ff4d4f'
			},

			/**
			 * 是否显示重试按钮
			 */
			showRetry: {
				type: Boolean,
				default: true
			},

			/**
			 * 重试按钮文本
			 */
			retryText: {
				type: String,
				default: '重试'
			},

			/**
			 * 是否显示取消按钮
			 */
			showCancel: {
				type: Boolean,
				default: true
			},

			/**
			 * 取消按钮文本
			 */
			cancelText: {
				type: String,
				default: '取消'
			},

			/**
			 * 点击遮罩是否关闭
			 */
			closeOnClickOverlay: {
				type: Boolean,
				default: false
			}
		},

		data() {
			return {
				showDetail: false
			};
		},

		methods: {
			/**
			 * 处理重试
			 */
			handleRetry() {
				this.$emit('retry');
			},

			/**
			 * 处理取消
			 */
			handleCancel() {
				this.$emit('cancel');
				this.$emit('update:show', false);
			},

			/**
			 * 切换详情显示
			 */
			toggleDetail() {
				this.showDetail = !this.showDetail;
			},

			/**
			 * 处理遮罩点击
			 */
			handleOverlayClick() {
				if (this.closeOnClickOverlay) {
					this.$emit('update:show', false);
					this.$emit('close');
				}
			}
		}
	};
</script>

<style lang="scss" scoped>
	.payment-error-overlay {
		position: fixed;
		top: 0;
		left: 0;
		right: 0;
		bottom: 0;
		z-index: 9999;
		background-color: rgba(0, 0, 0, 0.6);
		display: flex;
		align-items: center;
		justify-content: center;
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

	.error-container {
		background-color: #fff;
		border-radius: 24rpx;
		padding: 60rpx 50rpx;
		margin: 0 40rpx;
		max-width: 600rpx;
		display: flex;
		flex-direction: column;
		align-items: center;
		box-shadow: 0 8rpx 32rpx rgba(0, 0, 0, 0.15);
		animation: slideUp 0.3s cubic-bezier(0.175, 0.885, 0.32, 1.275);
	}

	@keyframes slideUp {
		from {
			transform: translateY(100rpx);
			opacity: 0;
		}

		to {
			transform: translateY(0);
			opacity: 1;
		}
	}

	/* 错误图标 */
	.error-icon-wrapper {
		margin-bottom: 30rpx;
		animation: shake 0.5s ease;
	}

	@keyframes shake {
		0%,
		100% {
			transform: translateX(0);
		}

		10%,
		30%,
		50%,
		70%,
		90% {
			transform: translateX(-10rpx);
		}

		20%,
		40%,
		60%,
		80% {
			transform: translateX(10rpx);
		}
	}

	/* 错误标题 */
	.error-title {
		font-size: 36rpx;
		font-weight: bold;
		color: #333;
		margin-bottom: 20rpx;
		text-align: center;
	}

	/* 错误消息 */
	.error-message {
		font-size: 28rpx;
		color: #666;
		line-height: 1.6;
		text-align: center;
		margin-bottom: 30rpx;
	}

	/* 错误详情 */
	.error-detail {
		width: 100%;
		padding: 20rpx;
		background-color: #f7f8fa;
		border-radius: 12rpx;
		margin-bottom: 30rpx;
		max-height: 300rpx;
		overflow-y: auto;
	}

	.detail-text {
		font-size: 24rpx;
		color: #999;
		line-height: 1.5;
		word-break: break-all;
	}

	/* 操作按钮 */
	.action-buttons {
		width: 100%;
		display: flex;
		flex-direction: column;
		gap: 20rpx;
	}

	.btn {
		width: 100%;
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

	.btn-primary {
		background: linear-gradient(135deg, #ff6700 0%, #ff8533 100%);
		color: #fff;
		box-shadow: 0 8rpx 20rpx rgba(255, 103, 0, 0.3);
	}

	.btn-primary:active {
		opacity: 0.8;
		transform: scale(0.98);
	}

	.btn-secondary {
		background-color: #f5f5f5;
		color: #666;
		border: 2rpx solid #e5e5e5;
	}

	.btn-secondary:active {
		background-color: #e5e5e5;
	}

	.btn-text {
		display: flex;
		align-items: center;
		justify-content: center;
		gap: 8rpx;
		padding: 20rpx 0;
		font-size: 26rpx;
		color: #999;
	}

	.btn-text:active {
		opacity: 0.6;
	}
</style>
