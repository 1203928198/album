<template>
	<view class="camera-page">
		<!-- 开发者工具占位（无图） -->
		<view v-if="isDevTools" class="camera-placeholder">
			<view class="placeholder-tip">请在真机上体验摄像头功能</view>
		</view>
		
		<!-- 真机摄像头组件 -->
		<camera v-else device-position="back" flash="off" @error="error" class="camera-view">
			<!-- 全屏覆盖层（核心：absolute定位保证真机不偏移） -->
			<cover-view class="fullscreen-overlay">
				<!-- 顶部关闭按钮（纯CSS，无图） -->
				<cover-view class="close-btn" @click="goBack">
					<cover-view class="close-icon">×</cover-view>
				</cover-view>


				<!-- 底部快门按钮（纯CSS） -->
				<cover-view class="shutter-container" @click="capture">
					<cover-view class="shutter-outer">
						<cover-view class="shutter-inner"></cover-view>
					</cover-view>
				</cover-view>
			</cover-view>
		</camera>
	</view>
</template>

<script>
	export default {
		data() {
			return {
				isDevTools: false,
				isCapturing: false,
				ctx: null,
				eventChannel: null
			};
		},
		onLoad() {
			// 识别环境+初始化摄像头
			const systemInfo = uni.getSystemInfoSync();
			this.isDevTools = systemInfo.platform === 'devtools';
			try {
				this.eventChannel = this.getOpenerEventChannel ? this.getOpenerEventChannel() : null;
			} catch (e) {
				this.eventChannel = null;
			}
			if (!this.isDevTools) {
				setTimeout(() => {
					this.ctx = uni.createCameraContext();
				}, 200);
			}
		},
		methods: {
			goBack() {
				uni.navigateBack();
			},
			error(e) {
				console.error('相机错误:', e.detail);
				uni.showModal({
					title: '提示',
					content: '请开启相机权限后重试',
					showCancel: false
				});
			},
			capture() {
				if (this.isCapturing || this.isDevTools) return;
				this.isCapturing = true;
				this.ctx.takePhoto({
					quality: 'high',
					success: (res) => {
						if (this.eventChannel && this.eventChannel.emit) {
							this.eventChannel.emit('cameraImage', res.tempImagePath);
						} else {
							uni.$emit('cameraImage', res.tempImagePath);
						}
						uni.navigateBack();
					},
					fail: () => {
						uni.showToast({ title: '拍照失败', icon: 'none' });
					},
					complete: () => {
						this.isCapturing = false;
					}
				});
			}
		}
	}
</script>

<style lang="scss" scoped>
// 页面基础样式
.camera-page {
	width: 100vw;
	height: 100vh;
	background: #000;
	overflow: hidden;
}

// 开发者工具占位（无图）
.camera-placeholder {
	width: 100%;
	height: 100%;
	display: flex;
	justify-content: center;
	align-items: center;
	background: #222;
	.placeholder-tip {
		color: #999;
		font-size: 28rpx;
	}
}

// 摄像头组件全屏
.camera-view {
	width: 100%;
	height: 100%;
}

// 全屏覆盖层（真机定位核心）
.fullscreen-overlay {
	position: absolute;
	top: 0;
	left: 0;
	width: 100%;
	height: 100%;
	z-index: 10;
}

// 关闭按钮（纯CSS，无图）
.close-btn {
	position: absolute;
	top: var(--status-bar-height);
	left: 30rpx;
	width: 80rpx;
	height: 80rpx;
	display: flex;
	align-items: center;
	justify-content: center;
	z-index: 20;
	.close-icon {
		width: 48rpx;
		height: 48rpx;
		color: #fff;
		font-size: 48rpx;
		line-height: 48rpx;
		text-align: center;
		// 取消点击高亮
		-webkit-tap-highlight-color: transparent;
	}
}

// 取景框容器（适配所有真机尺寸）
.frame-container {
	position: absolute;
	top: 20vh; // 垂直居中偏上，适配所有屏幕
	left: 50%;
	transform: translateX(-50%);
	width: 80vw; // 宽度占屏幕80%，比例固定
	height: 40vh; // 高度占屏幕40%，比例固定
	z-index: 5;
}

// 角标基础样式（纯CSS拼接圆角）
.corner {
	position: absolute;
	width: 60rpx;
	height: 60rpx;
	// 边框基础样式
	border: 8rpx solid #fff;
	border-radius: 0; // 关闭默认圆角，避免真机兼容问题
	background: transparent;
	
	// 圆角小方块（核心：拼接出圆润角落）
	.corner-round {
		position: absolute;
		width: 20rpx;
		height: 20rpx;
		background: #fff;
	}
}

// 左上圆角
.top-left {
	top: 0;
	left: 0;
	// 只保留左上边框
	border-right: none;
	border-bottom: none;
	.corner-round {
		bottom: -8rpx;
		right: -8rpx;
		border-radius: 0 0 20rpx 0; // 右下圆角，拼接出左上圆润角
	}
}

// 右上圆角
.top-right {
	top: 0;
	right: 0;
	// 只保留右上边框
	border-left: none;
	border-bottom: none;
	.corner-round {
		bottom: -8rpx;
		left: -8rpx;
		border-radius: 0 0 0 20rpx; // 左下圆角，拼接出右上圆润角
	}
}

// 左下圆角
.bottom-left {
	bottom: 0;
	left: 0;
	// 只保留左下边框
	border-right: none;
	border-top: none;
	.corner-round {
		top: -8rpx;
		right: -8rpx;
		border-radius: 0 20rpx 0 0; // 右上圆角，拼接出左下圆润角
	}
}

// 右下圆角
.bottom-right {
	bottom: 0;
	right: 0;
	// 只保留右下边框
	border-left: none;
	border-top: none;
	.corner-round {
		top: -8rpx;
		left: -8rpx;
		border-radius: 20rpx 0 0 0; // 左上圆角，拼接出右下圆润角
	}
}

// 提示文字（真机适配）
.tip-text {
	position: absolute;
	top: 65vh;
	left: 50%;
	transform: translateX(-50%);
	padding: 12rpx 36rpx;
	background: rgba(0,0,0,0.6);
	color: rgba(255,255,255,0.9);
	font-size: 28rpx;
	border-radius: 30rpx;
	text-shadow: 0 2rpx 4rpx rgba(0,0,0,0.3);
	z-index: 5;
}

// 快门按钮（纯CSS，无图）
.shutter-container {
	position: absolute;
	bottom: 120rpx;
	left: 50%;
	transform: translateX(-50%);
	z-index: 10;
}
.shutter-outer {
	width: 160rpx;
	height: 160rpx;
	border: 8rpx solid rgba(255,255,255,0.9);
	border-radius: 50%;
	display: flex;
	align-items: center;
	justify-content: center;
	-webkit-tap-highlight-color: transparent;
}
.shutter-inner {
	width: 120rpx;
	height: 120rpx;
	background: #ff6b00;
	border-radius: 50%;
	transition: all 0.1s;
	// 按压反馈
	&:active {
		transform: scale(0.95);
		background: #e85e00;
	}
}
</style>
