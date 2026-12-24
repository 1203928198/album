<template>
  <view class="workbench-page">
    <view class="workbench-top" :style="{paddingTop:statusBarHeight+'px'}">
      <view class="workbench-nav"><view class="workbench-nav-spacer"></view><text>工作台</text><view @click="moreDataBtn('/subpages/mine/settings/settings')"><u-icon name="setting" size="38" color="#fff" /></view></view>
      <view class="workbench-profile" @click="moreDataBtn('/subpages/shop/decorateShop/editShopInfo')"><u-avatar :src="avatarUrl" :size="88" /><view><text class="workbench-name">{{displayNickname}}</text><text class="workbench-sub">{{isSeller ? '卖家工作台' : '买家工作台'}}</text></view><text class="workbench-switch" @click.stop="toggleSellerStatus(!isSeller)">{{isSeller ? '切换买家' : '切换卖家'}}</text></view>
      <view v-if="isSeller" class="workbench-stats">
        <view class="workbench-stat-item" v-for="item in statsData" :key="item.label" @click="moreDataBtnTwo('/subpages/mine/moredata/moredata')"><text class="workbench-stat-value">{{item.value}}</text><text>{{item.label}}</text></view>
        <view class="workbench-stats-more" @click="moreDataBtnTwo('/subpages/mine/moredata/moredata')">
          <text>更多</text>
          <u-icon class="workbench-more-icon" name="arrow-right" size="20" color="#fff" />
        </view>
      </view>
    </view>
    <view class="workbench-content">
      <view class="workbench-card workbench-shortcuts"><view v-for="item in shortcuts" :key="item.title" @click="openShortcut(item)">
        <view v-if="item.action==='qrcode'" class="workbench-qrcode-icon">
          <view class="workbench-qrcode-finder workbench-qrcode-finder--top-left"></view>
          <view class="workbench-qrcode-finder workbench-qrcode-finder--top-right"></view>
          <view class="workbench-qrcode-finder workbench-qrcode-finder--bottom-left"></view>
          <view class="workbench-qrcode-dots"></view>
        </view>
        <u-icon v-else :name="item.icon" size="48" color="#3475f5" /><text>{{item.title}}</text>
      </view></view>
      <view v-if="isSeller" class="workbench-membership" :class="{ 'workbench-membership--active': isVip }" @click="vipBtn">
        <view class="workbench-membership-info">
          <image v-if="!isVip" class="workbench-membership-icon" src="/static/mine/advertisement-icon1.png" mode="aspectFit" />
          <image v-else class="workbench-membership-icon workbench-membership-icon--vip" :src="currentPackageIconUrl || '/static/mine/vip-icon.png'" mode="aspectFit" />
          <view v-if="isVip" class="workbench-membership-text">
            <text class="workbench-membership-name">{{ currentPackageName || 'VIP会员' }}</text>
            <text class="workbench-membership-expiry">{{ formatVipExpireDate }} 到期</text>
          </view>
          <text v-else class="workbench-membership-promo">开通VIP尊享40+会员权益〉</text>
        </view>
        <view class="workbench-ad-action"><text>{{ isVip ? '立即续费' : '开通会员' }}</text><image src="/static/mine/advertisement-icon2.png" /></view>
      </view>
      <view class="workbench-card"><view class="workbench-section"><text>我的订单</text><text @click="goorder(0)">全部订单 ›</text></view><view class="workbench-orders"><view v-for="(item,index) in orderItems" :key="item.text" @click="goorder(index+1)"><image :src="item.icon" mode="aspectFit" /><text>{{item.text}}</text></view></view></view>
      <view v-if="isSeller && bannerSrc" class="workbench-agent-banner" :style="{ height: Math.round(bannerRatio * 702) + 'rpx' }" @click="moreDataBtn('/subpages/kami/buyCard')">
        <image v-if="bannerMounted" class="workbench-agent-image" :key="bannerMountKey" :src="bannerSrc" mode="aspectFill" :data-src="bannerSrc" @load="handleBannerLoad" @error="handleMineBannerError" />
      </view>
      <view class="workbench-card"><view class="workbench-section"><text>常用应用</text><text v-if="isSeller" @click="moreDataBtn('/subpages/mine/moreApps/moreApps')">更多应用 ›</text></view><view class="workbench-apps"><view v-for="item in workbenchApps" :key="item.text" @click="openWorkbenchApp(item)"><u-icon v-if="item.isUicon" :name="item.icon || 'grid'" size="44" :color="isSeller ? '#555' : (item.color || '#3475f5')" /><image v-else :src="item.icon" mode="aspectFit" /><text>{{item.text}}</text></view></view></view>
      <view v-if="isSeller" class="workbench-boost" @click="goSyncBoost">
        <view class="workbench-boost-info">
          <text class="workbench-boost-title">同步加速套餐</text>
          <text class="workbench-boost-sub" v-if="hasActiveSyncBoost">向量同步优先 · 剩余 {{ syncBoostInfo.remainingDays }} 天</text>
          <text class="workbench-boost-sub" v-else>向量同步优先 · 更快上架</text>
        </view>
        <view class="workbench-ad-action" :class="{ 'workbench-ad-action--renew': hasActiveSyncBoost }"><text>{{ hasActiveSyncBoost ? '立即续费' : '立即开通' }}</text><image src="/static/mine/advertisement-icon2.png" /></view>
      </view>
      <view class="workbench-card workbench-links"><view @click="onCustomerServiceTap"><text>联系客服</text><text>›</text></view></view>
      <view class="workbench-card">
        <view class="workbench-section"><text>用户协议</text></view>
        <view class="workbench-links">
          <view @click="navigateToUserAgreement"><text>用户服务协议</text><text>›</text></view>
          <view @click="navigateToPrivacyPolicy"><text>用户隐私协议</text><text>›</text></view>
        </view>
      </view>
    </view>
    <VipRelease ref="vip_release" />
    <storage-quota-modal v-model="showStorageQuota" :used-bytes="storageUsedBytes" :total-bytes="storageTotalBytes" />
    <ShareModal v-if="shareModalReady" ref="shareModal" :userInfo="userInfo" :stats="shareStats" :products="shareProductImages" />
    <LoginGuide :visible="showLoginGuide" :title="loginGuideTitle" :description="loginGuideDesc" :showClose="true" :showJiguangLogin="true" @close="showLoginGuide=false" @login-success="handleLoginSuccess" />
	<!-- 网页版弹窗 -->
	<u-popup v-model="showDownloadPopup" mode="center" border-radius="24" width="80%">
		<view class="link-popup-container mine-link-popup" style="padding: 40rpx;">
			<view class="popup-header" style="margin-bottom: 30rpx;">
				<view class="popup-title">
					<view class="computer-icon popup-computer-icon" style="--computer-icon-color: #3576f5;"></view>
					<text style="font-size: 32rpx; font-weight: bold;">{{ normalizedDownloadTitle }}</text>
				</view>
				<view class="popup-close-trigger" @tap.stop="showDownloadPopup = false">
					<u-icon name="close" size="28"></u-icon>
				</view>
			</view>
			<view class="mine-popup-body" style="display: flex; flex-direction: column; align-items: center; padding: 20rpx 0;">
				<image :src="downloadConfig.imageUrl" style="width: 160rpx; height: 160rpx; border-radius: 30rpx; margin-bottom: 30rpx;"></image>
				<text style="font-size: 28rpx; color: #333; margin-bottom: 10rpx;">{{ normalizedDownloadTitle }}</text>
				<text style="font-size: 24rpx; color: #999; margin-bottom: 40rpx;">{{ downloadConfig.description }}</text>
				<button class="save-btn mine-popup-btn" style="width: 100%;" @click="copyDownloadLink">{{ normalizedDownloadButtonText }}</button>
			</view>
		</view>
	</u-popup>

	<!-- 关注公众号弹窗 -->
	<u-popup v-model="showFollowPopup" mode="center" border-radius="24" width="80%">
		<view class="link-popup-container mine-link-popup" style="padding: 40rpx;">
			<view class="popup-header" style="margin-bottom: 30rpx;">
				<view class="popup-title">
					<u-icon name="weixin-fill" size="40" style="color: #07c160; margin-right: 10rpx;"></u-icon>
					<text style="font-size: 32rpx; font-weight: bold;">{{ followConfig.title }}</text>
				</view>
				<view class="popup-close-trigger" @tap.stop="showFollowPopup = false">
					<u-icon name="close" size="28"></u-icon>
				</view>
			</view>
			<view class="mine-popup-body" style="display: flex; flex-direction: column; align-items: center; padding: 20rpx 0;">
				<image :src="followQrCodeUrl" style="width: 320rpx; height: 320rpx; margin-bottom: 30rpx;" mode="aspectFit" :show-menu-by-longpress="true"></image>
				<text style="font-size: 26rpx; color: #666; text-align: center; line-height: 1.6;">
					{{ followConfig.guideText }}
				</text>
				<button class="save-btn mine-popup-btn" style="width: 100%; margin-top: 40rpx; background-color: #07c160;" @click="saveQrcode">保存二维码</button>
			</view>
		</view>
	</u-popup>

	<u-popup v-model="showNicknamePopup" mode="center" border-radius="24" width="84%">
		<view style="padding: 30rpx;">
			<view style="font-size: 32rpx; font-weight: bold;">设置昵称</view>
			<view style="margin-top: 20rpx;">
				<!-- #ifdef MP-WEIXIN -->
				<input type="nickname" v-model="nicknameInput" placeholder="点击输入框后可使用微信昵称"
					style="height: 80rpx; border: 1rpx solid #e5e5e5; border-radius: 12rpx; padding: 0 20rpx; font-size: 28rpx;" />
				<!-- #endif -->
				<!-- #ifndef MP-WEIXIN -->
				<input type="text" v-model="nicknameInput" placeholder="请输入昵称"
					style="height: 80rpx; border: 1rpx solid #e5e5e5; border-radius: 12rpx; padding: 0 20rpx; font-size: 28rpx;" />
				<!-- #endif -->
			</view>
			<view style="display: flex; justify-content: flex-end; gap: 20rpx; margin-top: 26rpx;">
				<button @click="showNicknamePopup = false"
					style="height: 72rpx; line-height: 72rpx; font-size: 28rpx; padding: 0 28rpx; border-radius: 12rpx; background: #f3f3f3; color: #333;">取消</button>
				<button @click="submitNickname"
					style="height: 72rpx; line-height: 72rpx; font-size: 28rpx; padding: 0 28rpx; border-radius: 12rpx; background: #3576f5; color: #fff;">保存</button>
			</view>
		</view>
	</u-popup>
	
    <AppTabBar active-path="subpages/account/workbench" />
  </view>
