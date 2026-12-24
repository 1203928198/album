<template>
  <view
    class="uni-swipe-action-item-lite"
    @touchstart="onTouchStart"
    @touchmove="onTouchMove"
    @touchend="onTouchEnd"
    @touchcancel="onTouchEnd"
  >
    <view class="uni-swipe-action-item-lite__right" :style="{ width: actionWidth + 'rpx' }">
      <view
        v-for="(option, index) in normalizedRightOptions"
        :key="index"
        class="uni-swipe-action-item-lite__btn"
        :style="option.style"
        @tap.stop="handleOptionTap(option, index)"
      >
        <text>{{ option.text }}</text>
      </view>
    </view>
    <view class="uni-swipe-action-item-lite__content" :style="contentStyle" @tap="handleContentTap">
      <slot></slot>
    </view>
  </view>
</template>

<script>
export default {
  name: 'UniSwipeActionItemLite',
  props: {
    rightOptions: {
      type: Array,
      default() {
        return []
      }
    },
    disabled: {
      type: Boolean,
      default: false
    }
  },
  data() {
    return {
      opened: false,
      startX: 0,
      startY: 0,
      deltaX: 0,
      moving: false
    }
  },
  computed: {
    normalizedRightOptions() {
      return (this.rightOptions || []).map(item => ({
        text: item && item.text ? item.text : '',
        style: Object.assign({
          backgroundColor: '#dd524d',
          color: '#fff'
        }, (item && item.style) || {})
      }))
    },
    actionWidth() {
      return Math.max(this.normalizedRightOptions.length, 1) * 150
    },
    translateX() {
      if (this.moving) {
        return Math.max(-this.actionWidth, Math.min(0, this.deltaX))
      }
      return this.opened ? -this.actionWidth : 0
    },
    contentStyle() {
      return {
        transform: `translateX(${this.translateX}rpx)`
      }
    }
  },
  methods: {
    onTouchStart(e) {
      if (this.disabled) return
      const touch = e.touches && e.touches[0]
      if (!touch) return
      this.startX = touch.clientX
      this.startY = touch.clientY
      this.deltaX = this.opened ? -this.actionWidth : 0
      this.moving = true
    },
    onTouchMove(e) {
      if (this.disabled || !this.moving) return
      const touch = e.touches && e.touches[0]
      if (!touch) return
      const diffX = touch.clientX - this.startX
      const diffY = touch.clientY - this.startY
      if (Math.abs(diffY) > Math.abs(diffX) && Math.abs(diffY) > 12) return
      this.deltaX = (this.opened ? -this.actionWidth : 0) + diffX * 2
    },
    onTouchEnd() {
      if (this.disabled || !this.moving) return
      this.opened = this.translateX < -this.actionWidth / 2
      this.deltaX = 0
      this.moving = false
    },
    handleContentTap(e) {
      if (this.opened) {
        this.opened = false
        return
      }
      this.$emit('click-content', e)
    },
    handleOptionTap(option, index) {
      this.opened = false
      this.$emit('click', { content: option, index })
    },
    close() {
      this.opened = false
    },
    open() {
      this.opened = true
    }
  }
}
</script>

<style scoped>
.uni-swipe-action-item-lite {
  position: relative;
  overflow: hidden;
  width: 100%;
}

.uni-swipe-action-item-lite__right {
  position: absolute;
  top: 0;
  right: 0;
  bottom: 0;
  display: flex;
  z-index: 1;
}

.uni-swipe-action-item-lite__btn {
  width: 150rpx;
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 26rpx;
}

.uni-swipe-action-item-lite__content {
  position: relative;
  z-index: 2;
  background: #fff;
  transition: transform 0.18s ease;
}
</style>
