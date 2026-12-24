<template>
	<view class="storage-home-container">
		<!-- 云空间主页只负责展示容量构成；清理分类与清理操作留在独立的云空间清理页。 -->
		<view class="storage-overview" v-if="overview">
			<view class="overview-header">
				<view class="used-info">
					<text class="used-label">已用空间</text>
					<view class="used-value">
						<text class="used-num">{{ overview.usedDisplay }}</text>
						<text class="total-num"> / {{ overview.totalDisplay }}</text>
					</view>
				</view>
				<view class="package-info">
					<view class="upgrade-btn" @click="navigateToUpgrade">
						<text>升级</text>
					</view>
				</view>
			</view>

			<view class="progress-bar">
				<view class="progress-fill" :style="{ width: progressWidth }"></view>
			</view>

			<view class="storage-desc" v-if="overview.storageDescription">
				<text>{{ overview.storageDescription }}</text>
			</view>

			<view class="expire-info" v-if="overview.expireDate">
				<text>升级包到期：{{ overview.expireDate }}</text>
			</view>

			<!-- 图片、视频、文案容量只在主页汇总展示；分类清单在「云空间清理」中。 -->
			<view class="capacity-breakdown">
				<view class="capacity-item" v-for="item in capacityItems" :key="item.key">
					<view class="capacity-head">
						<view class="dot" :class="item.key"></view>
						<text class="capacity-label">{{ item.label }}</text>
					</view>
					<text class="capacity-value">{{ item.value }}</text>
					<text class="capacity-count" v-if="item.count">{{ item.count }}</text>
				</view>
			</view>

			<view class="space-analysis">
				<view class="analysis-item">
					<view class="dot cleanable"></view>
					<text class="analysis-label">可清理</text>
					<text class="analysis-value">{{ overview.cleanableDisplay }}</text>
				</view>
				<view class="analysis-item" v-if="overview.productCount !== null && overview.productCount !== undefined">
					<view class="dot product"></view>
					<text class="analysis-label">店铺商品</text>
					<text class="analysis-value">{{ overview.productCount }} 个</text>
				</view>
			</view>
		</view>

		<view v-else-if="!loading" class="overview-error" @click="loadData">
			<u-icon name="refresh" size="36" color="#5B86E5"></u-icon>
			<text>空间信息加载失败，点击重试</text>
		</view>

		<!-- 主页面不再展示分类清单，点击后进入原有清理页面按类别操作。 -->
		<view class="cleanup-entry" @click="navigateToCleanup">
			<view class="entry-icon">
				<u-icon name="trash" size="42" color="#5B86E5"></u-icon>
			</view>
			<view class="entry-info">
				<text class="entry-title">云空间清理</text>
				<text class="entry-desc">查看可清理内容，按类别释放空间</text>
			</view>
			<u-icon name="arrow-right" size="30" color="#9aa2af"></u-icon>
		</view>
	</view>
</template>

<script>
import { getStorageOverview } from '@/api/storage.js'

export default {
	data() {
		return {
			loading: false,
			overview: null,
			userInfo: {},
			// 页面实例停留期间只检查一次，避免 onShow/刷新反复提示。
			storageWarningChecked: false
		}
	},
	computed: {
		progressWidth() {
			if (!this.overview || !this.overview.usagePercent) return '0%'
			return Math.min(this.overview.usagePercent, 100) + '%'
		},
		isVip() {
			return !!(this.userInfo && this.userInfo.isVip === 1 && this.userInfo.vipExpireTime)
		},
		capacityItems() {
			const ov = this.overview || {}
			const pick = (bytes, display) => {
				if (display) return display
				if (bytes === null || bytes === undefined) return '统计中…'
				return this.formatBytes(Number(bytes) || 0)
			}
			return [
				{
					key: 'image',
					label: '图片',
					value: pick(ov.imageBytes, ov.imageDisplay),
					count: ov.imageCount !== null && ov.imageCount !== undefined ? `${ov.imageCount} 张` : ''
				},
				{
					key: 'video',
					label: '视频',
					value: pick(ov.videoBytes, ov.videoDisplay),
					count: ov.videoCount !== null && ov.videoCount !== undefined ? `${ov.videoCount} 个` : ''
				},
				{
					key: 'text',
					label: '文案',
					value: pick(ov.textBytes, ov.textDisplay),
					count: ''
				}
			]
		}
	},
	onShow() {
		this.loadData()
		this.loadUserInfo()
	},
	methods: {
		async loadData() {
			this.loading = true
			uni.showLoading({ title: '加载中...' })
			try {
				const result = await getStorageOverview()
				if (result && result.code === 200) this.overview = result.data
			} catch (e) {
				console.error('加载云空间概览失败:', e)
			} finally {
				this.loading = false
				uni.hideLoading()
				this.checkStorageWarning()
			}
		},

		checkStorageWarning() {
			if (this.storageWarningChecked || !this.overview) return
			this.storageWarningChecked = true
			const ov = this.overview
			const total = Number(ov.totalBytes) || 0
			const used = Number(ov.usedBytes) || 0
			const noQuota = total === 0 && used > 0
			const highUsage = ov.usagePercent >= 100
			if (!noQuota && !highUsage) return
			const vip = !!(ov.isVip || this.isVip)
			uni.showModal({
				title: '存储空间不足',
				content: vip
					? '当前存储空间不足，建议升级会员获取更多存储空间'
					: '当前存储空间不足，开通会员可获取更多存储空间',
				confirmText: vip ? '升级会员' : '开通会员',
				cancelText: '我知道了',
				success: (res) => {
					if (res.confirm) uni.navigateTo({ url: '/subpages/mine/vipmember/vipmember' })
				}
			})
		},

		async loadUserInfo() {
			try {
				if (!uni.getStorageSync('token')) return
				const result = await this.$get('/user/profile', {}, { showLoading: false })
				if (result && result.data) this.userInfo = result.data
			} catch (e) {
				console.error('加载用户信息失败:', e)
			}
		},

		formatBytes(bytes) {
			if (!bytes || bytes <= 0) return '0B'
			const units = ['B', 'KB', 'MB', 'GB', 'TB']
			let size = bytes
			let index = 0
			while (size >= 1024 && index < units.length - 1) {
				size /= 1024
				index++
			}
			return size.toFixed(size >= 100 || index === 0 ? 0 : 1) + units[index]
		},

		navigateToCleanup() {
			uni.navigateTo({ url: '/subpages/storage/cleanup' })
		},

		navigateToUpgrade() {
			uni.navigateTo({ url: '/subpages/storage/buy-storage' })
		}
	}
}
</script>

