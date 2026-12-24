<template>
	<view class="page">
		<!-- 自定义导航栏 -->
		<view class="navbar" :style="{ paddingTop: statusBarHeight + 'px' }">
			<view class="navbar-row">
				<view class="nav-left" @click="goBack">
					<u-icon name="arrow-left" color="#1a1a1a" size="36"></u-icon>
				</view>
				<text class="nav-title">联系微信</text>
				<view class="nav-right"></view>
			</view>
		</view>

		<scroll-view class="content" scroll-y>
			<view class="guide-title">联系微信可以出现在哪？</view>

			<!-- 场景1：店铺主页底部的聊一聊 -->
			<view class="guide-card">
				<view class="guide-card-title">店铺主页底部的"聊一聊"</view>
				<view class="mock mock-shop">
					<view class="mock-goods">
						<view class="mock-goods-item">
							<view class="mock-img"></view>
							<text class="mock-goods-name">服饰</text>
						</view>
						<view class="mock-goods-item">
							<view class="mock-img"></view>
							<text class="mock-goods-name">鞋靴</text>
						</view>
					</view>
					<image class="mock-qr" src="/static/qrcode.png" mode="aspectFit" />
					<view class="mock-menu-bar">
						<text class="mock-menu-item">随便逛逛</text>
						<text class="mock-menu-item active">聊一聊</text>
						<text class="mock-menu-item">查看销量</text>
					</view>
				</view>
			</view>

			<!-- 场景2：关注公众号后自动回复消息 -->
			<view class="guide-card">
				<view class="guide-card-title">关注公众号后自动回复消息</view>
				<view class="mock mock-mp">
					<view class="mock-mp-header">你的公众号</view>
					<view class="mock-bubble">
						<view class="mock-bubble-avatar"></view>
						<view class="mock-bubble-body">
							<image class="mock-qr small" src="/static/qrcode.png" mode="aspectFit" />
						</view>
					</view>
				</view>
			</view>

			<!-- 场景3：公众号菜单的联系我们 -->
			<view class="guide-card">
				<view class="guide-card-title">公众号菜单的"联系我们"</view>
				<view class="mock mock-menu">
					<image class="mock-qr" src="/static/qrcode.png" mode="aspectFit" />
					<view class="mock-menu-bar">
						<text class="mock-menu-item">进入公众号</text>
						<text class="mock-menu-item active">联系我们</text>
						<text class="mock-menu-item">更多</text>
					</view>
				</view>
			</view>
			<view class="bottom-space"></view>
		</scroll-view>

		<!-- 底部固定按钮 -->
		<view class="footer">
			<view class="footer-btn" @click="openConfig">设置微信</view>
		</view>

		<!-- 微信配置弹窗（配置方式与 albuminfo.vue 一致） -->
		<u-popup v-model="showConfig" mode="bottom" border-radius="32">
			<view class="wechat-contact-sheet">
				<view class="wechat-contact-header">
					<view class="wechat-contact-cancel" @tap="showConfig = false">取消</view>
					<view class="wechat-contact-title">联系微信</view>
					<view class="wechat-contact-save" :class="{ disabled: !canSave }" @tap="saveWeChatContact">保存</view>
				</view>

				<view class="wechat-contact-uploader" @tap="chooseWeChatQrCode">
					<image v-if="qrCodeDisplay" :src="qrCodeDisplay" class="wechat-contact-qrcode" mode="aspectFit"></image>
					<view v-else class="wechat-contact-uploader-placeholder">
						<view class="wechat-contact-plus">+</view>
						<view class="wechat-contact-uploader-text">上传微信二维码(必填)</view>
					</view>
				</view>

				<view class="wechat-contact-field">
					<view class="wechat-contact-label">微信号</view>
					<input class="wechat-contact-input" v-model="wxNumber" placeholder="选填，与二维码同账号" :adjust-position="false" />
				</view>
				<view class="wechat-contact-safe"></view>
			</view>
		</u-popup>
	</view>
</template>

<script>
import { getCurrentUserId } from '@/utils/contact.js';
import { uploadUrl } from '@/utils/BaseUrl';
import { normalizeImageUrl } from '@/utils/imageUrl.js';

