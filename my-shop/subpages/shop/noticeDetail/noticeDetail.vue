<template>
  <view class="notice-detail-page">
    <view class="detail-card">
      <text class="detail-title">{{ noticeItem.title }}</text>
      <view class="detail-meta">
        <text class="meta-sender">{{ noticeItem.sender || '官方' }}</text>
        <text class="meta-date">{{ noticeItem.date }}</text>
      </view>
      <view class="detail-divider"></view>
      <view class="detail-body">
        <text class="detail-content">{{ noticeItem.content }}</text>
      </view>
    </view>
  </view>
</template>

<script>
export default {
  components: {},
  data() {
    return {
      noticeItem: {
        title: "",
        content: "",
        sender: "",
        date: ""
      },
    };
  },
  onLoad(options) {
    if (options.item) {
      try {
        const item = JSON.parse(decodeURIComponent(options.item));
        this.noticeItem = item;
      } catch (e) {
        console.error("解析通知详情失败", e);
      }
    }
  },
  methods: {},
};
</script>

<style scoped lang="scss">
.notice-detail-page {
  min-height: 100vh;
  background: #f5f6fa;
  padding: 24rpx;
}

.detail-card {
  background: #fff;
  border-radius: 20rpx;
  padding: 40rpx 32rpx;
  box-shadow: 0 2rpx 12rpx rgba(0, 0, 0, 0.04);
}

.detail-title {
  font-size: 40rpx;
  font-weight: bold;
  color: #222;
  line-height: 1.4;
  display: block;
}

.detail-meta {
  display: flex;
  align-items: center;
  margin-top: 16rpx;
  gap: 20rpx;

  .meta-sender {
    font-size: 26rpx;
    color: #5b8def;
    font-weight: 500;
  }

  .meta-date {
    font-size: 24rpx;
    color: #999;
  }
}

.detail-divider {
  height: 1rpx;
  background: #f0f0f0;
  margin: 30rpx 0;
}

.detail-body {
  .detail-content {
    font-size: 32rpx;
    color: #555;
    line-height: 1.8;
    display: block;
    word-break: break-all;
  }
}
</style>
