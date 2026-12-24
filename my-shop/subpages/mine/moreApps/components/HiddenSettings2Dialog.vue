<template>
  <u-popup v-model="show" mode="bottom" border-radius="24" closeable :mask-close-able="true" :safe-area-inset-bottom="true" z-index="10050">
    <view class="hidden-settings">
      <view class="hidden-settings-title">隐藏设置2</view>
      <view class="hidden-settings-tip">设置后，商品列表按以下条件展示</view>
      <scroll-view scroll-y class="hidden-settings-body">
        <view class="hidden-settings-row" :class="{'is-disabled': textOnly}">
          <text class="hidden-settings-label">视频</text>
          <picker :disabled="textOnly" :value="videoIndex" :range="videoOptions" @change="selectVideo">
            <view class="hidden-settings-choice"><text>{{ textOnly ? '无视频' : videoOptions[videoIndex] }}</text><u-icon name="arrow-right" color="#999" size="24" /></view>
          </picker>
        </view>
        <view class="hidden-settings-range-row" :class="{'is-disabled': textOnly}">
          <view class="hidden-settings-label">图片数量</view>
          <view class="hidden-settings-range">
            <input v-model="form.minImages" :disabled="textOnly" type="number" maxlength="4" placeholder="最少张数" />
            <text>至</text>
            <input v-model="form.maxImages" :disabled="textOnly" type="number" maxlength="4" placeholder="最多张数" />
          </view>
        </view>
        <view class="hidden-settings-row">
          <text class="hidden-settings-label">价格文案</text>
          <picker :value="priceIndex" :range="priceOptions" @change="selectPrice">
            <view class="hidden-settings-choice"><text>{{ priceOptions[priceIndex] }}</text><u-icon name="arrow-right" color="#999" size="24" /></view>
          </picker>
        </view>
        <view class="hidden-settings-row">
          <text class="hidden-settings-label">仅文案无图视频</text>
          <switch :checked="textOnly" color="#42be73" @change="changeTextOnly" />
        </view>
      </scroll-view>
      <view class="hidden-settings-footer">
        <u-button class="hidden-settings-button" shape="circle" @click="reset">重置</u-button>
        <u-button class="hidden-settings-button" shape="circle" type="primary" @click="confirm">确定</u-button>
      </view>
    </view>
  </u-popup>
</template>
<script>
import { defaultHiddenSettings2, hiddenSettings2Account, readHiddenSettings2, saveHiddenSettings2 } from '@/utils/hiddenSettings2.js';
const values = ['', 'true', 'false'];
export default {
  data() {
    return {show:false, form:defaultHiddenSettings2(), account:'', videoOptions:['不限','有视频','无视频'], priceOptions:['不限','带价格文案','无价格文案']};
  },
  computed: {
    textOnly() { return this.form.textOnly === 'true'; },
    videoIndex() { return Math.max(0, values.indexOf(this.form.hasVideo)); },
    priceIndex() { return Math.max(0, values.indexOf(this.form.hasPriceText)); }
  },
  methods: {
    open() {
      this.account = hiddenSettings2Account();
      if (!this.account) { uni.showToast({title:'请先登录',icon:'none'}); return; }
      this.form = readHiddenSettings2();
      this.show = true;
    },
    selectVideo(e) { this.form.hasVideo = values[Number(e.detail.value)] || ''; },
    selectPrice(e) { this.form.hasPriceText = values[Number(e.detail.value)] || ''; },
    changeTextOnly(e) {
      this.form.textOnly = e.detail.value ? 'true' : '';
      if (this.form.textOnly) { this.form.hasVideo=''; this.form.minImages=''; this.form.maxImages=''; }
    },
    reset() { this.form = defaultHiddenSettings2(); },
    confirm() {
      try {
        const filters = saveHiddenSettings2(this.form, this.account);
        this.show = false;
        this.$emit('saved', filters);
        uni.showToast({title:'设置已保存',icon:'success'});
      } catch (e) { uni.showToast({title:e.message || '保存失败，请重试',icon:'none'}); }
    }
  }
};
</script>
<style scoped>
.hidden-settings{background:#fff;color:#252525}
.hidden-settings-title{text-align:center;font-size:34rpx;font-weight:600;padding:28rpx 72rpx 12rpx}
.hidden-settings-tip{text-align:center;color:#999;font-size:25rpx;padding:0 24rpx 26rpx;border-bottom:1rpx solid #f1f1f1}
.hidden-settings-body{height:520rpx}
.hidden-settings-row,.hidden-settings-range-row{margin:0 30rpx;padding:28rpx 0;border-bottom:1rpx solid #f2f2f2}
.hidden-settings-row{min-height:54rpx;display:flex;align-items:center;justify-content:space-between;gap:20rpx}
.hidden-settings-label{font-size:30rpx;line-height:1.5;flex:1;min-width:0}
.hidden-settings-choice{display:flex;align-items:center;gap:12rpx;font-size:28rpx;color:#888}
.hidden-settings-range{display:flex;align-items:center;gap:18rpx;margin-top:20rpx;font-size:28rpx}
.hidden-settings-range input{flex:1;width:0;min-width:0;box-sizing:border-box;height:68rpx;border-radius:34rpx;background:#f4f4f4;text-align:center;font-size:27rpx;padding:0 16rpx}
.hidden-settings-row switch{flex-shrink:0;transform:scale(.85);transform-origin:right center}
.is-disabled{color:#bbb}
.hidden-settings-footer{display:flex;gap:24rpx;padding:24rpx 30rpx 30rpx}
.hidden-settings-button{flex:1}
</style>
