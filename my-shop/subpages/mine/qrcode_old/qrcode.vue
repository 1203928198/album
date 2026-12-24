<template>
  <!-- 最外层容器：灰色背景，占满全屏 -->
  <view class="container">
	  
	<view class="boxs">
		<!-- 白色卡片主体 -->
		<view class="card">
		  <!-- 顶部绿色渐变区域 -->
		  <view class="card-header">
		    <view class="header-icon"></view>
		    <text class="header-title">我的相册共享二维码</text>
		    <text class="header-subtitle">扫码可免费一键转图</text>
		  </view>
		
		  <!-- 头像区域 -->
		  <view class="avatar-wrap">
		    <image :src="userInfo.userAvatar || '/static/logo.jpg'" class="avatar" mode="aspectFill"></image>
		  </view>
		
		  <!-- 昵称 -->
		  <view class="nickname">
			  {{ userInfo.nickname || '微微云相册' }}
		  </view>
		
		  <!-- 二维码区域 -->
		  <view class="qrcode-wrap">
		    <!-- <image class="qrcode" src="/static/qrcode.png" mode="aspectFill"></image> -->
			<image
				v-if="qrCodeUrl && !qrCodeLoading && !qrCodeError"
				:src="qrCodeUrl"
				class="qrcode"
				mode="aspectFit"
				@load="handleQrCodeLoad"
				@error="handleQrCodeError"
			></image>
			<view v-else class="poster-qrcode-placeholder" @click="qrCodeError ? generateQrCode(true) : null">
				<text>{{ qrCodeError ? '二维码加载失败，点击重试' : '二维码生成中...' }}</text>
			</view>
		  </view>
		
		  <!-- 底部提示文字 -->
		  <view class="tip">
		    <image class="tip-icon" src="../static/wechat.png" mode="aspectFill"></image>
		    <text>扫码关注我的相册吧!</text>
		  </view>
		</view>
		
		<!-- 装饰圆点（模拟设计中的彩色圆点） -->
		<view class="decorate-dot dot-1"></view>
		<view class="decorate-dot dot-2"></view>
		<view class="decorate-dot dot-3"></view>
		<view class="decorate-dot dot-4"></view>
		<view class="decorate-dot dot-5"></view>
		<view class="decorate-dot dot-6"></view>
		<view class="decorate-dot dot-7"></view>
		
		<!-- 分页指示器 -->
		<view class="indicator">
		  <view class="indicator-item inactive"></view>
		  <view class="indicator-item active"></view>
		</view>
		
		
	</view>
	<!-- 底部操作栏 -->
	<view class="bottom-bar">
	  <view class="collect-btn">
	    <!-- 【2026-10-26 构建修复，与本次「Web 页面尺寸微调」需求无业务关系】
	         该行工作区曾被改成 ../subpages/mine/static/sc.png：本文件位于 subpages/mine/qrcode_old/，
	         相对解析结果是 subpages/mine/qrcode_old/../subpages/mine/static/sc.png → 不存在，
	         H5 生产构建直接报 Module not found: Can't resolve '../subpages/mine/static/sc.png'，
	         即整个 H5 包都打不出来（小程序端图片路径不参与模块解析，所以只有 web 受影响）。
	         现恢复为 HEAD 里的 ../static/sc.png（= subpages/mine/static/sc.png，文件确实存在）。 -->
	    <image class="collect-icon" src="../static/sc.png" mode="aspectFill"></image>
	    <text>微信收藏</text>
	  </view>
	  <view class="save-btn" @click="save">
	    <text>保存到相册</text>
	  </view>
	</view>
	<ShareModal  ref="shareModal" :userInfo="userInfo" :stats="shareStats" :products="shareProductImages" />
  </view>
</template>

<script>
	import ShareModal from "@/components/ShareModal/ShareModal.vue";
