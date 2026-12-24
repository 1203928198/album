<template>
  <view class="storefront-header" :style="{ paddingTop: statusBarHeight + 'px' }">
    <view class="storefront-title-row">
      <view class="storefront-title"><view v-if="loading" class="storefront-placeholder storefront-title-placeholder"></view><text v-else class="storefront-reveal">{{ title }}</text><image v-if="!loading" class="storefront-exchange" src="https://qaw.wwyxc.xyz/api/files/images/public/Exchange.png" mode="aspectFit" /></view>
      <view v-if="loading" class="storefront-header-action"></view>
      <ShopShareButton v-else wrapper-class="storefront-header-action" icon-name="share" icon-color="#eef2f9" :icon-size="40" @click="$emit('action','share')" />
      <view class="storefront-header-action" @tap="!loading && $emit('action','decorate')"><image v-if="!loading" class="storefront-decorate-icon" src="https://qaw.wwyxc.xyz/api/files/images/public/shop1.png" mode="aspectFit" /></view>
    </view>
    <view class="storefront-profile">
      <view class="storefront-avatar" :class="{ 'storefront-avatar--loading':loading }"><image v-if="!loading && avatar && !avatarFailed" class="storefront-avatar-image" :class="{ 'storefront-avatar-image--ready':avatarLoaded }" :src="avatar" mode="aspectFill" :fade-show="false" @load="avatarLoaded=true" @error="avatarFailed=true" /></view>
      <view class="storefront-info">
        <view v-if="loading" class="storefront-placeholder storefront-stats-placeholder"></view>
        <view v-else class="storefront-badges">
          <image v-if="userInfo.isVip && userInfo.vipIconUrl && !vipIconFailed" class="storefront-vip-icon" :src="userInfo.vipIconUrl" mode="aspectFit" @error="vipIconFailed=true" />
          <text v-else-if="userInfo.isVip" class="storefront-vip-badge">VIP</text>
          <image v-if="(userInfo.isAgent === 1 && userInfo.agentIconUrl) && badgeImageSource(userInfo.agentIconUrl)" class="storefront-vip-icon" :src="badgeImageSource(userInfo.agentIconUrl)" @error="onBadgeImageError(userInfo.agentIconUrl)" mode="aspectFit" />
          <image v-if="(userInfo.hasWechatPay) && badgeImageSource(userInfo.payIconUrl, '/static/wxtag.png')" class="storefront-pay-icon" :src="badgeImageSource(userInfo.payIconUrl, '/static/wxtag.png')" @error="onBadgeImageError(userInfo.payIconUrl, '/static/wxtag.png')" mode="aspectFit" />
        </view>
        <view v-if="loading" class="storefront-placeholder storefront-stats-placeholder storefront-stats-placeholder--wide"></view>
        <view v-else class="storefront-stats storefront-reveal"><text v-for="item in metrics" :key="item.label">{{ item.label }} {{ item.value }}</text></view>
      </view>
    </view>
  </view>
</template>
<script>
import badgeImagesMixin from '@/utils/badgeImages.js';
import ShopShareButton from '@/components/ShopShareButton/ShopShareButton.vue';
export default {
  mixins: [badgeImagesMixin],
  components: { ShopShareButton },
  props: {
    title: {type:String,default:'我的店铺'}, avatar: {type:String,default:'/static/logo.jpg'},
    statusBarHeight: {type:Number,default:0}, metrics: {type:Array,default:()=>[]},
    userInfo: {type:Object,default:()=>({})}, loading: {type:Boolean,default:false}
  },
  data() {
    return {vipIconFailed:false,avatarLoaded:false,avatarFailed:false};
  },
  watch: {
    'userInfo.vipIconUrl'() {this.vipIconFailed=false;},
    avatar() {this.avatarLoaded=false;this.avatarFailed=false;}
  }
};
</script>
<style scoped lang="scss">
.storefront-header { padding:0 28rpx 60rpx; background:var(--skin-header-bg, linear-gradient(125deg,#22233e,#19283f)); color:#f4f6fa; }
/* 店铺页按 App 导航栏排版：仅避让系统状态栏，不为小程序调试胶囊额外下移。 */
.storefront-title-row { display:flex; align-items:center; gap:22rpx; height:44px; box-sizing:border-box; }
.storefront-title { flex:1; min-width:0; display:flex; align-items:center; gap:10rpx; font-size:34rpx; font-weight:600; }
.storefront-title>text { overflow:hidden; text-overflow:ellipsis; white-space:nowrap; }
.storefront-exchange { width:28rpx; height:28rpx; flex-shrink:0; }
.storefront-header-action { width:64rpx; height:64rpx; display:flex; align-items:center; justify-content:center; flex-shrink:0; }
.storefront-decorate-icon { width:38rpx; height:38rpx; }
.storefront-profile { display:flex; align-items:center; gap:28rpx; margin:24rpx 0 0; }
.storefront-avatar { width:124rpx; height:124rpx; border-radius:50%; background:#35405a; flex-shrink:0; }
.storefront-avatar { overflow:hidden; }
.storefront-avatar-image { display:block; width:100%; height:100%; opacity:0; transition:opacity 180ms ease-out; }
.storefront-avatar-image--ready { opacity:1; }
.storefront-avatar--loading, .storefront-placeholder { animation:storefront-header-breathe 1.8s ease-in-out infinite; }
.storefront-placeholder { background:rgba(185,195,215,.18); border-radius:8rpx; }
.storefront-title-placeholder { width:230rpx; height:34rpx; }
.storefront-stats-placeholder { width:110rpx; height:25rpx; margin-bottom:16rpx; }
.storefront-stats-placeholder--wide { width:270rpx; margin-bottom:0; }
.storefront-reveal { animation:storefront-header-in 180ms ease-out; }
@keyframes storefront-header-breathe { 0%,100% { opacity:1; } 50% { opacity:.55; } }
@keyframes storefront-header-in { from { opacity:0; } to { opacity:1; } }
@media (prefers-reduced-motion:reduce) { .storefront-avatar-image { transition:none; } .storefront-avatar--loading, .storefront-placeholder, .storefront-reveal { animation:none; } }
.storefront-info { flex:1; min-width:0; }
.storefront-badges { display:flex; align-items:center; gap:10rpx; margin-bottom:14rpx; }
.storefront-badges:empty { display:none; }
.storefront-vip-icon { width:34rpx; height:34rpx; }
.storefront-pay-icon { width:36rpx; height:20rpx; }
.storefront-vip-badge { font-size:21rpx; font-weight:600; color:#f5d493; border:1rpx solid #ad9162; border-radius:5rpx; padding:1rpx 6rpx; }
.storefront-stats { display:flex; flex-wrap:wrap; gap:12rpx; color:#b9c3d7; font-size:23rpx; line-height:36rpx; }
</style>
