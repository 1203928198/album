<!--
  ⚠️ 此页面已作废，请勿使用
  功能已内联到其他页面中
  @deprecated 2026-02-11
-->
<template>
  <view class="agree-refund-container">
    <!-- 顶部状态 -->
    <view class="top-status" v-if="!showStatusCard">
      <view class="status-header">
        <text class="status-title">买家已修改申请，请及时处理</text>
        <text class="status-summary">退货退款;¥{{order.totalPrice}};与卖家协商一致</text>
      </view>
      <view class="countdown-info">
        <text class="countdown-text">{{countdownTime}}后未处理，将自动同意退货，买家可按订单寄件地址退货</text>
      </view>
    </view>

    <!-- 状态卡片 -->
    <view class="status-card" v-if="showStatusCard">
      <view class="status-text">等待买家寄回货物</view>
      <view class="countdown-text">
        <text class="countdown-time">{{ statusCountdown }}</text>
        <text class="countdown-desc">后买家未寄出,将会关闭退款申请</text>
      </view>
    </view>

    <!-- 退货及运费承担说明 -->
    <view class="return-shipping-info">
      <text class="section-title">退货及运费承担说明</text>
      <view class="shipping-content">
        <text class="shipping-desc">退款原因为与卖家协商一致，</text>
        <text class="shipping-highlight">邮费协商处理</text>
      </view>
      <view class="shipping-guide">
        <text class="guide-text">默认不支持无理由退，商品存在实质问题可退，</text>
        <text class="guide-link" @click="viewTradingGuide">查看交易指南</text>
      </view>
    </view>

    <!-- 进度详情 -->
    <view class="progress-section">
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
        <image :src="order.productImage" class="product-image"></image>
        <view class="product-detail">
          <text class="product-name">{{order.productName}}</text>
          <text class="product-price">¥{{order.price}}</text>
        </view>
      </view>
      <view class="refund-info">
        <view class="info-item">
          <text class="info-label">退款类型</text>
          <text class="info-value">退货退款</text>
        </view>
        <view class="info-item">
          <text class="info-label">退款原因</text>
          <text class="info-value">与卖家协商一致</text>
        </view>
      </view>
    </view>

    <!-- 底部按钮 -->
    <view class="footer-bar">
      <view class="footer-icon-wrap" @click="contactBuyer">
        <u-icon name="chat" size="36" color="#666"></u-icon>
        <text class="footer-icon-label">联系买家</text>
      </view>
      <button class="footer-btn rights" @click="applyRights" v-if="!showStatusCard">我要维权</button>
      <button class="footer-btn agree" @click="showAgreeModal = true" v-if="!showStatusCard">同意退货</button>
    </view>

    <!-- 同意退货弹窗 -->
    <view class="agree-modal" v-if="showAgreeModal" @click="showAgreeModal = false">
      <view class="agree-modal-content" @click.stop>
        <view class="agree-modal-header">
          <text class="agree-modal-close" @click="showAgreeModal = false">×</text>
        </view>
        <view class="agree-modal-body">
          <text class="agree-modal-title">同意退货?</text>
          <text class="agree-modal-desc">同意退货后将按照以下地址退回,本次退款原因为与卖家协商一致,退货运费由买卖双方协商处理</text>
          <view class="address-info" @click="viewAddress">
            <view class="address-icon">📍</view>
            <view class="address-content">
              <text class="address-name">申诉 13139668973</text>
              <text class="address-detail">江苏省苏州市常熟市海虞镇号头上</text>
            </view>
            <text class="address-arrow">></text>
          </view>
        </view>
        <view class="agree-modal-footer">
          <button class="agree-modal-btn cancel" @click="showAgreeModal = false">取消</button>
          <button class="agree-modal-btn confirm" @click="agreeReturn">确定</button>
        </view>
      </view>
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
      order: {
        orderNo: '2827678011995096363',
        totalPrice: '0.10',
        productImage: '/subpages/order/static/images/product1.jpg',
        productName: '鞋子',
        price: '0.10'
      },
      countdownTime: '2天23时59分',
      countdownTimer: null,
      showAgreeModal: false,
      showStatusCard: false,
      statusCountdown: '6天23时59分',
      statusCountdownTimer: null,
      progressList: [
        {
          title: '买家修改退货退款申请',
          time: '今天 18:18',
          subtitle: '退货退款/已收到货/¥0.10/与卖家协商一致',
          isLatest: true
        },
        {
          title: '卖家拒绝退款',
          time: '今天 18:16',
          subtitle: '拒绝原因:请修改为退货退款',
          isLatest: false
        },
        {
          title: '买家已发起了退款申请',
          time: '今天 18:10',
          subtitle: '退款/已收到货/¥0.10/与卖家协商一致',
          isLatest: false
        }
      ]
    }
  },
  onLoad(options) {
    if (options.orderId) {
      // 可以根据订单ID加载数据
    }
    this.startCountdown();
  },
  beforeDestroy() {
    if (this.countdownTimer) {
      clearInterval(this.countdownTimer);
    }
    if (this.statusCountdownTimer) {
      clearInterval(this.statusCountdownTimer);
    }
  },
  methods: {
    startCountdown() {
      // 模拟倒计时
      let totalSeconds = 3 * 24 * 60 * 60; // 3天
      
      const updateCountdown = () => {
        if (totalSeconds <= 0) {
          this.countdownTime = '0天0时0分';
          clearInterval(this.countdownTimer);
          return;
        }

        const days = Math.floor(totalSeconds / (24 * 60 * 60));
        const hours = Math.floor((totalSeconds % (24 * 60 * 60)) / (60 * 60));
        const minutes = Math.floor((totalSeconds % (60 * 60)) / 60);

        this.countdownTime = `${days}天${hours}时${minutes}分`;
        totalSeconds--;
      };

      updateCountdown();
      this.countdownTimer = setInterval(updateCountdown, 60000); // 每分钟更新一次
    },
    viewTradingGuide() {
      uni.navigateTo({
        url: '/subpages/order/others/tradingGuide'
      });
    },
    contactBuyer() {
      const targetUserId = this.order.userId;
      this.openContactOptions(targetUserId);
    },
    applyRights() {
      uni.navigateTo({
        url: '/subpages/order/others/rightsProtection'
      });
    },
    viewAddress() {
      uni.showToast({
        title: '地址详情功能待实现',
        icon: 'none'
      });
    },
    agreeReturn() {
      this.showAgreeModal = false;
      uni.showLoading({
        title: '处理中...'
      });
      
      setTimeout(() => {
        uni.hideLoading();
        uni.showToast({
          title: '已同意退货',
          icon: 'success'
        });
        
        // 显示状态卡片
        this.showStatusCard = true;
        this.startStatusCountdown();
        
        // 更新进度列表
        this.progressList.unshift({
          title: '卖家同意退货',
          time: '刚刚',
          subtitle: '已同意买家退货申请',
          isLatest: true
        });
        
        // 更新之前的进度状态
        this.progressList.forEach((item, index) => {
          if (index > 0) {
            item.isLatest = false;
          }
        });
        
        setTimeout(() => {
          // 不返回上一页，保持在当前页面
        }, 1500);
      }, 2000);
    },
    
    startStatusCountdown() {
      // 模拟状态倒计时
      let totalSeconds = 7 * 24 * 60 * 60; // 7天
      
      const updateStatusCountdown = () => {
        if (totalSeconds <= 0) {
          this.statusCountdown = '0天0时0分';
          clearInterval(this.statusCountdownTimer);
          return;
        }

        const days = Math.floor(totalSeconds / (24 * 60 * 60));
        const hours = Math.floor((totalSeconds % (24 * 60 * 60)) / (60 * 60));
        const minutes = Math.floor((totalSeconds % (60 * 60)) / 60);

        this.statusCountdown = `${days}天${hours}时${minutes}分`;
        totalSeconds--;
      };

      updateStatusCountdown();
      this.statusCountdownTimer = setInterval(updateStatusCountdown, 60000); // 每分钟更新一次
    }
  }
}
</script>

