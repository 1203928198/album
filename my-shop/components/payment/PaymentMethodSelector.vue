<template>
	<view class="payment-method-selector">
		<!-- 标题 -->
		<view v-if="showTitle" class="selector-header">
			<text class="header-title">{{ title }}</text>
			<text v-if="required" class="required-mark">*</text>
		</view>

		<!-- 支付方式列表 -->
		<view class="method-list">
			<view v-for="(method, index) in methods" :key="index" class="method-item"
				:class="{'selected': selectedMethod === method.value, 'disabled': method.disabled}"
				@click="handleSelect(method)">
				<!-- 左侧图标和信息 -->
				<view class="method-left">
					<!-- 支付方式图标 -->
					<image v-if="method.icon" class="method-icon" :src="method.icon" mode="aspectFit"></image>
					<u-icon v-else :name="method.iconName || 'rmb-circle'" size="60" :color="method.iconColor || '#ff6700'">
					</u-icon>

					<!-- 支付方式信息 -->
					<view class="method-info">
						<text class="method-name">{{ method.name }}</text>
						<text v-if="method.description" class="method-desc">{{ method.description }}</text>

						<!-- 优惠标签 -->
						<view v-if="method.promotion" class="promotion-tag">
							<text class="promotion-text">{{ method.promotion }}</text>
						</view>
					</view>
				</view>

				<!-- 右侧选择图标 -->
				<view class="method-right">
					<u-icon v-if="selectedMethod === method.value" name="checkmark-circle-fill"
						size="44" color="#ff6700"></u-icon>
					<view v-else class="method-radio-off"></view>
				</view>

				<!-- 禁用遮罩 -->
				<view v-if="method.disabled" class="disabled-mask">
					<text class="disabled-text">{{ method.disabledReason || '暂不可用' }}</text>
				</view>
			</view>
		</view>

		<!-- 温馨提示 -->
		<view v-if="tips" class="tips-box">
			<u-icon name="info-circle" size="28" color="#ff9800"></u-icon>
			<text class="tips-text">{{ tips }}</text>
		</view>
	</view>
</template>

<script>
	/**
	 * 支付方式选择器
	 *
	 * 功能特性：
	 * 1. 支持多种支付方式展示
	 * 2. 支持自定义图标和描述
	 * 3. 支持优惠标签展示
	 * 4. 支持禁用状态
	 * 5. 支持必选标记
	 *
	 * 使用示例：
	 * <payment-method-selector
	 *   :methods="paymentMethods"
	 *   :value="selectedPayment"
	 *   :required="true"
	 *   @change="handlePaymentChange">
	 * </payment-method-selector>
	 *
	 * 支付方式数据格式：
	 * [{
	 *   name: '斗洪支付',
	 *   value: 'douhong',
	 *   description: '安全快捷',
	 *   icon: '/static/payment/douhong.png',
	 *   promotion: '首单立减5元',
	 *   disabled: false,
	 *   disabledReason: '维护中'
	 * }]
	 *
	 * @author Claude - 资深架构师
	 * @since 2025-11-26
	 */
	export default {
		name: 'PaymentMethodSelector',

		props: {
			/**
			 * 支付方式列表
			 */
			methods: {
				type: Array,
				default: () => [{
						name: '斗洪支付',
						value: 'douhong',
						description: '安全快捷，支持多种渠道',
						iconName: 'rmb-circle',
						iconColor: '#ff6700',
						promotion: '',
						disabled: false
					},
					{
						name: '微信支付',
						value: 'wechat',
						description: '微信安全支付',
						iconName: 'weixin-fill',
						iconColor: '#07c160',
						promotion: '',
						disabled: false
					},
					{
						name: '支付宝',
						value: 'alipay',
						description: '支付宝快捷支付',
						iconName: 'zhifubao',
						iconColor: '#1677ff',
						promotion: '',
						disabled: false
					}
				]
			},

			/**
			 * 当前选中的支付方式
			 */
			value: {
				type: String,
				default: ''
			},

			/**
			 * 是否显示标题
			 */
			showTitle: {
				type: Boolean,
				default: true
			},

			/**
			 * 标题文本
			 */
			title: {
				type: String,
				default: '支付方式'
			},

			/**
			 * 是否必选
			 */
			required: {
				type: Boolean,
				default: false
			},

			/**
			 * 温馨提示
			 */
			tips: {
				type: String,
				default: ''
			}
		},

		data() {
			return {
				selectedMethod: this.value
			};
		},

		watch: {
			value(newVal) {
				this.selectedMethod = newVal;
			}
		},

		methods: {
			/**
			 * 处理选择
			 */
			handleSelect(method) {
				// 如果已禁用，不允许选择
				if (method.disabled) {
					uni.showToast({
						title: method.disabledReason || '该支付方式暂不可用',
						icon: 'none'
					});
					return;
				}

				// 如果已选中，不重复触发
				if (this.selectedMethod === method.value) {
					return;
				}

				this.selectedMethod = method.value;

				// 触发change事件
				this.$emit('input', method.value);
				this.$emit('change', method);

				console.log('[支付方式] 已选择:', method.name, method.value);
			}
		}
	};
