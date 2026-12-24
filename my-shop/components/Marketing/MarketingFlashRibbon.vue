<template>
 <view v-if="flash && (countdownOnly || price!==undefined) && seconds>0" class="mk-flash-ribbon" :class="{'mk-flash-ribbon--countdown':countdownOnly}" @click="open">
  <view v-if="!countdownOnly" class="mk-flash-money"><text>¥{{price}}</text><text v-if="original!==null && String(original)!==String(price)" class="mk-flash-original">¥{{original}}</text></view>
  <view v-if="countdownOnly" class="mk-flash-label"><view class="mk-flash-icon"><image class="mk-flash-bolt" src="/static/images/marketing-lightning.svg" mode="aspectFit"/></view><text>限时秒杀</text></view>
  <view class="mk-flash-clock">
   <view v-if="!countdownOnly">限时秒杀</view>
   <view>仅剩 <text class="mk-flash-number">{{days}}</text> 天 <text class="mk-flash-number">{{hours}}</text> : <text class="mk-flash-number">{{minutes}}</text> : <text class="mk-flash-number">{{secs}}</text></view>
  </view>
 </view>
</template>
<script>
import {activityUsePath} from '@/utils/marketingNavigation';
export default{props:{flash:Object,countdownOnly:{type:Boolean,default:false},price:[String,Number],original:{type:[String,Number],default:null}},data(){return{now:Date.now(),timer:null};},mounted(){this.timer=setInterval(()=>{this.now=Date.now();},1000);},beforeDestroy(){clearInterval(this.timer);},computed:{seconds(){return this.flash?Math.max(0,Math.floor((new Date(this.flash.endsAt).getTime()-this.now)/1000)):0;},days(){return Math.floor(this.seconds/86400);},hours(){return String(Math.floor(this.seconds/3600)%24).padStart(2,'0');},minutes(){return String(Math.floor(this.seconds/60)%60).padStart(2,'0');},secs(){return String(this.seconds%60).padStart(2,'0');}},methods:{open(){uni.navigateTo({url:activityUsePath(this.flash)});}}};
</script>
<style scoped>
.mk-flash-ribbon{position:relative;display:flex;justify-content:space-between;align-items:center;width:100%;padding:20rpx 26rpx;background:linear-gradient(110deg,#347df5 0%,#8573dc 48%,#fa596d 100%);color:#fff;min-height:90rpx;box-sizing:border-box}
.mk-flash-money{font-size:38rpx;font-weight:700}
.mk-flash-original{font-size:24rpx;font-weight:400;text-decoration:line-through;margin-left:12rpx}
.mk-flash-clock{text-align:right;font-size:23rpx;line-height:1.8}
.mk-flash-number{display:inline-block;background:#fff;color:#3475db;border-radius:6rpx;padding:0 5rpx;line-height:1.45;margin:0 3rpx}
.mk-flash-ribbon--countdown{min-height:68rpx;padding:10rpx 16rpx;border-radius:8rpx;gap:8rpx;overflow:hidden}
.mk-flash-ribbon--countdown::before{content:'';position:absolute;left:226rpx;top:-48rpx;width:68rpx;height:180rpx;background:rgba(255,255,255,.08);transform:rotate(25deg);pointer-events:none}
.mk-flash-label{position:relative;display:flex;align-items:center;gap:8rpx;flex-shrink:0;font-size:24rpx;font-weight:650;white-space:nowrap}
.mk-flash-icon{display:flex;align-items:center;justify-content:center;flex-shrink:0;width:36rpx;height:36rpx;border-radius:50%;background:rgba(255,255,255,.18)}
.mk-flash-bolt{display:block;width:22rpx;height:28rpx}
.mk-flash-ribbon--countdown .mk-flash-clock{position:relative;flex-shrink:0;font-size:20rpx;line-height:1.4;white-space:nowrap}
.mk-flash-ribbon--countdown .mk-flash-number{min-width:30rpx;padding:0 4rpx;margin:0 2rpx;text-align:center}
</style>