export default {
	components: {
		ShareModal
	},
  data() {
    return {
		userInfo:{},
		generatedQrCode:'',
		shareModalReady:false
	}
  },
  computed:{
	  shareStats() {
	  	return {
	  		newCount: 0,
	  		hotCount: 0
	  	};
	  },
	  shareProductImages() {
	  	return [];
	  },
	  qrCodeUrl() {
	  	// generatedQrCode 已经 normalize 过，直接使用；其他来源才需要 normalize
	  	if (this.generatedQrCode) {
	  		return this.generatedQrCode;
	  	}
	  	const raw = (this.userInfo && (this.userInfo.shopQrCode || this.userInfo.shop_qr_code)) || '';
	  	const normalized = this.normalizeFileUrl(raw);
	  	if (this.showPoster && !normalized) return '';
	  	return normalized || 'https://api.qrserver.com/v1/create-qr-code/?size=150x150&data=https://myshop.com';
	  }
  },
  onLoad() {
		this.userInfo = uni.getStorageSync('userInfo') || {};
		this.info();
  },
  onShow() {
		this.info();
  },
  onReady() {
  	setTimeout(() => { this.shareModalReady = true; }, 100);
  },
  methods: {
	  normalizeFileUrl(v) {
	  	if (!v) return '';
	  	const raw = String(v).trim();
	  	if (!raw) return '';
	  	if (raw.startsWith('data:image/')) return raw;
	  	const toHttps = (u) => {
	  		let out = String(u || '').trim();
	  		out = out.replace(/^http:\/\//i, 'https://');
	  		out = out.replace(/^(https:\/\/[^\/:]+):8000(\/|$)/i, '$1$2');
	  		return out;
	  	};
	  	if (/^https?:\/\//i.test(raw)) return toHttps(raw);
	  	if (raw.startsWith('/static/')) return raw;
	  	let path = raw;
	  	path = path.replace(/^\/api\/files\/?/i, '');
	  	path = path.replace(/^api\/files\/?/i, '');
	  	path = path.replace(/^\/files\/?/i, '');
	  	path = path.replace(/^files\/?/i, '');
	  	path = path.replace(/^\/uploads\/?/i, '');
	  	path = path.replace(/^uploads\/?/i, '');
	  	path = path.replace(/^\/+/, '');
	  	const baseRaw = String(uploadUrl || '').endsWith('/') ? String(uploadUrl || '') : `${String(uploadUrl || '')}/`;
	  	return `${baseRaw}${path}`;
	  },
	  handleQrCodeLoad() {
	  	this.qrCodeLoading = false;
	  	this.qrCodeError = false;
	  },
	  handleQrCodeError() {
	  	this.qrCodeLoading = false;
	  	this.qrCodeError = true;
	  	if (this.qrCodeRetryCount >= 1) return;
	  	this.qrCodeRetryCount += 1;
	  	setTimeout(() => {
	  		this.generateQrCode(true);
	  	}, 400);
	  },
	  save(){
		  if (this.$refs.shareModal && this.$refs.shareModal.openPoster) {
		  	this.$refs.shareModal.handleSavePoster();
		  }
	  },
	  async info() {
	  	try {
	  		const data = await this.$get("/user/profile", {}, {
	  			showLoading: false,
	  		});

	  		if (data && data.data) {
	  			let avatarUrl = 'https://foruda.gitee.com/avatar/1712499563041832938/964290_cjlgb_1712499563.png';

	  			if (data.data.avatarName) {
	  				avatarUrl = `${uploadUrl}${data.data.avatarName.replace(/\/uploads\//g, '')}`;
	  			}

	  			this.userInfo = {
	  				...data.data,
	  				userAvatar: avatarUrl
	  			};
	  		}
	  	} catch (err) {
	  		console.error('[qrcode] info error:', err);
	  	}
	  }
	  
  }
}
</script>

<style scoped>
/* 全局样式重置 */


/* 最外层容器：全屏灰色背景 */
.container {
  width: 100vw;
  min-height: 100vh;
  background-color:rgba(0, 0, 0, 0.6);
  overflow: hidden;
  
}
.boxs{
	width: 80%;
	height: 70vh;
	margin: 50rpx auto;
	background: #fff;
	border-radius: 30rpx;
	position: relative;
	box-sizing: border-box;
	position: relative;
	overflow: hidden;
}

/* 白色卡片主体 */
.card {
  width: 80%;
  background-color: #ffffff;
  border-radius: 24rpx;
  box-shadow: 0 8rpx 32rpx rgba(0, 0, 0, 0.08);
  display: flex;
  flex-direction: column;
  align-items: center;
  padding-bottom: 60rpx;
  position: relative;
  overflow: hidden;
  margin: 60rpx auto;
  z-index: 1000;
}

/* 顶部绿色渐变区域 */
.card-header {
  width: 100%;
  height: 320rpx;
  background: linear-gradient(135deg, #49c167 0%, #49c167 100%);
  border-radius: 0 0 60% 60% / 0 0 80rpx 80rpx;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  position: relative;
}

/* 顶部小图标（双三角） */
.header-icon {
  width: 80rpx;
  height: 40rpx;
  background: url('data:image/svg+xml;utf8,<svg viewBox="0 0 100 50" xmlns="http://www.w3.org/2000/svg"><path d="M20 50 L50 0 L80 50 Z" fill="white" opacity="0.9"/><path d="M40 50 L70 0 L100 50 Z" fill="white" opacity="0.7"/></svg>') no-repeat center;
  background-size: contain;
  margin-bottom: 20rpx;
}

/* 顶部主标题 */
.header-title {
  font-size: 32rpx;
  font-weight: 500;
  color: #ffffff;
  line-height: 1.4;
}

/* 顶部副标题 */
.header-subtitle {
  font-size: 28rpx;
  color: #ffffff;
  line-height: 1.4;
  margin-top: 8rpx;
}

/* 头像容器（覆盖在绿色区域下方） */
.avatar-wrap {
  width: 140rpx;
  height: 140rpx;
  border-radius: 50%;
  background-color: #ffffff;
  margin-top: -70rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: 0 4rpx 12rpx rgba(0, 0, 0, 0.06);
  z-index: 10;
  border:1px solid #fff;
}

/* 头像 */
.avatar {
  width: 130rpx;
  height: 130rpx;
  border-radius: 50%;
}

/* 昵称 */
.nickname {
  font-size: 40rpx;
  font-weight: 500;
  color: #333333;
  margin-top: 30rpx;
  line-height: 1;
}

/* 二维码容器 */
.qrcode-wrap {
  width: 280rpx;
  height: 280rpx;
  margin-top: 40rpx;
  display: flex;
  align-items: center;
  justify-content: center;
}

/* 二维码 */
.qrcode {
  width: 100%;
  height: 100%;
}

/* 底部提示文字 */
.tip {
  display: flex;
  align-items: center;
  margin-top: 30rpx;
  font-size: 28rpx;
  color: #999999;
  line-height: 1;
}

/* 微信图标 */
.tip-icon {
  width: 40rpx;
  height: 32rpx;
  margin-right: 12rpx;
}

/* 装饰圆点 */
.decorate-dot {
  position: absolute;
  border-radius: 50%;
  opacity: 0.6;
  filter: blur(9rpx);
}
.dot-1 {
  width: 40rpx;
  height: 40rpx;
  background-color: #3dd269;
  top: 580rpx;
  left: 20rpx;
}
.dot-2 {
  width: 80rpx;
  height: 80rpx;
  background-color: #3dd269;
  bottom: 180rpx;
  left: 20rpx;
}
.dot-3 {
  width: 60rpx;
  height: 60rpx;
  background-color: #87ceeb;
  bottom: 20rpx;
  left: 380rpx;
}
.dot-4 {
  width: 30rpx;
  height: 30rpx;
  background-color: #ffb347;
  top: 520rpx;
  left: 60rpx;
}
.dot-5 {
  width: 80rpx;
  height: 80rpx;
  background-color: #ffb347;
  bottom: 260rpx;
  right: -40rpx;
}
.dot-6 {
  width: 70rpx;
  height: 70rpx;
  background-color: #ffd700;
  bottom: 30rpx;
  right: 280rpx;
}
.dot-7 {
  width: 160rpx;
  height: 160rpx;
  background-color: #87e8de;
  bottom: -50rpx;
  right: -40rpx;
  border-radius: 80rpx;
}

/* 分页指示器 */
.indicator {
  display: flex;
  align-items: center;
  margin-top: 30rpx;
}
.indicator-item {
  width: 90rpx;
  height: 90rpx;
  border-radius: 50%;
  margin: 0 8rpx;
}
.indicator-item.active {
  background-color: #ffffff;
}
.indicator-item.inactive {
  background-color: #cccccc;
}

/* 底部操作栏 */
.bottom-bar {
  width: 80%;
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin: 60rpx auto 0;
  box-sizing: border-box;
}

/* 微信收藏按钮 */
.collect-btn {
	
  display: flex;
  flex-direction: column;
  align-items: center;
  color: #ffffff;
  font-size: 28rpx;
}
.collect-icon {
  width: 50rpx;
  height: 50rpx;
  margin-bottom: 8rpx;
}

/* 保存到相册按钮 */
.save-btn {
  width: 60vw;
  height: 90rpx;
  background: linear-gradient(135deg, #49c167 0%, #49c167 100%);
  border-radius: 45rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #ffffff;
  font-size: 32rpx;
  font-weight: 500;
}
</style>