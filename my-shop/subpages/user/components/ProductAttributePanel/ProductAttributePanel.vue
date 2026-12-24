<template>
<!-- 	<view v-if="hasContent" class="product-attribute-panel" :class="`product-attribute-panel--${variant}`" @tap.stop> -->
	<view v-if="hasContent" :class="['product-attribute-panel', `product-attribute-panel--${variant}`]" @tap.stop>
		<view v-if="showHeader" class="product-attribute-header" hover-class="product-attribute-header--active"
			@tap.stop="toggleExpanded">
			<view class="product-attribute-caret" :class="{ 'product-attribute-caret--expanded': expanded }"></view>
			<text class="product-attribute-title">商品属性</text>
		</view>

		<view v-show="isBodyVisible" class="product-attribute-body">
			<view v-for="(row, index) in rows" :key="index" class="product-attribute-row">
				<text class="product-attribute-label">{{ row.label }}</text>
				<view class="product-attribute-values">
					<text v-if="row.type === 'text'" class="product-attribute-text">{{ getRowText(row) }}</text>
					<template v-else>
						<text v-for="(value, valueIndex) in row.values" :key="valueIndex" class="product-attribute-chip">{{ value }}</text>
					</template>
				</view>
				<view v-if="row.copyable" class="product-attribute-copy" hover-class="product-attribute-copy--active"
					@tap.stop="$emit('copy', getRowText(row))">
					<u-icon name="file-text" size="24" color="#2f80ed"></u-icon>
					<text>复制</text>
				</view>
			</view>

			<view v-if="priceRows.length" class="product-price-group">
				<text class="product-price-group-title">价格组</text>
				<view class="product-price-group-list">
					<view v-for="priceRow in priceRows" :key="priceRow.field" class="product-price-group-row">
						<u-icon :name="priceRow.visibilityIcon" size="24" :color="priceRow.visibilityColor"></u-icon>
						<text class="product-price-group-label">{{ priceRow.label }}</text>
						<text class="product-price-group-value">¥{{ priceRow.value }}</text>
						<text class="product-price-group-visibility">{{ priceRow.visibilityLabel }}</text>
					</view>
				</view>
			</view>
		</view>
	</view>
</template>

<script>
	export default {
		props: {
			rows: {
				type: Array,
				default: () => []
			},
			priceRows: {
				type: Array,
				default: () => []
			},
			variant: {
				type: String,
				default: 'default'
			},
			defaultExpanded: {
				type: Boolean,
				default: false
			},
			collapsible: {
				type: Boolean,
				default: true
			},
			showHeader: {
				type: Boolean,
				default: true
			}
		},
		data() {
			return {
				expanded: this.defaultExpanded
			};
		},
		created() {
			if (!this.collapsible) return;
			try {
				const saved = uni.getStorageSync('product_attr_fold_open');
				if (saved === true || saved === false) this.expanded = saved;
			} catch (e) {}
		},
		computed: {
			hasContent() {
				return this.rows.length > 0 || this.priceRows.length > 0;
			},
			isBodyVisible() {
				return !this.collapsible || this.expanded;
			}
		},
		methods: {
			toggleExpanded() {
				if (!this.collapsible) return;
				this.expanded = !this.expanded;
				try {
					uni.setStorageSync('product_attr_fold_open', this.expanded);
				} catch (e) {}
			},
			getRowText(row) {
				return row && Array.isArray(row.values) ? row.values.join('、') : '';
			}
		}
	};
</script>

