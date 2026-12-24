<template>
	<view class="pdf-upload-page">
		<!-- 自定义导航栏 -->
		<view class="page-header" :style="{ paddingTop: statusBarHeight + 'px' }">
			<view class="page-nav">
				<view class="page-back" @click="goBack">
					<u-icon name="arrow-left" color="#1a1a1a" size="36"></u-icon>
				</view>
				<text class="page-title">上传PDF</text>
				<view class="page-placeholder"></view>
			</view>
		</view>

		<!-- 非微信小程序端：仅允许在微信小程序中使用 -->
		<!-- #ifndef MP-WEIXIN -->
		<view class="unsupported-body">
			<view class="unsupported-icon">📄</view>
			<text class="unsupported-text">请在微信小程序中打开本页面上传PDF</text>
		</view>
		<!-- #endif -->

		<!-- #ifdef MP-WEIXIN -->
		<!-- 上传成功态 -->
		<view v-if="uploadSuccess" class="page-body">
			<view class="success-icon">✓</view>
			<text class="success-title">上传成功</text>
			<text class="success-desc">{{ successDesc }}</text>
		</view>
		<!-- 待上传态：沿用原引导过渡页的插画与操作区 -->
		<template v-else>
			<view class="page-body">
				<view class="tip-illustration">
					<view class="tip-file">
						<view class="tip-file-corner"></view>
						<view class="tip-file-icon">📄</view>
						<text class="tip-file-label">PDF</text>
					</view>
					<view class="tip-arrow">→</view>
					<view class="tip-chat">
						<view class="tip-chat-bubble">💬</view>
					</view>
				</view>
				<text class="tip-desc">请选择微信聊天中的文件进行上传</text>
			</view>
			<view class="page-footer">
				<view class="tip-btn" @click="chooseWechatFile">
					<u-icon name="chat" color="#fff" size="32"></u-icon>
					<text class="tip-btn-text">选择微信聊天记录</text>
				</view>
				<text class="tip-hint">仅支持 .pdf 格式，不超过 800M</text>
				<!-- 来源 App 拉起时：提供返回 App 按钮 -->
				<button
					v-if="sourceUserId"
					class="back-app-btn"
					open-type="launchApp"
					@error="onLaunchAppError"
				>
					<text class="back-app-btn-text">返回App</text>
				</button>
				<view class="safe-area"></view>
			</view>
		</template>

		<!-- 上传成功且来源 App：弹窗提示「返回 APP 继续装修」 -->
		<view v-if="uploadSuccess && sourceUserId" class="launch-app-mask">
			<view class="launch-app-dialog">
				<view class="launch-app-head">
					<u-icon name="checkmark-circle-fill" color="#07c160" size="40"></u-icon>
					<text class="launch-app-title">上传成功</text>
				</view>
				<text class="launch-app-desc">返回「APP」继续装修</text>
				<view class="launch-app-divider"></view>
				<button class="launch-app-btn" open-type="launchApp" @error="onLaunchAppError">
					<text class="launch-app-btn-label">返回APP</text>
				</button>
			</view>
		</view>
		<!-- #endif -->
	</view>
</template>

