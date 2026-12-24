<template>
	<view class="viewport">
		<view class="navbar" :style="'padding-top:' + navPadTop + 'px'">
			<view class="navbar-inner" :style="'height:' + navContentHeight + 'px'">
				<text class="nav-title">微信登录</text>
			</view>
		</view>
		<view class="logo">
			<image src="/static/logo.jpg" mode="aspectFill"></image>
			<text class="app-name">微微云相册</text>
			<text class="app-slogan">确认使用微信账号登录</text>
		</view>
		<view class="login">
			<button class="button wechat" :disabled="wxLoginLoading" hover-class="wechat-hover" @tap="handleConfirm">
				{{ wxLoginLoading ? '正在登录...' : '确认登录' }}
			</button>
			<button class="button cancel" hover-class="cancel-hover" @tap="handleCancel">取消登录</button>
		</view>

		<!-- 登录成功弹窗 -->
		<view class="success-overlay" v-if="showSuccessModal" @click.stop>
			<view class="success-modal">
				<text class="success-title">登录成功</text>
				<text class="success-desc">请返回浏览器</text>
				<view class="success-divider"></view>
				<view class="success-btn" @click="handleReturnToBrowser">确定</view>
			</view>
		</view>
	</view>
</template>

<script>
export default {
	name: 'H5Login',
	data() {
		return {
			wxLoginLoading: false,
			code: '',
			h5State: '',
			showSuccessModal: false,
			navPadTop: 44,
			navContentHeight: 44
		}
	},
	onLoad(options) {
		this.h5State = options.state || ''
		console.log('[H5Login] 收到H5 state:', this.h5State)
		this.initNavLayout();
	},
	onReady() {
		this.initNavLayout();
	},
	created() {
		this.initNavLayout();
		// #ifdef MP-WEIXIN
		this.getWxLoginCode();
		// #endif
	},
	methods: {
		initNavLayout() {
			const systemInfo = uni.getSystemInfoSync();
			const statusBar = systemInfo.statusBarHeight || 44;
			this.navPadTop = statusBar;
			this.navContentHeight = 44;
			// #ifdef MP-WEIXIN
			try {
				const menu = uni.getMenuButtonBoundingClientRect();
				if (menu && menu.height && menu.top) {
					this.navPadTop = menu.top;
					this.navContentHeight = menu.height;
				}
			} catch (e) {}
			// #endif
		},

		async getWxLoginCode() {
			// #ifdef MP-WEIXIN
			try {
				const res = await uni.login();
				this.code = res.code;
				console.log("[H5Login] 微信登录code:", this.code);
			} catch (err) {
				console.error('[H5Login] 获取微信登录code失败:', err);
			}
			// #endif
		},

		handleConfirm() {
			if (this.wxLoginLoading) return;
			this.wxLoginLoading = true;

			// #ifdef MP-WEIXIN
			this.doWxLogin();
			// #endif

			// #ifndef MP-WEIXIN
			// 非小程序端兜底
			this.wxLoginLoading = false;
			uni.showToast({ title: '请在小程序中登录', icon: 'none' });
			// #endif
		},

		// 小程序微信登录（h5State 传给后端，由后端自动缓存 state→token）
		doWxLogin() {
			var vm = this;
			var loginParams = {
				code: this.code
			};

			// 附加推荐人ID（如果有）
			var fxUserId = uni.getStorageSync('fx_user_id');
			if (fxUserId) {
				loginParams.FxUserId = parseInt(fxUserId);
			}

			// 将 H5 state 一并传给后端，后端在完成登录/注册后自动缓存 state→token
			if (vm.h5State) {
				loginParams.h5State = vm.h5State;
			}

			console.log('[H5Login] 微信登录参数:', loginParams);

			this.$post('/user/auth/wxLogin', loginParams, {
				loadingText: '登录中...',
				timeout: 15000
			}).then(function (res) {
				console.log('[H5Login] 微信登录成功');
				vm.onLoginComplete();
			}).catch(function (err) {
				vm.wxLoginLoading = false;
				console.error('[H5Login] 微信登录请求失败:', err);
				uni.showToast({
					title: err.message || '登录失败，请重试',
					icon: 'none',
					duration: 2000
				});
			});
		},

		// 登录完成 — 展示成功弹窗
		onLoginComplete() {
			this.wxLoginLoading = false;
			this.showSuccessModal = true;
			console.log('[H5Login] 登录流程完成，展示成功弹窗');
		},

		// 点击弹窗确定按钮 — 退出小程序，返回浏览器
		handleReturnToBrowser() {
			// #ifdef MP-WEIXIN
			wx.exitMiniProgram({
				success: function () {
					console.log('[H5Login] 退出小程序成功');
				},
				fail: function (err) {
					console.error('[H5Login] 退出小程序失败:', err);
					// 兜底：跳转首页
					uni.reLaunch({ url: '/pages/index/index' });
				}
			});
			// #endif

			// #ifndef MP-WEIXIN
			uni.reLaunch({ url: '/pages/index/index' });
			// #endif
		},

		handleCancel() {
			var vm = this;
			uni.showModal({
				title: '提示',
				content: '确定要取消登录吗？',
				success: function (res) {
					if (res.confirm) {
						// #ifdef MP-WEIXIN
						wx.exitMiniProgram({
							success: function () {
								console.log('[H5Login] 取消登录，退出小程序成功');
							},
							fail: function () {
								uni.reLaunch({ url: '/pages/index/index' });
							}
						});
						// #endif
						// #ifndef MP-WEIXIN
						uni.reLaunch({ url: '/pages/index/index' });
						// #endif
					}
				}
			});
		}
	}
}
</script>