<style lang="scss" scoped>
	.product-attribute-panel {
		width: 100%;
		margin-top: 8rpx;
		box-sizing: border-box;
		color: var(--skin-text, #30343b);
	}

	.product-attribute-header {
		width: 100%;
		min-height: 56rpx;
		padding: 10rpx 20rpx 10rpx 0;
		box-sizing: border-box;
		display: flex;
		align-items: center;
		gap: 8rpx;
	}

	.product-attribute-header--active {
		opacity: 0.68;
	}

	.product-attribute-title {
		font-size: 25rpx;
		line-height: 34rpx;
		color: var(--skin-text, #4c5f83);
		font-weight: 500;
	}

	.product-attribute-caret {
		width: 0;
		height: 0;
		border-top: 10rpx solid transparent;
		border-bottom: 10rpx solid transparent;
		border-left: 15rpx solid #526990;
		flex-shrink: 0;
		transform: rotate(0deg);
		transform-origin: 38% 50%;
		transition: transform 0.18s ease-out;
	}

	.product-attribute-caret--expanded {
		transform: rotate(90deg);
	}

	.product-attribute-body {
		padding: 6rpx 0 12rpx;
		box-sizing: border-box;
		border-radius: 0;
		background: transparent;
	}

	.product-attribute-row {
		min-width: 0;
		display: grid;
		grid-template-columns: 112rpx minmax(0, 1fr) auto;
		align-items: start;
		column-gap: 12rpx;
		padding: 8rpx 0;
		font-size: 23rpx;
		line-height: 34rpx;
	}

	.product-attribute-label {
		color: #8a9099;
		white-space: nowrap;
	}

	.product-attribute-label::after {
		content: "：";
	}

	.product-attribute-values {
		min-width: 0;
		display: flex;
		align-items: center;
		flex-wrap: wrap;
		gap: 8rpx;
	}

	.product-attribute-text {
		max-width: 100%;
		color: var(--skin-text, #3f454f);
		white-space: pre-wrap;
		word-break: break-all;
	}

	.product-attribute-chip {
		max-width: 100%;
		min-height: 36rpx;
		padding: 0 16rpx;
		box-sizing: border-box;
		display: inline-flex;
		align-items: center;
		border: 1rpx solid #b8bec8;
		border-radius: 999rpx;
		background: var(--skin-card-bg, #ffffff);
		color: var(--skin-text, #555b65);
		font-size: 22rpx;
		line-height: 32rpx;
		white-space: normal;
		word-break: break-all;
	}

	.product-attribute-copy {
		min-width: 82rpx;
		min-height: 48rpx;
		margin-top: -7rpx;
		display: flex;
		align-items: center;
		justify-content: flex-end;
		gap: 4rpx;
		color: #2f80ed;
		font-size: 21rpx;
		line-height: 30rpx;
		white-space: nowrap;
	}

	.product-attribute-copy--active {
		opacity: 0.65;
	}

	.product-price-group {
		margin-top: 10rpx;
		padding-top: 14rpx;
		border-top: 1rpx solid #e2e5e9;
	}

	.product-price-group-title {
		display: block;
		margin-bottom: 8rpx;
		font-size: 23rpx;
		line-height: 32rpx;
		color: #8a9099;
	}

	.product-price-group-list {
		display: grid;
		grid-template-columns: repeat(2, minmax(0, 1fr));
		gap: 8rpx 12rpx;
	}

	.product-price-group-row {
		min-width: 0;
		min-height: 44rpx;
		display: flex;
		align-items: center;
		gap: 5rpx;
		font-size: 21rpx;
		line-height: 30rpx;
	}

	.product-price-group-label,
	.product-price-group-visibility {
		color: #767d87;
		white-space: nowrap;
	}

	.product-price-group-value {
		min-width: 0;
		color: var(--skin-primary, #df3a32);
		white-space: nowrap;
		overflow: hidden;
		text-overflow: ellipsis;
	}

	.product-price-group-visibility {
		margin-left: auto;
		font-size: 19rpx;
		color: #a0a5ad;
	}

	.product-attribute-panel--mall {
		margin-top: 10rpx;
	}

	.product-attribute-panel--mall .product-attribute-header {
		min-height: 62rpx;
	}

	.product-attribute-panel--mall .product-attribute-title {
		font-size: 22rpx;
	}

	.product-attribute-panel--mall .product-attribute-body {
		padding: 10rpx 12rpx 12rpx;
	}

	.product-attribute-panel--mall .product-attribute-row {
		grid-template-columns: 92rpx minmax(0, 1fr) auto;
		column-gap: 8rpx;
		font-size: 20rpx;
		line-height: 30rpx;
	}

	.product-attribute-panel--mall .product-price-group-list {
		grid-template-columns: minmax(0, 1fr);
	}

	/* 风格4仅收紧折叠标题行；展开内容继续使用统一属性样式。 */
	.product-attribute-panel--list {
		margin-top: 2rpx;
	}

	.product-attribute-panel--list .product-attribute-header {
		min-height: 44rpx;
		padding: 4rpx 0;
	}

	.product-attribute-panel--moments {
		margin-top: 10rpx;
	}

	.product-attribute-panel--moments .product-attribute-body {
		padding: 6rpx 0 12rpx;
	}
</style>