export default {
	data() {
		return {
			userId: '',
			statusBarHeight: 0,
			showConfig: false,
			qrCodeDocId: '',
			qrCodeUrl: '',
			wxNumber: '',
			// 初始微信号（加载时记录，用于判断是否有变化）
			wxNumberInitial: '',
		};
	},
	computed: {
		qrCodeDisplay() {
			return this.qrCodeUrl ? normalizeImageUrl(this.qrCodeUrl, uploadUrl) : '';
		},
		/** 可保存：已上传二维码，或微信号有变化 */
		canSave() {
			return !!this.qrCodeDocId || (this.wxNumber || '') !== (this.wxNumberInitial || '');
		},
	},
	onLoad() {
		this.userId = getCurrentUserId();
		const sys = uni.getSystemInfoSync();
		this.statusBarHeight = sys.statusBarHeight || 0;
		this.loadProfile();
	},
	methods: {
		goBack() {
			uni.navigateBack();
		},
		openConfig() {
			this.showConfig = true;
		},
		/** 加载已配置的微信联系信息（GET /user/profile/{userId}，与 albuminfo.vue 同源） */
		async loadProfile() {
			if (!this.userId) return;
			try {
				const res = await this.$get(`/user/profile/${this.userId}`, {}, {
					showLoading: false,
					showError: false,
				});
				if (res && res.data) {
					this.qrCodeDocId = res.data.qrCodeDocId || '';
					this.qrCodeUrl = res.data.qrCodeUrl || '';
					this.wxNumber = res.data.wxNumber || '';
					this.wxNumberInitial = this.wxNumber;
				}
			} catch (e) {
				console.warn('[wechatContact] 加载用户资料失败', e);
			}
		},
		/** 选择微信二维码：APP 端先选来源再以单一 sourceType 调用，避免 iOS 系统 ActionSheet 定位错乱 */
		chooseWeChatQrCode() {
			// #ifdef APP-PLUS
			uni.showActionSheet({
				itemList: ['拍摄', '从相册选择'],
				success: (res) => {
					this.pickQrImage(res.tapIndex === 0 ? 'camera' : 'album');
				},
			});
			// #endif
			// #ifndef APP-PLUS
			this.pickQrImage(['album', 'camera']);
			// #endif
		},
		pickQrImage(sourceType) {
			uni.chooseImage({
				count: 1,
				sourceType: Array.isArray(sourceType) ? sourceType : [sourceType],
				success: (res) => {
					const filePath = res.tempFilePaths && res.tempFilePaths[0];
					if (!filePath) return;
					this.uploadQrImage(filePath);
				},
			});
		},
		/** 上传二维码（与 albuminfo.vue chooseWeChatQrCode 一致） */
		async uploadQrImage(filePath) {
			uni.showLoading({ title: '上传中...', mask: true });
			try {
				const result = await this.$image.upload('/local-file/upload/dto', filePath, {
					path: 'images/qrcode',
					sourceType: 1,
				});
				uni.hideLoading();
				if (result && result.data && result.data.filePath) {
					this.qrCodeDocId = result.data.docId;
					this.qrCodeUrl = result.data.filePath;
				}
			} catch (e) {
				try {
					uni.hideLoading();
				} catch (e2) {}
			}
		},
		/** 保存微信联系信息（与 albuminfo.vue saveWeChatContact 一致：POST /user/profile）
		 *  二维码未变时也可保存微信号变化；仅改微信号时不传 qrCodeDocId，避免空值覆盖 */
		async saveWeChatContact() {
			const wxChanged = (this.wxNumber || '') !== (this.wxNumberInitial || '');
			if (!this.qrCodeDocId && !wxChanged) {
				uni.showToast({ title: '请先上传微信二维码', icon: 'none' });
				return;
			}
			try {
				const payload = { wxNumber: this.wxNumber || '' };
				if (this.qrCodeDocId) {
					payload.qrCodeDocId = this.qrCodeDocId;
				}
				const res = await this.$post('/user/profile', payload, { showLoading: false });
				if (res && (res.success || res.code === 200)) {
					uni.showToast({ title: '已保存微信联系信息', icon: 'success' });
					this.showConfig = false;
					setTimeout(() => uni.navigateBack(), 600);
					return;
				}
				uni.showToast({ title: (res && res.message) || '保存失败', icon: 'none' });
			} catch (e) {
				uni.showToast({ title: '保存失败', icon: 'none' });
			}
		},
	},
};
</script>

<style scoped lang="scss">
/* iOS WKWebView 下 min-height 不产生确定高度，flex:1 + height:0 的 scroll-view 会塌陷为 0 导致内容整体不可见，
   必须用确定高度 height:100vh（Android/工具端两者等价） */