<script>
export default {
	data() {
		return {
			statusBarHeight: 0,
			// 来源 App 携带的用户 id（店铺归属），用于防止小程序登录账号与来源不一致
			sourceUserId: '',
			uploading: false,
			uploadSuccess: false,
		};
	},
	computed: {
		/** 上传成功后的引导文案：区分来源 App 与小程序内返回 */
		successDesc() {
			return this.sourceUserId
				? '请返回 App ，在列表中选择该文件'
				: '请返回上一页，在列表中选择该文件';
		},
	},
	onLoad(options) {
		const sys = uni.getSystemInfoSync();
		this.statusBarHeight = sys.statusBarHeight || 0;
		this.sourceUserId = options.userId || '';
	},
	methods: {
		goBack() {
			uni.navigateBack();
		},
		/** 返回 App 失败（如非 App 直接拉起）时的兑底提示 */
		onLaunchAppError() {
			uni.showToast({ title: '返回 App 失败，请手动返回', icon: 'none' });
		},
		/** 账号一致性校验：小程序登录用户与来源 App 携带的用户 id 不同时阻止上传 */
		checkAccountMatch() {
			if (!this.sourceUserId) return true;
			const localUserId = uni.getStorageSync('id');
			if (localUserId && String(localUserId) !== String(this.sourceUserId)) {
				uni.showToast({ title: '当前小程序登录账号与来源 App 不一致，请切换账号', icon: 'none' });
				return false;
			}
			return true;
		},
		/** 微信聊天文件选择 + 上传 */
		chooseWechatFile() {
			if (this.uploading) return;
			if (!this.checkAccountMatch()) return;
			uni.chooseMessageFile({
				count: 1,
				type: 'file',
				extension: ['pdf'],
				success: (res) => {
					const file = res.tempFiles && res.tempFiles[0];
					if (!file) return;
					const fileName = file.name || '';
					if (!fileName.toLowerCase().endsWith('.pdf')) {
						uni.showToast({ title: '仅支持PDF文件', icon: 'none' });
						return;
					}
					this.uploadPdf(file);
				},
			});
		},
		/** 上传 PDF 到服务端并入库店铺 PDF 素材库 */
		async uploadPdf(file) {
			this.uploading = true;
			uni.showLoading({ title: '上传中...' });
			try {
				const result = await this.$image.upload('/local-file/upload/dto', file.path, {
					path: 'pdf/shop',
					sourceType: 2
				});
				if (!result || !result.data || !result.data.docId) {
					uni.showToast({ title: (result && result.message) || '上传失败', icon: 'none' });
					return;
				}
				// 保存文件信息到店铺（POST /shop/pdf）
				const shopId = this.sourceUserId || uni.getStorageSync('id');
				const saveRes = await this.$post('/shop/pdf', {
					shopId,
					docId: result.data.docId,
					fileName: file.name || ''
				});
				if (saveRes && saveRes.code === 200 && saveRes.data) {
					this.uploadSuccess = true;
					uni.showToast({ title: '上传成功', icon: 'success' });
				} else {
					uni.showToast({ title: (saveRes && saveRes.message) || '保存失败', icon: 'none' });
				}
			} catch (e) {
				console.error('[pdfUpload] PDF上传失败:', e);
				if (e && e.code === -1) {
					uni.showToast({ title: e.message || '上传失败', icon: 'none' });
				}
			} finally {
				this.uploading = false;
				uni.hideLoading();
			}
		},
	},
};
</script>

<style scoped>
/* ===== 页面骨架 ===== */
.pdf-upload-page {
	min-height: 100vh;
	height: 100vh;
	background: #fff;
	display: flex;
	flex-direction: column;
}
.page-header {
	background: #fff;
	border-bottom: 1rpx solid #f0f0f0;
}
.page-nav {
	height: 88rpx;
	display: flex;
	align-items: center;
	justify-content: space-between;
	padding: 0 24rpx;
}
.page-back {
	width: 80rpx;
	height: 88rpx;
	display: flex;
	align-items: center;
}
.page-title {
	font-size: 34rpx;
	font-weight: 600;
	color: #1a1a1a;
}
.page-placeholder { width: 80rpx; }

/* ===== 主体：插画与提示（沿用原引导过渡页样式） ===== */
.page-body {
	flex: 1;
	display: flex;
	flex-direction: column;
	align-items: center;
	justify-content: center;
	padding: 60rpx 40rpx;
}
.tip-illustration {
	display: flex;
	align-items: center;
	gap: 40rpx;
	margin-bottom: 60rpx;
}
.tip-file {
	width: 140rpx;
	height: 180rpx;
	background: #ff5252;
	border-radius: 8rpx;
	position: relative;
	display: flex;
	flex-direction: column;
	align-items: center;
	justify-content: center;
	box-shadow: 0 8rpx 24rpx rgba(255, 82, 82, 0.3);
}
.tip-file-corner {
	position: absolute;
	top: 0;
	right: 0;
	width: 0;
	height: 0;
	border-top: 24rpx solid rgba(0, 0, 0, 0.15);
	border-left: 24rpx solid transparent;
}
.tip-file-icon {
	font-size: 48rpx;
	margin-bottom: 8rpx;
}
.tip-file-label {
	font-size: 24rpx;
	color: #fff;
	font-weight: 600;
}
.tip-arrow {
	font-size: 48rpx;
	color: #999;
}
.tip-chat {
	width: 140rpx;
	height: 180rpx;
	background: #07c160;
	border-radius: 16rpx;
	display: flex;
	align-items: center;
	justify-content: center;
	box-shadow: 0 8rpx 24rpx rgba(7, 193, 96, 0.3);
	position: relative;
}
.tip-chat::after {
	content: '';
	position: absolute;
	bottom: -16rpx;
	left: 50%;
	transform: translateX(-50%);
	width: 0;
	height: 0;
	border-left: 16rpx solid transparent;
	border-right: 16rpx solid transparent;
	border-top: 16rpx solid #07c160;
}
.tip-chat-bubble {
	font-size: 56rpx;
}
.tip-desc {
	font-size: 32rpx;
	color: #333;
	text-align: center;
}

