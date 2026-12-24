<template>
  <view class="returned-goods-container">
    <!-- 顶部状态 -->
    <view class="top-status">
      <view class="status-header">
        <text class="status-title">{{ statusTitle }}</text>
        <view class="countdown-info" v-if="showCountdown">
          <text class="countdown-text">{{countdownTime}}后{{!isSeller ? '卖家' : '您'}}未确认收货,将会自动确认收货并退款</text>
          <text class="question-mark">?</text>
        </view>
      </view>
    </view>

    <!-- 退货物流 -->
    <view class="logistics-section" v-if="logisticsInfo">
      <text class="section-title">退货物流</text>
      <view class="logistics-card">
        <view class="logistics-header">
          <text class="express-company">{{ logisticsInfo.expressCompany }}</text>
          <text class="express-no" @click="copyExpressNo">{{ logisticsInfo.expressNo }}</text>
        </view>
        <view class="logistics-time" v-if="logisticsInfo.shipTime">
          <text>寄出时间: {{ formatTime(logisticsInfo.shipTime) }}</text>
        </view>
        <view class="logistics-remark" v-if="logisticsInfo.remark">
          <text>备注: {{ logisticsInfo.remark }}</text>
        </view>
      </view>
    </view>

    <!-- 退货及运费承担说明 -->
    <view class="return-shipping-info">
      <text class="section-title">退货及运费承担说明</text>
      <view class="shipping-content">
        <text class="shipping-desc">退款原因为{{ (refundDetail && refundDetail.refundReason) || '与卖家协商一致' }},</text>
        <text class="shipping-highlight">邮费协商处理</text>
      </view>
      <view class="shipping-guide">
        <text class="guide-text">默认不支持无理由退,商品存在实质问题可退,</text>
        <text class="guide-link" @click="viewTradingGuide">查看交易指南</text>
      </view>
    </view>

    <!-- 进度详情 -->
    <view class="progress-section" v-if="progressList.length">
      <text class="section-title">进度详情</text>
      <view class="progress-timeline">
        <view class="timeline-item latest" v-for="(item, index) in progressList" :key="index">
          <view class="timeline-dot" :class="{ active: item.isLatest }"></view>
          <view class="timeline-content">
            <view class="timeline-main">
              <text class="timeline-text">{{item.title}}</text>
              <text class="timeline-time">{{item.time}}</text>
            </view>
            <text class="timeline-subtitle">{{item.subtitle}}</text>
          </view>
        </view>
      </view>
    </view>

    <!-- 退款详情 -->
    <view class="refund-detail" v-if="refundDetail">
      <text class="section-title">退款详情</text>
      <view class="product-info" v-if="refundDetail.productInfo">
        <image :src="refundDetail.productInfo.image" class="product-image" mode="aspectFill"></image>
        <view class="product-detail">
          <text class="product-name">{{ refundDetail.productInfo.name || '商品' }}</text>
          <text class="product-price">¥{{ refundDetail.productInfo.price }}</text>
        </view>
      </view>
      <view class="refund-info">
        <view class="info-item">
          <text class="info-label">退款类型</text>
          <text class="info-value">{{ refundDetail.refundTypeText || '退货退款' }}</text>
        </view>
        <view class="info-item">
          <text class="info-label">退款原因</text>
          <text class="info-value">{{ refundDetail.refundReason || '-' }}</text>
        </view>
        <view class="info-item">
          <text class="info-label">退款金额</text>
          <text class="info-value">¥{{ refundDetail.refundAmount }}</text>
        </view>
        <view class="info-item">
          <text class="info-label">申请时间</text>
          <text class="info-value">{{ formatTime(refundDetail.createTime) }}</text>
        </view>
      </view>
    </view>

    <!-- 底部按钮 -->
    <view class="footer-bar">
      <button class="footer-btn contact" @click="contactOther">
        <text class="btn-icon">💬</text>
        <text class="btn-text">联系{{!isSeller ? '卖家' : '买家'}}</text>
      </button>
      <!-- 卖家可以确认收货 -->
      <button class="footer-btn confirm" v-if="isSeller && canConfirmReturn" @click="confirmReturn">
        确认收货
      </button>
    </view>
  </view>
</template>