.page { height: 100vh; background: #f5f6f7; display: flex; flex-direction: column; }

/* ===== 导航栏 ===== */
.navbar { background: #f5f6f7; }
.navbar-row {
	height: 88rpx;
	display: flex;
	align-items: center;
	justify-content: space-between;
	padding: 0 24rpx;
}
.nav-left { width: 80rpx; height: 88rpx; display: flex; align-items: center; }
.nav-title { font-size: 32rpx; font-weight: 600; color: #1a1a1a; }
.nav-right { width: 80rpx; }

/* ===== 引导内容 ===== */
.content { flex: 1; height: 0; padding: 24rpx 24rpx 0; box-sizing: border-box; }
.guide-title { font-size: 30rpx; color: #333; padding: 12rpx 4rpx 20rpx; }
.guide-card {
	background: #ffffff;
	border-radius: 20rpx;
	padding: 28rpx;
	margin-bottom: 24rpx;
}
.guide-card-title { font-size: 30rpx; font-weight: 600; color: #1a1a1a; margin-bottom: 24rpx; }

/* 示意图（CSS mockup） */
.mock {
	background: #f7f8fa;
	border-radius: 16rpx;
	overflow: hidden;
	display: flex;
	flex-direction: column;
	align-items: center;
	padding: 32rpx;
}
.mock-qr {
	width: 180rpx;
	height: 180rpx;
	border-radius: 12rpx;
	background: #fff;
	border: 2rpx solid #e5e7eb;
}
.mock-qr.small { width: 140rpx; height: 140rpx; }

/* 场景1：店铺主页底部聊一聊 */
.mock-shop { padding-bottom: 0; }
.mock-goods { display: flex; gap: 32rpx; margin-bottom: 28rpx; }
.mock-goods-item { display: flex; flex-direction: column; align-items: center; }
.mock-img {
	width: 160rpx;
	height: 120rpx;
	border-radius: 12rpx;
	background: linear-gradient(135deg, #e5e9ef 0%, #d3d9e2 100%);
}
.mock-goods-name { font-size: 24rpx; color: #8a949e; margin-top: 10rpx; }

/* 场景2：公众号自动回复 */
.mock-mp { align-items: stretch; padding: 0; }
.mock-mp-header {
	text-align: center;
	font-size: 26rpx;
	color: #8a949e;
	padding: 20rpx 0;
	border-bottom: 1rpx solid #eceff2;
}
.mock-bubble { display: flex; padding: 28rpx; }
.mock-bubble-avatar {
	width: 64rpx;
	height: 64rpx;
	border-radius: 12rpx;
	background: #35c75a;
	flex-shrink: 0;
}
.mock-bubble-body {
	margin-left: 16rpx;
	background: #fff;
	border-radius: 12rpx;
	padding: 16rpx;
	border: 1rpx solid #eceff2;
}

/* 场景3：公众号菜单 */
.mock-menu { padding: 32rpx 32rpx 0; }
.mock-menu-bar {
	width: 100%;
	display: flex;
	justify-content: space-around;
	align-items: center;
	border-top: 1rpx solid #eceff2;
	margin: 28rpx -32rpx 0;
	padding: 20rpx 0;
	background: #fbfbfc;
}
.mock-menu-item { font-size: 24rpx; color: #8a949e; }
.mock-menu-item.active { color: #35c75a; font-weight: 600; }

.bottom-space { height: 140rpx; }

/* ===== 底部固定按钮 ===== */
.footer {
	position: fixed;
	left: 0;
	right: 0;
	bottom: 0;
	padding: 16rpx 32rpx calc(16rpx + env(safe-area-inset-bottom));
	background: #f5f6f7;
}
.footer-btn {
	height: 92rpx;
	border-radius: 46rpx;
	background: #42c36b;
	color: #ffffff;
	font-size: 32rpx;
	font-weight: 600;
	display: flex;
	align-items: center;
	justify-content: center;
}

/* ===== 微信配置弹窗（样式与 albuminfo.vue 一致） ===== */
.wechat-contact-sheet {
	background: #fff;
	border-top-left-radius: 32rpx;
	border-top-right-radius: 32rpx;
}
.wechat-contact-header {
	display: flex;
	align-items: center;
	justify-content: space-between;
	padding: 24rpx 28rpx;
	border-bottom: 1px solid #f0f0f0;
}
.wechat-contact-cancel { color: #333; font-size: 28rpx; }
.wechat-contact-title { font-size: 30rpx; font-weight: bold; }
.wechat-contact-save { color: #409eff; font-size: 28rpx; }
.wechat-contact-save.disabled { opacity: 0.4; pointer-events: none; }
.wechat-contact-uploader {
	margin: 36rpx 28rpx;
	background: #f7f8fa;
	border-radius: 16rpx;
	height: 360rpx;
	display: flex;
	align-items: center;
	justify-content: center;
	padding: 18rpx;
	box-sizing: border-box;
}
.wechat-contact-qrcode {
	width: 100%;
	height: 100%;
	border-radius: 12rpx;
	background: #fff;
}
.wechat-contact-uploader-placeholder {
	display: flex;
	flex-direction: column;
	align-items: center;
	justify-content: center;
	color: #999;
}
.wechat-contact-plus {
	width: 96rpx;
	height: 96rpx;
	border-radius: 50%;
	background: #fff;
	box-shadow: 0 8rpx 24rpx rgba(0,0,0,0.1);
	display: flex;
	align-items: center;
	justify-content: center;
	font-size: 56rpx;
	color: #bbb;
	margin-bottom: 16rpx;
}
.wechat-contact-uploader-text { font-size: 26rpx; color: #666; }
.wechat-contact-field { margin: 0 28rpx 40rpx 28rpx; }
.wechat-contact-label { font-size: 26rpx; color: #333; margin-bottom: 16rpx; }
.wechat-contact-input {
	height: 80rpx;
	line-height: 80rpx;
	font-size: 28rpx;
	padding: 0 24rpx;
	border: 1px solid #e5e5e5;
	border-radius: 12rpx;
	background: #fff;
}
.wechat-contact-safe { height: 80rpx; }
</style>
