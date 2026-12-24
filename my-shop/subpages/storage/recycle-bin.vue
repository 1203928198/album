<template>
	<scroll-view scroll-y class="wallet-outer-scroll" :style="{ height: '100vh' }"
		:refresher-enabled="_refresherEnabled"
		<!-- #ifdef APP-PLUS -->
		:refresher-default-style="_appRefreshStyle"
		<!-- #endif -->
		:refresher-triggered="refreshTriggered"
		@refresherrefresh="onScrollViewRefresh"
		@scrolltolower="loadMore">
	<!-- #ifdef APP-PLUS -->
	<view v-if="refreshTriggered" class="app-refresh-indicator">
		<view class="app-refresh-dot"></view>
		<view class="app-refresh-dot"></view>
		<view class="app-refresh-dot"></view>
	</view>
	<!-- #endif -->
	<view class="recycle-container">
		<!-- 顶部操作栏 -->
		<view class="action-bar" v-if="list.length > 0">
			<view class="select-all" @click="toggleSelectAll">
				<u-icon v-if="isAllSelected" name="checkmark-circle-fill" size="40" color="#ff6b6b"></u-icon>
				<view v-else class="unchecked-circle"></view>
				<text class="select-text">全选</text>
			</view>
			<view class="selected-info">
				<text>已选 {{ selectedCount }} 项</text>
				<text class="selected-size" v-if="selectedSize > 0">（{{ formatBytes(selectedSize) }}）</text>
			</view>
			<view class="empty-btn" @click="handleEmptyAll">
				<text>清空回收站</text>
			</view>
		</view>

		<!-- 回收站列表 -->
		<view class="recycle-list"
			:style="{ height: scrollHeight }"
		>
			<view class="recycle-item" v-for="(item, index) in list" :key="item.id" @click="toggleSelect(item)">
				<!-- checkbox -->
				<view class="item-checkbox">
					<u-icon v-if="item.selected" name="checkmark-circle-fill" size="40" color="#ff6b6b"></u-icon>
					<view v-else class="unchecked-circle"></view>
				</view>
				<!-- 图片缩略图 -->
				<view class="thumb-wrap">
					<image
						v-if="item.thumbnailUrl"
						:src="imageUtil.getImageUrl(item.thumbnailUrl)"
						mode="aspectFill"
						class="product-thumb"
						lazy-load
					></image>
					<view v-else class="thumb-placeholder">
						<u-icon name="photo" size="40" color="#ccc"></u-icon>
					</view>
					<view v-if="item.mimeType && item.mimeType.startsWith('video/')" class="video-play-icon">
						<text class="play-icon">▶</text>
					</view>
				</view>
				<!-- 商品信息 -->
				<view class="product-detail" v-if="item.productId">
					<view class="product-info-price">
						<view class="product-info">
							<text class="product-title">{{ item.productName }}</text>
						</view>
						<view class="product-price-col" v-if="item.productPrice != null">
							<text class="price-symbol">¥</text>
							<text class="price-value">{{ item.productPrice }}</text>
						</view>
					</view>
					<view class="product-meta">
						<text class="meta-size">{{ item.sizeDisplay || '' }}</text>
						<text class="status-tag status-deleted" v-if="item.productDeleted == 1">已删除</text>
						<text class="status-tag" :class="item.productStatus == 1 ? 'status-on' : 'status-off'" v-else-if="item.productStatus != null">{{ item.productStatus == 1 ? '上架' : '下架' }}</text>
						<text class="expire-tag">{{ formatTime(item.expireTime) }} 过期</text>
					</view>
				</view>
				<!-- 未关联商品 -->
				<view class="product-detail" v-else>
					<view class="product-info-price">
						<view class="product-info">
							<text class="product-title orphan-title">未关联商品</text>
						</view>
					</view>
					<view class="product-meta">
						<text class="meta-size">{{ item.sizeDisplay || '' }}</text>
						<text class="expire-tag">{{ formatTime(item.expireTime) }} 过期</text>
					</view>
				</view>
			</view>

			<!-- 加载更多 -->
			<view class="load-more" v-if="hasMore && list.length > 0">
				<text>加载中...</text>
			</view>

			<!-- 空状态 -->
			<view class="empty-state" v-if="list.length === 0 && !loading">
				<u-icon name="trash" size="80" color="#ccc"></u-icon>
				<text class="empty-text">回收站为空</text>
				<text class="empty-sub">清理的图片将在回收站保留30天</text>
			</view>

			<!-- 底部占位 -->
			<view class="bottom-placeholder" v-if="list.length > 0 && selectedCount > 0"></view>
		</view>

		<!-- 底部操作按钮 -->
		<view class="bottom-actions" v-if="selectedCount > 0">
			<view class="action-btn restore-btn" @click="handleRestore">
				<text>恢复 ({{ selectedCount }})</text>
			</view>
			<view class="action-btn delete-btn" @click="handleDelete">
				<text>永久删除 ({{ selectedCount }})</text>
			</view>
		</view>
	</view>
	</scroll-view>
