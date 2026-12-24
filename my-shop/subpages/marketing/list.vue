<template>
 <view class="mk-page">
  <view v-if="error" class="mk-error" @click="load">{{error}} · 点击重试</view>
  <view v-else-if="loading" class="mk-empty">正在加载…</view>
  <view v-else-if="!items.length" class="mk-empty">暂无{{names[category]}}，点击下方创建</view>
  <view v-for="item in items" :key="item.id" class="mk-card">
   <view style="display:flex;align-items:center;justify-content:space-between"><view><text class="mk-badge" :style="{background:item.status==='ENDED'?'#aaa':item.status==='UPCOMING'?'#ffad35':'#49bc6a'}">{{statuses[item.status]}}</text>{{item.title}}</view><text v-if="item.status!=='ENDED'" class="mk-muted" @click="more(item)">•••</text></view>
   <view class="mk-summary"><template v-if="item.category==='COUPON'"><view>每人限领 {{item.perUserLimit}} 张　{{couponDates(item)}}</view><view>已选 {{item.scope==='ALL'?'全店':item.productIds.length+' 个商品'}}</view><view>已领 {{item.issuedCount}} 张，剩余 {{Math.max(0,item.issueTotal-item.issuedCount)}} 张</view></template><template v-else><view>{{describe(item)}}</view><view>已选 {{item.scope==='ALL'?'全店':item.productIds.length+' 个商品'}}</view><view v-if="item.category==='SECKILL'">{{item.perUserLimit?'每人限购 '+item.perUserLimit+' 件':'不限购'}}</view><view v-if="item.category==='PROMOTION' && item.stackable">允许与优惠券叠加</view><view>{{date(item.startsAt)}} ~ {{date(item.endsAt)}}</view></template></view>
   <view class="mk-actions">
    <!-- 客户确认需要时再开放领券记录入口。
    <view v-if="item.category==='COUPON'" class="mk-records" style="margin-right:auto" @click="records(item)"><u-icon name="order" size="30"/>领券记录</view>
    -->
    <template v-if="item.status==='ENDED'"><view class="mk-pill" @click="deleteActivity(item)">删除</view><view class="mk-pill" @click="repeat(item)">再来一次</view></template><template v-else><view class="mk-pill" @click="edit(item)">编辑</view><view class="mk-pill red" @click="share(item)">分享</view></template>
   </view>
  </view>
  <MarketingSharePanel v-if="shareId" ref="sharePanel" :key="shareId" :activity-id="shareId" :is-merchant="true" :overlay="true" :initial-channel="shareChannel" @close="shareId=null"/>
  <view class="mk-footer"><button class="mk-button" @click="create">立即创建</button></view>
 </view>
</template>
<script>
import MarketingSharePanel from './components/MarketingSharePanel.vue';
import {CATEGORY_NAMES,fromDefinition,ruleLabel} from '@/utils/marketingForm';
export default {
 components:{MarketingSharePanel},
 data(){return{shareId:null,shareChannel:'',category:'SECKILL',names:CATEGORY_NAMES,statuses:{ONGOING:'进行中',UPCOMING:'未开始',ENDED:'已结束'},items:[],loading:false,hasLoaded:false,error:'',requestSequence:0};},
 onLoad(query){if(CATEGORY_NAMES[query.category])this.category=query.category;this.shareId=query.shareId||null;this.shareChannel=['friend','moments'].includes(query.channel)?query.channel:'';
 // #ifdef MP-WEIXIN
 uni.hideShareMenu({menus:['shareAppMessage','shareTimeline']});
 // #endif
 },onReady(){uni.setNavigationBarTitle({title:this.names[this.category]});},onShow(){this.load();},
 onShareAppMessage(){if(!this.$refs.sharePanel)throw new Error('分享图片尚未准备好');return this.$refs.sharePanel.shareMessage();},
 methods:{couponDates(item){return String(item.startsAt).slice(0,10).replace(/-/g,'/')+' ~ '+String(item.endsAt).slice(0,10).replace(/-/g,'/');},back(){uni.navigateBack();},date(value){return String(value||'').slice(0,16).replace('T',' ');},describe(item){const f=fromDefinition(item);return f.rules.map(r=>ruleLabel(f,r)).join('，');},
 async load(){const sequence=++this.requestSequence;this.loading=!this.hasLoaded;this.error='';try{const res=await this.$get('/marketing/merchant/list',{category:this.category},{showError:false});if(!res||res.code!==200||!Array.isArray(res.data))throw new Error((res&&res.message)||'活动列表加载失败');if(sequence===this.requestSequence){this.items=res.data;this.hasLoaded=true;if(!this.items.length)uni.redirectTo({url:'/subpages/marketing/'+(this.category==='COUPON'?'couponForm':'activityForm')+'?category='+this.category,fail:()=>{this.error='新建页面打开失败，请点击创建重试';}});}}catch(e){if(sequence===this.requestSequence)this.error=e.message||'活动列表加载失败';}finally{if(sequence===this.requestSequence)this.loading=false;}},
 create(){this.edit({category:this.category});},edit(item){uni.navigateTo({url:'/subpages/marketing/'+(item.category==='COUPON'?'couponForm':'activityForm')+'?category='+item.category+(item.id?'&id='+item.id:'')});},records(item){uni.navigateTo({url:'/subpages/marketing/claimRecords?id='+item.id});},
 share(item){this.shareChannel='';if(item.category==='SECKILL')uni.navigateTo({url:'/subpages/marketing/share?merchant=1&id='+item.id});else this.shareId=item.id;},
 repeat(item){uni.navigateTo({url:'/subpages/marketing/'+(item.category==='COUPON'?'couponForm':'activityForm')+'?category='+item.category+'&copyFrom='+item.id});},
 more(item){uni.showActionSheet({itemList:['结束活动'],success:async r=>{if(r.tapIndex!==0)return;uni.showModal({title:'',content:'确定要结束活动？',cancelText:'取消',confirmText:'结束',confirmColor:'#49bc6a',success:async result=>{if(!result.confirm)return;try{await this.$post('/marketing/merchant/end/'+item.id);this.load();}catch(e){uni.showToast({title:e.message||'结束失败',icon:'none'});}}});}});},
 deleteActivity(item){uni.showModal({title:'',content:'确定要删除活动？删除后无法恢复。',cancelText:'取消',confirmText:'删除',confirmColor:'#ff3945',success:async result=>{if(!result.confirm)return;try{await this.$post('/marketing/merchant/delete/'+item.id,{}, {showError:false});uni.showToast({title:'删除成功',icon:'success'});this.load();}catch(e){uni.showToast({title:e.message||'删除失败',icon:'none'});}}});}
 }
};
</script>
<style lang="scss">@import './marketing.scss';.mk-records{display:flex;align-items:center;gap:12rpx;font-size:28rpx;padding:8rpx 0}.mk-summary{background:transparent;padding:16rpx 0;margin-top:12rpx}.mk-actions{align-items:center}</style>
