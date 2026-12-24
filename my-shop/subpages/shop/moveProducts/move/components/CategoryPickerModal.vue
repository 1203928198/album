<template>
  <view v-if="visible" class="modal-mask cat-picker-mask" @tap="$emit('cancel')">
    <view class="cat-picker-sheet" @tap.stop>
      <view class="cat-picker-header">
        <text class="cat-picker-title">选择分类</text>
        <text class="cat-picker-close" @tap="$emit('cancel')">×</text>
      </view>

      <view class="cat-picker-search-row">
        <view class="cat-picker-search-box">
          <text class="cat-picker-search-icon">🔍</text>
          <input
            class="cat-picker-search-input"
            :value="categorySearchQuery"
            placeholder="搜索分类名称"
            @input="handleSearchInput"
          />
        </view>
      </view>

      <scroll-view scroll-y class="cat-picker-list" @touchmove.stop>
        <view
          v-for="node in filteredCustomCategories"
          :key="node.id"
          :class="['cat-picker-item', node.level === 1 ? 'cat-picker-item-l1' : 'cat-picker-item-l2', isNodeSelected(node) ? 'cat-picker-item-active' : '']"
          @tap="$emit('pick', node)"
        >
          <image v-if="node.categoryIcon" :src="node.categoryIcon" class="cat-picker-icon" mode="aspectFill" />
          <view v-else class="cat-picker-icon-empty"></view>
          <text class="cat-picker-name">{{ node.name }}</text>
          <text v-if="isNodeSelected(node)" class="cat-picker-check">✓</text>
        </view>
      </scroll-view>

      <view class="cat-picker-footer">
        <text class="cat-picker-count">已选择 {{ pickerSelectedCount }} 项</text>
        <view class="cat-picker-actions">
          <button class="cat-picker-cancel-btn" @tap="$emit('cancel')">取消</button>
          <button class="cat-picker-confirm-btn" @tap="$emit('confirm')">确定</button>
        </view>
      </view>
    </view>
  </view>
</template>

<script>
export default {
  name: 'CategoryPickerModal',
  props: {
    visible: Boolean,
    categorySearchQuery: {
      type: String,
      default: ''
    },
    filteredCustomCategories: {
      type: Array,
      default: () => []
    },
    pickerSelectedIds: {
      default: () => []
    },
    pickerSelectedCount: {
      type: Number,
      default: 0
    }
  },
  computed: {
    normalizedPickerSelectedIds() {
      const source = this.pickerSelectedIds
      if (Array.isArray(source)) {
        return source.reduce((acc, item) => {
          const id = this.normalizeCategoryId(item)
          if (id) acc[id] = true
          return acc
        }, {})
      }
      if (source && typeof source === 'object') {
        return Object.keys(source).reduce((acc, key) => {
          if (source[key]) acc[String(key)] = true
          return acc
        }, {})
      }
      return {}
    }
  },
  methods: {
    normalizeCategoryId(value) {
      if (value === undefined || value === null || value === '') return ''
      if (typeof value === 'object') {
        const raw = value.id !== undefined && value.id !== null && value.id !== ''
          ? value.id
          : (value.tagId !== undefined && value.tagId !== null && value.tagId !== ''
              ? value.tagId
              : value.groupId)
        return this.normalizeCategoryId(raw)
      }
      return String(value)
    },
    isNodeSelected(node) {
      const id = this.normalizeCategoryId(node && node.id)
      return !!(id && this.normalizedPickerSelectedIds[id])
    },
    handleSearchInput(event) {
      this.$emit('search-change', event && event.detail ? event.detail.value : '')
    }
  }
}
</script>

<style scoped>
.modal-mask {
  position: fixed;
  inset: 0;
  background: rgba(0, 0, 0, 0.6);
  display: flex;
  align-items: flex-end;
  z-index: 100;
}

.cat-picker-mask {
  z-index: 200;
}

.cat-picker-sheet {
  position: absolute;
  bottom: 0;
  left: 0;
  right: 0;
  background: #fff;
  border-radius: 32rpx 32rpx 0 0;
  height: 70vh;
  display: flex;
  flex-direction: column;
}

.cat-picker-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 32rpx 36rpx 24rpx;
  border-bottom: 1rpx solid #f0f0f0;
  flex-shrink: 0;
}

.cat-picker-title {
  font-size: 32rpx;
  font-weight: 700;
  color: #222;
}

.cat-picker-close {
  font-size: 36rpx;
  color: #aaa;
  padding: 8rpx;
}

.cat-picker-search-row {
  padding: 16rpx 28rpx 8rpx;
  border-bottom: 1rpx solid #f0f0f0;
  flex-shrink: 0;
}

.cat-picker-search-box {
  display: flex;
  align-items: center;
  background: #f5f5f5;
  border-radius: 40rpx;
  padding: 12rpx 24rpx;
}

.cat-picker-search-icon {
  font-size: 28rpx;
  margin-right: 12rpx;
}

.cat-picker-search-input {
  flex: 1;
  font-size: 26rpx;
  color: #333;
  height: 48rpx;
}

.cat-picker-list {
  height: calc(70vh - 314rpx - env(safe-area-inset-bottom));
}

.cat-picker-item {
  display: flex;
  align-items: center;
  padding: 24rpx 36rpx;
  border-bottom: 1rpx solid #f5f5f5;
}

.cat-picker-item-l1 {
  background: #f7f7f7;
  padding-top: 20rpx;
  padding-bottom: 20rpx;
}

.cat-picker-item-l2 {
  padding-left: 60rpx;
}

.cat-picker-item-active {
  background: #eef2ff !important;
}

.cat-picker-icon {
  width: 56rpx;
  height: 56rpx;
  border-radius: 10rpx;
  margin-right: 20rpx;
  flex-shrink: 0;
}

.cat-picker-icon-empty {
  width: 56rpx;
  height: 56rpx;
  margin-right: 20rpx;
  flex-shrink: 0;
}

.cat-picker-name {
  flex: 1;
  font-size: 30rpx;
  color: #222;
}

.cat-picker-item-l1 .cat-picker-name {
  font-weight: 600;
  color: #888;
  font-size: 26rpx;
}

.cat-picker-item-active .cat-picker-name {
  color: #4F7EFF;
  font-weight: 600;
}

.cat-picker-check {
  color: #4F7EFF;
  font-size: 32rpx;
  font-weight: 700;
  margin-left: 16rpx;
}

.cat-picker-footer {
  flex-shrink: 0;
  border-top: 1rpx solid #f0f0f0;
  padding: 20rpx 28rpx;
  padding-bottom: calc(20rpx + env(safe-area-inset-bottom));
}

.cat-picker-count {
  display: block;
  text-align: center;
  font-size: 24rpx;
  color: #999;
  margin-bottom: 16rpx;
}

.cat-picker-actions {
  display: flex;
  gap: 20rpx;
}

.cat-picker-cancel-btn {
  flex: 1;
  height: 80rpx;
  border-radius: 40rpx;
  border: 2rpx solid #ddd;
  background: #fff;
  font-size: 28rpx;
  color: #555;
}

.cat-picker-cancel-btn::after {
  border: none;
}

.cat-picker-confirm-btn {
  flex: 2;
  height: 80rpx;
  border-radius: 40rpx;
  background: #4F7EFF;
  border: none;
  font-size: 28rpx;
  color: #fff;
  font-weight: 600;
}

.cat-picker-confirm-btn::after {
  border: none;
}
</style>
