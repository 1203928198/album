<template>
  <view class="seller-agree-return-container">
    <!-- 顶部状态 -->
    <view class="top-status">
      <view class="status-header">
        <text class="status-title">卖家同意退货,请尽快寄回货物</text>
        <view class="countdown-info">
          <text class="countdown-text">{{countdownTime}}后未寄出,将会关闭退款申请</text>
        </view>
      </view>
    </view>

    <!-- 退货地址 -->
    <view class="return-address-card" v-if="sellerAddress">
      <view class="address-content" @click="copyAddress">
        <view class="address-left">
          <text class="address-icon">📍</text>
          <text class="address-name">{{ sellerAddress.name }} {{ sellerAddress.phone }}</text>
        </view>
        <text class="address-detail">{{ sellerAddress.fullAddress }}</text>
      </view>
      <button class="return-btn" @click="goToReturn">去退货</button>
    </view>
    <view class="return-address-card" v-else>
      <text class="loading-text">加载卖家地址中...</text>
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
    <view class="refund-detail">
      <text class="section-title">退款详情</text>
      <view class="product-info">
        <image :src="order.productImage" class="product-image" mode="aspectFill"></image>
        <view class="product-detail">
          <text class="product-name">{{order.productName || '商品'}}</text>
          <text class="product-price">¥{{order.price}}</text>
        </view>
      </view>
      <view class="refund-info">
        <view class="info-item">
          <text class="info-label">退款类型</text>
          <text class="info-value">{{ (refundDetail && refundDetail.refundTypeText) || '退货退款' }}</text>
        </view>
        <view class="info-item">
          <text class="info-label">退款原因</text>
          <text class="info-value">{{ (refundDetail && refundDetail.refundReason) || '-' }}</text>
        </view>
        <view class="info-item">
          <text class="info-label">退款金额</text>
          <text class="info-value">¥{{order.totalPrice}}</text>
        </view>
        <view class="info-item">
          <text class="info-label">申请时间</text>
          <text class="info-value">{{order.applyTime}}</text>
        </view>
      </view>
    </view>

    <!-- 底部按钮 -->
    <view class="footer-bar">
      <view class="footer-icon-wrap" @click="contactSeller">
        <u-icon name="chat" size="36" color="#666"></u-icon>
        <text class="footer-icon-label">联系卖家</text>
      </view>
      <button class="footer-btn cancel" @click="cancelRefund">撤销退款</button>
      <button class="footer-btn return" @click="goToReturn">去退货</button>
    </view>
    <!-- 联系方式弹窗 -->
    <u-action-sheet @click="clickContactActionSheet" safe-area-inset-bottom :list="contactActionOptions" v-model="showContactAction"></u-action-sheet>
    <u-popup v-model="showContactInfo" mode="bottom" border-radius="32">
      <view class="contact-sheet">
        <view class="contact-qrcode" v-if="contactQrCodeUrl">
          <image class="contact-qrcode-img" :src="contactQrCodeUrl" mode="aspectFit" show-menu-by-longpress></image>
          <view class="contact-qrcode-tip">长按识别二维码</view>
        </view>
        <view class="contact-row" v-if="contactProfile && contactProfile.wxNumber">
          <view class="contact-label">微信号</view>
          <view class="contact-value">{{ contactProfile.wxNumber }}</view>
          <view class="contact-action" @tap="contactCopyText(contactProfile.wxNumber)">复制</view>
        </view>
        <view class="contact-row" v-if="contactProfile && contactProfile.qqNumber">
          <view class="contact-label">QQ号</view>
          <view class="contact-value">{{ contactProfile.qqNumber }}</view>
          <view class="contact-action" @tap="contactCopyText(contactProfile.qqNumber)">复制</view>
        </view>
        <view class="contact-row" v-if="contactProfile && contactProfile.phone">
          <view class="contact-label">手机号</view>
          <view class="contact-value">{{ contactProfile.phone }}</view>
          <view class="contact-action" @tap="contactCopyText(contactProfile.phone)">复制</view>
          <view class="contact-action primary" @tap="contactCallPhone(contactProfile.phone)">打电话</view>
        </view>
        <view class="contact-row" v-if="contactProfileLoading">
          <view class="contact-loading">加载中...</view>
        </view>
        <view class="contact-row" v-if="!contactProfileLoading && !contactQrCodeUrl && !(contactProfile && (contactProfile.wxNumber || contactProfile.phone || contactProfile.qqNumber))">
          <view class="contact-loading">暂无可展示的联系信息</view>
        </view>
        <view class="contact-cancel" @tap="showContactInfo=false">取消</view>
        <view class="safe-area-inset-bottom"></view>
      </view>
    </u-popup>
  </view>
