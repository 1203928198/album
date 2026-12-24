<template>
  <picker
    mode="selector"
    :range="displayList"
    range-key="text"
    :value="selectedIndex"
    :disabled="disabled"
    @change="handlePickerChange"
  >
    <view class="uni-data-select-lite" :class="{ 'uni-data-select-lite--placeholder': selectedIndex < 0 }">
      <text>{{ selectedText }}</text>
      <text class="uni-data-select-lite__arrow">⌄</text>
    </view>
  </picker>
</template>

<script>
export default {
  name: 'UniDataSelectLite',
  props: {
    value: { type: [String, Number, Boolean], default: '' },
    localdata: {
      type: Array,
      default() {
        return []
      }
    },
    clear: { type: Boolean, default: true },
    disabled: { type: Boolean, default: false },
    placeholder: { type: String, default: '请选择' }
  },
  computed: {
    displayList() {
      return (this.localdata || []).map(item => ({
        text: item && item.text != null ? item.text : String(item && item.value != null ? item.value : ''),
        value: item && item.value != null ? item.value : item
      }))
    },
    selectedIndex() {
      return this.displayList.findIndex(item => String(item.value) === String(this.value))
    },
    selectedText() {
      return this.selectedIndex >= 0 ? this.displayList[this.selectedIndex].text : this.placeholder
    }
  },
  methods: {
    handlePickerChange(e) {
      const index = Number(e.detail.value)
      const item = this.displayList[index]
      const value = item ? item.value : ''
      this.$emit('input', value)
      this.$emit('update:value', value)
      this.$emit('change', value)
    }
  }
}
</script>

<style scoped>
.uni-data-select-lite {
  min-height: 64rpx;
  padding: 0 20rpx;
  border: 1rpx solid #e5e5e5;
  border-radius: 8rpx;
  display: flex;
  align-items: center;
  justify-content: space-between;
  color: #333;
  background: #fff;
  font-size: 26rpx;
}

.uni-data-select-lite--placeholder {
  color: #999;
}

.uni-data-select-lite__arrow {
  margin-left: 12rpx;
  color: #999;
  font-size: 24rpx;
}
</style>