<script>
export default {
  data() {
    return {
      refundNo: '',
      loading: true,
      countdownTime: '加载中...',
      countdownTimer: null,
      deadlineTime: null,
      refundDetail: null,
      logisticsInfo: null,
      progressList: []
    }
  },
  computed: {
    isSeller() {
      return this.$store && this.$store.state && this.$store.state.isSeller;
    },
    statusTitle() {
      if (!this.refundDetail) return '加载中...';

      const orderStatus = this.refundDetail.orderStatus;
      if (orderStatus === 9) {
        return this.isSeller ? '买家已寄出退货,请确认收货' : '已退货,待卖家确认收货';
      } else if (orderStatus === 10) {
        return '退货退款中';
      } else if (orderStatus === 11) {
        return '退货退款已完成';
      }
      return '退货处理中';
    },
    showCountdown() {
      return this.refundDetail && this.refundDetail.orderStatus === 9;
    },
    canConfirmReturn() {
      return this.refundDetail && this.refundDetail.orderStatus === 9;
    }
  },
  onLoad(options) {
    if (options.refundNo) {
      this.refundNo = options.refundNo;
      this.loadData();
    } else {
      uni.showToast({
        title: '参数错误',
        icon: 'none'
      });
      setTimeout(() => {
        uni.navigateBack();
      }, 1500);
    }
  },
  beforeDestroy() {
    if (this.countdownTimer) {
      clearInterval(this.countdownTimer);
    }
  },
  methods: {
    async loadData() {
      try {
        // 并行加载退款详情和物流信息
        const [detailRes, logisticsRes] = await Promise.all([
          this.$get(`/order/return/detail/${this.refundNo}`),
          this.$get(`/order/return/logistics/${this.refundNo}`).catch(() => ({ code: 0, data: null }))
        ]);

        if (detailRes.code === 200 && detailRes.data) {
          this.refundDetail = detailRes.data;
          this.buildProgressList(detailRes.data);

          // 设置倒计时（卖家收到货后 autoConfirmDays 天内确认）
          if (detailRes.data.shipTime && detailRes.data.orderStatus === 9) {
            const days = detailRes.data.autoConfirmDays || 10;
            const shipTime = new Date(detailRes.data.shipTime).getTime();
            this.deadlineTime = shipTime + days * 24 * 60 * 60 * 1000;
            this.startCountdown();
          }
        }

        if (logisticsRes.code === 200 && logisticsRes.data) {
          this.logisticsInfo = logisticsRes.data;
        }
      } catch (error) {
        console.error('加载退货详情失败:', error);
        uni.showToast({
          title: '加载失败',
          icon: 'none'
        });
      } finally {
        this.loading = false;
      }
    },
    buildProgressList(data) {
      const list = [];

      // 退款完成
      if (data.refundStatus === 3) {
        list.push({
          title: '退款成功',
          time: this.formatTime(data.refundTime || new Date()),
          subtitle: `已退款¥${data.refundAmount}`,
          isLatest: true
        });
      }

      // 买家已寄出
      if (data.shipTime) {
        list.push({
          title: '买家已退回货物',
          time: this.formatTime(data.shipTime),
          subtitle: `${data.expressCompany || ''} ${data.expressNo || ''}`,
          isLatest: data.refundStatus !== 3
        });
      }

      // 卖家同意退货
      if (data.sellerResponseTime) {
        list.push({
          title: '卖家已同意退货退款',
          time: this.formatTime(data.sellerResponseTime),
          subtitle: data.sellerResponse || '',
          isLatest: false
        });
      }

      // 买家申请
      if (data.createTime) {
        list.push({
          title: '买家已发起退款申请',
          time: this.formatTime(data.createTime),
          subtitle: `${data.refundTypeText}/${data.refundReason}/¥${data.refundAmount}`,
          isLatest: false
        });
      }

      this.progressList = list;
    },
    formatTime(timeStr) {
      if (!timeStr) return '';
      const date = new Date(timeStr);
      const now = new Date();
      const isToday = date.toDateString() === now.toDateString();

      const hours = String(date.getHours()).padStart(2, '0');
      const minutes = String(date.getMinutes()).padStart(2, '0');

      if (isToday) {
        return `今天 ${hours}:${minutes}`;
      }

      const month = String(date.getMonth() + 1).padStart(2, '0');
      const day = String(date.getDate()).padStart(2, '0');
      return `${month}-${day} ${hours}:${minutes}`;
    },
    startCountdown() {
      const updateCountdown = () => {
        if (!this.deadlineTime) {
          this.countdownTime = '0天0时0分';
          return;
        }

        const now = Date.now();
        const diff = this.deadlineTime - now;

        if (diff <= 0) {
          this.countdownTime = '0天0时0分';
          clearInterval(this.countdownTimer);
          return;
        }

        const days = Math.floor(diff / (24 * 60 * 60 * 1000));
        const hours = Math.floor((diff % (24 * 60 * 60 * 1000)) / (60 * 60 * 1000));
        const minutes = Math.floor((diff % (60 * 60 * 1000)) / (60 * 1000));

        this.countdownTime = `${days}天${hours}时${minutes}分`;
      };

      updateCountdown();
      this.countdownTimer = setInterval(updateCountdown, 60000);
    },
    copyExpressNo() {
      if (!this.logisticsInfo || !this.logisticsInfo.expressNo) {
        uni.showToast({
          title: '无快递单号',
          icon: 'none'
        });
        return;
      }
      uni.setClipboardData({
        data: this.logisticsInfo.expressNo,
        success: () => {
          uni.showToast({
            title: '已复制',
            icon: 'success'
          });
        }
      });
    },
    viewTradingGuide() {
      uni.navigateTo({
        url: '/subpages/order/others/tradingGuide'
      });
    },
    contactOther() {
      if (!this.refundDetail) {
        uni.showToast({
          title: '数据加载中',
          icon: 'none'
        });
        return;
      }

      // 根据角色跳转到对应的聊天页面
      const targetUserId = this.isSeller ? this.refundDetail.userId : this.refundDetail.sellerId;
      if (targetUserId) {
        uni.navigateTo({
          url: `/subpages/mailbox/chat/chat?userId=${targetUserId}`
        });
      } else {
        uni.showToast({
          title: '无法联系对方',
          icon: 'none'
        });
      }
    },
    async confirmReturn() {
      uni.showModal({
        title: '确认收货',
        content: '确认已收到买家退回的商品？确认后将自动退款给买家。',
        success: async (res) => {
          if (res.confirm) {
            uni.showLoading({
              title: '处理中...'
            });

            try {
              const result = await this.$post(`/order/return/confirm?refundNo=${this.refundNo}`);
              uni.hideLoading();

              if (result.code === 200) {
                uni.showToast({
                  title: '确认收货成功',
                  icon: 'success'
                });

                setTimeout(() => {
                  // 重新加载数据
                  this.loadData();
                }, 1500);
              } else {
                uni.showToast({
                  title: result.msg || '操作失败',
                  icon: 'none'
                });
              }
            } catch (error) {
              uni.hideLoading();
              console.error('确认收货失败:', error);
              uni.showToast({
                title: '操作失败',
                icon: 'none'
              });
            }
          }
        }
      });
    }
  }
}
</script>

