<template>
	<view style="position: relative;">
		<view style="display: flex;flex-direction: column;height: 100vh;width: 100vw;position: absolute;top: 0;">
			<!-- 顶部导航栏 -->
			<view class="nav-bar" :style="{'padding-top':statusBarHeight+'px'}">
				<view class="nav-content">
					<u-icon @click="goBack" style="position: absolute;left:30rpx" name="arrow-left" size="45"></u-icon>
					<view class="nav-title">我的共享二维码</view>
				</view>
			</view>

			<view class="scan-tip">
				<text>扫码关注我的云相册，随时获取最新图片</text>
			</view>

			<view class="qr-container">
				<!-- 新设计的卡片样式 -->
				<view class="qr-card">
					<view class="card-header">
						<image class="avatar"
							:src="userInfo.userAvatar ||'https://pic3.zhimg.com/80/v2-6afa72220d29f045c15217aa6b275808_720w.webp'"
							mode="aspectFill">
						</image>
						<view class="user-info">
							<text class="username">{{userInfo.nickname || '我的相册网址'}}</text>
							<text class="user-desc">{{userInfo.memo || '扫码进入我的相册网址'}}</text>
						</view>
					</view>

					<view class="qr-code-container">
						<image v-if="qrCodeUrl && !showError"
						       :src="qrCodeUrl"
						       class="qr-image"
						       mode="aspectFit"></image>
						<view class="error-container" v-else-if="showError">
							<u-icon name="close-circle" size="80" color="#e74c3c"></u-icon>
							<text class="error-title">小程序码生成失败</text>
							<text class="error-desc">{{errorMessage}}</text>
							<button class="retry-btn" @click="retryGenerate">重新生成</button>
						</view>
						<view v-else class="loading-container">
							<u-loading mode="circle" size="60"></u-loading>
							<text class="loading-text">生成中...</text>
						</view>
					</view>
					<view class="line"></view>
					<view class="benefits">
						<view class="benefit-item">
							<u-icon name="checkmark-circle" color="#49c168" size="18"></u-icon>
							<text>关注云相册免费一键转图</text>
						</view>
						<view class="benefit-item">
							<u-icon name="checkmark-circle" color="#49c168" size="18"></u-icon>
							<text>自动同步最新图片</text>
						</view>
						<view class="benefit-item">
							<u-icon name="checkmark-circle" color="#49c168" size="18"></u-icon>
							<text>批量分享更高效</text>
						</view>
					</view>
				</view>

				<view class="actions">
					<view class="action-btn save-btn" @click="saveQRCode">
						<u-icon name="photo-fill" color="#fff" size="24"></u-icon>
						<text>保存二维码</text>
					</view>
					<view class="action-btn share-btn" @click="handleShare">
						<u-icon name="share" color="#fff" size="24"></u-icon>
						<text>分享给好友</text>
					</view>
				</view>
			</view>
		</view>
	</view>
</template>

