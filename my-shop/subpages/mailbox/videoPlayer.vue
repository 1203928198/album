<template>
	<view class="video-player-page">
		<view class="video-header" :style="{ paddingTop: statusBarHeight + 'px' }">
			<view class="video-back" @click="goBack">
				<u-icon name="arrow-left" size="36"></u-icon>
			</view>
		</view>
		<video
			:src="videoUrl"
			class="fullscreen-video"
			controls
			autoplay
			:poster="posterUrl"
			object-fit="contain"
			@ended="goBack"
			@error="onVideoError"
		></video>
	</view>
</template>

<script>
export default {
	data() {
		return {
			videoUrl: '',
			posterUrl: '',
			statusBarHeight: 0
		}
	},
	onLoad(options) {
		this.videoUrl = decodeURIComponent(options.url || '');
		this.posterUrl = decodeURIComponent(options.poster || '');
		this.statusBarHeight = uni.getSystemInfoSync().statusBarHeight || 0;
	},
	methods: {
		goBack() {
			uni.navigateBack();
		},
		onVideoError(e) {
			uni.showToast({ title: '视频加载失败', icon: 'none' });
			setTimeout(() => { uni.navigateBack(); }, 1500);
		}
	}
}
</script>

<style scoped>
.video-player-page {
	position: fixed;
	top: 0; left: 0; right: 0; bottom: 0;
	background: #000;
	z-index: 9999;
}

.video-header {
	position: absolute;
	top: 0; left: 0; right: 0;
	z-index: 10;
	padding: 20rpx 30rpx;
}

.video-back {
	width: 60rpx;
	height: 60rpx;
	display: flex;
	align-items: center;
	justify-content: center;
	background: rgba(0, 0, 0, 0.4);
	border-radius: 50%;
}

.fullscreen-video {
	position: absolute;
	top: 0; left: 0;
	width: 100%;
	height: 100%;
}
</style>
