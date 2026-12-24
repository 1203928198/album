<template><text v-if="offer" class="mk-seckill-badge" :class="{'mk-seckill-badge--blink':blink}" @tap.stop="$emit('select',offer)">秒杀</text></template>
<script>
import {productActivities} from '@/utils/marketingNavigation';
import {getProductId} from '@/utils/productTimeline';
import {hasMarketingSeckillPrice} from '@/utils/marketingShopPrices';
export default {
 // #ifdef MP-WEIXIN
 options:{virtualHost:true},
 // #endif
 props:{product:{type:Object,default:()=>({})},activities:{type:Array,default:()=>[]},prices:{type:Object,default:()=>({})},blink:Boolean},
 computed:{offer(){if(!hasMarketingSeckillPrice(this.product,this.prices))return null;return productActivities(this.activities,getProductId(this.product)).find(a=>a.category==='SECKILL')||null;}}
};
</script>
<style scoped>
:host{display:inline}
.mk-seckill-badge{display:inline-block;vertical-align:baseline;font-size:22rpx;font-weight:400;line-height:1.4;color:#fff;background:#ef5ccf;border:1rpx solid #ef5ccf;border-radius:5rpx;padding:2rpx 7rpx;margin-right:8rpx;white-space:nowrap}
.mk-seckill-badge--blink{animation:mk-seckill-blink 1.2s ease-in-out infinite}
@keyframes mk-seckill-blink{0%,100%{opacity:1}50%{opacity:.2}}
</style>
