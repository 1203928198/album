<template>
	<view class="page">
		<view class="custom-navbar" :style="{ paddingTop: statusBarHeight + 'px' }">
			<view class="navbar-row">
				<view class="nav-left" @click="goBack">
					<u-icon name="arrow-left" color="#1a1a1a" size="36"></u-icon>
				</view>
				<view class="nav-title">视频</view>
				<view class="nav-right"></view>
			</view>
		</view>

		<scroll-view scroll-y class="content">
			<view class="preview-section">
				<view class="video-preview-card">
					<video
						v-if="videoPath"
						class="video-player"
						:src="displayVideoUrl"
						controls
						show-center-play-btn
						show-play-btn
						object-fit="cover"
					></video>
					<view v-else class="video-placeholder" @click="chooseVideo">
						<view class="video-placeholder-icon"></view>
						<text class="video-placeholder-text">点击上传视频</text>
					</view>
				</view>
			</view>

			<view class="cell" @click="showTitleInput = true">
				<text class="cell-label">模块标题</text>
				<view class="cell-right">
					<text class="cell-value">{{ moduleTitle || '可不填' }}</text>
					<u-icon name="arrow-right" color="#c6c6c6" size="24"></u-icon>
				</view>
			</view>

			<u-popup v-model="showTitleInput" mode="bottom" border-radius="24" :mask-close-able="true">
				<view class="title-input-popup">
					<view class="title-input-header">
						<text class="title-input-cancel" @click="showTitleInput = false">取消</text>
						<text class="title-input-title">模块标题</text>
						<text class="title-input-confirm" @click="confirmTitle">确定</text>
					</view>
					<view class="title-input-body">
						<input
							v-model="tempTitle"
							class="title-input-field"
							placeholder="请输入模块标题"
							maxlength="20"
						/>
					</view>
				</view>
			</u-popup>

			<view class="cell" @click="showPrivacyPicker = true">
				<text class="cell-label">谁可以看</text>
				<view class="cell-right">
					<text class="cell-value">{{ privacyLabel }}</text>
					<u-icon name="arrow-right" color="#c6c6c6" size="24"></u-icon>
				</view>
			</view>

			<view v-if="showPrivacyPicker" class="picker-mask" @click="showPrivacyPicker = false"></view>
			<view v-if="showPrivacyPicker" class="privacy-popup show">
				<view class="privacy-item" @click="selectPrivacy('public')">
					<view class="radio" :class="{ active: privacyType === 'public' }">
						<view v-if="privacyType === 'public'" class="radio-inner"></view>
					</view>
					<view class="privacy-info">
						<view class="privacy-title">
							<u-icon name="lock" :color="privacyType === 'public' ? '#43c16b' : '#666'" size="32"></u-icon>
							<text class="title-text">公开</text>
						</view>
						<text class="privacy-desc">所有粉丝可见</text>
					</view>
				</view>
				<view class="privacy-item" @click="selectPrivacy('private')">
					<view class="radio" :class="{ active: privacyType === 'private' }">
						<view v-if="privacyType === 'private'" class="radio-inner"></view>
					</view>
					<view class="privacy-info">
						<view class="privacy-title">
							<u-icon name="lock" :color="privacyType === 'private' ? '#43c16b' : '#666'" size="32"></u-icon>
							<text class="title-text">私密</text>
						</view>
						<text class="privacy-desc">仅自己可见</text>
					</view>
				</view>
				<view class="privacy-confirm" @click="confirmPrivacy">确定</view>
			</view>

			<view class="extra-block">
				<view class="extra-head">
					<text class="tip">视频内容</text>
				</view>

				<view class="video-upload-area" v-if="!videoPath" @click="chooseVideo">
					<u-icon name="plus" color="#42c36b" size="40"></u-icon>
					<text class="video-upload-text">选择视频</text>
				</view>

				<view class="video-item" v-else>
					<view class="video-item-info">
						<view class="video-item-thumb" @click="playVideo">
							<image v-if="videoThumbUrl" class="video-item-thumb-img" :src="videoThumbUrl" mode="aspectFill"></image>
							<view v-if="videoThumbUrl" class="video-item-thumb-mask"></view>
							<view class="video-play-icon"></view>
						</view>
						<view class="video-item-detail">
							<text class="video-item-name">{{ videoName || '未命名视频' }}</text>
							<text class="video-item-desc">{{ videoSizeText }}</text>
						</view>
					</view>
					<view class="video-item-actions">
						<view class="vi-btn vi-btn--text" @click="chooseVideo">
							<text class="vi-btn-text">编辑</text>
						</view>
						<view class="vi-btn" @click="removeVideo">
							<u-icon name="trash" color="#bbb" size="30"></u-icon>
						</view>
					</view>
				</view>
			</view>

			<view class="bottom-space"></view>
		</scroll-view>

		<view class="footer">
			<view class="done-btn" :class="{ disabled: !doneEnabled }" @click="finish">完成</view>
			<view class="safe-area"></view>
		</view>
	</view>