<style lang="scss" scoped>
.returned-goods-container {
  min-height: 100vh;
  background-color: #f5f5f5;
  padding-bottom: 120rpx;
}

.top-status {
  background-color: #fff;
  padding: 30rpx;
  margin-bottom: 20rpx;
}

.status-header {
  margin-bottom: 20rpx;
}

.status-title {
  font-size: 32rpx;
  font-weight: bold;
  color: #333;
  display: block;
  margin-bottom: 20rpx;
}

.countdown-info {
  padding: 20rpx;
  background-color: #fff7e6;
  border-radius: 12rpx;
  display: flex;
  align-items: center;
}

.countdown-text {
  font-size: 24rpx;
  color: #666;
  line-height: 1.5;
  flex: 1;
}

.question-mark {
  font-size: 20rpx;
  color: #999;
  margin-left: 10rpx;
}

.logistics-section {
  background-color: #fff;
  margin: 20rpx;
  padding: 30rpx;
  border-radius: 16rpx;
}

.section-title {
  font-size: 32rpx;
  font-weight: bold;
  color: #333;
  display: block;
  margin-bottom: 20rpx;
}

.logistics-card {
  background-color: #f9f9f9;
  padding: 20rpx;
  border-radius: 12rpx;
}

.logistics-header {
  display: flex;
  align-items: center;
  margin-bottom: 12rpx;
}

