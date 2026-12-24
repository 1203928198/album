<template>
	<view class="pickup-points">
		<view class="page-tip">
			<text class="tip-title">提货点</text>
			<text class="tip-text">自提订单的买家将从这里选择提货点</text>
		</view>

		<view v-if="isLoading && points.length === 0" class="empty-state">
			<text class="empty-title">加载中...</text>
		</view>

		<view v-else-if="points.length === 0" class="empty-state">
			<text class="empty-title">暂无提货点</text>
			<text class="empty-desc">点击下方按钮添加提货点</text>
		</view>

		<view v-else class="point-list">
			<view
				v-for="point in points"
				:key="point.id"
				class="point-card"
				:class="{ 'point-card--select': isSelectMode }"
				@click="onPointTap(point)"
			>
				<view class="point-head">
					<text class="point-name">{{ point.name || '未命名提货点' }}</text>
					<text v-if="point.isDefault == 1" class="default-tag">默认</text>
					<text v-if="isSelectMode" class="select-hint">选择</text>
				</view>
				<view class="point-row">
					<text class="point-label">仓库</text>
					<text class="point-value">{{ point.warehouseName || point.name || '--' }}</text>
				</view>
				<view class="point-row">
					<text class="point-label">核销码</text>
					<text class="point-value point-code">{{ point.verifyCode || '--' }}</text>
				</view>
				<view class="point-row">
					<text class="point-label">电话</text>
					<text class="point-value">{{ point.phone || '--' }}</text>
				</view>
				<view class="point-row">
					<text class="point-label">地址</text>
					<text class="point-value">{{ getFullAddress(point) }}</text>
				</view>
				<view class="point-row">
					<text class="point-label">营业时间</text>
					<text class="point-value">{{ point.businessHours || '--' }}</text>
				</view>
				<view v-if="!isSelectMode" class="point-actions">
					<text class="action-text" @click.stop="showVerifyQr(point)">核销码</text>
					<text class="action-text" @click.stop="setDefault(point)">设为默认</text>
					<text class="action-text" @click.stop="editPoint(point)">编辑</text>
					<text class="action-text action-text--danger" @click.stop="removePoint(point)">删除</text>
				</view>
			</view>
		</view>

		<view v-if="!isSelectMode" class="footer">
			<view class="add-btn" @click="createPoint">新增提货点</view>
		</view>

		<u-popup v-model="showQrPopup" mode="center" :round="16" :closeable="true">
			<view class="qr-dialog" v-if="qrPoint">
				<text class="qr-title">{{ qrPoint.name || '提货点' }}核销码</text>
				<image v-if="qrImagePath" class="qr-image" :src="qrImagePath" mode="aspectFit" />
				<canvas
					canvas-id="verifyQrCanvas"
					class="qr-canvas-hidden"
					:style="{ width: qrCanvasSize + 'px', height: qrCanvasSize + 'px' }"
				/>
				<text class="qr-code">{{ qrPoint.verifyCode || '--' }}</text>
				<view class="qr-actions">
					<button class="qr-btn" @click="copyVerifyCode">复制核销码</button>
					<button class="qr-btn" @click="saveVerifyQr">保存二维码</button>
					<button class="qr-btn qr-btn--primary" open-type="share">分享好友</button>
				</view>
			</view>
		</u-popup>
	</view>
</template>

