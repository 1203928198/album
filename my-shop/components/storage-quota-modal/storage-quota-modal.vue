<template>
	<u-popup v-model="show" mode="center" border-radius="20" :closeable="true" @close="close">
		<view class="quota-modal">
			<view class="modal-header">
				<image class="warning-icon" src="/static/icons/storage-warning.png" mode="aspectFit"></image>
				<text class="title">存储空间不足</text>
			</view>

			<view class="modal-content">
				<view class="usage-info">
					<view class="usage-text">当前已使用 {{ usedDisplay }}</view>
					<view class="usage-text">总空间 {{ totalDisplay }}</view>
				</view>
				<view class="progress-bar">
					<view class="progress-fill" :style="{ width: usagePercent + '%' }"></view>
				</view>
				<view class="tips">
					<text>您的云空间已满，无法继续上传图片</text>
				</view>
			</view>

			<view class="modal-actions">
				<view class="action-btn cleanup" @click="goCleanup">
					<u-icon name="trash" size="32" color="#667eea"></u-icon>
					<text>清理空间</text>
				</view>
				<view class="action-btn upgrade" @click="goUpgrade">
					<u-icon name="star" size="32" color="#ff9500"></u-icon>
					<text>升级套餐</text>
				</view>
			</view>
		</view>
	</u-popup>
</template>

<script>
export default {
	name: 'StorageQuotaModal',
	props: {
		value: {
			type: Boolean,
			default: false
		},
		usedBytes: {
			type: Number,
			default: 0
		},
		totalBytes: {
			type: Number,
			default: 0
		}
	},
	data() {
		return {
			show: false
		}
	},
	computed: {
		usedDisplay() {
			return this.formatBytes(this.usedBytes)
		},
		totalDisplay() {
			return this.formatBytes(this.totalBytes)
		},
		usagePercent() {
			if (!this.totalBytes || this.totalBytes === 0) return 100
			return Math.min((this.usedBytes / this.totalBytes) * 100, 100)
		}
	},
	watch: {
		value: {
			immediate: true,
			handler(val) {
				this.show = val
			}
		},
		show(val) {
			this.$emit('input', val)
		}
	},
	methods: {
		formatBytes(bytes) {
			if (!bytes || bytes === 0) return '0B'
			const units = ['B', 'KB', 'MB', 'GB', 'TB']
			let unitIndex = 0
			let size = bytes
			while (size >= 1024 && unitIndex < units.length - 1) {
				size /= 1024
				unitIndex++
			}
			return size.toFixed(size === Math.floor(size) ? 0 : 2) + units[unitIndex]
		},

		close() {
			this.show = false
		},

		goCleanup() {
			this.close()
			uni.navigateTo({
				url: '/subpages/storage/cleanup'
			})
		},

		goUpgrade() {
			this.close()
			uni.navigateTo({
				url: '/subpages/storage/buy-storage'
			})
		}
	}
}
</script>

<style lang="scss" scoped>
.quota-modal {
	width: 600rpx;
	padding: 40rpx;
	background: #fff;

	.modal-header {
		display: flex;
		flex-direction: column;
		align-items: center;
		margin-bottom: 30rpx;

		.warning-icon {
			width: 100rpx;
			height: 100rpx;
			margin-bottom: 20rpx;
		}

		.title {
			font-size: 36rpx;
			font-weight: bold;
			color: #333;
		}
	}

	.modal-content {
		.usage-info {
			display: flex;
			justify-content: space-between;
			margin-bottom: 16rpx;

			.usage-text {
				font-size: 26rpx;
				color: #666;
			}
		}

		.progress-bar {
			height: 16rpx;
			background: #f0f0f0;
			border-radius: 8rpx;
			overflow: hidden;

			.progress-fill {
				height: 100%;
				background: linear-gradient(90deg, #ff6b6b, #ff3b30);
				border-radius: 8rpx;
				transition: width 0.3s ease;
			}
		}

		.tips {
			margin-top: 24rpx;
			text-align: center;

			text {
				font-size: 28rpx;
				color: #999;
			}
		}
	}

	.modal-actions {
		display: flex;
		gap: 24rpx;
		margin-top: 40rpx;

		.action-btn {
			flex: 1;
			display: flex;
			flex-direction: column;
			align-items: center;
			padding: 24rpx;
			border-radius: 16rpx;
			background: #f5f5f5;

			text {
				margin-top: 12rpx;
				font-size: 28rpx;
				color: #333;
			}

			&.cleanup {
				background: #f0f4ff;
			}

			&.upgrade {
				background: #fff8f0;
			}
		}
	}
}
</style>