</template>

<script>
import { getRecycleBinList, restoreFromRecycleBin, permanentDeleteFromRecycleBin, emptyRecycleBin } from '@/api/storage.js'
import { imageUtil } from '@/utils/imageUtil.js'

export default {
	data() {
		return {
			imageUtil,
			loading: false,
			list: [],
			page: 1,
			size: 20,
			hasMore: true
		}
	},
	computed: {
		scrollHeight() {
			const barHeight = this.list.length > 0 ? 90 : 0
			const bottomHeight = this.selectedCount > 0 ? 120 : 0
			return `calc(100vh - ${barHeight + bottomHeight}rpx - env(safe-area-inset-bottom))`
		},
		selectedItems() {
			return this.list.filter(item => item.selected)
		},
		selectedCount() {
			return this.selectedItems.length
		},
		selectedSize() {
			return this.selectedItems.reduce((sum, item) => sum + (item.sizeBytes || 0), 0)
		},
		isAllSelected() {
			return this.list.length > 0 && this.list.every(item => item.selected)
		}
	},
	onShow() {
		this.refreshList()
	},
	methods: {
		// 下拉刷新入口（全局 mixin onScrollViewRefresh 调用）
		async refreshData() {
			return this.refreshList();
		},
		async refreshList() {
			this.page = 1
			this.hasMore = true
			this.list = []
			await this.loadData()
		},

		async loadData() {
			if (this.loading) return
			this.loading = true
			try {
				const res = await getRecycleBinList({ page: this.page, size: this.size })
				if (res.code === 200) {
					const items = (res.data || []).map(item => ({ ...item, selected: false }))
					if (this.page === 1) {
						this.list = items
					} else {
						this.list = this.list.concat(items)
					}
					this.hasMore = items.length >= this.size
				}
			} catch (e) {
				console.error('加载回收站失败:', e)
				uni.showToast({ title: '加载失败', icon: 'none' })
			} finally {
				this.loading = false
			}
		},

		loadMore() {
			if (!this.hasMore || this.loading) return
			this.page++
			this.loadData()
		},

		toggleSelect(item) {
			item.selected = !item.selected
		},

		toggleSelectAll() {
			const allSelected = this.isAllSelected
			this.list.forEach(item => {
				item.selected = !allSelected
			})
		},

		formatTime(timeStr) {
			if (!timeStr) return ''
			try {
				const date = new Date(timeStr)
				if (isNaN(date.getTime())) return timeStr
				const m = String(date.getMonth() + 1).padStart(2, '0')
				const d = String(date.getDate()).padStart(2, '0')
				return `${m}-${d}`
			} catch (e) {
				return timeStr
			}
		},

		formatBytes(bytes) {
			if (bytes === 0) return '0 B'
			const k = 1024
			const sizes = ['B', 'KB', 'MB', 'GB']
			const i = Math.floor(Math.log(bytes) / Math.log(k))
			return (bytes / Math.pow(k, i)).toFixed(1) + ' ' + sizes[i]
		},

		handleRestore() {
			if (this.selectedCount === 0) return
			uni.showModal({
				title: '确认恢复',
				content: `确定恢复选中的 ${this.selectedCount} 个文件吗？`,
				success: async (res) => {
					if (!res.confirm) return
					uni.showLoading({ title: '恢复中...' })
					try {
						const ids = this.selectedItems.map(item => item.id)
						const result = await restoreFromRecycleBin(ids)
						if (result.code === 200) {
							uni.showToast({ title: '恢复成功', icon: 'success' })
							this.refreshList()
						} else {
							uni.showToast({ title: result.message || '恢复失败', icon: 'none' })
						}
					} catch (e) {
						console.error('恢复失败:', e)
						uni.showToast({ title: '恢复失败', icon: 'none' })
					} finally {
						uni.hideLoading()
					}
				}
			})
		},

		handleDelete() {
			if (this.selectedCount === 0) return
			uni.showModal({
				title: '永久删除',
				content: `确定永久删除选中的 ${this.selectedCount} 个文件吗？删除后不可恢复。`,
				success: async (res) => {
					if (!res.confirm) return
					uni.showLoading({ title: '删除中...' })
					try {
						const ids = this.selectedItems.map(item => item.id)
						const result = await permanentDeleteFromRecycleBin(ids)
						if (result.code === 200) {
							const freedDisplay = result.data && result.data.freedSpaceDisplay ? `，释放 ${result.data.freedSpaceDisplay}` : ''
							uni.showToast({ title: `已删除${freedDisplay}`, icon: 'none' })
							this.refreshList()
						} else {
							uni.showToast({ title: result.message || '删除失败', icon: 'none' })
						}
					} catch (e) {
						console.error('删除失败:', e)
						uni.showToast({ title: '删除失败', icon: 'none' })
					} finally {
						uni.hideLoading()
					}
				}
			})
		},

		handleEmptyAll() {
			uni.showModal({
				title: '清空回收站',
				content: '确定清空回收站吗？所有文件将被永久删除且不可恢复。',
				success: async (res) => {
					if (!res.confirm) return
					uni.showLoading({ title: '清空中...' })
					try {
						const result = await emptyRecycleBin()
						if (result.code === 200) {
							const freedDisplay = result.data && result.data.freedSpaceDisplay ? `，释放 ${result.data.freedSpaceDisplay}` : ''
							uni.showToast({ title: `已清空${freedDisplay}`, icon: 'none' })
							this.refreshList()
						} else {
							uni.showToast({ title: result.message || '清空失败', icon: 'none' })
						}
					} catch (e) {
						console.error('清空失败:', e)
						uni.showToast({ title: '清空失败', icon: 'none' })
					} finally {
						uni.hideLoading()
					}
				}
			})
		}
	}
}
</script>