<script>
	import { getPickupPoints, deletePickupPoint, setDefaultPickupPoint } from '@/api/deliveryTemplate.js';
	import { drawVerifyQrcode, saveImageToAlbum } from '@/utils/verifyQrcode.js';

	export default {
		data() {
			return {
				points: [],
				isLoading: false,
				showQrPopup: false,
				qrPoint: null,
				qrImagePath: '',
				qrCanvasSize: 200,
				isSelectMode: false
			};
		},
		onLoad(options) {
			this.isSelectMode = !!(options && options.mode === 'select');
		},
		onShareAppMessage() {
			const code = (this.qrPoint && this.qrPoint.verifyCode) || '';
			const name = (this.qrPoint && this.qrPoint.name) || '提货点';
			return {
				title: `${name}核销码：${code}`,
				path: '/subpages/mine/settings/pickupPoints',
				imageUrl: this.qrImagePath || undefined
			};
		},
		onShow() {
			this.loadPoints();
		},
		methods: {
			onPointTap(point) {
				if (!this.isSelectMode || !point) return;
				try {
					const channel = this.getOpenerEventChannel && this.getOpenerEventChannel();
					if (channel && channel.emit) {
						channel.emit('selectPickup', point);
					}
				} catch (e) { /* ignore */ }
				uni.$emit('selectPickup', point);
				uni.navigateBack();
			},
			async loadPoints() {
				this.isLoading = this.points.length === 0;
				try {
					const result = await getPickupPoints();
					if (result && result.success) {
						this.points = result.data || [];
					} else {
						this.$u.toast((result && result.message) || '加载失败');
					}
				} catch (error) {
					console.error('加载提货点失败:', error);
					this.$u.toast('加载失败');
				} finally {
					this.isLoading = false;
				}
			},
			getFullAddress(point) {
				const parts = [point.province, point.city, point.area, point.address].filter(Boolean);
				return parts.length ? parts.join('') : '--';
			},
			createPoint() {
				uni.navigateTo({ url: '/subpages/mine/settings/pickupPointEdit' });
			},
			editPoint(point) {
				// 通过 url id 传参，避免 globalData 跨页时序污染
				uni.navigateTo({ url: `/subpages/mine/settings/pickupPointEdit?id=${point.id}` });
			},
			setDefault(point) {
				uni.showLoading({ title: '设置中...' });
				setDefaultPickupPoint(point.id).then((result) => {
					uni.hideLoading();
					if (result && (result.success || result.code === 200)) {
						this.$u.toast('已设为默认');
						this.loadPoints();
					} else {
						this.$u.toast((result && result.message) || '设置失败');
					}
				}).catch(() => {
					uni.hideLoading();
					this.$u.toast('设置失败');
				});
			},
			removePoint(point) {
				uni.showModal({
					title: '确认删除',
					content: `确定删除提货点"${point.name || ''}"吗？`,
					success: (res) => {
						if (!res.confirm) return;
						uni.showLoading({ title: '删除中...' });
						deletePickupPoint(point.id).then((result) => {
							uni.hideLoading();
							if (result && (result.success || result.code === 200)) {
								this.$u.toast('删除成功');
								this.loadPoints();
							} else {
								this.$u.toast((result && result.message) || '删除失败');
							}
						}).catch(() => {
							uni.hideLoading();
							this.$u.toast('删除失败');
						});
					}
				});
			},
			async showVerifyQr(point) {
				if (!point || !point.verifyCode) {
					this.$u.toast('暂无核销码');
					return;
				}
				this.qrPoint = point;
				this.qrImagePath = '';
				this.showQrPopup = true;
				try {
					this.qrImagePath = await drawVerifyQrcode({
						vm: this,
						text: String(point.verifyCode),
						canvasId: 'verifyQrCanvas',
						size: this.qrCanvasSize
					});
				} catch (e) {
					console.error('核销码二维码生成失败', e);
					this.$u.toast('二维码生成失败，仍可复制核销码');
				}
			},
			copyVerifyCode() {
				const code = this.qrPoint && this.qrPoint.verifyCode;
				if (!code) return;
				uni.setClipboardData({
					data: String(code),
					success: () => this.$u.toast('已复制')
				});
			},
			async saveVerifyQr() {
				if (!this.qrImagePath) {
					this.$u.toast('二维码未就绪');
					return;
				}
				try {
					await saveImageToAlbum(this.qrImagePath);
					this.$u.toast('已保存到相册');
				} catch (e) {
					this.$u.toast('保存失败');
				}
			}
		}
	};
</script>