<style lang="scss" scoped>
.agree-refund-container {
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
  margin-bottom: 10rpx;
}

.status-summary {
  font-size: 26rpx;
  color: #999;
  display: block;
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

.status-card {
  background-color: #fff;
  padding: 30rpx;
  margin-bottom: 20rpx;
  border-radius: 0;
}

.status-text {
  font-size: 32rpx;
  font-weight: bold;
  color: #333;
  display: block;
  margin-bottom: 20rpx;
}

.countdown-time {
  font-size: 28rpx;
  color: #ff6b35;
  font-weight: bold;
  margin-right: 10rpx;
}

.countdown-desc {
  font-size: 26rpx;
  color: #666;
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
  color: #ffbe00;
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
  color: #3576f5;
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
  background-color: #ffbe00;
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
  color: #ffbe00;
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
  width: 120rpx;
  height: 120rpx;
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
  color: #e74c3c;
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

.footer-icon-wrap {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  background: none;
  border: none;
  padding: 0;
  margin: 0;
  min-width: 80rpx;
  flex-shrink: 0;
}

.footer-icon-label {
  font-size: 20rpx;
  color: #999;
  margin-top: 4rpx;
}

.footer-btn.rights {
  flex: 1;
  height: 80rpx;
  background: #fff;
  color: #333;
  border: 2rpx solid #e0e0e0;
  border-radius: 40rpx;
  font-size: 28rpx;
  margin: 0 20rpx;
}

.footer-btn.agree {
  flex: 1;
  height: 80rpx;
  background: #ffbe00;
  color: #fff;
  border: none;
  border-radius: 40rpx;
  font-size: 28rpx;
  font-weight: bold;
}

/* 同意退货弹窗样式 */
.agree-modal {
  position: fixed;
  left: 0;
  right: 0;
  bottom: 0;
  top: 0;
  background: rgba(0,0,0,0.3);
  z-index: 9999;
  display: flex;
  align-items: flex-end;
  justify-content: center;
}

.agree-modal-content {
  width: 100%;
  background: #fff;
  border-top-left-radius: 16px;
  border-top-right-radius: 16px;
  padding: 0;
  box-sizing: border-box;
  animation: slideUp 0.3s;
  overflow: hidden;
}

@keyframes slideUp {
  from { transform: translateY(100%);}
  to { transform: translateY(0);}
}

.agree-modal-header {
  position: relative;
  height: 60rpx;
}

.agree-modal-close {
  position: absolute;
  right: 20rpx;
  top: 20rpx;
  font-size: 32rpx;
  color: #999;
  cursor: pointer;
  z-index: 2;
}

.agree-modal-body {
  padding: 40rpx 30rpx 30rpx 30rpx;
}

.agree-modal-title {
  font-size: 36rpx;
  font-weight: bold;
  color: #333;
  display: block;
  text-align: center;
  margin-bottom: 30rpx;
}

.agree-modal-desc {
  font-size: 28rpx;
  color: #666;
  line-height: 1.5;
  display: block;
  margin-bottom: 30rpx;
}

.address-info {
  display: flex;
  align-items: center;
  padding: 20rpx;
  background-color: #f8f8f8;
  border-radius: 12rpx;
  cursor: pointer;
  margin-bottom: 30rpx;
}

.address-icon {
  font-size: 32rpx;
  margin-right: 20rpx;
}

.address-content {
  flex: 1;
}

.address-name {
  font-size: 28rpx;
  color: #333;
  font-weight: bold;
  display: block;
  margin-bottom: 8rpx;
}

.address-detail {
  font-size: 24rpx;
  color: #666;
  display: block;
  line-height: 1.4;
}

.address-arrow {
  font-size: 24rpx;
  color: #999;
  margin-left: 20rpx;
}

.agree-modal-footer {
  display: flex;
  border-top: 1rpx solid #f0f0f0;
}

.agree-modal-btn {
  flex: 1;
  height: 100rpx;
  border: none;
  font-size: 32rpx;
  font-weight: bold;
  cursor: pointer;
}

.agree-modal-btn.cancel {
  background-color: #f5f5f5;
  color: #333;
  border-right: 1rpx solid #f0f0f0;
}

.agree-modal-btn.confirm {
  background-color: #ffbe00;
  color: #333;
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