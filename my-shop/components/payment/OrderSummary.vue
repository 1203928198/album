<template>
	<view class="order-summary-container" :class="containerClass">
		<!-- 标题栏 -->
		<view v-if="showTitle" class="summary-header">
			<text class="header-title">{{ title }}</text>
			<text v-if="itemCount > 0" class="item-count">共{{ itemCount }}件商品</text>
		</view>

		<!-- 商品列表 -->
		<view class="item-list">
			<view v-for="(item, index) in displayItems" :key="index" class="item-row">
				<!-- 商品图片 -->
				<image v-if="showImage" class="item-image" :src="item.image || defaultImage" mode="aspectFill"
					lazy-load></image>

				<!-- 商品信息 -->
				<view class="item-info">
					<text class="item-name" :class="{'line-clamp-1': !multiLine, 'line-clamp-2': multiLine}">
						{{ item.name }}
					</text>

					<view v-if="item.spec" class="item-spec">
						<text class="spec-text">{{ item.spec }}</text>
					</view>

					<view class="item-footer">
						<text class="item-price">¥{{ formatPrice(item.price) }}</text>
						<text class="item-quantity">×{{ item.quantity }}</text>
					</view>
				</view>

				<!-- 小计 -->
				<view class="item-subtotal">
					<text class="subtotal-text">¥{{ formatPrice(item.price * item.quantity) }}</text>
				</view>
			</view>

			<!-- 显示更多/收起 -->
			<view v-if="items.length > maxDisplay" class="toggle-more" @click="toggleExpand">
				<text class="toggle-text">{{ expanded ? '收起' : `查看全部${items.length}件商品` }}</text>
				<u-icon :name="expanded ? 'arrow-up' : 'arrow-down'" size="24" color="#999"></u-icon>
			</view>
		</view>

		<!-- 费用明细 -->
		<view class="cost-detail">
			<!-- 商品金额 -->
			<view class="cost-row">
				<text class="cost-label">商品金额</text>
				<text class="cost-value">¥{{ formatPrice(totalAmount) }}</text>
			</view>

			<!-- 运费 -->
			<view v-if="showShipping" class="cost-row">
				<text class="cost-label">运费</text>
				<text class="cost-value" :class="{'free-shipping': shippingFee === 0}">
					{{ shippingFee === 0 ? '免运费' : `¥${formatPrice(shippingFee)}` }}
				</text>
			</view>

			<!-- 优惠 -->
			<view v-if="discount > 0" class="cost-row">
				<text class="cost-label">优惠</text>
				<text class="cost-value discount">-¥{{ formatPrice(discount) }}</text>
			</view>

			<!-- 分割线 -->
			<view class="divider"></view>

			<!-- 实付金额 -->
			<view class="cost-row total-row">
				<text class="cost-label total-label">{{ totalLabel }}</text>
				<text class="cost-value total-value">¥{{ formatPrice(finalAmount) }}</text>
			</view>
		</view>
	</view>
</template>

<script>
	/**
	 * 订单汇总组件
	 *
	 * 功能特性：
	 * 1. 展示订单商品列表
	 * 2. 显示费用明细（商品金额、运费、优惠）
	 * 3. 支持展开/收起商品列表
	 * 4. 可自定义显示样式
	 * 5. 自动计算总金额
	 *
	 * 使用示例：
	 * <order-summary
	 *   :items="orderItems"
	 *   :shipping-fee="10"
	 *   :discount="5"
	 *   :show-image="true"
	 *   :max-display="3">
	 * </order-summary>
	 *
	 * @author Claude - 资深架构师
	 * @since 2025-11-26
	 */
	export default {
		name: 'OrderSummary',

		props: {
			/**
			 * 商品列表
			 * 格式: [{name, price, quantity, image, spec}]
			 */
			items: {
				type: Array,
				default: () => []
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
				default: '订单汇总'
			},

			/**
			 * 是否显示商品图片
			 */
			showImage: {
				type: Boolean,
				default: true
			},

			/**
			 * 默认图片
			 */
			defaultImage: {
				type: String,
				default: '/static/placeholder.png'
			},

			/**
			 * 商品名称是否多行显示
			 */
			multiLine: {
				type: Boolean,
				default: false
			},

			/**
			 * 最大显示商品数量
			 */
			maxDisplay: {
				type: Number,
				default: 3
			},

			/**
			 * 是否显示运费
			 */
			showShipping: {
				type: Boolean,
				default: true
			},

			/**
			 * 运费
			 */
			shippingFee: {
				type: Number,
				default: 0
			},

			/**
			 * 优惠金额
			 */
			discount: {
				type: Number,
				default: 0
			},

			/**
			 * 实付金额标签
			 */
			totalLabel: {
				type: String,
				default: '实付金额'
			},

			/**
			 * 容器样式类名
			 */
			containerClass: {
				type: String,
				default: ''
			}
		},

		data() {
			return {
				expanded: false
			};
		},

		computed: {
			/**
			 * 商品总数量
			 */
			itemCount() {
				return this.items.reduce((total, item) => total + (item.quantity || 0), 0);
			},

			/**
			 * 显示的商品列表
			 */
			displayItems() {
				if (this.expanded || this.items.length <= this.maxDisplay) {
					return this.items;
				}
				return this.items.slice(0, this.maxDisplay);
			},

			/**
			 * 商品总金额
			 */
			totalAmount() {
				return this.items.reduce((total, item) => {
					return total + (item.price || 0) * (item.quantity || 0);
				}, 0);
			},

			/**
			 * 最终金额
			 */
			finalAmount() {
				return Math.max(0, this.totalAmount + this.shippingFee - this.discount);
			}
		},

		methods: {
			/**
			 * 格式化价格
			 */
			formatPrice(price) {
				if (typeof price !== 'number') {
					price = parseFloat(price) || 0;
				}
				return price.toFixed(2);
			},

			/**
			 * 切换展开/收起
			 */
			toggleExpand() {
				this.expanded = !this.expanded;
				this.$emit('toggle', this.expanded);
			}
		}
	};
