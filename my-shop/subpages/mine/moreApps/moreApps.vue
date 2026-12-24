<template>
 <view class="more-page">
  <view class="more-nav" :style="{paddingTop:statusBarHeight+'px',height:navBarHeight+'px'}"><view class="more-nav-content" :style="{height:navContentHeight+'px'}"><view class="back" @click="back"><u-icon name="arrow-left" size="36" color="#22304a" /></view><text>更多应用</text></view></view>
  <view class="more-card"><view class="heading">营销获客</view><view class="entries"><view class="entry" v-for="item in items" :key="item.text" @click="preview(item)"><u-icon :name="item.icon" size="60" color="#347df5"/><text>{{item.text}}</text></view></view></view>
  <view class="more-card"><view class="heading">商品经营</view><view class="entries"><view class="entry" @click="goPriceControl"><u-icon name="rmb-circle" size="60" color="#347df5"/><text>价格管理</text></view>
   <view class="entry" @tap="openHiddenSettings2">
    <!-- 图标显式监听组件 click；拦住原生 tap 冒泡，避免同一次点击打开两遍。 -->
    <view class="entry-icon" @tap.stop><u-icon name="eye-off" size="60" color="#347df5" @click="openHiddenSettings2" /></view>
    <text>隐藏设置2</text>
   </view>
   <view class="entry" @tap="openWebAlbum">
    <view class="entry-icon" @tap.stop><u-icon name="attach" size="60" color="#347df5" @click="openWebAlbum" /></view>
    <text>网络相册</text>
   </view>
   <view class="entry" @tap="openPaymentActivation">
    <view class="entry-icon" @tap.stop><u-icon name="scan" size="60" color="#347df5" @click="openPaymentActivation" /></view>
    <text>支付开通</text>
   </view>
  </view></view>
  <HiddenSettings2Dialog ref="hiddenSettings2Dialog" />
  <VipRelease ref="vip_release" />
 </view>
</template>
<script>
import HiddenSettings2Dialog from './components/HiddenSettings2Dialog.vue';
import VipRelease from '@/components/Vip/release';
import { readMineNavbar } from '@/utils/mineNavbar.js';
export default {
 components:{HiddenSettings2Dialog,VipRelease},
 data(){return {...readMineNavbar(),items:[
  {icon:'clock',text:'限时秒杀',category:'SECKILL'},
  {icon:'gift',text:'满减促销',category:'PROMOTION'},
  {icon:'coupon',text:'优惠券',category:'COUPON'}
 ]}},
 onLoad(){Object.assign(this,readMineNavbar())},
 onShow(){Object.assign(this,readMineNavbar())},
 methods:{
  openPaymentActivation(){uni.navigateTo({url:'/subpages/maincertification/maincertification'})},
  async openWebAlbum(){
   const allowed=await this.$refs.vip_release.getconfig('相册网址');
   if(allowed)uni.navigateTo({url:'/subpages/mine/shopLink/shopLink'});
  },
  back(){uni.navigateBack()},openHiddenSettings2(){this.$refs.hiddenSettings2Dialog.open()},goPriceControl(){uni.navigateTo({url:'/subpages/shop/MerchandiseMaterials/priceControl/priceControl'})},preview(item){uni.navigateTo({url:'/subpages/marketing/list?category='+item.category})}}
}
</script>
<style scoped>
.more-page{min-height:100vh;background:#f7f7f7;color:#555}.more-nav{box-sizing:border-box;position:sticky;top:0;z-index:10;background:white;flex-shrink:0}.more-nav-content{display:flex;align-items:center;justify-content:center;font-size:36rpx;font-weight:600;position:relative}.back{position:absolute;left:20rpx;width:80rpx;height:100%;display:flex;align-items:center}.more-card{margin:20rpx 0 0;background:#fff;padding:32rpx 14rpx}.heading{font-size:32rpx;font-weight:600;margin:0 0 24rpx;padding-bottom:30rpx;border-bottom:1px solid #eee}.entries{display:grid;grid-template-columns:repeat(4,minmax(0,1fr))}.entry{display:flex;flex-direction:column;align-items:center;gap:20rpx;padding:12rpx 0 20rpx;font-size:26rpx}
/* #ifdef APP-PLUS */
/* 恢复原 App 的 96rpx 标题行，状态栏占位仍由外层导航提供。 */
.more-nav{height:auto !important}
.more-nav-content{height:96rpx !important}
/* #endif */
</style>
