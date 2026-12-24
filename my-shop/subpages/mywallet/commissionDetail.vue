<template>
  <scroll-view scroll-y class="wallet-outer-scroll" :style="{ height: 'calc(100vh - var(--window-top, 0px))' }"
      :refresher-enabled="_refresherEnabled"
      <!-- #ifdef APP-PLUS -->
      :refresher-default-style="_appRefreshStyle"
      <!-- #endif -->
      :refresher-triggered="refreshTriggered"
      @refresherrefresh="onScrollViewRefresh">
  <!-- #ifdef APP-PLUS -->
  <view v-if="refreshTriggered" class="app-refresh-indicator">
    <view class="app-refresh-dot"></view>
    <view class="app-refresh-dot"></view>
    <view class="app-refresh-dot"></view>
  </view>
  <!-- #endif -->
  <view class="detail-container">

    <!-- 状态筛选Tab -->
    <view class="filter-section">
      <view class="filter-item" :class="{active: activeFilter === -1}" @click="changeFilter(-1)">全部</view>
      <view class="filter-item" :class="{active: activeFilter === 0}" @click="changeFilter(0)">待结算</view>
      <view class="filter-item" :class="{active: activeFilter === 1}" @click="changeFilter(1)">已结算</view>
      <view class="filter-item" :class="{active: activeFilter === 2}" @click="changeFilter(2)">已扣除</view>
    </view>

    <!-- 明细列表 -->
    <view class="record-list">
      <view class="record-item" v-for="item in recordList" :key="item.id">
        <view class="item-left">
          <image class="item-avatar" :src="walletAvatar(item.userAvatar)" mode="aspectFill" @error="onAvatarError(item)"></image>
          <view class="item-info">
            <text class="item-title">{{ item.userNickname || item.sourceDescription }}</text>
            <text class="item-desc">{{ item.sourceDescription }}</text>
            <text class="item-time">{{ formatTime(item.createTime) }}</text>
            <text class="item-settle-info" v-if="item.status === 0 && item.expectedSettleTime">
              预计 {{ formatTime(item.expectedSettleTime) }} 结算
            </text>
            <text class="item-settle-info settled" v-if="item.status === 1 && item.settleTime">
              {{ formatTime(item.settleTime) }} 已结算到余额
            </text>
            <text class="item-settle-info revoked" v-if="item.status === 2 && item.remark">
              {{ item.remark }}
            </text>
          </view>
        </view>
        <view class="item-right">
          <text class="item-amount" :class="{'revoked': item.status === 2 || item.status === 3}">
            {{ (item.status === 2 || item.status === 3) ? '-' : '+' }}{{ formatMoney(item.commissionAmount) }}
          </text>
          <view class="item-tags">
            <text class="item-status" :style="{color: getStatusColor(item.status)}">{{ item.statusText }}</text>
            <text class="item-type-tag">{{ item.settleTypeText }}</text>
          </view>
        </view>
      </view>

      <view class="load-more">
        <text v-if="loading">加载中...</text>
        <text v-else-if="noMore">没有更多了</text>
        <text v-else-if="recordList.length === 0">暂无佣金记录</text>
      </view>
    </view>
  </view>
  </scroll-view>
</template>

