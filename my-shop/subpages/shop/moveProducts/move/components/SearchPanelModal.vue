<template>
  <view v-if="visible" class="modal-mask search-panel-mask" @tap.stop="$emit('close')" @touchmove.stop.prevent>
    <view class="search-panel-sheet" @tap.stop>
      <view class="search-panel-header">
        <text class="search-panel-title">请选择时间范围</text>
        <text class="search-panel-close" @tap.stop="$emit('close')">×</text>
      </view>
      <view class="search-panel-body">
        <view class="search-panel-date-row">
          <picker class="search-panel-date-picker" mode="date" :value="searchPanelForm.startDate"
                  @change="$emit('change-date', 'startDate', $event)">
            <view class="search-panel-date-input">
              <text :class="searchPanelForm.startDate ? 'search-panel-date-value' : 'search-panel-date-placeholder'">
                {{ searchPanelForm.startDate || '开始时间' }}
              </text>
            </view>
          </picker>
          <text class="search-panel-date-separator">至</text>
          <picker class="search-panel-date-picker" mode="date" :value="searchPanelForm.endDate"
                  @change="$emit('change-date', 'endDate', $event)">
            <view class="search-panel-date-input">
              <text :class="searchPanelForm.endDate ? 'search-panel-date-value' : 'search-panel-date-placeholder'">
                {{ searchPanelForm.endDate || '结束时间' }}
              </text>
            </view>
          </picker>
        </view>
        <view class="search-shortcut-grid">
          <view v-for="item in searchShortcutOptions" :key="item.value" class="search-shortcut-item"
                @tap.stop="$emit('shortcut', item.value)">
            <text class="search-shortcut-text">{{ item.label }}</text>
          </view>
        </view>

      </view>
      <view class="search-panel-footer">
        <button class="search-panel-reset-btn" @tap.stop="$emit('reset')">重置</button>
        <button class="search-panel-confirm-btn" @tap.stop="$emit('confirm')">确定</button>
      </view>
    </view>
  </view>
</template>

<script>
export default {
  name: 'SearchPanelModal',
  props: {
    visible: Boolean,
    searchPanelForm: {
      type: Object,
      default: () => ({
        startDate: '',
        endDate: '',
        migratedOnly: ''
      })
    },
    searchShortcutOptions: {
      type: Array,
      default: () => []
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

.search-panel-mask {
  z-index: 120;
}

.search-panel-sheet {
  position: absolute;
  left: 0;
  right: 0;
  bottom: 0;
  background: #fff;
  border-radius: 28rpx 28rpx 0 0;
  padding: 28rpx 24rpx calc(24rpx + env(safe-area-inset-bottom));
}

.search-panel-header {
  display: flex;
  align-items: center;
  justify-content: center;
  position: relative;
}

.search-panel-title {
  font-size: 34rpx;
  color: #2b3340;
  font-weight: 700;
}

.search-panel-close {
  position: absolute;
  right: 0;
  top: 50%;
  transform: translateY(-50%);
  font-size: 42rpx;
  color: #98a2b3;
  line-height: 1;
}

.search-panel-body {
  padding: 44rpx 8rpx 72rpx;
}

.search-panel-date-row {
  display: flex;
  align-items: center;
  gap: 16rpx;
}

.search-panel-date-picker {
  flex: 1;
}

.search-panel-date-input {
  width: 100%;
  height: 74rpx;
  border-radius: 14rpx;
  background: #f5f7fb;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 0 20rpx;
  box-sizing: border-box;
}

.search-panel-date-value,
.search-panel-date-placeholder {
  font-size: 26rpx;
}

.search-panel-date-value {
  color: #2b3340;
}

.search-panel-date-placeholder {
  color: #98a2b3;
}

.search-panel-date-separator {
  font-size: 28rpx;
  color: #7b8794;
  flex-shrink: 0;
}

.search-shortcut-grid {
  display: flex;
  flex-wrap: wrap;
  gap: 18rpx;
  margin-top: 28rpx;
}

.search-shortcut-item {
  width: calc((100% - 36rpx) / 3);
  height: 66rpx;
  border-radius: 14rpx;
  background: #f5f7fb;
  display: flex;
  align-items: center;
  justify-content: center;
}

.search-shortcut-text {
  font-size: 26rpx;
  color: #556070;
  font-weight: 500;
}

.migrated-filter-section {
  margin-top: 32rpx;
}

.migrated-filter-label {
  font-size: 28rpx;
  color: #2b3340;
  font-weight: 600;
  margin-bottom: 18rpx;
  display: block;
}

.migrated-filter-options {
  display: flex;
  gap: 18rpx;
}

.migrated-filter-btn {
  flex: 1;
  height: 66rpx;
  border-radius: 14rpx;
  background: #f5f7fb;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 26rpx;
  color: #556070;
  font-weight: 500;
}

.migrated-filter-active {
  background: #e8f0fe;
  color: #007aff;
  font-weight: 600;
}

.search-panel-footer {
  display: flex;
  align-items: center;
  gap: 20rpx;
}

.search-panel-reset-btn,
.search-panel-confirm-btn {
  flex: 1;
  height: 76rpx;
  border-radius: 16rpx;
  font-size: 28rpx;
  font-weight: 600;
  border: none;
}

.search-panel-reset-btn::after,
.search-panel-confirm-btn::after {
  border: none;
}

.search-panel-reset-btn {
  background: #f3f5f8;
  color: #556070;
}

.search-panel-confirm-btn {
  background: linear-gradient(135deg, #4F7EFF 0%, #3F6DF2 100%);
  color: #fff;
}
</style>
