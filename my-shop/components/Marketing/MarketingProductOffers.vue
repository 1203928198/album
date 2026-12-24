<template>
 <view v-if="labelOffers.length || (flash && showFlash) || error" class="mk-product-offers">
  <ProductMarketingLabels :product="product" :activities="labelOffers" :prices="prices" @select="select"/>
  <view v-if="flash && showFlash" class="mk-product-flash" @click="select(flash)">秒杀　¥{{prices[productId]}}　{{remaining}}　›</view>
  <view v-if="error" class="mk-product-offer-error" @click="load">{{error}} · 点击重试</view>
 </view>
</template>
<script>
import ProductMarketingLabels from './ProductMarketingLabels.vue';
import {getProductId} from '@/utils/productTimeline';
import {productActivities,activityUsePath} from '@/utils/marketingNavigation';
import {loadShopPrices} from '@/utils/marketingShopPrices';
import {activityTimingText} from '@/utils/marketingForm';
export default {
 components:{ProductMarketingLabels},props:{context:{type:Object,default:null},showSeckillLabel:{type:Boolean,default:true},showFlash:{type:Boolean,default:true},product:{type:Object,default:()=>({})},shopId:{type:[String,Number],default:null}},
 data(){return{offers:[],prices:{},error:'',sequence:0,now:Date.now(),timer:null};},
 computed:{labelOffers(){return !this.showSeckillLabel && this.flash?[]:this.offers;},productId(){return getProductId(this.product);},owner(){return this.shopId || this.product.createUserId || this.product.sellerId || this.product.ownerId;},key(){return String(this.owner||'')+'|'+String(this.productId||'');},flash(){return Object.prototype.hasOwnProperty.call(this.prices,String(this.productId))?this.offers.find(o=>o.category==='SECKILL'):null;},remaining(){return this.flash?activityTimingText(this.flash,this.now):'';}},
 watch:{context(){this.load();},key:{immediate:true,handler(){this.load();}}},beforeDestroy(){this.sequence++;if(this.timer)clearInterval(this.timer);},
 methods:{async load(){const sequence=++this.sequence;this.offers=[];this.prices={};this.error='';this.$emit('loaded',{offers:[],prices:{}});if(this.context){this.offers=this.context.offers||[];this.prices=this.context.prices||{};this.$emit('loaded',{offers:this.offers,prices:this.prices});if(!this.timer && this.flash)this.timer=setInterval(()=>{this.now=Date.now();},1000);return;}if(!this.owner || !this.productId)return;try{const r=await this.$get('/marketing/shop/'+encodeURIComponent(this.owner),{}, {showLoading:false,showError:false});if(!r||r.code!==200)throw new Error((r&&r.message)||'优惠加载失败');const offers=productActivities(r.data||[],this.productId).filter(a=>a.status==='ONGOING');const prices=await loadShopPrices(this.owner,[this.product],offers,(u,d)=>this.$post(u,d,{showLoading:false,showError:false}));if(sequence!==this.sequence)return;this.offers=offers;this.prices=prices;this.$emit('loaded',{offers,prices});if(!this.timer && this.flash)this.timer=setInterval(()=>{this.now=Date.now();},1000);}catch(e){if(sequence===this.sequence)this.error=e.message||'优惠加载失败';}},select(activity){uni.navigateTo({url:activityUsePath(activity)});}}
};
</script>
<style scoped>
.mk-product-offers{padding:12rpx 0}.mk-product-flash{background:#fff0f2;color:#ff4d55;border-radius:8rpx;padding:14rpx 18rpx;font-size:24rpx}.mk-product-offer-error{color:#d83232;font-size:24rpx}
</style>
