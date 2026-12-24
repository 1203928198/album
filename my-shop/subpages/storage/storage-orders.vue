<template>
	<view class="storage-orders-container">
		<!-- 订单列表 -->
		<view class="order-card" v-for="item in orderList" :key="item.id">
			<!-- 卡片头部：套餐名 + 状态 -->
			<view class="card-header">
				<view class="package-info">
					<text class="package-name">{{ item.packageName }}</text>
					<view class="storage-tag">
						<text>{{ item.storageDisplay }}</text>
					</view>
				</view>
				<view class="status-tag" :class="item.status === 1 ? 'active' : 'expired'">
					<text>{{ item.statusText }}</text>
				</view>
			</view>

			<!-- 卡片内容：详细信息 -->
			<view class="card-body">
				<view class="info-row">
					<text class="info-label">购买价格</text>
					<text class="info-value price">¥{{ item.price }}</text>
				</view>
				<view class="info-row" v-if="item.durationText">
					<text class="info-label">有效时长</text>
					<text class="info-value">{{ item.durationText }}</text>
				</view>
				<view class="info-row">
					<text class="info-label">购买时间</text>
					<text class="info-value">{{ item.purchaseTime }}</text>
				</view>
				<view class="info-row">
					<text class="info-label">到期时间</text>
					<text class="info-value">{{ item.expireTime }}</text>
				</view>
				<view class="info-row" v-if="item.status === 1 && item.remainingDays >= 0">
					<text class="info-label">剩余天数</text>
					<text class="info-value remaining">{{ item.remainingDays }}天</text>
				</view>
			</view>

			<!-- 续费按钮：仅生效中的记录显示 -->
			<view class="card-footer" v-if="item.status === 1">
				<view class="renew-btn" @click="goRenew(item)">
					<text>续费</text>
				</view>
			</view>
		</view>

		<!-- 加载中 -->
		<view class="loading-state" v-if="loading">
			<u-loading mode="circle"></u-loading>
			<text style="margin-left: 10rpx; font-size: 26rpx; color: #999;">加载中...</text>
		</view>

		<!-- 空状态 -->
		<view class="empty-state" v-if="!loading && orderList.length === 0">
			<u-icon name="order" size="80" color="#ccc"></u-icon>
			<text class="empty-text">暂无购买记录</text>
			<view class="empty-btn" @click="goBuyStorage">
				<text>去购买</text>
			</view>
		</view>
	</view>
</template>

<script>
import { getStoragePurchaseList } from '@/api/storage.js'

export default {
	data() {
		return {
			loading: false,
			orderList: []
		}
	},
	onShow() {
		this.loadData()
	},
	methods: {
		async loadData() {
			this.loading = true
			try {
				const res = await getStoragePurchaseList()
				if (res.code === 200) {
					this.orderList = res.data || []
				}
			} catch (e) {
				console.error('加载购买记录失败:', e)
				uni.showToast({ title: '加载失败', icon: 'none' })
			} finally {
				this.loading = false
			}
		},
		goBuyStorage() {
			uni.navigateTo({
				url: '/subpages/storage/buy-storage'
			})
		},
		goRenew(item) {
			uni.navigateTo({
				url: '/subpages/storage/buy-storage?packageId=' + item.packageId + '&isRenew=1'
			})
		}
	}
}
</script>

<style lang="scss" scoped>
.storage-orders-container {
	min-height: 100vh;
	background: #f5f5f5;
	padding: 20rpx;
	box-sizing: border-box;
}

.order-card {
	background: #fff;
	border-radius: 16rpx;
	margin-bottom: 20rpx;
	overflow: hidden;
	box-shadow: 0 2rpx 12rpx rgba(0, 0, 0, 0.04);
}

.card-header {
	display: flex;
	justify-content: space-between;
	align-items: center;
	padding: 24rpx 28rpx;
	border-bottom: 1rpx solid #f0f0f0;

	.package-info {
		display: flex;
		align-items: center;

		.package-name {
			font-size: 30rpx;
			font-weight: bold;
			color: #333;
		}

		.storage-tag {
			margin-left: 12rpx;
			background: rgba(91, 134, 229, 0.1);
			padding: 4rpx 14rpx;
			border-radius: 6rpx;

			text {
				font-size: 22rpx;
				color: #5B86E5;
				font-weight: 500;
			}
		}
	}

	.status-tag {
		padding: 6rpx 16rpx;
		border-radius: 20rpx;
		font-size: 22rpx;

		&.active {
			background: rgba(25, 190, 107, 0.1);
			color: #19be6b;
		}

		&.expired {
			background: rgba(153, 153, 153, 0.1);
			color: #999;
		}
	}
}

.card-body {
	padding: 20rpx 28rpx;

	.info-row {
		display: flex;
		justify-content: space-between;
		align-items: center;
		padding: 10rpx 0;

		.info-label {
			font-size: 26rpx;
			color: #999;
		}

		.info-value {
			font-size: 26rpx;
			color: #333;

			&.price {
				color: #ff6b6b;
				font-weight: 500;
			}

			&.remaining {
				color: #ff9500;
				font-weight: 500;
			}
		}
	}
}

.card-footer {
	padding: 16rpx 28rpx 24rpx;
	display: flex;
	justify-content: flex-end;
	border-top: 1rpx solid #f5f5f5;

	.renew-btn {
		padding: 12rpx 48rpx;
		background: linear-gradient(135deg, #5B86E5 0%, #36D1DC 100%);
		border-radius: 32rpx;

		text {
			font-size: 26rpx;
			color: #fff;
		}
	}
}

.loading-state {
	display: flex;
	justify-content: center;
	align-items: center;
	padding: 60rpx 0;
}

.empty-state {
	display: flex;
	flex-direction: column;
	align-items: center;
	padding: 120rpx 0;

	.empty-text {
		margin-top: 24rpx;
		font-size: 28rpx;
		color: #999;
	}

	.empty-btn {
		margin-top: 30rpx;
		padding: 16rpx 60rpx;
		background: linear-gradient(135deg, #5B86E5 0%, #36D1DC 100%);
		border-radius: 36rpx;

		text {
			font-size: 28rpx;
			color: #fff;
		}
	}
}
</style>