<script>
	import baseURL from '../../../utils/BaseUrl.js'

	export default {
		data() {
			return {
				qrCodeUrl: '',
				statusBarHeight: 0,
				userInfo: {},
				qrCodeGenerated: false,
				loading: false,
				showError: false,
				errorMessage: '',
				generateAttempts: 0
			}
		},
		onReady() {
			this.generateShopQrCode();
		},
		onLoad() {
			this.initNavBar();
			this.loadUserInfo();
		},
		methods: {
			// 加载用户信息
			loadUserInfo() {
				const localUserInfo = uni.getStorageSync('userInfo');
				if (localUserInfo) {
					this.userInfo = localUserInfo;
					this.updateUserAvatar();
				} else {
					this.fetchUserInfo();
				}
			},

			// 获取用户信息
			fetchUserInfo() {
				this.$get('/commAuth/info', {}, {
						showLoading: false
					})
					.then(data => {
						if (data?.commUser) {
							this.userInfo = data.commUser;
							this.updateUserAvatar();
						}
					})
					.catch(err => {
						console.error('获取用户信息失败', err);
					});
			},

			// 更新用户头像URL
			updateUserAvatar() {
				if (this.userInfo?.avatarName) {
					this.userInfo.userAvatar = `${baseURL}/avatar/${this.userInfo.avatarName}`;
				}
			},

			// 初始化导航栏
			initNavBar() {
				const systemInfo = uni.getSystemInfoSync();
				this.statusBarHeight = systemInfo.statusBarHeight || 0;

				// #ifdef MP-WEIXIN
				const menuButtonInfo = uni.getMenuButtonBoundingClientRect();
				this.navBarHeight = (menuButtonInfo.top - this.statusBarHeight) * 2 + menuButtonInfo.height;
				// #endif
			},

			// 生成店铺小程序码（调用后端API）
			async generateShopQrCode() {
				if (this.loading) return;

				this.loading = true;
				this.showError = false;
				this.qrCodeGenerated = false;
				this.generateAttempts++;

				try {
					const res = await this.$post('/shop/generate-qrcode/base64', {}, {
						showLoading: false
					});

					if (res && res.data) {
						this.qrCodeUrl = res.data;
						this.qrCodeGenerated = true;
						console.log('店铺小程序码生成成功:', this.qrCodeUrl);
					} else {
						this.handleError('小程序码生成失败，请重试');
					}
				} catch (error) {
					console.error('生成小程序码失败:', error);
					this.handleError(this.generateAttempts > 1 ?
						'服务器繁忙，请稍后再试' :
						'网络连接异常，请检查网络');
				} finally {
					this.loading = false;
				}
			},

			// 处理错误
			handleError(message) {
				this.showError = true;
				this.errorMessage = message;
				this.qrCodeGenerated = false;
			},

			// 重新生成二维码
			retryGenerate() {
				this.generateShopQrCode();
			},

			// 保存二维码
			saveQRCode() {
				if (!this.qrCodeGenerated || this.loading) {
					uni.showToast({
						title: '二维码尚未生成',
						icon: 'none'
					});
					return;
				}

				// 直接使用小程序下载API
				uni.showLoading({
					title: '保存中...',
					mask: true
				});

				uni.downloadFile({
					url: this.qrCodeUrl,
					success: (res) => {
						if (res.statusCode === 200) {
							// #ifdef MP-WEIXIN
							this.saveToAlbumInMP(res.tempFilePath);
							// #endif

							// #ifdef H5
							uni.hideLoading();
							const link = document.createElement('a');
							link.href = this.qrCodeUrl;
							link.download = '店铺小程序码.png';
							document.body.appendChild(link);
							link.click();
							document.body.removeChild(link);
							uni.showToast({
								title: '图片已下载',
								icon: 'success'
							});
							// #endif
						} else {
							uni.hideLoading();
							uni.showToast({
								title: '保存失败',
								icon: 'none'
							});
						}
					},
					fail: () => {
						uni.hideLoading();
						uni.showToast({
							title: '保存失败',
							icon: 'none'
						});
					}
				});
			},

			// 小程序保存到相册
			saveToAlbumInMP(filePath) {
				uni.getSetting({
					success: (res) => {
						if (res.authSetting['scope.writePhotosAlbum']) {
							this.doSaveToAlbum(filePath);
						} else {
							uni.authorize({
								scope: 'scope.writePhotosAlbum',
								success: () => this.doSaveToAlbum(filePath),
								fail: () => this.showAuthModal()
							});
						}
					},
					fail: () => this.doSaveToAlbum(filePath)
				});
			},

			// 执行保存到相册
			doSaveToAlbum(filePath) {
				uni.saveImageToPhotosAlbum({
					filePath,
					success: () => {
						uni.hideLoading();
						uni.showToast({
							title: '保存成功',
							icon: 'success'
						});
					},
					fail: () => {
						uni.hideLoading();
						uni.showToast({
							title: '保存失败',
							icon: 'none'
						});
					}
				});
			},

			// 显示权限提示模态框
			showAuthModal() {
				uni.hideLoading();
				uni.showModal({
					title: '提示',
					content: '需要相册权限才能保存图片',
					confirmText: '去设置',
					success: (res) => {
						if (res.confirm) {
							uni.openSetting();
						}
					}
				});
			},

			// 分享功能
			handleShare() {
				if (!this.qrCodeGenerated || this.loading) {
					uni.showToast({
						title: '二维码尚未生成',
						icon: 'none'
					});
					return;
				}

				uni.showToast({
					title: '长按二维码分享',
					icon: 'none'
				});
			},

			// 返回
			goBack() {
				uni.navigateBack();
			}
		}
	}
</script>

