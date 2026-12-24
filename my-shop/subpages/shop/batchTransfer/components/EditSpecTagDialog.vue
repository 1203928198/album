<template>
  <u-modal
    v-model="show"
    :title="title"
    @confirm="confirm"
    @cancel="cancel"
    show-confirm-button
    show-cancel-button
  >
    <view style="padding: 40rpx 30rpx">
      <input
        type="text"
        v-model="value"
        placeholder="请输入"
        style="text-align: center"
      />
    </view>
  </u-modal>
</template>

<script>
export default {
  inject: ["root"],
  data() {
    return {
      show: false,
      value: "",
      title: "",
      resolve: null,
    };
  },
  methods: {
    open(title, value) {
      return new Promise((resolve) => {
        this.resolve = resolve;
        this.show = true;
        this.title = title;
        if (value) {
          this.value = value;
        }
      });
    },
    confirm() {
      this.resolve(this.value);
      this.close();
    },
    cancel() {
      this.close();
    },
    close() {
      this.show = false;
      setTimeout(() => {
        this.value = "";
        this.title = "";
        this.resolve = null;
      }, 200);
    },
  },
};
</script>

<style scoped lang="scss"></style>
