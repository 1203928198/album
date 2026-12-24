<template>
	<view class="exclude-products-container">
		<view class="tip-text">勾选不允许被清理的商品，其关联图片将在一键清理时被保留</view>

		<!-- 商品列表 -->
		<scroll-view
			class="product-list"
			scroll-y
			@scrolltolower="loadMore"
			:lower-threshold="100"
		>
			<view
				v-for="(row, index) in displayList"
				:key="row._key"
			>
				<!-- 日期分隔行 -->
				<view v-if="row._type === 'date'" class="date-divider">
					<text class="date-text">{{ row.dateLabel }}</text>
				</view>
				<!-- 商品行 -->
				<view v-else class="product-row" @click="toggleProduct(products[row._index])">
					<view class="checkbox-wrap">
						<u-icon v-if="row.selected" name="checkmark-circle-fill" size="40" color="#5B86E5"></u-icon>
						<view v-else class="unchecked-circle"></view>
					</view>
					<image
						class="product-thumb"
						:src="imageUtil.getImageUrl(row.mainImage)"
						mode="aspectFill"
						lazy-load
					></image>
					<view class="product-detail">
						<view class="product-info-price">
							<view class="product-info">
								<text class="product-title">{{ row.name || row.description || '未命名商品' }}</text>
							</view>
							<view class="product-price-col" v-if="row.price != null">
								<text class="price-symbol">¥</text>
								<text class="price-value">{{ row.price }}</text>
							</view>
						</view>
						<view class="product-meta">
							<text class="status-tag status-deleted" v-if="row.deleted == 1">已删除</text>
							<text class="status-tag" :class="row.status == 1 ? 'status-on' : 'status-off'" v-else-if="row.status != null">{{ row.status == 1 ? '上架' : '下架' }}</text>
						</view>
					</view>
				</view>
			</view>

			<view class="load-more" v-if="hasMore && loading">
				<u-loading mode="circle"></u-loading>
				<text style="margin-left: 10rpx;">加载中...</text>
			</view>
			<view class="no-more" v-else-if="!hasMore && products.length > 0">
				<text>没有更多了</text>
			</view>
			<view class="empty-state" v-if="products.length === 0 && !loading">
				<u-icon name="photo" size="80" color="#ccc"></u-icon>
				<text class="empty-text">暂无商品</text>
			</view>

			<!-- 底部占位 -->
			<view class="bottom-placeholder" v-if="products.length > 0"></view>
		</scroll-view>

		<!-- 底部确认 -->
		<view class="bottom-bar">
			<text class="selected-info">已选 {{ selectedCount }} 个商品</text>
			<view class="confirm-btn" @click="confirmSelect">
				<text>确认</text>
			</view>
		</view>
	</view>
</template>

<script>
import { formatRelativeDayPrecise } from '@/utils/validate.js'
import { imageUtil } from '@/utils/imageUtil.js'

export default {
	data() {
		return {
			imageUtil,
			products: [],
			selectedIds: [],
			page: 1,
			pageSize: 20,
			hasMore: true,
			loading: false
		}
	},
	computed: {
		displayList() {
			const list = []
			let lastLabel = ''
			this.products.forEach((item, idx) => {
				const label = formatRelativeDayPrecise(item.createTime || item.updateTime) || '更早'
				if (label !== lastLabel) {
					list.push({ _type: 'date', _key: 'date-' + idx, dateLabel: label })
					lastLabel = label
				}
				list.push({ ...item, _type: 'product', _key: 'prod-' + idx, _index: idx })
			})
			return list
		},
		selectedCount() {
			return this.products.filter(p => p.selected).length
		}
	},
	onLoad(options) {
		if (options.selected) {
			try {
				this.selectedIds = JSON.parse(decodeURIComponent(options.selected))
			} catch (e) {
				this.selectedIds = []
			}
		}
		this.loadProducts()
	},
	methods: {
		async loadProducts() {
			if (!this.hasMore || this.loading) return
			this.loading = true
			try {
				const res = await new Promise((resolve, reject) => {
					uni.request({
						url: this.$baseUrl + '/product/my',
						method: 'GET',
						data: { page: this.page, size: this.pageSize },
						header: {
							'Authorization': uni.getStorageSync('token') || ''
						},
						showLoading: false,
						success: (res) => resolve(res.data),
						fail: (err) => reject(err)
					})
				})

				if (res.code === 200) {
					const list = (res.data && (res.data.products || res.data.records)) || []
					const newProducts = list.map(item => ({
						...item,
						selected: this.selectedIds.includes(item.id)
					}))
					this.products = [...this.products, ...newProducts]
					this.hasMore = newProducts.length >= this.pageSize
				}
			} catch (e) {
				console.error('加载商品失败:', e)
			} finally {
				this.loading = false
			}
		},

		loadMore() {
			if (this.loading || !this.hasMore) return
			this.page++
			this.loadProducts()
		},

		toggleProduct(item) {
			item.selected = !item.selected
		},

		confirmSelect() {
			const selectedIds = this.products
				.filter(p => p.selected)
				.map(p => p.id)

			uni.$emit('excludeProductsSelected', { productIds: selectedIds })
			uni.navigateBack()
		}
	}
}
</script>