</script>

<style lang="scss" scoped>
	.order-summary-container {
		background-color: #fff;
		border-radius: 24rpx;
		overflow: hidden;
	}

	/* 标题栏 */
	.summary-header {
		display: flex;
		justify-content: space-between;
		align-items: center;
		padding: 30rpx;
		border-bottom: 1rpx solid #f0f0f0;
	}

	.header-title {
		font-size: 32rpx;
		font-weight: 600;
		color: #333;
	}

	.item-count {
		font-size: 26rpx;
		color: #999;
	}

	/* 商品列表 */
	.item-list {
		padding: 20rpx 30rpx;
	}

	.item-row {
		display: flex;
		align-items: flex-start;
		padding: 20rpx 0;
		border-bottom: 1rpx solid #f5f5f5;
	}

	.item-row:last-child {
		border-bottom: none;
	}

	.item-image {
		width: 120rpx;
		height: 120rpx;
		border-radius: 12rpx;
		margin-right: 20rpx;
		flex-shrink: 0;
	}

	.item-info {
		flex: 1;
		display: flex;
		flex-direction: column;
		justify-content: space-between;
		min-height: 120rpx;
	}

	.item-name {
		font-size: 28rpx;
		color: #333;
		line-height: 1.5;
		margin-bottom: 8rpx;
	}

	.line-clamp-1 {
		display: -webkit-box;
		-webkit-box-orient: vertical;
		-webkit-line-clamp: 1;
		overflow: hidden;
	}

	.line-clamp-2 {
		display: -webkit-box;
		-webkit-box-orient: vertical;
		-webkit-line-clamp: 2;
		overflow: hidden;
	}

	.item-spec {
		margin-bottom: 8rpx;
	}

	.spec-text {
		font-size: 24rpx;
		color: #999;
		background-color: #f5f5f5;
		padding: 4rpx 12rpx;
		border-radius: 6rpx;
	}

	.item-footer {
		display: flex;
		justify-content: space-between;
		align-items: center;
	}

	.item-price {
		font-size: 28rpx;
		font-weight: 600;
		color: #ff6700;
	}

	.item-quantity {
		font-size: 26rpx;
		color: #999;
	}

	.item-subtotal {
		flex-shrink: 0;
		margin-left: 20rpx;
		display: flex;
		align-items: center;
		height: 120rpx;
	}

	.subtotal-text {
		font-size: 28rpx;
		font-weight: 600;
		color: #333;
	}

	/* 切换按钮 */
	.toggle-more {
		display: flex;
		justify-content: center;
		align-items: center;
		gap: 8rpx;
		padding: 20rpx 0;
		border-top: 1rpx solid #f5f5f5;
	}

	.toggle-text {
		font-size: 26rpx;
		color: #999;
	}

	/* 费用明细 */
	.cost-detail {
		padding: 20rpx 30rpx 30rpx;
		background-color: #f7f8fa;
	}

	.cost-row {
		display: flex;
		justify-content: space-between;
		align-items: center;
		padding: 16rpx 0;
	}

	.cost-label {
		font-size: 28rpx;
		color: #666;
	}

	.cost-value {
		font-size: 28rpx;
		color: #333;
	}

	.free-shipping {
		color: #07c160;
	}

	.discount {
		color: #ff6700;
	}

	.divider {
		height: 1rpx;
		background-color: #e5e5e5;
		margin: 16rpx 0;
	}

	.total-row {
		padding: 20rpx 0 0 0;
	}

	.total-label {
		font-size: 32rpx;
		font-weight: 600;
		color: #333;
	}

	.total-value {
		font-size: 36rpx;
		font-weight: bold;
		color: #ff6700;
	}
</style>
