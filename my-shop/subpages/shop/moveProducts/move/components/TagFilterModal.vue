<template>
  <view v-if="visible" class="modal-mask" @tap.stop="$emit('close')" @touchmove.stop.prevent>
    <view class="tag-filter-sheet" @tap.stop>
      <view class="tag-filter-header">
        <text class="tag-filter-title">选择分类</text>
        <text class="tag-filter-close" @tap.stop="$emit('close')">✕</text>
      </view>
      <scroll-view scroll-y class="tag-filter-list">
        <view v-if="tagsLoading" class="tag-filter-loading">
          <u-loading mode="circle" size="40"></u-loading>
          <text class="tag-filter-loading__text">加载分类中...</text>
        </view>
        <template v-else>
          <view :class="['tf-item', !activeTagFilter ? 'tf-item-active' : '']" @tap.stop="$emit('select', null)">
            <text class="tf-item-name">全部商品</text>
            <text v-if="!activeTagFilter" class="tf-item-check">✓</text>
          </view>
          <view v-for="group in resolvedGroups" :key="group.groupId">
            <view class="tf-group-header">
              <text class="tf-group-name">{{ group.groupName }}</text>
            </view>
            <view v-for="tag in group.resolvedTags" :key="tag.tagId"
                  :class="['tf-item', 'tf-item-child', activeTagFilter && activeTagFilter.tagId === tag.tagId ? 'tf-item-active' : '']"
                  @tap.stop="$emit('select', tag)">
              <image v-if="tag.tagImage" :src="tag.tagImage" class="tf-item-img" mode="aspectFill" />
              <view v-else class="tf-item-img-placeholder"></view>
              <text class="tf-item-name">{{ tag.tagName }}</text>
              <text class="tf-item-count">{{ tag.itemCount }}</text>
              <text v-if="activeTagFilter && activeTagFilter.tagId === tag.tagId" class="tf-item-check">✓</text>
            </view>
          </view>
          <view v-if="ungroupedTags.length > 0">
            <view class="tf-group-header">
              <text class="tf-group-name">其他</text>
            </view>
            <view v-for="tag in ungroupedTags" :key="tag.tagId"
                  :class="['tf-item', 'tf-item-child', activeTagFilter && activeTagFilter.tagId === tag.tagId ? 'tf-item-active' : '']"
                  @tap.stop="$emit('select', tag)">
              <image v-if="tag.tagImage" :src="tag.tagImage" class="tf-item-img" mode="aspectFill" />
              <view v-else class="tf-item-img-placeholder"></view>
              <text class="tf-item-name">{{ tag.tagName }}</text>
              <text class="tf-item-count">{{ tag.itemCount }}</text>
              <text v-if="activeTagFilter && activeTagFilter.tagId === tag.tagId" class="tf-item-check">✓</text>
            </view>
          </view>
        </template>
      </scroll-view>
    </view>
  </view>
</template>

<script>
export default {
  name: 'TagFilterModal',
  props: {
    visible: Boolean,
    tagsLoading: Boolean,
    activeTagFilter: {
      type: Object,
      default: null
    },
    resolvedGroups: {
      type: Array,
      default: () => []
    },
    ungroupedTags: {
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

.tag-filter-sheet {
  position: absolute;
  bottom: 0;
  left: 0;
  right: 0;
  background: #fff;
  border-radius: 24rpx 24rpx 0 0;
  max-height: 70vh;
  display: flex;
  flex-direction: column;
  padding-bottom: env(safe-area-inset-bottom);
  height: 900rpx;
}

.tag-filter-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 28rpx 32rpx 16rpx;
  border-bottom: 1rpx solid #f0f0f0;
}

.tag-filter-title {
  font-size: 32rpx;
  font-weight: 700;
  color: #333;
}

.tag-filter-close {
  font-size: 36rpx;
  color: #aaa;
  padding: 8rpx;
}

.tag-filter-list {
  flex: 1;
  height: 500rpx;
}

.tag-filter-loading {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 80rpx 0;
}

.tag-filter-loading__text {
  font-size: 28rpx;
  color: #999;
  margin-top: 20rpx;
}

.tf-group-header {
  padding: 16rpx 32rpx 8rpx;
  background: #f8f8f8;
}

.tf-group-name {
  font-size: 24rpx;
  color: #999;
  font-weight: 600;
}

.tf-item {
  display: flex;
  align-items: center;
  padding: 24rpx 32rpx;
  border-bottom: 1rpx solid #f5f5f5;
}

.tf-item-child {
  padding-left: 48rpx;
}

.tf-item-active {
  background: #eef2ff;
}

.tf-item-img {
  width: 72rpx;
  height: 72rpx;
  border-radius: 8rpx;
  margin-right: 16rpx;
  flex-shrink: 0;
}

.tf-item-img-placeholder {
  width: 72rpx;
  height: 72rpx;
  border-radius: 8rpx;
  margin-right: 16rpx;
  flex-shrink: 0;
  background: #f0f0f0;
}

.tf-item-name {
  flex: 1;
  font-size: 28rpx;
  color: #333;
}

.tf-item-count {
  font-size: 24rpx;
  color: #bbb;
  margin-right: 12rpx;
}

.tf-item-check {
  font-size: 28rpx;
  color: #4F7EFF;
  font-weight: 700;
}
</style>
