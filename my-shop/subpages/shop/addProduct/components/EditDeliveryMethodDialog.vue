<template>
  <view>
    <u-popup v-model="show" mode="bottom" closeable>
      <view style="font-size: 28rpx; text-align: center; padding: 16rpx 0"
        >设置发货方式</view
      >

      <view style="padding: 16rpx 24rpx; height: 640rpx; overflow: auto">
        <u-form :model="form" ref="uForm" label-width="200rpx">
          <u-form-item label="发货方式">
            <u-radio-group v-model="form.deliveryMethod">
              <u-radio name="a"> 固定值 </u-radio>
              <u-radio name="b"> 包邮 </u-radio>
              <u-radio name="c"> 根据买家距离估算 </u-radio>
            </u-radio-group>
          </u-form-item>
          <u-form-item label="固定值" v-if="form.deliveryMethod == 'a'">
            <u-input v-model="form.fixedPrice" />
            <template #right> (元) </template>
          </u-form-item>
        </u-form>
      </view>

      <view class="footer">
        <u-button class="button" shape="circle" type="primary" @click="confirm"
          >确定</u-button
        >
      </view>
      <view class="safe-area-inset-bottom"></view>
    </u-popup>
    <EditSpecTagDialog ref="editSpecTagDialog"></EditSpecTagDialog>
  </view>
</template>

<script>
import EditSpecTagDialog from "./EditSpecTagDialog.vue";

export default {
  components: { EditSpecTagDialog },
  inject: ["root"],
  data() {
    return {
      show: false,
      form: {
        deliveryMethod: "a", // fixed or ratio
        fixedPrice: 0,
      },
    };
  },
  methods: {
    open() {
      this.show = true;
      this.form.deliveryMethod = this.root.product.deliveryMethod;
      this.form.fixedPrice = this.root.product.fixedPrice;
    },
    confirm() {
      this.show = false;
      this.root.product.deliveryMethod = this.form.deliveryMethod;
      this.root.product.fixedPrice = this.form.fixedPrice;
    },
    cancel() {
      this.show = false;
    },
  },
};
</script>

<style scoped lang="scss">
.footer {
  padding: 16rpx 24rpx;
  gap: 16rpx;
}
</style>
