<template>
	<u-popup v-model="visible" mode="center" border-radius="24" width="600" :mask-close-able="false">
		<view class="guide-popup-content">
			<view class="guide-title">{{ title }}</view>
			<view class="guide-steps">
				<view v-for="(step, idx) in steps" :key="idx" class="step-item">
					<u-icon name="checkmark" color="#2EB451" size="36"></u-icon>
					<text>{{ step }}</text>
				</view>
			</view>

			<view class="guide-preview-area">
				<view class="guide-placeholder-box">
					<view class="guide-row">
						<view class="guide-avatar"></view>
						<view class="guide-right">
							<view class="guide-name"></view>
							<view class="guide-paste-tip">
								<text>长按粘贴</text>
								<u-icon name="arrow-down-fill" size="20"></u-icon>
							</view>
							<view class="guide-text-line"></view>
							<view class="guide-text-line short"></view>
							<view class="guide-imgs">
								<view class="guide-img"></view>
								<view class="guide-img"></view>
								<view class="guide-img"></view>
							</view>
						</view>
					</view>
					<view class="guide-hand">👆</view>
				</view>
			</view>

			<view class="guide-actions">
				<view class="guide-btn secondary" @click="handleDontShowAgain">不再显示</view>
				<view v-if="showPostBtn" class="guide-btn primary" :class="{ disabled: posting }" @click="handlePostClick">
					<text v-if="posting">保存中...</text>
					<text v-else>{{ postBtnText }}</text>
				</view>
				<view v-else class="guide-btn primary" @click="close">我知道了</view>
			</view>
		</view>
	</u-popup>
</template>

<script>
	const DONT_SHOW_AGAIN_KEY = 'share_guide_dont_show_again';

	/**
	 * 分享引导弹窗
	 * 用于 H5 / 小程序等不支持 uni.share 的场景，提示用户手动复制文案并保存图片后到朋友圈发布
	 */
	export default {
		name: 'ShareGuidePopup',
		props: {
			value: {
				type: Boolean,
				default: false
			},
			title: {
				type: String,
				default: '去朋友圈分享'
			},
			steps: {
				type: Array,
				default: () => ['文字已自动复制', '图片已批量下载']
			},
			showPostBtn: {
				type: Boolean,
				default: false
			},
			postBtnText: {
				type: String,
				default: '发朋友圈'
			},
			posting: {
				type: Boolean,
				default: false
			}
		},
		data() {
			return {
				visible: false
			};
		},
		watch: {
			value(val) {
				this.visible = val;
			},
			visible(val) {
				this.$emit('input', val);
				if (!val) {
					this.$emit('close');
				}
			}
		},
		methods: {
			open() {
				this.visible = true;
			},
			close() {
				this.visible = false;
			},
			handlePostClick() {
				if (this.posting) return;
				this.$emit('post-click');
			},
			handleDontShowAgain() {
				try {
					uni.setStorageSync(DONT_SHOW_AGAIN_KEY, true);
				} catch (e) {}
				this.$emit('dont-show-again');
				this.close();
			}
		}
	};
</script>

<style scoped lang="scss">
	.guide-popup-content {
		padding: 40rpx 50rpx 50rpx;
		background-color: #fff;
		border-radius: 24rpx;
		width: 600rpx;
		display: flex;
		flex-direction: column;
		align-items: center;
	}

	.guide-title {
		font-size: 34rpx;
		font-weight: bold;
		color: #333;
		margin-bottom: 40rpx;
	}

	.guide-steps {
		width: 100%;
		margin-bottom: 40rpx;
	}

	.step-item {
		display: flex;
		align-items: center;
		gap: 20rpx;
		margin-bottom: 20rpx;

		text {
			font-size: 30rpx;
			color: #333;
		}
	}

	.guide-preview-area {
		width: 100%;
		margin-bottom: 50rpx;
	}

	.guide-placeholder-box {
		width: 100%;
		height: 360rpx;
		background-color: #f5f5f5;
		border-radius: 12rpx;
		padding: 20rpx;
		position: relative;
		overflow: hidden;
	}

	.guide-row {
		display: flex;
		gap: 20rpx;
	}

	.guide-avatar {
		width: 80rpx;
		height: 80rpx;
		background-color: #e0e0e0;
		border-radius: 8rpx;
	}

	.guide-right {
		flex: 1;
	}

	.guide-name {
		width: 120rpx;
		height: 30rpx;
		background-color: #e0e0e0;
		margin-bottom: 20rpx;
		border-radius: 4rpx;
	}

	.guide-paste-tip {
		background-color: #333;
		color: #fff;
		font-size: 24rpx;
		padding: 10rpx 20rpx;
		border-radius: 8rpx;
		display: inline-flex;
		align-items: center;
		gap: 10rpx;
		margin-bottom: 20rpx;
		position: relative;

		&::after {
			content: '';
			position: absolute;
			left: 20rpx;
			bottom: -8rpx;
			width: 0;
			height: 0;
			border-left: 10rpx solid transparent;
			border-right: 10rpx solid transparent;
			border-top: 10rpx solid #333;
		}
	}

	.guide-text-line {
		width: 100%;
		height: 24rpx;
		background-color: #e0e0e0;
		margin-bottom: 12rpx;
		border-radius: 4rpx;

		&.short {
			width: 60%;
		}
	}

	.guide-imgs {
		display: flex;
		gap: 10rpx;
		margin-top: 20rpx;
	}

	.guide-img {
		width: 100rpx;
		height: 100rpx;
		background-color: #e0e0e0;
	}

	.guide-hand {
		position: absolute;
		right: 100rpx;
		bottom: 80rpx;
		font-size: 60rpx;
		animation: finger-tap 1.5s infinite;
	}

	@keyframes finger-tap {
		0% {
			transform: translateY(0);
		}

		50% {
			transform: translateY(-10rpx);
		}

		100% {
			transform: translateY(0);
		}
	}

	.guide-actions {
		width: 100%;
		display: flex;
		justify-content: space-between;
		gap: 30rpx;
	}

	.guide-btn {
		flex: 1;
		height: 80rpx;
		display: flex;
		align-items: center;
		justify-content: center;
		border-radius: 40rpx;
		font-size: 28rpx;

		&.secondary {
			background-color: #f5f5f5;
			color: #999;
		}

		&.primary {
			background-color: #3576f5;
			color: #fff;

			&.disabled {
				opacity: 0.6;
			}
		}
	}
</style>
