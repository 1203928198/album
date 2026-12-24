<template>
  <view class="uni-forms-item-lite">
    <view v-if="label" class="uni-forms-item-lite__label" :style="labelStyle">
      <text>{{ label }}</text>
    </view>
    <view class="uni-forms-item-lite__content">
      <slot></slot>
    </view>
  </view>
</template>

<script>
export default {
  name: 'UniFormsItemLite',
  props: {
    label: { type: String, default: '' },
    name: { type: String, default: '' },
    labelWidth: { type: [String, Number], default: '' }
  },
  computed: {
    labelStyle() {
      if (this.labelWidth === '' || this.labelWidth == null) return {}
      const raw = String(this.labelWidth)
      return { width: /rpx|px|%|em|rem$/.test(raw) ? raw : `${raw}rpx` }
    }
  }
}
</script>

<style scoped>
.uni-forms-item-lite {
  display: flex;
  align-items: flex-start;
  padding: 18rpx 0;
}

.uni-forms-item-lite__label {
  width: 160rpx;
  flex-shrink: 0;
  padding-top: 18rpx;
  color: #333;
  font-size: 28rpx;
}

.uni-forms-item-lite__content {
  flex: 1;
  min-width: 0;
}
</style>
