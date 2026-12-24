<template>
	<u-popup
		v-model="show"
		mode="center"
		:mask-close-able="false"
		border-radius="20"
		width="90%">
		<view class="image-preview-container">
			<!-- 标题栏 -->
			<view class="header">
				<text class="title">图片预览</text>
				<view class="close-btn" @click="handleCancel">
					<u-icon name="close" size="40" color="#333"></u-icon>
				</view>
			</view>

			<!-- 图片预览区 -->
			<view class="preview-area">
				<image
					v-if="imageUrl"
					:src="imageUrl"
					mode="aspectFit"
					class="preview-image"
					@error="handleImageError">
				</image>
				<view v-else class="no-image">
					<u-icon name="photo" size="100" color="#ccc"></u-icon>
					<text>加载失败</text>
				</view>
			</view>

			<!-- 图片信息 -->
			<view class="image-info">
				<text v-if="imageSize" class="info-text">大小: {{ formatSize(imageSize) }}</text>
			</view>

			<!-- 操作按钮 -->
			<view class="action-buttons">
				<view class="btn btn-cancel" @click="handleReselect">
					<u-icon name="reload" size="32" color="#666"></u-icon>
					<text>重新选择</text>
				</view>
				<view class="btn btn-confirm" @click="handleConfirm">
					<u-icon name="checkmark" size="32" color="#fff"></u-icon>
					<text>确认发送</text>
				</view>
			</view>
		</view>
	</u-popup>
</template>

<script>
/**
 * 图片预览组件
 * 用于聊天发送图片前的预览和确认
 *
 * @author Claude - P0 #16修复
 * @date 2025-12-11
 */
export default {
	name: 'ImagePreview',
	data() {
		return {
			show: false,
			imageUrl: '',
			imageSize: 0,
			resolveCallback: null,
			rejectCallback: null
		};
	},
	methods: {
		/**
		 * 打开预览对话框
		 * @param {String} imagePath - 图片临时路径
		 * @returns {Promise} 返回用户操作结果
		 */
		open(imagePath) {
			return new Promise((resolve, reject) => {
				this.imageUrl = imagePath;
				this.imageSize = 0;
				this.resolveCallback = resolve;
				this.rejectCallback = reject;
				this.show = true;

				// 获取图片信息
				this.getImageInfo(imagePath);
			});
		},

		/**
		 * 获取图片信息
		 */
		getImageInfo(path) {
			uni.getImageInfo({
				src: path,
				success: (res) => {
					console.log('[图片预览] 图片信息:', res);
					// 估算文件大小（宽度 * 高度 * 4字节，粗略估算）
					this.imageSize = res.width * res.height * 4;
				},
				fail: (err) => {
					console.error('[图片预览] 获取图片信息失败:', err);
				}
			});
		},

		/**
		 * 确认发送
		 */
		handleConfirm() {
			this.show = false;
			if (this.resolveCallback) {
				this.resolveCallback({
					action: 'confirm',
					imageUrl: this.imageUrl
				});
			}
			this.cleanup();
		},

		/**
		 * 取消发送
		 */
		handleCancel() {
			this.show = false;
			if (this.rejectCallback) {
				this.rejectCallback({
					action: 'cancel'
				});
			}
			this.cleanup();
		},

		/**
		 * 重新选择
		 */
		handleReselect() {
			this.show = false;
			if (this.resolveCallback) {
				this.resolveCallback({
					action: 'reselect'
				});
			}
			this.cleanup();
		},

		/**
		 * 图片加载失败
		 */
		handleImageError(e) {
			console.error('[图片预览] 图片加载失败:', e);
			uni.showToast({
				title: '图片加载失败',
				icon: 'none'
			});
		},

		/**
		 * 格式化文件大小
		 */
		formatSize(bytes) {
			if (!bytes || bytes === 0) return '未知';

			const units = ['B', 'KB', 'MB', 'GB'];
			let size = bytes;
			let unitIndex = 0;

			while (size >= 1024 && unitIndex < units.length - 1) {
				size /= 1024;
				unitIndex++;
			}

			return `${size.toFixed(2)} ${units[unitIndex]}`;
		},

		/**
		 * 清理回调
		 */
		cleanup() {
			this.resolveCallback = null;
			this.rejectCallback = null;
			this.imageUrl = '';
			this.imageSize = 0;
		}
	}
};
</script>

<style lang="scss" scoped>
.image-preview-container {
	background-color: #fff;
	border-radius: 20rpx;
	overflow: hidden;
}

.header {
	display: flex;
	justify-content: space-between;
	align-items: center;
	padding: 30rpx;
	border-bottom: 1rpx solid #eee;

	.title {
		font-size: 32rpx;
		font-weight: bold;
		color: #333;
	}

	.close-btn {
		padding: 10rpx;
	}
}

.preview-area {
	display: flex;
	justify-content: center;
	align-items: center;
	min-height: 600rpx;
	max-height: 800rpx;
	background-color: #f5f5f5;
	padding: 20rpx;

	.preview-image {
		width: 100%;
		max-height: 760rpx;
	}

	.no-image {
		display: flex;
		flex-direction: column;
		align-items: center;
		justify-content: center;
		color: #999;

		text {
			margin-top: 20rpx;
			font-size: 26rpx;
		}
	}
}

.image-info {
	padding: 20rpx 30rpx;
	background-color: #f9f9f9;
	border-top: 1rpx solid #eee;

	.info-text {
		font-size: 24rpx;
		color: #666;
	}
}

.action-buttons {
	display: flex;
	gap: 20rpx;
	padding: 30rpx;
	border-top: 1rpx solid #eee;

	.btn {
		flex: 1;
		display: flex;
		align-items: center;
		justify-content: center;
		gap: 10rpx;
		padding: 24rpx;
		border-radius: 12rpx;
		font-size: 28rpx;
		transition: all 0.3s;

		&.btn-cancel {
			background-color: #f5f5f5;
			color: #666;

			&:active {
				background-color: #e8e8e8;
			}
		}

		&.btn-confirm {
			background-color: #3475f5;
			color: #fff;

			&:active {
				background-color: #2563d4;
			}
		}
	}
}
</style>