<style lang="scss" scoped>
.exclude-products-container {
	min-height: 100vh;
	background: #f5f5f5;
	display: flex;
	flex-direction: column;
}

.tip-text {
	padding: 20rpx 30rpx;
	font-size: 26rpx;
	color: #999;
}

.product-list {
	flex: 1;
	height: calc(100vh - 200rpx - env(safe-area-inset-bottom));
}

.unchecked-circle {
	width: 36rpx;
	height: 36rpx;
	border-radius: 50%;
	border: 3rpx solid #ccc;
	box-sizing: border-box;
}

/* 日期分隔 */
.date-divider {
	padding: 24rpx 30rpx 12rpx;

	.date-text {
		font-size: 25rpx;
		font-weight: bold;
		color: #222;
	}
}

/* 商品行 */
.product-row {
	display: flex;
	align-items: flex-start;
	padding: 20rpx 30rpx;
	background: #fff;
	border-bottom: 1rpx solid #f0f0f0;

	.checkbox-wrap {
		margin-right: 16rpx;
		flex-shrink: 0;
		padding-top: 10rpx;
	}

	.product-thumb {
		width: 160rpx;
		height: 160rpx;
		border-radius: 8rpx;
		margin-right: 20rpx;
		background: #eee;
		flex-shrink: 0;
	}

	.product-detail {
		flex: 1;
		min-width: 0;
		display: flex;
		flex-direction: column;
		justify-content: space-between;
		height: 160rpx;

		.product-info-price {
			display: flex;
			justify-content: space-between;
			align-items: flex-start;

			.product-info {
				flex: 1;
				min-width: 0;
				margin-right: 16rpx;

				.product-title {
					font-size: 26rpx;
					color: #222;
					font-weight: 500;
					display: -webkit-box;
					-webkit-box-orient: vertical;
					-webkit-line-clamp: 2;
					overflow: hidden;
					text-overflow: ellipsis;
					line-height: 1.4;
				}
			}

			.product-price-col {
				flex-shrink: 0;
				display: flex;
				align-items: center;

				.price-symbol {
					font-size: 24rpx;
					color: #e33b2e;
					font-weight: bold;
				}

				.price-value {
					font-size: 36rpx;
					color: #e33b2e;
					font-weight: bold;
				}
			}
		}

		.product-meta {
			display: flex;
			align-items: center;
			gap: 12rpx;

			.status-tag {
				font-size: 20rpx;
				padding: 2rpx 12rpx;
				border-radius: 6rpx;
			}

			.status-on {
				color: #52c41a;
				background: #f6ffed;
			}

			.status-off {
				color: #999;
				background: #f5f5f5;
			}

			.status-deleted {
				color: #ff4d4f;
				background: #fff2f0;
			}
		}
	}
}

.load-more,
.no-more {
	display: flex;
	justify-content: center;
	align-items: center;
	padding: 30rpx 0;
	font-size: 24rpx;
	color: #999;
}

.empty-state {
	display: flex;
	flex-direction: column;
	align-items: center;
	padding: 100rpx 0;

	.empty-text {
		margin-top: 24rpx;
		font-size: 28rpx;
		color: #999;
	}
}

.bottom-placeholder {
	height: calc(130rpx + env(safe-area-inset-bottom));
}

.bottom-bar {
	position: fixed;
	bottom: 0;
	left: 0;
	right: 0;
	display: flex;
	align-items: center;
	justify-content: space-between;
	padding: 20rpx 30rpx;
	padding-bottom: calc(20rpx + env(safe-area-inset-bottom));
	background: #fff;
	border-top: 1rpx solid #f0f0f0;
	z-index: 10;

	.selected-info {
		font-size: 28rpx;
		color: #666;
	}

	.confirm-btn {
		background: linear-gradient(135deg, #36D1DC 0%, #5B86E5 100%);
		color: #fff;
		font-size: 28rpx;
		padding: 20rpx 48rpx;
		border-radius: 40rpx;
		font-weight: 500;
	}
}
</style>