/* ===== 底部操作区 ===== */
.page-footer {
	padding: 32rpx 40rpx 0;
	background: #fff;
	border-top: 1rpx solid #f0f0f0;
}
.tip-btn {
	width: 100%;
	height: 96rpx;
	border-radius: 48rpx;
	background: linear-gradient(135deg, #44c56d, #31ad55);
	color: #fff;
	display: flex;
	align-items: center;
	justify-content: center;
	gap: 12rpx;
	margin-bottom: 24rpx;
}
.tip-btn-text {
	font-size: 34rpx;
	font-weight: 600;
	color: #fff;
}
.tip-hint {
	display: block;
	text-align: center;
	font-size: 26rpx;
	color: #999;
	margin-bottom: 20rpx;
}
.safe-area {
	padding-bottom: env(safe-area-inset-bottom);
}

/* ===== 返回 App 按钮 ===== */
.back-app-btn {
	width: 100%;
	height: 88rpx;
	margin-top: 24rpx;
	padding: 0;
	border: none;
	border-radius: 44rpx;
	background: #f2f3f5;
	display: flex;
	align-items: center;
	justify-content: center;
	line-height: 88rpx;
}
.back-app-btn::after {
	border: none;
}
.back-app-btn-text {
	font-size: 30rpx;
	font-weight: 600;
	color: #333;
}

/* ===== 上传成功态 ===== */
.success-icon {
	width: 120rpx;
	height: 120rpx;
	border-radius: 50%;
	background: #07c160;
	color: #fff;
	font-size: 64rpx;
	display: flex;
	align-items: center;
	justify-content: center;
	margin-bottom: 40rpx;
}
.success-title {
	font-size: 36rpx;
	font-weight: 600;
	color: #1a1a1a;
	margin-bottom: 20rpx;
}
.success-desc {
	font-size: 28rpx;
	color: #666;
	text-align: center;
}

/* ===== 上传成功返回 App 弹窗 ===== */
.launch-app-mask {
	position: fixed;
	left: 0;
	top: 0;
	right: 0;
	bottom: 0;
	background: rgba(0, 0, 0, 0.5);
	display: flex;
	align-items: center;
	justify-content: center;
	z-index: 999;
}
.launch-app-dialog {
	width: 600rpx;
	background: #fff;
	border-radius: 24rpx;
	overflow: hidden;
	display: flex;
	flex-direction: column;
}
.launch-app-head {
	display: flex;
	align-items: center;
	justify-content: center;
	gap: 12rpx;
	padding: 48rpx 40rpx 0;
}
.launch-app-title {
	font-size: 34rpx;
	font-weight: 600;
	color: #1a1a1a;
}
.launch-app-desc {
	font-size: 30rpx;
	color: #333;
	text-align: center;
	padding: 28rpx 40rpx 48rpx;
}
.launch-app-divider {
	height: 1rpx;
	background: #f0f0f0;
}
.launch-app-btn {
	height: 100rpx;
	line-height: 100rpx;
	padding: 0;
	margin: 0;
	border: none;
	border-radius: 0;
	background: #fff;
	display: flex;
	align-items: center;
	justify-content: center;
}
.launch-app-btn::after {
	border: none;
}
.launch-app-btn-label {
	font-size: 32rpx;
	font-weight: 500;
	color: #267aff;
}

/* ===== 非微信小程序端提示 ===== */
.unsupported-body {
	flex: 1;
	display: flex;
	flex-direction: column;
	align-items: center;
	justify-content: center;
	padding: 60rpx 40rpx;
}
.unsupported-icon {
	font-size: 96rpx;
	margin-bottom: 32rpx;
}
.unsupported-text {
	font-size: 30rpx;
	color: #666;
	text-align: center;
}
</style>
