<template>
 <view>
  <u-popup v-model="open" mode="bottom" border-radius="24" closeable>
   <view v-if="form" class="mk-seckill-dialog">
    <view class="mk-seckill-dialog-title">秒杀设置</view>
    <view class="mk-seckill-dialog-fields">
     <view class="mk-seckill-dialog-row"><view>秒杀价</view><view class="mk-seckill-dialog-input"><u-input v-model="form.rules[0].benefit" type="digit" placeholder="请输入" :clearable="false" input-align="right"/><text>元</text></view></view>
     <view class="mk-seckill-dialog-row" @click="openTime('startsAt')"><text>开始时间</text><text class="mk-seckill-dialog-date">{{form.startsAt.slice(0,16).replace('T',' ')}} ›</text></view>
     <view class="mk-seckill-dialog-row" @click="openTime('endsAt')"><text>结束时间</text><text class="mk-seckill-dialog-date">{{form.endsAt.slice(0,16).replace('T',' ')}} ›</text></view>
     <view class="mk-seckill-dialog-row"><text>每人限购</text><view class="mk-seckill-dialog-input"><u-input v-model="form.perUserLimit" type="number" placeholder="不限购" :clearable="false" input-align="right"/><text>件</text></view></view>
    </view>
    <view v-if="formError" class="mk-seckill-dialog-error">{{formError}}</view>
    <view class="mk-seckill-dialog-footer"><view v-if="form.id" class="mk-seckill-dialog-end"><u-button :disabled="busy" :custom-style="{height:'76rpx',background:'#f7f8fa',border:0}" @click="end">结束</u-button></view><view class="mk-seckill-dialog-confirm"><u-button :disabled="busy" :custom-style="{height:'76rpx',background:'#00c46a',color:'#fff',border:0}" @click="save">{{busy?'处理中…':'确定'}}</u-button></view></view>
   </view>
  </u-popup>
  <u-picker v-if="form" v-model="timeOpen" mode="time" :z-index="10090" :default-time="form[timeKey].replace('T',' ')" :params="{year:true,month:true,day:true,hour:true,minute:true,second:false}" @confirm="setDateTime"/>
 </view>
</template>
<script>
import {createDefinition,toPayload} from '@/utils/marketingForm';
export default {
 props:{productId:[String,Number]},
 data(){return{setting:null,price:undefined,error:'',sequence:0,open:false,form:null,formError:'',busy:false,timeOpen:false,timeKey:'startsAt'};},
 watch:{productId:{immediate:true,handler(){this.load();}}},beforeDestroy(){this.sequence++;},
 methods:{
  notifyChange(){this.$emit('change',{setting:this.setting,price:this.price,error:this.error});},
  async load(){const seq=++this.sequence;this.setting=null;this.price=undefined;this.error='';this.notifyChange();if(!this.productId)return;
   try{const r=await this.$get('/marketing/merchant/product/'+this.productId+'/seckill',{}, {showLoading:false,showError:false});if(!r||r.code!==200||!r.data)throw new Error((r&&r.message)||'秒杀设置加载失败');
    let price=r.data.price===null?undefined:r.data.price;
    if(price===undefined && r.data.activityId && r.data.status==='ONGOING'){const prices=await this.$post('/marketing/shop/'+r.data.shopUserId+'/prices',[String(this.productId)],{showLoading:false,showError:false});if(!prices||prices.code!==200)throw new Error((prices&&prices.message)||'秒杀价格加载失败');price=(prices.data||{})[String(this.productId)];}
    if(seq!==this.sequence)return;this.setting=r.data;this.price=price;
   }catch(e){if(seq===this.sequence)this.error=e.message||'秒杀设置加载失败';}finally{if(seq===this.sequence)this.notifyChange();}
  },
  configure(){if(this.error){this.load();return;}this.formError='';this.form=createDefinition('SECKILL');this.form.productIds=[Number(this.productId)];
   if(this.setting && this.setting.activityId){this.form.id=this.setting.activityId;this.form.startsAt=this.setting.startsAt;this.form.endsAt=this.setting.endsAt;this.form.perUserLimit=this.setting.perUserLimit==null?'':String(this.setting.perUserLimit);}
   this.form.rules[0].benefit=this.price!==undefined && /^\d+(\.\d+)?$/.test(String(this.price))?String(this.price):'';this.open=true;
  },
  openTime(key){this.timeKey=key;this.timeOpen=true;},
  setDateTime(value){const pad=x=>String(x).padStart(2,'0');this.form[this.timeKey]=value.year+'-'+pad(value.month)+'-'+pad(value.day)+'T'+pad(value.hour)+':'+pad(value.minute)+':00';},
  async save(){if(this.busy||!this.form)return;this.formError='';try{const value=toPayload(this.form);this.busy=true;const res=await this.$post('/marketing/merchant/product/'+this.productId+'/seckill',{activityId:this.form.id||null,price:value.rules[0].benefit,startsAt:value.startsAt,endsAt:value.endsAt,perUserLimit:value.perUserLimit,ended:false},{showError:false});if(!res||res.code!==200||!res.data)throw new Error((res&&res.message)||'秒杀设置保存失败');this.open=false;uni.showToast({title:'设置成功',icon:'success'});await this.load();}catch(e){this.formError=e.message||'秒杀设置保存失败';uni.showToast({title:this.formError,icon:'none'});}finally{this.busy=false;}},
  end(){if(this.busy||!this.setting||!this.setting.activityId)return;const activityId=this.setting.activityId;this.open=false;uni.showModal({title:'结束秒杀',content:'确定结束当前商品的秒杀？',confirmText:'结束',cancelText:'取消',success:async result=>{if(!result.confirm){this.open=true;return;}this.busy=true;try{const res=await this.$post('/marketing/merchant/product/'+this.productId+'/seckill/end',{activityId},{showError:false});if(!res||res.code!==200)throw new Error((res&&res.message)||'结束秒杀失败');uni.showToast({title:'已结束',icon:'success'});await this.load();}catch(e){this.open=true;this.formError=e.message||'结束秒杀失败';uni.showToast({title:this.formError,icon:'none'});}finally{this.busy=false;}}});}
 }
};
</script>
<style scoped>
.mk-seckill-dialog{box-sizing:border-box;min-height:62vh;padding:0 30rpx calc(20rpx + env(safe-area-inset-bottom));display:flex;flex-direction:column;color:#333;font-size:28rpx;background:#fff}
.mk-seckill-dialog-title{text-align:center;font-size:32rpx;padding:28rpx 50rpx;font-weight:500}
.mk-seckill-dialog-fields{flex:1}
.mk-seckill-dialog-row{min-height:96rpx;display:flex;align-items:center;justify-content:space-between;gap:20rpx;border-bottom:1rpx solid #f0f0f0}
.mk-seckill-dialog-input{display:flex;align-items:center;gap:12rpx;width:220rpx;padding:0 16rpx;box-sizing:border-box;background:#f7f8fa;border-radius:8rpx}
.mk-seckill-dialog-input>text{color:#999;font-size:24rpx}
.mk-seckill-dialog-date{display:flex;align-items:center;gap:18rpx;color:#777;font-size:24rpx}
.mk-seckill-dialog-date picker{padding:18rpx 0}
.mk-seckill-dialog-error{color:#d83232;font-size:24rpx;padding-top:16rpx}
.mk-seckill-dialog-footer{display:flex;gap:20rpx;padding-top:28rpx}
.mk-seckill-dialog-end{flex:0 0 180rpx}
.mk-seckill-dialog-confirm{flex:1}
</style>