</template>

<script>
import { uploadUrl } from '@/utils/BaseUrl';
import { normalizeImageUrl } from '@/utils/imageUrl.js';

export default {
	data() {
		return {
			statusBarHeight: 0,
			moduleTitle: '',
			privacyType: 'public',
			showTitleInput: false,
			tempTitle: '',
			showPrivacyPicker: false,
			videoPath: '',
			videoName: '',
			videoSize: 0,
			videoDuration: 0,
		};
	},
	computed: {
		privacyLabel() {
			return this.privacyType === 'public' ? '公开：所有粉丝可见' : '私密：仅自己可见';
		},
		doneEnabled() {
			return !!this.videoPath;
		},
		displayVideoUrl() {
			if (!this.videoPath) return '';
			if (/^https?:\/\//i.test(this.videoPath)) return this.videoPath;
			return normalizeImageUrl(this.videoPath, uploadUrl);
		},
		videoSizeText() {
			if (!this.videoSize) return '';
			const mb = this.videoSize / 1024 / 1024;
			if (mb >= 1) {
				return mb.toFixed(1) + 'MB';
			}
			return (this.videoSize / 1024).toFixed(0) + 'KB';
		},
		// 视频缩略图：取首帧封面（对齐 showcaseEditor/ShopDecorateView 的 poster 表现）
		videoThumbUrl() {
			if (!this.videoPath) return '';
			return this.toDisplayImageUrl(this.videoPath, 240);
		},
	},
		onLoad(options) {
		const sys = uni.getSystemInfoSync();
		this.statusBarHeight = sys.statusBarHeight || 0;

		const eventChannel = this.getOpenerEventChannel();
		eventChannel.on('acceptDataFromOpenerPage', (data) => {
			console.log('acceptDataFromOpenerPage', data);

			this.moduleTitle = data.moduleTitle || '';
			this.privacyType = data.privacyType || 'public';

			if (data.videoUrl) {
				this.videoPath = data.videoUrl;
			}
			if (data.videoName) {
				this.videoName = data.videoName;
			}
			if (data.videoSize) {
				this.videoSize = data.videoSize;
			}
		});
	},
	methods: {
		/**
		 * 视频地址转首帧封面：
		 * 1. 本地服务器文件（含 /api/files/）：后缀替换为 .jpeg（服务端视频抽帧同路径 jpg）
		 * 2. 其它（远程/OSS）：追加阿里云视频截帧参数
		 */
		toDisplayImageUrl(url, snapshotWidth = 200) {
			const raw = normalizeImageUrl(url, uploadUrl);
			if (!raw) return '';
			const cleanUrl = String(raw).split('?')[0].toLowerCase();
			const isVideo = cleanUrl.endsWith('.mp4') || cleanUrl.endsWith('.mov') || cleanUrl.endsWith('.avi') || cleanUrl.endsWith('.m3u8');
			if (!isVideo) return raw;
			if (raw.includes('/api/files/') || raw.includes('/api/uploads/')) {
				return raw.replace(/\.(mp4|mov|m4v|avi|mkv|webm)$/i, '.jpeg');
			}
			// 截帧提速：m_fast 取就近关键帧，w 限定输出宽度、h_0 等比缩放
			return raw + '?x-oss-process=video/snapshot,t_1000,f_jpg,w_' + snapshotWidth + ',h_0,m_fast';
		},
		goBack() {
			uni.navigateBack();
		},
		selectPrivacy(type) {
			this.privacyType = type;
		},
		confirmPrivacy() {
			this.showPrivacyPicker = false;
		},
		confirmTitle() {
			this.moduleTitle = this.tempTitle;
			this.showTitleInput = false;
		},
		chooseVideo() {
			uni.chooseVideo({
				sourceType: ['album', 'camera'],
				maxDuration: 60,
				compressed: true,
				success: async (res) => {
					console.log('chooseVideo success', res);
					this.videoName = res.tempFilePath ? res.tempFilePath.split('/').pop() : '';
					this.videoSize = res.size || 0;
					this.videoDuration = res.duration || 0;

					uni.showLoading({ title: '上传中...' });
					try {
						const uploaded = await this.uploadVideoFile(res.tempFilePath);
						uni.hideLoading();
						if (uploaded) {
							this.videoPath = uploaded.filePath;
						}
					} catch (e) {
						uni.hideLoading();
						uni.showToast({ title: '上传失败', icon: 'none' });
					}
				},
				fail: (err) => {
					console.log('chooseVideo fail', err);
				},
			});
		},
		/** 点击缩略图：用 uni.previewMedia 播放视频（对齐 showcaseEditor），首帧封面作 poster */
		playVideo() {
			const url = this.displayVideoUrl;
			if (!url) return;
			uni.previewMedia({
				sources: [{ url, type: 'video', poster: this.videoThumbUrl || '' }],
				current: 0,
				fail: () => {
					uni.showToast({ title: '视频播放失败', icon: 'none' });
				},
			});
		},
		removeVideo() {
			uni.showModal({
				title: '确认删除',
				content: '确定要删除当前视频吗？',
				success: (res) => {
					if (res.confirm) {
						this.videoPath = '';
						this.videoName = '';
						this.videoSize = 0;
						this.videoDuration = 0;
					}
				},
			});
		},
		async uploadVideoFile(filePath) {
			try {
				const result = await this.$image.upload('/local-file/upload/dto', filePath, {
					path: 'videos/shop',
					sourceType: 2,
				});
				if (result && result.data && result.data.filePath) {
					return { filePath: result.data.filePath, docId: result.data.docId };
				}
				uni.showToast({
					title: (result && result.message) || '上传失败',
					icon: 'none',
				});
				return null;
			} catch (e) {
				console.error('[videoEditor] uploadVideoFile', e);
				uni.showToast({
					title: '上传失败',
					icon: 'none',
				});
				return null;
			}
		},
		finish() {
			if (!this.doneEnabled) {
				uni.showToast({ title: '请先上传视频', icon: 'none' });
				return;
			}

			const payload = {
			videoConfig: {
				style: 'default',
					moduleTitle: this.moduleTitle,
					privacyType: this.privacyType,
					videoUrl: this.videoPath,
					videoName: this.videoName,
					videoSize: this.videoSize,
				},
			};

			const channel = this.getOpenerEventChannel && this.getOpenerEventChannel();
			if (channel) {
				try {
					channel.emit('videoEditorDone', payload);
				} catch (e) {}
			}
			setTimeout(() => {
				uni.navigateBack();
			}, 50);
		},
	},
};
</script>

<style scoped lang="scss">
.page { height: 100vh; display: flex; flex-direction: column; background: #f8f8f8; }
.custom-navbar { background: #fff; border-bottom: 1rpx solid #eee; }
.navbar-row { height: 88rpx; display: flex; align-items: center; justify-content: space-between; padding: 0 24rpx; }
.nav-left, .nav-right { width: 80rpx; }
.nav-title { flex: 1; text-align: center; font-size: 34rpx; font-weight: 600; color: #1a1a1a; }
.content { flex: 1; height: 0; padding: 18rpx 20rpx 0; box-sizing: border-box; }

.preview-section { margin-bottom: 24rpx; }
.video-preview-card {
	margin: 0 auto;
	width: 100%;
	height: 420rpx;
	border-radius: 14rpx;
	background: #000;
	overflow: hidden;
	display: flex;
	align-items: center;
	justify-content: center;
}
.video-player { width: 100%; height: 100%; }
.video-placeholder {
	width: 100%;
	height: 100%;
	display: flex;
	flex-direction: column;
	align-items: center;
	justify-content: center;
	background: linear-gradient(135deg, #333 0%, #1a1a1a 100%);
	gap: 16rpx;
}
.video-placeholder-icon {
	width: 0;
	height: 0;
	border-left: 16rpx solid rgba(255,255,255,0.85);
	border-top: 12rpx solid transparent;
	border-bottom: 12rpx solid transparent;
	margin-left: 6rpx;
}
.video-placeholder-text { font-size: 26rpx; color: rgba(255,255,255,0.6); }
.video-name {
	text-align: center;
	font-size: 26rpx;
	color: #666;
	margin-top: 14rpx;
	overflow: hidden;
	text-overflow: ellipsis;
	white-space: nowrap;
}

.cell { background: #fff; border-radius: 14rpx; margin-bottom: 16rpx; min-height: 90rpx; padding: 0 24rpx; display: flex; align-items: center; justify-content: space-between; }
.cell-label { font-size: 40rpx; color: #222; }
.cell-right { display: flex; align-items: center; gap: 10rpx; }
.cell-value { font-size: 40rpx; color: #333; font-weight: 400; }

.extra-block { margin-top: 16rpx; }
.extra-head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 12rpx; }
.tip { font-size: 24rpx; color: #d7ddda; }

.video-upload-area {
	height: 200rpx;
	border: 2rpx dashed #42c36b;
	border-radius: 12rpx;
	display: flex;
	flex-direction: column;
	align-items: center;
	justify-content: center;
	gap: 14rpx;
	background: #fafffb;
}
.video-upload-text { font-size: 28rpx; color: #42c36b; }

.video-item {
	background: #fff;
	border-radius: 12rpx;
	padding: 20rpx;
	display: flex;
	align-items: center;
	justify-content: space-between;
}
.video-item-info {
	display: flex;
	align-items: center;
	gap: 20rpx;
	flex: 1;
	min-width: 0;
}
.video-item-thumb {
	width: 120rpx;
	height: 120rpx;
	border-radius: 10rpx;
	background: linear-gradient(135deg, #333 0%, #1a1a1a 100%);
	display: flex;
	align-items: center;
	justify-content: center;
	flex-shrink: 0;
	position: relative;
	overflow: hidden;
}
.video-item-thumb-img {
	position: absolute;
	top: 0;
	left: 0;
	width: 100%;
	height: 100%;
}
.video-item-thumb-mask {
	position: absolute;
	top: 0;
	left: 0;
	width: 100%;
	height: 100%;
	background: rgba(0, 0, 0, 0.25);
}
.video-play-icon {
	position: relative;
	z-index: 2;
	width: 0;
	height: 0;
	border-left: 28rpx solid rgba(255,255,255,0.9);
	border-top: 18rpx solid transparent;
	border-bottom: 18rpx solid transparent;
	margin-left: 8rpx;
}
.video-item-detail {
	flex: 1;
	min-width: 0;
	display: flex;
	flex-direction: column;
	gap: 8rpx;
}
.video-item-name {
	font-size: 28rpx;
	color: #333;
	overflow: hidden;
	text-overflow: ellipsis;
	white-space: nowrap;
}
.video-item-desc { font-size: 24rpx; color: #999; }
.video-item-actions { display: flex; gap: 20rpx; flex-shrink: 0; }
.vi-btn {
	width: 60rpx;
	height: 60rpx;
	display: flex;
	align-items: center;
	justify-content: center;
}

.vi-btn--text {
	width: auto;
	padding: 0 10rpx;
}

.vi-btn-text {
	font-size: 28rpx;
	color: #42c36b;
}

.bottom-space { height: 30rpx; }
.footer { background: #fff; padding: 12rpx 18rpx 0; border-top: 1rpx solid #eee; }
.done-btn { height: 86rpx; border-radius: 43rpx; background: linear-gradient(135deg,#44c56d,#31ad55); color: #fff; font-size: 34rpx; font-weight: 600; display: flex; align-items: center; justify-content: center; }
.done-btn.disabled { background: #e2f6e9; color: #fff; }
.safe-area { height: env(safe-area-inset-bottom); }

.title-input-popup { padding-bottom: env(safe-area-inset-bottom); }
.title-input-header { display: flex; align-items: center; justify-content: space-between; padding: 24rpx 32rpx; border-bottom: 1rpx solid #f0f0f0; }
.title-input-cancel { font-size: 30rpx; color: #999; }
.title-input-title { font-size: 32rpx; color: #333; font-weight: 600; }
.title-input-confirm { font-size: 30rpx; color: #42c36b; }
.title-input-body { padding: 32rpx; }
.title-input-field { width: 100%; height: 80rpx; background: #f5f5f5; border-radius: 12rpx; padding: 0 24rpx; font-size: 32rpx; color: #333; box-sizing: border-box; }

.picker-mask { position: fixed; left: 0; top: 0; right: 0; bottom: 0; background: rgba(0,0,0,0.45); z-index: 100; }
.privacy-popup { position: fixed; bottom: 0; left: 0; right: 0; background: #fff; border-radius: 24rpx 24rpx 0 0; padding: 32rpx; padding-bottom: calc(32rpx + env(safe-area-inset-bottom)); z-index: 101; }
.privacy-item { display: flex; align-items: center; gap: 24rpx; padding: 24rpx 0; }
.privacy-item:first-child { border-bottom: 1rpx solid #f1f1f1; }
.radio { width: 44rpx; height: 44rpx; border: 3rpx solid #ddd; border-radius: 50%; display: flex; align-items: center; justify-content: center; flex-shrink: 0; }
.radio.active { border-color: #43c16b; }
.radio-inner { width: 24rpx; height: 24rpx; background: #43c16b; border-radius: 50%; }
.privacy-info { flex: 1; }
.privacy-title { display: flex; align-items: center; gap: 12rpx; margin-bottom: 8rpx; }
.title-text { font-size: 36rpx; color: #333; font-weight: 500; }
.privacy-desc { font-size: 28rpx; color: #999; }
.privacy-confirm { height: 96rpx; background: #43c16b; border-radius: 48rpx; display: flex; align-items: center; justify-content: center; font-size: 36rpx; color: #fff; font-weight: 500; margin-top: 16rpx; }
</style>