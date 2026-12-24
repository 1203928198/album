<template>
  <view class="uni-rate-lite">
    <text
      v-for="star in stars"
      :key="star.index"
      class="uni-rate-lite__star"
      :style="star.style"
    >★</text>
  </view>
</template>

<script>
export default {
  name: 'UniRateLite',
  props: {
    value: { type: [Number, String], default: 0 },
    max: { type: Number, default: 5 },
    size: { type: [Number, String], default: 24 },
    readonly: { type: Boolean, default: false },
    color: { type: String, default: '#ececec' },
    activeColor: { type: String, default: '#f7ba2a' }
  },
  computed: {
    stars() {
      const raw = String(this.size || 24)
      const fontSize = /rpx|px|em|rem|%$/.test(raw) ? raw : `${Number(raw) * 2}rpx`
      const value = Number(this.value)
      const stars = []

      for (let index = 1; index <= this.max; index += 1) {
        const color = value >= index ? this.activeColor : this.color
        stars.push({
          index,
          style: `font-size: ${fontSize}; color: ${color};`
        })
      }

      return stars
    }
  }
}
</script>

<style scoped>
.uni-rate-lite {
  display: inline-flex;
  align-items: center;
}

.uni-rate-lite__star {
  line-height: 1;
  margin-right: 2rpx;
}
</style>
