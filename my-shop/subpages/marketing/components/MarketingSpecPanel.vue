<template>
 <u-popup :value="value" mode="bottom" :border-radius="seckillUi?32:28" :closeable="seckillUi" @input="$emit('input',$event)"><view v-if="product" class="mk-spec-panel" :class="{'mk-seckill-spec':seckillUi}">
  <view class="mk-spec-heading"><image :src="image" mode="aspectFit"/><view><text v-if="flash" class="mk-spec-flash">秒杀</text><text class="mk-spec-price">¥{{priceText}}</text><text v-if="originalPrice" class="mk-spec-original">¥{{originalPrice}}</text></view><text v-if="!seckillUi" class="mk-spec-close" @click="$emit('input',false)">×</text></view>
  <view v-if="groups.length>1" class="mk-spec-tabs"><text v-for="(group,index) in groups" :key="index" :class="{'mk-spec-active':groupIndex===index}" @click="groupIndex=index">{{group.label}}</text></view>
  <scroll-view scroll-y class="mk-spec-scroll"><view v-if="visibleRows.length>1" class="mk-spec-row mk-spec-batch"><text>批量</text><view class="mk-spec-stepper"><u-number-box :value="batch" :min="0" bg-color="#fff" input-width="100" input-height="48" integer @change="setBatch"/></view></view><view v-for="row in visibleRows" :key="row.index" class="mk-spec-row"><view>{{row.label}}<view v-if="row.variant.price==null" class="mk-spec-note">无价格</view></view><view class="mk-spec-stepper"><u-number-box :value="quantities[row.index]" :min="0" :max="max(row)" :disabled="row.variant.price==null || max(row)===0" bg-color="#fff" input-width="100" input-height="48" integer @change="setQuantity(row.index,$event)"/></view></view><textarea class="mk-spec-remark" v-model="remark" placeholder="备注…" maxlength="256"/></scroll-view>
  <view class="mk-spec-error" v-if="error || quoteError">{{error || quoteError}}</view><view class="mk-spec-summary"><text v-if="discount>0">已减 <text class="mk-spec-price">{{discount}}</text> 元</text><text>共 {{quantity}} 件　<text class="mk-spec-price">{{quoting?'计算中…':'¥'+total}}</text></text></view>
  <view v-if="seckillUi" class="mk-seckill-spec-actions"><view><u-button shape="circle" type="default" :disabled="disabled" :custom-style="{width:'100%',fontSize:'30rpx',height:'88rpx'}" @click="submit(false)">添加</u-button></view><view><u-button shape="circle" type="primary" :disabled="disabled" :custom-style="{width:'100%',fontSize:'30rpx',height:'88rpx'}" @click="submit(true)">立即购买</u-button></view></view>
  <view v-else class="mk-spec-actions"><button class="mk-spec-add" :disabled="disabled" @click="submit(false)">添加</button><button class="mk-spec-buy" :disabled="disabled" @click="submit(true)">立即购买</button></view>
 </view></u-popup>