<style lang="scss">
	/* 错误状态 */
	.error-container {
		display: flex;
		flex-direction: column;
		align-items: center;
		justify-content: center;
		width: 100%;
		height: 100%;
		padding: 40rpx;
		text-align: center;
	}

	.error-title {
		font-size: 32rpx;
		color: #e74c3c;
		margin: 20rpx 0;
		font-weight: bold;
	}

	.error-desc {
		font-size: 28rpx;
		color: #7f8c8d;
		margin-bottom: 30rpx;
	}

	.retry-btn {
		background-color: #3576F5;
		color: white;
		border: none;
		border-radius: 50rpx;
		padding: 15rpx 40rpx;
		font-size: 28rpx;
		margin-top: 20rpx;
	}

	/* Loading状态 */
	.loading-container {
		display: flex;
		flex-direction: column;
		align-items: center;
		justify-content: center;
		width: 100%;
		height: 100%;
	}

	.loading-text {
		margin-top: 20rpx;
		font-size: 28rpx;
		color: #7f8c8d;
	}

	/* 新设计的卡片样式 */
	.nav-bar {
		background-color: transparent;
		color: white;
		box-shadow: 0 2px 10px rgba(0, 0, 0, 0.1);
	}

	.nav-content {
		display: flex;
		justify-content: center;
		align-items: center;
		padding: 30rpx;
		position: relative;
		height: 44px;
	}

	.nav-title {
		font-size: 36rpx;
		font-weight: bold;
		color: white;
	}

	.qr-container {
		flex: 1;
		display: flex;
		flex-direction: column;
		align-items: center;
		justify-content: center;
		padding: 40rpx;
		margin-top: 100rpx;
	}

	.qr-card {
		width: 90%;
		max-width: 600rpx;
		background: radial-gradient(circle at left 580rpx, transparent 1em, #fff 0) left,
			radial-gradient(circle at right 580rpx, transparent 1em, #fff 0) right;
		background-repeat: no-repeat;
		background-size: 50% 100%;
		border-radius: 24rpx;
		padding: 40rpx;
		display: flex;
		flex-direction: column;
		align-items: center;
		box-shadow: 0 10px 30px rgba(52, 152, 219, 0.2);
		margin-bottom: 40rpx;
	}

	.line {
		z-index: 1;
		height: 1rpx;
		width: 100%;
		border-top: 1px dashed #aaa;
	}

	.card-header {
		display: flex;
		align-items: center;
		width: 100%;
		margin-bottom: 40rpx;
	}

	.avatar {
		width: 100rpx;
		height: 100rpx;
		border-radius: 50%;
		border: 4rpx solid rgba(52, 152, 219, 0.2);
		box-shadow: 0 4rpx 12rpx rgba(0, 0, 0, 0.1);
	}

	.user-info {
		width: calc(100% - 130rpx);
		margin-left: 30rpx;
		display: flex;
		flex-direction: column;
	}

	.username {
		font-size: 36rpx;
		font-weight: bold;
		color: #333;
	}

	.user-desc {
		font-size: 24rpx;
		color: #7f8c8d;
		margin-top: 8rpx;
		white-space: nowrap;
		overflow: hidden;
		text-overflow: ellipsis;
	}

	.qr-code-container {
		position: relative;
		width: 500rpx;
		height: 500rpx;
		margin: 20rpx 0;
		display: flex;
		justify-content: center;
		align-items: center;
	}

	.qr-image {
		width: 500rpx;
		height: 500rpx;
	}

	.benefits {
		width: 100%;
		margin: 40rpx 0;
	}

	.benefit-item {
		display: flex;
		align-items: center;
		margin-bottom: 20rpx;
		font-size: 28rpx;
		color: #34495e;

		text {
			margin-left: 15rpx;
		}
	}

	.scan-tip {
		position: absolute;
		top: 220rpx;
		text-align: center;
		font-size: 28rpx;
		color: #e9d7a5;
		width: 100%;
	}

	.actions {
		display: flex;
		width: 100%;
		max-width: 600rpx;
		justify-content: space-between;
	}

	.action-btn {
		display: flex;
		align-items: center;
		justify-content: center;
		padding: 25rpx 0;
		border-radius: 50rpx;
		font-size: 28rpx;
		color: white;
		font-weight: bold;
		box-shadow: 0 4rpx 12rpx rgba(0, 0, 0, 0.1);
		transition: all 0.3s;

		text {
			margin-left: 10rpx;
		}
	}

	.save-btn {
		width: 48%;
		background-color: #3576F5;
	}

	.share-btn {
		width: 48%;
		background-color: #09b9a6;
	}

	.action-btn:active {
		transform: translateY(4rpx);
		box-shadow: 0 2rpx 6rpx rgba(0, 0, 0, 0.1);
	}
</style>
