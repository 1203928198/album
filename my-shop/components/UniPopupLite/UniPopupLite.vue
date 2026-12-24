<template>
  <view v-if="visible" class="uni-popup-lite" :class="[`uni-popup-lite--${currentType}`]">
    <view class="uni-popup-lite__mask" @tap="handleMaskTap"></view>
    <view
      class="uni-popup-lite__content"
      :class="[`uni-popup-lite__content--${currentType}`, { 'uni-popup-lite__content--safe': safeAreaInsetBottom }]"
      :style="contentStyle"
      @tap.stop
    >
      <slot></slot>
    </view>
  </view>
</template>

<script>
export default {
  name: 'UniPopupLite',
  props: {
    type: { type: String, default: 'center' },
    backgroundColor: { type: String, default: '' },
    borderRadius: { type: [String, Number], default: '' },
    maskClick: { type: Boolean, default: true },
    isMaskClick: { type: Boolean, default: true },
    safeAreaInsetBottom: { type: Boolean, default: false }
  },
  data() {
    return {
      visible: false,
      currentType: this.type || 'center'
    }
  },
  computed: {
    contentStyle() {
      const style = {}
      if (this.backgroundColor) style.backgroundColor = this.backgroundColor
      if (this.borderRadius !== '' && this.borderRadius != null) {
        const raw = String(this.borderRadius)
        style.borderRadius = /rpx|px|%|em|rem$/.test(raw) ? raw : `${raw}rpx`
      }
      return style
    }
  },
  methods: {
    open(type) {
      this.currentType = type || this.type || 'center'
      this.visible = true
      this.$emit('change', { show: true, type: this.currentType })
    },
    close() {
      if (!this.visible) return
      this.visible = false
      this.$emit('change', { show: false, type: this.currentType })
    },
    handleMaskTap() {
      this.$emit('maskClick')
      if (this.maskClick !== false && this.isMaskClick !== false) {
        this.close()
      }
    }
  }
}
</script>

<style scoped>
.uni-popup-lite {
  position: fixed;
  left: 0;
  right: 0;
  top: 0;
  bottom: 0;
  z-index: 999;
  pointer-events: auto;
}

.uni-popup-lite__mask {
  position: absolute;
  left: 0;
  right: 0;
  top: 0;
  bottom: 0;
  background: rgba(0, 0, 0, 0.45);
}

.uni-popup-lite__content {
  position: absolute;
  background: #fff;
  overflow: hidden;
}

.uni-popup-lite__content--center {
  left: 50%;
  top: 50%;
  transform: translate(-50%, -50%);
  border-radius: 24rpx;
}

.uni-popup-lite__content--bottom {
  left: 0;
  right: 0;
  bottom: 0;
  border-radius: 28rpx 28rpx 0 0;
}

.uni-popup-lite__content--top {
  left: 0;
  right: 0;
  top: 0;
  border-radius: 0 0 28rpx 28rpx;
}

.uni-popup-lite__content--left {
  left: 0;
  top: 0;
  bottom: 0;
}

.uni-popup-lite__content--right {
  right: 0;
  top: 0;
  bottom: 0;
}

.uni-popup-lite__content--safe {
  padding-bottom: env(safe-area-inset-bottom);
  padding-bottom: constant(safe-area-inset-bottom);
}
</style>