<style lang="scss" scoped>
/* 页面根节点铺满：scoped 里的 page 选择器会被编译成 page[data-v-xxx]，
   而 page 节点没有该属性，小程序端规则不生效 → 页面高度塌陷成内容高度，
   .logo 的 flex:1 失效，内容与按钮整体贴顶（H5 因页面容器自带高度看不出问题）。
   这里直接用 100vh 锁死视口高度，H5 / 小程序表现一致。 */
.viewport {
	display: flex;
	flex-direction: column;
	height: 100vh;
	padding: 0 40rpx;
	box-sizing: border-box;
	background-color: #ffffff;
}

.navbar {
	width: 100%;
	flex-shrink: 0;
	box-sizing: content-box;
}

.navbar-inner {
	display: flex;
	align-items: center;
	justify-content: center;
}

.nav-title {
	font-size: 34rpx;
	font-weight: 600;
	color: #333;
	line-height: 1;
}

/* 信息区占满导航栏与按钮之间的剩余空间并居中，形成「上方信息、底部按钮」的两段式布局
   （对齐微信支付页：标题与金额在上半区居中，操作按钮贴在底部）。 */
.logo {
	flex: 1;
	min-height: 0;
	text-align: center;
	display: flex;
	flex-direction: column;
	align-items: center;
	justify-content: center;

	image {
		width: 120rpx;
		height: 120rpx;
		border-radius: 20rpx;
	}
}

.app-name {
	font-size: 40rpx;
	font-weight: bold;
	color: #333;
	margin-top: 10rpx;
	margin-bottom: 10rpx;
}

.app-slogan {
	font-size: 28rpx;
	color: #999;
}

/* 按钮区贴在底部，不再用 margin-top 硬撑（原来固定在内容下方，设备变高时位置会飘） */
.login {
	display: flex;
	flex-direction: column;
	flex-shrink: 0;
	/* 拉满 100vh 后底部按钮要避开 iPhone 底部指示条 */
	padding: 0 40rpx calc(60rpx + env(safe-area-inset-bottom));
}

.button {
	display: flex;
	align-items: center;
	justify-content: center;
	width: 100%;
	height: 96rpx;
	line-height: 96rpx;
	font-size: 32rpx;
	/* 对齐微信支付页：小圆角、无投影（原来是 72rpx 胶囊 + 浅灰投影） */
	border-radius: 16rpx;
	border: none;
	padding: 0;
	box-shadow: none;
}

.button::after {
	border: none;
}

.wechat {
	background-color: #06c05f;
	color: #fff;
}

.wechat[disabled] {
	opacity: 0.6;
}

.wechat-hover {
	background-color: #05ad55;
}

/* 「取消登录」对齐支付页的「返回 App」：白底 + 同色描边 + 同色文字（原来白底黑字浅灰边） */
.cancel {
	background-color: #fff;
	color: #06c05f;
	margin-top: 32rpx;
	border: 2rpx solid #06c05f;
}

.cancel-hover {
	background-color: #f7f7f7;
}

/* ========== 登录成功弹窗 ========== */
.success-overlay {
	position: fixed;
	top: 0;
	left: 0;
	right: 0;
	bottom: 0;
	background-color: rgba(0, 0, 0, 0.5);
	display: flex;
	align-items: center;
	justify-content: center;
	z-index: 1000;
}

.success-modal {
	width: 560rpx;
	background-color: #ffffff;
	border-radius: 20rpx;
	padding: 60rpx 40rpx 40rpx;
	display: flex;
	flex-direction: column;
	align-items: center;
}

.success-title {
	font-size: 36rpx;
	font-weight: 700;
	color: #333333;
	margin-bottom: 16rpx;
}

.success-desc {
	font-size: 28rpx;
	color: #999999;
	margin-bottom: 40rpx;
}

.success-divider {
	width: 100%;
	height: 1rpx;
	background-color: #eeeeee;
	margin-bottom: 40rpx;
}

.success-btn {
	width: 100%;
	height: 80rpx;
	line-height: 80rpx;
	text-align: center;
	font-size: 32rpx;
	font-weight: 500;
	color: #07c160;
	border-radius: 40rpx;
	background-color: #f0faf4;
}

.success-btn:active {
	background-color: #e0f5e8;
}
</style>