.express-company {
  font-size: 28rpx;
  color: #333;
  font-weight: bold;
  margin-right: 16rpx;
}

.express-no {
  font-size: 26rpx;
  color: #666;
  flex: 1;
}

.copy-btn {
  font-size: 24rpx;
  color: #ff6700;
}

.logistics-time, .logistics-remark {
  font-size: 24rpx;
  color: #999;
  margin-bottom: 8rpx;
}

.return-shipping-info {
  background-color: #fff;
  margin: 20rpx;
  padding: 30rpx;
  border-radius: 16rpx;
}

.shipping-content {
  margin-bottom: 15rpx;
}

.shipping-desc {
  font-size: 26rpx;
  color: #666;
}

.shipping-highlight {
  font-size: 26rpx;
  color: #ff6700;
  font-weight: bold;
}

.shipping-guide {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
}

.guide-text {
  font-size: 24rpx;
  color: #999;
}

.guide-link {
  font-size: 24rpx;
  color: #ff6700;
  text-decoration: underline;
}

.progress-section {
  background-color: #fff;
  margin: 20rpx;
  padding: 30rpx;
  border-radius: 16rpx;
}

.progress-timeline {
  position: relative;
}

.timeline-item.latest {
  display: flex;
  align-items: flex-start;
  margin-bottom: 30rpx;
  position: relative;
}

.timeline-item.latest:last-child {
  margin-bottom: 0;
}

.timeline-item.latest:not(:last-child)::after {
  content: '';
  position: absolute;
  left: 15rpx;
  top: 40rpx;
  width: 2rpx;
  height: 30rpx;
  background-color: #e0e0e0;
}

.timeline-dot {
  width: 30rpx;
  height: 30rpx;
  border-radius: 50%;
  background-color: #e0e0e0;
  margin-right: 20rpx;
  flex-shrink: 0;
  margin-top: 8rpx;
}

.timeline-dot.active {
  background-color: #ff6700;
  width: 36rpx;
  height: 36rpx;
  margin-top: 5rpx;
}

.timeline-content {
  flex: 1;
}

.timeline-main {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  margin-bottom: 8rpx;
}

.timeline-text {
  font-size: 28rpx;
  color: #333;
  font-weight: bold;
  flex: 1;
}

.timeline-time {
  font-size: 24rpx;
  color: #999;
  margin-left: 20rpx;
}

.timeline-subtitle {
  font-size: 24rpx;
  color: #999;
  line-height: 1.4;
}

.refund-detail {
  background-color: #fff;
  margin: 20rpx;
  padding: 30rpx;
  border-radius: 16rpx;
}

.product-info {
  display: flex;
  margin-bottom: 30rpx;
  padding-bottom: 20rpx;
  border-bottom: 1rpx solid #f0f0f0;
}

.product-image {
  width: 160rpx;
  height: 160rpx;
  border-radius: 12rpx;
  margin-right: 20rpx;
}

.product-detail {
  flex: 1;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
}

.product-name {
  font-size: 28rpx;
  color: #333;
  font-weight: bold;
}

.product-price {
  font-size: 28rpx;
  color: #ff5500;
  font-weight: bold;
}

.refund-info {
  display: flex;
  flex-direction: column;
  gap: 20rpx;
}

.info-item {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.info-label {
  font-size: 26rpx;
  color: #999;
}

.info-value {
  font-size: 26rpx;
  color: #333;
  font-weight: bold;
}

.footer-bar {
  position: fixed;
  left: 0;
  right: 0;
  bottom: 0;
  background: #fff;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 20rpx;
  box-shadow: 0 -2rpx 10rpx rgba(0,0,0,0.1);
  z-index: 10;
}

.footer-btn {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  border: none;
  background: none;
  padding: 0;
  margin: 0;
}

.footer-btn.contact {
  flex: 1;
  max-width: 200rpx;
}

.footer-btn.confirm {
  flex: 1;
  height: 80rpx;
  background: linear-gradient(135deg, #ff9500, #ff6700);
  color: #fff;
  border-radius: 40rpx;
  font-size: 28rpx;
  font-weight: bold;
  margin-left: 20rpx;
}

.btn-icon {
  font-size: 32rpx;
  margin-bottom: 8rpx;
}

.btn-text {
  font-size: 24rpx;
  color: #666;
}
</style>