</script>

<style lang="scss" scoped>
	.payment-method-selector {
		background-color: #fff;
		border-radius: 24rpx;
		overflow: hidden;
	}

	/* 标题 */
	.selector-header {
		display: flex;
		align-items: center;
		padding: 30rpx;
		border-bottom: 1rpx solid #f0f0f0;
	}

	.header-title {
		font-size: 32rpx;
		font-weight: 600;
		color: #333;
	}

	.required-mark {
		font-size: 32rpx;
		color: #ff4d4f;
		margin-left: 8rpx;
	}

	/* 支付方式列表 */
	.method-list {
		padding: 10rpx 0;
	}

	.method-item {
		position: relative;
		display: flex;
		align-items: center;
		justify-content: space-between;
		padding: 30rpx;
		border-bottom: 1rpx solid #f5f5f5;
		transition: background-color 0.3s ease;
	}

	.method-item:last-child {
		border-bottom: none;
	}

	.method-item:active:not(.disabled) {
		background-color: #f7f8fa;
	}

	.method-item.selected {
		background-color: #fff8f0;
	}

	.method-item.disabled {
		opacity: 0.5;
	}

	.method-left {
		display: flex;
		align-items: center;
		flex: 1;
	}

	.method-icon {
		width: 60rpx;
		height: 60rpx;
		margin-right: 20rpx;
		flex-shrink: 0;
	}

	.method-info {
		flex: 1;
		display: flex;
		flex-direction: column;
		gap: 8rpx;
	}

	.method-name {
		font-size: 30rpx;
		font-weight: 500;
		color: #333;
	}

	.method-desc {
		font-size: 24rpx;
		color: #999;
	}

	.promotion-tag {
		align-self: flex-start;
		background: linear-gradient(135deg, #ff6700 0%, #ff8533 100%);
		padding: 4rpx 12rpx;
		border-radius: 6rpx;
	}

	.promotion-text {
		font-size: 22rpx;
		color: #fff;
	}

	.method-right {
		flex-shrink: 0;
		margin-left: 20rpx;
	}

	.method-radio-off {
		width: 44rpx;
		height: 44rpx;
		border: 3rpx solid #d9d9d9;
		border-radius: 50%;
		box-sizing: border-box;
	}

	/* 禁用遮罩 */
	.disabled-mask {
		position: absolute;
		top: 0;
		right: 0;
		bottom: 0;
		left: 0;
		background-color: rgba(255, 255, 255, 0.7);
		display: flex;
		align-items: center;
		justify-content: center;
	}

	.disabled-text {
		font-size: 26rpx;
		color: #999;
		background-color: #fff;
		padding: 8rpx 20rpx;
		border-radius: 8rpx;
		box-shadow: 0 2rpx 8rpx rgba(0, 0, 0, 0.1);
	}

	/* 温馨提示 */
	.tips-box {
		display: flex;
		align-items: flex-start;
		gap: 12rpx;
		padding: 20rpx 30rpx;
		background-color: #fff8f0;
		border-top: 1rpx solid #ffe7d0;
	}

	.tips-text {
		flex: 1;
		font-size: 24rpx;
		color: #ff9800;
		line-height: 1.5;
	}
</style>