<style>
	.pickup-points {
		min-height: 100vh;
		padding: 24rpx 24rpx calc(152rpx + env(safe-area-inset-bottom));
		box-sizing: border-box;
		background: #f6f6f6;
		font-family: "PingFang SC", "Microsoft YaHei", sans-serif;
	}

	.page-tip {
		display: flex;
		align-items: baseline;
		padding: 2rpx 6rpx 26rpx;
	}

	.tip-title {
		flex-shrink: 0;
		margin-right: 16rpx;
		font-size: 28rpx;
		font-weight: 600;
		color: #303030;
	}

	.tip-text {
		font-size: 23rpx;
		line-height: 1.5;
		color: #919191;
	}

	.point-card {
		margin-bottom: 16rpx;
		padding: 24rpx;
		border-radius: 14rpx;
		background: #fff;
	}

	.point-head {
		display: flex;
		align-items: center;
		justify-content: space-between;
		padding-bottom: 16rpx;
	}

	.point-name {
		font-size: 29rpx;
		font-weight: 600;
		color: #303030;
	}

	.default-tag {
		padding: 4rpx 10rpx;
		border-radius: 6rpx;
		background: rgba(53, 118, 245, 0.1);
		font-size: 20rpx;
		color: #3576f5;
	}

	.point-row {
		display: flex;
		align-items: flex-start;
		padding: 8rpx 0;
	}

	.point-label {
		flex-shrink: 0;
		width: 140rpx;
		font-size: 24rpx;
		color: #999;
	}

	.point-value {
		flex: 1;
		font-size: 25rpx;
		color: #555;
		word-break: break-all;
	}

	.point-code {
		font-weight: 600;
		color: #3576f5;
		letter-spacing: 2rpx;
	}

	.point-actions {
		display: flex;
		justify-content: flex-end;
		gap: 32rpx;
		margin-top: 12rpx;
		padding-top: 16rpx;
		border-top: 1rpx solid #f3f3f3;
	}

	.action-text {
		font-size: 25rpx;
		color: #3576f5;
	}

	.action-text--danger {
		color: #dd524d;
	}

	.qr-dialog {
		width: 560rpx;
		padding: 40rpx 36rpx 32rpx;
		text-align: center;
	}
	.qr-title {
		display: block;
		font-size: 30rpx;
		font-weight: 600;
		color: #333;
		margin-bottom: 24rpx;
	}
	.qr-image {
		width: 360rpx;
		height: 360rpx;
		margin: 0 auto 16rpx;
		display: block;
		background: #fff;
	}
	.qr-canvas-hidden {
		position: fixed;
		left: -9999px;
		top: -9999px;
		width: 200px;
		height: 200px;
	}
	.qr-code {
		display: block;
		font-size: 48rpx;
		font-weight: 700;
		letter-spacing: 8rpx;
		color: #3576f5;
		margin-bottom: 32rpx;
	}
	.qr-actions {
		display: flex;
		flex-wrap: wrap;
		gap: 16rpx;
		justify-content: center;
	}
	.select-hint {
		margin-left: auto;
		font-size: 24rpx;
		color: #3576f5;
	}
	.point-card--select:active {
		opacity: 0.85;
	}
	.qr-btn {
		flex: 1;
		height: 72rpx;
		line-height: 72rpx;
		border-radius: 36rpx;
		font-size: 26rpx;
		background: #f5f5f5;
		color: #666;
		border: none;
	}
	.qr-btn--primary {
		background: linear-gradient(135deg, #4a9ff5, #3576f5);
		color: #fff;
	}
	.qr-btn::after { border: none; }

	.empty-state {
		display: flex;
		flex-direction: column;
		align-items: center;
		padding: 100rpx 24rpx;
	}

	.empty-title {
		font-size: 29rpx;
		font-weight: 500;
		color: #666;
	}

	.empty-desc {
		margin-top: 14rpx;
		font-size: 24rpx;
		color: #aaa;
	}

	.footer {
		position: fixed;
		bottom: 0;
		left: 0;
		right: 0;
		padding: 18rpx 24rpx calc(18rpx + env(safe-area-inset-bottom));
		border-top: 1rpx solid #ededed;
		background: #fff;
	}

	.add-btn {
		display: flex;
		align-items: center;
		justify-content: center;
		height: 84rpx;
		border-radius: 12rpx;
		background: #3576f5;
		font-size: 29rpx;
		font-weight: 500;
		color: #fff;
	}
</style>