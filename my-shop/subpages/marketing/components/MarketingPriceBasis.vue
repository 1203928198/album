<template>
 <view class="mk-basis" :class="{'mk-basis-open':open}">
  <view v-if="open" class="mk-basis-dismiss" @click="open=false" />
  <view class="mk-basis-trigger" @click="open=!open"><text>{{label}}</text><text class="mk-basis-arrow">⌄</text></view>
  <view v-if="open" class="mk-basis-options"><view v-for="option in options" :key="option.value" class="mk-basis-option" :class="{'mk-basis-selected':value===option.value}" @click.stop="select(option.value)"><text>{{option.label}}</text><text>{{value===option.value?'✓':''}}</text></view></view>
 </view>
</template>
<script>
import {PRICE_BASES} from '@/utils/marketingForm';
export default {props:{value:{type:String,required:true}},data(){return{open:false,options:PRICE_BASES};},computed:{label(){return(this.options.find(o=>o.value===this.value)||{}).label;}},methods:{select(value){this.$emit('input',value);this.open=false;}}};
</script>
<style scoped>
.mk-basis{position:relative;min-width:210rpx}.mk-basis-open{z-index:55}.mk-basis-trigger{position:relative;z-index:2;display:flex;align-items:center;justify-content:center;gap:18rpx;background:#f8f9fb;border-radius:12rpx;padding:14rpx 20rpx}.mk-basis-arrow{color:#bbb}.mk-basis-dismiss{position:fixed;inset:0;z-index:1}.mk-basis-options{position:absolute;top:100%;right:0;width:210rpx;z-index:2;background:#fff;border-radius:14rpx;box-shadow:0 8rpx 24rpx rgba(0,0,0,.12);padding:10rpx 0}.mk-basis-option{display:flex;justify-content:space-between;padding:20rpx 24rpx;line-height:1.5;white-space:nowrap}.mk-basis-selected{color:#ff4d55}
</style>