<script>
import { normalizeImageUrl } from '@/utils/imageUrl.js';
import { uploadUrl } from '@/utils/BaseUrl.js';
export default {
  data() {
    return {
      activeFilter: -1, // -1全部 0待结算 1已结算 2已扣除
      loading: false,
      noMore: false,
      page: 1,
      pageSize: 20,
      recordList: [],
      defaultAvatar: '/static/default-avatar.png'
    }
  },
  onLoad() {
    this.loadData();
  },
  methods: {
    walletAvatar(value) {
      const url = value == null ? '' : String(value).trim();
      return (/^https?:\/\//i.test(url) ? url : normalizeImageUrl(url, uploadUrl)) || this.defaultAvatar;
    },
    onAvatarError(item) {
      this.$set(item, 'userAvatar', '');
    },
    async loadData() {
      if (this.loading || this.noMore) return;
      this.loading = true;
      try {
        const params = { page: this.page, pageSize: this.pageSize };
        if (this.activeFilter >= 0) {
          params.status = this.activeFilter;
        }

        const res = await this.$get('/commission/detail/list', params);
        if (res.code === 200 && res.data) {
          const newRecords = res.data.items || res.data.list || res.data.records || [];
          if (this.page === 1) {
            this.recordList = newRecords;
          } else {
            this.recordList = [...this.recordList, ...newRecords];
          }
          if (newRecords.length < this.pageSize) {
            this.noMore = true;
          }
        }
      } catch (error) {
        console.error('加载佣金明细失败:', error);
        uni.showToast({ title: '加载失败', icon: 'none' });
      } finally {
        this.loading = false;
      }
    },

    changeFilter(status) {
      this.activeFilter = status;
      this.page = 1;
      this.noMore = false;
      this.recordList = [];
      this.loadData();
    },

    loadMore() {
      if (this.loading || this.noMore) return;
      this.page++;
      this.loadData();
    },

    getStatusColor(status) {
      const map = { 0: '#E6A23C', 1: '#67C23A', 2: '#F56C6C', 3: '#F56C6C' };
      return map[status] || '#999';
    },

    formatMoney(val) {
      if (val === null || val === undefined) return '0.00';
      return parseFloat(val).toFixed(2);
    },

    formatTime(dateTime) {
      if (!dateTime) return '';
      const str = String(dateTime);
      if (str.includes('T')) {
        return str.replace('T', ' ').substring(0, 19);
      }
      return str.substring(0, 19);
    }
  }
}
</script>

<style scoped>
.detail-container {
  padding: 20rpx 20rpx 100rpx;
  background-color: #f5f5f5;
}

.filter-section {
  display: flex; background-color: #fff;
  padding: 20rpx 0; margin-bottom: 20rpx;
  border-radius: 12rpx;
  box-shadow: 0 4rpx 12rpx rgba(0, 0, 0, 0.05);
}
.filter-item {
  flex: 1; text-align: center; font-size: 28rpx;
  color: #666; padding: 15rpx 0;
}
.filter-item.active {
  color: #3a7bd5; font-weight: bold; position: relative;
}
.filter-item.active:after {
  content: ''; position: absolute; bottom: 0; left: 50%;
  transform: translateX(-50%); width: 60rpx; height: 6rpx;
  background-color: #3a7bd5; border-radius: 3rpx;
}

.record-list { }
.record-item {
  display: flex; justify-content: space-between; align-items: flex-start;
  padding: 25rpx 30rpx; background: #fff; border-radius: 12rpx;
  margin-bottom: 16rpx;
  box-shadow: 0 2rpx 8rpx rgba(0, 0, 0, 0.04);
}
.item-left { display: flex; align-items: flex-start; flex: 1; min-width: 0; }
.item-avatar {
  width: 72rpx; height: 72rpx; border-radius: 50%;
  flex-shrink: 0; margin-right: 20rpx;
}
.item-info { display: flex; flex-direction: column; flex: 1; min-width: 0; }
.item-title { font-size: 28rpx; color: #333; margin-bottom: 4rpx; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.item-desc { font-size: 24rpx; color: #999; margin-bottom: 4rpx; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.item-time { font-size: 24rpx; color: #999; }
.item-settle-info { font-size: 22rpx; color: #E6A23C; margin-top: 6rpx; }
.item-settle-info.settled { color: #67C23A; }
.item-settle-info.revoked { color: #F56C6C; }

.item-right { display: flex; flex-direction: column; align-items: flex-end; }
.item-amount { font-size: 32rpx; font-weight: 500; color: #FF6A00; }
.item-amount.revoked { color: #F56C6C; text-decoration: line-through; }
.item-tags { display: flex; gap: 8rpx; margin-top: 8rpx; }
.item-status { font-size: 22rpx; }
.item-type-tag {
  font-size: 20rpx; color: #909399; background: #f4f4f5;
  padding: 2rpx 10rpx; border-radius: 4rpx;
}
.load-more { text-align: center; padding: 30rpx; font-size: 26rpx; color: #999; }
</style>