</template>
<script>
import {specGroups,createSpecDraft,draftItems} from '@/utils/marketingSpecDraft';
export default {
 props:{seckillUi:Boolean,value:Boolean,product:Object,image:String,existing:{type:Array,default:()=>[]},quote:Object,quoting:Boolean,quoteError:String},
 data(){return{quantities:[],groupIndex:0,batch:0,remark:'',error:''};},
 computed:{groups(){return specGroups(this.product||{});},visibleRows(){return(this.groups[this.groupIndex]||{}).rows||[];},quantity(){return this.quantities.reduce((n,q)=>n+Number(q||0),0);},flash(){return !!this.product && this.product.variants.some(v=>v.seckillActivityId);},priceText(){const values=(this.product?this.product.variants:[]).map(v=>v.price).filter(v=>v!=null).map(Number);return values.length?Math.min(...values):'—';},originalPrice(){const v=this.product && this.product.variants[0];return v && v.seckillActivityId && v.originalPrice!=null && Number(v.originalPrice)!==Number(v.price)?v.originalPrice:'';},total(){return this.quote?this.quote.totalAmount:'—';},discount(){return this.quote?Number(this.quote.promotionDiscount)+Number(this.quote.couponDiscount):0;},disabled(){return !this.quantity || this.quoting || !this.quote || !!this.error || !!this.quoteError;}},
 watch:{value(open){if(open){this.quantities=createSpecDraft(this.product);this.groupIndex=0;this.batch=0;this.remark='';this.changed();}}},
 methods:{max(row){const v=row.variant;const used=this.existing.filter(r=>String(r.productId)===String(this.product.id)&&r.productSpec===(v.label||'')).reduce((n,r)=>n+r.quantity,0);return v.stock==null?999999:Math.max(0,Number(v.stock)-used);},setQuantity(index,event){const value=event.value;this.$set(this.quantities,index,Number(value));this.changed();},setBatch(event){const value=event.value;this.batch=value;this.visibleRows.forEach(row=>this.$set(this.quantities,row.index,row.variant.price==null?0:Math.min(Number(value),this.max(row))));this.changed();},changed(){this.error='';try{this.$emit('change',draftItems(this.product,this.quantities,this.existing));}catch(e){this.error=e.message;this.$emit('change',[]);}},submit(buy){try{const rows=draftItems(this.product,this.quantities,this.existing);if(!rows.length)return;this.$emit('submit',{rows:rows.map(r=>({...r,remark:this.remark})),buy});}catch(e){this.error=e.message;}}}
};
</script>
<style scoped>
.mk-spec-panel{height:65vh;display:flex;flex-direction:column;background:white;padding:30rpx 28rpx calc(24rpx + env(safe-area-inset-bottom));box-sizing:border-box}.mk-spec-heading{display:flex;align-items:center;gap:24rpx;padding-bottom:38rpx}.mk-spec-heading image{width:130rpx;height:130rpx;border-radius:10rpx}.mk-spec-heading>view{flex:1}.mk-spec-close{align-self:flex-start;font-size:40rpx;color:#999}.mk-spec-price{color:#ff4d55;font-weight:600}.mk-spec-flash{color:#ff4d55;font-size:22rpx}.mk-spec-original{color:#aaa;text-decoration:line-through;margin-left:8rpx;font-size:22rpx}.mk-spec-tabs{display:flex;gap:40rpx;border-bottom:1rpx solid #eee}.mk-spec-tabs text{padding:18rpx 6rpx}.mk-spec-active{border-bottom:4rpx solid #49bc6a}.mk-spec-scroll{flex:1;min-height:0}.mk-spec-row{display:flex;justify-content:space-between;align-items:center;padding:26rpx 0;border-bottom:1rpx solid #eee}.mk-spec-batch,.mk-spec-note{color:#aaa;font-size:24rpx}.mk-spec-remark{width:100%;height:90rpx;font-size:26rpx;padding-top:24rpx}.mk-spec-summary{display:flex;justify-content:space-between;gap:16rpx;font-size:26rpx;padding:24rpx 0;border-top:1rpx solid #eee}.mk-spec-summary>text:last-child{margin-left:auto}.mk-spec-actions{display:flex;gap:20rpx}.mk-spec-actions button{flex:1;border-radius:10rpx;color:white;font-size:28rpx;line-height:72rpx}.mk-spec-add{background:#ff9909}.mk-spec-buy{background:#ff4c46}.mk-spec-actions button[disabled]{opacity:.4}.mk-spec-error{color:#d83232;font-size:24rpx}
.mk-spec-stepper{border:1rpx solid #eee;border-radius:5rpx;overflow:hidden}.mk-spec-panel .mk-spec-price{font-size:26rpx}.mk-spec-panel .mk-spec-summary{font-size:24rpx;color:#999}.mk-spec-panel .mk-spec-tabs text{font-size:26rpx}.mk-spec-panel .mk-spec-row{font-size:26rpx}
</style>

<style scoped>
.mk-seckill-spec{height:65vh;padding:30rpx 30rpx calc(20rpx + env(safe-area-inset-bottom));color:#333}
.mk-seckill-spec .mk-spec-heading{gap:20rpx;margin-bottom:20rpx;padding-bottom:30rpx;padding-right:35rpx;border-bottom:1rpx solid #f5f5f5}
.mk-seckill-spec .mk-spec-heading image{width:160rpx;height:160rpx;flex-shrink:0;border-radius:12rpx;background:#f0f0f0}
.mk-seckill-spec .mk-spec-heading .mk-spec-price{font-size:40rpx;font-weight:700;color:#e53e30}
.mk-seckill-spec .mk-spec-original{font-size:26rpx}
.mk-seckill-spec .mk-spec-flash{margin-right:8rpx;color:#e53e30}
.mk-seckill-spec .mk-spec-tabs{gap:20rpx;flex-wrap:wrap;border:0;padding-bottom:10rpx}
.mk-seckill-spec .mk-spec-tabs text{box-sizing:border-box;min-width:100rpx;height:60rpx;line-height:60rpx;padding:0 24rpx;border-radius:8rpx;background:#f6f6f6;color:#333;font-size:26rpx;text-align:center}
.mk-seckill-spec .mk-spec-tabs .mk-spec-active{background:#185abd;color:#fff;border:0}
.mk-seckill-spec .mk-spec-row{padding:30rpx 0;border-color:#f5f5f5;font-size:30rpx}
.mk-seckill-spec .mk-spec-stepper{border:0;border-radius:0}
.mk-seckill-spec .mk-spec-remark{box-sizing:border-box;min-height:100rpx;padding:20rpx;background:#f6f6f6;border-radius:8rpx;font-size:26rpx}
.mk-seckill-spec .mk-spec-summary{padding:20rpx 0;border-color:#f0f0f0;font-size:26rpx}
.mk-seckill-spec-actions{display:flex;gap:20rpx;padding-top:20rpx;border-top:1rpx solid #f0f0f0}
.mk-seckill-spec-actions>view{flex:1;min-width:0}
</style>