<style lang="scss" scoped>
.storage-home-container {
	min-height: 100vh;
	box-sizing: border-box;
	padding: 1rpx 0 calc(30rpx + env(safe-area-inset-bottom));
	background: #f5f5f5;
}

.storage-overview {
	margin: 20rpx;
	padding: 30rpx;
	background: linear-gradient(135deg, #36D1DC 0%, #5B86E5 100%);
	border-radius: 20rpx;
	color: #fff;

	.overview-header {
		display: flex;
		justify-content: space-between;
		align-items: flex-start;
		margin-bottom: 30rpx;

		.used-label { font-size: 24rpx; opacity: 0.8; }
		.used-value {
			margin-top: 10rpx;
			.used-num { font-size: 48rpx; font-weight: bold; }
			.total-num { font-size: 28rpx; opacity: 0.8; }
		}
		.upgrade-btn {
			background: #fff;
			color: #5B86E5;
			font-size: 24rpx;
			padding: 8rpx 24rpx;
			border-radius: 20rpx;
			font-weight: 500;
		}
	}

	.progress-bar {
		height: 16rpx;
		background: rgba(255, 255, 255, 0.3);
		border-radius: 8rpx;
		overflow: hidden;
		.progress-fill { height: 100%; background: #fff; border-radius: 8rpx; transition: width 0.3s ease; }
	}

	.storage-desc { margin-top: 16rpx; font-size: 22rpx; opacity: 0.8; }
	.expire-info { margin-top: 10rpx; font-size: 22rpx; opacity: 0.7; }

	.capacity-breakdown {
		display: flex;
		margin-top: 24rpx;
		padding-top: 24rpx;
		border-top: 1rpx solid rgba(255, 255, 255, 0.25);
		.capacity-item { flex: 1; min-width: 0; display: flex; flex-direction: column; }
		.capacity-head {
			display: flex;
			align-items: center;
			.dot { width: 12rpx; height: 12rpx; border-radius: 50%; margin-right: 10rpx; }
			.dot.image { background: #fff; }
			.dot.video { background: rgba(255, 255, 255, 0.72); }
			.dot.text { background: rgba(255, 255, 255, 0.48); }
			.capacity-label { font-size: 22rpx; opacity: 0.85; }
		}
		.capacity-value { margin-top: 8rpx; font-size: 28rpx; font-weight: 600; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
		.capacity-count { margin-top: 4rpx; font-size: 20rpx; opacity: 0.7; }
	}

	.space-analysis {
		display: flex;
		margin-top: 24rpx;
		gap: 40rpx;
		.analysis-item { display: flex; align-items: center; }
		.dot { width: 16rpx; height: 16rpx; border-radius: 50%; margin-right: 12rpx; }
		.dot.cleanable { background: rgba(255, 255, 255, 0.5); }
		.dot.product { background: rgba(255, 255, 255, 0.75); }
		.analysis-label { font-size: 24rpx; opacity: 0.8; margin-right: 8rpx; }
		.analysis-value { font-size: 24rpx; font-weight: 500; }
	}
}

.cleanup-entry {
	margin: 20rpx;
	padding: 28rpx 30rpx;
	border-radius: 20rpx;
	background: #fff;
	display: flex;
	align-items: center;

	.entry-icon {
		width: 76rpx;
		height: 76rpx;
		margin-right: 22rpx;
		border-radius: 18rpx;
		background: #eef4ff;
		display: flex;
		align-items: center;
		justify-content: center;
	}
	.entry-info { flex: 1; display: flex; flex-direction: column; }
	.entry-title { font-size: 30rpx; color: #333; font-weight: 600; }
	.entry-desc { margin-top: 8rpx; font-size: 23rpx; color: #999; }
}

.overview-error {
	margin: 20rpx;
	padding: 50rpx 20rpx;
	background: #fff;
	border-radius: 20rpx;
	display: flex;
	align-items: center;
	justify-content: center;
	gap: 12rpx;
	color: #7c8797;
	font-size: 26rpx;
}
</style>
