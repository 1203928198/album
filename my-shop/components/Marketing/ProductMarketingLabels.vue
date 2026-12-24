<template>
 <view v-if="offers.length" class="product-marketing-labels" :class="{'product-marketing-labels--wrap':wrap}" @tap.stop>
  <text v-for="offer in offers" :key="offer.id" class="product-marketing-label" :class="{'seckill-label':offer.category==='SECKILL'}" @tap.stop="$emit('select',offer)">{{offer.displayLabel}}</text>
 </view>
</template>
<script>
import {productActivities} from '@/utils/marketingNavigation';
import {getProductId} from '@/utils/productTimeline';
import {hasMarketingSeckillPrice} from '@/utils/marketingShopPrices';
import {fromDefinition,ruleLabel} from '@/utils/marketingForm';
export default {
 props:{wrap:{type:Boolean,default:false},showSeckill:{type:Boolean,default:true},prices:{type:Object,default:()=>({})},activities:{type:Array,default:()=>[]},product:{type:Object,default:()=>({})}},
 computed:{offers(){
  const applicable=productActivities(this.activities,getProductId(this.product)).filter(offer=>offer.category!=='SECKILL' || hasMarketingSeckillPrice(this.product,this.prices));
  const flash=applicable.find(offer=>offer.category==='SECKILL');
  return (flash?[flash]:applicable).filter(offer=>this.showSeckill || offer.category!=='SECKILL').map(offer=>{const form=offer.category==='SECKILL'?null:fromDefinition(offer);return {...offer,displayLabel:form?form.rules.map(rule=>ruleLabel(form,rule)).join('，'):'秒杀'};});
 }}
};
</script>
<style scoped>
.product-marketing-labels{display:flex;flex-wrap:wrap;gap:8rpx;padding:8rpx 0}.product-marketing-label{font-size:22rpx;line-height:1.4;color:#f34c50;border:1rpx solid #ffd2cd;border-radius:5rpx;padding:2rpx 7rpx;max-width:100%;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
.seckill-label{color:#fff;background:#ef5ccf;border-color:#ef5ccf}
.product-marketing-labels--wrap{width:100%;min-width:0;max-width:100%;box-sizing:border-box}
.product-marketing-labels--wrap .product-marketing-label{min-width:0;box-sizing:border-box;white-space:normal;word-break:break-all;overflow-wrap:anywhere;text-overflow:clip}
</style>
