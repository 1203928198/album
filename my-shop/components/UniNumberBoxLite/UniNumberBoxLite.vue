<template>
  <view class="uni-number-box-lite">
    <view class="uni-number-box-lite__btn" :class="{ disabled: current <= min || disabled }" @tap="minus">−</view>
    <input
      class="uni-number-box-lite__input"
      type="number"
      :value="current"
      :disabled="disabled"
      @input="handleInput"
      @blur="commitValue(current)"
    />
    <view class="uni-number-box-lite__btn" :class="{ disabled: current >= max || disabled }" @tap="plus">+</view>
  </view>
</template>

<script>
export default {
  name: 'UniNumberBoxLite',
  props: {
    value: { type: [Number, String], default: 0 },
    min: { type: [Number, String], default: 0 },
    max: { type: [Number, String], default: 999999 },
    step: { type: [Number, String], default: 1 },
    disabled: { type: Boolean, default: false }
  },
  data() {
    return {
      current: Number(this.value) || Number(this.min) || 0
    }
  },
  watch: {
    value(val) {
      this.current = this.normalize(val)
    }
  },
  methods: {
    normalize(value) {
      const min = Number(this.min)
      const max = Number(this.max)
      let num = Number(value)
      if (Number.isNaN(num)) num = min
      return Math.min(max, Math.max(min, num))
    },
    commitValue(value) {
      const next = this.normalize(value)
      this.current = next
      this.$emit('input', next)
      this.$emit('change', next)
    },
    minus() {
      if (this.disabled || this.current <= Number(this.min)) return
      this.commitValue(this.current - Number(this.step))
    },
    plus() {
      if (this.disabled || this.current >= Number(this.max)) return
      this.commitValue(this.current + Number(this.step))
    },
    handleInput(e) {
      this.current = e.detail.value
    }
  }
}
</script>

<style scoped>
.uni-number-box-lite {
  display: inline-flex;
  align-items: center;
  height: 56rpx;
  border: 1rpx solid #e5e5e5;
  border-radius: 8rpx;
  overflow: hidden;
  background: #fff;
}

.uni-number-box-lite__btn {
  width: 56rpx;
  height: 56rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #333;
  background: #f8f8f8;
  font-size: 30rpx;
}

.uni-number-box-lite__btn.disabled {
  color: #bbb;
}

.uni-number-box-lite__input {
  width: 72rpx;
  height: 56rpx;
  min-height: 56rpx;
  text-align: center;
  font-size: 26rpx;
}
</style>
