<template>
  <u-modal
    :value="show"
    title="同步商品"
    show-confirm-button
    show-cancel-button
    confirm-text="继续同步"
    cancel-text="修改加价"
    @confirm="onConfirm"
    @cancel="onCancel"
  >
    <view style="text-align: center; padding: 40rpx 0">
      <view style="font-size: 36rpx">确定要同步吗？</view>
    </view>
  </u-modal>
</template>

<script>
export default {
  inject: ["root"],
  data() {
    return {
      show: false,
    };
  },
  methods: {
    open() {
      this.show = true;
    },
    onConfirm() {
      this.show = false;
      uni.showToast({
        title: "同步完成",
        icon: "success",
      });
    },
    onCancel() {
      this.show = false;
      this.root.$refs.settingDialog.open();
    },
  },
};
</script>

<style scoped lang="scss"></style>