<style lang="scss" scoped>
.recycle-container {
	background: #f5f5f5;
}

.action-bar {
	display: flex;
	align-items: center;
	padding: 20rpx 30rpx;
	background: #fff;
	border-bottom: 1rpx solid #f0f0f0;
	position: sticky;
	top: 0;
	z-index: 9;

	.select-all {
		display: flex;
		align-items: center;
		margin-right: 20rpx;

		.select-text {
			font-size: 28rpx;
			color: #333;
			margin-left: 12rpx;
		}
	}

	.selected-info {
		flex: 1;
		font-size: 26rpx;
		color: #666;

		.selected-size {
			color: #ff9500;
		}
	}

	.empty-btn {
		padding: 10rpx 24rpx;
		background: #ff3b30;
		border-radius: 30rpx;

		text {
			font-size: 24rpx;
			color: #fff;
		}
	}
}

.unchecked-circle {
	width: 36rpx;
	height: 36rpx;
	border-radius: 50%;
	border: 3rpx solid #ccc;
	box-sizing: border-box;
}

.recycle-list {
	.recycle-item {
		display: flex;
		align-items: flex-start;
		padding: 20rpx 30rpx;
		background: #fff;
		border-bottom: 1rpx solid #f0f0f0;

		.item-checkbox {
			margin-right: 16rpx;
			flex-shrink: 0;
			padding-top: 10rpx;
		}

		.thumb-wrap {
			position: relative;
			width: 160rpx;
			height: 160rpx;
			margin-right: 20rpx;
			flex-shrink: 0;

			.video-play-icon {
				position: absolute;
				top: 50%;
				left: 50%;
				transform: translate(-50%, -50%);
				width: 60rpx;
				height: 60rpx;
				border-radius: 50%;
				background: rgba(0, 0, 0, 0.5);
				display: flex;
				align-items: center;
				justify-content: center;

				.play-icon {
					font-size: 28rpx;
					color: #fff;
					margin-left: 4rpx;
				}
			}
		}

		.product-thumb {
			width: 160rpx;
			height: 160rpx;
			border-radius: 8rpx;
			background: #eee;
		}

		.thumb-placeholder {
			width: 160rpx;
			height: 160rpx;
			border-radius: 8rpx;
			background: #f5f5f5;
			display: flex;
			align-items: center;
			justify-content: center;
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

				.meta-size {
					font-size: 22rpx;
					color: #999;
				}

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

				.expire-tag {
					font-size: 20rpx;
					color: #ff9500;
				}
			}

			.orphan-title {
				color: #999;
			}
		}
	}
}

.load-more {
	text-align: center;
	padding: 30rpx;
	font-size: 26rpx;
	color: #999;
}

.empty-state {
	display: flex;
	flex-direction: column;
	align-items: center;
	padding: 150rpx 0;

	.empty-text {
		margin-top: 24rpx;
		font-size: 30rpx;
		color: #999;
	}

	.empty-sub {
		margin-top: 12rpx;
		font-size: 24rpx;
		color: #ccc;
	}
}

.bottom-placeholder {
	height: calc(130rpx + env(safe-area-inset-bottom));
}

.bottom-actions {
	position: fixed;
	bottom: 0;
	left: 0;
	right: 0;
	display: flex;
	padding: 20rpx 30rpx;
	padding-bottom: calc(20rpx + env(safe-area-inset-bottom));
	background: #fff;
	box-shadow: 0 -2rpx 10rpx rgba(0, 0, 0, 0.05);
	gap: 24rpx;

	.action-btn {
		flex: 1;
		height: 80rpx;
		display: flex;
		align-items: center;
		justify-content: center;
		border-radius: 40rpx;
		font-size: 28rpx;

		&.restore-btn {
			background: #5B86E5;
			text {
				color: #fff;
			}
		}

		&.delete-btn {
			background: #ff3b30;
			text {
				color: #fff;
			}
		}
	}
}
</style>