</template>

<script>
import contactMixin from '@/mixins/contactMixin.js';
export default {
  mixins: [contactMixin],
  data() {
    return {
      refundNo: '',
      countdownTime: '加载中...',
      countdownTimer: null,
      deadlineTime: null,
      loading: true,
      sellerAddress: null,
      refundDetail: null,
      order: {
        orderNo: '',
        totalPrice: '0.00',
        productImage: '',
        productName: '',
        price: '0.00',
        applyTime: ''
      },
      progressList: []
    }
  },
  onLoad(options) {
    if (options.refundNo) {
      this.refundNo = options.refundNo;
      this.loadRefundDetail();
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
    async loadRefundDetail() {
      try {
        const res = await this.$get(`/order/return/detail/${this.refundNo}`);
        if (res.code === 200 && res.data) {
          this.refundDetail = res.data;

          // 设置订单信息
          this.order = {
            orderNo: res.data.orderNo,
            totalPrice: res.data.refundAmount?.toFixed(2) || '0.00',
            productImage: res.data.productInfo?.image || '',
            productName: res.data.productInfo?.name || '',
            price: res.data.productInfo?.price?.toFixed(2) || '0.00',
            applyTime: res.data.createTime || ''
          };

          // 设置卖家地址
          if (res.data.sellerReturnAddress) {
            this.sellerAddress = res.data.sellerReturnAddress;
          }

          // 设置进度列表（从API获取或构建默认的）
          this.buildProgressList(res.data);

          // 计算倒计时（卖家同意后7天内需寄出）
          if (res.data.sellerResponseTime) {
            const agreeTime = new Date(res.data.sellerResponseTime).getTime();
            this.deadlineTime = agreeTime + 7 * 24 * 60 * 60 * 1000;
            this.startCountdown();
          }
        } else {
          uni.showToast({
            title: res.msg || '加载失败',
            icon: 'none'
          });
        }
      } catch (error) {
        console.error('加载退款详情失败:', error);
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

      // 卖家同意退货
      if (data.sellerResponseTime) {
        list.push({
          title: '卖家已同意退货退款',
          time: this.formatTime(data.sellerResponseTime),
          subtitle: data.sellerResponse || '已同意买家退货申请',
          isLatest: !data.shipTime
        });
      }

      // 买家已寄出
      if (data.shipTime) {
        list.unshift({
          title: '买家已寄出退货',
          time: this.formatTime(data.shipTime),
          subtitle: `${data.expressCompany || ''} ${data.expressNo || ''}`,
          isLatest: true
        });
      }

      // 买家申请退款
      if (data.createTime) {
        list.push({
          title: '买家已发起了退款申请',
          time: this.formatTime(data.createTime),
          subtitle: `${data.refundTypeText}/${data.refundReason}/¥${data.refundAmount?.toFixed(2) || '0.00'}`,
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
    copyAddress() {
      if (!this.sellerAddress) {
        uni.showToast({
          title: '地址信息不完整',
          icon: 'none'
        });
        return;
      }
      const address = `${this.sellerAddress.name} ${this.sellerAddress.phone} ${this.sellerAddress.fullAddress}`;
      uni.setClipboardData({
        data: address,
        success: () => {
          uni.showToast({
            title: '地址已复制',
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
    contactSeller() {
      const targetUserId = this.order.sellerId;
      this.openContactOptions(targetUserId);
    },
    async cancelRefund() {
      uni.showModal({
        title: '撤销退款',
        content: '确定要撤销退款申请吗？',
        success: async (res) => {
          if (res.confirm) {
            uni.showLoading({
              title: '处理中...'
            });

            try {
              const result = await this.$post(`/order/refund/cancel?refundNo=${this.refundNo}`);
              uni.hideLoading();

              if (result.code === 200) {
                uni.showToast({
                  title: '已撤销退款',
                  icon: 'success'
                });

                setTimeout(() => {
                  uni.navigateBack();
                }, 1500);
              } else {
                uni.showToast({
                  title: result.msg || '撤销失败',
                  icon: 'none'
                });
              }
            } catch (error) {
              uni.hideLoading();
              console.error('撤销退款失败:', error);
              uni.showToast({
                title: '撤销失败',
                icon: 'none'
              });
            }
          }
        }
      });
    },
    goToReturn() {
      uni.navigateTo({
        url: `/subpages/order/others/returnShipping?refundNo=${this.refundNo}`
      });
    }
  }
}
</script>

<style lang="scss" scoped>
.seller-agree-return-container {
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
}

.countdown-text {
  font-size: 24rpx;
  color: #666;
  line-height: 1.5;
}

.return-address-card {
  background-color: #fff;
  margin: 20rpx;
  padding: 30rpx;
  border-radius: 16rpx;
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.loading-text {
  font-size: 28rpx;
  color: #999;
  text-align: center;
  width: 100%;
}

.address-content {
  flex: 1;
}

.address-left {
  display: flex;
  align-items: center;
  margin-bottom: 10rpx;
}

.address-icon {
  font-size: 32rpx;
  margin-right: 10rpx;
}

.address-name {
  font-size: 28rpx;
  color: #333;
  font-weight: bold;
}

.address-sep {
  font-size: 24rpx;
  color: #ccc;
  margin: 0 10rpx;
}

.copy-btn {
  font-size: 24rpx;
  color: #ff6700;
}

.address-detail {
  font-size: 26rpx;
  color: #666;
  line-height: 1.4;
}

.return-btn {
  background-color: #f0f0f0;
  color: #333;
  border: none;
  border-radius: 20rpx;
  padding: 15rpx 30rpx;
  font-size: 26rpx;
  margin-left: 20rpx;
}

.return-shipping-info {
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

.timeline-item {
  display: flex;
  align-items: flex-start;
  margin-bottom: 30rpx;
  position: relative;
}

.timeline-item:last-child {
  margin-bottom: 0;
}

.timeline-item:not(:last-child)::after {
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

.timeline-item.latest .timeline-text {
  color: #ff6700;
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
  flex-direction: row;
  align-items: center;
  justify-content: flex-start;
  padding: 16rpx 24rpx;
  padding-bottom: calc(16rpx + env(safe-area-inset-bottom));
  box-shadow: 0 -2rpx 10rpx rgba(0,0,0,0.1);
  z-index: 10;
  gap: 16rpx;
}

.footer-btn {
  border: none;
  background: none;
  padding: 0;
  margin: 0;
  line-height: 80rpx;
  box-sizing: border-box;
}

.footer-icon-wrap {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  background: none;
  border: none;
  padding: 0;
  margin: 0;
  width: 88rpx;
  flex-shrink: 0;
}

.footer-icon-label {
  font-size: 20rpx;
  color: #999;
  margin-top: 4rpx;
  line-height: 1.2;
}

.footer-btn.cancel {
  flex: 1;
  height: 80rpx;
  line-height: 80rpx;
  background: #fff;
  color: #666;
  border: 1rpx solid #dcdee0;
  border-radius: 40rpx;
  font-size: 28rpx;
  margin: 0;
}

.footer-btn.return {
  flex: 1;
  height: 80rpx;
  line-height: 80rpx;
  background: linear-gradient(135deg, #ff9500, #ff6700);
  color: #fff;
  border: none;
  border-radius: 40rpx;
  font-size: 28rpx;
  font-weight: bold;
  margin: 0;
}

.contact-sheet { background: #fff; padding: 20rpx 0 0 0; }
.contact-qrcode { padding: 20rpx 30rpx; display: flex; flex-direction: column; align-items: center; }
.contact-qrcode-img { width: 420rpx; height: 420rpx; background: #f6f6f6; border-radius: 20rpx; }
.contact-qrcode-tip { margin-top: 16rpx; color: #888; font-size: 24rpx; }
.contact-row { display: flex; align-items: center; padding: 24rpx 30rpx; border-top: 1rpx solid #f0f0f0; gap: 18rpx; }
.contact-label { width: 110rpx; color: #666; font-size: 26rpx; }
.contact-value { flex: 1; min-width: 0; color: #333; font-size: 28rpx; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.contact-action { color: #2d8cf0; font-size: 26rpx; padding: 10rpx 14rpx; border-radius: 12rpx; border: 1rpx solid #2d8cf0; }
.contact-action.primary { background: #2d8cf0; color: #fff; border-color: #2d8cf0; }
.contact-loading { width: 100%; text-align: center; color: #999; font-size: 26rpx; }
.contact-cancel { margin-top: 16rpx; background: #fff; padding: 26rpx 30rpx; text-align: center; color: #333; font-size: 30rpx; border-top: 12rpx solid #f5f5f5; }

</style> 