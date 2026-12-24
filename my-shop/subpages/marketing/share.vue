<template>
 <view class="mk-page share-page" :class="{'saved-activity-page':created}">
  <view v-if="created && !shareOpen" class="save-success">
   <view class="save-success-icon">✓</view>
   <view class="save-success-title">创建成功</view>
   <button class="mk-button save-share-button" @click="openShare">分享活动</button>
   <button class="save-view-button" @click="viewActivity">查看我的活动 ›</button>
  </view>
  <MarketingSharePanel v-if="ready && !created" ref="panel" :activity-id="id" :share-token="token" :is-merchant="merchant" :initial-channel="channel" :overlay="savedShare && category!=='SECKILL'" :redirect-non-flash="merchant && !savedShare" @loaded="loaded" @close="back" />
 </view>
</template>
<script>
import MarketingSharePanel from './components/MarketingSharePanel.vue';
import {activityUsePath} from '@/utils/marketingNavigation';
export default {
 components:{MarketingSharePanel},
 data(){return{id:null,token:'',merchant:false,channel:'',activity:null,ready:false,created:false,savedShare:false,shareOpen:true,category:''};},
 computed:{navigationTitle(){return this.created?this.categoryTitle:this.merchant && this.activity && this.activity.category==='SECKILL'?'秒杀活动':'分享活动';},categoryTitle(){return{SECKILL:'秒杀活动',COUPON:'优惠券管理',PROMOTION:'满减促销'}[this.category]||'营销活动';}},
 onLoad(query){this.id=query.id;this.token=query.shareToken||'';this.channel=query.channel||'';this.merchant=query.merchant==='1';this.created=this.merchant && query.created==='1';this.savedShare=this.merchant && query.saveReturn==='1';this.category=query.category||'';this.ready=true;
 // #ifdef MP-WEIXIN
 uni.hideShareMenu({menus:['shareAppMessage','shareTimeline']});
 // #endif
 },
 onReady(){uni.setNavigationBarTitle({title:this.navigationTitle});if(this.created)this.openShare();},
 onShareAppMessage(){if(!this.$refs.panel)throw new Error('分享图片尚未准备好');return this.$refs.panel.shareMessage();},
 onShareTimeline(){return this.$refs.panel?this.$refs.panel.timelineMessage():{title:'店铺活动'};},
 methods:{
  back(){uni.navigateBack();},
  openShare(){this.shareOpen=true;uni.navigateTo({url:'/subpages/marketing/share?merchant=1&saveReturn=1&category='+this.category+'&id='+this.id,events:{savedActivity:activity=>{this.activity=activity;}},success:()=>{this.shareOpen=false;},fail:()=>{this.shareOpen=false;uni.showToast({title:'分享页面打开失败，请重试',icon:'none'});}});},
  async viewActivity(){try{if(!this.activity){const result=await this.$get('/marketing/merchant/detail/'+this.id,{}, {showLoading:false,showError:false});if(!result||result.code!==200||!result.data)throw new Error((result&&result.message)||'活动加载失败');this.activity=result.data;}uni.navigateTo({url:activityUsePath(this.activity,this.activity.shareToken||this.token)});}catch(e){uni.showToast({title:e.message||'活动加载失败',icon:'none'});}},
  loaded(activity){this.activity=activity;this.category=activity.category;uni.setNavigationBarTitle({title:this.navigationTitle});if(this.savedShare)this.getOpenerEventChannel().emit('savedActivity',activity);if(this.merchant && !this.created && !this.savedShare && activity.category!=='SECKILL')uni.redirectTo({url:'/subpages/marketing/list?category='+activity.category+'&shareId='+activity.id+(['friend','moments'].includes(this.channel)?'&channel='+this.channel:'')});}
 }
};
</script>
<style lang="scss">
@import './marketing.scss';
.share-page{padding-bottom:0;background:#bdbdbd;}.share-page.saved-activity-page{background:#fff;}
.save-success{text-align:center;padding:90rpx 28rpx;}.save-success-icon{display:flex;align-items:center;justify-content:center;width:88rpx;height:88rpx;margin:0 auto 26rpx;background:#49bc6a;color:#fff;border-radius:50%;font-size:58rpx;}.save-success-title{font-size:32rpx;margin-bottom:90rpx;}.save-share-button{width:100%;}.save-share-button::after,.save-view-button::after{border:0;}.save-view-button{margin-top:18rpx;background:transparent;color:#999;font-size:26rpx;}.save-view-button[disabled]{background:transparent;color:#bbb;}
</style>
