<template>
  <view>
    <u-popup v-model="show" mode="bottom" closeable>
      <view style="font-size: 36rpx; text-align: center; padding: 20rpx 0"
        >设置加价方式</view
      >

      <view style="padding: 20rpx 30rpx; height: 800rpx; overflow: auto">
        <u-form :model="form" ref="uForm" label-width="200rpx">
          <u-form-item label="加价方式">
            <u-radio-group v-model="form.priceMarkupType">
              <u-radio name="fixed"> 固定值 </u-radio>
              <u-radio name="ratio"> 比例 </u-radio>
            </u-radio-group>
          </u-form-item>
          <u-form-item label="固定值" v-if="form.priceMarkupType == 'fixed'"
            ><u-input v-model="form.priceMarkupFixed" />
            <template #right> (元) </template>
          </u-form-item>
          <u-form-item label="比例" v-if="form.priceMarkupType == 'ratio'">
            <u-input v-model="form.priceMarkupRatio" />
            <template #right> (%) </template></u-form-item
          >
        </u-form>
      </view>

      <view class="footer">
        <u-button class="button" shape="circle" type="primary" @click="confirm"
          >确定</u-button
        >
      </view>
      <view class="safe-area-inset-bottom"></view>
    </u-popup>
  </view>
</template>

<script>
export default {
  data() {
    return {
      show: false,
      form: {
        priceMarkupType: "fixed", // fixed or ratio
        priceMarkupFixed: 0,
        priceMarkupRatio: 0,
      },
      resolve: null,
    };
  },
  methods: {
    open(oldForm) {
      return new Promise((resolve, reject) => {
        this.resolve = resolve;
        this.show = true;
        this.form = JSON.parse(JSON.stringify(oldForm));
      });
    },
    confirm() {
      this.show = false;
      this.resolve(JSON.parse(JSON.stringify(this.form)));
    },
    cancel() {
      this.show = false;
    },
  },
};
</script>

<style scoped lang="scss">
.footer {
  padding: 20rpx 30rpx;
  gap: 20rpx;
}
</style>