</template>
<script>
import minePage from "@/utils/minePageOptions.js";
import LoginGuide from "@/components/LoginGuide/LoginGuide.vue";
import ShareModal from "@/components/ShareModal/ShareModal.vue";
import VipRelease from "@/components/Vip/release";
import StorageQuotaModal from "@/components/storage-quota-modal/storage-quota-modal.vue";
export default {
  ...minePage,
  name:'WorkbenchPage',
  components: { LoginGuide, ShareModal, VipRelease, StorageQuotaModal },
  computed: {
    ...minePage.computed,
    shortcuts() { return [
      {title:'发布商品',icon:'bag-fill',url:'/subpages/shop/addProduct/addProduct',sellerOnly:true},
      {title:'我的相册',icon:'photo',action:'shop',sellerOnly:true},
      {title:'我的钱包',icon:'rmb-circle-fill',url:'/subpages/mine/mywallet/mywallet'},
      {title:'推荐返佣',icon:'share',url:'/subpages/mine/recommended/recommended'},
      {title:'二维码',action:'qrcode',sellerOnly:true}
    ].filter(item => !item.sellerOnly || this.isSeller); },
    workbenchApps() {
      // 与“我的”保持一致：卖家沿用配置过滤后的经营入口，买家仅显示收货地址。
      return this.isSeller ? this.visibleOtherItems : [
        {text:'收货地址',icon:'map',isUicon:true,color:'#555',action:'address'}
      ];
    }
  },
  methods: {
    ...minePage.methods,
    goBack() { if (getCurrentPages().length>1) uni.navigateBack(); else this.goToMine(); },
    goToMine() { uni.switchTab({url:'/pages/mine/mine'}); },
    navigateToUserAgreement() { uni.navigateTo({url:'/subpages/agreement/user-agreement'}); },
    navigateToPrivacyPolicy() { uni.navigateTo({url:'/subpages/agreement/privacy-policy'}); },
    openShortcut(item) { if (item.action==='qrcode') this.openSharePoster(); else if (item.action==='shop') this.goToUser(); else this.moreDataBtn(item.url); },
    openWorkbenchApp(item) { if (item.action==='address') this.goToAddressManage(); else this.goOther(item); }
  }
};
</script>
<style scoped lang="scss">
.workbench-page { min-height:100vh; box-sizing:border-box; background:#f3f5f8; padding-bottom:calc(50px + 40rpx + env(safe-area-inset-bottom)); }
.workbench-nav-spacer { width:38rpx; }
.workbench-top { background:#252e50; color:#fff; border-radius:0 0 32rpx 32rpx; padding:0 30rpx 72rpx; }
.workbench-nav { display:flex; justify-content:space-between; align-items:center; height:94rpx; font-size:34rpx; font-weight:600; }
.workbench-profile { display:flex; gap:22rpx; align-items:center; margin:30rpx 0; }
.workbench-profile>view { display:flex; flex-direction:column; flex:1; }
.workbench-name { font-size:32rpx; font-weight:600; }.workbench-sub { margin-top:12rpx; color:#c4cbe0; font-size:24rpx; }.workbench-switch { font-size:23rpx; padding:14rpx 18rpx; border:1rpx solid #6e7898; border-radius:28rpx; }
.workbench-stats { display:flex; justify-content:space-around; text-align:center; padding:18rpx 0; }
.workbench-stats>view { display:flex; flex-direction:column; font-size:23rpx; gap:12rpx; }.workbench-stat-value { font-size:34rpx; font-weight:600; }
.workbench-stat-item { flex:1; min-width:0; align-items:center; padding:0 8rpx; }.workbench-stat-item>text { max-width:100%; white-space:nowrap; overflow:hidden; text-overflow:ellipsis; }
.workbench-stats>.workbench-stats-more { flex:0 0 auto; align-items:center; justify-content:space-between; padding:0 12rpx; border-left:2rpx solid rgba(255,255,255,.25); color:#fff; font-size:24rpx; }
.workbench-more-icon { padding:3rpx; border:3rpx solid #fff; border-radius:100rpx; }
.workbench-content { padding:0 24rpx; margin-top:-42rpx; position:relative; }.workbench-card { background:#fff; border-radius:20rpx; margin-bottom:22rpx; overflow:hidden; }
.workbench-shortcuts { display:flex; padding:30rpx 8rpx; }.workbench-shortcuts>view { flex:1; display:flex; align-items:center; gap:14rpx; flex-direction:column; font-size:24rpx; }
.workbench-qrcode-icon { position:relative; width:48rpx; height:48rpx; flex-shrink:0; color:#3475f5; }
.workbench-qrcode-finder { position:absolute; width:21rpx; height:21rpx; box-sizing:border-box; border:3rpx solid currentColor; border-radius:2rpx; display:flex; align-items:center; justify-content:center; }
.workbench-qrcode-finder::after { content:''; width:7rpx; height:7rpx; background:currentColor; }
.workbench-qrcode-finder--top-left { top:0; left:0; }.workbench-qrcode-finder--top-right { top:0; right:0; }.workbench-qrcode-finder--bottom-left { bottom:0; left:0; }
.workbench-qrcode-dots { position:absolute; right:0; bottom:0; width:21rpx; height:21rpx; background-image:linear-gradient(currentColor,currentColor),linear-gradient(currentColor,currentColor),linear-gradient(currentColor,currentColor),linear-gradient(currentColor,currentColor); background-size:7rpx 14rpx,14rpx 7rpx,7rpx 7rpx,7rpx 7rpx; background-position:left top,right bottom,right top,center center; background-repeat:no-repeat; }
.workbench-membership { display:flex; align-items:center; justify-content:space-between; gap:16rpx; background:url('/static/mine/cardbg.png') center / 100% 100% no-repeat; color:#4d2815; border-radius:16rpx; padding:26rpx 24rpx; margin-bottom:22rpx; font-size:24rpx; font-weight:bold; }
.workbench-membership--active { background:linear-gradient(135deg,#fff9e6 0%,#ffe4a0 50%,#ffd700 100%); }
.workbench-membership-info { display:flex; align-items:center; flex:1; min-width:0; gap:16rpx; }
.workbench-membership-icon { width:40rpx; height:30rpx; flex-shrink:0; }.workbench-membership-icon--vip { width:36rpx; height:36rpx; }
.workbench-membership-text { display:flex; flex-wrap:wrap; align-items:baseline; gap:8rpx 12rpx; min-width:0; }
.workbench-membership-name { font-size:26rpx; word-break:break-all; }.workbench-membership-expiry { font-size:22rpx; color:#8b6914; }.workbench-membership-promo { font-size:24rpx; }
.workbench-ad-action { display:flex; align-items:center; flex-shrink:0; font-size:24rpx; }.workbench-ad-action image { width:34rpx; height:34rpx; margin-left:8rpx; }
.workbench-boost { display:flex; align-items:center; justify-content:space-between; gap:16rpx; padding:26rpx 24rpx; margin-bottom:22rpx; border-radius:16rpx; background:linear-gradient(135deg,#ff9a56 0%,#ff6a00 100%); color:#fff; font-weight:bold; box-shadow:0 6rpx 16rpx rgba(255,106,0,.25); }
.workbench-boost-info { display:flex; flex-direction:column; flex:1; min-width:0; }.workbench-boost-title { font-size:30rpx; }.workbench-boost-sub { margin-top:6rpx; font-size:22rpx; color:rgba(255,255,255,.85); font-weight:normal; }
.workbench-ad-action--renew text { background:#fff; color:#ff6a00; font-size:22rpx; padding:6rpx 18rpx; border-radius:999rpx; }.workbench-ad-action--renew image { display:none; }
.workbench-agent-banner { width:100%; margin-bottom:22rpx; border-radius:16rpx; overflow:hidden; background:#f5f7fa; }.workbench-agent-image { display:block; width:100%; height:100%; }
.workbench-section { display:flex; justify-content:space-between; padding:26rpx; border-bottom:1rpx solid #f3f4f6; font-size:29rpx; }.workbench-section>text:last-child { color:#8d98a8; font-size:24rpx; }
.workbench-orders { display:flex; padding:30rpx 0; }.workbench-orders>view { flex:1; display:flex; flex-direction:column; gap:16rpx; align-items:center; font-size:24rpx; }.workbench-orders image { width:48rpx; height:48rpx; }
.workbench-apps { display:flex; flex-wrap:wrap; padding:20rpx 0; }.workbench-apps>view { width:25%; display:flex; gap:14rpx; align-items:center; flex-direction:column; font-size:23rpx; padding:22rpx 0; }.workbench-apps image { width:44rpx; height:44rpx; }
.workbench-links>view { padding:28rpx; display:flex; justify-content:space-between; border-bottom:1rpx solid #f2f4f7; font-size:27rpx; }.workbench-links>view>text:last-child { color:#8c98aa; }
.link-popup-container { padding:32rpx; }.mine-popup-body { display:flex; flex-direction:column; align-items:center; }.popup-header { display:flex; justify-content:space-between; }.save-btn { margin-top:20rpx; background:#3475f5; color:#fff; }
.computer-icon {
	--computer-icon-color: #555;
	position: relative;
	display: block;
	flex-shrink: 0;

	&::before {
		content: '';
		position: absolute;
		left: 50%;
		transform: translateX(-50%);
		box-sizing: border-box;
		border: 4rpx solid var(--computer-icon-color);
		border-radius: 8rpx;
		background: transparent;
	}

	&::after {
		content: '';
		position: absolute;
		left: 50%;
		transform: translateX(-50%);
		background-repeat: no-repeat;
		background-position: center top, center bottom;
	}
}

.popup-computer-icon {
	width: 40rpx;
	height: 40rpx;
	margin-right: 10rpx;
	flex-shrink: 0;

	&::before {
		top: 5rpx;
		width: 32rpx;
		height: 22rpx;
	}

	&::after {
		bottom: 5rpx;
		width: 20rpx;
		height: 12rpx;
		background-image:
			linear-gradient(var(--computer-icon-color), var(--computer-icon-color)),
			linear-gradient(var(--computer-icon-color), var(--computer-icon-color));
		background-size: 6rpx 8rpx, 20rpx 4rpx;
	}
}


.popup-title { display:flex; align-items:center; font-size:34rpx; font-weight:bold; color:#333; }
.popup-header { align-items:center; padding-bottom:20rpx; border-bottom:1rpx solid #eee; }
.popup-close-trigger { width:72rpx; height:72rpx; margin-right:-12rpx; display:flex; align-items:center; justify-content:center; flex-shrink:0; border-radius:50%; color:#666; }
.popup-close-trigger:active { background:rgba(0,0,0,.06); }
.mine-link-popup { padding-bottom:40rpx !important; box-sizing:border-box; }
.mine-popup-body { width:100%; box-sizing:border-box; padding-bottom:0 !important; }
.mine-popup-btn { margin-left:0; margin-right:0; margin-bottom:0; flex-shrink:0; }
.mine-popup-btn::after { border:none; }
</style>
